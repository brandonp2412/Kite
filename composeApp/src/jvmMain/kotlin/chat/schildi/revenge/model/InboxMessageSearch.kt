package chat.schildi.revenge.model

import chat.schildi.revenge.CombinedSessions
import co.touchlab.kermit.Logger
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.matrix.api.search.MessageSearch
import io.element.android.libraries.matrix.api.search.MessageSearchPaginationState
import io.element.android.libraries.matrix.api.search.MessageSearchResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Shorter terms match far too much to be useful. */
internal const val MIN_MESSAGE_SEARCH_LENGTH = 2

private const val TYPING_DEBOUNCE_MS = 200L

/** Hides the gap between a new search clearing the old results and delivering its own. */
private const val EMPTY_RESULTS_DEBOUNCE_MS = 150L

data class ScopedMessageSearchResult(
    val sessionId: SessionId,
    val result: MessageSearchResult,
) {
    val roomKey = ScopedRoomKey(sessionId, result.roomId)
}

data class InboxMessageSearchState(
    val results: List<ScopedMessageSearchResult> = emptyList(),
    val isSearching: Boolean = false,
)

internal fun String?.toMessageSearchTerm(): String? =
    this?.trim()?.takeIf { it.length >= MIN_MESSAGE_SEARCH_LENGTH }

/**
 * Searches the local message index of every account in [combinedSessions]. Holds SDK resources only
 * while there is something to search for.
 */
class InboxMessageSearch(combinedSessions: CombinedSessions, searchTerm: Flow<String?>) {
    private val log = Logger.withTag("InboxMessageSearch")
    private val term = searchTerm.map { it.toMessageSearchTerm() }.distinctUntilChanged()
    private val activeSearches = MutableStateFlow<List<MessageSearch>>(emptyList())

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    val state: Flow<InboxMessageSearchState> = term.map { it != null }
        .distinctUntilChanged()
        .flatMapLatest { active ->
            if (active) {
                combinedSessions.flatMapLatest { sessions ->
                    searchSessions(sessions.map { it.client }.filter { it.isMessageSearchAvailable })
                }
            } else {
                // Nothing has been searched yet, so this must not read as "no results".
                flowOf(InboxMessageSearchState(isSearching = true))
            }
        }
        .debounce { if (it.isSearching && it.results.isEmpty()) EMPTY_RESULTS_DEBOUNCE_MS else 0L }

    @OptIn(FlowPreview::class)
    private fun searchSessions(clients: List<MatrixClient>): Flow<InboxMessageSearchState> {
        if (clients.isEmpty()) return flowOf(InboxMessageSearchState())
        return channelFlow {
            val searches = clients.map { it.messageSearchService.createMessageSearch(this) }
            val completedTerm = MutableStateFlow<String?>(null)
            activeSearches.value = searches
            launch {
                val resultsPerSession = clients.zip(searches) { client, search ->
                    combine(search.results, search.paginationState, client.ignoredUsersFlow) { results, pagination, ignored ->
                        InboxMessageSearchState(
                            results = results
                                .filter { it.senderId !in ignored }
                                .map { ScopedMessageSearchResult(client.sessionId, it) },
                            isSearching = pagination is MessageSearchPaginationState.Loading,
                        )
                    }
                }
                combine(combine(resultsPerSession) { it.toList() }, term, completedTerm) { sessions, term, completed ->
                    InboxMessageSearchState(
                        results = sessions.flatMap { it.results }.sortedByDescending { it.result.timestamp },
                        isSearching = term != completed || sessions.any { it.isSearching },
                    )
                }.collect(::send)
            }
            term.debounce(TYPING_DEBOUNCE_MS).collectLatest { query ->
                if (query == null) return@collectLatest
                searches.forEach { search ->
                    search.setQuery(query).onFailure { log.e("Message search failed", it) }
                }
                completedTerm.value = query
            }
        }
    }

    suspend fun loadMore() {
        activeSearches.value.forEach { search ->
            search.paginate().onFailure { log.e("Failed to load more search results", it) }
        }
    }
}
