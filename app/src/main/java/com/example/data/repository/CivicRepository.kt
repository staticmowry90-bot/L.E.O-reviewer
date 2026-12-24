package com.example.data.repository

import android.content.Context
import com.example.data.catalog.UsStatesCatalog
import com.example.data.local.CivicDao
import com.example.data.local.IceReportEntity
import com.example.data.local.IncidentEntity
import com.example.data.local.OfficerEntity
import com.example.data.local.OfficerWithIncidentsRelation
import com.example.data.local.SourceLinkEntity
import com.example.data.model.CaseStatus
import com.example.data.model.EmploymentStatus
import com.example.data.model.EvidentiaryStatus
import com.example.data.model.IceActivityReport
import com.example.data.model.IceActivityType
import com.example.data.model.IncidentCategory
import com.example.data.model.IncidentRecord
import com.example.data.model.OfficerProfile
import com.example.data.model.SeedDatasetDto
import com.example.data.model.SourceOrigin
import com.example.data.model.SourceReference
import com.example.data.model.VerificationTier
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class CivicRepository(
    private val context: Context,
    private val dao: CivicDao,
) {
    // All Seed*Dto models use KSP-generated adapters (@JsonClass(generateAdapter = true)),
    // avoiding kotlin-reflect startup overhead from KotlinJsonAdapterFactory.
    private val moshi: Moshi = Moshi.Builder().build()

    private val seedPrefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    val officersFlow: Flow<List<OfficerProfile>> =
        dao.observeAllOfficersWithIncidents()
            .map { relations -> relations.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    val iceReportsFlow: Flow<List<IceActivityReport>> =
        dao.observeAllIceReports()
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    fun observeOfficer(officerId: String): Flow<OfficerProfile?> =
        dao.observeOfficerById(officerId)
            .map { it?.toDomain() }
            .flowOn(Dispatchers.Default)

    /**
     * Idempotently seeds bundled JSON records using IGNORE conflict resolution so newly expanded
     * state dossiers are added on existing installs without overwriting user votes or submissions.
     * Skips JSON parsing on subsequent launches once the current seed version is confirmed present.
     */
    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        val appliedVersion = seedPrefs.getString(KEY_SEED_VERSION, null)
        if (appliedVersion == CURRENT_SEED_VERSION &&
            dao.getOfficerCount() > 0 &&
            dao.getIceReportCount() > 0
        ) {
            return@withContext
        }

        val json = context.assets.open("civic_docket_seed.json")
            .bufferedReader()
            .use { it.readText() }
        val adapter = moshi.adapter(SeedDatasetDto::class.java)
        val seed = adapter.fromJson(json) ?: return@withContext

        val officerEntities = mutableListOf<OfficerEntity>()
        val incidentEntities = mutableListOf<IncidentEntity>()
        val sourceEntities = mutableListOf<SourceLinkEntity>()

        seed.officers.forEach { officer ->
            officerEntities.add(
                OfficerEntity(
                    id = officer.id,
                    fullName = officer.fullName,
                    badgeNumber = officer.badgeNumber,
                    department = officer.department,
                    city = officer.city,
                    stateCode = officer.stateCode,
                    zipCode = officer.zipCode,
                    rank = officer.rank,
                    employmentStatus = officer.employmentStatus,
                    yearsOfService = officer.yearsOfService,
                )
            )
            officer.incidents.forEach { inc ->
                incidentEntities.add(
                    IncidentEntity(
                        id = inc.id,
                        officerId = officer.id,
                        category = inc.category,
                        title = inc.title,
                        date = inc.date,
                        docketNumber = inc.docketNumber,
                        caseStatus = inc.caseStatus,
                        verificationStatus = inc.verificationStatus.orEmpty(),
                        summary = inc.summary,
                    )
                )
                inc.sources.forEach { src ->
                    sourceEntities.add(
                        SourceLinkEntity(
                            id = src.id,
                            incidentId = inc.id,
                            origin = src.origin,
                            title = src.title,
                            publisher = src.publisher,
                            url = src.url,
                            publishedDate = src.publishedDate,
                            isCommunitySubmitted = src.isCommunitySubmitted,
                        )
                    )
                }
            }
        }

        val now = System.currentTimeMillis()
        val maxSeedTs = seed.iceReports.maxOfOrNull { it.timestampMillis } ?: now
        val shift = (now - 25 * 60_000L) - maxSeedTs

        val iceEntities = seed.iceReports.map { report ->
            IceReportEntity(
                id = report.id,
                activityType = report.activityType,
                city = report.city,
                stateCode = report.stateCode,
                zipCode = report.zipCode,
                neighborhood = report.neighborhood,
                latitude = report.latitude,
                longitude = report.longitude,
                timestampMillis = report.timestampMillis + shift,
                description = report.description,
                verificationTier = report.verificationTier,
                upvotes = report.upvotes,
                disputes = report.disputes,
                userVote = 0,
                sourceOrigin = report.sourceOrigin,
                sourceLabel = report.sourceLabel,
                sourceUrl = report.sourceUrl,
                isCommunitySubmitted = report.verificationTier == VerificationTier.COMMUNITY_REPORTED.name,
            )
        }

        dao.seedAll(
            officers = officerEntities,
            incidents = incidentEntities,
            sources = sourceEntities,
            iceReports = iceEntities,
        )
        seedPrefs.edit().putString(KEY_SEED_VERSION, CURRENT_SEED_VERSION).apply()
    }

    suspend fun loadRawSeedSchemaPreview(): String = withContext(Dispatchers.IO) {
        context.assets.open("civic_docket_seed.json")
            .bufferedReader()
            .use { reader ->
                reader.lineSequence().take(75).joinToString("\n") + "\n  // … full 50-state local ledger loaded in Room SQLite"
            }
    }

    suspend fun submitSourceLinkForIncident(
        incidentId: String,
        origin: SourceOrigin,
        title: String,
        publisher: String,
        url: String,
    ) = withContext(Dispatchers.IO) {
        val today = formatIsoToday()
        val normalizedUrl = normalizeUrl(url)
        dao.insertSource(
            SourceLinkEntity(
                id = "src-usr-${UUID.randomUUID().toString().take(8)}",
                incidentId = incidentId,
                origin = origin.name,
                title = title.trim(),
                publisher = publisher.trim().ifEmpty { "Community Contributor" },
                url = normalizedUrl,
                publishedDate = today,
                isCommunitySubmitted = true,
            )
        )
    }

    suspend fun submitIncidentAndSourceForOfficer(
        officerId: String,
        category: IncidentCategory,
        incidentTitle: String,
        docketNumber: String,
        caseStatus: CaseStatus,
        verificationStatus: EvidentiaryStatus,
        summary: String,
        sourceOrigin: SourceOrigin,
        sourceTitle: String,
        sourcePublisher: String,
        sourceUrl: String,
    ) = withContext(Dispatchers.IO) {
        val today = formatIsoToday()
        val incidentId = "inc-usr-${UUID.randomUUID().toString().take(8)}"
        dao.insertIncidentWithSource(
            incident = IncidentEntity(
                id = incidentId,
                officerId = officerId,
                category = category.name,
                title = incidentTitle.trim(),
                date = today,
                docketNumber = docketNumber.trim().ifEmpty { "COMMUNITY-${today.replace("-", "")}" },
                caseStatus = caseStatus.name,
                verificationStatus = verificationStatus.name,
                summary = summary.trim(),
            ),
            source = SourceLinkEntity(
                id = "src-usr-${UUID.randomUUID().toString().take(8)}",
                incidentId = incidentId,
                origin = sourceOrigin.name,
                title = sourceTitle.trim(),
                publisher = sourcePublisher.trim().ifEmpty { "Community Submission" },
                url = normalizeUrl(sourceUrl),
                publishedDate = today,
                isCommunitySubmitted = true,
            ),
        )
    }

    suspend fun submitNewOfficerRecord(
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
        sourceOrigin: SourceOrigin,
        sourceTitle: String,
        sourcePublisher: String,
        sourceUrl: String,
    ): String = withContext(Dispatchers.IO) {
        val officerId = "off-usr-${UUID.randomUUID().toString().take(8)}"
        val incidentId = "inc-usr-${UUID.randomUUID().toString().take(8)}"
        val today = formatIsoToday()
        val state = stateCode.trim().uppercase()
        val resolvedZip = zipCode.trim().ifEmpty {
            UsStatesCatalog.byCode[state]?.zipMin?.toString()?.padStart(5, '0') ?: "00000"
        }
        val empStatus = if (verificationStatus == EvidentiaryStatus.CONVICTED_DECERTIFIED) {
            EmploymentStatus.DECERTIFIED
        } else {
            EmploymentStatus.ACTIVE_DUTY
        }
        dao.insertOfficerWithIncidentAndSource(
            officer = OfficerEntity(
                id = officerId,
                fullName = fullName.trim(),
                badgeNumber = badgeNumber.trim().ifEmpty { "UNLISTED" },
                department = department.trim(),
                city = city.trim(),
                stateCode = state,
                zipCode = resolvedZip,
                rank = "Officer",
                employmentStatus = empStatus.name,
                yearsOfService = 0,
            ),
            incident = IncidentEntity(
                id = incidentId,
                officerId = officerId,
                category = category.name,
                title = incidentTitle.trim(),
                date = today,
                docketNumber = docketNumber.trim().ifEmpty { "COMMUNITY-${today.replace("-", "")}" },
                caseStatus = caseStatus.name,
                verificationStatus = verificationStatus.name,
                summary = summary.trim(),
            ),
            source = SourceLinkEntity(
                id = "src-usr-${UUID.randomUUID().toString().take(8)}",
                incidentId = incidentId,
                origin = sourceOrigin.name,
                title = sourceTitle.trim(),
                publisher = sourcePublisher.trim().ifEmpty { "Community Submission" },
                url = normalizeUrl(sourceUrl),
                publishedDate = today,
                isCommunitySubmitted = true,
            ),
        )
        officerId
    }

    suspend fun bulkImportRecords(
        rows: List<BulkRecordRow>,
        tagAsCommunityQueue: Boolean,
    ): Int = withContext(Dispatchers.IO) {
        if (rows.isEmpty()) return@withContext 0
        val today = formatIsoToday()
        val officerEntities = mutableListOf<OfficerEntity>()
        val incidentEntities = mutableListOf<IncidentEntity>()
        val sourceEntities = mutableListOf<SourceLinkEntity>()

        rows.forEach { row ->
            val officerId = "off-imp-${UUID.randomUUID().toString().take(8)}"
            val incidentId = "inc-imp-${UUID.randomUUID().toString().take(8)}"
            val sourceId = "src-imp-${UUID.randomUUID().toString().take(8)}"
            officerEntities.add(
                OfficerEntity(
                    id = officerId,
                    fullName = row.fullName,
                    badgeNumber = row.badgeNumber,
                    department = row.department,
                    city = row.city,
                    stateCode = row.stateCode,
                    zipCode = row.zipCode,
                    rank = row.rank,
                    employmentStatus = row.employmentStatus.name,
                    yearsOfService = 0,
                )
            )
            incidentEntities.add(
                IncidentEntity(
                    id = incidentId,
                    officerId = officerId,
                    category = row.category.name,
                    title = row.incidentTitle,
                    date = row.date,
                    docketNumber = row.docketNumber,
                    caseStatus = row.caseStatus.name,
                    verificationStatus = row.verificationStatus.name,
                    summary = row.summary,
                )
            )
            sourceEntities.add(
                SourceLinkEntity(
                    id = sourceId,
                    incidentId = incidentId,
                    origin = row.sourceOrigin.name,
                    title = row.sourceTitle,
                    publisher = if (tagAsCommunityQueue) "${row.sourcePublisher} (Community Queue)" else row.sourcePublisher,
                    url = row.sourceUrl,
                    publishedDate = today,
                    isCommunitySubmitted = tagAsCommunityQueue,
                )
            )
        }
        dao.insertBulkBatch(officerEntities, incidentEntities, sourceEntities)
        rows.size
    }

    suspend fun submitIceActivityReport(
        activityType: IceActivityType,
        city: String,
        stateCode: String,
        zipCode: String,
        neighborhood: String,
        description: String,
        sourceUrl: String,
    ) = withContext(Dispatchers.IO) {
        val stateInfo = UsStatesCatalog.byCode[stateCode.uppercase()]
        val jitterLat = ((city.hashCode() % 100) / 1000.0)
        val jitterLng = ((neighborhood.hashCode() % 100) / 1000.0)
        val lat = (stateInfo?.latitude ?: 39.8283) + jitterLat
        val lng = (stateInfo?.longitude ?: -98.5795) + jitterLng

        dao.insertIceReport(
            IceReportEntity(
                id = "ice-usr-${UUID.randomUUID().toString().take(8)}",
                activityType = activityType.name,
                city = city.trim(),
                stateCode = stateCode.trim().uppercase(),
                zipCode = zipCode.trim().ifEmpty {
                    stateInfo?.zipMin?.toString()?.padStart(5, '0') ?: ""
                },
                neighborhood = neighborhood.trim().ifEmpty { "Reported in ${city.trim()}" },
                latitude = lat,
                longitude = lng,
                timestampMillis = System.currentTimeMillis(),
                description = description.trim(),
                verificationTier = VerificationTier.COMMUNITY_REPORTED.name,
                upvotes = 1,
                disputes = 0,
                userVote = 1,
                sourceOrigin = SourceOrigin.SOCIAL_MEDIA_VIDEO.name,
                sourceLabel = if (sourceUrl.isNotBlank()) "Community Attached Link" else "Anonymous Field Report",
                sourceUrl = if (sourceUrl.isNotBlank()) normalizeUrl(sourceUrl) else "",
                isCommunitySubmitted = true,
            )
        )
    }

    suspend fun voteOnIceReport(reportId: String, voteDirection: Int) = withContext(Dispatchers.IO) {
        val current = dao.getIceReportById(reportId) ?: return@withContext
        val newVote = if (current.userVote == voteDirection) 0 else voteDirection
        var upvotes = current.upvotes
        var disputes = current.disputes

        if (current.userVote == 1) upvotes = (upvotes - 1).coerceAtLeast(0)
        if (current.userVote == -1) disputes = (disputes - 1).coerceAtLeast(0)

        if (newVote == 1) upvotes += 1
        if (newVote == -1) disputes += 1

        val currentTier = VerificationTier.fromKey(current.verificationTier)
        val updatedTier = when {
            currentTier == VerificationTier.LEGAL_AID_CONFIRMED -> VerificationTier.LEGAL_AID_CONFIRMED
            upvotes >= 20 && upvotes > disputes * 3 -> VerificationTier.CORROBORATED
            else -> VerificationTier.COMMUNITY_REPORTED
        }

        dao.updateIceVote(
            reportId = reportId,
            upvotes = upvotes,
            disputes = disputes,
            userVote = newVote,
            verificationTier = updatedTier.name,
        )
    }

    private fun OfficerWithIncidentsRelation.toDomain(): OfficerProfile {
        val empStatus = EmploymentStatus.fromKey(officer.employmentStatus)
        return OfficerProfile(
            id = officer.id,
            fullName = officer.fullName,
            badgeNumber = officer.badgeNumber,
            department = officer.department,
            city = officer.city,
            stateCode = officer.stateCode,
            zipCode = officer.zipCode,
            rank = officer.rank,
            employmentStatus = empStatus,
            yearsOfService = officer.yearsOfService,
            incidents = incidents
                .sortedByDescending { it.incident.date }
                .map { incRel ->
                    val mappedSources = incRel.sources.map { src ->
                        SourceReference(
                            id = src.id,
                            incidentId = src.incidentId,
                            origin = SourceOrigin.fromKey(src.origin),
                            title = src.title,
                            publisher = src.publisher,
                            url = src.url,
                            publishedDate = src.publishedDate,
                            isCommunitySubmitted = src.isCommunitySubmitted,
                        )
                    }
                    val mappedStatus = CaseStatus.fromKey(incRel.incident.caseStatus)
                    IncidentRecord(
                        id = incRel.incident.id,
                        officerId = incRel.incident.officerId,
                        category = IncidentCategory.fromKey(incRel.incident.category),
                        title = incRel.incident.title,
                        date = incRel.incident.date,
                        docketNumber = incRel.incident.docketNumber,
                        caseStatus = mappedStatus,
                        verificationStatus = EvidentiaryStatus.infer(
                            explicitKey = incRel.incident.verificationStatus,
                            caseStatus = mappedStatus,
                            employmentStatus = empStatus,
                            sources = mappedSources,
                        ),
                        summary = incRel.incident.summary,
                        sources = mappedSources,
                    )
                },
        )
    }

    private fun IceReportEntity.toDomain(): IceActivityReport = IceActivityReport(
        id = id,
        activityType = IceActivityType.fromKey(activityType),
        city = city,
        stateCode = stateCode,
        zipCode = zipCode,
        neighborhood = neighborhood,
        latitude = latitude,
        longitude = longitude,
        timestampMillis = timestampMillis,
        description = description,
        verificationTier = VerificationTier.fromKey(verificationTier),
        upvotes = upvotes,
        disputes = disputes,
        userVote = userVote,
        sourceOrigin = SourceOrigin.fromKey(sourceOrigin),
        sourceLabel = sourceLabel,
        sourceUrl = sourceUrl,
        isCommunitySubmitted = isCommunitySubmitted,
    )

    companion object {
        private const val PREFS_NAME = "civic_seed_prefs"
        private const val KEY_SEED_VERSION = "seeded_schema_version"
        private const val CURRENT_SEED_VERSION = "3.0-all-51-me"

        private val ISO_DATE_FORMATTER = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        }

        private fun formatIsoToday(): String =
            requireNotNull(ISO_DATE_FORMATTER.get()).format(Date())

        private val URL_HOST_REGEX = Regex(
            pattern = "^(https?://)?[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)+(:\\d+)?(/\\S*)?$"
        )

        fun isValidPublicUrl(raw: String): Boolean {
            val trimmed = raw.trim()
            return trimmed.isNotEmpty() && !trimmed.contains(" ") && URL_HOST_REGEX.matches(trimmed)
        }

        fun normalizeUrl(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            return if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "https://$trimmed"
            }
        }
    }
}
