package chat.schildi.revenge.model

import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.matrix.api.room.RoomNotificationMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class LocalNotificationModesTest {
    private val room = ScopedRoomKey(SessionId("@me:example.org"), RoomId("!room:example.org"))

    @Test
    fun showsTheChoiceBeforeTheServerAnswersAndDropsItAfterTheSyncGrace() = runBlocking<Unit> {
        val graceScope = PausedScope()
        val modes = LocalNotificationModes(graceScope, 1.milliseconds)
        val server = CompletableDeferred<Result<Unit>>()
        val action = async(start = CoroutineStart.UNDISPATCHED) {
            modes.apply(room, RoomNotificationMode.MUTE) { server.await() }
        }
        assertEquals(RoomNotificationMode.MUTE, modes.modes.value[room]?.mode)

        server.complete(Result.success(Unit))
        action.await()
        assertEquals(RoomNotificationMode.MUTE, modes.modes.value[room]?.mode)
        graceScope.resume()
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
        val modes = LocalNotificationModes(PausedScope(), 1.milliseconds)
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

/** Holds launched work until [resume], so a slow machine cannot run the sync grace out early. */
private class PausedScope : CoroutineScope {
    private val queue = ConcurrentLinkedQueue<Runnable>()
    @Volatile
    private var paused = true

    override val coroutineContext: CoroutineContext = object : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            if (paused) queue.add(block) else block.run()
        }
    }

    fun resume() {
        paused = false
        generateSequence { queue.poll() }.forEach { it.run() }
    }
}
