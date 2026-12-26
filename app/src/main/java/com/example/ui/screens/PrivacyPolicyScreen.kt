package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.example.permissions.AppCapability
import com.example.permissions.CapabilityPermissionsStatusCard
import com.example.permissions.PermissionRationaleDialog
import com.example.permissions.RuntimePermissionHelper
import com.example.permissions.RuntimePermissionHelper.findActivity
import com.example.permissions.rememberGeofenceAuditPermissionController
import com.example.permissions.rememberNotificationPermissionController
import com.example.ui.components.HandymanLegalAgreementData
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.entity.UserAccountEntity

private val DarkBg = Color(0xFF121820)
private val SurfaceDark = Color(0xFF1A222D)
private val BorderDark = Color(0xFF2D3748)
private val PrimaryRed = Color(0xFFB91C1C)
private val EmeraldGreen = Color(0xFF10B981)
private val PurpleAccent = Color(0xFF7C3AED)
private val CyanAccent = Color(0xFF06B6D4)
private val TextWhite = Color(0xFFF1F5F9)
private val TextMuted = Color(0xFF94A3B8)

private const val PRIVACY_POLICY_URL = "https://sites.google.com/view/shift-track-pro-master-policy/home"
private const val PRIVACY_CONTACT_EMAIL = "privacy@shifttrackpro.com"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(
    currentUser: UserAccountEntity?,
    onNavigateBack: () -> Unit,
    onSignOutAndPurge: () -> Unit
) {
    BackHandler { onNavigateBack() }
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = DarkBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Privacy & Data Rights",
                            color = TextWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "ShiftTrack Pro Compliance Center",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("privacy_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextWhite
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL))
                            context.startActivity(intent)
                        },
                        modifier = Modifier.testTag("privacy_open_browser_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInBrowser,
                            contentDescription = "Open in browser",
                            tint = CyanAccent
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SurfaceDark
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = SurfaceDark,
                contentColor = TextWhite,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = CyanAccent
                    )
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            "Policy Document",
                            color = if (selectedTab == 0) CyanAccent else TextMuted,
                            fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    modifier = Modifier.testTag("tab_policy_document")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            "Data & Privacy Controls",
                            color = if (selectedTab == 1) CyanAccent else TextMuted,
                            fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    modifier = Modifier.testTag("tab_privacy_controls")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = {
                        Text(
                            "Contractor Agreement",
                            color = if (selectedTab == 2) CyanAccent else TextMuted,
                            fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    modifier = Modifier.testTag("tab_contractor_agreement")
                )
            }

            when (selectedTab) {
                0 -> PolicyDocumentContent(context)
                1 -> PrivacyControlsContent(
                    currentUser = currentUser,
                    onRequestDeletion = {
                        showDeleteConfirmDialog = true
                    },
                    onPurgeSession = onSignOutAndPurge
                )
                2 -> ContractorWaiverContent(context)
            }
        }
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            containerColor = SurfaceDark,
            title = {
                Text(
                    text = "Request Account & Data Deletion",
                    color = TextWhite,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Under Google Play and GDPR/CCPA data regulations, you have the right to request permanent deletion of your account, shift records, and uploaded photos.\n\nThis action will open your email client to send an official deletion request to our privacy team ($PRIVACY_CONTACT_EMAIL). Your data will be permanently purged within 30 business days.",
                    color = TextMuted,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        val userIdentifier = currentUser?.username ?: "Guest / Local User"
                        val mailUri = Uri.parse("mailto:$PRIVACY_CONTACT_EMAIL?subject=${Uri.encode("Data Deletion Request - ShiftTrack Pro")}&body=${Uri.encode("Hello ShiftTrack Privacy Team,\n\nI would like to request permanent deletion of my account and all associated data:\n- Username: $userIdentifier\n- Display Name: ${currentUser?.displayName ?: "N/A"}\n- Role: ${currentUser?.role ?: "N/A"}\n\nThank you.")}")
                        val emailIntent = Intent(Intent.ACTION_SENDTO, mailUri)
                        try {
                            context.startActivity(emailIntent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "No email client found. Please email $PRIVACY_CONTACT_EMAIL", Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryRed),
                    modifier = Modifier.testTag("confirm_delete_request_button")
                ) {
                    Text("Send Deletion Request", color = TextWhite)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirmDialog = false },
                    modifier = Modifier.testTag("dismiss_delete_request_button")
                ) {
                    Text("Cancel", color = TextMuted)
                }
            }
        )
    }
}

@Composable
private fun PolicyDocumentContent(context: Context) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = EmeraldGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ShiftTrack Pro Privacy Summary",
                        color = TextWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Effective: November 3, 2026\nShiftTrack Pro provides field workforce management and security dispatch operations. We are committed to transparency regarding how data is used.",
                    color = TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL))
                        context.startActivity(intent)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("view_live_policy_button"),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanAccent),
                    border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(CyanAccent))
                ) {
                    Icon(Icons.Default.Launch, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("View Full Live Policy on Google Sites")
                }
            }
        }

        PolicySectionCard(
            title = "1. Location Data & Geofencing",
            icon = Icons.Default.LocationOn,
            iconTint = EmeraldGreen,
            content = "• When used: Foreground GPS coordinates are gathered only at the moment of Clock In and Clock Out.\n• Purpose: To verify physical presence inside designated worksite perimeters.\n• No Background Tracking: The app NEVER tracks your location continuously in the background or outside active work shifts."
        )

        PolicySectionCard(
            title = "2. Patrol Photos & Camera",
            icon = Icons.Default.CameraAlt,
            iconTint = PurpleAccent,
            content = "• When captured: Staged or snapped during active patrol shifts.\n• Purpose: To verify checkpoint completion and provide physical proof of service.\n• Access: Viewable only by company administrators and the verified corporate client assigned to that worksite."
        )

        PolicySectionCard(
            title = "3. Financial & Wage Isolation",
            icon = Icons.Default.Lock,
            iconTint = CyanAccent,
            content = "• Wage rates for employees are protected by an AES-256 PIN Security Vault (PIN 2026).\n• Clients can never view internal employee wages or contractor pay rates.\n• Clients only see verified billed/billable hours and generated invoices."
        )

        PolicySectionCard(
            title = "4. Data Storage & Cloud Sync",
            icon = Icons.Default.Folder,
            iconTint = EmeraldGreen,
            content = "• Shift records, worksites, rates, and client invoices are stored locally in an encrypted-capable SQLite database and synchronized securely with Firebase Cloud Firestore when authenticated via Google Sign-In.\n• Exported timesheets and invoice PDFs write directly to your phone's public /Download/ShiftTrack/ folder using standard Android Scoped Storage."
        )

        PolicySectionCard(
            title = "5. Third-Party Sharing & Ads",
            icon = Icons.Default.Shield,
            iconTint = PrimaryRed,
            content = "• ZERO Advertising: ShiftTrack Pro contains no ads or marketing trackers.\n• ZERO Data Brokerage: We never sell or rent your personal, location, or shift data to any third party."
        )
    }
}

@Composable
private fun PolicySectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    content: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    color = TextWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = content,
                color = TextMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun PrivacyControlsContent(
    currentUser: UserAccountEntity?,
    onRequestDeletion: () -> Unit,
    onPurgeSession: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var permRefreshTick by remember { mutableIntStateOf(0) }
    var showCameraSettingsDialog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permRefreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val geofenceController = rememberGeofenceAuditPermissionController(
        onPermissionGranted = { permRefreshTick++ },
        onPermissionDenied = { permRefreshTick++ }
    )
    val notificationController = rememberNotificationPermissionController(
        onResult = { permRefreshTick++ }
    )
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permRefreshTick++
        if (!granted) {
            val eval = RuntimePermissionHelper.evaluateCapability(
                context = context,
                activity = activity,
                capability = AppCapability.CAMERA_CAPTURE,
                hasRequestedBefore = true
            )
            if (eval.isPermanentlyDenied) {
                showCameraSettingsDialog = true
            }
        }
    }

    val permissionsSnapshot by remember(
        permRefreshTick,
        geofenceController.permissionState,
        geofenceController.isLocationServicesEnabled,
        notificationController.permissionState
    ) {
        derivedStateOf {
            RuntimePermissionHelper.evaluateAllCapabilities(
                context = context,
                activity = activity
            )
        }
    }

    if (showCameraSettingsDialog) {
        PermissionRationaleDialog(
            capability = AppCapability.CAMERA_CAPTURE,
            isSettingsRedirect = true,
            onConfirm = {
                showCameraSettingsDialog = false
                RuntimePermissionHelper.openAppSettings(context)
            },
            onDismiss = { showCameraSettingsDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CapabilityPermissionsStatusCard(
            snapshot = permissionsSnapshot,
            onRequestLocation = { geofenceController.requestLocationPermission() },
            onRequestCamera = { cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA) },
            onRequestNotifications = { notificationController.requestNotificationPermission() },
            onOpenLocationSettings = { geofenceController.openLocationSettings() }
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Current Session Identity",
                    color = TextWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (currentUser != null) {
                    Text(
                        text = "• Username: ${currentUser.username}\n• Display Name: ${currentUser.displayName}\n• Active Role: ${currentUser.role}\n• Email: ${currentUser.email.ifBlank { "Not configured" }}",
                        color = TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                } else {
                    Text(
                        text = "No user currently authenticated (Guest mode / Pre-login state).",
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.DeleteForever,
                        contentDescription = null,
                        tint = PrimaryRed,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Request Account & Data Deletion",
                        color = TextWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Google Play Developer Policy requires a clear mechanism for users to request permanent deletion of their account credentials, shift logs, and uploaded patrol pictures.",
                    color = TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onRequestDeletion,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("request_account_deletion_button")
                ) {
                    Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Submit Deletion Request Email", color = TextWhite)
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.PowerSettingsNew,
                        contentDescription = null,
                        tint = CyanAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Sign Out & Reset Session",
                        color = TextWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Sign out of your active account and clear temporary in-memory credentials on this device.",
                    color = TextMuted,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedButton(
                    onClick = onPurgeSession,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("purge_session_button"),
                    border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(BorderDark))
                ) {
                    Text("Sign Out & Return to Login")
                }
            }
        }
    }
}

@Composable
private fun ContractorWaiverContent(context: Context) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(PrimaryRed, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Gavel,
                        contentDescription = null,
                        tint = TextWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "Contractor Service Agreement",
                        color = TextWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Handyman De Pataz • Liability Waiver & Indemnity",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText("Handyman De Pataz Legal Agreement", HandymanLegalAgreementData.FULL_LEGAL_TEXT)
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, "Full Agreement copied to clipboard!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.testTag("copy_contractor_waiver_btn")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Agreement", tint = CyanAccent)
                }

                IconButton(
                    onClick = {
                        val sendIntent = Intent().apply {
                            action = Intent.ACTION_SEND
                            putExtra(Intent.EXTRA_TITLE, "Handyman De Pataz - Master Contractor Agreement")
                            putExtra(Intent.EXTRA_SUBJECT, "Handyman De Pataz - Master Contractor Agreement & Liability Waiver")
                            putExtra(Intent.EXTRA_TEXT, HandymanLegalAgreementData.FULL_LEGAL_TEXT)
                            type = "text/plain"
                        }
                        val chooserIntent = Intent.createChooser(sendIntent, "Share Contractor Agreement")
                        chooserIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(chooserIntent)
                    },
                    modifier = Modifier.testTag("share_contractor_waiver_btn")
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Share Agreement", tint = TextWhite)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(1.dp, BorderDark, RoundedCornerShape(12.dp)),
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .verticalScroll(scrollState)
            ) {
                Text(
                    text = HandymanLegalAgreementData.FULL_LEGAL_TEXT,
                    color = TextWhite,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
