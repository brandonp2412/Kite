package chat.schildi.revenge.push

import chat.schildi.revenge.push.PushRegistrationPolicy.DISTRIBUTOR_REFRESH_INTERVAL_MS
import chat.schildi.revenge.push.PushRegistrationPolicy.UNHEALTHY_ALERT_AFTER_MS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Each test replays one way Kite notifications have stopped before. */
class PushRegistrationPolicyTest {
    private val me = "@me:example.org"
    private val now = 10 * DISTRIBUTOR_REFRESH_INTERVAL_MS
    private val saved = LocalPushRegistration(me, "instance-a", "https://gw/new")
    private val freshRefresh = mapOf("instance-a" to now - 1_000L)

    private fun plan(
        local: List<LocalPushRegistration> = listOf(saved),
        server: Map<String, List<ServerPusher>>,
        refreshed: Map<String, Long> = freshRefresh,
    ) = PushRegistrationPolicy.planRepairs(setOf(me), local, server, refreshed, now)

    @Test fun healthyStateNeedsNoRepair() {
        assertEquals(emptyList(), plan(server = mapOf(me to listOf(ServerPusher("https://gw/new", "instance-a")))))
    }

    // Oct 2026 (784161b4, 0b7e5c64): the homeserver dropped the pusher, Kite still had its row.
    @Test fun homeserverDroppedPusherIsSetAgain() {
        val server = mapOf(me to emptyList<ServerPusher>())
        assertEquals(listOf(PushRepair.SetServerPusher(me, "instance-a", "https://gw/new")), plan(server = server))
        assertEquals(setOf(me), PushRegistrationPolicy.unhealthySessions(setOf(me), listOf(saved), server))
    }

    // Dec 2026 (d146b071): the FCM token changed but the homeserver still pushed the old one.
    @Test fun pusherOnStaleEndpointIsReplaced() {
        val server = mapOf(me to listOf(ServerPusher("https://gw/old", "instance-a")))
        assertEquals(listOf(PushRepair.SetServerPusher(me, "instance-a", "https://gw/new")), plan(server = server))
    }

    @Test fun distributorTokenIsRefreshedDailyNotOnEveryStart() {
        val server = mapOf(me to listOf(ServerPusher("https://gw/new", "instance-a")))
        assertEquals(emptyList(), plan(server = server))
        val stale = mapOf("instance-a" to now - DISTRIBUTOR_REFRESH_INTERVAL_MS)
        assertEquals(listOf(PushRepair.RequestEndpoint(me, "instance-a")), plan(server = server, refreshed = stale))
    }

    // 14 Dec 2026: one failed token refresh deleted the saved registration.
    @Test fun failedRegistrationKeepsSavedRegistration() {
        assertFalse(PushRegistrationPolicy.deleteOnRegistrationFailed())
    }

    @Test fun pushForLostRegistrationIsAdopted() {
        assertEquals(me, PushRegistrationPolicy.accountForOrphanedInstance("instance-a", listOf(me), emptyList()))
    }

    @Test fun lostRegistrationIsNotGuessedBetweenAccounts() {
        val other = "@other:example.org"
        assertNull(PushRegistrationPolicy.accountForOrphanedInstance("instance-x", listOf(me, other), emptyList()))
    }

    @Test fun missingRegistrationIsCreated() {
        assertEquals(listOf(PushRepair.CreateRegistration(me)), plan(local = emptyList(), server = emptyMap()))
    }

    @Test fun unreadableServerStateIsReassertedButNotAlerted() {
        assertEquals(listOf(PushRepair.SetServerPusher(me, "instance-a", "https://gw/new")), plan(server = emptyMap()))
        assertEquals(emptySet(), PushRegistrationPolicy.unhealthySessions(setOf(me), listOf(saved), emptyMap()))
    }

    @Test fun alertsOnlyAfterRepairsKeepFailing() {
        assertFalse(PushRegistrationPolicy.shouldAlert(null, now))
        assertFalse(PushRegistrationPolicy.shouldAlert(now - UNHEALTHY_ALERT_AFTER_MS + 1, now))
        assertTrue(PushRegistrationPolicy.shouldAlert(now - UNHEALTHY_ALERT_AFTER_MS, now))
    }
}
