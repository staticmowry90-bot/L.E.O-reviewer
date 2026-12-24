package com.example.ui.viewmodel

import android.app.Application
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
import com.example.data.model.IncidentCategory
import com.example.data.model.OfficerProfile
import com.example.data.model.SourceOrigin
import com.example.data.model.UserLocation
import com.example.data.repository.BulkRecordImporter
import com.example.data.repository.CivicRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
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

data class CaptchaChallenge(
    val left: Int,
    val right: Int,
) {
    val prompt: String get() = "Anti-spam verification: What is $left + $right?"
    fun verify(answer: String): Boolean = answer.trim().toIntOrNull() == (left + right)
}

class CivicViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CivicRepository(
        context = application.applicationContext,
        dao = CivicDatabase.getInstance(application.applicationContext).civicDao(),
    )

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

    private val _cooldownSeconds = MutableStateFlow(0)
    val cooldownSeconds: StateFlow<Int> = _cooldownSeconds.asStateFlow()

    private val _captcha = MutableStateFlow(nextCaptcha())
    val captcha: StateFlow<CaptchaChallenge> = _captcha.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _schemaPreview = MutableStateFlow("")
    val schemaPreview: StateFlow<String> = _schemaPreview.asStateFlow()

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
            val matchesCategory = filters.selectedCategory == null || officer.categories.contains(filters.selectedCategory)
            val matchesVerified = !filters.verifiedOfficialOnly || officer.hasVerifiedOfficialRecord
            matchesCategory && matchesVerified
        }

        // Case 1: User typed an explicit 5-digit ZIP code in the Directory search bar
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

            // Case 2: Browsing user's local area/ZIP with no text search filter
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

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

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
            repository.voteOnIceReport(reportId, direction)
        }
    }

    // Community Submissions with state/URL validation, rate-limiting & human verification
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
            repository.submitSourceLinkForIncident(
                incidentId = incidentId,
                origin = origin,
                title = title,
                publisher = publisher,
                url = url,
            )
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
            repository.submitIncidentAndSourceForOfficer(
                officerId = officerId,
                category = category,
                incidentTitle = incidentTitle,
                docketNumber = docketNumber,
                caseStatus = caseStatus,
                verificationStatus = verificationStatus,
                summary = summary,
                sourceOrigin = sourceOrigin,
                sourceTitle = sourceTitle.ifBlank { incidentTitle },
                sourcePublisher = sourcePublisher,
                sourceUrl = sourceUrl,
            )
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
            val newId = repository.submitNewOfficerRecord(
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
                sourceOrigin = sourceOrigin,
                sourceTitle = sourceTitle.ifBlank { incidentTitle },
                sourcePublisher = sourcePublisher,
                sourceUrl = sourceUrl,
            )
            startCooldownAndRotateCaptcha()
            _snackbarMessage.value = "New dossier indexed for $fullName ($normalizedState)."
            onSuccess(newId)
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
            val count = repository.bulkImportRecords(
                rows = parsed.validRows,
                tagAsCommunityQueue = tagAsCommunityQueue,
            )
            startCooldownAndRotateCaptcha()
            val destination = if (tagAsCommunityQueue) "community review queue" else "local ledger"
            _snackbarMessage.value = "Imported $count verified ${parsed.formatDetected} record${if (count == 1) "" else "s"} into $destination."
            onSuccess(count)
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
            repository.submitIceActivityReport(
                activityType = activityType,
                city = city,
                stateCode = normalizedState,
                zipCode = zipCode,
                neighborhood = neighborhood,
                description = description,
                sourceUrl = sourceUrl,
            )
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
                    inc.summary.lowercase().contains(query)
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
