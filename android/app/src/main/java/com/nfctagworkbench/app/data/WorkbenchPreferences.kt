package com.nfctagworkbench.app.data

import android.content.Context

data class WorkbenchSettings(
    val maskUidByDefault: Boolean = true,
    val autoSaveHistory: Boolean = true
)

class WorkbenchPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("nfc_tag_workbench_prefs", Context.MODE_PRIVATE)

    fun load(): WorkbenchSettings = WorkbenchSettings(
        maskUidByDefault = prefs.getBoolean(KEY_MASK_UID, true),
        autoSaveHistory = prefs.getBoolean(KEY_AUTO_SAVE, true)
    )

    fun setMaskUidByDefault(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MASK_UID, enabled).apply()
    }

    fun setAutoSaveHistory(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SAVE, enabled).apply()
    }

    companion object {
        private const val KEY_MASK_UID = "mask_uid_by_default"
        private const val KEY_AUTO_SAVE = "auto_save_history"
    }
}
