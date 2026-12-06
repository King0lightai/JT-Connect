package com.connectcompanion.app.ui.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.connectcompanion.app.ui.AppViewModel
import com.connectcompanion.app.ui.components.EmptyState
import com.connectcompanion.app.ui.components.RecordingRow
import com.connectcompanion.app.ui.components.SectionHeader
import com.connectcompanion.app.ui.components.TrackChip
import com.connectcompanion.app.ui.components.openUrl
import com.connectcompanion.app.ui.full
import com.connectcompanion.app.ui.stamp
import com.connectcompanion.app.ui.timeRange

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SessionScreen(
    vm: AppViewModel,
    sessionId: String,
    onBack: () -> Unit,
    onNewNote: (sessionId: String) -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenSession: (String) -> Unit,
    onAddPerson: (sessionId: String) -> Unit,
) {
    val conf by vm.conference.collectAsStateWithLifecycle()
    val states by vm.states.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val recordings by vm.recordings.collectAsStateWithLifecycle()
    val actions by vm.actions.collectAsStateWithLifecycle()
    val player by vm.container.player.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val s = conf.session(sessionId)
    if (s == null) {
        Scaffold(topBar = { TopAppBar(title = {}, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } }) }) {
            EmptyState("Session not found", "It isn't in the current conference pack.", Modifier.padding(it))
        }
        return
    }
    val st = states[s.id]
    val myNotes = notes.filter { it.sessionId == s.id }
    val myVoice = recordings.filter { it.sessionId == s.id }
    val myActions = actions.filter { it.sessionId == s.id }
    val overlaps = conf.sessions.filter { it.id != s.id && states[it.id]?.starred == true && it.overlaps(s) && it.isChoice }
    var newAction by rememberSaveable { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(s.block.takeIf { it != "General" } ?: "Session", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { vm.toggleStar(s.id) }) {
                        Icon(if (st?.starred == true) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            if (st?.starred == true) "Remove from my plan" else "Add to my plan",
                            tint = if (st?.starred == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onNewNote(s.id) },
                icon = { Icon(Icons.Rounded.EditNote, null) },
                text = { Text("Take notes") },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 96.dp),
        ) {
            Text(s.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Meta(Icons.Rounded.Schedule, "${s.day.full()} · ${timeRange(s.start, s.end)}")
            if (s.location != null) {
                Meta(Icons.Rounded.Place, s.location, action = s.mapUrl?.let { url -> "Map" to { openUrl(context, url) } })
            }
            if (overlaps.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Warning, null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Overlaps with your plan", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                        overlaps.forEach { o ->
                            TextButton(onClick = { onOpenSession(o.id) }) { Text(o.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                }
            }
            if (s.tracks.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.tracks.forEach { TrackChip(conf, it) }
                }
            }
            if (s.speakers.isNotEmpty()) {
                SectionHeader(if (s.speakers.size > 1) "Speakers" else "Speaker")
                s.speakers.forEach { sp ->
                    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(sp.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            if (sp.role.isNotBlank()) Text(sp.role, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TextButton(onClick = { onAddPerson(s.id) }) {
                    Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(4.dp)); Text("Add someone I met here")
                }
            }
            if (s.description.isNotBlank()) {
                SectionHeader("About")
                Text(s.description, style = MaterialTheme.typography.bodyMedium)
            }

            SectionHeader("Attendance")
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(onClick = { vm.setAttended(s.id, st?.attended != true) }) {
                    Icon(if (st?.attended == true) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (st?.attended == true) "Attended" else "Mark attended")
                }
                Spacer(Modifier.width(12.dp))
                (1..5).forEach { n ->
                    IconButton(onClick = { vm.setRating(s.id, if (st?.rating == n) 0 else n) }, modifier = Modifier.size(36.dp)) {
                        Icon(if ((st?.rating ?: 0) >= n) Icons.Rounded.Star else Icons.Rounded.StarBorder, "Rate $n",
                            tint = if ((st?.rating ?: 0) >= n) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                    }
                }
            }
            if (s.countsForCeu) {
                Text("Counts toward NARI CEU hours when marked attended.", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            SectionHeader("My notes")
            if (myNotes.isEmpty() && myVoice.isEmpty()) {
                Text("No notes yet. Tap Take notes to type, speak, scan a slide or record.", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            myNotes.forEach { n ->
                Surface(onClick = { onOpenNote(n.id) }, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        if (n.title.isNotBlank()) Text(n.title, style = MaterialTheme.typography.titleSmall)
                        Text(n.body.ifBlank { "(empty)" }, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                        Text(n.updatedAt.stamp(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            myVoice.forEach { r ->
                Spacer(Modifier.height(6.dp))
                RecordingRow(r, player, onToggle = { vm.container.player.toggle(r.id, vm.container.user.recordingFile(r)) },
                    onSeek = { vm.container.player.seekTo(it) }, onDelete = null)
            }

            SectionHeader("Action items")
            myActions.forEach { a ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = a.done, onCheckedChange = { vm.toggleAction(a) })
                    Text(a.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { vm.deleteAction(a.id) }) { Icon(Icons.Rounded.Close, "Remove", Modifier.size(18.dp)) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(newAction, { newAction = it }, placeholder = { Text("Something to do after this") },
                    singleLine = true, modifier = Modifier.weight(1f))
                IconButton(onClick = { vm.addAction(newAction, sessionId = s.id); newAction = "" }, enabled = newAction.isNotBlank()) {
                    Icon(Icons.Rounded.Add, "Add action item")
                }
            }
            if (myVoice.isEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Mic, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tip: record the session from inside a note so audio and notes stay together.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun Meta(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, action: Pair<String, () -> Unit>? = null) {
    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f, fill = false))
        if (action != null) TextButton(onClick = action.second) { Text(action.first) }
    }
}
