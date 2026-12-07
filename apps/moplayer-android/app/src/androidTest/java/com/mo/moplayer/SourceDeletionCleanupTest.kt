package com.mo.moplayer

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mo.moplayer.data.local.MoPlayerDatabase
import com.mo.moplayer.data.local.entity.WatchHistoryEntity
import com.mo.moplayer.data.repository.IptvRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Deleting a source must not leave its titles in Continue watching or Favorites. */
@RunWith(AndroidJUnit4::class)
class SourceDeletionCleanupTest {

    @Test
    fun deletingASourceRemovesItsHistoryAndFavoritesOnly() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repository = (context.applicationContext as MoPlayerApp).iptvRepository
        val db = IptvRepository::class.java.getDeclaredField("database").run { isAccessible = true; get(repository) as MoPlayerDatabase }
        val previous = repository.getActiveServerSync()
        val playlist = "#EXTM3U\n#EXTINF:-1 group-title=\"Films\",Cleanup film\nhttp://127.0.0.1:18820/movie/1.mp4\n"
        val source = requireNotNull(repository.importM3uPlaylist(playlist, "Cleanup QA").data)
        // A different source whose id starts with the same digits must keep its entry.
        val neighbourId = "${source}0_7"
        val movie = repository.getRecentlyAddedMovies(source, 1).first().first()
        val mine = "${movie.movieId}_MOVIE"
        try {
            db.watchHistoryDao().insertOrUpdate(WatchHistoryEntity(mine, movie.movieId, "MOVIE", movie.name, null, 10_000, 100_000, false, System.currentTimeMillis()))
            db.watchHistoryDao().insertOrUpdate(WatchHistoryEntity("${neighbourId}_MOVIE", neighbourId, "MOVIE", "Neighbour", null, 10_000, 100_000, false, System.currentTimeMillis()))
            repository.toggleFavorite(source, movie.movieId, "movie", movie.name, null)
            assertEquals(1, db.favoriteDao().getAllFavorites(source).first().size)

            repository.deleteServer(source)

            assertNull(db.watchHistoryDao().getHistoryForContent(movie.movieId))
            assertNotNull(db.watchHistoryDao().getHistoryForContent(neighbourId))
            assertEquals(0, db.favoriteDao().getAllFavorites(source).first().size)
        } finally {
            db.watchHistoryDao().deleteById(mine)
            db.watchHistoryDao().deleteById("${neighbourId}_MOVIE")
            runCatching { repository.deleteServer(source) }
            previous?.let { repository.setActiveServer(it.id) }
        }
    }

    @Test
    fun leftoversOfSourcesDeletedEarlierArePruned() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repository = (context.applicationContext as MoPlayerApp).iptvRepository
        val db = IptvRepository::class.java.getDeclaredField("database").run { isAccessible = true; get(repository) as MoPlayerDatabase }
        val orphan = "987654321_42"
        val byUrl = "http://example.invalid/movie_1.mp4"
        try {
            db.watchHistoryDao().insertOrUpdate(WatchHistoryEntity("${orphan}_MOVIE", orphan, "MOVIE", "Gone", null, 1, 10, false, 1L))
            db.watchHistoryDao().insertOrUpdate(WatchHistoryEntity("url_MOVIE", byUrl, "MOVIE", "By URL", null, 1, 10, false, 1L))
            repository.pruneOrphanedPersonalData()
            assertNull(db.watchHistoryDao().getHistoryForContent(orphan))
            assertNotNull("Entries keyed by a stream URL are not source-scoped", db.watchHistoryDao().getHistoryForContent(byUrl))
        } finally {
            db.watchHistoryDao().deleteById("${orphan}_MOVIE")
            db.watchHistoryDao().deleteById("url_MOVIE")
        }
    }
}
