package com.connectcompanion.app

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.connectcompanion.app.data.db.ActionEntity
import com.connectcompanion.app.data.db.ContactEntity
import com.connectcompanion.app.data.db.NoteEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders real screens with seeded data so the UI can be checked without a phone. Run with -Dscreenshots=true. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-night-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val out = File(System.getProperty("screenshotDir") ?: "build/screenshots").apply { mkdirs() }

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(300)
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun tap(text: String) {
        rule.onAllNodesWithText(text, useUnmergedTree = true).onFirst().performClick()
        rule.waitForIdle()
    }

    @Test fun screens() {
        assumeTrue(System.getProperty("screenshots") == "true")
        val c = ApplicationProvider.getApplicationContext<ConnectApp>().container
        val conf = c.conference.conference.value
        val qbo = conf.sessions.first { it.title == "QuickBooks Online Integration" }
        val gap = conf.sessions.first { it.title.startsWith("The Perception Gap") }
        val ai = conf.sessions.first { it.title.startsWith("From Owner to Orchestrator") }
        runBlocking {
            c.user.updateSession(conf.id, qbo.id) { it.copy(starred = true, attended = true, rating = 4) }
            c.user.updateSession(conf.id, gap.id) { it.copy(starred = true) }
            c.user.updateSession(conf.id, ai.id) { it.copy(starred = true) }
            c.user.saveNote(NoteEntity("n1", conf.id, qbo.id, "QBO setup order",
                "- Set up classes before the first sync\n- Cost codes map to items, not accounts\n- Ask our bookkeeper about the clearing account", 1, 1))
            c.user.saveAction(ActionEntity("a1", conf.id, "Audit our QBO item list against JobTread cost codes", false, qbo.id, "n1", 2))
            c.user.saveContact(ContactEntity("p1", conf.id, "Jordan Miles", "Miles Remodeling LLC", "Owner", "(214) 555-0101",
                "jordan@milesremodel.com", "", "Runs 3 crews; using AI budget builder", true, qbo.id, 3, 3))
        }
        tap("Wed"); shot("1-schedule")
        rule.onAllNodesWithText("My plan").let { it[it.fetchSemanticsNodes().size - 1] }.performClick()
        shot("4-plan")
        tap(qbo.title); shot("2-session")
        tap("Take notes"); shot("3-note-editor")
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        tap("Notes"); shot("5-notes")
        tap("People"); shot("6-people")
        tap("More"); shot("7-more")
    }
}
