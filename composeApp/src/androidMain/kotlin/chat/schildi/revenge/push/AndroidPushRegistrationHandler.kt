package chat.schildi.revenge.push

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import chat.schildi.lib.platform.platformDeviceName
import chat.schildi.lib.preferences.ScPrefs
import chat.schildi.lib.preferences.safeLookup
import chat.schildi.revenge.RevengeAppGraph
import chat.schildi.revenge.RevengeApplication
import chat.schildi.revenge.ScCoroutines
import chat.schildi.revenge.UiState
import chat.schildi.revenge.androidWindowManager
import chat.schildi.revenge.database.push.PushRegistrationEntity
import chat.schildi.revenge.database.revengeDatabase
import chat.schildi.revenge.glue.RevengeOkHttpClient
import chat.schildi.revenge.notification.NotificationId
import chat.schildi.revenge.notification.platformNotify
import chat.schildi.revenge.preferences.RevengePrefs
import co.touchlab.kermit.Logger
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.matrix.api.pusher.SetHttpPusherData
import io.element.android.libraries.matrix.api.pusher.UnsetHttpPusherData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import org.unifiedpush.android.connector.FailedReason
import org.unifiedpush.android.connector.UnifiedPush
import org.unifiedpush.android.connector.data.PushEndpoint
import java.net.URI
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.uuid.Uuid

const val DEFAULT_GATEWAY = "https://up.schildi.chat/_matrix/push/v1/notify"
const val MATRIX_NOTIFY_PATH = "/_matrix/push/v1/notify"
val DEFINITE_NON_GATEWAY_CODES = setOf(401, 403, 404, 405, 406)

@OptIn(ExperimentalAtomicApi::class)
object AndroidPushRegistrationHandler {

    private const val NOTIFICATION_PERMISSION_REQUEST_CODE = 1

    private val log = Logger.withTag("AndroidPushRegistration")

    private val pushAppId = RevengeApplication.instance.packageName

    private val isLaunched = AtomicBoolean(false)
    private val reconciledInstances = mutableSetOf<String>()
    private val notificationPermissionRequested = AtomicBoolean(false)
    private val scope = ScCoroutines.scope(Dispatchers.IO, "AndroidPushRegistration")

    private val pushDao = revengeDatabase.pushNotificationDao()

    private val deviceName = platformDeviceName ?: "Android"

    private const val DISTRIBUTOR_REFRESH_PREFS = "kite_push_distributor_refresh"
    private const val HEALTH_PREFS = "kite_push_health"
    private const val ALERTED_PREFIX = "alerted:"
    private const val PUSH_HEALTH_NOTIFICATION = "kite-push-health"

    private val distributorRefreshPrefs by lazy {
        RevengeApplication.instance.getSharedPreferences(DISTRIBUTOR_REFRESH_PREFS, Context.MODE_PRIVATE)
    }
    private val healthPrefs by lazy {
        RevengeApplication.instance.getSharedPreferences(HEALTH_PREFS, Context.MODE_PRIVATE)
    }

    fun launch() {
        if (!isLaunched.exchange(true)) {
            PushNotificationHandler.unknownInstanceRecovery = ::adoptOrphanedInstance
            loopRegisterUnifiedPush()
            scope.launch {
                runCatching { repairSavedRegistrations() }
                    .onFailure { log.e("Could not repair saved push registrations on startup", it) }
            }
        }
    }

    /**
     * Refresh existing push endpoints independently of a visible Activity. Synapse can drop
     * a pusher without changing the saved endpoint, so a foreground-only reconciliation
     * leaves background notifications permanently disabled until the app is reopened.
     */
    suspend fun repairSavedRegistrations(): Boolean {
        if (!RevengePrefs.getSetting(ScPrefs.PUSH_NOTIFICATIONS)) return true
        val registrations = pushDao.getPushRegistrations()
        if (registrations.isEmpty()) {
            log.w { "No saved push registrations to repair; foreground registration is required" }
            return true
        }
        val local = registrations.map { LocalPushRegistration(it.sessionId, it.clientSecret, it.endpoint) }
        // Accounts without a registration are created by the foreground loop, which can pick a distributor.
        val notifiable = local.map { it.sessionId }.toSet()
        val server = notifiable.mapNotNull { sessionId -> fetchServerPushers(sessionId)?.let { sessionId to it } }.toMap()
        val now = System.currentTimeMillis()
        val lastRefresh = local.mapNotNull { r -> lastDistributorRefresh(r.instance)?.let { r.instance to it } }.toMap()
        var succeeded = true
        PushRegistrationPolicy.planRepairs(notifiable, local, server, lastRefresh, now).forEach { repair ->
            when (repair) {
                is PushRepair.CreateRegistration -> Unit
                is PushRepair.RequestEndpoint -> {
                    log.i { "Refreshing UnifiedPush endpoint for ${repair.sessionId}" }
                    markDistributorRefreshed(repair.instance)
                    UnifiedPush.register(RevengeApplication.instance, instance = repair.instance)
                    if (local.first { it.instance == repair.instance }.endpoint == null) succeeded = false
                }
                is PushRepair.SetServerPusher -> {
                    if (server.containsKey(repair.sessionId)) {
                        log.w { "Homeserver is not pushing to the saved endpoint for ${repair.sessionId}, setting it again" }
                    }
                    if (!registerHomeserverPush(repair.instance, force = true)) succeeded = false
                }
            }
        }
        recordHealth(PushRegistrationPolicy.unhealthySessions(notifiable, local, server), now)
        return succeeded
    }

    private fun loopRegisterUnifiedPush() {
        combine(
            RevengePrefs.combinedSettingFlow { lookup ->
                Pair(
                    ScPrefs.PUSH_NOTIFICATIONS.safeLookup(lookup),
                    ScPrefs.FORCE_FCM_DISTRIBUTOR.safeLookup(lookup),
                )
            },
            androidWindowManager.windows.map { it.isEmpty() }.distinctUntilChanged(),
            UiState.knownSessionIds,
            UiState.mutedAccounts,
        ) { (enabled, forceFcm), backgrounded, sessionIds, muted ->
            if (backgrounded || muted == null) {
                return@combine
            }
            val notifiableSessions = sessionIds.mapNotNull { if (it in muted) null else it.value }.toSet()
            val activity = androidWindowManager.currentActivity?.get() ?: return@combine

            val currentRegistrations = pushDao.getPushRegistrations()

            if (!enabled) {
                currentRegistrations.forEach {
                    unregisterPush(it)
                }
                return@combine
            }

            if (notifiableSessions.isNotEmpty()) {
                requestNotificationPermissionIfNeeded(activity)
            }

            val registeredSessions = currentRegistrations.map { it.sessionId }.toSet()
            val needsRegistration = notifiableSessions - registeredSessions
            val newRegistrations = needsRegistration.map { sessionId ->
                PushRegistrationEntity(
                    sessionId = sessionId,
                    clientSecret = Uuid.random().toString(),
                )
            }
            val needsEndpoint = currentRegistrations.filter {
                it.sessionId in notifiableSessions && it.endpoint == null
            } + newRegistrations
            val needsUnregistration = currentRegistrations.filter { it.sessionId !in notifiableSessions }
            log.v { "Push state: registered=${registeredSessions.size}, adding=${needsRegistration.size}, removing=${needsUnregistration.size}" }
            if (needsEndpoint.isNotEmpty()) {
                log.i { "Try registering push endpoints for ${needsEndpoint.size} sessions" }
                val selected = if (forceFcm) {
                    UnifiedPush.saveDistributor(RevengeApplication.instance, pushAppId)
                    true
                } else {
                    tryUseCurrentOrDefaultDistributor(activity)
                }
                if (selected) {
                    newRegistrations.forEach { registration ->
                        pushDao.insertPushRegistration(registration)
                    }
                    needsEndpoint.forEach { registration ->
                        log.d { "Registering push for ${registration.sessionId}, instance=${registration.clientSecret}" }
                        UnifiedPush.register(RevengeApplication.instance, instance = registration.clientSecret)
                    }
                } else {
                    log.w { "No UnifiedPush distributor selected" }
                }
            }
            if (needsUnregistration.isNotEmpty()) {
                needsUnregistration.forEach { registration ->
                    log.i { "Unregistering push for ${registration.sessionId}" }
                    unregisterPush(registration)
                    reconciledInstances.remove(registration.clientSecret)
                }
            }
            // The server can lose a pusher while our local registration still says it exists.
            // Reassert each saved endpoint once per app process, after sessions are available.
            currentRegistrations.filter { it.sessionId in notifiableSessions && it.endpoint != null }
                .forEach { registration ->
                    if (registration.clientSecret !in reconciledInstances) {
                        if (registerHomeserverPush(registration.clientSecret, force = true)) {
                            reconciledInstances.add(registration.clientSecret)
                        }
                    }
                }
        }.launchIn(scope)
    }

    private suspend fun requestNotificationPermissionIfNeeded(activity: Activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED ||
            notificationPermissionRequested.exchange(true)
        ) {
            return
        }
        withContext(Dispatchers.Main.immediate) {
            activity.requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                NOTIFICATION_PERMISSION_REQUEST_CODE,
            )
        }
    }

    private suspend fun tryUseCurrentOrDefaultDistributor(activity: Activity): Boolean =
        suspendCancellableCoroutine { continuation ->
            UnifiedPush.tryUseCurrentOrDefaultDistributor(activity) { success ->
                if (continuation.isActive) {
                    continuation.resumeWith(Result.success(success))
                }
            }
        }

    fun onNewEndpoint(endpoint: PushEndpoint, instance: String) {
        log.i { "Received UnifiedPush endpoint" }
        scope.launch(Dispatchers.IO) {
            val previous = pushDao.getPushRegistration(instance) ?: return@launch
            pushDao.updateEndpoint(instance, endpoint.url)
            if (registerHomeserverPush(instance, force = true) &&
                previous.endpoint != null && previous.endpoint != endpoint.url
            ) {
                unregisterPushOnHomeserver(previous)
            }
        }
    }

    private fun lastDistributorRefresh(instance: String): Long? =
        distributorRefreshPrefs.getLong(instance, 0L).takeIf { it > 0L }

    private fun markDistributorRefreshed(instance: String) {
        distributorRefreshPrefs.edit().putLong(instance, System.currentTimeMillis()).apply()
    }

    /**
     * The distributor could not (re)register [instance]. Policy says keep the registration:
     * if it has an endpoint, the homeserver still pushes to it, and dropping the row made
     * Kite ignore every push. The health check retries the refresh.
     */
    fun onRegistrationFailed(reason: FailedReason, instance: String) {
        scope.launch(Dispatchers.IO) {
            val registration = pushDao.getPushRegistration(instance) ?: return@launch
            if (PushRegistrationPolicy.deleteOnRegistrationFailed()) {
                unregisterPush(registration, unregisterUnifiedPush = false)
                return@launch
            }
            log.w {
                "Keeping push registration for ${registration.sessionId} after $reason, " +
                    "endpoint=${if (registration.endpoint == null) "none" else "kept"}"
            }
            distributorRefreshPrefs.edit().remove(instance).apply()
        }
    }

    /**
     * A push arrived through an instance with no saved registration, so the distributor and
     * the homeserver still use it. Restore the row when the account is certain; otherwise
     * tell the user right away rather than dropping their messages silently.
     */
    suspend fun adoptOrphanedInstance(instance: String): String? {
        if (!RevengePrefs.getSetting(ScPrefs.PUSH_NOTIFICATIONS)) return null
        val registrations = pushDao.getPushRegistrations()
        val local = registrations.map { LocalPushRegistration(it.sessionId, it.clientSecret, it.endpoint) }
        val signedIn = RevengeAppGraph.sessionStore.getAllSessions().map { it.userId }
        val sessionId = PushRegistrationPolicy.accountForOrphanedInstance(instance, signedIn, local) ?: run {
            log.e { "Dropped a push for unknown instance=$instance among ${signedIn.size} accounts" }
            notifyPushProblem()
            return null
        }
        if (local.none { it.instance == instance }) {
            log.i { "Adopting orphaned push instance=$instance for $sessionId" }
            pushDao.insertPushRegistration(PushRegistrationEntity(sessionId = sessionId, clientSecret = instance))
            markDistributorRefreshed(instance)
            UnifiedPush.register(RevengeApplication.instance, instance = instance)
        }
        return sessionId
    }

    private suspend fun fetchServerPushers(sessionId: String): List<ServerPusher>? = withContext(Dispatchers.IO) {
        val session = RevengeAppGraph.sessionStore.getSession(sessionId) ?: return@withContext null
        val request = Request.Builder()
            .url(session.homeserverUrl.trimEnd('/') + "/_matrix/client/v3/pushers")
            .header("Authorization", "Bearer ${session.accessToken}")
            .get()
            .build()
        runCatching {
            RevengeOkHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string() ?: return@use null
                Json.parseToJsonElement(body).jsonObject["pushers"]?.jsonArray?.mapNotNull { element ->
                    val pusher = element.jsonObject
                    if (pusher["app_id"]?.jsonPrimitive?.content != pushAppId) return@mapNotNull null
                    val pushKey = pusher["pushkey"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val instance = pusher["data"]?.jsonObject?.get("default_payload")
                        ?.jsonObject?.get("cs")?.jsonPrimitive?.content
                    ServerPusher(pushKey, instance)
                }
            }
        }.onFailure { log.w("Could not read pushers for $sessionId", it) }.getOrNull()
    }

    /** Remember since when each account has been unhealthy, and alert once if it stays that way. */
    private fun recordHealth(unhealthy: Set<String>, now: Long) {
        val editor = healthPrefs.edit()
        healthPrefs.all.keys.filter { it.removePrefix(ALERTED_PREFIX) !in unhealthy }.forEach { editor.remove(it) }
        var alert = false
        unhealthy.forEach { sessionId ->
            val since = healthPrefs.getLong(sessionId, now)
            if (!healthPrefs.contains(sessionId)) editor.putLong(sessionId, now)
            val alerted = healthPrefs.contains(ALERTED_PREFIX + sessionId)
            if (!alerted && PushRegistrationPolicy.shouldAlert(since, now)) {
                editor.putBoolean(ALERTED_PREFIX + sessionId, true)
                alert = true
            }
        }
        editor.apply()
        if (unhealthy.isNotEmpty()) log.w { "Push registration unhealthy for ${unhealthy.size} accounts" }
        if (alert) notifyPushProblem()
    }

    private fun notifyPushProblem() {
        scope.launch {
            platformNotify(
                NotificationId.AppMessage(PUSH_HEALTH_NOTIFICATION),
                title = "Kite notifications need repair",
                message = "Kite lost its push registration and couldn't restore it. Open Kite to set notifications up again.",
            )
        }
    }

    fun onPushUnregistered(instance: String) {
        log.i { "UnifiedPush unregistered for instance=$instance" }
        scope.launch(Dispatchers.IO) {
            val registration = pushDao.getPushRegistration(instance) ?: run {
                log.i { "Did not find UnifiedPush registration for instance=$instance that just unregistered" }
                return@launch
            }
            unregisterPush(registration, unregisterUnifiedPush = false)
        }
    }

    private suspend fun unregisterPush(
        registration: PushRegistrationEntity,
        unregisterUnifiedPush: Boolean = true,
    ) {
        unregisterPushOnHomeserver(registration)
        if (unregisterUnifiedPush) {
            UnifiedPush.unregister(RevengeApplication.instance, registration.clientSecret)
        }
        pushDao.deletePushRegistration(registration)
    }

    private suspend fun unregisterPushOnHomeserver(registration: PushRegistrationEntity) {
        val pushKey = registration.endpoint ?: run {
            log.i { "Skip Matrix push unregistration for ${registration.sessionId}, no endpoint" }
            return
        }
        val client = UiState.currentClientFor(SessionId(registration.sessionId)) ?: run {
            log.w { "Skip Matrix push unregistration for ${registration.sessionId}, no client yet" }
            return
        }
        client.pushersService.unsetHttpPusher(
            UnsetHttpPusherData(
                appId = pushAppId,
                pushKey = pushKey,
            )
        ).onSuccess {
            log.i { "Matrix push unregistration successful for ${registration.sessionId}" }
        }.onFailure {
            log.e("Matrix push unregistration failed for ${registration.sessionId}", it)
        }
    }

    // TODO kick on connectivity change too?
    private suspend fun registerHomeserverPush(instance: String, force: Boolean = false): Boolean {
        val registration = if (force) {
            pushDao.getPushRegistration(instance)
        } else {
            pushDao.getPendingPushRegistration(instance)
        } ?: return true
        val endpoint = registration.endpoint ?: return false
        val sessionId = SessionId(registration.sessionId)
        val client = UiState.currentClientFor(sessionId)
            ?: RevengeAppGraph.sessionCache.getOrRestore(sessionId)
                .onFailure { log.w("Could not restore client for push registration", it) }
                .getOrNull()
            ?: run {
                log.w { "Will retry Matrix push registration when ${registration.sessionId} is ready" }
                return false
            }
        val gateway = resolveGateway(endpoint, registration.gateway)
        val payload = serializeUnifiedPushDefaultPayload(registration.clientSecret)
        return client.pushersService.setHttpPusher(
            SetHttpPusherData(
                pushKey = endpoint,
                appId = pushAppId,
                url = gateway,
                appDisplayName = "Kite",
                deviceDisplayName = deviceName,
                profileTag = "mobile_",
                lang = "en",
                defaultPayload = payload,
                append = false,
            )
        ).onSuccess {
            log.i { "Matrix push registration successful for ${registration.sessionId}" }
            pushDao.markHomeserverRegistered(instance, endpoint, gateway)
        }.onFailure {
            log.e("Matrix push registration failed for ${registration.sessionId}", it)
        }.isSuccess
    }

    private fun resolveGateway(endpoint: String, previousGateway: String?): String {
        val candidate = runCatching {
            val endpointUri = URI(endpoint)
            URI(endpointUri.scheme, null, endpointUri.host, endpointUri.port, MATRIX_NOTIFY_PATH, null, null).toString()
        }.getOrNull() ?: return DEFAULT_GATEWAY
        val request = Request.Builder().url(candidate).get().build()
        return runCatching {
            RevengeOkHttpClient.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> {
                        val body = response.body?.string() ?: return@use DEFAULT_GATEWAY
                        val gateway = Json.parseToJsonElement(body).jsonObject["unifiedpush"]
                            ?.jsonObject?.get("gateway")?.jsonPrimitive?.content
                        candidate.takeIf { gateway == "matrix" } ?: DEFAULT_GATEWAY
                    }
                    response.code in DEFINITE_NON_GATEWAY_CODES -> DEFAULT_GATEWAY
                    else -> previousGateway ?: DEFAULT_GATEWAY
                }
            }
        }.getOrElse { previousGateway ?: DEFAULT_GATEWAY }
    }
}
