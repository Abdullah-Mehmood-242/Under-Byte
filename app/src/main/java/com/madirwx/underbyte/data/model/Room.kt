package com.madirwx.underbyte.data.model

import com.google.gson.annotations.SerializedName

data class Room(
    @SerializedName("roomCode")   val roomCode: String = "",
    @SerializedName("hostName")   val hostName: String = "",
    @SerializedName("guestName")  val guestName: String = "",
    @SerializedName("roomTimeout") val roomTimeout: String = "",
    @SerializedName("messageTimer") val messageTimer: String = "",
    @SerializedName("createdAt")  val createdAt: Long = System.currentTimeMillis(),
    @SerializedName("status")     val status: String = "waiting"
)
