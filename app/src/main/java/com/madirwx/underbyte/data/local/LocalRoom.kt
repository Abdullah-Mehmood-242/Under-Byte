package com.madirwx.underbyte.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "rooms")
data class LocalRoom(
    @PrimaryKey val roomCode: String,
    val hostName: String,
    val myUserName: String,
    val myRole: String,
    val hasUnread: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
