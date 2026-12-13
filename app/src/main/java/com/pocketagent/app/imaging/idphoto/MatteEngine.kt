package com.pocketagent.app.imaging.idphoto

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import java.io.Closeable
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** 模型输出的透明度蒙版，值域 0..1，尺寸与推理输入一致。 */
class AlphaMask(val width: Int, val height: Int, val data: FloatArray) {

    fun at(x: Int, y: Int): Float =
        data[y.coerceIn(0, height - 1) * width + x.coerceIn(0, width - 1)]
}

/**
 * MODNet 人像抠图推理。
 *
 * 输入 512×512 RGB，归一化到 -1..1，输出单通道 alpha。全程 CPU，一张证件照量级
 * 的图在一两秒内出结果；[close] 后不可再用，页面离开时要记得关。
 */
class MatteEngine private constructor(
    private val env: OrtEnvironment,
    private val session: OrtSession,
    private val inputSize: Int,
    private val inputName: String,
    private val outputName: String
) : Closeable {

    fun alpha(source: Bitmap): AlphaMask {
        val n = inputSize
        val scaled = if (source.width == n && source.height == n) {
            source
        } else {
            Bitmap.createScaledBitmap(source, n, n, true)
        }
        val pixels = IntArray(n * n)
        scaled.getPixels(pixels, 0, n, 0, 0, n, n)
        if (scaled !== source) scaled.recycle()

        // NCHW：先填 R 全图，再 G、B，避免逐像素三次跨段写入。
        val buffer: FloatBuffer = ByteBuffer
            .allocateDirect(n * n * 3 * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        for (channel in 0 until 3) {
            val shift = when (channel) {
                0 -> 16
                1 -> 8
                else -> 0
            }
            for (index in 0 until n * n) {
                val v = ((pixels[index] shr shift) and 0xFF) / 255f
                buffer.put((v - 0.5f) / 0.5f)
            }
        }
        buffer.rewind()

        val shape = longArrayOf(1, 3, n.toLong(), n.toLong())
        OnnxTensor.createTensor(env, buffer, shape).use { input ->
            session.run(mapOf(inputName to input)).use { result ->
                val output = result.get(0) as? OnnxTensor
                    ?: error("模型输出类型不对")
                val floats = output.floatBuffer
                    ?: error("模型输出不是浮点张量")
                val data = FloatArray(n * n)
                floats.rewind()
                floats.get(data, 0, minOf(n * n, floats.remaining()))
                // MODNet 输出来自 sigmoid 前后略有偏移，按官方后处理截断。
                for (i in data.indices) {
                    data[i] = ((data[i] - 0.01f) / 0.99f).coerceIn(0f, 1f)
                }
                return AlphaMask(n, n, data)
            }
        }
    }

    override fun close() {
        runCatching { session.close() }
    }

    companion object {

        /** 打开模型；文件缺失或损坏会抛异常，调用方降级成「只裁切」。 */
        fun open(file: File, inputSize: Int = 512): MatteEngine {
            require(file.exists()) { "模型文件不存在" }
            val env = OrtEnvironment.getEnvironment()
            val options = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(2)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            val session = env.createSession(file.absolutePath, options)
            val inputName = session.inputNames.firstOrNull() ?: error("模型没有输入")
            val outputName = session.outputNames.firstOrNull() ?: error("模型没有输出")
            return MatteEngine(env, session, inputSize, inputName, outputName)
        }
    }
}