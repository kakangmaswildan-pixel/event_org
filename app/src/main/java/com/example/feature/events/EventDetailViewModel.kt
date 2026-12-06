package com.example.feature.events

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.unwrapFirestoreThrowable
import com.example.data.repository.EoEventRepository
import com.example.data.repository.SyncedCollection
import com.example.domain.model.EventDocument
import com.example.domain.model.EventProject
import com.example.domain.model.EventStatus
import com.example.domain.model.EventTask
import com.example.domain.model.EventTransaction
import com.example.domain.model.EventVendor
import com.example.domain.model.MeetingStatus
import com.example.domain.model.PaymentStatus
import com.example.domain.model.RundownHistory
import com.example.domain.model.RundownItem
import com.example.domain.model.RundownStatus
import com.example.domain.model.TaskPriority
import com.example.domain.model.TaskStatus
import com.example.domain.model.TechnicalMeeting
import com.example.domain.model.TransactionType
import com.example.domain.model.VendorPaymentStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class EventDetailViewModel(
    private val eventRepo: EoEventRepository,
    val eventId: String,
    val currentUserId: String,
    canViewFinance: Boolean
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    val isOnline: StateFlow<Boolean> = eventRepo.isOnlineFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val tasksState: StateFlow<SyncedCollection<EventTask>> =
        eventRepo.observeTasksForEvent(eventId, currentUserId)
            .catch { err ->
                val root = unwrapFirestoreThrowable(err)
                Log.w(TAG, "observeTasksForEvent failed", root)
                emit(SyncedCollection(emptyList(), false))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SyncedCollection(emptyList(), false))

    val rundownState: StateFlow<SyncedCollection<RundownItem>> =
        eventRepo.observeRundownForEvent(eventId, currentUserId)
            .catch { err ->
                val root = unwrapFirestoreThrowable(err)
                Log.w(TAG, "observeRundownForEvent failed", root)
                emit(SyncedCollection(emptyList(), false))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SyncedCollection(emptyList(), false))

    val rundownHistory: StateFlow<List<RundownHistory>> =
        eventRepo.observeRundownHistory(eventId, currentUserId)
            .catch { err ->
                val root = unwrapFirestoreThrowable(err)
                Log.w(TAG, "observeRundownHistory failed", root)
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val meetings: StateFlow<List<TechnicalMeeting>> =
        eventRepo.observeMeetingsForEvent(eventId, currentUserId)
            .catch { err ->
                val root = unwrapFirestoreThrowable(err)
                Log.w(TAG, "observeMeetingsForEvent failed", root)
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val eventVendors: StateFlow<List<EventVendor>> =
        eventRepo.observeEventVendors(eventId, currentUserId)
            .catch { err ->
                val root = unwrapFirestoreThrowable(err)
                Log.w(TAG, "observeEventVendors failed", root)
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val documents: StateFlow<List<EventDocument>> =
        eventRepo.observeEventDocuments(eventId, currentUserId)
            .catch { err ->
                val root = unwrapFirestoreThrowable(err)
                Log.w(TAG, "observeEventDocuments failed", root)
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val transactionsState: StateFlow<SyncedCollection<EventTransaction>> =
        if (canViewFinance) {
            eventRepo.observeTransactionsForEvent(eventId, currentUserId)
                .catch { err ->
                    val root = unwrapFirestoreThrowable(err)
                    Log.w(TAG, "observeTransactionsForEvent failed", root)
                    emit(SyncedCollection(emptyList(), false))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SyncedCollection(emptyList(), false))
        } else {
            MutableStateFlow(SyncedCollection(emptyList(), false))
        }

    fun consumeFeedback() {
        _feedback.value = null
    }

    fun updateEventStatus(event: EventProject, status: EventStatus) {
        viewModelScope.launch {
            eventRepo.updateEventStatus(event, status)
                .onSuccess { _feedback.value = "Status acara diperbarui ke ${status.label}." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Gagal mengubah status acara." }
        }
    }

    fun toggleLiveMode(event: EventProject, enable: Boolean) {
        viewModelScope.launch {
            eventRepo.setLiveMode(event, enable)
                .onSuccess {
                    _feedback.value = if (enable) {
                        "Live Rundown Control diaktifkan."
                    } else {
                        "Kembali ke Mode Persiapan Rundown."
                    }
                }
                .onFailure { _feedback.value = it.localizedMessage ?: "Gagal mengubah Live Mode." }
        }
    }

    fun createRundownItem(
        activity: String,
        description: String?,
        startTime: String,
        endTime: String,
        responsibleId: String,
        responsibleName: String
    ) {
        viewModelScope.launch {
            val nextSeq = (rundownState.value.items.maxOfOrNull { it.sequence } ?: 0L) + 1L
            eventRepo.createRundownItem(
                eventId, activity, description, startTime, endTime,
                responsibleId, responsibleName, nextSeq
            ).onSuccess {
                _feedback.value = "Kegiatan \"$activity\" ditambahkan ke rundown."
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Gagal menambahkan rundown."
            }
        }
    }

    fun updateRundownStatus(item: RundownItem, newStatus: RundownStatus, note: String? = null) {
        viewModelScope.launch {
            eventRepo.updateRundownStatus(item, newStatus, note)
                .onSuccess { syncedOnline ->
                    _feedback.value = if (syncedOnline) {
                        "\"${item.activity}\" -> ${newStatus.label} (Tersinkron ke tim)"
                    } else {
                        "Offline: perubahan masuk antrean lokal (Belum Tersinkronisasi)"
                    }
                }
                .onFailure {
                    _feedback.value = it.localizedMessage ?: "Gagal memperbarui status rundown."
                }
        }
    }

    fun deleteRundownItem(item: RundownItem) {
        viewModelScope.launch {
            eventRepo.deleteRundownItem(item)
                .onSuccess { _feedback.value = "Kegiatan rundown dihapus." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Gagal menghapus rundown." }
        }
    }

    fun createTask(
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
                _feedback.value = "Tugas \"$title\" ditambahkan."
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Gagal menambahkan tugas."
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
                .onSuccess { _feedback.value = "Status tugas diperbarui." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Gagal memperbarui tugas." }
        }
    }

    fun deleteTask(task: EventTask) {
        viewModelScope.launch {
            eventRepo.deleteTask(task)
                .onSuccess { _feedback.value = "Tugas dihapus." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Gagal menghapus tugas." }
        }
    }

    fun createMeeting(
        title: String,
        schedule: String,
        location: String,
        participants: List<String>,
        decisions: String,
        actionItems: List<String>,
        status: MeetingStatus
    ) {
        viewModelScope.launch {
            eventRepo.createMeeting(
                eventId, title, schedule, location, participants, decisions, actionItems, status
            ).onSuccess {
                _feedback.value = "Technical Meeting \"$title\" disimpan."
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Gagal menyimpan meeting."
            }
        }
    }

    fun updateMeetingDecisions(
        meeting: TechnicalMeeting,
        decisions: String,
        actionItems: List<String>,
        status: MeetingStatus
    ) {
        viewModelScope.launch {
            eventRepo.updateMeetingDecisions(meeting, decisions, actionItems, status)
                .onSuccess { _feedback.value = "Keputusan meeting diperbarui." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Gagal memperbarui meeting." }
        }
    }

    fun assignVendor(
        vendorId: String,
        vendorName: String,
        service: String,
        contractValue: Long,
        paymentStatus: VendorPaymentStatus,
        notes: String?
    ) {
        viewModelScope.launch {
            eventRepo.assignVendorToEvent(
                eventId, vendorId, vendorName, service, contractValue, paymentStatus, notes
            ).onSuccess {
                _feedback.value = "Vendor $vendorName ditugaskan ke acara."
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Gagal menugaskan vendor."
            }
        }
    }

    fun updateEventVendorPayment(ev: EventVendor, status: VendorPaymentStatus) {
        viewModelScope.launch {
            eventRepo.updateEventVendorPayment(ev, status)
                .onSuccess { _feedback.value = "Pembayaran vendor diperbarui ke ${status.label}." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Gagal memperbarui pembayaran vendor." }
        }
    }

    fun addDocument(title: String, docType: String, fileUrl: String?, notes: String?) {
        viewModelScope.launch {
            eventRepo.addEventDocument(eventId, title, docType, fileUrl, notes)
                .onSuccess { _feedback.value = "Dokumen \"$title\" ditambahkan." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Gagal menambahkan dokumen." }
        }
    }

    fun createTransaction(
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
                _feedback.value = "Transaksi ${type.label} dicatat."
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Gagal mencatat transaksi."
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
                .onSuccess { _feedback.value = "Transaksi berhasil direvisi." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Gagal merevisi transaksi." }
        }
    }

    private companion object {
        const val TAG = "EventDetailVM"
    }
}
