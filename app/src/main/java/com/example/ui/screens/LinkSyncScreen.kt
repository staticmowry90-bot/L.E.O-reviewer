package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.LinkedDeviceInfo
import com.example.data.sync.QrCodeMatrix
import com.example.data.sync.SyncDatabaseTarget
import com.example.data.sync.SyncMergeSummary
import com.example.ui.theme.LocalCivicColors
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.MonoDocketStyle
import com.example.ui.viewmodel.CloudSyncUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkSyncScreen(
    syncUiState: CloudSyncUiState,
    linkedDevices: List<LinkedDeviceInfo>,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onSelectDatabaseTarget: (SyncDatabaseTarget) -> Unit,
    onRenameDevice: (deviceId: String, newName: String) -> Unit,
    onUnlinkDevice: (deviceId: String) -> Unit,
    onExportSyncBundle: (onReady: (String) -> Unit) -> Unit,
    onImportSyncBundle: (rawJson: String, onDone: (Boolean, String) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val civic = LocalCivicColors.current

    var renameTarget by remember { mutableStateOf<LinkedDeviceInfo?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var unlinkTarget by remember { mutableStateOf<LinkedDeviceInfo?>(null) }

    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var pasteBundleJson by rememberSaveable { mutableStateOf("") }
    var bundleStatusMessage by remember { mutableStateOf<String?>(null) }
    var bundleStatusSuccess by remember { mutableStateOf(true) }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val json = pendingExportJson
        pendingExportJson = null
        if (uri != null && !json.isNullOrBlank()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(json.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                bundleStatusSuccess = true
                bundleStatusMessage = "Exported JSON sync bundle to device storage."
                onShowMessage("Exported JSON sync bundle successfully.")
            }.onFailure { err ->
                bundleStatusSuccess = false
                bundleStatusMessage = "Could not write JSON file: ${err.message}"
                onShowMessage("Failed to save JSON sync bundle.")
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { content ->
                if (!content.isNullOrBlank()) {
                    onImportSyncBundle(content) { ok, msg ->
                        bundleStatusSuccess = ok
                        bundleStatusMessage = msg
                    }
                } else {
                    bundleStatusSuccess = false
                    bundleStatusMessage = "Selected JSON file was empty."
                }
            }.onFailure { err ->
                bundleStatusSuccess = false
                bundleStatusMessage = "Could not read selected file: ${err.message}"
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
                .testTag("link_sync_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Header & Zero-Login Offline Guarantee Banner
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Link & Sync",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Synchronize your dossiers, ICE oversight records, alerts, and votes across mobile and the L.E.O reviewer web app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        color = civic.verifiedSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, civic.verifiedInk.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Storage,
                                contentDescription = null,
                                tint = civic.verifiedInk,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Offline-first & zero-login browsing: All 50-state records and local submissions stay stored in on-device SQLite even when signed out.",
                                style = MaterialTheme.typography.bodySmall,
                                color = civic.verifiedInk,
                            )
                        }
                    }
                }
            }

            // 2. Google Sign-In & Real-Time Cloud Sync Card
            item {
                CloudSyncAccountCard(
                    syncUiState = syncUiState,
                    onSignInWithGoogle = onSignInWithGoogle,
                    onSignOut = onSignOut,
                    onSyncNow = onSyncNow,
                    onSelectDatabaseTarget = onSelectDatabaseTarget,
                )
            }

            // 3. Linked Devices Card (shown when signed in)
            if (syncUiState.isSignedIn) {
                item {
                    LinkedDevicesCard(
                        devices = linkedDevices,
                        onRequestRename = { dev ->
                            renameTarget = dev
                            renameDraft = dev.deviceName
                        },
                        onRequestUnlink = { dev ->
                            unlinkTarget = dev
                        },
                    )
                }
            }

            // 4. QR Pairing Link Card
            item {
                QrPairingCard(
                    pairingUrl = syncUiState.pairingUrl,
                    isSignedIn = syncUiState.isSignedIn,
                    onCopyLink = {
                        copyTextToClipboard(context, "L.E.O reviewer Pairing Link", syncUiState.pairingUrl)
                        onShowMessage("Pairing link copied to clipboard.")
                    },
                    onShareLink = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "L.E.O reviewer Device Pairing Link")
                            putExtra(Intent.EXTRA_TEXT, syncUiState.pairingUrl)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(intent, "Share Pairing Link"))
                        }.onFailure {
                            onShowMessage("Unable to open share sheet on this device.")
                        }
                    },
                )
            }

            // 5. Zero-Account JSON Sync Bundle Export / Import-Merge Card
            item {
                OfflineJsonBundleCard(
                    pasteBundleJson = pasteBundleJson,
                    onPasteBundleChange = { pasteBundleJson = it },
                    statusMessage = bundleStatusMessage,
                    statusSuccess = bundleStatusSuccess,
                    onExportFile = {
                        onExportSyncBundle { json ->
                            pendingExportJson = json
                            val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                            exportFileLauncher.launch("leo-reviewer-sync-$dateStamp.json")
                        }
                    },
                    onCopyJson = {
                        onExportSyncBundle { json ->
                            copyTextToClipboard(context, "L.E.O reviewer JSON Sync Bundle", json)
                            bundleStatusSuccess = true
                            bundleStatusMessage = "Copied JSON sync bundle (${json.length} chars) to clipboard."
                            onShowMessage("JSON sync bundle copied to clipboard.")
                        }
                    },
                    onImportFile = {
                        importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onMergePastedJson = {
                        if (pasteBundleJson.isBlank()) {
                            bundleStatusSuccess = false
                            bundleStatusMessage = "Paste a JSON sync bundle or choose a file first."
                        } else {
                            onImportSyncBundle(pasteBundleJson) { ok, msg ->
                                bundleStatusSuccess = ok
                                bundleStatusMessage = msg
                                if (ok) pasteBundleJson = ""
                            }
                        }
                    },
                )
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    // Rename Linked Device Dialog
    val devToRename = renameTarget
    if (devToRename != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Linked Device") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Update the label shown across your synced mobile and web sessions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = renameDraft,
                        onValueChange = { renameDraft = it.take(100) },
                        label = { Text("Device Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rename_device_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = renameDraft.trim()
                        if (cleaned.isNotEmpty()) {
                            onRenameDevice(devToRename.id, cleaned)
                            renameTarget = null
                        }
                    },
                    modifier = Modifier.testTag("rename_device_confirm_btn"),
                ) {
                    Text("Save Name")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    // Unlink Device Confirmation Dialog
    val devToUnlink = unlinkTarget
    if (devToUnlink != null) {
        AlertDialog(
            onDismissRequest = { unlinkTarget = null },
            title = { Text("Unlink Device?") },
            text = {
                Text(
                    text = "Remove \"${devToUnlink.deviceName}\" from your synced devices list? Local offline records already stored on that device will not be deleted.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUnlinkDevice(devToUnlink.id)
                        unlinkTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("unlink_device_confirm_btn"),
                ) {
                    Text("Unlink")
                }
            },
            dismissButton = {
                TextButton(onClick = { unlinkTarget = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CloudSyncAccountCard(
    syncUiState: CloudSyncUiState,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onSelectDatabaseTarget: (SyncDatabaseTarget) -> Unit,
) {
    val civic = LocalCivicColors.current

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = if (syncUiState.isSignedIn) civic.verifiedSurface else civic.docketCobaltSurface,
                        shape = CircleShape,
                    ) {
                        Icon(
                            imageVector = if (syncUiState.isSignedIn) Icons.Filled.CloudDone else Icons.Filled.CloudSync,
                            contentDescription = null,
                            tint = if (syncUiState.isSignedIn) civic.verifiedInk else civic.docketCobalt,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(22.dp),
                        )
                    }
                    Column {
                        Text(
                            text = if (syncUiState.isSignedIn) "Google Cloud Sync Active" else "Cross-Device Cloud Sync",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Firebase Project: my-app-491819",
                            style = MonoDocketStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    color = if (syncUiState.isSignedIn) civic.verifiedSurface else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = if (syncUiState.isSignedIn) "LINKED" else "LOCAL ONLY",
                        style = MonoBadgeStyle,
                        color = if (syncUiState.isSignedIn) civic.verifiedInk else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            if (!syncUiState.isSignedIn) {
                Text(
                    text = "Sign in with Google to merge your private dossiers, appended incidents/citations, ICE activity alerts, votes, and ICE misconduct dossiers under /users/{uid}/ with the L.E.O reviewer web app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Button(
                    onClick = onSignInWithGoogle,
                    enabled = !syncUiState.isAuthBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sync_google_signin_btn"),
                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp),
                ) {
                    if (syncUiState.isAuthBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Connecting to Google…")
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Login,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign in with Google")
                    }
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = syncUiState.userDisplayName?.takeIf { it.isNotBlank() } ?: "Google Account",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (!syncUiState.userEmail.isNullOrBlank()) {
                            Text(
                                text = syncUiState.userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = if (syncUiState.lastSyncedMillis > 0L) {
                                "Last synced: ${formatSyncTimestamp(syncUiState.lastSyncedMillis)}"
                            } else {
                                "Not merged yet — tap Sync Now to merge local & cloud records"
                            },
                            style = MonoDocketStyle,
                            color = civic.docketCobalt,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onSyncNow,
                        enabled = !syncUiState.isSyncing && !syncUiState.isAuthBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sync_now_btn"),
                    ) {
                        if (syncUiState.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Syncing…")
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync Now")
                        }
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        enabled = !syncUiState.isAuthBusy && !syncUiState.isSyncing,
                        modifier = Modifier.testTag("sync_signout_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }

                val summary = syncUiState.lastMergeSummary
                if (summary != null) {
                    MergeSummaryCallout(summary = summary)
                }
            }

            if (!syncUiState.syncError.isNullOrBlank()) {
                Surface(
                    color = civic.alertSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, civic.alertInk.copy(alpha = 0.4f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = civic.alertInk,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = syncUiState.syncError,
                            style = MaterialTheme.typography.bodySmall,
                            color = civic.alertInk,
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = civic.hairline)

            // Firestore Database Target Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Firestore Sync Target",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = syncUiState.selectedDatabaseTarget == SyncDatabaseTarget.COMPANION_WEB_SHARED,
                        onClick = { onSelectDatabaseTarget(SyncDatabaseTarget.COMPANION_WEB_SHARED) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("sync_db_companion_web"),
                    ) {
                        Text("Companion Web DB", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    SegmentedButton(
                        selected = syncUiState.selectedDatabaseTarget == SyncDatabaseTarget.ANDROID_PROVISIONED,
                        onClick = { onSelectDatabaseTarget(SyncDatabaseTarget.ANDROID_PROVISIONED) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("sync_db_android_applet"),
                    ) {
                        Text("Android Applet DB", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(
                    text = "Active DB: ${syncUiState.activeDatabaseId}",
                    style = MonoDocketStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MergeSummaryCallout(summary: SyncMergeSummary) {
    val civic = LocalCivicColors.current
    val pushedTotal = summary.pushedDossiers + summary.pushedIncidents + summary.pushedLinks +
        summary.pushedIceReports + summary.pushedIceVotes + summary.pushedIceMisconduct
    val pulledTotal = summary.pulledDossiers + summary.pulledIncidents + summary.pulledLinks +
        summary.pulledIceReports + summary.pulledIceVotes + summary.pulledIceMisconduct

    Surface(
        color = civic.verifiedSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, civic.verifiedInk.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = civic.verifiedInk,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Merge Complete — Pushed $pushedTotal • Pulled $pulledTotal",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = civic.verifiedInk,
                )
            }
            Text(
                text = "Dossiers: ${summary.pushedDossiers}/${summary.pulledDossiers} • Incidents: ${summary.pushedIncidents}/${summary.pulledIncidents} • Citations: ${summary.pushedLinks}/${summary.pulledLinks} • ICE Alerts/Votes/Dossiers: ${summary.pushedIceReports + summary.pushedIceVotes + summary.pushedIceMisconduct}/${summary.pulledIceReports + summary.pulledIceVotes + summary.pulledIceMisconduct}",
                style = MaterialTheme.typography.bodySmall,
                color = civic.verifiedInk,
            )
        }
    }
}

@Composable
private fun LinkedDevicesCard(
    devices: List<LinkedDeviceInfo>,
    onRequestRename: (LinkedDeviceInfo) -> Unit,
    onRequestUnlink: (LinkedDeviceInfo) -> Unit,
) {
    val civic = LocalCivicColors.current

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, civic.hairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Devices,
                    contentDescription = null,
                    tint = civic.docketCobalt,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Linked Devices (${devices.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (devices.isEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Tap Sync Now to register this Android device under /users/{uid}/devices.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                devices.forEachIndexed { idx, device ->
                    if (idx > 0) {
                        HorizontalDivider(thickness = 1.dp, color = civic.hairline)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (device.platform.equals("android", ignoreCase = true)) {
                                    Icons.Filled.Smartphone
                                } else {
                                    Icons.Filled.Laptop
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = device.deviceName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (device.isCurrentDevice) {
                                        Surface(
                                            color = civic.verifiedSurface,
                                            shape = RoundedCornerShape(999.dp),
                                        ) {
                                            Text(
                                                text = "THIS DEVICE",
                                                style = MonoBadgeStyle,
                                                color = civic.verifiedInk,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${device.platform.uppercase(Locale.US)} • Last synced ${
                                        if (device.lastSyncedAtMillis > 0L) formatSyncTimestamp(device.lastSyncedAtMillis) else "Pending"
                                    }",
                                    style = MonoDocketStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onRequestRename(device) },
                                modifier = Modifier.testTag("rename_device_${device.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Rename ${device.deviceName}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = { onRequestUnlink(device) },
                                modifier = Modifier.testTag("unlink_device_${device.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LinkOff,
                                    contentDescription = "Unlink ${device.deviceName}",
                                    tint = civic.alertInk,
                                    modifier = Modifier.size(20.dp),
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
private fun QrPairingCard(
    pairingUrl: String,
    isSignedIn: Boolean,
    onCopyLink: () -> Unit,
    onShareLink: () -> Unit,
) {
    val civic = LocalCivicColors.current
    val qrMatrix = remember(pairingUrl) {
        QrCodeMatrix.encode(pairingUrl)
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, civic.hairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.QrCode2,
                    contentDescription = null,
                    tint = civic.docketCobalt,
                    modifier = Modifier.size(22.dp),
                )
                Column {
                    Text(
                        text = "QR Device Pairing Link",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (isSignedIn) {
                            "Scan on your desktop or second phone, then sign into the same Google account to sync immediately."
                        } else {
                            "Scan to open the L.E.O reviewer web companion and exchange offline JSON sync bundles."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Crisp scannable QR matrix with mandatory white quiet zone
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, civic.hairline),
                    modifier = Modifier
                        .size(204.dp)
                        .testTag("qr_pairing_canvas"),
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .aspectRatio(1f),
                    ) {
                        val count = qrMatrix.size
                        if (count <= 0) return@Canvas
                        drawRect(color = Color.White, size = size)
                        val cellW = size.width / count
                        val cellH = size.height / count
                        for (row in 0 until count) {
                            for (col in 0 until count) {
                                if (qrMatrix[row][col]) {
                                    drawRect(
                                        color = Color.Black,
                                        topLeft = Offset(col * cellW, row * cellH),
                                        size = Size(cellW + 0.5f, cellH + 0.5f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = pairingUrl,
                    style = MonoDocketStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onCopyLink,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_pairing_link_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy Link")
                }
                Button(
                    onClick = onShareLink,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_pairing_link_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Link")
                }
            }
        }
    }
}

@Composable
private fun OfflineJsonBundleCard(
    pasteBundleJson: String,
    onPasteBundleChange: (String) -> Unit,
    statusMessage: String?,
    statusSuccess: Boolean,
    onExportFile: () -> Unit,
    onCopyJson: () -> Unit,
    onImportFile: () -> Unit,
    onMergePastedJson: () -> Unit,
) {
    val civic = LocalCivicColors.current

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, civic.hairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Storage,
                    contentDescription = null,
                    tint = civic.databaseInk,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text(
                        text = "Zero-Account JSON Sync Bundle",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Export or import-merge dossiers, incidents, citations, ICE alerts, votes, and ICE misconduct dossiers without any cloud account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onExportFile,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_bundle_file_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export JSON")
                }
                OutlinedButton(
                    onClick = onCopyJson,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_bundle_json_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy JSON")
                }
            }

            HorizontalDivider(thickness = 1.dp, color = civic.hairline)

            OutlinedButton(
                onClick = onImportFile,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("import_bundle_file_btn"),
            ) {
                Icon(
                    imageVector = Icons.Filled.FileUpload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Import & Merge .JSON Bundle File")
            }

            OutlinedTextField(
                value = pasteBundleJson,
                onValueChange = onPasteBundleChange,
                label = { Text("Or paste JSON sync bundle") },
                placeholder = { Text("{\"bundleVersion\":\"leo-reviewer-sync-v1\", ...}") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("paste_bundle_json_input"),
            )

            Button(
                onClick = onMergePastedJson,
                enabled = pasteBundleJson.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sync_merge_bundle_btn"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Sync,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Merge Pasted JSON Bundle")
            }

            if (!statusMessage.isNullOrBlank()) {
                val bg = if (statusSuccess) civic.verifiedSurface else civic.alertSurface
                val fg = if (statusSuccess) civic.verifiedInk else civic.alertInk
                Surface(
                    color = bg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = fg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun formatSyncTimestamp(millis: Long): String {
    val formatter = SimpleDateFormat("MMM d, h:mm a", Locale.US)
    return formatter.format(Date(millis))
}
