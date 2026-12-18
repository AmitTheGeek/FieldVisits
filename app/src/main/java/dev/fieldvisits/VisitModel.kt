package dev.fieldvisits

import android.database.sqlite.SQLiteException
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.*
import java.util.UUID

data class Day(val date: LocalDate, val zone: ZoneId, val visits: List<Visit>)

class VisitModel(application: android.app.Application) : AndroidViewModel(application) {
    private val app = application as FieldApp
    var editing by mutableStateOf(false)
    var saving by mutableStateOf(false)
        private set
    var saveError by mutableStateOf(false)
        private set
    var day by mutableStateOf<Day?>(null)
        private set
    var loadError by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            val clock = flow {
                while (true) {
                    val zone = ZoneId.systemDefault()
                    emit(LocalDate.now(zone) to zone)
                    delay(1000)
                }
            }.distinctUntilChanged()
            combine(clock, app.store.changes) { current, _ -> current }
                .collect { (date, zone) ->
                    val (start, end) = dayBounds(date, zone)
                    try {
                        val rows = withContext(Dispatchers.IO) { app.store.between(start, end) }
                        day = Day(date, zone, rows)
                        loadError = false
                    } catch (_: SQLiteException) {
                        loadError = true
                    }
                }
        }
    }

    fun save(shop: String, outcome: String, note: String, simulate: Boolean) {
        if (saving || !editing || shop.isBlank() || outcome.isBlank()) return
        saving = true
        saveError = false
        val visit = Visit(UUID.randomUUID().toString(), shop.trim(), outcome, note.trim(),
            System.currentTimeMillis(), simulateFailure = simulate)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    app.store.add(visit)
                    app.schedule(visit.id)
                }
                editing = false
            } catch (_: SQLiteException) {
                saveError = true
            } finally {
                saving = false
            }
        }
    }
}
