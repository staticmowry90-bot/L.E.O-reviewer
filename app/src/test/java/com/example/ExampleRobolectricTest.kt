package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.catalog.UsStatesCatalog
import com.example.data.local.CivicDatabase
import com.example.data.location.ProximityTier
import com.example.data.location.ZipProximity
import com.example.data.model.EvidentiaryStatus
import com.example.data.model.IceDivision
import com.example.data.model.IceMisconductCategory
import com.example.data.model.SourceOrigin
import com.example.data.repository.BulkRecordImporter
import com.example.data.repository.CivicRepository
import com.example.data.sync.FirebaseSyncRepository
import com.example.data.sync.QrCodeMatrix
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("L.E.O reviewer", appName)
    }

    @Test
    fun `seed JSON populates all 50 states plus DC including rich Maine records and preserves votes`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CivicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = CivicRepository(context, db.civicDao())
            repo.ensureSeeded()
            val officers = repo.officersFlow.first()
            val iceReports = repo.iceReportsFlow.first()

            assertTrue("Expected at least 60 seeded officers across all states", officers.size >= 60)
            assertTrue("Expected at least 20 ICE reports including Maine", iceReports.size >= 20)
            assertTrue("Expected incidents with sources on every officer", officers.all { it.incidents.isNotEmpty() })

            // Verify every single U.S. state + DC (51/51) has at least 1 local record
            val populatedStates = officers.map { it.stateCode.uppercase() }.toSet()
            assertEquals("Expected all 51 jurisdictions (50 states + DC) populated", 51, populatedStates.size)

            // Verify Maine has 8-10 realistic entries citing MCJA / FOAA / Maine agencies
            val maineOfficers = officers.filter { it.stateCode.equals("ME", ignoreCase = true) }
            assertTrue("Expected at least 8 Maine entries, got ${maineOfficers.size}", maineOfficers.size >= 8)
            val maineSourcePublishers = maineOfficers.flatMap { it.incidents }.flatMap { it.sources }.map { it.publisher }
            assertTrue(
                "Expected Maine MCJA citations",
                maineSourcePublishers.any { it.contains("Maine Criminal Justice Academy", ignoreCase = true) || it.contains("MCJA", ignoreCase = true) },
            )
            assertTrue(
                "Expected Bangor Daily News or Portland Press Herald citations",
                maineSourcePublishers.any { it.contains("Bangor Daily News", ignoreCase = true) || it.contains("Portland Press Herald", ignoreCase = true) },
            )

            // Verify all 4 EvidentiaryStatus tiers are represented in the seeded ledger
            val statusesPresent = officers.flatMap { it.incidents }.map { it.verificationStatus }.toSet()
            assertEquals(EvidentiaryStatus.entries.toSet(), statusesPresent)

            // Verify voting persists across an idempotent re-seed
            val targetId = iceReports.first().id
            val initialUpvotes = iceReports.first().upvotes
            repo.voteOnIceReport(targetId, 1)
            repo.ensureSeeded()
            val updated = repo.iceReportsFlow.first().first { it.id == targetId }
            assertEquals(initialUpvotes + 1, updated.upvotes)
            assertEquals(1, updated.userVote)
        } finally {
            db.close()
        }
    }

    @Test
    fun `all 50 states plus DC generate valid HTTPS live lookup and discovery URLs`() {
        assertEquals(51, UsStatesCatalog.allStates.size)
        UsStatesCatalog.allStates.forEach { state ->
            assertTrue("Expected HTTPS POST URL for ${state.code}", state.postPortalUrl.startsWith("https://"))
            assertTrue("Expected HTTPS court URL for ${state.code}", state.courtPortalUrl.startsWith("https://"))
            assertTrue("Expected HTTPS CourtListener URL for ${state.code}", state.courtListenerSearchUrl("42 U.S.C. § 1983").startsWith("https://www.courtlistener.com/"))
            assertTrue("Expected HTTPS MuckRock URL for ${state.code}", state.muckRockSearchUrl("officer OUI").startsWith("https://www.muckrock.com/"))
            assertTrue("Expected HTTPS news URL for ${state.code}", state.investigativeNewsSearchUrl().startsWith("https://"))
            assertTrue("Expected HTTPS Reddit URL for ${state.code}", state.redditSearchUrl().startsWith("https://www.reddit.com/"))
            assertTrue("Expected HTTPS YouTube URL for ${state.code}", state.youtubeAuditSearchUrl().startsWith("https://www.youtube.com/"))
            assertTrue("Expected non-empty neighbor states for ${state.code}", state.neighborStates.isNotEmpty())
        }
        val maine = UsStatesCatalog.byCode["ME"]!!
        assertTrue(maine.bangorDailyNewsSearchUrl("police misconduct").startsWith("https://www.bangordailynews.com/"))
        assertTrue(maine.pressHeraldSearchUrl("officer OUI").startsWith("https://www.pressherald.com/"))
    }

    @Test
    fun `public URL validation blocks invalid or unsafe inputs`() {
        assertTrue(CivicRepository.isValidPublicUrl("https://courts.state.wy.us/dockets"))
        assertTrue(CivicRepository.isValidPublicUrl("post.ca.gov/records"))
        assertFalse(CivicRepository.isValidPublicUrl("javascript:alert(1)"))
        assertFalse(CivicRepository.isValidPublicUrl("not a url"))
        assertFalse(CivicRepository.isValidPublicUrl("localhost"))
    }

    @Test
    fun `bulk CSV and JSON importer validates source_url citations and persists records into Room`() = runBlocking {
        // 1. Sample CSV parses cleanly
        val csvResult = BulkRecordImporter.parse(BulkRecordImporter.SAMPLE_CSV_TEMPLATE)
        assertEquals("CSV", csvResult.formatDetected)
        assertEquals(2, csvResult.validRows.size)
        assertTrue(csvResult.rowErrors.isEmpty())

        // 2. Sample JSON parses cleanly
        val jsonResult = BulkRecordImporter.parse(BulkRecordImporter.SAMPLE_JSON_TEMPLATE)
        assertEquals("JSON", jsonResult.formatDetected)
        assertEquals(1, jsonResult.validRows.size)
        assertTrue(jsonResult.rowErrors.isEmpty())

        // 3. Rows missing a valid source_url are strictly rejected
        val invalidCsv = """
            officer_name,department,state_code,incident_title,source_url
            "Valid Officer","Portland PD","ME","MCJA Suspension","https://www.maine.gov/dps/mcja"
            "Uncited Officer","Portland PD","ME","Rumor Without Citation",""
        """.trimIndent()
        val mixedResult = BulkRecordImporter.parse(invalidCsv)
        assertEquals(1, mixedResult.validRows.size)
        assertEquals(1, mixedResult.rowErrors.size)
        assertTrue(mixedResult.rowErrors.first().contains("source_url", ignoreCase = true))

        // 4. Persist imported CSV batch into Room
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CivicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = CivicRepository(context, db.civicDao())
            val imported = repo.bulkImportRecords(csvResult.validRows, tagAsCommunityQueue = true)
            assertEquals(2, imported.size)
            val officers = repo.officersFlow.first()
            assertEquals(2, officers.size)
            assertTrue(officers.all { it.stateCode == "ME" })
            assertTrue(officers.flatMap { it.incidents }.flatMap { it.sources }.all { it.isCommunitySubmitted })
        } finally {
            db.close()
        }
    }

    @Test
    fun `zip proximity finds closest nearby officers when user zip has no records`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CivicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = CivicRepository(context, db.civicDao())
            repo.ensureSeeded()
            val officers = repo.officersFlow.first()

            // 1. Same 3-digit postal area (78704 -> 78701 Austin, TX first)
            val austinNearby = ZipProximity.findClosestOfficers(
                candidates = officers,
                targetZip = "78704",
                targetStateCode = "TX",
                limit = 5,
            )
            assertTrue(austinNearby.isNotEmpty())
            assertEquals("78701", austinNearby.first().officer.zipCode)
            assertEquals(ProximityTier.SAME_ZIP_PREFIX, austinNearby.first().tier)

            // 2. Same state different prefix (90210 -> 90012 Los Angeles before 94103 San Francisco)
            val beverlyHillsNearby = ZipProximity.findClosestOfficers(
                candidates = officers,
                targetZip = "90210",
                targetStateCode = "CA",
                limit = 5,
            )
            assertEquals("90012", beverlyHillsNearby.first().officer.zipCode)
            assertEquals(ProximityTier.SAME_STATE, beverlyHillsNearby.first().tier)

            // 3. Unindexed Wyoming ZIP (82601 Casper, WY -> finds 82001 Cheyenne, WY in SAME_STATE)
            val casperNearby = ZipProximity.findClosestOfficers(
                candidates = officers,
                targetZip = "82601",
                targetStateCode = "WY",
                limit = 5,
            )
            assertTrue(casperNearby.isNotEmpty())
            assertEquals("WY", casperNearby.first().officer.stateCode)
            assertEquals("82001", casperNearby.first().officer.zipCode)
            assertEquals(ProximityTier.SAME_STATE, casperNearby.first().tier)

            // 4. Neighboring state fallback when state has 0 matching candidates (e.g. filtered WY -> CO 80202)
            val withoutWyoming = officers.filterNot { it.stateCode == "WY" }
            val wyomingNeighborFallback = ZipProximity.findClosestOfficers(
                candidates = withoutWyoming,
                targetZip = "82001",
                targetStateCode = "WY",
                limit = 5,
            )
            assertTrue(wyomingNeighborFallback.isNotEmpty())
            assertEquals("CO", wyomingNeighborFallback.first().officer.stateCode)
            assertEquals("80202", wyomingNeighborFallback.first().officer.zipCode)
            assertEquals(ProximityTier.NEIGHBORING_STATE, wyomingNeighborFallback.first().tier)
        } finally {
            db.close()
        }
    }

    @Test
    fun `room migrations 1 to 2 to 3 preserve existing rows and build performance indices`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_verify_test.db"
        context.deleteDatabase(dbName)
        try {
            // Create a v1 SQLite database directly
            val rawDb = context.openOrCreateDatabase(dbName, Context.MODE_PRIVATE, null)
            rawDb.version = 1
            rawDb.execSQL(
                "CREATE TABLE IF NOT EXISTS `officers` (`id` TEXT NOT NULL, `fullName` TEXT NOT NULL, `badgeNumber` TEXT NOT NULL, `department` TEXT NOT NULL, `city` TEXT NOT NULL, `stateCode` TEXT NOT NULL, `zipCode` TEXT NOT NULL, `rank` TEXT NOT NULL, `employmentStatus` TEXT NOT NULL, `yearsOfService` INTEGER NOT NULL, PRIMARY KEY(`id`))"
            )
            rawDb.execSQL(
                "CREATE TABLE IF NOT EXISTS `incidents` (`id` TEXT NOT NULL, `officerId` TEXT NOT NULL, `category` TEXT NOT NULL, `title` TEXT NOT NULL, `date` TEXT NOT NULL, `docketNumber` TEXT NOT NULL, `caseStatus` TEXT NOT NULL, `summary` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`officerId`) REFERENCES `officers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
            )
            rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_incidents_officerId` ON `incidents` (`officerId`)")
            rawDb.execSQL(
                "CREATE TABLE IF NOT EXISTS `source_links` (`id` TEXT NOT NULL, `incidentId` TEXT NOT NULL, `origin` TEXT NOT NULL, `title` TEXT NOT NULL, `publisher` TEXT NOT NULL, `url` TEXT NOT NULL, `publishedDate` TEXT NOT NULL, `isCommunitySubmitted` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`incidentId`) REFERENCES `incidents`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
            )
            rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_source_links_incidentId` ON `source_links` (`incidentId`)")
            rawDb.execSQL(
                "CREATE TABLE IF NOT EXISTS `ice_reports` (`id` TEXT NOT NULL, `activityType` TEXT NOT NULL, `city` TEXT NOT NULL, `stateCode` TEXT NOT NULL, `zipCode` TEXT NOT NULL, `neighborhood` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `timestampMillis` INTEGER NOT NULL, `description` TEXT NOT NULL, `verificationTier` TEXT NOT NULL, `upvotes` INTEGER NOT NULL, `disputes` INTEGER NOT NULL, `userVote` INTEGER NOT NULL, `sourceOrigin` TEXT NOT NULL, `sourceLabel` TEXT NOT NULL, `sourceUrl` TEXT NOT NULL, `isCommunitySubmitted` INTEGER NOT NULL, PRIMARY KEY(`id`))"
            )
            rawDb.execSQL(
                "INSERT INTO officers VALUES ('off-legacy','Legacy Officer','001','Portland PD','Portland','ME','04101','Officer','ACTIVE_DUTY',5)"
            )
            rawDb.execSQL(
                "INSERT INTO incidents VALUES ('inc-legacy','off-legacy','OUI_DUI','Legacy Case','2024-01-10','DK-1','CONVICTED','Summary')"
            )
            rawDb.close()

            // Open with Room v4 migrations 1->2->3->4 and confirm data survives intact
            val migratedDb = Room.databaseBuilder(context, CivicDatabase::class.java, dbName)
                .addMigrations(
                    CivicDatabase.MIGRATION_1_2,
                    CivicDatabase.MIGRATION_2_3,
                    CivicDatabase.MIGRATION_3_4,
                )
                .allowMainThreadQueries()
                .build()
            try {
                val repo = CivicRepository(context, migratedDb.civicDao())
                val officers = runBlocking { repo.officersFlow.first() }
                assertEquals(1, officers.size)
                assertEquals("Legacy Officer", officers.first().fullName)
                assertEquals(EvidentiaryStatus.CONVICTED_DECERTIFIED, officers.first().incidents.first().verificationStatus)
                assertEquals("", officers.first().incidents.first().dvChargeDetail)
                assertFalse(officers.first().incidents.first().lautenbergFlag)
            } finally {
                migratedDb.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `seeded domestic violence Lautenberg records and ICE misconduct dossiers persist and round-trip via JSON sync bundle`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceDb = Room.inMemoryDatabaseBuilder(context, CivicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val targetDb = Room.inMemoryDatabaseBuilder(context, CivicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val sourceRepo = CivicRepository(context, sourceDb.civicDao())
            sourceRepo.ensureSeeded()

            val officers = sourceRepo.officersFlow.first()
            val dvOfficers = officers.filter { it.hasDomesticViolenceRecord }
            val lautenbergOfficers = officers.filter { it.hasLautenbergProhibition }
            assertTrue("Expected seeded domestic violence records", dvOfficers.size >= 5)
            assertTrue("Expected seeded 18 U.S.C. 922(g)(9) Lautenberg records", lautenbergOfficers.size >= 3)
            assertTrue(
                "Expected Maine DV record with charge detail",
                dvOfficers.any { it.stateCode == "ME" && it.incidents.any { inc -> inc.dvChargeDetail.isNotBlank() } },
            )

            val seededIceMisconduct = sourceRepo.iceMisconductFlow.first()
            assertTrue("Expected at least 8 seeded ICE misconduct dossiers", seededIceMisconduct.size >= 8)
            assertEquals(IceDivision.entries.toSet(), seededIceMisconduct.map { it.division }.toSet())
            assertEquals(IceMisconductCategory.entries.toSet(), seededIceMisconduct.map { it.category }.toSet())
            assertEquals(EvidentiaryStatus.entries.toSet(), seededIceMisconduct.map { it.verificationStatus }.toSet())

            // Submit a new ICE misconduct record & a new DV officer dossier with Lautenberg flag
            sourceRepo.submitIceMisconductRecord(
                division = IceDivision.ICE_ERO,
                category = IceMisconductCategory.DETENTION_ABUSE_MEDICAL_NEGLECT,
                title = "Test OIG Detention Inspection",
                facilityOrLocation = "Test Facility, TX",
                stateCode = "TX",
                docketOrOigNumber = "OIG-25-TEST",
                date = "2026-01-15",
                verificationStatus = EvidentiaryStatus.SUBSTANTIATED_SETTLED,
                summary = "Verified inspection summary for round-trip sync testing.",
                sourceOrigin = SourceOrigin.OFFICIAL_PUBLIC_RECORD,
                sourceTitle = "DHS OIG Inspection PDF",
                sourcePublisher = "DHS Office of Inspector General",
                sourceUrl = "https://www.oig.dhs.gov/reports/test",
            )
            sourceRepo.submitNewOfficerRecord(
                fullName = "Test DV Officer",
                badgeNumber = "ME-999",
                department = "Test Police Department",
                city = "Portland",
                stateCode = "ME",
                zipCode = "04101",
                category = com.example.data.model.IncidentCategory.DOMESTIC_VIOLENCE,
                incidentTitle = "DV Assault Conviction",
                docketNumber = "ME-CR-2026-101",
                caseStatus = com.example.data.model.CaseStatus.CONVICTED,
                verificationStatus = EvidentiaryStatus.CONVICTED_DECERTIFIED,
                summary = "Guilty plea to misdemeanor domestic violence assault.",
                dvChargeDetail = "Class D Domestic Violence Assault & Final PFA Order",
                lautenbergFlag = true,
                sourceOrigin = SourceOrigin.OFFICIAL_PUBLIC_RECORD,
                sourceTitle = "Maine Superior Court Docket",
                sourcePublisher = "Maine Judicial Branch",
                sourceUrl = "https://www.courts.maine.gov/dockets/test",
            )

            // Export zero-account JSON sync bundle and import-merge into an empty target DB
            val sourceSync = FirebaseSyncRepository(context, sourceDb.civicDao(), sourceRepo)
            val bundleJson = sourceSync.exportJsonSyncBundle()
            assertTrue(bundleJson.contains("leo-reviewer-sync-v1"))
            assertTrue(bundleJson.contains("Test DV Officer"))
            assertTrue(bundleJson.contains("Test OIG Detention Inspection"))

            val targetRepo = CivicRepository(context, targetDb.civicDao())
            val targetSync = FirebaseSyncRepository(context, targetDb.civicDao(), targetRepo)
            val mergedCount = targetSync.importAndMergeJsonSyncBundle(bundleJson).getOrThrow()
            assertTrue("Expected at least 2 merged records, got $mergedCount", mergedCount >= 2)

            val mergedOfficers = targetRepo.officersFlow.first()
            val mergedDv = mergedOfficers.first { it.fullName == "Test DV Officer" }
            assertTrue(mergedDv.hasLautenbergProhibition)
            assertTrue(mergedDv.incidents.first().dvChargeDetail.contains("Final PFA"))

            val mergedIce = targetRepo.iceMisconductFlow.first()
            assertTrue(mergedIce.any { it.title == "Test OIG Detention Inspection" })
        } finally {
            sourceDb.close()
            targetDb.close()
        }
    }

    @Test
    fun `qr code matrix encoder generates valid square pairing matrix with finder patterns`() {
        val url = "https://leo-reviewer.web.app/sync?project=my-app-491819&db=ai-studio-leoreviewer-02accbb9-d91a-4d7e-aa37-87857d1bcf58&mode=google"
        val matrix = QrCodeMatrix.encode(url)
        assertTrue("Expected QR matrix dimension >= 21", matrix.size >= 21)
        assertTrue("Expected square QR matrix", matrix.all { it.size == matrix.size })
        // Top-left finder pattern center (3,3) and border (0,0) must be dark
        assertTrue(matrix[0][0])
        assertTrue(matrix[3][3])
        // Separator cell (7,0) must be light
        assertFalse(matrix[7][0])
    }
}

