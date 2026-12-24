package com.example.data.model

import com.squareup.moshi.JsonClass

enum class IncidentCategory(val label: String, val shortLabel: String) {
    EXCESSIVE_FORCE("Violent Offenses / Excessive Force", "Excessive Force"),
    COURT_CASE("Court Cases & Legal Outcomes", "Court Cases"),
    OUI_DUI("OUI / DUI Arrests", "OUI / DUI"),
    DOMESTIC_VIOLENCE("Domestic Violence Reports", "Domestic Violence"),
    POLICY_VIOLATION("Other Policy Violations", "Policy Violations");

    companion object {
        fun fromKey(key: String): IncidentCategory =
            entries.find { it.name.equals(key, ignoreCase = true) } ?: POLICY_VIOLATION
    }
}

enum class CaseStatus(val label: String) {
    PENDING("Pending"),
    CONVICTED("Convicted"),
    ACQUITTED("Acquitted"),
    SETTLED("Settled"),
    SUSTAINED("Sustained"),
    UNDER_INVESTIGATION("Under Investigation");

    companion object {
        fun fromKey(key: String): CaseStatus =
            entries.find { it.name.equals(key, ignoreCase = true) } ?: PENDING
    }
}

enum class EmploymentStatus(val label: String) {
    ACTIVE_DUTY("Active Duty"),
    SUSPENDED("Suspended"),
    TERMINATED("Terminated"),
    RESIGNED("Resigned"),
    DECERTIFIED("Decertified");

    companion object {
        fun fromKey(key: String): EmploymentStatus =
            entries.find { it.name.equals(key, ignoreCase = true) } ?: ACTIVE_DUTY
    }
}

enum class SourceOrigin(
    val label: String,
    val shortLabel: String,
    val description: String,
) {
    OFFICIAL_PUBLIC_RECORD(
        label = "Official Public Records & Court Dockets",
        shortLabel = "Verified Public Record",
        description = "FOIA releases, PACER / municipal court dockets, and state POST decertification filings.",
    ),
    ACCOUNTABILITY_DATABASE(
        label = "Existing Accountability Databases",
        shortLabel = "Database Index",
        description = "Cross-referenced profiles from OpenOversight, Brady List, CopCheck, and state oversight portals.",
    ),
    SOCIAL_MEDIA_VIDEO(
        label = "Social Media & Video Evidence",
        shortLabel = "Community / Media Link",
        description = "Bystander video, bodycam uploads, investigative reporting, and community-submitted threads.",
    );

    companion object {
        fun fromKey(key: String): SourceOrigin =
            entries.find { it.name.equals(key, ignoreCase = true) } ?: SOCIAL_MEDIA_VIDEO
    }
}

enum class IceActivityType(val label: String, val shortLabel: String) {
    CHECKPOINT("Checkpoint / Staging", "Checkpoint"),
    RAID("Enforcement Action / Raid", "Raid"),
    SIGHTING("Unmarked Vehicle Sighting", "Sighting"),
    TRANSPORT("Detention Transport", "Transport");

    companion object {
        fun fromKey(key: String): IceActivityType =
            entries.find { it.name.equals(key, ignoreCase = true) } ?: SIGHTING
    }
}

enum class VerificationTier(val label: String) {
    LEGAL_AID_CONFIRMED("Legal Aid / Press Confirmed"),
    CORROBORATED("Community Corroborated"),
    COMMUNITY_REPORTED("Community Reported");

    companion object {
        fun fromKey(key: String): VerificationTier =
            entries.find { it.name.equals(key, ignoreCase = true) } ?: COMMUNITY_REPORTED
    }
}

enum class EvidentiaryStatus(
    val label: String,
    val badgeSubtitle: String,
    val description: String,
) {
    CONVICTED_DECERTIFIED(
        label = "Convicted / Decertified",
        badgeSubtitle = "High Verification",
        description = "Backed by criminal court conviction, guilty plea, or official state POST / MCJA revocation.",
    ),
    SUBSTANTIATED_SETTLED(
        label = "Substantiated / Settled",
        badgeSubtitle = "Verified Record",
        description = "Backed by an internal affairs finding, civil lawsuit settlement, or official FOAA/FOIA disciplinary release.",
    ),
    PENDING_INDICTED(
        label = "Pending Charges / Indicted",
        badgeSubtitle = "Presumed Innocent Pending Trial",
        description = "Backed by active court dockets, grand jury indictments, or official arrest records.",
    ),
    VERIFIED_NEWS_ACCUSATION(
        label = "Verified News / Public Accusation",
        badgeSubtitle = "Reported / Under Review",
        description = "Backed by 2+ reputable news reports, public bodycam/bystander video, or formal civilian complaints under investigation.",
    );

    companion object {
        fun fromKeyOrNull(key: String?): EvidentiaryStatus? {
            if (key.isNullOrBlank()) return null
            val normalized = key.trim().uppercase().replace("-", "_").replace(" ", "_")
            return entries.find { it.name == normalized } ?: when {
                normalized.contains("CONVICT") || normalized.contains("DECERT") -> CONVICTED_DECERTIFIED
                normalized.contains("SUBSTAN") || normalized.contains("SETTL") || normalized.contains("FOIA") || normalized.contains("FOAA") -> SUBSTANTIATED_SETTLED
                normalized.contains("PEND") || normalized.contains("INDICT") || normalized.contains("CHARGE") -> PENDING_INDICTED
                normalized.contains("NEWS") || normalized.contains("ACCUS") || normalized.contains("MEDIA") -> VERIFIED_NEWS_ACCUSATION
                else -> null
            }
        }

        fun infer(
            explicitKey: String?,
            caseStatus: CaseStatus,
            employmentStatus: EmploymentStatus = EmploymentStatus.ACTIVE_DUTY,
            sources: List<SourceReference> = emptyList(),
        ): EvidentiaryStatus {
            fromKeyOrNull(explicitKey)?.let { return it }
            return when {
                caseStatus == CaseStatus.CONVICTED || employmentStatus == EmploymentStatus.DECERTIFIED ->
                    CONVICTED_DECERTIFIED
                caseStatus == CaseStatus.SUSTAINED || caseStatus == CaseStatus.SETTLED ->
                    SUBSTANTIATED_SETTLED
                caseStatus == CaseStatus.PENDING ->
                    PENDING_INDICTED
                caseStatus == CaseStatus.UNDER_INVESTIGATION ->
                    VERIFIED_NEWS_ACCUSATION
                sources.any { it.origin == SourceOrigin.OFFICIAL_PUBLIC_RECORD } ->
                    SUBSTANTIATED_SETTLED
                else ->
                    VERIFIED_NEWS_ACCUSATION
            }
        }
    }
}

enum class DateRangeFilter(val label: String) {
    ALL("All Dates"),
    RECENT_2025_2026("2025–2026"),
    YEAR_2024("2024"),
    YEAR_2023("2023"),
    PRE_2023("2022 & Earlier"),
}

data class UserLocation(
    val city: String? = null,
    val stateCode: String? = null,
    val zipCode: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isAutoDetected: Boolean = false,
) {
    val isNational: Boolean get() = stateCode.isNullOrBlank() && zipCode.isNullOrBlank()

    fun displayLabel(): String = when {
        !city.isNullOrBlank() && !stateCode.isNullOrBlank() && !zipCode.isNullOrBlank() ->
            "$city, $stateCode · $zipCode"
        !city.isNullOrBlank() && !stateCode.isNullOrBlank() ->
            "$city, $stateCode"
        !zipCode.isNullOrBlank() && !stateCode.isNullOrBlank() ->
            "ZIP $zipCode ($stateCode)"
        !stateCode.isNullOrBlank() ->
            stateCode
        else -> "All 50 States"
    }
}

data class SourceReference(
    val id: String,
    val incidentId: String,
    val origin: SourceOrigin,
    val title: String,
    val publisher: String,
    val url: String,
    val publishedDate: String,
    val isCommunitySubmitted: Boolean,
)

data class IncidentRecord(
    val id: String,
    val officerId: String,
    val category: IncidentCategory,
    val title: String,
    val date: String,
    val docketNumber: String,
    val caseStatus: CaseStatus,
    val verificationStatus: EvidentiaryStatus,
    val summary: String,
    val sources: List<SourceReference>,
) {
    val hasVerifiedOfficialSource: Boolean =
        sources.any { it.origin == SourceOrigin.OFFICIAL_PUBLIC_RECORD }
}

data class OfficerProfile(
    val id: String,
    val fullName: String,
    val badgeNumber: String,
    val department: String,
    val city: String,
    val stateCode: String,
    val zipCode: String,
    val rank: String,
    val employmentStatus: EmploymentStatus,
    val yearsOfService: Int,
    val incidents: List<IncidentRecord>,
) {
    val verifiedRecordCount: Int = incidents.sumOf { inc ->
        inc.sources.count { it.origin == SourceOrigin.OFFICIAL_PUBLIC_RECORD }
    }

    val databaseIndexCount: Int = incidents.sumOf { inc ->
        inc.sources.count { it.origin == SourceOrigin.ACCOUNTABILITY_DATABASE }
    }

    val communityLinkCount: Int = incidents.sumOf { inc ->
        inc.sources.count { it.origin == SourceOrigin.SOCIAL_MEDIA_VIDEO || it.isCommunitySubmitted }
    }

    val categories: Set<IncidentCategory> = incidents.mapTo(LinkedHashSet()) { it.category }

    val statuses: Set<CaseStatus> = incidents.mapTo(LinkedHashSet()) { it.caseStatus }

    val verificationStatuses: Set<EvidentiaryStatus> =
        incidents.mapTo(LinkedHashSet()) { it.verificationStatus }

    val highestVerificationStatus: EvidentiaryStatus? =
        incidents.minByOrNull { it.verificationStatus.ordinal }?.verificationStatus

    val hasVerifiedOfficialRecord: Boolean = verifiedRecordCount > 0
}

data class IceActivityReport(
    val id: String,
    val activityType: IceActivityType,
    val city: String,
    val stateCode: String,
    val zipCode: String,
    val neighborhood: String,
    val latitude: Double,
    val longitude: Double,
    val timestampMillis: Long,
    val description: String,
    val verificationTier: VerificationTier,
    val upvotes: Int,
    val disputes: Int,
    val userVote: Int, // 1 = upvoted, -1 = disputed, 0 = none
    val sourceOrigin: SourceOrigin,
    val sourceLabel: String,
    val sourceUrl: String,
    val isCommunitySubmitted: Boolean,
) {
    val credibilityScore: Int
        get() = (upvotes - disputes * 2).coerceAtLeast(0)
}

// --- Moshi JSON Seed DTOs ---

@JsonClass(generateAdapter = true)
data class SeedDatasetDto(
    val schemaVersion: String,
    val datasetNotice: String,
    val officers: List<SeedOfficerDto>,
    val iceReports: List<SeedIceReportDto>,
)

@JsonClass(generateAdapter = true)
data class SeedOfficerDto(
    val id: String,
    val fullName: String,
    val badgeNumber: String,
    val department: String,
    val city: String,
    val stateCode: String,
    val zipCode: String,
    val rank: String,
    val employmentStatus: String,
    val yearsOfService: Int,
    val incidents: List<SeedIncidentDto>,
)

@JsonClass(generateAdapter = true)
data class SeedIncidentDto(
    val id: String,
    val category: String,
    val title: String,
    val date: String,
    val docketNumber: String,
    val caseStatus: String,
    val verificationStatus: String? = null,
    val summary: String,
    val sources: List<SeedSourceDto>,
)

@JsonClass(generateAdapter = true)
data class SeedSourceDto(
    val id: String,
    val origin: String,
    val title: String,
    val publisher: String,
    val url: String,
    val publishedDate: String,
    val isCommunitySubmitted: Boolean,
)

@JsonClass(generateAdapter = true)
data class SeedIceReportDto(
    val id: String,
    val activityType: String,
    val city: String,
    val stateCode: String,
    val zipCode: String,
    val neighborhood: String,
    val latitude: Double,
    val longitude: Double,
    val timestampMillis: Long,
    val description: String,
    val verificationTier: String,
    val upvotes: Int,
    val disputes: Int,
    val sourceOrigin: String,
    val sourceLabel: String,
    val sourceUrl: String,
)
