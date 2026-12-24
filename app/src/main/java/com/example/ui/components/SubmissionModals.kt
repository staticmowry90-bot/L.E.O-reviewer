package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CaseStatus
import com.example.data.model.EvidentiaryStatus
import com.example.data.model.IceActivityType
import com.example.data.model.IncidentCategory
import com.example.data.model.SourceOrigin
import com.example.data.repository.BulkRecordImporter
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
        verificationStatus: EvidentiaryStatus,
        summary: String,
        dvChargeDetail: String,
        lautenbergFlag: Boolean,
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
        verificationStatus: EvidentiaryStatus,
        summary: String,
        dvChargeDetail: String,
        lautenbergFlag: Boolean,
        sourceOrigin: SourceOrigin,
        sourceTitle: String,
        sourcePublisher: String,
        sourceUrl: String,
        captchaAnswer: String,
        onError: (String) -> Unit,
    ) -> Unit,
    onSubmitBulkImport: (
        rawPayload: String,
        tagAsCommunityQueue: Boolean,
        captchaAnswer: String,
        onError: (String) -> Unit,
    ) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val civic = LocalCivicColors.current

    // 0 = Single Record, 1 = Import Public Records (CSV / JSON)
    var activeTab by remember { mutableStateOf(0) }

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
    var verificationStatus by remember { mutableStateOf(EvidentiaryStatus.PENDING_INDICTED) }
    var userManuallyPickedVerification by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf("") }
    var dvChargeDetail by remember { mutableStateOf("") }
    var lautenbergFlag by remember { mutableStateOf(false) }

    // Source link fields
    var sourceOrigin by remember { mutableStateOf(SourceOrigin.OFFICIAL_PUBLIC_RECORD) }
    var sourceTitle by remember { mutableStateOf("") }
    var sourcePublisher by remember { mutableStateOf("") }
    var sourceUrl by remember { mutableStateOf("") }

    // Bulk import fields
    var rawImportPayload by remember { mutableStateOf("") }
    var importedFileName by remember { mutableStateOf<String?>(null) }
    var tagAsCommunityQueue by remember { mutableStateOf(false) }

    // Anti-spam verification
    var captchaAnswer by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Zero-permission SAF document picker (Play Policy compliant — no READ_EXTERNAL_STORAGE)
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!text.isNullOrBlank()) {
                    rawImportPayload = text
                    importedFileName = uri.lastPathSegment?.substringAfterLast('/') ?: "selected_file"
                    errorMessage = null
                } else {
                    errorMessage = "The selected file is empty."
                }
            } catch (_: Exception) {
                errorMessage = "Could not read selected file. Try pasting CSV or JSON text directly."
            }
        }
    }

    val bulkPreview = remember(rawImportPayload) {
        if (rawImportPayload.isBlank()) null else BulkRecordImporter.parse(rawImportPayload)
    }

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
                text = if (activeTab == 1) {
                    "Import Public Records (CSV / JSON)"
                } else {
                    when (target) {
                        is RecordSubmissionTarget.AttachLinkToIncident -> "Attach Public Record / Link"
                        is RecordSubmissionTarget.NewIncidentForOfficer -> "Log Incident for ${target.officerName}"
                        is RecordSubmissionTarget.NewOfficerDossier -> "Submit Officer Record / Link"
                    }
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("submit_modal_mode_tabs"),
            ) {
                SegmentedButton(
                    selected = activeTab == 0,
                    onClick = {
                        activeTab = 0
                        errorMessage = null
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("tab_single_record"),
                ) {
                    Text("Single Record", maxLines = 1)
                }
                SegmentedButton(
                    selected = activeTab == 1,
                    onClick = {
                        activeTab = 1
                        errorMessage = null
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("tab_import_public_records"),
                ) {
                    Text("Import Public Records", maxLines = 1)
                }
            }

            if (activeTab == 0) {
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
                            label = { Text("State (e.g. ME) *") },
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
                                onClick = {
                                    caseStatus = status
                                    if (!userManuallyPickedVerification) {
                                        verificationStatus = EvidentiaryStatus.infer(
                                            explicitKey = null,
                                            caseStatus = status,
                                        )
                                    }
                                },
                                label = { Text(status.label) },
                            )
                        }
                    }

                    Text("Evidentiary Verification Standard", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(EvidentiaryStatus.entries) { tier ->
                            FilterChip(
                                selected = verificationStatus == tier,
                                onClick = {
                                    verificationStatus = tier
                                    userManuallyPickedVerification = true
                                },
                                label = { Text(tier.label) },
                                modifier = Modifier.testTag("submit_verif_${tier.name.lowercase()}"),
                            )
                        }
                    }
                    EvidentiaryStatusBadge(
                        status = verificationStatus,
                        showSubtitleTag = true,
                    )

                    OutlinedTextField(
                        value = summary,
                        onValueChange = { summary = it },
                        label = { Text("Objective Factual Summary *") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("submit_summary"),
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = if (category == IncidentCategory.DOMESTIC_VIOLENCE || lautenbergFlag) {
                            civic.alertSurface.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (category == IncidentCategory.DOMESTIC_VIOLENCE || lautenbergFlag) {
                                civic.alertInk.copy(alpha = 0.4f)
                            } else {
                                civic.hairline
                            },
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "DOMESTIC VIOLENCE & FIREARM PROHIBITION (OPTIONAL)",
                                style = MonoDocketStyle,
                                color = civic.alertInk,
                            )
                            OutlinedTextField(
                                value = dvChargeDetail,
                                onValueChange = { dvChargeDetail = it },
                                label = { Text("DV Charge, PFA, or Restraining Order Details") },
                                singleLine = false,
                                maxLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("submit_dv_charge_detail"),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "Lautenberg Firearm Prohibition",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Federal firearm prohibition under 18 U.S.C. § 922(g)(9)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = lautenbergFlag,
                                    onCheckedChange = { lautenbergFlag = it },
                                    modifier = Modifier.testTag("submit_lautenberg_switch"),
                                )
                            }
                        }
                    }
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
                    label = { Text("Publisher / Court / Platform (e.g. MCJA, BDN, PACER)") },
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
            } else {
                // Bulk Import Tab (CSV / JSON) — Zero Account Required
                Text(
                    text = "Upload or paste structured CSV/JSON spreadsheets from FOAA/FOIA releases, MCJA/POST rosters, or news archives. Every row MUST include a valid source_url citation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            documentPickerLauncher.launch(
                                arrayOf(
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "application/json",
                                    "text/plain",
                                    "*/*",
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("bulk_pick_file_btn"),
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload CSV / JSON", maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            rawImportPayload = BulkRecordImporter.SAMPLE_CSV_TEMPLATE
                            importedFileName = "maine_foaa_sample.csv"
                            errorMessage = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bulk_load_sample_csv"),
                    ) {
                        Text("Load Sample CSV", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            rawImportPayload = BulkRecordImporter.SAMPLE_JSON_TEMPLATE
                            importedFileName = "maine_mcja_sample.json"
                            errorMessage = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bulk_load_sample_json"),
                    ) {
                        Text("Load Sample JSON", maxLines = 1)
                    }
                }

                if (!importedFileName.isNullOrBlank()) {
                    Text(
                        text = "LOADED SOURCE: $importedFileName",
                        style = MonoDocketStyle,
                        color = civic.docketCobalt,
                    )
                }

                OutlinedTextField(
                    value = rawImportPayload,
                    onValueChange = { rawImportPayload = it },
                    label = { Text("Paste CSV or JSON rows (requires source_url column) *") },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bulk_import_payload_input"),
                )

                Text(
                    text = "Required columns: officer_name, department, state_code, incident_title, source_url. Optional: badge_number, city, zip_code, category, date, docket_number, case_status, verification_status, summary, source_publisher.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (bulkPreview != null) {
                    val hasValid = bulkPreview.validRows.isNotEmpty()
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bulk_import_preview_card"),
                        shape = RoundedCornerShape(8.dp),
                        color = if (hasValid) civic.verifiedSurface else civic.alertSurface,
                        border = BorderStroke(
                            1.dp,
                            if (hasValid) civic.verifiedInk.copy(alpha = 0.35f) else civic.alertInk.copy(alpha = 0.35f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (hasValid) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = if (hasValid) civic.verifiedInk else civic.alertInk,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "${bulkPreview.formatDetected} · ${bulkPreview.validRows.size} valid row(s) ready" +
                                        if (bulkPreview.rowErrors.isNotEmpty()) " · ${bulkPreview.rowErrors.size} skipped" else "",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (hasValid) civic.verifiedInk else civic.alertInk,
                                )
                            }
                            bulkPreview.rowErrors.take(3).forEach { err ->
                                Text(
                                    text = "• $err",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = civic.alertInk,
                                )
                            }
                        }
                    }
                }

                Text("IMPORT DESTINATION", style = MonoDocketStyle, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !tagAsCommunityQueue,
                        onClick = { tagAsCommunityQueue = false },
                        label = { Text("Local Ledger (Direct)") },
                        modifier = Modifier.testTag("bulk_dest_local"),
                    )
                    FilterChip(
                        selected = tagAsCommunityQueue,
                        onClick = { tagAsCommunityQueue = true },
                        label = { Text("Community Review Queue") },
                        modifier = Modifier.testTag("bulk_dest_queue"),
                    )
                }
            }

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
                    if (activeTab == 1) {
                        onSubmitBulkImport(
                            rawImportPayload,
                            tagAsCommunityQueue,
                            captchaAnswer,
                        ) { err -> errorMessage = err }
                    } else {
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
                                verificationStatus,
                                summary,
                                dvChargeDetail,
                                lautenbergFlag,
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
                                verificationStatus,
                                summary,
                                dvChargeDetail,
                                lautenbergFlag,
                                sourceOrigin,
                                sourceTitle,
                                sourcePublisher,
                                sourceUrl,
                                captchaAnswer,
                            ) { err -> errorMessage = err }
                        }
                    }
                },
                enabled = cooldownSeconds == 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("submit_record_confirm_btn"),
            ) {
                Text(
                    when {
                        cooldownSeconds > 0 -> "Rate Limit Cooldown (${cooldownSeconds}s)"
                        activeTab == 1 -> {
                            val validCount = bulkPreview?.validRows?.size ?: 0
                            if (validCount > 0) "Import $validCount Record${if (validCount == 1) "" else "s"} Anonymously"
                            else "Validate & Import Records"
                        }
                        else -> "Publish Anonymously to Local Ledger"
                    }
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
