package com.example.impulse.data.remote.upload

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import okhttp3.MediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.MediaType.Companion.toMediaType
import okio.BufferedSink
import okio.source
import java.io.IOException

fun Context.toUploadPart(uri: Uri, partName: String = "file"): MultipartBody.Part {
    val resolver = applicationContext.contentResolver
    val mimeType = resolver.getType(uri) ?: "application/octet-stream"
    val fileName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
        }
        ?.takeIf(String::isNotBlank)
        ?: "upload.${mimeType.substringAfter('/', "bin")}"
    val body = object : RequestBody() {
        override fun contentType(): MediaType = mimeType.toMediaType()

        override fun contentLength(): Long = runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)

        override fun writeTo(sink: BufferedSink) {
            val input = resolver.openInputStream(uri) ?: throw IOException("Не удалось открыть выбранный файл")
            input.source().use { source -> sink.writeAll(source) }
        }
    }
    return MultipartBody.Part.createFormData(partName, fileName, body)
}
