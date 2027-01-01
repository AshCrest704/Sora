package com.ashcrest.sora.util

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

/**
 * 书签标题自动反差：按 WCAG 相对亮度选择深色/浅色文字。
 */
object Contrast {

    private const val DARK_TEXT = 0xFF1A1A1A
    private const val LIGHT_TEXT = 0xFFFFFFFF

    fun relativeLuminance(color: Color): Double {
        fun channel(value: Float): Double {
            val c = value.toDouble()
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun textColorFor(background: Color): Color {
        val dark = Color(DARK_TEXT)
        val light = Color(LIGHT_TEXT)
        return if (contrastRatio(dark, background) >= contrastRatio(light, background)) dark else light
    }

    fun needsScrim(background: Color): Boolean {
        val best = maxOf(
            contrastRatio(Color(DARK_TEXT), background),
            contrastRatio(Color(LIGHT_TEXT), background),
        )
        return best < 4.5
    }
}
