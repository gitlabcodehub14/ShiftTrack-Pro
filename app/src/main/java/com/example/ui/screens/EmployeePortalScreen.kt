package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.dao.ShiftWithDetails
import com.example.data.entity.JobSiteEntity
import com.example.data.entity.UserAccountEntity
import com.example.permissions.rememberCameraCapturePermissionController
import com.example.permissions.rememberGeofenceAuditPermissionController
import com.example.service.PhotoStorageManager
import com.example.ui.components.GeofenceRadarVisualizer
import com.example.ui.theme.*
import com.example.ui.viewmodel.DistanceMode
import com.example.ui.viewmodel.LiveGpsAuditState
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

enum class EmployeeSubTab {
    CLOCK_IN_OUT,
    MY_TIMESHEETS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeePortalScreen(
    user: UserAccountEntity,
    sites: List<JobSiteEntity>,
    selectedSiteId: Long,
    distanceMode: DistanceMode,
    arrivalLoggedTime: Long?,
    stagedPhotos: List<String>,
    submissionError: String?,
    submissionSuccess: String?,
    myShifts: List<ShiftWithDetails>,
    onSelectSite: (Long) -> Unit,
    onSetDistanceMode: (DistanceMode) -> Unit,
    onRecordArrival: () -> Unit,
    onAddSamplePhoto: (String) -> Unit,
    onAddPhotoUri: (String) -> Unit,
    onRemovePhoto: (Int) -> Unit,
    onSubmitReport: (String, Int) -> Unit,
    onPhotoClick: (String) -> Unit,
    onOpenThemeDialog: (() -> Unit)? = null,
    liveGpsState: LiveGpsAuditState = LiveGpsAuditState(),
    onToggleLiveGps: (Boolean) -> Unit = {},
    onRefreshLiveGps: () -> Unit = {},
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var currentTab by remember { mutableStateOf(EmployeeSubTab.CLOCK_IN_OUT) }
    var workSummary by remember { mutableStateOf("") }
    var breakMinutes by remember { mutableStateOf(30) }
    var cameraErrorMsg by remember { mutableStateOf<String?>(null) }
    val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.US) }
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy", Locale.US) }

    val currentSite = sites.find { it.id == selectedSiteId } ?: sites.firstOrNull()
    val allowedRadius = currentSite?.radiusMeters ?: 100f
    val currentDistance = if (liveGpsState.useLiveGps) {
        liveGpsState.measuredDistanceMeters ?: 999.0f
    } else if (distanceMode == DistanceMode.INSIDE_PERIMETER) {
        18.5f
    } else {
        285.0f
    }
    val isInsideGeofence = if (liveGpsState.useLiveGps) {
        liveGpsState.isInsideGeofence
    } else {
        currentDistance <= allowedRadius
    }

    val geofencePermission = rememberGeofenceAuditPermissionController(
        onPermissionGranted = { onToggleLiveGps(true) },
        onPermissionDenied = { _ -> onToggleLiveGps(false) }
    )

    val cameraController = rememberCameraCapturePermissionController(
        siteName = currentSite?.name ?: "Job Site",
        onPhotoCaptured = { path ->
            cameraErrorMsg = null
            onAddPhotoUri(path)
        },
        onCaptureError = { err ->
            cameraErrorMsg = err
        }
    )

    // Photo picker launcher (zero-permission Android Photo Picker)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let {
            val savedPath = PhotoStorageManager.savePhotoFromUri(context, it)
            if (savedPath != null) {
                cameraErrorMsg = null
                onAddPhotoUri(savedPath)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(RoyalPurple),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = user.displayName.take(1).uppercase(),
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = user.displayName,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "ROLE: EMPLOYEE • $${"%.2f".format(user.hourlyPayRate)}/HR",
                                color = LavenderPurpleLight,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                },
                actions = {
                    if (onOpenThemeDialog != null) {
                        IconButton(
                            onClick = onOpenThemeDialog,
                            modifier = Modifier.testTag("employee_theme_switcher_btn")
                        ) {
                            Icon(imageVector = Icons.Default.Palette, contentDescription = "Switch Theme Palette", tint = LavenderPurpleLight)
                        }
                    }
                    IconButton(
                        onClick = onLogout,
                        modifier = Modifier.testTag("employee_logout_button")
                    ) {
                        Icon(imageVector = Icons.Default.Logout, contentDescription = "Log out", tint = GunmetalTextMuted)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = GunmetalDarkest)
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = GunmetalDark,
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                NavigationBarItem(
                    selected = currentTab == EmployeeSubTab.CLOCK_IN_OUT,
                    onClick = { currentTab = EmployeeSubTab.CLOCK_IN_OUT },
                    icon = { Icon(Icons.Default.PunchClock, contentDescription = null) },
                    label = { Text("Clock In / Out", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = LavenderPurpleLight,
                        indicatorColor = BloodRed
                    )
                )

                NavigationBarItem(
                    selected = currentTab == EmployeeSubTab.MY_TIMESHEETS,
                    onClick = { currentTab = EmployeeSubTab.MY_TIMESHEETS },
                    icon = { Icon(Icons.Default.History, contentDescription = null) },
                    label = { Text("My Timesheets", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = LavenderPurpleLight,
                        indicatorColor = BloodRed
                    )
                )
            }
        },
        containerColor = GunmetalDarkest,
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // TAB 1: CLOCK IN / OUT WITH GEOFENCE & PHOTOS
            if (currentTab == EmployeeSubTab.CLOCK_IN_OUT) {
                // Success / Error Feedback Banners
                if (submissionSuccess != null) {
                    item {
                        Surface(
                            color = EmeraldSuccess.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EmeraldSuccess),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSuccess)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(text = submissionSuccess, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }

                if (submissionError != null) {
                    item {
                        Surface(
                            color = BloodRed.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BloodRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = BloodRedLight)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(text = submissionError, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }

                // Step 1: Job Site Selection
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GunmetalBorder, RoundedCornerShape(16.dp)),
                        colors = CardDefaults.cardColors(containerColor = GunmetalSurface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "ASSIGNED JOB SITE",
                                color = GunmetalTextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(sites.size) { idx ->
                                    val site = sites[idx]
                                    val isSelected = site.id == selectedSiteId
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onSelectSite(site.id) },
                                        label = {
                                            Text(
                                                text = site.name,
                                                fontSize = 12.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BloodRed,
                                            selectedLabelColor = Color.White,
                                            containerColor = GunmetalDark,
                                            labelColor = GunmetalTextLight
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = isSelected,
                                            borderColor = if (isSelected) LavenderPurpleLight else GunmetalBorder
                                        )
                                    )
                                }
                            }

                            if (currentSite != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Client: ${currentSite.clientName} | Perimeter Radius: ${"%.0f".format(currentSite.radiusMeters)}m",
                                    color = LavenderPurpleLight,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                // Step 2: Live Geofence Radar, Permission Audit & Simulation Toggle
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GeofenceRadarVisualizer(
                            distanceMeters = currentDistance,
                            allowedRadiusMeters = allowedRadius,
                            isInside = isInsideGeofence
                        )

                        // Live GPS Audit Controller Card
                        Surface(
                            color = GunmetalSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (liveGpsState.useLiveGps && geofencePermission.isReadyForLiveAudit) EmeraldSuccess.copy(alpha = 0.6f)
                                else GunmetalBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(
                                            imageVector = Icons.Default.GpsFixed,
                                            contentDescription = "Geofence GPS Audit Status",
                                            tint = when {
                                                !geofencePermission.permissionState.isGranted -> AmberWarning
                                                !geofencePermission.isLocationServicesEnabled -> BloodRedLight
                                                liveGpsState.useLiveGps -> EmeraldSuccess
                                                else -> LavenderPurpleLight
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = if (liveGpsState.useLiveGps) "LIVE GPS GEOFENCE AUDIT" else "GEOFENCE SOURCE: SIMULATOR",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.6.sp
                                            )
                                            Text(
                                                text = liveGpsState.statusMessage ?: when {
                                                    !geofencePermission.permissionState.isGranted -> "Foreground location permission not granted."
                                                    !geofencePermission.isLocationServicesEnabled -> "Device GPS is turned off in system settings."
                                                    !geofencePermission.permissionState.isPreciseLocationGranted -> "Approximate location granted; precise GPS recommended."
                                                    else -> "Precise foreground GPS ready for on-site audit."
                                                },
                                                color = GunmetalTextMuted,
                                                fontSize = 11.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Button(
                                        onClick = {
                                            when {
                                                !geofencePermission.permissionState.isGranted -> geofencePermission.requestLocationPermission()
                                                !geofencePermission.isLocationServicesEnabled -> geofencePermission.openLocationSettings()
                                                liveGpsState.useLiveGps -> onRefreshLiveGps()
                                                else -> onToggleLiveGps(true)
                                            }
                                        },
                                        enabled = !liveGpsState.isFetchingFix,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (liveGpsState.useLiveGps) RoyalPurple else BloodRed
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("live_gps_audit_button")
                                    ) {
                                        Text(
                                            text = when {
                                                liveGpsState.isFetchingFix -> "Locating..."
                                                !geofencePermission.permissionState.isGranted -> "Grant GPS"
                                                !geofencePermission.isLocationServicesEnabled -> "Turn On GPS"
                                                liveGpsState.useLiveGps -> "Refresh Fix"
                                                else -> "Use Live GPS"
                                            },
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }

                                HorizontalDivider(color = GunmetalBorder)

                                // Location Testing Toggle for user in emulator
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Test Simulator:",
                                        color = GunmetalTextMuted,
                                        fontSize = 11.sp
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Button(
                                            onClick = { onSetDistanceMode(DistanceMode.INSIDE_PERIMETER) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (!liveGpsState.useLiveGps && distanceMode == DistanceMode.INSIDE_PERIMETER) RoyalPurple else GunmetalDark
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("test_location_inside_btn")
                                        ) {
                                            Text("On-Site (18m)", fontSize = 11.sp, color = Color.White)
                                        }

                                        Button(
                                            onClick = { onSetDistanceMode(DistanceMode.OUTSIDE_BREACH) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (!liveGpsState.useLiveGps && distanceMode == DistanceMode.OUTSIDE_BREACH) BloodRed else GunmetalDark
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("test_location_outside_btn")
                                        ) {
                                            Text("Off-Site (280m)", fontSize = 11.sp, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Step 3: Record Arrival / Shift Active Timer
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (arrivalLoggedTime != null) EmeraldSuccess.copy(alpha = 0.5f) else GunmetalBorder, RoundedCornerShape(16.dp)),
                        colors = CardDefaults.cardColors(containerColor = GunmetalSurface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "ARRIVAL & WORK STATUS",
                                        color = GunmetalTextMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        text = if (arrivalLoggedTime != null) "Work In Progress" else "Not Started Yet",
                                        color = if (arrivalLoggedTime != null) EmeraldSuccess else Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (arrivalLoggedTime != null) {
                                    Surface(
                                        color = EmeraldSuccess.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(20.dp),
                                        border = BorderStroke(1.dp, EmeraldSuccess)
                                    ) {
                                        Text(
                                            text = "ARRIVED ${timeFormat.format(Date(arrivalLoggedTime))}",
                                            color = EmeraldSuccess,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            if (arrivalLoggedTime == null) {
                                Button(
                                    onClick = onRecordArrival,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .border(1.dp, LavenderPurpleLight.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                        .testTag("record_arrival_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = BloodRed),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Record Arrival at Job Site", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Text(
                                    text = "Arrival recorded at site. Complete your tasks, attach photos of your finished work, and submit the shift report below.",
                                    color = GunmetalTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                // Step 4: End-of-Shift Reporting & Photo Uploads (Strict Geofence Locked)
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.5.dp,
                                if (isInsideGeofence) LavenderPurple else BloodRed,
                                RoundedCornerShape(16.dp)
                            ),
                        colors = CardDefaults.cardColors(containerColor = GunmetalDark),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "END-OF-SHIFT REPORTING",
                                    color = LavenderPurpleLight,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )

                                Icon(
                                    imageVector = if (isInsideGeofence) Icons.Default.LockOpen else Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = if (isInsideGeofence) EmeraldSuccess else BloodRed
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = workSummary,
                                onValueChange = { workSummary = it },
                                label = { Text("What work was completed today?") },
                                placeholder = { Text("e.g. Installed high-voltage conduit, wired breaker panel B...") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("work_summary_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = RoyalPurple,
                                    unfocusedBorderColor = GunmetalBorder,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                maxLines = 3
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // Break Duration Selector
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = "Unpaid Break Duration:", color = GunmetalTextLight, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(15, 30, 45, 60).forEach { mins ->
                                        FilterChip(
                                            selected = breakMinutes == mins,
                                            onClick = { breakMinutes = mins },
                                            label = { Text("${mins}m", fontSize = 11.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = RoyalPurple,
                                                selectedLabelColor = Color.White
                                            )
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Photo Upload Section
                            Text(
                                text = "UPLOAD WORK PHOTOS (${stagedPhotos.size} ATTACHED)",
                                color = LavenderPurpleLight,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            // Staged Photos Strip
                            if (stagedPhotos.isNotEmpty()) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    itemsIndexed(stagedPhotos) { index, photoPath ->
                                        Box(
                                            modifier = Modifier
                                                .size(80.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .border(1.dp, RoyalPurple, RoundedCornerShape(10.dp))
                                        ) {
                                            val file = File(photoPath)
                                            AsyncImage(
                                                model = file,
                                                contentDescription = "Work photo $index",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clickable { onPhotoClick(photoPath) }
                                            )

                                            // Delete badge
                                            IconButton(
                                                onClick = { onRemovePhoto(index) },
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .align(Alignment.TopEnd)
                                                    .background(BloodRed, CircleShape)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Remove photo",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                            }

                            if (cameraErrorMsg != null) {
                                Surface(
                                    color = BloodRed.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, BloodRed),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = cameraErrorMsg!!,
                                        color = GunmetalTextLight,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            // Add photo buttons: Live Camera, Zero-Permission Gallery Picker & Watermarked Sample
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            cameraErrorMsg = null
                                            cameraController.launchCameraCapture()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("capture_camera_photo_button"),
                                        colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(imageVector = Icons.Default.CameraAlt, contentDescription = "Take camera photo", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Take Photo", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("pick_gallery_photo_button"),
                                        border = BorderStroke(1.dp, GunmetalBorder),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(imageVector = Icons.Default.PhotoLibrary, contentDescription = "Pick gallery photo", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("From Gallery", fontSize = 12.sp, maxLines = 1)
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        onAddSamplePhoto("Completed installation & verified seals")
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("add_sample_photo_button"),
                                    border = BorderStroke(1.dp, LavenderPurple.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Verified, contentDescription = "Generate watermarked proof", modifier = Modifier.size(16.dp), tint = LavenderPurpleLight)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Generate Watermarked Job Proof", fontSize = 11.sp, color = GunmetalTextLight, maxLines = 1)
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Strict Geofence Guard Banner
                            if (!isInsideGeofence) {
                                Surface(
                                    color = BloodRed.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.5.dp, BloodRed),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(imageVector = Icons.Default.Block, contentDescription = null, tint = BloodRedLight)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "SUBMISSION BLOCKED: OUTSIDE GEOFENCE",
                                                color = BloodRedLight,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "You are ${"%.0f".format(currentDistance)}m away from ${currentSite?.name}. You must be physically inside the ${"%.0f".format(allowedRadius)}m perimeter to submit your shift report and photos.",
                                            color = GunmetalTextLight,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    color = EmeraldSuccess.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, EmeraldSuccess),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Geofence Verified: Physically present on-site (${"%.0f".format(currentDistance)}m from center).",
                                            color = EmeraldSuccess,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Submit Button (Blood Red with Purple Trim)
                            Button(
                                onClick = {
                                    onSubmitReport(workSummary.ifBlank { "Completed routine job tasks with photos attached." }, breakMinutes)
                                    workSummary = ""
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .border(
                                        1.dp,
                                        if (isInsideGeofence) LavenderPurpleLight else Color.Transparent,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .testTag("submit_shift_report_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BloodRed,
                                    disabledContainerColor = GunmetalSurface
                                ),
                                shape = RoundedCornerShape(12.dp),
                                enabled = isInsideGeofence && stagedPhotos.isNotEmpty()
                            ) {
                                Icon(imageVector = Icons.Default.Send, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isInsideGeofence) "Submit Verified Shift Report & Photos" else "Locked - Inside Geofence Required",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }

            // TAB 2: MY TIMESHEETS (VIEW PERSONAL SHIFTS & HOURS)
            if (currentTab == EmployeeSubTab.MY_TIMESHEETS) {
                item {
                    Text(
                        text = "MY TIMESHEETS & EARNINGS",
                        color = LavenderPurpleLight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                // Hours and Earnings Summary
                var myTotalHours = 0.0
                var myApprovedCount = 0
                var myPendingCount = 0

                for (item in myShifts) {
                    val s = item.shift
                    val dur = maxOf(0.0, ((s.clockOutTime - s.clockInTime) / 3600000.0) - (s.breakMinutes / 60.0))
                    myTotalHours += dur
                    if (s.status == "APPROVED") myApprovedCount++ else if (s.status == "PENDING") myPendingCount++
                }

                val myGross = myTotalHours * user.hourlyPayRate

                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, RoyalPurple, RoundedCornerShape(16.dp)),
                        colors = CardDefaults.cardColors(containerColor = GunmetalDark),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Logged Hours: ${"%.1f".format(myTotalHours)}h", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text("Rate: $${"%.2f".format(user.hourlyPayRate)}/hr", color = GunmetalTextMuted, fontSize = 11.sp)
                                }
                                Text("$${"%.2f".format(myGross)}", color = EmeraldSuccess, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Divider(color = GunmetalBorder)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("$myApprovedCount shifts approved by Admin", color = EmeraldSuccess, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("$myPendingCount awaiting review", color = AmberWarning, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "SHIFT BREAKDOWN (${myShifts.size} LOGGED)",
                        color = GunmetalTextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                if (myShifts.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth().border(1.dp, GunmetalBorder, RoundedCornerShape(12.dp)),
                            colors = CardDefaults.cardColors(containerColor = GunmetalSurface)
                        ) {
                            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.HourglassEmpty, contentDescription = null, tint = LavenderPurple, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("No shift timesheets found.", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("Switch to 'Clock In / Out' to submit your first on-site shift report.", color = GunmetalTextMuted, fontSize = 11.sp)
                            }
                        }
                    }
                } else {
                    items(myShifts) { item ->
                        val s = item.shift
                        val site = item.jobSite
                        val netHours = maxOf(0.0, ((s.clockOutTime - s.clockInTime) / 3600000.0) - (s.breakMinutes / 60.0))

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, GunmetalBorder, RoundedCornerShape(14.dp)),
                            colors = CardDefaults.cardColors(containerColor = GunmetalSurface),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(site?.name ?: "Job Site", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text("${dateFormat.format(Date(s.clockInTime))} • ${timeFormat.format(Date(s.clockInTime))} - ${timeFormat.format(Date(s.clockOutTime))}", color = GunmetalTextMuted, fontSize = 11.sp)
                                    }

                                    Surface(
                                        color = when (s.status) {
                                            "APPROVED" -> EmeraldSuccess.copy(alpha = 0.2f)
                                            "FLAGGED" -> CrimsonAlert.copy(alpha = 0.2f)
                                            else -> AmberWarning.copy(alpha = 0.2f)
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            text = s.status,
                                            color = when (s.status) {
                                                "APPROVED" -> EmeraldSuccess
                                                "FLAGGED" -> CrimsonAlert
                                                else -> AmberWarning
                                            },
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Net Billable: ${"%.1f".format(netHours)}h (Break: ${s.breakMinutes}m) • Geofence: ${if (s.isGeofenceVerified) "Verified On-Site (${"%.0f".format(s.distanceFromSiteMeters)}m)" else "Flagged"}",
                                    color = LavenderPurpleLight,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )

                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Work: ${s.workSummary}",
                                    color = GunmetalTextLight,
                                    fontSize = 11.sp
                                )

                                if (item.photos.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item.photos.take(4).forEach { p ->
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .border(1.dp, GunmetalBorder, RoundedCornerShape(8.dp))
                                                    .clickable { onPhotoClick(p.photoUri) }
                                            ) {
                                                val file = File(p.photoUri)
                                                AsyncImage(
                                                    model = file,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }
                                    }
                                }

                                if (s.adminNote != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Surface(
                                        color = GunmetalDarkest,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Admin Note (${s.verifiedBy ?: "Admin"}): ${s.adminNote}",
                                            color = LavenderPurpleLight,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(30.dp))
            }
        }
    }
}
