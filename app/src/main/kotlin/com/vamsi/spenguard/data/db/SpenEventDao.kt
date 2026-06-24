package com.vamsi.spenguard.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SpenEventDao {

    @Query("SELECT * FROM spen_events ORDER BY removedAt DESC")
    fun getAllEvents(): Flow<List<SpenEvent>>

    @Query("SELECT * FROM spen_events ORDER BY removedAt DESC LIMIT :limit")
    fun getRecentEvents(limit: Int = 5): Flow<List<SpenEvent>>

    @Query("""
        SELECT * FROM spen_events
        WHERE returnedAt IS NULL AND manuallyDismissed = 0
        ORDER BY removedAt DESC LIMIT 1
    """)
    fun getActiveEvent(): Flow<SpenEvent?>

    @Query("SELECT * FROM spen_events WHERE id = :id")
    suspend fun getById(id: Long): SpenEvent?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: SpenEvent): Long

    @Update
    suspend fun update(event: SpenEvent)

    @Query("UPDATE spen_events SET returnedAt = :ts WHERE id = :id")
    suspend fun markReturned(id: Long, ts: Long)

    @Query("UPDATE spen_events SET manuallyDismissed = 1 WHERE id = :id")
    suspend fun markDismissed(id: Long)

    @Query("UPDATE spen_events SET alertFired = 1 WHERE id = :id")
    suspend fun markAlertFired(id: Long)

    @Query("DELETE FROM spen_events WHERE removedAt < :cutoffMillis AND (returnedAt IS NOT NULL OR manuallyDismissed = 1)")
    suspend fun pruneOlderThan(cutoffMillis: Long)

    @Query("SELECT COUNT(*) FROM spen_events")
    suspend fun count(): Int
}
