package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.data.model.OfficerProfile
import com.example.data.model.SourceOrigin
import com.example.ui.components.SourceLinkCard
import com.example.ui.components.openExternalUrl
import com.example.ui.theme.LocalCivicColors
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.MonoDocketStyle

@Composable
fun SourcesHubScreen(
    allOfficers: List<OfficerProfile>,
    schemaPreview: String,
    cooldownSeconds: Int,
    onOpenSubmitNewOfficer: () -> Unit,
    onOpenSubmitIceReport: () -> Unit,
    onRequestLoadSchema: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val civic = LocalCivicColors.current
    var showSchema by remember { mutableStateOf(false) }

    val allSources = remember(allOfficers) {
        allOfficers.flatMap { officer ->
            officer.incidents.flatMap { incident ->
                incident.sources.map { source -> Triple(officer, incident, source) }
            }
        }
    }
    val officialCount = remember(allSources) {
        allSources.count { it.third.origin == SourceOrigin.OFFICIAL_PUBLIC_RECORD }
    }
    val databaseCount = remember(allSources) {
        allSources.count { it.third.origin == SourceOrigin.ACCOUNTABILITY_DATABASE }
    }
    val communityCount = remember(allSources) {
        allSources.count { it.third.origin == SourceOrigin.SOCIAL_MEDIA_VIDEO || it.third.isCommunitySubmitted }
    }
    val communitySubmittedList = remember(allSources) {
        allSources.filter { it.third.isCommunitySubmitted }.take(8)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp)
                .testTag("sources_hub_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "intro") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Data Sourcing & Contributions",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "L.E.O reviewer separates verified court/FOIA records, cross-referenced accountability databases, and unverified community media links. Anyone may submit public records without creating an account.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "quick_submit") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, civic.hairline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Filled.Security,
                                contentDescription = null,
                                tint = civic.verifiedInk,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "ZERO-ACCOUNT ANONYMOUS SUBMISSION",
                                style = MonoDocketStyle,
                                color = civic.verifiedInk,
                            )
                        }
                        Text(
                            text = "No login or registration required. Submissions include a brief math verification check and a 15-second anti-spam rate limit" +
                                if (cooldownSeconds > 0) " (${cooldownSeconds}s remaining)." else ".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onOpenSubmitNewOfficer,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("hub_submit_officer_btn"),
                            ) {
                                Icon(Icons.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add LEO Record", maxLines = 1)
                            }
                            Button(
                                onClick = onOpenSubmitIceReport,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = civic.alertInk,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("hub_submit_ice_btn"),
                            ) {
                                Icon(Icons.Filled.AddAlert, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Report ICE", maxLines = 1)
                            }
                        }
                    }
                }
            }

            item(key = "tier_architecture") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "3-TIER SOURCE VERIFICATION ARCHITECTURE",
                        style = MonoDocketStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SourceTierCard(
                        title = SourceOrigin.OFFICIAL_PUBLIC_RECORD.label,
                        subtitle = SourceOrigin.OFFICIAL_PUBLIC_RECORD.description,
                        count = officialCount,
                        badgeLabel = "TIER 1 · VERIFIED",
                        ink = civic.verifiedInk,
                        bg = civic.verifiedSurface,
                        icon = Icons.Filled.Verified,
                    )
                    SourceTierCard(
                        title = SourceOrigin.ACCOUNTABILITY_DATABASE.label,
                        subtitle = SourceOrigin.ACCOUNTABILITY_DATABASE.description,
                        count = databaseCount,
                        badgeLabel = "TIER 2 · INDEXED DB",
                        ink = civic.databaseInk,
                        bg = civic.databaseSurface,
                        icon = Icons.Filled.Storage,
                    )
                    SourceTierCard(
                        title = SourceOrigin.SOCIAL_MEDIA_VIDEO.label,
                        subtitle = SourceOrigin.SOCIAL_MEDIA_VIDEO.description,
                        count = communityCount,
                        badgeLabel = "TIER 3 · COMMUNITY",
                        ink = civic.communityInk,
                        bg = civic.communitySurface,
                        icon = Icons.Filled.Groups,
                    )
                }
            }

            if (communitySubmittedList.isNotEmpty()) {
                item(key = "community_header") {
                    Text(
                        text = "RECENT COMMUNITY-SUBMITTED LINKS (${communitySubmittedList.size})",
                        style = MonoDocketStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(communitySubmittedList, key = { it.third.id }) { (officer, _, source) ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${officer.fullName} · Badge #${officer.badgeNumber} (${officer.stateCode})",
                            style = MonoDocketStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SourceLinkCard(
                            origin = source.origin,
                            title = source.title,
                            publisher = source.publisher,
                            publishedDate = source.publishedDate,
                            url = source.url,
                            isCommunitySubmitted = source.isCommunitySubmitted,
                            onOpenUrl = { url -> openExternalUrl(context, url, onShowMessage) },
                        )
                    }
                }
            }

            item(key = "schema_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, civic.hairline),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Bundled JSON Ingestion Schema",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val next = !showSchema
                                    showSchema = next
                                    if (next) onRequestLoadSchema()
                                },
                                modifier = Modifier.testTag("toggle_json_schema_btn"),
                            ) {
                                Text(if (showSchema) "Hide JSON" else "Inspect JSON")
                            }
                        }

                        if (showSchema && schemaPreview.isNotBlank()) {
                            HorizontalDivider(thickness = 1.dp, color = civic.hairline)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.background, RoundedCornerShape(8.dp))
                                    .horizontalScroll(rememberScrollState())
                                    .padding(10.dp),
                            ) {
                                Text(
                                    text = schemaPreview,
                                    style = MonoDocketStyle,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceTierCard(
    title: String,
    subtitle: String,
    count: Int,
    badgeLabel: String,
    ink: Color,
    bg: Color,
    icon: ImageVector,
) {
    val civic = LocalCivicColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, civic.hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = bg,
                border = BorderStroke(1.dp, ink.copy(alpha = 0.3f)),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = badgeLabel,
                        style = MonoDocketStyle,
                        color = ink,
                    )
                    Text(
                        text = "$count LINKS",
                        style = MonoBadgeStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
