package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface EoLocalDao {
    // Events
    @Query("SELECT * FROM cached_events ORDER BY updatedAtMillis DESC")
    fun observeEvents(): Flow<List<CachedEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvents(events: List<CachedEventEntity>)

    @Query("DELETE FROM cached_events")
    suspend fun clearEvents()

    // Tasks
    @Query("SELECT * FROM cached_tasks ORDER BY updatedAtMillis DESC")
    fun observeAllTasks(): Flow<List<CachedTaskEntity>>

    @Query("SELECT * FROM cached_tasks WHERE eventId = :eventId ORDER BY updatedAtMillis DESC")
    fun observeTasksForEvent(eventId: String): Flow<List<CachedTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTasks(tasks: List<CachedTaskEntity>)

    @Query("DELETE FROM cached_tasks WHERE eventId = :eventId")
    suspend fun clearTasksForEvent(eventId: String)

    // Rundown
    @Query("SELECT * FROM cached_rundown WHERE eventId = :eventId ORDER BY sequence ASC, startMinutes ASC")
    fun observeRundownForEvent(eventId: String): Flow<List<CachedRundownEntity>>

    @Query("SELECT * FROM cached_rundown WHERE status = 'DELAYED' OR status = 'IN_PROGRESS'")
    fun observeActiveOrDelayedRundown(): Flow<List<CachedRundownEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRundownItems(items: List<CachedRundownEntity>)

    @Query("DELETE FROM cached_rundown WHERE eventId = :eventId")
    suspend fun clearRundownForEvent(eventId: String)

    // Transactions
    @Query("SELECT * FROM cached_transactions ORDER BY updatedAtMillis DESC")
    fun observeAllTransactions(): Flow<List<CachedTransactionEntity>>

    @Query("SELECT * FROM cached_transactions WHERE eventId = :eventId ORDER BY updatedAtMillis DESC")
    fun observeTransactionsForEvent(eventId: String): Flow<List<CachedTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(items: List<CachedTransactionEntity>)

    @Query("DELETE FROM cached_transactions WHERE eventId = :eventId")
    suspend fun clearTransactionsForEvent(eventId: String)

    // Pending Sync Queue
    @Query("SELECT * FROM pending_sync_queue ORDER BY createdAtMillis ASC")
    fun observePendingSyncs(): Flow<List<PendingSyncEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueuePendingSync(item: PendingSyncEntity)

    @Query("DELETE FROM pending_sync_queue WHERE entityId = :entityId")
    suspend fun clearPendingSyncForEntity(entityId: String)

    @Query("DELETE FROM pending_sync_queue")
    suspend fun clearAllPendingSyncs()
}
