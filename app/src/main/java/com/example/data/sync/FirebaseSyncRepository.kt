package com.example.data.sync

import android.content.Context
import android.os.Build
import com.example.R
import com.example.data.local.CivicDao
import com.example.data.local.IceMisconductEntity
import com.example.data.local.IceReportEntity
import com.example.data.local.IncidentEntity
import com.example.data.local.OfficerEntity
import com.example.data.local.SourceLinkEntity
import com.example.data.model.EvidentiaryStatus
import com.example.data.model.IceMisconductSourceLink
import com.example.data.model.LinkedDeviceInfo
import com.example.data.model.SourceOrigin
import com.example.data.repository.CivicRepository
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class SyncDatabaseTarget {
    COMPANION_WEB_SHARED,
    ANDROID_PROVISIONED,
}

data class SyncMergeSummary(
    val pushedDossiers: Int = 0,
    val pulledDossiers: Int = 0,
    val pushedIncidents: Int = 0,
    val pulledIncidents: Int = 0,
    val pushedLinks: Int = 0,
    val pulledLinks: Int = 0,
    val pushedIceReports: Int = 0,
    val pulledIceReports: Int = 0,
    val pushedIceVotes: Int = 0,
    val pulledIceVotes: Int = 0,
    val pushedIceMisconduct: Int = 0,
    val pulledIceMisconduct: Int = 0,
    val databaseId: String = "",
) {
    val totalSynced: Int
        get() = pushedDossiers + pulledDossiers + pushedIncidents + pulledIncidents +
            pushedLinks + pulledLinks + pushedIceReports + pulledIceReports +
            pushedIceVotes + pulledIceVotes + pushedIceMisconduct + pulledIceMisconduct
}

class FirebaseSyncRepository(
    private val context: Context,
    private val dao: CivicDao,
    private val civicRepository: CivicRepository,
) {
    private val prefs by lazy {
        context.getSharedPreferences(SYNC_PREFS, Context.MODE_PRIVATE)
    }

    val androidProvisionedDatabaseId: String
        get() = context.getString(R.string.firestore_database_id)

    val companionWebDatabaseId: String
        get() = context.getString(R.string.web_sync_firestore_database_id)

    fun getSelectedDatabaseTarget(): SyncDatabaseTarget {
        val raw = prefs.getString(KEY_DB_TARGET, SyncDatabaseTarget.COMPANION_WEB_SHARED.name)
        return runCatching { SyncDatabaseTarget.valueOf(raw ?: "") }
            .getOrDefault(SyncDatabaseTarget.COMPANION_WEB_SHARED)
    }

    fun setSelectedDatabaseTarget(target: SyncDatabaseTarget) {
        prefs.edit().putString(KEY_DB_TARGET, target.name).apply()
    }

    fun activeDatabaseId(): String = when (getSelectedDatabaseTarget()) {
        SyncDatabaseTarget.COMPANION_WEB_SHARED -> companionWebDatabaseId
        SyncDatabaseTarget.ANDROID_PROVISIONED -> androidProvisionedDatabaseId
    }

    private fun firestore(): FirebaseFirestore =
        FirebaseFirestore.getInstance(activeDatabaseId())

    fun getOrCreateLocalDeviceId(): String {
        val existing = prefs.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = "android-${UUID.randomUUID().toString().take(12)}"
        prefs.edit().putString(KEY_DEVICE_ID, created).apply()
        return created
    }

    fun getLocalDeviceName(): String {
        val stored = prefs.getString(KEY_DEVICE_NAME, null)
        if (!stored.isNullOrBlank()) return stored
        val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
        val model = Build.MODEL.orEmpty()
        val computed = "$manufacturer $model".trim().ifBlank { "Android Device" }.take(60)
        prefs.edit().putString(KEY_DEVICE_NAME, computed).apply()
        return computed
    }

    fun setLocalDeviceName(name: String) {
        val cleaned = name.trim().take(100)
        if (cleaned.isNotEmpty()) {
            prefs.edit().putString(KEY_DEVICE_NAME, cleaned).apply()
        }
    }

    fun getLastSyncedMillis(): Long = prefs.getLong(KEY_LAST_SYNCED_MS, 0L)

    private fun recordLastSyncedNow() {
        prefs.edit().putLong(KEY_LAST_SYNCED_MS, System.currentTimeMillis()).apply()
    }

    fun buildPairingUrl(uid: String?): String {
        val dbId = activeDatabaseId()
        val devId = getOrCreateLocalDeviceId()
        val base = "https://leo-reviewer.web.app/sync"
        return if (!uid.isNullOrBlank()) {
            "$base?project=my-app-491819&db=$dbId&pairDevice=$devId&mode=google"
        } else {
            "$base?project=my-app-491819&db=$dbId&mode=bundle"
        }
    }

    private fun requireUserId(): String {
        val uid = Firebase.auth.currentUser?.uid
        require(!uid.isNullOrBlank()) { "Sign in with Google to use cloud sync." }
        return uid
    }

    fun observeLinkedDevices(uid: String): Flow<Result<List<LinkedDeviceInfo>>> {
        if (uid.isBlank()) return flowOf(Result.success(emptyList()))
        val path = "users/$uid/devices"
        val currentDevId = getOrCreateLocalDeviceId()
        return firestore()
            .collection(path)
            .whereEqualTo("ownerId", uid)
            .limit(100)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    val name = doc.getString("deviceName") ?: return@mapNotNull null
                    val ownerId = doc.getString("ownerId") ?: uid
                    val platform = doc.getString("platform") ?: "web"
                    val createdTs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    val syncedTs = doc.getTimestamp("lastSyncedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    LinkedDeviceInfo(
                        id = doc.id,
                        ownerId = ownerId,
                        deviceName = name,
                        platform = platform,
                        createdAtMillis = createdTs?.toDate()?.time ?: 0L,
                        lastSyncedAtMillis = syncedTs?.toDate()?.time ?: 0L,
                        isCurrentDevice = doc.id == currentDevId,
                    )
                }.sortedByDescending { it.lastSyncedAtMillis }
                Result.success(list)
            }
            .catch { throwable ->
                val firestoreEx = FirestoreErrorHandler.findFirestoreException(throwable)
                if (throwable is CancellationException && firestoreEx == null) {
                    throw throwable
                }
                val err = firestoreEx ?: throwable
                val msg = FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.LIST, path)
                emit(Result.failure(IllegalStateException(msg, err)))
            }
    }

    suspend fun registerOrHeartbeatDevice(customName: String? = null): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val deviceId = getOrCreateLocalDeviceId()
        if (!customName.isNullOrBlank()) setLocalDeviceName(customName)
        val deviceName = getLocalDeviceName()
        val path = "users/$uid/devices/$deviceId"
        return try {
            val docRef = firestore().document(path)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "deviceName" to deviceName,
                        "platform" to "android",
                        "lastSyncedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "ownerId" to uid,
                        "deviceName" to deviceName,
                        "platform" to "android",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "lastSyncedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.WRITE, path)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun renameDevice(deviceId: String, newName: String): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val cleaned = newName.trim().take(100)
        if (cleaned.isEmpty()) return Result.failure(IllegalArgumentException("Device name cannot be empty."))
        val path = "users/$uid/devices/$deviceId"
        return try {
            firestore().document(path).update(
                mapOf(
                    "deviceName" to cleaned,
                    "lastSyncedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            if (deviceId == getOrCreateLocalDeviceId()) {
                setLocalDeviceName(cleaned)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.UPDATE, path)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun unlinkDevice(deviceId: String): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val path = "users/$uid/devices/$deviceId"
        return try {
            firestore().document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.DELETE, path)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    // --- Real-time push helpers (called best-effort after local Room mutations when signed in) ---

    suspend fun pushDossierToCloud(
        officer: OfficerEntity,
        incident: IncidentEntity,
        source: SourceLinkEntity,
        destination: String = "local",
    ): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.success(Unit)
        val safeUrl = CivicRepository.normalizeHttpsUrl(source.url)
        if (!safeUrl.startsWith("https://")) return Result.success(Unit)
        val path = "users/$uid/dossiers/${officer.id}"
        return try {
            val docRef = firestore().document(path)
            val existing = docRef.get().await()
            val payload = linkedMapOf<String, Any>(
                "ownerId" to uid,
                "fullName" to officer.fullName.take(160),
                "badgeNumber" to officer.badgeNumber.take(64),
                "department" to officer.department.take(200),
                "city" to officer.city.take(100),
                "stateCode" to officer.stateCode.take(16),
                "zipCode" to officer.zipCode.take(16),
                "rank" to officer.rank.take(80),
                "employmentStatus" to officer.employmentStatus.take(40),
                "yearsOfService" to officer.yearsOfService.coerceIn(0, 80),
                "destination" to destination,
                "incidentId" to incident.id.take(128),
                "category" to incident.category.take(64),
                "incidentTitle" to incident.title.take(300),
                "date" to incident.date.take(32),
                "docketNumber" to incident.docketNumber.take(120),
                "caseStatus" to incident.caseStatus.take(64),
                "verificationStatus" to incident.verificationStatus.ifBlank { EvidentiaryStatus.VERIFIED_NEWS_ACCUSATION.name }.take(64),
                "summary" to incident.summary.take(4000),
                "dvChargeDetail" to incident.dvChargeDetail.take(1000),
                "lautenbergFlag" to incident.lautenbergFlag,
                "sourceId" to source.id.take(128),
                "sourceOrigin" to source.origin.take(64),
                "sourceTitle" to source.title.take(300),
                "sourcePublisher" to source.publisher.take(200),
                "sourceUrl" to safeUrl.take(1024),
                "publishedDate" to source.publishedDate.take(32),
                "isCommunitySubmitted" to source.isCommunitySubmitted,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (existing.exists()) {
                val created = existing.getTimestamp("createdAt")
                if (created != null) payload["createdAt"] = created else payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.WRITE, path)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun pushAppendedIncidentToCloud(
        incident: IncidentEntity,
        source: SourceLinkEntity,
    ): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.success(Unit)
        val safeUrl = CivicRepository.normalizeHttpsUrl(source.url)
        if (!safeUrl.startsWith("https://")) return Result.success(Unit)
        val path = "users/$uid/appendedIncidents/${incident.id}"
        return try {
            val docRef = firestore().document(path)
            val existing = docRef.get().await()
            val payload = linkedMapOf<String, Any>(
                "ownerId" to uid,
                "officerId" to incident.officerId.take(128),
                "incidentId" to incident.id.take(128),
                "category" to incident.category.take(64),
                "title" to incident.title.take(300),
                "date" to incident.date.take(32),
                "docketNumber" to incident.docketNumber.take(120),
                "caseStatus" to incident.caseStatus.take(64),
                "verificationStatus" to incident.verificationStatus.ifBlank { EvidentiaryStatus.VERIFIED_NEWS_ACCUSATION.name }.take(64),
                "summary" to incident.summary.take(4000),
                "dvChargeDetail" to incident.dvChargeDetail.take(1000),
                "lautenbergFlag" to incident.lautenbergFlag,
                "sourceId" to source.id.take(128),
                "sourceOrigin" to source.origin.take(64),
                "sourceTitle" to source.title.take(300),
                "sourcePublisher" to source.publisher.take(200),
                "sourceUrl" to safeUrl.take(1024),
                "publishedDate" to source.publishedDate.take(32),
                "isCommunitySubmitted" to source.isCommunitySubmitted,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            payload["createdAt"] = existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.WRITE, path)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun pushAppendedLinkToCloud(source: SourceLinkEntity): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.success(Unit)
        val safeUrl = CivicRepository.normalizeHttpsUrl(source.url)
        if (!safeUrl.startsWith("https://")) return Result.success(Unit)
        val path = "users/$uid/appendedLinks/${source.id}"
        return try {
            val docRef = firestore().document(path)
            val existing = docRef.get().await()
            val payload = linkedMapOf<String, Any>(
                "ownerId" to uid,
                "incidentId" to source.incidentId.take(128),
                "origin" to source.origin.take(64),
                "title" to source.title.take(300),
                "publisher" to source.publisher.take(200),
                "url" to safeUrl.take(1024),
                "publishedDate" to source.publishedDate.take(32),
                "isCommunitySubmitted" to source.isCommunitySubmitted,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            payload["createdAt"] = existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.WRITE, path)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun pushIceReportToCloud(report: IceReportEntity): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.success(Unit)
        val safeUrl = if (report.sourceUrl.isBlank()) "" else CivicRepository.normalizeHttpsUrl(report.sourceUrl)
        val path = "users/$uid/iceReports/${report.id}"
        return try {
            val docRef = firestore().document(path)
            val existing = docRef.get().await()
            val payload = linkedMapOf<String, Any>(
                "ownerId" to uid,
                "activityType" to report.activityType.take(40),
                "city" to report.city.take(100),
                "stateCode" to report.stateCode.take(16),
                "zipCode" to report.zipCode.take(16),
                "neighborhood" to report.neighborhood.take(200),
                "latitude" to report.latitude.coerceIn(-90.0, 90.0),
                "longitude" to report.longitude.coerceIn(-180.0, 180.0),
                "timestampMillis" to report.timestampMillis.coerceAtLeast(1L),
                "description" to report.description.take(2000),
                "verificationTier" to report.verificationTier.take(64),
                "upvotes" to report.upvotes.coerceIn(0, 100000),
                "disputes" to report.disputes.coerceIn(0, 100000),
                "userVote" to report.userVote.coerceIn(-1, 1),
                "sourceOrigin" to report.sourceOrigin.take(64),
                "sourceLabel" to report.sourceLabel.take(200),
                "sourceUrl" to safeUrl.take(1024),
                "isCommunitySubmitted" to report.isCommunitySubmitted,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            payload["createdAt"] = existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.WRITE, path)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun pushIceVoteToCloud(report: IceReportEntity): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid/iceVotes/${report.id}"
        return try {
            val docRef = firestore().document(path)
            val existing = docRef.get().await()
            val payload = linkedMapOf<String, Any>(
                "ownerId" to uid,
                "reportId" to report.id.take(128),
                "userVote" to report.userVote.coerceIn(-1, 1),
                "upvotes" to report.upvotes.coerceIn(0, 100000),
                "disputes" to report.disputes.coerceIn(0, 100000),
                "verificationTier" to report.verificationTier.take(64),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            payload["createdAt"] = existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.WRITE, path)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun pushIceMisconductToCloud(record: IceMisconductEntity): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.success(Unit)
        val links = civicRepository.parseMisconductLinks(record.sourceLinksJson)
        val primaryLink = links.firstOrNull()
        val safeUrl = CivicRepository.normalizeHttpsUrl(primaryLink?.url ?: "https://www.oig.dhs.gov/reports")
        val path = "users/$uid/iceMisconduct/${record.id}"
        return try {
            val docRef = firestore().document(path)
            val existing = docRef.get().await()
            val payload = linkedMapOf<String, Any>(
                "ownerId" to uid,
                "division" to record.division.take(80),
                "category" to record.category.take(100),
                "title" to record.title.take(300),
                "facilityOrLocation" to record.facilityOrLocation.take(200),
                "stateCode" to record.stateCode.take(20),
                "docketOrOigNumber" to record.docketOrOigNumber.take(120),
                "date" to record.date.take(32),
                "verificationStatus" to record.verificationStatus.take(64),
                "summary" to record.summary.take(4000),
                "sourceUrl" to safeUrl.take(1024),
                "sourceTitle" to (primaryLink?.title ?: record.title).take(300),
                "sourcePublisher" to (primaryLink?.publisher ?: "DHS / Public Record").take(200),
                "sourceLinksJson" to record.sourceLinksJson.take(12000),
                "isCommunitySubmitted" to record.isCommunitySubmitted,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            payload["createdAt"] = existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.WRITE, path)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    /**
     * Bidirectional "Sync Now" merge across all 7 user-owned Firestore collections and Room SQLite.
     * Always scopes queries with whereEqualTo("ownerId", uid).limit(100).
     */
    suspend fun syncNow(): Result<SyncMergeSummary> = withContext(Dispatchers.IO) {
        val uid = runCatching { requireUserId() }.getOrElse { return@withContext Result.failure(it) }
        val db = firestore()
        val dbId = activeDatabaseId()
        var pushedDossiers = 0
        var pulledDossiers = 0
        var pushedIncidents = 0
        var pulledIncidents = 0
        var pushedLinks = 0
        var pulledLinks = 0
        var pushedIceReports = 0
        var pulledIceReports = 0
        var pushedIceVotes = 0
        var pulledIceVotes = 0
        var pushedIceMisconduct = 0
        var pulledIceMisconduct = 0

        try {
            registerOrHeartbeatDevice().getOrThrow()

            // 1. Push local user-authored records up to Firestore
            val allLocalOfficers = dao.getAllOfficersWithIncidentsOnce()
            for (rel in allLocalOfficers) {
                val officer = rel.officer
                val isUserDossier = officer.id.startsWith("off-usr-") || officer.id.startsWith("off-imp-")
                if (isUserDossier && rel.incidents.isNotEmpty()) {
                    val primaryInc = rel.incidents.first()
                    val primarySrc = primaryInc.sources.firstOrNull()
                    if (primarySrc != null) {
                        val dest = if (primarySrc.isCommunitySubmitted) "community_queue" else "local"
                        pushDossierToCloud(officer, primaryInc.incident, primarySrc, dest).getOrThrow()
                        pushedDossiers++
                    }
                    // Also push any extra incidents/links attached to this dossier
                    rel.incidents.drop(1).forEach { incRel ->
                        val src = incRel.sources.firstOrNull()
                        if (src != null) {
                            pushAppendedIncidentToCloud(incRel.incident, src).getOrThrow()
                            pushedIncidents++
                        }
                    }
                } else {
                    // Seed officer: push any user-appended incidents or links
                    rel.incidents.forEach { incRel ->
                        if (incRel.incident.id.startsWith("inc-usr-") || incRel.incident.id.startsWith("inc-imp-")) {
                            val src = incRel.sources.firstOrNull()
                            if (src != null) {
                                pushAppendedIncidentToCloud(incRel.incident, src).getOrThrow()
                                pushedIncidents++
                            }
                        } else {
                            incRel.sources.filter { it.id.startsWith("src-usr-") }.forEach { src ->
                                pushAppendedLinkToCloud(src).getOrThrow()
                                pushedLinks++
                            }
                        }
                    }
                }
            }

            val allLocalIce = dao.getAllIceReportsOnce()
            allLocalIce.filter { it.id.startsWith("ice-usr-") }.forEach { report ->
                pushIceReportToCloud(report).getOrThrow()
                pushedIceReports++
            }
            allLocalIce.filter { it.userVote != 0 }.forEach { report ->
                pushIceVoteToCloud(report).getOrThrow()
                pushedIceVotes++
            }

            val allLocalMisconduct = dao.getAllIceMisconductOnce()
            allLocalMisconduct.filter { it.id.startsWith("icem-usr-") || it.isCommunitySubmitted }.forEach { rec ->
                pushIceMisconductToCloud(rec).getOrThrow()
                pushedIceMisconduct++
            }

            // 2. Pull cloud collections into Room SQLite (non-destructive merge)
            val dossiersSnap = db.collection("users/$uid/dossiers")
                .whereEqualTo("ownerId", uid)
                .limit(100)
                .get()
                .await()
            for (doc in dossiersSnap.documents) {
                val fullName = doc.getString("fullName") ?: continue
                val dept = doc.getString("department") ?: continue
                val city = doc.getString("city") ?: ""
                val stateCode = doc.getString("stateCode") ?: "US"
                val officerId = doc.id
                val incidentId = doc.getString("incidentId")?.ifBlank { "inc-sync-$officerId" } ?: "inc-sync-$officerId"
                val sourceId = doc.getString("sourceId")?.ifBlank { "src-sync-$officerId" } ?: "src-sync-$officerId"
                val years = (doc.get("yearsOfService") as? Number)?.toInt() ?: 0

                val officer = OfficerEntity(
                    id = officerId,
                    fullName = fullName,
                    badgeNumber = doc.getString("badgeNumber") ?: "UNLISTED",
                    department = dept,
                    city = city,
                    stateCode = stateCode,
                    zipCode = doc.getString("zipCode") ?: "00000",
                    rank = doc.getString("rank") ?: "Officer",
                    employmentStatus = doc.getString("employmentStatus") ?: "ACTIVE_DUTY",
                    yearsOfService = years,
                )
                val incident = IncidentEntity(
                    id = incidentId,
                    officerId = officerId,
                    category = doc.getString("category") ?: "POLICY_VIOLATION",
                    title = doc.getString("incidentTitle") ?: "Synced Public Record",
                    date = doc.getString("date") ?: CivicRepository.formatIsoToday(),
                    docketNumber = doc.getString("docketNumber") ?: "SYNCED",
                    caseStatus = doc.getString("caseStatus") ?: "PENDING",
                    verificationStatus = doc.getString("verificationStatus") ?: EvidentiaryStatus.VERIFIED_NEWS_ACCUSATION.name,
                    summary = doc.getString("summary") ?: "",
                    dvChargeDetail = doc.getString("dvChargeDetail") ?: "",
                    lautenbergFlag = doc.getBoolean("lautenbergFlag") ?: false,
                )
                val source = SourceLinkEntity(
                    id = sourceId,
                    incidentId = incidentId,
                    origin = doc.getString("sourceOrigin") ?: SourceOrigin.OFFICIAL_PUBLIC_RECORD.name,
                    title = doc.getString("sourceTitle") ?: incident.title,
                    publisher = doc.getString("sourcePublisher") ?: "Synced Reference",
                    url = CivicRepository.normalizeHttpsUrl(doc.getString("sourceUrl") ?: ""),
                    publishedDate = doc.getString("publishedDate") ?: incident.date,
                    isCommunitySubmitted = doc.getBoolean("isCommunitySubmitted") ?: true,
                )
                dao.insertOfficerWithIncidentAndSource(officer, incident, source)
                pulledDossiers++
            }

            val appendedIncSnap = db.collection("users/$uid/appendedIncidents")
                .whereEqualTo("ownerId", uid)
                .limit(100)
                .get()
                .await()
            for (doc in appendedIncSnap.documents) {
                val officerId = doc.getString("officerId") ?: continue
                if (dao.getOfficerByIdOnce(officerId) == null) continue
                val incidentId = doc.getString("incidentId")?.ifBlank { doc.id } ?: doc.id
                val sourceId = doc.getString("sourceId")?.ifBlank { "src-sync-$incidentId" } ?: "src-sync-$incidentId"
                val incident = IncidentEntity(
                    id = incidentId,
                    officerId = officerId,
                    category = doc.getString("category") ?: "POLICY_VIOLATION",
                    title = doc.getString("title") ?: "Synced Incident",
                    date = doc.getString("date") ?: CivicRepository.formatIsoToday(),
                    docketNumber = doc.getString("docketNumber") ?: "SYNCED",
                    caseStatus = doc.getString("caseStatus") ?: "PENDING",
                    verificationStatus = doc.getString("verificationStatus") ?: EvidentiaryStatus.VERIFIED_NEWS_ACCUSATION.name,
                    summary = doc.getString("summary") ?: "",
                    dvChargeDetail = doc.getString("dvChargeDetail") ?: "",
                    lautenbergFlag = doc.getBoolean("lautenbergFlag") ?: false,
                )
                val source = SourceLinkEntity(
                    id = sourceId,
                    incidentId = incidentId,
                    origin = doc.getString("sourceOrigin") ?: SourceOrigin.OFFICIAL_PUBLIC_RECORD.name,
                    title = doc.getString("sourceTitle") ?: incident.title,
                    publisher = doc.getString("sourcePublisher") ?: "Synced Reference",
                    url = CivicRepository.normalizeHttpsUrl(doc.getString("sourceUrl") ?: ""),
                    publishedDate = doc.getString("publishedDate") ?: incident.date,
                    isCommunitySubmitted = doc.getBoolean("isCommunitySubmitted") ?: true,
                )
                dao.insertIncidentWithSource(incident, source)
                pulledIncidents++
            }

            val appendedLinksSnap = db.collection("users/$uid/appendedLinks")
                .whereEqualTo("ownerId", uid)
                .limit(100)
                .get()
                .await()
            for (doc in appendedLinksSnap.documents) {
                val incidentId = doc.getString("incidentId") ?: continue
                if (dao.getIncidentByIdOnce(incidentId) == null) continue
                val url = CivicRepository.normalizeHttpsUrl(doc.getString("url") ?: "")
                if (url.isBlank()) continue
                dao.insertSource(
                    SourceLinkEntity(
                        id = doc.id,
                        incidentId = incidentId,
                        origin = doc.getString("origin") ?: SourceOrigin.SOCIAL_MEDIA_VIDEO.name,
                        title = doc.getString("title") ?: "Synced Citation",
                        publisher = doc.getString("publisher") ?: "Synced Source",
                        url = url,
                        publishedDate = doc.getString("publishedDate") ?: CivicRepository.formatIsoToday(),
                        isCommunitySubmitted = doc.getBoolean("isCommunitySubmitted") ?: true,
                    )
                )
                pulledLinks++
            }

            val iceReportsSnap = db.collection("users/$uid/iceReports")
                .whereEqualTo("ownerId", uid)
                .limit(100)
                .get()
                .await()
            for (doc in iceReportsSnap.documents) {
                val city = doc.getString("city") ?: continue
                val stateCode = doc.getString("stateCode") ?: continue
                val lat = (doc.get("latitude") as? Number)?.toDouble() ?: 39.8283
                val lng = (doc.get("longitude") as? Number)?.toDouble() ?: -98.5795
                val tsMs = (doc.get("timestampMillis") as? Number)?.toLong() ?: System.currentTimeMillis()
                dao.insertIceReport(
                    IceReportEntity(
                        id = doc.id,
                        activityType = doc.getString("activityType") ?: "SIGHTING",
                        city = city,
                        stateCode = stateCode,
                        zipCode = doc.getString("zipCode") ?: "",
                        neighborhood = doc.getString("neighborhood") ?: city,
                        latitude = lat,
                        longitude = lng,
                        timestampMillis = tsMs,
                        description = doc.getString("description") ?: "",
                        verificationTier = doc.getString("verificationTier") ?: "COMMUNITY_REPORTED",
                        upvotes = (doc.get("upvotes") as? Number)?.toInt() ?: 1,
                        disputes = (doc.get("disputes") as? Number)?.toInt() ?: 0,
                        userVote = (doc.get("userVote") as? Number)?.toInt() ?: 0,
                        sourceOrigin = doc.getString("sourceOrigin") ?: SourceOrigin.SOCIAL_MEDIA_VIDEO.name,
                        sourceLabel = doc.getString("sourceLabel") ?: "Synced ICE Alert",
                        sourceUrl = doc.getString("sourceUrl") ?: "",
                        isCommunitySubmitted = doc.getBoolean("isCommunitySubmitted") ?: true,
                    )
                )
                pulledIceReports++
            }

            val iceVotesSnap = db.collection("users/$uid/iceVotes")
                .whereEqualTo("ownerId", uid)
                .limit(100)
                .get()
                .await()
            for (doc in iceVotesSnap.documents) {
                val reportId = doc.getString("reportId") ?: doc.id
                val local = dao.getIceReportById(reportId) ?: continue
                val remoteVote = (doc.get("userVote") as? Number)?.toInt() ?: 0
                val remoteUp = (doc.get("upvotes") as? Number)?.toInt() ?: local.upvotes
                val remoteDisp = (doc.get("disputes") as? Number)?.toInt() ?: local.disputes
                val remoteTier = doc.getString("verificationTier") ?: local.verificationTier
                dao.updateIceVote(
                    reportId = reportId,
                    upvotes = maxOf(local.upvotes, remoteUp),
                    disputes = maxOf(local.disputes, remoteDisp),
                    userVote = remoteVote,
                    verificationTier = remoteTier,
                )
                pulledIceVotes++
            }

            val iceMisconductSnap = db.collection("users/$uid/iceMisconduct")
                .whereEqualTo("ownerId", uid)
                .limit(100)
                .get()
                .await()
            for (doc in iceMisconductSnap.documents) {
                val title = doc.getString("title") ?: continue
                val rawLinksJson = doc.getString("sourceLinksJson").orEmpty()
                val parsedLinks = civicRepository.parseMisconductLinks(rawLinksJson)
                val finalLinksJson = if (parsedLinks.isNotEmpty()) {
                    rawLinksJson
                } else {
                    val url = CivicRepository.normalizeHttpsUrl(doc.getString("sourceUrl") ?: "https://www.oig.dhs.gov/reports")
                    civicRepository.serializeMisconductLinks(
                        listOf(
                            IceMisconductSourceLink(
                                origin = SourceOrigin.OFFICIAL_PUBLIC_RECORD.name,
                                title = doc.getString("sourceTitle") ?: title,
                                publisher = doc.getString("sourcePublisher") ?: "DHS / Public Record",
                                url = url,
                                publishedDate = doc.getString("date") ?: CivicRepository.formatIsoToday(),
                            )
                        )
                    )
                }
                dao.insertIceMisconduct(
                    IceMisconductEntity(
                        id = doc.id,
                        division = doc.getString("division") ?: "ICE_ERO",
                        category = doc.getString("category") ?: "DHS_OIG_CRCL_AUDITS",
                        title = title,
                        facilityOrLocation = doc.getString("facilityOrLocation") ?: "Nationwide",
                        stateCode = doc.getString("stateCode") ?: "NATIONAL",
                        docketOrOigNumber = doc.getString("docketOrOigNumber") ?: "",
                        date = doc.getString("date") ?: CivicRepository.formatIsoToday(),
                        verificationStatus = doc.getString("verificationStatus") ?: EvidentiaryStatus.VERIFIED_NEWS_ACCUSATION.name,
                        summary = doc.getString("summary") ?: "",
                        sourceLinksJson = finalLinksJson,
                        isCommunitySubmitted = doc.getBoolean("isCommunitySubmitted") ?: true,
                    )
                )
                pulledIceMisconduct++
            }

            recordLastSyncedNow()
            Result.success(
                SyncMergeSummary(
                    pushedDossiers = pushedDossiers,
                    pulledDossiers = pulledDossiers,
                    pushedIncidents = pushedIncidents,
                    pulledIncidents = pulledIncidents,
                    pushedLinks = pushedLinks,
                    pulledLinks = pulledLinks,
                    pushedIceReports = pushedIceReports,
                    pulledIceReports = pulledIceReports,
                    pushedIceVotes = pushedIceVotes,
                    pulledIceVotes = pulledIceVotes,
                    pushedIceMisconduct = pushedIceMisconduct,
                    pulledIceMisconduct = pulledIceMisconduct,
                    databaseId = dbId,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(
                e,
                FirestoreOperationType.LIST,
                "users/$uid/*",
            )
            Result.failure(IllegalStateException(msg, e))
        }
    }

    // --- Zero-Account Offline JSON Sync Bundle Export & Import-Merge ---

    suspend fun exportJsonSyncBundle(): String = withContext(Dispatchers.IO) {
        val officers = dao.getAllOfficersWithIncidentsOnce()
        val iceReports = dao.getAllIceReportsOnce()
        val iceMisconduct = dao.getAllIceMisconductOnce()

        val dossiersArr = JSONArray()
        val appendedIncArr = JSONArray()
        val appendedLinksArr = JSONArray()

        officers.forEach { rel ->
            val off = rel.officer
            val isUserDossier = off.id.startsWith("off-usr-") || off.id.startsWith("off-imp-")
            if (isUserDossier && rel.incidents.isNotEmpty()) {
                val firstInc = rel.incidents.first()
                val firstSrc = firstInc.sources.firstOrNull()
                if (firstSrc != null) {
                    dossiersArr.put(
                        JSONObject().apply {
                            put("id", off.id)
                            put("fullName", off.fullName)
                            put("badgeNumber", off.badgeNumber)
                            put("department", off.department)
                            put("city", off.city)
                            put("stateCode", off.stateCode)
                            put("zipCode", off.zipCode)
                            put("rank", off.rank)
                            put("employmentStatus", off.employmentStatus)
                            put("yearsOfService", off.yearsOfService)
                            put("incidentId", firstInc.incident.id)
                            put("category", firstInc.incident.category)
                            put("incidentTitle", firstInc.incident.title)
                            put("date", firstInc.incident.date)
                            put("docketNumber", firstInc.incident.docketNumber)
                            put("caseStatus", firstInc.incident.caseStatus)
                            put("verificationStatus", firstInc.incident.verificationStatus)
                            put("summary", firstInc.incident.summary)
                            put("dvChargeDetail", firstInc.incident.dvChargeDetail)
                            put("lautenbergFlag", firstInc.incident.lautenbergFlag)
                            put("sourceId", firstSrc.id)
                            put("sourceOrigin", firstSrc.origin)
                            put("sourceTitle", firstSrc.title)
                            put("sourcePublisher", firstSrc.publisher)
                            put("sourceUrl", CivicRepository.normalizeHttpsUrl(firstSrc.url))
                            put("publishedDate", firstSrc.publishedDate)
                            put("isCommunitySubmitted", firstSrc.isCommunitySubmitted)
                        }
                    )
                }
            } else {
                rel.incidents.forEach { incRel ->
                    if (incRel.incident.id.startsWith("inc-usr-") || incRel.incident.id.startsWith("inc-imp-")) {
                        val src = incRel.sources.firstOrNull()
                        if (src != null) {
                            appendedIncArr.put(
                                JSONObject().apply {
                                    put("officerId", incRel.incident.officerId)
                                    put("incidentId", incRel.incident.id)
                                    put("category", incRel.incident.category)
                                    put("title", incRel.incident.title)
                                    put("date", incRel.incident.date)
                                    put("docketNumber", incRel.incident.docketNumber)
                                    put("caseStatus", incRel.incident.caseStatus)
                                    put("verificationStatus", incRel.incident.verificationStatus)
                                    put("summary", incRel.incident.summary)
                                    put("dvChargeDetail", incRel.incident.dvChargeDetail)
                                    put("lautenbergFlag", incRel.incident.lautenbergFlag)
                                    put("sourceId", src.id)
                                    put("sourceOrigin", src.origin)
                                    put("sourceTitle", src.title)
                                    put("sourcePublisher", src.publisher)
                                    put("sourceUrl", CivicRepository.normalizeHttpsUrl(src.url))
                                    put("publishedDate", src.publishedDate)
                                }
                            )
                        }
                    } else {
                        incRel.sources.filter { it.id.startsWith("src-usr-") }.forEach { src ->
                            appendedLinksArr.put(
                                JSONObject().apply {
                                    put("id", src.id)
                                    put("incidentId", src.incidentId)
                                    put("origin", src.origin)
                                    put("title", src.title)
                                    put("publisher", src.publisher)
                                    put("url", CivicRepository.normalizeHttpsUrl(src.url))
                                    put("publishedDate", src.publishedDate)
                                }
                            )
                        }
                    }
                }
            }
        }

        val iceReportsArr = JSONArray()
        val iceVotesArr = JSONArray()
        iceReports.forEach { r ->
            if (r.id.startsWith("ice-usr-")) {
                iceReportsArr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("activityType", r.activityType)
                        put("city", r.city)
                        put("stateCode", r.stateCode)
                        put("zipCode", r.zipCode)
                        put("neighborhood", r.neighborhood)
                        put("latitude", r.latitude)
                        put("longitude", r.longitude)
                        put("timestampMillis", r.timestampMillis)
                        put("description", r.description)
                        put("verificationTier", r.verificationTier)
                        put("upvotes", r.upvotes)
                        put("disputes", r.disputes)
                        put("userVote", r.userVote)
                        put("sourceOrigin", r.sourceOrigin)
                        put("sourceLabel", r.sourceLabel)
                        put("sourceUrl", r.sourceUrl)
                    }
                )
            }
            if (r.userVote != 0) {
                iceVotesArr.put(
                    JSONObject().apply {
                        put("reportId", r.id)
                        put("userVote", r.userVote)
                        put("upvotes", r.upvotes)
                        put("disputes", r.disputes)
                        put("verificationTier", r.verificationTier)
                    }
                )
            }
        }

        val iceMisconductArr = JSONArray()
        iceMisconduct.filter { it.isCommunitySubmitted || it.id.startsWith("icem-usr-") }.forEach { m ->
            iceMisconductArr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("division", m.division)
                    put("category", m.category)
                    put("title", m.title)
                    put("facilityOrLocation", m.facilityOrLocation)
                    put("stateCode", m.stateCode)
                    put("docketOrOigNumber", m.docketOrOigNumber)
                    put("date", m.date)
                    put("verificationStatus", m.verificationStatus)
                    put("summary", m.summary)
                    put("sourceLinksJson", m.sourceLinksJson)
                    put("isCommunitySubmitted", m.isCommunitySubmitted)
                }
            )
        }

        JSONObject().apply {
            put("bundleVersion", "leo-reviewer-sync-v1")
            put("exportedAtMillis", System.currentTimeMillis())
            put("deviceName", getLocalDeviceName())
            put("platform", "android")
            put("dossiers", dossiersArr)
            put("appendedIncidents", appendedIncArr)
            put("appendedLinks", appendedLinksArr)
            put("iceReports", iceReportsArr)
            put("iceVotes", iceVotesArr)
            put("iceMisconduct", iceMisconductArr)
        }.toString(2)
    }

    suspend fun importAndMergeJsonSyncBundle(rawJson: String): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject(rawJson.trim())
            var mergedCount = 0

            val dossiers = root.optJSONArray("dossiers")
            if (dossiers != null) {
                for (i in 0 until dossiers.length()) {
                    val obj = dossiers.optJSONObject(i) ?: continue
                    val fullName = obj.optString("fullName").trim()
                    val dept = obj.optString("department").trim()
                    val url = CivicRepository.normalizeHttpsUrl(obj.optString("sourceUrl"))
                    if (fullName.isBlank() || dept.isBlank() || !url.startsWith("https://")) continue
                    val officerId = obj.optString("id").ifBlank { "off-usr-${UUID.randomUUID().toString().take(8)}" }
                    val incidentId = obj.optString("incidentId").ifBlank { "inc-usr-${UUID.randomUUID().toString().take(8)}" }
                    val sourceId = obj.optString("sourceId").ifBlank { "src-usr-${UUID.randomUUID().toString().take(8)}" }
                    val officer = OfficerEntity(
                        id = officerId,
                        fullName = fullName,
                        badgeNumber = obj.optString("badgeNumber", "UNLISTED"),
                        department = dept,
                        city = obj.optString("city", ""),
                        stateCode = obj.optString("stateCode", "US"),
                        zipCode = obj.optString("zipCode", "00000"),
                        rank = obj.optString("rank", "Officer"),
                        employmentStatus = obj.optString("employmentStatus", "ACTIVE_DUTY"),
                        yearsOfService = obj.optInt("yearsOfService", 0),
                    )
                    val incident = IncidentEntity(
                        id = incidentId,
                        officerId = officerId,
                        category = obj.optString("category", "POLICY_VIOLATION"),
                        title = obj.optString("incidentTitle", "Imported Record"),
                        date = obj.optString("date", CivicRepository.formatIsoToday()),
                        docketNumber = obj.optString("docketNumber", "BUNDLE"),
                        caseStatus = obj.optString("caseStatus", "PENDING"),
                        verificationStatus = obj.optString("verificationStatus", EvidentiaryStatus.VERIFIED_NEWS_ACCUSATION.name),
                        summary = obj.optString("summary", ""),
                        dvChargeDetail = obj.optString("dvChargeDetail", ""),
                        lautenbergFlag = obj.optBoolean("lautenbergFlag", false),
                    )
                    val source = SourceLinkEntity(
                        id = sourceId,
                        incidentId = incidentId,
                        origin = obj.optString("sourceOrigin", SourceOrigin.OFFICIAL_PUBLIC_RECORD.name),
                        title = obj.optString("sourceTitle", incident.title),
                        publisher = obj.optString("sourcePublisher", "Sync Bundle"),
                        url = url,
                        publishedDate = obj.optString("publishedDate", incident.date),
                        isCommunitySubmitted = obj.optBoolean("isCommunitySubmitted", true),
                    )
                    dao.insertOfficerWithIncidentAndSource(officer, incident, source)
                    mergedCount++
                }
            }

            val appendedInc = root.optJSONArray("appendedIncidents")
            if (appendedInc != null) {
                for (i in 0 until appendedInc.length()) {
                    val obj = appendedInc.optJSONObject(i) ?: continue
                    val officerId = obj.optString("officerId").trim()
                    if (officerId.isBlank() || dao.getOfficerByIdOnce(officerId) == null) continue
                    val url = CivicRepository.normalizeHttpsUrl(obj.optString("sourceUrl"))
                    if (!url.startsWith("https://")) continue
                    val incId = obj.optString("incidentId").ifBlank { "inc-usr-${UUID.randomUUID().toString().take(8)}" }
                    val srcId = obj.optString("sourceId").ifBlank { "src-usr-${UUID.randomUUID().toString().take(8)}" }
                    dao.insertIncidentWithSource(
                        incident = IncidentEntity(
                            id = incId,
                            officerId = officerId,
                            category = obj.optString("category", "POLICY_VIOLATION"),
                            title = obj.optString("title", "Merged Incident"),
                            date = obj.optString("date", CivicRepository.formatIsoToday()),
                            docketNumber = obj.optString("docketNumber", "BUNDLE"),
                            caseStatus = obj.optString("caseStatus", "PENDING"),
                            verificationStatus = obj.optString("verificationStatus", EvidentiaryStatus.VERIFIED_NEWS_ACCUSATION.name),
                            summary = obj.optString("summary", ""),
                            dvChargeDetail = obj.optString("dvChargeDetail", ""),
                            lautenbergFlag = obj.optBoolean("lautenbergFlag", false),
                        ),
                        source = SourceLinkEntity(
                            id = srcId,
                            incidentId = incId,
                            origin = obj.optString("sourceOrigin", SourceOrigin.OFFICIAL_PUBLIC_RECORD.name),
                            title = obj.optString("sourceTitle", "Merged Citation"),
                            publisher = obj.optString("sourcePublisher", "Sync Bundle"),
                            url = url,
                            publishedDate = obj.optString("publishedDate", CivicRepository.formatIsoToday()),
                            isCommunitySubmitted = true,
                        ),
                    )
                    mergedCount++
                }
            }

            val appendedLinks = root.optJSONArray("appendedLinks")
            if (appendedLinks != null) {
                for (i in 0 until appendedLinks.length()) {
                    val obj = appendedLinks.optJSONObject(i) ?: continue
                    val incId = obj.optString("incidentId").trim()
                    val url = CivicRepository.normalizeHttpsUrl(obj.optString("url"))
                    if (incId.isBlank() || dao.getIncidentByIdOnce(incId) == null || !url.startsWith("https://")) continue
                    dao.insertSource(
                        SourceLinkEntity(
                            id = obj.optString("id").ifBlank { "src-usr-${UUID.randomUUID().toString().take(8)}" },
                            incidentId = incId,
                            origin = obj.optString("origin", SourceOrigin.SOCIAL_MEDIA_VIDEO.name),
                            title = obj.optString("title", "Merged Link"),
                            publisher = obj.optString("publisher", "Sync Bundle"),
                            url = url,
                            publishedDate = obj.optString("publishedDate", CivicRepository.formatIsoToday()),
                            isCommunitySubmitted = true,
                        )
                    )
                    mergedCount++
                }
            }

            val iceReports = root.optJSONArray("iceReports")
            if (iceReports != null) {
                for (i in 0 until iceReports.length()) {
                    val obj = iceReports.optJSONObject(i) ?: continue
                    val city = obj.optString("city").trim()
                    val stateCode = obj.optString("stateCode").trim()
                    if (city.isBlank() || stateCode.isBlank()) continue
                    dao.insertIceReport(
                        IceReportEntity(
                            id = obj.optString("id").ifBlank { "ice-usr-${UUID.randomUUID().toString().take(8)}" },
                            activityType = obj.optString("activityType", "SIGHTING"),
                            city = city,
                            stateCode = stateCode,
                            zipCode = obj.optString("zipCode", ""),
                            neighborhood = obj.optString("neighborhood", city),
                            latitude = obj.optDouble("latitude", 39.8283),
                            longitude = obj.optDouble("longitude", -98.5795),
                            timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis()),
                            description = obj.optString("description", ""),
                            verificationTier = obj.optString("verificationTier", "COMMUNITY_REPORTED"),
                            upvotes = obj.optInt("upvotes", 1),
                            disputes = obj.optInt("disputes", 0),
                            userVote = obj.optInt("userVote", 0),
                            sourceOrigin = obj.optString("sourceOrigin", SourceOrigin.SOCIAL_MEDIA_VIDEO.name),
                            sourceLabel = obj.optString("sourceLabel", "Sync Bundle Report"),
                            sourceUrl = obj.optString("sourceUrl", ""),
                            isCommunitySubmitted = true,
                        )
                    )
                    mergedCount++
                }
            }

            val iceVotes = root.optJSONArray("iceVotes")
            if (iceVotes != null) {
                for (i in 0 until iceVotes.length()) {
                    val obj = iceVotes.optJSONObject(i) ?: continue
                    val reportId = obj.optString("reportId").trim()
                    val local = dao.getIceReportById(reportId) ?: continue
                    dao.updateIceVote(
                        reportId = reportId,
                        upvotes = maxOf(local.upvotes, obj.optInt("upvotes", local.upvotes)),
                        disputes = maxOf(local.disputes, obj.optInt("disputes", local.disputes)),
                        userVote = obj.optInt("userVote", local.userVote).coerceIn(-1, 1),
                        verificationTier = obj.optString("verificationTier", local.verificationTier),
                    )
                    mergedCount++
                }
            }

            val iceMisconduct = root.optJSONArray("iceMisconduct")
            if (iceMisconduct != null) {
                for (i in 0 until iceMisconduct.length()) {
                    val obj = iceMisconduct.optJSONObject(i) ?: continue
                    val title = obj.optString("title").trim()
                    if (title.isBlank()) continue
                    val linksJson = obj.optString("sourceLinksJson").ifBlank {
                        val url = CivicRepository.normalizeHttpsUrl(obj.optString("sourceUrl", "https://www.oig.dhs.gov/reports"))
                        civicRepository.serializeMisconductLinks(
                            listOf(
                                IceMisconductSourceLink(
                                    origin = SourceOrigin.OFFICIAL_PUBLIC_RECORD.name,
                                    title = title,
                                    publisher = obj.optString("sourcePublisher", "Sync Bundle"),
                                    url = url,
                                    publishedDate = obj.optString("date", CivicRepository.formatIsoToday()),
                                )
                            )
                        )
                    }
                    dao.insertIceMisconduct(
                        IceMisconductEntity(
                            id = obj.optString("id").ifBlank { "icem-usr-${UUID.randomUUID().toString().take(8)}" },
                            division = obj.optString("division", "ICE_ERO"),
                            category = obj.optString("category", "DHS_OIG_CRCL_AUDITS"),
                            title = title,
                            facilityOrLocation = obj.optString("facilityOrLocation", "Nationwide"),
                            stateCode = obj.optString("stateCode", "NATIONAL"),
                            docketOrOigNumber = obj.optString("docketOrOigNumber", ""),
                            date = obj.optString("date", CivicRepository.formatIsoToday()),
                            verificationStatus = obj.optString("verificationStatus", EvidentiaryStatus.VERIFIED_NEWS_ACCUSATION.name),
                            summary = obj.optString("summary", ""),
                            sourceLinksJson = linksJson,
                            isCommunitySubmitted = obj.optBoolean("isCommunitySubmitted", true),
                        )
                    )
                    mergedCount++
                }
            }

            Result.success(mergedCount)
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid JSON sync bundle: ${e.message}"))
        }
    }

    companion object {
        private const val SYNC_PREFS = "leo_cloud_sync_prefs"
        private const val KEY_DEVICE_ID = "local_device_id"
        private const val KEY_DEVICE_NAME = "local_device_name"
        private const val KEY_LAST_SYNCED_MS = "last_synced_ms"
        private const val KEY_DB_TARGET = "sync_db_target"
    }
}
