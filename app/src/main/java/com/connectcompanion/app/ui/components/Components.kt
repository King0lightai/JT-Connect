package com.connectcompanion.app.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.connectcompanion.app.audio.PlayerState
import com.connectcompanion.app.audio.RecState
import com.connectcompanion.app.data.Conference
import com.connectcompanion.app.data.Session
import com.connectcompanion.app.data.db.RecordingEntity
import com.connectcompanion.app.data.db.SessionStateEntity
import com.connectcompanion.app.ui.duration
import com.connectcompanion.app.ui.stamp
import com.connectcompanion.app.ui.theme.trackColor
import com.connectcompanion.app.ui.timeRange
import java.io.File

@Composable
fun TrackChip(conf: Conference, id: String, selected: Boolean = false, onClick: (() -> Unit)? = null) {
    val color = trackColor(id, isSystemInDarkTheme())
    val shape = RoundedCornerShape(50)
    Text(
        conf.track(id).name,
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) MaterialTheme.colorScheme.surface else color,
        modifier = Modifier
            .clip(shape)
            .then(if (selected) Modifier.background(color) else Modifier.border(1.dp, color.copy(alpha = 0.6f), shape))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionCard(
    conf: Conference,
    session: Session,
    state: SessionStateEntity?,
    noteCount: Int,
    conflict: Boolean,
    onClick: () -> Unit,
    onStar: () -> Unit,
    showTime: Boolean = false,
    live: Boolean = false,
) {
    val starred = state?.starred == true
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (starred) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (live) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)) {
            Column(Modifier.weight(1f)) {
                if (showTime || session.location != null) {
                    Text(
                        listOfNotNull(if (showTime) timeRange(session.start, session.end) else null, session.location).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(session.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (session.speakers.isNotEmpty()) {
                    Text(
                        session.speakers.joinToString { it.name },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val visibleTracks = session.tracks.filter { it != "beginner" && it != "intermediate" && it != "advanced" }.take(3)
                if (visibleTracks.isNotEmpty() || noteCount > 0 || state?.attended == true || conflict) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        visibleTracks.forEach { TrackChip(conf, it) }
                        if (state?.attended == true) Badge(Icons.Rounded.CheckCircle, "Attended", MaterialTheme.colorScheme.tertiary)
                        if (noteCount > 0) Badge(Icons.Rounded.EditNote, "$noteCount", MaterialTheme.colorScheme.secondary)
                        if (conflict) Badge(Icons.Rounded.Warning, "Overlaps", MaterialTheme.colorScheme.error)
                    }
                }
            }
            IconButton(onClick = onStar) {
                Icon(
                    if (starred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    if (starred) "Remove from my plan" else "Add to my plan",
                    tint = if (starred) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Badge(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(3.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
fun RecordingRow(r: RecordingEntity, player: PlayerState, onToggle: () -> Unit, onSeek: (Float) -> Unit, onDelete: (() -> Unit)?) {
    val mine = player.id == r.id
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggle) {
                Icon(if (mine && player.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (mine && player.playing) "Pause" else "Play")
            }
            Column(Modifier.weight(1f)) {
                Text(r.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (mine && player.durationMs > 0) {
                    val fraction = player.positionMs.toFloat() / player.durationMs
                    androidx.compose.material3.Slider(value = fraction, onValueChange = onSeek, modifier = Modifier.height(24.dp))
                    Text("${player.positionMs.duration()} / ${player.durationMs.duration()}", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text("${r.durationMs.duration()} · ${r.createdAt.stamp()}", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (onDelete != null) IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, "Delete voice note") }
        }
    }
}

/** Live recording strip shown on every screen while the mic is recording. */
@Composable
fun RecordingBar(state: RecState.Active, onToggle: () -> Unit, onStop: () -> Unit, onOpen: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(if (state.paused) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.error))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(if (state.paused) "Paused · ${state.elapsedMs.duration()}" else "Recording · ${state.elapsedMs.duration()}",
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onErrorContainer)
                Text(state.title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Levels(state.levels, Modifier.width(60.dp).height(24.dp))
            IconButton(onClick = onToggle) {
                Icon(if (state.paused) Icons.Rounded.Mic else Icons.Rounded.Pause, if (state.paused) "Resume" else "Pause",
                    tint = MaterialTheme.colorScheme.onErrorContainer)
            }
            IconButton(onClick = onStop) { Icon(Icons.Rounded.Stop, "Stop and save", tint = MaterialTheme.colorScheme.onErrorContainer) }
        }
    }
}

@Composable
fun Levels(levels: List<Float>, modifier: Modifier) {
    val color = MaterialTheme.colorScheme.error
    Canvas(modifier) {
        val bars = 20
        val recent = levels.takeLast(bars)
        val w = size.width / bars
        recent.forEachIndexed { i, l ->
            val h = (size.height * (0.12f + l.coerceIn(0f, 1f) * 0.88f))
            drawRoundRect(color, Offset(i * w + w * 0.2f, (size.height - h) / 2), Size(w * 0.6f, h), CornerRadius(w))
        }
    }
}

/** Overlap check across the attendee's starred sessions. */
fun conflicts(conf: Conference, states: Map<String, SessionStateEntity>): Set<String> {
    val starred = conf.sessions.filter { states[it.id]?.starred == true }
    return starred.filter { a -> starred.any { b -> b.id != a.id && a.overlaps(b) && a.isChoice && b.isChoice } }.map { it.id }.toSet()
}

fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        .onFailure { Toast.makeText(context, "No app can open that link.", Toast.LENGTH_SHORT).show() }
}

/** Hands a text file to the share sheet (email, Drive, Docs, Messages…). Small files also go as plain text. */
fun shareText(context: Context, file: File, subject: String, mime: String = "text/plain") {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val text = file.readText()
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_STREAM, uri)
        if (text.length < 100_000) putExtra(Intent.EXTRA_TEXT, text)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, subject))
}
