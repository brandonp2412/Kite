package chat.schildi.revenge.model

import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.matrix.api.room.RoomNotificationMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class LocalNotificationModesTest {
    private val room = ScopedRoomKey(SessionId("@me:example.org"), RoomId("!room:example.org"))

    @Test
    fun showsTheChoiceBeforeTheServerAnswersAndDropsItAfterTheSyncGrace() = runBlocking<Unit> {
        val modes = LocalNotificationModes(this, 200.milliseconds)
        val server = CompletableDeferred<Result<Unit>>()
        val action = async(start = CoroutineStart.UNDISPATCHED) {
            modes.apply(room, RoomNotificationMode.MUTE) { server.await() }
        }
        assertEquals(RoomNotificationMode.MUTE, modes.modes.value[room]?.mode)

        server.complete(Result.success(Unit))
        action.await()
        assertEquals(RoomNotificationMode.MUTE, modes.modes.value[room]?.mode)
        withTimeout(5.seconds) { modes.modes.first { room !in it } }
    }

    @Test
    fun revertsWhenTheServerRefuses() = runBlocking<Unit> {
        val modes = LocalNotificationModes(this, 1.milliseconds)
        modes.apply(room, RoomNotificationMode.MUTE) { Result.failure<Unit>(IllegalStateException("offline")) }
        assertEquals(null, modes.modes.value[room])
    }

    @Test
    fun anOlderRequestDoesNotUndoANewerChoice() = runBlocking<Unit> {
        val modes = LocalNotificationModes(this, 1.milliseconds)
        val first = CompletableDeferred<Result<Unit>>()
        val older = async(start = CoroutineStart.UNDISPATCHED) {
            modes.apply(room, RoomNotificationMode.MUTE) { first.await() }
        }
        modes.apply(room, RoomNotificationMode.ALL_MESSAGES) { Result.success(Unit) }
        first.complete(Result.failure(IllegalStateException("offline")))
        older.await()
        assertEquals(RoomNotificationMode.ALL_MESSAGES, modes.modes.value[room]?.mode)
    }
}
