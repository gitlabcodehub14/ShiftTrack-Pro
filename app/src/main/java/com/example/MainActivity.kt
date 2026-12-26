package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutGoogle
import com.example.permissions.RuntimePermissionHelper
import com.example.permissions.rememberDownloadsStoragePermissionController
import com.example.ui.components.ChangePasswordDialog
import com.example.ui.components.PhotoLightboxModal
import com.example.ui.components.ThemeSelectionDialog
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AdminSetupWizardScreen
import com.example.ui.screens.ClientPortalScreen
import com.example.ui.screens.EmployeePortalScreen
import com.example.ui.screens.JoinWithInviteScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.ServicesMenuLandingScreen
import com.example.ui.theme.ShiftTrackTheme
import com.example.ui.viewmodel.ShiftTrackViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private var initialDeepLinkCode: String? = null
    private val deepLinkState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val extractedCode = extractInviteCodeFromIntent(intent)
        initialDeepLinkCode = extractedCode
        deepLinkState.value = extractedCode

        enableEdgeToEdge()
        setContent {
            val viewModel: ShiftTrackViewModel = viewModel()
            val context = LocalContext.current
            val coroutineScope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }
            val currentTheme by viewModel.currentTheme.collectAsStateWithLifecycle()
            var showThemeDialog by remember { mutableStateOf(false) }

            ShiftTrackTheme(palette = currentTheme) {
                val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
                val loginState by viewModel.loginState.collectAsStateWithLifecycle()
                val serviceRates by viewModel.serviceRates.collectAsStateWithLifecycle()
                val baseDispatchFee by viewModel.baseDispatchFee.collectAsStateWithLifecycle()

                var deepLinkCode by remember { deepLinkState }
                var showJoinWithInvite by remember { mutableStateOf(!deepLinkCode.isNullOrBlank()) }
                var showPrivacyPolicy by remember { mutableStateOf(false) }
                // Services Menu is the default landing screen for prospective clients & all users
                var showServicesMenuLanding by remember { mutableStateOf(currentUser == null && deepLinkCode.isNullOrBlank()) }

                // Restore existing Firebase Google session seamlessly if already authenticated
                LaunchedEffect(Unit) {
                    try {
                        if (FirebaseApp.getApps(context).isNotEmpty() && Firebase.auth.currentUser != null && currentUser == null) {
                            attemptAutoSignIn(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = { fbUser ->
                                    showServicesMenuLanding = false
                                    viewModel.signInWithGoogleUser(fbUser)
                                },
                                onUnauthenticated = {},
                                scope = coroutineScope
                            )
                        }
                    } catch (_: Exception) {}
                }

                // Automatically switch to Join screen if a deep link code is set
                LaunchedEffect(deepLinkCode) {
                    if (!deepLinkCode.isNullOrBlank()) {
                        showJoinWithInvite = true
                        showServicesMenuLanding = false
                    }
                }

                // Startup runtime permission request using centralized least-privilege helper
                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { /* Evaluated dynamically per feature controller */ }

                val downloadsPermission = rememberDownloadsStoragePermissionController()

                LaunchedEffect(Unit) {
                    permissionLauncher.launch(RuntimePermissionHelper.allCoreRuntimePermissions())
                }

                val lightboxUri by viewModel.photoLightboxUri.collectAsStateWithLifecycle()
                if (lightboxUri != null) {
                    PhotoLightboxModal(
                        photoUri = lightboxUri!!,
                        onDismiss = { viewModel.openPhotoLightbox(null) },
                        onDownloadPhoto = { uri ->
                            downloadsPermission.runWithDownloadPermission {
                                viewModel.downloadShiftPhoto(uri, "Enlarged Proof", "Inspection")
                            }
                        }
                    )
                }

                if (currentUser != null && currentUser!!.mustChangePassword) {
                    ChangePasswordDialog(
                        userDisplayName = currentUser!!.displayName.ifBlank { currentUser!!.username },
                        userEmail = currentUser!!.email,
                        onConfirmChange = { newPass ->
                            viewModel.updateCurrentUserPassword(currentUser!!.id, newPass)
                        },
                        onSignOut = {
                            signOutGoogle(credentialManager, coroutineScope) {
                                viewModel.logout()
                            }
                        }
                    )
                }

                if (showThemeDialog) {
                    ThemeSelectionDialog(
                        currentPalette = currentTheme,
                        onSelectPalette = { chosenPalette ->
                            viewModel.setTheme(chosenPalette)
                        },
                        onDismiss = { showThemeDialog = false }
                    )
                }

                if (showPrivacyPolicy) {
                    PrivacyPolicyScreen(
                        currentUser = currentUser,
                        onNavigateBack = { showPrivacyPolicy = false },
                        onSignOutAndPurge = {
                            viewModel.signOutAndPurgeCloud {
                                signOutGoogle(credentialManager, coroutineScope) {
                                    showPrivacyPolicy = false
                                }
                            }
                        }
                    )
                } else if (currentUser == null) {
                    if (showJoinWithInvite) {
                        BackHandler {
                            showJoinWithInvite = false
                            deepLinkCode = null
                        }

                        JoinWithInviteScreen(
                            initialCode = deepLinkCode ?: "",
                            onValidateCode = { code, cb ->
                                viewModel.validateInviteCode(code, cb)
                            },
                            onRegister = { code, u, p, name, cb ->
                                viewModel.registerWithInvite(code, u, p, name) { res ->
                                    cb(res)
                                    if (res.isSuccess) {
                                        showJoinWithInvite = false
                                        deepLinkCode = null
                                    }
                                }
                            },
                            onBackToLogin = {
                                showJoinWithInvite = false
                                deepLinkCode = null
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (showServicesMenuLanding) {
                        // Public Services & Pricing Menu for Handyman De Pataz (Landing Screen)
                        ServicesMenuLandingScreen(
                            onNavigateToLogin = {
                                showServicesMenuLanding = false
                            },
                            onNavigateToJoinWithInvite = {
                                showJoinWithInvite = true
                            },
                            onOpenThemeDialog = {
                                showThemeDialog = true
                            },
                            serviceRates = serviceRates,
                            baseDispatchFee = baseDispatchFee,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        // Standard Portal Sign In Screen for Admins, Employees, and Clients
                        BackHandler {
                            showServicesMenuLanding = true
                        }

                        LoginScreen(
                            loginState = loginState,
                            onLogin = { u, p -> viewModel.login(u, p) },
                            onNavigateToServicesMenu = { showServicesMenuLanding = true },
                            onNavigateToJoinWithInvite = { showJoinWithInvite = true },
                            onOpenPrivacyPolicy = { showPrivacyPolicy = true },
                            onGoogleSignInSuccess = { fbUser -> viewModel.signInWithGoogleUser(fbUser) },
                            onGoogleSignInError = { errMsg -> viewModel.onGoogleSignInError(errMsg) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    val user = currentUser!!
                    BackHandler {
                        signOutGoogle(credentialManager, coroutineScope) {
                            viewModel.logout()
                        }
                    }

                    when (user.role) {
                        "ADMIN" -> {
                                    val currentTab by viewModel.adminTab.collectAsStateWithLifecycle()
                                    val pendingShifts by viewModel.pendingShifts.collectAsStateWithLifecycle()
                                    val allShifts by viewModel.allShifts.collectAsStateWithLifecycle()
                                    val sites by viewModel.activeSites.collectAsStateWithLifecycle()
                                    val clients by viewModel.allClients.collectAsStateWithLifecycle()
                                    val invoices by viewModel.allInvoices.collectAsStateWithLifecycle()
                                    val alerts by viewModel.alerts.collectAsStateWithLifecycle()
                                    val unreadAlertCount by viewModel.unreadAlertCount.collectAsStateWithLifecycle()
                                    val employees by viewModel.allEmployees.collectAsStateWithLifecycle()
                                    val selectedShiftDetail by viewModel.selectedShiftDetail.collectAsStateWithLifecycle()
                                    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsStateWithLifecycle()
                                    val exportNotification by viewModel.exportNotification.collectAsStateWithLifecycle()
                                    val lastExportResult by viewModel.lastExportResult.collectAsStateWithLifecycle()

                                    AdminDashboardScreen(
                                        user = user,
                                        currentTab = currentTab,
                                        pendingShifts = pendingShifts,
                                        allShifts = allShifts,
                                        sites = sites,
                                        clients = clients,
                                        invoices = invoices,
                                        alerts = alerts,
                                        unreadAlertCount = unreadAlertCount,
                                        employees = employees,
                                        selectedShiftDetail = selectedShiftDetail,
                                        isVaultUnlocked = isVaultUnlocked,
                                        exportNotification = exportNotification,
                                        lastExportResult = lastExportResult,
                                        onSelectTab = { viewModel.setAdminTab(it) },
                                        onSelectShiftDetail = { viewModel.selectShiftDetail(it) },
                                        onVerifyShift = { id, app, note -> viewModel.verifyShift(id, app, note) },
                                        onPhotoClick = { viewModel.openPhotoLightbox(it) },
                                        onUnlockVault = { viewModel.unlockVault(it) },
                                        onCreateInvoice = { clientName, siteId, m, y, r, ein, bank ->
                                            viewModel.createInvoice(clientName, siteId, m, y, r, ein, bank)
                                        },
                                        onExportTimesheetPdf = { m, y, emp, r ->
                                            downloadsPermission.runWithDownloadPermission {
                                                viewModel.exportTimesheetPdf(m, y, emp, r)
                                            }
                                        },
                                        onExportPayrollCsv = { m, y ->
                                            downloadsPermission.runWithDownloadPermission {
                                                viewModel.exportPayrollCsv(m, y)
                                            }
                                        },
                                        onExportInvoicePdf = { inv ->
                                            downloadsPermission.runWithDownloadPermission {
                                                viewModel.exportInvoicePdf(inv)
                                            }
                                        },
                                        onOpenFile = { file, mime -> viewModel.openExportedFile(this@MainActivity, file, mime) },
                                        onDismissNotification = { viewModel.dismissExportNotification() },
                                        onMarkAlertsRead = { viewModel.markAlertsRead() },
                                        onAddNewSite = { name, clientName, lat, lng, rad, rate, cid ->
                                            viewModel.addNewJobSite(name, clientName, lat, lng, rad, rate, cid)
                                        },
                                        onUpdateSite = { viewModel.updateJobSite(it) },
                                        onDeleteSite = { viewModel.deleteJobSite(it) },
                                        onAddNewEmployee = { name, u, p, ph, em, r ->
                                            viewModel.addEmployee(name, u, p, ph, em, r)
                                        },
                                        onUpdateEmployee = { viewModel.updateEmployee(it) },
                                        onDeleteEmployee = { viewModel.deleteEmployee(it) },
                                        onAddNewClient = { co, cp, ph, em, addr, n, defPass ->
                                            viewModel.addClient(co, cp, ph, em, addr, n, defPass)
                                        },
                                        onUpdateClient = { viewModel.updateClient(it) },
                                        onDeleteClient = { viewModel.deleteClient(it) },
                                        onShareEmployeeInvite = { name, email ->
                                            viewModel.generateEmployeeInvite(name, email) { invite ->
                                                viewModel.shareInvite(this@MainActivity, invite)
                                            }
                                        },
                                        onShareClientInvite = { clientId, companyName, email ->
                                            viewModel.generateClientInvite(clientId, companyName, email) { invite ->
                                                viewModel.shareInvite(this@MainActivity, invite)
                                            }
                                        },
                                        onShareClientCredentials = { companyName, email, defPass ->
                                            viewModel.shareClientCredentials(this@MainActivity, companyName, email, defPass)
                                        },
                                        serviceRates = serviceRates,
                                        baseDispatchFee = baseDispatchFee,
                                        onUpdateServiceRates = { p, e, c, ex, d ->
                                            viewModel.updateServiceRates(p, e, c, ex, d)
                                        },
                                        onChangeVaultPin = { newPin -> viewModel.updateVaultPin(newPin) },
                                        onOpenThemeDialog = { showThemeDialog = true },
                                        onLogout = {
                                            signOutGoogle(credentialManager, coroutineScope) {
                                                viewModel.logout()
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                "CLIENT" -> {
                                    // Dedicated Client Portal: Billed & Billable hours + Verified shift pictures
                                    val sites by viewModel.allSites.collectAsStateWithLifecycle()
                                    val clients by viewModel.allClients.collectAsStateWithLifecycle()
                                    val allShifts by viewModel.allShifts.collectAsStateWithLifecycle()
                                    val invoices by viewModel.allInvoices.collectAsStateWithLifecycle()
                                    val exportNotification by viewModel.exportNotification.collectAsStateWithLifecycle()
                                    val lastExportResult by viewModel.lastExportResult.collectAsStateWithLifecycle()

                                    val clientEntity = remember(clients, user.clientId, user.displayName) {
                                        clients.find { it.id == user.clientId }
                                            ?: clients.find { it.companyName.equals(user.displayName, ignoreCase = true) }
                                    }

                                    ClientPortalScreen(
                                        user = user,
                                        client = clientEntity,
                                        sites = sites,
                                        allShifts = allShifts,
                                        invoices = invoices,
                                        exportNotification = exportNotification,
                                        lastExportResult = lastExportResult,
                                        onExportInvoicePdf = { inv ->
                                            downloadsPermission.runWithDownloadPermission {
                                                viewModel.exportInvoicePdf(inv)
                                            }
                                        },
                                        onDownloadShiftReport = { shift ->
                                            downloadsPermission.runWithDownloadPermission {
                                                viewModel.downloadShiftReport(shift)
                                            }
                                        },
                                        onDownloadPhoto = { uri, caption, site ->
                                            downloadsPermission.runWithDownloadPermission {
                                                viewModel.downloadShiftPhoto(uri, caption, site)
                                            }
                                        },
                                        onDownloadAllShiftPhotos = { shift ->
                                            downloadsPermission.runWithDownloadPermission {
                                                viewModel.downloadAllShiftPhotos(shift)
                                            }
                                        },
                                        onOpenFile = { file, mime -> viewModel.openExportedFile(this@MainActivity, file, mime) },
                                        onDismissNotification = { viewModel.dismissExportNotification() },
                                        onMarkInvoicePaid = { viewModel.markInvoicePaid(it) },
                                        onPhotoClick = { viewModel.openPhotoLightbox(it) },
                                        onOpenThemeDialog = { showThemeDialog = true },
                                        onLogout = {
                                            signOutGoogle(credentialManager, coroutineScope) {
                                                viewModel.logout()
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                else -> {
                                    // Field Employee Portal
                                    val sites by viewModel.activeSites.collectAsStateWithLifecycle()
                                    val selectedSiteId by viewModel.selectedSiteId.collectAsStateWithLifecycle()
                                    val distanceMode by viewModel.distanceMode.collectAsStateWithLifecycle()
                                    val liveGpsState by viewModel.liveGpsState.collectAsStateWithLifecycle()
                                    val arrivalLoggedTime by viewModel.employeeArrivalLogged.collectAsStateWithLifecycle()
                                    val stagedPhotos by viewModel.stagedPhotos.collectAsStateWithLifecycle()
                                    val submissionError by viewModel.fieldSubmissionError.collectAsStateWithLifecycle()
                                    val submissionSuccess by viewModel.fieldSubmissionSuccess.collectAsStateWithLifecycle()
                                    val allShifts by viewModel.allShifts.collectAsStateWithLifecycle()
                                    val myShifts = remember(allShifts, user.id) {
                                        allShifts.filter { it.shift.employeeId == user.id }
                                    }

                                    EmployeePortalScreen(
                                        user = user,
                                        sites = sites,
                                        selectedSiteId = selectedSiteId,
                                        distanceMode = distanceMode,
                                        arrivalLoggedTime = arrivalLoggedTime,
                                        stagedPhotos = stagedPhotos,
                                        submissionError = submissionError,
                                        submissionSuccess = submissionSuccess,
                                        myShifts = myShifts,
                                        onSelectSite = { viewModel.setSelectedSiteId(it) },
                                        onSetDistanceMode = { viewModel.setDistanceMode(it) },
                                        onRecordArrival = { viewModel.recordArrival() },
                                        onAddSamplePhoto = { viewModel.addSampleWorkPhoto(it) },
                                        onAddPhotoUri = { viewModel.addPhotoUri(it) },
                                        onRemovePhoto = { viewModel.removeStagedPhoto(it) },
                                        onSubmitReport = { summary, breakMins ->
                                             viewModel.submitEmployeeShiftReport(summary, breakMins)
                                        },
                                        onPhotoClick = { viewModel.openPhotoLightbox(it) },
                                        onOpenThemeDialog = { showThemeDialog = true },
                                        liveGpsState = liveGpsState,
                                        onToggleLiveGps = { viewModel.toggleLiveGpsMode(it) },
                                        onRefreshLiveGps = { viewModel.refreshLiveGeofenceAudit() },
                                        onLogout = {
                                            signOutGoogle(credentialManager, coroutineScope) {
                                                viewModel.logout()
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val code = extractInviteCodeFromIntent(intent)
        if (!code.isNullOrBlank()) {
            initialDeepLinkCode = code
            deepLinkState.value = code
        }
    }

    private fun extractInviteCodeFromIntent(intent: Intent?): String? {
        val uri = intent?.data ?: return null
        // 1. Direct query parameter: ?code=EMP-1234 or ?code=1234
        val codeParam = uri.getQueryParameter("code")
        if (!codeParam.isNullOrBlank()) {
            return codeParam.trim()
        }
        // 2. Direct path segment: shifttrack://invite/EMP-1234 or https://.../invite/EMP-1234
        val lastPath = uri.lastPathSegment
        if (!lastPath.isNullOrBlank() && (lastPath.contains("EMP", ignoreCase = true) || lastPath.contains("CLI", ignoreCase = true) || lastPath.any { it.isDigit() })) {
            return lastPath.trim()
        }
        return null
    }
}
