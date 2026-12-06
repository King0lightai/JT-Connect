package com.connectcompanion.app.ui.notes

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardVoice
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.connectcompanion.app.audio.RecState
import com.connectcompanion.app.data.db.NoteEntity
import com.connectcompanion.app.dictation.Dictation
import com.connectcompanion.app.dictation.DictationState
import com.connectcompanion.app.dictation.DictationText
import com.connectcompanion.app.ocr.TextScanner
import com.connectcompanion.app.ui.AppViewModel
import com.connectcompanion.app.ui.components.Levels
import com.connectcompanion.app.ui.components.RecordingRow
import com.connectcompanion.app.ui.components.SectionHeader
import com.connectcompanion.app.ui.label
import com.connectcompanion.app.ui.short
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * One note. Type, speak (on-device dictation at the cursor), scan a slide into text, or record
 * audio, all in the same place. Saves itself as you go.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(vm: AppViewModel, noteId: String?, sessionIdForNew: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val conf by vm.conference.collectAsStateWithLifecycle()
    val recState by vm.container.recorder.state.collectAsStateWithLifecycle()
    val player by vm.container.player.state.collectAsStateWithLifecycle()

    val id = rememberSaveable { noteId ?: vm.newId() }
    var loaded by rememberSaveable { mutableStateOf(noteId == null) }
    var createdAt by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var sessionId by rememberSaveable { mutableStateOf(sessionIdForNew ?: if (noteId == null) currentSessionGuess(vm) else null) }
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var savedSnapshot by rememberSaveable { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    var pickSession by remember { mutableStateOf(false) }

    LaunchedEffect(id) {
        if (!loaded) {
            vm.noteNow(id)?.let { n ->
                title = n.title; body = TextFieldValue(n.body, TextRange(n.body.length)); sessionId = n.sessionId; createdAt = n.createdAt
                savedSnapshot = "${n.title}\u0000${n.body}\u0000${n.sessionId}"
            }
            loaded = true
        }
    }
    val recordings by remember(id) { vm.container.user.recordingsForNote(id) }.collectAsStateWithLifecycle(emptyList())

    fun snapshot() = "$title\u0000${body.text}\u0000$sessionId"
    suspend fun save(force: Boolean = false) {
        if (!loaded) return
        val snap = snapshot()
        if (!force && snap == savedSnapshot) return
        if (!force && title.isBlank() && body.text.isBlank() && recordings.isEmpty()) return
        vm.saveNote(NoteEntity(id, conf.id, sessionId, title.trim(), body.text, createdAt, System.currentTimeMillis()))
        savedSnapshot = snap
    }
    // Autosave a moment after typing stops.
    LaunchedEffect(title, body.text, sessionId) { delay(800); save() }

    // ---- Scan text from a photo ----
    var scanning by remember { mutableStateOf(false) }
    var scanMenu by remember { mutableStateOf(false) }
    var pendingShot by rememberSaveable { mutableStateOf<String?>(null) }
    fun scan(uri: Uri, cleanup: () -> Unit = {}) {
        scanning = true
        scope.launch {
            val result = runCatching { TextScanner.read(context, uri) }
            cleanup()
            scanning = false
            val text = result.getOrNull()
            when {
                result.isFailure -> snackbar.showSnackbar("Couldn't read that photo.")
                text.isNullOrBlank() -> snackbar.showSnackbar("No text found in that photo.")
                else -> {
                    val (newText, cursor) = TextScanner.insert(body.text, body.selection.start, text)
                    body = TextFieldValue(newText, TextRange(cursor))
                }
            }
        }
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { scan(it) } }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = pendingShot?.let(::File)
        pendingShot = null
        if (ok && f != null) scan(FileProvider.getUriForFile(context, "${context.packageName}.files", f)) { f.delete() } else f?.delete()
    }
    fun openCamera() {
        val dir = File(context.cacheDir, "scans").apply { mkdirs() }
        val f = File(dir, "scan_${System.currentTimeMillis()}.jpg")
        pendingShot = f.absolutePath
        takePhoto.launch(FileProvider.getUriForFile(context, "${context.packageName}.files", f))
    }

    // ---- Dictation: spoken phrases land at the cursor ----
    var lastInserted by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val onSegment = rememberUpdatedState<(String) -> Unit> { raw ->
        val v = body
        if (DictationText.command(raw) == DictationText.Command.ScratchThat) {
            lastInserted?.let { (start, end) ->
                if (end <= v.text.length) body = TextFieldValue(v.text.removeRange(start, end), TextRange(start))
            }
            lastInserted = null
        } else {
            val pos = v.selection.start.coerceIn(0, v.text.length)
            val piece = DictationText.join(v.text.substring(0, pos), DictationText.clean(raw))
            if (piece.isNotEmpty()) {
                body = TextFieldValue(v.text.substring(0, pos) + piece + v.text.substring(pos), TextRange(pos + piece.length))
                lastInserted = pos to pos + piece.length
            }
        }
    }
    val dictation = remember { Dictation(context) { onSegment.value(it) } }
    val dictationState by dictation.state.collectAsStateWithLifecycle()
    DisposableEffect(Unit) { onDispose { dictation.stop() } }
    LaunchedEffect(dictationState.error) { dictationState.error?.let { snackbar.showSnackbar(it) } }
    fun stopDictating() {
        dictation.stop()
        val v = body
        val pos = v.selection.start.coerceIn(0, v.text.length)
        val dot = DictationText.finish(v.text.substring(0, pos))
        if (dot.isNotEmpty()) body = TextFieldValue(v.text.substring(0, pos) + dot + v.text.substring(pos), TextRange(pos + dot.length))
        lastInserted = null
    }

    fun hasMic() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    var afterPermission by remember { mutableStateOf<(() -> Unit)?>(null) }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) afterPermission?.invoke() else scope.launch { snackbar.showSnackbar("Microphone permission is needed for that.") }
        afterPermission = null
    }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun withMic(action: () -> Unit) {
        if (hasMic()) action() else { afterPermission = action; micPermission.launch(Manifest.permission.RECORD_AUDIO) }
    }

    fun startDictation() = when {
        vm.container.recorder.isActive -> scope.launch { snackbar.showSnackbar("Stop the recording first. Both need the microphone.") }
        else -> withMic { dictation.start() }
    }

    val recordingThis = (recState as? RecState.Active)?.noteId == id
    fun startRecording() {
        if (dictationState.listening) stopDictating()
        if (vm.container.recorder.isActive) {
            scope.launch { snackbar.showSnackbar("Another recording is running. Stop it first.") }
            return
        }
        withMic {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            scope.launch {
                save(force = true) // so the audio always has a note to belong to
                val label = conf.session(sessionId)?.title ?: title.ifBlank { "Voice note" }
                vm.container.recorder.start(conf.id, id, sessionId, label)
            }
        }
    }

    fun leave() {
        if (dictationState.listening) stopDictating()
        scope.launch { save(); onBack() }
    }
    BackHandler { leave() }

    // Add the selected text (or the current line) as an action item.
    fun addActionFromSelection() {
        val v = body
        val sel = if (v.selection.collapsed) {
            val start = v.text.lastIndexOf('\n', (v.selection.start - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
            val end = v.text.indexOf('\n', v.selection.start).let { if (it < 0) v.text.length else it }
            v.text.substring(start.coerceAtMost(end), end)
        } else v.text.substring(v.selection.min, v.selection.max)
        val text = sel.trim().removePrefix("-").trim()
        if (text.isBlank()) {
            scope.launch { snackbar.showSnackbar("Put the cursor on a line (or select text) to make it an action item.") }
        } else {
            vm.addAction(text, sessionId = sessionId, noteId = id)
            scope.launch { snackbar.showSnackbar("Added to action items") }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { IconButton(onClick = { leave() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Save and go back") } },
                actions = {
                    IconButton(onClick = { addActionFromSelection() }) { Icon(Icons.Rounded.AddTask, "Make action item") }
                    Box {
                        if (scanning) CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 2.dp)
                        else IconButton(onClick = { scanMenu = true }) { Icon(Icons.Rounded.DocumentScanner, "Scan text from a photo") }
                        DropdownMenu(expanded = scanMenu, onDismissRequest = { scanMenu = false }) {
                            DropdownMenuItem(text = { Text("Take a photo") }, leadingIcon = { Icon(Icons.Rounded.CameraAlt, null) },
                                onClick = { scanMenu = false; openCamera() })
                            DropdownMenuItem(text = { Text("Choose a photo") }, leadingIcon = { Icon(Icons.Rounded.Image, null) },
                                onClick = {
                                    scanMenu = false
                                    pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                })
                        }
                    }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Delete note") }
                },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.imePadding()) {
                if (dictationState.listening) {
                    DictationBar(dictationState) { stopDictating() }
                } else {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = { startDictation() }, label = { Text("Speak") },
                            leadingIcon = { Icon(Icons.Rounded.KeyboardVoice, null) })
                        if (recordingThis) {
                            AssistChip(onClick = { vm.container.recorder.stop() }, label = { Text("Stop recording") },
                                leadingIcon = { Icon(Icons.Rounded.Stop, null, tint = MaterialTheme.colorScheme.error) })
                        } else {
                            AssistChip(onClick = { startRecording() }, label = { Text("Record") },
                                leadingIcon = { Icon(Icons.Rounded.FiberManualRecord, null, tint = MaterialTheme.colorScheme.error) })
                        }
                        AssistChip(onClick = { openCamera() }, label = { Text("Scan") },
                            leadingIcon = { Icon(Icons.Rounded.CameraAlt, null) })
                    }
                }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Surface(onClick = { pickSession = true }, shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Event, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text(conf.session(sessionId)?.title ?: "Not linked to a session", style = MaterialTheme.typography.labelLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            val clear = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            )
            TextField(title, { title = it }, placeholder = { Text("Title") }, textStyle = MaterialTheme.typography.titleLarge,
                colors = clear, modifier = Modifier.fillMaxWidth())
            TextField(
                body, { body = it },
                placeholder = { Text("Notes, quotes, ideas…\n\nSay \"new bullet\" or \"new paragraph\" while speaking.") },
                textStyle = MaterialTheme.typography.bodyLarge,
                colors = clear,
                modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp),
            )
            if (recordings.isNotEmpty()) {
                SectionHeader("Voice")
                recordings.forEach { r ->
                    RecordingRow(r, player, onToggle = { vm.container.player.toggle(r.id, vm.container.user.recordingFile(r)) },
                        onSeek = { vm.container.player.seekTo(it) }, onDelete = { vm.deleteRecording(r) })
                    Spacer(Modifier.height(6.dp))
                }
            }
            Spacer(Modifier.height(48.dp))
        }
    }

    if (pickSession) {
        SessionPicker(vm, current = sessionId, onPick = { sessionId = it; pickSession = false }, onDismiss = { pickSession = false })
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this note?") },
            text = { Text("Its voice recordings are deleted too. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    if (recordingThis) vm.container.recorder.discard()
                    dictation.stop()
                    scope.launch { vm.deleteNote(id); onBack() }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

/** For a fresh note: the starred (or any) session happening right now. */
private fun currentSessionGuess(vm: AppViewModel): String? {
    val now = vm.nowAtConference()
    val live = vm.conference.value.sessions.filter { now >= it.startAt.minusMinutes(10) && now < it.endAt && it.isChoice }
    return (live.firstOrNull { vm.states.value[it.id]?.starred == true } ?: live.singleOrNull())?.id
}

@Composable
private fun SessionPicker(vm: AppViewModel, current: String?, onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    val conf = vm.conference.value
    val states = vm.states.value
    val now = vm.nowAtConference()
    var query by remember { mutableStateOf("") }
    // Starred first, then sessions nearest to now.
    val ordered = conf.sessions
        .filter { query.isBlank() || it.title.contains(query, true) || it.speakers.any { s -> s.name.contains(query, true) } }
        .sortedWith(compareBy({ states[it.id]?.starred != true }, { kotlin.math.abs(java.time.Duration.between(now, it.startAt).toMinutes()) }))
        .take(40)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Link to a session") },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, placeholder = { Text("Search") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    TextButton(onClick = { onPick(null) }) { Text("No session") }
                    ordered.forEach { s ->
                        Surface(
                            onClick = { onPick(s.id) },
                            color = if (s.id == current) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(8.dp)) {
                                Text(s.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("${s.day.short()} ${s.start.label()}" + if (states[s.id]?.starred == true) " · ★" else "",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun DictationBar(state: DictationState, onStop: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Levels(List(20) { state.level }, Modifier.width(48.dp).height(24.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(if (state.onDevice) "Listening · on-device" else "Listening", style = MaterialTheme.typography.labelLarge)
            Text(state.partial.ifBlank { "Speak. Say \"scratch that\" to undo the last phrase." },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        TextButton(onClick = onStop) { Text("Done") }
    }
}
