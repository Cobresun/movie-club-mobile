package cobresun.movieclub.app.reviews.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cobresun.movieclub.app.core.domain.AsyncResult
import cobresun.movieclub.app.core.domain.toAsyncResult
import cobresun.movieclub.app.reviews.domain.Gif
import cobresun.movieclub.app.reviews.domain.GifRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GifPickerState(
    val query: String = "",
    val results: AsyncResult<List<Gif>> = AsyncResult.Loading,
    /** A new search is on its way while the previous results stay up. */
    val isRefreshing: Boolean = false,
)

/**
 * The GIF picker (web `GifPicker`): GIPHY's trending GIFs until the member types, then
 * search, debounced so each keystroke isn't its own call against the key's hourly limit.
 */
@OptIn(FlowPreview::class)
class GifPickerViewModel(private val repository: GifRepository) : ViewModel() {
    private val _state = MutableStateFlow(GifPickerState())
    val state = _state.asStateFlow()

    /** Whether the comment box offers GIFs at all (the build has a GIPHY key). */
    val isAvailable: Boolean get() = repository.isAvailable

    private val queries = MutableStateFlow("")
    private var started = false

    /** The picker opened: start from trending each time, like web's fresh picker. */
    fun open() {
        _state.update { it.copy(query = "") }
        queries.value = ""
        if (!started) {
            started = true
            viewModelScope.launch {
                queries
                    .map { it.trim() }
                    .debounce { if (it.isEmpty()) 0L else DEBOUNCE_MS }
                    .distinctUntilChanged()
                    .collectLatest { load(it) }
            }
        }
    }

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
        queries.value = query
    }

    fun retry() {
        viewModelScope.launch { load(queries.value.trim()) }
    }

    private suspend fun load(query: String) {
        // Keep the last results up while the next ones load, so the grid doesn't flash.
        _state.update {
            if (it.results is AsyncResult.Success) it.copy(isRefreshing = true) else it.copy(results = AsyncResult.Loading)
        }
        val result = repository.search(query).toAsyncResult()
        _state.update { it.copy(results = result, isRefreshing = false) }
    }

    private companion object {
        const val DEBOUNCE_MS = 300L
    }
}
