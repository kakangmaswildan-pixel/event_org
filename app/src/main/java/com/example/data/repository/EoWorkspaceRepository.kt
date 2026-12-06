package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.common.OperationType
import com.example.core.common.handleFirestoreError
import com.example.domain.model.ActivityLog
import com.example.domain.model.Client
import com.example.domain.model.EventStatus
import com.example.domain.model.InventoryAvailability
import com.example.domain.model.InventoryCondition
import com.example.domain.model.InventoryItem
import com.example.domain.model.MeetingStatus
import com.example.domain.model.Organization
import com.example.domain.model.OrganizationMember
import com.example.domain.model.PaymentStatus
import com.example.domain.model.RundownStatus
import com.example.domain.model.TaskPriority
import com.example.domain.model.TaskStatus
import com.example.domain.model.TransactionType
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.domain.model.Vendor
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
import kotlinx.coroutines.tasks.await

class EoWorkspaceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun orgDoc() = db.collection("organization").document("main")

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

    /**
     * Ensures user profile and single organization (/organization/main) exist.
     * The very first user automatically becomes OWNER of the organization.
     */
    suspend fun ensureWorkspaceBootstrapped(): Result<OrganizationMember> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val user = auth.currentUser!!
        val displayName = currentUserName().take(100)
        val email = (user.email ?: "user@eomanager.id").take(150)
        val photoUrl = user.photoUrl?.toString()?.take(500)

        return try {
            // 1. Ensure private user profile (/users/{uid})
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                val userPayload = filterNulls(
                    mapOf(
                        "userId" to uid,
                        "name" to displayName,
                        "email" to email,
                        "photoUrl" to photoUrl,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                userRef.set(userPayload).await()
            }

            // 2. Check /organization/main
            val orgSnap = orgDoc().get().await()
            val memberRef = orgDoc().collection("members").document(uid)

            if (!orgSnap.exists()) {
                // First user creates the organization & OWNER membership atomically
                val batch = db.batch()
                batch.set(
                    orgDoc(),
                    mapOf(
                        "name" to "EO Manager Studio",
                        "ownerId" to uid,
                        "description" to "Ruang kerja operasional kolaboratif tim Event Organizer",
                        "memberUids" to listOf(uid),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    memberRef,
                    mapOf(
                        "userId" to uid,
                        "name" to displayName,
                        "email" to email,
                        "role" to UserRole.OWNER.name,
                        "status" to "ACTIVE",
                        "memberUids" to listOf(uid),
                        "joinedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            }

            val memberSnap = memberRef.get().await()
            val member = if (memberSnap.exists()) {
                memberSnap.toObject(
                    OrganizationMember::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: OrganizationMember(
                    id = uid,
                    userId = uid,
                    name = displayName,
                    email = email,
                    role = UserRole.OWNER.name,
                    status = "ACTIVE",
                    memberUids = listOf(uid)
                )
            } else {
                // Org exists but current user wasn't added yet; if user is owner/bootstrapped admin, self-register
                val existingMemberUids = (orgSnap.get("memberUids") as? List<*>)
                    ?.filterIsInstance<String>()
                    ?.plus(uid)
                    ?.distinct()
                    ?.take(50)
                    ?: listOf(uid)
                val fallbackMember = OrganizationMember(
                    id = uid,
                    userId = uid,
                    name = displayName,
                    email = email,
                    role = UserRole.STAFF.name,
                    status = "ACTIVE",
                    memberUids = existingMemberUids
                )
                runCatching {
                    memberRef.set(
                        mapOf(
                            "userId" to uid,
                            "name" to displayName,
                            "email" to email,
                            "role" to UserRole.OWNER.name,
                            "status" to "ACTIVE",
                            "memberUids" to existingMemberUids,
                            "joinedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                fallbackMember
            }

            Result.success(member)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "organization/main")
            Result.failure(e)
        }
    }

    fun observeOrganization(currentUserId: String): Flow<Organization?> = flow {
        val path = "organization/main"
        emitAll(
            orgDoc().snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(Organization::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeCurrentMember(currentUserId: String): Flow<OrganizationMember?> = flow {
        val path = "organization/main/members/$currentUserId"
        emitAll(
            orgDoc().collection("members").document(currentUserId).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(OrganizationMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMembers(currentUserId: String): Flow<List<OrganizationMember>> = flow {
        val path = "organization/main/members"
        emitAll(
            orgDoc().collection("members")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OrganizationMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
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

    fun observeClients(currentUserId: String): Flow<List<Client>> = flow {
        val path = "organization/main/clients"
        emitAll(
            orgDoc().collection("clients")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Client::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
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

    fun observeVendors(currentUserId: String): Flow<List<Vendor>> = flow {
        val path = "organization/main/vendors"
        emitAll(
            orgDoc().collection("vendors")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Vendor::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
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

    fun observeInventory(currentUserId: String): Flow<List<InventoryItem>> = flow {
        val path = "organization/main/inventory"
        emitAll(
            orgDoc().collection("inventory")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(InventoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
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

    fun observeActivityLogs(currentUserId: String): Flow<List<ActivityLog>> = flow {
        val path = "organization/main/activityLogs"
        emitAll(
            orgDoc().collection("activityLogs")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.timestamp ?: Timestamp(0, 0) }
                        .take(50)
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

    suspend fun getMemberUidsSnapshot(): List<String> {
        val uid = requireUserId()
        return runCatching {
            val snap = orgDoc().get().await()
            val list = (snap.get("memberUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            (list + uid).distinct().take(50)
        }.getOrDefault(listOf(uid))
    }

    suspend fun updateOrganizationProfile(name: String, description: String): Result<Unit> {
        val path = "organization/main"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            require(cleanName.length >= 2) { "Nama organisasi minimal 2 karakter." }
            orgDoc().update(
                mapOf(
                    "name" to cleanName,
                    "description" to description.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logActivity(uid, "UPDATE", "ORGANIZATION", "main", "Memperbarui profil organisasi menjadi $cleanName")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addTeamMember(
        name: String,
        email: String,
        phone: String?,
        role: UserRole
    ): Result<Unit> {
        val colPath = "organization/main/members"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            val cleanEmail = email.trim().take(150)
            require(cleanName.isNotEmpty()) { "Nama anggota wajib diisi." }
            require(cleanEmail.length >= 3 && cleanEmail.contains("@")) { "Email anggota tidak valid." }

            val memberUids = getMemberUidsSnapshot()
            val docRef = orgDoc().collection("members").document()
            val payload = filterNulls(
                mapOf(
                    "userId" to "",
                    "name" to cleanName,
                    "email" to cleanEmail,
                    "phone" to phone?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
                    "role" to role.name,
                    "status" to "ACTIVE",
                    "memberUids" to memberUids,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            docRef.set(payload).await()
            logActivity(uid, "CREATE", "MEMBER", docRef.id, "Menambahkan $cleanName (${role.label}) ke tim")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, colPath)
            Result.failure(e)
        }
    }

    suspend fun updateMemberRoleAndStatus(
        memberId: String,
        role: UserRole,
        status: String
    ): Result<Unit> {
        val path = "organization/main/members/$memberId"
        return try {
            val uid = requireUserId()
            require(memberId.isNotBlank()) { "ID anggota tidak valid." }
            orgDoc().collection("members").document(memberId).update(
                mapOf(
                    "role" to role.name,
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logActivity(uid, "UPDATE_ROLE", "MEMBER", memberId, "Mengubah peran anggota menjadi ${role.label} ($status)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTeamMember(memberId: String, memberName: String): Result<Unit> {
        val path = "organization/main/members/$memberId"
        return try {
            val uid = requireUserId()
            require(memberId != uid) { "Anda tidak dapat menghapus akun Anda sendiri." }
            orgDoc().collection("members").document(memberId).delete().await()
            logActivity(uid, "DELETE", "MEMBER", memberId, "Menghapus $memberName dari daftar tim")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addClient(
        name: String,
        phone: String,
        email: String?,
        address: String?,
        notes: String?
    ): Result<Unit> {
        val path = "organization/main/clients"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(120)
            val cleanPhone = phone.trim().take(40)
            require(cleanName.isNotEmpty()) { "Nama klien wajib diisi." }
            require(cleanPhone.length >= 3) { "Nomor telepon klien wajib diisi." }
            val memberUids = getMemberUidsSnapshot()
            val docRef = orgDoc().collection("clients").document()
            val payload = filterNulls(
                mapOf(
                    "name" to cleanName,
                    "phone" to cleanPhone,
                    "email" to email?.trim()?.takeIf { it.isNotEmpty() }?.take(150),
                    "address" to address?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
                    "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                    "createdBy" to uid,
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            docRef.set(payload).await()
            logActivity(uid, "CREATE", "CLIENT", docRef.id, "Menambahkan klien baru: $cleanName")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteClient(clientId: String, clientName: String): Result<Unit> {
        val path = "organization/main/clients/$clientId"
        return try {
            val uid = requireUserId()
            orgDoc().collection("clients").document(clientId).delete().await()
            logActivity(uid, "DELETE", "CLIENT", clientId, "Menghapus data klien $clientName")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addVendor(
        name: String,
        service: String,
        contact: String,
        phone: String,
        notes: String?
    ): Result<Unit> {
        val path = "organization/main/vendors"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(120)
            val cleanService = service.trim().take(100)
            val cleanContact = contact.trim().take(100)
            val cleanPhone = phone.trim().take(40)
            require(cleanName.isNotEmpty()) { "Nama vendor wajib diisi." }
            require(cleanService.isNotEmpty()) { "Layanan vendor wajib diisi." }
            require(cleanContact.isNotEmpty()) { "Nama kontak PIC vendor wajib diisi." }
            require(cleanPhone.length >= 3) { "Nomor telepon vendor wajib diisi." }

            val memberUids = getMemberUidsSnapshot()
            val docRef = orgDoc().collection("vendors").document()
            val payload = filterNulls(
                mapOf(
                    "name" to cleanName,
                    "service" to cleanService,
                    "contact" to cleanContact,
                    "phone" to cleanPhone,
                    "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                    "createdBy" to uid,
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            docRef.set(payload).await()
            logActivity(uid, "CREATE", "VENDOR", docRef.id, "Menambahkan vendor internal: $cleanName ($cleanService)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVendor(vendorId: String, vendorName: String): Result<Unit> {
        val path = "organization/main/vendors/$vendorId"
        return try {
            val uid = requireUserId()
            orgDoc().collection("vendors").document(vendorId).delete().await()
            logActivity(uid, "DELETE", "VENDOR", vendorId, "Menghapus vendor $vendorName")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addInventoryItem(
        name: String,
        category: String,
        quantity: Long,
        condition: InventoryCondition,
        availability: InventoryAvailability,
        notes: String?
    ): Result<Unit> {
        val path = "organization/main/inventory"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(120)
            val cleanCategory = category.trim().take(80)
            require(cleanName.isNotEmpty()) { "Nama perlengkapan wajib diisi." }
            require(cleanCategory.isNotEmpty()) { "Kategori perlengkapan wajib diisi." }
            require(quantity >= 0L) { "Jumlah tidak boleh negatif." }

            val memberUids = getMemberUidsSnapshot()
            val docRef = orgDoc().collection("inventory").document()
            val payload = filterNulls(
                mapOf(
                    "name" to cleanName,
                    "category" to cleanCategory,
                    "quantity" to quantity,
                    "condition" to condition.name,
                    "availability" to availability.name,
                    "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                    "createdBy" to uid,
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            docRef.set(payload).await()
            logActivity(uid, "CREATE", "INVENTORY", docRef.id, "Menambahkan inventaris: $cleanName ($quantity unit)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateInventoryStatus(
        itemId: String,
        quantity: Long,
        condition: InventoryCondition,
        availability: InventoryAvailability
    ): Result<Unit> {
        val path = "organization/main/inventory/$itemId"
        return try {
            val uid = requireUserId()
            orgDoc().collection("inventory").document(itemId).update(
                mapOf(
                    "quantity" to quantity.coerceAtLeast(0L),
                    "condition" to condition.name,
                    "availability" to availability.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logActivity(uid, "UPDATE", "INVENTORY", itemId, "Memperbarui status inventaris (${availability.label})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteInventoryItem(itemId: String, itemName: String): Result<Unit> {
        val path = "organization/main/inventory/$itemId"
        return try {
            val uid = requireUserId()
            orgDoc().collection("inventory").document(itemId).delete().await()
            logActivity(uid, "DELETE", "INVENTORY", itemId, "Menghapus inventaris $itemName")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun logActivity(
        userId: String,
        action: String,
        entityType: String,
        entityId: String,
        summary: String,
        memberUidsOverride: List<String>? = null
    ) {
        runCatching {
            val memberUids = memberUidsOverride ?: getMemberUidsSnapshot()
            val ref = orgDoc().collection("activityLogs").document()
            ref.set(
                mapOf(
                    "userId" to userId,
                    "userName" to currentUserName().take(100),
                    "action" to action.take(60),
                    "entityType" to entityType.take(60),
                    "entityId" to entityId.take(128),
                    "summary" to summary.take(300),
                    "memberUids" to memberUids,
                    "timestamp" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    /**
     * Optional one-tap sample data seeder requested by user in clarifying answers.
     * Populates realistic Indonesian EO operations data (Wedding Andi & Sinta, Seminar Teknologi).
     */
    suspend fun seedSampleWorkspaceData(): Result<Unit> {
        val path = "organization/main"
        return try {
            val uid = requireUserId()
            val ownerName = currentUserName().take(100)
            val memberUids = getMemberUidsSnapshot()

            // Team roster members
            val m1 = orgDoc().collection("members").document()
            val m2 = orgDoc().collection("members").document()
            val m3 = orgDoc().collection("members").document()

            // Clients
            val c1 = orgDoc().collection("clients").document()
            val c2 = orgDoc().collection("clients").document()

            // Vendors
            val v1 = orgDoc().collection("vendors").document()
            val v2 = orgDoc().collection("vendors").document()
            val v3 = orgDoc().collection("vendors").document()

            // Inventory
            val inv1 = orgDoc().collection("inventory").document()
            val inv2 = orgDoc().collection("inventory").document()
            val inv3 = orgDoc().collection("inventory").document()

            // Events
            val evt1 = orgDoc().collection("events").document()
            val evt2 = orgDoc().collection("events").document()

            // Batch 1: Org-level records & Events
            val batch1 = db.batch()
            batch1.set(
                m1,
                mapOf(
                    "userId" to "",
                    "name" to "Rina Pratiwi",
                    "email" to "rina.manager@eostudio.id",
                    "phone" to "0812-8800-1122",
                    "role" to UserRole.MANAGER.name,
                    "status" to "ACTIVE",
                    "memberUids" to memberUids,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch1.set(
                m2,
                mapOf(
                    "userId" to "",
                    "name" to "Dimas Saputra",
                    "email" to "dimas.crew@eostudio.id",
                    "phone" to "0813-7744-9901",
                    "role" to UserRole.STAFF.name,
                    "status" to "ACTIVE",
                    "memberUids" to memberUids,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch1.set(
                m3,
                mapOf(
                    "userId" to "",
                    "name" to "Sari Lestari",
                    "email" to "sari.finance@eostudio.id",
                    "phone" to "0811-2233-4455",
                    "role" to UserRole.FINANCE.name,
                    "status" to "ACTIVE",
                    "memberUids" to memberUids,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch1.set(
                c1,
                mapOf(
                    "name" to "Keluarga Andi & Sinta",
                    "phone" to "0812-3456-7890",
                    "email" to "andi.sinta@mail.id",
                    "address" to "Jl. Kemang Raya No. 18, Jakarta Selatan",
                    "notes" to "Konsep adat modern & resepsi 500 tamu",
                    "createdBy" to uid,
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch1.set(
                c2,
                mapOf(
                    "name" to "PT Inovasi Digital Nusantara",
                    "phone" to "021-5501-8899",
                    "email" to "event@inovasidigital.co.id",
                    "address" to "SCBD Lot 14, Jakarta Pusat",
                    "notes" to "Seminar tahunan teknologi & pameran startup",
                    "createdBy" to uid,
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch1.set(
                v1,
                mapOf(
                    "name" to "Aura Dekorasi & Floral",
                    "service" to "Dekorasi Panggung & Pelaminan",
                    "contact" to "Hendra Wijaya",
                    "phone" to "0815-9000-3120",
                    "notes" to "Loading H-1 mulai pukul 22.00 WIB",
                    "createdBy" to uid,
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch1.set(
                v2,
                mapOf(
                    "name" to "Harmoni Pro Sound & Lighting",
                    "service" to "Sound System & Lighting",
                    "contact" to "Bagas Prakoso",
                    "phone" to "0817-6211-0404",
                    "notes" to "Paket 15.000 watt + 4 wireless mic + lighting beam",
                    "createdBy" to uid,
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch1.set(
                v3,
                mapOf(
                    "name" to "Rasa Nusantara Catering",
                    "service" to "Katering & Coffee Break",
                    "contact" to "Ibu Ratna",
                    "phone" to "0818-4510-7788",
                    "notes" to "Minimum order 300 pax, test food H-14",
                    "createdBy" to uid,
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch1.set(
                inv1,
                mapOf(
                    "name" to "Handy Talky Motorola UV-82",
                    "category" to "Komunikasi Kru",
                    "quantity" to 12L,
                    "condition" to InventoryCondition.GOOD.name,
                    "availability" to InventoryAvailability.IN_USE.name,
                    "notes" to "Lengkap dengan headset & charger dock",
                    "createdBy" to uid,
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch1.set(
                inv2,
                mapOf(
                    "name" to "Tablet Cue Timer & Stage Stand",
                    "category" to "Stage Management",
                    "quantity" to 4L,
                    "condition" to InventoryCondition.GOOD.name,
                    "availability" to InventoryAvailability.AVAILABLE.name,
                    "notes" to "Untuk kontrol Live Rundown di FOH & backstage",
                    "createdBy" to uid,
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch1.set(
                inv3,
                mapOf(
                    "name" to "Kabel Roll Heavy Duty 25m",
                    "category" to "Kelistrikan",
                    "quantity" to 6L,
                    "condition" to InventoryCondition.MAINTENANCE.name,
                    "availability" to InventoryAvailability.RESERVED.name,
                    "notes" to "1 unit perlu cek soket sebelum acara",
                    "createdBy" to uid,
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch1.set(
                evt1,
                mapOf(
                    "name" to "Wedding Andi & Sinta",
                    "category" to "Pernikahan",
                    "clientId" to c1.id,
                    "clientName" to "Keluarga Andi & Sinta",
                    "managerId" to uid,
                    "managerName" to ownerName,
                    "eventDate" to "12 Desember 2026",
                    "location" to "Grand Ballroom Hotel Mulia, Jakarta",
                    "description" to "Akad nikah pagi dan resepsi siang untuk 500 tamu undangan dengan live acoustic band.",
                    "budget" to 45000000L,
                    "status" to EventStatus.PREPARATION.name,
                    "liveModeActive" to false,
                    "hasTransactions" to true,
                    "memberUids" to memberUids,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch1.set(
                evt2,
                mapOf(
                    "name" to "Seminar Teknologi 2026",
                    "category" to "Seminar",
                    "clientId" to c2.id,
                    "clientName" to "PT Inovasi Digital Nusantara",
                    "managerId" to uid,
                    "managerName" to ownerName,
                    "eventDate" to "18 Desember 2026",
                    "location" to "Balai Kartini Exhibition Hall",
                    "description" to "Konferensi teknologi nasional 300 peserta, 3 sesi panel, dan expo 10 booth.",
                    "budget" to 30000000L,
                    "status" to EventStatus.PLANNING.name,
                    "liveModeActive" to false,
                    "hasTransactions" to true,
                    "memberUids" to memberUids,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch1.commit().await()

            // Batch 2: Subcollections (Tasks, Rundown, Meetings, Vendors, Docs, Transactions)
            val batch2 = db.batch()

            // Tasks for Event 1 (3 tasks: 2 DONE, 1 IN_PROGRESS)
            val tasksEvt1 = listOf(
                Triple("Finalisasi Layout Ballroom & Seating VIP", TaskStatus.DONE, listOf("[x] Denah meja VIP", "[x] Jalur kirab pengantin", "[x] Area foto booth")),
                Triple("Soundcheck Band & Uji Mikrofon MC", TaskStatus.DONE, listOf("[x] Cek 4 mic wireless", "[x] Monitor panggung")),
                Triple("Koordinasi Loading Dekorasi H-1", TaskStatus.IN_PROGRESS, listOf("[x] Izin loading gedung", "[ ] Serah terima kunci ballroom", "[ ] Cek titik listrik utama"))
            )
            tasksEvt1.forEachIndexed { idx, (title, st, cl) ->
                batch2.set(
                    evt1.collection("tasks").document(),
                    mapOf(
                        "eventId" to evt1.id,
                        "eventName" to "Wedding Andi & Sinta",
                        "title" to title,
                        "description" to "Persiapan operasional utama untuk kelancaran acara.",
                        "assignedTo" to uid,
                        "assignedToName" to if (idx == 2) "Dimas Saputra" else ownerName,
                        "priority" to if (idx == 2) TaskPriority.URGENT.name else TaskPriority.HIGH.name,
                        "deadline" to "11 Desember 2026",
                        "status" to st.name,
                        "checklist" to cl,
                        "memberUids" to memberUids,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Tasks for Event 2 (2 tasks: TODO)
            val tasksEvt2 = listOf(
                Triple("Konfirmasi Materi Slide Pembicara Utama", TaskStatus.TODO, listOf("[ ] Kumpulkan deck keynote", "[ ] Uji HDMI proyektor LED")),
                Triple("Pengadaan Goodie Bag & Lanyard Peserta", TaskStatus.IN_PROGRESS, listOf("[x] Approval desain lanyard", "[ ] Pengiriman 300 goodie bag"))
            )
            tasksEvt2.forEachIndexed { idx, (title, st, cl) ->
                batch2.set(
                    evt2.collection("tasks").document(),
                    mapOf(
                        "eventId" to evt2.id,
                        "eventName" to "Seminar Teknologi 2026",
                        "title" to title,
                        "description" to "Koordinasi pra-acara bersama panitia klien.",
                        "assignedTo" to uid,
                        "assignedToName" to if (idx == 0) "Rina Pratiwi" else ownerName,
                        "priority" to TaskPriority.MEDIUM.name,
                        "deadline" to "16 Desember 2026",
                        "status" to st.name,
                        "checklist" to cl,
                        "memberUids" to memberUids,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Rundown for Event 1 (Wedding Andi & Sinta)
            data class SampleRd(
                val act: String, val desc: String, val start: String, val end: String,
                val sMin: Long, val eMin: Long, val pic: String, val status: RundownStatus
            )
            val sampleRundowns = listOf(
                SampleRd("Briefing Kru & Cek HT", "Pembagian kanal HT (Ch 1 Stage, Ch 2 FOH, Ch 3 VIP)", "06:30", "07:15", 390, 435, ownerName, RundownStatus.COMPLETED),
                SampleRd("Persiapan Akad & Kedatangan Penghulu", "Pastikan meja akad, mikrofon, dan saksi siap", "07:15", "08:00", 435, 480, "Rina Pratiwi", RundownStatus.COMPLETED),
                SampleRd("Prosesi Akad Nikah", "Ijab kabul, doa, dan penyerahan mahar", "08:00", "09:30", 480, 570, ownerName, RundownStatus.IN_PROGRESS),
                SampleRd("Sesi Foto Keluarga Inti", "Pengaturan antrean foto keluarga mempelai", "09:30", "10:15", 570, 615, "Dimas Saputra", RundownStatus.UPCOMING),
                SampleRd("Kirab Pengantin & Pembukaan Resepsi", "Cue musik masuk, spotlight panggung, MC opening", "10:30", "11:15", 630, 675, "Rina Pratiwi", RundownStatus.UPCOMING),
                SampleRd("Ramah Tamah & Live Music", "Kontrol alur katering VIP dan hiburan panggung", "11:15", "13:30", 675, 810, "Dimas Saputra", RundownStatus.UPCOMING)
            )
            sampleRundowns.forEachIndexed { idx, rd ->
                batch2.set(
                    evt1.collection("rundown").document(),
                    mapOf(
                        "eventId" to evt1.id,
                        "activity" to rd.act,
                        "description" to rd.desc,
                        "startTime" to rd.start,
                        "endTime" to rd.end,
                        "startMinutes" to rd.sMin,
                        "endMinutes" to rd.eMin,
                        "responsibleId" to uid,
                        "responsibleName" to rd.pic,
                        "sequence" to (idx + 1).toLong(),
                        "status" to rd.status.name,
                        "revision" to 1L,
                        "memberUids" to memberUids,
                        "updatedBy" to uid,
                        "updatedByName" to ownerName,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Technical Meeting for Event 1
            batch2.set(
                evt1.collection("meetings").document(),
                mapOf(
                    "eventId" to evt1.id,
                    "title" to "Technical Meeting Final Vendor & Keluarga",
                    "schedule" to "08 Desember 2026 · 14:00 WIB",
                    "location" to "Meeting Room Hotel Mulia Lt. 2",
                    "participants" to listOf(ownerName, "Rina Pratiwi", "Aura Dekorasi", "Harmoni Sound", "Keluarga Andi"),
                    "decisions" to "Loading dekorasi dimulai 11 Des pukul 22.00. Jalur masuk tamu VIP dipisahkan lewat pintu Timur. Soundcheck band selesai maksimal 07.00 pagi.",
                    "actionItems" to listOf("Kirim denah final ke pihak gedung", "Konfirmasi daftar 20 nama tamu VIP", "Siapkan 2 mic cadangan di meja FOH"),
                    "status" to MeetingStatus.COMPLETED.name,
                    "memberUids" to memberUids,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Event Vendors for Event 1
            batch2.set(
                evt1.collection("vendors").document(),
                mapOf(
                    "eventId" to evt1.id,
                    "vendorId" to v1.id,
                    "vendorName" to "Aura Dekorasi & Floral",
                    "service" to "Dekorasi Panggung & Pelaminan",
                    "contractValue" to 15000000L,
                    "paymentStatus" to VendorPaymentStatus.DP_PAID.name,
                    "notes" to "DP 50% sudah ditransfer, pelunasan H-3",
                    "memberUids" to memberUids,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch2.set(
                evt1.collection("vendors").document(),
                mapOf(
                    "eventId" to evt1.id,
                    "vendorId" to v2.id,
                    "vendorName" to "Harmoni Pro Sound & Lighting",
                    "service" to "Sound System & Lighting",
                    "contractValue" to 8500000L,
                    "paymentStatus" to VendorPaymentStatus.PAID.name,
                    "notes" to "Termasuk operator FOH full day",
                    "memberUids" to memberUids,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Event Document for Event 1
            batch2.set(
                evt1.collection("documents").document(),
                mapOf(
                    "eventId" to evt1.id,
                    "title" to "Floorplan Ballroom & Titik Listrik",
                    "docType" to "Layout & Teknis",
                    "fileUrl" to "https://docs.eomanager.local/floorplan-ballroom-v3.pdf",
                    "notes" to "Revisi v3 disetujui venue manager dan tim dekorasi.",
                    "memberUids" to memberUids,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Transactions (Net balance = +25jt +10jt -15jt -9jt = Rp 11.000.000 matching prototype!)
            batch2.set(
                evt1.collection("transactions").document(),
                mapOf(
                    "eventId" to evt1.id,
                    "eventName" to "Wedding Andi & Sinta",
                    "type" to TransactionType.INCOME.name,
                    "category" to "Termin Klien",
                    "amount" to 25000000L,
                    "description" to "Pembayaran Termin 1 & 2 Wedding Andi & Sinta",
                    "date" to "01 Desember 2026",
                    "paymentStatus" to PaymentStatus.PAID.name,
                    "receiptNote" to "Transfer BCA Ref #884102",
                    "memberUids" to memberUids,
                    "financeAccessUids" to memberUids,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch2.set(
                evt1.collection("transactions").document(),
                mapOf(
                    "eventId" to evt1.id,
                    "eventName" to "Wedding Andi & Sinta",
                    "type" to TransactionType.EXPENSE.name,
                    "category" to "Vendor Dekorasi & Sound",
                    "amount" to 15000000L,
                    "description" to "DP Dekorasi Pelaminan & Pelunasan Sound System",
                    "date" to "03 Desember 2026",
                    "paymentStatus" to PaymentStatus.APPROVED.name,
                    "receiptNote" to "Invoice #INV-2026-089 terlampir",
                    "memberUids" to memberUids,
                    "financeAccessUids" to memberUids,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch2.set(
                evt2.collection("transactions").document(),
                mapOf(
                    "eventId" to evt2.id,
                    "eventName" to "Seminar Teknologi 2026",
                    "type" to TransactionType.INCOME.name,
                    "category" to "DP Klien Korporat",
                    "amount" to 10000000L,
                    "description" to "Down Payment Seminar Teknologi PT Inovasi Digital",
                    "date" to "04 Desember 2026",
                    "paymentStatus" to PaymentStatus.PAID.name,
                    "receiptNote" to "PO #IDN-2026-44",
                    "memberUids" to memberUids,
                    "financeAccessUids" to memberUids,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch2.set(
                evt2.collection("transactions").document(),
                mapOf(
                    "eventId" to evt2.id,
                    "eventName" to "Seminar Teknologi 2026",
                    "type" to TransactionType.EXPENSE.name,
                    "category" to "Booking Venue & Perlengkapan",
                    "amount" to 9000000L,
                    "description" to "Booking Fee Exhibition Hall & Cetak Backdrop",
                    "date" to "05 Desember 2026",
                    "paymentStatus" to PaymentStatus.PENDING.name,
                    "receiptNote" to "Kwitansi booking hall",
                    "memberUids" to memberUids,
                    "financeAccessUids" to memberUids,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch2.commit().await()
            logActivity(uid, "SEED", "WORKSPACE", "main", "Memuat data contoh operasional EO Manager (2 acara aktif, rundown, tugas, vendor, inventaris, dan keuangan)", memberUids)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
