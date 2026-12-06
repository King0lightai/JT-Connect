package com.connectcompanion.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * A conference pack: everything about one event. Ships as assets/conference.json and can be
 * replaced from a file in the app, so the same app works for any conference.
 * See docs/CONFERENCE_FORMAT.md.
 */
data class Conference(
    val id: String,
    val name: String,
    val shortName: String,
    val organizer: String,
    val location: String,
    val venue: String,
    val address: String,
    val timezone: ZoneId,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val website: String,
    val scheduleUrl: String,
    val source: String,
    val info: List<InfoSection>,
    val tracks: List<Track>,
    val sessions: List<Session>,
) {
    val days: List<LocalDate> get() = sessions.map { it.day }.distinct().sorted()
    private val trackById = tracks.associateBy { it.id }
    fun track(id: String): Track = trackById[id] ?: Track(id, id.replace('-', ' ').replaceFirstChar { it.uppercase() }, "")
    private val byId = sessions.associateBy { it.id }
    fun session(id: String?): Session? = id?.let { byId[it] }
}

data class InfoSection(val title: String, val body: String)
data class Track(val id: String, val name: String, val description: String)
data class Speaker(val name: String, val role: String)

data class Session(
    val id: String,
    val day: LocalDate,
    val start: LocalTime,
    val end: LocalTime,
    val block: String,
    val title: String,
    val location: String?,
    val mapUrl: String?,
    val tracks: List<String>,
    val speakers: List<Speaker>,
    val description: String,
) {
    val startAt: LocalDateTime get() = day.atTime(start)
    val endAt: LocalDateTime get() = day.atTime(end)

    /** Talks you'd pick between, as opposed to meals, parties and check-in. */
    val isChoice: Boolean get() = block.isNotBlank() && block != "General"

    /** NARI CEU counts education sessions and keynotes. */
    val countsForCeu: Boolean get() = block == "Keynote" || block.contains("Education", ignoreCase = true) ||
        block.contains("Panel", ignoreCase = true)

    val hours: Double get() = (java.time.Duration.between(start, end).toMinutes().coerceAtLeast(0)) / 60.0

    fun overlaps(other: Session) = day == other.day && start < other.end && other.start < end
}

object ConferenceParser {
    const val FORMAT = 1

    fun parse(json: String): Conference {
        val o = JSONObject(json)
        val format = o.optInt("format", 1)
        require(format <= FORMAT) { "This pack needs a newer version of the app (format $format)." }
        val sessions = o.getJSONArray("sessions").objects().map { s ->
            Session(
                id = s.getString("id"),
                day = LocalDate.parse(s.getString("day")),
                start = LocalTime.parse(s.getString("start")),
                end = LocalTime.parse(s.getString("end")),
                block = s.optStr("block") ?: "General",
                title = s.getString("title"),
                location = s.optStr("location"),
                mapUrl = s.optStr("mapUrl"),
                tracks = s.optJSONArray("tracks")?.strings().orEmpty(),
                speakers = s.optJSONArray("speakers")?.objects().orEmpty().map { Speaker(it.getString("name"), it.optStr("role").orEmpty()) },
                description = s.optStr("description").orEmpty(),
            )
        }.sortedWith(compareBy({ it.day }, { it.start }, { it.title }))
        require(sessions.isNotEmpty()) { "This pack has no sessions." }
        return Conference(
            id = o.getString("id"),
            name = o.getString("name"),
            shortName = o.optStr("shortName") ?: o.getString("name"),
            organizer = o.optStr("organizer").orEmpty(),
            location = o.optStr("location").orEmpty(),
            venue = o.optStr("venue").orEmpty(),
            address = o.optStr("address").orEmpty(),
            timezone = runCatching { ZoneId.of(o.optStr("timezone")) }.getOrDefault(ZoneId.systemDefault()),
            startDate = o.optStr("startDate")?.let(LocalDate::parse) ?: sessions.first().day,
            endDate = o.optStr("endDate")?.let(LocalDate::parse) ?: sessions.last().day,
            website = o.optStr("website").orEmpty(),
            scheduleUrl = o.optStr("scheduleUrl").orEmpty(),
            source = o.optStr("source").orEmpty(),
            info = o.optJSONArray("info")?.objects().orEmpty().map { InfoSection(it.getString("title"), it.optStr("body").orEmpty()) },
            tracks = o.optJSONArray("tracks")?.objects().orEmpty().map { Track(it.getString("id"), it.getString("name"), it.optStr("description").orEmpty()) },
            sessions = sessions,
        )
    }

    private fun JSONObject.optStr(key: String): String? = if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }
    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    private fun JSONArray.strings() = (0 until length()).map { getString(it) }
}
