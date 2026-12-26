package chat.schildi.revenge.compose.destination.conversation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chat.schildi.revenge.Dimens
import chat.schildi.revenge.actions.FocusRole
import chat.schildi.revenge.actions.InteractionAction
import chat.schildi.revenge.actions.actionProvider
import chat.schildi.revenge.compose.components.AvatarImage
import chat.schildi.revenge.compose.focus.keyFocusable
import chat.schildi.revenge.model.BlockCandidate
import chat.schildi.revenge.model.RoomDetailsViewModel
import io.element.android.libraries.matrix.api.media.MediaSource
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import shire.res.generated.resources.Res
import shire.res.generated.resources.action_block
import shire.res.generated.resources.action_block_named_user
import shire.res.generated.resources.action_block_user
import shire.res.generated.resources.action_block_user_explanation
import shire.res.generated.resources.action_block_user_failed
import shire.res.generated.resources.action_block_user_none
import shire.res.generated.resources.action_block_user_prompt
import shire.res.generated.resources.action_cancel
import shire.res.generated.resources.action_unblock
import shire.res.generated.resources.action_unblock_named_user
import shire.res.generated.resources.action_unblock_user_prompt
import shire.res.generated.resources.hint_user_blocked

/**
 * Blocks the other person in a direct chat, or lets the user pick a member in any other room.
 * The member list of non-direct rooms is only loaded once the picker opens.
 */
@Composable
internal fun BlockUserSection(
    viewModel: RoomDetailsViewModel,
    isDirect: Boolean,
    modifier: Modifier = Modifier,
) {
    var showPicker by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<BlockCandidate?>(null) }
    val candidates = if (isDirect || showPicker) {
        viewModel.blockCandidates.collectAsState().value
    } else {
        null
    }
    val directCandidate = candidates?.singleOrNull()?.takeIf { isDirect }
    val label = when {
        directCandidate == null -> stringResource(Res.string.action_block_user)
        directCandidate.isBlocked -> stringResource(Res.string.action_unblock_named_user, directCandidate.displayName)
        else -> stringResource(Res.string.action_block_named_user, directCandidate.displayName)
    }
    val color = if (directCandidate?.isBlocked == true) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.error
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .keyFocusable(
                    FocusRole.LIST_ITEM,
                    actionProvider = actionProvider(
                        primaryAction = InteractionAction.Invoke {
                            if (directCandidate != null) {
                                selected = directCandidate
                            } else {
                                showPicker = true
                            }
                            true
                        },
                    ),
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Dimens.horizontalArrangement,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Block, contentDescription = null, tint = color)
            Text(label, color = color, style = MaterialTheme.typography.bodyLarge)
        }
    }

    val target = selected
    if (target != null) {
        BlockUserConfirmation(viewModel, target) {
            selected = null
            showPicker = false
        }
    } else if (showPicker) {
        BlockUserPicker(viewModel, candidates, onSelect = { selected = it }, onDismiss = { showPicker = false })
    }
}

@Composable
private fun BlockUserPicker(
    viewModel: RoomDetailsViewModel,
    candidates: List<BlockCandidate>?,
    onSelect: (BlockCandidate) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.action_block_user)) },
        text = {
            when {
                candidates == null -> CircularProgressIndicator()
                candidates.isEmpty() -> Text(stringResource(Res.string.action_block_user_none))
                else -> LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(candidates, key = { it.userId.value }) { candidate ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(candidate) }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Dimens.horizontalArrangement,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AvatarImage(
                                source = candidate.avatarUrl?.let { MediaSource(it) },
                                userId = candidate.userId,
                                sessionId = viewModel.sessionId,
                                size = 40.dp,
                                shape = Dimens.avatarShape,
                                displayName = candidate.displayName,
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    candidate.displayName,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    candidate.userId.value,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (candidate.isBlocked) {
                                Text(
                                    stringResource(Res.string.hint_user_blocked),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        },
    )
}

@Composable
private fun BlockUserConfirmation(
    viewModel: RoomDetailsViewModel,
    target: BlockCandidate,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var isProcessing by remember { mutableStateOf(false) }
    var hasFailed by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (target.isBlocked) Res.string.action_unblock_user_prompt else Res.string.action_block_user_prompt,
                    target.displayName,
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(target.userId.value)
                if (!target.isBlocked) {
                    Text(stringResource(Res.string.action_block_user_explanation))
                }
                if (hasFailed) {
                    Text(
                        stringResource(Res.string.action_block_user_failed),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isProcessing,
                onClick = {
                    isProcessing = true
                    hasFailed = false
                    scope.launch {
                        val result = viewModel.setUserBlocked(target.userId, !target.isBlocked)
                        isProcessing = false
                        if (result.isSuccess) onDismiss() else hasFailed = true
                    }
                },
            ) {
                Text(stringResource(if (target.isBlocked) Res.string.action_unblock else Res.string.action_block))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        },
    )
}
