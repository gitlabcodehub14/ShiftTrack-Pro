package com.example.data.cloud

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class FirestoreCloudRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        auth = Firebase.auth
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // --- USER PROFILE ---

    fun observeUserProfile(userId: String): Flow<CloudUserProfile?> {
        val docRef = db.collection("users").document(userId)
        return docRef.snapshots(MetadataChanges.INCLUDE)
            .filter { !it.metadata.isFromCache }
            .map { snapshot ->
                snapshot.toObject(CloudUserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                }
                throw error
            }
    }

    suspend fun ensureUserProfile(
        displayNameOverride: String? = null,
        requestedRole: String = "CLIENT"
    ): Result<CloudUserProfile> {
        val current = auth.currentUser
            ?: return Result.failure(IllegalStateException("User must be signed in with Google before accessing Firestore."))
        val uid = current.uid
        val docRef = db.collection("users").document(uid)
        return try {
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val profile = existingSnap.toObject(CloudUserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                if (profile != null) {
                    return Result.success(profile)
                }
            }

            val email = current.email.orEmpty().ifBlank { "$uid@handymandepataz.internal" }
            val safeRole = when {
                current.isEmailVerified && email.equals(ADMIN_EMAIL, ignoreCase = true) -> "ADMIN"
                requestedRole in listOf("EMPLOYEE", "CLIENT") -> requestedRole
                else -> "CLIENT"
            }
            val displayName = (displayNameOverride ?: current.displayName.orEmpty())
                .ifBlank { email.substringBefore("@").ifBlank { "Handyman User" } }

            val profile = CloudUserProfile(
                userId = uid,
                displayName = displayName,
                email = email,
                role = safeRole
            )
            docRef.set(profile.toCreateMap()).await()
            val saved = docRef.get().await()
                .toObject(CloudUserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: profile.copy(id = uid)
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun getUserProfile(userId: String = requireUserId()): Result<CloudUserProfile?> {
        val docRef = db.collection("users").document(userId)
        return try {
            val snap = docRef.get().await()
            Result.success(snap.toObject(CloudUserProfile::class.java, ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun getWorkspaceMember(email: String): Result<CloudWorkspaceMember?> {
        val docRef = db.collection("workspace_members").document(email.trim().lowercase())
        return try {
            val snapshot = docRef.get().await()
            Result.success(snapshot.toObject(CloudWorkspaceMember::class.java, ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    fun observeWorkspaceMember(email: String): Flow<CloudWorkspaceMember?> {
        val docRef = db.collection("workspace_members").document(email.trim().lowercase())
        return docRef.snapshots(MetadataChanges.INCLUDE)
            .filter { !it.metadata.isFromCache }
            .map { it.toObject(CloudWorkspaceMember::class.java, ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null) {
                    handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                }
                throw error
            }
    }

    suspend fun getWorkspaceInvite(code: String): Result<CloudWorkspaceInvite?> {
        val docRef = db.collection("workspace_invites").document(code.trim().uppercase())
        return try {
            val snapshot = docRef.get().await()
            Result.success(snapshot.toObject(CloudWorkspaceInvite::class.java, ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun createWorkspaceInvite(invite: CloudWorkspaceInvite): Result<String> {
        val docRef = db.collection("workspace_invites").document(invite.id.trim().uppercase())
        return try {
            docRef.set(invite.toCreateMap()).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkspaceMember(email: String): Result<Unit> {
        val docRef = db.collection("workspace_members").document(email.trim().lowercase())
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkspaceInvites(workspaceId: String, localId: Long): Result<Unit> {
        val collection = db.collection("workspace_invites")
        return try {
            val snapshot = collection.whereEqualTo("workspaceId", workspaceId).get().await()
            snapshot.documents
                .filter { it.getLong("localId") == localId }
                .chunked(400)
                .forEach { documents ->
                    val batch = db.batch()
                    documents.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, collection.path)
            Result.failure(e)
        }
    }

    suspend fun redeemWorkspaceInvite(code: String, user: FirebaseUser): Result<CloudWorkspaceMember> {
        if (auth.currentUser?.uid != user.uid) {
            return Result.failure(IllegalStateException("Sign in with the invited Firebase account before joining."))
        }
        val email = user.email.orEmpty().trim().lowercase()
        if (!user.isEmailVerified || email.isBlank()) {
            return Result.failure(IllegalStateException("Use a verified Google account that matches the invite email."))
        }

        val inviteRef = db.collection("workspace_invites").document(code.trim().uppercase())
        val memberRef = db.collection("workspace_members").document(email)
        return try {
            val member = db.runTransaction { transaction ->
                val inviteSnapshot = transaction.get(inviteRef)
                if (!inviteSnapshot.exists()) throw IllegalStateException("Invite code not found.")

                val invite = inviteSnapshot.toObject(
                    CloudWorkspaceInvite::class.java,
                    ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Invite is invalid.")
                if (!invite.email.equals(email, ignoreCase = true)) {
                    throw IllegalStateException("This invitation was issued to a different email address.")
                }
                if (invite.usedBy != null && invite.usedBy.isNotBlank() && invite.usedBy != user.uid) {
                    throw IllegalStateException("This invitation has already been redeemed.")
                }
                if (invite.expiresAt != null && invite.expiresAt.toDate().before(java.util.Date())) {
                    throw IllegalStateException("This invitation has expired. Ask your administrator for a new one.")
                }

                val existingMember = transaction.get(memberRef)
                if (existingMember.exists()) {
                    val existing = existingMember.toObject(
                        CloudWorkspaceMember::class.java,
                        ServerTimestampBehavior.ESTIMATE
                    )
                    if (existing == null ||
                        existing.authUid != user.uid ||
                        existing.workspaceId != invite.workspaceId ||
                        existing.role != invite.role ||
                        existing.localId != invite.localId
                    ) {
                        throw IllegalStateException("This account is already linked to another workspace.")
                    }
                    if (invite.usedBy == user.uid) return@runTransaction existing
                    throw IllegalStateException("This account is already a workspace member.")
                }

                val created = CloudWorkspaceMember(
                    id = email,
                    authUid = user.uid,
                    workspaceId = invite.workspaceId,
                    email = email,
                    role = invite.role,
                    localId = invite.localId,
                    displayName = invite.targetName
                )
                transaction.set(
                    memberRef,
                    mapOf(
                        "workspaceId" to invite.workspaceId,
                        "authUid" to user.uid,
                        "email" to email,
                        "role" to invite.role,
                        "localId" to invite.localId,
                        "displayName" to created.displayName.take(100),
                        "inviteCode" to inviteRef.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                transaction.update(
                    inviteRef,
                    mapOf(
                        "usedBy" to user.uid,
                        "usedAt" to FieldValue.serverTimestamp()
                    )
                )
                created
            }.await()
            Result.success(member)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, inviteRef.path)
            Result.failure(e)
        }
    }

    // --- RATE SETTINGS ---

    fun observeRateSettings(userId: String): Flow<List<CloudRateSettings>> {
        val colRef = db.collection("users").document(userId).collection("rate_settings")
        return colRef.snapshots(MetadataChanges.INCLUDE)
            .filter { !it.metadata.isFromCache }
            .map { snapshot ->
                snapshot.toObjects(CloudRateSettings::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, colRef.path)
                }
                throw error
            }
    }

    suspend fun saveRateSettings(settings: CloudRateSettings): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docId = settings.id.ifBlank { DEFAULT_RATES_DOC_ID }
        val docRef = db.collection("users").document(uid).collection("rate_settings").document(docId)
        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(settings.copy(userId = uid).toUpdateMap()).await()
            } else {
                docRef.set(settings.copy(userId = uid).toCreateMap()).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // --- SHIFTS ---

    fun observeShifts(
        userId: String,
        employeeLocalId: Long? = null,
        clientLocalId: Long? = null
    ): Flow<List<CloudShiftLog>> {
        val colRef = db.collection("users").document(userId).collection("shifts")
        val query = when {
            employeeLocalId != null -> colRef.whereEqualTo("employeeLocalId", employeeLocalId)
            clientLocalId != null -> colRef.whereEqualTo("clientLocalId", clientLocalId)
            else -> colRef
        }
        return query.snapshots(MetadataChanges.INCLUDE)
            .filter { !it.metadata.isFromCache }
            .map { snapshot ->
                snapshot.toObjects(CloudShiftLog::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, colRef.path)
                }
                throw error
            }
    }

    suspend fun upsertShiftLog(
        shift: CloudShiftLog,
        targetUserId: String? = null,
        createOnly: Boolean = false
    ): Result<String> {
        val uid = targetUserId ?: try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docId = shift.id.ifBlank { "shift_${shift.localId}" }
        val docRef = db.collection("users").document(uid).collection("shifts").document(docId)
        return try {
            if (createOnly) {
                docRef.set(shift.copy(userId = uid).toCreateMap()).await()
                return Result.success(docId)
            }
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val existingModel = existingSnap.toObject(CloudShiftLog::class.java, ServerTimestampBehavior.ESTIMATE)
                if (existingModel?.createdAt != null) {
                    val updateMap = mutableMapOf<String, Any>(
                        "workSummary" to shift.workSummary.take(2000),
                        "status" to shift.status,
                        "photoCount" to shift.photoCount.coerceIn(0L, 100L),
                        "employeeEmail" to shift.employeeEmail.trim().lowercase().take(150),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    shift.employeeLocalId?.let { updateMap["employeeLocalId"] = it }
                    shift.jobSiteLocalId?.let { updateMap["jobSiteLocalId"] = it }
                    shift.clientLocalId?.let { updateMap["clientLocalId"] = it }
                    shift.verifiedBy?.let { updateMap["verifiedBy"] = it.take(100) }
                    shift.adminNote?.let { updateMap["adminNote"] = it.take(500) }
                    docRef.update(updateMap).await()
                } else {
                    docRef.set(shift.copy(userId = uid).toCreateMap()).await()
                }
            } else {
                docRef.set(shift.copy(userId = uid).toCreateMap()).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun getShiftById(shiftId: String, targetUserId: String? = null): Result<CloudShiftLog?> {
        val uid = targetUserId ?: try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("users").document(uid).collection("shifts").document(shiftId)
        return try {
            val snap = docRef.get().await()
            Result.success(snap.toObject(CloudShiftLog::class.java, ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteShiftLog(shiftId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("users").document(uid).collection("shifts").document(shiftId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- JOB SITES ---

    fun observeJobSites(userId: String, clientLocalId: Long? = null): Flow<List<CloudJobSite>> {
        val colRef = db.collection("users").document(userId).collection("job_sites")
        val query = clientLocalId?.let { colRef.whereEqualTo("clientLocalId", it) } ?: colRef
        return query.snapshots(MetadataChanges.INCLUDE)
            .filter { !it.metadata.isFromCache }
            .map { snapshot ->
                snapshot.toObjects(CloudJobSite::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, colRef.path)
                }
                throw error
            }
    }

    suspend fun upsertJobSite(site: CloudJobSite): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docId = site.id.ifBlank { "site_${site.localId}" }
        val docRef = db.collection("users").document(uid).collection("job_sites").document(docId)
        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updateMap = mutableMapOf<String, Any>(
                    "name" to site.name.ifBlank { "Job Site" }.take(120),
                    "clientName" to site.clientName.ifBlank { "Client" }.take(120),
                    "latitude" to site.latitude.coerceIn(-90.0, 90.0),
                    "longitude" to site.longitude.coerceIn(-180.0, 180.0),
                    "radiusMeters" to site.radiusMeters.coerceIn(1.0, 50000.0),
                    "hourlyBillRate" to site.hourlyBillRate.coerceIn(0.0, 5000.0),
                    "active" to site.active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                updateMap["clientLocalId"] = site.clientLocalId ?: FieldValue.delete()
                docRef.update(updateMap).await()
            } else {
                docRef.set(site.copy(userId = uid).toCreateMap()).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteJobSite(siteId: String, workspaceId: String = requireUserId()): Result<Unit> {
        val docRef = db.collection("users").document(workspaceId).collection("job_sites").document(siteId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- CLIENTS ---

    fun observeClients(userId: String, clientLocalId: Long? = null): Flow<List<CloudClientRecord>> {
        val colRef = db.collection("users").document(userId).collection("clients")
        val query = clientLocalId?.let { colRef.whereEqualTo("localId", it) } ?: colRef
        return query.snapshots(MetadataChanges.INCLUDE)
            .filter { !it.metadata.isFromCache }
            .map { snapshot ->
                snapshot.toObjects(CloudClientRecord::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, colRef.path)
                }
                throw error
            }
    }

    suspend fun upsertClientRecord(client: CloudClientRecord): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docId = client.id.ifBlank { "client_${client.localId}" }
        val docRef = db.collection("users").document(uid).collection("clients").document(docId)
        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updateMap = mapOf<String, Any>(
                    "companyName" to client.companyName.ifBlank { "Client" }.take(120),
                    "contactPerson" to client.contactPerson.ifBlank { "Primary Contact" }.take(100),
                    "phone" to client.phone.take(40),
                    "email" to client.email.take(150),
                    "billingAddress" to client.billingAddress.take(250),
                    "notes" to client.notes.take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updateMap).await()
            } else {
                docRef.set(client.copy(userId = uid).toCreateMap()).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteClientRecord(clientId: String, workspaceId: String = requireUserId()): Result<Unit> {
        val docRef = db.collection("users").document(workspaceId).collection("clients").document(clientId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun upsertEmployeeRecord(employee: CloudEmployeeRecord): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docId = employee.id.ifBlank { "employee_${employee.localId}" }
        val docRef = db.collection("users").document(uid).collection("employees").document(docId)
        return try {
            val snapshot = docRef.get().await()
            val values = employee.copy(userId = uid).toCreateMap()
            if (snapshot.exists()) {
                docRef.update(values - "createdAt").await()
            } else {
                docRef.set(values).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun getEmployeeRecord(workspaceId: String, employeeId: Long): Result<CloudEmployeeRecord?> {
        val docRef = db.collection("users").document(workspaceId)
            .collection("employees").document("employee_$employeeId")
        return try {
            val snapshot = docRef.get().await()
            Result.success(snapshot.toObject(CloudEmployeeRecord::class.java, ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    fun observeEmployees(workspaceId: String): Flow<List<CloudEmployeeRecord>> {
        val colRef = db.collection("users").document(workspaceId).collection("employees")
        return colRef.snapshots(MetadataChanges.INCLUDE)
            .filter { !it.metadata.isFromCache }
            .map { it.toObjects(CloudEmployeeRecord::class.java, ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null) handleFirestoreError(exceptionToLog, OperationType.LIST, colRef.path)
                throw error
            }
    }

    suspend fun deleteEmployeeRecord(employeeId: String, workspaceId: String = requireUserId()): Result<Unit> {
        val docRef = db.collection("users").document(workspaceId).collection("employees").document(employeeId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeEmployeeRecord(workspaceId: String, employeeId: Long): Flow<CloudEmployeeRecord?> {
        val docRef = db.collection("users").document(workspaceId)
            .collection("employees").document("employee_$employeeId")
        return docRef.snapshots(MetadataChanges.INCLUDE)
            .filter { !it.metadata.isFromCache }
            .map { it.toObject(CloudEmployeeRecord::class.java, ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null) handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                throw error
            }
    }
    // --- INVOICES ---

    fun observeInvoices(userId: String, clientLocalId: Long? = null): Flow<List<CloudInvoiceRecord>> {
        val colRef = db.collection("users").document(userId).collection("invoices")
        val query = clientLocalId?.let { colRef.whereEqualTo("clientLocalId", it) } ?: colRef
        return query.snapshots(MetadataChanges.INCLUDE)
            .filter { !it.metadata.isFromCache }
            .map { snapshot ->
                snapshot.toObjects(CloudInvoiceRecord::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, colRef.path)
                }
                throw error
            }
    }

    suspend fun upsertInvoiceRecord(
        invoice: CloudInvoiceRecord,
        targetUserId: String? = null
    ): Result<String> {
        val uid = targetUserId ?: try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docId = invoice.id.ifBlank { "invoice_${invoice.localId}" }
        val docRef = db.collection("users").document(uid).collection("invoices").document(docId)
        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updateMap = mapOf<String, Any>(
                    "status" to invoice.status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updateMap).await()
            } else {
                docRef.set(invoice.copy(userId = uid).toCreateMap()).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // --- ACCOUNT PURGE ---

    suspend fun purgeCurrentUserData(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val userDoc = db.collection("users").document(uid)
        return try {
            val subcollections = listOf("rate_settings", "job_sites", "clients", "shifts", "invoices")
            for (sub in subcollections) {
                val docs = userDoc.collection(sub).get().await()
                for (doc in docs.documents) {
                    doc.reference.delete().await()
                }
            }
            userDoc.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, userDoc.path)
            Result.failure(e)
        }
    }

    companion object {
        const val ADMIN_EMAIL = "work.ryan.wright@gmail.com"
        const val DEFAULT_RATES_DOC_ID = "handyman_rates"
    }
}
