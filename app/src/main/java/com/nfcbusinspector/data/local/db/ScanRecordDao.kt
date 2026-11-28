package com.nfcbusinspector.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanRecordDao {

    @Query("SELECT * FROM scan_records ORDER BY timestampMillis DESC")
    fun observeAllScans(): Flow<List<ScanRecordEntity>>

    @Query("SELECT * FROM scan_records ORDER BY timestampMillis DESC LIMIT :limit")
    fun observeRecentScans(limit: Int): Flow<List<ScanRecordEntity>>

    @Query("SELECT * FROM scan_records WHERE scanId = :scanId LIMIT 1")
    suspend fun getScanById(scanId: String): ScanRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScan(entity: ScanRecordEntity)

    @Query("DELETE FROM scan_records WHERE scanId = :scanId")
    suspend fun deleteScanById(scanId: String)

    @Query("DELETE FROM scan_records")
    suspend fun clearAllScans()
}
