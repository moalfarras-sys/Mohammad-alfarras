package com.mo.moplayer.data.local.dao

import androidx.room.*
import com.mo.moplayer.data.local.entity.EpgEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EpgDao {
    
    /**
     * Get the currently airing program for a channel
     */
    @Query("""
        SELECT * FROM epg_listings 
        WHERE streamId = :streamId AND serverId = :serverId
        AND startTime <= :currentTime AND endTime > :currentTime
        LIMIT 1
    """)
    suspend fun getCurrentProgram(streamId: Int, serverId: Long, currentTime: Long = System.currentTimeMillis()): EpgEntity?
    
    /**
     * Get the currently airing program as Flow for real-time updates
     */
    @Query("""
        SELECT * FROM epg_listings 
        WHERE streamId = :streamId AND serverId = :serverId
        AND startTime <= :currentTime AND endTime > :currentTime
        LIMIT 1
    """)
    fun getCurrentProgramFlow(streamId: Int, serverId: Long, currentTime: Long = System.currentTimeMillis()): Flow<EpgEntity?>
    
    /**
     * Get upcoming programs for a channel
     */
    @Query("""
        SELECT * FROM epg_listings 
        WHERE streamId = :streamId AND serverId = :serverId
        AND startTime > :currentTime
        ORDER BY startTime ASC
        LIMIT :limit
    """)
    suspend fun getUpcomingPrograms(streamId: Int, serverId: Long, limit: Int = 5, currentTime: Long = System.currentTimeMillis()): List<EpgEntity>
    
    /**
     * Get the next program after the current one
     */
    @Query("""
        SELECT * FROM epg_listings 
        WHERE streamId = :streamId AND serverId = :serverId
        AND startTime > :currentTime
        ORDER BY startTime ASC
        LIMIT 1
    """)
    suspend fun getNextProgram(streamId: Int, serverId: Long, currentTime: Long = System.currentTimeMillis()): EpgEntity?
    
    /**
     * Get all EPG listings for a channel on a specific date
     */
    @Query("""
        SELECT * FROM epg_listings 
        WHERE streamId = :streamId AND serverId = :serverId
        AND startTime >= :dayStart AND startTime < :dayEnd
        ORDER BY startTime ASC
    """)
    suspend fun getEpgForDay(streamId: Int, serverId: Long, dayStart: Long, dayEnd: Long): List<EpgEntity>
    
    /**
     * Get EPG listings for a time range (for archive)
     */
    @Query("""
        SELECT * FROM epg_listings 
        WHERE streamId = :streamId AND serverId = :serverId
        AND startTime >= :startTime AND endTime <= :endTime
        ORDER BY startTime ASC
    """)
    suspend fun getEpgForTimeRange(streamId: Int, serverId: Long, startTime: Long, endTime: Long): List<EpgEntity>
    
    /**
     * Insert multiple EPG listings
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(epgListings: List<EpgEntity>)
    
    /**
     * Insert single EPG listing
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(epgListing: EpgEntity)
    
    /**
     * Delete old EPG entries (cleanup)
     */
    /** Rows whose title has base64's shape (no spaces, length divisible by 4) and still matter. */
    @Query("""
        SELECT * FROM epg_listings
        WHERE endTime >= :since AND length(title) >= 4 AND length(title) % 4 = 0 AND instr(title, ' ') = 0
    """)
    suspend fun getBase64ShapedTitles(since: Long): List<EpgEntity>

    @Query("DELETE FROM epg_listings WHERE endTime < :beforeTimestamp")
    suspend fun deleteOldEpg(beforeTimestamp: Long)
    
    /**
     * Delete all EPG for a specific server
     */
    @Query("DELETE FROM epg_listings WHERE serverId = :serverId")
    suspend fun deleteAllForServer(serverId: Long)
    
    /**
     * Delete EPG for a specific channel
     */
    @Query("DELETE FROM epg_listings WHERE streamId = :streamId AND serverId = :serverId")
    suspend fun deleteForChannel(streamId: Int, serverId: Long)
    
    /**
     * Get count of EPG entries for a server
     */
    @Query("SELECT COUNT(*) FROM epg_listings WHERE serverId = :serverId")
    suspend fun getEpgCount(serverId: Long): Int
    
    /**
     * Check if we have EPG data for a channel
     */
    @Query("""
        SELECT COUNT(*) > 0 FROM epg_listings
        WHERE streamId = :streamId AND serverId = :serverId
        AND endTime > :currentTime
    """)
    suspend fun hasEpgData(streamId: Int, serverId: Long, currentTime: Long = System.currentTimeMillis()): Boolean

    /**
     * Full program guide query: every program for a set of channels that overlaps the
     * visible window [windowStart, windowEnd). Used by the EPG grid so we read EPG for
     * the whole on-screen channel set in a single indexed scan instead of per-channel.
     */
    @Query("""
        SELECT * FROM epg_listings
        WHERE serverId = :serverId AND streamId IN (:streamIds)
        AND endTime > :windowStart AND startTime < :windowEnd
        ORDER BY streamId ASC, startTime ASC
    """)
    suspend fun getEpgForChannelsInWindow(
        serverId: Long,
        streamIds: List<Int>,
        windowStart: Long,
        windowEnd: Long
    ): List<EpgEntity>

    /**
     * Which of the given channels already have at least one program covering the window.
     * Lets the guide fetch EPG only for channels that are actually missing it.
     */
    @Query("""
        SELECT DISTINCT streamId FROM epg_listings
        WHERE serverId = :serverId AND streamId IN (:streamIds)
        AND endTime > :windowStart AND startTime < :windowEnd
    """)
    suspend fun getChannelsWithEpgInWindow(
        serverId: Long,
        streamIds: List<Int>,
        windowStart: Long,
        windowEnd: Long
    ): List<Int>
}
