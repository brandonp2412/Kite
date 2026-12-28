package chat.schildi.revenge.compose.destination.conversation.event.message

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import chat.schildi.revenge.Dimens
import chat.schildi.revenge.model.conversation.MessageMetadata
import com.beeper.android.messageformat.MatrixBodyParseResult
import io.element.android.libraries.matrix.api.media.MediaSource
import io.element.android.libraries.matrix.api.timeline.item.EventThreadInfo
import io.element.android.libraries.matrix.api.timeline.item.event.InReplyTo
import io.element.android.libraries.matrix.api.timeline.item.event.VideoMessageType
import io.element.android.libraries.matrix.ui.media.MediaRequestData

@Composable
fun VideoMessage(
    video: VideoMessageType,
    messageMetadata: MessageMetadata?,
    isOwn: Boolean,
    timestamp: TimestampOverlayContent?,
    inReplyTo: InReplyTo?,
    threadInfo: EventThreadInfo?,
    modifier: Modifier = Modifier,
) {
    VideoMessage(
        source = video.source,
        thumbnailSource = video.info?.thumbnailSource,
        mimeType = video.info?.mimetype,
        sizeBytes = video.info?.size,
        blurhash = video.info?.blurhash,
        width = video.info?.width,
        height = video.info?.height,
        messageMetadata = messageMetadata,
        isOwn = isOwn,
        timestamp = timestamp,
        inReplyTo = inReplyTo,
        threadInfo = threadInfo,
        modifier = modifier,
    )
}

@Composable
fun VideoMessage(
    source: MediaSource,
    thumbnailSource: MediaSource? = null,
    mimeType: String? = null,
    sizeBytes: Long? = null,
    blurhash: String? = null,
    width: Long? = null,
    height: Long? = null,
    messageMetadata: MessageMetadata?,
    isOwn: Boolean,
    timestamp: TimestampOverlayContent?,
    inReplyTo: InReplyTo?,
    threadInfo: EventThreadInfo?,
    modifier: Modifier = Modifier,
) {
    val hasCaption = messageMetadata?.preFormattedContent != null
    val captionedTimelineVideo = hasCaption && LocalMessageRenderContext.current == MessageRenderContext.NORMAL
    var displayAspectRatio by remember(width, height) {
        mutableFloatStateOf(aspectRatioOrNull(width, height) ?: 1f)
    }
    MessageBubble(
        isOwn = isOwn,
        timestamp = timestamp,
        modifier = if (captionedTimelineVideo) modifier.width(captionMediaWidth(displayAspectRatio)) else modifier,
        padding = PaddingValues(Dimens.Conversation.imageBubbleInnerPadding),
        contentTextLayoutResult = null,
        isMediaOverlay = true,
        allowTimestampOverlay = messageMetadata?.preFormattedContent?.allowTimestampOverlay() != false,
    ) {
        inReplyTo?.let {
            ReplyContent(
                it,
                threadInfo,
                Modifier.padding(Dimens.Conversation.messageBubbleInnerPadding),
            )
        }
        val shape = timelineMediaShape(hasCaption, inReplyTo != null)
        VideoMessageContent(
            model = MediaRequestData(
                source,
                MediaRequestData.Kind.VideoThumbnail(thumbnailSource, mimeType, sizeBytes),
            ),
            blurhash = blurhash,
            width = width,
            height = height,
            minWidth = Dimens.Conversation.imageMinWidth,
            minHeight = Dimens.Conversation.imageMinHeight,
            maxWidth = Dimens.Conversation.imageMaxWidth,
            maxHeight = when (LocalMessageRenderContext.current) {
                MessageRenderContext.NORMAL -> Dimens.Conversation.imageMaxHeight
                MessageRenderContext.IN_REPLY_TO -> Dimens.Conversation.imageRepliedToMaxHeight
            },
            caption = messageMetadata?.preFormattedContent,
            shape = shape,
            displayAspectRatio = displayAspectRatio,
            onDecodedAspectRatio = { ratio -> displayAspectRatio = ratio },
        )
    }
}

@Composable
fun ColumnScope.VideoMessageContent(
    model: Any,
    blurhash: String? = null,
    width: Long? = null,
    height: Long? = null,
    minWidth: Dp,
    minHeight: Dp,
    maxWidth: Dp,
    maxHeight: Dp,
    caption: MatrixBodyParseResult? = null,
    shape: Shape = Dimens.Conversation.messageBubbleShape,
    displayAspectRatio: Float? = null,
    onDecodedAspectRatio: ((Float) -> Unit)? = null,
) {
    ImageMessageContent(
        model = model,
        blurhash = blurhash,
        width = width,
        height = height,
        minWidth = minWidth,
        minHeight = minHeight,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        caption = caption,
        shape = shape,
        displayAspectRatio = displayAspectRatio,
        onDecodedAspectRatio = onDecodedAspectRatio,
    ) {
        VideoContentOverlay()
    }
}

@Composable
fun VideoContentOverlay(modifier: Modifier = Modifier) {
    Icon(
        Icons.Default.PlayArrow,
        null,
        modifier = modifier
            .size(Dimens.Conversation.videoPlayButtonSize)
            .background(
                MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f),
                CircleShape,
            )
            .padding((Dimens.Conversation.videoPlayButtonSize - Dimens.Conversation.videoPlayIconSize) / 2),
        tint = MaterialTheme.colorScheme.onSurface,
    )
}
