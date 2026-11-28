package com.nfcbusinspector.ui.util

import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Safely launches Android system NFC settings (with fallbacks to Wireless/General settings)
 * using only public Android framework intents.
 */
object NfcSettingsLauncher {

    fun openNfcSettings(context: Context): Boolean {
        val candidateActions = listOf(
            Settings.ACTION_NFC_SETTINGS,
            Settings.ACTION_WIRELESS_SETTINGS,
            Settings.ACTION_SETTINGS
        )

        for (action in candidateActions) {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (started) return true
        }
        return false
    }
}
