package com.ashcrest.sora

import android.os.Bundle
import android.content.pm.ApplicationInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashcrest.sora.app.SoraApp
import com.ashcrest.sora.app.SoraTheme
import com.ashcrest.sora.app.SoraViewModel
import com.ashcrest.sora.browser.BrowserController
import com.ashcrest.sora.browser.BrowserScreen
import com.ashcrest.sora.scripts.ScriptsScreen
import com.ashcrest.sora.settings.AboutScreen
import com.ashcrest.sora.settings.ThemeSettingsScreen
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavController
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection

@Serializable
private sealed interface SoraRoute : NavKey {
    @Serializable
    data object Home : SoraRoute

    @Serializable
    data object Browser : SoraRoute

    @Serializable
    data object About : SoraRoute

    @Serializable
    data object Scripts : SoraRoute

    @Serializable
    data object Theme : SoraRoute
}

class MainActivity : ComponentActivity() {

    private val viewModel: SoraViewModel by viewModels()
    private lateinit var browserController: BrowserController
    private var appliedPredictiveBack: Boolean? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        browserController = BrowserController(application as SoraApplication)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(state.settingsLoaded, state.settings.predictiveBackEnabled) {
                if (!state.settingsLoaded) return@LaunchedEffect
                val next = state.settings.predictiveBackEnabled
                val previous = appliedPredictiveBack
                appliedPredictiveBack = next
                setPredictiveBackEnabled(next)
                if (previous != null && previous != next) recreateWithoutTransition()
            }

            LaunchedEffect(state.settings) {
                if (state.settingsLoaded) browserController.updateSettings(state.settings)
            }
            LaunchedEffect(state.settingsLoaded) {
                if (state.settingsLoaded) {
                    browserController.restoreTabsIfNeeded(state.settings.restoreTabsOnLaunch)
                }
            }

            val navController = rememberNavController<SoraRoute>(SoraRoute.Home)
            val cornerRadius = rememberNavSystemCornerRadius()
            val effects = remember(cornerRadius) { NavDisplayEffects(cornerClipRadius = cornerRadius) }
            val shaderSupported = remember { isRuntimeShaderSupported() }
            val blurActive = state.settings.blurEnabled && shaderSupported
            val secondaryBottomPadding = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
                .asPaddingValues()
                .calculateBottomPadding() + 16.dp
            val swipeDismiss = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
                NavSwipeDirection.RightToLeft
            } else {
                NavSwipeDirection.LeftToRight
            }
            val entrySwipe = if (state.settings.swipeBackEnabled) swipeDismiss else NavSwipeDirection.None
            val platformDensity = LocalDensity.current
            val scaledDensity = remember(platformDensity, state.settings.uiScale) {
                Density(
                    density = platformDensity.density * state.settings.uiScale,
                    fontScale = platformDensity.fontScale,
                )
            }
            val openInBrowser: (String) -> Unit = { url ->
                browserController.openTab(url = url)
                if (navController.backStack.lastOrNull() != SoraRoute.Browser) {
                    navController.push(SoraRoute.Browser)
                }
            }

            CompositionLocalProvider(LocalDensity provides scaledDensity) {
            NavDisplay(
                navController = navController,
                modifier = Modifier.fillMaxSize(),
                effects = effects,
            ) {
                entry<SoraRoute.Home> {
                    SoraApp(
                        state = state,
                        viewModel = viewModel,
                        onOpenUrl = openInBrowser,
                        onClearWebsiteData = {
                            browserController.clearBrowsingData { result -> viewModel.showMessage(result) }
                        },
                        onOpenAbout = {
                            if (navController.backStack.lastOrNull() == SoraRoute.Home) {
                                navController.push(SoraRoute.About)
                            }
                        },
                        onOpenScripts = {
                            if (navController.backStack.lastOrNull() == SoraRoute.Home) {
                                navController.push(SoraRoute.Scripts)
                            }
                        },
                        onOpenTheme = {
                            if (navController.backStack.lastOrNull() == SoraRoute.Home) {
                                navController.push(SoraRoute.Theme)
                            }
                        },
                    )
                }
                entry<SoraRoute.Browser>(swipeDismiss = entrySwipe) {
                    SoraTheme(colorMode = state.settings.colorMode, smoothCorners = state.settings.smoothCorners) {
                        BrowserScreen(
                            controller = browserController,
                            onBack = {
                                if (navController.backStack.lastOrNull() == SoraRoute.Browser) {
                                    navController.pop()
                                }
                            },
                        )
                    }
                }
                entry<SoraRoute.About>(swipeDismiss = entrySwipe) {
                    SoraTheme(colorMode = state.settings.colorMode, smoothCorners = state.settings.smoothCorners) {
                        AboutScreen(
                            blurEnabled = blurActive,
                            active = navController.backStack.lastOrNull() == SoraRoute.About,
                            bottomPadding = secondaryBottomPadding,
                            onBack = {
                                if (navController.backStack.lastOrNull() == SoraRoute.About) {
                                    navController.pop()
                                }
                            },
                            onOpenUrl = openInBrowser,
                        )
                    }
                }
                entry<SoraRoute.Scripts>(swipeDismiss = entrySwipe) {
                    SoraTheme(colorMode = state.settings.colorMode, smoothCorners = state.settings.smoothCorners) {
                        ScriptsScreen(
                            scripts = state.scripts,
                            autoRun = state.settings.autoRunUserScripts,
                            blurEnabled = blurActive,
                            bottomPadding = secondaryBottomPadding,
                            onBack = {
                                if (navController.backStack.lastOrNull() == SoraRoute.Scripts) {
                                    navController.pop()
                                }
                            },
                            onImport = viewModel::importUserScript,
                            onSetEnabled = viewModel::setUserScriptEnabled,
                            onDelete = viewModel::deleteUserScript,
                            onUpdateSource = viewModel::updateUserScriptSource,
                        )
                    }
                }
                entry<SoraRoute.Theme>(swipeDismiss = entrySwipe) {
                    SoraTheme(colorMode = state.settings.colorMode, smoothCorners = state.settings.smoothCorners) {
                        ThemeSettingsScreen(
                            colorMode = state.settings.colorMode,
                            blurEnabled = state.settings.blurEnabled,
                            uiScale = state.settings.uiScale,
                            predictiveBackEnabled = state.settings.predictiveBackEnabled,
                            swipeBackEnabled = state.settings.swipeBackEnabled,
                            bottomPadding = secondaryBottomPadding,
                            onBack = {
                                if (navController.backStack.lastOrNull() == SoraRoute.Theme) {
                                    navController.pop()
                                }
                            },
                            onSetColorMode = viewModel::setColorMode,
                            onSetBlurEnabled = viewModel::setBlurEnabled,
                            onSetUiScale = viewModel::setUiScale,
                            onSetPredictiveBackEnabled = viewModel::setPredictiveBackEnabled,
                            onSetSwipeBackEnabled = viewModel::setSwipeBackEnabled,
                        )
                    }
                }
            }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        if (::browserController.isInitialized) browserController.persistTabsNow()
    }

    @Suppress("PrivateApi")
    private fun setPredictiveBackEnabled(enabled: Boolean) {
        runCatching {
            val method = ApplicationInfo::class.java.getDeclaredMethod(
                "setEnableOnBackInvokedCallback",
                Boolean::class.javaPrimitiveType,
            )
            method.isAccessible = true
            method.invoke(applicationInfo, enabled)
        }
    }

    @Suppress("DEPRECATION")
    private fun recreateWithoutTransition() {
        overridePendingTransition(0, 0)
        recreate()
        overridePendingTransition(0, 0)
    }

    override fun onDestroy() {
        if (::browserController.isInitialized && isFinishing) {
            browserController.destroy()
        }
        super.onDestroy()
    }
}
