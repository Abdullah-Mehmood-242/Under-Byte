package com.madirwx.underbyte.ui.screens.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.madirwx.underbyte.ui.theme.UnderByteGreen

import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.input.pointer.pointerInput

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateRoomSheet(
    isLoading: Boolean = false,
    onDismissRequest: () -> Unit,
    onCreateRoom: (String, String, String, String) -> Unit
) {

    val chars = ('A'..'Z') + ('a'..'z') + ('0'..'9')

    fun generateRandomString(): String {
        return (1..12).map { chars.random() }.joinToString("")
    }

    fun generateNewRoomCode() : String {
        return (1..8).map { chars.random() }.joinToString("")
    }

    var username by remember { mutableStateOf(generateRandomString()) }
    var roomCode by remember { mutableStateOf(generateNewRoomCode()) }
    var roomTimeoutIndex by remember { mutableIntStateOf(1) } // Default to 1h
    var messageTimerIndex by remember { mutableIntStateOf(1) } // Default to 15s

    // Updated options as per user request
    val roomTimeouts = listOf("30m", "1h", "2h", "4h", "6h")
    val messageTimers = listOf("5s", "15s", "30s", "1m", "2m", "5m", "Custom")
    var customMessageTimer by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current


    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        modifier = Modifier.pointerInput(Unit) {
            detectTapGestures(onTap = {
                focusManager.clearFocus()
            })
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 48.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Room Settings",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismissRequest) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

             // Room Code (ReadOnly + Refresh)
            OutlinedTextField(
                value = roomCode,
                onValueChange = {  }, // Read only
                readOnly = true,
                enabled = !isLoading,
                label = { Text("Room Code") },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = if (isLoading) Color.Gray else UnderByteGreen) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = UnderByteGreen,
                    focusedLabelColor = UnderByteGreen,
                    cursorColor = UnderByteGreen
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Username Input
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Your Username (in this room)") },
                enabled = !isLoading,
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = if (isLoading) Color.Gray else UnderByteGreen) },
                trailingIcon = {
                    IconButton(onClick = { if (!isLoading) username = generateRandomString() }, enabled = !isLoading) {
                        Icon(Icons.Default.Refresh, contentDescription = "Generate Random", tint = if (isLoading) Color.Gray else UnderByteGreen)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = UnderByteGreen,
                    focusedLabelColor = UnderByteGreen,
                    cursorColor = UnderByteGreen
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Room Timeout Selector
            Text(
                text = "Room Timeout",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Room will be deleted after this duration",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                roomTimeouts.forEachIndexed { index, label ->
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = roomTimeouts.size),
                        onClick = { roomTimeoutIndex = index },
                        selected = index == roomTimeoutIndex,
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = UnderByteGreen.copy(alpha = 0.2f),
                            activeContentColor = UnderByteGreen,
                            activeBorderColor = UnderByteGreen,
                            inactiveContainerColor = Color.Transparent
                        )
                    ) {
                        Text(
                            text = label, 
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Message Timer Selector
            Text(
                text = "Disappearing Messages",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Messages auto-delete after being viewed",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Using Chips for Message Timer 
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                messageTimers.forEachIndexed { index, label ->
                    FilterChip(
                        selected = index == messageTimerIndex,
                        onClick = { messageTimerIndex = index },
                        label = { Text(label) },
                        leadingIcon = if (index == messageTimerIndex) {
                            { Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = UnderByteGreen.copy(alpha = 0.2f),
                            selectedLabelColor = UnderByteGreen,
                            selectedLeadingIconColor = UnderByteGreen
                        )
                    )
                }
            }

            if (messageTimers[messageTimerIndex] == "Custom") {
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = customMessageTimer,
                    onValueChange = { customMessageTimer = it },
                    label = { Text("Custom time (e.g. 10s, 3m, 1h)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = UnderByteGreen,
                        focusedLabelColor = UnderByteGreen
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Create Button
            Button(
                onClick = { 
                    if (!isLoading) {
                        val selectedTimer = if (messageTimers[messageTimerIndex] == "Custom") {
                            customMessageTimer.ifBlank { "15s" }
                        } else {
                            messageTimers[messageTimerIndex]
                        }
                        onCreateRoom(username, roomTimeouts[roomTimeoutIndex], selectedTimer, roomCode)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = UnderByteGreen),
                shape = RoundedCornerShape(12.dp),
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Create Room",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}
