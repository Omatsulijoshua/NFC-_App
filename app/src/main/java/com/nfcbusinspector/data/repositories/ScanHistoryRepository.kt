package com.nfcbusinspector.data.repositories

import com.nfcbusinspector.data.local.db.ScanRecordDao
import com.nfcbusinspector.data.local.db.ScanRecordEntity
import com.nfcbusinspector.nfc.CardScanResult
import com.nfcbusinspector.nfc.ScanOutcomeStatus
import com.nfcbusinspector.nfc.TechnologyCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

interface ScanHistoryRepository {
    fun observeAllScans(): Flow<List<CardScanResult>>
    fun observeRecentScans(limit: Int = 5): Flow<List<CardScanResult>>
    suspend fun getScanById(scanId: String): CardScanResult?
    suspend fun saveScan(result: CardScanResult, persistRawUidForTestTag: Boolean = false)
    suspend fun deleteScan(scanId: String)
    suspend fun clearAllScans()
}

@Singleton
class RoomScanHistoryRepository @Inject constructor(
    private val dao: ScanRecordDao
) : ScanHistoryRepository {

    override fun observeAllScans(): Flow<List<CardScanResult>> {
        return dao.observeAllScans().map { list -> list.map(::toDomain) }
    }

    override fun observeRecentScans(limit: Int): Flow<List<CardScanResult>> {
        return dao.observeRecentScans(limit).map { list -> list.map(::toDomain) }
    }

    override suspend fun getScanById(scanId: String): CardScanResult? {
        return dao.getScanById(scanId)?.let(::toDomain)
    }

    override suspend fun saveScan(result: CardScanResult, persistRawUidForTestTag: Boolean) {
        dao.insertScan(toEntity(result, persistRawUidForTestTag))
    }

    override suspend fun deleteScan(scanId: String) {
        dao.deleteScanById(scanId)
    }

    override suspend fun clearAllScans() {
        dao.clearAllScans()
    }

    private fun toEntity(
        result: CardScanResult,
        persistRawUidForTestTag: Boolean
    ): ScanRecordEntity {
        val metadataObj = JSONObject()
        result.publicMetadata.forEach { (k, v) -> metadataObj.put(k, v) }

        return ScanRecordEntity(
            scanId = result.scanId,
            timestampMillis = result.timestampMillis,
            maskedUid = result.maskedUid,
            rawUidOptInOnly = if (persistRawUidForTestTag) result.rawUidInMemoryOnly else null,
            uidByteCount = result.uidByteCount,
            isLikelyRandomUid = result.isLikelyRandomUid,
            technologiesPipeSeparated = result.detectedTechnologies.joinToString("|") { it.qualifiedName },
            publicMetadataJson = metadataObj.toString(),
            ndefRecordsJson = JSONArray(result.ndefRecordsSummary).toString(),
            outcomeStatusName = result.outcomeStatus.name,
            authorizationNotesJson = JSONArray(result.authorizationRequiredNotes).toString(),
            unknownNotesJson = JSONArray(result.unknownOrUnsupportedNotes).toString(),
            errorDetails = result.errorDetails
        )
    }

    private fun toDomain(entity: ScanRecordEntity): CardScanResult {
        val techNames = entity.technologiesPipeSeparated
            .split("|")
            .filter { it.isNotBlank() }
        val metadataMap = linkedMapOf<String, String>()
        runCatching {
            val obj = JSONObject(entity.publicMetadataJson)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                metadataMap[key] = obj.optString(key, "")
            }
        }

        val outcome = runCatching {
            ScanOutcomeStatus.valueOf(entity.outcomeStatusName)
        }.getOrDefault(ScanOutcomeStatus.TECHNOLOGY_IDENTIFIED_PROTECTED_NOT_INSPECTED)

        return CardScanResult(
            scanId = entity.scanId,
            timestampMillis = entity.timestampMillis,
            maskedUid = entity.maskedUid,
            rawUidInMemoryOnly = entity.rawUidOptInOnly,
            uidByteCount = entity.uidByteCount,
            isLikelyRandomUid = entity.isLikelyRandomUid,
            detectedTechnologies = techNames.map(TechnologyCatalog::describe),
            publicMetadata = metadataMap,
            ndefRecordsSummary = parseJsonStringList(entity.ndefRecordsJson),
            outcomeStatus = outcome,
            authorizationRequiredNotes = parseJsonStringList(entity.authorizationNotesJson),
            unknownOrUnsupportedNotes = parseJsonStringList(entity.unknownNotesJson),
            errorDetails = entity.errorDetails
        )
    }

    private fun parseJsonStringList(json: String): List<String> {
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    add(arr.optString(i))
                }
            }
        }.getOrDefault(emptyList())
    }
}
