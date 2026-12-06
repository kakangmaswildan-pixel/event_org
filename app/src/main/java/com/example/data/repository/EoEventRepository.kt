package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.common.EoFormatters
import com.example.core.common.NetworkMonitor
import com.example.core.common.OperationType
import com.example.core.common.handleFirestoreError
import com.example.data.local.CachedEventEntity
import com.example.data.local.CachedRundownEntity
import com.example.data.local.CachedTaskEntity
import com.example.data.local.CachedTransactionEntity
import com.example.data.local.EoLocalDao
import com.example.data.local.EoLocalDatabase
import com.example.data.local.PendingSyncEntity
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
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await

data class SyncedCollection<T>(
    val items: List<T>,
    val hasPendingWrites: Boolean
)

class EoEventRepository(
    private val db: FirebaseFirestore,
    private val localDao: EoLocalDao,
    private val workspaceRepository: EoWorkspaceRepository,
    private val networkMonitor: NetworkMonitor,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDao = EoLocalDatabase.getInstance(context).eoLocalDao(),
        workspaceRepository = EoWorkspaceRepository(context),
        networkMonitor = NetworkMonitor(context)
    )

    private fun eventsCol() = db.collection("organization").document("main").collection("events")

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    private fun currentUserName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email?.substringBefore("@")
            ?: "Pengguna EO"

    private fun filterNulls(map: Map<String, Any?>): Map<String, Any> {
        val result = LinkedHashMap<String, Any>(map.size)
        for ((k, v) in map) {
            if (v != null) result[k] = v
        }
        return result
    }

    val isOnlineFlow: Flow<Boolean> = networkMonitor.isOnlineFlow

    fun observePendingSyncs(): Flow<List<PendingSyncEntity>> = localDao.observePendingSyncs()

    // -------------------------------------------------------------------------
    // Room Offline Mirror Flows (for fast cross-event aggregation & offline UI)
    // -------------------------------------------------------------------------
    fun observeCachedAllTasks(): Flow<List<EventTask>> =
        localDao.observeAllTasks().map { rows ->
            rows.map { r ->
                EventTask(
                    id = r.id,
                    eventId = r.eventId,
                    eventName = r.eventName,
                    title = r.title,
                    description = r.description,
                    assignedTo = r.assignedTo,
                    assignedToName = r.assignedToName,
                    priority = r.priority,
                    deadline = r.deadline,
                    status = r.status,
                    checklist = if (r.checklistSerialized.isBlank()) emptyList() else r.checklistSerialized.split("\n"),
                    completionNote = r.completionNote
                )
            }
        }

    fun observeCachedAllTransactions(): Flow<List<EventTransaction>> =
        localDao.observeAllTransactions().map { rows ->
            rows.map { r ->
                EventTransaction(
                    id = r.id,
                    eventId = r.eventId,
                    eventName = r.eventName,
                    type = r.type,
                    category = r.category,
                    amount = r.amount,
                    description = r.description,
                    date = r.date,
                    paymentStatus = r.paymentStatus,
                    receiptUri = r.receiptUri,
                    receiptNote = r.receiptNote,
                    auditNote = r.auditNote
                )
            }
        }

    fun observeActiveOrDelayedRundownsFromCache(): Flow<List<CachedRundownEntity>> =
        localDao.observeActiveOrDelayedRundown()

    // -------------------------------------------------------------------------
    // Events (Real-time Firestore + Room Cache)
    // -------------------------------------------------------------------------
    fun observeEvents(currentUserId: String): Flow<SyncedCollection<EventProject>> = flow {
        val path = "organization/main/events"
        emitAll(
            eventsCol()
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snapshot ->
                    val events = snapshot.toObjects(
                        EventProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    SyncedCollection(events, snapshot.metadata.hasPendingWrites())
                }
                .onEach { synced ->
                    localDao.upsertEvents(
                        synced.items.map { e ->
                            CachedEventEntity(
                                id = e.id,
                                name = e.name,
                                category = e.category,
                                clientId = e.clientId,
                                clientName = e.clientName,
                                managerId = e.managerId,
                                managerName = e.managerName,
                                eventDate = e.eventDate,
                                location = e.location,
                                description = e.description,
                                budget = e.budget,
                                status = e.status,
                                liveModeActive = e.liveModeActive,
                                hasTransactions = e.hasTransactions,
                                updatedAtMillis = e.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                                syncedWithServer = !synced.hasPendingWrites
                            )
                        }
                    )
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Syncs tasks, rundown, and transactions of active events into Room cache so Dashboard,
     * Tasks, and Finance tabs reflect all events in real time without needing composite indexes.
     */
    suspend fun syncSubcollectionsToLocalCache(
        currentUserId: String,
        events: List<EventProject>,
        canViewFinance: Boolean
    ) {
        events.forEach { evt ->
            runCatching {
                val taskSnap = eventsCol().document(evt.id).collection("tasks")
                    .whereArrayContains("memberUids", currentUserId)
                    .get().await()
                val tasks = taskSnap.toObjects(EventTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                localDao.clearTasksForEvent(evt.id)
                localDao.upsertTasks(tasks.map { it.toLocalEntity(!taskSnap.metadata.hasPendingWrites()) })
            }
            runCatching {
                val rdSnap = eventsCol().document(evt.id).collection("rundown")
                    .whereArrayContains("memberUids", currentUserId)
                    .get().await()
                val rds = rdSnap.toObjects(RundownItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                localDao.clearRundownForEvent(evt.id)
                localDao.upsertRundownItems(rds.map { it.toLocalEntity(!rdSnap.metadata.hasPendingWrites()) })
            }
            if (canViewFinance) {
                runCatching {
                    val txSnap = eventsCol().document(evt.id).collection("transactions")
                        .whereArrayContains("financeAccessUids", currentUserId)
                        .get().await()
                    val txs = txSnap.toObjects(EventTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    localDao.clearTransactionsForEvent(evt.id)
                    localDao.upsertTransactions(txs.map { it.toLocalEntity(!txSnap.metadata.hasPendingWrites()) })
                }
            }
        }
    }

    suspend fun createEvent(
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
    ): Result<String> {
        val path = "organization/main/events"
        return try {
            val uid = requireUserId()
            // BR-01: Every event MUST have name, date, and coordinator
            val cleanName = name.trim().take(150)
            val cleanDate = eventDate.trim().take(40)
            val cleanLocation = location.trim().take(200)
            require(cleanName.length >= 2) { "BR-01: Nama acara wajib diisi (min. 2 karakter)." }
            require(cleanDate.length >= 4) { "BR-01: Tanggal acara wajib diisi." }
            require(managerId.isNotBlank() && managerName.isNotBlank()) { "BR-01: Koordinator acara wajib ditentukan." }
            require(cleanLocation.isNotEmpty()) { "Lokasi acara wajib diisi." }
            require(budget >= 0L) { "Anggaran tidak boleh negatif." }

            val memberUids = workspaceRepository.getMemberUidsSnapshot()
            val docRef = eventsCol().document()
            val payload = filterNulls(
                mapOf(
                    "name" to cleanName,
                    "category" to category.trim().ifEmpty { "Umum" }.take(60),
                    "clientId" to clientId?.takeIf { it.isNotBlank() },
                    "clientName" to clientName?.takeIf { it.isNotBlank() }?.take(120),
                    "managerId" to managerId,
                    "managerName" to managerName.trim().take(100),
                    "eventDate" to cleanDate,
                    "location" to cleanLocation,
                    "description" to description?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                    "budget" to budget,
                    "status" to status.name,
                    "liveModeActive" to false,
                    "hasTransactions" to false,
                    "memberUids" to memberUids,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            docRef.set(payload).await()
            workspaceRepository.logActivity(uid, "CREATE", "EVENT", docRef.id, "Membuat acara baru: $cleanName ($cleanDate)", memberUids)
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEventStatus(event: EventProject, newStatus: EventStatus): Result<Unit> {
        val path = "organization/main/events/${event.id}"
        return try {
            val uid = requireUserId()
            val liveMode = if (newStatus.canEnableLiveMode()) event.liveModeActive else false
            eventsCol().document(event.id).update(
                mapOf(
                    "status" to newStatus.name,
                    "liveModeActive" to liveMode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            workspaceRepository.logActivity(uid, "UPDATE_STATUS", "EVENT", event.id, "Status acara ${event.name} diubah ke ${newStatus.label}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setLiveMode(event: EventProject, enable: Boolean): Result<Unit> {
        val path = "organization/main/events/${event.id}"
        return try {
            val uid = requireUserId()
            val statusEnum = event.statusEnum()
            // BR-06: Rundown live mode requires PREPARATION or LIVE status
            if (enable && !statusEnum.canEnableLiveMode()) {
                return Result.failure(
                    IllegalStateException("BR-06: Live Mode hanya dapat diaktifkan jika status acara Persiapan atau Berlangsung.")
                )
            }
            val nextStatus = if (enable) EventStatus.LIVE else event.statusEnum()
            eventsCol().document(event.id).update(
                mapOf(
                    "status" to nextStatus.name,
                    "liveModeActive" to enable,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val msg = if (enable) "Mengaktifkan LIVE RUNDOWN untuk ${event.name}" else "Menonaktifkan Live Mode pada ${event.name}"
            workspaceRepository.logActivity(uid, if (enable) "LIVE_START" else "LIVE_STOP", "RUNDOWN", event.id, msg)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteOrArchiveEvent(event: EventProject): Result<String> {
        val path = "organization/main/events/${event.id}"
        return try {
            val uid = requireUserId()
            // BR-11: Events with transactions cannot be permanently deleted -> archive instead
            if (event.hasTransactions) {
                eventsCol().document(event.id).update(
                    mapOf(
                        "status" to EventStatus.ARCHIVED.name,
                        "liveModeActive" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                workspaceRepository.logActivity(uid, "ARCHIVE", "EVENT", event.id, "Mengarsipkan acara ${event.name} (memiliki riwayat transaksi)")
                Result.success("Acara memiliki riwayat transaksi, sehingga diarsipkan sesuai aturan BR-11.")
            } else {
                eventsCol().document(event.id).delete().await()
                workspaceRepository.logActivity(uid, "DELETE", "EVENT", event.id, "Menghapus acara ${event.name}")
                Result.success("Acara ${event.name} berhasil dihapus.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Tasks Subcollection (BR-02 & BR-03)
    // -------------------------------------------------------------------------
    fun observeTasksForEvent(eventId: String, currentUserId: String): Flow<SyncedCollection<EventTask>> = flow {
        val path = "organization/main/events/$eventId/tasks"
        emitAll(
            eventsCol().document(eventId).collection("tasks")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    val tasks = snap.toObjects(EventTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    SyncedCollection(tasks, snap.metadata.hasPendingWrites())
                }
                .onEach { synced ->
                    localDao.clearTasksForEvent(eventId)
                    localDao.upsertTasks(synced.items.map { it.toLocalEntity(!synced.hasPendingWrites) })
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createTask(
        eventId: String,
        eventName: String,
        title: String,
        description: String?,
        assignedTo: String,
        assignedToName: String,
        priority: TaskPriority,
        deadline: String,
        checklist: List<String>
    ): Result<Unit> {
        val path = "organization/main/events/$eventId/tasks"
        return try {
            val uid = requireUserId()
            // BR-02: Every task MUST belong to an event
            require(eventId.isNotBlank()) { "BR-02: Tugas wajib terhubung dengan acara." }
            val cleanTitle = title.trim().take(150)
            require(cleanTitle.length >= 2) { "Judul tugas minimal 2 karakter." }
            require(deadline.trim().isNotEmpty()) { "Deadline tugas wajib diisi." }

            val memberUids = workspaceRepository.getMemberUidsSnapshot()
            val docRef = eventsCol().document(eventId).collection("tasks").document()
            val cleanChecklist = checklist.map { it.trim() }.filter { it.isNotEmpty() }.take(25)
                .map { if (it.startsWith("[x]") || it.startsWith("[ ]")) it else "[ ] $it" }

            val payload = filterNulls(
                mapOf(
                    "eventId" to eventId,
                    "eventName" to eventName.take(150),
                    "title" to cleanTitle,
                    "description" to description?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                    "assignedTo" to assignedTo.ifBlank { uid },
                    "assignedToName" to assignedToName.ifBlank { currentUserName() }.take(100),
                    "priority" to priority.name,
                    "deadline" to deadline.trim().take(40),
                    "status" to TaskStatus.TODO.name,
                    "checklist" to cleanChecklist,
                    "memberUids" to memberUids,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            docRef.set(payload).await()
            workspaceRepository.logActivity(uid, "CREATE", "TASK", docRef.id, "Menambahkan tugas \"$cleanTitle\" pada $eventName", memberUids)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTaskProgress(
        task: EventTask,
        newStatus: TaskStatus,
        newChecklist: List<String>,
        completionNote: String?
    ): Result<Unit> {
        val path = "organization/main/events/${task.eventId}/tasks/${task.id}"
        return try {
            val uid = requireUserId()
            val isOffline = !networkMonitor.isCurrentlyOnline()
            if (isOffline) {
                localDao.enqueuePendingSync(
                    PendingSyncEntity(
                        entityType = "TASK",
                        entityId = task.id,
                        eventId = task.eventId,
                        actionLabel = "Update tugas: ${task.title} -> ${newStatus.label}"
                    )
                )
            }
            val payload = filterNulls(
                mapOf(
                    "status" to newStatus.name,
                    "checklist" to newChecklist.take(25),
                    "completionNote" to completionNote?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            eventsCol().document(task.eventId).collection("tasks").document(task.id)
                .update(payload).await()
            localDao.clearPendingSyncForEntity(task.id)
            workspaceRepository.logActivity(uid, "UPDATE_TASK", "TASK", task.id, "Tugas \"${task.title}\" diperbarui ke ${newStatus.label}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(task: EventTask): Result<Unit> {
        val path = "organization/main/events/${task.eventId}/tasks/${task.id}"
        return try {
            val uid = requireUserId()
            eventsCol().document(task.eventId).collection("tasks").document(task.id).delete().await()
            workspaceRepository.logActivity(uid, "DELETE", "TASK", task.id, "Menghapus tugas \"${task.title}\"")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Live Rundown & History Subcollections (BR-04, BR-05, BR-07, BR-08)
    // -------------------------------------------------------------------------
    fun observeRundownForEvent(eventId: String, currentUserId: String): Flow<SyncedCollection<RundownItem>> = flow {
        val path = "organization/main/events/$eventId/rundown"
        emitAll(
            eventsCol().document(eventId).collection("rundown")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    val list = snap.toObjects(RundownItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<RundownItem> { it.sequence }.thenBy { it.startMinutes })
                    SyncedCollection(list, snap.metadata.hasPendingWrites())
                }
                .onEach { synced ->
                    localDao.clearRundownForEvent(eventId)
                    localDao.upsertRundownItems(synced.items.map { it.toLocalEntity(!synced.hasPendingWrites) })
                    if (!synced.hasPendingWrites) {
                        synced.items.forEach { localDao.clearPendingSyncForEntity(it.id) }
                    }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRundownHistory(eventId: String, currentUserId: String): Flow<List<RundownHistory>> = flow {
        val path = "organization/main/events/$eventId/rundownHistory"
        emitAll(
            eventsCol().document(eventId).collection("rundownHistory")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RundownHistory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.changedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRundownItem(
        eventId: String,
        activity: String,
        description: String?,
        startTime: String,
        endTime: String,
        responsibleId: String,
        responsibleName: String,
        sequence: Long
    ): Result<Unit> {
        val path = "organization/main/events/$eventId/rundown"
        return try {
            val uid = requireUserId()
            val cleanActivity = activity.trim().take(150)
            require(cleanActivity.length >= 2) { "Nama kegiatan rundown minimal 2 karakter." }
            // BR-04 & BR-05: Valid startTime/endTime and endTime > startTime
            val startMin = EoFormatters.parseTimeToMinutes(startTime)
                ?: return Result.failure(IllegalArgumentException("BR-04: Format waktu mulai harus HH:mm (contoh 08:30)."))
            val endMin = EoFormatters.parseTimeToMinutes(endTime)
                ?: return Result.failure(IllegalArgumentException("BR-04: Format waktu selesai harus HH:mm (contoh 09:30)."))
            if (endMin <= startMin) {
                return Result.failure(IllegalArgumentException("BR-05: Waktu selesai harus lebih besar dari waktu mulai."))
            }

            val normStart = EoFormatters.normalizeTime(startTime)!!
            val normEnd = EoFormatters.normalizeTime(endTime)!!
            val memberUids = workspaceRepository.getMemberUidsSnapshot()
            val docRef = eventsCol().document(eventId).collection("rundown").document()
            val payload = filterNulls(
                mapOf(
                    "eventId" to eventId,
                    "activity" to cleanActivity,
                    "description" to description?.trim()?.takeIf { it.isNotEmpty() }?.take(600),
                    "startTime" to normStart,
                    "endTime" to normEnd,
                    "startMinutes" to startMin,
                    "endMinutes" to endMin,
                    "responsibleId" to responsibleId.ifBlank { uid },
                    "responsibleName" to responsibleName.ifBlank { currentUserName() }.take(100),
                    "sequence" to sequence.coerceAtLeast(0L),
                    "status" to RundownStatus.UPCOMING.name,
                    "revision" to 1L,
                    "memberUids" to memberUids,
                    "updatedBy" to uid,
                    "updatedByName" to currentUserName().take(100),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            docRef.set(payload).await()
            workspaceRepository.logActivity(uid, "CREATE", "RUNDOWN", docRef.id, "Menambahkan kegiatan rundown: $cleanActivity ($normStart–$normEnd)", memberUids)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Updates Live Rundown status atomically with revision increment & immutable RundownHistory entry (BR-07 & BR-08).
     * When offline, records explicit PendingSyncEntity in Room so UI honestly displays "Belum Tersinkronisasi".
     */
    suspend fun updateRundownStatus(
        item: RundownItem,
        newStatus: RundownStatus,
        note: String? = null
    ): Result<Boolean> {
        val path = "organization/main/events/${item.eventId}/rundown/${item.id}"
        return try {
            val uid = requireUserId()
            val actorName = currentUserName().take(100)
            val nextRevision = item.revision + 1L
            val memberUids = item.memberUids.ifEmpty { workspaceRepository.getMemberUidsSnapshot() }
            val isOnline = networkMonitor.isCurrentlyOnline()

            if (!isOnline) {
                localDao.enqueuePendingSync(
                    PendingSyncEntity(
                        entityType = "RUNDOWN",
                        entityId = item.id,
                        eventId = item.eventId,
                        actionLabel = "${item.activity} -> ${newStatus.label}"
                    )
                )
            }

            val batch = db.batch()
            val rdRef = eventsCol().document(item.eventId).collection("rundown").document(item.id)
            batch.update(
                rdRef,
                mapOf(
                    "status" to newStatus.name,
                    "revision" to nextRevision,
                    "updatedBy" to uid,
                    "updatedByName" to actorName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val histRef = eventsCol().document(item.eventId).collection("rundownHistory").document()
            batch.set(
                histRef,
                filterNulls(
                    mapOf(
                        "eventId" to item.eventId,
                        "rundownItemId" to item.id,
                        "activity" to item.activity.take(150),
                        "previousStatus" to item.status,
                        "newStatus" to newStatus.name,
                        "note" to note?.trim()?.takeIf { it.isNotEmpty() }?.take(400),
                        "changedBy" to uid,
                        "changedByName" to actorName,
                        "revision" to nextRevision,
                        "memberUids" to memberUids,
                        "changedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()

            if (isOnline) {
                localDao.clearPendingSyncForEntity(item.id)
            }
            workspaceRepository.logActivity(
                uid,
                "RUNDOWN_STATUS",
                "RUNDOWN",
                item.id,
                "Rundown \"${item.activity}\" -> ${newStatus.label} (rev $nextRevision)",
                memberUids
            )
            // Returns true if confirmed online, false if queued locally offline
            Result.success(isOnline)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRundownItem(item: RundownItem): Result<Unit> {
        val path = "organization/main/events/${item.eventId}/rundown/${item.id}"
        return try {
            val uid = requireUserId()
            eventsCol().document(item.eventId).collection("rundown").document(item.id).delete().await()
            workspaceRepository.logActivity(uid, "DELETE", "RUNDOWN", item.id, "Menghapus kegiatan rundown \"${item.activity}\"")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Technical Meetings Subcollection
    // -------------------------------------------------------------------------
    fun observeMeetingsForEvent(eventId: String, currentUserId: String): Flow<List<TechnicalMeeting>> = flow {
        val path = "organization/main/events/$eventId/meetings"
        emitAll(
            eventsCol().document(eventId).collection("meetings")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TechnicalMeeting::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createMeeting(
        eventId: String,
        title: String,
        schedule: String,
        location: String,
        participants: List<String>,
        decisions: String,
        actionItems: List<String>,
        status: MeetingStatus
    ): Result<Unit> {
        val path = "organization/main/events/$eventId/meetings"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(150)
            require(cleanTitle.length >= 2) { "Judul technical meeting wajib diisi." }
            require(schedule.trim().length >= 3) { "Jadwal meeting wajib diisi." }
            require(location.trim().isNotEmpty()) { "Lokasi meeting wajib diisi." }

            val memberUids = workspaceRepository.getMemberUidsSnapshot()
            val docRef = eventsCol().document(eventId).collection("meetings").document()
            docRef.set(
                mapOf(
                    "eventId" to eventId,
                    "title" to cleanTitle,
                    "schedule" to schedule.trim().take(60),
                    "location" to location.trim().take(150),
                    "participants" to participants.map { it.trim() }.filter { it.isNotEmpty() }.take(30),
                    "decisions" to decisions.trim().take(2000),
                    "actionItems" to actionItems.map { it.trim() }.filter { it.isNotEmpty() }.take(30),
                    "status" to status.name,
                    "memberUids" to memberUids,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            workspaceRepository.logActivity(uid, "CREATE", "MEETING", docRef.id, "Menambahkan Technical Meeting: $cleanTitle", memberUids)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMeetingDecisions(
        meeting: TechnicalMeeting,
        decisions: String,
        actionItems: List<String>,
        status: MeetingStatus
    ): Result<Unit> {
        val path = "organization/main/events/${meeting.eventId}/meetings/${meeting.id}"
        return try {
            val uid = requireUserId()
            eventsCol().document(meeting.eventId).collection("meetings").document(meeting.id).update(
                mapOf(
                    "decisions" to decisions.trim().take(2000),
                    "actionItems" to actionItems.map { it.trim() }.filter { it.isNotEmpty() }.take(30),
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            workspaceRepository.logActivity(uid, "UPDATE", "MEETING", meeting.id, "Memperbarui keputusan meeting \"${meeting.title}\"")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Event Vendors & Documents Subcollections
    // -------------------------------------------------------------------------
    fun observeEventVendors(eventId: String, currentUserId: String): Flow<List<EventVendor>> = flow {
        val path = "organization/main/events/$eventId/vendors"
        emitAll(
            eventsCol().document(eventId).collection("vendors")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(EventVendor::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.vendorName.lowercase() }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun assignVendorToEvent(
        eventId: String,
        vendorId: String,
        vendorName: String,
        service: String,
        contractValue: Long,
        paymentStatus: VendorPaymentStatus,
        notes: String?
    ): Result<Unit> {
        val path = "organization/main/events/$eventId/vendors"
        return try {
            val uid = requireUserId()
            require(vendorName.trim().isNotEmpty()) { "Vendor wajib dipilih." }
            require(contractValue >= 0L) { "Nilai kontrak tidak boleh negatif." }
            val memberUids = workspaceRepository.getMemberUidsSnapshot()
            val docRef = eventsCol().document(eventId).collection("vendors").document()
            docRef.set(
                filterNulls(
                    mapOf(
                        "eventId" to eventId,
                        "vendorId" to vendorId.ifBlank { docRef.id },
                        "vendorName" to vendorName.trim().take(120),
                        "service" to service.trim().ifEmpty { "Layanan Vendor" }.take(100),
                        "contractValue" to contractValue,
                        "paymentStatus" to paymentStatus.name,
                        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                        "memberUids" to memberUids,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
            workspaceRepository.logActivity(uid, "ASSIGN_VENDOR", "EVENT_VENDOR", docRef.id, "Menugaskan vendor $vendorName (${EoFormatters.formatRupiah(contractValue)})", memberUids)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEventVendorPayment(
        eventVendor: EventVendor,
        newPaymentStatus: VendorPaymentStatus
    ): Result<Unit> {
        val path = "organization/main/events/${eventVendor.eventId}/vendors/${eventVendor.id}"
        return try {
            val uid = requireUserId()
            eventsCol().document(eventVendor.eventId).collection("vendors").document(eventVendor.id)
                .update(
                    mapOf(
                        "paymentStatus" to newPaymentStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            workspaceRepository.logActivity(uid, "UPDATE", "EVENT_VENDOR", eventVendor.id, "Status pembayaran vendor ${eventVendor.vendorName} -> ${newPaymentStatus.label}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeEventDocuments(eventId: String, currentUserId: String): Flow<List<EventDocument>> = flow {
        val path = "organization/main/events/$eventId/documents"
        emitAll(
            eventsCol().document(eventId).collection("documents")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(EventDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addEventDocument(
        eventId: String,
        title: String,
        docType: String,
        fileUrl: String?,
        notes: String?
    ): Result<Unit> {
        val path = "organization/main/events/$eventId/documents"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(150)
            require(cleanTitle.length >= 2) { "Judul dokumen minimal 2 karakter." }
            val memberUids = workspaceRepository.getMemberUidsSnapshot()
            val docRef = eventsCol().document(eventId).collection("documents").document()
            docRef.set(
                filterNulls(
                    mapOf(
                        "eventId" to eventId,
                        "title" to cleanTitle,
                        "docType" to docType.trim().ifEmpty { "Dokumen" }.take(60),
                        "fileUrl" to fileUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                        "memberUids" to memberUids,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
            workspaceRepository.logActivity(uid, "CREATE", "DOCUMENT", docRef.id, "Menambahkan dokumen acara: $cleanTitle", memberUids)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Transactions Subcollection (BR-09, BR-10, BR-11)
    // -------------------------------------------------------------------------
    fun observeTransactionsForEvent(
        eventId: String,
        currentUserId: String
    ): Flow<SyncedCollection<EventTransaction>> = flow {
        val path = "organization/main/events/$eventId/transactions"
        emitAll(
            eventsCol().document(eventId).collection("transactions")
                .whereArrayContains("financeAccessUids", currentUserId)
                .snapshots()
                .map { snap ->
                    val list = snap.toObjects(EventTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    SyncedCollection(list, snap.metadata.hasPendingWrites())
                }
                .onEach { synced ->
                    localDao.clearTransactionsForEvent(eventId)
                    localDao.upsertTransactions(synced.items.map { it.toLocalEntity(!synced.hasPendingWrites) })
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createTransaction(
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
    ): Result<Unit> {
        val path = "organization/main/events/$eventId/transactions"
        return try {
            val uid = requireUserId()
            require(eventId.isNotBlank()) { "Acara wajib dipilih untuk mencatat transaksi." }
            require(amount > 0L) { "Nominal transaksi harus lebih dari Rp 0." }
            val cleanDesc = description.trim().take(400)
            require(cleanDesc.isNotEmpty()) { "Deskripsi transaksi wajib diisi." }
            val cleanCat = category.trim().ifEmpty { "Operasional" }.take(80)
            val cleanDate = date.trim().ifEmpty { EoFormatters.todayDateLabel() }.take(40)

            val memberUids = workspaceRepository.getMemberUidsSnapshot()
            val txRef = eventsCol().document(eventId).collection("transactions").document()
            val batch = db.batch()
            batch.set(
                txRef,
                filterNulls(
                    mapOf(
                        "eventId" to eventId,
                        "eventName" to eventName.take(150),
                        "type" to type.name,
                        "category" to cleanCat,
                        "amount" to amount,
                        "description" to cleanDesc,
                        "date" to cleanDate,
                        "paymentStatus" to paymentStatus.name,
                        "receiptUri" to receiptUri?.takeIf { it.isNotBlank() }?.take(500),
                        "receiptNote" to receiptNote?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
                        "memberUids" to memberUids,
                        "financeAccessUids" to memberUids,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            // Mark event as having transactions to enforce BR-11 archive protection
            batch.update(
                eventsCol().document(eventId),
                mapOf(
                    "hasTransactions" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            workspaceRepository.logActivity(
                uid,
                "CREATE",
                "TRANSACTION",
                txRef.id,
                "${type.label} ${EoFormatters.formatRupiah(amount)} — $cleanDesc ($eventName)",
                memberUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Updates a transaction while strictly enforcing BR-10:
     * Approved or Paid expenses CANNOT be modified without an auditNote (>= 3 chars).
     */
    suspend fun updateTransaction(
        tx: EventTransaction,
        newAmount: Long,
        newPaymentStatus: PaymentStatus,
        auditNote: String?
    ): Result<Unit> {
        val path = "organization/main/events/${tx.eventId}/transactions/${tx.id}"
        return try {
            val uid = requireUserId()
            require(newAmount > 0L) { "Nominal transaksi harus lebih dari Rp 0." }
            val isApprovedExpense = tx.typeEnum() == TransactionType.EXPENSE &&
                (tx.paymentStatusEnum() == PaymentStatus.APPROVED || tx.paymentStatusEnum() == PaymentStatus.PAID)
            val cleanAudit = auditNote?.trim()?.take(500)
            if (isApprovedExpense && (cleanAudit.isNullOrBlank() || cleanAudit.length < 3)) {
                return Result.failure(
                    IllegalArgumentException("BR-10: Pengeluaran yang sudah disetujui/lunas wajib menyertakan catatan audit perubahan (min. 3 karakter).")
                )
            }
            val payload = filterNulls(
                mapOf(
                    "amount" to newAmount,
                    "paymentStatus" to newPaymentStatus.name,
                    "auditNote" to cleanAudit?.takeIf { it.isNotEmpty() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            eventsCol().document(tx.eventId).collection("transactions").document(tx.id)
                .update(payload).await()
            workspaceRepository.logActivity(
                uid,
                "UPDATE_TX",
                "TRANSACTION",
                tx.id,
                "Revisi transaksi ${tx.description}: ${EoFormatters.formatRupiah(newAmount)} (${newPaymentStatus.label})" +
                    (if (!cleanAudit.isNullOrBlank()) " · Audit: $cleanAudit" else "")
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun EventTask.toLocalEntity(synced: Boolean) = CachedTaskEntity(
        id = id,
        eventId = eventId,
        eventName = eventName,
        title = title,
        description = description,
        assignedTo = assignedTo,
        assignedToName = assignedToName,
        priority = priority,
        deadline = deadline,
        status = status,
        checklistSerialized = checklist.joinToString("\n"),
        completionNote = completionNote,
        updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
        syncedWithServer = synced
    )

    private fun RundownItem.toLocalEntity(synced: Boolean) = CachedRundownEntity(
        id = id,
        eventId = eventId,
        activity = activity,
        description = description,
        startTime = startTime,
        endTime = endTime,
        startMinutes = startMinutes,
        endMinutes = endMinutes,
        responsibleId = responsibleId,
        responsibleName = responsibleName,
        sequence = sequence,
        status = status,
        revision = revision,
        updatedBy = updatedBy,
        updatedByName = updatedByName,
        updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
        syncedWithServer = synced
    )

    private fun EventTransaction.toLocalEntity(synced: Boolean) = CachedTransactionEntity(
        id = id,
        eventId = eventId,
        eventName = eventName,
        type = type,
        category = category,
        amount = amount,
        description = description,
        date = date,
        paymentStatus = paymentStatus,
        receiptUri = receiptUri,
        receiptNote = receiptNote,
        auditNote = auditNote,
        updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
        syncedWithServer = synced
    )
}
