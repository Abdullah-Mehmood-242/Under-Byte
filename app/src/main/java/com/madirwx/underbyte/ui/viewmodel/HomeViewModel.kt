package com.madirwx.underbyte.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.madirwx.underbyte.data.model.Room
import com.madirwx.underbyte.data.repository.RoomRepository
import kotlinx.coroutines.launch

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = RoomRepository(application)
    
    var isRoomCreationLoading by mutableStateOf(false)
        private set

    var isRoomCreationSuccess by mutableStateOf(false)
        private set

    var createRoomError by mutableStateOf<String?>(null)
        private set

    val savedRooms = repository.getSavedRooms()

    fun createRoom(
        username: String,
        roomTimeout: String,
        messageTimer: String,
        roomCode: String,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        viewModelScope.launch {
            if (!repository.isNetworkAvailable()) {
                isRoomCreationLoading = false
                createRoomError = "No internet connection. Please connect and try again."
                onFailure(Exception("No internet connection"))
                return@launch
            }
            isRoomCreationLoading = true
            val room = Room(
                roomCode = roomCode,
                hostName = username,
                roomTimeout = roomTimeout,
                messageTimer = messageTimer
            )
            val result = repository.createRoom(room)
            isRoomCreationLoading = false
            
            if (result.isSuccess) {
                isRoomCreationSuccess = true
                onSuccess()
            } else {
                val msg = result.exceptionOrNull()?.message ?: "Unknown error"
                createRoomError = "Failed to create room: $msg"
                onFailure(result.exceptionOrNull() as? Exception ?: Exception(msg))
            }
        }
    }

    fun joinRoom(
        roomCode: String,
        username: String,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        viewModelScope.launch {
            if (!repository.isNetworkAvailable()) {
                isRoomCreationLoading = false
                onFailure(Exception("No internet connection"))
                return@launch
            }
            isRoomCreationLoading = true
            val result = repository.joinRoom(roomCode, username)
            isRoomCreationLoading = false
            if (result.isSuccess) {
                onSuccess()
            } else {
                onFailure(result.exceptionOrNull() as Exception)
            }
        }
    }

    fun resetLoadingState() {
        isRoomCreationLoading = false
        isRoomCreationSuccess = false
        createRoomError = null
    }

    fun markRoomAsRead(roomCode: String) {
        viewModelScope.launch {
            repository.markRoomAsRead(roomCode)
        }
    }

    fun deleteAllRooms(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllRooms()
            onComplete()
        }
    }
}
