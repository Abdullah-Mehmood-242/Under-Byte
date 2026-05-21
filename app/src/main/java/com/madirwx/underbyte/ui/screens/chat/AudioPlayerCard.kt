package com.madirwx.underbyte.ui.screens.chat

import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.madirwx.underbyte.ui.theme.UnderByteGreen
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun AudioPlayerCard(
    audioUri: String,
    isMe: Boolean,
    localPath: String?,    // null = not yet downloaded (receiver)
    isAvailableLocally: Boolean = false, // true when file is on device (preview), skips Download button
    isDownloading: Boolean,
    downloadProgress: Int,
    onDownloadClick: () -> Unit,
    onPlayStart: () -> Unit = {},
    roomClosed: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accentColor = if (isMe) UnderByteGreen else MaterialTheme.colorScheme.primary
    val surfaceColor = if (isMe) UnderByteGreen.copy(alpha = 0.15f)
                       else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)

    // Seed a fixed waveform based on uri hash so it's consistent per message
    val seed = remember(audioUri) { audioUri.hashCode() }
    val waveHeights = remember(seed) {
        List(40) { i -> 0.2f + abs(sin(i * 0.4f + seed * 0.01f).toFloat()) * 0.8f }
    }

    // ExoPlayer – only created when audio is available locally or via HTTP
    // Build ExoPlayer: prefer local file path, fall back to audioUri (content:// or http://)
    val player = remember(localPath, audioUri) {
        ExoPlayer.Builder(context).build().apply {
            val uri = when {
                localPath != null -> Uri.parse("file://$localPath")
                else -> Uri.parse(audioUri)    // handles content:// and http://
            }
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }

    var isPlaying by remember { mutableStateOf(false) }
    var hasStartedOnce by remember { mutableStateOf(false) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(roomClosed) {
        if (roomClosed) {
            player.pause()
            player.seekTo(0)
            isPlaying = false
        }
    }

    // Poll player state every second
    LaunchedEffect(player) {
        while (true) {
            isPlaying = player.isPlaying
            currentPositionMs = player.currentPosition
            durationMs = player.duration.coerceAtLeast(1L)
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0)
                player.pause()
                isPlaying = false
            }
            kotlinx.coroutines.delay(500)
        }
    }

    val progress = (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    val elapsedStr = formatAudioDuration(currentPositionMs)
    val totalStr = formatAudioDuration(durationMs)

    // Waveform animation when playing
    val infiniteTransition = rememberInfiniteTransition(label = "wave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 6.28f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "wavePhase"
    )

    Surface(
        color = surfaceColor,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.widthIn(min = 200.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Play / Download button
            // canPlay = file cached locally OR passed as available (previewing a freshly recorded/picked file)
            val canPlay = localPath != null || isAvailableLocally
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(accentColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                when {
                    !canPlay && !isDownloading -> {
                        IconButton(
                            onClick = onDownloadClick,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Download Audio",
                                tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    isDownloading -> {
                        CircularProgressIndicator(
                            progress = { downloadProgress / 100f },
                            modifier = Modifier.size(24.dp),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.3f),
                            strokeWidth = 2.dp
                        )
                    }
                    else -> {
                        IconButton(
                            onClick = {
                                if (player.isPlaying) {
                                    player.pause()
                                } else {
                                    player.play()
                                    if (!hasStartedOnce) {
                                        hasStartedOnce = true
                                        onPlayStart()
                                    }
                                }
                                isPlaying = !isPlaying
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Waveform + timer section
            Column(modifier = Modifier.weight(1f)) {
                // Waveform bars
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    waveHeights.forEachIndexed { i, baseHeight ->
                        val fraction = i.toFloat() / waveHeights.size.toFloat()
                        val animatedHeight = if (isPlaying) {
                            baseHeight + 0.3f * abs(sin((wavePhase + i * 0.3f).toDouble()).toFloat())
                        } else {
                            baseHeight
                        }
                        // Color: played part vs unplayed
                        val barColor = if (fraction <= progress) accentColor
                                        else accentColor.copy(alpha = 0.3f)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 1.dp)
                                .fillMaxHeight(animatedHeight.coerceIn(0.15f, 1f))
                                .clip(RoundedCornerShape(2.dp))
                                .background(barColor)
                                .align(Alignment.CenterVertically)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Timer row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = elapsedStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        fontSize = 10.sp
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            Icons.Default.Mic, contentDescription = null,
                            modifier = Modifier.size(10.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                        )
                        Text(
                            text = totalStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

/** Simple mm:ss formatter */
fun formatAudioDuration(ms: Long): String {
    val clampedMs = ms.coerceAtLeast(0L)
    val min = TimeUnit.MILLISECONDS.toMinutes(clampedMs)
    val sec = TimeUnit.MILLISECONDS.toSeconds(clampedMs) % 60
    return String.format("%d:%02d", min, sec)
}

/** Live recording indicator shown above the text field when mic is held */
@Composable
fun RecordingOverlay(
    durationMs: Long,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "rec")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "micAlpha"
    )

    Surface(
        color = Color.Red.copy(alpha = 0.1f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Default.Mic,
                contentDescription = "Recording",
                tint = Color.Red.copy(alpha = alpha),
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = formatAudioDuration(durationMs),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = Color.Red
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "Release to send  ·  Swipe up to cancel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        }
    }
}
