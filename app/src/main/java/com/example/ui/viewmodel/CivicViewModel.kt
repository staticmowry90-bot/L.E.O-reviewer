package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.catalog.UsStatesCatalog
import com.example.data.local.CivicDatabase
import com.example.data.location.DirectoryResultsState
import com.example.data.location.LocationHelper
import com.example.data.location.NearbyOfficerMatch
import com.example.data.location.ZipProximity
import com.example.data.model.CaseStatus
import com.example.data.model.DateRangeFilter
import com.example.data.model.EvidentiaryStatus
import com.example.data.model.IceActivityReport
import com.example.data.model.IceActivityType
import com.example.data.model.IceDivision
import com.example.data.model.IceMisconductCategory
import com.example.data.model.IceMisconductRecord
import com.example.data.model.IncidentCategory
import com.example.data.model.LinkedDeviceInfo
import com.example.data.model.OfficerProfile
import com.example.data.model.SourceOrigin
import com.example.data.model.UserLocation
import com.example.data.repository.BulkRecordImporter
import com.example.data.repository.CivicRepository
import com.example.data.sync.FirebaseAuthHelper
import com.example.data.sync.FirebaseSyncRepository
import com.example.data.sync.GoogleSignInOutcome
import com.example.data.sync.SyncDatabaseTarget
import com.example.data.sync.SyncMergeSummary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

data class DirectoryFilterState(
    val searchQuery: String = "",
    val localScopeOnly: Boolean = true,
    val selectedCategory: IncidentCategory? = null,
    val verifiedOfficialOnly: Boolean = false,
)

data class StateDatabaseFilterState(
    val selectedStateCode: String? = null,
    val includeNeighboringStates: Boolean = false,
    val departmentQuery: String = "",
    val selectedCategory: IncidentCategory? = null,
    val selectedStatus: CaseStatus? = null,
    val selectedVerification: EvidentiaryStatus? = null,
    val dateRange: DateRangeFilter = DateRangeFilter.ALL,
)

data class IceFilterState(
    val selectedType: IceActivityType? = null,
    val localOnly: Boolean = false,
    val selectedReportId: String? = null,
)

data class IceMisconductFilterState(
    val searchQuery: String = "",
    val selectedDivision: IceDivision? = null,
    val selectedCategory: IceMisconductCategory? = null,
    val selectedVerification: EvidentiaryStatus? = null,
    val selectedStateCode: String? = null, // null = All, "NATIONAL", or 2-letter state code
)

data class CloudSyncUiState(
    val userUid: String? = null,
    val userEmail: String? = null,
    val userDisplayName: String? = null,
    val isAuthBusy: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncedMillis: Long = 0L,
    val lastMergeSummary: SyncMergeSummary? = null,
    val syncError: String? = null,
    val localDeviceId: String = "",
    val localDeviceName: String = "",
    val selectedDatabaseTarget: SyncDatabaseTarget = SyncDatabaseTarget.COMPANION_WEB_SHARED,
    val activeDatabaseId: String = "",
    val companionWebDatabaseId: String = "",
    val androidProvisionedDatabaseId: String = "",
    val pairingUrl: String = "",
) {
    val isSignedIn: Boolean get() = !userUid.isNullOrBlank()
}

data class CaptchaChallenge(
    val left: Int,
    val right: Int,
) {
    val prompt: String get() = "Anti-spam verification: What is $left + $right?"
    fun verify(answer: String): Boolean = answer.trim().toIntOrNull() == (left + right)
}

@OptIn(ExperimentalCoroutinesApi::class)
class CivicViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = CivicDatabase.getInstance(application.applicationContext).civicDao()

    private val repository = CivicRepository(
        context = application.applicationContext,
        dao = dao,
    )

    private val syncRepository = FirebaseSyncRepository(
        context = application.applicationContext,
        dao = dao,
        civicRepository = repository,
    )

    private val firebaseAuth: FirebaseAuth? = runCatching { Firebase.auth }.getOrNull()

    val allOfficers: StateFlow<List<OfficerProfile>> = repository.officersFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val allIceReports: StateFlow<List<IceActivityReport>> = repository.iceReportsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val allIceMisconduct: StateFlow<List<IceMisconductRecord>> = repository.iceMisconductFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    private val _userLocation = MutableStateFlow(UserLocation())
    val userLocation: StateFlow<UserLocation> = _userLocation.asStateFlow()

    private val _locationStatusMessage = MutableStateFlow<String?>(null)
    val locationStatusMessage: StateFlow<String?> = _locationStatusMessage.asStateFlow()

    private val _isDetectingLocation = MutableStateFlow(false)
    val isDetectingLocation: StateFlow<Boolean> = _isDetectingLocation.asStateFlow()

    private val _locationPermissionDenied = MutableStateFlow(false)
    val locationPermissionDenied: StateFlow<Boolean> = _locationPermissionDenied.asStateFlow()

    private val _directoryFilters = MutableStateFlow(DirectoryFilterState())
    val directoryFilters: StateFlow<DirectoryFilterState> = _directoryFilters.asStateFlow()

    private val _stateDbFilters = MutableStateFlow(StateDatabaseFilterState())
    val stateDbFilters: StateFlow<StateDatabaseFilterState> = _stateDbFilters.asStateFlow()

    private val _iceFilters = MutableStateFlow(IceFilterState())
    val iceFilters: StateFlow<IceFilterState> = _iceFilters.asStateFlow()

    private val _iceMisconductFilters = MutableStateFlow(IceMisconductFilterState())
    val iceMisconductFilters: StateFlow<IceMisconductFilterState> = _iceMisconductFilters.asStateFlow()

    private val _cooldownSeconds = MutableStateFlow(0)
    val cooldownSeconds: StateFlow<Int> = _cooldownSeconds.asStateFlow()

    private val _captcha = MutableStateFlow(nextCaptcha())
    val captcha: StateFlow<CaptchaChallenge> = _captcha.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _schemaPreview = MutableStateFlow("")
    val schemaPreview: StateFlow<String> = _schemaPreview.asStateFlow()

    private val _authUid = MutableStateFlow<String?>(firebaseAuth?.currentUser?.uid)
    private val _syncTargetTick = MutableStateFlow(0)

    private val _syncUiState = MutableStateFlow(
        buildInitialSyncUiState(firebaseAuth?.currentUser)
    )
    val syncUiState: StateFlow<CloudSyncUiState> = _syncUiState.asStateFlow()

    val linkedDevices: StateFlow<List<LinkedDeviceInfo>> = combine(_authUid, _syncTargetTick) { uid, _ ->
        uid
    }.flatMapLatest { uid ->
        if (uid.isNullOrBlank()) {
            flowOf(emptyList())
        } else {
            syncRepository.observeLinkedDevices(uid).map { res ->
                res.onFailure { err ->
                    _syncUiState.update { it.copy(syncError = err.message) }
                }
                res.getOrDefault(emptyList())
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        val user = auth.currentUser
        _authUid.value = user?.uid
        _syncUiState.update { cur ->
            cur.copy(
                userUid = user?.uid,
                userEmail = user?.email,
                userDisplayName = user?.displayName,
                pairingUrl = syncRepository.buildPairingUrl(user?.uid),
                syncError = if (user == null) null else cur.syncError,
            )
        }
    }

    private var cooldownJob: Job? = null

    val directoryResults: StateFlow<DirectoryResultsState> = combine(
        allOfficers,
        userLocation,
        directoryFilters,
    ) { officers, loc, filters ->
        val trimmedQuery = filters.searchQuery.trim()
        val query = trimmedQuery.lowercase()
        val queryZip = ZipProximity.extractFiveDigitZip(trimmedQuery)
        val applyLocal = filters.localScopeOnly && !loc.isNational

        val facetEligible = officers.filter { officer ->
            val matchesCategory = when (filters.selectedCategory) {
                null -> true
                IncidentCategory.DOMESTIC_VIOLENCE -> officer.hasDomesticViolenceRecord
                else -> officer.categories.contains(filters.selectedCategory)
            }
            val matchesVerified = !filters.verifiedOfficialOnly || officer.hasVerifiedOfficialRecord
            matchesCategory && matchesVerified
        }

        if (queryZip != null) {
            val exactZipMatches = facetEligible.filter { ZipProximity.normalizeZip(it.zipCode) == queryZip }
            if (exactZipMatches.isNotEmpty()) {
                DirectoryResultsState(
                    officers = exactZipMatches,
                    isNearbyZipFallback = false,
                    exactLocalCount = exactZipMatches.size,
                )
            } else {
                val zipState = UsStatesCatalog.findByZipOrNearest(queryZip)
                val nearby = ZipProximity.findClosestOfficers(
                    candidates = facetEligible,
                    targetZip = queryZip,
                    targetStateCode = zipState?.code,
                    limit = 6,
                )
                DirectoryResultsState(
                    officers = nearby.map { it.officer },
                    nearbyMatches = nearby,
                    isNearbyZipFallback = nearby.isNotEmpty(),
                    fallbackOriginLabel = if (zipState != null) "ZIP $queryZip (${zipState.code})" else "ZIP $queryZip",
                    fallbackTargetZip = queryZip,
                    fallbackStateInfo = zipState,
                    exactLocalCount = 0,
                )
            }
        } else {
            val filtered = facetEligible.filter { officer ->
                val matchesLocation = !applyLocal || officer.stateCode.equals(loc.stateCode, ignoreCase = true)
                val matchesQuery = matchesOfficerSearchQuery(officer, query)
                matchesLocation && matchesQuery
            }

            if (applyLocal && query.isEmpty()) {
                val normalizedUserZip = ZipProximity.normalizeZip(loc.zipCode)
                val exactZipMatches = if (normalizedUserZip != null) {
                    filtered.filter { ZipProximity.normalizeZip(it.zipCode) == normalizedUserZip }
                } else {
                    emptyList()
                }

                val needsNearbyZipFallback = (normalizedUserZip != null && exactZipMatches.isEmpty()) ||
                    filtered.isEmpty()

                if (needsNearbyZipFallback) {
                    val nearby = ZipProximity.findClosestForLocation(
                        candidates = facetEligible,
                        location = loc,
                        limit = 6,
                    )
                    val resolvedState = loc.stateCode?.uppercase()?.let { UsStatesCatalog.byCode[it] }
                        ?: normalizedUserZip?.let { UsStatesCatalog.findByZipOrNearest(it) }
                    val originLabel = when {
                        normalizedUserZip != null && !loc.city.isNullOrBlank() && !loc.stateCode.isNullOrBlank() ->
                            "ZIP $normalizedUserZip (${loc.city}, ${loc.stateCode})"
                        normalizedUserZip != null && resolvedState != null ->
                            "ZIP $normalizedUserZip (${resolvedState.code})"
                        normalizedUserZip != null -> "ZIP $normalizedUserZip"
                        else -> loc.displayLabel()
                    }
                    DirectoryResultsState(
                        officers = nearby.map { it.officer },
                        nearbyMatches = nearby,
                        isNearbyZipFallback = nearby.isNotEmpty(),
                        fallbackOriginLabel = originLabel,
                        fallbackTargetZip = normalizedUserZip,
                        fallbackStateInfo = resolvedState,
                        exactLocalCount = if (normalizedUserZip != null) 0 else filtered.size,
                    )
                } else {
                    val sorted = if (normalizedUserZip != null) {
                        ZipProximity.findClosestForLocation(
                            candidates = filtered,
                            location = loc,
                            limit = filtered.size,
                        ).map { it.officer }
                    } else if (!loc.city.isNullOrBlank()) {
                        filtered.sortedByDescending { it.city.equals(loc.city, ignoreCase = true) }
                    } else {
                        filtered
                    }
                    DirectoryResultsState(
                        officers = sorted,
                        isNearbyZipFallback = false,
                        exactLocalCount = sorted.size,
                    )
                }
            } else {
                val sorted = if (!loc.city.isNullOrBlank()) {
                    filtered.sortedByDescending { it.city.equals(loc.city, ignoreCase = true) }
                } else {
                    filtered
                }
                DirectoryResultsState(
                    officers = sorted,
                    isNearbyZipFallback = false,
                    exactLocalCount = sorted.size,
                )
            }
        }
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DirectoryResultsState(),
    )

    val localIceReportsCount: StateFlow<Int> = combine(allIceReports, userLocation) { reports, loc ->
        if (loc.isNational) reports.size
        else reports.count { it.stateCode.equals(loc.stateCode, ignoreCase = true) }
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0,
    )

    val filteredStateOfficers: StateFlow<List<OfficerProfile>> = combine(
        allOfficers,
        stateDbFilters,
    ) { officers, filters ->
        val deptQ = filters.departmentQuery.trim().lowercase()
        val selectedCode = filters.selectedStateCode?.uppercase()
        val allowedStateCodes: Set<String>? = if (selectedCode == null) {
            null
        } else if (filters.includeNeighboringStates) {
            val neighbors = UsStatesCatalog.byCode[selectedCode]?.neighborStates.orEmpty()
            (neighbors + selectedCode).map { it.uppercase() }.toSet()
        } else {
            setOf(selectedCode)
        }

        val hasIncidentFilter = filters.selectedCategory != null ||
            filters.selectedStatus != null ||
            filters.selectedVerification != null ||
            filters.dateRange != DateRangeFilter.ALL

        val filtered = officers.filter { officer ->
            val matchesState = allowedStateCodes == null ||
                allowedStateCodes.contains(officer.stateCode.uppercase())
            val matchesDept = matchesOfficerSearchQuery(officer, deptQ)
            val matchesIncidentFacets = if (!hasIncidentFilter) {
                true
            } else {
                officer.incidents.any { inc ->
                    val catOk = filters.selectedCategory == null || inc.category == filters.selectedCategory
                    val statusOk = filters.selectedStatus == null || inc.caseStatus == filters.selectedStatus
                    val verOk = filters.selectedVerification == null || inc.verificationStatus == filters.selectedVerification
                    val dateOk = matchesDateRange(inc.date, filters.dateRange)
                    catOk && statusOk && verOk && dateOk
                }
            }
            matchesState && matchesDept && matchesIncidentFacets
        }

        if (selectedCode != null && filters.includeNeighboringStates) {
            filtered.sortedByDescending { it.stateCode.equals(selectedCode, ignoreCase = true) }
        } else {
            filtered
        }
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val stateNearbyZipFallback: StateFlow<List<NearbyOfficerMatch>> = combine(
        allOfficers,
        filteredStateOfficers,
        stateDbFilters,
    ) { officers, exactMatches, filters ->
        if (exactMatches.isNotEmpty()) {
            emptyList()
        } else {
            val queryZip = ZipProximity.extractFiveDigitZip(filters.departmentQuery)
            val selectedState = filters.selectedStateCode?.uppercase()?.let { UsStatesCatalog.byCode[it] }
            val hasIncidentFilter = filters.selectedCategory != null ||
                filters.selectedStatus != null ||
                filters.selectedVerification != null ||
                filters.dateRange != DateRangeFilter.ALL

            val facetEligible = officers.filter { officer ->
                if (!hasIncidentFilter) true
                else officer.incidents.any { inc ->
                    val catOk = filters.selectedCategory == null || inc.category == filters.selectedCategory
                    val statusOk = filters.selectedStatus == null || inc.caseStatus == filters.selectedStatus
                    val verOk = filters.selectedVerification == null || inc.verificationStatus == filters.selectedVerification
                    val dateOk = matchesDateRange(inc.date, filters.dateRange)
                    catOk && statusOk && verOk && dateOk
                }
            }

            when {
                queryZip != null -> {
                    val zipState = UsStatesCatalog.findByZipOrNearest(queryZip)
                    ZipProximity.findClosestOfficers(
                        candidates = facetEligible,
                        targetZip = queryZip,
                        targetStateCode = zipState?.code ?: selectedState?.code,
                        limit = 6,
                    )
                }
                selectedState != null && filters.departmentQuery.isBlank() -> {
                    ZipProximity.findClosestOfficers(
                        candidates = facetEligible,
                        targetZip = selectedState.zipMin.toString().padStart(5, '0'),
                        targetStateCode = selectedState.code,
                        targetLatitude = selectedState.latitude,
                        targetLongitude = selectedState.longitude,
                        limit = 6,
                    )
                }
                else -> emptyList()
            }
        }
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val filteredIceReports: StateFlow<List<IceActivityReport>> = combine(
        allIceReports,
        userLocation,
        iceFilters,
    ) { reports, loc, filters ->
        val applyLocal = filters.localOnly && !loc.isNational
        reports.filter { report ->
            val matchesLoc = !applyLocal || report.stateCode.equals(loc.stateCode, ignoreCase = true)
            val matchesType = filters.selectedType == null || report.activityType == filters.selectedType
            matchesLoc && matchesType
        }
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val filteredIceMisconduct: StateFlow<List<IceMisconductRecord>> = combine(
        allIceMisconduct,
        iceMisconductFilters,
    ) { records, filters ->
        val q = filters.searchQuery.trim().lowercase()
        records.filter { rec ->
            val divOk = filters.selectedDivision == null || rec.division == filters.selectedDivision
            val catOk = filters.selectedCategory == null || rec.category == filters.selectedCategory
            val verOk = filters.selectedVerification == null || rec.verificationStatus == filters.selectedVerification
            val stateOk = filters.selectedStateCode == null ||
                rec.stateCode.equals(filters.selectedStateCode, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                rec.title.lowercase().contains(q) ||
                rec.facilityOrLocation.lowercase().contains(q) ||
                rec.docketOrOigNumber.lowercase().contains(q) ||
                rec.summary.lowercase().contains(q) ||
                rec.stateCode.lowercase().contains(q) ||
                rec.division.label.lowercase().contains(q) ||
                rec.category.label.lowercase().contains(q)
            divOk && catOk && verOk && stateOk && queryOk
        }
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    init {
        firebaseAuth?.addAuthStateListener(authStateListener)
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    override fun onCleared() {
        firebaseAuth?.removeAuthStateListener(authStateListener)
        super.onCleared()
    }

    private fun buildInitialSyncUiState(user: FirebaseUser?): CloudSyncUiState = CloudSyncUiState(
        userUid = user?.uid,
        userEmail = user?.email,
        userDisplayName = user?.displayName,
        lastSyncedMillis = syncRepository.getLastSyncedMillis(),
        localDeviceId = syncRepository.getOrCreateLocalDeviceId(),
        localDeviceName = syncRepository.getLocalDeviceName(),
        selectedDatabaseTarget = syncRepository.getSelectedDatabaseTarget(),
        activeDatabaseId = syncRepository.activeDatabaseId(),
        companionWebDatabaseId = syncRepository.companionWebDatabaseId,
        androidProvisionedDatabaseId = syncRepository.androidProvisionedDatabaseId,
        pairingUrl = syncRepository.buildPairingUrl(user?.uid),
    )

    // --- Google Sign-In & Cloud Sync ---

    fun attemptSilentSignIn(context: Context) {
        viewModelScope.launch {
            val user = FirebaseAuthHelper.attemptAutoSignIn(context)
            if (user != null) {
                syncRepository.registerOrHeartbeatDevice()
            }
        }
    }

    fun signInWithGoogle(context: Context) {
        if (_syncUiState.value.isAuthBusy) return
        viewModelScope.launch {
            _syncUiState.update { it.copy(isAuthBusy = true, syncError = null) }
            when (val outcome = FirebaseAuthHelper.signInWithGoogle(context)) {
                is GoogleSignInOutcome.Success -> {
                    _syncUiState.update { it.copy(isAuthBusy = false) }
                    _snackbarMessage.value = "Signed in as ${outcome.user.email ?: outcome.user.displayName ?: "Google User"}"
                    syncNow()
                }
                is GoogleSignInOutcome.Cancelled -> {
                    _syncUiState.update { it.copy(isAuthBusy = false) }
                }
                is GoogleSignInOutcome.Error -> {
                    _syncUiState.update { it.copy(isAuthBusy = false, syncError = outcome.message) }
                    _snackbarMessage.value = outcome.message
                }
            }
        }
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            _syncUiState.update { it.copy(isAuthBusy = true, syncError = null) }
            FirebaseAuthHelper.signOut(context)
            _syncUiState.update {
                it.copy(
                    isAuthBusy = false,
                    lastMergeSummary = null,
                    syncError = null,
                )
            }
            _snackbarMessage.value = "Signed out. Offline Room records remain available on this device."
        }
    }

    fun syncNow() {
        if (_syncUiState.value.isSyncing) return
        viewModelScope.launch {
            _syncUiState.update { it.copy(isSyncing = true, syncError = null) }
            val result = syncRepository.syncNow()
            result.onSuccess { summary ->
                _syncUiState.update {
                    it.copy(
                        isSyncing = false,
                        lastSyncedMillis = syncRepository.getLastSyncedMillis(),
                        lastMergeSummary = summary,
                        syncError = null,
                    )
                }
                _snackbarMessage.value = "Cloud sync complete (${summary.totalSynced} record operation${if (summary.totalSynced == 1) "" else "s"} merged)."
            }.onFailure { err ->
                _syncUiState.update {
                    it.copy(isSyncing = false, syncError = err.message ?: "Cloud sync failed.")
                }
                _snackbarMessage.value = err.message ?: "Cloud sync failed."
            }
        }
    }

    fun selectDatabaseTarget(target: SyncDatabaseTarget) {
        syncRepository.setSelectedDatabaseTarget(target)
        _syncTargetTick.update { it + 1 }
        _syncUiState.update {
            it.copy(
                selectedDatabaseTarget = target,
                activeDatabaseId = syncRepository.activeDatabaseId(),
                pairingUrl = syncRepository.buildPairingUrl(it.userUid),
                syncError = null,
            )
        }
        if (_syncUiState.value.isSignedIn) {
            syncNow()
        }
    }

    fun renameLinkedDevice(deviceId: String, newName: String) {
        viewModelScope.launch {
            syncRepository.renameDevice(deviceId, newName)
                .onSuccess {
                    if (deviceId == syncRepository.getOrCreateLocalDeviceId()) {
                        _syncUiState.update { it.copy(localDeviceName = syncRepository.getLocalDeviceName()) }
                    }
                    _snackbarMessage.value = "Device renamed to \"$newName\"."
                }
                .onFailure { err ->
                    _syncUiState.update { it.copy(syncError = err.message) }
                    _snackbarMessage.value = err.message ?: "Unable to rename device."
                }
        }
    }

    fun unlinkLinkedDevice(deviceId: String) {
        viewModelScope.launch {
            syncRepository.unlinkDevice(deviceId)
                .onSuccess { _snackbarMessage.value = "Device unlinked from cloud sync." }
                .onFailure { err ->
                    _syncUiState.update { it.copy(syncError = err.message) }
                    _snackbarMessage.value = err.message ?: "Unable to unlink device."
                }
        }
    }

    fun exportSyncBundleJson(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val json = syncRepository.exportJsonSyncBundle()
            onReady(json)
        }
    }

    fun importAndMergeSyncBundle(rawJson: String, onDone: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            syncRepository.importAndMergeJsonSyncBundle(rawJson)
                .onSuccess { count ->
                    val msg = "Merged $count record${if (count == 1) "" else "s"} from JSON sync bundle into local ledger."
                    _snackbarMessage.value = msg
                    onDone(true, msg)
                }
                .onFailure { err ->
                    val msg = err.message ?: "Could not parse JSON sync bundle."
                    _snackbarMessage.value = msg
                    onDone(false, msg)
                }
        }
    }

    // --- Schema & Location ---

    fun loadSchemaPreviewIfNeeded() {
        if (_schemaPreview.value.isNotEmpty()) return
        viewModelScope.launch {
            _schemaPreview.value = repository.loadRawSeedSchemaPreview()
        }
    }

    fun observeOfficer(officerId: String) = repository.observeOfficer(officerId)

    fun onLocationPermissionResult(granted: Boolean) {
        if (granted) {
            _locationPermissionDenied.value = false
            detectDeviceLocation()
        } else {
            _locationPermissionDenied.value = true
            _locationStatusMessage.value = "Location permission declined — use the location picker to select a city, state, or ZIP."
        }
    }

    fun detectDeviceLocation() {
        viewModelScope.launch {
            _isDetectingLocation.value = true
            val detected = LocationHelper.detectApproximateCityState(getApplication())
            _isDetectingLocation.value = false
            if (detected != null) {
                _userLocation.value = detected
                _locationPermissionDenied.value = false
                _locationStatusMessage.value = "Showing local records for ${detected.displayLabel()}"
                _directoryFilters.update { it.copy(localScopeOnly = true) }
            } else {
                _locationStatusMessage.value = "Could not detect GPS fix — showing National records or pick a city manually."
            }
        }
    }

    fun setManualLocation(city: String?, stateCode: String?, zipCode: String? = null) {
        val normalizedZip = ZipProximity.normalizeZip(zipCode)
        val resolvedState = stateCode?.uppercase()?.takeIf { it.isNotBlank() }
            ?: normalizedZip?.let { UsStatesCatalog.findByZipOrNearest(it)?.code }
        val loc = UserLocation(
            city = city?.takeIf { it.isNotBlank() },
            stateCode = resolvedState,
            zipCode = normalizedZip,
            isAutoDetected = false,
        )
        _userLocation.value = loc
        _locationStatusMessage.value = null
        _directoryFilters.update { it.copy(localScopeOnly = !loc.isNational) }
        if (loc.isNational) {
            _iceFilters.update { it.copy(localOnly = false) }
            _snackbarMessage.value = "Viewing national records across all 50 states"
        } else {
            _snackbarMessage.value = "Jurisdiction set to ${loc.displayLabel()}"
        }
    }

    // Directory filter updates
    fun updateDirectorySearch(query: String) {
        _directoryFilters.update { it.copy(searchQuery = query) }
    }

    fun toggleLocalScope(localOnly: Boolean) {
        _directoryFilters.update { it.copy(localScopeOnly = localOnly) }
    }

    fun selectDirectoryCategory(category: IncidentCategory?) {
        _directoryFilters.update {
            it.copy(selectedCategory = if (it.selectedCategory == category) null else category)
        }
    }

    fun toggleVerifiedOfficialOnly() {
        _directoryFilters.update { it.copy(verifiedOfficialOnly = !it.verifiedOfficialOnly) }
    }

    fun clearDirectoryFilters() {
        _directoryFilters.value = DirectoryFilterState(localScopeOnly = !_userLocation.value.isNational)
    }

    // 50-State Database filter updates
    fun selectStateInDatabase(stateCode: String?) {
        _stateDbFilters.update {
            val next = if (it.selectedStateCode.equals(stateCode, ignoreCase = true)) null else stateCode?.uppercase()
            it.copy(
                selectedStateCode = next,
                includeNeighboringStates = false,
            )
        }
    }

    fun toggleIncludeNeighboringStates(include: Boolean) {
        _stateDbFilters.update { it.copy(includeNeighboringStates = include) }
    }

    fun updateStateDepartmentQuery(query: String) {
        _stateDbFilters.update { it.copy(departmentQuery = query) }
    }

    fun selectStateCategory(category: IncidentCategory?) {
        _stateDbFilters.update {
            it.copy(selectedCategory = if (it.selectedCategory == category) null else category)
        }
    }

    fun selectStateCaseStatus(status: CaseStatus?) {
        _stateDbFilters.update {
            it.copy(selectedStatus = if (it.selectedStatus == status) null else status)
        }
    }

    fun selectStateVerificationStatus(verification: EvidentiaryStatus?) {
        _stateDbFilters.update {
            it.copy(selectedVerification = if (it.selectedVerification == verification) null else verification)
        }
    }

    fun selectDateRange(range: DateRangeFilter) {
        _stateDbFilters.update { it.copy(dateRange = range) }
    }

    fun clearStateDatabaseFilters() {
        _stateDbFilters.value = StateDatabaseFilterState()
    }

    // ICE Tracker filter & vote updates
    fun selectIceActivityFilter(type: IceActivityType?) {
        _iceFilters.update {
            it.copy(selectedType = if (it.selectedType == type) null else type)
        }
    }

    fun toggleIceLocalOnly(localOnly: Boolean) {
        _iceFilters.update { it.copy(localOnly = localOnly) }
    }

    fun selectIceReportOnMap(reportId: String?) {
        _iceFilters.update { it.copy(selectedReportId = reportId) }
    }

    fun voteOnIceReport(reportId: String, direction: Int) {
        viewModelScope.launch {
            val updated = repository.voteOnIceReport(reportId, direction)
            if (updated != null && _syncUiState.value.isSignedIn) {
                syncRepository.pushIceVoteToCloud(updated)
            }
        }
    }

    // ICE Misconduct filters & submissions
    fun updateIceMisconductSearch(query: String) {
        _iceMisconductFilters.update { it.copy(searchQuery = query) }
    }

    fun selectIceMisconductDivision(division: IceDivision?) {
        _iceMisconductFilters.update {
            it.copy(selectedDivision = if (it.selectedDivision == division) null else division)
        }
    }

    fun selectIceMisconductCategory(category: IceMisconductCategory?) {
        _iceMisconductFilters.update {
            it.copy(selectedCategory = if (it.selectedCategory == category) null else category)
        }
    }

    fun selectIceMisconductVerification(status: EvidentiaryStatus?) {
        _iceMisconductFilters.update {
            it.copy(selectedVerification = if (it.selectedVerification == status) null else status)
        }
    }

    fun selectIceMisconductState(stateCode: String?) {
        _iceMisconductFilters.update {
            val next = if (it.selectedStateCode.equals(stateCode, ignoreCase = true)) null else stateCode?.uppercase()
            it.copy(selectedStateCode = next)
        }
    }

    fun clearIceMisconductFilters() {
        _iceMisconductFilters.value = IceMisconductFilterState()
    }

    fun submitIceMisconductRecord(
        division: IceDivision,
        category: IceMisconductCategory,
        title: String,
        facilityOrLocation: String,
        stateCode: String,
        docketOrOigNumber: String,
        date: String,
        verificationStatus: EvidentiaryStatus,
        summary: String,
        sourceOrigin: SourceOrigin,
        sourceTitle: String,
        sourcePublisher: String,
        sourceUrl: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (title.isBlank() || summary.isBlank()) {
            onError("Headline and factual summary are required.")
            return
        }
        val normalizedState = stateCode.trim().uppercase().ifBlank { "NATIONAL" }
        if (normalizedState != "NATIONAL" && UsStatesCatalog.byCode[normalizedState] == null) {
            onError("Enter NATIONAL or a valid 2-letter U.S. state code (e.g. CA, TX, ME).")
            return
        }
        if (!CivicRepository.isValidPublicUrl(sourceUrl)) {
            onError("A valid HTTPS citation URL (e.g. https://www.oig.dhs.gov/…) is required.")
            return
        }
        viewModelScope.launch {
            val saved = repository.submitIceMisconductRecord(
                division = division,
                category = category,
                title = title,
                facilityOrLocation = facilityOrLocation,
                stateCode = normalizedState,
                docketOrOigNumber = docketOrOigNumber,
                date = date,
                verificationStatus = verificationStatus,
                summary = summary,
                sourceOrigin = sourceOrigin,
                sourceTitle = sourceTitle,
                sourcePublisher = sourcePublisher,
                sourceUrl = sourceUrl,
            )
            if (_syncUiState.value.isSignedIn) {
                syncRepository.pushIceMisconductToCloud(saved)
            }
            _snackbarMessage.value = if (_syncUiState.value.isSignedIn) {
                "ICE oversight dossier saved offline & synced to cloud."
            } else {
                "ICE oversight dossier saved offline to local ledger."
            }
            onSuccess()
        }
    }

    // Community Submissions with state/URL validation, rate-limiting, DV/Lautenberg & cloud sync
    fun submitSourceLinkToIncident(
        incidentId: String,
        origin: SourceOrigin,
        title: String,
        publisher: String,
        url: String,
        captchaAnswer: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        validateAntiSpam(captchaAnswer)?.let { onError(it); return }
        if (title.isBlank()) {
            onError("Please provide a title for the source link.")
            return
        }
        if (!CivicRepository.isValidPublicUrl(url)) {
            onError("Please enter a valid reference URL (e.g. https://courts.state.gov/docket).")
            return
        }
        viewModelScope.launch {
            val saved = repository.submitSourceLinkForIncident(
                incidentId = incidentId,
                origin = origin,
                title = title,
                publisher = publisher,
                url = url,
            )
            if (_syncUiState.value.isSignedIn) {
                syncRepository.pushAppendedLinkToCloud(saved)
            }
            startCooldownAndRotateCaptcha()
            _snackbarMessage.value = "Community source link attached to docket."
            onSuccess()
        }
    }

    fun submitNewIncidentForOfficer(
        officerId: String,
        category: IncidentCategory,
        incidentTitle: String,
        docketNumber: String,
        caseStatus: CaseStatus,
        verificationStatus: EvidentiaryStatus,
        summary: String,
        dvChargeDetail: String,
        lautenbergFlag: Boolean,
        sourceOrigin: SourceOrigin,
        sourceTitle: String,
        sourcePublisher: String,
        sourceUrl: String,
        captchaAnswer: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        validateAntiSpam(captchaAnswer)?.let { onError(it); return }
        if (incidentTitle.isBlank() || summary.isBlank()) {
            onError("Incident headline and objective summary are required.")
            return
        }
        if (!CivicRepository.isValidPublicUrl(sourceUrl)) {
            onError("Please enter a valid supporting URL (e.g. https://post.ca.gov or news link).")
            return
        }
        viewModelScope.launch {
            val (incident, source) = repository.submitIncidentAndSourceForOfficer(
                officerId = officerId,
                category = category,
                incidentTitle = incidentTitle,
                docketNumber = docketNumber,
                caseStatus = caseStatus,
                verificationStatus = verificationStatus,
                summary = summary,
                dvChargeDetail = dvChargeDetail,
                lautenbergFlag = lautenbergFlag,
                sourceOrigin = sourceOrigin,
                sourceTitle = sourceTitle.ifBlank { incidentTitle },
                sourcePublisher = sourcePublisher,
                sourceUrl = sourceUrl,
            )
            if (_syncUiState.value.isSignedIn) {
                syncRepository.pushAppendedIncidentToCloud(incident, source)
            }
            startCooldownAndRotateCaptcha()
            _snackbarMessage.value = "Incident & reference link added (${verificationStatus.label})."
            onSuccess()
        }
    }

    fun submitNewOfficerDossier(
        fullName: String,
        badgeNumber: String,
        department: String,
        city: String,
        stateCode: String,
        zipCode: String,
        category: IncidentCategory,
        incidentTitle: String,
        docketNumber: String,
        caseStatus: CaseStatus,
        verificationStatus: EvidentiaryStatus,
        summary: String,
        dvChargeDetail: String,
        lautenbergFlag: Boolean,
        sourceOrigin: SourceOrigin,
        sourceTitle: String,
        sourcePublisher: String,
        sourceUrl: String,
        captchaAnswer: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit,
    ) {
        validateAntiSpam(captchaAnswer)?.let { onError(it); return }
        val normalizedState = stateCode.trim().uppercase()
        if (fullName.isBlank() || department.isBlank() || city.isBlank()) {
            onError("Officer name, department, and city are required.")
            return
        }
        if (UsStatesCatalog.byCode[normalizedState] == null) {
            onError("Enter a valid 2-letter U.S. state code (e.g. ME, TX, CA, DC).")
            return
        }
        if (incidentTitle.isBlank() || summary.isBlank()) {
            onError("An initial incident headline and objective summary are required.")
            return
        }
        if (!CivicRepository.isValidPublicUrl(sourceUrl)) {
            onError("A valid public reference URL (e.g. https://…) is required.")
            return
        }
        viewModelScope.launch {
            val (officer, incident, source) = repository.submitNewOfficerRecord(
                fullName = fullName,
                badgeNumber = badgeNumber,
                department = department,
                city = city,
                stateCode = normalizedState,
                zipCode = zipCode,
                category = category,
                incidentTitle = incidentTitle,
                docketNumber = docketNumber,
                caseStatus = caseStatus,
                verificationStatus = verificationStatus,
                summary = summary,
                dvChargeDetail = dvChargeDetail,
                lautenbergFlag = lautenbergFlag,
                sourceOrigin = sourceOrigin,
                sourceTitle = sourceTitle.ifBlank { incidentTitle },
                sourcePublisher = sourcePublisher,
                sourceUrl = sourceUrl,
            )
            if (_syncUiState.value.isSignedIn) {
                syncRepository.pushDossierToCloud(officer, incident, source, "local")
            }
            startCooldownAndRotateCaptcha()
            _snackbarMessage.value = "New dossier indexed for $fullName ($normalizedState)."
            onSuccess(officer.id)
        }
    }

    fun submitBulkImport(
        rawPayload: String,
        tagAsCommunityQueue: Boolean,
        captchaAnswer: String,
        onSuccess: (Int) -> Unit,
        onError: (String) -> Unit,
    ) {
        validateAntiSpam(captchaAnswer)?.let { onError(it); return }
        val parsed = BulkRecordImporter.parse(rawPayload)
        if (parsed.validRows.isEmpty()) {
            val detail = parsed.rowErrors.firstOrNull() ?: "No valid rows with source citation URLs found."
            onError(detail)
            return
        }
        viewModelScope.launch {
            val created = repository.bulkImportRecords(
                rows = parsed.validRows,
                tagAsCommunityQueue = tagAsCommunityQueue,
            )
            if (_syncUiState.value.isSignedIn) {
                val dest = if (tagAsCommunityQueue) "community_queue" else "local"
                created.forEach { (officer, incident, source) ->
                    syncRepository.pushDossierToCloud(officer, incident, source, dest)
                }
            }
            startCooldownAndRotateCaptcha()
            val destination = if (tagAsCommunityQueue) "community review queue" else "local ledger"
            _snackbarMessage.value = "Imported ${created.size} verified ${parsed.formatDetected} record${if (created.size == 1) "" else "s"} into $destination."
            onSuccess(created.size)
        }
    }

    fun submitIceReport(
        activityType: IceActivityType,
        city: String,
        stateCode: String,
        zipCode: String,
        neighborhood: String,
        description: String,
        sourceUrl: String,
        captchaAnswer: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        validateAntiSpam(captchaAnswer)?.let { onError(it); return }
        val normalizedState = stateCode.trim().uppercase()
        if (city.isBlank() || description.isBlank()) {
            onError("City and factual observation details are required.")
            return
        }
        if (UsStatesCatalog.byCode[normalizedState] == null) {
            onError("Enter a valid 2-letter U.S. state code (e.g. TX, CA, WY, DC).")
            return
        }
        if (sourceUrl.isNotBlank() && !CivicRepository.isValidPublicUrl(sourceUrl)) {
            onError("Optional reference URL must be a valid web address (e.g. https://…).")
            return
        }
        viewModelScope.launch {
            val saved = repository.submitIceActivityReport(
                activityType = activityType,
                city = city,
                stateCode = normalizedState,
                zipCode = zipCode,
                neighborhood = neighborhood,
                description = description,
                sourceUrl = sourceUrl,
            )
            if (_syncUiState.value.isSignedIn) {
                syncRepository.pushIceReportToCloud(saved)
            }
            startCooldownAndRotateCaptcha()
            _snackbarMessage.value = "Anonymous ICE activity alert published for $city, $normalizedState."
            onSuccess()
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    private fun validateAntiSpam(captchaAnswer: String): String? {
        if (_cooldownSeconds.value > 0) {
            return "Rate limit active. Please wait ${_cooldownSeconds.value}s before submitting again."
        }
        if (!_captcha.value.verify(captchaAnswer)) {
            return "Verification answer incorrect. Please solve the anti-spam math check."
        }
        return null
    }

    private fun matchesOfficerSearchQuery(officer: OfficerProfile, query: String): Boolean {
        if (query.isEmpty()) return true
        val stateFullName = UsStatesCatalog.byCode[officer.stateCode.uppercase()]?.name.orEmpty().lowercase()
        return officer.fullName.lowercase().contains(query) ||
            officer.badgeNumber.lowercase().contains(query) ||
            officer.department.lowercase().contains(query) ||
            officer.city.lowercase().contains(query) ||
            officer.stateCode.lowercase().contains(query) ||
            stateFullName.contains(query) ||
            officer.zipCode.contains(query) ||
            officer.incidents.any { inc ->
                inc.title.lowercase().contains(query) ||
                    inc.docketNumber.lowercase().contains(query) ||
                    inc.summary.lowercase().contains(query) ||
                    inc.dvChargeDetail.lowercase().contains(query) ||
                    (inc.lautenbergFlag && (query.contains("lautenberg") || query.contains("922") || query.contains("firearm")))
            }
    }

    private fun startCooldownAndRotateCaptcha() {
        _captcha.value = nextCaptcha()
        cooldownJob?.cancel()
        cooldownJob = viewModelScope.launch {
            _cooldownSeconds.value = 15
            while (_cooldownSeconds.value > 0) {
                delay(1000L)
                _cooldownSeconds.update { (it - 1).coerceAtLeast(0) }
            }
        }
    }

    private fun nextCaptcha(): CaptchaChallenge =
        CaptchaChallenge(
            left = Random.nextInt(2, 9),
            right = Random.nextInt(1, 9),
        )

    private fun matchesDateRange(dateStr: String, range: DateRangeFilter): Boolean {
        val year = dateStr.take(4).toIntOrNull() ?: return true
        return when (range) {
            DateRangeFilter.ALL -> true
            DateRangeFilter.RECENT_2025_2026 -> year >= 2025
            DateRangeFilter.YEAR_2024 -> year == 2024
            DateRangeFilter.YEAR_2023 -> year == 2023
            DateRangeFilter.PRE_2023 -> year <= 2022
        }
    }
}
