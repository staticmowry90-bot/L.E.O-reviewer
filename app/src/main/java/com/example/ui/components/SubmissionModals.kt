package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CaseStatus
import com.example.data.model.IceActivityType
import com.example.data.model.IncidentCategory
import com.example.data.model.SourceOrigin
import com.example.ui.theme.LocalCivicColors
import com.example.ui.theme.MonoDocketStyle
import com.example.ui.viewmodel.CaptchaChallenge

sealed interface RecordSubmissionTarget {
    data class AttachLinkToIncident(
        val incidentId: String,
        val incidentTitle: String,
    ) : RecordSubmissionTarget

    data class NewIncidentForOfficer(
        val officerId: String,
        val officerName: String,
    ) : RecordSubmissionTarget

    data class NewOfficerDossier(
        val prefillStateCode: String? = null,
        val prefillCity: String? = null,
    ) : RecordSubmissionTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmitRecordBottomSheet(
    target: RecordSubmissionTarget,
    captcha: CaptchaChallenge,
    cooldownSeconds: Int,
    onDismiss: () -> Unit,
    onSubmitAttachLink: (
        incidentId: String,
        origin: SourceOrigin,
        title: String,
        publisher: String,
        url: String,
        captchaAnswer: String,
        onError: (String) -> Unit,
    ) -> Unit,
    onSubmitNewIncident: (
        officerId: String,
        category: IncidentCategory,
        incidentTitle: String,
        docketNumber: String,
        caseStatus: CaseStatus,
        summary: String,
        sourceOrigin: SourceOrigin,
        sourceTitle: String,
        sourcePublisher: String,
        sourceUrl: String,
        captchaAnswer: String,
        onError: (String) -> Unit,
    ) -> Unit,
    onSubmitNewOfficer: (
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
        summary: String,
        sourceOrigin: SourceOrigin,
        sourceTitle: String,
        sourcePublisher: String,
        sourceUrl: String,
        captchaAnswer: String,
        onError: (String) -> Unit,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val civic = LocalCivicColors.current

    // Officer fields
    var fullName by remember { mutableStateOf("") }
    var badgeNumber by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("") }
    var city by remember {
        mutableStateOf((target as? RecordSubmissionTarget.NewOfficerDossier)?.prefillCity.orEmpty())
    }
    var stateCode by remember {
        mutableStateOf((target as? RecordSubmissionTarget.NewOfficerDossier)?.prefillStateCode.orEmpty())
    }
    var zipCode by remember { mutableStateOf("") }

    // Incident fields
    var category by remember { mutableStateOf(IncidentCategory.COURT_CASE) }
    var incidentTitle by remember { mutableStateOf("") }
    var docketNumber by remember { mutableStateOf("") }
    var caseStatus by remember { mutableStateOf(CaseStatus.PENDING) }
    var summary by remember { mutableStateOf("") }

    // Source link fields
    var sourceOrigin by remember { mutableStateOf(SourceOrigin.OFFICIAL_PUBLIC_RECORD) }
    var sourceTitle by remember { mutableStateOf("") }
    var sourcePublisher by remember { mutableStateOf("") }
    var sourceUrl by remember { mutableStateOf("") }

    // Anti-spam verification
    var captchaAnswer by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = when (target) {
                    is RecordSubmissionTarget.AttachLinkToIncident -> "Attach Public Record / Link"
                    is RecordSubmissionTarget.NewIncidentForOfficer -> "Log Incident for ${target.officerName}"
                    is RecordSubmissionTarget.NewOfficerDossier -> "Submit Officer Record / Link"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Text(
                text = when (target) {
                    is RecordSubmissionTarget.AttachLinkToIncident ->
                        "Attaching reference to: \"${target.incidentTitle}\". No account required; submissions are labeled Community Submitted."
                    else ->
                        "No login required. Provide objective, verifiable public docket or media links. All user contributions are clearly labeled."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (target is RecordSubmissionTarget.NewOfficerDossier) {
                Text("OFFICER IDENTIFICATION", style = MonoDocketStyle, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Officer Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("submit_officer_name"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = badgeNumber,
                        onValueChange = { badgeNumber = it },
                        label = { Text("Badge #") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("submit_badge_number"),
                    )
                    OutlinedTextField(
                        value = stateCode,
                        onValueChange = { stateCode = it.uppercase().take(2) },
                        label = { Text("State (e.g. TX) *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("submit_state_code"),
                    )
                }
                OutlinedTextField(
                    value = department,
                    onValueChange = { department = it },
                    label = { Text("Department / Agency *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("submit_department"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("City *") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f).testTag("submit_city"),
                    )
                    OutlinedTextField(
                        value = zipCode,
                        onValueChange = { zipCode = it.filter { c -> c.isDigit() }.take(5) },
                        label = { Text("ZIP") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (target !is RecordSubmissionTarget.AttachLinkToIncident) {
                Text("INCIDENT DETAILS", style = MonoDocketStyle, color = MaterialTheme.colorScheme.primary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(IncidentCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortLabel) },
                        )
                    }
                }
                OutlinedTextField(
                    value = incidentTitle,
                    onValueChange = { incidentTitle = it },
                    label = { Text("Incident Headline *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("submit_incident_title"),
                )
                OutlinedTextField(
                    value = docketNumber,
                    onValueChange = { docketNumber = it },
                    label = { Text("Court Docket / IA Case # (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Case Status", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CaseStatus.entries) { status ->
                        FilterChip(
                            selected = caseStatus == status,
                            onClick = { caseStatus = status },
                            label = { Text(status.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Objective Factual Summary *") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("submit_summary"),
                )
            }

            Text("SUPPORTING SOURCE REFERENCE", style = MonoDocketStyle, color = MaterialTheme.colorScheme.primary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(SourceOrigin.entries) { origin ->
                    FilterChip(
                        selected = sourceOrigin == origin,
                        onClick = { sourceOrigin = origin },
                        label = { Text(origin.shortLabel) },
                    )
                }
            }
            OutlinedTextField(
                value = sourceTitle,
                onValueChange = { sourceTitle = it },
                label = {
                    Text(
                        if (target is RecordSubmissionTarget.AttachLinkToIncident) "Document / Link Title *"
                        else "Reference Title (optional)"
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("submit_source_title"),
            )
            OutlinedTextField(
                value = sourcePublisher,
                onValueChange = { sourcePublisher = it },
                label = { Text("Publisher / Court / Platform (e.g. PACER, YouTube)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = sourceUrl,
                onValueChange = { sourceUrl = it },
                label = { Text("Reference URL (https://…) *") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth().testTag("submit_source_url"),
            )

            HorizontalDivider(thickness = 1.dp, color = civic.hairline)

            AntiSpamVerificationBlock(
                captcha = captcha,
                cooldownSeconds = cooldownSeconds,
                answer = captchaAnswer,
                onAnswerChange = { captchaAnswer = it },
            )

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = civic.alertSurface,
                    border = BorderStroke(1.dp, civic.alertInk.copy(alpha = 0.35f)),
                ) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = civic.alertInk,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Button(
                onClick = {
                    errorMessage = null
                    when (target) {
                        is RecordSubmissionTarget.AttachLinkToIncident -> onSubmitAttachLink(
                            target.incidentId,
                            sourceOrigin,
                            sourceTitle,
                            sourcePublisher,
                            sourceUrl,
                            captchaAnswer,
                        ) { err -> errorMessage = err }

                        is RecordSubmissionTarget.NewIncidentForOfficer -> onSubmitNewIncident(
                            target.officerId,
                            category,
                            incidentTitle,
                            docketNumber,
                            caseStatus,
                            summary,
                            sourceOrigin,
                            sourceTitle,
                            sourcePublisher,
                            sourceUrl,
                            captchaAnswer,
                        ) { err -> errorMessage = err }

                        is RecordSubmissionTarget.NewOfficerDossier -> onSubmitNewOfficer(
                            fullName,
                            badgeNumber,
                            department,
                            city,
                            stateCode,
                            zipCode,
                            category,
                            incidentTitle,
                            docketNumber,
                            caseStatus,
                            summary,
                            sourceOrigin,
                            sourceTitle,
                            sourcePublisher,
                            sourceUrl,
                            captchaAnswer,
                        ) { err -> errorMessage = err }
                    }
                },
                enabled = cooldownSeconds == 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("submit_record_confirm_btn"),
            ) {
                Text(
                    if (cooldownSeconds > 0) "Rate Limit Cooldown (${cooldownSeconds}s)"
                    else "Publish Anonymously to Local Ledger"
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmitIceReportBottomSheet(
    prefillCity: String?,
    prefillStateCode: String?,
    captcha: CaptchaChallenge,
    cooldownSeconds: Int,
    onDismiss: () -> Unit,
    onSubmit: (
        activityType: IceActivityType,
        city: String,
        stateCode: String,
        zipCode: String,
        neighborhood: String,
        description: String,
        sourceUrl: String,
        captchaAnswer: String,
        onError: (String) -> Unit,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val civic = LocalCivicColors.current

    var activityType by remember { mutableStateOf(IceActivityType.SIGHTING) }
    var city by remember { mutableStateOf(prefillCity.orEmpty()) }
    var stateCode by remember { mutableStateOf(prefillStateCode.orEmpty()) }
    var zipCode by remember { mutableStateOf("") }
    var neighborhood by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var sourceUrl by remember { mutableStateOf("") }
    var captchaAnswer by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Submit Anonymous ICE Activity Alert",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Reports are published immediately with a timestamp and tagged Community Reported until corroborated by community upvotes or legal aid observers.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text("ACTIVITY TYPE", style = MonoDocketStyle, color = MaterialTheme.colorScheme.primary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(IceActivityType.entries) { type ->
                    FilterChip(
                        selected = activityType == type,
                        onClick = { activityType = type },
                        label = { Text(type.shortLabel) },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("City *") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f).testTag("ice_submit_city"),
                )
                OutlinedTextField(
                    value = stateCode,
                    onValueChange = { stateCode = it.uppercase().take(2) },
                    label = { Text("State *") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f).testTag("ice_submit_state"),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = neighborhood,
                    onValueChange = { neighborhood = it },
                    label = { Text("Neighborhood / Cross-Street") },
                    singleLine = true,
                    modifier = Modifier.weight(1.5f).testTag("ice_submit_neighborhood"),
                )
                OutlinedTextField(
                    value = zipCode,
                    onValueChange = { zipCode = it.filter { c -> c.isDigit() }.take(5) },
                    label = { Text("ZIP") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.8f),
                )
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Factual Observation (vehicles, markings, time) *") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("ice_submit_description"),
            )

            OutlinedTextField(
                value = sourceUrl,
                onValueChange = { sourceUrl = it },
                label = { Text("Optional Video / Press / Hotline Link (https://…)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider(thickness = 1.dp, color = civic.hairline)

            AntiSpamVerificationBlock(
                captcha = captcha,
                cooldownSeconds = cooldownSeconds,
                answer = captchaAnswer,
                onAnswerChange = { captchaAnswer = it },
            )

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = civic.alertSurface,
                    border = BorderStroke(1.dp, civic.alertInk.copy(alpha = 0.35f)),
                ) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = civic.alertInk,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Button(
                onClick = {
                    errorMessage = null
                    onSubmit(
                        activityType,
                        city,
                        stateCode,
                        zipCode,
                        neighborhood,
                        description,
                        sourceUrl,
                        captchaAnswer,
                    ) { err -> errorMessage = err }
                },
                enabled = cooldownSeconds == 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ice_submit_confirm_btn"),
            ) {
                Text(
                    if (cooldownSeconds > 0) "Rate Limit Cooldown (${cooldownSeconds}s)"
                    else "Publish Anonymous Alert"
                )
            }
        }
    }
}

@Composable
private fun AntiSpamVerificationBlock(
    captcha: CaptchaChallenge,
    cooldownSeconds: Int,
    answer: String,
    onAnswerChange: (String) -> Unit,
) {
    val civic = LocalCivicColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, civic.hairline),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Filled.Shield,
                    contentDescription = null,
                    tint = civic.docketCobalt,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "SPAM PROTECTION (NO ACCOUNT NEEDED)",
                    style = MonoDocketStyle,
                    color = civic.docketCobalt,
                )
            }
            OutlinedTextField(
                value = answer,
                onValueChange = { onAnswerChange(it.filter { c -> c.isDigit() }.take(3)) },
                label = { Text(captcha.prompt) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("antispam_captcha_input"),
            )
            if (cooldownSeconds > 0) {
                Text(
                    text = "Rate limiter active: next submission unlocks in ${cooldownSeconds}s.",
                    style = MaterialTheme.typography.bodySmall,
                    color = civic.communityInk,
                )
            }
        }
    }
}
