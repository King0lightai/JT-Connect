package com.connectcompanion.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.connectcompanion.app.audio.RecState
import com.connectcompanion.app.ui.components.RecordingBar
import com.connectcompanion.app.ui.more.CeuScreen
import com.connectcompanion.app.ui.more.MoreScreen
import com.connectcompanion.app.ui.notes.NoteEditorScreen
import com.connectcompanion.app.ui.notes.NotesScreen
import com.connectcompanion.app.ui.people.ContactEditorScreen
import com.connectcompanion.app.ui.people.PeopleScreen
import com.connectcompanion.app.ui.plan.PlanScreen
import com.connectcompanion.app.ui.schedule.ScheduleScreen
import com.connectcompanion.app.ui.schedule.SessionScreen

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    Schedule("schedule", "Schedule", Icons.Rounded.CalendarMonth),
    Plan("plan", "My plan", Icons.Rounded.Star),
    Notes("notes", "Notes", Icons.Rounded.EditNote),
    People("people", "People", Icons.Rounded.People),
    More("more", "More", Icons.Rounded.MoreHoriz),
}

@Composable
fun ConnectNavigation(openSession: String?, onSessionOpened: () -> Unit, vm: AppViewModel = viewModel()) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val rec by vm.container.recorder.state.collectAsStateWithLifecycle()

    LaunchedEffect(openSession) {
        if (openSession != null) { nav.navigate("session/$openSession"); onSessionOpened() }
    }

    fun session(id: String) = nav.navigate("session/$id")
    fun note(id: String) = nav.navigate("note?id=$id")
    fun newNote(sessionId: String? = null) = nav.navigate("note" + (sessionId?.let { "?session=$it" } ?: ""))
    fun contact(id: String) = nav.navigate("contact?id=$id")
    fun newContact(sessionId: String? = null) = nav.navigate("contact" + (sessionId?.let { "?session=$it" } ?: ""))

    Scaffold(
        bottomBar = {
            Column {
                (rec as? RecState.Active)?.let { a ->
                    RecordingBar(a, onToggle = { vm.container.recorder.togglePause() }, onStop = { vm.container.recorder.stop() },
                        onOpen = { a.noteId?.let { id -> if (route?.startsWith("note") != true) note(id) } })
                }
                if (Tab.entries.any { it.route == route }) {
                    NavigationBar {
                        Tab.entries.forEach { t ->
                            NavigationBarItem(
                                selected = route == t.route,
                                onClick = {
                                    nav.navigate(t.route) {
                                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(t.icon, null) },
                                label = { Text(t.label) },
                            )
                        }
                    }
                }
            }
        },
    ) { pad ->
        NavHost(nav, startDestination = Tab.Schedule.route, modifier = Modifier.padding(pad).fillMaxSize()) {
            composable(Tab.Schedule.route) { ScheduleScreen(vm, ::session) }
            composable(Tab.Plan.route) { PlanScreen(vm, ::session) { nav.navigate("ceu") } }
            composable(Tab.Notes.route) { NotesScreen(vm, ::note) { newNote() } }
            composable(Tab.People.route) { PeopleScreen(vm, ::contact) { newContact() } }
            composable(Tab.More.route) { MoreScreen(vm) { nav.navigate("ceu") } }
            composable("ceu") { CeuScreen(vm, onBack = { nav.popBackStack() }, onOpenSession = ::session) }
            composable("session/{id}", listOf(navArgument("id") { type = NavType.StringType })) { e ->
                SessionScreen(
                    vm, e.arguments?.getString("id").orEmpty(),
                    onBack = { nav.popBackStack() },
                    onNewNote = { newNote(it) },
                    onOpenNote = ::note,
                    onOpenSession = ::session,
                    onAddPerson = { newContact(it) },
                )
            }
            composable(
                "note?id={id}&session={session}",
                listOf(
                    navArgument("id") { type = NavType.StringType; nullable = true },
                    navArgument("session") { type = NavType.StringType; nullable = true },
                ),
            ) { e ->
                NoteEditorScreen(vm, e.arguments?.getString("id"), e.arguments?.getString("session")) { nav.popBackStack() }
            }
            composable(
                "contact?id={id}&session={session}",
                listOf(
                    navArgument("id") { type = NavType.StringType; nullable = true },
                    navArgument("session") { type = NavType.StringType; nullable = true },
                ),
            ) { e ->
                ContactEditorScreen(vm, e.arguments?.getString("id"), e.arguments?.getString("session")) { nav.popBackStack() }
            }
        }
    }
}
