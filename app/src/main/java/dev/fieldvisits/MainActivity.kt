package dev.fieldvisits

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val ink = Color(0xFF142F31)
private val teal = Color(0xFF006B57)
private val muted = Color(0xFF486366)
private val paper = Color(0xFFF3F6F3)
private val radius = RoundedCornerShape(18.dp)

class MainActivity : ComponentActivity() {
    private val model by viewModels<VisitModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(
                primary = teal, background = paper, onBackground = ink, onSurface = ink
            )) {
                Surface(Modifier.fillMaxSize(), color = paper, contentColor = ink) {
                    Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal = 20.dp)) {
                        if (model.editing) Form(model) else Today(model)
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Today(model: VisitModel) {
    val day = model.day
    Spacer(Modifier.height(24.dp))
    Text(day?.date?.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")) ?: "",
        color = teal, fontWeight = FontWeight.SemiBold)
    Text("Today’s visits", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(18.dp))
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        when {
            model.loadError -> Text("Couldn’t read visits. Reopen the app to try again.")
            day == null -> CircularProgressIndicator()
            else -> LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    val waiting = day.visits.count { !it.synced }
                    Column(Modifier.fillMaxWidth().background(ink, radius).padding(20.dp)) {
                        Text("${day.visits.size} logged", color = Color.White,
                            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text("${day.visits.size - waiting} synced    •    $waiting pending",
                            color = Color(0xFFB6EFD6))
                    }
                }
                if (day.visits.isEmpty()) item {
                    Column(Modifier.padding(vertical = 32.dp)) {
                        Text("Ready for your first stop?", style = MaterialTheme.typography.titleLarge)
                        Text("Log a visit even when you’re offline. It’ll sync when you reconnect.",
                            Modifier.padding(top = 8.dp), color = muted)
                    }
                }
                items(day.visits, key = { it.id }) { VisitCard(it, day.zone) }
            }
        }
    }
    Button({ model.editing = true }, Modifier.padding(vertical = 14.dp).fillMaxWidth().heightIn(min = 56.dp)) {
        Text("+   Log visit", style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun VisitCard(visit: Visit, zone: ZoneId) {
    val status = when {
        visit.synced -> "Synced"
        visit.attempts > 0 -> "Retry scheduled"
        else -> "Pending"
    }
    val time = Instant.ofEpochMilli(visit.time).atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm"))
    Column(Modifier.fillMaxWidth().background(Color.White, radius).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(time, Modifier.weight(1f), color = muted)
            Text(status, Modifier.background(if (visit.synced) Color(0xFFDDF5EA) else Color(0xFFFFEBC8),
                RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp),
                color = if (visit.synced) teal else Color(0xFF7D4300),
                style = MaterialTheme.typography.labelMedium)
        }
        Text(visit.shop, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(visit.outcome, color = teal, fontWeight = FontWeight.Medium)
        if (visit.note.isNotEmpty()) Text(visit.note, color = muted)
    }
}

@Composable
private fun ColumnScope.Form(model: VisitModel) {
    var shop by rememberSaveable { mutableStateOf("") }
    var outcome by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var simulate by rememberSaveable { mutableStateOf(false) }
    val enabled = !model.saving
    BackHandler { if (enabled) model.editing = false }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton({ model.editing = false }, enabled = enabled) { Text("‹   Today’s visits") }
        Text("Log visit", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("Saved on this phone, even offline.", color = muted)
        OutlinedTextField(shop, { shop = it.take(120) }, Modifier.fillMaxWidth(), enabled = enabled,
            label = { Text("Shop name") }, singleLine = true)
        Text("Outcome", style = MaterialTheme.typography.titleMedium)
        Column(Modifier.selectableGroup().background(Color.White, radius)) {
            listOf("Order placed", "Follow up", "No order", "Shop closed").forEach { choice ->
                val selected = outcome == choice
                Row(Modifier.fillMaxWidth().selectable(selected, enabled, Role.RadioButton) {
                    outcome = choice
                }.heightIn(min = 48.dp).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected, onClick = null, enabled = enabled)
                    Text(choice, Modifier.padding(start = 12.dp))
                }
            }
        }
        OutlinedTextField(note, { note = it.take(1000) }, Modifier.fillMaxWidth(), enabled = enabled,
            label = { Text("Note (optional)") }, minLines = 3, maxLines = 5,
            supportingText = { Text("${note.length} / 1000") })
        if (BuildConfig.DEBUG) Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(simulate, { simulate = it }, enabled = enabled)
            Text("Demo · Fail first sync attempt", color = muted)
        }
    }
    if (model.saveError) Text("Couldn’t save. Check storage and try again.", color = MaterialTheme.colorScheme.error)
    Button({ model.save(shop, outcome, note, simulate) },
        Modifier.padding(vertical = 14.dp).fillMaxWidth().heightIn(min = 56.dp),
        enabled = enabled && shop.isNotBlank() && outcome.isNotEmpty()) {
        Text(if (enabled) "Save visit" else "Saving…", style = MaterialTheme.typography.titleMedium)
    }
}
