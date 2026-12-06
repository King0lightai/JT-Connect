package com.connectcompanion.app.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.connectcompanion.app.data.db.ActionEntity
import com.connectcompanion.app.data.db.ContactEntity
import com.connectcompanion.app.data.db.NoteEntity
import com.connectcompanion.app.data.db.RecordingEntity
import com.connectcompanion.app.data.db.SessionStateEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Everything in the database, as plain data. */
data class Snapshot(
    val sessionStates: List<SessionStateEntity>,
    val notes: List<NoteEntity>,
    val recordings: List<RecordingEntity>,
    val contacts: List<ContactEntity>,
    val actions: List<ActionEntity>,
)

/** JSON form of a [Snapshot]. Pure, so it's unit tested. */
object SnapshotCodec {
    fun encode(s: Snapshot): String = JSONObject()
        .put("app", "connect-companion").put("version", 1)
        .put("sessionStates", JSONArray(s.sessionStates.map {
            JSONObject().put("conferenceId", it.conferenceId).put("sessionId", it.sessionId).put("starred", it.starred)
                .put("attended", it.attended).put("rating", it.rating).put("updatedAt", it.updatedAt)
        }))
        .put("notes", JSONArray(s.notes.map {
            JSONObject().put("id", it.id).put("conferenceId", it.conferenceId).put("sessionId", it.sessionId ?: JSONObject.NULL)
                .put("title", it.title).put("body", it.body).put("createdAt", it.createdAt).put("updatedAt", it.updatedAt)
        }))
        .put("recordings", JSONArray(s.recordings.map {
            JSONObject().put("id", it.id).put("conferenceId", it.conferenceId).put("noteId", it.noteId ?: JSONObject.NULL)
                .put("sessionId", it.sessionId ?: JSONObject.NULL).put("fileName", it.fileName).put("title", it.title)
                .put("durationMs", it.durationMs).put("createdAt", it.createdAt)
        }))
        .put("contacts", JSONArray(s.contacts.map {
            JSONObject().put("id", it.id).put("conferenceId", it.conferenceId).put("name", it.name).put("company", it.company)
                .put("role", it.role).put("phone", it.phone).put("email", it.email).put("website", it.website)
                .put("notes", it.notes).put("followUp", it.followUp).put("sessionId", it.sessionId ?: JSONObject.NULL)
                .put("createdAt", it.createdAt).put("updatedAt", it.updatedAt)
        }))
        .put("actions", JSONArray(s.actions.map {
            JSONObject().put("id", it.id).put("conferenceId", it.conferenceId).put("text", it.text).put("done", it.done)
                .put("sessionId", it.sessionId ?: JSONObject.NULL).put("noteId", it.noteId ?: JSONObject.NULL)
                .put("createdAt", it.createdAt)
        }))
        .toString()

    fun decode(json: String): Snapshot {
        val o = JSONObject(json)
        require(o.optString("app") == "connect-companion") { "That file isn't a Connect Companion backup." }
        fun arr(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()
        fun JSONObject.str(k: String): String? = if (isNull(k)) null else optString(k)
        return Snapshot(
            sessionStates = arr("sessionStates").map {
                SessionStateEntity(it.getString("conferenceId"), it.getString("sessionId"), it.optBoolean("starred"),
                    it.optBoolean("attended"), it.optInt("rating"), it.optLong("updatedAt"))
            },
            notes = arr("notes").map {
                NoteEntity(it.getString("id"), it.getString("conferenceId"), it.str("sessionId"), it.optString("title"),
                    it.optString("body"), it.optLong("createdAt"), it.optLong("updatedAt"))
            },
            recordings = arr("recordings").map {
                RecordingEntity(it.getString("id"), it.getString("conferenceId"), it.str("noteId"), it.str("sessionId"),
                    it.getString("fileName"), it.optString("title"), it.optLong("durationMs"), it.optLong("createdAt"))
            },
            contacts = arr("contacts").map {
                ContactEntity(it.getString("id"), it.getString("conferenceId"), it.optString("name"), it.optString("company"),
                    it.optString("role"), it.optString("phone"), it.optString("email"), it.optString("website"),
                    it.optString("notes"), it.optBoolean("followUp"), it.str("sessionId"), it.optLong("createdAt"), it.optLong("updatedAt"))
            },
            actions = arr("actions").map {
                ActionEntity(it.getString("id"), it.getString("conferenceId"), it.optString("text"), it.optBoolean("done"),
                    it.str("sessionId"), it.str("noteId"), it.optLong("createdAt"))
            },
        )
    }
}

/** Plain-text exports people can paste into email, docs or a CRM. Pure functions. */
object Exports {
    private val dayFmt = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US)
    private val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun notesMarkdown(conf: Conference, notes: List<NoteEntity>, states: Map<String, SessionStateEntity>, actions: List<ActionEntity>): String =
        buildString {
            appendLine("# ${conf.name} — my notes").appendLine()
            val bySession = notes.groupBy { it.sessionId }
            conf.sessions.filter { bySession.containsKey(it.id) || states[it.id]?.attended == true }.forEach { s ->
                appendLine("## ${s.title}")
                append("${s.day.format(dayFmt)} · ${s.start.format(timeFmt)}")
                if (s.speakers.isNotEmpty()) append(" · ${s.speakers.joinToString { it.name }}")
                appendLine()
                states[s.id]?.rating?.takeIf { it > 0 }?.let { appendLine("Rating: ${"★".repeat(it)}${"☆".repeat(5 - it)}") }
                appendLine()
                bySession[s.id].orEmpty().sortedBy { it.createdAt }.forEach { n ->
                    if (n.title.isNotBlank()) appendLine("**${n.title}**")
                    appendLine(n.body.trim()).appendLine()
                }
            }
            val loose = bySession[null].orEmpty() + bySession.filterKeys { it != null && conf.session(it) == null }.values.flatten()
            if (loose.isNotEmpty()) {
                appendLine("## Other notes").appendLine()
                loose.sortedBy { it.createdAt }.forEach { n ->
                    if (n.title.isNotBlank()) appendLine("**${n.title}**")
                    appendLine(n.body.trim()).appendLine()
                }
            }
            if (actions.isNotEmpty()) {
                appendLine("## Action items").appendLine()
                actions.forEach { a ->
                    append(if (a.done) "- [x] " else "- [ ] ").append(a.text)
                    conf.session(a.sessionId)?.let { append(" _(from: ${it.title})_") }
                    appendLine()
                }
            }
        }.trimEnd() + "\n"

    /** Attendance list for NARI CEU submission. */
    fun ceuReport(conf: Conference, states: Map<String, SessionStateEntity>, attendee: String = ""): String = buildString {
        val attended = conf.sessions.filter { states[it.id]?.attended == true && it.countsForCeu }
        appendLine("${conf.name} — sessions attended")
        if (attendee.isNotBlank()) appendLine("Attendee: $attendee")
        appendLine("${conf.venue.ifBlank { conf.location }}")
        appendLine()
        attended.forEach { s ->
            appendLine("${s.day.format(dayFmt)}  ${s.start.format(timeFmt)}–${s.end.format(timeFmt)}  (${fmtHours(s.hours)} h)")
            appendLine("  ${s.title}")
            if (s.speakers.isNotEmpty()) appendLine("  ${s.speakers.joinToString { it.name }}")
        }
        appendLine()
        appendLine("Total: ${fmtHours(attended.sumOf { it.hours })} hours in ${attended.size} session${if (attended.size == 1) "" else "s"}")
    }

    fun contactsCsv(contacts: List<ContactEntity>, conf: Conference): String = buildString {
        appendLine("Name,Company,Role,Phone,Email,Website,Follow up,Met at,Notes")
        contacts.sortedBy { it.name.lowercase() }.forEach { c ->
            appendLine(listOf(c.name, c.company, c.role, c.phone, c.email, c.website, if (c.followUp) "yes" else "",
                conf.session(c.sessionId)?.title.orEmpty(), c.notes).joinToString(",") { csv(it) })
        }
    }

    fun fmtHours(h: Double): String = if (h % 1.0 == 0.0) h.toInt().toString() else String.format(Locale.US, "%.1f", h)
    private fun csv(s: String) = if (s.any { it == ',' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
}

/** Full backup to a single .zip (data + voice notes) the attendee saves wherever they like. */
class BackupManager(private val context: Context, private val repo: UserRepository) {

    suspend fun snapshot(): Snapshot = with(repo.db) {
        Snapshot(sessionState().allEverywhere(), notes().everything(), recordings().everything(), contacts().everything(), actions().everything())
    }

    suspend fun exportTo(uri: Uri) = withContext(Dispatchers.IO) {
        val snap = snapshot()
        val out = context.contentResolver.openOutputStream(uri) ?: error("Couldn't open that location.")
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("data.json"))
            zip.write(SnapshotCodec.encode(snap).toByteArray())
            zip.closeEntry()
            snap.recordings.forEach { r ->
                val f = repo.recordingFile(r)
                if (f.exists()) {
                    zip.putNextEntry(ZipEntry("audio/${f.name}"))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    /** Merges a backup into this phone. Items with the same id are replaced. Returns a summary. */
    suspend fun importFrom(uri: Uri): String = withContext(Dispatchers.IO) {
        var snap: Snapshot? = null
        val input = context.contentResolver.openInputStream(uri) ?: error("Couldn't open that file.")
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                when {
                    e.name == "data.json" -> snap = SnapshotCodec.decode(zip.readBytes().decodeToString())
                    e.name.startsWith("audio/") && !e.isDirectory -> {
                        val name = File(e.name).name // never trust paths inside an archive
                        File(repo.audioDir, name).outputStream().use { zip.copyTo(it) }
                    }
                }
            }
        }
        val s = snap ?: error("That file isn't a Connect Companion backup.")
        repo.db.withTransaction {
            repo.db.sessionState().upsertAll(s.sessionStates)
            repo.db.notes().upsertAll(s.notes)
            repo.db.recordings().upsertAll(s.recordings)
            repo.db.contacts().upsertAll(s.contacts)
            repo.db.actions().upsertAll(s.actions)
        }
        "Restored ${s.notes.size} notes, ${s.recordings.size} voice notes, ${s.contacts.size} people."
    }

    /** Writes [text] to a cache file the share sheet can hand to other apps. */
    fun shareFile(name: String, text: String): File =
        File(File(context.cacheDir, "exports").apply { mkdirs() }, name).apply { writeText(text) }
}
