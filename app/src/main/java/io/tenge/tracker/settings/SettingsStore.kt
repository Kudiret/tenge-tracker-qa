package io.tenge.tracker.settings

import android.content.Context
import android.content.SharedPreferences

/** Пользовательские настройки и служебный флаг заложенных дефектов. */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    /** REQ-M010: месячный лимит в тиынах; 0 — лимит не задан. */
    var monthlyLimitTiyin: Long
        get() = prefs.getLong(KEY_LIMIT, 0L)
        set(value) = prefs.edit().putLong(KEY_LIMIT, value.coerceAtLeast(0L)).apply()

    /** Строка вида "M01,M06" либо пусто. Только для debug-сборки. */
    var defectCodes: String
        get() = prefs.getString(KEY_DEFECTS, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_DEFECTS, value).apply()

    fun clear() = prefs.edit().clear().apply()

    companion object {
        const val NAME = "tenge_settings"
        private const val KEY_LIMIT = "monthly_limit_tiyin"
        private const val KEY_DEFECTS = "defect_codes"
    }
}
