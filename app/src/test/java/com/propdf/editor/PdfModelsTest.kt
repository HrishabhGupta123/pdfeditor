package com.propdf.editor

import com.propdf.editor.domain.CompressionPreset
import com.propdf.editor.domain.StampType
import com.propdf.editor.domain.WatermarkConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfModelsTest {
    @Test
    fun compressionPresetsHaveDescendingQualityAndDpi() {
        assertTrue(CompressionPreset.LOW.jpegQuality > CompressionPreset.MEDIUM.jpegQuality)
        assertTrue(CompressionPreset.MEDIUM.jpegQuality > CompressionPreset.HIGH.jpegQuality)
        assertTrue(CompressionPreset.LOW.dpi > CompressionPreset.HIGH.dpi)
    }

    @Test
    fun watermarkConfigDefaultsAreValid() {
        val cfg = WatermarkConfig(text = "CONFIDENTIAL")
        assertEquals("CONFIDENTIAL", cfg.text)
        assertTrue(cfg.opacity in 0f..1f)
    }

    @Test
    fun stampTypesContainExpectedLabels() {
        val labels = StampType.entries.map { it.label }
        assertTrue("APPROVED" in labels)
        assertTrue("CONFIDENTIAL" in labels)
    }
}
