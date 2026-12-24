package com.example.data.repository

import android.content.Context
import com.example.data.catalog.UsStatesCatalog
import com.example.data.local.CivicDao
import com.example.data.local.IceMisconductEntity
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
import com.example.data.model.IceDivision
import com.example.data.model.IceMisconductCategory
import com.example.data.model.IceMisconductRecord
import com.example.data.model.IceMisconductSourceLink
import com.example.data.model.IncidentCategory
import com.example.data.model.IncidentRecord
import com.example.data.model.OfficerProfile
import com.example.data.model.SeedDatasetDto
import com.example.data.model.SourceOrigin
import com.example.data.model.SourceReference
import com.example.data.model.VerificationTier
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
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
    // All Seed*Dto and IceMisconductSourceLink models use KSP-generated Moshi adapters.
    private val moshi: Moshi = Moshi.Builder().build()
    private val misconductLinksAdapter = moshi.adapter<List<IceMisconductSourceLink>>(
        Types.newParameterizedType(List::class.java, IceMisconductSourceLink::class.java)
    )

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

    val iceMisconductFlow: Flow<List<IceMisconductRecord>> =
        dao.observeAllIceMisconduct()
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    fun observeOfficer(officerId: String): Flow<OfficerProfile?> =
        dao.observeOfficerById(officerId)
            .map { it?.toDomain() }
            .flowOn(Dispatchers.Default)

    /**
     * Idempotently seeds bundled JSON records using IGNORE conflict resolution so newly expanded
     * state dossiers, DV/Lautenberg fields, and ICE misconduct audits are added on existing installs
     * without overwriting user votes or community submissions.
     */
    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        val appliedVersion = seedPrefs.getString(KEY_SEED_VERSION, null)
        if (appliedVersion == CURRENT_SEED_VERSION &&
            dao.getOfficerCount() > 0 &&
            dao.getIceReportCount() > 0 &&
            dao.getIceMisconductCount() > 0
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
                        dvChargeDetail = inc.dvChargeDetail.orEmpty(),
                        lautenbergFlag = inc.lautenbergFlag,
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

        val iceMisconductEntities = seed.iceMisconduct.map { item ->
            IceMisconductEntity(
                id = item.id,
                division = item.division,
                category = item.category,
                title = item.title,
                facilityOrLocation = item.facilityOrLocation,
                stateCode = item.stateCode,
                docketOrOigNumber = item.docketOrOigNumber,
                date = item.date,
                verificationStatus = item.verificationStatus,
                summary = item.summary,
                sourceLinksJson = serializeMisconductLinks(item.sourceLinks),
                isCommunitySubmitted = item.isCommunitySubmitted,
            )
        }

        dao.seedAll(
            officers = officerEntities,
            incidents = incidentEntities,
            sources = sourceEntities,
            iceReports = iceEntities,
            iceMisconduct = iceMisconductEntities,
        )
        seedPrefs.edit().putString(KEY_SEED_VERSION, CURRENT_SEED_VERSION).apply()
    }

    suspend fun loadRawSeedSchemaPreview(): String = withContext(Dispatchers.IO) {
        context.assets.open("civic_docket_seed.json")
            .bufferedReader()
            .use { reader ->
                reader.lineSequence().take(75).joinToString("\n") + "\n  // … full 50-state local ledger + ICE oversight dossiers loaded in Room SQLite"
            }
    }

    suspend fun submitSourceLinkForIncident(
        incidentId: String,
        origin: SourceOrigin,
        title: String,
        publisher: String,
        url: String,
    ): SourceLinkEntity = withContext(Dispatchers.IO) {
        val today = formatIsoToday()
        val normalizedUrl = normalizeHttpsUrl(url)
        val entity = SourceLinkEntity(
            id = "src-usr-${UUID.randomUUID().toString().take(8)}",
            incidentId = incidentId,
            origin = origin.name,
            title = title.trim(),
            publisher = publisher.trim().ifEmpty { "Community Contributor" },
            url = normalizedUrl,
            publishedDate = today,
            isCommunitySubmitted = true,
        )
        dao.insertSource(entity)
        entity
    }

    suspend fun submitIncidentAndSourceForOfficer(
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
    ): Pair<IncidentEntity, SourceLinkEntity> = withContext(Dispatchers.IO) {
        val today = formatIsoToday()
        val incidentId = "inc-usr-${UUID.randomUUID().toString().take(8)}"
        val incident = IncidentEntity(
            id = incidentId,
            officerId = officerId,
            category = category.name,
            title = incidentTitle.trim(),
            date = today,
            docketNumber = docketNumber.trim().ifEmpty { "COMMUNITY-${today.replace("-", "")}" },
            caseStatus = caseStatus.name,
            verificationStatus = verificationStatus.name,
            summary = summary.trim(),
            dvChargeDetail = dvChargeDetail.trim(),
            lautenbergFlag = lautenbergFlag,
        )
        val source = SourceLinkEntity(
            id = "src-usr-${UUID.randomUUID().toString().take(8)}",
            incidentId = incidentId,
            origin = sourceOrigin.name,
            title = sourceTitle.trim(),
            publisher = sourcePublisher.trim().ifEmpty { "Community Submission" },
            url = normalizeHttpsUrl(sourceUrl),
            publishedDate = today,
            isCommunitySubmitted = true,
        )
        dao.insertIncidentWithSource(incident = incident, source = source)
        incident to source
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
        dvChargeDetail: String,
        lautenbergFlag: Boolean,
        sourceOrigin: SourceOrigin,
        sourceTitle: String,
        sourcePublisher: String,
        sourceUrl: String,
    ): Triple<OfficerEntity, IncidentEntity, SourceLinkEntity> = withContext(Dispatchers.IO) {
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
        val officer = OfficerEntity(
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
        )
        val incident = IncidentEntity(
            id = incidentId,
            officerId = officerId,
            category = category.name,
            title = incidentTitle.trim(),
            date = today,
            docketNumber = docketNumber.trim().ifEmpty { "COMMUNITY-${today.replace("-", "")}" },
            caseStatus = caseStatus.name,
            verificationStatus = verificationStatus.name,
            summary = summary.trim(),
            dvChargeDetail = dvChargeDetail.trim(),
            lautenbergFlag = lautenbergFlag,
        )
        val source = SourceLinkEntity(
            id = "src-usr-${UUID.randomUUID().toString().take(8)}",
            incidentId = incidentId,
            origin = sourceOrigin.name,
            title = sourceTitle.trim(),
            publisher = sourcePublisher.trim().ifEmpty { "Community Submission" },
            url = normalizeHttpsUrl(sourceUrl),
            publishedDate = today,
            isCommunitySubmitted = true,
        )
        dao.insertOfficerWithIncidentAndSource(
            officer = officer,
            incident = incident,
            source = source,
        )
        Triple(officer, incident, source)
    }

    suspend fun bulkImportRecords(
        rows: List<BulkRecordRow>,
        tagAsCommunityQueue: Boolean,
    ): List<Triple<OfficerEntity, IncidentEntity, SourceLinkEntity>> = withContext(Dispatchers.IO) {
        if (rows.isEmpty()) return@withContext emptyList()
        val today = formatIsoToday()
        val officerEntities = mutableListOf<OfficerEntity>()
        val incidentEntities = mutableListOf<IncidentEntity>()
        val sourceEntities = mutableListOf<SourceLinkEntity>()
        val created = mutableListOf<Triple<OfficerEntity, IncidentEntity, SourceLinkEntity>>()

        rows.forEach { row ->
            val officerId = "off-imp-${UUID.randomUUID().toString().take(8)}"
            val incidentId = "inc-imp-${UUID.randomUUID().toString().take(8)}"
            val sourceId = "src-imp-${UUID.randomUUID().toString().take(8)}"
            val officer = OfficerEntity(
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
            val incident = IncidentEntity(
                id = incidentId,
                officerId = officerId,
                category = row.category.name,
                title = row.incidentTitle,
                date = row.date,
                docketNumber = row.docketNumber,
                caseStatus = row.caseStatus.name,
                verificationStatus = row.verificationStatus.name,
                summary = row.summary,
                dvChargeDetail = row.dvChargeDetail,
                lautenbergFlag = row.lautenbergFlag,
            )
            val source = SourceLinkEntity(
                id = sourceId,
                incidentId = incidentId,
                origin = row.sourceOrigin.name,
                title = row.sourceTitle,
                publisher = if (tagAsCommunityQueue) "${row.sourcePublisher} (Community Queue)" else row.sourcePublisher,
                url = normalizeHttpsUrl(row.sourceUrl),
                publishedDate = today,
                isCommunitySubmitted = tagAsCommunityQueue,
            )
            officerEntities.add(officer)
            incidentEntities.add(incident)
            sourceEntities.add(source)
            created.add(Triple(officer, incident, source))
        }
        dao.insertBulkBatch(officerEntities, incidentEntities, sourceEntities)
        created
    }

    suspend fun submitIceActivityReport(
        activityType: IceActivityType,
        city: String,
        stateCode: String,
        zipCode: String,
        neighborhood: String,
        description: String,
        sourceUrl: String,
    ): IceReportEntity = withContext(Dispatchers.IO) {
        val stateInfo = UsStatesCatalog.byCode[stateCode.uppercase()]
        val jitterLat = ((city.hashCode() % 100) / 1000.0)
        val jitterLng = ((neighborhood.hashCode() % 100) / 1000.0)
        val lat = (stateInfo?.latitude ?: 39.8283) + jitterLat
        val lng = (stateInfo?.longitude ?: -98.5795) + jitterLng

        val entity = IceReportEntity(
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
            sourceUrl = if (sourceUrl.isNotBlank()) normalizeHttpsUrl(sourceUrl) else "",
            isCommunitySubmitted = true,
        )
        dao.insertIceReport(entity)
        entity
    }

    suspend fun voteOnIceReport(reportId: String, voteDirection: Int): IceReportEntity? = withContext(Dispatchers.IO) {
        val current = dao.getIceReportById(reportId) ?: return@withContext null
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
        current.copy(
            upvotes = upvotes,
            disputes = disputes,
            userVote = newVote,
            verificationTier = updatedTier.name,
        )
    }

    suspend fun submitIceMisconductRecord(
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
    ): IceMisconductEntity = withContext(Dispatchers.IO) {
        val today = formatIsoToday()
        val normalizedUrl = normalizeHttpsUrl(sourceUrl)
        val normalizedState = stateCode.trim().uppercase().ifBlank { "NATIONAL" }
        val link = IceMisconductSourceLink(
            origin = sourceOrigin.name,
            title = sourceTitle.trim().ifBlank { title.trim() },
            publisher = sourcePublisher.trim().ifBlank { "Public Oversight Record" },
            url = normalizedUrl,
            publishedDate = date.trim().ifBlank { today },
        )
        val entity = IceMisconductEntity(
            id = "icem-usr-${UUID.randomUUID().toString().take(8)}",
            division = division.name,
            category = category.name,
            title = title.trim(),
            facilityOrLocation = facilityOrLocation.trim().ifBlank {
                if (normalizedState == "NATIONAL") "Nationwide / Federal" else normalizedState
            },
            stateCode = normalizedState,
            docketOrOigNumber = docketOrOigNumber.trim().ifBlank { "OIG/DOC-${today.replace("-", "")}" },
            date = date.trim().ifBlank { today },
            verificationStatus = verificationStatus.name,
            summary = summary.trim(),
            sourceLinksJson = serializeMisconductLinks(listOf(link)),
            isCommunitySubmitted = true,
        )
        dao.insertIceMisconduct(entity)
        entity
    }

    fun serializeMisconductLinks(links: List<IceMisconductSourceLink>): String =
        runCatching { misconductLinksAdapter.toJson(links) }.getOrDefault("[]")

    fun parseMisconductLinks(rawJson: String): List<IceMisconductSourceLink> =
        runCatching { misconductLinksAdapter.fromJson(rawJson).orEmpty() }.getOrDefault(emptyList())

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
                        dvChargeDetail = incRel.incident.dvChargeDetail,
                        lautenbergFlag = incRel.incident.lautenbergFlag,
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

    private fun IceMisconductEntity.toDomain(): IceMisconductRecord = IceMisconductRecord(
        id = id,
        division = IceDivision.fromKey(division),
        category = IceMisconductCategory.fromKey(category),
        title = title,
        facilityOrLocation = facilityOrLocation,
        stateCode = stateCode,
        docketOrOigNumber = docketOrOigNumber,
        date = date,
        verificationStatus = EvidentiaryStatus.fromKeyOrNull(verificationStatus)
            ?: EvidentiaryStatus.VERIFIED_NEWS_ACCUSATION,
        summary = summary,
        sourceLinks = parseMisconductLinks(sourceLinksJson),
        isCommunitySubmitted = isCommunitySubmitted,
    )

    companion object {
        private const val PREFS_NAME = "civic_seed_prefs"
        private const val KEY_SEED_VERSION = "seeded_schema_version"
        private const val CURRENT_SEED_VERSION = "4.0-dv-lautenberg-ice-oversight"

        private val ISO_DATE_FORMATTER = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        }

        fun formatIsoToday(): String =
            requireNotNull(ISO_DATE_FORMATTER.get()).format(Date())

        private val URL_HOST_REGEX = Regex(
            pattern = "^(https?://)?[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)+(:\\d+)?(/\\S*)?$"
        )

        fun isValidPublicUrl(raw: String): Boolean {
            val trimmed = raw.trim()
            return trimmed.isNotEmpty() && !trimmed.contains(" ") && URL_HOST_REGEX.matches(trimmed)
        }

        fun normalizeUrl(raw: String): String = normalizeHttpsUrl(raw)

        fun normalizeHttpsUrl(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            return when {
                trimmed.startsWith("https://", ignoreCase = true) ->
                    "https://${trimmed.substring(8)}"
                trimmed.startsWith("http://", ignoreCase = true) ->
                    "https://${trimmed.substring(7)}"
                else -> "https://$trimmed"
            }
        }
    }
}
