package com.robigan.TheRealDex.domain

data class ParsedCard(
    val name: String,
    val role: String?,
    val company: String?,
    /** Every email address on the card, in reading order. */
    val emails: List<String>,
    /** Every phone number on the card, in reading order. */
    val phones: List<String>,
)

/** Turns OCR'd business-card lines into contact fields (FR-026). Heuristic: first name-like line is the person. */
object BusinessCardParser {
    private val email = Regex("[\\w.+\\-]+@[\\w\\-]+(?:\\.[\\w\\-]+)+")
    private val phone = Regex("\\+?[\\d][\\d ()\\-.]{6,}\\d")
    private val url = Regex("(?i)(?:https?://|www\\.)\\S+|\\S+\\.(?:com|io|co|org|net|dev|app)(?:/\\S*)?")
    private val roleWords = Regex(
        "(?i)\\b(ceo|cto|cfo|coo|founder|co-founder|director|manager|head|lead|engineer|designer|partner|president|" +
                "vice|vp|officer|consultant|analyst|associate|developer|architect|principal|chief|owner|specialist|advisor)\\b"
    )
    private val companyWords =
        Regex("(?i)\\b(inc|ltd|llc|gmbh|ag|sa|plc|corp|co\\.|company|group|labs|ventures|studio|partners)\\b")

    fun parse(lines: List<String>): ParsedCard {
        val clean = lines.map { it.trim() }.filter { it.isNotEmpty() }
        val foundEmails = clean.flatMap { l -> email.findAll(l).map { it.value } }.distinctBy { it.lowercase() }
        val foundPhones = clean.flatMap { l -> phone.findAll(l).map { it.value } }
            .filter { it.count(Char::isDigit) >= 7 }
            .distinctBy { p -> p.filter(Char::isDigit) }
        val text = clean.filterNot { email.containsMatchIn(it) || phone.containsMatchIn(it) || url.containsMatchIn(it) }

        val role = text.firstOrNull { roleWords.containsMatchIn(it) }
        val name = text.firstOrNull { it != role && looksLikeName(it) } ?: text.firstOrNull { it != role } ?: ""
        val company = text.firstOrNull { it != role && it != name && companyWords.containsMatchIn(it) }
            ?: foundEmails.firstOrNull()?.substringAfter('@')?.substringBefore('.')
                ?.takeIf { it !in setOf("gmail", "outlook", "hotmail", "icloud", "yahoo", "proton", "me") }
                ?.replaceFirstChar { it.uppercase() }
            ?: text.firstOrNull { it != role && it != name }
        return ParsedCard(name, role, company, foundEmails, foundPhones)
    }

    private fun looksLikeName(line: String): Boolean {
        val words = line.split(' ').filter { it.isNotBlank() }
        return words.size in 2..4 && words.all { w ->
            w.first().isUpperCase() && w.all { it.isLetter() || it == '-' || it == '\'' || it == '.' }
        } &&
                !roleWords.containsMatchIn(line) && !companyWords.containsMatchIn(line)
    }
}
