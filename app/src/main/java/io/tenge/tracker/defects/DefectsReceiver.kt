package io.tenge.tracker.defects

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import io.tenge.tracker.BuildConfig
import io.tenge.tracker.settings.SettingsStore

/**
 * Позволяет автотестам включать заложенные дефекты без пересборки приложения:
 *
 * ```
 * adb shell am broadcast -a io.tenge.SET_DEFECTS --es codes M01,M06
 * adb shell am broadcast -a io.tenge.SET_DEFECTS --es codes off
 * ```
 *
 * Работает только в debug-сборке: в release приёмник немедленно выходит.
 */
class DefectsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (!BuildConfig.DEBUG) {
            Log.w(TAG, "Переключение дефектов недоступно в release-сборке")
            return
        }
        if (intent.action != ACTION) return

        val codes = intent.getStringExtra(EXTRA_CODES).orEmpty()
        Defects.codes = Defects.parse(codes)
        SettingsStore(context).defectCodes = codes

        Log.i(TAG, "Активные дефекты: " + Defects.describe())
    }

    companion object {
        const val ACTION = "io.tenge.SET_DEFECTS"
        const val EXTRA_CODES = "codes"
        private const val TAG = "TengeDefects"
    }
}
