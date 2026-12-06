package com.connectcompanion.app.ui.schedule

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.connectcompanion.app.data.Session
import com.connectcompanion.app.ui.AppViewModel
import com.connectcompanion.app.ui.components.EmptyState
import com.connectcompanion.app.ui.components.SessionCard
import com.connectcompanion.app.ui.components.TrackChip
import com.connectcompanion.app.ui.components.conflicts
import com.connectcompanion.app.ui.label
import com.connectcompanion.app.ui.short

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ScheduleScreen(vm: AppViewModel, onOpenSession: (String) -> Unit) {
    val conf by vm.conference.collectAsStateWithLifecycle()
    val states by vm.states.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val days = conf.days
    val now = remember { vm.nowAtConference() }

    var dayIndex by rememberSaveable(conf.id) {
        mutableIntStateOf(days.indexOf(now.toLocalDate()).takeIf { it >= 0 } ?: 0)
    }
    var mineOnly by rememberSaveable { mutableStateOf(false) }
    var track by rememberSaveable { mutableStateOf<String?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    val noteCounts = remember(notes) { notes.groupingBy { it.sessionId }.eachCount() }
    val conflicting = remember(conf, states) { conflicts(conf, states) }

    val q = query.trim().lowercase()
    val visible = conf.sessions.filter { s ->
        (q.isNotEmpty() || s.day == days.getOrNull(dayIndex)) &&
            (!mineOnly || states[s.id]?.starred == true) &&
            (track == null || track in s.tracks) &&
            (q.isEmpty() || s.title.lowercase().contains(q) || s.description.lowercase().contains(q) ||
                s.speakers.any { it.name.lowercase().contains(q) || it.role.lowercase().contains(q) })
    }
    val slots = visible.groupBy { it.day to it.start }

    val listState = rememberLazyListState()
    LaunchedEffect(dayIndex, conf.id) {
        // On the current day, jump to what's on now.
        if (days.getOrNull(dayIndex) == now.toLocalDate()) {
            val entries = slots.entries.toList()
            val idx = entries.indexOfFirst { (_, list) -> list.any { it.endAt > now } }
            // Each slot is one header item plus its sessions.
            if (idx > 0) listState.scrollToItem(entries.take(idx).sumOf { 1 + it.value.size })
        } else listState.scrollToItem(0)
    }

    Scaffold(
        topBar = {
            if (searching) {
                TopAppBar(title = {
                    TextField(
                        query, { query = it },
                        placeholder = { Text("Search sessions, speakers, companies") },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }, actions = {
                    IconButton(onClick = { searching = false; query = "" }) { Icon(Icons.Rounded.Close, "Close search") }
                })
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(conf.shortName, style = MaterialTheme.typography.titleLarge)
                            Text(conf.venue.ifBlank { conf.location }, style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    actions = { IconButton(onClick = { searching = true }) { Icon(Icons.Rounded.Search, "Search") } },
                )
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (q.isEmpty()) {
                ScrollableTabRow(selectedTabIndex = dayIndex, edgePadding = 12.dp, divider = {}) {
                    days.forEachIndexed { i, d ->
                        Tab(selected = i == dayIndex, onClick = { dayIndex = i }, text = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(d.short(), fontWeight = FontWeight.SemiBold)
                                Text("${d.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} ${d.dayOfMonth}",
                                    style = MaterialTheme.typography.labelSmall)
                            }
                        })
                    }
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item { FilterChip(selected = mineOnly, onClick = { mineOnly = !mineOnly }, label = { Text("My plan") }) }
                items(conf.tracks, key = { it.id }) { t ->
                    TrackChip(conf, t.id, selected = track == t.id) { track = if (track == t.id) null else t.id }
                }
            }
            if (visible.isEmpty()) {
                EmptyState(
                    if (mineOnly) "Nothing starred yet" else "No sessions match",
                    if (mineOnly) "Tap the star on any session to build your plan." else "Try another day, track or search.",
                )
            }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                slots.forEach { (key, sessions) ->
                    val (day, start) = key
                    val live = sessions.any { now >= it.startAt && now < it.endAt }
                    stickyHeader(key = "h-$day-$start") {
                        SlotHeader(
                            (if (q.isNotEmpty()) day.short() + " · " else "") + start.label() + " – " + sessions.maxOf { it.end }.label(),
                            sessions, live,
                        )
                    }
                    items(sessions, key = { it.id }) { s ->
                        SessionCard(
                            conf, s, states[s.id], noteCounts[s.id] ?: 0, s.id in conflicting,
                            onClick = { onOpenSession(s.id) }, onStar = { vm.toggleStar(s.id) },
                            live = now >= s.startAt && now < s.endAt,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SlotHeader(label: String, sessions: List<Session>, live: Boolean) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(top = 12.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            val block = sessions.firstOrNull { it.isChoice }?.block
            if (block != null && sessions.size > 1) {
                Spacer(Modifier.width(8.dp))
                Text("$block · ${sessions.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (live) {
                Spacer(Modifier.width(8.dp))
                Surface(color = MaterialTheme.colorScheme.primary, shape = MaterialTheme.shapes.small) {
                    Text("NOW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
        }
        Spacer(Modifier.height(2.dp))
    }
}
