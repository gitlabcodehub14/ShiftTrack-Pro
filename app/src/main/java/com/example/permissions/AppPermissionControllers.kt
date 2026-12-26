package com.example.permissions

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.permissions.RuntimePermissionHelper.findActivity
import com.example.service.PhotoStorageManager
import com.example.ui.theme.*
import java.io.File

private const val PERMISSION_PREFS = "shifttrack_permission_history"

private fun markCapabilityRequested(context: Context, capability: AppCapability) {
    context.getSharedPreferences(PERMISSION_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putBoolean("requested_${capability.name}", true)
        .apply()
}

private fun wasCapabilityRequested(context: Context, capability: AppCapability): Boolean {
    return context.getSharedPreferences(PERMISSION_PREFS, Context.MODE_PRIVATE)
        .getBoolean("requested_${capability.name}", false)
}

/**
 * Controller for Foreground Geofence Auditing permissions & device GPS state.
 */
@Stable
class GeofenceAuditPermissionController(
    val permissionState: CapabilityPermissionState,
    val isLocationServicesEnabled: Boolean,
    val requestLocationPermission: () -> Unit,
    val openAppSettings: () -> Unit,
    val openLocationSettings: () -> Unit,
    val refreshStatus: () -> Unit
) {
    val isReadyForLiveAudit: Boolean
        get() = permissionState.isGranted && isLocationServicesEnabled
}

@Composable
fun rememberGeofenceAuditPermissionController(
    onPermissionGranted: () -> Unit = {},
    onPermissionDenied: (isPermanentlyDenied: Boolean) -> Unit = {}
): GeofenceAuditPermissionController {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var refreshTick by remember { mutableIntStateOf(0) }
    var showRationaleDialog by remember { mutableStateOf(false) }
    var showSettingsRedirectDialog by remember { mutableStateOf(false) }

    val state by remember(refreshTick) {
        derivedStateOf {
            RuntimePermissionHelper.evaluateCapability(
                context = context,
                activity = activity,
                capability = AppCapability.GEOFENCE_AUDIT,
                hasRequestedBefore = wasCapabilityRequested(context, AppCapability.GEOFENCE_AUDIT)
            )
        }
    }
    val locationServicesOn by remember(refreshTick) {
        derivedStateOf { RuntimePermissionHelper.isLocationServicesEnabled(context) }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        markCapabilityRequested(context, AppCapability.GEOFENCE_AUDIT)
        refreshTick++
        val granted = RuntimePermissionHelper.hasLocationPermission(context)
        if (granted) {
            onPermissionGranted()
        } else {
            val evaluated = RuntimePermissionHelper.evaluateCapability(
                context = context,
                activity = activity,
                capability = AppCapability.GEOFENCE_AUDIT,
                hasRequestedBefore = true
            )
            if (evaluated.isPermanentlyDenied) {
                showSettingsRedirectDialog = true
            }
            onPermissionDenied(evaluated.isPermanentlyDenied)
        }
    }

    val launchPrompt = {
        val perms = RuntimePermissionHelper.requiredPermissionsFor(AppCapability.GEOFENCE_AUDIT)
        launcher.launch(perms)
    }

    if (showRationaleDialog) {
        PermissionRationaleDialog(
            capability = AppCapability.GEOFENCE_AUDIT,
            isSettingsRedirect = false,
            onConfirm = {
                showRationaleDialog = false
                launchPrompt()
            },
            onDismiss = { showRationaleDialog = false }
        )
    }

    if (showSettingsRedirectDialog) {
        PermissionRationaleDialog(
            capability = AppCapability.GEOFENCE_AUDIT,
            isSettingsRedirect = true,
            onConfirm = {
                showSettingsRedirectDialog = false
                RuntimePermissionHelper.openAppSettings(context)
            },
            onDismiss = { showSettingsRedirectDialog = false }
        )
    }

    return remember(state, locationServicesOn) {
        GeofenceAuditPermissionController(
            permissionState = state,
            isLocationServicesEnabled = locationServicesOn,
            requestLocationPermission = {
                when {
                    RuntimePermissionHelper.hasPreciseLocationPermission(context) -> {
                        refreshTick++
                        onPermissionGranted()
                    }
                    state.isPermanentlyDenied -> showSettingsRedirectDialog = true
                    state.shouldShowRationale -> showRationaleDialog = true
                    else -> launchPrompt()
                }
            },
            openAppSettings = { RuntimePermissionHelper.openAppSettings(context) },
            openLocationSettings = { RuntimePermissionHelper.openLocationSettings(context) },
            refreshStatus = { refreshTick++ }
        )
    }
}

/**
 * Controller for Live Camera Work-Proof capture using Android FileProvider + TakePicture.
 */
@Stable
class CameraCapturePermissionController(
    val permissionState: CapabilityPermissionState,
    val launchCameraCapture: () -> Unit,
    val openAppSettings: () -> Unit
)

@Composable
fun rememberCameraCapturePermissionController(
    siteName: String,
    onPhotoCaptured: (String) -> Unit,
    onCaptureError: (String) -> Unit = {}
): CameraCapturePermissionController {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var refreshTick by remember { mutableIntStateOf(0) }
    var pendingCaptureFile by remember { mutableStateOf<File?>(null) }
    var showRationaleDialog by remember { mutableStateOf(false) }
    var showSettingsRedirectDialog by remember { mutableStateOf(false) }

    val state by remember(refreshTick) {
        derivedStateOf {
            RuntimePermissionHelper.evaluateCapability(
                context = context,
                activity = activity,
                capability = AppCapability.CAMERA_CAPTURE,
                hasRequestedBefore = wasCapabilityRequested(context, AppCapability.CAMERA_CAPTURE)
            )
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCaptureFile
        if (success && file != null && file.exists() && file.length() > 0L) {
            val stampedPath = PhotoStorageManager.stampWatermarkOnCapturedPhoto(
                context = context,
                sourceFile = file,
                siteName = siteName
            )
            onPhotoCaptured(stampedPath)
        } else if (file != null && file.exists() && file.length() == 0L) {
            file.delete()
        }
        pendingCaptureFile = null
    }

    val launchRealCamera = {
        try {
            val photoFile = PhotoStorageManager.createCameraCaptureFile(context)
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            pendingCaptureFile = photoFile
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            pendingCaptureFile = null
            onCaptureError(e.localizedMessage ?: "Unable to open camera on this device.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        markCapabilityRequested(context, AppCapability.CAMERA_CAPTURE)
        refreshTick++
        if (granted) {
            launchRealCamera()
        } else {
            val eval = RuntimePermissionHelper.evaluateCapability(
                context = context,
                activity = activity,
                capability = AppCapability.CAMERA_CAPTURE,
                hasRequestedBefore = true
            )
            if (eval.isPermanentlyDenied) {
                showSettingsRedirectDialog = true
            } else {
                onCaptureError("Camera permission is required to capture live job-site photos.")
            }
        }
    }

    if (showRationaleDialog) {
        PermissionRationaleDialog(
            capability = AppCapability.CAMERA_CAPTURE,
            isSettingsRedirect = false,
            onConfirm = {
                showRationaleDialog = false
                cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
            },
            onDismiss = { showRationaleDialog = false }
        )
    }

    if (showSettingsRedirectDialog) {
        PermissionRationaleDialog(
            capability = AppCapability.CAMERA_CAPTURE,
            isSettingsRedirect = true,
            onConfirm = {
                showSettingsRedirectDialog = false
                RuntimePermissionHelper.openAppSettings(context)
            },
            onDismiss = { showSettingsRedirectDialog = false }
        )
    }

    return remember(state, siteName) {
        CameraCapturePermissionController(
            permissionState = state,
            launchCameraCapture = {
                when {
                    RuntimePermissionHelper.hasCameraPermission(context) -> launchRealCamera()
                    state.isPermanentlyDenied -> showSettingsRedirectDialog = true
                    state.shouldShowRationale -> showRationaleDialog = true
                    else -> cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                }
            },
            openAppSettings = { RuntimePermissionHelper.openAppSettings(context) }
        )
    }
}

/**
 * Controller for Notification delivery permission (Android 13+ POST_NOTIFICATIONS).
 */
@Stable
class NotificationPermissionController(
    val permissionState: CapabilityPermissionState,
    val requestNotificationPermission: () -> Unit,
    val openAppSettings: () -> Unit
)

@Composable
fun rememberNotificationPermissionController(
    onResult: (Boolean) -> Unit = {}
): NotificationPermissionController {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var refreshTick by remember { mutableIntStateOf(0) }
    var showRationaleDialog by remember { mutableStateOf(false) }
    var showSettingsRedirectDialog by remember { mutableStateOf(false) }

    val state by remember(refreshTick) {
        derivedStateOf {
            RuntimePermissionHelper.evaluateCapability(
                context = context,
                activity = activity,
                capability = AppCapability.NOTIFICATIONS,
                hasRequestedBefore = wasCapabilityRequested(context, AppCapability.NOTIFICATIONS)
            )
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        markCapabilityRequested(context, AppCapability.NOTIFICATIONS)
        refreshTick++
        if (!granted) {
            val eval = RuntimePermissionHelper.evaluateCapability(
                context = context,
                activity = activity,
                capability = AppCapability.NOTIFICATIONS,
                hasRequestedBefore = true
            )
            if (eval.isPermanentlyDenied) {
                showSettingsRedirectDialog = true
            }
        }
        onResult(granted)
    }

    if (showRationaleDialog) {
        PermissionRationaleDialog(
            capability = AppCapability.NOTIFICATIONS,
            isSettingsRedirect = false,
            onConfirm = {
                showRationaleDialog = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onDismiss = { showRationaleDialog = false }
        )
    }

    if (showSettingsRedirectDialog) {
        PermissionRationaleDialog(
            capability = AppCapability.NOTIFICATIONS,
            isSettingsRedirect = true,
            onConfirm = {
                showSettingsRedirectDialog = false
                RuntimePermissionHelper.openAppSettings(context)
            },
            onDismiss = { showSettingsRedirectDialog = false }
        )
    }

    return remember(state) {
        NotificationPermissionController(
            permissionState = state,
            requestNotificationPermission = {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    RuntimePermissionHelper.hasNotificationPermission(context)
                ) {
                    onResult(true)
                } else if (state.isPermanentlyDenied) {
                    showSettingsRedirectDialog = true
                } else if (state.shouldShowRationale) {
                    showRationaleDialog = true
                } else {
                    launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            openAppSettings = { RuntimePermissionHelper.openAppSettings(context) }
        )
    }
}

/**
 * Controller guarding PDF/CSV/Image Downloads on Android <= 9 (API <= 28).
 * Passes straight through on Android 10+ (Scoped MediaStore.Downloads).
 */
@Stable
class DownloadsStoragePermissionController(
    val permissionState: CapabilityPermissionState,
    val runWithDownloadPermission: (action: () -> Unit) -> Unit
)

@Composable
fun rememberDownloadsStoragePermissionController(): DownloadsStoragePermissionController {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var refreshTick by remember { mutableIntStateOf(0) }
    var pendingDownloadAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showSettingsRedirectDialog by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current

    val state by remember(refreshTick) {
        derivedStateOf {
            RuntimePermissionHelper.evaluateCapability(
                context = context,
                activity = activity,
                capability = AppCapability.LEGACY_DOWNLOADS_STORAGE,
                hasRequestedBefore = wasCapabilityRequested(context, AppCapability.LEGACY_DOWNLOADS_STORAGE)
            )
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        markCapabilityRequested(context, AppCapability.LEGACY_DOWNLOADS_STORAGE)
        refreshTick++
        if (granted) {
            pendingDownloadAction?.invoke()
        } else {
            val eval = RuntimePermissionHelper.evaluateCapability(
                context = context,
                activity = activity,
                capability = AppCapability.LEGACY_DOWNLOADS_STORAGE,
                hasRequestedBefore = true
            )
            if (eval.isPermanentlyDenied) {
                showSettingsRedirectDialog = true
            } else {
                // Still execute export to app-private storage gracefully
                pendingDownloadAction?.invoke()
            }
        }
        pendingDownloadAction = null
    }

    if (showSettingsRedirectDialog) {
        PermissionRationaleDialog(
            capability = AppCapability.LEGACY_DOWNLOADS_STORAGE,
            isSettingsRedirect = true,
            onConfirm = {
                showSettingsRedirectDialog = false
                RuntimePermissionHelper.openAppSettings(context)
            },
            onDismiss = { showSettingsRedirectDialog = false }
        )
    }

    return remember(state) {
        DownloadsStoragePermissionController(
            permissionState = state,
            runWithDownloadPermission = { action ->
                if (RuntimePermissionHelper.hasLegacyDownloadsPermission(context)) {
                    action()
                } else {
                    pendingDownloadAction = action
                    launcher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }
        )
    }
}

@Composable
fun PermissionRationaleDialog(
    capability: AppCapability,
    isSettingsRedirect: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GunmetalDark,
        icon = {
            Icon(
                imageVector = when (capability) {
                    AppCapability.GEOFENCE_AUDIT -> Icons.Default.GpsFixed
                    AppCapability.CAMERA_CAPTURE -> Icons.Default.CameraAlt
                    AppCapability.NOTIFICATIONS -> Icons.Default.NotificationsActive
                    AppCapability.LEGACY_DOWNLOADS_STORAGE -> Icons.Default.Folder
                },
                contentDescription = null,
                tint = LavenderPurpleLight,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = if (isSettingsRedirect) "Open App Settings" else capability.rationaleTitle,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Text(
                text = if (isSettingsRedirect) capability.settingsHint else capability.rationaleMessage,
                color = GunmetalTextLight,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = BloodRed),
                modifier = Modifier.testTag("permission_rationale_confirm_btn")
            ) {
                Text(
                    text = if (isSettingsRedirect) "Open Settings" else "Continue",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("permission_rationale_dismiss_btn")
            ) {
                Text("Not Now", color = GunmetalTextMuted)
            }
        }
    )
}

/**
 * Reusable Capability & Permissions Audit Card used in Compliance Center and Employee Portal.
 */
@Composable
fun CapabilityPermissionsStatusCard(
    snapshot: AppPermissionsSnapshot,
    onRequestLocation: () -> Unit,
    onRequestCamera: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, GunmetalBorder, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = GunmetalSurface),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = LavenderPurpleLight,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "DEVICE CAPABILITIES & PERMISSIONS",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = "Least-privilege foreground permissions • Zero background tracking",
                        color = GunmetalTextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            HorizontalDivider(color = GunmetalBorder)

            CapabilityStatusRow(
                icon = Icons.Default.GpsFixed,
                title = "Geofence Auditing (Location)",
                statusText = when {
                    !snapshot.geofence.isGranted -> "Denied"
                    !snapshot.isLocationServicesEnabled -> "Device GPS Off"
                    snapshot.geofence.isPreciseLocationGranted -> "Precise GPS Ready"
                    else -> "Approximate Only"
                },
                isOk = snapshot.geofence.isGranted && snapshot.isLocationServicesEnabled,
                actionLabel = when {
                    !snapshot.geofence.isGranted -> "Grant"
                    !snapshot.isLocationServicesEnabled -> "Enable GPS"
                    else -> "Granted"
                },
                onAction = {
                    if (!snapshot.geofence.isGranted) onRequestLocation()
                    else if (!snapshot.isLocationServicesEnabled) onOpenLocationSettings()
                },
                testTag = "perm_row_geofence"
            )

            CapabilityStatusRow(
                icon = Icons.Default.CameraAlt,
                title = "On-Site Proof Camera",
                statusText = if (snapshot.camera.isGranted) "Camera Ready" else "Needs Camera Access",
                isOk = snapshot.camera.isGranted,
                actionLabel = if (snapshot.camera.isGranted) "Granted" else "Grant",
                onAction = { if (!snapshot.camera.isGranted) onRequestCamera() },
                testTag = "perm_row_camera"
            )

            CapabilityStatusRow(
                icon = Icons.Default.NotificationsActive,
                title = "Shift & Breach Alerts",
                statusText = if (snapshot.notifications.isGranted) "Alerts Enabled" else "Alerts Disabled",
                isOk = snapshot.notifications.isGranted,
                actionLabel = if (snapshot.notifications.isGranted) "Enabled" else "Enable",
                onAction = { if (!snapshot.notifications.isGranted) onRequestNotifications() },
                testTag = "perm_row_notifications"
            )

            CapabilityStatusRow(
                icon = Icons.Default.Folder,
                title = "Scoped Downloads & Photo Picker",
                statusText = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    "Scoped MediaStore (Zero Permission)"
                } else if (snapshot.legacyDownloads.isGranted) {
                    "Downloads Write Granted"
                } else {
                    "Storage Required (API <= 28)"
                },
                isOk = snapshot.legacyDownloads.isGranted,
                actionLabel = if (snapshot.legacyDownloads.isGranted) "Ready" else "Grant",
                onAction = {},
                testTag = "perm_row_storage"
            )
        }
    }
}

@Composable
private fun CapabilityStatusRow(
    icon: ImageVector,
    title: String,
    statusText: String,
    isOk: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isOk) EmeraldSuccess else AmberWarning,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(text = title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = statusText,
                    color = if (isOk) EmeraldSuccess else AmberWarning,
                    fontSize = 11.sp
                )
            }
        }

        if (isOk) {
            Surface(
                color = EmeraldSuccess.copy(alpha = 0.15f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.5f))
            ) {
                Text(
                    text = actionLabel,
                    color = EmeraldSuccess,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        } else {
            OutlinedButton(
                onClick = onAction,
                border = BorderStroke(1.dp, BloodRedLight),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(text = actionLabel, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
