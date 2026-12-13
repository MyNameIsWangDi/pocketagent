package com.pocketagent.app.imaging.raw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * 用一个自造的 128×96 RGGB DNG 验证解析链路：IFD 读取、标签提取、CFA 数据拼装。
 * 像素值按 `(x*7 + y*13) % 60000` 生成，断言时同样公式算一遍。
 */
class DngParseTest {

    private fun sample(): ByteArray {
        val stream = javaClass.classLoader!!.getResourceAsStream("sample_rggb.dng")
        assertNotNull("测试用的 DNG 没打进 resources", stream)
        return stream!!.use { it.readBytes() }
    }

    @Test
    fun parsesCoreMetadata() {
        val file = DngFile.load(sample())
        val info = file.info

        assertEquals(128, info.width)
        assertEquals(96, info.height)
        assertEquals(16, info.bitsPerSample)
        assertEquals(1, info.compression)
        assertEquals("RGGB", info.cfaLabel)
        assertEquals(512.0, info.blackLevel, 0.001)
        assertEquals(65535, info.whiteLevel)
        assertEquals(1, info.samplesPerPixel)

        assertEquals("TestMake", info.make)
        assertEquals("TestModel X1", info.model)
        assertEquals("TestLens 50mm", info.lensModel)
        assertEquals(400, info.iso)
        assertEquals(1.0 / 125.0, info.exposureSeconds, 1e-9)
        assertEquals(2.8, info.fNumber, 1e-6)
        assertEquals(50.0, info.focalLengthMm, 1e-6)
        assertEquals("2026:12:13 14:00:00", info.dateTime)

        val neutral = info.asShotNeutral
        assertNotNull(neutral)
        assertEquals(3, neutral!!.size)
        assertEquals(1.0, neutral[0], 1e-9)
        assertEquals(2.0, neutral[1], 1e-9)
        assertEquals(1.5, neutral[2], 1e-9)

        assertEquals(1, info.tileCount)
    }

    @Test
    fun readsRawSamplesInOrder() {
        val file = DngFile.load(sample())
        val samples = DngDecoder.readSamples(file)
        assertEquals(128 * 96, samples.size)

        var checked = 0
        for (y in 0 until 96 step 7) {
            for (x in 0 until 128 step 11) {
                val expected = (x * 7 + y * 13) % 60000
                val actual = samples[y * 128 + x].toInt() and 0xFFFF
                assertEquals(expected, actual)
                checked++
            }
        }
        assertEquals(true, checked > 100)
    }

    @Test
    fun histogramCountsEveryPixel() {
        val pixels = IntArray(256) { value ->
            (0xFF shl 24) or (value shl 16) or (value shl 8) or value
        }
        val stats = DngDecoder.buildStats(pixels, 16, 16)

        assertEquals(256, stats.luma.sum())
        assertEquals(256, stats.red.sum())
        assertEquals(256, stats.green.sum())
        assertEquals(256, stats.blue.sum())
        assertEquals(1, stats.red[255])
        assertEquals(1, stats.luma[255])
        assertEquals(256, stats.sampleCount)
    }
}