package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_events")
data class CachedEventEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val clientId: String?,
    val clientName: String?,
    val managerId: String,
    val managerName: String,
    val eventDate: String,
    val location: String,
    val description: String?,
    val budget: Long,
    val status: String,
    val liveModeActive: Boolean,
    val hasTransactions: Boolean,
    val updatedAtMillis: Long,
    val syncedWithServer: Boolean = true
)

@Entity(tableName = "cached_tasks")
data class CachedTaskEntity(
    @PrimaryKey val id: String,
    val eventId: String,
    val eventName: String,
    val title: String,
    val description: String?,
    val assignedTo: String,
    val assignedToName: String,
    val priority: String,
    val deadline: String,
    val status: String,
    val checklistSerialized: String,
    val completionNote: String?,
    val updatedAtMillis: Long,
    val syncedWithServer: Boolean = true
)

@Entity(tableName = "cached_rundown")
data class CachedRundownEntity(
    @PrimaryKey val id: String,
    val eventId: String,
    val activity: String,
    val description: String?,
    val startTime: String,
    val endTime: String,
    val startMinutes: Long,
    val endMinutes: Long,
    val responsibleId: String,
    val responsibleName: String,
    val sequence: Long,
    val status: String,
    val revision: Long,
    val updatedBy: String,
    val updatedByName: String,
    val updatedAtMillis: Long,
    val syncedWithServer: Boolean = true
)

@Entity(tableName = "cached_transactions")
data class CachedTransactionEntity(
    @PrimaryKey val id: String,
    val eventId: String,
    val eventName: String,
    val type: String,
    val category: String,
    val amount: Long,
    val description: String,
    val date: String,
    val paymentStatus: String,
    val receiptUri: String?,
    val receiptNote: String?,
    val auditNote: String?,
    val updatedAtMillis: Long,
    val syncedWithServer: Boolean = true
)

@Entity(tableName = "pending_sync_queue")
data class PendingSyncEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val entityType: String,
    val entityId: String,
    val eventId: String,
    val actionLabel: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)
