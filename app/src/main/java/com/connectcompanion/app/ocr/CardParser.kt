package com.connectcompanion.app.ocr

/** Fields pulled from a scanned business card or badge. */
data class CardFields(
    val name: String = "",
    val company: String = "",
    val role: String = "",
    val phone: String = "",
    val email: String = "",
    val website: String = "",
)

/** Best-effort read of a business card's text. The attendee reviews every field before saving. Pure, unit tested. */
object CardParser {
    private val email = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val phone = Regex("""(?:\+?1[\s.-]?)?\(?\d{3}\)?[\s.-]?\d{3}[\s.-]?\d{4}""")
    private val web = Regex("""(?i)\b(?:https?://)?(?:www\.)?[a-z0-9-]+(?:\.[a-z0-9-]+)*\.(?:com|net|org|io|co|us|biz|build|construction|homes|pro)\b(?:/\S*)?""")
    private val roleWords = Regex(
        """(?i)\b(owner|founder|ceo|coo|cfo|cto|president|vice president|vp|director|manager|estimator|project manager|superintendent|""" +
            """coordinator|specialist|consultant|partner|principal|sales|operations|designer|architect|engineer|lead|head of|bookkeeper|controller|admin)\b"""
    )
    private val companyWords = Regex(
        """(?i)\b(llc|inc|co\.|corp|company|construction|contracting|contractors|builders|building|homes|remodel\w*|roofing|""" +
            """electric\w*|plumbing|design|group|services|solutions|pools?|exteriors|cabinet\w*|restoration|renovations?)\b"""
    )
    private val address = Regex("""(?i)^\d+\s+\w+.*\b(st|street|ave|avenue|rd|road|blvd|dr|drive|ln|lane|pkwy|suite|ste|hwy|way|ct)\b""")

    fun parse(text: String): CardFields {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val foundEmail = email.find(text)?.value.orEmpty()
        val foundPhone = phone.find(text)?.value?.trim().orEmpty()
        val foundWeb = lines.firstNotNullOfOrNull { l -> if (email.containsMatchIn(l)) null else web.find(l)?.value }.orEmpty()

        val rest = lines.filter { l ->
            !email.containsMatchIn(l) && !phone.containsMatchIn(l) && (foundWeb.isEmpty() || !l.contains(foundWeb)) && !address.containsMatchIn(l) &&
                l.any { it.isLetter() }
        }
        val role = rest.firstOrNull { roleWords.containsMatchIn(it) && it.split(" ").size <= 6 }.orEmpty()
        val company = rest.firstOrNull { it != role && companyWords.containsMatchIn(it) }.orEmpty()
        val name = rest.firstOrNull { it != role && it != company && looksLikeName(it) }.orEmpty()
        return CardFields(name, company, role, foundPhone, foundEmail, foundWeb)
    }

    private fun looksLikeName(s: String): Boolean {
        val words = s.split(Regex("\\s+"))
        if (words.size !in 2..4) return false
        return words.all { w -> w.first().isUpperCase() && w.all { it.isLetter() || it in ".'-" } }
    }
}
