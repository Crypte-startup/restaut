package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.File

data class PreparedAvatarPayload(
    val bytes: ByteArray,
    val mimeType: String,
    val fileName: String
)

object ImageUploadHelper {
    private const val MAX_DIMENSION_PX = 768
    private const val MAX_UPLOAD_BYTES = 5 * 1024 * 1024 // 5 Mo

    suspend fun prepareAvatarPayload(
        context: Context,
        uri: Uri,
        userId: String
    ): Result<PreparedAvatarPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val rawMime = resolver.getType(uri)?.lowercase()
            val inferredFromPath = when (uri.toString().substringAfterLast('.', "").lowercase()) {
                "png" -> "image/png"
                "webp" -> "image/webp"
                "jpg", "jpeg" -> "image/jpeg"
                else -> null
            }
            val detectedMime = when {
                rawMime != null && rawMime.startsWith("image/") -> rawMime
                inferredFromPath != null -> inferredFromPath
                rawMime == null -> "image/jpeg"
                else -> rawMime
            }
            if (!detectedMime.startsWith("image/")) {
                error("Le fichier sélectionné doit être une image (JPEG, PNG ou WebP).")
            }

            val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                    File(uri.path!!).takeIf { it.exists() }?.readBytes()
                } else {
                    null
                }
                ?: error("Impossible d'ouvrir l'image sélectionnée.")

            if (rawBytes.isEmpty()) {
                error("L'image sélectionnée est vide.")
            }

            val compressedAttempt = runCatching {
                val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                if (decoded != null) {
                    val scaled = scaleDownBitmap(decoded, MAX_DIMENSION_PX)
                    val out = ByteArrayOutputStream()
                    val ok = scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    if (scaled !== decoded) scaled.recycle()
                    decoded.recycle()
                    out.toByteArray().takeIf { ok && it.isNotEmpty() }
                } else {
                    null
                }
            }.getOrNull()

            val finalBytes: ByteArray
            val finalMime: String
            val extension: String
            if (compressedAttempt != null) {
                finalBytes = compressedAttempt
                finalMime = "image/jpeg"
                extension = "jpg"
            } else {
                // Fallback when bitmap decoding/compression isn't available or unsupported
                finalBytes = rawBytes
                finalMime = detectedMime
                extension = when {
                    detectedMime.contains("png") -> "png"
                    detectedMime.contains("webp") -> "webp"
                    else -> "jpg"
                }
            }

            if (finalBytes.size > MAX_UPLOAD_BYTES) {
                error("L'image est trop volumineuse (maximum 5 Mo).")
            }

            PreparedAvatarPayload(
                bytes = finalBytes,
                mimeType = finalMime,
                fileName = "avatar_${userId}.${extension}"
            )
        }
    }

    fun buildMultipartPart(payload: PreparedAvatarPayload): MultipartBody.Part {
        val body = payload.bytes.toRequestBody(payload.mimeType.toMediaType())
        return MultipartBody.Part.createFormData("avatar", payload.fileName, body)
    }

    suspend fun saveSandboxAvatarLocally(
        context: Context,
        payload: PreparedAvatarPayload
    ): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "avatars").apply { mkdirs() }
        val target = File(dir, "${System.currentTimeMillis()}_${payload.fileName}")
        target.writeBytes(payload.bytes)
        Uri.fromFile(target)
    }

    private fun scaleDownBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxDim && h <= maxDim) return source
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }
}
