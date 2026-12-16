package com.example.service

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class LocalCommandResult {
    data class ReplyOnly(val reply: String) : LocalCommandResult()
    data class StartTimer(val minutes: Double, val reply: String) : LocalCommandResult()
    data class ScheduleReminder(
        val reminderText: String,
        val delayMinutes: Double,
        val reply: String,
    ) : LocalCommandResult()
    data class SaveNote(val noteText: String, val reply: String) : LocalCommandResult()
    data class OpenNotes(val reply: String) : LocalCommandResult()
    data class OpenWebsite(val url: String, val siteLabel: String, val reply: String) : LocalCommandResult()
    data object NotHandled : LocalCommandResult()
}

// Evaluates local voice/text commands before falling back to Gemini API
object LocalCommandProcessor {

    private val timeRegex = Regex("""\b(time kya hai|what time is it|abhi time|kitne baje)\b""", RegexOption.IGNORE_CASE)
    private val dateRegex = Regex("""\b(date kya hai|aaj ki date|what is the date|today'?s date)\b""", RegexOption.IGNORE_CASE)

    private val timerRegexPrimary = Regex(
        """(?:set\s+)?(?:a\s+)?timer\s+(?:for\s+|of\s+)?(\d+(?:\.\d+)?)\s*(?:minute|minutes|min|mins|m)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val timerRegexAlt = Regex(
        """(\d+(?:\.\d+)?)\s*(?:minute|minutes|min|mins)\s*(?:ka\s+)?timer\b""",
        RegexOption.IGNORE_CASE,
    )

    private val reminderRegexPrimary = Regex(
        """^yaad\s+dilao\s+(.+?)\s+(\d+(?:\.\d+)?)\s*(?:minute|minutes|min|mins)\s*(?:baad|ke\s+baad)?$""",
        RegexOption.IGNORE_CASE,
    )
    private val reminderRegexAlt = Regex(
        """^(\d+(?:\.\d+)?)\s*(?:minute|minutes|min|mins)\s*(?:baad|ke\s+baad)\s+yaad\s+dilao\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )

    private val noteWriteRegex = Regex("""^note\s+likho[:\s]+(.+)$""", RegexOption.IGNORE_CASE)
    private val notesShowRegex = Regex("""^(?:mere\s+)?notes\s+dikhao$|^show\s+notes$""", RegexOption.IGNORE_CASE)

    private val openSiteRegex = Regex("""^(.+?)\s+kholo$""", RegexOption.IGNORE_CASE)

    private val knownSites = mapOf(
        "youtube" to "https://www.youtube.com",
        "google" to "https://www.google.com",
        "gmail" to "https://mail.google.com",
        "instagram" to "https://www.instagram.com",
        "facebook" to "https://www.facebook.com",
        "whatsapp" to "https://web.whatsapp.com",
        "twitter" to "https://x.com",
        "x" to "https://x.com",
        "github" to "https://github.com",
        "wikipedia" to "https://en.wikipedia.org",
        "maps" to "https://maps.google.com",
        "amazon" to "https://www.amazon.in",
        "flipkart" to "https://www.flipkart.com",
        "netflix" to "https://www.netflix.com",
        "spotify" to "https://open.spotify.com",
        "linkedin" to "https://www.linkedin.com",
        "reddit" to "https://www.reddit.com",
    )

    fun process(rawInput: String): LocalCommandResult {
        val input = rawInput.trim().replace(Regex("\\s+"), " ")
        if (input.isEmpty()) return LocalCommandResult.NotHandled

        // 1. Time command
        if (timeRegex.containsMatchIn(input)) {
            val formatted = SimpleDateFormat("h:mm a", Locale.US).format(Date())
            return LocalCommandResult.ReplyOnly("Abhi $formatted ho rahe hain.")
        }

        // 2. Date command
        if (dateRegex.containsMatchIn(input)) {
            val formatted = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.US).format(Date())
            return LocalCommandResult.ReplyOnly("Aaj $formatted hai.")
        }

        // 3. Timer command
        val timerMatch = timerRegexPrimary.find(input) ?: timerRegexAlt.find(input)
        if (timerMatch != null) {
            val minutes = timerMatch.groupValues[1].toDoubleOrNull()
            if (minutes != null && minutes > 0.0 && minutes <= 1440.0) {
                val label = formatDurationLabel(minutes)
                return LocalCommandResult.StartTimer(
                    minutes = minutes,
                    reply = "Theek hai, $label ka timer shuru kar diya hai.",
                )
            }
        }

        // 4. Reminder command
        reminderRegexPrimary.find(input)?.let { match ->
            val text = match.groupValues[1].trim()
            val minutes = match.groupValues[2].toDoubleOrNull()
            if (text.isNotEmpty() && minutes != null && minutes > 0.0 && minutes <= 1440.0) {
                val label = formatDurationLabel(minutes)
                return LocalCommandResult.ScheduleReminder(
                    reminderText = text,
                    delayMinutes = minutes,
                    reply = "Done! Main $label baad yaad dila dunga: $text.",
                )
            }
        }
        reminderRegexAlt.find(input)?.let { match ->
            val minutes = match.groupValues[1].toDoubleOrNull()
            val text = match.groupValues[2].trim()
            if (text.isNotEmpty() && minutes != null && minutes > 0.0 && minutes <= 1440.0) {
                val label = formatDurationLabel(minutes)
                return LocalCommandResult.ScheduleReminder(
                    reminderText = text,
                    delayMinutes = minutes,
                    reply = "Done! Main $label baad yaad dila dunga: $text.",
                )
            }
        }

        // 5. Save note command
        noteWriteRegex.find(input)?.let { match ->
            val noteText = match.groupValues[1].trim()
            if (noteText.isNotEmpty()) {
                return LocalCommandResult.SaveNote(
                    noteText = noteText,
                    reply = "Note save ho gaya: \"$noteText\"",
                )
            }
        }

        // 6. Show notes command
        if (notesShowRegex.matches(input)) {
            return LocalCommandResult.OpenNotes("Yeh rahe aapke saved notes.")
        }

        // 7. Calculator / math question
        tryEvaluateMath(input)?.let { mathReply ->
            return LocalCommandResult.ReplyOnly(mathReply)
        }

        // 8. Open website command ("[site name] kholo")
        openSiteRegex.find(input)?.let { match ->
            val rawSite = match.groupValues[1].trim().lowercase(Locale.ROOT)
            val cleanedSite = rawSite
                .removePrefix("website ")
                .removePrefix("site ")
                .trim()
            if (cleanedSite.isNotEmpty() && cleanedSite != "notes" && cleanedSite != "settings") {
                val url = resolveWebsiteUrl(cleanedSite)
                return LocalCommandResult.OpenWebsite(
                    url = url,
                    siteLabel = cleanedSite,
                    reply = "Theek hai, $cleanedSite khol raha hoon.",
                )
            }
        }

        return LocalCommandResult.NotHandled
    }

    private fun resolveWebsiteUrl(siteName: String): String {
        knownSites[siteName]?.let { return it }
        val normalized = siteName.replace(" ", "")
        return when {
            normalized.startsWith("http://") || normalized.startsWith("https://") -> normalized
            normalized.contains(".") -> "https://$normalized"
            else -> "https://www.$normalized.com"
        }
    }

    private fun formatDurationLabel(minutes: Double): String {
        return if (minutes % 1.0 == 0.0) {
            val whole = minutes.toInt()
            if (whole == 1) "1 minute" else "$whole minutes"
        } else {
            "$minutes minutes"
        }
    }

    private fun tryEvaluateMath(input: String): String? {
        val lower = input.lowercase(Locale.ROOT)
        val hasCalcPrefix = lower.startsWith("calculator") || lower.startsWith("calculate")
        val normalized = lower
            .removePrefix("calculator")
            .removePrefix("calculate")
            .replace("what is", "")
            .replace("kitna hota hai", "")
            .replace("kitna hoga", "")
            .replace("divided by", "/")
            .replace("divide by", "/")
            .replace("bhaag", "/")
            .replace("multiplied by", "*")
            .replace("multiply by", "*")
            .replace("times", "*")
            .replace("into", "*")
            .replace("guna", "*")
            .replace("plus", "+")
            .replace("jod", "+")
            .replace("minus", "-")
            .replace("ghata", "-")
            .replace(Regex("""(\d)\s*[xX×]\s*(\d)"""), "$1*$2")
            .replace("÷", "/")
            .replace("=", "")
            .replace("?", "")
            .trim()

        if (normalized.isEmpty()) return null
        val containsOperator = normalized.any { it == '+' || it == '-' || it == '*' || it == '/' }
        val validCharsOnly = normalized.all {
            it.isDigit() || it == '.' || it == '+' || it == '-' || it == '*' || it == '/' || it == '(' || it == ')' || it.isWhitespace()
        }
        if (!validCharsOnly || (!containsOperator && !hasCalcPrefix)) return null

        return try {
            val value = MathExpressionParser(normalized).parse()
            if (value.isInfinite() || value.isNaN()) {
                "Zero se divide nahi kar sakte."
            } else {
                val formatted = DecimalFormat("#.####").format(value)
                "Jawab hai $formatted."
            }
        } catch (_: ArithmeticException) {
            "Zero se divide nahi kar sakte."
        } catch (_: Exception) {
            null
        }
    }
}

private class MathExpressionParser(private val expr: String) {
    private var pos = -1
    private var ch = 0

    fun parse(): Double {
        nextChar()
        val result = parseExpression()
        if (pos < expr.length) throw IllegalArgumentException("Unexpected char: ${ch.toChar()}")
        return result
    }

    private fun nextChar() {
        pos++
        ch = if (pos < expr.length) expr[pos].code else -1
    }

    private fun eat(charToEat: Int): Boolean {
        while (ch == ' '.code) nextChar()
        if (ch == charToEat) {
            nextChar()
            return true
        }
        return false
    }

    private fun parseExpression(): Double {
        var x = parseTerm()
        while (true) {
            x = when {
                eat('+'.code) -> x + parseTerm()
                eat('-'.code) -> x - parseTerm()
                else -> return x
            }
        }
    }

    private fun parseTerm(): Double {
        var x = parseFactor()
        while (true) {
            x = when {
                eat('*'.code) -> x * parseFactor()
                eat('/'.code) -> {
                    val divisor = parseFactor()
                    if (divisor == 0.0) throw ArithmeticException("Divide by zero")
                    x / divisor
                }
                else -> return x
            }
        }
    }

    private fun parseFactor(): Double {
        if (eat('+'.code)) return parseFactor()
        if (eat('-'.code)) return -parseFactor()

        val startPos = pos
        val x: Double
        if (eat('('.code)) {
            x = parseExpression()
            if (!eat(')'.code)) throw IllegalArgumentException("Missing ')'")
        } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
            while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
            x = expr.substring(startPos, pos).toDouble()
        } else {
            throw IllegalArgumentException("Unexpected char")
        }
        return x
    }
}
