package chat.schildi.revenge.compose.composer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import chat.schildi.revenge.Dimens
import chat.schildi.revenge.compose.components.WithTooltip
import chat.schildi.revenge.compose.components.drawWaveform
import chat.schildi.revenge.model.VoiceRecordingState
import chat.schildi.revenge.util.voice.VoiceWaveform
import chat.schildi.theme.scExposures
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource
import shire.res.generated.resources.Res
import shire.res.generated.resources.action_discard_voice_recording
import shire.res.generated.resources.action_send_voice_recording

/** Replaces the composer's text row while a voice message is being recorded. */
@Composable
internal fun ComposerVoiceRecordingRow(
    state: VoiceRecordingState,
    onDiscard: () -> Unit,
    onSend: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val discardLabel = stringResource(Res.string.action_discard_voice_recording)
        WithTooltip(discardLabel) {
            IconButton(onClick = onDiscard, modifier = Modifier.padding(start = 4.dp)) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = discardLabel,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(
            Modifier
                .size(10.dp)
                .background(MaterialTheme.colorScheme.error, CircleShape),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            VoiceWaveform.formatElapsed(state.elapsed),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(12.dp))
        val brush = SolidColor(MaterialTheme.scExposures.accentColor)
        Canvas(
            Modifier
                .weight(1f)
                .height(32.dp),
        ) {
            val step = (Dimens.Conversation.AudioWaveform.lineWidth + Dimens.Conversation.AudioWaveform.linePadding)
                .toPx()
            val visible = (size.width / step).toInt().coerceAtLeast(1)
            val bars = state.levels.takeLast(visible)
            // Grow from the right, like a live level meter.
            translate(left = size.width - bars.size * step) {
                drawWaveform(bars.toImmutableList(), size, brush)
            }
        }
        Spacer(Modifier.width(8.dp))
        ComposerSendButton(
            enabled = true,
            contentDescription = stringResource(Res.string.action_send_voice_recording),
            onClick = onSend,
        )
    }
}
