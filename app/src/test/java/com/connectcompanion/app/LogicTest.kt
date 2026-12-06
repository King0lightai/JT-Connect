package com.connectcompanion.app

import com.connectcompanion.app.data.ConferenceParser
import com.connectcompanion.app.data.Exports
import com.connectcompanion.app.data.Snapshot
import com.connectcompanion.app.data.SnapshotCodec
import com.connectcompanion.app.data.db.ActionEntity
import com.connectcompanion.app.data.db.ContactEntity
import com.connectcompanion.app.data.db.NoteEntity
import com.connectcompanion.app.data.db.RecordingEntity
import com.connectcompanion.app.data.db.SessionStateEntity
import com.connectcompanion.app.dictation.DictationText
import com.connectcompanion.app.ocr.CardParser
import com.connectcompanion.app.ocr.TextScanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

class LogicTest {
    private val packJson = File("src/main/assets/conference.json").readText()
    private val conf = ConferenceParser.parse(packJson)

    @Test fun builtInPackParses() {
        assertEquals("jobtread-connect-2027", conf.id)
        assertEquals(LocalDate.of(2027, 1, 12), conf.startDate)
        assertEquals(LocalDate.of(2027, 1, 15), conf.endDate)
        assertEquals(4, conf.days.size)
        assertTrue(conf.sessions.size > 100)
        // Every session has a sane time range and known tracks.
        conf.sessions.forEach {
            assertTrue("${it.id} ends before it starts", it.end > it.start)
            it.tracks.forEach { t -> assertTrue("unknown track $t", conf.tracks.any { x -> x.id == t }) }
        }
        assertEquals(conf.sessions.size, conf.sessions.map { it.id }.toSet().size)
        val keynote = conf.sessions.first { it.title.startsWith("The Top 5 Things") }
        assertEquals("Keynote", keynote.block)
        assertEquals(LocalTime.of(9, 30), keynote.start)
        assertEquals("Brian Gottlieb", keynote.speakers.single().name)
        assertTrue(conf.sessions.none { s -> s.speakers.any { it.name.contains("Description") } })
    }

    @Test fun overlapAndCeuRules() {
        val a = conf.sessions.first { it.title == "QuickBooks Online Integration" }
        val b = conf.sessions.first { it.title.startsWith("The Perception Gap") }
        val later = conf.sessions.first { it.title.startsWith("Know Your Numbers") }
        assertTrue(a.overlaps(b))
        assertFalse(a.overlaps(later))
        assertTrue(a.countsForCeu)
        assertFalse(conf.sessions.first { it.title == "Networking Happy Hour" }.countsForCeu)
        assertEquals(1.0, a.hours, 0.001)
    }

    @Test fun rejectsNewerFormat() {
        val ex = runCatching { ConferenceParser.parse("""{"format":99,"id":"x","name":"x","sessions":[]}""") }.exceptionOrNull()
        assertTrue(ex?.message.orEmpty().contains("newer"))
    }

    @Test fun backupRoundTrips() {
        val snap = Snapshot(
            listOf(SessionStateEntity("c", "s1", starred = true, attended = true, rating = 4, updatedAt = 5)),
            listOf(NoteEntity("n1", "c", "s1", "Title", "Body with \"quotes\"\nand lines", 1, 2), NoteEntity("n2", "c", null, "", "loose", 3, 4)),
            listOf(RecordingEntity("r1", "c", "n1", "s1", "r1.m4a", "Rec", 1000, 9)),
            listOf(ContactEntity("p1", "c", "Ann Lee", "Acme LLC", "Owner", "555", "a@b.co", "acme.com", "talked", true, "s1", 1, 2)),
            listOf(ActionEntity("a1", "c", "Rebuild catalog", false, "s1", "n1", 7)),
        )
        assertEquals(snap, SnapshotCodec.decode(SnapshotCodec.encode(snap)))
    }

    @Test fun exportsReadWell() {
        val s = conf.sessions.first { it.title == "QuickBooks Online Integration" }
        val states = mapOf(s.id to SessionStateEntity(conf.id, s.id, attended = true, rating = 5))
        val md = Exports.notesMarkdown(conf, listOf(NoteEntity("n", conf.id, s.id, "", "Sync classes first.", 1, 1)), states,
            listOf(ActionEntity("a", conf.id, "Map QBO accounts", false, s.id, null, 1)))
        assertTrue(md.contains("## QuickBooks Online Integration"))
        assertTrue(md.contains("Sync classes first."))
        assertTrue(md.contains("- [ ] Map QBO accounts _(from: QuickBooks Online Integration)_"))
        val ceu = Exports.ceuReport(conf, states, "Zee")
        assertTrue(ceu.contains("Total: 1 hours in 1 session"))
        val csv = Exports.contactsCsv(listOf(ContactEntity("p", conf.id, "Ann", "A, Inc", "", "", "", "", "said \"hi\"", false, null, 1, 1)), conf)
        assertTrue(csv.lines()[1].startsWith("Ann,\"A, Inc\","))
    }

    @Test fun businessCard() {
        val card = CardParser.parse(
            """
            Penny Lane Crull
            CFO
            Penny Lane U Bookkeeping Services
            (214) 555-0182
            penny@pennylaneu.com
            www.pennylaneu.com
            1200 Main St, Suite 4
            """.trimIndent()
        )
        assertEquals("Penny Lane Crull", card.name)
        assertEquals("CFO", card.role)
        assertEquals("Penny Lane U Bookkeeping Services", card.company)
        assertEquals("(214) 555-0182", card.phone)
        assertEquals("penny@pennylaneu.com", card.email)
        assertEquals("www.pennylaneu.com", card.website)
    }

    @Test fun dictation() {
        assertEquals("point one\n- point two", DictationText.clean("point one new bullet point two"))
        assertEquals(" and more", DictationText.join("Some text", "and more"))
        assertEquals("Start here", DictationText.join("", "start here"))
        assertEquals(".", DictationText.finish("ends mid sentence"))
        assertEquals("", DictationText.finish("Done."))
        assertEquals(DictationText.Command.ScratchThat, DictationText.command("Scratch that."))
    }

    @Test fun scanInsertKeepsParagraphs() {
        val (text, cursor) = TextScanner.insert("Before", 6, "SLIDE")
        assertEquals("Before\n\nSLIDE", text)
        assertEquals(text.length, cursor)
    }
}
