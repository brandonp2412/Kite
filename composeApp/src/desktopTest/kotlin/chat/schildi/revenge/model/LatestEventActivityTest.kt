package chat.schildi.revenge.model

import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.roomlist.LatestEventValue
import io.element.android.libraries.matrix.api.roomlist.activityTimestamp
import io.element.android.libraries.matrix.api.timeline.item.event.EventContent
import io.element.android.libraries.matrix.api.timeline.item.event.MembershipChange
import io.element.android.libraries.matrix.api.timeline.item.event.ProfileDetails
import io.element.android.libraries.matrix.api.timeline.item.event.LegacyCallInviteContent
import io.element.android.libraries.matrix.api.timeline.item.event.RoomMembershipContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LatestEventActivityTest {
    private val user = UserId("@me:example.org")

    private fun remote(content: EventContent) = LatestEventValue.Remote(
        timestamp = 100L,
        content = content,
        senderId = user,
        senderProfile = ProfileDetails.Pending,
        isOwn = true,
    )

    private fun membership(change: MembershipChange) =
        remote(RoomMembershipContent(user, "Me", change, null))

    @Test
    fun acceptedInvitationIsNotConversationActivity() {
        assertNull(membership(MembershipChange.INVITATION_ACCEPTED).activityTimestamp)
    }

    @Test
    fun otherEventsKeepTheirTimestamp() {
        assertEquals(100L, membership(MembershipChange.JOINED).activityTimestamp)
        assertEquals(100L, remote(LegacyCallInviteContent).activityTimestamp)
        assertEquals(
            100L,
            LatestEventValue.RoomInvite(100L, user, ProfileDetails.Pending).activityTimestamp,
        )
        assertNull(LatestEventValue.None.activityTimestamp)
    }
}
