package com.example.feature.workspace

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.unwrapFirestoreThrowable
import com.example.data.local.CachedRundownEntity
import com.example.data.local.PendingSyncEntity
import com.example.data.repository.EoEventRepository
import com.example.data.repository.EoWorkspaceRepository
import com.example.domain.model.ActivityLog
import com.example.domain.model.Client
import com.example.domain.model.EventProject
import com.example.domain.model.EventStatus
import com.example.domain.model.EventTask
import com.example.domain.model.EventTransaction
import com.example.domain.model.InventoryAvailability
import com.example.domain.model.InventoryCondition
import com.example.domain.model.InventoryItem
import com.example.domain.model.Organization
import com.example.domain.model.OrganizationMember
import com.example.domain.model.PaymentStatus
import com.example.domain.model.RolePermissions
import com.example.domain.model.TaskPriority
import com.example.domain.model.TaskStatus
import com.example.domain.model.TransactionType
import com.example.domain.model.UserRole
import com.example.domain.model.Vendor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WorkspaceMetaState(
    val isBootstrapping: Boolean = true,
    val isSeedingSample: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
)

class EoWorkspaceViewModel(
    private val workspaceRepo: EoWorkspaceRepository,
    private val eventRepo: EoEventRepository,
    val currentUserId: String
) : ViewModel() {

    private val _meta = MutableStateFlow(WorkspaceMetaState())
    val meta: StateFlow<WorkspaceMetaState> = _meta.asStateFlow()

    val isOnline: StateFlow<Boolean> = eventRepo.isOnlineFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val pendingSyncs: StateFlow<List<PendingSyncEntity>> = eventRepo.observePendingSyncs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val organization: StateFlow<Organization?> = workspaceRepo.observeOrganization(currentUserId)
        .catch { err ->
            val root = unwrapFirestoreThrowable(err)
            Log.w(TAG, "observeOrganization failed", root)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val currentMember: StateFlow<OrganizationMember?> = workspaceRepo.observeCurrentMember(currentUserId)
        .catch { err ->
            val root = unwrapFirestoreThrowable(err)
            Log.w(TAG, "observeCurrentMember failed", root)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val members: StateFlow<List<OrganizationMember>> = workspaceRepo.observeMembers(currentUserId)
        .catch { err ->
            val root = unwrapFirestoreThrowable(err)
            Log.w(TAG, "observeMembers failed", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val clients: StateFlow<List<Client>> = workspaceRepo.observeClients(currentUserId)
        .catch { err ->
            val root = unwrapFirestoreThrowable(err)
            Log.w(TAG, "observeClients failed", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val vendors: StateFlow<List<Vendor>> = workspaceRepo.observeVendors(currentUserId)
        .catch { err ->
            val root = unwrapFirestoreThrowable(err)
            Log.w(TAG, "observeVendors failed", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val inventory: StateFlow<List<InventoryItem>> = workspaceRepo.observeInventory(currentUserId)
        .catch { err ->
            val root = unwrapFirestoreThrowable(err)
            Log.w(TAG, "observeInventory failed", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activityLogs: StateFlow<List<ActivityLog>> = workspaceRepo.observeActivityLogs(currentUserId)
        .catch { err ->
            val root = unwrapFirestoreThrowable(err)
            Log.w(TAG, "observeActivityLogs failed", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _events = MutableStateFlow<List<EventProject>>(emptyList())
    val events: StateFlow<List<EventProject>> = _events.asStateFlow()

    private val _eventsHasPendingWrites = MutableStateFlow(false)
    val eventsHasPendingWrites: StateFlow<Boolean> = _eventsHasPendingWrites.asStateFlow()

    val allTasks: StateFlow<List<EventTask>> = eventRepo.observeCachedAllTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allTransactions: StateFlow<List<EventTransaction>> = eventRepo.observeCachedAllTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val liveOrDelayedRundowns: StateFlow<List<CachedRundownEntity>> =
        eventRepo.observeActiveOrDelayedRundownsFromCache()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        bootstrapAndObserve()
    }

    private fun bootstrapAndObserve() {
        viewModelScope.launch {
            _meta.value = _meta.value.copy(isBootstrapping = true, errorMessage = null)
            val result = workspaceRepo.ensureWorkspaceBootstrapped()
            result.onFailure { err ->
                _meta.value = _meta.value.copy(
                    isBootstrapping = false,
                    errorMessage = err.localizedMessage ?: "Gagal menginisialisasi ruang kerja organisasi."
                )
            }.onSuccess { member ->
                _meta.value = _meta.value.copy(isBootstrapping = false)
                observeEventsStream(RolePermissions.canViewFinance(member.roleEnum()))
            }
        }
    }

    private fun observeEventsStream(canViewFinance: Boolean) {
        viewModelScope.launch {
            eventRepo.observeEvents(currentUserId)
                .catch { err ->
                    val root = unwrapFirestoreThrowable(err)
                    Log.w(TAG, "observeEvents failed", root)
                    _meta.value = _meta.value.copy(
                        errorMessage = root.localizedMessage ?: "Gagal memuat daftar acara."
                    )
                }
                .collectLatest { synced ->
                    _events.value = synced.items
                    _eventsHasPendingWrites.value = synced.hasPendingWrites
                    eventRepo.syncSubcollectionsToLocalCache(currentUserId, synced.items, canViewFinance)
                }
        }
    }

    fun refreshLocalCache() {
        viewModelScope.launch {
            val role = currentMember.value?.roleEnum() ?: UserRole.OWNER
            eventRepo.syncSubcollectionsToLocalCache(
                currentUserId,
                _events.value,
                RolePermissions.canViewFinance(role)
            )
        }
    }

    fun consumeFeedback() {
        _meta.value = _meta.value.copy(feedbackMessage = null)
    }

    fun clearError() {
        _meta.value = _meta.value.copy(errorMessage = null)
    }

    private fun postFeedback(msg: String) {
        _meta.value = _meta.value.copy(feedbackMessage = msg)
    }

    fun seedSampleData() {
        viewModelScope.launch {
            _meta.value = _meta.value.copy(isSeedingSample = true)
            workspaceRepo.seedSampleWorkspaceData()
                .onSuccess {
                    _meta.value = _meta.value.copy(
                        isSeedingSample = false,
                        feedbackMessage = "Data contoh operasional EO berhasil dimuat."
                    )
                    refreshLocalCache()
                }
                .onFailure { err ->
                    _meta.value = _meta.value.copy(
                        isSeedingSample = false,
                        feedbackMessage = err.localizedMessage ?: "Gagal memuat data contoh."
                    )
                }
        }
    }

    fun createEvent(
        name: String,
        category: String,
        clientId: String?,
        clientName: String?,
        managerId: String,
        managerName: String,
        eventDate: String,
        location: String,
        description: String?,
        budget: Long,
        status: EventStatus
    ) {
        viewModelScope.launch {
            eventRepo.createEvent(
                name, category, clientId, clientName, managerId, managerName,
                eventDate, location, description, budget, status
            ).onSuccess {
                postFeedback("Acara \"$name\" berhasil dibuat.")
            }.onFailure { err ->
                postFeedback(err.localizedMessage ?: "Gagal membuat acara.")
            }
        }
    }

    fun deleteOrArchiveEvent(event: EventProject) {
        viewModelScope.launch {
            eventRepo.deleteOrArchiveEvent(event)
                .onSuccess { msg -> postFeedback(msg) }
                .onFailure { err -> postFeedback(err.localizedMessage ?: "Gagal memproses acara.") }
        }
    }

    fun createTask(
        eventId: String,
        eventName: String,
        title: String,
        description: String?,
        assignedTo: String,
        assignedToName: String,
        priority: TaskPriority,
        deadline: String,
        checklist: List<String>
    ) {
        viewModelScope.launch {
            eventRepo.createTask(
                eventId, eventName, title, description,
                assignedTo, assignedToName, priority, deadline, checklist
            ).onSuccess {
                postFeedback("Tugas \"$title\" ditambahkan.")
                refreshLocalCache()
            }.onFailure { err ->
                postFeedback(err.localizedMessage ?: "Gagal menambahkan tugas.")
            }
        }
    }

    fun updateTaskProgress(
        task: EventTask,
        newStatus: TaskStatus,
        newChecklist: List<String>,
        completionNote: String?
    ) {
        viewModelScope.launch {
            eventRepo.updateTaskProgress(task, newStatus, newChecklist, completionNote)
                .onSuccess {
                    postFeedback("Progres tugas diperbarui ke ${newStatus.label}.")
                    refreshLocalCache()
                }
                .onFailure { err ->
                    postFeedback(err.localizedMessage ?: "Gagal memperbarui tugas.")
                }
        }
    }

    fun createTransaction(
        eventId: String,
        eventName: String,
        type: TransactionType,
        category: String,
        amount: Long,
        description: String,
        date: String,
        paymentStatus: PaymentStatus,
        receiptUri: String?,
        receiptNote: String?
    ) {
        viewModelScope.launch {
            eventRepo.createTransaction(
                eventId, eventName, type, category, amount,
                description, date, paymentStatus, receiptUri, receiptNote
            ).onSuccess {
                postFeedback("Transaksi ${type.label} berhasil dicatat.")
                refreshLocalCache()
            }.onFailure { err ->
                postFeedback(err.localizedMessage ?: "Gagal mencatat transaksi.")
            }
        }
    }

    fun updateTransaction(
        tx: EventTransaction,
        newAmount: Long,
        newPaymentStatus: PaymentStatus,
        auditNote: String?
    ) {
        viewModelScope.launch {
            eventRepo.updateTransaction(tx, newAmount, newPaymentStatus, auditNote)
                .onSuccess {
                    postFeedback("Transaksi berhasil diperbarui.")
                    refreshLocalCache()
                }
                .onFailure { err ->
                    postFeedback(err.localizedMessage ?: "Gagal memperbarui transaksi.")
                }
        }
    }

    fun updateOrganizationProfile(name: String, description: String) {
        viewModelScope.launch {
            workspaceRepo.updateOrganizationProfile(name, description)
                .onSuccess { postFeedback("Profil organisasi diperbarui.") }
                .onFailure { err -> postFeedback(err.localizedMessage ?: "Gagal memperbarui organisasi.") }
        }
    }

    fun addTeamMember(name: String, email: String, phone: String?, role: UserRole) {
        viewModelScope.launch {
            workspaceRepo.addTeamMember(name, email, phone, role)
                .onSuccess { postFeedback("$name ditambahkan sebagai ${role.label}.") }
                .onFailure { err -> postFeedback(err.localizedMessage ?: "Gagal menambahkan anggota.") }
        }
    }

    fun updateMemberRole(memberId: String, role: UserRole, status: String) {
        viewModelScope.launch {
            workspaceRepo.updateMemberRoleAndStatus(memberId, role, status)
                .onSuccess { postFeedback("Peran anggota diperbarui ke ${role.label}.") }
                .onFailure { err -> postFeedback(err.localizedMessage ?: "Gagal mengubah peran anggota.") }
        }
    }

    fun deleteTeamMember(memberId: String, name: String) {
        viewModelScope.launch {
            workspaceRepo.deleteTeamMember(memberId, name)
                .onSuccess { postFeedback("$name dihapus dari tim.") }
                .onFailure { err -> postFeedback(err.localizedMessage ?: "Gagal menghapus anggota.") }
        }
    }

    fun addClient(name: String, phone: String, email: String?, address: String?, notes: String?) {
        viewModelScope.launch {
            workspaceRepo.addClient(name, phone, email, address, notes)
                .onSuccess { postFeedback("Klien $name berhasil ditambahkan.") }
                .onFailure { err -> postFeedback(err.localizedMessage ?: "Gagal menambahkan klien.") }
        }
    }

    fun deleteClient(clientId: String, name: String) {
        viewModelScope.launch {
            workspaceRepo.deleteClient(clientId, name)
                .onSuccess { postFeedback("Klien $name dihapus.") }
                .onFailure { err -> postFeedback(err.localizedMessage ?: "Gagal menghapus klien.") }
        }
    }

    fun addVendor(name: String, service: String, contact: String, phone: String, notes: String?) {
        viewModelScope.launch {
            workspaceRepo.addVendor(name, service, contact, phone, notes)
                .onSuccess { postFeedback("Vendor $name berhasil ditambahkan.") }
                .onFailure { err -> postFeedback(err.localizedMessage ?: "Gagal menambahkan vendor.") }
        }
    }

    fun deleteVendor(vendorId: String, name: String) {
        viewModelScope.launch {
            workspaceRepo.deleteVendor(vendorId, name)
                .onSuccess { postFeedback("Vendor $name dihapus.") }
                .onFailure { err -> postFeedback(err.localizedMessage ?: "Gagal menghapus vendor.") }
        }
    }

    fun addInventoryItem(
        name: String,
        category: String,
        quantity: Long,
        condition: InventoryCondition,
        availability: InventoryAvailability,
        notes: String?
    ) {
        viewModelScope.launch {
            workspaceRepo.addInventoryItem(name, category, quantity, condition, availability, notes)
                .onSuccess { postFeedback("Inventaris $name berhasil ditambahkan.") }
                .onFailure { err -> postFeedback(err.localizedMessage ?: "Gagal menambahkan inventaris.") }
        }
    }

    fun updateInventoryStatus(
        itemId: String,
        quantity: Long,
        condition: InventoryCondition,
        availability: InventoryAvailability
    ) {
        viewModelScope.launch {
            workspaceRepo.updateInventoryStatus(itemId, quantity, condition, availability)
                .onSuccess { postFeedback("Status inventaris diperbarui.") }
                .onFailure { err -> postFeedback(err.localizedMessage ?: "Gagal memperbarui inventaris.") }
        }
    }

    fun deleteInventoryItem(itemId: String, name: String) {
        viewModelScope.launch {
            workspaceRepo.deleteInventoryItem(itemId, name)
                .onSuccess { postFeedback("Inventaris $name dihapus.") }
                .onFailure { err -> postFeedback(err.localizedMessage ?: "Gagal menghapus inventaris.") }
        }
    }

    private companion object {
        const val TAG = "EoWorkspaceVM"
    }
}
