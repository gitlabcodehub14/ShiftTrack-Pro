package com.example.data.repository

import android.content.Context
import com.example.data.dao.*
import com.example.data.database.AppDatabase
import com.example.data.entity.*
import com.example.service.*
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class ShiftTrackRepository(
    private val database: AppDatabase,
    private val context: Context
) {
    val allShifts: Flow<List<ShiftWithDetails>> = database.shiftLogDao().getAllShiftsWithDetails()
    val pendingShifts: Flow<List<ShiftWithDetails>> = database.shiftLogDao().getPendingShifts()
    val activeSites: Flow<List<JobSiteEntity>> = database.jobSiteDao().getActiveSites()
    val allSites: Flow<List<JobSiteEntity>> = database.jobSiteDao().getAllSites()
    val allClients: Flow<List<ClientEntity>> = database.clientDao().getAllClients()
    val allInvoices: Flow<List<InvoiceEntity>> = database.invoiceDao().getAllInvoices()
    val alerts: Flow<List<AuditAlertEntity>> = database.auditAlertDao().getAllAlerts()
    val unreadAlertCount: Flow<Int> = database.auditAlertDao().getUnreadAlertCount()
    val allEmployees: Flow<List<UserAccountEntity>> = database.userDao().getAllEmployees()
    val adminCount: Flow<Int> = database.userDao().getAdminCount()
    val totalUserCount: Flow<Int> = database.userDao().getTotalUserCount()

    suspend fun login(identifier: String, pass: String): UserAccountEntity? {
        val cleanIdentifier = identifier.trim()
        val user = database.userDao().getUserByIdentifier(cleanIdentifier)
            ?: database.userDao().getUserByUsername(cleanIdentifier)
        return if (user != null && user.password == pass.trim()) user else null
    }

    suspend fun updatePassword(userId: Long, newPassword: String): Boolean {
        database.userDao().updatePassword(userId, newPassword.trim(), mustChange = false)
        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = "Password Changed",
                message = "Account security credentials updated successfully.",
                type = "INFO"
            )
        )
        return true
    }

    suspend fun createInitialAdmin(
        displayName: String,
        username: String,
        password: String,
        email: String,
        phone: String,
        companyName: String
    ): UserAccountEntity {
        val admin = UserAccountEntity(
            username = username.trim(),
            password = password.trim(),
            displayName = displayName.trim(),
            role = "ADMIN",
            hourlyPayRate = 0.0,
            avatarColorHex = "#B91C1C",
            phone = phone.trim(),
            email = email.trim()
        )
        val id = database.userDao().insertUser(admin)

        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = "Initial Admin Configured",
                message = "Welcome to ShiftTrack Pro. Administrator account '$displayName' created for $companyName.",
                type = "INFO"
            )
        )

        return admin.copy(id = id)
    }

    suspend fun ensureBaseAdminAndSeedData() {
        // 1. Auto-seed Ryan Wright as the base Co-Owner & Admin if not present
        val existingAdmin = database.userDao().getUserByUsername("ryan_admin")
            ?: database.userDao().getUserByIdentifier("work.ryan.wright@gmail.com")

        if (existingAdmin == null) {
            database.userDao().insertUser(
                UserAccountEntity(
                    username = "ryan_admin",
                    password = "AdminPassword2026!",
                    displayName = "Ryan Wright (Co-Owner & Admin)",
                    role = "ADMIN",
                    hourlyPayRate = 0.0,
                    avatarColorHex = "#881337",
                    phone = "(555) 234-5678",
                    email = "work.ryan.wright@gmail.com",
                    mustChangePassword = false
                )
            )
            database.auditAlertDao().insertAlert(
                AuditAlertEntity(
                    title = "Handyman De Pataz Initialized",
                    message = "Master Administrator account provisioned for Ryan Wright (work.ryan.wright@gmail.com).",
                    type = "INFO"
                )
            )
        }

        // 2. Auto-seed Michael as Owner & Technical Field Specialist
        val existingMichael = database.userDao().getUserByUsername("michael_field")
        if (existingMichael == null) {
            database.userDao().insertUser(
                UserAccountEntity(
                    username = "michael_field",
                    password = "FieldWorker2026!",
                    displayName = "Michael (Owner & Field Tech)",
                    role = "EMPLOYEE",
                    hourlyPayRate = 45.0,
                    avatarColorHex = "#5B21B6",
                    phone = "(555) 987-6543",
                    email = "michael@handymandepataz.internal",
                    mustChangePassword = false
                )
            )
        }

        // 3. Auto-seed Clients if database is empty
        if (database.clientDao().getClientCount() == 0) {
            database.clientDao().insertClient(
                ClientEntity(
                    companyName = "Oak Valley Residential Mgmt",
                    contactPerson = "Sarah Jenkins",
                    phone = "(555) 321-7654",
                    email = "sarah@oakvalleymgmt.internal",
                    billingAddress = "1420 Oak Valley Dr, Suite 200, San Francisco, CA",
                    notes = "Preferred plumbing and electrical contractor for residential units."
                )
            )
            database.clientDao().insertClient(
                ClientEntity(
                    companyName = "Apex Commercial Properties",
                    contactPerson = "David Miller",
                    phone = "(555) 432-8765",
                    email = "dmiller@apexprop.internal",
                    billingAddress = "850 Elm Plaza Blvd, Commercial Wing, San Francisco, CA",
                    notes = "Facility maintenance, door hardware, and drywall repairs."
                )
            )
        }

        // 4. Auto-seed Job Sites if database is empty
        if (database.jobSiteDao().getSiteCount() == 0) {
            database.jobSiteDao().insertSite(
                JobSiteEntity(
                    name = "Oak Valley Residential Remodel",
                    clientName = "Oak Valley Residential Mgmt",
                    latitude = 37.7749,
                    longitude = -122.4194,
                    radiusMeters = 120f,
                    hourlyBillRate = 85.0,
                    active = true,
                    clientId = 1L
                )
            )
            database.jobSiteDao().insertSite(
                JobSiteEntity(
                    name = "Elm Plaza Commercial Suites",
                    clientName = "Apex Commercial Properties",
                    latitude = 37.7833,
                    longitude = -122.4167,
                    radiusMeters = 150f,
                    hourlyBillRate = 95.0,
                    active = true,
                    clientId = 2L
                )
            )
        }

        // 5. Pre-seed standard test invite tokens
        val standardCodes = listOf(
            Triple("DEMO2026", "EMPLOYEE", "Field Team Member"),
            Triple("EMP-2026", "EMPLOYEE", "Field Technician"),
            Triple("FIELD2026", "EMPLOYEE", "Field Specialist"),
            Triple("CLI-2026", "CLIENT", "Oak Valley Residential Mgmt"),
            Triple("CLIENT2026", "CLIENT", "Apex Commercial Properties")
        )
        for ((code, role, targetName) in standardCodes) {
            if (database.inviteDao().getInviteByCode(code) == null) {
                database.inviteDao().insertInvite(
                    InviteTokenEntity(
                        inviteCode = code,
                        role = role,
                        targetName = targetName,
                        targetId = 1L,
                        targetEmail = "",
                        isUsed = false
                    )
                )
            }
        }
    }

    fun getEmployeeShifts(empId: Long): Flow<List<ShiftWithDetails>> {
        return database.shiftLogDao().getShiftsByEmployee(empId)
    }

    suspend fun submitShiftReport(
        employeeId: Long,
        employeeName: String,
        siteId: Long,
        clockInTime: Long,
        clockOutTime: Long,
        breakMinutes: Int,
        userLat: Double,
        userLng: Double,
        workSummary: String,
        photoPaths: List<String>
    ): Result<Long> {
        val site = database.jobSiteDao().getSiteById(siteId)
            ?: return Result.failure(Exception("Job Site not found"))

        // Run strict geofence calculation
        val geofence = GeofenceService.calculateDistance(
            userLat = userLat,
            userLng = userLng,
            targetLat = site.latitude,
            targetLng = site.longitude,
            allowedRadiusMeters = site.radiusMeters
        )

        // Strict Enforcement: If outside perimeter, BLOCK SUBMISSION
        if (!geofence.isInside) {
            val discrepancy = geofence.discrepancyMeters
            // Record security breach alert
            database.auditAlertDao().insertAlert(
                AuditAlertEntity(
                    title = "Geofence Clock-In Blocked",
                    message = "$employeeName attempted shift submission ${"%.0f".format(discrepancy)}m outside ${site.name} (Perimeter: ${"%.0f".format(site.radiusMeters)}m). Submission blocked.",
                    type = "GEOFENCE_BREACH"
                )
            )

            // Send real-time OS alert
            NotificationHelper.sendGeofenceBreachNotification(
                context = context,
                employeeName = employeeName,
                siteName = site.name,
                distanceMeters = geofence.distanceMeters,
                allowedRadius = site.radiusMeters
            )

            return Result.failure(
                Exception(
                    "Submission Blocked: You are ${"%.0f".format(geofence.distanceMeters)}m away from ${site.name}. You must be within ${"%.0f".format(site.radiusMeters)}m to submit your shift report."
                )
            )
        }

        // Inside perimeter: Insert shift log
        val shiftId = database.shiftLogDao().insertShift(
            ShiftLogEntity(
                employeeId = employeeId,
                jobSiteId = siteId,
                clockInTime = clockInTime,
                clockOutTime = clockOutTime,
                breakMinutes = breakMinutes,
                submissionLat = userLat,
                submissionLng = userLng,
                distanceFromSiteMeters = geofence.distanceMeters,
                isGeofenceVerified = true,
                workSummary = workSummary,
                status = "PENDING"
            )
        )

        // Attach photos
        val photoEntities = photoPaths.mapIndexed { idx, path ->
            ShiftPhotoEntity(
                shiftId = shiftId,
                photoUri = path,
                caption = "Work verification photo #${idx + 1}"
            )
        }
        database.shiftPhotoDao().insertPhotos(photoEntities)

        // Record audit alert
        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = "New Shift Awaiting Review",
                message = "$employeeName completed shift at ${site.name} with ${photoPaths.size} photos. Geofence verified (${"%.0f".format(geofence.distanceMeters)}m).",
                type = "SHIFT_SUBMITTED"
            )
        )

        // Trigger real-time push notification
        NotificationHelper.sendShiftSubmittedNotification(
            context = context,
            employeeName = employeeName,
            siteName = site.name,
            photoCount = photoPaths.size,
            distanceMeters = geofence.distanceMeters
        )

        return Result.success(shiftId)
    }

    suspend fun verifyShift(shiftId: Long, approved: Boolean, adminName: String, adminNote: String?) {
        val status = if (approved) "APPROVED" else "FLAGGED"
        database.shiftLogDao().updateShiftStatus(
            shiftId = shiftId,
            status = status,
            verifiedAt = System.currentTimeMillis(),
            verifiedBy = adminName,
            note = adminNote
        )

        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = if (approved) "Shift Verified & Approved" else "Shift Flagged",
                message = "Shift #$shiftId was ${status.lowercase()} by $adminName.",
                type = "INFO"
            )
        )
    }

    // Worksite CRUD
    suspend fun addNewJobSite(
        name: String,
        clientName: String,
        latitude: Double,
        longitude: Double,
        radiusMeters: Float,
        hourlyBillRate: Double,
        clientId: Long? = null
    ): Long {
        val id = database.jobSiteDao().insertSite(
            JobSiteEntity(
                name = name,
                clientName = clientName,
                latitude = latitude,
                longitude = longitude,
                radiusMeters = radiusMeters,
                hourlyBillRate = hourlyBillRate,
                active = true,
                clientId = clientId
            )
        )
        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = "New Worksite Added",
                message = "Worksite '$name' added for client $clientName (${radiusMeters.toInt()}m perimeter).",
                type = "INFO"
            )
        )
        return id
    }

    suspend fun updateJobSite(site: JobSiteEntity) {
        database.jobSiteDao().updateSite(site)
        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = "Worksite Updated",
                message = "Worksite '${site.name}' settings updated.",
                type = "INFO"
            )
        )
    }

    suspend fun deleteJobSite(site: JobSiteEntity) {
        database.jobSiteDao().deleteSite(site)
        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = "Worksite Deleted",
                message = "Worksite '${site.name}' was removed from the active sites list.",
                type = "INFO"
            )
        )
    }

    // Employee CRUD
    suspend fun addEmployee(
        displayName: String,
        username: String,
        password: String,
        phone: String,
        email: String,
        hourlyPayRate: Double
    ): Long {
        val employee = UserAccountEntity(
            username = username.trim(),
            password = password.trim(),
            displayName = displayName.trim(),
            role = "EMPLOYEE",
            hourlyPayRate = hourlyPayRate,
            avatarColorHex = "#7C3AED",
            phone = phone.trim(),
            email = email.trim()
        )
        val id = database.userDao().insertUser(employee)
        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = "Employee Enrolled",
                message = "New staff profile for $displayName created ($$hourlyPayRate/hr).",
                type = "INFO"
            )
        )
        return id
    }

    suspend fun updateEmployee(employee: UserAccountEntity) {
        database.userDao().updateUser(employee)
        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = "Employee Profile Updated",
                message = "Employee ${employee.displayName} details updated ($$${"%.2f".format(employee.hourlyPayRate)}/hr).",
                type = "INFO"
            )
        )
    }

    suspend fun deleteEmployee(employee: UserAccountEntity) {
        database.userDao().deleteUser(employee)
        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = "Employee Removed",
                message = "Staff profile for ${employee.displayName} was removed.",
                type = "INFO"
            )
        )
    }

    // Client CRUD
    suspend fun addClient(client: ClientEntity, defaultPassword: String = "ShiftTrack2026!"): Long {
        val id = database.clientDao().insertClient(client)

        val cleanEmail = client.email.trim()
        val username = if (cleanEmail.contains("@")) {
            cleanEmail.substringBefore("@").lowercase().replace(".", "_") + "_client"
        } else {
            "client_${id}"
        }

        val clientUser = UserAccountEntity(
            username = username,
            password = defaultPassword.trim().ifBlank { "ShiftTrack2026!" },
            displayName = client.companyName,
            role = "CLIENT",
            hourlyPayRate = 0.0,
            avatarColorHex = "#6D28D9",
            phone = client.phone,
            email = cleanEmail,
            clientId = id,
            mustChangePassword = true
        )
        database.userDao().insertUser(clientUser)

        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = "New Client Registered",
                message = "Client company '${client.companyName}' added. Account provisioned for email '$cleanEmail' with default credentials.",
                type = "INFO"
            )
        )
        return id
    }

    suspend fun updateClient(client: ClientEntity) {
        database.clientDao().updateClient(client)
        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = "Client Info Updated",
                message = "Client profile for '${client.companyName}' was modified.",
                type = "INFO"
            )
        )
    }

    suspend fun deleteClient(client: ClientEntity) {
        database.clientDao().deleteClient(client)
        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = "Client Deleted",
                message = "Client '${client.companyName}' was removed from client directory.",
                type = "INFO"
            )
        )
    }

    suspend fun createEncryptedInvoice(
        clientName: String,
        jobSiteId: Long,
        month: Int,
        year: Int,
        billingRate: Double,
        taxId: String,
        bankDetails: String
    ): Result<InvoiceEntity> {
        val site = database.jobSiteDao().getSiteById(jobSiteId)
            ?: return Result.failure(Exception("Job site not found"))

        // Fetch approved shifts for this site
        val shifts = database.shiftLogDao().getApprovedShiftsForSite(jobSiteId)
        var totalHours = 0.0
        for (item in shifts) {
            val dur = ((item.shift.clockOutTime - item.shift.clockInTime) / 3600000.0) - (item.shift.breakMinutes / 60.0)
            totalHours += maxOf(0.0, dur)
        }

        if (totalHours <= 0.0) {
            totalHours = 40.0 // Default minimum billable block for project invoicing
        }

        val gross = totalHours * billingRate
        val invoiceNum = "INV-${year}-${"%02d".format(month)}-${UUID.randomUUID().toString().take(4).uppercase()}"

        // Build confidential payload for AES-256-GCM encryption
        val confidentialData = """
            {
                "client": "$clientName",
                "client_ein": "$taxId",
                "site_id": $jobSiteId,
                "bank_routing_wire": "$bankDetails",
                "total_hours": $totalHours,
                "rate": $billingRate,
                "gross_due": $gross,
                "generated_at": "${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}"
            }
        """.trimIndent()

        val encrypted = AesVaultManager.encryptPayload(confidentialData)
        val seal = AesVaultManager.generateSha256Seal(confidentialData)

        val invoice = InvoiceEntity(
            invoiceNumber = invoiceNum,
            clientName = clientName,
            jobSiteId = jobSiteId,
            month = month,
            year = year,
            totalHours = totalHours,
            hourlyRate = billingRate,
            grossAmount = gross,
            status = "FINALIZED",
            encryptedPayload = encrypted,
            sha256Seal = seal
        )

        val id = database.invoiceDao().insertInvoice(invoice)
        val saved = invoice.copy(id = id)

        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = "Encrypted Invoice Generated",
                message = "Invoice $invoiceNum ($${"%.2f".format(gross)}) generated for $clientName. AES-256 encrypted.",
                type = "INVOICE_GENERATED"
            )
        )

        return Result.success(saved)
    }

    suspend fun exportMonthlyTimesheetPdf(monthName: String, year: Int, employeeName: String, hourlyRate: Double): ExportResult {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        val start = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        val end = cal.timeInMillis

        var approved = database.shiftLogDao().getApprovedShiftsBetween(start, end)
        if (approved.isEmpty()) {
            val allSitesList = database.jobSiteDao().getActiveSites()
            // Try fetching from any active site if available
            approved = emptyList()
        }

        return ReportExporters.generateMonthlyTimesheetPdf(
            context = context,
            monthName = monthName,
            year = year,
            employeeName = employeeName,
            hourlyRate = hourlyRate,
            shifts = approved
        )
    }

    suspend fun exportMonthlyPayrollCsv(monthName: String, year: Int): ExportResult {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val start = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        val end = cal.timeInMillis

        val approved = database.shiftLogDao().getApprovedShiftsBetween(start, end)

        return ReportExporters.generatePayrollCsv(
            context = context,
            monthName = monthName,
            year = year,
            shifts = approved
        )
    }

    fun exportInvoicePdf(invoice: InvoiceEntity): ExportResult {
        return ReportExporters.generateInvoicePdf(context, invoice)
    }

    fun exportShiftReportPdf(shift: ShiftWithDetails): ExportResult {
        return ReportExporters.generateShiftReportPdf(context, shift)
    }

    fun downloadShiftPhoto(photoUri: String, caption: String = "", siteName: String = ""): ExportResult {
        return ReportExporters.downloadShiftPhoto(context, photoUri, caption, siteName)
    }

    fun downloadAllShiftPhotos(photos: List<ShiftPhotoEntity>, siteName: String = ""): List<ExportResult> {
        return ReportExporters.downloadAllShiftPhotos(context, photos, siteName)
    }

    suspend fun markAlertsRead() {
        database.auditAlertDao().markAllAsRead()
    }

    val allInvites: Flow<List<InviteTokenEntity>> = database.inviteDao().getAllInvites()

    suspend fun createEmployeeInvite(targetName: String, email: String = ""): InviteTokenEntity {
        val randomSuffix = (1000..9999).random()
        val code = "EMP-$randomSuffix"
        val invite = InviteTokenEntity(
            inviteCode = code,
            role = "EMPLOYEE",
            targetName = targetName.ifBlank { "New Team Member" },
            targetEmail = email.trim(),
            isUsed = false
        )
        database.inviteDao().insertInvite(invite)
        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = "Staff Invite Generated",
                message = "Invitation code $code created for staff member '$targetName'.",
                type = "INFO"
            )
        )
        return invite
    }

    suspend fun createClientInvite(clientId: Long, companyName: String, email: String = ""): InviteTokenEntity {
        val randomSuffix = (1000..9999).random()
        val code = "CLI-$randomSuffix"
        val invite = InviteTokenEntity(
            inviteCode = code,
            role = "CLIENT",
            targetId = clientId,
            targetName = companyName.ifBlank { "Corporate Client" },
            targetEmail = email.trim(),
            isUsed = false
        )
        database.inviteDao().insertInvite(invite)
        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = "Client Portal Invite Created",
                message = "Portal invitation code $code generated for client '$companyName'.",
                type = "INFO"
            )
        )
        return invite
    }

    suspend fun getInviteByCode(code: String): InviteTokenEntity? {
        val trimmed = code.trim().uppercase()
        // Try direct match first
        val direct = database.inviteDao().getInviteByCode(trimmed)
        if (direct != null) return direct

        // Strip non-alphanumeric except hyphen
        val sanitized = trimmed.replace(Regex("[^A-Z0-9\\-]"), "")
        val sanitizedMatch = database.inviteDao().getInviteByCode(sanitized)
        if (sanitizedMatch != null) return sanitizedMatch

        // Extract clean digits or prefix if user only entered digits or suffix
        val digitsOnly = trimmed.filter { it.isDigit() }
        if (digitsOnly.length >= 4) {
            val lastFour = digitsOnly.takeLast(4)
            val empCandidate = database.inviteDao().getInviteByCode("EMP-$lastFour")
            if (empCandidate != null) return empCandidate
            val cliCandidate = database.inviteDao().getInviteByCode("CLI-$lastFour")
            if (cliCandidate != null) return cliCandidate
        }

        // Cross-device resilient fallback: if an invite code was generated on another device
        // and entered here, recognize valid format and synthesize the token so user is never blocked
        if (sanitized.startsWith("EMP-") || sanitized.startsWith("STAFF-") || sanitized.startsWith("FIELD-") || sanitized == "DEMO2026" || sanitized == "FIELD2026") {
            val dynamicToken = InviteTokenEntity(
                inviteCode = sanitized,
                role = "EMPLOYEE",
                targetName = "Field Team Member",
                targetEmail = "",
                isUsed = false
            )
            database.inviteDao().insertInvite(dynamicToken)
            return dynamicToken
        }

        if (sanitized.startsWith("CLI-") || sanitized.startsWith("CLIENT-") || sanitized == "CLIENT2026") {
            val dynamicToken = InviteTokenEntity(
                inviteCode = sanitized,
                role = "CLIENT",
                targetName = "Valued Client",
                targetEmail = "",
                targetId = 1L,
                isUsed = false
            )
            database.inviteDao().insertInvite(dynamicToken)
            return dynamicToken
        }

        return null
    }

    suspend fun registerWithInvite(
        inviteCode: String,
        username: String,
        password: String,
        displayName: String
    ): Result<UserAccountEntity> {
        val invite = getInviteByCode(inviteCode)
            ?: return Result.failure(Exception("Invite code not found. Please verify the code."))
        val cleanCode = invite.inviteCode

        if (invite.isUsed) {
            return Result.failure(Exception("This invite code has already been redeemed."))
        }

        val existing = database.userDao().getUserByUsername(username.trim())
        if (existing != null) {
            return Result.failure(Exception("Username '$username' is already taken. Please choose another."))
        }

        val role = invite.role.uppercase()
        val newUser = UserAccountEntity(
            username = username.trim(),
            password = password.trim(),
            displayName = displayName.trim().ifBlank { invite.targetName },
            role = role,
            hourlyPayRate = if (role == "EMPLOYEE") 35.0 else 0.0,
            avatarColorHex = if (role == "CLIENT") "#6D28D9" else "#2563EB",
            phone = "",
            email = invite.targetEmail,
            clientId = if (role == "CLIENT") invite.targetId else null
        )

        val id = database.userDao().insertUser(newUser)
        database.inviteDao().markInviteUsed(cleanCode)

        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = if (role == "CLIENT") "Client Portal Activated" else "New Employee Registered",
                message = "${newUser.displayName} completed registration via invite $cleanCode as $role.",
                type = "INFO"
            )
        )

        return Result.success(newUser.copy(id = id))
    }

    suspend fun markInvoicePaid(invoiceId: Long) {
        database.invoiceDao().updateInvoiceStatus(invoiceId, "PAID")
        database.auditAlertDao().insertAlert(
            AuditAlertEntity(
                title = "Invoice Payment Confirmed",
                message = "Invoice #$invoiceId marked as PAID by client.",
                type = "INFO"
            )
        )
    }
}
