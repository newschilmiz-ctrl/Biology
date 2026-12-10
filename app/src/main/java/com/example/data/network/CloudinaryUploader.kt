package com.example.data.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

class CloudinaryUploader(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
) {

    companion object {
        private const val CLOUD_NAME = "dckmi2k1j"
        private const val UPLOAD_PRESET = "rs arts"
        private const val IMAGE_UPLOAD_URL = "https://api.cloudinary.com/v1_1/$CLOUD_NAME/image/upload"
        private const val AUTO_UPLOAD_URL = "https://api.cloudinary.com/v1_1/$CLOUD_NAME/auto/upload"
        private const val MAX_IMAGE_DIMENSION = 850
        private const val TARGET_IMAGE_BYTES = 55 * 1024
        private const val MAX_DOCUMENT_BYTES = 12 * 1024 * 1024
        private val ALLOWED_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "pdf")
    }

    suspend fun uploadUri(
        uri: Uri,
        onProgress: (Float) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val mimeType = context.contentResolver.getType(uri)?.lowercase().orEmpty()
            val fileName = resolveFileName(uri)
            val ext = fileName.substringAfterLast('.', "").lowercase()

            val isImage = mimeType.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp")
            val isPdf = mimeType == "application/pdf" || ext == "pdf"

            require(isImage || isPdf || ext in ALLOWED_EXTENSIONS) {
                "Only JPG, PNG, WEBP, or PDF files are allowed."
            }

            onProgress(0.1f)
            val (uploadUrl, finalName, bytes, contentType) = if (isImage) {
                val compressed = compressImageToTarget(uri)
                Quad(IMAGE_UPLOAD_URL, fileName.substringBeforeLast('.') + ".jpg", compressed, "image/jpeg")
            } else {
                val rawBytes = readAllBytesWithLimit(uri, MAX_DOCUMENT_BYTES)
                Quad(AUTO_UPLOAD_URL, fileName, rawBytes, mimeType.ifBlank { "application/pdf" })
            }

            onProgress(0.25f)
            val fileBody = ProgressRequestBody(
                bytes = bytes,
                contentType = contentType.toMediaType()
            ) { fraction ->
                onProgress(0.25f + fraction * 0.7f)
            }

            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("upload_preset", UPLOAD_PRESET)
                .addFormDataPart("file", finalName, fileBody)
                .build()

            val request = Request.Builder()
                .url(uploadUrl)
                .post(multipart)
                .build()

            client.newCall(request).execute().use { response ->
                val responseText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = runCatching {
                        JSONObject(responseText).optJSONObject("error")?.optString("message")
                    }.getOrNull()
                    error(errMsg ?: "Upload failed (HTTP ${response.code})")
                }
                val json = JSONObject(responseText)
                val secureUrl = json.optString("secure_url", json.optString("url", ""))
                require(secureUrl.startsWith("http://") || secureUrl.startsWith("https://")) {
                    "Upload succeeded but no valid file URL was returned."
                }
                onProgress(1f)
                secureUrl
            }
        }
    }

    private fun compressImageToTarget(uri: Uri): ByteArray {
        val raw = readAllBytesWithLimit(uri, MAX_DOCUMENT_BYTES)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "Unable to decode selected image."
        }

        val maxSide = max(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (maxSide / (sampleSize * 2) >= MAX_IMAGE_DIMENSION) {
            sampleSize *= 2
        }

        val decoded = BitmapFactory.decodeByteArray(
            raw,
            0,
            raw.size,
            BitmapFactory.Options().apply { inSampleSize = sampleSize }
        ) ?: error("Unable to load selected image.")

        val scaled = scaleDownIfNeeded(decoded, MAX_IMAGE_DIMENSION)
        if (scaled !== decoded) decoded.recycle()

        var quality = 82
        var output: ByteArray
        do {
            val stream = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            output = stream.toByteArray()
            quality -= 10
        } while (output.size > TARGET_IMAGE_BYTES && quality >= 32)

        scaled.recycle()
        return output
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val longest = max(width, height)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val targetW = (width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun readAllBytesWithLimit(uri: Uri, maxBytes: Int): ByteArray {
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Could not read selected file." }
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= maxBytes) { "File exceeds the 12 MB maximum upload limit." }
                out.write(buffer, 0, count)
            }
            return out.toByteArray()
        }
    }

    private fun resolveFileName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        return "upload_${System.currentTimeMillis()}"
    }

    private data class Quad(
        val url: String,
        val fileName: String,
        val bytes: ByteArray,
        val contentType: String
    )

    private class ProgressRequestBody(
        private val bytes: ByteArray,
        private val contentType: MediaType,
        private val onProgress: (Float) -> Unit
    ) : RequestBody() {
        override fun contentType(): MediaType = contentType
        override fun contentLength(): Long = bytes.size.toLong()
        override fun writeTo(sink: BufferedSink) {
            val chunkSize = 8 * 1024
            var offset = 0
            while (offset < bytes.size) {
                val len = minOf(chunkSize, bytes.size - offset)
                sink.write(bytes, offset, len)
                offset += len
                onProgress(if (bytes.isEmpty()) 1f else offset.toFloat() / bytes.size.toFloat())
            }
        }
    }
}
