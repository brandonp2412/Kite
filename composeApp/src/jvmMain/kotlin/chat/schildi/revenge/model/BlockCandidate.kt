package chat.schildi.revenge.model

import io.element.android.libraries.matrix.api.core.UserId

data class BlockCandidate(
    val userId: UserId,
    val displayName: String,
    val avatarUrl: String?,
    val isBlocked: Boolean,
)

/** People in a room who can be blocked: everyone active except ourselves and bridge/service bots. */
internal fun <T> selectBlockCandidates(
    members: List<T>,
    ownUserId: UserId,
    blockedUserIds: Collection<UserId>,
    userId: (T) -> UserId,
    displayName: (T) -> String,
    avatarUrl: (T) -> String?,
    isActive: (T) -> Boolean,
    isServiceMember: (T) -> Boolean,
): List<BlockCandidate> {
    val blocked = blockedUserIds.toSet()
    return members
        .filter { isActive(it) && !isServiceMember(it) && userId(it) != ownUserId }
        .map { BlockCandidate(userId(it), displayName(it), avatarUrl(it), userId(it) in blocked) }
        .sortedWith(compareBy({ it.displayName.lowercase() }, { it.userId.value }))
}
