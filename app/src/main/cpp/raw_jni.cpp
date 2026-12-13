// LibRaw JNI 桥：把相机厂商原包（CR2/CR3/NEF/ARW/RAF/ORF/RW2/PEF/SRW/3FR…）
// 解到 Android Bitmap。
//
// 分工：
//   nativeProbe  → open_file 后把元数据拼成 JSON，Kotlin 侧解析并填 UI；
//   nativeDecode → unpack + dcraw_process，按 maxEdge 双线性缩放后写进 Bitmap 像素。
//
// 参数取向：相机白平衡 + 相机色彩矩阵 + AHD 去马赛克 + sRGB gamma，
// 即「相机直出观感」，不做影调（影调留给后续编辑器）。

#include <jni.h>
#include <android/bitmap.h>
#include <android/log.h>

#include <algorithm>
#include <cmath>
#include <cstdio>
#include <cstring>
#include <ctime>
#include <exception>
#include <new>
#include <string>
#include <vector>

#include "libraw/libraw.h"

#define TAG "RawBridge"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

namespace {

// 解码和探测都在同一个后台线程里跑，thread_local 足够，
// 避免把错误信息塞进返回结构。
thread_local std::string g_lastError;

std::string setError(const char *what) {
    g_lastError = what ? what : "未知错误";
    LOGE("%s", g_lastError.c_str());
    return g_lastError;
}

// 相机写入的厂商字符串可能是任意字节，非法 UTF-8 直接传 JNI 会崩，
// 所以统一压成可打印 ASCII。
std::string sanitize(const char *raw) {
    if (!raw) return std::string();
    std::string out;
    out.reserve(strlen(raw));
    for (const unsigned char *p = (const unsigned char *) raw; *p; ++p) {
        const unsigned char c = *p;
        if (c == '"' || c == '\\') {
            out.push_back('\\');
            out.push_back((char) c);
        } else if (c == '\n') {
            out += "\\n";
        } else if (c == '\r') {
            out += "\\r";
        } else if (c == '\t') {
            out += "\\t";
        } else if (c < 0x20 || c >= 0x7F) {
            out.push_back(' ');
        } else {
            out.push_back((char) c);
        }
    }
    return out;
}

std::string num(double value) {
    if (!std::isfinite(value)) return "0";
    char buf[64];
    snprintf(buf, sizeof(buf), "%.6g", value);
    return std::string(buf);
}

std::string jsonString(const char *raw) {
    return "\"" + sanitize(raw) + "\"";
}

std::string cfaLabel(LibRaw &raw) {
    if (raw.imgdata.idata.filters == 9) return "X-Trans";
    if (raw.imgdata.idata.filters == 0) return "无（单色/线性）";
    static const char kNames[] = "RGBG";
    char buf[8];
    snprintf(buf, sizeof(buf), "%c%c%c%c",
             kNames[raw.COLOR(0, 0) & 3], kNames[raw.COLOR(0, 1) & 3],
             kNames[raw.COLOR(1, 0) & 3], kNames[raw.COLOR(1, 1) & 3]);
    return std::string(buf);
}

std::string formatTimestamp(time_t stamp) {
    if (stamp <= 0) return std::string();
    struct tm broken{};
    localtime_r(&stamp, &broken);
    char buf[32];
    if (strftime(buf, sizeof(buf), "%Y-%m-%d %H:%M:%S", &broken) == 0) return std::string();
    return std::string(buf);
}

jobject createBitmapArgb8888(JNIEnv *env, jint width, jint height) {
    jclass bitmapClass = env->FindClass("android/graphics/Bitmap");
    if (!bitmapClass) return nullptr;
    jmethodID create = env->GetStaticMethodID(
            bitmapClass, "createBitmap",
            "(IILandroid/graphics/Bitmap$Config;)Landroid/graphics/Bitmap;");
    if (!create) return nullptr;
    jclass configClass = env->FindClass("android/graphics/Bitmap$Config");
    if (!configClass) return nullptr;
    jfieldID argb8888 = env->GetStaticFieldID(
            configClass, "ARGB_8888", "Landroid/graphics/Bitmap$Config;");
    jobject config = argb8888 ? env->GetStaticObjectField(configClass, argb8888) : nullptr;
    if (!config) return nullptr;
    return env->CallStaticObjectMethod(bitmapClass, create, width, height, config);
}

inline int bilinear(unsigned char p00, unsigned char p10,
                    unsigned char p01, unsigned char p11,
                    double fx, double fy) {
    const double top = p00 + (p10 - p00) * fx;
    const double bottom = p01 + (p11 - p01) * fx;
    const double value = top + (bottom - top) * fy;
    return (int) std::lround(std::min(255.0, std::max(0.0, value)));
}

}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_pocketagent_app_imaging_raw_LibRawBridge_nativeLastError(JNIEnv *env, jobject) {
    return env->NewStringUTF(g_lastError.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_pocketagent_app_imaging_raw_LibRawBridge_nativeVersion(JNIEnv *env, jobject) {
    return env->NewStringUTF(libraw_version());
}

static jstring probeImpl(JNIEnv *env, jstring jpath) {
    if (!jpath) return env->NewStringUTF("{\"ok\":false,\"error\":\"路径为空\"}");
    const char *path = env->GetStringUTFChars(jpath, nullptr);
    if (!path) return env->NewStringUTF("{\"ok\":false,\"error\":\"路径无效\"}");

    LibRaw raw;
    const int ret = raw.open_file(path);
    env->ReleaseStringUTFChars(jpath, path);

    if (ret != LIBRAW_SUCCESS) {
        setError(libraw_strerror(ret));
        const std::string json =
                std::string("{\"ok\":false,\"error\":\"") + sanitize(libraw_strerror(ret)) + "\"}";
        return env->NewStringUTF(json.c_str());
    }

    const auto &I = raw.imgdata.idata;
    const auto &S = raw.imgdata.sizes;
    const auto &C = raw.imgdata.color;
    const auto &O = raw.imgdata.other;

    libraw_decoder_info_t decoderInfo{};
    std::string decoder = "LibRaw";
    if (raw.get_decoder_info(&decoderInfo) == LIBRAW_SUCCESS && decoderInfo.decoder_name) {
        decoder = decoderInfo.decoder_name;
    }

    std::string json = "{";
    json += "\"ok\":true";
    json += ",\"decoder\":" + jsonString(decoder.c_str());
    json += ",\"librawVersion\":" + jsonString(libraw_version());
    json += ",\"make\":" + jsonString(I.make);
    json += ",\"model\":" + jsonString(I.model);
    json += ",\"normalizedModel\":" + jsonString(I.normalized_model);
    json += ",\"software\":" + jsonString(I.software);
    json += ",\"lens\":" + jsonString(raw.imgdata.lens.Lens);
    json += ",\"timestamp\":" + jsonString(formatTimestamp(O.timestamp).c_str());
    json += ",\"iso\":" + num(O.iso_speed);
    json += ",\"shutter\":" + num(O.shutter);
    json += ",\"aperture\":" + num(O.aperture);
    json += ",\"focal\":" + num(O.focal_len);
    json += ",\"rawWidth\":" + std::to_string(S.iwidth);
    json += ",\"rawHeight\":" + std::to_string(S.iheight);
    json += ",\"sensorWidth\":" + std::to_string(S.raw_width);
    json += ",\"sensorHeight\":" + std::to_string(S.raw_height);
    json += ",\"width\":" + std::to_string(S.width);
    json += ",\"height\":" + std::to_string(S.height);
    json += ",\"colors\":" + std::to_string(I.colors);
    json += ",\"rawCount\":" + std::to_string(I.raw_count);
    json += ",\"cfa\":" + jsonString(cfaLabel(raw).c_str());
    json += ",\"filters\":" + std::to_string(I.filters);
    json += ",\"flip\":" + std::to_string(S.flip);
    json += ",\"black\":" + num(C.black);
    json += ",\"maximum\":" + num(C.maximum);
    json += ",\"bps\":" + std::to_string(C.raw_bps);
    json += ",\"camMul\":[" + num(C.cam_mul[0]) + "," + num(C.cam_mul[1]) + "," +
            num(C.cam_mul[2]) + "," + num(C.cam_mul[3]) + "]";
    json += ",\"preMul\":[" + num(C.pre_mul[0]) + "," + num(C.pre_mul[1]) + "," +
            num(C.pre_mul[2]) + "," + num(C.pre_mul[3]) + "]";
    json += ",\"thumbWidth\":" + std::to_string(raw.imgdata.thumbnail.twidth);
    json += ",\"thumbHeight\":" + std::to_string(raw.imgdata.thumbnail.theight);
    json += "}";

    return env->NewStringUTF(json.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_pocketagent_app_imaging_raw_LibRawBridge_nativeProbe(
        JNIEnv *env, jobject, jstring jpath) {
    try {
        return probeImpl(env, jpath);
    } catch (const std::bad_alloc &) {
        setError("内存不足");
        return env->NewStringUTF("{\"ok\":false,\"error\":\"内存不足\"}");
    } catch (const std::exception &e) {
        setError(e.what());
        return env->NewStringUTF("{\"ok\":false,\"error\":\"探测失败\"}");
    } catch (...) {
        setError("探测时发生未知错误");
        return env->NewStringUTF("{\"ok\":false,\"error\":\"探测失败\"}");
    }
}

static jobject decodeImpl(JNIEnv *env, jstring jpath, jint maxEdge, jint quality) {
    if (!jpath) {
        setError("路径为空");
        return nullptr;
    }
    const char *path = env->GetStringUTFChars(jpath, nullptr);
    if (!path) {
        setError("路径无效");
        return nullptr;
    }

    LibRaw raw;
    int ret = raw.open_file(path);
    env->ReleaseStringUTFChars(jpath, path);
    if (ret != LIBRAW_SUCCESS) {
        setError(libraw_strerror(ret));
        return nullptr;
    }

    auto &P = raw.imgdata.params;
    const long long pixels =
            (long long) raw.imgdata.sizes.iwidth * (long long) raw.imgdata.sizes.iheight;
    // LibRaw 的中间缓冲是每像素 4 个 ushort（8 字节），像素数一上去就是几百 MB
    // native 内存；4000 万像素以上先半尺寸解，避免低内存机型被系统直接杀进程。
    if (pixels > 40000000LL) P.half_size = 1;

    P.output_bps = 8;
    P.output_color = 1;      // sRGB
    P.output_tiff = 0;
    P.user_qual = quality;   // 0=线性,1=VNG,2=PPG,3=AHD,11=DCB
    P.use_camera_wb = 1;
    P.use_camera_matrix = 1;
    P.no_auto_bright = 0;
    P.auto_bright_thr = 0.01f;
    P.bright = 1.0f;
    P.highlight = 0;
    P.user_flip = -1;        // 按 EXIF 自动摆正
    P.gamm[0] = 1.0 / 2.4;
    P.gamm[1] = 12.92;

    if ((ret = raw.unpack()) != LIBRAW_SUCCESS) {
        setError(libraw_strerror(ret));
        return nullptr;
    }
    if ((ret = raw.dcraw_process()) != LIBRAW_SUCCESS) {
        setError(libraw_strerror(ret));
        return nullptr;
    }

    int errcode = 0;
    libraw_processed_image_t *image = raw.dcraw_make_mem_image(&errcode);
    if (!image) {
        setError("图像转换失败");
        return nullptr;
    }

    const int srcW = image->width;
    const int srcH = image->height;
    const int channels = image->colors;
    const bool is16 = image->bits == 16;

    int outW = srcW;
    int outH = srcH;
    if (maxEdge > 0 && std::max(srcW, srcH) > maxEdge) {
        const double scale = (double) maxEdge / (double) std::max(srcW, srcH);
        outW = std::max(1, (int) std::lround(srcW * scale));
        outH = std::max(1, (int) std::lround(srcH * scale));
    }

    jobject bitmap = createBitmapArgb8888(env, outW, outH);
    if (!bitmap) {
        raw.dcraw_clear_mem(image);
        setError("无法创建 Bitmap");
        return nullptr;
    }

    AndroidBitmapInfo info{};
    void *pixelsPtr = nullptr;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS ||
        AndroidBitmap_lockPixels(env, bitmap, &pixelsPtr) != ANDROID_BITMAP_RESULT_SUCCESS ||
        !pixelsPtr) {
        raw.dcraw_clear_mem(image);
        setError("无法写入 Bitmap");
        return nullptr;
    }

    auto *dst = (uint32_t *) pixelsPtr;
    const unsigned char *src8 = image->data;
    const unsigned short *src16 = (const unsigned short *) image->data;

    auto sample = [&](int x, int y, int c) -> unsigned char {
        const size_t offset = ((size_t) y * srcW + x) * channels + c;
        if (is16) return (unsigned char) (src16[offset] >> 8);
        return src8[offset];
    };

    for (int y = 0; y < outH; ++y) {
        const double sy = (y + 0.5) * srcH / outH - 0.5;
        int y0 = (int) std::floor(sy);
        const double fy = sy - y0;
        int y1 = y0 + 1;
        y0 = std::min(srcH - 1, std::max(0, y0));
        y1 = std::min(srcH - 1, std::max(0, y1));

        uint32_t *row = dst + (size_t) y * outW;
        for (int x = 0; x < outW; ++x) {
            const double sx = (x + 0.5) * srcW / outW - 0.5;
            int x0 = (int) std::floor(sx);
            const double fx = sx - x0;
            int x1 = x0 + 1;
            x0 = std::min(srcW - 1, std::max(0, x0));
            x1 = std::min(srcW - 1, std::max(0, x1));

            const int r = bilinear(sample(x0, y0, 0), sample(x1, y0, 0),
                                   sample(x0, y1, 0), sample(x1, y1, 0), fx, fy);
            const int g = channels > 1
                          ? bilinear(sample(x0, y0, 1), sample(x1, y0, 1),
                                     sample(x0, y1, 1), sample(x1, y1, 1), fx, fy)
                          : r;
            const int b = channels > 2
                          ? bilinear(sample(x0, y0, 2), sample(x1, y0, 2),
                                     sample(x0, y1, 2), sample(x1, y1, 2), fx, fy)
                          : r;
            row[x] = 0xFF000000u | ((uint32_t) r << 16) | ((uint32_t) g << 8) | (uint32_t) b;
        }
    }

    AndroidBitmap_unlockPixels(env, bitmap);
    raw.dcraw_clear_mem(image);
    g_lastError.clear();
    return bitmap;
}

// 解码会 malloc 几百 MB，低内存机型上 new 抛 bad_alloc 很常见；
// 不接住就是 SIGABRT 整进程崩溃，接住至少能回给 Kotlin 一句人话。
extern "C" JNIEXPORT jobject JNICALL
Java_com_pocketagent_app_imaging_raw_LibRawBridge_nativeDecode(
        JNIEnv *env, jobject, jstring jpath, jint maxEdge, jint quality) {
    try {
        return decodeImpl(env, jpath, maxEdge, quality);
    } catch (const std::bad_alloc &) {
        setError("内存不足，这张图太大，换个文件或降低导出尺寸");
        return nullptr;
    } catch (const std::exception &e) {
        setError(e.what());
        return nullptr;
    } catch (...) {
        setError("解码时发生未知错误");
        return nullptr;
    }
}