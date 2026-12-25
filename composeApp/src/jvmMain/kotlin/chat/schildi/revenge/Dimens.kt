package chat.schildi.revenge

import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import chat.schildi.theme.rememberEmojiFontFamily

object Dimens {
    val windowPadding = 16.dp
    val listPadding = 8.dp
    val listPaddingBig = 16.dp
    val listPaddingSmall = 4.dp
    val horizontalItemPadding = 8.dp
    val horizontalItemPaddingSmall = 4.dp
    val horizontalItemPaddingBig = 16.dp
    val horizontalArrangement = Arrangement.spacedBy(horizontalItemPadding)
    val horizontalArrangementSmall = Arrangement.spacedBy(4.dp)
    val horizontalArrangementBig = Arrangement.spacedBy(horizontalItemPaddingBig)
    val verticalArrangementBig = Arrangement.spacedBy(listPaddingBig)
    val verticalArrangement = Arrangement.spacedBy(listPadding)
    val verticalArrangementSmall = Arrangement.spacedBy(listPaddingSmall)

    val topAppBarIconSize = 40.dp
    val topAppBarMinHeight = 56.dp
    val compactActionBarThreshold = 600.dp

    val squareButtonClip = RoundedCornerShape(4.dp)
    val avatarShape = RoundedCornerShape(12.dp)
    val ownAccountAvatarShape = CircleShape

    val fgDisabledAlpha = 0.38f

    object Inbox {
        val avatar = 52.dp
        val avatarItemPadding = 12.dp
        val accountAvatar = 16.dp
        val rowMinHeight = 80.dp
        val rowVerticalPadding = 10.dp
        val listContentPadding = 8.dp
        val listSurfaceShape = RoundedCornerShape(28.dp)
        val noticeShape = RoundedCornerShape(24.dp)
        val spaceAvatar = 24.dp
        val spaceShape = RoundedCornerShape(4.dp)
        val smallIcon = 16.dp
        val unreadBadgeMinSize = 20.dp
        val spaceSwipeIndicator = 48.dp
        val incomingShareAttachmentMaxHeight = 128.dp
    }

    val animationDurationQuickMs = 50
    fun <T>tween(): TweenSpec<T> = tween(animationDurationQuickMs)
    val animationDurationSlowMs = 300
    fun <T>tweenSmooth(): TweenSpec<T> = tween(animationDurationSlowMs)

    val suggestionsTextStyle
        @Composable get() = MaterialTheme.typography.bodyLarge
    val emojiSuggestionsTextStyle
        @Composable get() = suggestionsTextStyle.merge(fontFamily = rememberEmojiFontFamily())

    object Conversation {
        val avatarForState = 16.dp
        val avatarItemPadding = 8.dp
        val unreadLinePadding = 8.dp
        val dayHeaderPadding = 16.dp
        val messageBubbleCornerRadius = 20.dp
        val messageBubbleGroupedCornerRadius = messageBubbleCornerRadius
        val messageBubbleShape = RoundedCornerShape(messageBubbleCornerRadius)
        fun messageBubbleShape(
            isOwn: Boolean,
            joinsPrevious: Boolean,
            joinsNext: Boolean,
        ) = if (isOwn) {
            RoundedCornerShape(
                topStart = messageBubbleCornerRadius,
                topEnd = if (joinsPrevious) messageBubbleGroupedCornerRadius else messageBubbleCornerRadius,
                bottomStart = messageBubbleCornerRadius,
                bottomEnd = if (joinsNext) messageBubbleGroupedCornerRadius else messageBubbleCornerRadius,
            )
        } else {
            RoundedCornerShape(
                topStart = if (joinsPrevious) messageBubbleGroupedCornerRadius else messageBubbleCornerRadius,
                topEnd = messageBubbleCornerRadius,
                bottomStart = if (joinsNext) messageBubbleGroupedCornerRadius else messageBubbleCornerRadius,
                bottomEnd = messageBubbleCornerRadius,
            )
        }
        val replyContentShape = RoundedCornerShape(12.dp)
        val replyItemPadding = 8.dp
        val messageBubbleInnerPadding = 8.dp
        val messageBubblePadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
        val timelineHorizontalPadding = 8.dp
        val timelineSurfaceShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        val imageBubbleInnerPadding = 0.dp
        // One visual rhythm for adjacent messages, regardless of sender grouping.
        val messageRowSpacing = 8.dp
        val captionPadding = 8.dp
        val timestampPaddingWithOverlayBg = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
        val timestampHorizontalPaddingToText = 6.dp
        val timestampVerticalMarginToText = 2.dp
        val timestampDecorationIcon = 14.dp
        val timestampOverlayShape = RoundedCornerShape(12.dp)
        val bottomListItemPadding = PaddingValues(
            start = windowPadding,
            end = windowPadding,
            top = listPadding,
        )
        val bottomStickyItemPadding = PaddingValues(
            start = windowPadding,
            end = windowPadding,
            bottom = windowPadding,
        )

        const val mentionBgRadius = 8f
        const val mentionBgRadiusOnLineBreak = 2f

        val emojiOnlyMessageStyle
            @Composable get() = MaterialTheme.typography.headlineLarge.copy(
                textDirection = TextDirection.Content,
                lineHeight = MaterialTheme.typography.headlineLarge.fontSize * 1.3f,
            )
                .merge(fontFamily = rememberEmojiFontFamily())
        val messageTimestampStyle
            @Composable get() = MaterialTheme.typography.labelSmall

        val imageMinWidth = 48.dp
        val imageMinHeight = 48.dp
        val imageMaxWidth = 500.dp
        val imageMaxHeight = 500.dp
        val imageRepliedToMaxHeight = 200.dp

        val reactionShape = RoundedCornerShape(16.dp)
        // Ring in the chat background colour that lifts the chip off the bubble,
        // and separates neighbouring chips from each other.
        val reactionRingWidth = 2.dp
        val reactionRingShape = RoundedCornerShape(18.dp)
        // How far the chip, including its ring, covers the lower edge of the bubble.
        val reactionOverlap = 11.dp
        // Keeps the chip clear of the bubble's rounded corner.
        val reactionEdgeInset = 8.dp
        val reactionInnerPaddingHorizontal = 9.dp
        val reactionInnerPaddingVertical = 4.dp
        const val reactionMaxLength = 200

        val receiptSize = 16.dp
        val receiptPaddingHorizontal = (-4).dp
        val receiptPaddingVertical = 2.dp

        val threadInfoPaddingVertical = 4.dp
        val threadInfoPaddingHorizontal = messageBubbleInnerPadding

        val newMessagesLineHeight = 2.dp

        val fileIconSize = 40.dp
        val fileIconPadding = 10.dp
        val attachmentMinWidth = 176.dp
        val audioMinWidth = 220.dp
        val videoPlayButtonSize = 40.dp
        val videoPlayIconSize = 24.dp

        val jumpToMessageFab = 36.dp
        val jumpToMessageFabIcon = 24.dp

        object FloatingDate {
            val topMargin = 8.dp
            val contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            val shape = RoundedCornerShape(16.dp)
        }

        object Composer {
            val buttonWidth = 48.dp
            val buttonHeight = 48.dp
        }

        object MessageSwipe {
            val maxOffset = 128.dp
            val threshold = 48.dp
            const val touchSlopMultiplier = 4f
        }

        object AudioWaveform {
            val lineWidth = 2.dp
            val linePadding = 2.dp

            const val maxRenderedSegments = 64

            fun maxWidth(waveformLength: Int) =
                (linePadding + lineWidth) * waveformLength.coerceIn(1, maxRenderedSegments) - linePadding
        }

        object UrlPreview {
            val cardShape = RoundedCornerShape(6.dp)
            val cardBorderWidth = 1.dp
            val cardInnerPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)

            val imageMaxWidth = 140.dp
            val imageMinHeight = 80.dp
            val imageMinSize = 16.dp
            val imagePadding = PaddingValues(end = 4.dp, top = 4.dp)
            val imageShape = RoundedCornerShape(4.dp)

            val titlePaddingHorizontal = 4.dp

            val descriptionTopPadding = 4.dp
            val descriptionShape = RoundedCornerShape(4.dp)
            val descriptionPaddingHorizontal = 4.dp
        }
    }

    object Split {
        val highlightShape = RoundedCornerShape(4.dp)
        val outlineWidth = 3.dp
    }
}
