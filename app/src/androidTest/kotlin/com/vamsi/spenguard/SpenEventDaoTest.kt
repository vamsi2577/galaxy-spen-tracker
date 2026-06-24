package com.vamsi.spenguard

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vamsi.spenguard.data.db.SpenDatabase
import com.vamsi.spenguard.data.db.SpenEvent
import com.vamsi.spenguard.data.db.SpenEventDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SpenEventDaoTest {

    private lateinit var db: SpenDatabase
    private lateinit var dao: SpenEventDao

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SpenDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = db.spenEventDao()
    }

    @After
    fun teardown() = db.close()

    @Test
    fun insertAndRetrieve() = runTest {
        val event = SpenEvent(removedAt = 1_000L, latitude = 40.7128, longitude = -74.0060, address = "New York")
        val id = dao.insert(event)
        val retrieved = dao.getById(id)
        assertNotNull(retrieved)
        assertEquals(40.7128, retrieved!!.latitude!!, 0.0001)
        assertEquals("New York", retrieved.address)
    }

    @Test
    fun activeEventIsNullWhenPenReturned() = runTest {
        val event = SpenEvent(removedAt = 1_000L, latitude = 1.0, longitude = 1.0, address = "Test")
        val id = dao.insert(event)
        dao.markReturned(id, 2_000L)
        val active = dao.getActiveEvent().first()
        assertNull("Active event should be null after pen returned", active)
    }

    @Test
    fun activeEventIsNullAfterManualDismiss() = runTest {
        val id = dao.insert(SpenEvent(removedAt = 1_000L, latitude = null, longitude = null, address = null))
        dao.markDismissed(id)
        assertNull(dao.getActiveEvent().first())
    }

    @Test
    fun alertFiredFlagUpdates() = runTest {
        val id = dao.insert(SpenEvent(removedAt = 1_000L, latitude = 1.0, longitude = 1.0, address = "A"))
        dao.markAlertFired(id)
        val event = dao.getById(id)
        assertTrue(event!!.alertFired)
    }

    @Test
    fun pruneDeletesOnlyOldClosedEvents() = runTest {
        val oldClosed = SpenEvent(removedAt = 1_000L, latitude = null, longitude = null, address = null, returnedAt = 2_000L)
        val oldActive = SpenEvent(removedAt = 1_000L, latitude = null, longitude = null, address = null) // still active
        val recentClosed = SpenEvent(removedAt = System.currentTimeMillis(), latitude = null, longitude = null, address = null, returnedAt = System.currentTimeMillis())

        val id1 = dao.insert(oldClosed)
        dao.insert(oldActive)
        dao.insert(recentClosed)

        // Prune everything older than 10 seconds ago
        dao.pruneOlderThan(System.currentTimeMillis() - 10_000)

        val all = dao.getAllEvents().first()
        // oldClosed should be gone, oldActive should remain (still active), recentClosed should remain
        assertFalse("Old closed event should be pruned", all.any { it.id == id1 })
        assertEquals(2, all.size)
    }

    @Test
    fun multipleRemovalsAllLogged() = runTest {
        repeat(5) { i ->
            dao.insert(SpenEvent(removedAt = i * 1_000L, latitude = i.toDouble(), longitude = i.toDouble(), address = "Location $i"))
        }
        val all = dao.getAllEvents().first()
        assertEquals(5, all.size)
    }

    @Test
    fun countReturnsCorrectNumber() = runTest {
        assertEquals(0, dao.count())
        dao.insert(SpenEvent(removedAt = 1L, latitude = null, longitude = null, address = null))
        dao.insert(SpenEvent(removedAt = 2L, latitude = null, longitude = null, address = null))
        assertEquals(2, dao.count())
    }
}
