package app.knownobject.mdwriter

import android.graphics.Typeface
import android.text.Editable
import android.text.Spannable
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.widget.EditText
import androidx.core.graphics.ColorUtils

class MarkdownTextWatcher(private val editText: EditText) : TextWatcher {

    /**
     * Tagged subclass so we can remove only the spans we set — never system-owned spans
     * like autocomplete highlights or selection markers.
     */
    private class SyntaxDimSpan(color: Int) : ForegroundColorSpan(color)

    private var isFormatting = false
    private var insertStart = 0
    private var insertedText = ""
    private var capitalizeNext = false
    private var capitalizeAtPos = -1

    override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}

    override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
        if (!isFormatting) {
            insertStart = start
            insertedText = s.subSequence(start, start + count).toString()
        }
    }

    override fun afterTextChanged(s: Editable) {
        if (isFormatting) return
        isFormatting = true
        try {
            val isNewline = insertedText == "\n"
            val isSpace = insertedText == " "

            // Sentence case: capitalize the first letter of a new line.
            // Skip if the user is typing a space (they may be finishing "1 " → "1. ").
            if (capitalizeNext && !isNewline && !isSpace &&
                insertedText.length == 1 && insertStart == capitalizeAtPos
            ) {
                val c = insertedText[0]
                if (c.isLetter() && c.isLowerCase()) {
                    s.replace(insertStart, insertStart + 1, c.uppercaseChar().toString())
                }
            }
            capitalizeNext = false

            when {
                isNewline -> handleNewline(s, insertStart)
                isSpace   -> handleSpaceAtLineStart(s, insertStart)
            }

            applyMarkdownSpans(s)
        } finally {
            isFormatting = false
        }
    }

    // ── Newline handling ────────────────────────────────────────────────────────

    private fun handleNewline(s: Editable, newlinePos: Int) {
        val prevLineStart = if (newlinePos == 0) 0
            else s.lastIndexOf('\n', newlinePos - 1).let { if (it < 0) 0 else it + 1 }
        val prevLine = s.substring(prevLineStart, newlinePos)

        // Unordered list: "- <content>"
        val ulMatch = Regex("^- (.*)").find(prevLine)
        if (ulMatch != null) {
            if (ulMatch.groupValues[1].isBlank()) {
                s.delete(prevLineStart, newlinePos + 1)   // exit list
            } else {
                s.insert(newlinePos + 1, "- ")
                capitalizeNext = true
                capitalizeAtPos = newlinePos + 1 + 2
            }
            return
        }

        // Ordered list: "N. <content>"
        val olMatch = Regex("^(\\d+)\\. (.*)").find(prevLine)
        if (olMatch != null) {
            val number = olMatch.groupValues[1].toInt()
            if (olMatch.groupValues[2].isBlank()) {
                s.delete(prevLineStart, newlinePos + 1)   // exit list
            } else {
                val prefix = "${number + 1}. "
                s.insert(newlinePos + 1, prefix)
                capitalizeNext = true
                capitalizeAtPos = newlinePos + 1 + prefix.length
            }
            return
        }

        // Heading or body line → sentence-case the first char of the new line
        capitalizeNext = true
        capitalizeAtPos = newlinePos + 1
    }

    // ── Space handling ──────────────────────────────────────────────────────────

    /**
     * When the user types "1 " (or any digits + space) at the very start of a line,
     * expand it to "1. " automatically — matching ordered-list syntax.
     */
    private fun handleSpaceAtLineStart(s: Editable, spacePos: Int) {
        val lineStart = if (spacePos == 0) 0
            else s.lastIndexOf('\n', spacePos - 1).let { if (it < 0) 0 else it + 1 }
        val beforeSpace = s.substring(lineStart, spacePos)
        if (Regex("^\\d+$").matches(beforeSpace)) {
            s.replace(spacePos, spacePos + 1, ". ")   // "1 " → "1. "
        }
    }

    // ── Span application ────────────────────────────────────────────────────────

    private fun applyMarkdownSpans(s: Editable) {
        s.getSpans(0, s.length, StyleSpan::class.java).forEach { s.removeSpan(it) }
        s.getSpans(0, s.length, RelativeSizeSpan::class.java).forEach { s.removeSpan(it) }
        s.getSpans(0, s.length, SyntaxDimSpan::class.java).forEach { s.removeSpan(it) }

        // 80% alpha of the current text colour — adapts to light/dark mode automatically
        val dimColor = ColorUtils.setAlphaComponent(editText.currentTextColor, 204)

        val text = s.toString()
        var lineStart = 0
        for (line in text.split('\n')) {
            val lineEnd = lineStart + line.length
            applyLineSpans(s, line, lineStart, lineEnd, dimColor)
            lineStart = lineEnd + 1
        }
    }

    private fun applyLineSpans(
        s: Editable, line: String, lineStart: Int, lineEnd: Int, dimColor: Int
    ) {
        if (lineEnd <= lineStart) return

        // ── Headings ── bold + size for whole line, dim only the "# " prefix
        val headingMatch = Regex("^(#{1,3}) ").find(line)
        if (headingMatch != null) {
            val level = headingMatch.groupValues[1].length
            val size = when (level) { 1 -> 1.5f; 2 -> 1.3f; else -> 1.15f }
            s.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            s.setSpan(RelativeSizeSpan(size), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            // Dim "###… " (level hashes + one space)
            s.setSpan(SyntaxDimSpan(dimColor), lineStart, lineStart + level + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            return   // headings don't get inline formatting
        }

        // ── Bold: **text** ── bold the whole match, dim the "**" delimiters
        Regex("""\*\*[^*\n]+\*\*""").findAll(line).forEach { match ->
            val start = lineStart + match.range.first
            val end   = lineStart + match.range.last + 1
            s.setSpan(StyleSpan(Typeface.BOLD), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            s.setSpan(SyntaxDimSpan(dimColor), start,     start + 2, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            s.setSpan(SyntaxDimSpan(dimColor), end - 2,   end,       Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        // ── Italic: *text* (not **) ── italic the whole match, dim the "*" delimiters
        Regex("""(?<!\*)\*(?!\*)[^*\n]+\*(?!\*)""").findAll(line).forEach { match ->
            val start = lineStart + match.range.first
            val end   = lineStart + match.range.last + 1
            s.setSpan(StyleSpan(Typeface.ITALIC), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            s.setSpan(SyntaxDimSpan(dimColor), start,   start + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            s.setSpan(SyntaxDimSpan(dimColor), end - 1, end,       Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        // ── Unordered list ── dim "- " prefix only
        if (line.startsWith("- ")) {
            s.setSpan(SyntaxDimSpan(dimColor), lineStart, lineStart + 2, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        // ── Ordered list ── dim "N. " prefix only
        val olPrefixMatch = Regex("^(\\d+\\. )").find(line)
        if (olPrefixMatch != null) {
            val prefixLen = olPrefixMatch.groupValues[1].length
            s.setSpan(SyntaxDimSpan(dimColor), lineStart, lineStart + prefixLen, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}
