package chat.schildi.revenge.util.voice

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import chat.schildi.revenge.RevengeApplication
import chat.schildi.revenge.WindowId
import chat.schildi.revenge.androidWindowManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid

actual object VoiceRecorder {
    actual val isSupported: Boolean = true

    actual suspend fun start(windowId: WindowId): Result<VoiceRecordingSession> {
        val activity = withContext(Dispatchers.Main.immediate) {
            androidWindowManager.getActivity(windowId)
        } ?: return Result.failure(IllegalStateException("The window is not attached to an Android activity"))
        val alreadyGranted = ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        val granted = alreadyGranted || withContext(Dispatchers.Main.immediate) {
            activity.filePickerLauncher.requestPermission(Manifest.permission.RECORD_AUDIO)
        }
        if (!granted) {
            return Result.failure(IllegalStateException("Kite needs microphone access to record audio"))
        }
        return withContext(Dispatchers.IO) {
            val application = RevengeApplication.instance
            val dir = File(application.cacheDir, "voiceRecordings/" + Uuid.random().toString())
            // Ogg Opus is what Matrix clients and the bridges expect for voice messages.
            val useOpus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
            val file = File(dir, if (useOpus) "Voice message.ogg" else "Voice message.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(application)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            try {
                check(dir.mkdirs()) { "Failed to create the recording directory" }
                recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
                if (useOpus) {
                    recorder.setOutputFormat(MediaRecorder.OutputFormat.OGG)
                    recorder.setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
                } else {
                    recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                }
                recorder.setAudioChannels(1)
                recorder.setAudioSamplingRate(48_000)
                recorder.setAudioEncodingBitRate(32_000)
                recorder.setOutputFile(file.absolutePath)
                recorder.prepare()
                recorder.start()
                Result.success(
                    AndroidVoiceRecordingSession(
                        recorder = recorder,
                        file = file,
                        mimeType = if (useOpus) "audio/ogg" else "audio/mp4",
                    )
                )
            } catch (exception: CancellationException) {
                recorder.release()
                dir.deleteRecursively()
                throw exception
            } catch (throwable: Throwable) {
                recorder.release()
                dir.deleteRecursively()
                Result.failure(throwable)
            }
        }
    }
}

private class AndroidVoiceRecordingSession(
    private val recorder: MediaRecorder,
    private val file: File,
    private val mimeType: String,
) : VoiceRecordingSession {
    private val startedAt = SystemClock.elapsedRealtime()
    private var finished = false

    override fun pollAmplitude(): Float = synchronized(this) {
        if (finished) return 0f
        val amplitude = runCatching { recorder.maxAmplitude }.getOrDefault(0)
        sqrt((amplitude / 32767f).coerceIn(0f, 1f))
    }

    override suspend fun stop(): Result<RecordedVoiceMessage> = withContext(Dispatchers.IO) {
        synchronized(this@AndroidVoiceRecordingSession) {
            if (finished) return@withContext Result.failure(IllegalStateException("Recording already finished"))
            finished = true
            val duration = (SystemClock.elapsedRealtime() - startedAt).milliseconds
            try {
                recorder.stop()
                Result.success(RecordedVoiceMessage(file, mimeType, duration))
            } catch (throwable: RuntimeException) {
                // MediaRecorder throws when it was stopped before writing any audio.
                file.parentFile?.deleteRecursively()
                Result.failure(IllegalStateException("The recording was too short", throwable))
            } finally {
                recorder.release()
            }
        }
    }

    override fun cancel() {
        synchronized(this) {
            if (finished) return
            finished = true
            runCatching { recorder.stop() }
            recorder.release()
            file.parentFile?.deleteRecursively()
        }
    }
}
