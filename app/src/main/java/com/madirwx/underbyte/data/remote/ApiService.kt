package com.madirwx.underbyte.data.remote

import com.madirwx.underbyte.data.model.Message
import com.madirwx.underbyte.data.model.Room
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Multipart
import retrofit2.http.Part
import okhttp3.MultipartBody
import retrofit2.http.Query

interface ApiService {
    @POST("rooms")
    suspend fun createRoom(@Body room: Room): Room

    @DELETE("rooms/{roomCode}")
    suspend fun deleteRoom(@Path("roomCode") roomCode: String): ApiResult

    @POST("rooms/{roomCode}/join")
    suspend fun joinRoom(
        @Path("roomCode") roomCode: String,
        @Query("guest_name") guestName: String
    ): ApiResult

    @POST("rooms/{roomCode}/messages")
    suspend fun sendMessage(
        @Path("roomCode") roomCode: String,
        @Body message: Message
    ): Message

    @GET("rooms/{roomCode}/messages")
    suspend fun getMessages(@Path("roomCode") roomCode: String): Array<Message>

    @GET("rooms/{roomCode}")
    suspend fun getRoom(@Path("roomCode") roomCode: String): Room

    @Multipart
    @POST("upload")
    suspend fun uploadFile(
        @Part file: MultipartBody.Part
    ): ApiResult

    @DELETE("rooms/{roomCode}/messages/{messageId}")
    suspend fun deleteMessage(
        @Path("roomCode") roomCode: String,
        @Path("messageId") messageId: Long
    ): ApiResult

    @DELETE("uploads/{filename}")
    suspend fun deleteUpload(
        @Path("filename") filename: String
    ): ApiResult
}
