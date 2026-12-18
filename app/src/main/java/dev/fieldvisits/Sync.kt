package dev.fieldvisits

import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

data class Visit(
    val id: String,
    val shop: String,
    val outcome: String,
    val note: String,
    val time: Long,
    val synced: Boolean = false,
    val attempts: Int = 0,
    val simulateFailure: Boolean = false
)

fun dayBounds(date: LocalDate, zone: ZoneId): Pair<Long, Long> =
    date.atStartOfDay(zone).toInstant().toEpochMilli() to
        date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

interface Outbox {
    fun find(id: String): Visit?
    fun recordResult(id: String, accepted: Boolean)
}

enum class Delivery { Done, Retry }

// The local stub acknowledges a PUT keyed by visit ID. No external traffic.
fun stubPut(visit: Visit) {
    if (visit.simulateFailure && visit.attempts == 0) throw IOException("Simulated timeout")
}

fun deliver(id: String, store: Outbox, put: (Visit) -> Unit = ::stubPut): Delivery {
    val visit = store.find(id) ?: return Delivery.Done
    if (visit.synced) return Delivery.Done
    val accepted = try {
        put(visit)
        true
    } catch (_: IOException) {
        false
    }
    store.recordResult(id, accepted)
    return if (accepted) Delivery.Done else Delivery.Retry
}
