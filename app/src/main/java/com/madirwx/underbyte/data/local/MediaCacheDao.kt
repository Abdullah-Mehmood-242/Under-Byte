package com.madirwx.underbyte.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaCacheDao {
    @Query("SELECT * FROM media_cache WHERE serverUrl = :serverUrl")
    suspend fun getByServerUrl(serverUrl: String): MediaCache?

    @Query("SELECT * FROM media_cache WHERE serverUrl = :serverUrl")
    fun observeByServerUrl(serverUrl: String): Flow<MediaCache?>

    @Query("SELECT * FROM media_cache WHERE roomCode = :roomCode")
    suspend fun getByRoomCode(roomCode: String): List<MediaCache>

    @Query("SELECT * FROM media_cache WHERE roomCode = :roomCode")
    fun observeByRoomCode(roomCode: String): Flow<List<MediaCache>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(mediaCache: MediaCache)

    @Query("UPDATE media_cache SET downloadStatus = :status, downloadProgress = :progress WHERE serverUrl = :serverUrl")
    suspend fun updateDownloadStatus(serverUrl: String, status: String, progress: Int)

    @Query("DELETE FROM media_cache WHERE roomCode = :roomCode")
    suspend fun deleteByRoomCode(roomCode: String)

    @Query("DELETE FROM media_cache WHERE serverUrl = :serverUrl")
    suspend fun deleteByServerUrl(serverUrl: String)
}
