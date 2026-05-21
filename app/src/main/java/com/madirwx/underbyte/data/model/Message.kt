package com.madirwx.underbyte.data.model

import com.google.gson.annotations.SerializedName

data class Message(
    @SerializedName("id")             val id: Int = 0,
    @SerializedName("roomCode")       val roomCode: String = "",
    @SerializedName("senderName")     val senderName: String = "",
    @SerializedName("content")        val content: String = "",
    @SerializedName("timestamp")      val timestamp: Long = System.currentTimeMillis(),
    @SerializedName("replyToSender")  val replyToSender: String? = null,
    @SerializedName("replyToContent") val replyToContent: String? = null
)
