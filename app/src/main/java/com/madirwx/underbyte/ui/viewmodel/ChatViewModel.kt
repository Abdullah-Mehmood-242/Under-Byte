package com.madirwx.underbyte.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.madirwx.underbyte.data.model.Message
import com.madirwx.underbyte.data.repository.RoomRepository
import com.madirwx.underbyte.data.local.MediaCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.net.Uri
import java.util.UUID

data class UploadingMedia(
    val id: String,
    val localUri: Uri,
    val type: String,
    val progress: Int,
    val timestamp: Long = System.currentTimeMillis()
)

data class DownloadingMedia(
    val serverUrl: String,
    val type: String,
    val progress: Int,
    val status: String // "downloading", "completed", "failed"
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = RoomRepository(application)

    private val _serverMessages = MutableStateFlow<List<Message>>(emptyList())
    private val _pendingMessages = MutableStateFlow<List<Message>>(emptyList())

    val messages: StateFlow<List<Message>> = kotlinx.coroutines.flow.combine(_serverMessages, _pendingMessages) { server, pending ->
        val combined = server.toMutableList()
        val pendingFiltered = pending.filter { p ->
            server.none { s -> 
                 s.content == p.content && 
                 s.senderName == p.senderName && 
                 kotlin.math.abs(s.timestamp - p.timestamp) < 5000 // 5 sec tolerance
            }
        }
        combined + pendingFiltered
    }.stateIn(
        scope = viewModelScope,
        started = kotlinx.coroutines.flow.SharingStarted.Lazily,
        initialValue = emptyList()
    )

    private val _isRoomDeleted = MutableStateFlow(false)
    val isRoomDeleted: StateFlow<Boolean> = _isRoomDeleted.asStateFlow()

    private val _uploadingMedia = MutableStateFlow<List<UploadingMedia>>(emptyList())
    val uploadingMedia: StateFlow<List<UploadingMedia>> = _uploadingMedia.asStateFlow()

    private val _downloadingMedia = MutableStateFlow<Map<String, DownloadingMedia>>(emptyMap())
    val downloadingMedia: StateFlow<Map<String, DownloadingMedia>> = _downloadingMedia.asStateFlow()

    private val _currentRoom = MutableStateFlow<com.madirwx.underbyte.data.model.Room?>(null)
    val currentRoom: StateFlow<com.madirwx.underbyte.data.model.Room?> = _currentRoom.asStateFlow()

    private val _mediaOpenedTimestamps = MutableStateFlow<Map<String, Long>>(emptyMap())
    val mediaOpenedTimestamps: StateFlow<Map<String, Long>> = _mediaOpenedTimestamps.asStateFlow()

    private val mediaPrefs = application.getSharedPreferences("media_opened_timestamps", android.content.Context.MODE_PRIVATE)

    init {
        // Load persisted timestamps from SharedPreferences
        val savedMap = mutableMapOf<String, Long>()
        mediaPrefs.all.forEach { (key, value) ->
            if (value is Long) savedMap[key] = value
        }
        _mediaOpenedTimestamps.value = savedMap
    }

    private val _replyingToMessage = MutableStateFlow<com.madirwx.underbyte.data.model.Message?>(null)
    val replyingToMessage: StateFlow<com.madirwx.underbyte.data.model.Message?> = _replyingToMessage.asStateFlow()

    private val _uploadErrorMessage = MutableStateFlow<String?>(null)
    val uploadErrorMessage: StateFlow<String?> = _uploadErrorMessage.asStateFlow()

    // Map of server URL to local path (for cached media)
    private val _localMediaPaths = MutableStateFlow<Map<String, String>>(emptyMap())
    val localMediaPaths: StateFlow<Map<String, String>> = _localMediaPaths.asStateFlow()

    private var currentRoomCode: String = ""
    private var currentUsername: String = ""
    private val processedMediaUrls = mutableSetOf<String>()

    fun startListeningIncluding(roomCode: String, username: String) {
        currentRoomCode = roomCode
        currentUsername = username
        repository.setCurrentUser(username)
        viewModelScope.launch {
            // Observe Messages — stored so we can cancel it when the room is deleted
            val messagesJob = launch {
                repository.getMessages(roomCode).collect { msgList ->
                    _serverMessages.value = msgList
                     val currentPending = _pendingMessages.value
                     if (currentPending.isNotEmpty()) {
                         val newPending = currentPending.filter { p ->
                             msgList.none { s -> 
                                 s.content == p.content && 
                                 s.senderName == p.senderName &&
                                 kotlin.math.abs(s.timestamp - p.timestamp) < 5000 
                             }
                         }
                         if (newPending.size != currentPending.size) {
                             _pendingMessages.value = newPending
                         }
                     }

                    // Process media messages for caching
                    processMediaMessages(msgList, roomCode, username)
                }
            }
            // Observe Room Status for Deletion and Config Updates
            launch {
                repository.observeRoom(roomCode).collect { room ->
                    _currentRoom.value = room
                    if (room == null) {
                        _isRoomDeleted.value = true
                        // Stop polling messages — the room no longer exists
                        messagesJob.cancel()
                    }
                }
            }
        }
    }

    // Process media messages - check cache or start download for receiver
    private fun processMediaMessages(messages: List<Message>, roomCode: String, username: String) {
        viewModelScope.launch {
            messages.forEach { msg ->
                if (msg.content.startsWith("[FILE:")) {
                    val typeEndIndex = msg.content.indexOf("]")
                    if (typeEndIndex > 6) {
                        val type = msg.content.substring(6, typeEndIndex).lowercase()
                        val serverUrl = msg.content.substring(typeEndIndex + 1).trim()

                        // Skip if already processed
                        if (serverUrl in processedMediaUrls) return@forEach
                        processedMediaUrls.add(serverUrl)

                        // Check if already cached
                        val localPath = repository.getLocalMediaPath(serverUrl)
                        if (localPath != null) {
                            // Already cached
                            _localMediaPaths.value = _localMediaPaths.value + (serverUrl to localPath)
                        } else if (msg.senderName != username) {
                            // Only add to un-downloaded state, do not auto download
                             _downloadingMedia.value = _downloadingMedia.value + (serverUrl to DownloadingMedia(
                                 serverUrl = serverUrl,
                                 type = type,
                                 progress = 0,
                                 status = "pending"
                             ))
                        }
                    }
                }
            }
        }
    }

    // Triggered manually by user from UI
    fun downloadMediaManually(serverUrl: String, roomCode: String, mediaType: String) {
        startMediaDownload(serverUrl, roomCode, mediaType)
    }

    // Start downloading media (for receiver)
    private fun startMediaDownload(serverUrl: String, roomCode: String, mediaType: String) {
        viewModelScope.launch {
            // Add to downloading map
            _downloadingMedia.value = _downloadingMedia.value + (serverUrl to DownloadingMedia(
                serverUrl = serverUrl,
                type = mediaType,
                progress = 0,
                status = MediaCache.STATUS_DOWNLOADING
            ))

            repository.downloadMedia(serverUrl, roomCode, mediaType) { progress ->
                _downloadingMedia.value = _downloadingMedia.value.mapValues { (key, value) ->
                    if (key == serverUrl) value.copy(progress = progress) else value
                }
            }
                .onSuccess { localPath ->
                    // Update local paths map
                    _localMediaPaths.value = _localMediaPaths.value + (serverUrl to localPath)
                    // Update download status
                    _downloadingMedia.value = _downloadingMedia.value.mapValues { (key, value) ->
                        if (key == serverUrl) value.copy(progress = 100, status = MediaCache.STATUS_COMPLETED) else value
                    }
                    // Remove from downloading after a short delay
                    kotlinx.coroutines.delay(500)
                    _downloadingMedia.value = _downloadingMedia.value - serverUrl
                }
                .onFailure {
                    _downloadingMedia.value = _downloadingMedia.value.mapValues { (key, value) ->
                        if (key == serverUrl) value.copy(status = MediaCache.STATUS_FAILED) else value
                    }
                    android.util.Log.e("ChatViewModel", "Download failed for $serverUrl", it)
                }
        }
    }
    
    fun markMediaOpened(
        context: android.content.Context,
        messageKey: String,
        localPath: String?,
        type: String
    ) {
        if (_mediaOpenedTimestamps.value.containsKey(messageKey)) return
        
        var offsetMs = 0L
        if ((type == "video" || type == "audio") && localPath != null) {
            try {
                val retriever = android.media.MediaMetadataRetriever()
                retriever.setDataSource(context, android.net.Uri.fromFile(java.io.File(localPath)))
                val durationStr = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                offsetMs = durationStr?.toLongOrNull() ?: 0L
                retriever.release()
            } catch (e: Exception) {
                android.util.Log.e("ChatViewModel", "Failed to retrieve media duration", e)
            }
        }
        
        val targetTime = System.currentTimeMillis() + offsetMs
        _mediaOpenedTimestamps.value = _mediaOpenedTimestamps.value + (messageKey to targetTime)
        mediaPrefs.edit().putLong(messageKey, targetTime).apply()
    }

    fun setReplyingTo(message: com.madirwx.underbyte.data.model.Message?) {
        _replyingToMessage.value = message
    }

    fun sendMessage(roomCode: String, senderName: String, content: String) {
        viewModelScope.launch {
            val replyMsg = _replyingToMessage.value
            val message = Message(
                senderName = senderName,
                content = content,
                timestamp = System.currentTimeMillis(),
                replyToSender = replyMsg?.senderName,
                replyToContent = replyMsg?.content
            )
            // Add to pending
            val currentPending = _pendingMessages.value.toMutableList()
            currentPending.add(message)
            _pendingMessages.value = currentPending
            
            // Clear reply state
            _replyingToMessage.value = null
            
            repository.sendMessage(roomCode, message)
        }
    }

    fun deleteRoom(roomCode: String) {
        viewModelScope.launch {
            repository.deleteRoom(roomCode)
        }
    }

    fun uploadAndSend(roomCode: String, username: String, uri: Uri, type: String) {
        val uploadId = UUID.randomUUID().toString()
        viewModelScope.launch {
            if (!repository.isNetworkAvailable()) {
                _uploadErrorMessage.value = "No internet connection. Please connect and try again."
                return@launch
            }
            // Add to uploading list immediately so UI shows the bubble with progress
            _uploadingMedia.value = _uploadingMedia.value + UploadingMedia(
                id = uploadId,
                localUri = uri,
                type = type,
                progress = 0
            )

            // Run the upload on IO dispatcher — ProgressRequestBody writes happen on OkHttp's
            // thread, so we dispatch progress callbacks back to Main to safely update StateFlow.
            val uploadResult = withContext(Dispatchers.IO) {
                repository.uploadFile(uri, type, roomCode) { progress ->
                    val safeProgress = progress.coerceIn(0, 100)
                    // Post progress update back to Main thread
                    viewModelScope.launch(Dispatchers.Main.immediate) {
                        _uploadingMedia.value = _uploadingMedia.value.map {
                            if (it.id == uploadId) it.copy(progress = safeProgress) else it
                        }
                    }
                }
            }

            uploadResult
                .onSuccess { url ->
                    // Remove from uploading list
                    _uploadingMedia.value = _uploadingMedia.value.filter { it.id != uploadId }

                    // The sender's media is already cached by uploadFile
                    // Get the local path and add to localMediaPaths
                    val localPath = repository.getLocalMediaPath(url)
                    if (localPath != null) {
                        _localMediaPaths.value = _localMediaPaths.value + (url to localPath)
                    }

                    val replyMsg = _replyingToMessage.value
                    val content = "[FILE:${type.uppercase()}] $url"
                    val message = Message(
                        senderName = username,
                        content = content,
                        timestamp = System.currentTimeMillis(),
                        replyToSender = replyMsg?.senderName,
                        replyToContent = replyMsg?.content
                    )
                    // Clear reply state after attaching media to keep behavior consistent
                    _replyingToMessage.value = null

                    // Show the media bubble immediately in chat (don't wait for server poll)
                    val currentPending = _pendingMessages.value.toMutableList()
                    currentPending.add(message)
                    _pendingMessages.value = currentPending

                    val sendResult = repository.sendMessage(roomCode, message)
                    if (sendResult.isFailure) {
                        _uploadErrorMessage.value = sendResult.exceptionOrNull()?.message
                            ?: "Uploaded but failed to send message. Please try again."
                        android.util.Log.e("ChatViewModel", "Message send failed after upload", sendResult.exceptionOrNull())
                    }
                }
                .onFailure {
                    // Remove from uploading list
                    _uploadingMedia.value = _uploadingMedia.value.filter { it.id != uploadId }
                    _uploadErrorMessage.value = it.message ?: "Upload failed. Please try again."
                    android.util.Log.e("ChatViewModel", "Upload failed", it)
                }
        }
    }

    fun clearUploadError() {
        _uploadErrorMessage.value = null
    }
    /**
     * Called when a disappearing message timer expires.
     * Purges local cache AND deletes from the server (message record + uploaded file).
     */
    fun purgeExpiredMedia(messageId: Int, serverUrl: String, isSender: Boolean) {
        viewModelScope.launch {
            try {
                val url = serverUrl.trim()
                // 1. Delete local cached file + DB entry
                if (url.isNotBlank()) {
                    repository.deleteLocalMediaByUrl(url)
                    _localMediaPaths.value = _localMediaPaths.value - url
                    processedMediaUrls.remove(url)
                    
                    // 2. Delete the uploaded file from the server's /uploads/ folder
                    // Sender does not delete media from server to allow receiver time to view it
                    if (!isSender) {
                        repository.deleteServerUpload(url)
                    }
                }
                
                // 3. Delete the message record from the server DB
                // Sender shouldn't delete media messages from DB; receiver will when they view it.
                if (messageId > 0 && currentRoomCode.isNotBlank()) {
                    if (!isSender || url.isBlank()) {
                        repository.deleteServerMessage(currentRoomCode, messageId)
                    }
                }
                
                // 4. Remove the timestamp from SharedPreferences if it exists
                // We don't have the timestampMs easily accessible here, but the timer is handled by ChatBubble.
                // We can let it stay in SharedPreferences, it won't hurt, but if we had it, we'd remove it.
                
                android.util.Log.d("ChatViewModel", "Purged expired message $messageId / media: $url, isSender: $isSender")
            } catch (e: Exception) {
                android.util.Log.e("ChatViewModel", "Error purging expired message", e)
            }
        }
    }
}
