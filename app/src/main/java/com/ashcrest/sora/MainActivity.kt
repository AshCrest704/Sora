package com.ashcrest.sora

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashcrest.sora.app.SoraApp
import com.ashcrest.sora.app.SoraViewModel
import com.ashcrest.sora.browser.BrowserController
import com.ashcrest.sora.browser.BrowserScreen

class MainActivity : ComponentActivity() {

    private val viewModel: SoraViewModel by viewModels()
    private lateinit var browserController: BrowserController
    private var browserOpen by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        browserController = BrowserController(application as SoraApplication)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(state.settings) {
                if (state.settingsLoaded) browserController.updateSettings(state.settings)
            }
            LaunchedEffect(state.settingsLoaded) {
                if (state.settingsLoaded) {
                    browserController.restoreTabsIfNeeded(state.settings.restoreTabsOnLaunch)
                }
            }

            if (browserOpen) {
                BrowserScreen(
                    controller = browserController,
                    onBack = { browserOpen = false },
                )
            } else {
                SoraApp(
                    state = state,
                    viewModel = viewModel,
                    onOpenUrl = { url ->
                        browserController.openTab(url = url)
                        browserOpen = true
                    },
                    onClearWebsiteData = {
                        browserController.clearBrowsingData { result -> viewModel.showMessage(result) }
                    },
                )
            }
        }
    }

    override fun onPause() {
        super.onPause()
        if (::browserController.isInitialized) browserController.persistTabsNow()
    }

    override fun onDestroy() {
        if (::browserController.isInitialized && isFinishing) {
            browserController.destroy()
        }
        super.onDestroy()
    }
}