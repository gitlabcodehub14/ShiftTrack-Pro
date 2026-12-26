package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.cloud.CloudClientRecord
import com.example.data.cloud.CloudInvoiceRecord
import com.example.data.cloud.CloudJobSite
import com.example.data.cloud.CloudRateSettings
import com.example.data.cloud.CloudShiftLog
import com.example.data.cloud.FirestoreCloudRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class FirestoreCloudRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun ensureUserProfile_authenticatedOwner_createsValidProfile() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = FirestoreCloudRepository(firestore, auth)

        val result = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.ensureUserProfile(displayNameOverride = "Alice Handyman", requestedRole = "CLIENT")
        }
        assertTrue("Expected profile creation success: ${result.exceptionOrNull()}", result.isSuccess)
        val profile = result.getOrThrow()
        assertEquals(uid, profile.userId)
        assertEquals("CLIENT", profile.role)
    }

    @Test
    fun upsertAndObserveShiftLog_authenticatedOwner_emitsRealtimeUpdates() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = FirestoreCloudRepository(firestore, auth)
        val docId = "shift_${UUID.randomUUID().toString().take(8)}"

        val createResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.upsertShiftLog(
                CloudShiftLog(
                    id = docId,
                    userId = uid,
                    localId = 101L,
                    employeeName = "Michael",
                    siteName = "Oak Valley Residential Remodel",
                    clockInTime = 1700000000000L,
                    clockOutTime = 1700014400000L,
                    breakMinutes = 30L,
                    submissionLat = 37.7749,
                    submissionLng = -122.4194,
                    distanceFromSiteMeters = 14.0,
                    isGeofenceVerified = true,
                    workSummary = "Replaced kitchen shut-off valve",
                    status = "PENDING",
                    photoCount = 2L
                )
            )
        }
        assertTrue("Expected upsertShiftLog success: ${createResult.exceptionOrNull()}", createResult.isSuccess)
        assertEquals(docId, createResult.getOrThrow())

        val emitted = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeShifts(uid).first { list -> list.any { it.id == docId } }
        }
        assertTrue(emitted.any { it.id == docId && it.workSummary == "Replaced kitchen shut-off valve" })
    }

    @Test
    fun saveRateAndEntitySync_authenticatedOwner_succeeds() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = FirestoreCloudRepository(firestore, auth)
        val suffix = UUID.randomUUID().toString().take(6)

        val rateRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.saveRateSettings(
                CloudRateSettings(
                    id = "rates_$suffix",
                    userId = uid,
                    plumbingRate = 90.0,
                    electricalRate = 105.0,
                    carpentryRate = 85.0,
                    exteriorRate = 80.0,
                    dispatchFee = 50.0
                )
            )
        }
        assertTrue("Expected saveRateSettings success: ${rateRes.exceptionOrNull()}", rateRes.isSuccess)

        val siteRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.upsertJobSite(
                CloudJobSite(
                    id = "site_$suffix",
                    userId = uid,
                    localId = 1L,
                    name = "Pine St Duplex",
                    clientName = "Sarah Jenkins",
                    latitude = 37.7749,
                    longitude = -122.4194,
                    radiusMeters = 120.0,
                    hourlyBillRate = 85.0,
                    active = true
                )
            )
        }
        assertTrue("Expected upsertJobSite success: ${siteRes.exceptionOrNull()}", siteRes.isSuccess)

        val clientRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.upsertClientRecord(
                CloudClientRecord(
                    id = "client_$suffix",
                    userId = uid,
                    localId = 1L,
                    companyName = "Oak Valley Mgmt",
                    contactPerson = "Sarah Jenkins"
                )
            )
        }
        assertTrue("Expected upsertClientRecord success: ${clientRes.exceptionOrNull()}", clientRes.isSuccess)

        val invoiceRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.upsertInvoiceRecord(
                CloudInvoiceRecord(
                    id = "invoice_$suffix",
                    userId = uid,
                    localId = 1L,
                    invoiceNumber = "INV-2026-11-$suffix",
                    clientName = "Oak Valley Mgmt",
                    jobSiteLocalId = 1L,
                    month = 11L,
                    year = 2026L,
                    totalHours = 8.0,
                    hourlyRate = 85.0,
                    grossAmount = 680.0,
                    status = "FINALIZED",
                    encryptedPayload = "enc_payload",
                    sha256Seal = "abcd1234ef56"
                )
            )
        }
        assertTrue("Expected upsertInvoiceRecord success: ${invoiceRes.exceptionOrNull()}", invoiceRes.isSuccess)
    }

    @Test
    fun getShiftById_crossUserAccess_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceRepo = FirestoreCloudRepository(firestore, auth)
        val docId = "shift_priv_${UUID.randomUUID().toString().take(8)}"

        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.upsertShiftLog(
                CloudShiftLog(
                    id = docId,
                    userId = aliceUid,
                    localId = 202L,
                    employeeName = "Michael",
                    siteName = "Oak Valley",
                    clockInTime = 1700000000000L,
                    clockOutTime = 1700010000000L,
                    breakMinutes = 30L,
                    isGeofenceVerified = true,
                    workSummary = "Private shift note",
                    status = "PENDING"
                )
            ).getOrThrow()
        }

        signInTestUser(BOB_EMAIL)
        val bobRepo = FirestoreCloudRepository(firestore, auth)
        val exception = assertThrowsException<FirebaseFirestoreException> {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                bobRepo.getShiftById(docId, targetUserId = aliceUid).getOrThrow()
            }
        }
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, exception.code)
    }

    @Test
    fun upsertShiftLog_approvedShiftNonAdminUpdate_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceRepo = FirestoreCloudRepository(firestore, auth)
        val docId = "shift_locked_${UUID.randomUUID().toString().take(8)}"

        val createRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.upsertShiftLog(
                CloudShiftLog(
                    id = docId,
                    userId = aliceUid,
                    localId = 303L,
                    employeeName = "Michael",
                    siteName = "Apex Tower",
                    clockInTime = 1700000000000L,
                    clockOutTime = 1700010000000L,
                    breakMinutes = 30L,
                    isGeofenceVerified = true,
                    workSummary = "Finalized work",
                    status = "APPROVED"
                )
            )
        }
        assertTrue(createRes.isSuccess)

        val updateRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.upsertShiftLog(
                CloudShiftLog(
                    id = docId,
                    userId = aliceUid,
                    localId = 303L,
                    employeeName = "Michael",
                    siteName = "Apex Tower",
                    clockInTime = 1700000000000L,
                    clockOutTime = 1700010000000L,
                    breakMinutes = 30L,
                    isGeofenceVerified = true,
                    workSummary = "Attempted tamper",
                    status = "APPROVED"
                )
            )
        }
        assertTrue(updateRes.isFailure)
        val fsEx = updateRes.exceptionOrNull()?.unwrapFirestoreException()
        assertNotNull(fsEx)
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx!!.code)
    }

    @Test
    fun observeShifts_unauthenticatedUser_failsWithPermissionDenied() = runBlocking {
        auth.signOut()
        val repository = FirestoreCloudRepository(firestore, auth)

        val exception = assertThrowsException<Exception> {
            withTimeout(FLOW_TIMEOUT_MS) {
                repository.observeShifts("some_alice_uid").first()
            }
        }
        val firestoreException = checkNotNull(exception.unwrapFirestoreException()) {
            "Expected nested FirebaseFirestoreException, got $exception"
        }
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreException.code)
    }

    private companion object {
        const val ALICE_EMAIL = "alice_rules@test.com"
        const val BOB_EMAIL = "bob_rules@test.com"
        const val DEFAULT_TIMEOUT_MS = 5000L
        const val FLOW_TIMEOUT_MS = 4000L
    }
}
