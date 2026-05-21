package com.madirwx.underbyte.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RoomDao {
    @Query("SELECT * FROM rooms ORDER BY timestamp DESC")
    fun getAllRooms(): Flow<List<LocalRoom>>

    @Query("SELECT * FROM rooms")
    suspend fun getAllRoomsSync(): List<LocalRoom>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoom(room: LocalRoom)

    @Query("SELECT COUNT(*) FROM rooms")
    suspend fun getRoomCount(): Int

    @Query("DELETE FROM rooms WHERE roomCode = :roomCode")
    suspend fun deleteRoom(roomCode: String)

    @Query("UPDATE rooms SET hasUnread = 0 WHERE roomCode = :roomCode")
    suspend fun markRoomAsRead(roomCode: String)

    @Query("UPDATE rooms SET hasUnread = 1 WHERE roomCode = :roomCode")
    suspend fun markRoomAsUnread(roomCode: String)
}
