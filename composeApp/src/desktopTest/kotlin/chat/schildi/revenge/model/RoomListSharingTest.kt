package chat.schildi.revenge.model

import chat.schildi.lib.preferences.AbstractScPref
import chat.schildi.lib.preferences.ScPref
import chat.schildi.lib.preferences.ScPreferencesStore
import chat.schildi.revenge.LoadedSession
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.matrix.api.room.CallIntentConsensus
import io.element.android.libraries.matrix.api.room.CurrentUserMembership
import io.element.android.libraries.matrix.api.room.RoomInfo
import io.element.android.libraries.matrix.api.room.history.RoomHistoryVisibility
import io.element.android.libraries.matrix.api.roomlist.DynamicRoomList
import io.element.android.libraries.matrix.api.roomlist.LatestEventValue
import io.element.android.libraries.matrix.api.roomlist.RoomList
import io.element.android.libraries.matrix.api.roomlist.RoomListService
import io.element.android.libraries.matrix.api.roomlist.RoomSummary
import io.element.android.x.di.SessionGraph
import java.lang.management.ManagementFactory
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.withTimeoutOrNull

private const val ROOMS = 500
private const val UPDATES = 300

/** The app has about this many places collecting the global room list. */
private const val SUBSCRIBERS = 10

class RoomListSharingTest {

    @Test
    fun subscribersShareOneRoomListPipeline() = runBlocking {
        val settingsApplied = AtomicInteger()
        val sdkSummaries = MutableSharedFlow<List<RoomSummary>>(replay = 1, extraBufferCapacity = 1)
        sdkSummaries.emit(rooms())
        val roomList = fake<DynamicRoomList> { method ->
            when (method) {
                "getSummaries" -> sdkSummaries
                "updateSettings" -> {
                    settingsApplied.incrementAndGet()
                    // Like the SDK, answer a settings change with a freshly built list.
                    CoroutineScopeHolder.scope.launch { sdkSummaries.emit(rooms()) }
                    Unit
                }
                else -> error(method)
            }
        }
        val service = fake<RoomListService> { if (it == "getAllRooms") roomList else error(it) }
        val client = fake<MatrixClient> {
            when {
                it == "getRoomListService" -> service
                it.startsWith("getSessionId") -> "@bench:example.org"
                else -> error(it)
            }
        }
        val session = LoadedSession(client, fake<SessionGraph> { error(it) })
        val dataSource = RoomListDataSource(MutableStateFlow(listOf(session)), DefaultPrefs)

        val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val delivered = AtomicInteger()
        val latest = arrayOfNulls<List<ScopedRoomSummary>>(SUBSCRIBERS)
        CoroutineScopeHolder.scope = this
        val before = threads.totalThreadAllocatedBytes
        val jobs = List(SUBSCRIBERS) { index ->
            launch(Dispatchers.Default) {
                dataSource.allRooms.collect {
                    latest[index] = it
                    delivered.incrementAndGet()
                }
            }
        }
        delay(3_000)
        val allocatedMb = (threads.totalThreadAllocatedBytes - before) / 1_000_000

        // A sync catching up: many updates in a row, each changing one room.
        var current = checkNotNull(sdkSummaries.replayCache.lastOrNull())
        val beforeUpdates = threads.totalThreadAllocatedBytes
        val startedAt = System.nanoTime()
        repeat(UPDATES) { update ->
            val changed = current[0].copy(info = current[0].info.copy(numUnreadMessages = update + 1L))
            current = listOf(changed) + current.drop(1)
            sdkSummaries.emit(current)
            withTimeout(10_000) {
                while (latest.any { list -> list?.any { it.summary === changed } != true }) delay(1)
            }
        }
        val updateMs = (System.nanoTime() - startedAt) / 1_000_000
        val updateMb = (threads.totalThreadAllocatedBytes - beforeUpdates) / 1_000_000
        jobs.forEach { it.cancelAndJoin() }

        println(
            "BENCH rooms=$ROOMS subscribers=$SUBSCRIBERS settingsApplied=${settingsApplied.get()} " +
                "startupAllocatedMB=$allocatedMb updates=$UPDATES updateAllocatedMB=$updateMb updateWallMs=$updateMs"
        )
        assertEquals(1, settingsApplied.get(), "SDK settings must be applied once, not per subscriber")
        assertEquals(List(SUBSCRIBERS) { ROOMS }, latest.map { it?.size })
        latest.forEach { assertEquals(true, it === latest[0], "subscribers must share one built list") }
    }

    @Test
    fun coldStartIsNotAnEmptyInbox() = runBlocking {
        val sdkSummaries = MutableSharedFlow<List<RoomSummary>>(replay = 1)
        val loadingState = MutableStateFlow<RoomList.LoadingState>(RoomList.LoadingState.NotLoaded)
        val roomList = fake<DynamicRoomList> {
            when (it) {
                "getSummaries" -> sdkSummaries
                "getLoadingState" -> loadingState
                "updateSettings" -> Unit
                else -> error(it)
            }
        }
        val service = fake<RoomListService> { if (it == "getAllRooms") roomList else error(it) }
        val client = fake<MatrixClient> {
            when {
                it == "getRoomListService" -> service
                it.startsWith("getSessionId") -> "@bench:example.org"
                else -> error(it)
            }
        }
        val sessions = MutableStateFlow<List<LoadedSession>?>(null)
        val dataSource = RoomListDataSource(sessions, DefaultPrefs)

        // Before the sessions are restored there is no list, rather than an empty one.
        assertEquals(null, withTimeoutOrNull(300) { dataSource.allRooms.first() })
        assertEquals(false, dataSource.isLoaded.first())

        sessions.value = listOf(LoadedSession(client, fake<SessionGraph> { error(it) }))
        assertEquals(null, withTimeoutOrNull(300) { dataSource.allRooms.first() })
        assertEquals(false, dataSource.isLoaded.first())

        val collector = launch(Dispatchers.Default) { dataSource.allRooms.collect {} }
        sdkSummaries.emit(rooms())
        assertEquals(ROOMS, withTimeout(5_000) { dataSource.allRooms.first() }.size)
        assertEquals(
            "Room 7",
            dataSource.peekRoomInfo(SessionId("@bench:example.org"), RoomId("!room7:example.org"))?.name,
        )
        loadingState.value = RoomList.LoadingState.Loaded(ROOMS)
        assertEquals(true, withTimeout(5_000) { dataSource.isLoaded.first { it } })

        // Without any account there is nothing to wait for.
        sessions.value = emptyList()
        assertEquals(0, withTimeout(5_000) { dataSource.allRooms.first { it.isEmpty() } }.size)
        assertEquals(true, dataSource.isLoaded.first())
        collector.cancelAndJoin()
    }

    private fun rooms() = List(ROOMS) { RoomSummary(roomInfo(it), LatestEventValue.None) }

    private fun roomInfo(index: Int) = RoomInfo(
        id = RoomId("!room$index:example.org"),
        name = "Room $index",
        rawName = "Room $index",
        topic = null,
        avatarUrl = null,
        isPublic = false,
        isDirect = false,
        isDm = false,
        isEncrypted = true,
        joinRule = null,
        isSpace = false,
        isFavorite = false,
        canonicalAlias = null,
        alternativeAliases = persistentListOf(),
        currentUserMembership = CurrentUserMembership.JOINED,
        inviter = null,
        activeMembersCount = 2,
        invitedMembersCount = 0,
        joinedMembersCount = 2,
        roomPowerLevels = null,
        highlightCount = 0,
        notificationCount = 0,
        userDefinedNotificationMode = null,
        hasRoomCall = false,
        activeRoomCallParticipants = persistentListOf(),
        isMarkedUnread = false,
        numUnreadMessages = 0,
        numUnreadNotifications = 0,
        numUnreadMentions = 0,
        heroes = persistentListOf(),
        pinnedEventIds = persistentListOf(),
        creators = persistentListOf(),
        historyVisibility = RoomHistoryVisibility.Shared,
        successorRoom = null,
        roomVersion = "11",
        privilegedCreatorRole = false,
        isLowPriority = false,
        activeCallIntentConsensus = CallIntentConsensus.None,
        fullyReadEventId = null,
    )
}

private object CoroutineScopeHolder {
    lateinit var scope: kotlinx.coroutines.CoroutineScope
}

private inline fun <reified T> fake(crossinline answer: (String) -> Any?): T = Proxy.newProxyInstance(
    T::class.java.classLoader,
    arrayOf(T::class.java),
) { proxy, method, args ->
    when (method.name) {
        "hashCode" -> System.identityHashCode(proxy)
        "equals" -> proxy === args[0]
        "toString" -> "fake ${T::class.java.simpleName}"
        else -> answer(method.name)
    }
} as T

private object DefaultPrefs : ScPreferencesStore {
    override fun <T> combinedSettingValueAndEnabledFlow(
        transform: ((ScPref<*>) -> Any?, (ScPref<*>) -> Boolean) -> T,
    ): Flow<T> = flowOf(transform({ it.defaultValue }, { true }))

    override fun <T> settingFlow(scPref: ScPref<T>): Flow<T> = flowOf(scPref.defaultValue)
    override fun <T> getCachedOrDefaultValue(scPref: ScPref<T>): T = scPref.defaultValue
    override fun isEnabledFlow(scPref: AbstractScPref): Flow<Boolean> = flowOf(true)
    override suspend fun <T> setSetting(scPref: ScPref<T>, value: T) = Unit
    override suspend fun <T> setSettingTypesafe(scPref: ScPref<T>, value: Any?) = Unit
    override suspend fun reset() = Unit
    override suspend fun prefetch() = Unit
}
