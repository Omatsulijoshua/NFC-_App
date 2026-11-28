package com.nfcbusinspector.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scan_records")
data class ScanRecordEntity(
    @PrimaryKey
    val scanId: String,
    val timestampMillis: Long,
    val maskedUid: String,
    val rawUidOptInOnly: String?,
    val uidByteCount: Int,
    val isLikelyRandomUid: Boolean,
    val technologiesPipeSeparated: String,
    val publicMetadataJson: String,
    val ndefRecordsJson: String,
    val outcomeStatusName: String,
    val authorizationNotesJson: String,
    val unknownNotesJson: String,
    val errorDetails: String?
)
