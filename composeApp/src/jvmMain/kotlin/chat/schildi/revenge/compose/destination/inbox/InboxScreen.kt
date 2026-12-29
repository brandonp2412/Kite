package chat.schildi.revenge.compose.destination.inbox

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import chat.schildi.lib.preferences.ScPrefs
import chat.schildi.revenge.Destination
import chat.schildi.revenge.Dimens
import chat.schildi.revenge.actions.FocusRole
import chat.schildi.revenge.actions.InteractionAction
import chat.schildi.revenge.actions.LocalKeyboardActionHandler
import chat.schildi.revenge.actions.LocalKeyboardActionProvider
import chat.schildi.revenge.actions.LocalListActionProvider
import chat.schildi.revenge.actions.actionProvider
import chat.schildi.revenge.actions.hierarchicalKeyboardActionProvider
import chat.schildi.revenge.actions.rememberListActions
import chat.schildi.revenge.compose.components.DiagnosticsRow
import chat.schildi.revenge.compose.components.EmptyListScreen
import chat.schildi.revenge.compose.destination.imeAwareBottomPadding
import chat.schildi.revenge.compose.destination.split.requireSinglePaneLayout
import chat.schildi.revenge.compose.focus.FocusContainer
import chat.schildi.revenge.compose.focus.keyFocusable
import chat.schildi.revenge.compose.search.LocalSearchProvider
import chat.schildi.revenge.config.keybindings.DestinationEnum
import chat.schildi.revenge.model.DraftRepo
import chat.schildi.revenge.model.InboxViewModel
import chat.schildi.revenge.model.IncomingShare
import chat.schildi.revenge.model.MessageForward
import chat.schildi.revenge.model.toMessageSearchTerm
import chat.schildi.revenge.preferences.value
import chat.schildi.revenge.publishTitle
import chat.schildi.revenge.viewModelKey
import chat.schildi.resources.toStringHolder
import chat.schildi.theme.scExposures
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import org.jetbrains.compose.resources.stringResource
import shire.res.generated.resources.Res
import shire.res.generated.resources.action_account_management
import shire.res.generated.resources.empty_screen_placeholder_inbox

val LocalInboxListState = compositionLocalOf<LazyListState?> { null }

/** Lets a cold start keep its splash screen up until the inbox has its rows in place. */
object InboxFirstContent {
    private val _isRendered = MutableStateFlow(false)
    val isRendered = _isRendered.asStateFlow()

    internal fun markRendered() {
        _isRendered.value = true
    }
}

private val KiteSearchBarReserve = 88.dp
private val SearchModeButtonReserve = 56.dp

// Animate a changed inbox order without overshoot. Reuse the specs for every row.
private val inboxRowEnterSpec = tween<Float>(durationMillis = 120)
private val inboxRowExitSpec = tween<Float>(durationMillis = 90)
private val inboxRowPlacementSpec = tween<IntOffset>(
    durationMillis = 180,
    easing = LinearOutSlowInEasing,
)

@OptIn(FlowPreview::class)
@Composable
fun InboxScreen(
    destination: Destination.Inbox,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
) {
    if (requireSinglePaneLayout(DestinationEnum.InboxConversationSplit, ScPrefs.PREFER_DUAL_PANE_INBOX) { inbox ->
        Destination.InboxConversationMultiPane(inbox = inbox)
    }) {
        return
    }

    val viewModel: InboxViewModel = viewModel(
        key = viewModelKey(destination),
        factory = viewModelFactory { initializer { InboxViewModel() } },
    )
    publishTitle(viewModel)

    val keyboardActionHandler = LocalKeyboardActionHandler.current
    val searchQuery = keyboardActionHandler
        .searchQueryForDestination(viewModel)
        .collectAsState(null).value
    val accounts = viewModel.accounts.collectAsState().value
    val accountsSorted = viewModel.accountsSorted.collectAsState().value
    val preferredAccount = accountsSorted
        ?.firstOrNull { it.isCurrentlyVisible }
        ?: accountsSorted?.firstOrNull()

    val incomingShare = IncomingShare.share.collectAsState(null).value
    val pendingForward = MessageForward.pending.collectAsState(null).value
    // While choosing a chat to forward or share to, only chats are useful.
    val offerMessageSearch = viewModel.canSearchMessages.collectAsState().value &&
        searchQuery.toMessageSearchTerm() != null &&
        pendingForward == null &&
        incomingShare == null
    val showMessages = offerMessageSearch && viewModel.searchesMessages.collectAsState().value

    // Searches scroll independently; the normal inbox anchor survives compact
    // split-pane navigation because it is owned by the persistent window root.
    val retainedListState = LocalInboxListState.current
    val listState = if (searchQuery.isNullOrBlank() && retainedListState != null) {
        retainedListState
    } else {
        key(searchQuery, showMessages) { rememberLazyListState() }
    }
    val drafts = DraftRepo.roomsWithDrafts.collectAsState(persistentSetOf())
    // Read inbox-wide unread preferences once instead of collecting them separately in every row.
    val unreadCountPreferences = RoomUnreadCountPreferences(
        allowSilentUnreadCount = ScPrefs.RENDER_SILENT_UNREAD.value(),
        clientGeneratedUnreadCounts = ScPrefs.CLIENT_GENERATED_UNREAD_COUNTS.value(),
        renderUnderestimates = ScPrefs.INDICATE_UNREAD_COUNT_UNDERESTIMATES.value(),
        dualMentionUnreadCounts = ScPrefs.DUAL_MENTION_UNREAD_COUNTS.value(),
    )

    FocusContainer(
        LocalSearchProvider provides viewModel,
        LocalKeyboardActionProvider provides viewModel.hierarchicalKeyboardActionProvider(),
        LocalListActionProvider provides rememberListActions(listState),
        // The status-bar inset must be painted with the same surface as the inbox.
        // Apply the background before consuming the system inset for edge-to-edge.
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ),
        role = FocusRole.DESTINATION_ROOT_CONTAINER,
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            val compact = maxWidth < Dimens.compactActionBarThreshold
            val roomsState = viewModel.filteredRooms.collectAsState().value
            if (roomsState != null && (preferredAccount != null || roomsState.rooms.isEmpty())) {
                LaunchedEffect(Unit) { InboxFirstContent.markRendered() }
            }
            val navigationBottomPadding = WindowInsets.navigationBars
                .asPaddingValues()
                .calculateBottomPadding()
            val imeBottomPadding = WindowInsets.ime
                .asPaddingValues()
                .calculateBottomPadding()
            val compactSearchBottomPadding = imeAwareBottomPadding(navigationBottomPadding, imeBottomPadding)

            Column(
                Modifier
                    .fillMaxSize()
                    .background(if (compact) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainer)
                    .padding(top = if (compact) 0.dp else Dimens.listPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (ScPrefs.SHOW_DEV_INFOS.value()) {
                    DiagnosticsRow(Modifier.fillMaxWidth())
                }

                val rooms = if (showMessages) persistentListOf() else roomsState?.rooms
                val messageResults = viewModel.messageResults.collectAsState().value
                val messages = messageResults.messages.takeIf { showMessages }.orEmpty()
                val roomsByRoomId = viewModel.roomsByRoomId.collectAsState().value
                val dmsByHeroes = viewModel.dmsByHeroes.collectAsState().value
                val needsAccountDisambiguation =
                    (accountsSorted?.count { it.isCurrentlyVisible } ?: 0) > 1

                LaunchedEffect(listState, rooms) {
                    snapshotFlow {
                        val visibleItems = listState.layoutInfo.visibleItemsInfo
                        if (visibleItems.isEmpty()) {
                            -1L
                        } else {
                            (visibleItems.first().index.toLong() shl 32) or
                                (visibleItems.last().index.toLong() and 0xffffffffL)
                        }
                    }
                        .debounce(200)
                        .collect { visibleRange ->
                            if (visibleRange < 0L || rooms == null) {
                                viewModel.onVisibleRoomsChanged(emptyList())
                            } else {
                                val firstVisible = (visibleRange shr 32).toInt().coerceAtLeast(0)
                                val lastVisible = visibleRange.toInt()
                                val fromIndex = firstVisible.coerceAtMost(rooms.size)
                                val toIndex = (lastVisible + 1).coerceIn(fromIndex, rooms.size)
                                viewModel.onVisibleRoomsChanged(rooms.subList(fromIndex, toIndex))
                            }
                        }
                }

                Surface(
                    modifier = contentModifier.fillMaxSize(),
                    // A rounded inset card exposes a contrasting strip beneath the
                    // Android status bar. Use a continuous flat sheet on phones.
                    shape = if (compact) RectangleShape else Dimens.Inbox.listSurfaceShape,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                    if (roomsState == null) {
                        InboxLoadingRows()
                    } else if (rooms.isNullOrEmpty() && messages.isEmpty()) {
                        EmptyListScreen(
                            title = Res.string.empty_screen_placeholder_inbox.toStringHolder(),
                            icon = rememberVectorPainter(Icons.Default.Inbox),
                            // Without a rendered term this shows that the search is still running.
                            renderedSearchTerm = roomsState.searchTerm.takeUnless { showMessages && messageResults.isSearching },
                            isLoading = false,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (accounts != null && accounts.isEmpty()) {
                                Text(
                                    stringResource(Res.string.action_account_management),
                                    color = MaterialTheme.scExposures.accentColor,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier
                                        .padding(Dimens.listPadding)
                                        .keyFocusable(
                                            role = FocusRole.AUX_ITEM,
                                            actionProvider = actionProvider(
                                                primaryAction = InteractionAction.Navigate {
                                                    Destination.AccountManagement()
                                                },
                                            ),
                                        ),
                                )
                            }
                        }
                    } else {
                        val pendingTransferHeight = remember { mutableIntStateOf(0) }
                        val extraContentPadding = LocalDensity.current.run {
                            PaddingValues(
                                top = pendingTransferHeight.intValue.toDp(),
                                bottom = KiteSearchBarReserve +
                                    if (offerMessageSearch) SearchModeButtonReserve else 0.dp,
                            )
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            state = listState,
                            contentPadding = WindowInsets.navigationBars
                                .only(WindowInsetsSides.Bottom)
                                .asPaddingValues() +
                                    extraContentPadding +
                                    PaddingValues(vertical = Dimens.Inbox.listContentPadding),
                        ) {
                            items(
                                rooms.orEmpty(),
                                key = { room -> Pair(room.sessionId, room.summary.roomId) },
                            ) { room ->
                                val needsDisambiguation = needsAccountDisambiguation &&
                                        (
                                                room.summary.isInvite() ||
                                                        (roomsByRoomId[room.summary.roomId]?.size ?: 0) > 1 ||
                                                        room.summary.isDm &&
                                                        (dmsByHeroes[room.summary.info.heroes]?.size ?: 0) > 1
                                                )
                                InboxRow(
                                    viewModel,
                                    room,
                                    hasDraft = room.key in drafts.value,
                                    user = remember(accounts) { accounts?.get(room.sessionId)?.user },
                                    needsAccountDisambiguation = needsDisambiguation,
                                    pendingForward = pendingForward,
                                    unreadCountPreferences = unreadCountPreferences,
                                    // A new chat fades into its slot while the existing keyed
                                    // rows slide together. Search results stay instantaneous.
                                    modifier = if (roomsState.searchTerm == null) {
                                        Modifier.animateItem(
                                            fadeInSpec = inboxRowEnterSpec,
                                            fadeOutSpec = inboxRowExitSpec,
                                            placementSpec = inboxRowPlacementSpec,
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                            }
                            if (messages.isNotEmpty()) {
                                items(
                                    messages,
                                    key = { found ->
                                        Triple(found.message.sessionId, found.message.result.roomId, found.message.result.eventId)
                                    },
                                    contentType = { "message" },
                                ) { found ->
                                    MessageSearchRow(found, roomsState.searchTerm.orEmpty())
                                }
                                item(key = "messages-end", contentType = "messages-end") {
                                    LaunchedEffect(messages.size) { viewModel.loadMoreMessageResults() }
                                }
                            }
                        }

                        if (pendingForward != null || incomingShare != null) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter),
                                contentAlignment = Alignment.Center,
                            ) {
                                val noticeModifier = Modifier
                                    .onGloballyPositioned {
                                        pendingTransferHeight.intValue = it.size.height
                                    }
                                    .padding(
                                        horizontal = Dimens.windowPadding,
                                        vertical = Dimens.listPadding,
                                    )
                                if (pendingForward != null) {
                                    MessageForwardNoticeCard(
                                        forward = pendingForward,
                                        modifier = noticeModifier,
                                    )
                                } else if (incomingShare != null) {
                                    IncomingShareNoticeCard(
                                        share = incomingShare,
                                        modifier = noticeModifier,
                                    )
                                }
                            }
                        } else {
                            SideEffect {
                                pendingTransferHeight.intValue = 0
                            }
                        }
                    }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = Dimens.windowPadding,
                        end = Dimens.windowPadding,
                        bottom = compactSearchBottomPadding,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.listPadding),
            ) {
                if (offerMessageSearch) {
                    SearchModeButton(
                        searchesMessages = showMessages,
                        onClick = { viewModel.setSearchesMessages(!showMessages) },
                    )
                }
                KiteInboxSearchBar(
                    viewModel = viewModel,
                    query = searchQuery,
                    account = preferredAccount,
                    // Accounts and rooms load separately; rooms without an account are still loading.
                    isLoading = roomsState == null || preferredAccount == null && roomsState.rooms.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

// Static placeholders sit exactly where the 80 dp inbox rows will be until the local SDK room list
// is ready. No shimmer, image loading, polling, or retained hidden conversations.
@Composable
private fun InboxLoadingRows() {
    val shade = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(
        Modifier.fillMaxSize()
            .padding(top = Dimens.Inbox.listContentPadding)
            .clearAndSetSemantics { },
    ) {
        repeat(8) {
            Row(
                Modifier.fillMaxWidth().height(Dimens.Inbox.rowMinHeight)
                    .padding(horizontal = Dimens.windowPadding, vertical = Dimens.Inbox.rowVerticalPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(Dimens.Inbox.avatar).clip(CircleShape).background(shade))
                Column(Modifier.padding(start = Dimens.Inbox.avatarItemPadding)) {
                    Box(Modifier.width(164.dp).height(14.dp).clip(RoundedCornerShape(4.dp)).background(shade))
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.width(224.dp).height(12.dp).clip(RoundedCornerShape(4.dp)).background(shade))
                }
            }
        }
    }
}
