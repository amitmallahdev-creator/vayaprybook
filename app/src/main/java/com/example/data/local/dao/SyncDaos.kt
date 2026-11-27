package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.SyncCollectionStateEntity
import com.example.data.local.entity.SyncOutboxEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncOutboxDao {
    @Query("SELECT COUNT(*) FROM sync_outbox")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE permanentFailure = 1 OR (attempts > 0 AND lastError IS NOT NULL)")
    fun observeFailedCount(): Flow<Int>

    @Query("SELECT * FROM sync_outbox ORDER BY permanentFailure ASC, attempts ASC, changedAt ASC")
    fun observeAll(): Flow<List<SyncOutboxEntity>>

    @Query("SELECT * FROM sync_outbox WHERE permanentFailure = 0 ORDER BY attempts ASC, changedAt ASC LIMIT :limit")
    suspend fun getPendingBatch(limit: Int = 8): List<SyncOutboxEntity>

    @Query("SELECT * FROM sync_outbox")
    suspend fun getAllRaw(): List<SyncOutboxEntity>

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE collection = :collection AND docId = :docId")
    suspend fun countForDoc(collection: String, docId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SyncOutboxEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<SyncOutboxEntity>)

    @Query("DELETE FROM sync_outbox WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("UPDATE sync_outbox SET attempts = :attempts, lastError = :error WHERE id = :id")
    suspend fun markFailed(id: String, attempts: Int, error: String)

    @Query("UPDATE sync_outbox SET attempts = :attempts, lastError = :error, permanentFailure = 1 WHERE id = :id")
    suspend fun markPermanentFailed(id: String, attempts: Int, error: String)

    @Query("UPDATE sync_outbox SET attempts = 0, lastError = NULL, permanentFailure = 0")
    suspend fun resetAllFailures()

    @Query("UPDATE sync_outbox SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM sync_outbox WHERE businessId = :businessId")
    suspend fun clearForBusiness(businessId: String)

    @Query("DELETE FROM sync_outbox")
    suspend fun clearAll()
}

@Dao
interface SyncStateDao {
    @Query("SELECT * FROM sync_collection_state WHERE collection = :collection LIMIT 1")
    suspend fun get(collection: String): SyncCollectionStateEntity?

    @Query("SELECT * FROM sync_collection_state")
    suspend fun getAll(): List<SyncCollectionStateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: SyncCollectionStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(states: List<SyncCollectionStateEntity>)

    @Query("UPDATE sync_collection_state SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM sync_collection_state WHERE businessId = :businessId")
    suspend fun clearForBusiness(businessId: String)

    @Query("DELETE FROM sync_collection_state")
    suspend fun clearAll()
}
