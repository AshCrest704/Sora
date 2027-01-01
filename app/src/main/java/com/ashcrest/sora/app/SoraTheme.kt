package com.ashcrest.sora.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.ashcrest.sora.data.preferences.SoraSettings
import top.yukonga.miuix.kmp.squircle.LocalSquircleEnabled
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import top.yukonga.miuix.kmp.theme.platformDynamicColors

val SoraKeyColors: List<Pair<String, Color>> = listOf(
    "蓝色" to Color(0xFF3482FF),
    "绿色" to Color(0xFF36D167),
    "紫色" to Color(0xFF7C4DFF),
    "黄色" to Color(0xFFFFB21D),
    "橙色" to Color(0xFFFF5722),
    "粉色" to Color(0xFFE91E63),
    "青色" to Color(0xFF00BCD4),
)

val SoraAccentOptions: List<String> = listOf("默认") + SoraKeyColors.map { it.first }
val SoraPaletteStyleOptions: List<String> = ThemePaletteStyle.entries.map(::paletteStyleLabel)
val SoraColorSpecOptions: List<String> = listOf("Spec 2021", "Spec 2025")
val SoraPaletteStyles: List<ThemePaletteStyle> = ThemePaletteStyle.entries.toList()
val SoraColorSpecs: List<ThemeColorSpec> = ThemeColorSpec.entries.toList()

fun paletteStyleLabel(style: ThemePaletteStyle): String = when (style) {
    ThemePaletteStyle.TonalSpot -> "柔和"
    ThemePaletteStyle.Neutral -> "中性"
    ThemePaletteStyle.Vibrant -> "鲜艳"
    ThemePaletteStyle.Expressive -> "表现力"
    ThemePaletteStyle.Rainbow -> "彩虹"
    ThemePaletteStyle.FruitSalad -> "水果沙拉"
    ThemePaletteStyle.Monochrome -> "单色"
    ThemePaletteStyle.Fidelity -> "保真"
    ThemePaletteStyle.Content -> "内容"
    ThemePaletteStyle.Cmf -> "CMF"
}

fun soraKeyColorFor(accentIndex: Int): Color? =
    if (accentIndex <= 0) null else SoraKeyColors.getOrNull(accentIndex - 1)?.second

fun soraPaletteStyleFor(index: Int): ThemePaletteStyle =
    SoraPaletteStyles.getOrNull(index) ?: ThemePaletteStyle.TonalSpot

fun soraColorSpecFor(index: Int): ThemeColorSpec =
    SoraColorSpecs.getOrNull(index) ?: ThemeColorSpec.Spec2021

@Composable
fun SoraTheme(
    colorMode: Int,
    smoothCorners: Boolean,
    accentIndex: Int = 0,
    paletteStyle: Int = 0,
    colorSpec: Int = 0,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (colorMode) {
        2, 5 -> true
        1, 4 -> false
        else -> systemDark
    }
    val isMonet = colorMode >= 3
    val monetKeyColor = if (isMonet) {
        if (accentIndex <= 0) platformDynamicColors(isDark).primary else soraKeyColorFor(accentIndex)
    } else {
        null
    }
    val style = soraPaletteStyleFor(paletteStyle)
    val spec = soraColorSpecFor(colorSpec)
    val controller = remember(colorMode, monetKeyColor, style, spec) {
        when (colorMode) {
            1 -> ThemeController(ColorSchemeMode.Light)
            2 -> ThemeController(ColorSchemeMode.Dark)
            3 -> monetThemeController(ColorSchemeMode.MonetSystem, monetKeyColor, spec, style)
            4 -> monetThemeController(ColorSchemeMode.MonetLight, monetKeyColor, spec, style)
            5 -> monetThemeController(ColorSchemeMode.MonetDark, monetKeyColor, spec, style)
            else -> ThemeController(ColorSchemeMode.System)
        }
    }
    CompositionLocalProvider(LocalSquircleEnabled provides smoothCorners) {
        MiuixTheme(controller = controller) {
            val colors = MiuixTheme.colorScheme
            if (isMonet && pureBlack && isDark) {
                MiuixTheme(
                    colors = colors.copy(background = Color.Black, surface = Color.Black),
                    content = content,
                )
            } else {
                content()
            }
        }
    }
}

@Composable
fun SoraTheme(
    settings: SoraSettings,
    content: @Composable () -> Unit,
) {
    SoraTheme(
        colorMode = settings.colorMode,
        smoothCorners = settings.smoothCorners,
        accentIndex = settings.monetAccentIndex,
        paletteStyle = settings.monetPaletteStyle,
        colorSpec = settings.monetColorSpec,
        pureBlack = settings.monetPureBlack,
        content = content,
    )
}

private fun monetThemeController(
    mode: ColorSchemeMode,
    keyColor: Color?,
    colorSpec: ThemeColorSpec,
    paletteStyle: ThemePaletteStyle,
): ThemeController = ThemeController(
    colorSchemeMode = mode,
    keyColor = keyColor,
    colorSpec = colorSpec,
    paletteStyle = paletteStyle,
)

@Composable
fun rememberMonetPreviewColors(
    accentIndex: Int,
    paletteStyle: Int,
    colorSpec: Int,
    dark: Boolean,
): Colors {
    val platformColors = platformDynamicColors(dark)
    val keyColor = if (accentIndex <= 0) platformColors.primary else soraKeyColorFor(accentIndex)
    val style = soraPaletteStyleFor(paletteStyle)
    val spec = soraColorSpecFor(colorSpec)
    val controller = remember(keyColor, style, spec, dark) {
        monetThemeController(
            if (dark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight,
            keyColor,
            spec,
            style,
        )
    }
    return controller.currentColors()
}
