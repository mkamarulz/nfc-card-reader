package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanRecordDao {

    @Query("SELECT * FROM scan_history ORDER BY timestampMs DESC")
    fun observeAll(): Flow<List<ScanRecordEntity>>

    @Query(
        """
        SELECT * FROM scan_history
        WHERE customName LIKE '%' || :query || '%'
           OR note LIKE '%' || :query || '%'
           OR uidHex LIKE '%' || :query || '%'
           OR uidDecimal LIKE '%' || :query || '%'
           OR tagType LIKE '%' || :query || '%'
           OR technologiesCsv LIKE '%' || :query || '%'
        ORDER BY timestampMs DESC
        """
    )
    fun search(query: String): Flow<List<ScanRecordEntity>>

    @Query("SELECT * FROM scan_history WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScanRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ScanRecordEntity): Long

    @Query("UPDATE scan_history SET customName = :name, note = :note WHERE id = :id")
    suspend fun updateMetadata(id: Long, name: String, note: String)

    @Query("DELETE FROM scan_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM scan_history")
    suspend fun deleteAll()
}
