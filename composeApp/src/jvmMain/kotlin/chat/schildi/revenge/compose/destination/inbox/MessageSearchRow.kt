package chat.schildi.revenge.compose.destination.inbox

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import chat.schildi.revenge.DateTimeFormat
import chat.schildi.revenge.Destination
import chat.schildi.revenge.Dimens
import chat.schildi.revenge.actions.FocusRole
import chat.schildi.revenge.actions.buildNavigationActionProvider
import chat.schildi.revenge.actions.plainTextCopyAction
import chat.schildi.revenge.compose.components.AvatarImage
import chat.schildi.revenge.compose.components.ComposeSessionScope
import chat.schildi.revenge.compose.focus.keyFocusable
import chat.schildi.revenge.model.InboxMessageResult
import chat.schildi.revenge.plaintext.EventTextFormat
import chat.schildi.revenge.plaintext.sanitizeDirection
import io.element.android.libraries.matrix.api.media.MediaSource
import io.element.android.libraries.matrix.api.room.CreateTimelineParams
import io.element.android.libraries.matrix.api.timeline.item.event.getDisplayName
import org.jetbrains.compose.resources.stringResource
import shire.res.generated.resources.Res
import shire.res.generated.resources.inbox_search_messages
import shire.res.generated.resources.inbox_search_switch_to_chats
import shire.res.generated.resources.inbox_search_switch_to_messages

/** Switches the inbox search between chat names and messages. Floats over the results. */
@Composable
fun SearchModeButton(
    searchesMessages: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        elevation = ButtonDefaults.elevatedButtonElevation(),
        modifier = modifier,
    ) {
        Text(
            stringResource(
                if (searchesMessages) {
                    Res.string.inbox_search_switch_to_chats
                } else {
                    Res.string.inbox_search_switch_to_messages
                },
            ),
        )
    }
}

@Composable
fun MessageSearchHeader(searchTerm: String, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.inbox_search_messages, searchTerm.trim()),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.windowPadding, vertical = Dimens.listPadding)
            .semantics { heading() },
    )
}

/** A message found by the inbox search. Opens its chat at that message. */
@Composable
fun MessageSearchRow(
    found: InboxMessageResult,
    searchTerm: String,
    modifier: Modifier = Modifier,
) {
    val message = found.message.result
    val room = found.room.summary
    val sessionId = found.message.sessionId
    ComposeSessionScope(sessionId) {
        val text = EventTextFormat.eventToText(
            message.content,
            null,
            message.senderProfile,
            message.senderId,
        ).sanitizeDirection()
        val senderName = message.senderProfile.getDisplayName() ?: message.senderId.value
        val highlight = SpanStyle(
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        val preview = remember(text, senderName, searchTerm, highlight) {
            val snippet = messageSearchSnippet(text, searchTerm)
            buildAnnotatedString {
                append("$senderName: ")
                val start = length
                append(snippet.text)
                snippet.matches.forEach { addStyle(highlight, start + it.first, start + it.last + 1) }
            }
        }
        Row(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.Inbox.rowMinHeight)
                .keyFocusable(
                    FocusRole.LIST_ITEM,
                    actionProvider = buildNavigationActionProvider(
                        copyActions = plainTextCopyAction { text },
                    ) {
                        Destination.Conversation(
                            sessionId = sessionId,
                            roomId = message.roomId,
                            timelineParams = CreateTimelineParams.Focused(message.eventId),
                        )
                    },
                )
                .padding(
                    horizontal = Dimens.windowPadding,
                    vertical = Dimens.Inbox.rowVerticalPadding,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val hero = room.info.heroes.singleOrNull()
            AvatarImage(
                source = (room.info.avatarUrl ?: hero?.avatarUrl)?.let(::MediaSource),
                userId = hero?.userId?.takeIf { room.info.avatarUrl == null },
                size = Dimens.Inbox.avatar,
                shape = CircleShape,
                displayName = room.info.name ?: "",
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = Dimens.Inbox.avatarItemPadding),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = room.info.privateRoomName ?: room.info.name ?: room.roomId.value,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = DateTimeFormat.formatTimestampAsRelativeDateOrTime(message.timestamp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = Dimens.horizontalItemPadding),
                    )
                }
                Text(
                    text = preview,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
