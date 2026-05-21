package com.madirwx.underbyte.ui.screens.waiting

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.madirwx.underbyte.ui.theme.UnderByteGreen

@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatWaitingScreen(
    roomCode: String,
    onBackClick: () -> Unit = {},
    onDeleteAndBack: () -> Unit = {}
) {
    val clipboardManager = LocalClipboardManager.current
    
    // Intercept system back press
    BackHandler {
        onDeleteAndBack()
    }
    
    // Pulse Animation
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.1f, // Reduced scale for subtler effect
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f, // Reduced alpha
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseAlpha"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = UnderByteGreen, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Secure Room", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onDeleteAndBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { paddingValues ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(paddingValues)
        ) {
            val isCompact = maxWidth < 360.dp || maxHeight < 700.dp
            val screenPad: Dp = if (isCompact) 14.dp else 24.dp
            val pulseSize: Dp = if (isCompact) 140.dp else 180.dp
            val circleSize: Dp = if (isCompact) 104.dp else 130.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = screenPad)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            Spacer(modifier = Modifier.height(if (isCompact) 12.dp else 24.dp))

            // Main Visual with Pulse
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(pulseSize)
            ) {
                 // Pulse Effect
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = UnderByteGreen.copy(alpha = pulseAlpha),
                        radius = size.minDimension / 2 * pulseScale,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
                
                // Central Circle
                Box(
                    modifier = Modifier
                        .size(circleSize)
                        .clip(CircleShape)
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    UnderByteGreen.copy(alpha = 0.15f),
                                    Color.Transparent
                                )
                            )
                        )
                        .border(1.dp, UnderByteGreen.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Waiting",
                            style = MaterialTheme.typography.titleSmall,
                            color = UnderByteGreen,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "for peer",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isCompact) 18.dp else 32.dp))

            // Professional Room Code Card
            Text(
                text = "ACCESS CODE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                letterSpacing = 1.5.sp,
                fontWeight = FontWeight.Bold
            )
            
            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { clipboardManager.setText(AnnotatedString(roomCode)) }
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f),
                        RoundedCornerShape(16.dp)
                    ),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = if (isCompact) 12.dp else 20.dp, vertical = if (isCompact) 14.dp else 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Code characters with spacing
                    Box(
                        modifier = Modifier
                            .background(
                                color = UnderByteGreen.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = roomCode,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = if (isCompact) 3.sp else 6.sp
                            ),
                            color = UnderByteGreen.copy(alpha = 0.8f)
                        )
                    }
                    
                    // Copy Button (Visual only, whole card is clickable)
                    Surface(
                        shape = CircleShape,
                        color = UnderByteGreen.copy(alpha = 0.1f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                             Icon(
                                 Icons.Default.ContentCopy,
                                 contentDescription = "Copy",
                                 tint = UnderByteGreen,
                                 modifier = Modifier.size(20.dp)
                             )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Text(
                text = "Tap code to copy",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f)
            )
            
            Spacer(modifier = Modifier.height(if (isCompact) 14.dp else 24.dp))
            
            Text(
                text = "Share this code only with your trusted peer.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = if (isCompact) 8.dp else 32.dp)
            )

            Spacer(modifier = Modifier.height(if (isCompact) 22.dp else 32.dp))

            // Encrypted Badge at bottom
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        RoundedCornerShape(50)
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Icon(
                    Icons.Default.Shield, 
                    contentDescription = null, 
                    tint = UnderByteGreen.copy(alpha = 0.8f), 
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "End-to-End Encrypted",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Preview
@Composable
fun ChatWaitingScreenPreview() {
    MaterialTheme {
        ChatWaitingScreen(roomCode = "4829")
    }
}
