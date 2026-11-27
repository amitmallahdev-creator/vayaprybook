package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sync_outbox",
    indices = [
        Index("attempts"),
        Index("createdAt")
    ]
)
data class SyncOutboxEntity(
    @PrimaryKey val id: String, // "$collection:$docId" so offline edits to same doc coalesce
    val collection: String,
    val docId: String,
    val operation: String, // "UPSERT" or "DELETE"
    val payload: String,   // Serialized JSON payload
    val createdAt: Long = System.currentTimeMillis(),
    val changedAt: Long = createdAt,
    val attempts: Int = 0,
    val permanentFailure: Boolean = false,
    val lastError: String? = null,
    @ColumnInfo(index = true) val businessId: String = ""
)

@Entity(tableName = "sync_collection_state")
data class SyncCollectionStateEntity(
    @PrimaryKey val collection: String,
    val lastSyncedAt: Long = 0L,
    val resumeAfterDocId: String? = null,
    val initialPullCompleted: Boolean = false,
    @ColumnInfo(index = true) val businessId: String = ""
)
