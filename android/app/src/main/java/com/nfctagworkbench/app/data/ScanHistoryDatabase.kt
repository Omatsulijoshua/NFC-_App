package com.nfctagworkbench.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.nfctagworkbench.diagnostic.DiagnosticReport
import com.nfctagworkbench.diagnostic.DiagnosticReportSerializer

data class HistoryRecordEntry(
    val scanId: String,
    val capturedAtUtc: String,
    val operationMode: String,
    val uidMasked: String,
    val userLabel: String?,
    val ndefRecordCount: Int,
    val summary: String,
    val report: DiagnosticReport
)

class ScanHistoryDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_SCANS (
                scan_id TEXT PRIMARY KEY,
                captured_at_utc TEXT NOT NULL,
                operation_mode TEXT NOT NULL,
                uid_masked TEXT NOT NULL,
                user_label TEXT,
                ndef_record_count INTEGER NOT NULL,
                summary TEXT NOT NULL,
                report_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_scans_captured_at ON $TABLE_SCANS(captured_at_utc DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Initial v1 schema; future upgrades will use non-destructive ALTER statements.
    }

    fun saveReport(report: DiagnosticReport) {
        val serialized = DiagnosticReportSerializer.serialize(report)
        val values = ContentValues().apply {
            put("scan_id", report.scanId)
            put("captured_at_utc", report.capturedAtUtc)
            put("operation_mode", report.authorizationContext.mode)
            put("uid_masked", report.card.uidMasked ?: "N/A")
            put("user_label", report.card.userCardLabel)
            put("ndef_record_count", report.ndef.records.size)
            put("summary", report.compatibilityAssessment.summary)
            put("report_json", serialized)
        }
        writableDatabase.insertWithOnConflict(TABLE_SCANS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun updateUserLabel(scanId: String, newLabel: String?): DiagnosticReport? {
        val existing = getById(scanId) ?: return null
        val sanitized = newLabel?.trim()?.take(120)?.ifEmpty { null }
        val updatedReport = existing.report.copy(
            card = existing.report.card.copy(userCardLabel = sanitized)
        )
        saveReport(updatedReport)
        return updatedReport
    }

    fun getById(scanId: String): HistoryRecordEntry? {
        readableDatabase.query(
            TABLE_SCANS,
            null,
            "scan_id = ?",
            arrayOf(scanId),
            null,
            null,
            null
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            return readRow(cursor)
        }
    }

    fun listAll(): List<HistoryRecordEntry> {
        val result = mutableListOf<HistoryRecordEntry>()
        readableDatabase.query(
            TABLE_SCANS,
            null,
            null,
            null,
            null,
            null,
            "captured_at_utc DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                readRow(cursor)?.let { result += it }
            }
        }
        return result
    }

    fun deleteById(scanId: String) {
        writableDatabase.delete(TABLE_SCANS, "scan_id = ?", arrayOf(scanId))
    }

    fun clearAll() {
        writableDatabase.delete(TABLE_SCANS, null, null)
    }

    private fun readRow(cursor: android.database.Cursor): HistoryRecordEntry? {
        val json = cursor.getString(cursor.getColumnIndexOrThrow("report_json"))
        val report = runCatching { DiagnosticReportSerializer.deserialize(json) }.getOrNull() ?: return null
        return HistoryRecordEntry(
            scanId = cursor.getString(cursor.getColumnIndexOrThrow("scan_id")),
            capturedAtUtc = cursor.getString(cursor.getColumnIndexOrThrow("captured_at_utc")),
            operationMode = cursor.getString(cursor.getColumnIndexOrThrow("operation_mode")),
            uidMasked = cursor.getString(cursor.getColumnIndexOrThrow("uid_masked")),
            userLabel = cursor.getString(cursor.getColumnIndexOrThrow("user_label")),
            ndefRecordCount = cursor.getInt(cursor.getColumnIndexOrThrow("ndef_record_count")),
            summary = cursor.getString(cursor.getColumnIndexOrThrow("summary")),
            report = report
        )
    }

    companion object {
        private const val DB_NAME = "nfc_tag_workbench.db"
        private const val DB_VERSION = 1
        private const val TABLE_SCANS = "scan_history"
    }
}
