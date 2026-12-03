package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface UploadResult {
    data class Success(val mediaUrl: String) : UploadResult
    data class Failure(val reason: String) : UploadResult
}

class MediaUploadRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    suspend fun uploadMediaUri(
        context: Context,
        endpointUrl: String,
        fileUri: Uri,
        fieldName: String = "file",
        onProgress: (Float) -> Unit
    ): UploadResult = withContext(Dispatchers.IO) {
        val trimmedEndpoint = endpointUrl.trim()
        if (trimmedEndpoint.isBlank() || !trimmedEndpoint.startsWith("http")) {
            return@withContext UploadResult.Failure("Geçerli bir HTTPS/HTTP medya yükleme sunucusu adresi girin.")
        }

        val resolver = context.contentResolver
        val mimeType = resolver.getType(fileUri) ?: "application/octet-stream"
        var fileName = "primedizi_media_${System.currentTimeMillis()}"
        var fileSize = -1L

        resolver.query(fileUri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) fileName = cursor.getString(nameIndex) ?: fileName
                if (sizeIndex >= 0) fileSize = cursor.getLong(sizeIndex)
            }
        }

        val streamingBody = object : RequestBody() {
            override fun contentType() = mimeType.toMediaTypeOrNull()
            override fun contentLength(): Long = fileSize
            override fun writeTo(sink: BufferedSink) {
                val input = resolver.openInputStream(fileUri)
                    ?: throw IllegalStateException("Dosya okunamadı")
                input.use { stream ->
                    val buffer = ByteArray(16 * 1024)
                    var uploaded = 0L
                    var read: Int
                    while (stream.read(buffer).also { read = it } != -1) {
                        sink.write(buffer, 0, read)
                        uploaded += read
                        if (fileSize > 0) {
                            onProgress((uploaded.toFloat() / fileSize.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }
        }

        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(fieldName, fileName, streamingBody)
            .build()

        val request = Request.Builder()
            .url(trimmedEndpoint)
            .post(multipart)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext UploadResult.Failure("HTTP ${response.code}: ${rawBody.take(200)}")
                }
                val parsedUrl = try {
                    val json = JSONObject(rawBody)
                    json.optString("url").ifBlank {
                        json.optString("secure_url").ifBlank {
                            json.optString("location")
                        }
                    }
                } catch (_: Exception) {
                    if (rawBody.trim().startsWith("http")) rawBody.trim() else ""
                }

                if (parsedUrl.isBlank()) {
                    UploadResult.Failure("Sunucu yanıtında medya URL'si bulunamadı.")
                } else {
                    onProgress(1f)
                    UploadResult.Success(parsedUrl)
                }
            }
        } catch (e: Exception) {
            UploadResult.Failure(e.localizedMessage ?: "Yükleme başarısız")
        }
    }
}
