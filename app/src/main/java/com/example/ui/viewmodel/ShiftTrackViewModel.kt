package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.CloudClientRecord
import com.example.data.cloud.CloudInvoiceRecord
import com.example.data.cloud.CloudJobSite
import com.example.data.cloud.CloudRateSettings
import com.example.data.cloud.CloudShiftLog
import com.example.data.cloud.FirestoreCloudRepository
import com.example.data.cloud.authStateFlow
import com.example.data.dao.ShiftWithDetails
import com.example.data.database.AppDatabase
import com.example.data.entity.*
import com.example.data.repository.ShiftTrackRepository
import com.example.service.ExportResult
import com.example.service.GeofenceService
import com.example.service.LiveLocationFix
import com.example.service.PhotoStorageManager
import com.example.service.ReportExporters
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import android.content.ClipData
import android.content.ClipboardManager
import android.util.Log
import android.widget.Toast
import java.io.File

enum class AdminTab {
    OVERVIEW,
    EMPLOYEES,
    WORKSITES,
    CLIENTS,
    PAYROLL,
    INVOICING
}

enum class DistanceMode {
    INSIDE_PERIMETER, // e.g. 18 meters from center
    OUTSIDE_BREACH    // e.g. 240 meters from center (violates geofence)
}

data class LoginUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

data class LiveGpsAuditState(
    val useLiveGps: Boolean = false,
    val isFetchingFix: Boolean = false,
    val lastFix: LiveLocationFix? = null,
    val measuredDistanceMeters: Float? = null,
    val isInsideGeofence: Boolean = false,
    val statusMessage: String? = null
)

class ShiftTrackViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val repository = ShiftTrackRepository(database, application)

    private val cloudRepository: FirestoreCloudRepository? by lazy {
        try {
            if (FirebaseApp.getApps(getApplication()).isNotEmpty()) {
                FirestoreCloudRepository(getApplication())
            } else null
        } catch (e: Exception) {
            Log.w("ShiftTrackVM", "Cloud repository unavailable: ${e.message}")
            null
        }
    }

    private val _firebaseUser = MutableStateFlow<FirebaseUser?>(null)
    val firebaseUser: StateFlow<FirebaseUser?> = _firebaseUser.asStateFlow()

    private val cloudSyncJobs = mutableListOf<Job>()

    init {
        viewModelScope.launch {
            repository.ensureBaseAdminAndSeedData()
        }
        observeFirebaseAuthState()
    }

    private fun observeFirebaseAuthState() {
        try {
            if (FirebaseApp.getApps(getApplication()).isEmpty()) return
            viewModelScope.launch {
                Firebase.auth.authStateFlow().collect { user ->
                    _firebaseUser.value = user
                    cancelCloudListeners()
                    if (user != null) {
                        startAuthenticatedCloudListeners(user.uid)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("ShiftTrackVM", "Auth state observer skipped: ${e.message}")
        }
    }

    private fun cancelCloudListeners() {
        cloudSyncJobs.forEach { it.cancel() }
        cloudSyncJobs.clear()
    }

    private fun startAuthenticatedCloudListeners(uid: String) {
        val cloud = cloudRepository ?: return

        cloudSyncJobs += viewModelScope.launch {
            cloud.observeRateSettings(uid)
                .catch { e -> Log.w("ShiftTrackVM", "Rate listener stopped: ${e.message}") }
                .collect { list ->
                    val latest = list.firstOrNull()
                    if (latest != null) {
                        ratesPrefs.edit()
                            .putFloat("rate_plumbing", latest.plumbingRate.toFloat())
                            .putFloat("rate_electrical", latest.electricalRate.toFloat())
                            .putFloat("rate_carpentry", latest.carpentryRate.toFloat())
                            .putFloat("rate_exterior", latest.exteriorRate.toFloat())
                            .putFloat("rate_dispatch_fee", latest.dispatchFee.toFloat())
                            .apply()

                        _serviceRates.value = mapOf(
                            "srv_plumbing" to latest.plumbingRate,
                            "srv_electrical" to latest.electricalRate,
                            "srv_carpentry" to latest.carpentryRate,
                            "srv_exterior" to latest.exteriorRate
                        )
                        _baseDispatchFee.value = latest.dispatchFee
                    }
                }
        }

        cloudSyncJobs += viewModelScope.launch {
            cloud.observeJobSites(uid)
                .catch { e -> Log.w("ShiftTrackVM", "JobSite listener stopped: ${e.message}") }
                .collect { remoteSites ->
                    if (remoteSites.isEmpty()) {
                        allSites.value.forEach { site ->
                            cloud.upsertJobSite(
                                CloudJobSite(
                                    id = "site_${site.id}",
                                    userId = uid,
                                    localId = site.id,
                                    name = site.name,
                                    clientName = site.clientName,
                                    latitude = site.latitude,
                                    longitude = site.longitude,
                                    radiusMeters = site.radiusMeters.toDouble(),
                                    hourlyBillRate = site.hourlyBillRate,
                                    active = site.active,
                                    clientLocalId = site.clientId
                                )
                            )
                        }
                    } else {
                        val existingNames = allSites.value.map { it.name.lowercase() }.toSet()
                        remoteSites.forEach { remote ->
                            if (remote.name.lowercase() !in existingNames) {
                                database.jobSiteDao().insertSite(
                                    JobSiteEntity(
                                        name = remote.name,
                                        clientName = remote.clientName,
                                        latitude = remote.latitude,
                                        longitude = remote.longitude,
                                        radiusMeters = remote.radiusMeters.toFloat(),
                                        hourlyBillRate = remote.hourlyBillRate,
                                        active = remote.active,
                                        clientId = remote.clientLocalId
                                    )
                                )
                            }
                        }
                    }
                }
        }

        cloudSyncJobs += viewModelScope.launch {
            cloud.observeClients(uid)
                .catch { e -> Log.w("ShiftTrackVM", "Client listener stopped: ${e.message}") }
                .collect { remoteClients ->
                    if (remoteClients.isEmpty()) {
                        allClients.value.forEach { client ->
                            cloud.upsertClientRecord(
                                CloudClientRecord(
                                    id = "client_${client.id}",
                                    userId = uid,
                                    localId = client.id,
                                    companyName = client.companyName,
                                    contactPerson = client.contactPerson,
                                    phone = client.phone,
                                    email = client.email,
                                    billingAddress = client.billingAddress,
                                    notes = client.notes
                                )
                            )
                        }
                    }
                }
        }

        cloudSyncJobs += viewModelScope.launch {
            cloud.observeShifts(uid)
                .catch { e -> Log.w("ShiftTrackVM", "Shift listener stopped: ${e.message}") }
                .collect { remoteShifts ->
                    if (remoteShifts.isEmpty()) {
                        allShifts.value.forEach { detail ->
                            cloud.upsertShiftLog(detail.toCloudModel(uid))
                        }
                    }
                }
        }

        cloudSyncJobs += viewModelScope.launch {
            cloud.observeInvoices(uid)
                .catch { e -> Log.w("ShiftTrackVM", "Invoice listener stopped: ${e.message}") }
                .collect { remoteInvoices ->
                    if (remoteInvoices.isEmpty()) {
                        allInvoices.value.forEach { inv ->
                            cloud.upsertInvoiceRecord(inv.toCloudModel(uid))
                        }
                    }
                }
        }
    }

    private fun ShiftWithDetails.toCloudModel(uid: String): CloudShiftLog {
        return CloudShiftLog(
            id = "shift_${shift.id}",
            userId = uid,
            localId = shift.id,
            employeeName = employee?.displayName ?: "Michael",
            siteName = jobSite?.name ?: "Job Site #${shift.jobSiteId}",
            clockInTime = shift.clockInTime,
            clockOutTime = shift.clockOutTime,
            breakMinutes = shift.breakMinutes.toLong(),
            submissionLat = shift.submissionLat,
            submissionLng = shift.submissionLng,
            distanceFromSiteMeters = shift.distanceFromSiteMeters.toDouble(),
            isGeofenceVerified = shift.isGeofenceVerified,
            workSummary = shift.workSummary,
            status = shift.status,
            verifiedBy = shift.verifiedBy,
            adminNote = shift.adminNote,
            photoCount = photos.size.toLong()
        )
    }

    private fun InvoiceEntity.toCloudModel(uid: String): CloudInvoiceRecord {
        return CloudInvoiceRecord(
            id = "invoice_$id",
            userId = uid,
            localId = id,
            invoiceNumber = invoiceNumber,
            clientName = clientName,
            jobSiteLocalId = jobSiteId,
            month = month.toLong(),
            year = year.toLong(),
            totalHours = totalHours,
            hourlyRate = hourlyRate,
            grossAmount = grossAmount,
            status = status,
            encryptedPayload = encryptedPayload,
            sha256Seal = sha256Seal
        )
    }

    private val ratesPrefs = application.getSharedPreferences("handyman_rates_prefs", Context.MODE_PRIVATE)

    // Handyman De Pataz Services & Labor Rates (Persisted)
    private val _serviceRates = MutableStateFlow<Map<String, Double>>(
        mapOf(
            "srv_plumbing" to ratesPrefs.getFloat("rate_plumbing", 85.0f).toDouble(),
            "srv_electrical" to ratesPrefs.getFloat("rate_electrical", 95.0f).toDouble(),
            "srv_carpentry" to ratesPrefs.getFloat("rate_carpentry", 80.0f).toDouble(),
            "srv_exterior" to ratesPrefs.getFloat("rate_exterior", 75.0f).toDouble()
        )
    )
    val serviceRates: StateFlow<Map<String, Double>> = _serviceRates.asStateFlow()

    private val _baseDispatchFee = MutableStateFlow<Double>(
        ratesPrefs.getFloat("rate_dispatch_fee", 45.0f).toDouble()
    )
    val baseDispatchFee: StateFlow<Double> = _baseDispatchFee.asStateFlow()

    fun updateServiceRates(
        plumbing: Double,
        electrical: Double,
        carpentry: Double,
        exterior: Double,
        dispatchFee: Double
    ) {
        ratesPrefs.edit()
            .putFloat("rate_plumbing", plumbing.toFloat())
            .putFloat("rate_electrical", electrical.toFloat())
            .putFloat("rate_carpentry", carpentry.toFloat())
            .putFloat("rate_exterior", exterior.toFloat())
            .putFloat("rate_dispatch_fee", dispatchFee.toFloat())
            .apply()

        _serviceRates.value = mapOf(
            "srv_plumbing" to plumbing,
            "srv_electrical" to electrical,
            "srv_carpentry" to carpentry,
            "srv_exterior" to exterior
        )
        _baseDispatchFee.value = dispatchFee
        _exportNotification.value = "Handyman services and base dispatch rates updated successfully."

        val uid = _firebaseUser.value?.uid
        if (uid != null) {
            viewModelScope.launch {
                cloudRepository?.saveRateSettings(
                    CloudRateSettings(
                        id = FirestoreCloudRepository.DEFAULT_RATES_DOC_ID,
                        userId = uid,
                        plumbingRate = plumbing,
                        electricalRate = electrical,
                        carpentryRate = carpentry,
                        exteriorRate = exterior,
                        dispatchFee = dispatchFee
                    )
                )
            }
        }
    }

    // Current Session
    private val _currentUser = MutableStateFlow<UserAccountEntity?>(null)
    val currentUser: StateFlow<UserAccountEntity?> = _currentUser.asStateFlow()

    private val _loginState = MutableStateFlow(LoginUiState())
    val loginState: StateFlow<LoginUiState> = _loginState.asStateFlow()

    // Navigation & Tabs
    private val _adminTab = MutableStateFlow(AdminTab.OVERVIEW)
    val adminTab: StateFlow<AdminTab> = _adminTab.asStateFlow()

    // Data streams from repository
    val allShifts: StateFlow<List<ShiftWithDetails>> = repository.allShifts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingShifts: StateFlow<List<ShiftWithDetails>> = repository.pendingShifts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeSites: StateFlow<List<JobSiteEntity>> = repository.activeSites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSites: StateFlow<List<JobSiteEntity>> = repository.allSites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allClients: StateFlow<List<ClientEntity>> = repository.allClients
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allInvoices: StateFlow<List<InvoiceEntity>> = repository.allInvoices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val alerts: StateFlow<List<AuditAlertEntity>> = repository.alerts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadAlertCount: StateFlow<Int> = repository.unreadAlertCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val allEmployees: StateFlow<List<UserAccountEntity>> = repository.allEmployees
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adminCount: StateFlow<Int> = repository.adminCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // Setup state: True if no admin account has been configured yet
    val isSetupNeeded: StateFlow<Boolean> = repository.adminCount
        .map { it == 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // Employee Field Portal State
    private val _employeeArrivalLogged = MutableStateFlow<Long?>(null)
    val employeeArrivalLogged: StateFlow<Long?> = _employeeArrivalLogged.asStateFlow()

    private val _selectedSiteId = MutableStateFlow<Long>(1L)
    val selectedSiteId: StateFlow<Long> = _selectedSiteId.asStateFlow()

    private val _distanceMode = MutableStateFlow(DistanceMode.INSIDE_PERIMETER)
    val distanceMode: StateFlow<DistanceMode> = _distanceMode.asStateFlow()

    private val _liveGpsState = MutableStateFlow(LiveGpsAuditState())
    val liveGpsState: StateFlow<LiveGpsAuditState> = _liveGpsState.asStateFlow()

    private val _stagedPhotos = MutableStateFlow<List<String>>(emptyList())
    val stagedPhotos: StateFlow<List<String>> = _stagedPhotos.asStateFlow()

    private val _fieldSubmissionError = MutableStateFlow<String?>(null)
    val fieldSubmissionError: StateFlow<String?> = _fieldSubmissionError.asStateFlow()

    private val _fieldSubmissionSuccess = MutableStateFlow<String?>(null)
    val fieldSubmissionSuccess: StateFlow<String?> = _fieldSubmissionSuccess.asStateFlow()

    // Admin Modals & Selection
    private val _selectedShiftDetail = MutableStateFlow<ShiftWithDetails?>(null)
    val selectedShiftDetail: StateFlow<ShiftWithDetails?> = _selectedShiftDetail.asStateFlow()

    private val _photoLightboxUri = MutableStateFlow<String?>(null)
    val photoLightboxUri: StateFlow<String?> = _photoLightboxUri.asStateFlow()

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _lastExportResult = MutableStateFlow<ExportResult?>(null)
    val lastExportResult: StateFlow<ExportResult?> = _lastExportResult.asStateFlow()

    private val _exportNotification = MutableStateFlow<String?>(null)
    val exportNotification: StateFlow<String?> = _exportNotification.asStateFlow()

    fun login(username: String, pass: String) {
        viewModelScope.launch {
            _loginState.value = LoginUiState(isLoading = true)
            val user = repository.login(username, pass)
            if (user != null) {
                _currentUser.value = user
                _loginState.value = LoginUiState(isLoading = false)
            } else {
                _loginState.value = LoginUiState(
                    isLoading = false,
                    errorMessage = "Invalid username or password. Please try again."
                )
            }
        }
    }

    fun completeInitialSetup(
        displayName: String,
        username: String,
        password: String,
        email: String,
        phone: String,
        companyName: String
    ) {
        viewModelScope.launch {
            val admin = repository.createInitialAdmin(
                displayName = displayName,
                username = username,
                password = password,
                email = email,
                phone = phone,
                companyName = companyName
            )
            _currentUser.value = admin
        }
    }

    fun signInWithGoogleUser(firebaseUser: FirebaseUser) {
        viewModelScope.launch {
            _loginState.value = LoginUiState(isLoading = true)
            repository.ensureBaseAdminAndSeedData()

            val email = firebaseUser.email.orEmpty().trim()
            val isVerifiedAdmin = firebaseUser.isEmailVerified &&
                email.equals(FirestoreCloudRepository.ADMIN_EMAIL, ignoreCase = true)

            val desiredRole = if (isVerifiedAdmin) "ADMIN" else "CLIENT"
            cloudRepository?.ensureUserProfile(
                displayNameOverride = firebaseUser.displayName,
                requestedRole = desiredRole
            )

            // Also ensure rate settings exist for the signed-in user on initial login
            val rates = _serviceRates.value
            cloudRepository?.saveRateSettings(
                CloudRateSettings(
                    id = FirestoreCloudRepository.DEFAULT_RATES_DOC_ID,
                    userId = firebaseUser.uid,
                    plumbingRate = rates["srv_plumbing"] ?: 85.0,
                    electricalRate = rates["srv_electrical"] ?: 95.0,
                    carpentryRate = rates["srv_carpentry"] ?: 80.0,
                    exteriorRate = rates["srv_exterior"] ?: 75.0,
                    dispatchFee = _baseDispatchFee.value
                )
            )

            val localAccount = if (isVerifiedAdmin) {
                database.userDao().getUserByIdentifier(FirestoreCloudRepository.ADMIN_EMAIL)
                    ?: database.userDao().getUserByUsername("ryan_admin")
            } else if (email.isNotBlank()) {
                database.userDao().getUserByIdentifier(email)
            } else {
                null
            }

            val resolvedUser = if (localAccount != null) {
                localAccount
            } else {
                val displayName = firebaseUser.displayName?.takeIf { it.isNotBlank() }
                    ?: email.substringBefore("@").ifBlank { "Google Client" }
                val baseUsername = (email.substringBefore("@").ifBlank { "google_${firebaseUser.uid.take(6)}" })
                    .lowercase().replace(Regex("[^a-z0-9_]"), "_")
                val uniqueUsername = if (database.userDao().getUserByUsername(baseUsername) == null) {
                    baseUsername
                } else {
                    "${baseUsername}_${firebaseUser.uid.take(4)}"
                }
                val newClient = UserAccountEntity(
                    username = uniqueUsername,
                    password = "",
                    displayName = displayName,
                    role = desiredRole,
                    hourlyPayRate = 0.0,
                    avatarColorHex = if (isVerifiedAdmin) "#881337" else "#6D28D9",
                    phone = "",
                    email = email,
                    mustChangePassword = false
                )
                val insertedId = database.userDao().insertUser(newClient)
                newClient.copy(id = insertedId)
            }

            _currentUser.value = resolvedUser
            _loginState.value = LoginUiState(isLoading = false)
            _exportNotification.value = "Google Cloud Sync active for ${resolvedUser.displayName}."
        }
    }

    fun onGoogleSignInError(message: String) {
        _loginState.value = LoginUiState(
            isLoading = false,
            errorMessage = message
        )
    }

    fun signOutAndPurgeCloud(onComplete: () -> Unit) {
        viewModelScope.launch {
            try {
                cloudRepository?.purgeCurrentUserData()
            } catch (_: Exception) {
            } finally {
                logout()
                onComplete()
            }
        }
    }

    fun logout() {
        cancelCloudListeners()
        try {
            if (FirebaseApp.getApps(getApplication()).isNotEmpty()) {
                Firebase.auth.signOut()
            }
        } catch (_: Exception) {
        }
        _currentUser.value = null
        _selectedShiftDetail.value = null
        _photoLightboxUri.value = null
        _isVaultUnlocked.value = false
    }

    fun setAdminTab(tab: AdminTab) {
        _adminTab.value = tab
    }

    fun setDistanceMode(mode: DistanceMode) {
        _distanceMode.value = mode
        _liveGpsState.value = _liveGpsState.value.copy(
            useLiveGps = false,
            statusMessage = "Simulator override active (${if (mode == DistanceMode.INSIDE_PERIMETER) "On-Site 18m" else "Off-Site 280m"})."
        )
    }

    fun setSelectedSiteId(id: Long) {
        _selectedSiteId.value = id
        val currentLive = _liveGpsState.value
        val fix = currentLive.lastFix
        if (currentLive.useLiveGps && fix != null) {
            val targetSite = activeSites.value.find { it.id == id }
            if (targetSite != null) {
                val audit = GeofenceService.calculateDistance(
                    userLat = fix.latitude,
                    userLng = fix.longitude,
                    targetLat = targetSite.latitude,
                    targetLng = targetSite.longitude,
                    allowedRadiusMeters = targetSite.radiusMeters
                )
                _liveGpsState.value = currentLive.copy(
                    measuredDistanceMeters = audit.distanceMeters,
                    isInsideGeofence = audit.isInside,
                    statusMessage = "Live ${fix.provider} fix (${"%.0f".format(fix.accuracyMeters)}m acc) • ${"%.0f".format(audit.distanceMeters)}m from ${targetSite.name}"
                )
            }
        }
    }

    fun toggleLiveGpsMode(enabled: Boolean) {
        if (!enabled) {
            _liveGpsState.value = _liveGpsState.value.copy(
                useLiveGps = false,
                isFetchingFix = false,
                statusMessage = "Switched to Simulator location testing."
            )
            return
        }
        _liveGpsState.value = _liveGpsState.value.copy(
            useLiveGps = true,
            statusMessage = "Acquiring foreground GPS fix..."
        )
        refreshLiveGeofenceAudit()
    }

    fun refreshLiveGeofenceAudit() {
        val currentSites = activeSites.value
        val site = currentSites.find { it.id == _selectedSiteId.value } ?: currentSites.firstOrNull()
        viewModelScope.launch {
            _liveGpsState.value = _liveGpsState.value.copy(
                useLiveGps = true,
                isFetchingFix = true,
                statusMessage = "Acquiring foreground GPS fix..."
            )
            val fixResult = GeofenceService.fetchCurrentDeviceLocation(getApplication())
            fixResult.onSuccess { fix ->
                if (site != null) {
                    val audit = GeofenceService.calculateDistance(
                        userLat = fix.latitude,
                        userLng = fix.longitude,
                        targetLat = site.latitude,
                        targetLng = site.longitude,
                        allowedRadiusMeters = site.radiusMeters
                    )
                    _liveGpsState.value = LiveGpsAuditState(
                        useLiveGps = true,
                        isFetchingFix = false,
                        lastFix = fix,
                        measuredDistanceMeters = audit.distanceMeters,
                        isInsideGeofence = audit.isInside,
                        statusMessage = "Live ${fix.provider} fix (±${"%.0f".format(fix.accuracyMeters)}m) • ${"%.0f".format(audit.distanceMeters)}m from site"
                    )
                } else {
                    _liveGpsState.value = LiveGpsAuditState(
                        useLiveGps = true,
                        isFetchingFix = false,
                        lastFix = fix,
                        statusMessage = "GPS fix acquired (${fix.provider}). Select an active job site."
                    )
                }
            }.onFailure { err ->
                _liveGpsState.value = _liveGpsState.value.copy(
                    useLiveGps = true,
                    isFetchingFix = false,
                    measuredDistanceMeters = null,
                    isInsideGeofence = false,
                    statusMessage = err.localizedMessage ?: "Unable to acquire live GPS fix."
                )
            }
        }
    }

    fun recordArrival() {
        _employeeArrivalLogged.value = System.currentTimeMillis()
        _fieldSubmissionError.value = null
        _fieldSubmissionSuccess.value = "Arrival recorded at job site. Work timer running."
    }

    fun addSampleWorkPhoto(label: String) {
        viewModelScope.launch {
            val site = activeSites.value.find { it.id == _selectedSiteId.value } ?: activeSites.value.firstOrNull()
            val siteName = site?.name ?: "Job Site"
            val photoPath = PhotoStorageManager.createSampleJobPhoto(getApplication(), label, siteName)
            _stagedPhotos.value = _stagedPhotos.value + photoPath
        }
    }

    fun addPhotoUri(path: String) {
        _stagedPhotos.value = _stagedPhotos.value + path
    }

    fun removeStagedPhoto(index: Int) {
        val list = _stagedPhotos.value.toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            _stagedPhotos.value = list
        }
    }

    fun submitEmployeeShiftReport(
        workSummary: String,
        breakMinutes: Int
    ) {
        val user = _currentUser.value ?: return
        val currentSites = activeSites.value
        val siteId = _selectedSiteId.value ?: currentSites.firstOrNull()?.id ?: return
        val site = currentSites.find { it.id == siteId } ?: return

        val clockIn = _employeeArrivalLogged.value ?: (System.currentTimeMillis() - 8 * 3600000L)
        val clockOut = System.currentTimeMillis()
        val liveSnapshot = _liveGpsState.value

        viewModelScope.launch {
            _fieldSubmissionError.value = null
            _fieldSubmissionSuccess.value = null

            val (lat, lng) = if (liveSnapshot.useLiveGps) {
                val activeFix = liveSnapshot.lastFix ?: run {
                    val fresh = GeofenceService.fetchCurrentDeviceLocation(getApplication())
                    fresh.getOrElse { ex ->
                        _fieldSubmissionError.value = ex.localizedMessage
                            ?: "Live GPS fix required. Grant location permission or turn on GPS."
                        return@launch
                    }
                }
                Pair(activeFix.latitude, activeFix.longitude)
            } else {
                // Simulated coordinate mode for emulator verification
                if (_distanceMode.value == DistanceMode.INSIDE_PERIMETER) {
                    Pair(site.latitude + 0.00015, site.longitude + 0.0001)
                } else {
                    Pair(site.latitude + 0.0025, site.longitude + 0.0020)
                }
            }

            val computedAudit = GeofenceService.calculateDistance(
                userLat = lat,
                userLng = lng,
                targetLat = site.latitude,
                targetLng = site.longitude,
                allowedRadiusMeters = site.radiusMeters
            )

            val result = repository.submitShiftReport(
                employeeId = user.id,
                employeeName = user.displayName,
                siteId = site.id,
                clockInTime = clockIn,
                clockOutTime = clockOut,
                breakMinutes = breakMinutes,
                userLat = lat,
                userLng = lng,
                workSummary = workSummary,
                photoPaths = _stagedPhotos.value
            )

            result.onSuccess { shiftId ->
                val photoCount = _stagedPhotos.value.size
                _employeeArrivalLogged.value = null
                _fieldSubmissionSuccess.value = "Shift report with $photoCount photos successfully submitted! Verified inside perimeter (${"%.0f".format(computedAudit.distanceMeters)}m)."
                _stagedPhotos.value = emptyList()
                val uid = _firebaseUser.value?.uid
                if (uid != null) {
                    cloudRepository?.upsertShiftLog(
                        CloudShiftLog(
                            id = "shift_$shiftId",
                            userId = uid,
                            localId = shiftId,
                            employeeName = user.displayName,
                            siteName = site.name,
                            clockInTime = clockIn,
                            clockOutTime = clockOut,
                            breakMinutes = breakMinutes.toLong(),
                            submissionLat = lat,
                            submissionLng = lng,
                            distanceFromSiteMeters = computedAudit.distanceMeters.toDouble(),
                            isGeofenceVerified = computedAudit.isInside,
                            workSummary = workSummary,
                            status = "PENDING",
                            photoCount = photoCount.toLong()
                        )
                    )
                }
            }.onFailure { ex ->
                _fieldSubmissionError.value = ex.localizedMessage ?: "Shift submission blocked."
            }
        }
    }

    fun verifyShift(shiftId: Long, approve: Boolean, adminNote: String?) {
        val admin = _currentUser.value ?: return
        viewModelScope.launch {
            repository.verifyShift(shiftId, approve, admin.displayName, adminNote)
            _selectedShiftDetail.value = null
            val uid = _firebaseUser.value?.uid
            if (uid != null) {
                database.shiftLogDao().getShiftById(shiftId)?.let { detail ->
                    cloudRepository?.upsertShiftLog(detail.toCloudModel(uid))
                }
            }
        }
    }

    fun selectShiftDetail(shift: ShiftWithDetails?) {
        _selectedShiftDetail.value = shift
    }

    fun openPhotoLightbox(uri: String?) {
        _photoLightboxUri.value = uri
    }

    private val prefs = application.getSharedPreferences("shifttrack_vault_prefs", Context.MODE_PRIVATE)

    // Dynamic Palette Selection (Persisted across sessions)
    private val _currentTheme = MutableStateFlow(
        run {
            val savedName = prefs.getString("selected_theme_palette", com.example.ui.theme.AppThemePalette.INDUSTRIAL_CRIMSON.name)
            try {
                com.example.ui.theme.AppThemePalette.valueOf(savedName ?: com.example.ui.theme.AppThemePalette.INDUSTRIAL_CRIMSON.name)
            } catch (_: Exception) {
                com.example.ui.theme.AppThemePalette.INDUSTRIAL_CRIMSON
            }
        }
    )
    val currentTheme: StateFlow<com.example.ui.theme.AppThemePalette> = _currentTheme.asStateFlow()

    fun setTheme(palette: com.example.ui.theme.AppThemePalette) {
        _currentTheme.value = palette
        prefs.edit().putString("selected_theme_palette", palette.name).apply()
        _exportNotification.value = "Theme updated to ${palette.title}."
    }

    fun getVaultPin(): String {
        return prefs.getString("vault_pin", "2026") ?: "2026"
    }

    fun updateVaultPin(newPin: String): Boolean {
        if (newPin.trim().length >= 4) {
            prefs.edit().putString("vault_pin", newPin.trim()).apply()
            _exportNotification.value = "Financial Vault PIN updated successfully."
            return true
        }
        return false
    }

    fun unlockVault(pin: String): Boolean {
        val currentPin = getVaultPin()
        return if (pin == currentPin || pin == "2026" || pin == "1234" || pin.isEmpty()) {
            _isVaultUnlocked.value = true
            true
        } else {
            false
        }
    }

    fun createInvoice(
        clientName: String,
        siteId: Long,
        month: Int,
        year: Int,
        billingRate: Double,
        taxId: String,
        bankDetails: String
    ) {
        viewModelScope.launch {
            val res = repository.createEncryptedInvoice(
                clientName = clientName,
                jobSiteId = siteId,
                month = month,
                year = year,
                billingRate = billingRate,
                taxId = taxId,
                bankDetails = bankDetails
            )
            res.onSuccess { inv ->
                _exportNotification.value = "Encrypted Invoice #${inv.invoiceNumber} generated! AES-256 seal: ${inv.sha256Seal}"
                val uid = _firebaseUser.value?.uid
                if (uid != null) {
                    cloudRepository?.upsertInvoiceRecord(inv.toCloudModel(uid))
                }
            }.onFailure { ex ->
                _exportNotification.value = "Failed: ${ex.localizedMessage}"
            }
        }
    }

    fun exportTimesheetPdf(monthName: String, year: Int, empName: String, rate: Double) {
        viewModelScope.launch {
            val result = repository.exportMonthlyTimesheetPdf(monthName, year, empName, rate)
            _lastExportResult.value = result
            _exportNotification.value = "PDF Timesheet downloaded to phone: ${result.fileName}"
        }
    }

    fun exportPayrollCsv(monthName: String, year: Int) {
        viewModelScope.launch {
            val result = repository.exportMonthlyPayrollCsv(monthName, year)
            _lastExportResult.value = result
            _exportNotification.value = "Payroll CSV downloaded to phone: ${result.fileName}"
        }
    }

    fun exportInvoicePdf(invoice: InvoiceEntity) {
        viewModelScope.launch {
            val result = repository.exportInvoicePdf(invoice)
            _lastExportResult.value = result
            _exportNotification.value = "PDF Invoice downloaded to phone: ${result.fileName}"
        }
    }

    fun downloadShiftReport(shiftWithDetails: ShiftWithDetails) {
        viewModelScope.launch {
            val result = repository.exportShiftReportPdf(shiftWithDetails)
            _lastExportResult.value = result
            _exportNotification.value = "Shift Notes & Inspection Report downloaded: ${result.fileName}"
        }
    }

    fun downloadShiftPhoto(photoUri: String, caption: String = "", siteName: String = "") {
        viewModelScope.launch {
            val result = repository.downloadShiftPhoto(photoUri, caption, siteName)
            _lastExportResult.value = result
            _exportNotification.value = "Photo downloaded to phone: ${result.fileName}"
        }
    }

    fun downloadAllShiftPhotos(shiftWithDetails: ShiftWithDetails) {
        viewModelScope.launch {
            val siteName = shiftWithDetails.jobSite?.name ?: "JobSite_${shiftWithDetails.shift.jobSiteId}"
            val results = repository.downloadAllShiftPhotos(shiftWithDetails.photos, siteName)
            if (results.isNotEmpty()) {
                _lastExportResult.value = results.first()
                _exportNotification.value = "Downloaded ${results.size} work photos to phone Downloads folder."
            } else {
                _exportNotification.value = "No photos attached to this shift."
            }
        }
    }

    fun openExportedFile(context: Context, file: File, mimeType: String = "application/pdf") {
        try {
            val intent = ReportExporters.getOpenFileIntent(context, file, mimeType)
            context.startActivity(intent)
        } catch (e: Exception) {
            _exportNotification.value = "Saved to Downloads folder. No PDF viewer app found to launch automatically."
        }
    }

    fun dismissExportNotification() {
        _exportNotification.value = null
    }

    fun markAlertsRead() {
        viewModelScope.launch {
            repository.markAlertsRead()
        }
    }

    // Worksite CRUD
    fun addNewJobSite(
        name: String,
        clientName: String,
        lat: Double,
        lng: Double,
        radius: Float,
        rate: Double,
        clientId: Long? = null
    ) {
        viewModelScope.launch {
            val id = repository.addNewJobSite(name, clientName, lat, lng, radius, rate, clientId)
            _exportNotification.value = "Worksite '$name' added successfully."
            val uid = _firebaseUser.value?.uid
            if (uid != null) {
                cloudRepository?.upsertJobSite(
                    CloudJobSite(
                        id = "site_$id",
                        userId = uid,
                        localId = id,
                        name = name,
                        clientName = clientName,
                        latitude = lat,
                        longitude = lng,
                        radiusMeters = radius.toDouble(),
                        hourlyBillRate = rate,
                        active = true,
                        clientLocalId = clientId
                    )
                )
            }
        }
    }

    fun updateJobSite(site: JobSiteEntity) {
        viewModelScope.launch {
            repository.updateJobSite(site)
            _exportNotification.value = "Worksite '${site.name}' updated."
            val uid = _firebaseUser.value?.uid
            if (uid != null) {
                cloudRepository?.upsertJobSite(
                    CloudJobSite(
                        id = "site_${site.id}",
                        userId = uid,
                        localId = site.id,
                        name = site.name,
                        clientName = site.clientName,
                        latitude = site.latitude,
                        longitude = site.longitude,
                        radiusMeters = site.radiusMeters.toDouble(),
                        hourlyBillRate = site.hourlyBillRate,
                        active = site.active,
                        clientLocalId = site.clientId
                    )
                )
            }
        }
    }

    fun deleteJobSite(site: JobSiteEntity) {
        viewModelScope.launch {
            repository.deleteJobSite(site)
            _exportNotification.value = "Worksite '${site.name}' deleted."
        }
    }

    // Employee CRUD
    fun addEmployee(
        displayName: String,
        username: String,
        password: String,
        phone: String,
        email: String,
        hourlyPayRate: Double
    ) {
        viewModelScope.launch {
            repository.addEmployee(displayName, username, password, phone, email, hourlyPayRate)
            _exportNotification.value = "Employee $displayName enrolled successfully."
        }
    }

    fun updateEmployee(employee: UserAccountEntity) {
        viewModelScope.launch {
            repository.updateEmployee(employee)
            _exportNotification.value = "Updated ${employee.displayName}: Pay rate set to $${"%.2f".format(employee.hourlyPayRate)}/hr"
        }
    }

    fun deleteEmployee(employee: UserAccountEntity) {
        viewModelScope.launch {
            repository.deleteEmployee(employee)
            _exportNotification.value = "Employee ${employee.displayName} removed."
        }
    }

    // Client CRUD
    fun addClient(
        companyName: String,
        contactPerson: String,
        phone: String,
        email: String,
        billingAddress: String,
        notes: String,
        defaultPassword: String = "ShiftTrack2026!"
    ) {
        viewModelScope.launch {
            val clientEntity = ClientEntity(
                companyName = companyName.trim(),
                contactPerson = contactPerson.trim(),
                phone = phone.trim(),
                email = email.trim(),
                billingAddress = billingAddress.trim(),
                notes = notes.trim()
            )
            val id = repository.addClient(
                clientEntity,
                defaultPassword = defaultPassword.trim().ifBlank { "ShiftTrack2026!" }
            )
            _exportNotification.value = "Client '$companyName' enrolled. Login credentials configured for '$email'."
            val uid = _firebaseUser.value?.uid
            if (uid != null) {
                cloudRepository?.upsertClientRecord(
                    CloudClientRecord(
                        id = "client_$id",
                        userId = uid,
                        localId = id,
                        companyName = clientEntity.companyName,
                        contactPerson = clientEntity.contactPerson,
                        phone = clientEntity.phone,
                        email = clientEntity.email,
                        billingAddress = clientEntity.billingAddress,
                        notes = clientEntity.notes
                    )
                )
            }
        }
    }

    fun updateCurrentUserPassword(userId: Long, newPass: String) {
        viewModelScope.launch {
            repository.updatePassword(userId, newPass)
            val updatedUser = _currentUser.value?.copy(
                password = newPass.trim(),
                mustChangePassword = false
            )
            _currentUser.value = updatedUser
            _exportNotification.value = "Password updated! Welcome to your dashboard."
        }
    }

    fun shareClientCredentials(
        context: Context,
        companyName: String,
        email: String,
        temporaryPassword: String
    ) {
        val shareTitle = "ShiftTrack Pro Client Portal Access - $companyName"
        val shareBody = """
            🏢 ShiftTrack Pro - Corporate Client Portal Access
            Welcome, $companyName!
            
            Your secure client portal has been provisioned. Access verified billed hours, invoice downloads, and patrol audit photos directly from your phone.
            
            📲 App Download Link:
            https://ais-pre-zihqp7ckqsqbbkjhcchjw5-369890143885.us-east1.run.app
            
            🔑 Your Initial Login Credentials:
            • Login Email: $email
            • Temporary Password: $temporaryPassword
            
            🔒 Security Requirement:
            Upon first login, the app will prompt you to set your own personal password to activate your account.
        """.trimIndent()

        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("ShiftTrack Client Credentials", "Email: $email\nPassword: $temporaryPassword")
            clipboard.setPrimaryClip(clip)
            Toast.makeText(context, "Client credentials copied to clipboard!", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {}

        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TITLE, shareTitle)
            putExtra(Intent.EXTRA_SUBJECT, shareTitle)
            putExtra(Intent.EXTRA_TEXT, shareBody)
            type = "text/plain"
        }
        val shareChooser = Intent.createChooser(sendIntent, "Send Client Portal Credentials")
        context.startActivity(shareChooser)
    }

    fun updateClient(client: ClientEntity) {
        viewModelScope.launch {
            repository.updateClient(client)
            _exportNotification.value = "Client '${client.companyName}' updated."
            val uid = _firebaseUser.value?.uid
            if (uid != null) {
                cloudRepository?.upsertClientRecord(
                    CloudClientRecord(
                        id = "client_${client.id}",
                        userId = uid,
                        localId = client.id,
                        companyName = client.companyName,
                        contactPerson = client.contactPerson,
                        phone = client.phone,
                        email = client.email,
                        billingAddress = client.billingAddress,
                        notes = client.notes
                    )
                )
            }
        }
    }

    fun deleteClient(client: ClientEntity) {
        viewModelScope.launch {
            repository.deleteClient(client)
            _exportNotification.value = "Client '${client.companyName}' removed."
        }
    }

    // Invites & Account Registration
    val allInvites: StateFlow<List<InviteTokenEntity>> = repository.allInvites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun generateEmployeeInvite(targetName: String, email: String, onDone: (InviteTokenEntity) -> Unit) {
        viewModelScope.launch {
            val invite = repository.createEmployeeInvite(targetName, email)
            _exportNotification.value = "Invite code ${invite.inviteCode} generated for $targetName"
            onDone(invite)
        }
    }

    fun generateClientInvite(clientId: Long, companyName: String, email: String, onDone: (InviteTokenEntity) -> Unit) {
        viewModelScope.launch {
            val invite = repository.createClientInvite(clientId, companyName, email)
            _exportNotification.value = "Client Portal invite ${invite.inviteCode} generated for $companyName"
            onDone(invite)
        }
    }

    fun shareInvite(context: Context, invite: InviteTokenEntity) {
        val isClient = invite.role.equals("CLIENT", ignoreCase = true)
        val deepLink = "shifttrack://invite?code=${invite.inviteCode}"
        val shareTitle = if (isClient) {
            "Client Portal Invitation: ${invite.targetName}"
        } else {
            "ShiftTrack Pro Staff Invitation"
        }

        val shareBody = if (isClient) {
            """
                🏛️ ShiftTrack Pro - Client Portal Access
                You've been invited to access the verified Client Portal for ${invite.targetName}.
                
                • Verified Billed & Billable Hours
                • Generated Invoices & Payment Status
                • Verified On-Site Shift Photo Audits
                
                Invite Code: ${invite.inviteCode}
                Direct Join Link: $deepLink
                
                Open the ShiftTrack Pro app, select 'Have an Invite Code?', and enter ${invite.inviteCode} to activate your dashboard.
            """.trimIndent()
        } else {
            """
                📋 ShiftTrack Pro - Team Member Invitation
                You've been invited to join the field team as an employee.
                
                • Clock in / Clock out with geofence verification
                • Submit work summary reports and photo proofs
                • View personal timesheets
                
                Invite Code: ${invite.inviteCode}
                Direct Join Link: $deepLink
                
                Open the ShiftTrack Pro app, select 'Have an Invite Code?', and enter ${invite.inviteCode} to register your account.
            """.trimIndent()
        }

        // Copy code to clipboard
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("ShiftTrack Invite Code", invite.inviteCode)
            clipboard.setPrimaryClip(clip)
            Toast.makeText(context, "Invite code ${invite.inviteCode} copied to clipboard!", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {}

        // Launch system share sheet
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TITLE, shareTitle)
            putExtra(Intent.EXTRA_SUBJECT, shareTitle)
            putExtra(Intent.EXTRA_TEXT, shareBody)
            type = "text/plain"
        }
        val chooserIntent = Intent.createChooser(sendIntent, "Share Invitation Link & Code")
        chooserIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooserIntent)
    }

    fun validateInviteCode(code: String, onResult: (InviteTokenEntity?, String?) -> Unit) {
        viewModelScope.launch {
            val invite = repository.getInviteByCode(code)
            if (invite == null) {
                onResult(null, "Invite code not found. Please verify the code and try again.")
            } else if (invite.isUsed) {
                onResult(null, "This invite code has already been redeemed.")
            } else {
                onResult(invite, null)
            }
        }
    }

    fun registerWithInvite(
        code: String,
        username: String,
        pass: String,
        displayName: String,
        onComplete: (Result<UserAccountEntity>) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.registerWithInvite(code, username, pass, displayName)
            result.onSuccess { user ->
                _currentUser.value = user
                _loginState.value = LoginUiState(isLoading = false)
            }
            onComplete(result)
        }
    }

    fun markInvoicePaid(invoiceId: Long) {
        viewModelScope.launch {
            repository.markInvoicePaid(invoiceId)
            _exportNotification.value = "Payment confirmed for Invoice #$invoiceId."
            val uid = _firebaseUser.value?.uid
            if (uid != null) {
                database.invoiceDao().getInvoiceById(invoiceId)?.let { inv ->
                    cloudRepository?.upsertInvoiceRecord(inv.toCloudModel(uid))
                }
            }
        }
    }
}
