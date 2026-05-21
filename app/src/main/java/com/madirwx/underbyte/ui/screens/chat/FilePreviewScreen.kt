package com.madirwx.underbyte.ui.screens.chat

import android.graphics.BitmapFactory
import android.net.Uri
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.rememberAsyncImagePainter
import com.madirwx.underbyte.ui.theme.UnderByteGreen
import com.madirwx.underbyte.utils.SteganographyHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.File

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilePreviewScreen(
    fileUri: Uri,
    fileType: String, // "image", "video", "audio", "other"
    fileName: String,
    viewOnly: Boolean = false,
    onBackClick: () -> Unit,
    onSendClick: (Uri, String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enableStagno by remember(fileUri, fileType) { mutableStateOf(false) }
    var secretText by remember(fileUri, fileType) { mutableStateOf("") }
    var isApplyingStagno by remember(fileUri, fileType) { mutableStateOf(false) }
    var stagedImageUri by remember(fileUri, fileType) { mutableStateOf(fileUri) }
    var stagnoError by remember(fileUri, fileType) { mutableStateOf<String?>(null) }
    var showStagnoDialog by remember(fileUri, fileType) { mutableStateOf(false) }
    var maxStagnoUtf8Bytes by remember(fileUri) { mutableIntStateOf(-1) }

    LaunchedEffect(fileUri, fileType) {
        if (fileType != "image") {
            maxStagnoUtf8Bytes = -1
            return@LaunchedEffect
        }
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(fileUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }
        }
        maxStagnoUtf8Bytes = SteganographyHelper.maxHiddenUtf8BytesForDimensions(
            opts.outWidth,
            opts.outHeight
        )
    }

    LaunchedEffect(enableStagno) {
        if (!enableStagno) {
            stagedImageUri = fileUri
            secretText = ""
            stagnoError = null
        }
    }

    if (showStagnoDialog && fileType == "image") {
        AlertDialog(
            onDismissRequest = {
                if (!isApplyingStagno) {
                    showStagnoDialog = false
                    if (stagedImageUri == fileUri) {
                        enableStagno = false
                    }
                }
            },
            title = { Text("Add hidden message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Write a secret message to embed in this image.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (maxStagnoUtf8Bytes >= 0) {
                        Text(
                            text = if (maxStagnoUtf8Bytes == 0) {
                                "This image is too small to hide a message."
                            } else {
                                "Max $maxStagnoUtf8Bytes bytes for this image."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (maxStagnoUtf8Bytes == 0) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                        )
                    }
                    OutlinedTextField(
                        value = secretText,
                        onValueChange = { new ->
                            stagnoError = null
                            val cap = if (maxStagnoUtf8Bytes < 0) Int.MAX_VALUE else maxStagnoUtf8Bytes
                            secretText = SteganographyHelper.truncateUtf8ToByteLimit(new, cap)
                        },
                        placeholder = { Text("Secret message") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                        isError = !stagnoError.isNullOrBlank(),
                        enabled = !isApplyingStagno && maxStagnoUtf8Bytes != 0,
                        supportingText = {
                            if (maxStagnoUtf8Bytes > 0) {
                                val used = secretText.toByteArray(Charsets.UTF_8).size
                                Text(
                                    "$used / $maxStagnoUtf8Bytes bytes",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    )
                    if (!stagnoError.isNullOrBlank()) {
                        Text(
                            text = stagnoError ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = secretText.trim()
                        if (trimmed.isBlank()) {
                            stagnoError = "Please enter a secret message."
                            return@TextButton
                        }
                        val msgBytes = trimmed.toByteArray(Charsets.UTF_8).size
                        if (maxStagnoUtf8Bytes > 0 && msgBytes > maxStagnoUtf8Bytes) {
                            stagnoError = "Message is too long for this image."
                            return@TextButton
                        }
                        isApplyingStagno = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    val outFile = File(
                                        context.cacheDir,
                                        "stagno_${System.currentTimeMillis()}.png"
                                    )
                                    val stream: InputStream? =
                                        context.contentResolver.openInputStream(fileUri)
                                    val sourceBitmap = BitmapFactory.decodeStream(stream)
                                    stream?.close()
                                    requireNotNull(sourceBitmap) { "Could not decode selected image." }
                                    val ok = SteganographyHelper.encodeToFile(
                                        source = sourceBitmap,
                                        message = trimmed,
                                        outputFile = outFile
                                    )
                                    requireNotNull(ok) {
                                        "Image too small for this message, or encoding failed. Use a larger image or shorter text."
                                    }
                                    androidx.core.content.FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.provider",
                                        outFile
                                    )
                                }
                            }
                            isApplyingStagno = false
                            result.onSuccess {
                                stagedImageUri = it
                                enableStagno = true
                                stagnoError = null
                                showStagnoDialog = false
                            }.onFailure {
                                stagnoError = it.message ?: "Failed to apply steganography."
                            }
                        }
                    },
                    enabled = !isApplyingStagno && maxStagnoUtf8Bytes > 0
                ) {
                    if (isApplyingStagno) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Apply", color = UnderByteGreen)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        if (!isApplyingStagno) {
                            showStagnoDialog = false
                            if (stagedImageUri == fileUri) {
                                enableStagno = false
                            }
                        }
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Determine an appropriate background: black for media, surface for docs/audio
    val bgColor = when (fileType) {
        "image", "video" -> Color.Black
        else -> MaterialTheme.colorScheme.background
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (viewOnly) "View" else "Preview",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (fileType == "audio" || fileType == "other")
                        MaterialTheme.colorScheme.surface else Color.Black,
                    titleContentColor = if (fileType == "audio" || fileType == "other")
                        MaterialTheme.colorScheme.onSurface else Color.White,
                    navigationIconContentColor = if (fileType == "audio" || fileType == "other")
                        MaterialTheme.colorScheme.onSurface else Color.White
                )
            )
        },
        containerColor = bgColor
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Content Preview
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (!viewOnly) 88.dp else 0.dp),
                contentAlignment = Alignment.Center
            ) {
                when (fileType) {
                    "image" -> {
                        Image(
                            painter = rememberAsyncImagePainter(stagedImageUri),
                            contentDescription = "Image Preview",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    "video" -> {
                        VideoPlayer(uri = fileUri)
                    }
                    "audio" -> {
                        // Same WhatsApp-style audio card used in the chat
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            // Mic icon header
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .background(UnderByteGreen.copy(alpha = 0.15f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Mic,
                                    contentDescription = null,
                                    tint = UnderByteGreen,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = fileName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            // Full-width audio card (local path from the URI)
                            AudioPlayerCard(
                                audioUri = fileUri.toString(),
                                isMe = true,
                                localPath = if (fileUri.scheme == "file") fileUri.path else null,
                                isAvailableLocally = true, // file is on device, don't show Download
                                isDownloading = false,
                                downloadProgress = 100,
                                onDownloadClick = {},
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                            )
                        }
                    }
                    else -> {
                        // WhatsApp-style document card
                        val extension = fileName.substringAfterLast(".", "FILE").uppercase()
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                shadowElevation = 4.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    // Extension badge
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .background(UnderByteGreen, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = extension.take(4),
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    }
                                    // File info
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = fileName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "$extension Document",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                                        )
                                    }
                                    Icon(
                                        Icons.AutoMirrored.Filled.InsertDriveFile,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Tap Send to share this document",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            }

            // Bottom Send Bar
            if (!viewOnly) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            if (fileType == "image" || fileType == "video")
                                Color.Black.copy(alpha = 0.5f)
                            else
                                MaterialTheme.colorScheme.surface
                        )
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (fileType == "audio" || fileType == "other") {
                        Text(
                            text = "Send to chat",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (fileType == "image") {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Switch(
                                    checked = enableStagno,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            enableStagno = true
                                            showStagnoDialog = true
                                        } else {
                                            enableStagno = false
                                            showStagnoDialog = false
                                        }
                                    }
                                )
                                Text(
                                    text = "Add hidden message",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (enableStagno && stagedImageUri != fileUri) {
                                Text(
                                    text = "Hidden message applied",
                                    color = UnderByteGreen,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                    FloatingActionButton(
                        onClick = {
                            val uriToSend = if (fileType == "image") stagedImageUri else fileUri
                            val nameToSend = if (fileType == "image" && enableStagno && uriToSend != fileUri) {
                                "StagnoImage.png"
                            } else {
                                fileName
                            }
                            onSendClick(uriToSend, fileType, nameToSend)
                        },
                        containerColor = UnderByteGreen,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(50)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayer(uri: Uri) {
    val context = LocalContext.current
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.release()
        }
    }

    AndroidView(
        factory = {
            PlayerView(context).apply {
                player = exoPlayer
                layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
                useController = true
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}
