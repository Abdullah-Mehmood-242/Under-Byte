package com.madirwx.underbyte.ui.screens.home

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.NoAccounts
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.madirwx.underbyte.ui.theme.UnderByteGreen

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun HomeScreen(
    isCreatingRoom: Boolean = false,
    onCreateRoom: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onJoinRoom: (String, String) -> Unit = { _, _ -> }, // username, roomCode
    onMyRoomsClick: () -> Unit = {},
    joinError: String? = null,
    onDismissError: () -> Unit = {},
    onResetLoading: () -> Unit = {},
    createRoomSuccess: Boolean = false,
    onResetCreateRoomSuccess: () -> Unit = {},
    createRoomError: String? = null,
    onDismissCreateRoomError: () -> Unit = {}
) {
    val showCreateRoomSheet = remember { mutableStateOf(false) }
    val showJoinRoomSheet = remember { mutableStateOf(false) }
    
    // Close sheet on success
    LaunchedEffect(createRoomSuccess) {
        if (createRoomSuccess) {
            showCreateRoomSheet.value = false
            onResetCreateRoomSuccess()
        }
    }
    
    // Create Room Error Dialog
    if (createRoomError != null) {
        AlertDialog(
            onDismissRequest = onDismissCreateRoomError,
            title = { Text("Could Not Create Room") },
            text = { Text(createRoomError) },
            confirmButton = {
                TextButton(onClick = onDismissCreateRoomError) {
                    Text("OK", color = UnderByteGreen)
                }
            },
            icon = { Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
        )
    }

    // Join Room Error Dialog
    if (joinError != null) {
        AlertDialog(
            onDismissRequest = onDismissError,
            title = { Text("Error") },
            text = { Text(joinError) },
            confirmButton = {
                TextButton(onClick = onDismissError) {
                    Text("OK", color = UnderByteGreen)
                }
            },
            icon = { Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
        )
    }

    if (showCreateRoomSheet.value) {
        CreateRoomSheet(
            isLoading = isCreatingRoom,
            onDismissRequest = { 
                // Always allow dismissal and reset loading state
                showCreateRoomSheet.value = false 
                onResetLoading()
            },
            onCreateRoom = { username, roomTimeout, messageTimer, roomCode ->
                onCreateRoom(username, roomTimeout, messageTimer, roomCode)
            }
        )
    }
    
    if (showJoinRoomSheet.value) {
        JoinRoomSheet(
            isLoading = isCreatingRoom, 
            onDismissRequest = { 
                showJoinRoomSheet.value = false
                onResetLoading()
            },
            onJoinRoom = onJoinRoom
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isCompact = maxWidth < 360.dp || maxHeight < 700.dp
        val horizontalPadding: Dp = if (isCompact) 14.dp else 24.dp
        val topIconSize: Dp = if (isCompact) 52.dp else 64.dp
        val topIconInnerSize: Dp = if (isCompact) 26.dp else 32.dp
        val actionButtonHeight: Dp = if (isCompact) 50.dp else 56.dp

        Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        // Scrollable Top Section
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(if (isCompact) 16.dp else 32.dp))

            // Top Security Badge
//            SecurityBadge()

            Spacer(modifier = Modifier.height(24.dp))

            // Header Icon (Adjust/Target)
            Box(
                modifier = Modifier
                    .size(topIconSize)
                    .clip(RoundedCornerShape(16.dp))
                    .background(UnderByteGreen),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Adjust,
                    contentDescription = "Logo",
                    tint = Color.White,
                    modifier = Modifier.size(topIconInnerSize)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Title and Subtitle
            Text(
                text = "Under Byte",
                style = if (isCompact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Start a secure temporary chat",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Create Room Button
            Button(
                onClick = { showCreateRoomSheet.value = true },
                colors = ButtonDefaults.buttonColors(containerColor = UnderByteGreen),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(actionButtonHeight)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Create New Room",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Join Room Button
            OutlinedButton(
                onClick = { showJoinRoomSheet.value = true },
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                border = null,
                shape = RoundedCornerShape(12.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(actionButtonHeight)
            ) {
                 Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                 Spacer(modifier = Modifier.width(8.dp))
                 Text(
                     text = "Join Existing Room",
                     style = MaterialTheme.typography.titleMedium,
                     fontWeight = FontWeight.Bold
                 )
            }
            
            Spacer(modifier = Modifier.height(48.dp))
            // Privacy Features Section
            PrivacyFeaturesSection()
            Spacer(modifier = Modifier.height(24.dp))
        }

        // Fixed Footer
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = if (isCompact) 8.dp else 16.dp)
        ) {
            Text(
                text = "Created by • Team Shadow",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                textAlign = TextAlign.Center
            )
        }
    }
            FloatingActionButton(
                onClick = onMyRoomsClick,
                containerColor = UnderByteGreen,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        bottom = 60.dp,
                        end = 32.dp
                    )
            ) {
                Icon(Icons.Default.MeetingRoom, contentDescription = "My Rooms")
            }
        }
    }
}

//@Composable
//fun SecurityBadge() {
//    Surface(
//        shape = RoundedCornerShape(50),
//        color = MaterialTheme.colorScheme.surface,
//        shadowElevation = 1.dp,
//        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f), RoundedCornerShape(50))
//    ) {
//        Row(
//            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
//            verticalAlignment = Alignment.CenterVertically
//        ) {
//            Icon(
//                Icons.Default.Lock,
//                contentDescription = null,
//                modifier = Modifier.size(14.dp),
//                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
//            )
//            Spacer(modifier = Modifier.width(8.dp))
//            Text(
//                text = "End-to-end encrypted • Zero trace • Auto-delete",
//                style = MaterialTheme.typography.labelSmall,
//                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
//            )
//        }
//    }
//}

@Composable
fun PrivacyFeaturesSection() {
    val features = listOf(
        Triple(Icons.Default.NoAccounts, "Anonymous", "No registration"),
        Triple(Icons.Default.Timer, "Auto-Delete", "5s to 5m timers"),
        Triple(Icons.Default.Image, "Steganography", "Hide Message in Image"),
        Triple(Icons.Default.VisibilityOff, "Screenshot", "Protection")
    )
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.VerifiedUser,
                    contentDescription = null,
                    tint = UnderByteGreen,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Privacy Features",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            val featureRows = features.chunked(2)
            featureRows.forEachIndexed { rowIndex, row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { feature ->
                        PrivacyCard(
                            icon = feature.first,
                            title = feature.second,
                            subtitle = feature.third,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (rowIndex < featureRows.lastIndex) {
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
fun PrivacyCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier.height(110.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = UnderByteGreen,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Preview
@Composable
fun HomeScreenPreview() {
    MaterialTheme {
        HomeScreen()
    }
}
