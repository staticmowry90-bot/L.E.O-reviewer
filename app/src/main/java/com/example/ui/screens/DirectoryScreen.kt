package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.catalog.UsStatesCatalog
import com.example.data.location.DirectoryResultsState
import com.example.data.location.ProximityTier
import com.example.data.model.IncidentCategory
import com.example.data.model.OfficerProfile
import com.example.data.model.UserLocation
import com.example.ui.components.BadgeNumberPlate
import com.example.ui.components.CivicEmptyStateCard
import com.example.ui.components.CivicSearchField
import com.example.ui.components.EmploymentStatusBadge
import com.example.ui.components.EvidentiaryStatusBadge
import com.example.ui.components.ExpandedStateRecordsSearchCard
import com.example.ui.components.IndependentPortalBanner
import com.example.ui.components.LautenbergProhibitionBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.openExternalUrl
import com.example.ui.theme.LocalCivicColors
import com.example.ui.theme.MonoDocketStyle
import com.example.ui.viewmodel.DirectoryFilterState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DirectoryScreen(
    results: DirectoryResultsState,
    totalOfficerCount: Int,
    localIceAlertsCount: Int,
    userLocation: UserLocation,
    locationPermissionDenied: Boolean,
    filters: DirectoryFilterState,
    onSearchQueryChange: (String) -> Unit,
    onToggleLocalScope: (Boolean) -> Unit,
    onSelectCategory: (IncidentCategory?) -> Unit,
    onToggleVerifiedOnly: () -> Unit,
    onClearFilters: () -> Unit,
    onRequestDetectLocation: () -> Unit,
    onNavigateToIceTracker: () -> Unit,
    onSelectOfficer: (String) -> Unit,
    onOpenSubmitNewRecord: (prefillStateCode: String?) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val civic = LocalCivicColors.current
    val officers = results.officers

    // Detect if the user's current location or search text refers to a specific U.S. state for expanded external search
    val matchedEmptyStateInfo = remember(
        officers.size,
        results.isNearbyZipFallback,
        results.fallbackStateInfo,
        filters.searchQuery,
        filters.localScopeOnly,
        userLocation,
    ) {
        if (results.isNearbyZipFallback && results.fallbackStateInfo != null) {
            results.fallbackStateInfo
        } else if (officers.isNotEmpty()) {
            null
        } else {
            val fromQuery = UsStatesCatalog.findByNameOrCode(filters.searchQuery)
                ?: UsStatesCatalog.findByZip(filters.searchQuery)
            fromQuery ?: if (filters.localScopeOnly && !userLocation.isNational) {
                userLocation.stateCode?.let { UsStatesCatalog.byCode[it.uppercase()] }
            } else {
                null
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("officer_directory_list"),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "disclaimer") {
                IndependentPortalBanner()
            }

            item(key = "hero_brief") {
                LocalBriefHeroCard(
                    userLocation = userLocation,
                    localOfficerCount = officers.size,
                    isNearbyZipFallback = results.isNearbyZipFallback,
                    localIceAlertsCount = localIceAlertsCount,
                    locationPermissionDenied = locationPermissionDenied,
                    onRequestDetectLocation = onRequestDetectLocation,
                    onNavigateToIceTracker = onNavigateToIceTracker,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            item(key = "search_bar") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CivicSearchField(
                        value = filters.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = stringResource(R.string.search_officers_hint),
                        modifier = Modifier.testTag("directory_search_input"),
                        clearButtonTag = "directory_search_clear",
                    )

                    val dvFilterActive = filters.selectedCategory == IncidentCategory.DOMESTIC_VIOLENCE
                    Surface(
                        onClick = { onSelectCategory(IncidentCategory.DOMESTIC_VIOLENCE) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (dvFilterActive) civic.alertSurface else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (dvFilterActive) civic.alertInk else civic.alertInk.copy(alpha = 0.4f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("directory_quick_dv_filter_btn"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Domestic Violence Reports",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = civic.alertInk,
                                )
                                Text(
                                    text = "Filter DV charges, PFAs, restraining orders & 18 U.S.C. § 922(g)(9) Lautenberg flags",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusPill(
                                text = if (dvFilterActive) "ACTIVE" else "FILTER",
                                inkColor = if (dvFilterActive) Color.White else civic.alertInk,
                                containerColor = if (dvFilterActive) civic.alertInk else civic.alertSurface,
                            )
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!userLocation.isNational) {
                            item {
                                FilterChip(
                                    selected = filters.localScopeOnly,
                                    onClick = { onToggleLocalScope(!filters.localScopeOnly) },
                                    label = {
                                        Text(
                                            if (filters.localScopeOnly) {
                                                userLocation.zipCode?.let { "ZIP $it" }
                                                    ?: "${userLocation.stateCode} Local"
                                            } else {
                                                "National (All 50)"
                                            }
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.LocationCity,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    modifier = Modifier.testTag("filter_local_scope"),
                                )
                            }
                        }

                        item {
                            FilterChip(
                                selected = filters.verifiedOfficialOnly,
                                onClick = onToggleVerifiedOnly,
                                label = { Text("Verified Court / FOIA") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Verified,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = civic.verifiedSurface,
                                    selectedLabelColor = civic.verifiedInk,
                                    selectedLeadingIconColor = civic.verifiedInk,
                                ),
                                modifier = Modifier.testTag("filter_verified_only"),
                            )
                        }

                        items(IncidentCategory.entries) { cat ->
                            FilterChip(
                                selected = filters.selectedCategory == cat,
                                onClick = { onSelectCategory(cat) },
                                label = { Text(cat.shortLabel) },
                                modifier = Modifier.testTag("filter_cat_${cat.name.lowercase()}"),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (results.isNearbyZipFallback) {
                                "${results.nearbyMatches.size} CLOSEST NEARBY ZIP DOSSIERS"
                            } else {
                                "${officers.size} OF $totalOfficerCount INDEXED DOSSIERS"
                            },
                            style = MonoDocketStyle,
                            color = if (results.isNearbyZipFallback) civic.docketCobalt else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (filters.searchQuery.isNotBlank() ||
                            filters.selectedCategory != null ||
                            filters.verifiedOfficialOnly
                        ) {
                            Text(
                                text = stringResource(R.string.action_clear_filters),
                                style = MaterialTheme.typography.labelLarge,
                                color = civic.docketCobalt,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(onClick = onClearFilters)
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                                    .testTag("directory_clear_filters"),
                            )
                        }
                    }
                }
            }

            if (results.isNearbyZipFallback && results.nearbyMatches.isNotEmpty()) {
                item(key = "nearby_zip_banner") {
                    NearbyZipFallbackBanner(
                        originLabel = results.fallbackOriginLabel ?: userLocation.displayLabel(),
                        nearbyCount = results.nearbyMatches.size,
                        closestZip = results.nearbyMatches.first().officer.zipCode,
                        closestLocation = "${results.nearbyMatches.first().officer.city}, ${results.nearbyMatches.first().officer.stateCode}",
                        showAllStatesAction = filters.localScopeOnly && !userLocation.isNational && filters.searchQuery.isBlank(),
                        onViewAllStates = { onToggleLocalScope(false) },
                        onSubmitForArea = {
                            onOpenSubmitNewRecord(results.fallbackStateInfo?.code ?: userLocation.stateCode)
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                items(results.nearbyMatches, key = { "nearby_${it.officer.id}" }) { match ->
                    OfficerDossierCard(
                        officer = match.officer,
                        proximityBadge = match.proximityBadge,
                        onClick = { onSelectOfficer(match.officer.id) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                if (matchedEmptyStateInfo != null) {
                    val hasSameStateRecords = results.nearbyMatches.any {
                        it.tier == ProximityTier.SAME_ZIP_PREFIX || it.tier == ProximityTier.SAME_STATE
                    }
                    item(key = "expanded_external_search_after_nearby") {
                        ExpandedStateRecordsSearchCard(
                            stateInfo = matchedEmptyStateInfo,
                            searchQuery = filters.searchQuery,
                            hasNoLocalRecords = !hasSameStateRecords,
                            cityFilter = userLocation.city,
                            onOpenUrl = { url -> openExternalUrl(context, url, onShowMessage) },
                            onSubmitForState = { onOpenSubmitNewRecord(matchedEmptyStateInfo.code) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            } else if (officers.isEmpty()) {
                item(key = "empty_state") {
                    CivicEmptyStateCard(
                        title = if (filters.localScopeOnly && !userLocation.isNational) {
                            "No indexed dossiers in ${userLocation.displayLabel()} yet"
                        } else {
                            stringResource(R.string.empty_officers_title)
                        },
                        body = stringResource(R.string.empty_officers_body),
                        secondaryActionLabel = if (filters.localScopeOnly && !userLocation.isNational) {
                            "View All 50 States"
                        } else {
                            "Reset Filters"
                        },
                        onSecondaryAction = {
                            if (filters.localScopeOnly && !userLocation.isNational) {
                                onToggleLocalScope(false)
                            } else {
                                onClearFilters()
                            }
                        },
                        primaryActionLabel = "Submit Record",
                        onPrimaryAction = {
                            onOpenSubmitNewRecord(matchedEmptyStateInfo?.code ?: userLocation.stateCode)
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                if (matchedEmptyStateInfo != null) {
                    item(key = "expanded_external_search") {
                        ExpandedStateRecordsSearchCard(
                            stateInfo = matchedEmptyStateInfo,
                            searchQuery = filters.searchQuery,
                            hasNoLocalRecords = true,
                            cityFilter = userLocation.city,
                            onOpenUrl = { url -> openExternalUrl(context, url, onShowMessage) },
                            onSubmitForState = { onOpenSubmitNewRecord(matchedEmptyStateInfo.code) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            } else {
                items(officers, key = { it.id }) { officer ->
                    OfficerDossierCard(
                        officer = officer,
                        onClick = { onSelectOfficer(officer.id) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                val lowRecordLocalState = if (filters.localScopeOnly && !userLocation.isNational && officers.size <= 2) {
                    userLocation.stateCode?.let { UsStatesCatalog.byCode[it.uppercase()] }
                } else {
                    null
                }
                if (lowRecordLocalState != null) {
                    item(key = "low_record_local_live_lookup") {
                        ExpandedStateRecordsSearchCard(
                            stateInfo = lowRecordLocalState,
                            searchQuery = filters.searchQuery,
                            hasNoLocalRecords = false,
                            cityFilter = userLocation.city,
                            onOpenUrl = { url -> openExternalUrl(context, url, onShowMessage) },
                            onSubmitForState = { onOpenSubmitNewRecord(lowRecordLocalState.code) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NearbyZipFallbackBanner(
    originLabel: String,
    nearbyCount: Int,
    closestZip: String,
    closestLocation: String,
    showAllStatesAction: Boolean,
    onViewAllStates: () -> Unit,
    onSubmitForArea: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val civic = LocalCivicColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("nearby_zip_fallback_banner"),
        shape = RoundedCornerShape(12.dp),
        color = civic.docketCobaltSurface,
        border = BorderStroke(1.dp, civic.docketCobalt.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.NearMe,
                    contentDescription = null,
                    tint = civic.docketCobalt,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "CLOSEST NEARBY ZIP CODES · LAW ENFORCEMENT NEARBY",
                    style = MonoDocketStyle,
                    color = civic.docketCobalt,
                )
            }
            Text(
                text = "No indexed records in $originLabel",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Showing $nearbyCount closest law enforcement dossier${if (nearbyCount == 1) "" else "s"} in nearby ZIP codes, starting with ZIP $closestZip ($closestLocation).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showAllStatesAction) {
                    OutlinedButton(
                        onClick = onViewAllStates,
                        modifier = Modifier.testTag("nearby_view_all_states_btn"),
                    ) {
                        Text("All 50 States")
                    }
                }
                Button(
                    onClick = onSubmitForArea,
                    modifier = Modifier.testTag("nearby_submit_local_btn"),
                ) {
                    Text("Submit Local Record")
                }
            }
        }
    }
}

@Composable
private fun LocalBriefHeroCard(
    userLocation: UserLocation,
    localOfficerCount: Int,
    isNearbyZipFallback: Boolean,
    localIceAlertsCount: Int,
    locationPermissionDenied: Boolean,
    onRequestDetectLocation: () -> Unit,
    onNavigateToIceTracker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val civic = LocalCivicColors.current
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_civic_banner_1798120549735)
    } else {
        null
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = civic.bannerBackground,
        border = BorderStroke(1.dp, civic.hairline.copy(alpha = 0.25f)),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = R.drawable.img_civic_banner_1798120549735,
                contentDescription = stringResource(R.string.cd_banner_art),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                alpha = 0.36f,
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                civic.bannerBackground.copy(alpha = 0.92f),
                                civic.bannerBackground.copy(alpha = 0.72f),
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (userLocation.isNational) "NATIONAL PUBLIC LEDGER" else "LOCAL JURISDICTION BRIEF",
                        style = MonoDocketStyle,
                        color = Color(0xFFFBBF24),
                    )
                    Text(
                        text = "ZERO-LOGIN ACCESS",
                        style = MonoDocketStyle,
                        color = civic.bannerInk.copy(alpha = 0.75f),
                    )
                }

                Text(
                    text = if (userLocation.isNational) {
                        "Law Enforcement Records & ICE Alerts Across All 50 States"
                    } else {
                        "${userLocation.displayLabel()} Accountability & Activity Brief"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = civic.bannerInk,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "$localOfficerCount",
                                style = MaterialTheme.typography.headlineSmall,
                                color = civic.bannerInk,
                            )
                            Text(
                                text = if (isNearbyZipFallback) "Closest Nearby LEOs" else "Matching LEO Dossiers",
                                style = MaterialTheme.typography.bodySmall,
                                color = civic.bannerInk.copy(alpha = 0.85f),
                            )
                        }
                    }

                    Surface(
                        onClick = onNavigateToIceTracker,
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFB91C1C).copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("hero_ice_alerts_card"),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "$localIceAlertsCount",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = civic.bannerInk,
                                )
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = if (userLocation.isNational) "Active ICE Alerts →" else "Local ICE Alerts →",
                                style = MaterialTheme.typography.bodySmall,
                                color = civic.bannerInk.copy(alpha = 0.9f),
                            )
                        }
                    }
                }

                if (userLocation.isNational && !locationPermissionDenied) {
                    OutlinedButton(
                        onClick = onRequestDetectLocation,
                        border = BorderStroke(1.dp, civic.bannerInk.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("hero_detect_location_btn"),
                    ) {
                        Icon(
                            Icons.Filled.MyLocation,
                            contentDescription = null,
                            tint = civic.bannerInk,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Detect Local City", color = civic.bannerInk)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfficerDossierCard(
    officer: OfficerProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    proximityBadge: String? = null,
) {
    val civic = LocalCivicColors.current
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("officer_card_${officer.id}"),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, civic.hairline),
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BadgeNumberPlate(badgeNumber = officer.badgeNumber)
                EmploymentStatusBadge(status = officer.employmentStatus)
            }

            if (!proximityBadge.isNullOrBlank()) {
                StatusPill(
                    text = proximityBadge,
                    inkColor = civic.docketCobalt,
                    containerColor = civic.docketCobaltSurface,
                    icon = Icons.Filled.NearMe,
                    modifier = Modifier.testTag("proximity_badge_${officer.id}"),
                )
            }

            officer.highestVerificationStatus?.let { topVerification ->
                EvidentiaryStatusBadge(
                    status = topVerification,
                    showSubtitleTag = false,
                    modifier = Modifier.testTag("officer_verification_${officer.id}"),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = officer.fullName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = officer.department,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val zipSuffix = if (officer.zipCode.isNotBlank()) " ${officer.zipCode}" else ""
                Text(
                    text = "${officer.city}, ${officer.stateCode}$zipSuffix · ${officer.rank}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (officer.hasLautenbergProhibition) {
                LautenbergProhibitionBadge(
                    compact = true,
                    modifier = Modifier.testTag("officer_lautenberg_${officer.id}"),
                )
            }

            if (officer.primaryDvChargeDetail.isNotBlank()) {
                Text(
                    text = "DV / PFA: ${officer.primaryDvChargeDetail}",
                    style = MaterialTheme.typography.bodySmall,
                    color = civic.alertInk,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                officer.categories.forEach { category ->
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = category.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = civic.hairline.copy(alpha = 0.7f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (officer.verifiedRecordCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                Icons.Filled.Verified,
                                contentDescription = stringResource(R.string.cd_verified_badge),
                                tint = civic.verifiedInk,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "${officer.verifiedRecordCount} Official",
                                style = MaterialTheme.typography.labelMedium,
                                color = civic.verifiedInk,
                            )
                        }
                    }
                    if (officer.databaseIndexCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                Icons.Filled.Storage,
                                contentDescription = stringResource(R.string.cd_database_badge),
                                tint = civic.databaseInk,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "${officer.databaseIndexCount} DB",
                                style = MaterialTheme.typography.labelMedium,
                                color = civic.databaseInk,
                            )
                        }
                    }
                    if (officer.communityLinkCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                Icons.Filled.Groups,
                                contentDescription = stringResource(R.string.cd_community_badge),
                                tint = civic.communityInk,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "${officer.communityLinkCount} Community",
                                style = MaterialTheme.typography.labelMedium,
                                color = civic.communityInk,
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${officer.incidents.size} log${if (officer.incidents.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = civic.docketCobalt,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = civic.docketCobalt,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
