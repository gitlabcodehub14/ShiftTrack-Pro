package com.example.data.dao

import androidx.room.*
import com.example.data.entity.*
import kotlinx.coroutines.flow.Flow

data class ShiftWithDetails(
    @Embedded val shift: ShiftLogEntity,
    @Relation(
        parentColumn = "jobSiteId",
        entityColumn = "id"
    )
    val jobSite: JobSiteEntity?,
    @Relation(
        parentColumn = "employeeId",
        entityColumn = "id"
    )
    val employee: UserAccountEntity?,
    @Relation(
        parentColumn = "id",
        entityColumn = "shiftId"
    )
    val photos: List<ShiftPhotoEntity>
)

@Dao
interface UserDao {
    @Query("SELECT * FROM user_accounts WHERE username = :username LIMIT 1")
    suspend fun getUserByUsername(username: String): UserAccountEntity?

    @Query("SELECT * FROM user_accounts WHERE (LOWER(username) = LOWER(:identifier) OR LOWER(email) = LOWER(:identifier)) LIMIT 1")
    suspend fun getUserByIdentifier(identifier: String): UserAccountEntity?

    @Query("UPDATE user_accounts SET password = :newPassword, mustChangePassword = :mustChange WHERE id = :userId")
    suspend fun updatePassword(userId: Long, newPassword: String, mustChange: Boolean)

    @Query("SELECT * FROM user_accounts WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: Long): UserAccountEntity?

    @Query("SELECT * FROM user_accounts WHERE role = 'EMPLOYEE' ORDER BY displayName ASC")
    fun getAllEmployees(): Flow<List<UserAccountEntity>>

    @Query("SELECT * FROM user_accounts WHERE role = 'CLIENT' ORDER BY displayName ASC")
    fun getAllClientUsers(): Flow<List<UserAccountEntity>>

    @Query("SELECT * FROM user_accounts WHERE clientId = :clientId LIMIT 1")
    suspend fun getUserByClientId(clientId: Long): UserAccountEntity?

    @Query("SELECT * FROM user_accounts ORDER BY displayName ASC")
    fun getAllUsers(): Flow<List<UserAccountEntity>>

    @Query("SELECT COUNT(*) FROM user_accounts WHERE role = 'ADMIN'")
    fun getAdminCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM user_accounts WHERE role = 'ADMIN'")
    suspend fun getAdminCountDirect(): Int

    @Query("SELECT COUNT(*) FROM user_accounts")
    fun getTotalUserCount(): Flow<Int>

    @Query("DELETE FROM user_accounts WHERE role IN ('EMPLOYEE', 'CLIENT')")
    suspend fun clearWorkspaceAccounts()

    @Query("DELETE FROM user_accounts WHERE role = 'EMPLOYEE'")
    suspend fun clearEmployees()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserAccountEntity): Long

    @Update
    suspend fun updateUser(user: UserAccountEntity)

    @Delete
    suspend fun deleteUser(user: UserAccountEntity)
}

@Dao
interface JobSiteDao {
    @Query("SELECT * FROM job_sites WHERE active = 1 ORDER BY name ASC")
    fun getActiveSites(): Flow<List<JobSiteEntity>>

    @Query("SELECT * FROM job_sites ORDER BY name ASC")
    fun getAllSites(): Flow<List<JobSiteEntity>>

    @Query("SELECT COUNT(*) FROM job_sites")
    suspend fun getSiteCount(): Int

    @Query("SELECT * FROM job_sites WHERE id = :id LIMIT 1")
    suspend fun getSiteById(id: Long): JobSiteEntity?

    @Query("DELETE FROM job_sites")
    suspend fun clearSites()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSite(site: JobSiteEntity): Long

    @Update
    suspend fun updateSite(site: JobSiteEntity)

    @Delete
    suspend fun deleteSite(site: JobSiteEntity)
}

@Dao
interface ClientDao {
    @Query("SELECT * FROM clients ORDER BY companyName ASC")
    fun getAllClients(): Flow<List<ClientEntity>>

    @Query("SELECT COUNT(*) FROM clients")
    suspend fun getClientCount(): Int

    @Query("SELECT * FROM clients WHERE id = :id LIMIT 1")
    suspend fun getClientById(id: Long): ClientEntity?

    @Query("DELETE FROM clients")
    suspend fun clearClients()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClient(client: ClientEntity): Long

    @Update
    suspend fun updateClient(client: ClientEntity)

    @Delete
    suspend fun deleteClient(client: ClientEntity)
}

@Dao
interface ShiftLogDao {
    @Transaction
    @Query("SELECT * FROM shift_logs ORDER BY clockInTime DESC")
    fun getAllShiftsWithDetails(): Flow<List<ShiftWithDetails>>

    @Transaction
    @Query("SELECT * FROM shift_logs WHERE status = 'PENDING' ORDER BY clockInTime DESC")
    fun getPendingShifts(): Flow<List<ShiftWithDetails>>

    @Transaction
    @Query("SELECT * FROM shift_logs WHERE employeeId = :empId ORDER BY clockInTime DESC")
    fun getShiftsByEmployee(empId: Long): Flow<List<ShiftWithDetails>>

    @Transaction
    @Query("SELECT * FROM shift_logs WHERE id = :id LIMIT 1")
    suspend fun getShiftById(id: Long): ShiftWithDetails?

    @Query("DELETE FROM shift_logs")
    suspend fun clearShifts()

    @Transaction
    @Query("SELECT * FROM shift_logs WHERE clockInTime >= :startTime AND clockInTime <= :endTime AND status = 'APPROVED' ORDER BY clockInTime ASC")
    suspend fun getApprovedShiftsBetween(startTime: Long, endTime: Long): List<ShiftWithDetails>

    @Transaction
    @Query("SELECT * FROM shift_logs WHERE jobSiteId = :siteId AND status = 'APPROVED' ORDER BY clockInTime ASC")
    suspend fun getApprovedShiftsForSite(siteId: Long): List<ShiftWithDetails>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShift(shift: ShiftLogEntity): Long

    @Update
    suspend fun updateShift(shift: ShiftLogEntity)

    @Query("UPDATE shift_logs SET status = :status, verifiedAt = :verifiedAt, verifiedBy = :verifiedBy, adminNote = :note WHERE id = :shiftId")
    suspend fun updateShiftStatus(shiftId: Long, status: String, verifiedAt: Long, verifiedBy: String, note: String?)
}

@Dao
interface ShiftPhotoDao {
    @Query("SELECT * FROM shift_photos WHERE shiftId = :shiftId ORDER BY timestamp ASC")
    suspend fun getPhotosForShift(shiftId: Long): List<ShiftPhotoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: ShiftPhotoEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhotos(photos: List<ShiftPhotoEntity>)

    @Query("DELETE FROM shift_photos")
    suspend fun clearPhotos()
}

@Dao
interface InvoiceDao {
    @Query("SELECT * FROM invoices ORDER BY createdAt DESC")
    fun getAllInvoices(): Flow<List<InvoiceEntity>>

    @Query("SELECT * FROM invoices WHERE id = :id LIMIT 1")
    suspend fun getInvoiceById(id: Long): InvoiceEntity?

    @Query("DELETE FROM invoices")
    suspend fun clearInvoices()
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoice(invoice: InvoiceEntity): Long

    @Update
    suspend fun updateInvoice(invoice: InvoiceEntity)
    @Query("UPDATE invoices SET status = :status WHERE id = :id")
    suspend fun updateInvoiceStatus(id: Long, status: String)
}

@Dao
interface InviteDao {
    @Query("SELECT * FROM invite_tokens WHERE inviteCode = :code LIMIT 1")
    suspend fun getInviteByCode(code: String): InviteTokenEntity?

    @Query("SELECT * FROM invite_tokens ORDER BY createdAt DESC")
    fun getAllInvites(): Flow<List<InviteTokenEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvite(invite: InviteTokenEntity): Long

    @Update
    suspend fun updateInvite(invite: InviteTokenEntity)

    @Query("UPDATE invite_tokens SET isUsed = 1 WHERE inviteCode = :code")
    suspend fun markInviteUsed(code: String)
}

@Dao
interface AuditAlertDao {
    @Query("SELECT * FROM audit_alerts ORDER BY timestamp DESC LIMIT 50")
    fun getAllAlerts(): Flow<List<AuditAlertEntity>>

    @Query("SELECT COUNT(*) FROM audit_alerts WHERE isRead = 0")
    fun getUnreadAlertCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: AuditAlertEntity): Long

    @Query("UPDATE audit_alerts SET isRead = 1 WHERE isRead = 0")
    suspend fun markAllAsRead()
}
