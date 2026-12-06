package com.mo.moplayer.ui.search

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mo.moplayer.data.local.entity.ChannelEntity
import com.mo.moplayer.data.local.entity.MovieEntity
import com.mo.moplayer.data.local.entity.SeriesEntity
import com.mo.moplayer.data.repository.IptvRepository
import com.mo.moplayer.data.repository.ServerScope
import com.mo.moplayer.data.repository.UnifiedContentType
import com.mo.moplayer.data.repository.UnifiedSearchFilters
import com.mo.moplayer.util.SearchHistoryManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: IptvRepository,
    private val searchHistoryManager: SearchHistoryManager
) : ViewModel() {

    private val _searchResults = MutableLiveData<List<SearchResult>>()
    val searchResults: LiveData<List<SearchResult>> = _searchResults

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _searchQuery = MutableLiveData("")
    val searchQuery: LiveData<String> = _searchQuery

    private val _selectedFilter = MutableLiveData(SearchFilter.ALL)
    val selectedFilter: LiveData<SearchFilter> = _selectedFilter

    private val _resultsCount = MutableLiveData(0)
    val resultsCount: LiveData<Int> = _resultsCount

    private var searchJob: Job? = null
    private var serverId: Long = 0

    init {
        loadServerId()
    }

    private fun loadServerId() {
        viewModelScope.launch(Dispatchers.IO) {
            searchHistoryManager.prewarm()
            repository.getActiveServer().first()?.let { server ->
                serverId = server.id
            }
        }
    }

    fun search(query: String) {
        _searchQuery.value = query
        
        // Cancel previous search
        searchJob?.cancel()
        
        if (query.isBlank()) {
            _searchResults.value = emptyList()
            _resultsCount.value = 0
            return
        }
        
        // Debounce search
        searchJob = viewModelScope.launch {
            delay(250) // Wait for user to stop typing
            performSearch(query)
        }
    }

    fun commitSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.length >= 2) {
            searchHistoryManager.addToHistory(trimmed)
        }
    }

    private suspend fun performSearch(query: String) {
        _isLoading.value = true
        val filter = _selectedFilter.value ?: SearchFilter.ALL

        try {
            val sortedResults = withContext(Dispatchers.IO) {
                val activeServerId = serverId.takeIf { it > 0L }
                    ?: repository.getActiveServerSync()?.id?.also { serverId = it }
                    ?: return@withContext emptyList()

                val cleanQuery = query.trim()
                val filters = UnifiedSearchFilters(
                    includeLive = filter == SearchFilter.ALL || filter == SearchFilter.CHANNELS,
                    includeMovies = filter == SearchFilter.ALL || filter == SearchFilter.MOVIES,
                    includeSeries = filter == SearchFilter.ALL || filter == SearchFilter.SERIES,
                    includeEpisodes = false,
                    includeFavorites = false,
                    includeHistory = false
                )

                val hits = repository.searchUnified(
                    query = cleanQuery,
                    filters = filters,
                    serverScope = ServerScope.ACTIVE,
                    limit = 100
                )

                val results = if (hits.isNotEmpty()) {
                    val channelIds = hits.filter { it.contentType == UnifiedContentType.CHANNEL }.map { it.contentId }
                    val movieIds = hits.filter { it.contentType == UnifiedContentType.MOVIE }.map { it.contentId }
                    val seriesIds = hits.filter { it.contentType == UnifiedContentType.SERIES }.map { it.contentId }

                    val channelMap = repository.getChannelsByIds(channelIds).associateBy { it.channelId }
                    val movieMap = repository.getMoviesByIds(movieIds).associateBy { it.movieId }
                    val seriesMap = repository.getSeriesByIds(seriesIds).associateBy { it.seriesId }

                    hits.mapNotNull { hit ->
                        when (hit.contentType) {
                            UnifiedContentType.CHANNEL -> channelMap[hit.contentId]?.let { SearchResult.Channel(it) }
                            UnifiedContentType.MOVIE -> movieMap[hit.contentId]?.let { SearchResult.Movie(it) }
                            UnifiedContentType.SERIES -> seriesMap[hit.contentId]?.let { SearchResult.Series(it) }
                            else -> null
                        }
                    }
                } else {
                    // Fallback to bounded LIKE queries for mid-word substrings (e.g., "flix").
                    val fallback = mutableListOf<SearchResult>()
                    val perTypeLimit = 50
                    if (filters.includeLive) {
                        fallback.addAll(
                            repository.searchChannelsLimited(activeServerId, cleanQuery, perTypeLimit)
                                .map { SearchResult.Channel(it) }
                        )
                    }
                    if (filters.includeMovies) {
                        fallback.addAll(
                            repository.searchMoviesLimited(activeServerId, cleanQuery, perTypeLimit)
                                .map { SearchResult.Movie(it) }
                        )
                    }
                    if (filters.includeSeries) {
                        fallback.addAll(
                            repository.searchSeriesLimited(activeServerId, cleanQuery, perTypeLimit)
                                .map { SearchResult.Series(it) }
                        )
                    }
                    fallback
                }

                results.sortedByDescending { result ->
                    val name = when (result) {
                        is SearchResult.Channel -> result.channel.name
                        is SearchResult.Movie -> result.movie.name
                        is SearchResult.Series -> result.series.name
                    }
                    when {
                        name.equals(cleanQuery, ignoreCase = true) -> 3
                        name.startsWith(cleanQuery, ignoreCase = true) -> 2
                        name.contains(cleanQuery, ignoreCase = true) -> 1
                        else -> 0
                    }
                }
            }

            _searchResults.value = sortedResults
            _resultsCount.value = sortedResults.size
        } catch (e: Exception) {
            _searchResults.value = emptyList()
            _resultsCount.value = 0
        } finally {
            _isLoading.value = false
        }
    }

    /** Most recent first, as stored by [SearchHistoryManager]; shown while the query is empty. */
    fun recentSearches(limit: Int = 8): List<String> = searchHistoryManager.getCachedHistoryOrEmpty().take(limit)

    fun setFilter(filter: SearchFilter) {
        _selectedFilter.value = filter
        // Re-run search with new filter
        _searchQuery.value?.let { query ->
            if (query.isNotBlank()) {
                searchJob?.cancel()
                searchJob = viewModelScope.launch {
                    performSearch(query)
                }
            }
        }
    }

    enum class SearchFilter {
        ALL, CHANNELS, MOVIES, SERIES
    }

    sealed class SearchResult {
        data class Channel(val channel: ChannelEntity) : SearchResult()
        data class Movie(val movie: MovieEntity) : SearchResult()
        data class Series(val series: SeriesEntity) : SearchResult()
    }
}
