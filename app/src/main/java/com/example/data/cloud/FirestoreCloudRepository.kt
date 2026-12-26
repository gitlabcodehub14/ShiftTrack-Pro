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
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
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
        return docRef.snapshots()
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

    // --- RATE SETTINGS ---

    fun observeRateSettings(userId: String): Flow<List<CloudRateSettings>> {
        val colRef = db.collection("users").document(userId).collection("rate_settings")
        return colRef.snapshots()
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

    fun observeShifts(userId: String): Flow<List<CloudShiftLog>> {
        val colRef = db.collection("users").document(userId).collection("shifts")
        return colRef.snapshots()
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

    suspend fun upsertShiftLog(shift: CloudShiftLog, targetUserId: String? = null): Result<String> {
        val uid = targetUserId ?: try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docId = shift.id.ifBlank { "shift_${shift.localId}" }
        val docRef = db.collection("users").document(uid).collection("shifts").document(docId)
        return try {
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val existingModel = existingSnap.toObject(CloudShiftLog::class.java, ServerTimestampBehavior.ESTIMATE)
                if (existingModel?.createdAt != null) {
                    val updateMap = mutableMapOf<String, Any>(
                        "workSummary" to shift.workSummary.take(2000),
                        "status" to shift.status,
                        "photoCount" to shift.photoCount.coerceIn(0L, 100L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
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

    fun observeJobSites(userId: String): Flow<List<CloudJobSite>> {
        val colRef = db.collection("users").document(userId).collection("job_sites")
        return colRef.snapshots()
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
                site.clientLocalId?.let { updateMap["clientLocalId"] = it }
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

    // --- CLIENTS ---

    fun observeClients(userId: String): Flow<List<CloudClientRecord>> {
        val colRef = db.collection("users").document(userId).collection("clients")
        return colRef.snapshots()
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

    // --- INVOICES ---

    fun observeInvoices(userId: String): Flow<List<CloudInvoiceRecord>> {
        val colRef = db.collection("users").document(userId).collection("invoices")
        return colRef.snapshots()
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

    suspend fun upsertInvoiceRecord(invoice: CloudInvoiceRecord): Result<String> {
        val uid = try {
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
