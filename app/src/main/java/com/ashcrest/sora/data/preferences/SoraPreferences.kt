package com.ashcrest.sora.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.soraDataStore: DataStore<Preferences> by preferencesDataStore(name = "sora_settings")

data class SoraSettings(
    val searchEngineId: String = "bing",
    val colorMode: Int = 0,
    val bingWallpaperEnabled: Boolean = false,
    val wallpaperRegion: String = "zh-CN",
    val backgroundImageMode: Int = 0,
    val customBackgroundUri: String = "",
    val autoRunUserScripts: Boolean = true,
    val restoreTabsOnLaunch: Boolean = true,
    val blurEnabled: Boolean = true,
    val javaScriptEnabled: Boolean = true,
    val cookieAcceptEnabled: Boolean = true,
    val thirdPartyCookiesEnabled: Boolean = false,
    val historyEnabled: Boolean = true,
    val defaultStartPage: String = "home",
    val uiScale: Float = 1f,
    val predictiveBackEnabled: Boolean = true,
    val swipeBackEnabled: Boolean = true,
    val monetAccentIndex: Int = 0,
    val monetPaletteStyle: Int = 0,
    val monetColorSpec: Int = 0,
    val monetPureBlack: Boolean = false,
)

class SoraPreferences(private val context: Context) {

    private object Keys {
        val searchEngine = stringPreferencesKey("search_engine")
        val colorMode = intPreferencesKey("color_mode")
        val bingWallpaper = booleanPreferencesKey("bing_wallpaper_enabled")
        val wallpaperRegion = stringPreferencesKey("wallpaper_region")
        val backgroundImageMode = intPreferencesKey("background_image_mode")
        val customBackgroundUri = stringPreferencesKey("custom_background_uri")
        val autoRunScripts = booleanPreferencesKey("auto_run_scripts")
        val restoreTabs = booleanPreferencesKey("restore_tabs")
        val blurEnabled = booleanPreferencesKey("blur_enabled")
        val javaScriptEnabled = booleanPreferencesKey("javascript_enabled")
        val cookieAcceptEnabled = booleanPreferencesKey("cookie_accept_enabled")
        val thirdPartyCookiesEnabled = booleanPreferencesKey("third_party_cookies_enabled")
        val historyEnabled = booleanPreferencesKey("history_enabled")
        val defaultStartPage = stringPreferencesKey("default_start_page")
        val uiScale = floatPreferencesKey("ui_scale")
        val predictiveBack = booleanPreferencesKey("predictive_back_enabled")
        val swipeBack = booleanPreferencesKey("swipe_back_enabled")
        val monetAccentIndex = intPreferencesKey("monet_accent_index")
        val monetPaletteStyle = intPreferencesKey("monet_palette_style")
        val monetColorSpec = intPreferencesKey("monet_color_spec")
        val monetPureBlack = booleanPreferencesKey("monet_pure_black")
    }

    val settings: Flow<SoraSettings> = context.soraDataStore.data.map { prefs ->
        SoraSettings(
            searchEngineId = prefs[Keys.searchEngine] ?: "bing",
            colorMode = prefs[Keys.colorMode] ?: 0,
            bingWallpaperEnabled = prefs[Keys.bingWallpaper] ?: false,
            wallpaperRegion = prefs[Keys.wallpaperRegion] ?: "zh-CN",
            backgroundImageMode = prefs[Keys.backgroundImageMode]
                ?: if (prefs[Keys.bingWallpaper] == true) 1 else 0,
            customBackgroundUri = prefs[Keys.customBackgroundUri] ?: "",
            autoRunUserScripts = prefs[Keys.autoRunScripts] ?: true,
            restoreTabsOnLaunch = prefs[Keys.restoreTabs] ?: true,
            blurEnabled = prefs[Keys.blurEnabled] ?: true,
            javaScriptEnabled = prefs[Keys.javaScriptEnabled] ?: true,
            cookieAcceptEnabled = prefs[Keys.cookieAcceptEnabled] ?: true,
            thirdPartyCookiesEnabled = prefs[Keys.thirdPartyCookiesEnabled] ?: false,
            historyEnabled = prefs[Keys.historyEnabled] ?: true,
            defaultStartPage = prefs[Keys.defaultStartPage] ?: "home",
            uiScale = prefs[Keys.uiScale] ?: 1f,
            predictiveBackEnabled = prefs[Keys.predictiveBack] ?: true,
            swipeBackEnabled = prefs[Keys.swipeBack] ?: true,
            monetAccentIndex = prefs[Keys.monetAccentIndex] ?: 0,
            monetPaletteStyle = prefs[Keys.monetPaletteStyle] ?: 0,
            monetColorSpec = prefs[Keys.monetColorSpec] ?: 0,
            monetPureBlack = prefs[Keys.monetPureBlack] ?: false,
        )
    }

    suspend fun setSearchEngine(id: String) = context.soraDataStore.edit { it[Keys.searchEngine] = id }

    suspend fun setColorMode(mode: Int) = context.soraDataStore.edit { it[Keys.colorMode] = mode }

    suspend fun setUiScale(scale: Float) = context.soraDataStore.edit { it[Keys.uiScale] = scale }

    suspend fun setPredictiveBackEnabled(enabled: Boolean) {
        writePredictiveBackEnabledSync(context, enabled)
        context.soraDataStore.edit { it[Keys.predictiveBack] = enabled }
    }

    suspend fun setSwipeBackEnabled(enabled: Boolean) =
        context.soraDataStore.edit { it[Keys.swipeBack] = enabled }

    suspend fun setMonetAccentIndex(index: Int) =
        context.soraDataStore.edit { it[Keys.monetAccentIndex] = index }

    suspend fun setMonetPaletteStyle(index: Int) =
        context.soraDataStore.edit { it[Keys.monetPaletteStyle] = index }

    suspend fun setMonetColorSpec(index: Int) =
        context.soraDataStore.edit { it[Keys.monetColorSpec] = index }

    suspend fun setMonetPureBlack(enabled: Boolean) =
        context.soraDataStore.edit { it[Keys.monetPureBlack] = enabled }

    suspend fun setBingWallpaperEnabled(enabled: Boolean) =
        context.soraDataStore.edit { it[Keys.bingWallpaper] = enabled }

    suspend fun setWallpaperRegion(region: String) =
        context.soraDataStore.edit { it[Keys.wallpaperRegion] = region }

    suspend fun setBackgroundImageMode(mode: Int) =
        context.soraDataStore.edit { it[Keys.backgroundImageMode] = mode }

    suspend fun setCustomBackgroundUri(uri: String) =
        context.soraDataStore.edit { it[Keys.customBackgroundUri] = uri }

    suspend fun setAutoRunScripts(enabled: Boolean) =
        context.soraDataStore.edit { it[Keys.autoRunScripts] = enabled }

    suspend fun setRestoreTabs(enabled: Boolean) =
        context.soraDataStore.edit { it[Keys.restoreTabs] = enabled }

    suspend fun setBlurEnabled(enabled: Boolean) =
        context.soraDataStore.edit { it[Keys.blurEnabled] = enabled }

    suspend fun setJavaScriptEnabled(enabled: Boolean) =
        context.soraDataStore.edit { it[Keys.javaScriptEnabled] = enabled }

    suspend fun setCookieAcceptEnabled(enabled: Boolean) =
        context.soraDataStore.edit { it[Keys.cookieAcceptEnabled] = enabled }

    suspend fun setThirdPartyCookiesEnabled(enabled: Boolean) =
        context.soraDataStore.edit { it[Keys.thirdPartyCookiesEnabled] = enabled }

    suspend fun setHistoryEnabled(enabled: Boolean) =
        context.soraDataStore.edit { it[Keys.historyEnabled] = enabled }

    suspend fun setDefaultStartPage(page: String) =
        context.soraDataStore.edit { it[Keys.defaultStartPage] = page }

    companion object {
        private const val RUNTIME_PREFS = "sora_runtime"
        private const val KEY_PREDICTIVE_BACK_ENABLED = "predictive_back_enabled"

        fun readPredictiveBackEnabledSync(context: Context): Boolean? =
            context.getSharedPreferences(RUNTIME_PREFS, Context.MODE_PRIVATE)
                .takeIf { it.contains(KEY_PREDICTIVE_BACK_ENABLED) }
                ?.getBoolean(KEY_PREDICTIVE_BACK_ENABLED, true)

        fun writePredictiveBackEnabledSync(context: Context, enabled: Boolean) {
            context.getSharedPreferences(RUNTIME_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_PREDICTIVE_BACK_ENABLED, enabled)
                .apply()
        }
    }
}
