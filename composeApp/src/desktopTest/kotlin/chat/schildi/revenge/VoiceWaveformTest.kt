package chat.schildi.revenge

import chat.schildi.revenge.util.voice.VoiceWaveform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class VoiceWaveformTest {
    @Test
    fun emptyInputGivesNoBars() {
        assertEquals(emptyList(), VoiceWaveform.downsample(emptyList()))
    }

    @Test
    fun shortRecordingsKeepEverySampleScaledToThePeak() {
        assertEquals(listOf(0.5f, 1f, 0.25f), VoiceWaveform.downsample(listOf(0.2f, 0.4f, 0.1f)))
    }

    @Test
    fun longRecordingsKeepEachBucketsPeak() {
        val samples = List(1_000) { if (it == 503) 0.8f else 0.1f }
        val bars = VoiceWaveform.downsample(samples, targetCount = 100)
        assertEquals(100, bars.size)
        assertEquals(1f, bars[50])
        assertEquals(0.125f, bars[0])
        assertTrue(bars.all { it in 0f..1f })
    }

    @Test
    fun silenceAndInvalidLevelsStayInRange() {
        assertEquals(listOf(0f, 0f), VoiceWaveform.downsample(listOf(0f, Float.NaN)))
        assertEquals(listOf(1f), VoiceWaveform.downsample(listOf(3f)))
    }

    @Test
    fun elapsedTimeIsMinutesAndPaddedSeconds() {
        assertEquals("0:00", VoiceWaveform.formatElapsed(400.milliseconds))
        assertEquals("0:07", VoiceWaveform.formatElapsed(7.seconds))
        assertEquals("2:05", VoiceWaveform.formatElapsed(125.seconds))
    }
}
