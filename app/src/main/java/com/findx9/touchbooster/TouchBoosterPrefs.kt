package com.findx9.touchbooster

import android.content.Context

data class HbpTuningConfig(
    val smooth: Int = DEFAULT_SMOOTH,
    val sensitive: Int = DEFAULT_SENSITIVE,
    val keepAliveIntervalSec: Int = DEFAULT_INTERVAL_SEC
) {
    companion object {
        const val MIN_SMOOTH = 0
        const val MAX_SMOOTH = 5
        const val DEFAULT_SMOOTH = 0

        const val MIN_SENSITIVE = 1
        const val MAX_SENSITIVE = 20
        const val DEFAULT_SENSITIVE = 17

        const val DEFAULT_INTERVAL_SEC = 4
        val ALLOWED_INTERVALS_SEC = listOf(2, 4, 8)
    }
}

/**
 * จัดเก็บการตั้งค่าทั้งหมดของผู้ใช้แบบถาวรด้วย SharedPreferences
 */
object TouchBoosterPrefs {
    private const val PREF_NAME = "touch_booster_prefs"
    private const val KEY_SMOOTH = "smooth_level"
    private const val KEY_SENSITIVE = "sensitive_level"
    private const val KEY_INTERVAL_SEC = "keep_alive_interval_sec"
    private const val KEY_KEEP_ALIVE_ENABLED = "keep_alive_enabled"
    private const val KEY_BOOT_AUTO_START = "boot_auto_start"
    private const val KEY_BOOT_AUTO_START_PRO = "boot_auto_start_pro_tweaks"
    private const val KEY_LAST_COMMAND_ID = "last_active_command_id"
    private const val KEY_ENABLED_PRO_TWEAKS = "enabled_pro_tweaks"
    private const val KEY_DARK_GLASS_THEME = "dark_glass_theme"
    private const val KEY_LANGUAGE = "app_language"
    private const val KEY_OVERLAY_X = "overlay_x"
    private const val KEY_OVERLAY_Y = "overlay_y"
    private const val KEY_PRO_UNLOCKED_UNTIL_MS = "pro_tweaks_unlocked_until_ms"

    const val PRO_UNLOCK_DURATION_MS = 24L * 60L * 60L * 1000L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun loadTuning(context: Context): HbpTuningConfig {
        val p = prefs(context)
        val smooth = p.getInt(KEY_SMOOTH, HbpTuningConfig.DEFAULT_SMOOTH)
            .coerceIn(HbpTuningConfig.MIN_SMOOTH, HbpTuningConfig.MAX_SMOOTH)
        val sensitive = p.getInt(KEY_SENSITIVE, HbpTuningConfig.DEFAULT_SENSITIVE)
            .coerceIn(HbpTuningConfig.MIN_SENSITIVE, HbpTuningConfig.MAX_SENSITIVE)
        val rawInterval = p.getInt(KEY_INTERVAL_SEC, HbpTuningConfig.DEFAULT_INTERVAL_SEC)
        val interval = if (rawInterval in HbpTuningConfig.ALLOWED_INTERVALS_SEC) {
            rawInterval
        } else {
            HbpTuningConfig.DEFAULT_INTERVAL_SEC
        }
        return HbpTuningConfig(
            smooth = smooth,
            sensitive = sensitive,
            keepAliveIntervalSec = interval
        )
    }

    fun saveTuning(context: Context, tuning: HbpTuningConfig) {
        prefs(context).edit()
            .putInt(KEY_SMOOTH, tuning.smooth)
            .putInt(KEY_SENSITIVE, tuning.sensitive)
            .putInt(KEY_INTERVAL_SEC, tuning.keepAliveIntervalSec)
            .apply()
    }

    fun isDarkGlassTheme(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DARK_GLASS_THEME, false)

    fun setDarkGlassTheme(context: Context, dark: Boolean) {
        prefs(context).edit().putBoolean(KEY_DARK_GLASS_THEME, dark).apply()
    }

    fun getLanguage(context: Context): AppLanguage =
        AppLanguage.fromCode(prefs(context).getString(KEY_LANGUAGE, AppLanguage.TH.code))

    fun setLanguage(context: Context, language: AppLanguage) {
        prefs(context).edit().putString(KEY_LANGUAGE, language.code).apply()
    }

    fun isKeepAliveEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_KEEP_ALIVE_ENABLED, true)

    fun setKeepAliveEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_KEEP_ALIVE_ENABLED, enabled).apply()
    }

    fun isBootAutoStartEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BOOT_AUTO_START, false)

    fun setBootAutoStartEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BOOT_AUTO_START, enabled).apply()
    }

    fun isBootAutoStartProTweaksEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BOOT_AUTO_START_PRO, false)

    fun setBootAutoStartProTweaksEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BOOT_AUTO_START_PRO, enabled).apply()
    }

    fun getLastActiveCommandId(context: Context): String? =
        prefs(context).getString(KEY_LAST_COMMAND_ID, null)

    fun setLastActiveCommandId(context: Context, commandId: String?) {
        prefs(context).edit().apply {
            if (commandId == null) remove(KEY_LAST_COMMAND_ID) else putString(KEY_LAST_COMMAND_ID, commandId)
        }.apply()
    }

    fun getEnabledProTweakIds(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_ENABLED_PRO_TWEAKS, emptySet())?.toSet() ?: emptySet()

    fun setEnabledProTweakIds(context: Context, ids: Set<String>) {
        prefs(context).edit().putStringSet(KEY_ENABLED_PRO_TWEAKS, ids.toSet()).apply()
    }

    fun getOverlayPosition(context: Context): Pair<Int, Int> {
        val p = prefs(context)
        return p.getInt(KEY_OVERLAY_X, 24) to p.getInt(KEY_OVERLAY_Y, 96)
    }

    fun saveOverlayPosition(context: Context, x: Int, y: Int) {
        prefs(context).edit()
            .putInt(KEY_OVERLAY_X, x)
            .putInt(KEY_OVERLAY_Y, y)
            .apply()
    }

    fun getProUnlockedUntilMs(context: Context): Long =
        prefs(context).getLong(KEY_PRO_UNLOCKED_UNTIL_MS, 0L)

    fun isProTweaksUnlocked(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean =
        getProUnlockedUntilMs(context) > nowMs

    fun isProUnlocked(context: Context): Boolean = isProTweaksUnlocked(context)

    fun unlockProTweaksFor24Hours(context: Context, nowMs: Long = System.currentTimeMillis()): Long {
        val unlockedUntil = nowMs + PRO_UNLOCK_DURATION_MS
        prefs(context).edit()
            .putLong(KEY_PRO_UNLOCKED_UNTIL_MS, unlockedUntil)
            .apply()
        return unlockedUntil
    }

    fun clearProTweaksUnlock(context: Context) {
        prefs(context).edit().remove(KEY_PRO_UNLOCKED_UNTIL_MS).apply()
    }
}
