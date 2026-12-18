package dev.fieldvisits

import android.app.Application
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, manifest = Config.NONE)
class VisitStoreTest {
    @Test fun restartPreservesPendingVisitsAndRetryStateAcrossMidnight() {
        val context = RuntimeEnvironment.getApplication()
        val previous = Visit("a", "Grocer", "Follow up", "Call at noon", 99, simulateFailure = true)
        val first = previous.copy(id = "b", time = 100, simulateFailure = false)
        val last = first.copy(id = "c", time = 199)
        VisitStore(context).use {
            it.add(previous)
            it.add(first)
            it.add(last)
            it.add(first.copy(id = "d", time = 200))
            assertEquals(Delivery.Retry, deliver(previous.id, it))
            assertEquals(Delivery.Done, deliver(first.id, it))
        }
        VisitStore(context).use {
            assertEquals(listOf(last, first.copy(synced = true, attempts = 1)), it.between(100, 200))
            assertEquals(setOf("a", "c", "d"), it.pendingIds().toSet())
            assertEquals(previous.copy(attempts = 1), it.find("a"))
            assertEquals(Delivery.Done, deliver("a", it))
        }
        VisitStore(context).use {
            assertEquals(setOf("c", "d"), it.pendingIds().toSet())
            assertTrue(it.find("a")!!.synced)
        }
    }
}
