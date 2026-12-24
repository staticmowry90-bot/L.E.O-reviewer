package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.catalog.UsStatesCatalog
import com.example.data.local.CivicDatabase
import com.example.data.repository.CivicRepository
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
    fun `seed JSON loads cleanly into Room and idempotent re-seed preserves votes`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CivicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = CivicRepository(context, db.civicDao())
            repo.ensureSeeded()
            val officers = repo.officersFlow.first()
            val iceReports = repo.iceReportsFlow.first()
            assertTrue("Expected expanded seeded officers (>= 28)", officers.size >= 28)
            assertTrue("Expected expanded ICE reports (>= 18)", iceReports.size >= 18)
            assertTrue("Expected incidents with sources", officers.all { it.incidents.isNotEmpty() })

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
    fun `all 50 states plus DC have valid HTTPS POST and court portal metadata`() {
        assertEquals(51, UsStatesCatalog.allStates.size)
        UsStatesCatalog.allStates.forEach { state ->
            assertTrue("Expected HTTPS POST URL for ${state.code}", state.postPortalUrl.startsWith("https://"))
            assertTrue("Expected HTTPS court URL for ${state.code}", state.courtPortalUrl.startsWith("https://"))
            assertTrue("Expected non-empty neighbor states for ${state.code}", state.neighborStates.isNotEmpty())
        }
    }

    @Test
    fun `public URL validation blocks invalid or unsafe inputs`() {
        assertTrue(CivicRepository.isValidPublicUrl("https://courts.state.wy.us/dockets"))
        assertTrue(CivicRepository.isValidPublicUrl("post.ca.gov/records"))
        assertFalse(CivicRepository.isValidPublicUrl("javascript:alert(1)"))
        assertFalse(CivicRepository.isValidPublicUrl("not a url"))
        assertFalse(CivicRepository.isValidPublicUrl("localhost"))
    }
}
