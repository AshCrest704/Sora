package com.ashcrest.sora.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import top.yukonga.miuix.kmp.squircle.LocalSquircleEnabled
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

@Composable
fun SoraTheme(
    colorMode: Int,
    smoothCorners: Boolean,
    content: @Composable () -> Unit,
) {
    val controller = remember(colorMode) {
        when (colorMode) {
            1 -> ThemeController(ColorSchemeMode.Light)
            2 -> ThemeController(ColorSchemeMode.Dark)
            3 -> themeController(ColorSchemeMode.MonetSystem)
            4 -> themeController(ColorSchemeMode.MonetLight)
            5 -> themeController(ColorSchemeMode.MonetDark)
            else -> ThemeController(ColorSchemeMode.System)
        }
    }
    CompositionLocalProvider(LocalSquircleEnabled provides smoothCorners) {
        MiuixTheme(controller = controller, content = content)
    }
}

private fun themeController(mode: ColorSchemeMode): ThemeController = ThemeController(
    colorSchemeMode = mode,
    colorSpec = ThemeColorSpec.Spec2021,
    paletteStyle = ThemePaletteStyle.TonalSpot,
)
