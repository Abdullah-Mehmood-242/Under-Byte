package com.madirwx.underbyte.ui.screens.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.AnnotatedString
import com.madirwx.underbyte.data.model.Message
import com.madirwx.underbyte.ui.theme.UnderByteGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.focus.onFocusChanged
import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import coil.request.ImageRequest
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.aspectRatio
import coil.compose.SubcomposeAsyncImage
import com.madirwx.underbyte.ui.viewmodel.UploadingMedia
import com.madirwx.underbyte.ui.viewmodel.DownloadingMedia
import java.io.File
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Lock
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.ui.platform.LocalLocale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    roomCode: String,
    currentUser: String,
    currentRoom: com.madirwx.underbyte.data.model.Room? = null,
    messages: List<Message> = emptyList(),
    isRoomDeleted: Boolean = false,
    onBackClick: () -> Unit = {},
    onLeaveRoom: () -> Unit = {},
    onRoomDeletedByOther: () -> Unit = {},
    onSendMessage: (String) -> Unit = {},
    onFileSelected: (Uri, String, String) -> Unit = { _, _, _ -> },
    onMediaClick: (String, String, String) -> Unit = { _, _, _ -> },
    onDownloadMedia: (String, String, String) -> Unit = { _, _, _ -> },
    uploadingMedia: List<UploadingMedia> = emptyList(),
    downloadingMedia: Map<String, DownloadingMedia> = emptyMap(),
    localMediaPaths: Map<String, String> = emptyMap(),
    mediaOpenedTimestamps: Map<String, Long> = emptyMap(),
    onMediaOpened: (String, String?, String) -> Unit = { _, _, _ -> },
    replyingToMessage: Message? = null,
    onReplyMessage: (Message?) -> Unit = {},
    uploadErrorMessage: String? = null,
    onUploadErrorShown: () -> Unit = {},
    onMessageExpired: (Int, String, Boolean) -> Unit = { _, _, _ -> }
) {
    var messageText by rememberSaveable { mutableStateOf("") }
    var isFocused by rememberSaveable { mutableStateOf(false) }
    var showLeaveConfirmation by rememberSaveable { mutableStateOf(false) }
    // Shared media picker sheet
    var showMediaPicker by rememberSaveable { mutableStateOf(false) }
    var mediaPickerMode by rememberSaveable { mutableStateOf(MediaPickerMode.ATTACH) }
    val clipboardManager = LocalClipboardManager.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    
    // Voice Recorder State
    var isRecording by rememberSaveable { mutableStateOf(false) }
    var recordingDurationMs by rememberSaveable { mutableLongStateOf(0L) }
    val audioRecorder = remember { com.madirwx.underbyte.utils.AudioRecorderHelper(context) }
    val coroutineScope = rememberCoroutineScope()
    
    // Increment recording timer every 500ms while recording
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingDurationMs = 0L
            while (isRecording) {
                kotlinx.coroutines.delay(500)
                recordingDurationMs += 500
            }
        }
    }
    
    // Intercept system back (swipe + hardware button) → same as toolbar Back
    BackHandler { onBackClick() }

    LaunchedEffect(uploadErrorMessage) {
        if (!uploadErrorMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(uploadErrorMessage)
            onUploadErrorShown()
        }
    }

    // Permission Launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions.values.all { it }
        if (granted) {
            if (permissions.containsKey(Manifest.permission.RECORD_AUDIO)) {
                // Do nothing, UI handles state
            } else {
                // Permission granted for media — open the picker
                showMediaPicker = true
            }
        }
    }

    // Shared media picker sheet (replaces both stagnoPicker & attachment sheet)
    if (showMediaPicker) {
        MediaPickerSheet(
            mode = mediaPickerMode,
            onDismiss = { showMediaPicker = false },
            onMediaSelected = { uri, type, name ->
                onFileSelected(uri, type, name)
            },
            onFileSelected = { uri, type, name ->
                // For audio/docs picked via system picker in ATTACH mode
                onFileSelected(uri, type, name)
            }
        )
    }
    
    // Confirmation dialog when user wants to leave the room
    if (showLeaveConfirmation) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirmation = false },
            icon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Leave Room?") },
            text = { 
                Text(
                    "Are you sure you want to leave? The room will be closed and all data will be erased."
                ) 
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLeaveConfirmation = false
                        onLeaveRoom()
                    }
                ) {
                    Text("Yes, Leave", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveConfirmation = false }) {
                    Text("Cancel", color = UnderByteGreen)
                }
            }
        )
    }
    
    // Show dialog when room is deleted (by other user)
    if (isRoomDeleted) {
        AlertDialog(
            onDismissRequest = { onRoomDeletedByOther() },
            title = { Text(text = "Room Closed") },
            text = { Text(text = "The secure session has been ended by the other user. All data is deleted.") },
            confirmButton = {
                TextButton(onClick = { onRoomDeletedByOther() }) {
                    Text("OK", color = UnderByteGreen)
                }
            },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = UnderByteGreen) }
        )
    }

    // Room Timeout Timer Logic
    var roomTimeoutRemaining by remember { mutableStateOf("") }
    
    LaunchedEffect(currentRoom) {
        if (currentRoom != null) {
            val timeoutDurationMs = when (currentRoom.roomTimeout) {
                "30m" -> 30 * 60 * 1000L
                "1h" -> 60 * 60 * 1000L
                "2h" -> 2 * 60 * 60 * 1000L
                "4h" -> 4 * 60 * 60 * 1000L
                "6h" -> 6 * 60 * 60 * 1000L
                else -> 60 * 60 * 1000L // fallback 1h
            }
            val endTime = currentRoom.createdAt + timeoutDurationMs
            
            while (true) {
                val now = System.currentTimeMillis()
                val diff = endTime - now
                if (diff <= 0) {
                    roomTimeoutRemaining = "Expired"
                    onLeaveRoom() // Auto disconnect
                    break
                }
                
                val hours = java.util.concurrent.TimeUnit.MILLISECONDS.toHours(diff)
                val minutes = java.util.concurrent.TimeUnit.MILLISECONDS.toMinutes(diff) % 60
                val seconds = java.util.concurrent.TimeUnit.MILLISECONDS.toSeconds(diff) % 60
                
                roomTimeoutRemaining = if (hours > 0) {
                    String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
                } else {
                    String.format(Locale.US, "%02d:%02d", minutes, seconds)
                }
                
                kotlinx.coroutines.delay(1000)
            }
        }
    }

    // Auto-scroll to bottom
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val totalItemCount = 1 + messages.size + uploadingMedia.size // 1 for the top spacer item
    LaunchedEffect(messages.size, uploadingMedia.size) {
        if (totalItemCount > 1) {
            listState.animateScrollToItem(totalItemCount - 1)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Surface(shadowElevation = 4.dp) {
                Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                    TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Room Code",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = roomCode,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                IconButton(
                                    onClick = { clipboardManager.setText(AnnotatedString(roomCode)) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy",
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                    )
                                }
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        // Removed 3-dots (MoreVert)
                        // Keep Exit/Leave button - shows confirmation dialog
                        IconButton(onClick = { showLeaveConfirmation = true }) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "End Chat", tint = MaterialTheme.colorScheme.error)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
                
                // Connection Status Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(UnderByteGreen, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Connected as ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Text(
                        text = currentUser,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (roomTimeoutRemaining.isNotEmpty() && roomTimeoutRemaining != "Expired") {
                    Text(
                         text = "Room expires in: $roomTimeoutRemaining",
                         style = MaterialTheme.typography.labelMedium,
                         fontWeight = FontWeight.Bold,
                         color = MaterialTheme.colorScheme.error,
                         modifier = Modifier.padding(bottom = 8.dp).align(Alignment.CenterHorizontally)
                    )
                } else {
                    Text(
                         text = "Chat session started • All messages auto-delete",
                         style = MaterialTheme.typography.labelSmall,
                         color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                         modifier = Modifier.padding(bottom = 8.dp).align(Alignment.CenterHorizontally)
                    )
                }
            }
            } // Close Surface
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
        ) {
            // Messages List
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) { focusManager.clearFocus() }
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.Bottom,
                reverseLayout = false
            ) {
                item { Spacer(modifier = Modifier.height(16.dp)) }
                
                itemsIndexed(
                    items = messages,
                    key = { _, msg -> msg.timestamp }
                ) { index, msg ->
                    val isMe = msg.senderName == currentUser
                    val showUserInfo = index == 0 || messages[index - 1].senderName != msg.senderName

                    val configuration = LocalConfiguration.current
                    val locale = configuration.locales[0]

                    val formatter = remember(locale) { SimpleDateFormat("h:mm a", locale) }

                    ChatBubble(
                        roomCode = roomCode,
                        senderName = msg.senderName,
                        message = msg.content,
                        replyToSender = msg.replyToSender,
                        replyToContent = msg.replyToContent,
                        timestampStr = formatter.format(Date(msg.timestamp)),
                        messageTimestampMs = msg.timestamp,
                        messageTimerSetting = currentRoom?.messageTimer ?: "15s", 
                        isMe = isMe,
                        showUserInfo = showUserInfo,
                        messageId = msg.id,
                        onMediaClick = onMediaClick,
                        onDownloadMedia = onDownloadMedia,
                        onMediaOpened = onMediaOpened,
                        downloadingMedia = downloadingMedia,
                        localMediaPaths = localMediaPaths,
                        mediaOpenedTimestamps = mediaOpenedTimestamps,
                        roomClosed = isRoomDeleted,
                        onReplyMessage = onReplyMessage,
                        onMessageExpired = onMessageExpired
                    )
                    // Smaller spacer between grouped messages
                    Spacer(modifier = Modifier.height(if (showUserInfo) 16.dp else 4.dp))
                }

                // Uploading media bubbles (WhatsApp-style per-media progress)
                items(uploadingMedia.size) { index ->
                    val upload = uploadingMedia[index]
                    UploadingMediaBubble(
                        upload = upload,
                        currentUser = currentUser
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
            
            // Input Area
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 16.dp, 
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.ime)
                            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                    )
            ) {
                Column {
                    // Recording Overlay (shown while holding mic)
                    if (isRecording) {
                        RecordingOverlay(durationMs = recordingDurationMs)
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                    }
                    
                    // Reply Preview Anchor Above Input
                    if (replyingToMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha=0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.width(4.dp).height(40.dp).background(UnderByteGreen, RoundedCornerShape(2.dp)))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = "Replying to ${replyingToMessage.senderName}", style = MaterialTheme.typography.labelMedium, color = UnderByteGreen, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (replyingToMessage.content.startsWith("[FILE:")) "Media" else replyingToMessage.content,
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onReplyMessage(null) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Cancel Reply", modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha=0.1f))
                    }
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Hide icons only when user is typing (has text)
                        if (messageText.isEmpty()) {
                             // Attach Icon
                             IconButton(onClick = {
                                 mediaPickerMode = MediaPickerMode.ATTACH
                                 if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                     val imgPerm = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                     val vidPerm = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                     if (imgPerm && vidPerm) {
                                         showMediaPicker = true
                                     } else {
                                         permissionLauncher.launch(arrayOf(
                                             Manifest.permission.READ_MEDIA_IMAGES,
                                             Manifest.permission.READ_MEDIA_VIDEO
                                         ))
                                     }
                                 } else {
                                     if (androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                         showMediaPicker = true
                                     } else {
                                         permissionLauncher.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))
                                     }
                                 }
                             }) {
                                 Icon(Icons.Default.AttachFile, contentDescription = "Attach", tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                             }
                             Spacer(modifier = Modifier.width(4.dp))
                        }

                        // Input Field (Polished)
                        TextField(
                            value = messageText,
                            onValueChange = { messageText = it },
                            placeholder = { Text("Type a secure message...", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)) },
                            shape = RoundedCornerShape(24.dp),
                            maxLines = 3, // Allow expansion up to 3 lines
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                disabledIndicatorColor = Color.Transparent,
                                errorIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .onFocusChanged { isFocused = it.isFocused } // Update focus state
                        )
                        
                        Spacer(modifier = Modifier.width(12.dp))
                        
                        // Send / Record Button
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(if (isRecording) Color.Red else UnderByteGreen, CircleShape)
                                .pointerInput(messageText) {
                                    if (messageText.isNotBlank()) {
                                        // Standard Tap to Send
                                        detectTapGestures(
                                            onTap = {
                                                onSendMessage(messageText)
                                                messageText = ""
                                            }
                                        )
                                    } else {
                                        // Press and Hold to Record
                                        detectTapGestures(
                                            onPress = {
                                                if (androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                                    recordingDurationMs = 0L
                                                    isRecording = true
                                                    audioRecorder.startRecording()
                                                    
                                                    val success = tryAwaitRelease()
                                                    
                                                    isRecording = false
                                                    val audioFile = audioRecorder.stopRecording()
                                                    
                                                    if (success && audioFile != null && audioFile.exists() && audioFile.length() > 0) {
                                                        // Get Uri for the file
                                                        val uri = androidx.core.content.FileProvider.getUriForFile(
                                                            context,
                                                            "${context.packageName}.provider",
                                                            audioFile
                                                        )
                                                        val timestamp = java.text.SimpleDateFormat("yyyyMMddHHmm", java.util.Locale.getDefault()).format(java.util.Date())
                                                        onFileSelected(uri, "audio", "VoiceMemo_$timestamp")
                                                    }
                                                } else {
                                                    permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                                }
                                            }
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                             if (isRecording) {
                                  Icon(Icons.Default.Mic, contentDescription = "Recording", tint = Color.White)
                             } else if (messageText.isNotBlank()) {
                                  Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White)
                             } else {
                                  Icon(Icons.Default.Mic, contentDescription = "Hold to Record", tint = Color.White)
                             }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatBubble(
    roomCode: String,
    senderName: String,
    message: String,
    replyToSender: String? = null,
    replyToContent: String? = null,
    timestampStr: String,
    messageTimestampMs: Long,
    messageTimerSetting: String,
    isMe: Boolean,
    showUserInfo: Boolean,
    messageId: Int = 0,
    onMediaClick: (String, String, String) -> Unit = { _, _, _ -> },
    onDownloadMedia: (String, String, String) -> Unit = { _, _, _ -> },
    onMediaOpened: (String, String?, String) -> Unit = { _, _, _ -> },
    downloadingMedia: Map<String, DownloadingMedia> = emptyMap(),
    localMediaPaths: Map<String, String> = emptyMap(),
    mediaOpenedTimestamps: Map<String, Long> = emptyMap(),
    roomClosed: Boolean = false,
    onReplyMessage: (Message?) -> Unit = {},
    onMessageExpired: (Int, String, Boolean) -> Unit = { _, _, _ -> } // msgId, mediaUrl (empty if text), isMe
) {
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    val bubbleMaxWidth = screenWidth * 0.75f
    val isDark = isSystemInDarkTheme() // Check for Dark Mode
    
    val isMediaMessage = message.startsWith("[FILE:") || message.startsWith("[IMAGE:") || message.startsWith("[VIDEO:")
    
    // --- Disappearing Message Timer ---
    // Helper: convert timer setting string to milliseconds
    fun parseTimerMs(setting: String): Long = when (setting) {
        "5s" -> 5_000L
        "15s" -> 15_000L
        "30s" -> 30_000L
        "1m" -> 60_000L
        "2m" -> 120_000L
        "5m" -> 300_000L
        else -> {
            val v = setting.dropLast(1).toLongOrNull() ?: 15L
            when (setting.lastOrNull()?.lowercaseChar()) {
                's' -> v * 1_000L
                'm' -> v * 60_000L
                'h' -> v * 3_600_000L
                else -> 15_000L
            }
        }
    }

    val mediaTimerKey = remember(roomCode, senderName, messageTimestampMs, messageId, message) {
        val mediaUrl = if (message.startsWith("[FILE:")) {
            val typeEndIndex = message.indexOf("]")
            if (typeEndIndex > 6) message.substring(typeEndIndex + 1).trim() else null
        } else {
            null
        }
        val stableId = when {
            !mediaUrl.isNullOrBlank() -> "url:${mediaUrl.hashCode()}"
            messageId > 0 -> "id:$messageId"
            else -> "ts:$messageTimestampMs:${message.hashCode()}"
        }
        "$roomCode|$senderName|$stableId"
    }
    val beginTime: Long? = if (isMediaMessage && !isMe) {
        mediaOpenedTimestamps[mediaTimerKey]
    } else {
        messageTimestampMs
    }
    var offsetX by remember { mutableStateOf(0f) }

    // Eagerly compute initial expired state to avoid a "flash then disappear" on first render
    val initialExpired = remember(beginTime, messageTimerSetting) {
        if (beginTime == null) false
        else System.currentTimeMillis() > beginTime + parseTimerMs(messageTimerSetting)
    }
    var timeLeftStr by remember { mutableStateOf("") }
    var isExpired by remember { mutableStateOf(initialExpired) }

    LaunchedEffect(beginTime, messageTimerSetting) {
        if (beginTime == null) {
            timeLeftStr = messageTimerSetting
            return@LaunchedEffect
        }
        val timerDurationMs = parseTimerMs(messageTimerSetting)
        val expirationTime = beginTime + timerDurationMs

        while (true) {
            val now = System.currentTimeMillis()
            val diff = expirationTime - now
            if (diff <= 0) {
                isExpired = true
                // Notify callback with messageId + url (url empty for plain text messages)
                if (isMediaMessage) {
                    val typeEndIndex = message.indexOf("]")
                    if (typeEndIndex > 6) {
                        val url = message.substring(typeEndIndex + 1).trim()
                        onMessageExpired(messageId, url, isMe)
                    }
                } else {
                    onMessageExpired(messageId, "", isMe)
                }
                break
            }

            val displayDiff = minOf(diff, timerDurationMs)
            val minutes = java.util.concurrent.TimeUnit.MILLISECONDS.toMinutes(displayDiff)
            val seconds = java.util.concurrent.TimeUnit.MILLISECONDS.toSeconds(displayDiff) % 60
            timeLeftStr = String.format(Locale.US, "%d:%02d", minutes, seconds)

            kotlinx.coroutines.delay(1000)
        }
    }
    
    if (isExpired) {
        // Don't render bubble if time is up
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (offsetX > 150f) {
                            // Trigger Reply when dragged far enough right
                            // Create a temporary Message object to pass to the callback
                            onReplyMessage(
                                Message(
                                    senderName = senderName,
                                    content = message,
                                    timestamp = messageTimestampMs
                                )
                            )
                        }
                        offsetX = 0f // Reset position
                    },
                    onDragCancel = { offsetX = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        // Only allow dragging rightward (positive) up to a max
                        offsetX = (offsetX + dragAmount).coerceIn(0f, 250f)
                    }
                )
            }
            .offset { androidx.compose.ui.unit.IntOffset(offsetX.toInt(), 0) },
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start
    ) {
        // Avatar removed
        
        Column(horizontalAlignment = if (isMe) Alignment.End else Alignment.Start) {
            if (!isMe && showUserInfo) {
                Text(
                    text = senderName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 4.dp, start = 4.dp)
                )
            }
            
            // Quoted Reply Block
            if (replyToSender != null && replyToContent != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.padding(bottom = 4.dp).widthIn(max = bubbleMaxWidth)
                ) {
                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.width(3.dp).height(30.dp).background(UnderByteGreen, RoundedCornerShape(1.dp)))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(text = replyToSender, style = MaterialTheme.typography.labelSmall, color = UnderByteGreen, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (replyToContent.startsWith("[FILE:")) "Media" else replyToContent,
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            
            Surface(
                // Dark mode logic: If receiver (!isMe) and Dark Mode, use Dark Gray. Else White.
                color = if (isMe) UnderByteGreen.copy(alpha = 0.1f) else (if (isDark) Color(0xFF1E1E1E) else Color.White),
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = if (isMe) 0.dp else 16.dp, bottomStart = if (isMe) 16.dp else 0.dp),
                shadowElevation = 1.dp,
                modifier = Modifier.widthIn(max = bubbleMaxWidth) // Limit width to 75%
            ) {
                 if (message.startsWith("[FILE:")) {
                     // Parse File Message
                     // Format: [FILE:TYPE] URL
                     val typeEndIndex = message.indexOf("]")
                     if (typeEndIndex > 6) {
                         val type = message.substring(6, typeEndIndex)
                         val serverUrl = message.substring(typeEndIndex + 1).trim()
                         
                         // Check for local path or download state
                         val localPath = localMediaPaths[serverUrl]
                         val downloadState = downloadingMedia[serverUrl]
                         val isDownloading = downloadState != null && downloadState.status == "downloading"
                         
                         // Use local path if available, otherwise use server URL
                         // Prepend file:// for local paths so Uri.parse works correctly
                         val mediaUri = if (localPath != null) {
                             "file://$localPath"
                         } else {
                             serverUrl
                         }
                         
                         Column(modifier = Modifier.padding(8.dp)) {
                             Box {
                                 when (type) {
                                     "IMAGE" -> {
                                         // Steganography auto-detect (only for receiver after download)
                                         var hasStagnoMsg by remember(localPath) { mutableStateOf(false) }
                                         var revealedMsg by remember { mutableStateOf<String?>(null) }
                                         var showRevealDialog by remember { mutableStateOf(false) }

                                         // Run stego detection once when local file is available and receiver
                                         LaunchedEffect(localPath) {
                                             if (!isMe && localPath != null) {
                                                 hasStagnoMsg = withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                     com.madirwx.underbyte.utils.SteganographyHelper.fileHasHiddenMessage(
                                                         java.io.File(localPath)
                                                     )
                                                 }
                                             }
                                         }

                                         // Reveal dialog
                                         if (showRevealDialog) {
                                             AlertDialog(
                                                 onDismissRequest = { showRevealDialog = false },
                                                 icon = {
                                                     Icon(Icons.Default.Lock, contentDescription = null,
                                                         tint = UnderByteGreen, modifier = Modifier.size(28.dp))
                                                 },
                                                 title = { Text("Secret Message", fontWeight = FontWeight.Bold) },
                                                 text = {
                                                     Text(
                                                         text = revealedMsg ?: "Decoding…",
                                                         style = MaterialTheme.typography.bodyMedium
                                                     )
                                                 },
                                                 confirmButton = {
                                                     TextButton(onClick = { showRevealDialog = false }) {
                                                         Text("Close", color = UnderByteGreen)
                                                     }
                                                 }
                                             )
                                         }

                                         Column {
                                             SubcomposeAsyncImage(
                                                 model = ImageRequest.Builder(LocalContext.current)
                                                     .data(if (localPath != null) File(localPath) else serverUrl)
                                                     .crossfade(true)
                                                     .build(),
                                                 contentDescription = "Attached Image",
                                                 loading = {
                                                     if (localPath != null || isDownloading) {
                                                         Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                             CircularProgressIndicator(
                                                                 modifier = Modifier.size(24.dp),
                                                                 color = UnderByteGreen
                                                             )
                                                         }
                                                     }
                                                 },
                                                 modifier = Modifier
                                                     .fillMaxWidth()
                                                     .aspectRatio(1.5f)
                                                     .clip(RoundedCornerShape(8.dp))
                                                     .clickable(enabled = localPath != null) {
                                                        onMediaOpened(mediaTimerKey, localPath, "image")
                                                         onMediaClick(mediaUri, "image", "Image")
                                                     },
                                                 contentScale = ContentScale.Crop
                                             )

                                             // Reveal Secret button – only shown for receiver when stego detected
                                             if (hasStagnoMsg) {
                                                 val coroutineScope = rememberCoroutineScope()
                                                 Surface(
                                                     color = UnderByteGreen.copy(alpha = 0.12f),
                                                     shape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp),
                                                     modifier = Modifier
                                                         .fillMaxWidth()
                                                         .clickable {
                                                             showRevealDialog = true
                                                             if (revealedMsg == null) {
                                                                 coroutineScope.launch {
                                                                     revealedMsg = withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                                         com.madirwx.underbyte.utils.SteganographyHelper.decodeFromFile(
                                                                             java.io.File(localPath!!)
                                                                         ) ?: "Could not read hidden message"
                                                                     }
                                                                 }
                                                             }
                                                         }
                                                 ) {
                                                     Row(
                                                         modifier = Modifier
                                                             .fillMaxWidth()
                                                             .padding(horizontal = 12.dp, vertical = 8.dp),
                                                         verticalAlignment = Alignment.CenterVertically,
                                                         horizontalArrangement = Arrangement.Center
                                                     ) {
                                                         Icon(
                                                             Icons.Default.Lock,
                                                             contentDescription = null,
                                                             tint = UnderByteGreen,
                                                             modifier = Modifier.size(16.dp)
                                                         )
                                                         Spacer(modifier = Modifier.width(6.dp))
                                                         Text(
                                                             "Reveal Secret Message",
                                                             style = MaterialTheme.typography.labelMedium,
                                                             fontWeight = FontWeight.SemiBold,
                                                             color = UnderByteGreen
                                                         )
                                                     }
                                                 }
                                             }
                                         }
                                     }
                                     "VIDEO" -> {
                                         // Placeholder for video
                                         Box(
                                             modifier = Modifier
                                                 .fillMaxWidth()
                                                 .height(150.dp)
                                                 .background(Color.Black, RoundedCornerShape(8.dp))
                                                 .clickable(enabled = localPath != null) {
                                                    onMediaOpened(mediaTimerKey, localPath, "video")
                                                     onMediaClick(mediaUri, "video", "Video")
                                                 },
                                             contentAlignment = Alignment.Center
                                         ) {
                                             if (localPath != null) {
                                                 Icon(
                                                     Icons.Default.PlayCircle,
                                                     contentDescription = "Video",
                                                     tint = Color.White,
                                                     modifier = Modifier.size(48.dp)
                                                 )
                                             }
                                         }
                                     }
                                     "AUDIO" -> {
                                         // WhatsApp-style audio player card
                                         val localAudioPath = localMediaPaths[serverUrl]
                                         val audioDownloadState = downloadingMedia[serverUrl]
                                         val isAudioDownloading = audioDownloadState?.status == "downloading"
                                         // Wire onMediaOpened to kick off disappearing timer after audio finishes
                                         AudioPlayerCard(
                                             audioUri = serverUrl,
                                             isMe = isMe,
                                             localPath = localAudioPath,
                                             isDownloading = isAudioDownloading,
                                             downloadProgress = audioDownloadState?.progress ?: 0,
                                             onDownloadClick = { onDownloadMedia(serverUrl, roomCode, type) },
                                             onPlayStart = { onMediaOpened(mediaTimerKey, localAudioPath, "audio") },
                                             roomClosed = roomClosed,
                                             modifier = Modifier.padding(4.dp)
                                         )
                                     }
                                     else -> {
                                         // WhatsApp-style document card with open-in-app intent
                                         val docContext = LocalContext.current
                                         val ext = serverUrl.substringAfterLast(".", "FILE").uppercase().take(4)
                                         val mimeType = when (ext.lowercase()) {
                                             "pdf"  -> "application/pdf"
                                             "doc"  -> "application/msword"
                                             "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                             "xls"  -> "application/vnd.ms-excel"
                                             "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                                             "ppt"  -> "application/vnd.ms-powerpoint"
                                             "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                                             "txt"  -> "text/plain"
                                             "zip"  -> "application/zip"
                                             else   -> "*/*"
                                         }
                                         Row(
                                             modifier = Modifier
                                                 .fillMaxWidth()
                                                 .clip(RoundedCornerShape(8.dp))
                                                 .clickable {
                                                     if (localPath != null) {
                                                         val file = java.io.File(localPath)
                                                         val fileUri = androidx.core.content.FileProvider.getUriForFile(
                                                             docContext,
                                                             "${docContext.packageName}.provider",
                                                             file
                                                         )
                                                         val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                                             setDataAndType(fileUri, mimeType)
                                                             addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                             addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                         }
                                                         runCatching { 
                                                             docContext.startActivity(intent) 
                                                            onMediaOpened(mediaTimerKey, localPath, "other")
                                                         }
                                                     } else {
                                                         onDownloadMedia(serverUrl, roomCode, type)
                                                     }
                                                 }
                                                 .padding(8.dp),
                                             verticalAlignment = Alignment.CenterVertically,
                                             horizontalArrangement = Arrangement.spacedBy(12.dp)
                                         ) {
                                             // Extension badge
                                             Box(
                                                 modifier = Modifier
                                                     .size(44.dp)
                                                     .background(
                                                         if (isMe) UnderByteGreen else MaterialTheme.colorScheme.primary,
                                                         RoundedCornerShape(10.dp)
                                                     ),
                                                 contentAlignment = Alignment.Center
                                             ) {
                                                 Text(
                                                     text = ext,
                                                     color = Color.White,
                                                     fontWeight = FontWeight.Bold,
                                                     style = MaterialTheme.typography.labelSmall
                                                 )
                                             }
                                             Column(modifier = Modifier.weight(1f)) {
                                                 Text(
                                                     text = serverUrl.substringAfterLast("/"),
                                                     style = MaterialTheme.typography.bodySmall,
                                                     fontWeight = FontWeight.SemiBold,
                                                     maxLines = 2,
                                                     overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                                     color = MaterialTheme.colorScheme.onSurface
                                                 )
                                                 Spacer(modifier = Modifier.height(2.dp))
                                                 Text(
                                                     text = if (localPath != null) "Tap to open" else "Tap to download",
                                                     style = MaterialTheme.typography.labelSmall,
                                                     color = if (localPath != null) UnderByteGreen.copy(alpha = 0.8f)
                                                             else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                                 )
                                             }
                                             Icon(
                                                 if (localPath != null) Icons.Default.AttachFile
                                                 else Icons.Default.Download,
                                                 contentDescription = null,
                                                 modifier = Modifier.size(20.dp),
                                                 tint = if (localPath != null) UnderByteGreen
                                                         else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                             )
                                         }
                                     }
                                 }
                                 
                                 // Download progress overlay (for receiver when downloading)
                                 // (Skipped for AUDIO - AudioPlayerCard handles this natively)
                                 if (type != "AUDIO") {
                                     if (isDownloading && downloadState != null) {
                                         Box(
                                             modifier = Modifier
                                                 .matchParentSize()
                                                 .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                                             contentAlignment = Alignment.Center
                                         ) {
                                             Box(contentAlignment = Alignment.Center) {
                                                 CircularProgressIndicator(
                                                     progress = { downloadState.progress / 100f },
                                                     modifier = Modifier.size(48.dp),
                                                     color = UnderByteGreen,
                                                     trackColor = Color.White.copy(alpha = 0.3f),
                                                     strokeWidth = 3.dp
                                                 )
                                                 Text(
                                                     text = "${downloadState.progress}%",
                                                     style = MaterialTheme.typography.labelSmall,
                                                     color = Color.White,
                                                     fontWeight = FontWeight.Bold
                                                 )
                                             }
                                         }
                                     } else if (localPath == null && !isDownloading) {
                                         // Not downloading and not cached - show Download Overlay
                                         Box(
                                             modifier = Modifier
                                                 .matchParentSize()
                                                 .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                                 .clickable { onDownloadMedia(serverUrl, roomCode, type) },
                                             contentAlignment = Alignment.Center
                                         ) {
                                             Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                 Icon(
                                                     imageVector = Icons.Default.Download,
                                                     contentDescription = "Download",
                                                     tint = Color.White,
                                                     modifier = Modifier
                                                         .size(36.dp)
                                                         .background(UnderByteGreen.copy(alpha = 0.8f), CircleShape)
                                                         .padding(8.dp)
                                                 )
                                                 Spacer(modifier = Modifier.height(4.dp))
                                                 Text(
                                                     text = "Download", 
                                                     color = Color.White, 
                                                     style = MaterialTheme.typography.labelMedium
                                                 )
                                             }
                                         }
                                     }
                                 }
                             }
                         }
                     } else {
                         Text(text = message, modifier = Modifier.padding(16.dp)) 
                     }
                 } else {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                 }
            }
            
            // Timestamp and Timer always shown
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = timestampStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    maxLines = 1
                )
                Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.error)
                Text(
                    text = timeLeftStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun UploadingMediaBubble(
    upload: UploadingMedia,
    currentUser: String
) {
    val safeProgress = upload.progress.coerceIn(0, 100)
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    val bubbleMaxWidth = screenWidth * 0.75f

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Column(horizontalAlignment = Alignment.End) {
            Surface(
                color = UnderByteGreen.copy(alpha = 0.1f),
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 0.dp, bottomStart = 16.dp),
                shadowElevation = 1.dp,
                modifier = Modifier.widthIn(max = bubbleMaxWidth)
            ) {
                Box(modifier = Modifier.padding(8.dp)) {
                    when (upload.type) {
                        "image" -> {
                            SubcomposeAsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(upload.localUri)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Uploading Image",
                                loading = {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = UnderByteGreen)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.5f)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        "video" -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .background(Color.Black, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.PlayCircle, contentDescription = "Video", tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(48.dp))
                            }
                        }
                        "audio" -> {
                            Row(
                                modifier = Modifier.padding(12.dp).widthIn(min = 200.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(modifier = Modifier.size(40.dp).background(UnderByteGreen, CircleShape), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                                Box(modifier = Modifier.weight(1f).height(24.dp)) {
                                     Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                                         repeat(15) {
                                             val h = (0.3f + Math.random().toFloat() * 0.7f)
                                             Box(modifier = Modifier.width(3.dp).fillMaxHeight(h).background(UnderByteGreen.copy(alpha=0.5f), CircleShape))
                                         }
                                     }
                                }
                            }
                        }
                        else -> {
                            val path = upload.localUri.path ?: ""
                            val ext = if (path.contains(".")) path.substringAfterLast(".").uppercase().take(4) else "FILE"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .background(UnderByteGreen, RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = ext,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sending Document...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Progress overlay
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                progress = { safeProgress / 100f },
                                modifier = Modifier.size(48.dp),
                                color = UnderByteGreen,
                                trackColor = Color.White.copy(alpha = 0.3f),
                                strokeWidth = 3.dp
                            )
                            Text(
                                text = "${safeProgress}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Sending...",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
fun AttachmentOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .background(UnderByteGreen.copy(alpha = 0.1f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = UnderByteGreen)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}



fun Modifier.dashedBorder(width: androidx.compose.ui.unit.Dp, color: Color, cornerRadius: androidx.compose.ui.unit.Dp) = drawBehind {
    val stroke = Stroke(
        width = width.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
    )
    drawRoundRect(
        color = color,
        style = stroke,
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerRadius.toPx())
    )
}

@Preview
@Composable
fun ChatScreenPreview() {
    MaterialTheme {
        ChatScreen(roomCode = "A7X9K2", currentUser = "CryptoWolf294")
    }
}
