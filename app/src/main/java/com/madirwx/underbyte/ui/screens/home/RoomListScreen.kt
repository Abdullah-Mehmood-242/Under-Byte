package com.madirwx.underbyte.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.madirwx.underbyte.data.local.LocalRoom
import com.madirwx.underbyte.ui.theme.UnderByteGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomListScreen(
    rooms: List<LocalRoom>,
    onBackClick: () -> Unit,
    onCreateNewRoom: () -> Unit,
    onRoomClick: (LocalRoom) -> Unit
) {
    var showExitConfirmation by remember { mutableStateOf(false) }
    
    // Confirmation Dialog for exiting Room List
    if (showExitConfirmation) {
        AlertDialog(
            onDismissRequest = { showExitConfirmation = false },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Leave All Rooms?") },
            text = { 
                Text(
                    "After going back, all rooms will be deleted and all data will be erased."
                ) 
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitConfirmation = false
                        onBackClick()
                    }
                ) {
                    Text("Yes, Delete All", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirmation = false }) {
                    Text("Cancel", color = UnderByteGreen)
                }
            }
        )
    }
    
    androidx.activity.compose.BackHandler {
        if (rooms.isNotEmpty()) {
            showExitConfirmation = true
        } else {
            onBackClick()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Rooms", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { 
                        if (rooms.isNotEmpty()) {
                            showExitConfirmation = true
                        } else {
                            onBackClick()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateNewRoom, // Navigate to Home to create/join new room without deleting existing rooms
                containerColor = UnderByteGreen,
                contentColor = Color.White,
                modifier = Modifier.padding(
                    bottom = 16.dp,
                    end = 16.dp
                )
            ) {
                Icon(Icons.Default.Add, contentDescription = "New Chat")
            }
        }
    ) { padding ->
        if (rooms.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("No active rooms", color = Color.Gray)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest ?: Color(0xFFF5F5F5))
            ) {
                items(rooms) { room ->
                    RoomItem(room = room, onClick = { onRoomClick(room) })
                }
            }
        }
    }
}

@Composable
fun RoomItem(room: LocalRoom, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.MeetingRoom, 
                contentDescription = null, 
                tint = UnderByteGreen,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Room: ${room.roomCode}", 
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (room.myRole == "HOST") "Hosted by You" else "Hosted by ${room.hostName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )

                val configuration = LocalConfiguration.current
                val locale = configuration.locales[0]

                val formatter = remember(locale) {
                    SimpleDateFormat("MMM dd, h:mm a", locale)
                }

                val lastActive = formatter.format(Date(room.timestamp))

                Text(
                    text = "Last active: $lastActive",
                     style = MaterialTheme.typography.labelSmall,
                     color = Color.Gray.copy(alpha = 0.7f)
                )
            }
            
            if (room.hasUnread) {
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(12.dp)
                        .background(UnderByteGreen, CircleShape)
                )
            }
        }
    }
}
