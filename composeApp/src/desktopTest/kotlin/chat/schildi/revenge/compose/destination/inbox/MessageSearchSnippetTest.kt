package chat.schildi.revenge.compose.destination.inbox

import chat.schildi.revenge.model.toMessageSearchTerm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MessageSearchSnippetTest {
    private fun matched(text: String, query: String) = messageSearchSnippet(text, query).let { snippet ->
        snippet.matches.map { snippet.text.substring(it) }
    }

    @Test
    fun highlightsWordStartsRegardlessOfCase() {
        assertEquals(listOf("Hel", "hel"), matched("Hello, a helper but not a shell", "hel"))
        assertEquals(listOf("tea", "two"), matched("tea at two", "TWO tea"))
    }

    @Test
    fun treatsQuerySyntaxAsText() {
        assertEquals(listOf("don", "t"), matched("I don't", "don't"))
        assertEquals(emptyList(), matched("anything", ".*"))
    }

    @Test
    fun startsLongMessagesNearTheMatch() {
        val snippet = messageSearchSnippet("one two three four five six seven eight nine ten needle end", "needle")
        assertTrue(snippet.text.startsWith("…"))
        assertTrue(snippet.text.endsWith("ten needle end"))
        assertTrue(snippet.text.length < 40)
        assertEquals(listOf("needle"), snippet.matches.map { snippet.text.substring(it) })
    }

    @Test
    fun keepsShortMessagesWhole() {
        assertEquals("a needle", messageSearchSnippet("a needle", "needle").text)
        assertEquals("no match here", messageSearchSnippet("no match here", "needle").text)
    }

    @Test
    fun veryShortTermsDoNotSearchMessages() {
        assertNull(null.toMessageSearchTerm())
        assertNull(" a ".toMessageSearchTerm())
        assertEquals("ab", " ab ".toMessageSearchTerm())
    }
}
