package com.ashcrest.sora

import androidx.compose.ui.graphics.Color
import com.ashcrest.sora.util.Contrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastTest {

    @Test
    fun whiteBackgroundGetsDarkText() {
        assertEquals(Color(0xFF1A1A1A), Contrast.textColorFor(Color.White))
    }

    @Test
    fun blackBackgroundGetsLightText() {
        assertEquals(Color.White, Contrast.textColorFor(Color.Black))
    }

    @Test
    fun contrastRatioOfBlackAndWhiteIs21() {
        assertEquals(21.0, Contrast.contrastRatio(Color.Black, Color.White), 0.01)
    }

    @Test
    fun midGrayNeedsScrim() {
        assertTrue(Contrast.needsScrim(Color(0xFF808080)))
        assertFalse(Contrast.needsScrim(Color.White))
    }
}