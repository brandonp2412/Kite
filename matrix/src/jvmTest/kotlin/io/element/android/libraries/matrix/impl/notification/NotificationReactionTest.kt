package io.element.android.libraries.matrix.impl.notification

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NotificationReactionTest {
    private fun reaction(key: String, extra: String = "") = reactionFromRawEvent(
        """{"type":"m.reaction","content":{"m.relates_to":{"rel_type":"m.annotation","event_id":"${'$'}a","key":"$key"}$extra}}""",
    )

    @Test
    fun emojiIsReturnedAsSent() {
        assertEquals("🫶", reaction("🫶"))
        assertEquals("❤️", reaction("❤️"))
        assertEquals("👩‍👩‍👧‍👦", reaction("👩‍👩‍👧‍👦"))
    }

    @Test
    fun customImageUsesItsShortcodeInsteadOfTheLink() {
        val link = "mxc://example.org/abc"
        assertEquals(":party:", reaction(link, ""","com.beeper.reaction.shortcode":":party:""""))
        assertEquals(":party:", reaction(link, ""","shortcode":"party""""))
        assertNull(reaction(link))
    }

    @Test
    fun unusableEventsHaveNoReaction() {
        assertNull(reaction(" "))
        assertNull(reaction("a".repeat(65)))
        assertNull(reactionFromRawEvent("""{"content":{}}"""))
        assertNull(reactionFromRawEvent("not json"))
    }
}
