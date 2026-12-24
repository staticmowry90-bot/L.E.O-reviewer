package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.catalog.UsStateInfo
import com.example.data.catalog.UsStatesCatalog
import com.example.data.location.NearbyOfficerMatch
import com.example.data.location.ZipProximity
import com.example.data.model.CaseStatus
import com.example.data.model.DateRangeFilter
import com.example.data.model.EvidentiaryStatus
import com.example.data.model.IncidentCategory
import com.example.data.model.OfficerProfile
import com.example.ui.components.CivicEmptyStateCard
import com.example.ui.components.CivicSearchField
import com.example.ui.components.ExpandedStateRecordsSearchCard
import com.example.ui.components.openExternalUrl
import com.example.ui.theme.LocalCivicColors
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.MonoDocketStyle
import com.example.ui.viewmodel.StateDatabaseFilterState

@Composable
fun StateDatabaseScreen(
    allOfficers: List<OfficerProfile>,
    filteredOfficers: List<OfficerProfile>,
    nearbyZipFallback: List<NearbyOfficerMatch>,
    filters: StateDatabaseFilterState,
    onSelectState: (String?) -> Unit,
    onToggleNeighboringStates: (Boolean) -> Unit,
    onDepartmentQueryChange: (String) -> Unit,
    onSelectCategory: (IncidentCategory?) -> Unit,
    onSelectStatus: (CaseStatus?) -> Unit,
    onSelectVerification: (EvidentiaryStatus?) -> Unit,
    onSelectDateRange: (DateRangeFilter) -> Unit,
    onClearFilters: () -> Unit,
    onSelectOfficer: (String) -> Unit,
    onSubmitForState: (String?) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val civic = LocalCivicColors.current
    var showMapMode by remember { mutableStateOf(true) }
    var showPortalsForPopulatedState by remember { mutableStateOf(false) }

    val countsByState = remember(allOfficers) {
        allOfficers.groupingBy { it.stateCode.uppercase() }.eachCount()
    }
    val indexedJurisdictionsCount = remember(countsByState) { countsByState.size }

    val selectedStateInfo = remember(filters.selectedStateCode) {
        filters.selectedStateCode?.let { UsStatesCatalog.byCode[it.uppercase()] }
    }
    val selectedStateLocalCount = remember(selectedStateInfo, countsByState) {
        selectedStateInfo?.let { countsByState[it.code] ?: 0 } ?: 0
    }
    val neighborRecordCount = remember(selectedStateInfo, countsByState) {
        selectedStateInfo?.neighborStates?.sumOf { code -> countsByState[code] ?: 0 } ?: 0
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
                .testTag("state_database_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "50-State Public Index",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "$indexedJurisdictionsCount / 51 jurisdictions locally indexed · External POST & court search for all 50 states + DC",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("state_view_mode_toggle"),
                    ) {
                        SegmentedButton(
                            selected = showMapMode,
                            onClick = { showMapMode = true },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = {
                                Icon(Icons.Filled.GridView, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                        ) {
                            Text("Interactive U.S. Map")
                        }
                        SegmentedButton(
                            selected = !showMapMode,
                            onClick = { showMapMode = false },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = {
                                Icon(Icons.Filled.List, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                        ) {
                            Text("All 50 States Index")
                        }
                    }
                }
            }

            item(key = "map_or_index") {
                if (showMapMode) {
                    UsTileCartogramCard(
                        countsByState = countsByState,
                        selectedStateCode = filters.selectedStateCode,
                        onSelectState = { code ->
                            showPortalsForPopulatedState = false
                            onSelectState(code)
                        },
                    )
                } else {
                    AllStatesDirectoryGridCard(
                        countsByState = countsByState,
                        selectedStateCode = filters.selectedStateCode,
                        onSelectState = { code ->
                            showPortalsForPopulatedState = false
                            onSelectState(code)
                        },
                    )
                }
            }

            if (selectedStateInfo != null) {
                item(key = "selected_state_banner") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${selectedStateInfo.name} (${selectedStateInfo.code})" +
                                        if (filters.includeNeighboringStates) " + Neighbors" else "",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "Municipalities: ${selectedStateInfo.majorCities.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (selectedStateLocalCount > 2) {
                                Text(
                                    text = if (showPortalsForPopulatedState) "Hide Lookup" else "Live Lookup",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = civic.docketCobalt,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { showPortalsForPopulatedState = !showPortalsForPopulatedState }
                                        .padding(horizontal = 6.dp, vertical = 6.dp)
                                        .testTag("toggle_state_portals"),
                                )
                            }
                            IconButton(
                                onClick = { onSelectState(null) },
                                modifier = Modifier.testTag("clear_selected_state"),
                            ) {
                                Icon(
                                    Icons.Filled.Clear,
                                    contentDescription = "Clear selected state",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }

                // Auto-display Public Record Discovery & Live Lookup when a state has low/zero local records (<= 2) or when toggled
                if (selectedStateLocalCount <= 2 || showPortalsForPopulatedState) {
                    item(key = "expanded_state_portals") {
                        ExpandedStateRecordsSearchCard(
                            stateInfo = selectedStateInfo,
                            searchQuery = filters.departmentQuery,
                            hasNoLocalRecords = selectedStateLocalCount == 0,
                            cityFilter = selectedStateInfo.primaryCity,
                            includeNeighboringStates = filters.includeNeighboringStates,
                            neighborRecordCount = neighborRecordCount,
                            onToggleNeighboringStates = onToggleNeighboringStates,
                            onOpenUrl = { url -> openExternalUrl(context, url, onShowMessage) },
                            onSubmitForState = { onSubmitForState(selectedStateInfo.code) },
                        )
                    }
                }
            }

            item(key = "facets") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, civic.hairline),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "FILTER BY DEPARTMENT, CATEGORY, DATE & STATUS",
                                style = MonoDocketStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (filters != StateDatabaseFilterState()) {
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = civic.docketCobalt,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable(onClick = onClearFilters)
                                        .padding(horizontal = 4.dp, vertical = 6.dp)
                                        .testTag("state_db_reset_filters"),
                                )
                            }
                        }

                        CivicSearchField(
                            value = filters.departmentQuery,
                            onValueChange = onDepartmentQueryChange,
                            placeholder = "Filter by department, state, city, officer, or badge…",
                            modifier = Modifier.testTag("state_dept_search_input"),
                            containerColor = MaterialTheme.colorScheme.background,
                        )

                        Text(
                            text = "Incident Category",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(IncidentCategory.entries) { cat ->
                                FilterChip(
                                    selected = filters.selectedCategory == cat,
                                    onClick = { onSelectCategory(cat) },
                                    label = { Text(cat.shortLabel) },
                                    modifier = Modifier.testTag("state_cat_${cat.name.lowercase()}"),
                                )
                            }
                        }

                        Text(
                            text = "Case Status",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(CaseStatus.entries) { status ->
                                FilterChip(
                                    selected = filters.selectedStatus == status,
                                    onClick = { onSelectStatus(status) },
                                    label = { Text(status.label) },
                                    modifier = Modifier.testTag("state_status_${status.name.lowercase()}"),
                                )
                            }
                        }

                        Text(
                            text = "Verification Standard",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(EvidentiaryStatus.entries) { tier ->
                                FilterChip(
                                    selected = filters.selectedVerification == tier,
                                    onClick = { onSelectVerification(tier) },
                                    label = { Text(tier.label) },
                                    modifier = Modifier.testTag("state_verif_${tier.name.lowercase()}"),
                                )
                            }
                        }

                        Text(
                            text = "Incident Year",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(DateRangeFilter.entries) { range ->
                                FilterChip(
                                    selected = filters.dateRange == range,
                                    onClick = { onSelectDateRange(range) },
                                    label = { Text(range.label) },
                                    modifier = Modifier.testTag("state_date_${range.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "results_count") {
                Text(
                    text = when {
                        filteredOfficers.isEmpty() && nearbyZipFallback.isNotEmpty() ->
                            "CLOSEST NEARBY ZIP MATCHES: ${nearbyZipFallback.size}"
                        selectedStateInfo != null && filters.includeNeighboringStates ->
                            "REGIONAL MATCHES (${selectedStateInfo.code} + NEIGHBORS): ${filteredOfficers.size}"
                        else ->
                            "MATCHING RECORDS: ${filteredOfficers.size}"
                    },
                    style = MonoDocketStyle,
                    color = if (filteredOfficers.isEmpty() && nearbyZipFallback.isNotEmpty()) {
                        civic.docketCobalt
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            if (filteredOfficers.isEmpty() && nearbyZipFallback.isNotEmpty()) {
                val queryZip = ZipProximity.extractFiveDigitZip(filters.departmentQuery)
                val originLabel = when {
                    queryZip != null -> {
                        val zipState = UsStatesCatalog.findByZipOrNearest(queryZip)
                        if (zipState != null) "ZIP $queryZip (${zipState.code})" else "ZIP $queryZip"
                    }
                    selectedStateInfo != null -> "${selectedStateInfo.name} (${selectedStateInfo.code})"
                    else -> "this area"
                }
                val firstNearby = nearbyZipFallback.first().officer
                item(key = "state_nearby_zip_banner") {
                    NearbyZipFallbackBanner(
                        originLabel = originLabel,
                        nearbyCount = nearbyZipFallback.size,
                        closestZip = firstNearby.zipCode,
                        closestLocation = "${firstNearby.city}, ${firstNearby.stateCode}",
                        showAllStatesAction = filters.selectedStateCode != null || filters.departmentQuery.isNotBlank(),
                        onViewAllStates = onClearFilters,
                        onSubmitForArea = {
                            val zipState = queryZip?.let { UsStatesCatalog.findByZipOrNearest(it)?.code }
                            onSubmitForState(filters.selectedStateCode ?: zipState)
                        },
                    )
                }

                items(nearbyZipFallback, key = { "state_nearby_${it.officer.id}" }) { match ->
                    OfficerDossierCard(
                        officer = match.officer,
                        proximityBadge = match.proximityBadge,
                        onClick = { onSelectOfficer(match.officer.id) },
                    )
                }
            } else if (filteredOfficers.isEmpty()) {
                item(key = "empty_state_results") {
                    CivicEmptyStateCard(
                        title = if (selectedStateInfo != null && selectedStateLocalCount > 0) {
                            "No ${selectedStateInfo.name} records match your active filters"
                        } else if (selectedStateInfo != null) {
                            "0 local dossiers indexed in ${selectedStateInfo.name}"
                        } else {
                            "No records match the current filters"
                        },
                        body = if (selectedStateInfo != null && selectedStateLocalCount == 0) {
                            "Use the expanded ${selectedStateInfo.name} POST, Court Docket, FOIA, or Neighboring States search panel above, or contribute a verified public link directly."
                        } else {
                            "Try clearing category, status, or year filters, or submit a new verified public record link for this jurisdiction."
                        },
                        secondaryActionLabel = "Clear Filters",
                        onSecondaryAction = onClearFilters,
                        primaryActionLabel = "Submit for ${filters.selectedStateCode ?: "State"}",
                        onPrimaryAction = { onSubmitForState(filters.selectedStateCode) },
                        primaryActionTag = "state_empty_submit_btn",
                    )
                }
            } else {
                items(filteredOfficers, key = { it.id }) { officer ->
                    OfficerDossierCard(
                        officer = officer,
                        onClick = { onSelectOfficer(officer.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun UsTileCartogramCard(
    countsByState: Map<String, Int>,
    selectedStateCode: String?,
    onSelectState: (String?) -> Unit,
) {
    val civic = LocalCivicColors.current
    val gridLookup = remember {
        UsStatesCatalog.allStates.associateBy { it.gridRow to it.gridCol }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, civic.hairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "U.S. STATE CARTOGRAM · TAP ANY STATE",
                    style = MonoDocketStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Scroll ↔",
                    style = MonoDocketStyle,
                    color = civic.docketCobalt,
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val tileSize = ((maxWidth - 40.dp) / 11).coerceAtLeast(48.dp)
                val scrollState = rememberScrollState()

                Column(
                    modifier = Modifier
                        .horizontalScroll(scrollState)
                        .testTag("us_state_cartogram"),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (row in 0..7) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (col in 0..10) {
                                val state = gridLookup[row to col]
                                if (state == null) {
                                    Spacer(modifier = Modifier.size(tileSize))
                                } else {
                                    val count = countsByState[state.code] ?: 0
                                    val isSelected = selectedStateCode.equals(state.code, ignoreCase = true)
                                    val tileBg = when {
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        count >= 2 -> civic.docketCobalt.copy(alpha = 0.22f)
                                        count == 1 -> civic.docketCobalt.copy(alpha = 0.11f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    }
                                    val tileTextColor = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        count > 0 -> MaterialTheme.colorScheme.onSurface
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    val tileBorder = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else if (count > 0) {
                                        civic.docketCobalt.copy(alpha = 0.45f)
                                    } else {
                                        civic.hairline
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(tileSize)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(tileBg)
                                            .border(1.dp, tileBorder, RoundedCornerShape(6.dp))
                                            .clickable { onSelectState(state.code) }
                                            .semantics {
                                                contentDescription = "${state.name}, $count indexed records"
                                            }
                                            .testTag("state_tile_${state.code}"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            Text(
                                                text = state.code,
                                                style = MonoBadgeStyle,
                                                color = tileTextColor,
                                            )
                                            Text(
                                                text = if (count > 0) "$count" else "EXT",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                                } else if (count > 0) {
                                                    civic.docketCobalt
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                                },
                                                fontWeight = if (count > 0) FontWeight.Bold else FontWeight.Normal,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = civic.hairline.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendSwatch(color = MaterialTheme.colorScheme.surfaceVariant, label = "EXT: Official Portal Search")
                LegendSwatch(color = civic.docketCobalt.copy(alpha = 0.2f), label = "Local Dossiers")
                LegendSwatch(color = MaterialTheme.colorScheme.primary, label = "Selected")
            }
        }
    }
}

@Composable
private fun LegendSwatch(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(11.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AllStatesDirectoryGridCard(
    countsByState: Map<String, Int>,
    selectedStateCode: String?,
    onSelectState: (String?) -> Unit,
) {
    val civic = LocalCivicColors.current
    var stateFilterText by remember { mutableStateOf("") }
    val matchingStates = remember(stateFilterText) {
        val q = stateFilterText.trim().lowercase()
        if (q.isEmpty()) UsStatesCatalog.sortedByName
        else UsStatesCatalog.sortedByName.filter {
            it.name.lowercase().contains(q) || it.code.lowercase().contains(q) ||
                it.majorCities.any { c -> c.lowercase().contains(q) }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, civic.hairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CivicSearchField(
                value = stateFilterText,
                onValueChange = { stateFilterText = it },
                placeholder = "Jump to any of the 50 states or DC…",
                containerColor = MaterialTheme.colorScheme.background,
            )

            val chunked = remember(matchingStates) { matchingStates.chunked(2) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                chunked.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { state: UsStateInfo ->
                            val count = countsByState[state.code] ?: 0
                            val isSelected = selectedStateCode.equals(state.code, ignoreCase = true)
                            Surface(
                                onClick = { onSelectState(state.code) },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.background,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else civic.hairline,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = state.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = if (count > 0) {
                                                "${state.code} · $count dossier${if (count == 1) "" else "s"}"
                                            } else {
                                                "${state.code} · Search POST / Courts"
                                            },
                                            style = MonoDocketStyle,
                                            color = if (count > 0) civic.docketCobalt
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
