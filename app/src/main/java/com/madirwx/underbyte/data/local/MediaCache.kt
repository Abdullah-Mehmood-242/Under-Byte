package com.madirwx.underbyte.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "media_cache")
data class MediaCache(
    @PrimaryKey val serverUrl: String,  // The full server URL (unique identifier)
    val roomCode: String,               // Associated room
    val localPath: String,              // Path to local file in app's internal storage
    val mediaType: String,              // "image", "video", "other"
    val downloadStatus: String,         // "pending", "downloading", "completed", "failed"
    val downloadProgress: Int = 0,      // 0-100
    val timestamp: Long = System.currentTimeMillis()
) {
    companion object {
        const val STATUS_PENDING = "pending"
        const val STATUS_DOWNLOADING = "downloading"
        const val STATUS_COMPLETED = "completed"
        const val STATUS_FAILED = "failed"
    }
}
