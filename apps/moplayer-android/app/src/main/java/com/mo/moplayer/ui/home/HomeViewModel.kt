package com.mo.moplayer.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mo.moplayer.R
import com.mo.moplayer.data.local.entity.*
import com.mo.moplayer.data.repository.IptvRepository
import com.mo.moplayer.data.repository.WatchHistoryRepository
import com.mo.moplayer.util.ContentChangeSummary
import com.mo.moplayer.util.SmartRefreshManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: IptvRepository,
    private val watchHistoryRepository: WatchHistoryRepository,
    @ApplicationContext private val context: android.content.Context
) : ViewModel() {
    
    // Using StateFlow for smoother reactive updates
    private val _contentRows = MutableStateFlow<List<ContentRow>>(emptyList())
    val contentRowsFlow: StateFlow<List<ContentRow>> = _contentRows.asStateFlow()
    
    // Keep LiveData for backward compatibility
    private val _contentRowsLiveData = MutableLiveData<List<ContentRow>>()
    val contentRows: LiveData<List<ContentRow>> = _contentRowsLiveData
    
    private val _activeServer = MutableStateFlow<ServerEntity?>(null)
    val activeServer: StateFlow<ServerEntity?> = _activeServer.asStateFlow()

    private val _dashboardState = MutableStateFlow(HomeDashboardState())
    val dashboardState: StateFlow<HomeDashboardState> = _dashboardState.asStateFlow()
    
    // Keep LiveData version for backward compatibility
    private val _activeServerLiveData = MutableLiveData<ServerEntity?>()
    val activeServerLiveData: LiveData<ServerEntity?> = _activeServerLiveData
    
    private val _isLoading = MutableStateFlow(false)
    val isLoadingFlow: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    // Keep LiveData for backward compatibility
    private val _isLoadingLiveData = MutableLiveData(false)
    val isLoading: LiveData<Boolean> = _isLoadingLiveData
    
    // New content notification
    private val _newContentAvailable = MutableSharedFlow<ContentChangeSummary>()
    val newContentAvailable: SharedFlow<ContentChangeSummary> = _newContentAvailable.asSharedFlow()
    private var contentObserverJob: Job? = null
    private var secondaryObserverJob: Job? = null
    private var subscriptionRefreshed = false

    /**
     * Re-authenticate the active source once per app session so a renewed (or newly lapsed)
     * subscription is reflected immediately on Home — the active-server Room flow then refreshes
     * the expiry chip and the expired dialog automatically. Lightweight and failure-safe.
     */
    fun refreshSubscriptionOnce() {
        if (subscriptionRefreshed) return
        subscriptionRefreshed = true
        viewModelScope.launch {
            runCatching { repository.refreshActiveServerSubscription() }
        }
    }
    private val _selectedLens = MutableStateFlow(HomeLens.OVERVIEW)
    val selectedLens: StateFlow<HomeLens> = _selectedLens.asStateFlow()

    private val _featuredSpotlight = MutableStateFlow<ContentItem?>(null)
    val featuredSpotlight: StateFlow<ContentItem?> = _featuredSpotlight.asStateFlow()

    private val rowCache = linkedMapOf<String, ContentRow>()
    private val overviewRowOrder = listOf("recent_movies", "recent_series", "continue_watching")
    private val forYouRowOrder = listOf("featured_picks", "continue_watching", "next_episodes", "personalized_picks")
    private val liveAndSavedRowOrder = listOf("recent_channels", "favorites")

    init {
        observeContent()
    }

    fun selectLens(lens: HomeLens) {
        if (_selectedLens.value == lens) return
        _selectedLens.value = lens
        if (lens != HomeLens.OVERVIEW) {
            _activeServer.value?.let { startSecondaryObservers(it.id) }
        }
        publishRowsForActiveLens()
    }

    private fun activeRowOrder(): List<String> = when (_selectedLens.value) {
        HomeLens.OVERVIEW -> overviewRowOrder
        HomeLens.FOR_YOU -> forYouRowOrder
        HomeLens.LIVE_AND_SAVED -> liveAndSavedRowOrder
    }

    private fun publishRowsForActiveLens() {
        val rows = activeRowOrder().mapNotNull { rowCache[it] }
        if (rows == _contentRows.value) return
        _contentRows.value = rows
        _contentRowsLiveData.value = rows
        if (rows.isNotEmpty()) {
            setLoading(false)
        }
    }

    private fun observeContent() {
        viewModelScope.launch {
            var observedServerId: Long? = null
            var observedOnce = false
            repository.getActiveServer().collectLatest { server ->
                _activeServer.value = server
                _activeServerLiveData.value = server
                // The server row also changes when its subscription info or sync status is
                // refreshed; only a different source should rebuild the rows (otherwise Home
                // flickers empty and loses focus every time the account is re-checked).
                if (observedOnce && server?.id == observedServerId) {
                    // A sync-status update must not rebuild Home or repeat full catalog counts.
                    return@collectLatest
                }
                observedOnce = true
                observedServerId = server?.id
                contentObserverJob?.cancel()
                secondaryObserverJob?.cancel()
                secondaryObserverJob = null

                if (server == null) {
                    rowCache.clear()
                    _featuredSpotlight.value = null
                    _contentRows.value = emptyList()
                    _contentRowsLiveData.value = emptyList()
                    _dashboardState.value = HomeDashboardState()
                    _isLoading.value = false
                    _isLoadingLiveData.value = false
                    return@collectLatest
                }

                loadDashboardState(server)
                _contentRows.value = emptyList()
                _contentRowsLiveData.value = emptyList()
                _isLoading.value = true
                _isLoadingLiveData.value = true
                rowCache.clear()
                contentObserverJob = launch {
                    val localized = com.mo.moplayer.util.DisplayScale.localized(context)
                    val pendingSections = mutableSetOf(
                        "continue_watching",
                        "recent_movies",
                        "recent_series"
                    )
                    fun markPrimaryLoaded(section: String) {
                        if (pendingSections.remove(section) && pendingSections.isEmpty()) {
                            setLoading(false)
                        }
                    }

                    launch {
                        watchHistoryRepository.getHomeContinueWatchingFlow()
                            .distinctUntilChanged()
                            .collect { continueWatching ->
                                updateRow(
                                    key = "continue_watching",
                                    row = if (continueWatching.isNotEmpty()) {
                                        ContentRow(
                                            id = "continue_watching",
                                            title = localized.getString(R.string.section_continue_watching),
                                            items = withCatalogArtwork(continueWatching),
                                            type = ContentRowType.CONTINUE_WATCHING
                                        )
                                    } else null
                                )
                                markPrimaryLoaded("continue_watching")
                            }
                    }

                    launch {
                        repository.getRecentlyAddedMovies(server.id, 12)
                            .distinctUntilChanged()
                            .collect { recentMovies ->
                                updateRow(
                                    key = "recent_movies",
                                    row = if (recentMovies.isNotEmpty()) {
                                        ContentRow(
                                            id = "recent_movies",
                                            title = localized.getString(R.string.section_recently_added_movies),
                                            items = recentMovies.map { it.toContentItem() },
                                            type = ContentRowType.MOVIES
                                        )
                                    } else null
                                )
                                markPrimaryLoaded("recent_movies")
                            }
                    }

                    launch {
                        repository.getRecentlyAddedSeries(server.id, 12)
                            .distinctUntilChanged()
                            .collect { recentSeries ->
                                updateRow(
                                    key = "recent_series",
                                    row = if (recentSeries.isNotEmpty()) {
                                        ContentRow(
                                            id = "recent_series",
                                            title = localized.getString(R.string.section_recently_added_series),
                                            items = recentSeries.map { it.toContentItem() },
                                            type = ContentRowType.SERIES
                                        )
                                    } else null
                                )
                                markPrimaryLoaded("recent_series")
                            }
                    }

                    if (_selectedLens.value != HomeLens.OVERVIEW) {
                        startSecondaryObservers(server.id)
                    }
                }
            }
        }
    }

    private fun startSecondaryObservers(serverId: Long) {
        if (secondaryObserverJob?.isActive == true) return
        secondaryObserverJob = viewModelScope.launch {
            val localized = com.mo.moplayer.util.DisplayScale.localized(context)

            launch {
                repository.getAllFavorites(serverId)
                    .distinctUntilChanged()
                    .collect { favorites ->
                        updateRow(
                            key = "favorites",
                            row = if (favorites.isNotEmpty()) {
                                ContentRow(
                                    id = "favorites",
                                    title = localized.getString(R.string.section_favorites),
                                    items = favorites.take(16).map { it.toContentItem() },
                                    type = ContentRowType.FAVORITES
                                )
                            } else null
                        )
                    }
            }

            launch {
                combine(
                    repository.getTopRatedMovies(serverId, 12),
                    repository.getTopRatedSeries(serverId, 12),
                    repository.getRecentlyAddedMovies(serverId, 12),
                    repository.getRecentlyAddedSeries(serverId, 12)
                ) { topMovies, topSeries, recentMovies, recentSeries ->
                    val ratedBlend = interleaveContentItems(
                        topMovies.map { it.toContentItem() },
                        topSeries.map { it.toContentItem() }
                    ).take(12)
                    val fallbackBlend = interleaveContentItems(
                        recentMovies.map { it.toContentItem() },
                        recentSeries.map { it.toContentItem() }
                    ).take(12)
                    ratedBlend.ifEmpty { fallbackBlend }
                }
                    .distinctUntilChanged()
                    .collect { featuredItems ->
                        _featuredSpotlight.value = featuredItems.firstOrNull { !it.posterUrl.isNullOrBlank() } ?: featuredItems.firstOrNull()
                        updateRow(
                            key = "featured_picks",
                            row = if (featuredItems.isNotEmpty()) {
                                ContentRow(
                                    id = "featured_picks",
                                    title = localized.getString(R.string.section_featured),
                                    items = featuredItems,
                                    type = ContentRowType.MIXED
                                )
                            } else null
                        )
                    }
            }

            launch {
                combine(
                    watchHistoryRepository.getRecentHistoryFlow(20),
                    repository.getAllFavorites(serverId),
                    repository.getRecentlyAddedChannels(serverId, 12)
                ) { history, favorites, recentChannels ->
                    buildRecentChannelsRowItems(history, favorites, recentChannels)
                }
                    .distinctUntilChanged()
                    .collect { items ->
                        updateRow(
                            key = "recent_channels",
                            row = if (items.isNotEmpty()) {
                                ContentRow(
                                    id = "recent_channels",
                                    title = localized.getString(R.string.section_recent_channels),
                                    items = items,
                                    type = ContentRowType.CHANNELS
                                )
                            } else null
                        )
                    }
            }

            launch {
                watchHistoryRepository.getRecentHistoryFlow(20)
                    .distinctUntilChanged()
                    .collect { history ->
                        val nextEpisodes = buildNextEpisodeItems(history)
                        updateRow(
                            key = "next_episodes",
                            row = if (nextEpisodes.isNotEmpty()) {
                                ContentRow(
                                    id = "next_episodes",
                                    title = localized.getString(R.string.section_next_episodes),
                                    items = nextEpisodes,
                                    type = ContentRowType.MIXED
                                )
                            } else null
                        )
                    }
            }

            launch {
                combine(
                    watchHistoryRepository.getRecentHistoryFlow(20),
                    repository.getAllFavorites(serverId),
                    repository.getTopRatedMovies(serverId, 14),
                    repository.getTopRatedSeries(serverId, 14)
                ) { history, favorites, topMovies, topSeries ->
                    buildPersonalizedItems(history, favorites, topMovies, topSeries)
                }
                    .distinctUntilChanged()
                    .collect { picks ->
                        updateRow(
                            key = "personalized_picks",
                            row = if (picks.isNotEmpty()) {
                                ContentRow(
                                    id = "personalized_picks",
                                    title = localized.getString(R.string.section_personalized_picks),
                                    items = picks,
                                    type = ContentRowType.MIXED
                                )
                            } else null
                        )
                    }
            }
        }
    }

    private fun interleaveContentItems(first: List<ContentItem>, second: List<ContentItem>): List<ContentItem> {
        val out = ArrayList<ContentItem>(first.size + second.size)
        val maxLen = maxOf(first.size, second.size)
        for (i in 0 until maxLen) {
            first.getOrNull(i)?.let { out.add(it) }
            second.getOrNull(i)?.let { out.add(it) }
        }
        return out.distinctBy { "${it.type}_${it.id}" }
    }

    private suspend fun buildRecentChannelsRowItems(
        history: List<WatchHistoryEntity>,
        favorites: List<FavoriteEntity>,
        recentChannels: List<ChannelEntity>
    ): List<ContentItem> {
        val result = mutableListOf<ContentItem>()
        history.filter { it.type.equals("CHANNEL", true) || it.type.equals("LIVE", true) }
            .take(8)
            .forEach { entry ->
                val entity = repository.getChannelById(entry.contentId)
                if (entity != null) {
                    result.add(entity.toContentItem())
                } else {
                    result.add(
                        ContentItem(
                            id = entry.contentId,
                            title = entry.name,
                            posterUrl = entry.posterUrl,
                            type = ContentType.CHANNEL
                        )
                    )
                }
            }
        favorites.filter {
            it.contentType.equals("channel", true) || it.contentType.equals("live", true)
        }.take(6).forEach { fav ->
            result.add(fav.toContentItem())
        }
        recentChannels.forEach { channel ->
            result.add(channel.toContentItem())
        }
        return result.distinctBy { it.id }.take(12)
    }

    private suspend fun buildNextEpisodeItems(history: List<WatchHistoryEntity>): List<ContentItem> {
        val latestBySeries = history
            .filter {
                !it.seriesId.isNullOrBlank() &&
                    (it.type.equals("EPISODE", true) || it.type.equals("SERIES", true))
            }
            .distinctBy { it.seriesId }
            .take(8)

        val out = mutableListOf<ContentItem>()
        for (entry in latestBySeries) {
            val sId = entry.seriesId ?: continue
            val series = repository.getSeriesById(sId)
            val episodes = repository.getEpisodes(sId).first()
            if (episodes.isNotEmpty()) {
                val watchedIdx = episodes.indexOfFirst { ep ->
                    ep.episodeId == entry.contentId ||
                        (entry.seasonNumber != null && entry.episodeNumber != null &&
                            ep.seasonNumber == entry.seasonNumber && ep.episodeNumber == entry.episodeNumber)
                }
                val isFinished = entry.completed ||
                    (entry.durationMs > 0 && entry.positionMs >= (entry.durationMs * 0.90f))
                val target = when {
                    watchedIdx >= 0 && isFinished -> episodes.getOrNull(watchedIdx + 1)
                    watchedIdx >= 0 -> episodes.getOrNull(watchedIdx)
                    else -> episodes.firstOrNull()
                }
                if (target != null) {
                    val seriesLabel = series?.name ?: entry.seriesName ?: entry.name
                    out.add(
                        ContentItem(
                            id = target.episodeId,
                            title = "$seriesLabel • S${target.seasonNumber}E${target.episodeNumber}",
                            posterUrl = target.cover ?: series?.cover ?: entry.posterUrl,
                            type = ContentType.EPISODE,
                            streamUrl = target.streamUrl,
                            seriesId = target.seriesId,
                            seasonNumber = target.seasonNumber,
                            episodeNumber = target.episodeNumber
                        )
                    )
                    continue
                }
            }
            if (series != null) {
                out.add(series.toContentItem())
            }
        }
        return out
    }

    private suspend fun buildPersonalizedItems(
        history: List<WatchHistoryEntity>,
        favorites: List<FavoriteEntity>,
        topMovies: List<MovieEntity>,
        topSeries: List<SeriesEntity>
    ): List<ContentItem> {
        val watchedIds = history.map { it.contentId }.toHashSet()
        val watchedSeriesIds = history.mapNotNull { it.seriesId }.toHashSet()
        val preferredGenres = mutableSetOf<String>()

        history.take(8).forEach { entry ->
            if (entry.type.equals("MOVIE", true)) {
                repository.getMovieById(entry.contentId)?.genre?.split(",", "/", "|")
                    ?.map { it.trim().lowercase() }
                    ?.filter { it.isNotBlank() }
                    ?.let { preferredGenres.addAll(it) }
            } else if (!entry.seriesId.isNullOrBlank()) {
                repository.getSeriesById(entry.seriesId)?.genre?.split(",", "/", "|")
                    ?.map { it.trim().lowercase() }
                    ?.filter { it.isNotBlank() }
                    ?.let { preferredGenres.addAll(it) }
            }
        }
        favorites.take(8).forEach { fav ->
            if (fav.contentType.equals("movie", true)) {
                repository.getMovieById(fav.contentId)?.genre?.split(",", "/", "|")
                    ?.map { it.trim().lowercase() }
                    ?.filter { it.isNotBlank() }
                    ?.let { preferredGenres.addAll(it) }
            } else if (fav.contentType.equals("series", true)) {
                repository.getSeriesById(fav.contentId)?.genre?.split(",", "/", "|")
                    ?.map { it.trim().lowercase() }
                    ?.filter { it.isNotBlank() }
                    ?.let { preferredGenres.addAll(it) }
            }
        }

        val scoredMovies = topMovies
            .filterNot { watchedIds.contains(it.movieId) }
            .sortedByDescending { movie ->
                val genreMatch = movie.genre?.split(",", "/", "|")
                    ?.count { preferredGenres.contains(it.trim().lowercase()) } ?: 0
                (genreMatch * 5.0) + (movie.rating ?: 0.0)
            }
            .map { it.toContentItem() }

        val scoredSeries = topSeries
            .filterNot { it.seriesId in watchedIds || it.seriesId in watchedSeriesIds }
            .sortedByDescending { series ->
                val genreMatch = series.genre?.split(",", "/", "|")
                    ?.count { preferredGenres.contains(it.trim().lowercase()) } ?: 0
                (genreMatch * 5.0) + (series.rating ?: 0.0)
            }
            .map { it.toContentItem() }

        return interleaveContentItems(scoredMovies, scoredSeries).take(12)
    }

    private fun updateRow(key: String, row: ContentRow?) {
        if (row == null) {
            rowCache.remove(key)
        } else {
            rowCache[key] = row
        }
        if (key in activeRowOrder()) {
            publishRowsForActiveLens()
        }
    }

    private fun setLoading(isLoading: Boolean) {
        _isLoading.value = isLoading
        _isLoadingLiveData.value = isLoading
    }

    private fun loadDashboardState(server: ServerEntity) {
        viewModelScope.launch {
            val syncState = repository.getServerSyncState(server.id)
            val snapshot = if (syncState == null) repository.getContentSnapshot(server.id) else null
            if (_activeServer.value?.id != server.id) return@launch
            _dashboardState.value = HomeDashboardState(
                sourceName = com.mo.moplayer.data.util.ProviderSourceUrlParser.displayName(server.name, server.serverUrl),
                sourceType = server.serverType,
                isActive = server.isActive,
                liveCount = syncState?.totalChannels ?: snapshot?.channelsCount ?: 0,
                movieCount = syncState?.totalMovies ?: snapshot?.moviesCount ?: 0,
                seriesCount = syncState?.totalSeries ?: snapshot?.seriesCount ?: 0,
                categoryCount = syncState?.totalCategories ?: snapshot?.categoriesCount ?: 0,
                lastRefreshAt = syncState?.lastSyncAt,
                syncStatus = syncState?.lastStatus ?: "IDLE"
            )
        }
    }
    
    fun refreshContent() {
        viewModelScope.launch {
            _isLoading.value = true
            _isLoadingLiveData.value = true
            
            val server = repository.getActiveServerSync()
            if (server != null) {
                // Refresh data from server
                repository.fetchAndSaveMovies(server)
                repository.fetchAndSaveSeries(server)
            }

            _isLoading.value = false
            _isLoadingLiveData.value = false
        }
    }
    
    /**
     * Notify about new content (called from SmartRefreshManager via Activity)
     */
    fun notifyNewContent(changes: ContentChangeSummary) {
        viewModelScope.launch {
            _newContentAvailable.emit(changes)
        }
    }
    
    // Surprise Me
    private val _surpriseEvent = MutableSharedFlow<ContentItem>()
    val surpriseEvent: SharedFlow<ContentItem> = _surpriseEvent.asSharedFlow()
    
    fun onSurpriseMeClicked() {
        viewModelScope.launch {
            val server = _activeServer.value ?: return@launch
            val movie = repository.getRandomMovie(server.id)
            if (movie != null) {
                _surpriseEvent.emit(movie.toContentItem())
                return@launch
            }

            val recentSeries = repository.getRecentlyAddedSeries(server.id, 1).firstOrNull().orEmpty()
            if (recentSeries.isNotEmpty()) {
                _surpriseEvent.emit(recentSeries.first().toContentItem())
                return@launch
            }

            val recentChannels = repository.getRecentlyAddedChannels(server.id, 1).firstOrNull().orEmpty()
            if (recentChannels.isNotEmpty()) {
                _surpriseEvent.emit(recentChannels.first().toContentItem())
            }
        }
    }
    
    // Extension functions to convert entities to ContentItem
    private fun MovieEntity.toContentItem() = ContentItem(
        id = movieId,
        title = name,
        posterUrl = streamIcon,
        rating = rating,
        type = ContentType.MOVIE,
        streamUrl = streamUrl,
        year = year?.takeIf { it.isNotBlank() } ?: releaseDate?.take(4)?.takeIf { it.isNotBlank() },
        genre = genre?.takeIf { it.isNotBlank() },
        plot = plot?.takeIf { it.isNotBlank() },
        duration = duration?.takeIf { it.isNotBlank() },
        backdropUrl = backdrop?.takeIf { it.isNotBlank() }
    )
    
    private fun SeriesEntity.toContentItem() = ContentItem(
        id = seriesId,
        title = name,
        posterUrl = cover,
        rating = rating,
        type = ContentType.SERIES,
        year = releaseDate?.take(4)?.takeIf { it.isNotBlank() },
        genre = genre?.takeIf { it.isNotBlank() },
        plot = plot?.takeIf { it.isNotBlank() },
        backdropUrl = backdrop?.takeIf { it.isNotBlank() }
    )

    private fun ChannelEntity.toContentItem() = ContentItem(
        id = channelId,
        title = name,
        posterUrl = streamIcon,
        type = ContentType.CHANNEL,
        streamUrl = streamUrl
    )
    
    /**
     * Playback started from some screens saves no poster with the progress. Fill the gap from the
     * catalog (film poster, or the series cover for an episode) instead of showing an empty card.
     */
    private suspend fun withCatalogArtwork(history: List<WatchHistoryEntity>): List<ContentItem> {
        val items = history.map { it.toContentItem() }
        val missing = history.filter { it.posterUrl.isNullOrBlank() }
        if (missing.isEmpty()) return items
        val movieArt = runCatching {
            repository.getMoviesByIds(missing.filter { it.type.equals("MOVIE", true) }.map { it.contentId })
                .associate { it.movieId to (it.streamIcon?.takeIf(String::isNotBlank) ?: it.backdrop) }
        }.getOrDefault(emptyMap())
        val seriesArt = runCatching {
            repository.getSeriesByIds(missing.mapNotNull { it.seriesId }.distinct())
                .associate { it.seriesId to (it.cover?.takeIf(String::isNotBlank) ?: it.backdrop) }
        }.getOrDefault(emptyMap())
        return items.mapIndexed { i, item ->
            if (!item.posterUrl.isNullOrBlank()) item
            else item.copy(posterUrl = movieArt[history[i].contentId] ?: history[i].seriesId?.let { seriesArt[it] })
        }
    }

    private fun WatchHistoryEntity.toContentItem() = ContentItem(
        id = contentId,
        title = name,
        posterUrl = posterUrl,
        type = if (type.equals("MOVIE", ignoreCase = true)) ContentType.MOVIE else ContentType.EPISODE,
        streamUrl = null,
        progress = if (durationMs > 0) ((positionMs * 100) / durationMs).toInt() else 0,
        savedPosition = positionMs,
        seriesId = seriesId,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber
    )

    private fun FavoriteEntity.toContentItem(): ContentItem {
        val normalizedType = contentType.lowercase()
        return ContentItem(
            id = contentId,
            title = name,
            posterUrl = iconUrl,
            type = when (normalizedType) {
                "channel", "live" -> ContentType.CHANNEL
                "series" -> ContentType.SERIES
                else -> ContentType.MOVIE
            },
            favoriteId = id
        )
    }

}

// Data classes for UI
data class ContentRow(
    val id: String,
    val title: String,
    val items: List<ContentItem>,
    val type: ContentRowType
)

data class ContentItem(
    val id: String,
    val title: String,
    val posterUrl: String? = null,
    val rating: Double? = null,
    val type: ContentType,
    val streamUrl: String? = null,
    val progress: Int? = null, // For continue watching (0-100)
    val savedPosition: Long? = null, // Resume position in ms
    val seriesId: String? = null, // For episodes
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val favoriteId: Long? = null,
    val year: String? = null,
    val genre: String? = null,
    val plot: String? = null,
    val duration: String? = null,
    val backdropUrl: String? = null
)

data class HomeDashboardState(
    val sourceName: String? = null,
    val sourceType: String? = null,
    val isActive: Boolean = false,
    val liveCount: Int = 0,
    val movieCount: Int = 0,
    val seriesCount: Int = 0,
    val categoryCount: Int = 0,
    val lastRefreshAt: Long? = null,
    val syncStatus: String = "IDLE"
)

enum class HomeLens {
    OVERVIEW, FOR_YOU, LIVE_AND_SAVED
}

enum class ContentRowType {
    MOVIES, SERIES, CHANNELS, FAVORITES, MIXED, CONTINUE_WATCHING
}

enum class ContentType {
    MOVIE, SERIES, CHANNEL, EPISODE
}
