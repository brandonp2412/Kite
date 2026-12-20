package chat.schildi.revenge.compose.destination.conversation.event.message

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chat.schildi.revenge.Dimens
import chat.schildi.revenge.compose.components.WithTooltip
import chat.schildi.revenge.compose.components.thenIf
import chat.schildi.theme.scExposures
import io.element.android.libraries.matrix.api.timeline.item.event.EventCanBeEdited
import io.element.android.libraries.matrix.api.timeline.item.event.EventTimelineItem
import io.element.android.libraries.matrix.api.timeline.item.event.LocalEventSendState
import io.element.android.libraries.matrix.api.timeline.item.event.RedactedContent
import org.jetbrains.compose.resources.stringResource
import shire.res.generated.resources.Res
import shire.res.generated.resources.hint_sending
import shire.res.generated.resources.message_edited_decoration
import shire.res.generated.resources.send_error_invalid_mime_type
import shire.res.generated.resources.send_error_missing_media_content
import shire.res.generated.resources.send_error_sending_from_unverified_device
import shire.res.generated.resources.send_error_unknown
import shire.res.generated.resources.send_error_verified_user_changed_identity
import shire.res.generated.resources.send_error_verified_user_has_unsigned_device
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.max

internal val LocalMessageBubbleShape = staticCompositionLocalOf<Shape> {
    Dimens.Conversation.messageBubbleShape
}

internal val LocalStableTextLayoutObserver = staticCompositionLocalOf<((TextLayoutResult) -> Unit)?> { null }

private class StableTextLayoutHolder(var result: TextLayoutResult? = null)

data class TimestampOverlayContent(
    val isEdited: Boolean,
    val isSending: Boolean,
    val sendError: LocalEventSendState.Failed?,
)

fun EventTimelineItem.timestampOverlayContent(): TimestampOverlayContent {
    val sendState = pendingSend()?.second
    return TimestampOverlayContent(
        isEdited = (content as? EventCanBeEdited)?.isEdited == true,
        isSending = sendState is LocalEventSendState.Sending,
        sendError = sendState as? LocalEventSendState.Failed,
    )
}

@Composable
fun MessageBubble(
    isOwn: Boolean,
    timestamp: TimestampOverlayContent?,
    contentTextLayoutResult: TextLayoutResult? = null,
    allowTimestampOverlay: Boolean = true,
    isMediaOverlay: Boolean = false,
    modifier: Modifier = Modifier,
    padding: PaddingValues = Dimens.Conversation.messageBubblePadding,
    outlined: Boolean = false,
    transparent: Boolean = false,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    nonTextWidth: Dp = 0.dp,
    overlayStatus: Boolean = false,
    stableTextHeight: Boolean = false,
    stableTextLayoutKey: Any? = null,
    tightTextWidth: Boolean = false,
    timestampBeside: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    // Bypass double message bubble when nested in a reply
    if (LocalMessageRenderContext.current == MessageRenderContext.IN_REPLY_TO) {
        Column(modifier.padding(padding), verticalArrangement = verticalArrangement, content = content)
    } else {
        val color = if (transparent)
            Color.Transparent
        else if (isOwn)
            MaterialTheme.scExposures.bubbleBgOutgoing
        else
            MaterialTheme.scExposures.bubbleBgIncoming
        val bubbleShape = LocalMessageBubbleShape.current
        Box(
            modifier
                .then(
                    if (outlined) {
                        Modifier.border(
                            width = 1.dp,
                            color = color,
                            shape = bubbleShape,
                        )
                    } else {
                        Modifier.background(
                            color = color,
                            shape = bubbleShape,
                        )
                    }
                )
                .padding(padding),
        ) {
            if (overlayStatus) {
                val leftInset = with(LocalDensity.current) {
                    padding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr).roundToPx() + 8.dp.roundToPx()
                }
                val measuredText = remember(stableTextLayoutKey) { StableTextLayoutHolder() }
                val textObserver = remember(measuredText) {
                    { result: TextLayoutResult -> measuredText.result = result }
                }
                Layout(content = {
                    CompositionLocalProvider(LocalStableTextLayoutObserver provides textObserver) {
                        Column(verticalArrangement = verticalArrangement, content = content)
                    }
                    TimestampContent(timestamp, reserveSendingSpace = false, withBackground = false)
                }) { children, constraints ->
                    val body = children.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
                    val status = children.getOrNull(1)?.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    val width = stableTextBubbleWidth(
                        body.width, measuredText.result?.rightmostVisibleGlyph(), tightTextWidth,
                    )
                    // Delivery state may change the decoration, never the bubble size.
                    layout(width, body.height) {
                        body.place(0, 0)
                        status?.place(
                            -leftInset - status.width,
                            (body.height - status.height).coerceAtLeast(0),
                        )
                    }
                }
            } else if (stableTextHeight) {
                // Capture the final text line in the same measure pass and keep
                // delivery status in a reserved gutter beside the body.
                val reserveTimestamp = timestamp?.isEdited == true || reservedTextTimestampInset(isOwn, timestamp) > 0.dp
                val density = LocalDensity.current
                val horizontalGap = with(density) { Dimens.Conversation.timestampHorizontalPaddingToText.roundToPx() }
                val verticalGap = with(density) { Dimens.Conversation.timestampVerticalMarginToText.roundToPx() }
                val measuredText = remember(stableTextLayoutKey) { StableTextLayoutHolder() }
                val textObserver = remember(measuredText) {
                    { result: TextLayoutResult -> measuredText.result = result }
                }
                Layout(content = {
                    CompositionLocalProvider(LocalStableTextLayoutObserver provides textObserver) {
                        Column(verticalArrangement = verticalArrangement, content = content)
                    }
                    if (reserveTimestamp) {
                        TimestampContent(timestamp, reserveSendingSpace = isOwn, withBackground = false)
                    }
                }) { children, constraints ->
                    val status = children.getOrNull(1)?.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    // Keep delivery status beside the text, even when its last line is full.
                    // An invisible sent-state icon must never add a blank footer row.
                    // Measure text across the whole bubble. The status only needs
                    // space on the final line, not a gutter beside every line.
                    val bodyMaxWidth = constraints.maxWidth
                    val body = children.first().measure(
                        constraints.copy(minWidth = 0, minHeight = 0, maxWidth = bodyMaxWidth)
                    )
                    val textLayout = measuredText.result
                    val lineRight = textLayout?.rightmostVisibleGlyph()
                    val contentWidth = stableTextBubbleWidth(body.width, lineRight, tightTextWidth)
                    if (status == null) {
                        layout(contentWidth, body.height) { body.place(0, 0) }
                    } else {
                        val position = stableTextTimestampPlacement(
                            contentWidth = contentWidth,
                            contentHeight = body.height,
                            lastLineRight = measuredText.result?.lastLineRightIncludingPlaceholders(),
                            statusWidth = status.width,
                            statusHeight = status.height,
                            maxWidth = constraints.maxWidth,
                            horizontalGap = horizontalGap,
                            verticalGap = verticalGap,
                            forceSeparateLine = timestamp?.isEdited == true,
                        )
                        layout(position.width, position.height) {
                            body.place(0, 0)
                            status.place(position.statusX, position.statusY)
                        }
                    }
                }
            } else if (timestampBeside) {
                // Single-row content (voice waveform): status sits in a gutter at the
                // row's end, vertically centred, so it never adds a blank footer row.
                TimestampBesideLayout(
                    horizontalPadding = Dimens.Conversation.timestampHorizontalPaddingToText,
                    content = {
                        Column(verticalArrangement = verticalArrangement, content = content)
                    },
                    overlay = {
                        TimestampContent(timestamp, reserveSendingSpace = isOwn, withBackground = false)
                    },
                )
            } else TimestampOverlayLayout(
                contentTextLayoutResult = contentTextLayoutResult,
                allowTimestampOverlay = allowTimestampOverlay,
                horizontalPadding = Dimens.Conversation.timestampHorizontalPaddingToText,
                verticalPadding = Dimens.Conversation.timestampVerticalMarginToText,
                nonTextWidth = nonTextWidth,
                content = {
                    Column(verticalArrangement = verticalArrangement, content = content)
                },
                overlay = {
                    TimestampContent(
                        content = timestamp,
                        reserveSendingSpace = isOwn,
                        withBackground = contentTextLayoutResult == null && isMediaOverlay,
                        modifier = Modifier.thenIf(isMediaOverlay && contentTextLayoutResult != null) {
                            padding(Dimens.Conversation.messageBubbleInnerPadding)
                        }
                    )
                }
            )
        }
    }
}

private fun TextLayoutResult.rightmostVisibleGlyph(): Float? =
    (0 until lineCount).maxOfOrNull { line ->
        val start = getLineStart(line)
        val end = getLineEnd(line, visibleEnd = true)
        when {
            end <= start -> 0f
            getParagraphDirection(start) == ResolvedTextDirection.Rtl -> getLineRight(line)
            else -> getBoundingBox(end - 1).right
        }
    }

internal fun stableTextBubbleWidth(measuredWidth: Int, maxLineRight: Float?, tighten: Boolean): Int =
    if (tighten && maxLineRight != null) {
        ceil(maxLineRight.toDouble()).toInt().coerceIn(0, measuredWidth)
    } else measuredWidth

internal data class StableTextTimestampPlacement(
    val width: Int,
    val height: Int,
    val statusX: Int,
    val statusY: Int,
)

internal fun stableTextTimestampPlacement(
    contentWidth: Int,
    contentHeight: Int,
    lastLineRight: Int?,
    statusWidth: Int,
    statusHeight: Int,
    maxWidth: Int,
    horizontalGap: Int,
    verticalGap: Int,
    forceSeparateLine: Boolean = false,
): StableTextTimestampPlacement {
    val requiredWidth = lastLineRight?.plus(statusWidth + horizontalGap)
    if (!forceSeparateLine && requiredWidth != null && requiredWidth <= maxWidth) {
        val width = max(contentWidth, requiredWidth)
        return StableTextTimestampPlacement(
            width, max(contentHeight, statusHeight), width - statusWidth,
            (contentHeight - statusHeight).coerceAtLeast(0),
        )
    }
    val width = max(contentWidth, statusWidth)
    return StableTextTimestampPlacement(
        width, contentHeight + verticalGap + statusHeight,
        width - statusWidth, contentHeight + verticalGap,
    )
}

/**
 * Fixed before measuring body text. A delivery-state update may change the
 * decoration inside the slot, but cannot change line wrapping or row height.
 */
internal fun reservedTextTimestampInset(
    isOwn: Boolean,
    timestamp: TimestampOverlayContent?,
): Dp = when {
    timestamp == null -> 0.dp
    isOwn || timestamp.isSending || timestamp.sendError != null -> 24.dp
    else -> 0.dp
}

@Composable
private fun TimestampContent(
    content: TimestampOverlayContent?,
    reserveSendingSpace: Boolean,
    withBackground: Boolean,
    modifier: Modifier = Modifier,
) {
    if (content == null) return

    // Delay the clock so successful quick sends never flash a sending indicator.
    val delayedSending = remember(content.isSending) { mutableStateOf(false) }
    if (content.isSending) {
        LaunchedEffect(content.isSending) {
            delay(750L)
            delayedSending.value = true
        }
    }
    val showSending = content.isSending && delayedSending.value

    // Sent time is only available in the long-press menu; show status decorations only.
    val hasStatusDecoration = content.isEdited ||
            showSending ||
            content.sendError != null
    if (!hasStatusDecoration && !reserveSendingSpace) return

    val overlayBgColor = MaterialTheme.scExposures.timestampOverlayBg
    Row(
        modifier.alpha(if (hasStatusDecoration) 1f else 0f).thenIf(withBackground) {
            background(
                overlayBgColor,
                Dimens.Conversation.timestampOverlayShape,
            ).padding(Dimens.Conversation.timestampPaddingWithOverlayBg)
        },
        horizontalArrangement = Dimens.horizontalArrangementSmall,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val textColor = if (withBackground)
            MaterialTheme.scExposures.timestampOverlayFgOnBg
        else
            MaterialTheme.colorScheme.onSurfaceVariant
        if (content.isEdited) {
            Text(
                stringResource(Res.string.message_edited_decoration),
                color = textColor,
                style = Dimens.Conversation.messageTimestampStyle,
                modifier = Modifier.alignByBaseline(),
            )
        }
        // A single predetermined slot handles sending, failed and sent states.
        // The failed icon must never append extra width and rewrap the bubble.
        if (reserveSendingSpace || showSending || content.sendError != null) {
            Box(Modifier.size(Dimens.Conversation.timestampDecorationIcon)) {
                if (content.sendError != null) {
                    val errorText: String = when (val failure = content.sendError) {
                        is LocalEventSendState.Failed.InvalidMimeType -> stringResource(Res.string.send_error_invalid_mime_type)
                        LocalEventSendState.Failed.MissingMediaContent -> stringResource(Res.string.send_error_missing_media_content)
                        LocalEventSendState.Failed.SendingFromUnverifiedDevice -> stringResource(Res.string.send_error_sending_from_unverified_device)
                        is LocalEventSendState.Failed.Unknown -> failure.error.ifBlank {
                            stringResource(Res.string.send_error_unknown)
                        }.take(240)
                        is LocalEventSendState.Failed.VerifiedUserChangedIdentity -> stringResource(Res.string.send_error_verified_user_changed_identity)
                        is LocalEventSendState.Failed.VerifiedUserHasUnsignedDevice -> stringResource(Res.string.send_error_verified_user_has_unsigned_device)
                    }
                    WithTooltip(errorText) {
                        Icon(
                            Icons.Default.ErrorOutline,
                            errorText,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(Dimens.Conversation.timestampDecorationIcon),
                        )
                    }
                } else {
                    Icon(
                        Icons.Default.AccessTime,
                        if (showSending) stringResource(Res.string.hint_sending) else null,
                        tint = textColor,
                        modifier = Modifier.size(Dimens.Conversation.timestampDecorationIcon)
                            .alpha(if (showSending) 1f else 0f),
                    )
                }
            }
        }
    }
}
