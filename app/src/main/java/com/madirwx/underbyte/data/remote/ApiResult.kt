package com.madirwx.underbyte.data.remote

import com.google.gson.annotations.SerializedName

/**
 * Concrete response class used instead of Map<String, Boolean>.
 * R8 (Android app bundle release build) strips generic type signatures from
 * Retrofit suspend function return types, causing:
 *   "java.lang.Class cannot be cast to java.lang.reflect.ParameterizedType"
 * Using a concrete (non-generic) class avoids this entirely.
 */
data class ApiResult(
    @SerializedName("ok")  val ok: Boolean = false,
    @SerializedName(value = "url", alternate = ["fileUrl", "file_url", "path"]) val url: String? = null,
    @SerializedName(value = "filename", alternate = ["fileName", "name"]) val filename: String? = null,
    @SerializedName(value = "type", alternate = ["mimeType", "mime_type", "contentType"]) val type: String? = null
)
