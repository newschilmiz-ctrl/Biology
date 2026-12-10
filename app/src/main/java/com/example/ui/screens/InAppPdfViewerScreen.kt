package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.security.CryptoUtils
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalYouNexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class PdfViewerTarget(
    val title: String,
    val subtitle: String = "",
    val url: String = "",
    val localPath: String = ""
)

private sealed interface PdfLoadState {
    data class Loading(val progress: Float = 0f) : PdfLoadState
    data class ReadyPdf(val file: File, val pageCount: Int) : PdfLoadState
    data class ReadyImage(val model: Any) : PdfLoadState
    data class ReadyWebFallback(val viewerUrl: String) : PdfLoadState
    data class Error(val message: String) : PdfLoadState
}

@Composable
fun InAppPdfViewerScreen(
    target: PdfViewerTarget,
    onDownloadClick: () -> Unit,
    onClose: () -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    val context = LocalContext.current

    BackHandler { onClose() }

    var loadState by remember(target.url, target.localPath) { mutableStateOf<PdfLoadState>(PdfLoadState.Loading(0.1f)) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    val listState = rememberLazyListState()

    val currentPageIndex by remember {
        derivedStateOf { listState.firstVisibleItemIndex + 1 }
    }

    LaunchedEffect(target.url, target.localPath, reloadKey) {
        // 1. Direct 100% offline local file path if present
        if (target.localPath.isNotBlank()) {
            val localFile = File(target.localPath)
            if (localFile.exists() && localFile.length() > 0L) {
                val extLower = localFile.extension.lowercase()
                if (extLower in listOf("jpg", "jpeg", "png", "webp")) {
                    loadState = PdfLoadState.ReadyImage(localFile)
                    return@LaunchedEffect
                }
                val localRes = withContext(Dispatchers.IO) {
                    runCatching {
                        val pfd = ParcelFileDescriptor.open(localFile, ParcelFileDescriptor.MODE_READ_ONLY)
                        val count = PdfRenderer(pfd).use { it.pageCount }
                        pfd.close()
                        if (count <= 0) error("Offline PDF has no readable pages")
                        PdfLoadState.ReadyPdf(localFile, count)
                    }
                }
                if (localRes.isSuccess) {
                    loadState = localRes.getOrThrow()
                    return@LaunchedEffect
                }
            }
        }

        val safeUrl = CryptoUtils.safeHttpUrl(target.url)
        if (safeUrl == null) {
            loadState = PdfLoadState.Error(
                if (s.isHindi) "ऑफ़लाइन फ़ाइल उपलब्ध नहीं है और मान्य लिंक नहीं मिला।"
                else "Offline file unavailable and no valid document URL."
            )
            return@LaunchedEffect
        }

        val lower = safeUrl.lowercase()
        val looksLikeImage = lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
            lower.endsWith(".png") || lower.endsWith(".webp") ||
            (lower.contains("/image/upload/") && !lower.contains(".pdf"))

        if (looksLikeImage) {
            loadState = PdfLoadState.ReadyImage(safeUrl)
            return@LaunchedEffect
        }

        loadState = PdfLoadState.Loading(0.15f)
        val normalizedUrl = normalizeDirectDownloadUrl(safeUrl)

        val result = withContext(Dispatchers.IO) {
            runCatching {
                val client = OkHttpClient.Builder()
                    .connectTimeout(25, TimeUnit.SECONDS)
                    .readTimeout(45, TimeUnit.SECONDS)
                    .followRedirects(true)
                    .followSslRedirects(true)
                    .build()

                val req = Request.Builder().url(normalizedUrl).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code} while loading PDF")
                    }
                    val contentType = resp.header("Content-Type")?.lowercase().orEmpty()
                    if (contentType.startsWith("image/")) {
                        return@runCatching PdfLoadState.ReadyImage(normalizedUrl)
                    }

                    val body = resp.body ?: error("Empty response body")
                    val totalBytes = body.contentLength()
                    val cacheDir = File(context.cacheDir, "pdf_viewer").apply { mkdirs() }
                    val fileHash = CryptoUtils.sha256Hex(normalizedUrl).take(16)
                    val outFile = File(cacheDir, "doc_$fileHash.pdf")

                    body.byteStream().use { input ->
                        FileOutputStream(outFile).use { output ->
                            val buf = ByteArray(16 * 1024)
                            var copied = 0L
                            var lastReportedProgress = 0.15f
                            while (true) {
                                val read = input.read(buf)
                                if (read < 0) break
                                output.write(buf, 0, read)
                                copied += read
                                if (totalBytes > 0) {
                                    val p = (copied.toFloat() / totalBytes.toFloat()).coerceIn(0.15f, 0.95f)
                                    if (p - lastReportedProgress >= 0.05f) {
                                        lastReportedProgress = p
                                        withContext(Dispatchers.Main) {
                                            loadState = PdfLoadState.Loading(p)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Verify PDF magic header (%PDF)
                    val header = outFile.inputStream().use {
                        val b = ByteArray(5)
                        val n = it.read(b)
                        if (n > 0) String(b, 0, n, Charsets.US_ASCII) else ""
                    }
                    if (!header.startsWith("%PDF")) {
                        // Fallback to Google Docs embedded viewer inside WebView
                        val encoded = java.net.URLEncoder.encode(safeUrl, "UTF-8")
                        return@runCatching PdfLoadState.ReadyWebFallback(
                            "https://docs.google.com/gview?embedded=true&url=$encoded"
                        )
                    }

                    val pfd = ParcelFileDescriptor.open(outFile, ParcelFileDescriptor.MODE_READ_ONLY)
                    val count = PdfRenderer(pfd).use { it.pageCount }
                    pfd.close()
                    if (count <= 0) error("PDF has no readable pages")
                    PdfLoadState.ReadyPdf(outFile, count)
                }
            }
        }

        loadState = result.getOrElse { err ->
            val encoded = runCatching { java.net.URLEncoder.encode(safeUrl, "UTF-8") }.getOrNull()
            if (encoded != null) {
                PdfLoadState.ReadyWebFallback("https://docs.google.com/gview?embedded=true&url=$encoded")
            } else {
                PdfLoadState.Error(err.message ?: "Unable to open PDF document.")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Compact PDF Viewer Top Bar
        Surface(
            color = ext.cardSurface,
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(42.dp).testTag("pdf_viewer_back")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = ext.textPrimary)
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(
                        text = target.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sub = when (val st = loadState) {
                        is PdfLoadState.ReadyPdf -> {
                            val pageInfo = if (s.isHindi) "पृष्ठ $currentPageIndex / ${st.pageCount}" else "Page $currentPageIndex / ${st.pageCount}"
                            if (target.subtitle.isNotBlank()) "${target.subtitle} • $pageInfo" else pageInfo
                        }
                        else -> target.subtitle.ifBlank { if (s.isHindi) "इन-ऐप रीडर" else "In-App Reader" }
                    }
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (loadState is PdfLoadState.ReadyPdf || loadState is PdfLoadState.ReadyImage) {
                    if (zoomScale > 1.05f) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ext.primarySoft,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    zoomScale = 1f
                                    panOffset = Offset.Zero
                                }
                                .testTag("pdf_zoom_reset")
                        ) {
                            Text(
                                text = "1x",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            zoomScale = (zoomScale - 0.4f).coerceAtLeast(1f)
                            if (zoomScale <= 1.02f) {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            }
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom Out", tint = ext.textPrimary, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { zoomScale = (zoomScale + 0.4f).coerceAtMost(3.5f) },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom In", tint = ext.textPrimary, modifier = Modifier.size(20.dp))
                    }
                }
                if (target.localPath.isNotBlank() && File(target.localPath).exists()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ext.successSoft,
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Text(
                            text = if (s.isHindi) "ऑफ़लाइन" else "Offline",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.success,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                } else if (target.url.startsWith("http")) {
                    IconButton(
                        onClick = onDownloadClick,
                        modifier = Modifier.size(42.dp).testTag("pdf_viewer_download")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Download PDF", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Viewer Body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { viewportSize = it }
        ) {
            when (val st = loadState) {
                is PdfLoadState.Loading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(36.dp), strokeWidth = 3.dp)
                        Text(
                            text = if (s.isHindi) "ऐप में PDF खुल रहा है..." else "Opening PDF in app...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.textPrimary
                        )
                        if (st.progress > 0f) {
                            LinearProgressIndicator(
                                progress = { st.progress },
                                modifier = Modifier.width(200.dp).height(5.dp).clip(RoundedCornerShape(999.dp))
                            )
                        }
                    }
                }

                is PdfLoadState.ReadyPdf -> {
                    PdfPagesCanvasList(
                        file = st.file,
                        pageCount = st.pageCount,
                        zoomScale = zoomScale,
                        panOffset = panOffset,
                        onTransform = { zoom, pan ->
                            val nextScale = (zoomScale * zoom).coerceIn(1f, 3.5f)
                            zoomScale = nextScale
                            if (nextScale <= 1.05f) {
                                panOffset = Offset.Zero
                            } else {
                                val maxX = (viewportSize.width * (nextScale - 1f)) / 2f
                                val maxY = (viewportSize.height * (nextScale - 1f)) / 2f
                                panOffset = Offset(
                                    x = (panOffset.x + pan.x).coerceIn(-maxX, maxX),
                                    y = (panOffset.y + pan.y).coerceIn(-maxY, maxY)
                                )
                            }
                        },
                        listState = listState
                    )
                }

                is PdfLoadState.ReadyImage -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val nextScale = (zoomScale * zoom).coerceIn(1f, 4f)
                                    zoomScale = nextScale
                                    if (nextScale <= 1.05f) {
                                        panOffset = Offset.Zero
                                    } else {
                                        val maxX = (viewportSize.width * (nextScale - 1f)) / 2f
                                        val maxY = (viewportSize.height * (nextScale - 1f)) / 2f
                                        panOffset = Offset(
                                            x = (panOffset.x + pan.x).coerceIn(-maxX, maxX),
                                            y = (panOffset.y + pan.y).coerceIn(-maxY, maxY)
                                        )
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = st.model,
                            contentDescription = target.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = zoomScale,
                                    scaleY = zoomScale,
                                    translationX = panOffset.x,
                                    translationY = panOffset.y
                                )
                        )
                    }
                }

                is PdfLoadState.ReadyWebFallback -> {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                webViewClient = WebViewClient()
                                loadUrl(st.viewerUrl)
                            }
                        }
                    )
                }

                is PdfLoadState.Error -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = ext.danger, modifier = Modifier.size(40.dp))
                        Text(st.message, style = MaterialTheme.typography.bodyMedium, color = ext.textPrimary)
                        Button(onClick = { reloadKey++ }, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (s.isHindi) "पुनः प्रयास करें" else "Retry")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPagesCanvasList(
    file: File,
    pageCount: Int,
    zoomScale: Float,
    panOffset: Offset,
    onTransform: (Float, Offset) -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState
) {
    val ext = LocalYouNexColors.current
    val rendererHolder = remember(file.absolutePath) {
        runCatching {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            pfd to renderer
        }.getOrNull()
    }

    DisposableEffect(file.absolutePath) {
        onDispose {
            runCatching { rendererHolder?.second?.close() }
            runCatching { rendererHolder?.first?.close() }
        }
    }

    val renderMutex = remember { Any() }
    val latestZoom by rememberUpdatedState(zoomScale)
    val latestOnTransform by rememberUpdatedState(onTransform)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (ext.isDark) Color(0xFF0F172A) else Color(0xFFE2E8F0))
            .pointerInput(Unit) {
                // Only intercept multi-finger pinch gestures (or horizontal pan while zoomed),
                // keeping single-finger vertical scrolling 100% smooth for LazyColumn.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                latestOnTransform(zoomChange, panChange)
                                event.changes.forEach { it.consume() }
                            }
                        } else if (latestZoom > 1.05f && pressedCount == 1) {
                            val panChange = event.calculatePan()
                            if (kotlin.math.abs(panChange.x) > kotlin.math.abs(panChange.y)) {
                                latestOnTransform(1f, Offset(panChange.x, 0f))
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = zoomScale,
                    scaleY = zoomScale,
                    translationX = panOffset.x,
                    translationY = panOffset.y
                ),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed((0 until pageCount).toList()) { _, pageIndex ->
                var bitmap by remember(file.absolutePath, pageIndex) { mutableStateOf<Bitmap?>(null) }

                LaunchedEffect(file.absolutePath, pageIndex) {
                    val renderer = rendererHolder?.second ?: return@LaunchedEffect
                    val rendered = withContext(Dispatchers.IO) {
                        synchronized(renderMutex) {
                            runCatching {
                                renderer.openPage(pageIndex).use { page ->
                                    val targetWidth = 1080
                                    val ratio = targetWidth.toFloat() / page.width.coerceAtLeast(1).toFloat()
                                    val targetHeight = (page.height * ratio).toInt().coerceIn(200, 2400)
                                    val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                                    val canvas = Canvas(bmp)
                                    canvas.drawColor(AndroidColor.WHITE)
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    bmp
                                }
                            }.getOrNull()
                        }
                    }
                    bitmap = rendered
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val bmp = bitmap
                    if (bmp != null) {
                        Box {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Page ${pageIndex + 1}",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "${pageIndex + 1} / $pageCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(360.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        }
                    }
                }
            }
        }
    }
}

private fun normalizeDirectDownloadUrl(url: String): String {
    // Convert Google Drive /file/d/{id}/view links to direct download stream
    val driveRegex = Regex("https?://drive\\.google\\.com/file/d/([^/]+)/?")
    val match = driveRegex.find(url)
    if (match != null) {
        val fileId = match.groupValues[1]
        return "https://drive.google.com/uc?export=download&id=$fileId"
    }
    return url
}
