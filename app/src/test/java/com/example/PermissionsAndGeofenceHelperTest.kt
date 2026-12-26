package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.test.core.app.ApplicationProvider
import com.example.permissions.AppCapability
import com.example.permissions.RuntimePermissionHelper
import com.example.service.GeofenceService
import com.example.service.PhotoStorageManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PermissionsAndGeofenceHelperTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun manifestDeclaresRequiredLeastPrivilegePermissionsAndNoProhibitedPermissions() {
        val pkgInfo = app.packageManager.getPackageInfo(
            app.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val declared = pkgInfo.requestedPermissions?.toSet().orEmpty()

        // Required functional permissions on API 34
        assertTrue(Manifest.permission.INTERNET in declared)
        assertTrue(Manifest.permission.ACCESS_NETWORK_STATE in declared)
        assertTrue(Manifest.permission.ACCESS_FINE_LOCATION in declared)
        assertTrue(Manifest.permission.ACCESS_COARSE_LOCATION in declared)
        assertTrue(Manifest.permission.POST_NOTIFICATIONS in declared)
        assertTrue(Manifest.permission.VIBRATE in declared)
        assertTrue(Manifest.permission.CAMERA in declared)
        // maxSdkVersion="28" automatically excludes WRITE_EXTERNAL_STORAGE on API 29+ (Scoped Storage)
        assertFalse(Manifest.permission.WRITE_EXTERNAL_STORAGE in declared)

        // Play Creator Program & Google Play Policy prohibited/unneeded permissions
        assertFalse(Manifest.permission.ACCESS_BACKGROUND_LOCATION in declared)
        assertFalse("android.permission.READ_MEDIA_IMAGES" in declared)
        assertFalse("android.permission.READ_MEDIA_VIDEO" in declared)
        assertFalse(Manifest.permission.READ_EXTERNAL_STORAGE in declared)
        assertFalse("android.permission.QUERY_ALL_PACKAGES" in declared)
        assertFalse("android.permission.MANAGE_EXTERNAL_STORAGE" in declared)
        assertFalse(Manifest.permission.SYSTEM_ALERT_WINDOW in declared)
    }

    @Test
    fun requiredPermissionsForCapabilitiesApi34() {
        val geo = RuntimePermissionHelper.requiredPermissionsFor(AppCapability.GEOFENCE_AUDIT).toSet()
        assertEquals(
            setOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ),
            geo
        )

        val cam = RuntimePermissionHelper.requiredPermissionsFor(AppCapability.CAMERA_CAPTURE).toList()
        assertEquals(listOf(Manifest.permission.CAMERA), cam)

        val notif = RuntimePermissionHelper.requiredPermissionsFor(AppCapability.NOTIFICATIONS).toList()
        assertEquals(listOf(Manifest.permission.POST_NOTIFICATIONS), notif)

        // API 34 uses zero-permission Scoped MediaStore.Downloads
        val dl = RuntimePermissionHelper.requiredPermissionsFor(AppCapability.LEGACY_DOWNLOADS_STORAGE)
        assertEquals(0, dl.size)
        assertTrue(RuntimePermissionHelper.hasLegacyDownloadsPermission(app))

        val core = RuntimePermissionHelper.allCoreRuntimePermissions().toSet()
        assertTrue(Manifest.permission.ACCESS_FINE_LOCATION in core)
        assertTrue(Manifest.permission.ACCESS_COARSE_LOCATION in core)
        assertTrue(Manifest.permission.CAMERA in core)
        assertTrue(Manifest.permission.POST_NOTIFICATIONS in core)
        assertFalse(Manifest.permission.WRITE_EXTERNAL_STORAGE in core)
    }

    @Test
    @Config(sdk = [28])
    fun requiredPermissionsForLegacyApi28() {
        val pkgInfo = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
        val declared = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue(Manifest.permission.WRITE_EXTERNAL_STORAGE in declared)

        // Pre-API 33 doesn't request POST_NOTIFICATIONS
        assertEquals(0, RuntimePermissionHelper.requiredPermissionsFor(AppCapability.NOTIFICATIONS).size)
        assertTrue(RuntimePermissionHelper.hasNotificationPermission(app))

        // API 28 requires WRITE_EXTERNAL_STORAGE for Downloads compatibility
        assertEquals(
            listOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
            RuntimePermissionHelper.requiredPermissionsFor(AppCapability.LEGACY_DOWNLOADS_STORAGE).toList()
        )
        assertFalse(RuntimePermissionHelper.hasLegacyDownloadsPermission(app))
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        assertTrue(RuntimePermissionHelper.hasLegacyDownloadsPermission(app))
    }

    @Test
    fun evaluateGeofenceCapabilityTransitionsFineCoarseAndDenied() {
        // Initially denied, never requested -> not permanently denied
        val deniedInitial = RuntimePermissionHelper.evaluateCapability(
            context = app,
            activity = null,
            capability = AppCapability.GEOFENCE_AUDIT,
            hasRequestedBefore = false
        )
        assertFalse(deniedInitial.isGranted)
        assertFalse(deniedInitial.isPreciseLocationGranted)
        assertFalse(deniedInitial.isPermanentlyDenied)

        // Denied after previous request with no rationale -> permanently denied
        val deniedAgain = RuntimePermissionHelper.evaluateCapability(
            context = app,
            activity = null,
            capability = AppCapability.GEOFENCE_AUDIT,
            hasRequestedBefore = true
        )
        assertFalse(deniedAgain.isGranted)
        assertTrue(deniedAgain.isPermanentlyDenied)

        // Coarse-only grant
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        val coarseOnly = RuntimePermissionHelper.evaluateCapability(
            context = app,
            activity = null,
            capability = AppCapability.GEOFENCE_AUDIT,
            hasRequestedBefore = true
        )
        assertTrue(coarseOnly.isGranted)
        assertFalse(coarseOnly.isPreciseLocationGranted)

        // Full precise grant
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        val precise = RuntimePermissionHelper.evaluateCapability(
            context = app,
            activity = null,
            capability = AppCapability.GEOFENCE_AUDIT,
            hasRequestedBefore = true
        )
        assertTrue(precise.isGranted)
        assertTrue(precise.isPreciseLocationGranted)
        assertFalse(precise.isPermanentlyDenied)
    }

    @Test
    fun fetchCurrentDeviceLocationRejectsWithoutPermissionAndResolvesWithFix() = runBlocking {
        // Without permission, must fail with SecurityException
        val deniedResult = GeofenceService.fetchCurrentDeviceLocation(app)
        assertTrue(deniedResult.isFailure)
        assertTrue(deniedResult.exceptionOrNull() is SecurityException)

        // Grant permission & enable GPS provider fix in Robolectric LocationManager
        shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        val lm = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val shadowLm = shadowOf(lm)
        shadowLm.setLocationEnabled(true)
        shadowLm.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        val mockLocation = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = 37.77495
            longitude = -122.41942
            accuracy = 8.0f
            time = System.currentTimeMillis()
        }
        shadowLm.setLastKnownLocation(LocationManager.GPS_PROVIDER, mockLocation)

        val fixResult = GeofenceService.fetchCurrentDeviceLocation(app)
        assertTrue(fixResult.isSuccess)
        val fix = fixResult.getOrNull()!!
        assertEquals(37.77495, fix.latitude, 0.0001)
        assertEquals(-122.41942, fix.longitude, 0.0001)
        assertEquals(8.0f, fix.accuracyMeters, 0.01f)

        val geofenceCheck = GeofenceService.calculateDistance(
            userLat = fix.latitude,
            userLng = fix.longitude,
            targetLat = 37.7749,
            targetLng = -122.4194,
            allowedRadiusMeters = 120f
        )
        assertTrue(geofenceCheck.isInside)
        assertTrue(geofenceCheck.distanceMeters < 25f)
    }

    @Test
    fun cameraCaptureFileCreatedInsideShiftPhotosDirectory() {
        val file = PhotoStorageManager.createCameraCaptureFile(app)
        assertTrue(file.parentFile?.exists() == true)
        assertEquals("shift_photos", file.parentFile?.name)
        assertTrue(file.name.startsWith("camera_"))
        assertTrue(file.name.endsWith(".jpg"))
    }
}
