package dev.fieldvisits

import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

class SyncTest {
    private val visit = Visit("v1", "Market", "Follow up", "Tuesday", 100)

    private class MemoryStore(var row: Visit) : Outbox {
        override fun find(id: String) = row.takeIf { it.id == id }
        override fun recordResult(id: String, accepted: Boolean) {
            check(id == row.id)
            row = row.copy(synced = accepted, attempts = row.attempts + 1)
        }
    }

    @Test fun firstFailureSurvivesWorkerRecreation() {
        val original = visit.copy(simulateFailure = true)
        val store = MemoryStore(original)
        assertEquals(Delivery.Retry, deliver(visit.id, store))
        assertEquals(original.copy(attempts = 1), store.row)

        val restarted = MemoryStore(store.row)
        assertEquals(Delivery.Done, deliver(visit.id, restarted))
        assertEquals(original.copy(synced = true, attempts = 2), restarted.row)
    }

    @Test fun lostAcknowledgmentReusesIdAndDuplicateJobSkipsUpload() {
        val store = MemoryStore(visit)
        val keys = mutableListOf<String>()
        assertEquals(Delivery.Retry, deliver(visit.id, store) {
            keys.add(it.id)
            throw IOException("Response lost")
        })
        assertEquals(Delivery.Done, deliver(visit.id, store) { keys.add(it.id) })
        assertEquals(Delivery.Done, deliver(visit.id, store) { fail("Already synced") })
        assertEquals(listOf(visit.id, visit.id), keys)
    }

    @Test fun missingRowFinishesWithoutUploading() {
        assertEquals(Delivery.Done, deliver("missing", MemoryStore(visit)) { fail() })
    }

    @Test fun localDayCanBeShorterThan24Hours() {
        val (start, end) = dayBounds(LocalDate.of(2025, 3, 9), ZoneId.of("America/New_York"))
        assertEquals(23 * 3_600_000L, end - start)
    }
}
