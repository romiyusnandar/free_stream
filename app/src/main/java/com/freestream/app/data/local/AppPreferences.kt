package com.freestream.app.data.local

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit

enum class AppThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class TitleLanguage(val key: String) {
    JAPANESE("japanese"),
    ENGLISH("english");

    companion object {
        fun fromKey(key: String?): TitleLanguage =
            entries.firstOrNull { it.key == key } ?: JAPANESE
    }
}

object AppPreferences {
    private const val PREFS_NAME = "freestream_settings"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_TITLE_LANGUAGE = "title_language"
    private const val KEY_PIP_ENABLED = "pip_enabled"
    private const val KEY_AUTO_NEXT_ENABLED = "auto_next_enabled"
    private const val KEY_DYNAMIC_COLOR_ENABLED = "dynamic_color_enabled"
    private const val KEY_WARN_CELLULAR_DATA = "warn_cellular_data"

    val themeModeState = mutableStateOf(AppThemeMode.SYSTEM)
    val titleLanguageState = mutableStateOf(TitleLanguage.JAPANESE)
    val pipEnabledState = mutableStateOf(true)
    val autoNextEnabledState = mutableStateOf(true)
    val dynamicColorEnabledState = mutableStateOf(true)
    val warnCellularDataState = mutableStateOf(true)

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        themeModeState.value = AppThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.key))
        titleLanguageState.value = TitleLanguage.fromKey(prefs.getString(KEY_TITLE_LANGUAGE, TitleLanguage.JAPANESE.key))
        pipEnabledState.value = prefs.getBoolean(KEY_PIP_ENABLED, true)
        autoNextEnabledState.value = prefs.getBoolean(KEY_AUTO_NEXT_ENABLED, true)
        dynamicColorEnabledState.value = prefs.getBoolean(KEY_DYNAMIC_COLOR_ENABLED, true)
        warnCellularDataState.value = prefs.getBoolean(KEY_WARN_CELLULAR_DATA, true)
    }

    fun setThemeMode(context: Context, mode: AppThemeMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_THEME_MODE, mode.key)
        }
        themeModeState.value = mode
    }

    fun setTitleLanguage(context: Context, language: TitleLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_TITLE_LANGUAGE, language.key)
        }
        titleLanguageState.value = language
    }

    fun setPipEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putBoolean(KEY_PIP_ENABLED, enabled)
        }
        pipEnabledState.value = enabled
    }

    fun setAutoNextEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putBoolean(KEY_AUTO_NEXT_ENABLED, enabled)
        }
        autoNextEnabledState.value = enabled
    }

    fun setDynamicColorEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putBoolean(KEY_DYNAMIC_COLOR_ENABLED, enabled)
        }
        dynamicColorEnabledState.value = enabled
    }

    fun setWarnCellularData(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putBoolean(KEY_WARN_CELLULAR_DATA, enabled)
        }
        warnCellularDataState.value = enabled
    }
}
