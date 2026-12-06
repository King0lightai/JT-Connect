package com.connectcompanion.app.dictation

/** Turns raw speech-recognizer output into note-ready text. Pure functions, unit tested. */
object DictationText {

    sealed interface Command {
        data object ScratchThat : Command
    }

    /** Returns a command if the whole segment is one ("scratch that"), else null. */
    fun command(segment: String): Command? =
        if (segment.trim().trimEnd('.', '!').lowercase() in setOf("scratch that", "delete that", "undo that")) Command.ScratchThat else null

    /** Full pipeline for one finished segment. */
    fun clean(segment: String): String {
        var s = segment.trim()
        s = s.replace(Regex("""\s*\b(?i:new paragraph)\b[.,]?\s*"""), "\n\n")
            .replace(Regex("""\s*\b(?i:new line|next line)\b[.,]?\s*"""), "\n")
            .replace(Regex("""\s*\b(?i:new bullet|bullet point)\b[.,]?\s*"""), "\n- ")
        return s.trim(' ')
    }

    /**
     * Joins [segment] onto the text before the cursor: spacing and capitalizing a new sentence.
     * No period at pauses — speakers pause mid-thought; [finish] closes the last sentence.
     */
    fun join(before: String, segment: String): String {
        if (segment.isBlank()) return ""
        var s = segment
        val trimmedBefore = before.trimEnd(' ')
        val newSentence = trimmedBefore.isEmpty() || trimmedBefore.last() in ".?!\n" || trimmedBefore.endsWith("- ")
        if (newSentence) {
            val i = s.indexOfFirst { it.isLetter() }
            if (i >= 0) s = s.substring(0, i) + s[i].uppercaseChar() + s.substring(i + 1)
        }
        val needsSpace = before.isNotEmpty() && !before.last().isWhitespace() && !s.startsWith("\n")
        return (if (needsSpace) " " else "") + s
    }

    /** Period to add when dictation stops, if the text before the cursor ends mid-sentence. */
    fun finish(before: String): String {
        val last = before.trimEnd(' ').lastOrNull() ?: return ""
        return if (last.isLetterOrDigit() || last == ')' || last == '"' || last == '”') "." else ""
    }
}
