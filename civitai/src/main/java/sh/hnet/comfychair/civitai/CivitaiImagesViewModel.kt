package sh.hnet.comfychair.civitai

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What a failed page load was: the server unreachable, or an answer the app didn't expect. */
enum class CivitaiFeedError { NETWORK, UNEXPECTED }

/** Everything the Civitai screen shows at once. */
@Immutable
data class CivitaiFeedState(
    val sort: CivitaiSort = CivitaiSort.HOT,
    val images: List<CivitaiImage> = emptyList(),
    /** A page is loading; the screen shows its spinner over or instead of [images]. */
    val loading: Boolean = false,
    /** The loading page is appended to [images] (scrolling on), not replacing them. */
    val loadingMore: Boolean = false,
    /** The last page failed; null while things are fine. */
    val error: CivitaiFeedError? = null,
    /** The API offered a next page. */
    val canLoadMore: Boolean = false,
)

/**
 * Loads Civitai's public image feed for [CivitaiScreen]: one page up front, more as the grid is
 * scrolled to its end, a fresh page for a sort change, a refresh or a settings change.
 */
class CivitaiImagesViewModel : ViewModel() {
    private val _state = MutableStateFlow(CivitaiFeedState())
    val state: StateFlow<CivitaiFeedState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var cursor: String? = null
    private var lastLoadReplaced = true
    private var apiKey = ""
    private var includeNsfw = false
    private var started = false

    /**
     * Loads the feed under [apiKey] — sent to civitai.com as a Bearer token when set — and
     * [includeNsfw], the feed's NSFW filter. The screen calls this once at start and whenever the
     * tab's settings change; the feed restarts from its first page under the new settings.
     */
    fun applySettings(apiKey: String, includeNsfw: Boolean) {
        if (started && apiKey == this.apiKey && includeNsfw == this.includeNsfw) return
        started = true
        this.apiKey = apiKey
        this.includeNsfw = includeNsfw
        cursor = null
        _state.update { it.copy(images = emptyList(), canLoadMore = false) }
        startLoad(replace = true)
    }

    /** Shows [sort]'s feed from its first page, dropping the current one. */
    fun setSort(sort: CivitaiSort) {
        if (sort == _state.value.sort) return
        cursor = null
        _state.update { it.copy(sort = sort, images = emptyList(), canLoadMore = false) }
        startLoad(replace = true)
    }

    /** Loads the current sort's first page again, keeping what's shown until it arrives. */
    fun refresh() = startLoad(replace = true)

    /** Tries the failed load again, as it was tried before (first page or next page). */
    fun retry() = startLoad(replace = lastLoadReplaced)

    /** Loads the page after what's shown, when the API offered one and none is loading. */
    fun loadMore() {
        val state = _state.value
        if (state.canLoadMore && !state.loading && !state.loadingMore) startLoad(replace = false)
    }

    private fun startLoad(replace: Boolean) {
        loadJob?.cancel()
        lastLoadReplaced = replace
        val sort = _state.value.sort
        _state.update { it.copy(loading = true, loadingMore = !replace, error = null) }
        loadJob = viewModelScope.launch {
            runCatching { CivitaiApi.fetchPage(sort, cursor, apiKey, includeNsfw) }.fold(
                onSuccess = { page ->
                    cursor = page.nextCursor
                    _state.update { state ->
                        state.copy(
                            images = (if (replace) page.images else state.images + page.images)
                                .distinctBy { it.id },
                            loading = false,
                            loadingMore = false,
                            error = null,
                            canLoadMore = page.nextCursor != null,
                        )
                    }
                    // A page whose images were all filtered out (the feed keeps only those with
                    // generation metadata) leaves the grid as it was; carry on to the next page
                    // rather than stalling the footer's load-more
                    if (!replace && page.images.isEmpty() && page.nextCursor != null) startLoad(replace = false)
                },
                onFailure = { error ->
                    _state.update { state ->
                        state.copy(
                            loading = false,
                            loadingMore = false,
                            error = if (error is CivitaiApiException && error.network) {
                                CivitaiFeedError.NETWORK
                            } else {
                                CivitaiFeedError.UNEXPECTED
                            },
                            canLoadMore = if (replace) false else state.canLoadMore,
                        )
                    }
                },
            )
        }
    }
}