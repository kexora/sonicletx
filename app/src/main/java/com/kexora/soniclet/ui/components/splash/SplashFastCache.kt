package com.kexora.soniclet.ui.components.splash

import android.content.Context
import android.content.res.Configuration
import com.kexora.soniclet.easteregg.MuhLoveRegistry
import com.kexora.soniclet.easteregg.SpecialDateEntry
import com.kexora.soniclet.player.AppTheme
import java.util.Calendar

data class SplashFastSnapshot(
    val isSpecialModeEnabled: Boolean,
    val activeSpecialDate: SpecialDateEntry?,
    val appTheme: AppTheme,
    val isDarkTheme: Boolean,
    val accentColor: Long
)

/**
 * Synchronous SharedPreferences fast cache ("soniclet_splash_fast_cache") read inside
 * MainActivity.onCreate() BEFORE setContent { ... } so the exact 3-tier splash screen
 * (Standard / Special Mode / Special Date) renders on Frame 0 with zero async delay.
 */
object SplashFastCache {
    private const val PREFS_NAME = "soniclet_splash_fast_cache"
    private const val LEGACY_PREFS_NAME = "soniclet_prefs"
    private const val LEGACY_ALT_PREFS_NAME = "soniclet_preferences"

    private const val KEY_SEEDED = "cache_seeded"
    private const val KEY_SPECIAL_MODE = "isSpecialModeEnabled"
    private const val KEY_ACTIVE_DATE_ID = "activeSpecialDateId"
    private const val KEY_ACTIVE_DATE_TITLE = "activeSpecialDateTitle"
    private const val KEY_ACTIVE_DATE_MESSAGE = "activeSpecialDateMessage"
    private const val KEY_ACTIVE_DATE_DAY = "activeSpecialDateDay"
    private const val KEY_ACTIVE_DATE_MONTH = "activeSpecialDateMonth"
    private const val KEY_APP_THEME = "appTheme"
    private const val KEY_IS_DARK_THEME = "isDarkTheme"
    private const val KEY_ACCENT_COLOR = "accentColor"

    private const val DEFAULT_ACCENT_COLOR = 0xFF1DB954L

    fun readSnapshot(context: Context): SplashFastSnapshot {
        val appContext = context.applicationContext
        val cache = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!cache.getBoolean(KEY_SEEDED, false)) {
            seedFromLegacyPrefs(appContext)
        }

        val isSpecialMode = cache.getBoolean(KEY_SPECIAL_MODE, false)
        val themeName = cache.getString(KEY_APP_THEME, AppTheme.DARK.name) ?: AppTheme.DARK.name
        val appTheme = runCatching { AppTheme.valueOf(themeName) }.getOrDefault(AppTheme.DARK)
        val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val isDark = when (appTheme) {
            AppTheme.DARK -> true
            AppTheme.LIGHT -> false
            AppTheme.SYSTEM -> systemDark
        }
        val accentColor = cache.getLong(KEY_ACCENT_COLOR, DEFAULT_ACCENT_COLOR)

        val activeSpecialDate = if (isSpecialMode) {
            resolveTodaySpecialDateFast(appContext, cache)
        } else {
            null
        }

        return SplashFastSnapshot(
            isSpecialModeEnabled = isSpecialMode,
            activeSpecialDate = activeSpecialDate,
            appTheme = appTheme,
            isDarkTheme = isDark,
            accentColor = accentColor
        )
    }

    private fun resolveTodaySpecialDateFast(
        context: Context,
        cache: android.content.SharedPreferences
    ): SpecialDateEntry? {
        val cal = Calendar.getInstance()
        val todayDay = cal.get(Calendar.DAY_OF_MONTH)
        val todayMonth = cal.get(Calendar.MONTH) + 1

        val cachedDay = cache.getInt(KEY_ACTIVE_DATE_DAY, -1)
        val cachedMonth = cache.getInt(KEY_ACTIVE_DATE_MONTH, -1)
        val cachedTitle = cache.getString(KEY_ACTIVE_DATE_TITLE, "").orEmpty()

        if (cachedDay == todayDay && cachedMonth == todayMonth && cachedTitle.isNotBlank()) {
            return SpecialDateEntry(
                id = cache.getString(KEY_ACTIVE_DATE_ID, "cached_special_date").orEmpty(),
                title = cachedTitle,
                message = cache.getString(KEY_ACTIVE_DATE_MESSAGE, "").orEmpty(),
                day = cachedDay,
                month = cachedMonth,
                isEnabled = true
            )
        }

        // Day rolled over or cache had no active date for today: check registry synchronously
        val entries = MuhLoveRegistry.loadSpecialDateEntries(context)
        val matched = MuhLoveRegistry.getTodayMatchedSpecialDateEntry(entries, cal)
        writeActiveSpecialDate(cache.edit(), matched).apply()
        return matched
    }

    private fun seedFromLegacyPrefs(context: Context) {
        val legacy = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        val legacyAlt = context.getSharedPreferences(LEGACY_ALT_PREFS_NAME, Context.MODE_PRIVATE)
        val isSpecial = legacy.getBoolean("setting_moh_mode_activated", false) ||
            legacyAlt.getBoolean("setting_moh_mode_activated", false)
        val themeName = legacy.getString("setting_app_theme", AppTheme.DARK.name) ?: AppTheme.DARK.name
        val accentColor = legacy.getLong("setting_accent_color", DEFAULT_ACCENT_COLOR)
        val entries = MuhLoveRegistry.loadSpecialDateEntries(context)
        val matched = if (isSpecial) {
            MuhLoveRegistry.getTodayMatchedSpecialDateEntry(entries, Calendar.getInstance())
        } else {
            null
        }

        val cache = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = cache.edit()
            .putBoolean(KEY_SEEDED, true)
            .putBoolean(KEY_SPECIAL_MODE, isSpecial)
            .putString(KEY_APP_THEME, themeName)
            .putBoolean(KEY_IS_DARK_THEME, themeName != AppTheme.LIGHT.name)
            .putLong(KEY_ACCENT_COLOR, accentColor)
        writeActiveSpecialDate(editor, matched).apply()
    }

    fun updateSpecialMode(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        val cache = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val matched = if (enabled) {
            val entries = MuhLoveRegistry.loadSpecialDateEntries(appContext)
            MuhLoveRegistry.getTodayMatchedSpecialDateEntry(entries, Calendar.getInstance())
        } else {
            null
        }
        val editor = cache.edit()
            .putBoolean(KEY_SEEDED, true)
            .putBoolean(KEY_SPECIAL_MODE, enabled)
        writeActiveSpecialDate(editor, matched).apply()
    }

    fun updateSpecialDates(context: Context, entries: List<SpecialDateEntry>) {
        val appContext = context.applicationContext
        val cache = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val matched = MuhLoveRegistry.getTodayMatchedSpecialDateEntry(entries, Calendar.getInstance())
        val editor = cache.edit().putBoolean(KEY_SEEDED, true)
        writeActiveSpecialDate(editor, matched).apply()
    }

    fun updateAppTheme(context: Context, themeName: String) {
        val appContext = context.applicationContext
        val cache = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val systemDark = (appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val isDark = when (themeName) {
            AppTheme.DARK.name -> true
            AppTheme.LIGHT.name -> false
            else -> systemDark
        }
        cache.edit()
            .putBoolean(KEY_SEEDED, true)
            .putString(KEY_APP_THEME, themeName)
            .putBoolean(KEY_IS_DARK_THEME, isDark)
            .apply()
    }

    fun updateAccentColor(context: Context, accentColor: Long) {
        val appContext = context.applicationContext
        val cache = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        cache.edit()
            .putBoolean(KEY_SEEDED, true)
            .putLong(KEY_ACCENT_COLOR, accentColor)
            .apply()
    }

    private fun writeActiveSpecialDate(
        editor: android.content.SharedPreferences.Editor,
        entry: SpecialDateEntry?
    ): android.content.SharedPreferences.Editor {
        if (entry != null) {
            editor
                .putString(KEY_ACTIVE_DATE_ID, entry.id)
                .putString(KEY_ACTIVE_DATE_TITLE, entry.title)
                .putString(KEY_ACTIVE_DATE_MESSAGE, entry.message)
                .putInt(KEY_ACTIVE_DATE_DAY, entry.day)
                .putInt(KEY_ACTIVE_DATE_MONTH, entry.month)
        } else {
            editor
                .remove(KEY_ACTIVE_DATE_ID)
                .remove(KEY_ACTIVE_DATE_TITLE)
                .remove(KEY_ACTIVE_DATE_MESSAGE)
                .remove(KEY_ACTIVE_DATE_DAY)
                .remove(KEY_ACTIVE_DATE_MONTH)
        }
        return editor
    }
}
