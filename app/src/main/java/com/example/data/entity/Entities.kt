package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class UserRole(val displayName: String) {
    ADMIN("Admin"),
    EMPLOYEE("Employee"),
    CLIENT("Client");

    companion object {
        fun fromString(role: String): UserRole {
            return when {
                role.equals("ADMIN", ignoreCase = true) -> ADMIN
                role.equals("CLIENT", ignoreCase = true) -> CLIENT
                else -> EMPLOYEE
            }
        }
    }
}

enum class UserPermission(val title: String, val description: String) {
    MANAGE_EMPLOYEES("Manage Employees", "Create and update employee profiles, contact info, and hourly pay rates"),
    APPROVE_SHIFTS("Approve Shifts", "Review on-site shift reports, inspect work photos, and verify/flag timesheets"),
    VIEW_PAYROLL_SUMMARIES("View Payroll Summaries", "Calculate monthly regular and overtime hours and export PDF/CSV payroll reports"),
    GENERATE_INVOICES("Generate Invoices", "Create AES-256 encrypted client billing records directly from verified shift hours"),
    CLOCK_IN_OUT("Clock In / Out", "Record arrival and submit on-site shift completion reports with work photo proof"),
    VIEW_OWN_TIMESHEETS("View Own Timesheets", "Inspect personal historical shift logs, billable hours, and verification status"),
    VIEW_CLIENT_BILLS("View Billed Hours", "Access verified invoices and billable shift records"),
    VIEW_CLIENT_PHOTOS("View Verified Photos", "Inspect verified work photos from job sites");

    companion object {
        fun getPermissionsForRole(role: UserRole): Set<UserPermission> {
            return when (role) {
                UserRole.ADMIN -> setOf(
                    MANAGE_EMPLOYEES,
                    APPROVE_SHIFTS,
                    VIEW_PAYROLL_SUMMARIES,
                    GENERATE_INVOICES
                )
                UserRole.EMPLOYEE -> setOf(
                    CLOCK_IN_OUT,
                    VIEW_OWN_TIMESHEETS
                )
                UserRole.CLIENT -> setOf(
                    VIEW_CLIENT_BILLS,
                    VIEW_CLIENT_PHOTOS
                )
            }
        }
    }
}

@Entity(tableName = "user_accounts")
data class UserAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val username: String,
    val password: String,
    val displayName: String,
    val role: String, // "ADMIN", "EMPLOYEE", or "CLIENT"
    val hourlyPayRate: Double = 35.0,
    val avatarColorHex: String = "#B91C1C",
    val phone: String = "(555) 234-5678",
    val email: String = "worker@company.internal",
    val clientId: Long? = null,
    val mustChangePassword: Boolean = false
) {
    val userRole: UserRole
        get() = UserRole.fromString(role)

    fun hasPermission(permission: UserPermission): Boolean {
        return UserPermission.getPermissionsForRole(userRole).contains(permission)
    }

    val permissions: Set<UserPermission>
        get() = UserPermission.getPermissionsForRole(userRole)
}

@Entity(tableName = "invite_tokens")
data class InviteTokenEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val inviteCode: String,
    val role: String, // "EMPLOYEE" or "CLIENT"
    val targetId: Long? = null, // for CLIENT: clientId; for EMPLOYEE: optional employeeId
    val targetName: String,
    val targetEmail: String = "",
    val isUsed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "clients")
data class ClientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyName: String,
    val contactPerson: String,
    val phone: String = "",
    val email: String = "",
    val billingAddress: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "job_sites")
data class JobSiteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val clientName: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float = 100f,
    val hourlyBillRate: Double = 85.0,
    val active: Boolean = true,
    val clientId: Long? = null
)

@Entity(tableName = "shift_logs")
data class ShiftLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val employeeId: Long,
    val jobSiteId: Long,
    val clockInTime: Long,
    val clockOutTime: Long,
    val breakMinutes: Int = 30,
    val submissionLat: Double,
    val submissionLng: Double,
    val distanceFromSiteMeters: Float,
    val isGeofenceVerified: Boolean,
    val workSummary: String,
    val status: String = "PENDING", // "PENDING", "APPROVED", "FLAGGED"
    val verifiedAt: Long? = null,
    val verifiedBy: String? = null,
    val adminNote: String? = null
)

@Entity(tableName = "shift_photos")
data class ShiftPhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val shiftId: Long,
    val photoUri: String,
    val caption: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "invoices")
data class InvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceNumber: String,
    val clientName: String,
    val jobSiteId: Long,
    val month: Int,
    val year: Int,
    val totalHours: Double,
    val hourlyRate: Double,
    val grossAmount: Double,
    val status: String = "FINALIZED", // "DRAFT", "FINALIZED", "PAID"
    val encryptedPayload: String, // AES-256-GCM ciphertext
    val sha256Seal: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_alerts")
data class AuditAlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val title: String,
    val message: String,
    val type: String, // "GEOFENCE_BREACH", "SHIFT_SUBMITTED", "INVOICE_GENERATED", "INFO"
    val isRead: Boolean = false
)
