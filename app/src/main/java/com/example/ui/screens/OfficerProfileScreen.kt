package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.IncidentCategory
import com.example.data.model.IncidentRecord
import com.example.data.model.OfficerProfile
import com.example.data.model.SourceOrigin
import com.example.ui.components.BadgeNumberPlate
import com.example.ui.components.CaseStatusBadge
import com.example.ui.components.DomesticViolenceDetailCallout
import com.example.ui.components.EmploymentStatusBadge
import com.example.ui.components.EvidentiaryStatusBadge
import com.example.ui.components.LautenbergProhibitionBadge
import com.example.ui.components.SourceLinkCard
import com.example.ui.components.openExternalUrl
import com.example.ui.theme.LocalCivicColors
import com.example.ui.theme.MonoDocketStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfficerProfileScreen(
    officer: OfficerProfile?,
    onBack: () -> Unit,
    onAttachSourceToIncident: (incidentId: String, incidentTitle: String) -> Unit,
    onSubmitNewIncidentForOfficer: (officerId: String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val civic = LocalCivicColors.current
    var selectedCategory by remember { mutableStateOf<IncidentCategory?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("profile_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = officer?.fullName ?: "Officer Dossier",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (officer != null) {
                                Text(
                                    text = "${officer.department} · ${officer.stateCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                )
                HorizontalDivider(thickness = 1.dp, color = civic.hairline)
            }
        },
    ) { innerPadding ->
        if (officer == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Loading officer dossier…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Scaffold
        }

        val displayedIncidents = remember(officer.incidents, selectedCategory) {
            if (selectedCategory == null) officer.incidents
            else officer.incidents.filter { it.category == selectedCategory }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .testTag("officer_profile_scroll"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "dossier_header") {
                    OfficerHeaderDossierCard(
                        officer = officer,
                        onAddIncident = { onSubmitNewIncidentForOfficer(officer.id) },
                    )
                }

                item(key = "category_tabs") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "CATEGORIZED INCIDENT LOGS (${officer.incidents.size})",
                            style = MonoDocketStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedCategory == null,
                                    onClick = { selectedCategory = null },
                                    label = { Text("All (${officer.incidents.size})") },
                                    modifier = Modifier.testTag("profile_cat_all"),
                                )
                            }
                            items(IncidentCategory.entries) { category ->
                                val count = officer.incidents.count { it.category == category }
                                FilterChip(
                                    selected = selectedCategory == category,
                                    onClick = {
                                        selectedCategory = if (selectedCategory == category) null else category
                                    },
                                    label = { Text("${category.shortLabel} ($count)") },
                                    modifier = Modifier.testTag("profile_cat_${category.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }

                if (displayedIncidents.isEmpty()) {
                    item(key = "empty_category") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, civic.hairline),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "No logged incidents under ${selectedCategory?.label ?: "this category"}",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Have a public court docket, FOIA document, or media report for this category? Contribute a reference link without creating an account.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(
                                    onClick = { onSubmitNewIncidentForOfficer(officer.id) },
                                    modifier = Modifier.testTag("profile_empty_submit_btn"),
                                ) {
                                    Icon(Icons.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Submit Incident / Source Link")
                                }
                            }
                        }
                    }
                } else {
                    items(displayedIncidents, key = { it.id }) { incident ->
                        IncidentLogCard(
                            incident = incident,
                            onAttachSource = { onAttachSourceToIncident(incident.id, incident.title) },
                            onOpenUrl = { url -> openExternalUrl(context, url, onShowMessage) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfficerHeaderDossierCard(
    officer: OfficerProfile,
    onAddIncident: () -> Unit,
) {
    val civic = LocalCivicColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, civic.hairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BadgeNumberPlate(badgeNumber = officer.badgeNumber)
                EmploymentStatusBadge(status = officer.employmentStatus)
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = officer.fullName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = officer.department,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${officer.city}, ${officer.stateCode} ${officer.zipCode} · ${officer.rank}" +
                        if (officer.yearsOfService > 0) " · ${officer.yearsOfService} yrs recorded service" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            officer.highestVerificationStatus?.let { topVerification ->
                EvidentiaryStatusBadge(
                    status = topVerification,
                    showSubtitleTag = false,
                    modifier = Modifier.testTag("profile_top_verification_badge"),
                )
            }

            if (officer.hasLautenbergProhibition) {
                LautenbergProhibitionBadge(
                    compact = false,
                    modifier = Modifier.testTag("profile_lautenberg_badge"),
                )
            }

            HorizontalDivider(thickness = 1.dp, color = civic.hairline)

            // 3-tier Provenance Metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProvenanceMetricTile(
                    count = officer.verifiedRecordCount,
                    label = "Court / FOIA",
                    ink = civic.verifiedInk,
                    bg = civic.verifiedSurface,
                    icon = Icons.Filled.Verified,
                    modifier = Modifier.weight(1f),
                )
                ProvenanceMetricTile(
                    count = officer.databaseIndexCount,
                    label = "DB Indexes",
                    ink = civic.databaseInk,
                    bg = civic.databaseSurface,
                    icon = Icons.Filled.Storage,
                    modifier = Modifier.weight(1f),
                )
                ProvenanceMetricTile(
                    count = officer.communityLinkCount,
                    label = "Community",
                    ink = civic.communityInk,
                    bg = civic.communitySurface,
                    icon = Icons.Filled.Groups,
                    modifier = Modifier.weight(1f),
                )
            }

            Button(
                onClick = onAddIncident,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_submit_record_button"),
            ) {
                Icon(Icons.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_submit_record))
            }
        }
    }
}

@Composable
private fun ProvenanceMetricTile(
    count: Int,
    label: String,
    ink: Color,
    bg: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, ink.copy(alpha = 0.25f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(14.dp))
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.titleMedium,
                    color = ink,
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun IncidentLogCard(
    incident: IncidentRecord,
    onAttachSource: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val civic = LocalCivicColors.current
    val groupedSources = remember(incident.sources) {
        SourceOrigin.entries.mapNotNull { origin ->
            val list = incident.sources.filter { it.origin == origin }
            if (list.isEmpty()) null else origin to list
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("incident_card_${incident.id}"),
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
                    text = incident.category.label.uppercase(),
                    style = MonoDocketStyle,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                CaseStatusBadge(status = incident.caseStatus)
            }

            EvidentiaryStatusBadge(
                status = incident.verificationStatus,
                showSubtitleTag = true,
                modifier = Modifier.testTag("incident_verification_badge_${incident.id}"),
            )

            Text(
                text = incident.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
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
                        text = incident.date,
                        style = MonoDocketStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
                        text = "DOCKET ${incident.docketNumber}",
                        style = MonoDocketStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = incident.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            DomesticViolenceDetailCallout(
                dvChargeDetail = incident.dvChargeDetail,
                lautenbergFlag = incident.lautenbergFlag,
                modifier = Modifier.testTag("incident_dv_callout_${incident.id}"),
            )

            HorizontalDivider(thickness = 1.dp, color = civic.hairline.copy(alpha = 0.7f))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ATTACHED PUBLIC REFERENCES (${incident.sources.size})",
                    style = MonoDocketStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                groupedSources.forEach { (origin, links) ->
                    Text(
                        text = origin.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    links.forEach { src ->
                        SourceLinkCard(
                            origin = src.origin,
                            title = src.title,
                            publisher = src.publisher,
                            publishedDate = src.publishedDate,
                            url = src.url,
                            isCommunitySubmitted = src.isCommunitySubmitted,
                            onOpenUrl = onOpenUrl,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onAttachSource,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("attach_source_${incident.id}"),
                ) {
                    Icon(Icons.Filled.AddLink, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Attach Public Record / Media Link")
                }
            }
        }
    }
}
