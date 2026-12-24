package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EvidentiaryStatus
import com.example.data.model.IceDivision
import com.example.data.model.IceMisconductCategory
import com.example.data.model.IceMisconductRecord
import com.example.data.model.SourceOrigin
import com.example.data.model.UserLocation
import com.example.data.repository.CivicRepository
import com.example.ui.components.CivicEmptyStateCard
import com.example.ui.components.CivicSearchField
import com.example.ui.components.EvidentiaryStatusBadge
import com.example.ui.components.SourceLinkCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalCivicColors
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.MonoDocketStyle
import com.example.ui.viewmodel.IceMisconductFilterState

private val ICE_OIG_KEYWORDS = listOf(
    "ICE misconduct",
    "ICE detention abuse",
    "DHS OIG inspection",
    "ICE wrongful detention",
    "ICE excessive force",
    "ICE medical neglect",
)

private val ICE_SCOPE_CHIPS = listOf(
    null to "All Scopes",
    "NATIONAL" to "National",
    "ME" to "ME",
    "CA" to "CA",
    "TX" to "TX",
    "FL" to "FL",
    "NJ" to "NJ",
    "GA" to "GA",
    "AZ" to "AZ",
)

fun LazyListScope.iceMisconductDossiersItems(
    records: List<IceMisconductRecord>,
    filters: IceMisconductFilterState,
    userLocation: UserLocation,
    isCloudSignedIn: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectDivision: (IceDivision?) -> Unit,
    onSelectCategory: (IceMisconductCategory?) -> Unit,
    onSelectVerification: (EvidentiaryStatus?) -> Unit,
    onSelectState: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onSubmitMisconduct: (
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
    ) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    item(key = "ice_misconduct_filters") {
        val civic = LocalCivicColors.current
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CivicSearchField(
                value = filters.searchQuery,
                onValueChange = onSearchChange,
                placeholder = "Search ICE OIG reports, dockets, facilities, divisions…",
                modifier = Modifier.testTag("ice_misconduct_search"),
                clearButtonTag = "ice_misconduct_search_clear",
            )

            Text("DIVISION", style = MonoDocketStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(IceDivision.entries) { div ->
                    FilterChip(
                        selected = filters.selectedDivision == div,
                        onClick = { onSelectDivision(div) },
                        label = { Text(div.label) },
                        modifier = Modifier.testTag("ice_div_${div.name.lowercase()}"),
                    )
                }
            }

            Text("MISCONDUCT / OVERSIGHT CATEGORY", style = MonoDocketStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(IceMisconductCategory.entries) { cat ->
                    FilterChip(
                        selected = filters.selectedCategory == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat.shortLabel) },
                        modifier = Modifier.testTag("ice_cat_${cat.name.lowercase()}"),
                    )
                }
            }

            Text("VERIFICATION TIER", style = MonoDocketStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(EvidentiaryStatus.entries) { tier ->
                    FilterChip(
                        selected = filters.selectedVerification == tier,
                        onClick = { onSelectVerification(tier) },
                        label = { Text(tier.label) },
                        modifier = Modifier.testTag("ice_ver_${tier.name.lowercase()}"),
                    )
                }
            }

            Text("STATE / NATIONAL SCOPE", style = MonoDocketStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val localCode = userLocation.stateCode?.uppercase()
                val dynamicScopes = buildList {
                    addAll(ICE_SCOPE_CHIPS)
                    if (!localCode.isNullOrBlank() && none { it.first == localCode }) {
                        add(1, localCode to "$localCode (Local)")
                    }
                }
                items(dynamicScopes) { (code, label) ->
                    FilterChip(
                        selected = filters.selectedStateCode == code,
                        onClick = { onSelectState(code) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("ice_scope_${code ?: "all"}"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${records.size} OVERSIGHT DOSSIER${if (records.size == 1) "" else "S"}",
                    style = MonoDocketStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val hasActiveFilter = filters.searchQuery.isNotBlank() ||
                    filters.selectedDivision != null ||
                    filters.selectedCategory != null ||
                    filters.selectedVerification != null ||
                    filters.selectedStateCode != null
                if (hasActiveFilter) {
                    Text(
                        text = "Clear Filters",
                        style = MaterialTheme.typography.labelLarge,
                        color = civic.docketCobalt,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onClearFilters)
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                            .testTag("ice_misconduct_clear_filters"),
                    )
                }
            }
        }
    }

    item(key = "ice_misconduct_inline_submit") {
        IceMisconductInlineSubmissionCard(
            prefillState = userLocation.stateCode ?: "NATIONAL",
            isCloudSignedIn = isCloudSignedIn,
            onSubmit = onSubmitMisconduct,
        )
    }

    if (records.isEmpty()) {
        item(key = "ice_misconduct_empty") {
            CivicEmptyStateCard(
                title = "No matching ICE oversight dossiers",
                body = "Broaden your division, category, or verification filter, or submit a new DHS OIG, court docket, or investigative news record above.",
                icon = Icons.Filled.Policy,
                secondaryActionLabel = "Reset Filters",
                onSecondaryAction = onClearFilters,
            )
        }
    } else {
        items(records, key = { it.id }) { record ->
            IceMisconductDossierCard(
                record = record,
                onOpenUrl = onOpenUrl,
            )
        }
    }
}

@Composable
private fun IceMisconductInlineSubmissionCard(
    prefillState: String,
    isCloudSignedIn: Boolean,
    onSubmit: (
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
    ) -> Unit,
) {
    val civic = LocalCivicColors.current
    var expanded by remember { mutableStateOf(false) }

    var division by remember { mutableStateOf(IceDivision.ICE_ERO) }
    var category by remember { mutableStateOf(IceMisconductCategory.DETENTION_ABUSE_MEDICAL_NEGLECT) }
    var title by remember { mutableStateOf("") }
    var facilityOrLocation by remember { mutableStateOf("") }
    var stateCode by remember { mutableStateOf(prefillState) }
    var docketOrOigNumber by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(CivicRepository.formatIsoToday()) }
    var verificationStatus by remember { mutableStateOf(EvidentiaryStatus.VERIFIED_NEWS_ACCUSATION) }
    var summary by remember { mutableStateOf("") }
    var sourceOrigin by remember { mutableStateOf(SourceOrigin.OFFICIAL_PUBLIC_RECORD) }
    var sourceTitle by remember { mutableStateOf("") }
    var sourcePublisher by remember { mutableStateOf("") }
    var sourceUrl by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ice_misconduct_inline_form_card"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, civic.docketCobalt.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable { expanded = !expanded }
                    .testTag("ice_misconduct_toggle_form_btn"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = civic.docketCobalt,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = "Submit ICE Misconduct / OIG Dossier",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (isCloudSignedIn) {
                                "Saved offline & auto-synced to /users/{uid}/iceMisconduct"
                            } else {
                                "Zero-login local ledger entry (HTTPS citation required)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse form" else "Expand form",
                    tint = civic.docketCobalt,
                )
            }

            if (expanded) {
                HorizontalDivider(thickness = 1.dp, color = civic.hairline)

                Text("DIVISION", style = MonoDocketStyle, color = MaterialTheme.colorScheme.primary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(IceDivision.entries) { div ->
                        FilterChip(
                            selected = division == div,
                            onClick = { division = div },
                            label = { Text(div.label) },
                        )
                    }
                }

                Text("CATEGORY", style = MonoDocketStyle, color = MaterialTheme.colorScheme.primary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(IceMisconductCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortLabel) },
                        )
                    }
                }

                Text("EVIDENTIARY VERIFICATION TIER", style = MonoDocketStyle, color = MaterialTheme.colorScheme.primary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(EvidentiaryStatus.entries) { tier ->
                        FilterChip(
                            selected = verificationStatus == tier,
                            onClick = { verificationStatus = tier },
                            label = { Text(tier.label) },
                        )
                    }
                }
                EvidentiaryStatusBadge(status = verificationStatus, showSubtitleTag = true)

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Dossier Headline *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ice_misconduct_input_title"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = facilityOrLocation,
                        onValueChange = { facilityOrLocation = it },
                        label = { Text("Facility / Field Office") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f),
                    )
                    OutlinedTextField(
                        value = stateCode,
                        onValueChange = { stateCode = it.uppercase().take(8) },
                        label = { Text("State / NATIONAL") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = docketOrOigNumber,
                        onValueChange = { docketOrOigNumber = it },
                        label = { Text("OIG Report / Docket #") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f),
                    )
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it.take(10) },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Factual Summary *") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("ice_misconduct_input_summary"),
                )

                Text("HTTPS CITATION REFERENCE", style = MonoDocketStyle, color = MaterialTheme.colorScheme.primary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SourceOrigin.entries) { origin ->
                        FilterChip(
                            selected = sourceOrigin == origin,
                            onClick = { sourceOrigin = origin },
                            label = { Text(origin.shortLabel) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sourceTitle,
                        onValueChange = { sourceTitle = it },
                        label = { Text("Source Title") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = sourcePublisher,
                        onValueChange = { sourcePublisher = it },
                        label = { Text("Publisher (DHS OIG, AP…)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = sourceUrl,
                    onValueChange = { sourceUrl = it },
                    label = { Text("Citation URL (https://…) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth().testTag("ice_misconduct_input_url"),
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = civic.alertInk,
                    )
                }

                Button(
                    onClick = {
                        errorMessage = null
                        onSubmit(
                            division,
                            category,
                            title,
                            facilityOrLocation,
                            stateCode,
                            docketOrOigNumber,
                            date,
                            verificationStatus,
                            summary,
                            sourceOrigin,
                            sourceTitle,
                            sourcePublisher,
                            sourceUrl,
                            {
                                title = ""
                                facilityOrLocation = ""
                                docketOrOigNumber = ""
                                summary = ""
                                sourceTitle = ""
                                sourcePublisher = ""
                                sourceUrl = ""
                                expanded = false
                            },
                            { err -> errorMessage = err },
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ice_misconduct_submit_btn"),
                ) {
                    Text("Save ICE Oversight Dossier")
                }
            }
        }
    }
}

@Composable
private fun IceMisconductDossierCard(
    record: IceMisconductRecord,
    onOpenUrl: (String) -> Unit,
) {
    val civic = LocalCivicColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ice_misconduct_card_${record.id}"),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, civic.hairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(
                    text = record.division.label,
                    inkColor = civic.docketCobalt,
                    containerColor = civic.docketCobaltSurface,
                    icon = Icons.Filled.Policy,
                )
                StatusPill(
                    text = record.stateCode,
                    inkColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    icon = Icons.Filled.Public,
                )
            }

            Text(
                text = record.category.label.uppercase(),
                style = MonoDocketStyle,
                color = MaterialTheme.colorScheme.primary,
            )

            EvidentiaryStatusBadge(
                status = record.verificationStatus,
                showSubtitleTag = true,
                modifier = Modifier.testTag("ice_misconduct_verif_${record.id}"),
            )

            Text(
                text = record.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Text(
                text = record.facilityOrLocation,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Filled.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = record.date,
                        style = MonoDocketStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (record.docketOrOigNumber.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Filled.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = record.docketOrOigNumber,
                            style = MonoBadgeStyle,
                            color = civic.docketCobalt,
                        )
                    }
                }
            }

            Text(
                text = record.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (record.sourceLinks.isNotEmpty()) {
                HorizontalDivider(thickness = 1.dp, color = civic.hairline.copy(alpha = 0.7f))
                Text(
                    text = "VERIFIED HTTPS REFERENCE LINKS (${record.sourceLinks.size})",
                    style = MonoDocketStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                record.sourceLinks.forEach { link ->
                    SourceLinkCard(
                        origin = link.sourceOriginEnum,
                        title = link.title,
                        publisher = link.publisher,
                        publishedDate = link.publishedDate.ifBlank { record.date },
                        url = link.url,
                        isCommunitySubmitted = record.isCommunitySubmitted,
                        onOpenUrl = onOpenUrl,
                    )
                }
            }
        }
    }
}

fun LazyListScope.iceOigAndNewsLookupItems(
    userLocation: UserLocation,
    onOpenUrl: (String) -> Unit,
) {
    item(key = "ice_oig_lookup_panel") {
        IceOigNewsLookupPanel(
            userLocation = userLocation,
            onOpenUrl = onOpenUrl,
        )
    }
}

@Composable
private fun IceOigNewsLookupPanel(
    userLocation: UserLocation,
    onOpenUrl: (String) -> Unit,
) {
    val civic = LocalCivicColors.current
    var selectedPreset by remember { mutableStateOf(ICE_OIG_KEYWORDS.first()) }
    var customQuery by remember { mutableStateOf("") }
    val activeQuery = customQuery.trim().ifBlank { selectedPreset }
    val stateSuffix = userLocation.stateCode?.let { " $it" }.orEmpty()
    val fullQuery = "$activeQuery$stateSuffix".trim()
    val encoded = Uri.encode(fullQuery)
    val encodedCore = Uri.encode(activeQuery)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ice_oig_lookup_panel"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, civic.docketCobalt.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.TravelExplore,
                    contentDescription = null,
                    tint = civic.docketCobalt,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text(
                        text = "DHS OIG, FOIA & INVESTIGATIVE NEWS LOOKUP",
                        style = MonoDocketStyle,
                        color = civic.docketCobalt,
                    )
                    Text(
                        text = "Select a federal oversight preset to update live outbound HTTPS search links across OIG, CRCL, RECAP, FOIA, and press archives.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            CivicSearchField(
                value = customQuery,
                onValueChange = { customQuery = it },
                placeholder = "Optional custom facility, agent, or keyword…",
                modifier = Modifier.testTag("ice_oig_custom_query"),
                clearButtonTag = "ice_oig_clear_query",
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(ICE_OIG_KEYWORDS) { kw ->
                    FilterChip(
                        selected = customQuery.isBlank() && selectedPreset == kw,
                        onClick = {
                            customQuery = ""
                            selectedPreset = kw
                        },
                        label = { Text(kw) },
                        modifier = Modifier.testTag("ice_preset_${kw.lowercase().replace(" ", "_")}"),
                    )
                }
            }

            Text(
                text = "ACTIVE QUERY: \"$fullQuery\"",
                style = MonoBadgeStyle,
                color = civic.docketCobalt,
            )

            HorizontalDivider(thickness = 1.dp, color = civic.hairline.copy(alpha = 0.7f))

            OigOutboundLinkRow(
                icon = Icons.Filled.AccountBalance,
                tint = civic.verifiedInk,
                badge = "FEDERAL INSPECTOR GENERAL",
                title = "DHS OIG Reports & Inspections",
                subtitle = "Search DHS OIG audit reports & detention alerts for \"$activeQuery\"",
                onClick = { onOpenUrl("https://www.oig.dhs.gov/search?search_api_fulltext=$encodedCore") },
                testTag = "oig_link_dhs_oig",
            )
            OigOutboundLinkRow(
                icon = Icons.Filled.Policy,
                tint = civic.verifiedInk,
                badge = "CIVIL RIGHTS OVERSIGHT",
                title = "DHS CRCL (Civil Rights & Civil Liberties)",
                subtitle = "Formal DHS CRCL memoranda, detention complaints & compliance reviews",
                onClick = { onOpenUrl("https://www.dhs.gov/office-civil-rights-and-civil-liberties") },
                testTag = "oig_link_dhs_crcl",
            )
            OigOutboundLinkRow(
                icon = Icons.Filled.Description,
                tint = civic.docketCobalt,
                badge = "OFFICIAL FOIA RELEASES",
                title = "ICE FOIA Electronic Reading Room",
                subtitle = "Released ICE inspection logs, death reviews, and enforcement directives",
                onClick = { onOpenUrl("https://www.ice.gov/foia/library") },
                testTag = "oig_link_ice_foia",
            )
            OigOutboundLinkRow(
                icon = Icons.Filled.Gavel,
                tint = civic.docketCobalt,
                badge = "FEDERAL COURT DOCKETS",
                title = "CourtListener RECAP: \"$fullQuery\"",
                subtitle = "Federal civil rights, FTCA, habeas, and criminal docket filings",
                onClick = { onOpenUrl("https://www.courtlistener.com/?q=$encoded") },
                testTag = "oig_link_courtlistener",
            )
            OigOutboundLinkRow(
                icon = Icons.Filled.Storage,
                tint = civic.databaseInk,
                badge = "UNIVERSITY DATA ARCHIVE",
                title = "TRAC Immigration (Syracuse University)",
                subtitle = "Facility-level detention populations, transfers, and court outcomes",
                onClick = { onOpenUrl("https://trac.syr.edu/immigration/") },
                testTag = "oig_link_trac",
            )
            OigOutboundLinkRow(
                icon = Icons.Filled.Description,
                tint = civic.communityInk,
                badge = "CROWDSOURCED FOIA ARCHIVE",
                title = "MuckRock FOIA: \"$fullQuery\"",
                subtitle = "Publicly released federal and local ICE correspondence & contracts",
                onClick = { onOpenUrl("https://www.muckrock.com/search/?q=$encoded") },
                testTag = "oig_link_muckrock",
            )
            OigOutboundLinkRow(
                icon = Icons.Filled.Newspaper,
                tint = civic.docketCobalt,
                badge = "LIVE NEWS AGGREGATOR",
                title = "Google News: \"$fullQuery\"",
                subtitle = "Breaking local & national reporting on ICE oversight and incidents",
                onClick = { onOpenUrl("https://news.google.com/search?q=$encoded") },
                testTag = "oig_link_google_news",
            )
            OigOutboundLinkRow(
                icon = Icons.Filled.Newspaper,
                tint = civic.alertInk,
                badge = "INVESTIGATIVE JOURNALISM",
                title = "ProPublica: \"$activeQuery\"",
                subtitle = "In-depth federal immigration enforcement and detention investigations",
                onClick = { onOpenUrl("https://www.propublica.org/search?q=$encodedCore") },
                testTag = "oig_link_propublica",
            )
            OigOutboundLinkRow(
                icon = Icons.Filled.Newspaper,
                tint = civic.verifiedInk,
                badge = "WIRE SERVICE ARCHIVE",
                title = "AP News: \"$fullQuery\"",
                subtitle = "Associated Press federal enforcement, OIG, and court reporting",
                onClick = { onOpenUrl("https://apnews.com/search?q=$encoded") },
                testTag = "oig_link_ap_news",
            )
        }
    }
}

@Composable
private fun OigOutboundLinkRow(
    icon: ImageVector,
    tint: Color,
    badge: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val civic = LocalCivicColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, civic.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = badge, style = MonoDocketStyle, color = tint)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = "Open external source",
                tint = civic.docketCobalt,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
