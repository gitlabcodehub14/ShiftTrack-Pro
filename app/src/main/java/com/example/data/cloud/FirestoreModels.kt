package com.example.data.cloud

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = "CLIENT",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "displayName" to displayName.ifBlank { "Handyman Client" }.take(100),
        "email" to email.ifBlank { "user@handymandepataz.internal" }.take(150),
        "role" to role,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@IgnoreExtraProperties
data class CloudWorkspaceMember(
    @DocumentId val id: String = "",
    val authUid: String = "",
    val workspaceId: String = "",
    val email: String = "",
    val role: String = "",
    val localId: Long = 0L,
    val displayName: String = "",
    val inviteCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CloudWorkspaceInvite(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val role: String = "",
    val localId: Long = 0L,
    val targetName: String = "",
    val email: String = "",
    val usedBy: String? = null,
    val expiresAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "workspaceId" to workspaceId,
        "role" to role,
        "localId" to localId,
        "targetName" to targetName.take(120),
        "email" to email.trim().lowercase().take(150),
        "usedBy" to "",
        "createdAt" to FieldValue.serverTimestamp(),
        "expiresAt" to Timestamp(Date(System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000))
    )
}

@IgnoreExtraProperties
data class CloudEmployeeRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val hourlyPayRate: Double = 0.0,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "localId" to localId,
        "displayName" to displayName.ifBlank { "Employee" }.take(100),
        "email" to email.trim().lowercase().take(150),
        "phone" to phone.take(40),
        "hourlyPayRate" to hourlyPayRate.coerceIn(0.0, 5000.0),
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@IgnoreExtraProperties
data class CloudRateSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val plumbingRate: Double = 85.0,
    val electricalRate: Double = 95.0,
    val carpentryRate: Double = 80.0,
    val exteriorRate: Double = 75.0,
    val dispatchFee: Double = 45.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "plumbingRate" to plumbingRate,
        "electricalRate" to electricalRate,
        "carpentryRate" to carpentryRate,
        "exteriorRate" to exteriorRate,
        "dispatchFee" to dispatchFee,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "plumbingRate" to plumbingRate,
        "electricalRate" to electricalRate,
        "carpentryRate" to carpentryRate,
        "exteriorRate" to exteriorRate,
        "dispatchFee" to dispatchFee,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@IgnoreExtraProperties
data class CloudJobSite(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val name: String = "",
    val clientName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radiusMeters: Double = 100.0,
    val hourlyBillRate: Double = 85.0,
    val active: Boolean = true,
    val clientLocalId: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "localId" to localId,
        "name" to name.ifBlank { "Job Site" }.take(120),
        "clientName" to clientName.ifBlank { "Client" }.take(120),
        "latitude" to latitude.coerceIn(-90.0, 90.0),
        "longitude" to longitude.coerceIn(-180.0, 180.0),
        "radiusMeters" to radiusMeters.coerceIn(1.0, 50000.0),
        "hourlyBillRate" to hourlyBillRate.coerceIn(0.0, 5000.0),
        "active" to active,
        "clientLocalId" to clientLocalId,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@IgnoreExtraProperties
data class CloudClientRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val companyName: String = "",
    val contactPerson: String = "",
    val phone: String = "",
    val email: String = "",
    val billingAddress: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "localId" to localId,
        "companyName" to companyName.ifBlank { "Client" }.take(120),
        "contactPerson" to contactPerson.ifBlank { "Primary Contact" }.take(100),
        "phone" to phone.take(40),
        "email" to email.take(150),
        "billingAddress" to billingAddress.take(250),
        "notes" to notes.take(1000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@IgnoreExtraProperties
data class CloudShiftLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val employeeName: String = "",
    val siteName: String = "",
    val clockInTime: Long = 0L,
    val clockOutTime: Long = 0L,
    val breakMinutes: Long = 30L,
    val submissionLat: Double = 0.0,
    val submissionLng: Double = 0.0,
    val distanceFromSiteMeters: Double = 0.0,
    val isGeofenceVerified: Boolean = false,
    val employeeLocalId: Long? = null,
    val employeeEmail: String = "",
    val jobSiteLocalId: Long? = null,
    val clientLocalId: Long? = null,
    val workSummary: String = "",
    val status: String = "PENDING",
    val verifiedBy: String? = null,
    val adminNote: String? = null,
    val photoCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "localId" to localId,
        "employeeName" to employeeName.ifBlank { "Technician" }.take(100),
        "siteName" to siteName.ifBlank { "Job Site" }.take(120),
        "clockInTime" to maxOf(0L, clockInTime),
        "clockOutTime" to maxOf(0L, clockOutTime),
        "breakMinutes" to breakMinutes.coerceIn(0L, 480L),
        "submissionLat" to submissionLat.coerceIn(-90.0, 90.0),
        "submissionLng" to submissionLng.coerceIn(-180.0, 180.0),
        "distanceFromSiteMeters" to maxOf(0.0, distanceFromSiteMeters),
        "isGeofenceVerified" to isGeofenceVerified,
        "employeeLocalId" to employeeLocalId,
        "employeeEmail" to employeeEmail.trim().lowercase().take(150),
        "jobSiteLocalId" to jobSiteLocalId,
        "clientLocalId" to clientLocalId,
        "workSummary" to workSummary.take(2000),
        "status" to if (status in listOf("PENDING", "APPROVED", "FLAGGED")) status else "PENDING",
        "verifiedBy" to verifiedBy?.take(100),
        "adminNote" to adminNote?.take(500),
        "photoCount" to photoCount.coerceIn(0L, 100L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@IgnoreExtraProperties
data class CloudInvoiceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val invoiceNumber: String = "",
    val clientName: String = "",
    val jobSiteLocalId: Long = 0L,
    val clientLocalId: Long? = null,
    val month: Long = 1L,
    val year: Long = 2026L,
    val totalHours: Double = 0.0,
    val hourlyRate: Double = 0.0,
    val grossAmount: Double = 0.0,
    val status: String = "FINALIZED",
    val encryptedPayload: String = "",
    val sha256Seal: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "localId" to localId,
        "invoiceNumber" to invoiceNumber.ifBlank { "INV-000" }.take(60),
        "clientName" to clientName.ifBlank { "Client" }.take(120),
        "jobSiteLocalId" to jobSiteLocalId,
        "clientLocalId" to clientLocalId,
        "month" to month.coerceIn(1L, 12L),
        "year" to year.coerceIn(2020L, 2100L),
        "totalHours" to totalHours.coerceIn(0.0, 10000.0),
        "hourlyRate" to hourlyRate.coerceIn(0.0, 5000.0),
        "grossAmount" to grossAmount.coerceIn(0.0, 1000000.0),
        "status" to if (status in listOf("DRAFT", "FINALIZED", "PAID")) status else "FINALIZED",
        "encryptedPayload" to encryptedPayload.take(10000),
        "sha256Seal" to sha256Seal.padEnd(8, '0').take(128),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}
