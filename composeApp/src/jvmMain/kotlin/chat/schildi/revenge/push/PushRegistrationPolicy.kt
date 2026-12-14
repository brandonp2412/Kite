package chat.schildi.revenge.push

/** What Kite has saved for one account: the UnifiedPush instance and its endpoint. */
data class LocalPushRegistration(
    val sessionId: String,
    val instance: String,
    val endpoint: String?,
)

/** A pusher the homeserver holds for this app, with the instance from its default payload. */
data class ServerPusher(
    val pushKey: String,
    val instance: String?,
)

sealed interface PushRepair {
    /** The account has no saved registration: create one and ask for an endpoint. */
    data class CreateRegistration(val sessionId: String) : PushRepair

    /** Ask the distributor for (a fresh copy of) this instance's endpoint. */
    data class RequestEndpoint(val sessionId: String, val instance: String) : PushRepair

    /** The homeserver does not push this endpoint and instance: set the pusher again. */
    data class SetServerPusher(val sessionId: String, val instance: String, val endpoint: String) : PushRepair
}

/**
 * The rules that keep Kite's three copies of push state in step: Kite's own saved
 * registration, the UnifiedPush distributor, and the homeserver's pusher. Every past
 * notification outage was one of these copies drifting while the others kept working.
 * Kept free of Android and Matrix types so each past failure can be replayed in tests.
 */
object PushRegistrationPolicy {
    const val DISTRIBUTOR_REFRESH_INTERVAL_MS = 24L * 60 * 60 * 1000
    const val UNHEALTHY_ALERT_AFTER_MS = 2L * 60 * 60 * 1000

    /**
     * A failed (re)registration never deletes the saved registration. Its endpoint, if any,
     * is still what the homeserver pushes to; only an explicit unregistration, a logout or
     * turning notifications off may remove it.
     */
    fun deleteOnRegistrationFailed(): Boolean = false

    fun isDistributorRefreshDue(lastRefreshMillis: Long?, nowMillis: Long): Boolean =
        lastRefreshMillis == null || nowMillis - lastRefreshMillis >= DISTRIBUTOR_REFRESH_INTERVAL_MS

    /**
     * Plan the repairs for every account that should get notifications.
     * [serverPushers] maps an account to the pushers its homeserver reported for this app,
     * or has no entry when they could not be read; then the pusher is set again blindly.
     */
    fun planRepairs(
        notifiableSessions: Set<String>,
        local: List<LocalPushRegistration>,
        serverPushers: Map<String, List<ServerPusher>>,
        lastRefreshMillis: Map<String, Long>,
        nowMillis: Long,
    ): List<PushRepair> {
        val bySession = local.associateBy { it.sessionId }
        return notifiableSessions.sorted().flatMap { sessionId ->
            val registration = bySession[sessionId]
                ?: return@flatMap listOf(PushRepair.CreateRegistration(sessionId))
            val endpoint = registration.endpoint
                ?: return@flatMap listOf(PushRepair.RequestEndpoint(sessionId, registration.instance))
            buildList {
                if (isDistributorRefreshDue(lastRefreshMillis[registration.instance], nowMillis)) {
                    add(PushRepair.RequestEndpoint(sessionId, registration.instance))
                }
                val pushers = serverPushers[sessionId]
                val matching = pushers?.any { it.pushKey == endpoint && it.instance == registration.instance }
                if (matching != true) {
                    add(PushRepair.SetServerPusher(sessionId, registration.instance, endpoint))
                }
            }
        }
    }

    /**
     * A push arrived through [instance], which proves the distributor and the homeserver
     * still use it, but Kite has no saved registration for it. Return the account it must
     * belong to, or null when that cannot be told apart.
     */
    fun accountForOrphanedInstance(
        instance: String,
        signedInSessions: List<String>,
        local: List<LocalPushRegistration>,
    ): String? {
        local.firstOrNull { it.instance == instance }?.let { return it.sessionId }
        val registered = local.map { it.sessionId }.toSet()
        return signedInSessions.filter { it !in registered }.distinct().singleOrNull()
    }

    /**
     * An account is healthy when its homeserver pushes to the endpoint and instance Kite has
     * saved. Unknown server state counts as healthy, so a network outage alone never alerts.
     */
    fun unhealthySessions(
        notifiableSessions: Set<String>,
        local: List<LocalPushRegistration>,
        serverPushers: Map<String, List<ServerPusher>>,
    ): Set<String> {
        val bySession = local.associateBy { it.sessionId }
        return notifiableSessions.filterTo(mutableSetOf()) { sessionId ->
            val registration = bySession[sessionId] ?: return@filterTo true
            val endpoint = registration.endpoint ?: return@filterTo true
            val pushers = serverPushers[sessionId] ?: return@filterTo false
            pushers.none { it.pushKey == endpoint && it.instance == registration.instance }
        }
    }

    /** Tell the user once an account has stayed unrepairable this long, instead of failing silently. */
    fun shouldAlert(unhealthySinceMillis: Long?, nowMillis: Long): Boolean =
        unhealthySinceMillis != null && nowMillis - unhealthySinceMillis >= UNHEALTHY_ALERT_AFTER_MS
}
