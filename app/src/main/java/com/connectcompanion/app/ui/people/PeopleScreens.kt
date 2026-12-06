package com.connectcompanion.app.ui.people

import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContactPage
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.connectcompanion.app.data.db.ContactEntity
import com.connectcompanion.app.ocr.CardParser
import com.connectcompanion.app.ocr.TextScanner
import com.connectcompanion.app.ui.AppViewModel
import com.connectcompanion.app.ui.components.EmptyState
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleScreen(vm: AppViewModel, onOpen: (String) -> Unit, onNew: () -> Unit) {
    val conf by vm.conference.collectAsStateWithLifecycle()
    val contacts by vm.contacts.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var followOnly by rememberSaveable { mutableStateOf(false) }
    val shown = contacts.filter { c ->
        (!followOnly || c.followUp) &&
            (query.isBlank() || listOf(c.name, c.company, c.role, c.notes).any { it.contains(query, true) })
    }
    Scaffold(
        topBar = { TopAppBar(title = { Text("People") }) },
        floatingActionButton = { FloatingActionButton(onClick = onNew) { Icon(Icons.Rounded.PersonAdd, "Add person") } },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(query, { query = it }, placeholder = { Text("Search people") }, singleLine = true, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                FilterChip(selected = followOnly, onClick = { followOnly = !followOnly }, label = { Text("Follow up") })
            }
            if (shown.isEmpty()) {
                EmptyState(
                    if (contacts.isEmpty()) "Nobody yet" else "Nothing matches",
                    if (contacts.isEmpty()) "Tap + and scan a business card or badge. Fields fill themselves; you check them." else "",
                )
            }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shown, key = { it.id }) { c ->
                    Surface(onClick = { onOpen(c.id) }, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(c.name.ifBlank { "(no name)" }, style = MaterialTheme.typography.titleSmall)
                                val sub = listOf(c.role, c.company).filter { it.isNotBlank() }.joinToString(" · ")
                                if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                conf.session(c.sessionId)?.let {
                                    Text("Met at: ${it.title}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (c.followUp) Icon(Icons.Rounded.Flag, "Follow up", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactEditorScreen(vm: AppViewModel, contactId: String?, sessionIdForNew: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val conf by vm.conference.collectAsStateWithLifecycle()
    val id = rememberSaveable { contactId ?: vm.newId() }
    var loaded by rememberSaveable { mutableStateOf(contactId == null) }
    var createdAt by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var name by rememberSaveable { mutableStateOf("") }
    var company by rememberSaveable { mutableStateOf("") }
    var role by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var website by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var followUp by rememberSaveable { mutableStateOf(false) }
    val sessionId by rememberSaveable { mutableStateOf(sessionIdForNew) }
    var linkedSession by rememberSaveable { mutableStateOf(sessionIdForNew) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(id) {
        if (!loaded) {
            vm.contactNow(id)?.let { c ->
                name = c.name; company = c.company; role = c.role; phone = c.phone; email = c.email; website = c.website
                notes = c.notes; followUp = c.followUp; linkedSession = c.sessionId; createdAt = c.createdAt
            }
            loaded = true
        }
    }

    fun save(then: () -> Unit) = scope.launch {
        if (loaded && listOf(name, company, phone, email, notes).any { it.isNotBlank() }) {
            vm.saveContact(ContactEntity(id, conf.id, name.trim(), company.trim(), role.trim(), phone.trim(), email.trim(), website.trim(),
                notes, followUp, linkedSession ?: sessionId, createdAt, System.currentTimeMillis()))
        }
        then()
    }
    BackHandler { save(onBack) }

    // ---- Scan a business card ----
    var scanning by remember { mutableStateOf(false) }
    var pendingShot by rememberSaveable { mutableStateOf<String?>(null) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = pendingShot?.let(::File)
        pendingShot = null
        if (!ok || f == null) { f?.delete(); return@rememberLauncherForActivityResult }
        scanning = true
        scope.launch {
            val text = runCatching { TextScanner.read(context, FileProvider.getUriForFile(context, "${context.packageName}.files", f)) }.getOrNull()
            f.delete()
            scanning = false
            if (text.isNullOrBlank()) { snackbar.showSnackbar("No text found. Try again with more light."); return@launch }
            val card = CardParser.parse(text)
            // Only fill empty fields; never overwrite what the attendee typed.
            if (name.isBlank()) name = card.name
            if (company.isBlank()) company = card.company
            if (role.isBlank()) role = card.role
            if (phone.isBlank()) phone = card.phone
            if (email.isBlank()) email = card.email
            if (website.isBlank()) website = card.website
            if (notes.isBlank()) notes = "Card text:\n$text"
            snackbar.showSnackbar("Card read. Check the fields.")
        }
    }
    fun scanCard() {
        val dir = File(context.cacheDir, "scans").apply { mkdirs() }
        val f = File(dir, "card_${System.currentTimeMillis()}.jpg")
        pendingShot = f.absolutePath
        takePhoto.launch(FileProvider.getUriForFile(context, "${context.packageName}.files", f))
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(if (contactId == null) "New person" else "Person") },
                navigationIcon = { IconButton(onClick = { save(onBack) }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Save and go back") } },
                actions = { if (contactId != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Delete") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(onClick = { scanCard() }, enabled = !scanning, modifier = Modifier.fillMaxWidth()) {
                if (scanning) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Icon(Icons.Rounded.ContactPage, null)
                Spacer(Modifier.width(8.dp))
                Text(if (scanning) "Reading card…" else "Scan business card or badge")
            }
            Field("Name", name) { name = it }
            Field("Company", company) { company = it }
            Field("Role", role) { role = it }
            Field("Phone", phone, KeyboardType.Phone) { phone = it }
            Field("Email", email, KeyboardType.Email) { email = it }
            Field("Website", website, KeyboardType.Uri) { website = it }
            OutlinedTextField(notes, { notes = it }, label = { Text("Notes: what you talked about") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = followUp, onCheckedChange = { followUp = it })
                Text("Follow up after the conference")
            }
            conf.session(linkedSession)?.let {
                Text("Met at: ${it.title}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (phone.isNotBlank()) OutlinedButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.filter { it.isDigit() || it == '+' })))
                }) { Icon(Icons.Rounded.Call, null); Spacer(Modifier.width(6.dp)); Text("Call") }
                if (email.isNotBlank()) OutlinedButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email"))) }
                }) { Icon(Icons.Rounded.Email, null); Spacer(Modifier.width(6.dp)); Text("Email") }
                OutlinedButton(onClick = {
                    // Hands off to the phone's contacts app; nothing is written without the attendee saving there.
                    val i = Intent(ContactsContract.Intents.Insert.ACTION).setType(ContactsContract.RawContacts.CONTENT_TYPE)
                        .putExtra(ContactsContract.Intents.Insert.NAME, name)
                        .putExtra(ContactsContract.Intents.Insert.COMPANY, company)
                        .putExtra(ContactsContract.Intents.Insert.JOB_TITLE, role)
                        .putExtra(ContactsContract.Intents.Insert.PHONE, phone)
                        .putExtra(ContactsContract.Intents.Insert.EMAIL, email)
                    runCatching { context.startActivity(i) }
                }) { Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(6.dp)); Text("To contacts") }
            }
            Spacer(Modifier.height(48.dp))
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${name.ifBlank { "this person" }}?") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; scope.launch { vm.deleteContact(id); onBack() } }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Field(label: String, value: String, type: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = type), modifier = Modifier.fillMaxWidth())
}
