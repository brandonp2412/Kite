package chat.schildi.revenge.compose.destination.conversation.event

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import chat.schildi.theme.scExposures
import io.element.android.libraries.matrix.api.timeline.item.event.EventTimelineItem
import io.element.android.libraries.matrix.api.timeline.item.event.MessageContent
import io.element.android.libraries.matrix.api.timeline.item.event.PollContent
import io.element.android.libraries.matrix.api.timeline.item.event.RedactedContent
import io.element.android.libraries.matrix.api.timeline.item.event.StickerContent
import org.jetbrains.compose.resources.stringResource
import shire.res.generated.resources.Res
import shire.res.generated.resources.action_deselect_message
import shire.res.generated.resources.action_select_message

fun EventTimelineItem.kiteSelectionKey(): String? =
    eventId?.value ?: transactionId?.value

fun EventTimelineItem.isKiteSelectableMessage(): Boolean =
    kiteSelectionKey() != null &&
            content !is RedactedContent &&
            when (content) {
                is MessageContent,
                is StickerContent,
                is PollContent -> true
                else -> false
            }

/**
 * Accent wash shared by selected rows and the gaps around them. The theme's `primary` is its
 * text color, so use the accent. Dark needs a stronger wash to stay distinct from the bubbles.
 */
@Composable
fun selectionHighlightColor(): Color = with(MaterialTheme.scExposures) {
    accentColor.copy(alpha = if (isDarkTheme) 0.34f else 0.24f)
}

/**
 * Quick but visibly animated: the app's 50 ms quick tween reads as an instant switch, and
 * 220 ms felt sluggish.
 */
fun <T> selectionTween(): TweenSpec<T> = tween(durationMillis = 120, easing = FastOutSlowInEasing)

/**
 * The selection wash, faded in and out. Rows and the gaps between them share one spec, so a
 * selected message and the half-gaps around it change together instead of flashing apart.
 */
@Composable
fun animatedSelectionWash(selected: Boolean): Color {
    val wash = selectionHighlightColor()
    return animateColorAsState(
        targetValue = if (selected) wash else wash.copy(alpha = 0f),
        animationSpec = selectionTween(),
        label = "selectionWash",
    ).value
}

@Composable
fun MessageSelectionIndicator(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = if (selected) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = stringResource(
                if (selected) Res.string.action_deselect_message else Res.string.action_select_message
            ),
            tint = if (selected) MaterialTheme.scExposures.accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
