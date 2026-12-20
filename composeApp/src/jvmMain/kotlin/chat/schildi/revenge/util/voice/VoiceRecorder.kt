package chat.schildi.revenge.util.voice

import chat.schildi.revenge.WindowId
import java.io.File
import kotlin.math.ceil
import kotlin.time.Duration

/** A recording in progress, started by [VoiceRecorder.start]. */
interface VoiceRecordingSession {
    /** The loudest input level since the previous call, between 0 and 1. */
    fun pollAmplitude(): Float

    /** Stops recording and returns the encoded file, which the caller then owns. */
    suspend fun stop(): Result<RecordedVoiceMessage>

    /** Stops recording and deletes everything it wrote. */
    fun cancel()
}

data class RecordedVoiceMessage(
    val file: File,
    val mimeType: String,
    val duration: Duration,
)

expect object VoiceRecorder {
    /** Whether this device has a microphone the app can record from. */
    val isSupported: Boolean

    suspend fun start(windowId: WindowId): Result<VoiceRecordingSession>
}

object VoiceWaveform {
    /** How often the composer samples the input level while recording. */
    const val SAMPLE_INTERVAL_MS = 100L

    /** Matrix clients draw voice waveforms from around 100 samples (MSC3246). */
    const val SENT_SAMPLE_COUNT = 100

    /**
     * Reduces live input levels to at most [targetCount] bars, keeping each bucket's peak,
     * and scales them so the loudest bar is 1.
     */
    fun downsample(samples: List<Float>, targetCount: Int = SENT_SAMPLE_COUNT): List<Float> {
        if (samples.isEmpty() || targetCount <= 0) return emptyList()
        val clean = samples.map { if (it.isNaN()) 0f else it.coerceIn(0f, 1f) }
        val reduced = if (clean.size <= targetCount) {
            clean
        } else {
            val bucketSize = clean.size.toDouble() / targetCount
            List(targetCount) { index ->
                val start = (index * bucketSize).toInt()
                val end = ceil((index + 1) * bucketSize).toInt().coerceAtMost(clean.size)
                clean.subList(start, end.coerceAtLeast(start + 1)).max()
            }
        }
        val peak = reduced.max()
        return if (peak <= 0f) reduced else reduced.map { it / peak }
    }

    /** Formats a recording length as m:ss for the composer. */
    fun formatElapsed(duration: Duration): String {
        val totalSeconds = duration.inWholeSeconds.coerceAtLeast(0)
        return "${totalSeconds / 60}:${(totalSeconds % 60).toString().padStart(2, '0')}"
    }
}
