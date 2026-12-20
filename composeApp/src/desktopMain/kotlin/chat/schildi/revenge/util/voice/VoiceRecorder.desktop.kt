package chat.schildi.revenge.util.voice

import chat.schildi.revenge.WindowId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.TargetDataLine
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds

private const val SAMPLE_RATE = 48_000
private val captureFormat = AudioFormat(SAMPLE_RATE.toFloat(), 16, 1, true, false)
private val captureLineInfo = DataLine.Info(TargetDataLine::class.java, captureFormat)

actual object VoiceRecorder {
    private val supported by lazy {
        runCatching { AudioSystem.isLineSupported(captureLineInfo) }.getOrDefault(false)
    }

    actual val isSupported: Boolean
        get() = supported

    actual suspend fun start(windowId: WindowId): Result<VoiceRecordingSession> = withContext(Dispatchers.IO) {
        runCatching {
            val line = AudioSystem.getLine(captureLineInfo) as TargetDataLine
            try {
                line.open(captureFormat)
                line.start()
            } catch (throwable: Throwable) {
                line.close()
                throw throwable
            }
            DesktopVoiceRecordingSession(line)
        }
    }
}

private class DesktopVoiceRecordingSession(
    private val line: TargetDataLine,
) : VoiceRecordingSession {
    private val pcm = ByteArrayOutputStream()
    private val peak = AtomicInteger(0)

    @Volatile
    private var running = true

    private val reader = thread(name = "kite-voice-recorder", isDaemon = true) {
        val buffer = ByteArray(4_800)
        while (running) {
            val read = line.read(buffer, 0, buffer.size)
            if (read <= 0) continue
            synchronized(pcm) { pcm.write(buffer, 0, read) }
            var loudest = 0
            var index = 0
            while (index + 1 < read) {
                val sample = (buffer[index].toInt() and 0xff) or (buffer[index + 1].toInt() shl 8)
                loudest = maxOf(loudest, abs(sample.toShort().toInt()))
                index += 2
            }
            peak.accumulateAndGet(loudest, ::maxOf)
        }
    }

    override fun pollAmplitude(): Float = sqrt((peak.getAndSet(0) / 32767f).coerceIn(0f, 1f))

    @Synchronized
    private fun finishCapture(): ByteArray {
        if (running) {
            running = false
            line.stop()
            line.close()
            reader.join(2_000)
        }
        return synchronized(pcm) { pcm.toByteArray() }
    }

    override suspend fun stop(): Result<RecordedVoiceMessage> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = finishCapture()
            val frames = bytes.size / captureFormat.frameSize
            check(frames > 0) { "The recording was empty" }
            val dir = Files.createTempDirectory("kite-voice").toFile()
            val wav = File(dir, "Voice message.wav")
            AudioInputStream(ByteArrayInputStream(bytes), captureFormat, frames.toLong()).use {
                AudioSystem.write(it, AudioFileFormat.Type.WAVE, wav)
            }
            val duration = (frames * 1000L / SAMPLE_RATE).milliseconds
            val ogg = File(dir, "Voice message.ogg")
            if (encodeOpus(wav, ogg)) {
                wav.delete()
                RecordedVoiceMessage(ogg, "audio/ogg", duration)
            } else {
                // Without ffmpeg, send the WAV; Matrix clients and the bridges still play it.
                ogg.delete()
                RecordedVoiceMessage(wav, "audio/wav", duration)
            }
        }
    }

    override fun cancel() {
        finishCapture()
    }

    private fun encodeOpus(input: File, output: File): Boolean = runCatching {
        val process = ProcessBuilder(
            "ffmpeg", "-hide_banner", "-loglevel", "error", "-y",
            "-i", input.absolutePath,
            "-c:a", "libopus", "-b:a", "32k", "-ac", "1", "-application", "voip",
            output.absolutePath,
        ).redirectErrorStream(true).start()
        process.inputStream.readAllBytes()
        process.waitFor(60, TimeUnit.SECONDS) && process.exitValue() == 0 && output.length() > 0
    }.getOrDefault(false)
}
