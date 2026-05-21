package com.madirwx.underbyte.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.madirwx.underbyte.data.local.AppDatabase
import com.madirwx.underbyte.data.local.LocalRoom
import com.madirwx.underbyte.data.local.MediaCache
import com.madirwx.underbyte.data.model.Message
import com.madirwx.underbyte.data.model.Room
import com.madirwx.underbyte.data.remote.RetrofitClient
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.Request
import org.json.JSONObject
import okio.BufferedSink
import java.io.InputStream
import java.io.File
import java.io.FileOutputStream
import android.net.Uri
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.net.SocketTimeoutException

class RoomRepository(private val context: Context) {
    private val api = RetrofitClient.apiService
    private val database = AppDatabase.getDatabase(context)
    private val roomDao = database.roomDao()
    private val mediaCacheDao = database.mediaCacheDao()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var currentUserName: String = "User_${System.currentTimeMillis()}"

    private fun resolveUploadUrl(relativeOrAbsolute: String): String {
        if (relativeOrAbsolute.startsWith("http://") || relativeOrAbsolute.startsWith("https://")) {
            return relativeOrAbsolute
        }
        val base = RetrofitClient.BASE_URL.trimEnd('/')
        val path = relativeOrAbsolute.trimStart('/')
        return "$base/$path"
    }

    fun setCurrentUser(name: String) {
        currentUserName = name
    }

    fun isNetworkAvailable(): Boolean {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    // Get the media directory for a specific room
    private fun getMediaDir(roomCode: String): File {
        val mediaDir = File(context.filesDir, "media/$roomCode")
        if (!mediaDir.exists()) {
            mediaDir.mkdirs()
        }
        return mediaDir
    }

    // Generate a unique local filename for media
    private fun generateLocalFileName(serverUrl: String, mediaType: String): String {
        val extension = when (mediaType) {
            "image" -> "jpg"
            "video" -> "mp4"
            else -> "bin"
        }
        val hash = serverUrl.hashCode().toString().replace("-", "n")
        return "media_${System.currentTimeMillis()}_$hash.$extension"
    }

    private suspend fun copyUriToTempFile(uri: Uri, extension: String): File = withContext(Dispatchers.IO) {
        val tempFile = File.createTempFile("upload_", ".$extension", context.cacheDir)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output -> input.copyTo(output) }
        } ?: throw IOException("Cannot open file")
        tempFile
    }

    private fun extractUploadUrlFromJson(responseBody: String): String? {
        return runCatching {
            val json = JSONObject(responseBody)
            json.optString("url").takeIf { it.isNotBlank() }
                ?: json.optString("fileUrl").takeIf { it.isNotBlank() }
                ?: json.optString("file_url").takeIf { it.isNotBlank() }
                ?: json.optString("path").takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private suspend fun uploadViaOkHttp(
        sourceFile: File,
        fileName: String,
        mimeType: String,
        onProgress: (Int) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val requestFile = com.madirwx.underbyte.data.remote.ProgressRequestBody(
                contentType = mimeType.toMediaTypeOrNull(),
                file = sourceFile,
                onProgress = { value -> onProgress(value.coerceIn(0, 100)) }
            )
            val multipartBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", fileName, requestFile)
                .build()

            val request = Request.Builder()
                .url(resolveUploadUrl("/upload"))
                .post(multipartBody)
                .build()

            RetrofitClient.client.newCall(request).execute().use { response ->
                val responseText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val suffix = if (responseText.isNotBlank()) ": $responseText" else ""
                    return@withContext Result.failure(
                        Exception("Upload failed (${response.code})$suffix")
                    )
                }

                val relativeOrAbsoluteUrl = extractUploadUrlFromJson(responseText)
                    ?: return@withContext Result.failure(
                        Exception("Upload succeeded but response URL is missing.")
                    )
                Result.success(resolveUploadUrl(relativeOrAbsoluteUrl))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createRoom(room: Room): Result<Unit> {
        return try {
            currentUserName = room.hostName
            api.createRoom(room)
            val localRoom = LocalRoom(
                roomCode = room.roomCode,
                hostName = room.hostName,
                myUserName = currentUserName,
                myRole = "HOST"
            )
            roomDao.insertRoom(localRoom)
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("RoomRepository", "Error creating room", e)
            Result.failure(e)
        }
    }

    suspend fun deleteRoom(roomCode: String): Result<Unit> {
        // Clean up media files first
        try {
            cleanupRoomMedia(roomCode)
        } catch (e: Exception) {
            Log.e("RoomRepository", "Error cleaning up room media", e)
        }

        try {
            roomDao.deleteRoom(roomCode)
        } catch (e: Exception) {
            Log.e("RoomRepository", "Error deleting local room", e)
        }
        
        return try {
            api.deleteRoom(roomCode)
            Result.success(Unit)
        } catch (e: Exception) {
             Log.e("RoomRepository", "Error deleting remote room", e)
             // Return success anyway since local deletion worked (user intent fulfilled)
             Result.success(Unit) 
        }
    }

    // Clean up all media for a room (local files + database entries)
    private suspend fun cleanupRoomMedia(roomCode: String) {
        try {
            // Get all cached media for this room
            val mediaList = mediaCacheDao.getByRoomCode(roomCode)
            
            // Delete local files
            mediaList.forEach { media ->
                try {
                    val file = File(media.localPath)
                    if (file.exists()) {
                        file.delete()
                        Log.d("RoomRepository", "Deleted local file: ${media.localPath}")
                    }
                } catch (e: Exception) {
                    Log.e("RoomRepository", "Error deleting local file: ${media.localPath}", e)
                }
            }
            
            // Delete the room's media directory
            val mediaDir = getMediaDir(roomCode)
            if (mediaDir.exists()) {
                mediaDir.deleteRecursively()
                Log.d("RoomRepository", "Deleted media directory for room: $roomCode")
            }
            
            // Clear database entries
            mediaCacheDao.deleteByRoomCode(roomCode)
            Log.d("RoomRepository", "Cleared media cache entries for room: $roomCode")
        } catch (e: Exception) {
            Log.e("RoomRepository", "Error in cleanupRoomMedia", e)
        }
    }

    suspend fun markRoomAsRead(roomCode: String) {
        roomDao.markRoomAsRead(roomCode)
    }

    suspend fun markRoomAsUnread(roomCode: String) {
        roomDao.markRoomAsUnread(roomCode)
    }

    suspend fun joinRoom(roomCode: String, guestName: String): Result<Unit> {
        return try {
            currentUserName = guestName
            api.joinRoom(roomCode, guestName)
            // Save to Local DB
            val localRoom = LocalRoom(
                roomCode = roomCode,
                hostName = "Unknown",
                myUserName = guestName,
                myRole = "GUEST"
            )
            roomDao.insertRoom(localRoom)
            
            Result.success(Unit)
        } catch (e: Exception) {
             Log.e("RoomRepository", "Error joining room", e)
            Result.failure(e)
        }
    }

    suspend fun deleteAllRooms() {
        try {
            val rooms = roomDao.getAllRoomsSync()
            // Iterate and delete from server
            rooms.forEach { room ->
                try {
                    // Clean up media first
                    cleanupRoomMedia(room.roomCode)
                    api.deleteRoom(room.roomCode)
                } catch (e: Exception) {
                    // Ignore, proceed
                    Log.e("RoomRepository", "Error deleting remote room: ${room.roomCode}", e)
                }
                roomDao.deleteRoom(room.roomCode)
            }
        } catch (e: Exception) {
            Log.e("RoomRepository", "Error deleting all rooms", e)
        }
    }
    
    suspend fun sendMessage(roomCode: String, message: Message): Result<Unit> {
        return try {
            api.sendMessage(roomCode, message)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Polling interval in milliseconds
    private val POLLING_INTERVAL = 2000L

    fun observeRoom(roomCode: String): Flow<Room?> = flow {
        while (true) {
            try {
                val room = api.getRoom(roomCode)
                
                // Update local DB if room info changes (e.g. host name)
                // Use scope to avoid blocking the flow
                scope.launch {
                     try {
                          roomDao.insertRoom(LocalRoom(
                              roomCode = room.roomCode, 
                              hostName = room.hostName, 
                              myUserName = currentUserName,
                              myRole = if (room.hostName == currentUserName) "HOST" else "GUEST",
                              hasUnread = false // Logic for unread needs rework with polling, for now keep as is
                          )) 
                     } catch(e: Exception) { Log.e("RoomRepository", "Error updating local room", e) }
                }

                emit(room)
            } catch (e: Exception) {
                // If 404, room deleted - emit null to notify observers
                if (e.message?.contains("404") == true || e.message?.contains("Not Found") == true) {
                     Log.d("RoomRepository", "Room 404 - Room has been deleted by other user")
                     // Delete from local DB as well
                     scope.launch {
                         try {
                             cleanupRoomMedia(roomCode)
                             roomDao.deleteRoom(roomCode)
                         } catch (e: Exception) {
                             Log.e("RoomRepository", "Error deleting local room after 404", e)
                         }
                     }
                     emit(null) // This triggers isRoomDeleted in ChatViewModel
                     return@flow // Stop polling since room no longer exists
                } 
            }
            kotlinx.coroutines.delay(POLLING_INTERVAL)
        }
    }

    fun getMessages(roomCode: String): Flow<List<Message>> = flow {
        var lastValidMessages: List<Message> = emptyList()
        var emptyResponseCount = 0
        var lastCount = 0
        
        while (true) {
            try {
                val messages = api.getMessages(roomCode).toList()
                
                // STABLE POLLING LOGIC:
                // If server returns empty list, but we have history, it might be a Vercel DB Reset/Switch.
                // Ignore it unless it persists for 5 consecutive polls (10 seconds).
                if (messages.isEmpty() && lastValidMessages.isNotEmpty()) {
                    if (emptyResponseCount < 5) {
                        Log.d("RoomRepository", "Ignoring empty response (Vercel Stability Protection) - Count: $emptyResponseCount")
                        emptyResponseCount++
                        // Do NOT emit, keep showing lastValidMessages (or simply skip emit to hold previous state)
                    } else {
                        // It's truly empty, accept it
                        lastValidMessages = emptyList()
                        emptyResponseCount = 0
                        emit(emptyList())
                    }
                } else {
                    // We got data, or we were already empty.
                    // Reset counter
                    emptyResponseCount = 0
                    
                    // Simple deduplication/merging if needed, but for now just replace
                    lastValidMessages = messages
                    emit(messages)
                    
                    // Unread Check
                    if (messages.size > lastCount) {
                         val newMsg = messages.lastOrNull()
                         if (newMsg != null && newMsg.senderName != currentUserName) {
                             scope.launch { roomDao.markRoomAsUnread(roomCode) }
                         }
                    }
                    lastCount = messages.size
                }
            } catch (e: Exception) {
                Log.e("RoomRepository", "Error polling messages", e)
                // On error, do nothing (keep showing existing data)
            }
            kotlinx.coroutines.delay(POLLING_INTERVAL)
        }
    }
    
    fun getSavedRooms(): Flow<List<LocalRoom>> {
        return roomDao.getAllRooms()
    }
    
    suspend fun getRoomCount(): Int {
        return roomDao.getRoomCount()
    }

    // Upload file and save locally for sender
    suspend fun uploadFile(uri: Uri, type: String, roomCode: String, onProgress: (Int) -> Unit): Result<String> {
        return try {
            val contentResolver = context.contentResolver
            val mimeType = contentResolver.getType(uri) ?: "application/octet-stream"
            
            // Derive a proper filename with the correct extension
            val displayName = run {
                contentResolver.query(uri, arrayOf(android.provider.MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
                    ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            }
            val originalExt = displayName?.substringAfterLast('.', "")?.takeIf { it.isNotBlank() }
            val mimeExt = when {
                mimeType.contains("image") -> "jpg"
                mimeType.contains("video") -> "mp4"
                mimeType.contains("audio") -> "m4a"
                mimeType.contains("pdf") -> "pdf"
                mimeType.contains("word") || mimeType.contains("msword") -> "docx"
                mimeType.contains("spreadsheet") || mimeType.contains("excel") -> "xlsx"
                mimeType.contains("presentation") || mimeType.contains("powerpoint") -> "pptx"
                mimeType.contains("text/plain") -> "txt"
                mimeType.contains("zip") -> "zip"
                mimeType.contains("3gpp") -> "3gp"
                else -> "bin"
            }
            val ext = originalExt ?: mimeExt
            val fileName = displayName ?: "upload_${System.currentTimeMillis()}.$ext"
            val uploadSourceFile = copyUriToTempFile(uri, ext)
            val fullUrl = try {
                uploadViaOkHttp(
                    sourceFile = uploadSourceFile,
                    fileName = fileName,
                    mimeType = mimeType,
                    onProgress = onProgress
                ).getOrElse { return Result.failure(it) }
            } finally {
                uploadSourceFile.delete()
            }

            // Save file locally for sender
            try {
                saveMediaLocally(uri, fullUrl, roomCode, type)
            } catch (e: Exception) {
                Log.e("RoomRepository", "Error saving media locally (upload still succeeded)", e)
            }

            Result.success(fullUrl)
        } catch (e: SocketTimeoutException) {
            Result.failure(Exception("Upload timed out. Please try on a stable connection.", e))
        } catch (e: HttpException) {
            val serverMessage = e.response()?.errorBody()?.string()?.takeIf { it.isNotBlank() }
            val msg = if (serverMessage != null) {
                "Upload failed (${e.code()}): $serverMessage"
            } else {
                "Upload failed (${e.code()})."
            }
            Result.failure(Exception(msg, e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Legacy uploadFile without roomCode (for backward compatibility - won't cache)
    suspend fun uploadFile(uri: Uri, type: String, onProgress: (Int) -> Unit): Result<String> {
        return try {
            val contentResolver = context.contentResolver
            val mimeType = contentResolver.getType(uri) ?: "application/octet-stream"
            val displayName = run {
                contentResolver.query(uri, arrayOf(android.provider.MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
                    ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            }
            val originalExt = displayName?.substringAfterLast('.', "")?.takeIf { it.isNotBlank() }
            val mimeExt = when {
                mimeType.contains("image") -> "jpg"
                mimeType.contains("video") -> "mp4"
                mimeType.contains("audio") -> "m4a"
                mimeType.contains("pdf") -> "pdf"
                mimeType.contains("word") || mimeType.contains("msword") -> "docx"
                mimeType.contains("spreadsheet") || mimeType.contains("excel") -> "xlsx"
                mimeType.contains("presentation") || mimeType.contains("powerpoint") -> "pptx"
                mimeType.contains("text/plain") -> "txt"
                mimeType.contains("zip") -> "zip"
                mimeType.contains("3gpp") -> "3gp"
                else -> "bin"
            }
            val ext = originalExt ?: mimeExt
            val fileName = displayName ?: "upload_${System.currentTimeMillis()}.$ext"
            val uploadSourceFile = copyUriToTempFile(uri, ext)
            val fullUrl = try {
                uploadViaOkHttp(
                    sourceFile = uploadSourceFile,
                    fileName = fileName,
                    mimeType = mimeType,
                    onProgress = onProgress
                ).getOrElse { return Result.failure(it) }
            } finally {
                uploadSourceFile.delete()
            }
            Result.success(fullUrl)
        } catch (e: SocketTimeoutException) {
            Result.failure(Exception("Upload timed out. Please try on a stable connection.", e))
        } catch (e: HttpException) {
            val serverMessage = e.response()?.errorBody()?.string()?.takeIf { it.isNotBlank() }
            val msg = if (serverMessage != null) {
                "Upload failed (${e.code()}): $serverMessage"
            } else {
                "Upload failed (${e.code()})."
            }
            Result.failure(Exception(msg, e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Save media locally (for sender - copy from content URI)
    private suspend fun saveMediaLocally(uri: Uri, serverUrl: String, roomCode: String, mediaType: String) {
        withContext(Dispatchers.IO) {
            try {
                val mediaDir = getMediaDir(roomCode)
                val localFileName = generateLocalFileName(serverUrl, mediaType)
                val localFile = File(mediaDir, localFileName)

                // Copy the file
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    FileOutputStream(localFile).use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                }

                // Save to database
                val mediaCache = MediaCache(
                    serverUrl = serverUrl,
                    roomCode = roomCode,
                    localPath = localFile.absolutePath,
                    mediaType = mediaType,
                    downloadStatus = MediaCache.STATUS_COMPLETED,
                    downloadProgress = 100
                )
                mediaCacheDao.insert(mediaCache)
                Log.d("RoomRepository", "Saved media locally: ${localFile.absolutePath}")
            } catch (e: Exception) {
                Log.e("RoomRepository", "Error saving media locally", e)
                throw e
            }
        }
    }

    // Download media from server (for receiver)
    suspend fun downloadMedia(serverUrl: String, roomCode: String, mediaType: String, onProgress: (Int) -> Unit): Result<String> {
        return withContext(Dispatchers.IO) {
            try {
                // Check if already cached
                val existingCache = mediaCacheDao.getByServerUrl(serverUrl)
                if (existingCache != null && existingCache.downloadStatus == MediaCache.STATUS_COMPLETED) {
                    val file = File(existingCache.localPath)
                    if (file.exists()) {
                        Log.d("RoomRepository", "Media already cached: ${existingCache.localPath}")
                        return@withContext Result.success(existingCache.localPath)
                    }
                }

                // Create pending entry
                val mediaDir = getMediaDir(roomCode)
                val localFileName = generateLocalFileName(serverUrl, mediaType)
                val localFile = File(mediaDir, localFileName)

                val pendingCache = MediaCache(
                    serverUrl = serverUrl,
                    roomCode = roomCode,
                    localPath = localFile.absolutePath,
                    mediaType = mediaType,
                    downloadStatus = MediaCache.STATUS_DOWNLOADING,
                    downloadProgress = 0
                )
                mediaCacheDao.insert(pendingCache)

                // Download the file using OkHttp
                val request = Request.Builder().url(serverUrl).build()
                val response = RetrofitClient.client.newCall(request).execute()

                if (!response.isSuccessful) {
                    mediaCacheDao.updateDownloadStatus(serverUrl, MediaCache.STATUS_FAILED, 0)
                    return@withContext Result.failure(Exception("Download failed: ${response.code}"))
                }

                val body = response.body ?: run {
                    mediaCacheDao.updateDownloadStatus(serverUrl, MediaCache.STATUS_FAILED, 0)
                    return@withContext Result.failure(Exception("Empty response body"))
                }

                val contentLength = body.contentLength()
                var bytesRead: Long = 0

                body.byteStream().use { inputStream ->
                    FileOutputStream(localFile).use { outputStream ->
                        val buffer = ByteArray(8192)
                        var read: Int
                        while (inputStream.read(buffer).also { read = it } != -1) {
                            outputStream.write(buffer, 0, read)
                            bytesRead += read
                            val progress = if (contentLength > 0) ((bytesRead * 100) / contentLength).toInt() else 0
                            onProgress(progress)
                            mediaCacheDao.updateDownloadStatus(serverUrl, MediaCache.STATUS_DOWNLOADING, progress)
                        }
                    }
                }

                // Mark as completed
                mediaCacheDao.updateDownloadStatus(serverUrl, MediaCache.STATUS_COMPLETED, 100)
                Log.d("RoomRepository", "Downloaded media: ${localFile.absolutePath}")
                Result.success(localFile.absolutePath)
            } catch (e: Exception) {
                Log.e("RoomRepository", "Error downloading media", e)
                mediaCacheDao.updateDownloadStatus(serverUrl, MediaCache.STATUS_FAILED, 0)
                Result.failure(e)
            }
        }
    }

    // Get local media path if cached, null otherwise
    suspend fun getLocalMediaPath(serverUrl: String): String? {
        return try {
            val cache = mediaCacheDao.getByServerUrl(serverUrl)
            if (cache != null && cache.downloadStatus == MediaCache.STATUS_COMPLETED) {
                val file = File(cache.localPath)
                if (file.exists()) {
                    return cache.localPath
                }
            }
            null
        } catch (e: Exception) {
            Log.e("RoomRepository", "Error getting local media path", e)
            null
        }
    }

    // Get media cache entry
    suspend fun getMediaCache(serverUrl: String): MediaCache? {
        return mediaCacheDao.getByServerUrl(serverUrl)
    }

    // Observe media cache for a URL
    fun observeMediaCache(serverUrl: String): Flow<MediaCache?> {
        return mediaCacheDao.observeByServerUrl(serverUrl)
    }

    /**
     * Permanently removes locally cached media for a given server URL.
     * Called when a disappearing media message reaches its expiry deadline.
     */
    suspend fun deleteLocalMediaByUrl(serverUrl: String) {
        withContext(Dispatchers.IO) {
            try {
                val cache = mediaCacheDao.getByServerUrl(serverUrl)
                if (cache != null) {
                    // Delete the file from disk
                    val file = File(cache.localPath)
                    if (file.exists()) {
                        file.delete()
                        Log.d("RoomRepository", "Purged expired media file: ${cache.localPath}")
                    }
                    // Remove DB entry so it's not treated as "cached" on re-entry
                    mediaCacheDao.deleteByServerUrl(serverUrl)
                    Log.d("RoomRepository", "Purged expired media DB entry: $serverUrl")
                }
            } catch (e: Exception) {
                Log.e("RoomRepository", "Error purging expired media: $serverUrl", e)
            }
        }
    }

    /**
     * Deletes a single message from the server DB.
     * Called when a disappearing message timer expires on the client.
     */
    suspend fun deleteServerMessage(roomCode: String, messageId: Int) {
        withContext(Dispatchers.IO) {
            try {
                api.deleteMessage(roomCode, messageId.toLong())
                Log.d("RoomRepository", "Deleted server message: $messageId in room $roomCode")
            } catch (e: Exception) {
                Log.e("RoomRepository", "Failed to delete server message $messageId", e)
            }
        }
    }

    /**
     * Deletes the uploaded file from the server /uploads/ folder.
     * Filename is extracted from the full server URL.
     */
    suspend fun deleteServerUpload(serverUrl: String) {
        withContext(Dispatchers.IO) {
            try {
                val filename = serverUrl.substringAfterLast("/uploads/").substringBefore("?")
                if (filename.isNotBlank()) {
                    api.deleteUpload(filename)
                    Log.d("RoomRepository", "Deleted server upload: $filename")
                }
            } catch (e: Exception) {
                Log.e("RoomRepository", "Failed to delete server upload $serverUrl", e)
            }
        }
    }
}
