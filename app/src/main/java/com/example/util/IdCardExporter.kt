package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.data.model.StudentPortalSnapshot
import com.example.data.security.CryptoUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class IdCardExportFormat {
    PDF_PRINT,
    PNG_IMAGE
}

data class IdCardExportResult(
    val fileName: String,
    val savedLocation: String,
    val shareUri: Uri,
    val mimeType: String
)

/**
 * Generates high-resolution, print-ready Aadhaar-style PVC Student ID Cards
 * (Front + Back) with real student photo, institute logo, tricolor header band,
 * subtle guilloché watermark, formatted 12-char ID number, and scannable Gate QR.
 */
object IdCardExporter {

    // Standard CR80 PVC ID Card ratio (85.6mm x 54mm -> 1050 x 662 px @ ~310 DPI)
    private const val CARD_W = 1050
    private const val CARD_H = 662

    private val COLOR_SAFFRON = Color.parseColor("#FF7A1A")
    private val COLOR_GREEN = Color.parseColor("#138808")
    private val COLOR_NAVY = Color.parseColor("#0F295C")
    private val COLOR_CRIMSON = Color.parseColor("#D32F2F")
    private val COLOR_TEXT_DARK = Color.parseColor("#0F172A")
    private val COLOR_TEXT_MUTED = Color.parseColor("#475569")
    private val COLOR_CARD_BG = Color.parseColor("#FFFFFF")
    private val COLOR_BORDER = Color.parseColor("#CBD5E1")
    private val COLOR_WATERMARK = Color.parseColor("#102563EB")

    /**
     * Formats an Aadhaar-style 4-4-4 spaced Student Identity Number derived deterministically
     * from tenantId, displayRoll, and studentId so every student has a crisp scannable ID.
     */
    fun formatSpacedCardNumber(snapshot: StudentPortalSnapshot): String {
        val rollDigits = snapshot.student.displayRoll.filter { it.isDigit() }
        val tenantDigits = snapshot.tenantMeta.id.filter { it.isDigit() }
        val stuDigits = snapshot.student.id.filter { it.isDigit() }
        val combined = (tenantDigits.takeLast(4).padStart(4, '0') +
            rollDigits.takeLast(4).padStart(4, '0') +
            stuDigits.takeLast(4).padStart(4, '0')).take(12)
        return "${combined.substring(0, 4)}  ${combined.substring(4, 8)}  ${combined.substring(8, 12)}"
    }

    suspend fun exportIdCard(
        context: Context,
        snapshot: StudentPortalSnapshot,
        format: IdCardExportFormat
    ): Result<IdCardExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val studentPhoto = loadRemoteBitmap(context, snapshot.student.photoUrl, 320)
            val instituteLogo = loadRemoteBitmap(context, snapshot.tenantMeta.logoUrl, 200)
            val qrBitmap = QrAndPdfUtils.generateQrBitmap(
                QrAndPdfUtils.buildGateQrPayload(snapshot),
                420
            )

            val frontBitmap = renderFrontCardBitmap(snapshot, studentPhoto, instituteLogo, qrBitmap)
            val backBitmap = renderBackCardBitmap(snapshot, instituteLogo, qrBitmap)

            val cleanStudent = CryptoUtils.sanitizeFirebaseKey(
                snapshot.student.name.ifBlank { snapshot.student.displayRoll.ifBlank { "Student" } }
            ).take(28)
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())

            when (format) {
                IdCardExportFormat.PDF_PRINT -> {
                    val fileName = "ID_Card_${cleanStudent}_$stamp.pdf"
                    val pdfBytes = buildPrintReadyPdfBytes(snapshot, frontBitmap, backBitmap)
                    val cacheFile = writeToCache(context, fileName, pdfBytes)
                    val savedWhere = savePdfToDownloads(context, fileName, pdfBytes)
                    val shareUri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        cacheFile
                    )
                    frontBitmap.recycle()
                    backBitmap.recycle()
                    IdCardExportResult(
                        fileName = fileName,
                        savedLocation = savedWhere,
                        shareUri = shareUri,
                        mimeType = "application/pdf"
                    )
                }

                IdCardExportFormat.PNG_IMAGE -> {
                    val fileName = "ID_Card_${cleanStudent}_$stamp.png"
                    val combinedBitmap = combineFrontAndBackBitmap(snapshot, frontBitmap, backBitmap)
                    val cacheFile = File(File(context.cacheDir, "receipts").apply { mkdirs() }, fileName)
                    FileOutputStream(cacheFile).use { out ->
                        combinedBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    val savedWhere = savePngToGallery(context, fileName, combinedBitmap)
                    val shareUri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        cacheFile
                    )
                    frontBitmap.recycle()
                    backBitmap.recycle()
                    combinedBitmap.recycle()
                    IdCardExportResult(
                        fileName = fileName,
                        savedLocation = savedWhere,
                        shareUri = shareUri,
                        mimeType = "image/png"
                    )
                }
            }
        }
    }

    fun shareExportedCard(context: Context, result: IdCardExportResult, studentName: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = result.mimeType
            putExtra(Intent.EXTRA_STREAM, result.shareUri)
            putExtra(Intent.EXTRA_SUBJECT, "Student ID Card - $studentName")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Student ID Card"))
    }

    private suspend fun loadRemoteBitmap(context: Context, url: String, targetSizePx: Int): Bitmap? {
        if (!url.startsWith("http")) return null
        return runCatching {
            val loader = ImageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(url)
                .size(targetSizePx)
                .allowHardware(false)
                .build()
            val result = loader.execute(request)
            (result as? SuccessResult)?.drawable?.let { drawable ->
                (drawable as? BitmapDrawable)?.bitmap
            }
        }.getOrNull()
    }

    private fun renderFrontCardBitmap(
        snapshot: StudentPortalSnapshot,
        photo: Bitmap?,
        logo: Bitmap?,
        qr: Bitmap?
    ): Bitmap {
        val bmp = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val me = snapshot.student
        val inst = snapshot.tenantMeta

        drawCardBaseAndGuilloche(canvas)
        drawTricolorHeader(
            canvas = canvas,
            instituteName = inst.name.ifBlank { "You Nex Coaching" },
            subtitle = "STUDENT IDENTITY CARD  •  छात्र पहचान पत्र",
            badgeText = "VERIFIED",
            logo = logo
        )

        // Left: Rectangular Passport Photo Frame (Aadhaar-style)
        val photoLeft = 42f
        val photoTop = 172f
        val photoW = 210f
        val photoH = 262f
        val photoRect = RectF(photoLeft, photoTop, photoLeft + photoW, photoTop + photoH)
        drawPhotoBox(canvas, photoRect, photo, me.name)

        // Small status tag below photo
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#ECFDF5") }
        val pillRect = RectF(photoLeft, photoTop + photoH + 12f, photoLeft + photoW, photoTop + photoH + 46f)
        canvas.drawRoundRect(pillRect, 8f, 8f, pillBg)
        val pillTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GREEN
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            me.status.ifBlank { "ACTIVE" }.uppercase(),
            pillRect.centerX(),
            pillRect.centerY() + 7f,
            pillTxt
        )

        // Center: Student Details
        val infoX = 278f
        val maxInfoW = 465f
        var curY = 206f

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 35f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(truncateText(me.name.ifBlank { "Student Name" }, namePaint, maxInfoW), infoX, curY, namePaint)
        curY += 40f

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        fun drawField(label: String, value: String) {
            if (value.isBlank()) return
            canvas.drawText("$label: ", infoX, curY, labelPaint)
            val labelW = labelPaint.measureText("$label: ")
            canvas.drawText(
                truncateText(value, valPaint, (maxInfoW - labelW).coerceAtLeast(120f)),
                infoX + labelW,
                curY,
                valPaint
            )
            curY += 38f
        }

        if (me.father.isNotBlank()) drawField("Father", me.father)
        drawField("Roll / Adm", me.displayRoll.ifBlank { me.id })
        if (me.course.isNotBlank()) drawField("Course", me.course)
        if (me.batch.isNotBlank()) drawField("Batch", me.batch)
        if (me.mobile.isNotBlank()) drawField("Mobile", me.mobile)

        // Right: Crisp Gate QR Box
        val qrSize = 248f
        val qrLeft = CARD_W - qrSize - 42f
        val qrTop = 176f
        val qrFrame = RectF(qrLeft - 10f, qrTop - 10f, qrLeft + qrSize + 10f, qrTop + qrSize + 10f)
        val qrBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val qrBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRoundRect(qrFrame, 14f, 14f, qrBgPaint)
        canvas.drawRoundRect(qrFrame, 14f, 14f, qrBorderPaint)
        if (qr != null) {
            canvas.drawBitmap(qr, null, RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val qrCaption = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("SCAN GATE QR", qrFrame.centerX(), qrFrame.bottom + 26f, qrCaption)

        // Iconic Aadhaar-style Bottom Section: Spaced 12-Digit Student ID + Red Rule + Tagline
        drawAadhaarFooter(
            canvas = canvas,
            spacedNumber = formatSpacedCardNumber(snapshot),
            taglineHindi = "मेरी पहचान  •  मेरा भविष्य",
            taglineEnglish = "MY IDENTITY  •  MY FUTURE"
        )

        return bmp
    }

    private fun renderBackCardBitmap(
        snapshot: StudentPortalSnapshot,
        logo: Bitmap?,
        qr: Bitmap?
    ): Bitmap {
        val bmp = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val me = snapshot.student
        val inst = snapshot.tenantMeta

        drawCardBaseAndGuilloche(canvas)
        drawTricolorHeader(
            canvas = canvas,
            instituteName = inst.name.ifBlank { "You Nex Coaching" },
            subtitle = "STUDENT VERIFICATION & DETAILS  •  सत्यापन विवरण",
            badgeText = "BACK",
            logo = logo
        )

        // Left side: Detailed Student & Coaching Info
        val leftX = 44f
        val maxW = 630f
        var y = 198f

        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 21f
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        canvas.drawText("STUDENT & GUARDIAN DETAILS", leftX, y, sectionPaint)
        y += 38f

        fun drawDetail(label: String, value: String) {
            if (value.isBlank()) return
            canvas.drawText("$label: ", leftX, y, lblPaint)
            val lw = lblPaint.measureText("$label: ")
            canvas.drawText(truncateText(value, valPaint, (maxW - lw).coerceAtLeast(150f)), leftX + lw, y, valPaint)
            y += 34f
        }

        drawDetail("Student ID", me.id)
        if (me.father.isNotBlank()) drawDetail("Father / Guardian", me.father)
        if (me.parentMobile.isNotBlank()) drawDetail("Parent Contact", me.parentMobile)
        if (me.email.isNotBlank()) drawDetail("Email", me.email)
        drawDetail("Institute Code", inst.id.ifBlank { "YOUNEX" })
        if (inst.city.isNotBlank()) drawDetail("Branch / City", inst.city)
        if (inst.mobile.isNotBlank()) drawDetail("Coaching Helpline", inst.mobile)

        y += 8f
        val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        }
        canvas.drawText(
            truncateText("• Mandatory to carry this ID card inside coaching campus & exam hall.", notePaint, maxW),
            leftX,
            y,
            notePaint
        )
        y += 26f
        canvas.drawText(
            truncateText("• If found, kindly return to ${inst.name.ifBlank { "Coaching Office" }}.", notePaint, maxW),
            leftX,
            y,
            notePaint
        )

        // Right side: Large Scannable Verification QR
        val qrSize = 270f
        val qrLeft = CARD_W - qrSize - 46f
        val qrTop = 176f
        val qrFrame = RectF(qrLeft - 10f, qrTop - 10f, qrLeft + qrSize + 10f, qrTop + qrSize + 10f)
        canvas.drawRoundRect(qrFrame, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawRoundRect(
            qrFrame,
            14f,
            14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }
        )
        if (qr != null) {
            canvas.drawBitmap(qr, null, RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val qrCap = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 18f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("DIGITAL VERIFICATION QR", qrFrame.centerX(), qrFrame.bottom + 26f, qrCap)

        drawAadhaarFooter(
            canvas = canvas,
            spacedNumber = formatSpacedCardNumber(snapshot),
            taglineHindi = inst.mobile.takeIf { it.isNotBlank() }?.let { "हेल्पलाइन: $it" } ?: "ऑनलाइन सत्यापित पहचान पत्र",
            taglineEnglish = listOf(inst.city, inst.id).filter { it.isNotBlank() }.joinToString("  •  ").ifBlank { "VERIFIED DIGITAL STUDENT ID" }
        )

        return bmp
    }

    private fun drawCardBaseAndGuilloche(canvas: Canvas) {
        val bgRect = RectF(0f, 0f, CARD_W.toFloat(), CARD_H.toFloat())
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CARD_BG }
        canvas.drawRoundRect(bgRect, 28f, 28f, bgPaint)

        // Subtle Aadhaar-style guilloché wave lines across card background
        val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WATERMARK
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        for (i in 0..8) {
            val baseY = 170f + i * 48f
            val path = Path().apply {
                moveTo(0f, baseY)
                cubicTo(
                    CARD_W * 0.25f, baseY - 26f,
                    CARD_W * 0.75f, baseY + 26f,
                    CARD_W.toFloat(), baseY - 8f
                )
            }
            canvas.drawPath(path, wavePaint)
        }

        // Crisp Outer Card Border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRoundRect(RectF(2f, 2f, CARD_W - 2f, CARD_H - 2f), 28f, 28f, borderPaint)
    }

    private fun drawTricolorHeader(
        canvas: Canvas,
        instituteName: String,
        subtitle: String,
        badgeText: String,
        logo: Bitmap?
    ) {
        // Top Tricolor Ribbon: Saffron -> White -> India Green (Aadhaar signature)
        val saffronPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SAFFRON }
        val greenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_GREEN }

        val topClip = Path().apply {
            addRoundRect(
                RectF(4f, 4f, CARD_W - 4f, 148f),
                floatArrayOf(26f, 26f, 26f, 26f, 0f, 0f, 0f, 0f),
                Path.Direction.CW
            )
        }
        canvas.save()
        canvas.clipPath(topClip)
        canvas.drawRect(0f, 0f, CARD_W.toFloat(), 24f, saffronPaint)
        canvas.drawRect(0f, 24f, CARD_W.toFloat(), 132f, Paint().apply {
            shader = LinearGradient(
                0f, 24f, CARD_W.toFloat(), 132f,
                Color.parseColor("#FFFDF9"),
                Color.parseColor("#F1F5F9"),
                Shader.TileMode.CLAMP
            )
        })
        canvas.drawRect(0f, 132f, CARD_W.toFloat(), 146f, greenPaint)
        canvas.restore()

        // Institute Emblem / Logo on left
        val logoRect = RectF(42f, 38f, 122f, 118f)
        if (logo != null) {
            val clip = Path().apply { addRoundRect(logoRect, 14f, 14f, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clip)
            canvas.drawBitmap(logo, null, logoRect, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            canvas.drawRoundRect(logoRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 2f
            })
        } else {
            canvas.drawRoundRect(logoRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_NAVY })
            val initLetter = instituteName.trim().firstOrNull()?.uppercase() ?: "Y"
            canvas.drawText(
                initLetter,
                logoRect.centerX(),
                logoRect.centerY() + 16f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 44f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
            )
        }

        // Institute Title & Subtitle
        val titleX = 142f
        val maxTitleW = 730f
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            truncateText(instituteName.uppercase(), titlePaint, maxTitleW),
            titleX,
            74f,
            titlePaint
        )
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CRIMSON
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(truncateText(subtitle, subPaint, maxTitleW), titleX, 108f, subPaint)

        // Right Verified Badge
        val badgeRect = RectF(CARD_W - 170f, 54f, CARD_W - 40f, 100f)
        canvas.drawRoundRect(badgeRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_NAVY })
        canvas.drawText(
            badgeText,
            badgeRect.centerX(),
            badgeRect.centerY() + 7f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
        )
    }

    private fun drawPhotoBox(canvas: Canvas, rect: RectF, photo: Bitmap?, studentName: String) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") }
        canvas.drawRoundRect(rect, 12f, 12f, bgPaint)

        if (photo != null) {
            val clip = Path().apply { addRoundRect(rect, 12f, 12f, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clip)
            // Center-crop student photo into portrait box
            val srcRatio = photo.width.toFloat() / photo.height.coerceAtLeast(1)
            val dstRatio = rect.width() / rect.height()
            val srcRect = if (srcRatio > dstRatio) {
                val newW = (photo.height * dstRatio).toInt()
                val left = (photo.width - newW) / 2
                Rect(left, 0, left + newW, photo.height)
            } else {
                val newH = (photo.width / dstRatio).toInt()
                val top = (photo.height - newH) / 2
                Rect(0, top, photo.width, top + newH)
            }
            canvas.drawBitmap(photo, srcRect, rect, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        } else {
            val initial = studentName.trim().firstOrNull()?.uppercase() ?: "S"
            canvas.drawText(
                initial,
                rect.centerX(),
                rect.centerY() + 26f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_NAVY
                    textSize = 84f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
            )
        }

        canvas.drawRoundRect(
            rect,
            12f,
            12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_NAVY
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
        )
    }

    private fun drawAadhaarFooter(
        canvas: Canvas,
        spacedNumber: String,
        taglineHindi: String,
        taglineEnglish: String
    ) {
        // Bold Spaced 12-Digit Card Number centered above the crimson red divider
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 44f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(spacedNumber, CARD_W / 2f, 558f, numPaint)

        // Signature Crimson Red Horizontal Rule
        val redRule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CRIMSON
            strokeWidth = 5f
        }
        canvas.drawLine(36f, 578f, CARD_W - 36f, 578f, redRule)

        // Bottom Tagline Row
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("$taglineHindi   |   $taglineEnglish", CARD_W / 2f, 622f, tagPaint)
    }

    private fun buildPrintReadyPdfBytes(
        snapshot: StudentPortalSnapshot,
        front: Bitmap,
        back: Bitmap
    ): ByteArray {
        val pdfDoc = PdfDocument()
        // A4 Portrait (595 x 842 pt @ 72 DPI)
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDoc.startPage(pageInfo)
        val canvas = page.canvas

        canvas.drawColor(Color.WHITE)

        // Top e-ID Cut-Out Header
        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 10f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "${snapshot.tenantMeta.name.ifBlank { "You Nex Coaching" }.uppercase()} — DIGITAL STUDENT ID CARD",
            297.5f,
            46f,
            hdrPaint
        )
        canvas.drawText(
            "Print on A4 paper, cut along dashed border, fold & laminate (Standard CR80 PVC Size)",
            297.5f,
            64f,
            subPaint
        )

        // Draw Front & Back Side-by-Side (Exact CR80 proportions: 243pt x 153pt each = 85.7mm x 54mm!)
        val cardW = 246f
        val cardH = cardW * (CARD_H.toFloat() / CARD_W.toFloat())
        val startX = 44f
        val topY = 102f
        val gap = 15f

        val frontRect = RectF(startX, topY, startX + cardW, topY + cardH)
        val backRect = RectF(startX + cardW + gap, topY, startX + cardW * 2 + gap, topY + cardH)

        // Dashed scissor cut-out guide box around both cards
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            style = Paint.Style.STROKE
            strokeWidth = 1f
            pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
        }
        canvas.drawRect(startX - 8f, topY - 8f, backRect.right + 8f, topY + cardH + 8f, dashPaint)
        canvas.drawLine(
            startX + cardW + gap / 2f,
            topY - 8f,
            startX + cardW + gap / 2f,
            topY + cardH + 8f,
            dashPaint
        )

        canvas.drawBitmap(front, null, frontRect, Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.drawBitmap(back, null, backRect, Paint(Paint.FILTER_BITMAP_FLAG))

        // Labels under compact PVC cutout
        val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("✂  FRONT SIDE (PVC SIZE)", frontRect.centerX(), frontRect.bottom + 20f, capPaint)
        canvas.drawText("✂  BACK SIDE (PVC SIZE)", backRect.centerX(), backRect.bottom + 20f, capPaint)

        // Large HD Preview Stacked Below for Easy Reading
        val bigW = 420f
        val bigH = bigW * (CARD_H.toFloat() / CARD_W.toFloat())
        val bigX = (595f - bigW) / 2f
        val bigFrontTop = 310f
        val bigBackTop = bigFrontTop + bigH + 22f

        canvas.drawBitmap(front, null, RectF(bigX, bigFrontTop, bigX + bigW, bigFrontTop + bigH), Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.drawBitmap(back, null, RectF(bigX, bigBackTop, bigX + bigW, bigBackTop + bigH), Paint(Paint.FILTER_BITMAP_FLAG))

        canvas.drawText(
            "Generated electronically via You Nex Student App  •  ${SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())}",
            297.5f,
            822f,
            subPaint
        )

        pdfDoc.finishPage(page)

        val baos = java.io.ByteArrayOutputStream()
        pdfDoc.writeTo(baos)
        pdfDoc.close()
        return baos.toByteArray()
    }

    private fun combineFrontAndBackBitmap(
        snapshot: StudentPortalSnapshot,
        front: Bitmap,
        back: Bitmap
    ): Bitmap {
        val pad = 44
        val headerH = 74
        val gap = 36
        val totalW = CARD_W + pad * 2
        val totalH = headerH + CARD_H * 2 + gap + pad * 2
        val combined = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(combined)
        canvas.drawColor(Color.parseColor("#F1F5F9"))

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "${snapshot.tenantMeta.name.ifBlank { "Student" }} — Digital ID Card (Front & Back)",
            totalW / 2f,
            52f,
            titlePaint
        )

        canvas.drawBitmap(front, pad.toFloat(), (headerH + 10).toFloat(), null)
        canvas.drawBitmap(back, pad.toFloat(), (headerH + 10 + CARD_H + gap).toFloat(), null)
        return combined
    }

    private fun writeToCache(context: Context, fileName: String, bytes: ByteArray): File {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { it.write(bytes) }
        return file
    }

    private fun savePdfToDownloads(context: Context, fileName: String, bytes: ByteArray): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/YouNex")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out -> out.write(bytes) }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                return "Downloads/YouNex/$fileName"
            }
        }
        // Fallback for Android 8–9 (app-scoped external downloads — zero dangerous permission required)
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { it.write(bytes) }
        return outFile.name
    }

    private fun savePngToGallery(context: Context, fileName: String, bitmap: Bitmap): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/YouNex ID Cards")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                return "Gallery/YouNex ID Cards/$fileName"
            }
        }
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.cacheDir
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return outFile.name
    }

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }
}
