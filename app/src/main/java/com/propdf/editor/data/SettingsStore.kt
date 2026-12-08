package com.propdf.editor.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppThemeMode {
    LIGHT, DARK, SEPIA
}

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("pro_pdf_settings", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        AppThemeMode.entries.getOrElse(prefs.getInt(KEY_THEME, 0)) { AppThemeMode.LIGHT }
    )
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _backendUrl = MutableStateFlow(prefs.getString(KEY_BACKEND_URL, "") ?: "")
    val backendUrl: StateFlow<String> = _backendUrl.asStateFlow()

    private val _useBackendForHeavyTasks = MutableStateFlow(prefs.getBoolean(KEY_USE_BACKEND, false))
    val useBackendForHeavyTasks: StateFlow<Boolean> = _useBackendForHeavyTasks.asStateFlow()

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putInt(KEY_THEME, mode.ordinal).apply()
        _themeMode.value = mode
    }

    fun setBackendUrl(url: String) {
        val cleaned = url.trim().trimEnd('/')
        prefs.edit().putString(KEY_BACKEND_URL, cleaned).apply()
        _backendUrl.value = cleaned
    }

    fun setUseBackendForHeavyTasks(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_USE_BACKEND, enabled).apply()
        _useBackendForHeavyTasks.value = enabled
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_BACKEND_URL = "backend_url"
        private const val KEY_USE_BACKEND = "use_backend"
    }
}
