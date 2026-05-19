package app.knownobject.mdwriter

import android.graphics.Typeface
import android.text.Editable
import android.text.Spannable
import android.text.TextWatcher
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.widget.EditText

class MarkdownTextWatcher(private val editText: EditText) : TextWatcher {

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

            if (capitalizeNext && !isNewline && insertedText.length == 1 && insertStart == capitalizeAtPos) {
                val c = insertedText[0]
                if (c.isLetter() && c.isLowerCase()) {
                    s.replace(insertStart, insertStart + 1, c.uppercaseChar().toString())
                }
            }
            capitalizeNext = false

            if (isNewline) {
                handleNewline(s, insertStart)
            }

            applyMarkdownSpans(s)
        } finally {
            isFormatting = false
        }
    }

    private fun handleNewline(s: Editable, newlinePos: Int) {
        val prevLineStart = if (newlinePos == 0) 0
            else s.lastIndexOf('\n', newlinePos - 1).let { if (it < 0) 0 else it + 1 }
        val prevLine = s.substring(prevLineStart, newlinePos)

        // Unordered list: "- <content>"
        val ulMatch = Regex("^- (.*)").find(prevLine)
        if (ulMatch != null) {
            if (ulMatch.groupValues[1].isBlank()) {
                // Empty item — exit the list
                s.delete(prevLineStart, newlinePos + 1)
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
                s.delete(prevLineStart, newlinePos + 1)
            } else {
                val prefix = "${number + 1}. "
                s.insert(newlinePos + 1, prefix)
                capitalizeNext = true
                capitalizeAtPos = newlinePos + 1 + prefix.length
            }
            return
        }

        // Heading or normal body — sentence case first char of new line
        capitalizeNext = true
        capitalizeAtPos = newlinePos + 1
    }

    private fun applyMarkdownSpans(s: Editable) {
        s.getSpans(0, s.length, StyleSpan::class.java).forEach { s.removeSpan(it) }
        s.getSpans(0, s.length, RelativeSizeSpan::class.java).forEach { s.removeSpan(it) }

        val text = s.toString()
        var lineStart = 0
        for (line in text.split('\n')) {
            val lineEnd = lineStart + line.length
            applyLineSpans(s, line, lineStart, lineEnd)
            lineStart = lineEnd + 1
        }
    }

    private fun applyLineSpans(s: Editable, line: String, lineStart: Int, lineEnd: Int) {
        if (lineEnd <= lineStart) return

        // Heading: triggered as soon as the user types "# ", "## ", or "### "
        val headingMatch = Regex("^(#{1,3}) ").find(line)
        if (headingMatch != null) {
            val level = headingMatch.groupValues[1].length
            val size = when (level) { 1 -> 1.5f; 2 -> 1.3f; else -> 1.15f }
            s.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            s.setSpan(RelativeSizeSpan(size), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            return
        }

        // Bold: **text** — applied before italic to avoid overlap confusion
        Regex("""\*\*[^*\n]+\*\*""").findAll(line).forEach { match ->
            val start = lineStart + match.range.first
            val end = lineStart + match.range.last + 1
            s.setSpan(StyleSpan(Typeface.BOLD), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        // Italic: *text* but not **text** (lookbehind/lookahead prevent matching inside **)
        Regex("""(?<!\*)\*(?!\*)[^*\n]+\*(?!\*)""").findAll(line).forEach { match ->
            val start = lineStart + match.range.first
            val end = lineStart + match.range.last + 1
            s.setSpan(StyleSpan(Typeface.ITALIC), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}
