package com.example.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.location.LocationHelper
import com.example.ui.components.CivicTopBar
import com.example.ui.components.LocationPickerBottomSheet
import com.example.ui.components.RecordSubmissionTarget
import com.example.ui.components.SubmitIceReportBottomSheet
import com.example.ui.components.SubmitRecordBottomSheet
import com.example.ui.screens.DirectoryScreen
import com.example.ui.screens.IceTrackerScreen
import com.example.ui.screens.LinkSyncScreen
import com.example.ui.screens.OfficerProfileScreen
import com.example.ui.screens.SourcesHubScreen
import com.example.ui.screens.StateDatabaseScreen
import com.example.ui.theme.LocalCivicColors
import com.example.ui.viewmodel.CivicViewModel

const val ROUTE_DIRECTORY = "directory"
const val ROUTE_STATES = "states"
const val ROUTE_ICE = "ice_tracker"
const val ROUTE_SOURCES = "sources"
const val ROUTE_SYNC = "link_sync"
const val ROUTE_OFFICER_DETAIL = "officer/{officerId}"

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TopLevelDestinations = listOf(
    TopLevelDestination(
        route = ROUTE_DIRECTORY,
        labelRes = R.string.nav_directory,
        selectedIcon = Icons.Filled.Badge,
        unselectedIcon = Icons.Outlined.Badge,
        testTag = "nav_tab_directory",
    ),
    TopLevelDestination(
        route = ROUTE_STATES,
        labelRes = R.string.nav_states,
        selectedIcon = Icons.Filled.Map,
        unselectedIcon = Icons.Outlined.Map,
        testTag = "nav_tab_states",
    ),
    TopLevelDestination(
        route = ROUTE_ICE,
        labelRes = R.string.nav_ice,
        selectedIcon = Icons.Filled.NotificationsActive,
        unselectedIcon = Icons.Outlined.NotificationsActive,
        testTag = "nav_tab_ice",
    ),
    TopLevelDestination(
        route = ROUTE_SOURCES,
        labelRes = R.string.nav_sources,
        selectedIcon = Icons.Filled.LibraryBooks,
        unselectedIcon = Icons.Outlined.LibraryBooks,
        testTag = "nav_tab_sources",
    ),
    TopLevelDestination(
        route = ROUTE_SYNC,
        labelRes = R.string.nav_sync,
        selectedIcon = Icons.Filled.Sync,
        unselectedIcon = Icons.Outlined.Sync,
        testTag = "nav_tab_sync",
    ),
)

@Composable
fun CivicDocketApp(
    viewModel: CivicViewModel = viewModel(),
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val civic = LocalCivicColors.current

    val allOfficers by viewModel.allOfficers.collectAsStateWithLifecycle()
    val directoryResults by viewModel.directoryResults.collectAsStateWithLifecycle()
    val stateOfficers by viewModel.filteredStateOfficers.collectAsStateWithLifecycle()
    val stateNearbyFallback by viewModel.stateNearbyZipFallback.collectAsStateWithLifecycle()
    val iceReports by viewModel.filteredIceReports.collectAsStateWithLifecycle()
    val iceMisconductRecords by viewModel.filteredIceMisconduct.collectAsStateWithLifecycle()
    val localIceCount by viewModel.localIceReportsCount.collectAsStateWithLifecycle()
    val syncUiState by viewModel.syncUiState.collectAsStateWithLifecycle()
    val linkedDevices by viewModel.linkedDevices.collectAsStateWithLifecycle()

    val userLocation by viewModel.userLocation.collectAsStateWithLifecycle()
    val locationNotice by viewModel.locationStatusMessage.collectAsStateWithLifecycle()
    val isDetectingLocation by viewModel.isDetectingLocation.collectAsStateWithLifecycle()
    val locationPermissionDenied by viewModel.locationPermissionDenied.collectAsStateWithLifecycle()

    val directoryFilters by viewModel.directoryFilters.collectAsStateWithLifecycle()
    val stateFilters by viewModel.stateDbFilters.collectAsStateWithLifecycle()
    val iceFilters by viewModel.iceFilters.collectAsStateWithLifecycle()
    val iceMisconductFilters by viewModel.iceMisconductFilters.collectAsStateWithLifecycle()

    val cooldownSeconds by viewModel.cooldownSeconds.collectAsStateWithLifecycle()
    val captcha by viewModel.captcha.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val schemaPreview by viewModel.schemaPreview.collectAsStateWithLifecycle()

    var showLocationSheet by remember { mutableStateOf(false) }
    var recordSubmitTarget by remember { mutableStateOf<RecordSubmissionTarget?>(null) }
    var showIceSubmitSheet by remember { mutableStateOf(false) }
    var hasRequestedInitialLocation by rememberSaveable { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onLocationPermissionResult(granted)
    }

    val requestLocationDetection: () -> Unit = {
        if (LocationHelper.hasCoarseLocationPermission(context)) {
            viewModel.detectDeviceLocation()
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.attemptSilentSignIn(context)
        if (!hasRequestedInitialLocation) {
            hasRequestedInitialLocation = true
            requestLocationDetection()
        }
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DIRECTORY
    val isDetailScreen = currentRoute.startsWith("officer/")

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 680.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (!isDetailScreen) {
                    CivicTopBar(
                        userLocation = userLocation,
                        isDetectingLocation = isDetectingLocation,
                        onOpenLocationPicker = { showLocationSheet = true },
                        modifier = Modifier.statusBarsPadding(),
                    )
                }
            },
            bottomBar = {
                if (!isDetailScreen && !useNavigationRail) {
                    Column {
                        HorizontalDivider(thickness = 1.dp, color = civic.hairline)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                        ) {
                            TopLevelDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentRoute == ROUTE_DIRECTORY || currentRoute == ROUTE_STATES) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            recordSubmitTarget = RecordSubmissionTarget.NewOfficerDossier(
                                prefillStateCode = stateFilters.selectedStateCode ?: userLocation.stateCode,
                                prefillCity = userLocation.city,
                            )
                        },
                        icon = { Icon(Icons.Filled.NoteAdd, contentDescription = null) },
                        text = { Text("Submit Record") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_submit_record"),
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (!isDetailScreen && useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                    VerticalDivider(thickness = 1.dp, color = civic.hairline)
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DIRECTORY,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        composable(ROUTE_DIRECTORY) {
                            DirectoryScreen(
                                results = directoryResults,
                                totalOfficerCount = allOfficers.size,
                                localIceAlertsCount = localIceCount,
                                userLocation = userLocation,
                                locationPermissionDenied = locationPermissionDenied,
                                filters = directoryFilters,
                                onSearchQueryChange = viewModel::updateDirectorySearch,
                                onToggleLocalScope = viewModel::toggleLocalScope,
                                onSelectCategory = viewModel::selectDirectoryCategory,
                                onToggleVerifiedOnly = viewModel::toggleVerifiedOfficialOnly,
                                onClearFilters = viewModel::clearDirectoryFilters,
                                onRequestDetectLocation = requestLocationDetection,
                                onNavigateToIceTracker = {
                                    if (!userLocation.isNational) {
                                        viewModel.toggleIceLocalOnly(true)
                                    }
                                    navigateToTab(ROUTE_ICE)
                                },
                                onSelectOfficer = { officerId ->
                                    navController.navigate("officer/$officerId")
                                },
                                onOpenSubmitNewRecord = { prefillState ->
                                    recordSubmitTarget = RecordSubmissionTarget.NewOfficerDossier(
                                        prefillStateCode = prefillState ?: userLocation.stateCode,
                                        prefillCity = if (prefillState == null || prefillState == userLocation.stateCode) userLocation.city else null,
                                    )
                                },
                                onShowMessage = viewModel::showMessage,
                            )
                        }

                        composable(ROUTE_STATES) {
                            StateDatabaseScreen(
                                allOfficers = allOfficers,
                                filteredOfficers = stateOfficers,
                                nearbyZipFallback = stateNearbyFallback,
                                filters = stateFilters,
                                onSelectState = viewModel::selectStateInDatabase,
                                onToggleNeighboringStates = viewModel::toggleIncludeNeighboringStates,
                                onDepartmentQueryChange = viewModel::updateStateDepartmentQuery,
                                onSelectCategory = viewModel::selectStateCategory,
                                onSelectStatus = viewModel::selectStateCaseStatus,
                                onSelectVerification = viewModel::selectStateVerificationStatus,
                                onSelectDateRange = viewModel::selectDateRange,
                                onClearFilters = viewModel::clearStateDatabaseFilters,
                                onSelectOfficer = { officerId ->
                                    navController.navigate("officer/$officerId")
                                },
                                onSubmitForState = { stateCode ->
                                    recordSubmitTarget = RecordSubmissionTarget.NewOfficerDossier(
                                        prefillStateCode = stateCode,
                                    )
                                },
                                onShowMessage = viewModel::showMessage,
                            )
                        }

                        composable(ROUTE_ICE) {
                            IceTrackerScreen(
                                reports = iceReports,
                                misconductRecords = iceMisconductRecords,
                                userLocation = userLocation,
                                filters = iceFilters,
                                misconductFilters = iceMisconductFilters,
                                isCloudSignedIn = syncUiState.isSignedIn,
                                onSelectType = viewModel::selectIceActivityFilter,
                                onToggleLocalOnly = viewModel::toggleIceLocalOnly,
                                onSelectReportOnMap = viewModel::selectIceReportOnMap,
                                onVoteReport = viewModel::voteOnIceReport,
                                onOpenSubmitIceReport = { showIceSubmitSheet = true },
                                onMisconductSearchChange = viewModel::updateIceMisconductSearch,
                                onSelectMisconductDivision = viewModel::selectIceMisconductDivision,
                                onSelectMisconductCategory = viewModel::selectIceMisconductCategory,
                                onSelectMisconductVerification = viewModel::selectIceMisconductVerification,
                                onSelectMisconductState = viewModel::selectIceMisconductState,
                                onClearMisconductFilters = viewModel::clearIceMisconductFilters,
                                onSubmitMisconduct = viewModel::submitIceMisconductRecord,
                                onShowMessage = viewModel::showMessage,
                            )
                        }

                        composable(ROUTE_SOURCES) {
                            SourcesHubScreen(
                                allOfficers = allOfficers,
                                schemaPreview = schemaPreview,
                                cooldownSeconds = cooldownSeconds,
                                onOpenSubmitNewOfficer = {
                                    recordSubmitTarget = RecordSubmissionTarget.NewOfficerDossier(
                                        prefillStateCode = userLocation.stateCode,
                                        prefillCity = userLocation.city,
                                    )
                                },
                                onOpenSubmitIceReport = { showIceSubmitSheet = true },
                                onRequestLoadSchema = viewModel::loadSchemaPreviewIfNeeded,
                                onShowMessage = viewModel::showMessage,
                            )
                        }

                        composable(ROUTE_SYNC) {
                            LinkSyncScreen(
                                syncUiState = syncUiState,
                                linkedDevices = linkedDevices,
                                onSignInWithGoogle = { viewModel.signInWithGoogle(context) },
                                onSignOut = { viewModel.signOut(context) },
                                onSyncNow = viewModel::syncNow,
                                onSelectDatabaseTarget = viewModel::selectDatabaseTarget,
                                onRenameDevice = viewModel::renameLinkedDevice,
                                onUnlinkDevice = viewModel::unlinkLinkedDevice,
                                onExportSyncBundle = viewModel::exportSyncBundleJson,
                                onImportSyncBundle = viewModel::importAndMergeSyncBundle,
                                onShowMessage = viewModel::showMessage,
                            )
                        }

                        composable(
                            route = ROUTE_OFFICER_DETAIL,
                            arguments = listOf(navArgument("officerId") { type = NavType.StringType }),
                        ) { backStackEntry ->
                            val officerId = backStackEntry.arguments?.getString("officerId").orEmpty()
                            val officerFlow = remember(officerId) { viewModel.observeOfficer(officerId) }
                            val officer by officerFlow.collectAsStateWithLifecycle(initialValue = null)

                            OfficerProfileScreen(
                                officer = officer,
                                onBack = { navController.popBackStack() },
                                onAttachSourceToIncident = { incId, incTitle ->
                                    recordSubmitTarget = RecordSubmissionTarget.AttachLinkToIncident(
                                        incidentId = incId,
                                        incidentTitle = incTitle,
                                    )
                                },
                                onSubmitNewIncidentForOfficer = { offId ->
                                    recordSubmitTarget = RecordSubmissionTarget.NewIncidentForOfficer(
                                        officerId = offId,
                                        officerName = officer?.fullName ?: "Officer",
                                    )
                                },
                                onShowMessage = viewModel::showMessage,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLocationSheet) {
        LocationPickerBottomSheet(
            currentLocation = userLocation,
            isDetecting = isDetectingLocation,
            locationNotice = locationNotice,
            onDismiss = { showLocationSheet = false },
            onRequestAutoDetect = requestLocationDetection,
            onSelectLocation = viewModel::setManualLocation,
        )
    }

    val activeTarget = recordSubmitTarget
    if (activeTarget != null) {
        SubmitRecordBottomSheet(
            target = activeTarget,
            captcha = captcha,
            cooldownSeconds = cooldownSeconds,
            onDismiss = { recordSubmitTarget = null },
            onSubmitAttachLink = { incidentId, origin, title, publisher, url, answer, onError ->
                viewModel.submitSourceLinkToIncident(
                    incidentId = incidentId,
                    origin = origin,
                    title = title,
                    publisher = publisher,
                    url = url,
                    captchaAnswer = answer,
                    onSuccess = { recordSubmitTarget = null },
                    onError = onError,
                )
            },
            onSubmitNewIncident = { officerId, category, title, docket, status, verifStatus, summary, dvDetail, lautenberg, origin, srcTitle, srcPub, srcUrl, answer, onError ->
                viewModel.submitNewIncidentForOfficer(
                    officerId = officerId,
                    category = category,
                    incidentTitle = title,
                    docketNumber = docket,
                    caseStatus = status,
                    verificationStatus = verifStatus,
                    summary = summary,
                    dvChargeDetail = dvDetail,
                    lautenbergFlag = lautenberg,
                    sourceOrigin = origin,
                    sourceTitle = srcTitle,
                    sourcePublisher = srcPub,
                    sourceUrl = srcUrl,
                    captchaAnswer = answer,
                    onSuccess = { recordSubmitTarget = null },
                    onError = onError,
                )
            },
            onSubmitNewOfficer = { name, badge, dept, city, state, zip, category, title, docket, status, verifStatus, summary, dvDetail, lautenberg, origin, srcTitle, srcPub, srcUrl, answer, onError ->
                viewModel.submitNewOfficerDossier(
                    fullName = name,
                    badgeNumber = badge,
                    department = dept,
                    city = city,
                    stateCode = state,
                    zipCode = zip,
                    category = category,
                    incidentTitle = title,
                    docketNumber = docket,
                    caseStatus = status,
                    verificationStatus = verifStatus,
                    summary = summary,
                    dvChargeDetail = dvDetail,
                    lautenbergFlag = lautenberg,
                    sourceOrigin = origin,
                    sourceTitle = srcTitle,
                    sourcePublisher = srcPub,
                    sourceUrl = srcUrl,
                    captchaAnswer = answer,
                    onSuccess = { newOfficerId ->
                        recordSubmitTarget = null
                        navController.navigate("officer/$newOfficerId")
                    },
                    onError = onError,
                )
            },
            onSubmitBulkImport = { rawPayload, tagAsCommunityQueue, answer, onError ->
                viewModel.submitBulkImport(
                    rawPayload = rawPayload,
                    tagAsCommunityQueue = tagAsCommunityQueue,
                    captchaAnswer = answer,
                    onSuccess = { recordSubmitTarget = null },
                    onError = onError,
                )
            },
        )
    }

    if (showIceSubmitSheet) {
        SubmitIceReportBottomSheet(
            prefillCity = userLocation.city,
            prefillStateCode = userLocation.stateCode,
            captcha = captcha,
            cooldownSeconds = cooldownSeconds,
            onDismiss = { showIceSubmitSheet = false },
            onSubmit = { type, city, state, zip, neighborhood, desc, url, answer, onError ->
                viewModel.submitIceReport(
                    activityType = type,
                    city = city,
                    stateCode = state,
                    zipCode = zip,
                    neighborhood = neighborhood,
                    description = desc,
                    sourceUrl = url,
                    captchaAnswer = answer,
                    onSuccess = { showIceSubmitSheet = false },
                    onError = onError,
                )
            },
        )
    }
}
