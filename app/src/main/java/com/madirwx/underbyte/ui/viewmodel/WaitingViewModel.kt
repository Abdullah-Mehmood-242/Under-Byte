package com.madirwx.underbyte.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.madirwx.underbyte.data.repository.RoomRepository
import kotlinx.coroutines.launch

class WaitingViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = RoomRepository(application)

    fun deleteRoom(roomCode: String, onComplete: () -> Unit) {
        android.util.Log.d("WaitingViewModel", "deleteRoom called for code: $roomCode")
        viewModelScope.launch {
            repository.deleteRoom(roomCode)
            android.util.Log.d("WaitingViewModel", "deleteRoom completed, calling onComplete")
            onComplete()
        }
    }
    
    fun startObservingRoom(roomCode: String, onRoomActive: (com.madirwx.underbyte.data.model.Room) -> Unit) {
        viewModelScope.launch {
            repository.observeRoom(roomCode).collect { room ->
                if (room != null && room.status == "active") {
                    onRoomActive(room)
                }
            }
        }
    }
}
