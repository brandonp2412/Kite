package chat.schildi.revenge.compose.destination.conversation.event

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
 * 220 ms felt sluggish. Decelerate only, so the change is at its fastest on the first frame
 * after the tap; an ease-in start made selection feel late.
 */
fun <T> selectionTween(): TweenSpec<T> = tween(durationMillis = 120, easing = LinearOutSlowInEasing)

/**
 * The check pops in from half size while the old content shrinks away a little faster, so it
 * reads as one quick motion rather than two half-transparent icons on top of each other.
 */
fun selectionPopTransform(): ContentTransform = ContentTransform(
    targetContentEnter = fadeIn(selectionTween()) + scaleIn(selectionTween(), initialScale = 0.5f),
    initialContentExit = fadeOut(tween(80, easing = LinearOutSlowInEasing)) +
        scaleOut(tween(80, easing = LinearOutSlowInEasing), targetScale = 0.5f),
    sizeTransform = SizeTransform(clip = false),
)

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
        AnimatedContent(
            targetState = selected,
            transitionSpec = { selectionPopTransform() },
            contentAlignment = Alignment.Center,
            label = "selectionCheck",
        ) { isSelected ->
            Icon(
                imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = stringResource(
                    if (isSelected) Res.string.action_deselect_message else Res.string.action_select_message
                ),
                tint = if (isSelected) MaterialTheme.scExposures.accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
