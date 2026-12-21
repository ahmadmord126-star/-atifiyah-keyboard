package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class KeyboardPreferences private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<KeyboardSettings> = _settings.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _settings.value = readSettings()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    private fun readSettings(): KeyboardSettings = KeyboardSettings(
        themeMode = ThemeMode.fromKey(prefs.getString(KEY_THEME, ThemeMode.DARK.storageKey)),
        activeKeyboardId = prefs.getString(KEY_ACTIVE_KB, ATIFIYAH_BUILTIN_ID)
            ?: ATIFIYAH_BUILTIN_ID,
        hapticFeedback = prefs.getBoolean(KEY_HAPTIC, true),
        soundFeedback = prefs.getBoolean(KEY_SOUND, false),
        showKeyPreview = prefs.getBoolean(KEY_PREVIEW, true),
        keyHeightMode = KeyHeightMode.fromKey(
            prefs.getString(KEY_HEIGHT, KeyHeightMode.COMFORTABLE.storageKey)
        ),
        defaultAnalysisMode = AnalysisMode.fromKey(
            prefs.getString(KEY_ANALYSIS_MODE, AnalysisMode.HYBRID.storageKey)
        )
    )

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.storageKey).apply()
        _settings.value = readSettings()
    }

    fun setActiveKeyboardId(id: String) {
        prefs.edit().putString(KEY_ACTIVE_KB, id).apply()
        _settings.value = readSettings()
    }

    fun setHapticFeedback(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTIC, enabled).apply()
        _settings.value = readSettings()
    }

    fun setSoundFeedback(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND, enabled).apply()
        _settings.value = readSettings()
    }

    fun setShowKeyPreview(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PREVIEW, enabled).apply()
        _settings.value = readSettings()
    }

    fun setKeyHeightMode(mode: KeyHeightMode) {
        prefs.edit().putString(KEY_HEIGHT, mode.storageKey).apply()
        _settings.value = readSettings()
    }

    fun setDefaultAnalysisMode(mode: AnalysisMode) {
        prefs.edit().putString(KEY_ANALYSIS_MODE, mode.storageKey).apply()
        _settings.value = readSettings()
    }

    companion object {
        private const val PREFS_NAME = "atifiyah_keyboard_prefs"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_ACTIVE_KB = "active_keyboard_id"
        private const val KEY_HAPTIC = "haptic_feedback"
        private const val KEY_SOUND = "sound_feedback"
        private const val KEY_PREVIEW = "show_key_preview"
        private const val KEY_HEIGHT = "key_height_mode"
        private const val KEY_ANALYSIS_MODE = "analysis_mode"

        @Volatile
        private var INSTANCE: KeyboardPreferences? = null

        fun getInstance(context: Context): KeyboardPreferences {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: KeyboardPreferences(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
