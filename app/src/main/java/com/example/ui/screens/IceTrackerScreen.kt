package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EvidentiaryStatus
import com.example.data.model.IceActivityReport
import com.example.data.model.IceActivityType
import com.example.data.model.IceDivision
import com.example.data.model.IceMisconductCategory
import com.example.data.model.IceMisconductRecord
import com.example.data.model.SourceOrigin
import com.example.data.model.UserLocation
import com.example.ui.components.CivicEmptyStateCard
import com.example.ui.components.IceActivityTypePill
import com.example.ui.components.VerificationTierPill
import com.example.ui.components.openExternalUrl
import com.example.ui.theme.LocalCivicColors
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.MonoDocketStyle
import com.example.ui.viewmodel.IceFilterState
import com.example.ui.viewmodel.IceMisconductFilterState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IceTrackerScreen(
    reports: List<IceActivityReport>,
    misconductRecords: List<IceMisconductRecord>,
    userLocation: UserLocation,
    filters: IceFilterState,
    misconductFilters: IceMisconductFilterState,
    isCloudSignedIn: Boolean,
    onSelectType: (IceActivityType?) -> Unit,
    onToggleLocalOnly: (Boolean) -> Unit,
    onSelectReportOnMap: (String?) -> Unit,
    onVoteReport: (reportId: String, direction: Int) -> Unit,
    onOpenSubmitIceReport: () -> Unit,
    onMisconductSearchChange: (String) -> Unit,
    onSelectMisconductDivision: (IceDivision?) -> Unit,
    onSelectMisconductCategory: (IceMisconductCategory?) -> Unit,
    onSelectMisconductVerification: (EvidentiaryStatus?) -> Unit,
    onSelectMisconductState: (String?) -> Unit,
    onClearMisconductFilters: () -> Unit,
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
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val civic = LocalCivicColors.current
    // 0 = Misconduct & News Dossiers, 1 = Live Activity Map & Feed, 2 = DHS OIG & News Lookup
    var activeSubView by rememberSaveable { mutableIntStateOf(0) }
    val selectedReport = remember(reports, filters.selectedReportId) {
        reports.firstOrNull { it.id == filters.selectedReportId } ?: reports.firstOrNull()
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .testTag("ice_tracker_feed"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "ice_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ICE Oversight & Tracker",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "DHS OIG misconduct dossiers, live activity map & federal public records",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (activeSubView == 1) {
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = onOpenSubmitIceReport,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = civic.alertInk,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier.testTag("ice_report_button"),
                            ) {
                                Icon(Icons.Filled.AddAlert, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Report")
                            }
                        }
                    }

                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ice_subview_tabs"),
                    ) {
                        SegmentedButton(
                            selected = activeSubView == 0,
                            onClick = { activeSubView = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                            icon = { Icon(Icons.Filled.Policy, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            modifier = Modifier.testTag("ice_tab_misconduct"),
                        ) {
                            Text("Dossiers", maxLines = 1)
                        }
                        SegmentedButton(
                            selected = activeSubView == 1,
                            onClick = { activeSubView = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                            icon = { Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            modifier = Modifier.testTag("ice_tab_live_map"),
                        ) {
                            Text("Live Map", maxLines = 1)
                        }
                        SegmentedButton(
                            selected = activeSubView == 2,
                            onClick = { activeSubView = 2 },
                            shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                            icon = { Icon(Icons.Filled.TravelExplore, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            modifier = Modifier.testTag("ice_tab_oig_lookup"),
                        ) {
                            Text("OIG Lookup", maxLines = 1)
                        }
                    }
                }
            }

            when (activeSubView) {
                0 -> {
                    iceMisconductDossiersItems(
                        records = misconductRecords,
                        filters = misconductFilters,
                        userLocation = userLocation,
                        isCloudSignedIn = isCloudSignedIn,
                        onSearchChange = onMisconductSearchChange,
                        onSelectDivision = onSelectMisconductDivision,
                        onSelectCategory = onSelectMisconductCategory,
                        onSelectVerification = onSelectMisconductVerification,
                        onSelectState = onSelectMisconductState,
                        onClearFilters = onClearMisconductFilters,
                        onSubmitMisconduct = onSubmitMisconduct,
                        onOpenUrl = { url -> openExternalUrl(context, url, onShowMessage) },
                    )
                }

                1 -> {
                    item(key = "ice_live_filters") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!userLocation.isNational) {
                                item {
                                    FilterChip(
                                        selected = filters.localOnly,
                                        onClick = { onToggleLocalOnly(!filters.localOnly) },
                                        label = {
                                            Text(if (filters.localOnly) "${userLocation.stateCode} Only" else "All States")
                                        },
                                        modifier = Modifier.testTag("ice_filter_local"),
                                    )
                                }
                            }
                            items(IceActivityType.entries) { type ->
                                FilterChip(
                                    selected = filters.selectedType == type,
                                    onClick = { onSelectType(type) },
                                    label = { Text(type.shortLabel) },
                                    modifier = Modifier.testTag("ice_filter_${type.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    item(key = "interactive_map") {
                        IceActivityMapCard(
                            reports = reports,
                            selectedReport = selectedReport,
                            onSelectReport = onSelectReportOnMap,
                            onUpvoteSelected = { id -> onVoteReport(id, 1) },
                        )
                    }

                    item(key = "feed_label") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "CHRONOLOGICAL ACTIVITY FEED (${reports.size})",
                                style = MonoDocketStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "UPVOTE TO CORROBORATE",
                                style = MonoDocketStyle,
                                color = civic.docketCobalt,
                            )
                        }
                    }

                    if (reports.isEmpty()) {
                        item(key = "empty_ice") {
                            CivicEmptyStateCard(
                                title = "No ICE activity alerts matching your filter",
                                body = "Switch to All States or submit an anonymous timestamped report if you have observed verified activity.",
                                icon = Icons.Filled.AddAlert,
                                secondaryActionLabel = if (filters.localOnly) "Show National Feed" else null,
                                onSecondaryAction = if (filters.localOnly) { { onToggleLocalOnly(false) } } else null,
                                primaryActionLabel = stringResource(R.string.action_report_ice),
                                onPrimaryAction = onOpenSubmitIceReport,
                            )
                        }
                    } else {
                        items(reports, key = { it.id }) { report ->
                            IceActivityFeedCard(
                                report = report,
                                isHighlighted = report.id == filters.selectedReportId,
                                onUpvote = { onVoteReport(report.id, 1) },
                                onDispute = { onVoteReport(report.id, -1) },
                                onOpenUrl = { url -> openExternalUrl(context, url, onShowMessage) },
                            )
                        }
                    }
                }

                2 -> {
                    iceOigAndNewsLookupItems(
                        userLocation = userLocation,
                        onOpenUrl = { url -> openExternalUrl(context, url, onShowMessage) },
                    )
                }
            }
        }
    }
}

@Composable
private fun IceActivityMapCard(
    reports: List<IceActivityReport>,
    selectedReport: IceActivityReport?,
    onSelectReport: (String?) -> Unit,
    onUpvoteSelected: (String) -> Unit,
) {
    val civic = LocalCivicColors.current
    val mapBg = Color(0xFF0E1D31)
    val gridColor = Color(0xFF233A57)
    val landFill = Color(0xFF1A304B)
    val landStroke = Color(0xFF476991)
    val landPath = remember { Path() }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, civic.hairline),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "LIVE U.S. INCIDENT MAP · TAP PIN TO INSPECT",
                    style = MonoDocketStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${reports.size} PIN${if (reports.size == 1) "" else "S"}",
                    style = MonoBadgeStyle,
                    color = civic.alertInk,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .aspectRatio(16f / 9.5f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(mapBg)
                    .testTag("ice_interactive_map"),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(reports) {
                            detectTapGestures { tapOffset ->
                                val width = size.width.toFloat()
                                val height = size.height.toFloat()
                                val nearest = reports.minByOrNull { r ->
                                    val pt = projectUsCoordinate(r.latitude, r.longitude, width, height)
                                    hypot(pt.x - tapOffset.x, pt.y - tapOffset.y)
                                }
                                if (nearest != null) {
                                    val pt = projectUsCoordinate(nearest.latitude, nearest.longitude, width, height)
                                    if (hypot(pt.x - tapOffset.x, pt.y - tapOffset.y) <= 72f) {
                                        onSelectReport(nearest.id)
                                    }
                                }
                            }
                        }
                ) {
                    val w = size.width
                    val h = size.height

                    // Graticule lines
                    for (i in 1..7) {
                        val x = w * (i / 8f)
                        drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                    }
                    for (j in 1..4) {
                        val y = h * (j / 5f)
                        drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                    }

                    // Stylized continental U.S. polygon outline (reusing remembered Path to avoid per-frame allocations)
                    landPath.reset()
                    US_OUTLINE_COORDS.forEachIndexed { idx, (lat, lng) ->
                        val pt = projectUsCoordinate(lat, lng, w, h)
                        if (idx == 0) landPath.moveTo(pt.x, pt.y) else landPath.lineTo(pt.x, pt.y)
                    }
                    landPath.close()
                    drawPath(landPath, color = landFill)
                    drawPath(landPath, color = landStroke, style = Stroke(width = 2f))

                    // Bottom-left inset frames for AK and HI so all 50 states plot accurately
                    val akBoxSize = androidx.compose.ui.geometry.Size(w * 0.14f, h * 0.22f)
                    val akBoxTopLeft = Offset(w * 0.03f, h * 0.74f)
                    drawRect(color = landFill.copy(alpha = 0.85f), topLeft = akBoxTopLeft, size = akBoxSize)
                    drawRect(color = landStroke, topLeft = akBoxTopLeft, size = akBoxSize, style = Stroke(width = 1.5f))

                    val hiBoxSize = androidx.compose.ui.geometry.Size(w * 0.12f, h * 0.18f)
                    val hiBoxTopLeft = Offset(w * 0.19f, h * 0.78f)
                    drawRect(color = landFill.copy(alpha = 0.85f), topLeft = hiBoxTopLeft, size = hiBoxSize)
                    drawRect(color = landStroke, topLeft = hiBoxTopLeft, size = hiBoxSize, style = Stroke(width = 1.5f))

                    // Draw report pins
                    reports.forEach { report ->
                        val pt = projectUsCoordinate(report.latitude, report.longitude, w, h)
                        val pinColor = when (report.activityType) {
                            IceActivityType.RAID -> Color(0xFFEF4444)
                            IceActivityType.CHECKPOINT -> Color(0xFFF59E0B)
                            IceActivityType.TRANSPORT -> Color(0xFF818CF8)
                            IceActivityType.SIGHTING -> Color(0xFF38BDF8)
                        }
                        val isSelected = selectedReport?.id == report.id

                        if (isSelected) {
                            drawCircle(
                                color = pinColor.copy(alpha = 0.28f),
                                radius = 26f,
                                center = pt,
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 14f,
                                center = pt,
                                style = Stroke(width = 3f),
                            )
                        } else {
                            drawCircle(
                                color = pinColor.copy(alpha = 0.22f),
                                radius = 16f,
                                center = pt,
                            )
                        }
                        drawCircle(
                            color = pinColor,
                            radius = if (isSelected) 10f else 7.5f,
                            center = pt,
                        )
                    }
                }
            }

            // Pin Legend
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MapPinLegend(Color(0xFFEF4444), "Raid")
                MapPinLegend(Color(0xFFF59E0B), "Checkpoint")
                MapPinLegend(Color(0xFF38BDF8), "Sighting")
                MapPinLegend(Color(0xFF818CF8), "Transport")
            }

            // Selected Pin Callout
            if (selectedReport != null) {
                HorizontalDivider(thickness = 1.dp, color = civic.hairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IceActivityTypePill(selectedReport.activityType)
                            Text(
                                text = "${selectedReport.city}, ${selectedReport.stateCode}",
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        Text(
                            text = selectedReport.neighborhood,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${formatRelativeTime(selectedReport.timestampMillis)} · ${selectedReport.upvotes} corroborations",
                            style = MonoDocketStyle,
                            color = civic.docketCobalt,
                        )
                    }
                    OutlinedButton(
                        onClick = { onUpvoteSelected(selectedReport.id) },
                        modifier = Modifier.testTag("map_callout_upvote"),
                    ) {
                        Icon(
                            if (selectedReport.userVote == 1) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                            contentDescription = stringResource(R.string.action_corroborate),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("${selectedReport.upvotes}")
                    }
                }
            }
        }
    }
}

@Composable
private fun MapPinLegend(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun IceActivityFeedCard(
    report: IceActivityReport,
    isHighlighted: Boolean,
    onUpvote: () -> Unit,
    onDispute: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val civic = LocalCivicColors.current
    val borderColor = if (isHighlighted) MaterialTheme.colorScheme.primary else civic.hairline

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ice_report_card_${report.id}"),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (isHighlighted) 1.5.dp else 1.dp, borderColor),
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IceActivityTypePill(report.activityType)
                    VerificationTierPill(report.verificationTier)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = civic.alertInk,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "${report.city}, ${report.stateCode} ${report.zipCode}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Text(
                text = report.neighborhood,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                val formattedTimestamp = remember(report.timestampMillis) {
                    "${formatRelativeTime(report.timestampMillis)} · ${formatExactTimestamp(report.timestampMillis)}"
                }
                Text(
                    text = formattedTimestamp,
                    style = MonoDocketStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = report.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (report.sourceUrl.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .clickable { onOpenUrl(report.sourceUrl) }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = report.sourceLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = civic.docketCobalt,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = stringResource(R.string.action_open_source),
                        tint = civic.docketCobalt,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = civic.hairline.copy(alpha = 0.7f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val upvoted = report.userVote == 1
                    Surface(
                        onClick = onUpvote,
                        shape = RoundedCornerShape(8.dp),
                        color = if (upvoted) civic.verifiedSurface else MaterialTheme.colorScheme.background,
                        border = BorderStroke(
                            1.dp,
                            if (upvoted) civic.verifiedInk else civic.hairline,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ice_upvote_${report.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (upvoted) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                contentDescription = stringResource(R.string.action_corroborate),
                                tint = if (upvoted) civic.verifiedInk else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Corroborate · ${report.upvotes}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (upvoted) civic.verifiedInk else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    val disputed = report.userVote == -1
                    Surface(
                        onClick = onDispute,
                        shape = RoundedCornerShape(8.dp),
                        color = if (disputed) civic.alertSurface else MaterialTheme.colorScheme.background,
                        border = BorderStroke(
                            1.dp,
                            if (disputed) civic.alertInk else civic.hairline,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ice_dispute_${report.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (disputed) Icons.Filled.Flag else Icons.Outlined.Flag,
                                contentDescription = stringResource(R.string.action_dispute),
                                tint = if (disputed) civic.alertInk else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${report.disputes}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (disputed) civic.alertInk else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Text(
                    text = "SCORE ${report.credibilityScore}",
                    style = MonoDocketStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun projectUsCoordinate(lat: Double, lng: Double, width: Float, height: Float): Offset {
    // Route Alaska & Hawaii coordinates cleanly into their bottom-left map insets
    if (lat > 52.0 && lng < -130.0) {
        val xNorm = ((lng.coerceIn(-168.0, -130.0) + 168.0) / 38.0).toFloat()
        val yNorm = 1f - ((lat.coerceIn(54.0, 71.0) - 54.0) / 17.0).toFloat()
        return Offset(
            x = width * (0.04f + xNorm * 0.12f),
            y = height * (0.76f + yNorm * 0.18f),
        )
    }
    if (lat < 23.5 && lng < -150.0) {
        val xNorm = ((lng.coerceIn(-161.0, -154.0) + 161.0) / 7.0).toFloat()
        val yNorm = 1f - ((lat.coerceIn(18.8, 22.5) - 18.8) / 3.7).toFloat()
        return Offset(
            x = width * (0.20f + xNorm * 0.10f),
            y = height * (0.80f + yNorm * 0.14f),
        )
    }
    val minLng = -126.5
    val maxLng = -65.5
    val minLat = 23.8
    val maxLat = 50.5
    val xNorm = ((lng.coerceIn(minLng, maxLng) - minLng) / (maxLng - minLng)).toFloat()
    val yNorm = 1f - ((lat.coerceIn(minLat, maxLat) - minLat) / (maxLat - minLat)).toFloat()
    val padX = width * 0.04f
    val padY = height * 0.06f
    return Offset(
        x = padX + xNorm * (width - 2 * padX),
        y = padY + yNorm * (height - 2 * padY),
    )
}

private fun formatRelativeTime(timestampMillis: Long): String {
    val diffMins = ((System.currentTimeMillis() - timestampMillis) / 60_000L).coerceAtLeast(0)
    return when {
        diffMins < 1 -> "Just now"
        diffMins < 60 -> "${diffMins}m ago"
        diffMins < 1440 -> "${diffMins / 60}h ago"
        else -> "${diffMins / 1440}d ago"
    }
}

private val US_OUTLINE_COORDS: List<Pair<Double, Double>> = listOf(
    48.4 to -124.7, 49.0 to -122.7, 49.0 to -95.2, 47.5 to -90.0,
    46.5 to -84.3, 43.0 to -82.4, 42.3 to -79.0, 44.5 to -75.0,
    45.0 to -71.5, 47.2 to -68.0, 44.8 to -67.0, 41.5 to -70.0,
    40.6 to -74.0, 38.8 to -75.0, 35.2 to -75.5, 32.0 to -80.8,
    25.2 to -80.2, 25.0 to -81.4, 29.8 to -84.0, 30.2 to -89.2,
    29.2 to -94.8, 26.0 to -97.2, 29.5 to -101.0, 31.8 to -106.5,
    31.3 to -111.0, 32.5 to -117.1, 34.4 to -120.5, 38.0 to -123.0,
    42.0 to -124.3, 46.2 to -124.0,
)

private val EXACT_TIMESTAMP_FORMATTER = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMM dd, yyyy · HH:mm", Locale.US)
}

private fun formatExactTimestamp(timestampMillis: Long): String =
    requireNotNull(EXACT_TIMESTAMP_FORMATTER.get()).format(Date(timestampMillis))
