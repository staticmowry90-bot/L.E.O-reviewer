package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.catalog.UsStateInfo
import com.example.data.catalog.UsStatesCatalog
import com.example.data.model.CaseStatus
import com.example.data.model.EmploymentStatus
import com.example.data.model.EvidentiaryStatus
import com.example.data.model.IceActivityType
import com.example.data.model.SourceOrigin
import com.example.data.model.UserLocation
import com.example.data.model.VerificationTier
import com.example.ui.theme.LocalCivicColors
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.MonoDocketStyle

fun openExternalUrl(context: Context, url: String, onError: (String) -> Unit) {
    val trimmed = url.trim()
    if (trimmed.isBlank()) {
        onError("No external URL attached to this record.")
        return
    }
    val parsed = Uri.parse(trimmed)
    val scheme = parsed.scheme?.lowercase()
    if (scheme != "https" && scheme != "http") {
        onError("Blocked unsupported link scheme. Only https:// and http:// URLs are allowed.")
        return
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        onError("Unable to open link: $trimmed")
    }
}

@Composable
fun CivicSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    clearButtonTag: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(
                    onClick = { onValueChange("") },
                    modifier = if (clearButtonTag != null) Modifier.testTag(clearButtonTag) else Modifier,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Clear,
                        contentDescription = stringResource(R.string.cd_search_clear),
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = containerColor,
            unfocusedContainerColor = containerColor,
        ),
    )
}

@Composable
fun CivicEmptyStateCard(
    title: String,
    body: String,
    icon: ImageVector = Icons.Filled.Gavel,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    primaryActionTag: String? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val civic = LocalCivicColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, civic.hairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (primaryActionLabel != null || secondaryActionLabel != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (secondaryActionLabel != null && onSecondaryAction != null) {
                        OutlinedButton(onClick = onSecondaryAction) {
                            Text(secondaryActionLabel)
                        }
                    }
                    if (primaryActionLabel != null && onPrimaryAction != null) {
                        Button(
                            onClick = onPrimaryAction,
                            modifier = if (primaryActionTag != null) Modifier.testTag(primaryActionTag) else Modifier,
                        ) {
                            Text(primaryActionLabel)
                        }
                    }
                }
            }
        }
    }
}

private val LIVE_LOOKUP_KEYWORDS = listOf(
    "police excessive force",
    "officer domestic violence",
    "officer OUI",
    "42 U.S.C. § 1983",
    "ICE misconduct DHS OIG",
    "police misconduct",
)

@Composable
fun ExpandedStateRecordsSearchCard(
    stateInfo: UsStateInfo,
    searchQuery: String,
    hasNoLocalRecords: Boolean,
    cityFilter: String? = null,
    includeNeighboringStates: Boolean = false,
    neighborRecordCount: Int = 0,
    onToggleNeighboringStates: ((Boolean) -> Unit)? = null,
    onOpenUrl: (String) -> Unit,
    onSubmitForState: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val civic = LocalCivicColors.current
    var selectedKeyword by remember(stateInfo.code) { mutableStateOf(LIVE_LOOKUP_KEYWORDS.first()) }
    val activeKeyword = searchQuery.trim().ifBlank { selectedKeyword }
    val activeCity = cityFilter?.takeIf { it.isNotBlank() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("expanded_state_search_${stateInfo.code}"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (hasNoLocalRecords) civic.docketCobalt.copy(alpha = 0.55f) else civic.hairline,
        ),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PUBLIC RECORD DISCOVERY & LIVE LOOKUP · ${stateInfo.name.uppercase()}",
                        style = MonoDocketStyle,
                        color = civic.docketCobalt,
                    )
                    Text(
                        text = if (hasNoLocalRecords) {
                            "Query official ${stateInfo.name} POST/MCJA oversight, federal RECAP dockets, FOAA/FOIA releases, investigative press archives, and bystander video channels directly."
                        } else {
                            "Expand beyond local dossiers with live pre-formatted ${stateInfo.name} court, POST, FOIA, news, and video lookups."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "LIVE LOOKUP KEYWORD PRESET",
                    style = MonoDocketStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LIVE_LOOKUP_KEYWORDS) { kw ->
                        FilterChip(
                            selected = selectedKeyword == kw && searchQuery.isBlank(),
                            onClick = { selectedKeyword = kw },
                            label = { Text(kw) },
                            modifier = Modifier.testTag("live_kw_${kw.hashCode()}"),
                        )
                    }
                }
            }

            if (onToggleNeighboringStates != null && neighborRecordCount > 0) {
                Surface(
                    onClick = { onToggleNeighboringStates(!includeNeighboringStates) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (includeNeighboringStates) civic.verifiedSurface else MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(
                        1.dp,
                        if (includeNeighboringStates) civic.verifiedInk else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("expand_neighbors_button_${stateInfo.code}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Explore,
                                contentDescription = null,
                                tint = if (includeNeighboringStates) civic.verifiedInk else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Column {
                                Text(
                                    text = if (includeNeighboringStates) {
                                        "Showing Regional Neighbors (${stateInfo.neighborStates.joinToString(", ")})"
                                    } else {
                                        "Expand Search to Neighboring States"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "$neighborRecordCount indexed dossier${if (neighborRecordCount == 1) "" else "s"} in ${stateInfo.neighborStates.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = if (includeNeighboringStates) "ON" else "EXPAND",
                            style = MonoBadgeStyle,
                            color = if (includeNeighboringStates) civic.verifiedInk else civic.docketCobalt,
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = civic.hairline.copy(alpha = 0.7f))

            // 1. State POST / Decertification & USA TODAY National Archive
            PortalLookupRow(
                icon = Icons.Filled.VerifiedUser,
                iconTint = civic.verifiedInk,
                badge = "STATE POST / DECERTIFICATION PORTAL",
                title = stateInfo.postAgencyName,
                subtitle = "Official certification revocations, suspensions & voluntary surrenders",
                onClick = { onOpenUrl(stateInfo.postPortalUrl) },
                testTag = "portal_post_${stateInfo.code}",
            )

            PortalLookupRow(
                icon = Icons.Filled.Storage,
                iconTint = civic.databaseInk,
                badge = "NATIONAL DECERTIFICATION ARCHIVE",
                title = "USA TODAY National Police Misconduct Archive",
                subtitle = "Cross-check multistate POST decertifications & disciplinary filings",
                onClick = { onOpenUrl(stateInfo.ndiSearchUrl()) },
                testTag = "portal_ndi_${stateInfo.code}",
            )

            // 2. Court & Docket Search (CourtListener RECAP + State Judicial Portal)
            PortalLookupRow(
                icon = Icons.Filled.Gavel,
                iconTint = civic.docketCobalt,
                badge = "FEDERAL RECAP DOCKETS · COURTLISTENER",
                title = "CourtListener RECAP: \"$activeKeyword\" (${stateInfo.code})",
                subtitle = "Live pre-filled federal civil rights (§ 1983) & criminal docket query",
                onClick = { onOpenUrl(stateInfo.courtListenerSearchUrl(activeKeyword, activeCity)) },
                testTag = "portal_courtlistener_${stateInfo.code}",
            )

            PortalLookupRow(
                icon = Icons.Filled.AccountBalance,
                iconTint = civic.docketCobalt,
                badge = "STATE JUDICIAL PORTAL",
                title = stateInfo.courtPortalName,
                subtitle = "Look up criminal & civil court filings in ${stateInfo.name}",
                onClick = { onOpenUrl(stateInfo.courtPortalUrl) },
                testTag = "portal_court_${stateInfo.code}",
            )

            // 3. Investigative News & FOAA/FOIA Aggregators
            PortalLookupRow(
                icon = Icons.Filled.Description,
                iconTint = civic.communityInk,
                badge = "OPEN RECORDS / FOAA & FOIA ARCHIVE",
                title = "MuckRock FOIA: ${stateInfo.publicRecordsLaw}",
                subtitle = "Pre-filtered public records releases for ${stateInfo.name} (\"$activeKeyword\")",
                onClick = { onOpenUrl(stateInfo.muckRockSearchUrl(activeKeyword, activeCity)) },
                testTag = "portal_foia_${stateInfo.code}",
            )

            if (stateInfo.code == "ME") {
                PortalLookupRow(
                    icon = Icons.Filled.Newspaper,
                    iconTint = civic.verifiedInk,
                    badge = "MAINE INVESTIGATIVE JOURNALISM ARCHIVE",
                    title = "Bangor Daily News & Press Herald · \"Misconduct Concealed\"",
                    subtitle = "Search Maine FOAA police discipline & county sheriff investigations",
                    onClick = { onOpenUrl(stateInfo.bangorDailyNewsSearchUrl(activeKeyword)) },
                    testTag = "portal_me_bdn",
                )
                PortalLookupRow(
                    icon = Icons.Filled.Newspaper,
                    iconTint = civic.docketCobalt,
                    badge = "PORTLAND PRESS HERALD ARCHIVE",
                    title = "Portland Press Herald: \"$activeKeyword\"",
                    subtitle = "Cumberland, York & Maine State Police public records reporting",
                    onClick = { onOpenUrl(stateInfo.pressHeraldSearchUrl(activeKeyword)) },
                    testTag = "portal_me_pph",
                )
            } else {
                PortalLookupRow(
                    icon = Icons.Filled.Newspaper,
                    iconTint = civic.verifiedInk,
                    badge = "INVESTIGATIVE NEWS & PULITZER ARCHIVES",
                    title = "Investigative Press Search: ${stateInfo.name} · \"$activeKeyword\"",
                    subtitle = "Local newspaper FOIA investigations, settlements & IA releases",
                    onClick = { onOpenUrl(stateInfo.investigativeNewsSearchUrl(activeKeyword, activeCity)) },
                    testTag = "portal_news_${stateInfo.code}",
                )
            }

            PortalLookupRow(
                icon = Icons.Filled.Forum,
                iconTint = civic.communityInk,
                badge = "LOCAL COMMUNITY THREADS · REDDIT",
                title = "Reddit ${stateInfo.name} Police Accountability Threads",
                subtitle = "Filtered by ${stateInfo.name}${activeCity?.let { " · $it" } ?: ""} & \"$activeKeyword\"",
                onClick = { onOpenUrl(stateInfo.redditSearchUrl(activeKeyword, activeCity)) },
                testTag = "portal_reddit_${stateInfo.code}",
            )

            PortalLookupRow(
                icon = Icons.Filled.OndemandVideo,
                iconTint = civic.alertInk,
                badge = "BODYCAM & AUDIT CHANNELS · YOUTUBE",
                title = "YouTube ${stateInfo.name} Bodycam & Bystander Archive",
                subtitle = "Live search for released bodycam & First-Amendment audit footage",
                onClick = { onOpenUrl(stateInfo.youtubeAuditSearchUrl(activeKeyword, activeCity)) },
                testTag = "portal_youtube_${stateInfo.code}",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { onOpenUrl(stateInfo.bradyListSearchUrl(searchQuery)) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("portal_brady_${stateInfo.code}"),
                ) {
                    Text("Brady / Giglio", maxLines = 1)
                }
                Button(
                    onClick = onSubmitForState,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("portal_submit_first_${stateInfo.code}"),
                ) {
                    Text("Add / Import ${stateInfo.code}", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun PortalLookupRow(
    icon: ImageVector,
    iconTint: Color,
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
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = badge,
                    style = MonoDocketStyle,
                    color = iconTint,
                )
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = stringResource(R.string.action_open_source),
                tint = civic.docketCobalt,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
fun BadgeNumberPlate(
    badgeNumber: String,
    modifier: Modifier = Modifier,
) {
    val civic = LocalCivicColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        border = BorderStroke(1.dp, civic.hairline.copy(alpha = 0.35f)),
    ) {
        Text(
            text = "BADGE #$badgeNumber",
            style = MonoBadgeStyle,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    inkColor: Color,
    containerColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(containerColor)
            .border(1.dp, inkColor.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = inkColor,
                modifier = Modifier.size(12.dp),
            )
        }
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = inkColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun EmploymentStatusBadge(status: EmploymentStatus) {
    val civic = LocalCivicColors.current
    val (ink, bg) = when (status) {
        EmploymentStatus.DECERTIFIED, EmploymentStatus.TERMINATED -> civic.alertInk to civic.alertSurface
        EmploymentStatus.SUSPENDED, EmploymentStatus.RESIGNED -> civic.communityInk to civic.communitySurface
        EmploymentStatus.ACTIVE_DUTY -> civic.docketCobalt to civic.docketCobaltSurface
    }
    StatusPill(text = status.label, inkColor = ink, containerColor = bg)
}

@Composable
fun CaseStatusBadge(status: CaseStatus) {
    val civic = LocalCivicColors.current
    val (ink, bg) = when (status) {
        CaseStatus.CONVICTED, CaseStatus.SUSTAINED -> civic.alertInk to civic.alertSurface
        CaseStatus.SETTLED -> civic.databaseInk to civic.databaseSurface
        CaseStatus.PENDING, CaseStatus.UNDER_INVESTIGATION -> civic.communityInk to civic.communitySurface
        CaseStatus.ACQUITTED -> civic.verifiedInk to civic.verifiedSurface
    }
    StatusPill(
        text = status.label,
        inkColor = ink,
        containerColor = bg,
        icon = Icons.Filled.Gavel,
    )
}

@Composable
fun EvidentiaryStatusBadge(
    status: EvidentiaryStatus,
    showSubtitleTag: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val civic = LocalCivicColors.current
    val (ink, bg, icon) = when (status) {
        EvidentiaryStatus.CONVICTED_DECERTIFIED ->
            Triple(civic.alertInk, civic.alertSurface, Icons.Filled.VerifiedUser)
        EvidentiaryStatus.SUBSTANTIATED_SETTLED ->
            Triple(civic.verifiedInk, civic.verifiedSurface, Icons.Filled.Verified)
        EvidentiaryStatus.PENDING_INDICTED ->
            Triple(civic.communityInk, civic.communitySurface, Icons.Filled.Balance)
        EvidentiaryStatus.VERIFIED_NEWS_ACCUSATION ->
            Triple(civic.databaseInk, civic.databaseSurface, Icons.Filled.Newspaper)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusPill(
                text = "${status.label} · ${status.badgeSubtitle}",
                inkColor = ink,
                containerColor = bg,
                icon = icon,
            )
        }
        if (showSubtitleTag && status == EvidentiaryStatus.PENDING_INDICTED) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, civic.communityInk.copy(alpha = 0.35f)),
            ) {
                Text(
                    text = "LEGAL NOTICE: PRESUMED INNOCENT PENDING TRIAL",
                    style = MonoDocketStyle,
                    color = civic.communityInk,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
fun LautenbergProhibitionBadge(
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val civic = LocalCivicColors.current
    StatusPill(
        text = if (compact) {
            "18 U.S.C. § 922(g)(9) Firearm Prohibition"
        } else {
            "LAUTENBERG AMENDMENT · 18 U.S.C. § 922(g)(9) FIREARM PROHIBITION"
        },
        inkColor = civic.alertInk,
        containerColor = civic.alertSurface,
        icon = Icons.Filled.Gavel,
        modifier = modifier,
    )
}

@Composable
fun DomesticViolenceDetailCallout(
    dvChargeDetail: String,
    lautenbergFlag: Boolean,
    modifier: Modifier = Modifier,
) {
    if (dvChargeDetail.isBlank() && !lautenbergFlag) return
    val civic = LocalCivicColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = civic.alertSurface.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, civic.alertInk.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "DOMESTIC VIOLENCE & PROTECTIVE ORDER TRACKING",
                style = MonoDocketStyle,
                color = civic.alertInk,
            )
            if (dvChargeDetail.isNotBlank()) {
                Text(
                    text = dvChargeDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (lautenbergFlag) {
                LautenbergProhibitionBadge(compact = false)
            }
        }
    }
}

private data class OriginVisualStyle(
    val label: String,
    val ink: Color,
    val surface: Color,
    val icon: ImageVector,
)

@Composable
fun SourceOriginTag(
    origin: SourceOrigin,
    isCommunitySubmitted: Boolean,
) {
    val civic = LocalCivicColors.current
    val style = when {
        origin == SourceOrigin.OFFICIAL_PUBLIC_RECORD && !isCommunitySubmitted -> OriginVisualStyle(
            label = "Verified Court / FOIA",
            ink = civic.verifiedInk,
            surface = civic.verifiedSurface,
            icon = Icons.Filled.Verified,
        )
        origin == SourceOrigin.ACCOUNTABILITY_DATABASE && !isCommunitySubmitted -> OriginVisualStyle(
            label = "Database Index",
            ink = civic.databaseInk,
            surface = civic.databaseSurface,
            icon = Icons.Filled.Storage,
        )
        else -> OriginVisualStyle(
            label = if (isCommunitySubmitted) "Community Submitted" else "Media / Community Link",
            ink = civic.communityInk,
            surface = civic.communitySurface,
            icon = Icons.Filled.Groups,
        )
    }
    StatusPill(
        text = style.label,
        inkColor = style.ink,
        containerColor = style.surface,
        icon = style.icon,
    )
}

@Composable
fun VerificationTierPill(tier: VerificationTier) {
    val civic = LocalCivicColors.current
    val (ink, bg, icon) = when (tier) {
        VerificationTier.LEGAL_AID_CONFIRMED -> Triple(civic.verifiedInk, civic.verifiedSurface, Icons.Filled.Verified)
        VerificationTier.CORROBORATED -> Triple(civic.docketCobalt, civic.docketCobaltSurface, Icons.Filled.CheckCircle)
        VerificationTier.COMMUNITY_REPORTED -> Triple(civic.communityInk, civic.communitySurface, Icons.Filled.Groups)
    }
    StatusPill(text = tier.label, inkColor = ink, containerColor = bg, icon = icon)
}

@Composable
fun IceActivityTypePill(type: IceActivityType) {
    val civic = LocalCivicColors.current
    val (ink, bg) = when (type) {
        IceActivityType.RAID -> civic.alertInk to civic.alertSurface
        IceActivityType.CHECKPOINT -> civic.communityInk to civic.communitySurface
        IceActivityType.TRANSPORT -> civic.databaseInk to civic.databaseSurface
        IceActivityType.SIGHTING -> civic.docketCobalt to civic.docketCobaltSurface
    }
    StatusPill(text = type.shortLabel, inkColor = ink, containerColor = bg)
}

@Composable
fun CivicTopBar(
    userLocation: UserLocation,
    isDetectingLocation: Boolean,
    onOpenLocationPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val civic = LocalCivicColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Text(
                        text = "PUBLIC ACCOUNTABILITY LEDGER",
                        style = MonoDocketStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    onClick = onOpenLocationPicker,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    border = BorderStroke(1.dp, civic.hairline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("header_location_selector"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isDetectingLocation) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = if (userLocation.isNational) Icons.Filled.Public else Icons.Filled.LocationOn,
                                contentDescription = stringResource(R.string.cd_location_pin),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = userLocation.displayLabel(),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = civic.hairline)
        }
    }
}

@Composable
fun IndependentPortalBanner(
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = stringResource(R.string.disclaimer_non_gov),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
        )
    }
}

@Composable
fun SourceLinkCard(
    origin: SourceOrigin,
    title: String,
    publisher: String,
    publishedDate: String,
    url: String,
    isCommunitySubmitted: Boolean,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val civic = LocalCivicColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onOpenUrl(url) }
            .testTag("source_link_card"),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, civic.hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SourceOriginTag(origin = origin, isCommunitySubmitted = isCommunitySubmitted)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "$publisher · $publishedDate",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (url.isNotBlank()) {
                    Text(
                        text = url.removePrefix("https://").removePrefix("http://"),
                        style = MonoDocketStyle,
                        color = civic.docketCobalt,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .padding(4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = stringResource(R.string.action_open_source),
                    tint = civic.docketCobalt,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationPickerBottomSheet(
    currentLocation: UserLocation,
    isDetecting: Boolean,
    locationNotice: String?,
    onDismiss: () -> Unit,
    onRequestAutoDetect: () -> Unit,
    onSelectLocation: (city: String?, stateCode: String?, zipCode: String?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val suggestions = remember(query) { UsStatesCatalog.searchSuggestions(query) }
    val civic = LocalCivicColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.location_sheet_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Filter local law enforcement dockets and nearby ICE activity alerts by City, State, or 5-digit ZIP code.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!locationNotice.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = civic.communitySurface,
                    border = BorderStroke(1.dp, civic.communityInk.copy(alpha = 0.25f)),
                ) {
                    Text(
                        text = locationNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = civic.communityInk,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        onRequestAutoDetect()
                        onDismiss()
                    },
                    enabled = !isDetecting,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detect_location_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.location_detect), maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onSelectLocation(null, null, null)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("select_national_location_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Public,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("All 50 States")
                }
            }

            CivicSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.location_search_hint),
                modifier = Modifier.testTag("location_search_input"),
                containerColor = MaterialTheme.colorScheme.background,
            )

            Text(
                text = if (query.isBlank()) "MAJOR JURISDICTIONS" else "MATCHING JURISDICTIONS",
                style = MonoDocketStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(suggestions) { item ->
                    val isSelected = currentLocation.stateCode == item.stateCode &&
                        currentLocation.city == item.city
                    Surface(
                        onClick = {
                            onSelectLocation(item.city, item.stateCode, item.zipHint)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else civic.hairline,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = item.stateName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = item.stateCode,
                                style = MonoBadgeStyle,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}
