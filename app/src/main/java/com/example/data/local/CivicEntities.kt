package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "officers",
    indices = [
        Index(value = ["stateCode", "fullName"]),
        Index(value = ["zipCode"]),
    ],
)
data class OfficerEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val badgeNumber: String,
    val department: String,
    val city: String,
    val stateCode: String,
    val zipCode: String,
    val rank: String,
    val employmentStatus: String,
    val yearsOfService: Int,
)

@Entity(
    tableName = "incidents",
    foreignKeys = [
        ForeignKey(
            entity = OfficerEntity::class,
            parentColumns = ["id"],
            childColumns = ["officerId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("officerId")],
)
data class IncidentEntity(
    @PrimaryKey val id: String,
    val officerId: String,
    val category: String,
    val title: String,
    val date: String,
    val docketNumber: String,
    val caseStatus: String,
    val verificationStatus: String = "",
    val summary: String,
    val dvChargeDetail: String = "",
    val lautenbergFlag: Boolean = false,
)

@Entity(
    tableName = "source_links",
    foreignKeys = [
        ForeignKey(
            entity = IncidentEntity::class,
            parentColumns = ["id"],
            childColumns = ["incidentId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("incidentId")],
)
data class SourceLinkEntity(
    @PrimaryKey val id: String,
    val incidentId: String,
    val origin: String,
    val title: String,
    val publisher: String,
    val url: String,
    val publishedDate: String,
    val isCommunitySubmitted: Boolean,
)

@Entity(
    tableName = "ice_reports",
    indices = [
        Index(value = ["timestampMillis"]),
        Index(value = ["stateCode"]),
    ],
)
data class IceReportEntity(
    @PrimaryKey val id: String,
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
    val userVote: Int, // 1 = upvoted, -1 = disputed, 0 = neutral
    val sourceOrigin: String,
    val sourceLabel: String,
    val sourceUrl: String,
    val isCommunitySubmitted: Boolean,
)

@Entity(
    tableName = "ice_misconduct",
    indices = [
        Index(value = ["stateCode"]),
        Index(value = ["division"]),
        Index(value = ["category"]),
        Index(value = ["date"]),
    ],
)
data class IceMisconductEntity(
    @PrimaryKey val id: String,
    val division: String,
    val category: String,
    val title: String,
    val facilityOrLocation: String,
    val stateCode: String,
    val docketOrOigNumber: String,
    val date: String,
    val verificationStatus: String,
    val summary: String,
    val sourceLinksJson: String,
    val isCommunitySubmitted: Boolean,
)

data class IncidentWithSourcesRelation(
    @Embedded val incident: IncidentEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "incidentId",
    )
    val sources: List<SourceLinkEntity>,
)

data class OfficerWithIncidentsRelation(
    @Embedded val officer: OfficerEntity,
    @Relation(
        entity = IncidentEntity::class,
        parentColumn = "id",
        entityColumn = "officerId",
    )
    val incidents: List<IncidentWithSourcesRelation>,
)
