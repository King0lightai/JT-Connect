package com.connectcompanion.app.ocr

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Reads the text out of a photo (a presenter slide, a handout, a business card) on-device with ML Kit.
 * Nothing is uploaded and the image isn't kept.
 */
object TextScanner {
    suspend fun read(context: Context, uri: Uri): String {
        val image = InputImage.fromFilePath(context, uri) // applies EXIF rotation
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val result = suspendCancellableCoroutine { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { cont.resume(it) }
                    .addOnFailureListener { cont.resumeWithException(it) }
            }
            // Top-to-bottom, then left-to-right, so slide columns read in order.
            val blocks = result.textBlocks
                .sortedWith(compareBy({ it.boundingBox?.top ?: 0 }, { it.boundingBox?.left ?: 0 }))
                .map { block -> block.lines.map { it.text } }
            return format(blocks)
        } finally {
            recognizer.close()
        }
    }

    /** Lines inside a block keep their breaks (slide bullets); blocks are separated by a blank line. */
    fun format(blocks: List<List<String>>): String =
        blocks.map { lines -> lines.map { it.replace(Regex("\\s+"), " ").trim() }.filter { it.isNotEmpty() } }
            .filter { it.isNotEmpty() }
            .joinToString("\n\n") { it.joinToString("\n") }
            .trim()

    /** Places [scanned] at [cursor] in [text] with clean paragraph breaks. Returns new text and new cursor. */
    fun insert(text: String, cursor: Int, scanned: String): Pair<String, Int> {
        val pos = cursor.coerceIn(0, text.length)
        val before = text.substring(0, pos)
        val after = text.substring(pos)
        val prefix = when {
            before.isEmpty() || before.endsWith("\n\n") -> ""
            before.endsWith("\n") -> "\n"
            else -> "\n\n"
        }
        val suffix = when {
            after.isEmpty() || after.startsWith("\n\n") -> ""
            after.startsWith("\n") -> "\n"
            else -> "\n\n"
        }
        val inserted = prefix + scanned + suffix
        return (before + inserted + after) to (pos + prefix.length + scanned.length)
    }
}
