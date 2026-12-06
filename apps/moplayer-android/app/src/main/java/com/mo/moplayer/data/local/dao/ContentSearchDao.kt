package com.mo.moplayer.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mo.moplayer.data.local.entity.ContentSearchEntity

@Dao
interface ContentSearchDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ContentSearchEntity>)

    @Query("DELETE FROM content_search_index WHERE serverId = :serverId")
    suspend fun deleteByServer(serverId: Long)

    @Query("DELETE FROM content_search_index WHERE serverId = :serverId AND contentType = :contentType")
    suspend fun deleteByType(serverId: Long, contentType: String)

    @Query("DELETE FROM content_search_index WHERE serverId = :serverId AND contentId IN (:contentIds)")
    suspend fun deleteByContentIds(serverId: Long, contentIds: List<String>)

    @Query(
        """
        INSERT INTO content_search_index (uniqueId, serverId, contentId, contentType, title, subtitle, posterUrl)
        SELECT :serverId || ':channel:' || channelId, serverId, channelId, 'channel', name, categoryId, streamIcon
        FROM channels
        WHERE serverId = :serverId
        """
    )
    suspend fun rebuildChannelsIndex(serverId: Long)

    @Query(
        """
        INSERT INTO content_search_index (uniqueId, serverId, contentId, contentType, title, subtitle, posterUrl)
        SELECT :serverId || ':movie:' || movieId, serverId, movieId, 'movie', name, categoryId, streamIcon
        FROM movies
        WHERE serverId = :serverId
        """
    )
    suspend fun rebuildMoviesIndex(serverId: Long)

    @Query(
        """
        INSERT INTO content_search_index (uniqueId, serverId, contentId, contentType, title, subtitle, posterUrl)
        SELECT :serverId || ':series:' || seriesId, serverId, seriesId, 'series', name, categoryId, cover
        FROM series
        WHERE serverId = :serverId
        """
    )
    suspend fun rebuildSeriesIndex(serverId: Long)

    @Query(
        """
        SELECT rowid, * FROM content_search_index
        WHERE serverId = :serverId
          AND content_search_index MATCH :ftsQuery
        ORDER BY title COLLATE NOCASE
        LIMIT :limit
        """
    )
    suspend fun searchFtsByServer(
        serverId: Long,
        ftsQuery: String,
        limit: Int
    ): List<ContentSearchEntity>

    @Query(
        """
        SELECT rowid, * FROM content_search_index
        WHERE serverId = :serverId
          AND title LIKE '%' || :query || '%'
        ORDER BY title COLLATE NOCASE
        LIMIT :limit
        """
    )
    suspend fun searchLikeByServer(
        serverId: Long,
        query: String,
        limit: Int
    ): List<ContentSearchEntity>

    @Query("SELECT COUNT(*) FROM content_search_index WHERE serverId = :serverId")
    suspend fun countByServer(serverId: Long): Int
}
