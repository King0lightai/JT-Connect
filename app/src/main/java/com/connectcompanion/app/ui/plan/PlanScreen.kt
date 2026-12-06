package com.connectcompanion.app.ui.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.connectcompanion.app.data.Exports
import com.connectcompanion.app.ui.AppViewModel
import com.connectcompanion.app.ui.components.SectionHeader
import com.connectcompanion.app.ui.components.SessionCard
import com.connectcompanion.app.ui.components.conflicts
import com.connectcompanion.app.ui.full
import com.connectcompanion.app.ui.label

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanScreen(vm: AppViewModel, onOpenSession: (String) -> Unit, onOpenCeu: () -> Unit) {
    val conf by vm.conference.collectAsStateWithLifecycle()
    val states by vm.states.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val actions by vm.actions.collectAsStateWithLifecycle()
    val now = remember { vm.nowAtConference() }
    val noteCounts = remember(notes) { notes.groupingBy { it.sessionId }.eachCount() }
    val conflicting = remember(conf, states) { conflicts(conf, states) }
    val starred = conf.sessions.filter { states[it.id]?.starred == true }
    val upcoming = starred.filter { it.endAt > now }
    val next = upcoming.firstOrNull()
    val attendedCeu = conf.sessions.filter { states[it.id]?.attended == true && it.countsForCeu }
    val ceuHours = attendedCeu.sumOf { it.hours }
    var newAction by rememberSaveable { mutableStateOf("") }

    Scaffold(topBar = { TopAppBar(title = { Text("My plan") }) }) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (next != null) {
                item {
                    Surface(onClick = { onOpenSession(next.id) }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            val live = now >= next.startAt
                            Text(if (live) "HAPPENING NOW" else "UP NEXT · ${next.day.full()}", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
                            Text(next.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(listOfNotNull("${next.start.label()} – ${next.end.label()}", next.location).joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }

            item {
                SectionHeader("CEU hours") { TextButton(onClick = onOpenCeu) { Text("Report") } }
                Surface(onClick = onOpenCeu, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("${Exports.fmtHours(ceuHours)} of 10 hours · ${attendedCeu.size} session${if (attendedCeu.size == 1) "" else "s"} attended",
                            style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { (ceuHours / 10.0).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        Text("Mark sessions attended from the session page.", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                SectionHeader("Action items · ${actions.count { !it.done }} open")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(newAction, { newAction = it }, placeholder = { Text("Add a takeaway to act on") }, singleLine = true,
                        modifier = Modifier.weight(1f))
                    IconButton(onClick = { vm.addAction(newAction); newAction = "" }, enabled = newAction.isNotBlank()) {
                        Icon(Icons.Rounded.Add, "Add action item")
                    }
                }
            }
            items(actions, key = { "a-" + it.id }) { a ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = a.done, onCheckedChange = { vm.toggleAction(a) })
                    Column(Modifier.weight(1f)) {
                        Text(a.text, style = MaterialTheme.typography.bodyMedium,
                            color = if (a.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                        conf.session(a.sessionId)?.let {
                            Text(it.title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    IconButton(onClick = { vm.deleteAction(a.id) }) { Icon(Icons.Rounded.Close, "Remove", Modifier.size(18.dp)) }
                }
            }

            item { SectionHeader("Starred sessions · ${starred.size}") }
            if (starred.isEmpty()) {
                item {
                    Text("Star sessions on the Schedule tab and they'll line up here, with reminders before each one.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            starred.groupBy { it.day }.forEach { (day, list) ->
                item(key = "d-$day") {
                    Text(day.full(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                }
                items(list, key = { "s-" + it.id }) { s ->
                    SessionCard(conf, s, states[s.id], noteCounts[s.id] ?: 0, s.id in conflicting,
                        onClick = { onOpenSession(s.id) }, onStar = { vm.toggleStar(s.id) }, showTime = true,
                        live = now >= s.startAt && now < s.endAt)
                }
            }
        }
    }
}
