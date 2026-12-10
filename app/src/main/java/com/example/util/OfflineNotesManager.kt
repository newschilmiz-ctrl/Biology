package com.example.util

import android.content.Context
import com.example.data.model.StudyMaterial
import com.example.data.security.CryptoUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class OfflineNoteRecord(
    val materialId: String,
    val title: String,
    val subject: String,
    val chapter: String,
    val sourceUrl: String,
    val localPath: String,
    val sizeBytes: Long,
    val downloadedAt: Long,
    val isImage: Boolean
)

/**
 * Manages app-private offline copies of study notes (PDFs & images) stored inside
 * context.filesDir/offline_notes with zero external storage permissions required.
 */
class OfflineNotesManager(context: Context) {
    private val appContext = context.applicationContext
    private val offlineDir: File = File(appContext.filesDir, "offline_notes").apply { mkdirs() }
    private val indexFile: File = File(offlineDir, "index.json")

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val _records = MutableStateFlow<List<OfflineNoteRecord>>(loadIndexFromDisk())
    val records: StateFlow<List<OfflineNoteRecord>> = _records.asStateFlow()

    fun getLocalRecord(materialId: String): OfflineNoteRecord? {
        val rec = _records.value.firstOrNull { it.materialId == materialId } ?: return null
        return if (File(rec.localPath).exists()) rec else null
    }

    suspend fun downloadForOffline(material: StudyMaterial): Result<OfflineNoteRecord> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeUrl = CryptoUtils.safeHttpUrl(material.fileUrl)
                    ?: error("Invalid document URL")
                val directUrl = normalizeDirectUrl(safeUrl)
                val req = Request.Builder().url(directUrl).build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
                    val body = resp.body ?: error("Empty file response")
                    val contentType = resp.header("Content-Type")?.lowercase().orEmpty()
                    val lower = directUrl.lowercase()
                    val isImg = contentType.startsWith("image/") ||
                        lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                        lower.endsWith(".png") || lower.endsWith(".webp") ||
                        (lower.contains("/image/upload/") && !lower.contains(".pdf"))

                    val ext = when {
                        contentType.contains("png") || lower.endsWith(".png") -> "png"
                        contentType.contains("webp") || lower.endsWith(".webp") -> "webp"
                        isImg -> "jpg"
                        else -> "pdf"
                    }

                    val safeKey = CryptoUtils.sha256Hex(material.id.ifBlank { directUrl }).take(16)
                    val outFile = File(offlineDir, "note_${safeKey}.$ext")
                    body.byteStream().use { input ->
                        FileOutputStream(outFile).use { output ->
                            input.copyTo(output, bufferSize = 16 * 1024)
                        }
                    }

                    if (!isImg) {
                        val header = outFile.inputStream().use {
                            val b = ByteArray(5)
                            val n = it.read(b)
                            if (n > 0) String(b, 0, n, Charsets.US_ASCII) else ""
                        }
                        if (!header.startsWith("%PDF")) {
                            outFile.delete()
                            error("File is not a direct downloadable PDF.")
                        }
                    }

                    val record = OfflineNoteRecord(
                        materialId = material.id,
                        title = material.title.ifBlank { "Study Note" },
                        subject = material.subject,
                        chapter = material.chapter,
                        sourceUrl = safeUrl,
                        localPath = outFile.absolutePath,
                        sizeBytes = outFile.length(),
                        downloadedAt = System.currentTimeMillis(),
                        isImage = isImg
                    )

                    val updated = listOf(record) + _records.value.filterNot { it.materialId == material.id }
                    persistIndex(updated)
                    _records.value = updated
                    record
                }
            }
        }

    fun deleteOfflineNote(materialId: String) {
        val current = _records.value
        val target = current.firstOrNull { it.materialId == materialId }
        if (target != null) {
            runCatching { File(target.localPath).delete() }
        }
        val updated = current.filterNot { it.materialId == materialId }
        persistIndex(updated)
        _records.value = updated
    }

    private fun loadIndexFromDisk(): List<OfflineNoteRecord> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val raw = indexFile.readText()
            val arr = JSONArray(raw)
            val list = mutableListOf<OfflineNoteRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val localPath = obj.optString("localPath")
                if (localPath.isBlank() || !File(localPath).exists()) continue
                list.add(
                    OfflineNoteRecord(
                        materialId = obj.optString("materialId"),
                        title = obj.optString("title"),
                        subject = obj.optString("subject"),
                        chapter = obj.optString("chapter"),
                        sourceUrl = obj.optString("sourceUrl"),
                        localPath = localPath,
                        sizeBytes = obj.optLong("sizeBytes", File(localPath).length()),
                        downloadedAt = obj.optLong("downloadedAt", 0L),
                        isImage = obj.optBoolean("isImage", false)
                    )
                )
            }
            list.sortedByDescending { it.downloadedAt }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    private fun persistIndex(list: List<OfflineNoteRecord>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { r ->
                arr.put(
                    JSONObject().apply {
                        put("materialId", r.materialId)
                        put("title", r.title)
                        put("subject", r.subject)
                        put("chapter", r.chapter)
                        put("sourceUrl", r.sourceUrl)
                        put("localPath", r.localPath)
                        put("sizeBytes", r.sizeBytes)
                        put("downloadedAt", r.downloadedAt)
                        put("isImage", r.isImage)
                    }
                )
            }
            indexFile.writeText(arr.toString())
        }
    }

    private fun normalizeDirectUrl(url: String): String {
        val driveRegex = Regex("https?://drive\\.google\\.com/file/d/([^/]+)/?")
        val match = driveRegex.find(url)
        if (match != null) {
            return "https://drive.google.com/uc?export=download&id=${match.groupValues[1]}"
        }
        return url
    }

    companion object {
        fun formatFileSize(bytes: Long): String {
            return when {
                bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
                bytes >= 1024 -> "${(bytes / 1024).coerceAtLeast(1)} KB"
                else -> "$bytes B"
            }
        }
    }
}
