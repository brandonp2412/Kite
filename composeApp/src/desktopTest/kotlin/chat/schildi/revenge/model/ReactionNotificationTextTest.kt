package chat.schildi.revenge.model

import chat.schildi.revenge.plaintext.NotificationEventTextFormat
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.notification.NotificationContent
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class ReactionNotificationTextTest {
    private fun text(reaction: String?) = runBlocking {
        NotificationEventTextFormat.notificationToText(
            content = NotificationContent.MessageLike.ReactionContent("\$event", reaction),
            senderId = UserId("@nathan:example.org"),
            senderName = "Nathan",
            roomDisplayName = "Nathan",
            isDirect = true,
        )
    }

    @Test
    fun notificationShowsTheReaction() {
        assertContains(text("🫶"), "🫶")
    }

    @Test
    fun unknownReactionFallsBackToGenericText() {
        val fallback = text(null)
        assertFalse(fallback.isBlank())
        assertFalse("null" in fallback)
    }
}
