package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.FeePayment
import com.example.data.model.StudentPortalSnapshot
import com.example.data.security.CryptoUtils
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

object QrAndPdfUtils {

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        }.getOrNull()
    }

    fun buildGateQrPayload(snapshot: StudentPortalSnapshot): String {
        val me = snapshot.student
        val inst = snapshot.tenantMeta
        return "YOUNEX|${inst.id}|${me.id}|${me.displayRoll}|${me.name}|${me.batch}"
    }

    fun generateAndShareFeeReceiptPdf(
        context: Context,
        snapshot: StudentPortalSnapshot,
        payment: FeePayment
    ): Result<Unit> = runCatching {
        val pdfDoc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDoc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val primaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A8A")
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DBEAFE")
            textSize = 12f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 12f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#059669")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 1.5f
        }

        // Header banner
        canvas.drawRect(0f, 0f, 595f, 118f, primaryPaint)
        canvas.drawText(snapshot.tenantMeta.name.uppercase(), 36f, 52f, titlePaint)
        canvas.drawText(
            listOf(snapshot.tenantMeta.city, snapshot.tenantMeta.mobile)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
                .ifBlank { "Official Fee Payment Receipt" },
            36f,
            76f,
            subHeaderPaint
        )
        canvas.drawText("OFFICIAL FEE RECEIPT", 36f, 100f, subHeaderPaint)

        var y = 160f
        fun drawRow(label: String, value: String) {
            canvas.drawText(label, 36f, y, labelPaint)
            canvas.drawText(value.ifBlank { "-" }, 220f, y, valuePaint)
            y += 28f
            canvas.drawLine(36f, y - 10f, 559f, y - 10f, linePaint)
        }

        drawRow("Receipt Number", payment.receiptNo)
        drawRow("Payment Date", payment.date.ifBlank { "-" })
        drawRow("Student Name", snapshot.student.name)
        drawRow("Roll / Adm No.", snapshot.student.displayRoll)
        drawRow("Course & Batch", listOf(snapshot.student.course, snapshot.student.batch).filter { it.isNotBlank() }.joinToString(" • "))
        drawRow("Payment Mode", payment.mode)
        if (payment.remarks.isNotBlank()) {
            drawRow("Remarks", payment.remarks)
        }

        y += 18f
        canvas.drawText("AMOUNT PAID", 36f, y, labelPaint)
        y += 30f
        canvas.drawText("₹ ${payment.amount.roundToInt()}", 36f, y, amountPaint)

        y += 26f
        canvas.drawText(
            "Net Fee: ₹${snapshot.student.netFee.roundToInt()}   |   Total Paid: ₹${snapshot.student.paidFee.roundToInt()}   |   Balance Due: ₹${snapshot.dueFee.roundToInt()}",
            36f,
            y,
            labelPaint
        )

        val qrContent = "RECEIPT|${snapshot.tenantMeta.id}|${payment.receiptNo}|${snapshot.student.displayRoll}|INR_${payment.amount.roundToInt()}|${payment.date}"
        val qrBitmap = generateQrBitmap(qrContent, 180)
        if (qrBitmap != null) {
            canvas.drawBitmap(qrBitmap, 380f, y + 36f, null)
            canvas.drawText("Scan to verify receipt", 392f, y + 232f, labelPaint)
        }

        canvas.drawText("Generated via You Nex Student App", 36f, 800f, labelPaint)

        pdfDoc.finishPage(page)

        val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val safeId = CryptoUtils.sanitizeFirebaseKey(payment.receiptNo.ifBlank { payment.id })
        val pdfFile = File(receiptsDir, "Receipt_$safeId.pdf")
        FileOutputStream(pdfFile).use { out ->
            pdfDoc.writeTo(out)
        }
        pdfDoc.close()

        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Fee Receipt ${payment.receiptNo} - ${snapshot.tenantMeta.name}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Fee Receipt"))
    }

    fun openSafeUrl(context: Context, rawUrl: String?): Boolean {
        val valid = CryptoUtils.safeHttpUrl(rawUrl) ?: return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(valid))
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun downloadNoteToDevice(context: Context, title: String, rawUrl: String?): Result<String> = runCatching {
        val validUrl = CryptoUtils.safeHttpUrl(rawUrl)
            ?: error("Invalid document URL.")
        val driveRegex = Regex("https?://drive\\.google\\.com/file/d/([^/]+)/?")
        val finalUrl = driveRegex.find(validUrl)?.let {
            "https://drive.google.com/uc?export=download&id=${it.groupValues[1]}"
        } ?: validUrl

        val cleanName = CryptoUtils.sanitizeFirebaseKey(title.ifBlank { "YouNex_Note" })
            .take(48)
        val ext = when {
            finalUrl.lowercase().contains(".png") -> "png"
            finalUrl.lowercase().contains(".jpg") || finalUrl.lowercase().contains(".jpeg") -> "jpg"
            finalUrl.lowercase().contains(".webp") -> "webp"
            else -> "pdf"
        }
        val fileName = "$cleanName.$ext"

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
        val request = android.app.DownloadManager.Request(Uri.parse(finalUrl))
            .setTitle(title.ifBlank { fileName })
            .setDescription("You Nex Student Notes")
            .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, fileName)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)
        dm.enqueue(request)
        fileName
    }

    fun shareParentProgressReport(context: Context, snapshot: StudentPortalSnapshot, isHindi: Boolean) {
        val me = snapshot.student
        val inst = snapshot.tenantMeta.name
        val summary = if (isHindi) {
            """
            *$inst — छात्र प्रगति रिपोर्ट*
            नाम: ${me.name}
            रोल नं.: ${me.displayRoll}
            कोर्स / बैच: ${me.course} (${me.batch})
            उपस्थिति: ${snapshot.attendancePercent}%
            बकाया होमवर्क: ${snapshot.pendingHomeworkCount}
            सिलेबस पूर्ण: ${snapshot.syllabusProgressPercent}%
            कुल फीस: ₹${me.netFee.roundToInt()} | जमा: ₹${me.paidFee.roundToInt()} | शेष: ₹${snapshot.dueFee.roundToInt()}
            """.trimIndent()
        } else {
            """
            *$inst — Student Progress Report*
            Student: ${me.name}
            Roll / Adm No.: ${me.displayRoll}
            Course / Batch: ${me.course} (${me.batch})
            Attendance: ${snapshot.attendancePercent}%
            Pending Homework: ${snapshot.pendingHomeworkCount}
            Syllabus Completed: ${snapshot.syllabusProgressPercent}%
            Net Fee: ₹${me.netFee.roundToInt()} | Paid: ₹${me.paidFee.roundToInt()} | Due: ₹${snapshot.dueFee.roundToInt()}
            """.trimIndent()
        }

        val whatsappIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, summary)
            setPackage("com.whatsapp")
        }
        val openedWhatsapp = runCatching {
            context.startActivity(whatsappIntent)
            true
        }.getOrDefault(false)

        if (!openedWhatsapp) {
            val chooser = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, summary)
            }
            runCatching {
                context.startActivity(Intent.createChooser(chooser, "Share Progress Report"))
            }
        }
    }
}
