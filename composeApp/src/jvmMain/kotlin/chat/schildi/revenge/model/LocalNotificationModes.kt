package chat.schildi.revenge.model

import chat.schildi.revenge.ScCoroutines
import io.element.android.libraries.matrix.api.room.RoomNotificationMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** A mode the user just picked; null [mode] means the account default. Compared by identity. */
class LocalNotificationMode(val mode: RoomNotificationMode?)

/**
 * Shows a room's new notification mode as soon as the user picks it, without waiting for the
 * server to accept it and sync the push rules back.
 */
class LocalNotificationModes(
    private val scope: CoroutineScope = ScCoroutines.scope(Dispatchers.Default, "LocalNotificationModes"),
    private val syncGrace: Duration = 30.seconds,
) {
    private val _modes = MutableStateFlow<Map<ScopedRoomKey, LocalNotificationMode>>(emptyMap())
    val modes = _modes.asStateFlow()

    suspend fun <T> apply(
        room: ScopedRoomKey,
        mode: RoomNotificationMode?,
        request: suspend () -> Result<T>,
    ): Result<T> {
        val local = LocalNotificationMode(mode)
        _modes.update { it + (room to local) }
        var accepted = false
        try {
            return request().also { accepted = it.isSuccess }
        } finally {
            if (accepted) {
                // Keep showing it until the server's copy has had time to arrive.
                scope.launch {
                    delay(syncGrace)
                    forget(room, local)
                }
            } else {
                forget(room, local)
            }
        }
    }

    // A newer choice for the same room stays in place.
    private fun forget(room: ScopedRoomKey, local: LocalNotificationMode) =
        _modes.update { if (it[room] === local) it - room else it }
}

val RevengeLocalNotificationModes = LocalNotificationModes()

fun List<ScopedRoomSummary>.withLocalNotificationModes(
    modes: Map<ScopedRoomKey, LocalNotificationMode>,
): List<ScopedRoomSummary> = if (modes.isEmpty()) {
    this
} else {
    map { room ->
        val local = modes[room.key]
        if (local == null || local.mode == room.summary.info.userDefinedNotificationMode) {
            room
        } else {
            val info = room.summary.info.copy(userDefinedNotificationMode = local.mode)
            room.copy(summary = room.summary.copy(info = info))
        }
    }
}
