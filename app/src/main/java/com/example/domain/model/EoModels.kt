package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val label: String) {
    OWNER("Owner"),
    MANAGER("Event Manager"),
    STAFF("Staff / Crew"),
    FINANCE("Finance");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: STAFF
    }
}

enum class EventStatus(val label: String) {
    PLANNING("Planning"),
    PREPARATION("Persiapan"),
    LIVE("Berlangsung"),
    COMPLETED("Selesai"),
    ARCHIVED("Arsip");

    fun canEnableLiveMode(): Boolean = this == PREPARATION || this == LIVE

    companion object {
        fun fromRaw(raw: String?): EventStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PLANNING
    }
}

enum class TaskPriority(val label: String) {
    LOW("Rendah"),
    MEDIUM("Sedang"),
    HIGH("Tinggi"),
    URGENT("Mendesak");

    companion object {
        fun fromRaw(raw: String?): TaskPriority =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

enum class TaskStatus(val label: String) {
    TODO("Belum Mulai"),
    IN_PROGRESS("Dikerjakan"),
    DONE("Selesai");

    companion object {
        fun fromRaw(raw: String?): TaskStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TODO
    }
}

enum class RundownStatus(val label: String) {
    UPCOMING("Upcoming"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    DELAYED("Delayed"),
    SKIPPED("Skipped");

    companion object {
        fun fromRaw(raw: String?): RundownStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UPCOMING
    }
}

enum class TransactionType(val label: String) {
    INCOME("Pemasukan"),
    EXPENSE("Pengeluaran");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EXPENSE
    }
}

enum class PaymentStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Disetujui"),
    PAID("Lunas");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class VendorPaymentStatus(val label: String) {
    UNPAID("Belum Bayar"),
    DP_PAID("DP Dibayar"),
    PAID("Lunas");

    companion object {
        fun fromRaw(raw: String?): VendorPaymentStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UNPAID
    }
}

enum class InventoryCondition(val label: String) {
    GOOD("Baik"),
    MAINTENANCE("Perawatan"),
    DAMAGED("Rusak");

    companion object {
        fun fromRaw(raw: String?): InventoryCondition =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GOOD
    }
}

enum class InventoryAvailability(val label: String) {
    AVAILABLE("Tersedia"),
    IN_USE("Dipakai"),
    RESERVED("Dipesan");

    companion object {
        fun fromRaw(raw: String?): InventoryAvailability =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AVAILABLE
    }
}

enum class MeetingStatus(val label: String) {
    SCHEDULED("Terjadwal"),
    COMPLETED("Selesai"),
    CANCELLED("Dibatalkan");

    companion object {
        fun fromRaw(raw: String?): MeetingStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SCHEDULED
    }
}

/**
 * Role Permission Matrix directly mirroring SRS Section 2.2.
 */
object RolePermissions {
    fun canManageEvents(role: UserRole): Boolean = role == UserRole.OWNER || role == UserRole.MANAGER
    fun canManageTeam(role: UserRole): Boolean = role == UserRole.OWNER
    fun canViewTeam(role: UserRole): Boolean = role == UserRole.OWNER || role == UserRole.MANAGER
    fun canCreateTasks(role: UserRole): Boolean = role == UserRole.OWNER || role == UserRole.MANAGER
    fun canViewTasks(role: UserRole): Boolean = role != UserRole.FINANCE
    fun canUpdateTask(role: UserRole, task: EventTask, currentUserId: String): Boolean =
        when (role) {
            UserRole.OWNER, UserRole.MANAGER -> true
            UserRole.STAFF -> task.assignedTo == currentUserId
            UserRole.FINANCE -> false
        }

    fun canControlRundown(role: UserRole): Boolean = role == UserRole.OWNER || role == UserRole.MANAGER
    fun canViewRundown(role: UserRole): Boolean = role != UserRole.FINANCE
    fun canManageMeetings(role: UserRole): Boolean = role == UserRole.OWNER || role == UserRole.MANAGER
    fun canViewMeetings(role: UserRole): Boolean = role != UserRole.FINANCE
    fun canManageVendors(role: UserRole): Boolean = role == UserRole.OWNER || role == UserRole.MANAGER
    fun canManageInventory(role: UserRole): Boolean = role == UserRole.OWNER || role == UserRole.MANAGER
    fun canManageFinance(role: UserRole): Boolean = role == UserRole.OWNER || role == UserRole.FINANCE
    fun canViewFinance(role: UserRole): Boolean =
        role == UserRole.OWNER || role == UserRole.FINANCE || role == UserRole.MANAGER
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Organization(
    @DocumentId val id: String = "",
    val name: String = "EO Manager Studio",
    val ownerId: String = "",
    val description: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrganizationMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String? = null,
    val role: String = UserRole.STAFF.name,
    val status: String = "ACTIVE",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Client(
    @DocumentId val id: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String? = null,
    val address: String? = null,
    val notes: String? = null,
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Vendor(
    @DocumentId val id: String = "",
    val name: String = "",
    val service: String = "",
    val contact: String = "",
    val phone: String = "",
    val notes: String? = null,
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InventoryItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "",
    val quantity: Long = 0L,
    val condition: String = InventoryCondition.GOOD.name,
    val availability: String = InventoryAvailability.AVAILABLE.name,
    val notes: String? = null,
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun conditionEnum(): InventoryCondition = InventoryCondition.fromRaw(condition)
    fun availabilityEnum(): InventoryAvailability = InventoryAvailability.fromRaw(availability)
}

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val summary: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val timestamp: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EventProject(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "Lainnya",
    val clientId: String? = null,
    val clientName: String? = null,
    val managerId: String = "",
    val managerName: String = "",
    val eventDate: String = "",
    val location: String = "",
    val description: String? = null,
    val budget: Long = 0L,
    val status: String = EventStatus.PLANNING.name,
    val liveModeActive: Boolean = false,
    val hasTransactions: Boolean = false,
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): EventStatus = EventStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class EventTask(
    @DocumentId val id: String = "",
    val eventId: String = "",
    val eventName: String = "",
    val title: String = "",
    val description: String? = null,
    val assignedTo: String = "",
    val assignedToName: String = "",
    val priority: String = TaskPriority.MEDIUM.name,
    val deadline: String = "",
    val status: String = TaskStatus.TODO.name,
    val checklist: List<String> = emptyList(),
    val completionNote: String? = null,
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): TaskStatus = TaskStatus.fromRaw(status)
    fun priorityEnum(): TaskPriority = TaskPriority.fromRaw(priority)
}

@Keep
@IgnoreExtraProperties
data class RundownItem(
    @DocumentId val id: String = "",
    val eventId: String = "",
    val activity: String = "",
    val description: String? = null,
    val startTime: String = "08:00",
    val endTime: String = "09:00",
    val startMinutes: Long = 480L,
    val endMinutes: Long = 540L,
    val responsibleId: String = "",
    val responsibleName: String = "",
    val sequence: Long = 0L,
    val status: String = RundownStatus.UPCOMING.name,
    val revision: Long = 1L,
    val memberUids: List<String> = emptyList(),
    val updatedBy: String = "",
    val updatedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): RundownStatus = RundownStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class RundownHistory(
    @DocumentId val id: String = "",
    val eventId: String = "",
    val rundownItemId: String = "",
    val activity: String = "",
    val previousStatus: String = RundownStatus.UPCOMING.name,
    val newStatus: String = RundownStatus.IN_PROGRESS.name,
    val note: String? = null,
    val changedBy: String = "",
    val changedByName: String = "",
    val revision: Long = 1L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val changedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TechnicalMeeting(
    @DocumentId val id: String = "",
    val eventId: String = "",
    val title: String = "",
    val schedule: String = "",
    val location: String = "",
    val participants: List<String> = emptyList(),
    val decisions: String = "",
    val actionItems: List<String> = emptyList(),
    val status: String = MeetingStatus.SCHEDULED.name,
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): MeetingStatus = MeetingStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class EventTransaction(
    @DocumentId val id: String = "",
    val eventId: String = "",
    val eventName: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val category: String = "",
    val amount: Long = 0L,
    val description: String = "",
    val date: String = "",
    val paymentStatus: String = PaymentStatus.PENDING.name,
    val receiptUri: String? = null,
    val receiptNote: String? = null,
    val auditNote: String? = null,
    val memberUids: List<String> = emptyList(),
    val financeAccessUids: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): TransactionType = TransactionType.fromRaw(type)
    fun paymentStatusEnum(): PaymentStatus = PaymentStatus.fromRaw(paymentStatus)
}

@Keep
@IgnoreExtraProperties
data class EventVendor(
    @DocumentId val id: String = "",
    val eventId: String = "",
    val vendorId: String = "",
    val vendorName: String = "",
    val service: String = "",
    val contractValue: Long = 0L,
    val paymentStatus: String = VendorPaymentStatus.UNPAID.name,
    val notes: String? = null,
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun paymentStatusEnum(): VendorPaymentStatus = VendorPaymentStatus.fromRaw(paymentStatus)
}

@Keep
@IgnoreExtraProperties
data class EventDocument(
    @DocumentId val id: String = "",
    val eventId: String = "",
    val title: String = "",
    val docType: String = "Kebutuhan",
    val fileUrl: String? = null,
    val notes: String? = null,
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
