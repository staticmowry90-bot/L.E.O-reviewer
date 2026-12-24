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
    @Query("SELECT * FROM officers ORDER BY stateCode ASC, fullName ASC")
    suspend fun getAllOfficersWithIncidentsOnce(): List<OfficerWithIncidentsRelation>

    @Transaction
    @Query("SELECT * FROM officers WHERE id = :officerId")
    fun observeOfficerById(officerId: String): Flow<OfficerWithIncidentsRelation?>

    @Query("SELECT * FROM officers WHERE id = :officerId")
    suspend fun getOfficerByIdOnce(officerId: String): OfficerEntity?

    @Query("SELECT * FROM incidents WHERE id = :incidentId")
    suspend fun getIncidentByIdOnce(incidentId: String): IncidentEntity?

    @Query("SELECT COUNT(*) FROM officers")
    suspend fun getOfficerCount(): Int

    @Query("SELECT COUNT(*) FROM ice_reports")
    suspend fun getIceReportCount(): Int

    @Query("SELECT COUNT(*) FROM ice_misconduct")
    suspend fun getIceMisconductCount(): Int

    // Idempotent seed inserts preserve user edits, votes, and community submissions across app updates
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun seedOfficers(officers: List<OfficerEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun seedIncidents(incidents: List<IncidentEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun seedSources(sources: List<SourceLinkEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun seedIceReports(reports: List<IceReportEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun seedIceMisconduct(records: List<IceMisconductEntity>)

    @Query(
        "UPDATE incidents SET dvChargeDetail = :dvChargeDetail, lautenbergFlag = :lautenbergFlag WHERE id = :incidentId AND dvChargeDetail = ''"
    )
    suspend fun backfillSeedDvFields(
        incidentId: String,
        dvChargeDetail: String,
        lautenbergFlag: Boolean,
    )

    @Transaction
    suspend fun seedAll(
        officers: List<OfficerEntity>,
        incidents: List<IncidentEntity>,
        sources: List<SourceLinkEntity>,
        iceReports: List<IceReportEntity>,
        iceMisconduct: List<IceMisconductEntity>,
    ) {
        seedOfficers(officers)
        seedIncidents(incidents)
        seedSources(sources)
        seedIceReports(iceReports)
        seedIceMisconduct(iceMisconduct)
        incidents.forEach { inc ->
            if (inc.dvChargeDetail.isNotBlank() || inc.lautenbergFlag) {
                backfillSeedDvFields(inc.id, inc.dvChargeDetail, inc.lautenbergFlag)
            }
        }
    }

    // Single-record and batch user mutations
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOfficer(officer: OfficerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncident(incident: IncidentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSource(source: SourceLinkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOfficers(officers: List<OfficerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncidents(incidents: List<IncidentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSources(sources: List<SourceLinkEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIceReport(report: IceReportEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIceReports(reports: List<IceReportEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIceMisconduct(record: IceMisconductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIceMisconductBatch(records: List<IceMisconductEntity>)

    @Transaction
    suspend fun insertIncidentWithSource(
        incident: IncidentEntity,
        source: SourceLinkEntity,
    ) {
        insertIncident(incident)
        insertSource(source)
    }

    @Transaction
    suspend fun insertOfficerWithIncidentAndSource(
        officer: OfficerEntity,
        incident: IncidentEntity,
        source: SourceLinkEntity,
    ) {
        insertOfficer(officer)
        insertIncident(incident)
        insertSource(source)
    }

    @Transaction
    suspend fun insertBulkBatch(
        officers: List<OfficerEntity>,
        incidents: List<IncidentEntity>,
        sources: List<SourceLinkEntity>,
    ) {
        insertOfficers(officers)
        insertIncidents(incidents)
        insertSources(sources)
    }

    @Query("SELECT * FROM ice_reports ORDER BY timestampMillis DESC")
    fun observeAllIceReports(): Flow<List<IceReportEntity>>

    @Query("SELECT * FROM ice_reports ORDER BY timestampMillis DESC")
    suspend fun getAllIceReportsOnce(): List<IceReportEntity>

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

    @Query("SELECT * FROM ice_misconduct ORDER BY date DESC, title ASC")
    fun observeAllIceMisconduct(): Flow<List<IceMisconductEntity>>

    @Query("SELECT * FROM ice_misconduct ORDER BY date DESC, title ASC")
    suspend fun getAllIceMisconductOnce(): List<IceMisconductEntity>
}
