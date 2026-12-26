package chat.schildi.revenge.compose.destination.inbox

/** Text kept before the first match, so that the match stays visible in a short row. */
private const val SNIPPET_LEAD = 24

internal data class MessageSearchSnippet(val text: String, val matches: List<IntRange>)

/**
 * Shortens [text] to start near its first match of [query], and finds what to highlight. Like the
 * search itself, this matches the start of words regardless of case.
 */
internal fun messageSearchSnippet(text: String, query: String): MessageSearchSnippet {
    val words = query.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return MessageSearchSnippet(text, emptyList())
    val pattern = Regex(
        words.sortedByDescending { it.length }.joinToString("|", "(?<![\\p{L}\\p{N}])(?:", ")") { Regex.escape(it) },
        RegexOption.IGNORE_CASE,
    )
    val firstMatch = pattern.find(text)?.range?.first ?: return MessageSearchSnippet(text, emptyList())
    val snippet = if (firstMatch <= SNIPPET_LEAD) {
        text
    } else {
        // Prefer starting at a word over cutting one in half.
        val earliest = firstMatch - SNIPPET_LEAD
        val wordStart = text.indexOf(' ', earliest).takeIf { it in earliest until firstMatch }?.plus(1)
        "…" + text.substring(wordStart ?: firstMatch)
    }
    return MessageSearchSnippet(snippet, pattern.findAll(snippet).map { it.range }.toList())
}
