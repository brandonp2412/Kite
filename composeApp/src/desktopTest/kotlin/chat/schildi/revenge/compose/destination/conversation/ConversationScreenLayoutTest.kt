package chat.schildi.revenge.compose.destination.conversation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConversationScreenLayoutTest {
    @Test
    fun notifiedEventKeepsTheSameTimelineSlotAfterSdkReconciliation() {
        assertEquals("matrix-event:\$event", notificationTimelineKey("\$event"))
        assertEquals(notificationTimelineKey("\$event"), notificationTimelineKey("\$event"))
        assertFalse(notificationTimelineKey("\$event") == notificationTimelineKey("\$other"))
    }

    @Test
    fun senderDetailsShowOnlyFromThreeMembers() {
        listOf(null, 1L, 2L).forEach { assertFalse(shouldShowTimelineSenderDetails(it), "members=$it") }
        listOf(3L, 24L).forEach { assertTrue(shouldShowTimelineSenderDetails(it), "members=$it") }
    }

    @Test
    fun attachmentHandoffDoesNotTweenTimelineItems() {
        assertFalse(shouldAnimateTimelinePlacement(false, false, attachmentTransitioning = true))
        assertTrue(shouldAnimateTimelinePlacement(false, false, attachmentTransitioning = false))
    }

    @Test
    fun keyboardInsetTransitionDoesNotTweenTimelineItems() {
        assertFalse(shouldAnimateTimelinePlacement(hasNotificationPreview = false, imeTransitioning = true))
        assertFalse(shouldAnimateTimelinePlacement(hasNotificationPreview = true, imeTransitioning = false))
        assertTrue(shouldAnimateTimelinePlacement(hasNotificationPreview = false, imeTransitioning = false))
    }
}
