package com.example.permissions

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * Enumerates every runtime-permission-gated hardware and OS capability
 * across Handyman De Pataz — ShiftTrack Pro.
 */
enum class AppCapability(
    val title: String,
    val rationaleTitle: String,
    val rationaleMessage: String,
    val settingsHint: String
) {
    GEOFENCE_AUDIT(
        title = "Foreground Geofence Location",
        rationaleTitle = "Location Required for Geofence Auditing",
        rationaleMessage = "ShiftTrack Pro verifies physical worksite presence at Clock In and Clock Out using foreground GPS coordinates. Location is NEVER tracked in the background.",
        settingsHint = "Allow Location access ('While using the app') in System Settings to enable live geofence auditing."
    ),
    CAMERA_CAPTURE(
        title = "Live Work Proof Camera",
        rationaleTitle = "Camera Access for Job Proof",
        rationaleMessage = "Capture timestamped and geofence-stamped inspection photos directly on-site during active shifts.",
        settingsHint = "Allow Camera access in System Settings to take live on-site photos."
    ),
    NOTIFICATIONS(
        title = "Shift & Breach Notifications",
        rationaleTitle = "Enable Shift & Security Alerts",
        rationaleMessage = "Receive instant alerts for shift approvals, strict geofence perimeter blocks, and completed PDF/CSV downloads.",
        settingsHint = "Enable Notifications in System Settings so critical alerts are delivered."
    ),
    LEGACY_DOWNLOADS_STORAGE(
        title = "Public Downloads Export",
        rationaleTitle = "Storage Access for Exports",
        rationaleMessage = "Required on Android 9 and earlier to save exported PDF timesheets, invoices, CSVs, and shift photos into your public Downloads folder.",
        settingsHint = "Allow Storage access in System Settings to save exported reports."
    )
}

data class CapabilityPermissionState(
    val capability: AppCapability,
    val isGranted: Boolean,
    val isPreciseLocationGranted: Boolean = false,
    val shouldShowRationale: Boolean = false,
    val isPermanentlyDenied: Boolean = false
)

data class AppPermissionsSnapshot(
    val geofence: CapabilityPermissionState,
    val camera: CapabilityPermissionState,
    val notifications: CapabilityPermissionState,
    val legacyDownloads: CapabilityPermissionState,
    val isLocationServicesEnabled: Boolean,
    val isNetworkConnected: Boolean
)

/**
 * Centralized Google Play-compliant runtime permission evaluator and helper.
 *
 * Strictly uses least-privilege, foreground-only permissions (no background location,
 * no broad media storage permissions — media gallery selection uses zero-permission PickVisualMedia).
 */
object RuntimePermissionHelper {

    fun requiredPermissionsFor(capability: AppCapability): Array<String> {
        return when (capability) {
            AppCapability.GEOFENCE_AUDIT -> arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
            AppCapability.CAMERA_CAPTURE -> arrayOf(Manifest.permission.CAMERA)
            AppCapability.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                arrayOf(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                emptyArray()
            }
            AppCapability.LEGACY_DOWNLOADS_STORAGE -> if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else {
                emptyArray()
            }
        }
    }

    fun allCoreRuntimePermissions(): Array<String> {
        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.CAMERA
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms += Manifest.permission.POST_NOTIFICATIONS
        }
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            perms += Manifest.permission.WRITE_EXTERNAL_STORAGE
        }
        return perms.toTypedArray()
    }

    fun hasPermission(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun hasPreciseLocationPermission(context: Context): Boolean {
        return hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun hasLocationPermission(context: Context): Boolean {
        return hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
            hasPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    fun hasCameraPermission(context: Context): Boolean {
        return hasPermission(context, Manifest.permission.CAMERA)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
    }

    fun hasLegacyDownloadsPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            hasPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            // Android 10+ uses Scoped Storage / MediaStore.Downloads with zero permissions
            true
        }
    }

    fun isLocationServicesEnabled(context: Context): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                locationManager.isLocationEnabled
            } else {
                @Suppress("DEPRECATION")
                locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }
        } catch (_: Exception) {
            false
        }
    }

    fun isNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        return try {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }

    fun evaluateCapability(
        context: Context,
        activity: Activity? = context.findActivity(),
        capability: AppCapability,
        hasRequestedBefore: Boolean = false
    ): CapabilityPermissionState {
        val isGranted = when (capability) {
            AppCapability.GEOFENCE_AUDIT -> hasLocationPermission(context)
            AppCapability.CAMERA_CAPTURE -> hasCameraPermission(context)
            AppCapability.NOTIFICATIONS -> hasNotificationPermission(context)
            AppCapability.LEGACY_DOWNLOADS_STORAGE -> hasLegacyDownloadsPermission(context)
        }

        val preciseGranted = if (capability == AppCapability.GEOFENCE_AUDIT) {
            hasPreciseLocationPermission(context)
        } else {
            isGranted
        }

        if (isGranted) {
            return CapabilityPermissionState(
                capability = capability,
                isGranted = true,
                isPreciseLocationGranted = preciseGranted,
                shouldShowRationale = false,
                isPermanentlyDenied = false
            )
        }

        val required = requiredPermissionsFor(capability)
        val shouldShowRationale = activity != null && required.any { perm ->
            ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
        }
        val isPermanentlyDenied = hasRequestedBefore && !shouldShowRationale

        return CapabilityPermissionState(
            capability = capability,
            isGranted = false,
            isPreciseLocationGranted = false,
            shouldShowRationale = shouldShowRationale,
            isPermanentlyDenied = isPermanentlyDenied
        )
    }

    fun evaluateAllCapabilities(
        context: Context,
        activity: Activity? = context.findActivity(),
        requestedCapabilities: Set<AppCapability> = emptySet()
    ): AppPermissionsSnapshot {
        return AppPermissionsSnapshot(
            geofence = evaluateCapability(
                context, activity, AppCapability.GEOFENCE_AUDIT,
                AppCapability.GEOFENCE_AUDIT in requestedCapabilities
            ),
            camera = evaluateCapability(
                context, activity, AppCapability.CAMERA_CAPTURE,
                AppCapability.CAMERA_CAPTURE in requestedCapabilities
            ),
            notifications = evaluateCapability(
                context, activity, AppCapability.NOTIFICATIONS,
                AppCapability.NOTIFICATIONS in requestedCapabilities
            ),
            legacyDownloads = evaluateCapability(
                context, activity, AppCapability.LEGACY_DOWNLOADS_STORAGE,
                AppCapability.LEGACY_DOWNLOADS_STORAGE in requestedCapabilities
            ),
            isLocationServicesEnabled = isLocationServicesEnabled(context),
            isNetworkConnected = isNetworkConnected(context)
        )
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openLocationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun Context.findActivity(): Activity? {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }
}
