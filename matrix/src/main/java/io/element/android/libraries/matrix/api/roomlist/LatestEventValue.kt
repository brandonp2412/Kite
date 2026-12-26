/*
 * Copyright (c) 2025 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.matrix.api.roomlist

import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.timeline.item.event.EventContent
import io.element.android.libraries.matrix.api.timeline.item.event.MembershipChange
import io.element.android.libraries.matrix.api.timeline.item.event.ProfileDetails
import io.element.android.libraries.matrix.api.timeline.item.event.RoomMembershipContent

sealed interface LatestEventValue {
    data object None : LatestEventValue
    data class Remote(
        val timestamp: Long,
        val content: EventContent,
        val senderId: UserId,
        val senderProfile: ProfileDetails,
        val isOwn: Boolean,
    ) : LatestEventValue

    data class Local(
        val timestamp: Long,
        val content: EventContent,
        val senderId: UserId,
        val senderProfile: ProfileDetails,
        val isSending: Boolean,
    ) : LatestEventValue

    data class RoomInvite(
        val timestamp: Long,
        val inviterId: UserId?,
        val invitedProfile: ProfileDetails,
    ) : LatestEventValue
}

/**
 * When the conversation itself was last active, for ranking the inbox.
 *
 * Kite: null when the newest event is only an accepted invitation. Bridges create empty rooms for
 * old chats and accept the invitation on the user's behalf, which would otherwise move years-old
 * chats to the top of the inbox.
 */
val LatestEventValue.activityTimestamp: Long?
    get() = when (this) {
        is LatestEventValue.None -> null
        is LatestEventValue.Local -> timestamp
        is LatestEventValue.Remote -> timestamp.takeUnless {
            (content as? RoomMembershipContent)?.change == MembershipChange.INVITATION_ACCEPTED
        }
        is LatestEventValue.RoomInvite -> timestamp
    }
