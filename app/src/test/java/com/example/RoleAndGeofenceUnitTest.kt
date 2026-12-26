package com.example

import com.example.data.entity.UserPermission
import com.example.data.entity.UserRole
import com.example.data.entity.ClientEntity
import com.example.service.AesVaultManager
import com.example.service.GeofenceService
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoleAndGeofenceUnitTest {

    @Test
    fun testAdminRolePermissions() {
        val adminRole = UserRole.ADMIN
        val permissions = UserPermission.getPermissionsForRole(adminRole)

        assertTrue(permissions.contains(UserPermission.MANAGE_EMPLOYEES))
        assertTrue(permissions.contains(UserPermission.APPROVE_SHIFTS))
        assertTrue(permissions.contains(UserPermission.VIEW_PAYROLL_SUMMARIES))
        assertTrue(permissions.contains(UserPermission.GENERATE_INVOICES))
        assertFalse(permissions.contains(UserPermission.CLOCK_IN_OUT))
    }

    @Test
    fun testEmployeeRolePermissions() {
        val employeeRole = UserRole.EMPLOYEE
        val permissions = UserPermission.getPermissionsForRole(employeeRole)

        assertTrue(permissions.contains(UserPermission.CLOCK_IN_OUT))
        assertTrue(permissions.contains(UserPermission.VIEW_OWN_TIMESHEETS))
        assertFalse(permissions.contains(UserPermission.MANAGE_EMPLOYEES))
        assertFalse(permissions.contains(UserPermission.APPROVE_SHIFTS))
        assertFalse(permissions.contains(UserPermission.GENERATE_INVOICES))
    }

    @Test
    fun testGeofenceCalculation() {
        val insideResult = GeofenceService.calculateDistance(
            userLat = 37.7750,
            userLng = -122.4194,
            targetLat = 37.7749,
            targetLng = -122.4194,
            allowedRadiusMeters = 100f
        )
        assertTrue(insideResult.isInside)
        assertTrue(insideResult.distanceMeters < 100f)

        val outsideResult = GeofenceService.calculateDistance(
            userLat = 37.7950,
            userLng = -122.4194,
            targetLat = 37.7749,
            targetLng = -122.4194,
            allowedRadiusMeters = 100f
        )
        assertFalse(outsideResult.isInside)
        assertTrue(outsideResult.distanceMeters > 100f)
        assertTrue(outsideResult.discrepancyMeters > 0f)
    }

    @Test
    fun testAesEncryptionAndSeal() {
        val samplePayload = "{\"client\":\"Horizon\",\"rate\":95.0,\"hours\":40.0}"
        val ciphertext = AesVaultManager.encryptPayload(samplePayload)
        assertNotNull(ciphertext)
        assertNotEquals(samplePayload, ciphertext)

        val decrypted = AesVaultManager.decryptPayload(ciphertext)
        assertEquals(samplePayload, decrypted)

        val seal = AesVaultManager.generateSha256Seal(samplePayload)
        assertNotNull(seal)
        assertEquals(16, seal.length)
    }

    @Test
    fun testBaseAdminAndMichaelAutoSeeded() = kotlinx.coroutines.runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.database.AppDatabase::class.java).build()
        val repo = com.example.data.repository.ShiftTrackRepository(db, context)

        // Run seed
        repo.ensureBaseAdminAndSeedData()

        // Verify Ryan is seeded as ADMIN
        val ryan = repo.login("ryan_admin", "AdminPassword2026!")
        assertNotNull(ryan)
        assertEquals("ADMIN", ryan?.role)
        assertEquals("work.ryan.wright@gmail.com", ryan?.email)

        // Also test email login alias
        val ryanByEmail = repo.login("work.ryan.wright@gmail.com", "AdminPassword2026!")
        assertNotNull(ryanByEmail)
        assertEquals("ryan_admin", ryanByEmail?.username)

        // Verify Michael is seeded as Lead Field Tech
        val michael = repo.login("michael_field", "FieldWorker2026!")
        assertNotNull(michael)
        assertEquals("EMPLOYEE", michael?.role)
        assertEquals(45.0, michael?.hourlyPayRate ?: 0.0, 0.01)

        db.close()
    }

    @Test
    fun testUnknownInviteCodesAreNotSynthesized() = kotlinx.coroutines.runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.database.AppDatabase::class.java).build()
        val repo = com.example.data.repository.ShiftTrackRepository(db, context)

        assertNull(repo.getInviteByCode("EMP-8921"))
        assertNull(repo.getInviteByCode("CLI-3412"))

        db.close()
    }

    @Test
    fun newWorkspaceUsersDoNotReceiveLocalPasswordAccounts() = kotlinx.coroutines.runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.database.AppDatabase::class.java).build()
        val repo = com.example.data.repository.ShiftTrackRepository(db, context)

        val clientId = repo.addClient(
            ClientEntity(
                companyName = "Northwind",
                contactPerson = "Taylor",
                email = "taylor@example.com"
            )
        )
        assertNull(db.userDao().getUserByClientId(clientId))

        val employeeId = repo.addEmployee(
            displayName = "Alex Employee",
            phone = "",
            email = "alex@example.com",
            hourlyPayRate = 30.0
        )
        assertEquals("", db.userDao().getUserById(employeeId)?.password)

        db.close()
    }
}
