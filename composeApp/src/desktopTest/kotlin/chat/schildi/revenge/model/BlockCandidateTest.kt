package chat.schildi.revenge.model

import io.element.android.libraries.matrix.api.core.UserId
import kotlin.test.Test
import kotlin.test.assertEquals

class BlockCandidateTest {
    private data class Member(
        val id: String,
        val name: String,
        val active: Boolean = true,
        val service: Boolean = false,
    )

    private fun select(members: List<Member>, blocked: List<String> = emptyList()) = selectBlockCandidates(
        members = members,
        ownUserId = UserId("@me:example.org"),
        blockedUserIds = blocked.map(::UserId),
        userId = { UserId(it.id) },
        displayName = { it.name },
        avatarUrl = { null },
        isActive = { it.active },
        isServiceMember = { it.service },
    )

    @Test
    fun excludesSelfBotsAndPeopleWhoLeft() {
        val result = select(
            listOf(
                Member("@me:example.org", "Me"),
                Member("@bot:example.org", "Bridge bot", service = true),
                Member("@gone:example.org", "Gone", active = false),
                Member("@alice:example.org", "Alice"),
            )
        )
        assertEquals(listOf("@alice:example.org"), result.map { it.userId.value })
    }

    @Test
    fun sortsByNameAndMarksBlockedPeople() {
        val result = select(
            listOf(Member("@b:example.org", "bob"), Member("@a:example.org", "Alice")),
            blocked = listOf("@b:example.org"),
        )
        assertEquals(listOf("Alice" to false, "bob" to true), result.map { it.displayName to it.isBlocked })
    }
}
