package com.madirwx.underbyte.ui.screens.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.madirwx.underbyte.ui.theme.UnderByteGreen
import kotlin.random.Random

import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoinRoomSheet(
    isLoading: Boolean = false,
    onDismissRequest: () -> Unit,
    onJoinRoom: (String, String) -> Unit // username, roomCode
) {
    // Helper function to generate random alphanumeric string
    fun generateRandomString(): String {
        val chars = ('A'..'Z') + ('a'..'z') + ('0'..'9')
        return (1..12).map { chars.random() }.joinToString("")
    }

    var username by remember { mutableStateOf(generateRandomString()) }
    var roomCode by remember { mutableStateOf("") }
    
    val isFormValid = username.isNotBlank() && roomCode.isNotBlank()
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
                    text = "Join Room",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismissRequest) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // User Name Input (Random + Refresh)
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Your Username") },
                enabled = !isLoading,
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = if (isLoading) Color.Gray else UnderByteGreen) },
                trailingIcon = {
                    IconButton(onClick = { if (!isLoading) username = generateRandomString() }, enabled = !isLoading) {
                        Icon(Icons.Default.Refresh, contentDescription = "Generate Random", tint = if (isLoading) Color.Gray else UnderByteGreen)
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = UnderByteGreen,
                    focusedLabelColor = UnderByteGreen,
                    cursorColor = UnderByteGreen
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))
            
            // Room Code Input
            OutlinedTextField(
                value = roomCode,
                onValueChange = {
                    roomCode = it 
                },
                label = { Text("Enter Room Code") },
                placeholder = { Text("e.g. A7X9K2") },
                enabled = !isLoading,
                leadingIcon = { Icon(Icons.Default.VpnKey, contentDescription = null, tint = if (isLoading) Color.Gray else UnderByteGreen) },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = UnderByteGreen,
                    focusedLabelColor = UnderByteGreen,
                    cursorColor = UnderByteGreen
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Join Button
            Button(
                onClick = { 
                    if (!isLoading && isFormValid) {
                        onJoinRoom(username, roomCode)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = UnderByteGreen),
                shape = RoundedCornerShape(12.dp),
                enabled = !isLoading && isFormValid,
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
                        text = "Join Room",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}
