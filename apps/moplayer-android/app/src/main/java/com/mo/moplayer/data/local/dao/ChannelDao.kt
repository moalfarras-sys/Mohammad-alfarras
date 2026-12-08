package com.mo.moplayer.data.local.dao

import androidx.room.*
import com.mo.moplayer.data.local.entity.ChannelEntity
import kotlinx.coroutines.flow.Flow

data class ChannelCategoryCount(
    val categoryId: String,
    val itemCount: Int
)

@Dao
interface ChannelDao {
    
    @Query("SELECT * FROM channels WHERE serverId = :serverId ORDER BY customOrder, name")
    fun getAllChannels(serverId: Long): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE serverId = :serverId ORDER BY customOrder, name LIMIT :limit")
    fun getAllChannelsLimited(serverId: Long, limit: Int): Flow<List<ChannelEntity>>
    
    @Query("SELECT * FROM channels WHERE serverId = :serverId AND categoryId = :categoryId ORDER BY customOrder, name")
    fun getChannelsByCategory(serverId: Long, categoryId: String): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE serverId = :serverId AND categoryId = :categoryId ORDER BY customOrder, name LIMIT :limit")
    fun getChannelsByCategoryLimited(serverId: Long, categoryId: String, limit: Int): Flow<List<ChannelEntity>>
    
    @Query("SELECT * FROM channels WHERE channelId = :channelId")
    suspend fun getChannelById(channelId: String): ChannelEntity?
    
    @Query("SELECT * FROM channels WHERE serverId = :serverId AND name LIKE '%' || :query || '%' ORDER BY name")
    fun searchChannels(serverId: Long, query: String): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE serverId = :serverId AND name LIKE '%' || :query || '%' ORDER BY name LIMIT :limit")
    suspend fun searchChannelsLimited(serverId: Long, query: String, limit: Int): List<ChannelEntity>

    @Query("SELECT * FROM channels WHERE channelId IN (:channelIds)")
    suspend fun getChannelsByIds(channelIds: List<String>): List<ChannelEntity>
    
    @Query("SELECT * FROM channels WHERE serverId = :serverId ORDER BY addedAt DESC LIMIT :limit")
    fun getRecentlyAddedChannels(serverId: Long, limit: Int = 30): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE serverId = :serverId ORDER BY channelId LIMIT :limit OFFSET :offset")
    suspend fun getChannelsPage(serverId: Long, limit: Int, offset: Int): List<ChannelEntity>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<ChannelEntity>)
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannel(channel: ChannelEntity)
    
    @Update
    suspend fun updateChannel(channel: ChannelEntity)
    
    @Query("DELETE FROM channels WHERE serverId = :serverId")
    suspend fun deleteAllChannels(serverId: Long)
    
    @Query("SELECT COUNT(*) FROM channels WHERE serverId = :serverId")
    suspend fun getChannelCount(serverId: Long): Int

    @Query("SELECT COUNT(*) FROM channels WHERE serverId = :serverId AND categoryId = :categoryId")
    suspend fun getChannelCountByCategory(serverId: Long, categoryId: String): Int

    @Query(
        """
        SELECT categoryId, COUNT(*) AS itemCount
        FROM channels
        WHERE serverId = :serverId
          AND categoryId IS NOT NULL
          AND categoryId != ''
        GROUP BY categoryId
        """
    )
    suspend fun getChannelCountsByCategory(serverId: Long): List<ChannelCategoryCount>

    @Query("SELECT streamId FROM channels WHERE serverId = :serverId AND streamId > 0 ORDER BY customOrder, name LIMIT :limit")
    suspend fun getTopStreamIds(serverId: Long, limit: Int): List<Int>

    // --- Stale-content pruning support ---
    @Query("SELECT epgChannelId, streamId, name FROM channels WHERE serverId = :serverId")
    suspend fun getEpgKeys(serverId: Long): List<ChannelEpgKey>

    @Query("SELECT channelId FROM channels WHERE serverId = :serverId")
    suspend fun getChannelIds(serverId: Long): List<String>

    @Query("DELETE FROM channels WHERE channelId IN (:channelIds)")
    suspend fun deleteChannelsByIds(channelIds: List<String>)
}

/** Minimal channel columns used to map an XMLTV guide onto a playlist. */
data class ChannelEpgKey(
    val epgChannelId: String?,
    val streamId: Int,
    val name: String
)
