package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY lastSyncedAt DESC, id DESC")
    fun observeAllPlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE isActive = 1")
    suspend fun getActivePlaylists(): List<PlaylistEntity>

    @Query("SELECT * FROM playlists WHERE id = :id")
    suspend fun getPlaylistById(id: Long): PlaylistEntity?

    @Query("SELECT * FROM playlists WHERE sourceUrl = :sourceUrl LIMIT 1")
    suspend fun getPlaylistBySourceUrl(sourceUrl: String): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Update
    suspend fun updatePlaylist(playlist: PlaylistEntity)

    @Query("UPDATE playlists SET isActive = :isActive WHERE id = :id")
    suspend fun setPlaylistActive(id: Long, isActive: Boolean)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)
}

@Dao
interface ChannelDao {
    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN playlists p ON c.playlistId = p.id
        WHERE p.isActive = 1
        ORDER BY c.channelNumber ASC, c.id ASC
        """
    )
    fun observeActiveChannels(): Flow<List<ChannelEntity>>

    @Query(
        """
        SELECT c.groupTitle AS groupTitle, COUNT(c.id) AS channelCount
        FROM channels c
        INNER JOIN playlists p ON c.playlistId = p.id
        WHERE p.isActive = 1
        GROUP BY c.groupTitle
        ORDER BY channelCount DESC, c.groupTitle ASC
        """
    )
    fun observeCategories(): Flow<List<CategorySummary>>

    @Query("SELECT * FROM channels WHERE id = :id")
    suspend fun getChannelById(id: Long): ChannelEntity?

    @Query("SELECT streamUrl, isFavorite, lastWatchedAt FROM channels WHERE playlistId = :playlistId")
    suspend fun getUserChannelMetadataForPlaylist(playlistId: Long): List<ChannelUserMetadata>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<ChannelEntity>)

    @Query("DELETE FROM channels WHERE playlistId = :playlistId")
    suspend fun deleteChannelsForPlaylist(playlistId: Long)

    @Query("UPDATE channels SET isFavorite = :isFavorite WHERE id = :channelId")
    suspend fun setFavorite(channelId: Long, isFavorite: Boolean)

    @Query("UPDATE channels SET lastWatchedAt = :timestamp WHERE id = :channelId")
    suspend fun updateLastWatched(channelId: Long, timestamp: Long)

    @Transaction
    suspend fun replacePlaylistChannels(playlistId: Long, channels: List<ChannelEntity>) {
        val existingMeta = getUserChannelMetadataForPlaylist(playlistId)
            .associateBy { it.streamUrl }
        deleteChannelsForPlaylist(playlistId)
        val merged = channels.map { ch ->
            val prev = existingMeta[ch.streamUrl]
            if (prev != null) {
                ch.copy(
                    isFavorite = prev.isFavorite,
                    lastWatchedAt = prev.lastWatchedAt
                )
            } else {
                ch
            }
        }
        // Chunked insert avoids SQLite bind parameter limits on massive playlists
        merged.chunked(500).forEach { batch ->
            insertChannels(batch)
        }
    }
}

data class ChannelUserMetadata(
    val streamUrl: String,
    val isFavorite: Boolean,
    val lastWatchedAt: Long
)

@Dao
interface EpgDao {
    @Query(
        """
        SELECT * FROM epg_programs
        WHERE endTimeMs >= :fromTimeMs AND startTimeMs <= :toTimeMs
        ORDER BY startTimeMs ASC
        """
    )
    fun observeProgramsInWindow(fromTimeMs: Long, toTimeMs: Long): Flow<List<EpgProgramEntity>>

    @Query(
        """
        SELECT * FROM epg_programs
        WHERE channelTvgId = :tvgId AND endTimeMs >= :fromTimeMs
        ORDER BY startTimeMs ASC
        """
    )
    fun observeProgramsForChannel(tvgId: String, fromTimeMs: Long): Flow<List<EpgProgramEntity>>

    @Query("SELECT COUNT(*) FROM epg_programs")
    fun observeProgramCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrograms(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_programs")
    suspend fun clearAllPrograms()

    @Query("DELETE FROM epg_programs WHERE endTimeMs < :cutoffTimeMs")
    suspend fun deleteExpiredPrograms(cutoffTimeMs: Long)

    @Transaction
    suspend fun replaceAllPrograms(programs: List<EpgProgramEntity>) {
        clearAllPrograms()
        programs.chunked(500).forEach { batch ->
            insertPrograms(batch)
        }
    }
}
