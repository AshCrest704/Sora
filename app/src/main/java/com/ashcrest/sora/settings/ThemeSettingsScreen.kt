package com.ashcrest.sora.settings

import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ashcrest.sora.app.SoraGroupTitle
import com.ashcrest.sora.app.SoraAccentOptions
import com.ashcrest.sora.app.SoraColorSpecOptions
import com.ashcrest.sora.app.SoraPageScaffold
import com.ashcrest.sora.app.SoraPaletteStyleOptions
import com.ashcrest.sora.app.rememberMonetPreviewColors
import com.ashcrest.sora.app.soraPaletteStyleFor
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.addSquircleRect
import top.yukonga.miuix.kmp.squircle.isSquircleEnabled
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import kotlin.math.roundToInt

private const val MIN_UI_SCALE = 0.8f
private const val MAX_UI_SCALE = 1.1f
private val UiScaleKeyPoints = listOf(80f, 90f, 100f, 110f)
private val Spec2025SupportedPaletteStyles = setOf(
    ThemePaletteStyle.TonalSpot,
    ThemePaletteStyle.Neutral,
    ThemePaletteStyle.Vibrant,
    ThemePaletteStyle.Expressive,
)

/**
 * 主题设置页。结构参照 Miuix 官方示例 `example/shared/.../ThemeSettingsPage.kt`：
 * 顶部浅色/深色预览配图，随后是跟随系统与 Monet 动态色彩，
 * 再接「界面」与「导航」两组设置。
 */
@Composable
fun ThemeSettingsScreen(
    colorMode: Int,
    blurEnabled: Boolean,
    uiScale: Float,
    predictiveBackEnabled: Boolean,
    swipeBackEnabled: Boolean,
    accentIndex: Int,
    paletteStyle: Int,
    colorSpec: Int,
    pureBlack: Boolean,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onSetColorMode: (Int) -> Unit,
    onSetBlurEnabled: (Boolean) -> Unit,
    onSetUiScale: (Float) -> Unit,
    onSetPredictiveBackEnabled: (Boolean) -> Unit,
    onSetSwipeBackEnabled: (Boolean) -> Unit,
    onSetAccentIndex: (Int) -> Unit,
    onSetPaletteStyle: (Int) -> Unit,
    onSetColorSpec: (Int) -> Unit,
    onSetPureBlack: (Boolean) -> Unit,
) {
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val systemDark = isSystemInDarkTheme()
    val isMonet = colorMode >= 3
    val isSystem = colorMode == 0 || colorMode == 3
    val isDark = when (colorMode) {
        2, 5 -> true
        1, 4 -> false
        else -> systemDark
    }

    SoraPageScaffold(
        title = "主题设置",
        blurEnabled = blurEnabled && shaderSupported,
        bottomPadding = bottomPadding,
        onBack = onBack,
    ) { backdrop ->
        item(key = "themeModePreview") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, bottom = 12.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ThemeModePreview(
                    title = "浅色模式",
                    dark = false,
                    monetColors = if (isMonet) {
                        rememberMonetPreviewColors(accentIndex, paletteStyle, colorSpec, dark = false)
                    } else {
                        null
                    },
                    isSelected = !isDark,
                    onClick = { onSetColorMode(if (isMonet) 4 else 1) },
                    modifier = Modifier.weight(1f),
                )
                ThemeModePreview(
                    title = "深色模式",
                    dark = true,
                    monetColors = if (isMonet) {
                        rememberMonetPreviewColors(accentIndex, paletteStyle, colorSpec, dark = true)
                    } else {
                        null
                    },
                    isSelected = isDark,
                    onClick = { onSetColorMode(if (isMonet) 5 else 2) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item(key = "themeMode") {
            GlassCard(modifier = Modifier.padding(bottom = 12.dp)) {
                SwitchPreference(
                    title = "跟随系统",
                    summary = "根据系统自动切换浅色与深色模式",
                    checked = isSystem,
                    onCheckedChange = { followSystem ->
                        onSetColorMode(
                            if (followSystem) {
                                if (isMonet) 3 else 0
                            } else {
                                if (isMonet) if (isDark) 5 else 4 else if (isDark) 2 else 1
                            },
                        )
                    },
                )
                SwitchPreference(
                    title = "Monet 动态色彩",
                    summary = "从壁纸提取主题色",
                    checked = isMonet,
                    onCheckedChange = { enableMonet ->
                        onSetColorMode(
                            when {
                                enableMonet && isSystem -> 3
                                enableMonet && isDark -> 5
                                enableMonet -> 4
                                isSystem -> 0
                                isDark -> 2
                                else -> 1
                            },
                        )
                    },
                )
                CapturedAnimatedVisibility(
                    visible = isMonet,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column {
                        GlassDropdownPreference(
                            title = "强调色",
                            backdrop = backdrop,
                            items = SoraAccentOptions,
                            selectedIndex = accentIndex.coerceIn(0, SoraAccentOptions.lastIndex),
                            onSelectedIndexChange = onSetAccentIndex,
                        )
                        GlassDropdownPreference(
                            title = "色彩风格",
                            backdrop = backdrop,
                            items = SoraPaletteStyleOptions,
                            selectedIndex = paletteStyle.coerceIn(0, SoraPaletteStyleOptions.lastIndex),
                            onSelectedIndexChange = onSetPaletteStyle,
                        )
                        val currentStyle = soraPaletteStyleFor(paletteStyle)
                        val isCmf = currentStyle == ThemePaletteStyle.Cmf
                        val isSpec2025Supported = currentStyle in Spec2025SupportedPaletteStyles
                        val (colorSpecItems, colorSpecIndex, colorSpecEnabled) = when {
                            isCmf -> Triple(listOf("Spec 2026"), 0, false)
                            !isSpec2025Supported -> Triple(listOf("Spec 2021"), 0, false)
                            else -> Triple(SoraColorSpecOptions, colorSpec.coerceIn(0, SoraColorSpecOptions.lastIndex), true)
                        }
                        GlassDropdownPreference(
                            title = "色彩标准",
                            backdrop = backdrop,
                            enabled = colorSpecEnabled,
                            items = colorSpecItems,
                            selectedIndex = colorSpecIndex,
                            onSelectedIndexChange = onSetColorSpec,
                        )
                        SwitchPreference(
                            title = "纯黑背景",
                            summary = "深色模式下使用纯黑背景",
                            checked = pureBlack,
                            onCheckedChange = onSetPureBlack,
                        )
                    }
                }
            }
        }

        item(key = "appearanceTitle") { SoraGroupTitle("界面") }
        item(key = "appearance") {
            GlassCard(modifier = Modifier.padding(bottom = 12.dp)) {
                SwitchPreference(
                    title = "模糊效果",
                    summary = if (shaderSupported) "启用顶栏和底栏模糊效果" else "当前设备不支持运行时着色器",
                    enabled = shaderSupported,
                    checked = blurEnabled && shaderSupported,
                    onCheckedChange = onSetBlurEnabled,
                )
                UiScalePreference(
                    uiScale = uiScale,
                    backdrop = backdrop,
                    onUiScaleChange = onSetUiScale,
                )
            }
        }

        item(key = "navigationTitle") { SoraGroupTitle("导航") }
        item(key = "navigation") {
            GlassCard(modifier = Modifier.padding(bottom = 12.dp)) {
                SwitchPreference(
                    title = "预测性返回手势",
                    summary = "启用对预测性返回手势的支持",
                    checked = predictiveBackEnabled,
                    onCheckedChange = onSetPredictiveBackEnabled,
                )
                SwitchPreference(
                    title = "横移返回手势",
                    summary = "从屏幕任意位置横移返回上一级",
                    checked = swipeBackEnabled,
                    onCheckedChange = onSetSwipeBackEnabled,
                )
            }
        }
    }
}

@Composable
private fun ThemeModePreview(
    title: String,
    dark: Boolean,
    monetColors: Colors?,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.semantics(mergeDescendants = true) {
            role = Role.RadioButton
            selected = isSelected
        },
        cornerRadius = 26.dp,
        insideMargin = PaddingValues(vertical = 6.dp),
        colors = CardDefaults.defaultColors(color = Color.Transparent),
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .squircleBorder(
                    width = 3.dp,
                    color = if (isSelected) MiuixTheme.colorScheme.primary else Color.Transparent,
                    cornerRadius = 26.dp,
                )
                .padding(6.dp),
        ) {
            ThemeModeIllustration(dark = dark, monetColors = monetColors)
        }
        Text(
            text = title,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            color = if (isSelected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceSecondary,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ThemeModeIllustration(
    dark: Boolean,
    monetColors: Colors?,
    modifier: Modifier = Modifier,
) {
    val squircleEnabled = isSquircleEnabled()
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .squircleClip(20.dp)
            .drawWithCache {
                val bgBrush = if (monetColors == null) Brush.verticalGradient(ThemeIllustrationGradientColors) else null
                val bgColor = monetColors?.background ?: Color.Unspecified
                val defaultPanelColor = if (dark) ThemeIllustrationDarkPanelColor else ThemeIllustrationLightPanelColor
                val defaultLineColor = if (dark) ThemeIllustrationDarkLineColor else ThemeIllustrationLightLineColor
                val panelColor = monetColors?.surfaceContainer ?: defaultPanelColor
                val lineColor = monetColors?.onSurfaceContainer ?: defaultLineColor
                val illustrationWidth = size.width
                val start = (size.width - illustrationWidth) / 2f
                val unitX = illustrationWidth / 680f
                val unitY = size.height / 680f
                val cornerUnit = minOf(unitX, unitY)
                val panelPath = Path()
                val linePath = Path()
                val accentPanelPath = if (monetColors != null) Path() else panelPath
                val accentLinePath = if (monetColors != null) Path() else linePath
                val shapePath = Path()
                shapePath.addSquircleRect(584f * unitX, 176f * unitY, 44f * cornerUnit, squircleEnabled = squircleEnabled)
                for ((index, top) in ThemeIllustrationRowTops.withIndex()) {
                    val rowPath = if (index == 0) accentPanelPath else panelPath
                    rowPath.addPath(shapePath, Offset(start + 48f * unitX, top * unitY))
                }
                for (j in ThemeIllustrationLineOffsets.indices) {
                    shapePath.rewind()
                    shapePath.addSquircleRect(
                        ThemeIllustrationLineWidths[j] * unitX,
                        24f * unitY,
                        12f * cornerUnit,
                        squircleEnabled = squircleEnabled,
                    )
                    for ((index, top) in ThemeIllustrationRowTops.withIndex()) {
                        val rowPath = if (index == 0) accentLinePath else linePath
                        rowPath.addPath(shapePath, Offset(start + 112f * unitX, (top + ThemeIllustrationLineOffsets[j]) * unitY))
                    }
                }
                onDrawBehind {
                    if (bgBrush != null) drawRect(brush = bgBrush) else drawRect(color = bgColor)
                    drawPath(panelPath, panelColor)
                    drawPath(linePath, lineColor)
                    if (monetColors != null) {
                        drawPath(accentPanelPath, monetColors.secondaryContainerVariant)
                        drawPath(accentLinePath, monetColors.onSecondaryContainerVariant)
                    }
                }
            },
    )
}

private val ThemeIllustrationGradientColors = listOf(Color(0xFF406EFF), Color(0xFF55B9FA))
private val ThemeIllustrationLightPanelColor = Color.White.copy(alpha = 0.2f)
private val ThemeIllustrationDarkPanelColor = Color.Black.copy(alpha = 0.2f)
private val ThemeIllustrationLightLineColor = Color(0xFF285ABC).copy(alpha = 0.6f)
private val ThemeIllustrationDarkLineColor = Color.White.copy(alpha = 0.35f)
private val ThemeIllustrationRowTops = floatArrayOf(148f, 356f)
private val ThemeIllustrationLineOffsets = floatArrayOf(52f, 100f)
private val ThemeIllustrationLineWidths = floatArrayOf(460f, 312f)

@Composable
private fun UiScalePreference(
    uiScale: Float,
    backdrop: Backdrop?,
    onUiScaleChange: (Float) -> Unit,
) {
    var draft by remember { mutableFloatStateOf((uiScale * 100f).roundToInt().toFloat()) }
    var showDialog by remember { mutableStateOf(false) }
    val textState = rememberTextFieldState()

    LaunchedEffect(uiScale) {
        draft = (uiScale * 100f).roundToInt().toFloat()
    }

    fun update(percent: Float) {
        val nextPercent = percent.roundToInt().coerceIn(
            (MIN_UI_SCALE * 100f).roundToInt(),
            (MAX_UI_SCALE * 100f).roundToInt(),
        )
        val nextScale = (nextPercent / 100f).coerceIn(MIN_UI_SCALE, MAX_UI_SCALE)
        draft = nextScale * 100f
        onUiScaleChange(nextScale)
    }

    ArrowPreference(
        title = "界面缩放",
        summary = "调整全局缩放比例",
        endActions = {
            Text(
                text = "${draft.roundToInt()}%",
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
        bottomAction = {
            Slider(
                value = draft.coerceIn(MIN_UI_SCALE * 100f, MAX_UI_SCALE * 100f),
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth(),
                valueRange = (MIN_UI_SCALE * 100f)..(MAX_UI_SCALE * 100f),
                onValueChangeFinished = { update(draft) },
                showKeyPoints = true,
                keyPoints = UiScaleKeyPoints,
                magnetThreshold = 0.01f,
                hapticEffect = SliderDefaults.SliderHapticEffect.Step,
            )
        },
        onClick = {
            textState.setTextAndPlaceCursorAtEnd(draft.roundToInt().toString())
            showDialog = true
        },
        holdDownState = showDialog,
    )

    UiScaleDialog(
        show = showDialog,
        backdrop = backdrop,
        textState = textState,
        currentPercent = { draft },
        onDismiss = { showDialog = false },
        onConfirm = { percent ->
            update(percent)
            showDialog = false
        },
    )
}

@Composable
private fun UiScaleDialog(
    show: Boolean,
    backdrop: Backdrop?,
    textState: TextFieldState,
    currentPercent: () -> Float,
    onDismiss: () -> Unit,
    onConfirm: (Float) -> Unit,
) {
    GlassDialog(
        show = show,
        backdrop = backdrop,
        title = "界面缩放",
        summary = "输入 80 至 110 之间的百分比",
        onDismissRequest = onDismiss,
    ) {
        val focusRequester = remember { FocusRequester() }
        val keyboardController = LocalSoftwareKeyboardController.current
        LaunchedEffect(show) {
            if (show) {
                focusRequester.requestFocus()
                keyboardController?.show()
            }
        }
        GlassTextField(
            state = textState,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
            inputTransformation = DigitsOnlyTransformation.maxLengthReject(3),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            trailingIcon = {
                Text(
                    text = "%",
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                )
            },
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassDialogButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            ) {
                Text(text = "取消", style = MiuixTheme.textStyles.button)
            }
            GlassDialogButton(
                onClick = {
                    val percent = textState.text.toString().toIntOrNull()?.toFloat() ?: currentPercent()
                    onConfirm(percent)
                },
                modifier = Modifier.weight(1f),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text(text = "确定", style = MiuixTheme.textStyles.button)
            }
        }
    }
}

private val DigitsOnlyTransformation = InputTransformation {
    if (!asCharSequence().all { it.isDigit() }) revertAllChanges()
}
