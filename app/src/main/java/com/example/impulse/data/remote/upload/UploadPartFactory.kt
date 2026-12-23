package com.example.impulse.data.remote.upload

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import okhttp3.MediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.roundToInt

private const val AVATAR_MAX_DIMENSION = 1024
private const val MAX_UPLOAD_BYTES = 5 * 1024 * 1024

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

fun Context.toAvatarUploadPart(uri: Uri, partName: String = "file"): MultipartBody.Part {
    val resolver = applicationContext.contentResolver
    val decoded = decodeScaledBitmap(resolver, uri, AVATAR_MAX_DIMENSION)
        ?: throw IOException("Не удалось открыть выбранное изображение")
    val bitmap = flattenAlpha(decoded)
    try {
        var quality = 90
        var bytes = compressJpeg(bitmap, quality)
        while (bytes.size > MAX_UPLOAD_BYTES && quality > 50) {
            quality -= 10
            bytes = compressJpeg(bitmap, quality)
        }
        if (bytes.size > MAX_UPLOAD_BYTES) {
            throw IOException("Не удалось подготовить изображение к загрузке")
        }
        return MultipartBody.Part.createFormData(
            partName,
            "avatar.jpg",
            bytes.toRequestBody("image/jpeg".toMediaType())
        )
    } finally {
        if (bitmap !== decoded) bitmap.recycle()
        decoded.recycle()
    }
}

private fun decodeScaledBitmap(resolver: ContentResolver, uri: Uri, maxDimension: Int): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        decodeWithImageDecoder(resolver, uri, maxDimension)?.let { return it }
    }
    return decodeWithBitmapFactory(resolver, uri, maxDimension)
}

private fun decodeWithImageDecoder(resolver: ContentResolver, uri: Uri, maxDimension: Int): Bitmap? =
    try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val maxSide = maxOf(info.size.width, info.size.height)
            if (maxSide > maxDimension) {
                val scale = maxDimension.toFloat() / maxSide
                decoder.setTargetSize(
                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                    (info.size.height * scale).roundToInt().coerceAtLeast(1)
                )
            }
        }
    } catch (_: Exception) {
        null
    }

private fun decodeWithBitmapFactory(resolver: ContentResolver, uri: Uri, maxDimension: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > maxDimension || bounds.outHeight / sampleSize > maxDimension) {
        sampleSize *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
    val orientation = runCatching {
        resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
    }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
    return rotateByExif(decoded, orientation)
}

private fun rotateByExif(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(270f)
            matrix.postScale(-1f, 1f)
        }
        else -> return bitmap
    }
    val rotated = runCatching {
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }.getOrDefault(bitmap)
    if (rotated !== bitmap) bitmap.recycle()
    return rotated
}

private fun flattenAlpha(source: Bitmap): Bitmap {
    if (!source.hasAlpha()) return source
    val flattened = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(flattened)
    canvas.drawColor(Color.WHITE)
    canvas.drawBitmap(source, 0f, 0f, null)
    return flattened
}

private fun compressJpeg(bitmap: Bitmap, quality: Int): ByteArray {
    val output = ByteArrayOutputStream()
    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
        throw IOException("Не удалось обработать изображение")
    }
    return output.toByteArray()
}
