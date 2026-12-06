package com.mo.moplayer

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mo.moplayer.data.local.MoPlayerDatabase
import com.mo.moplayer.data.local.entity.MovieEntity
import com.mo.moplayer.data.local.entity.SeriesEntity
import com.mo.moplayer.data.local.entity.ServerEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ServerOrderingAndMigrationTest {

    @Test
    fun movieAndSeriesCatalogQueriesPreserveServerOrderWhileRecentlyAddedUsesTimestamp() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, MoPlayerDatabase::class.java).build()
        try {
            val serverId = db.serverDao().insertServer(
                ServerEntity(
                    name = "Order QA",
                    serverUrl = "http://example.com",
                    username = "",
                    password = "",
                    serverType = "xtream",
                    isActive = true
                )
            )
            db.movieDao().insertMovies(
                listOf(
                    MovieEntity("${serverId}_1", serverId, 1, "Zulu First", "http://example.com/1.mp4", addedTimestamp = 100L, serverOrder = 1),
                    MovieEntity("${serverId}_2", serverId, 2, "Alpha Second", "http://example.com/2.mp4", addedTimestamp = 300L, serverOrder = 2),
                    MovieEntity("${serverId}_3", serverId, 3, "Unordered Newest", "http://example.com/3.mp4", addedTimestamp = 500L, serverOrder = 0)
                )
            )
            db.seriesDao().insertSeries(
                listOf(
                    SeriesEntity("${serverId}_10", serverId, 10, "Series First", lastModified = 100L, serverOrder = 1),
                    SeriesEntity("${serverId}_20", serverId, 20, "Series Second", lastModified = 300L, serverOrder = 2),
                    SeriesEntity("${serverId}_30", serverId, 30, "Series Unordered", lastModified = 500L, serverOrder = 0)
                )
            )

            val catalogMovies = db.movieDao().getAllMovies(serverId).first().map { it.name }
            assertEquals(listOf("Zulu First", "Alpha Second", "Unordered Newest"), catalogMovies)

            val recentMovies = db.movieDao().getRecentlyAddedMovies(serverId, 3).first().map { it.name }
            assertEquals(listOf("Unordered Newest", "Alpha Second", "Zulu First"), recentMovies)

            val catalogSeries = db.seriesDao().getAllSeries(serverId).first().map { it.name }
            assertEquals(listOf("Series First", "Series Second", "Series Unordered"), catalogSeries)

            val recentSeries = db.seriesDao().getRecentlyAddedSeries(serverId, 3).first().map { it.name }
            assertEquals(listOf("Series Unordered", "Series Second", "Series First"), recentSeries)
        } finally {
            db.close()
        }
    }

    @Test
    fun migration6To7ValidatesAgainstRoomSchema() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dbName = "migration_6_7_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `servers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `serverUrl` TEXT NOT NULL, `username` TEXT NOT NULL, `password` TEXT NOT NULL, `serverType` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `serverInfo` TEXT, `expirationDate` TEXT, `maxConnections` INTEGER, `activeConnections` INTEGER)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `categories` (`categoryId` TEXT NOT NULL, `serverId` INTEGER NOT NULL, `originalId` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `parentId` TEXT, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`categoryId`), FOREIGN KEY(`serverId`) REFERENCES `servers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `channels` (`channelId` TEXT NOT NULL, `serverId` INTEGER NOT NULL, `streamId` INTEGER NOT NULL, `name` TEXT NOT NULL, `streamUrl` TEXT NOT NULL, `streamIcon` TEXT, `categoryId` TEXT, `epgChannelId` TEXT, `tvArchive` INTEGER NOT NULL, `tvArchiveDuration` INTEGER NOT NULL, `isAdult` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, `customOrder` INTEGER NOT NULL, PRIMARY KEY(`channelId`), FOREIGN KEY(`serverId`) REFERENCES `servers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `movies` (`movieId` TEXT NOT NULL, `serverId` INTEGER NOT NULL, `streamId` INTEGER NOT NULL, `name` TEXT NOT NULL, `streamUrl` TEXT NOT NULL, `containerExtension` TEXT, `streamIcon` TEXT, `categoryId` TEXT, `rating` REAL, `ratingCount` INTEGER, `year` TEXT, `plot` TEXT, `cast` TEXT, `director` TEXT, `genre` TEXT, `releaseDate` TEXT, `duration` TEXT, `durationSeconds` INTEGER, `backdrop` TEXT, `youtubeTrailer` TEXT, `tmdbId` INTEGER, `addedTimestamp` INTEGER NOT NULL, `isAdult` INTEGER NOT NULL, `lastWatchedPosition` INTEGER NOT NULL, `lastWatchedAt` INTEGER, PRIMARY KEY(`movieId`), FOREIGN KEY(`serverId`) REFERENCES `servers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `series` (`seriesId` TEXT NOT NULL, `serverId` INTEGER NOT NULL, `originalSeriesId` INTEGER NOT NULL, `name` TEXT NOT NULL, `cover` TEXT, `categoryId` TEXT, `rating` REAL, `ratingCount` INTEGER, `plot` TEXT, `cast` TEXT, `director` TEXT, `genre` TEXT, `releaseDate` TEXT, `lastModified` INTEGER NOT NULL, `backdrop` TEXT, `youtubeTrailer` TEXT, `tmdbId` INTEGER, `episodesJson` TEXT, `isAdult` INTEGER NOT NULL, PRIMARY KEY(`seriesId`), FOREIGN KEY(`serverId`) REFERENCES `servers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val v6 = helper.writableDatabase
            MoPlayerDatabase.MIGRATION_6_7.migrate(v6)
            v6.query("SELECT serverOrder FROM movies LIMIT 0").close()
            v6.query("SELECT serverOrder FROM series LIMIT 0").close()
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }
}
