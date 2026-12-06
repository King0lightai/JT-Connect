package com.connectcompanion.app.ui.more

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.connectcompanion.app.BuildConfig
import com.connectcompanion.app.data.Exports
import com.connectcompanion.app.ui.AppViewModel
import com.connectcompanion.app.ui.components.SectionHeader
import com.connectcompanion.app.ui.components.openUrl
import com.connectcompanion.app.ui.components.shareText
import com.connectcompanion.app.ui.full
import com.connectcompanion.app.ui.label
import com.connectcompanion.app.ui.short
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(vm: AppViewModel, onOpenCeu: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val conf by vm.conference.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }

    fun report(block: suspend () -> String) = scope.launch {
        val msg = runCatching { block() }.getOrElse { it.message ?: "Something went wrong." }
        snackbar.showSnackbar(msg)
    }

    val backupTo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) report { vm.container.backup.exportTo(uri); "Backup saved." }
    }
    val restoreFrom = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) report { vm.container.backup.importFrom(uri) }
    }
    val loadPack = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) report {
            val json = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() } }
            val c = vm.container.conference.import(json)
            "Loaded ${c.name}: ${c.sessions.size} sessions. Your notes and picks are kept."
        }
    }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, topBar = { TopAppBar(title = { Text("More") }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(conf.name, style = MaterialTheme.typography.titleLarge)
                    Text("${conf.startDate.short()} ${conf.startDate.full().substringAfter(", ")} – ${conf.endDate.full().substringAfter(", ")}, ${conf.endDate.year}",
                        style = MaterialTheme.typography.bodyMedium)
                    if (conf.venue.isNotBlank()) Text(conf.venue, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    if (conf.address.isNotBlank()) Text(conf.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        if (conf.address.isNotBlank()) OutlinedButton(onClick = {
                            openUrl(context, "geo:0,0?q=" + android.net.Uri.encode(conf.address))
                        }) { Text("Directions") }
                        if (conf.website.isNotBlank()) OutlinedButton(onClick = { openUrl(context, conf.website) }) { Text("Website") }
                    }
                }
            }
            conf.info.forEach { s ->
                SectionHeader(s.title)
                Text(s.body, style = MaterialTheme.typography.bodyMedium)
            }

            SectionHeader("Reminders")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Before starred sessions", style = MaterialTheme.typography.bodyLarge)
                    Text("A notification with the room, ${settings.reminderMinutes} minutes ahead.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = settings.reminders, onCheckedChange = { on ->
                    vm.setReminders(on)
                    if (on && Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                })
            }
            if (settings.reminders) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15).forEach { m ->
                        FilterChip(selected = settings.reminderMinutes == m, onClick = { vm.setReminderMinutes(m) }, label = { Text("$m min") })
                    }
                }
            }

            SectionHeader("Share & export")
            Action(Icons.Rounded.Description, "Share my notes", "All notes, ratings and action items as one document") {
                scope.launch {
                    val text = Exports.notesMarkdown(conf, vm.notes.value, vm.states.value, vm.actions.value)
                    shareText(context, vm.container.backup.shareFile("${conf.id}-notes.md", text), "${conf.name} notes")
                }
            }
            Action(Icons.Rounded.Badge, "CEU attendance report", "Sessions you attended, with hours, for NARI") { onOpenCeu() }
            Action(Icons.Rounded.People, "Share people as CSV", "Opens in Sheets or Excel, imports into a CRM") {
                val csv = Exports.contactsCsv(vm.contacts.value, conf)
                shareText(context, vm.container.backup.shareFile("${conf.id}-people.csv", csv), "${conf.name} people", "text/csv")
            }

            SectionHeader("Backup")
            Text("Everything stays on this phone. Back up to a file (Drive, email, USB) to move phones or keep a copy.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Action(Icons.Rounded.Backup, "Back up to a file", "Notes, voice recordings, people, picks") {
                backupTo.launch("connect-companion-backup-${LocalDate.now()}.zip")
            }
            Action(Icons.Rounded.Restore, "Restore from a backup", "Merges into what's here") {
                restoreFrom.launch(arrayOf("application/zip", "application/octet-stream"))
            }

            SectionHeader("Conference pack")
            Text(
                (if (vm.container.conference.isImported) "Using an imported pack. " else "Using the built-in pack. ") +
                    "Load a different .json pack to use this app for another event or an updated schedule.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (conf.source.isNotBlank()) {
                Text(conf.source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Action(Icons.Rounded.Upload, "Load a conference pack", "A .json file in the Connect Companion format") {
                loadPack.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            }
            if (vm.container.conference.isImported) {
                Action(Icons.Rounded.Event, "Go back to the built-in pack", null) { confirmReset = true }
            }
            if (conf.scheduleUrl.isNotBlank()) {
                Action(Icons.Rounded.Language, "Official schedule online", conf.scheduleUrl) { openUrl(context, conf.scheduleUrl) }
            }

            Spacer(Modifier.height(24.dp))
            Text(
                "Connect Companion ${BuildConfig.VERSION_NAME}. An unofficial, open-source attendee app; not affiliated with " +
                    "${conf.organizer.ifBlank { "the organizer" }}. No account, no internet permission: your data never leaves this phone unless you share or back it up.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Use the built-in pack?") },
            text = { Text("Your notes and picks stay; they reappear whenever a pack with the same conference id is loaded.") },
            confirmButton = { TextButton(onClick = { confirmReset = false; report { vm.container.conference.resetToBuiltIn(); "Back to the built-in pack." } }) { Text("Switch") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Action(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent, shape = RoundedCornerShape(12.dp)) {
        ListItem(
            leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
            headlineContent = { Text(title) },
            supportingContent = subtitle?.let { { Text(it) } },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CeuScreen(vm: AppViewModel, onBack: () -> Unit, onOpenSession: (String) -> Unit) {
    val context = LocalContext.current
    val conf by vm.conference.collectAsStateWithLifecycle()
    val states by vm.states.collectAsStateWithLifecycle()
    var attendee by rememberSaveable { mutableStateOf("") }
    val eligible = conf.sessions.filter { it.countsForCeu }
    val attended = eligible.filter { states[it.id]?.attended == true }
    Scaffold(topBar = {
        TopAppBar(title = { Text("CEU report") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
            Text("${Exports.fmtHours(attended.sumOf { it.hours })} hours", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
            Text("${attended.size} education sessions and keynotes attended. NARI certification asks for 10.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(attendee, { attendee = it }, label = { Text("Your name (for the report)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = {
                shareText(context, vm.container.backup.shareFile("${conf.id}-ceu.txt", Exports.ceuReport(conf, states, attendee)), "${conf.name} CEU attendance")
            }, modifier = Modifier.fillMaxWidth()) { Text("Share report") }
            SectionHeader("Tap to check sessions off")
            eligible.groupBy { it.day }.forEach { (day, list) ->
                Text(day.full(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                list.forEach { s ->
                    val on = states[s.id]?.attended == true
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(checked = on, onCheckedChange = { vm.setAttended(s.id, it) })
                        Column(Modifier.weight(1f)) {
                            TextButton(onClick = { onOpenSession(s.id) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                                Text(s.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.fillMaxWidth())
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(s.start.label(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
