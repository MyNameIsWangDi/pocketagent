# 相机原包解码（LibRaw）

`libraw/` 是 LibRaw 0.21.3 的源码，`raw_jni.cpp` 是 JNI 封装，编出来是
`librawbridge.so`。负责纯 Kotlin 读不了的厂商原包：

- 佳能 CR2 / CR3 / CRW
- 尼康 NEF / NRW
- 索尼 ARW / SRF / SR2
- 富士 RAF、奥林巴斯 ORF、松下 RW2 / RAW、宾得 PEF、三星 SRW、哈苏 3FR / FFF、适马 X3F
- 无损 JPEG 压缩的 DNG（内置 `DngDecoder` 只支持未压缩 / Deflate / PackBits）

## 编译

由 AGP 触发，不用手工调 CMake：

```powershell
.\gradlew.bat :app:externalNativeBuildDebug
```

- NDK：27.0.12077973（`app/build.gradle.kts` 的 `ndkVersion`）
- ABI：arm64-v8a、armeabi-v7a，与 `abiFilters` 一致
- 体积：debug 约 6.9 MB / 6.0 MB，release strip 后约 1.5–2 MB

## 许可

LibRaw 是 **LGPL-2.1 或 CDDL-1.0 双许可**（见 `LICENSE.LGPL`、`LICENSE.CDDL`）。
本工程按 **CDDL-1.0** 使用：LibRaw 源码未做修改、单独放在 `libraw/` 目录，仅以静态库形式
链接。若后续要收紧合规策略，把 `CMakeLists.txt` 里的 `add_library(libraw STATIC ...)`
改成 `SHARED`，并把 `libraw.so` 一起打进 APK，就变成动态链接，替换库文件即可生效。

## 升级步骤

1. 从 <https://www.libraw.org/download> 拿新版 tar.gz；
2. 解压后只拷 `libraw/`、`internal/`、`src/`、`LICENSE.*`、`COPYRIGHT` 到本目录（`src/` 下的
   `Makefile` 可删）；
3. 重跑 `:app:externalNativeBuildDebug`；字段改名之类的小改动会直接报编译错，按报错改
   `raw_jni.cpp` 即可。

## 已知限制

- 没开 OpenMP（单线程），50MP 的 ARW 解一张在 3–8 秒，仍在后台线程跑；
- 不开 JPEG 支持，所以少数依赖内嵌 JPEG 的老式 Kodak/DCR 文件解不出缩略图（主图不受影响）；
- 不支持 Foveon 以外的特殊封装（X3F 支持，但速度慢）。