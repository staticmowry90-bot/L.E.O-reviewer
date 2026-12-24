package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CivicDao {

    @Transaction
    @Query("SELECT * FROM officers ORDER BY stateCode ASC, fullName ASC")
    fun observeAllOfficersWithIncidents(): Flow<List<OfficerWithIncidentsRelation>>

    @Transaction
    @Query("SELECT * FROM officers WHERE id = :officerId")
    fun observeOfficerById(officerId: String): Flow<OfficerWithIncidentsRelation?>

    // Idempotent seed inserts preserve user edits, votes, and community submissions across app updates
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun seedOfficers(officers: List<OfficerEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun seedIncidents(incidents: List<IncidentEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun seedSources(sources: List<SourceLinkEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun seedIceReports(reports: List<IceReportEntity>)

    // Single-record user mutations
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOfficer(officer: OfficerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncident(incident: IncidentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSource(source: SourceLinkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIceReport(report: IceReportEntity)

    @Query("SELECT * FROM ice_reports ORDER BY timestampMillis DESC")
    fun observeAllIceReports(): Flow<List<IceReportEntity>>

    @Query("SELECT * FROM ice_reports WHERE id = :reportId")
    suspend fun getIceReportById(reportId: String): IceReportEntity?

    @Query(
        "UPDATE ice_reports SET upvotes = :upvotes, disputes = :disputes, userVote = :userVote, verificationTier = :verificationTier WHERE id = :reportId"
    )
    suspend fun updateIceVote(
        reportId: String,
        upvotes: Int,
        disputes: Int,
        userVote: Int,
        verificationTier: String,
    )
}
