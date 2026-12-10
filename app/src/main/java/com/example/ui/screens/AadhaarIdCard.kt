package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.model.StudentPortalSnapshot
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalYouNexColors
import com.example.util.IdCardExportFormat
import com.example.util.IdCardExporter
import com.example.util.QrAndPdfUtils
import kotlinx.coroutines.launch

// Authentic Aadhaar-Inspired PVC Card Palette
private val CardSaffron = Color(0xFFFF7A1A)
private val CardIndiaGreen = Color(0xFF138808)
private val CardNavy = Color(0xFF0F295C)
private val CardCrimson = Color(0xFFD32F2F)
private val CardInk = Color(0xFF0F172A)
private val CardInkMuted = Color(0xFF475569)
private val CardBorderLight = Color(0xFFCBD5E1)
private val CardWatermarkTint = Color(0x142563EB)

/**
 * Aadhaar-Style Smart PVC Digital Student ID Card (Front & Back flip preview)
 * with 1-tap Print-Ready A4 PDF Download, HD PNG Gallery Save, and Share.
 */
@Composable
fun AadhaarStudentIdCard(
    snapshot: StudentPortalSnapshot,
    modifier: Modifier = Modifier,
    photoUploading: Boolean = false,
    onEditPhotoClick: (() -> Unit)? = null,
    onShowMessage: ((String) -> Unit)? = null
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val me = snapshot.student
    val inst = snapshot.tenantMeta

    var showBackSide by remember { mutableStateOf(false) }
    var showLargeQr by remember { mutableStateOf(false) }
    var busyAction by remember { mutableStateOf<String?>(null) }

    val qrPayload = remember(inst.id, me.id, me.displayRoll, me.name, me.batch) {
        QrAndPdfUtils.buildGateQrPayload(snapshot)
    }
    val qrBitmap = remember(qrPayload) {
        QrAndPdfUtils.generateQrBitmap(qrPayload, 520)
    }
    val spacedCardNo = remember(inst.id, me.id, me.displayRoll) {
        IdCardExporter.formatSpacedCardNumber(snapshot)
    }

    fun runExport(format: IdCardExportFormat, shareAfter: Boolean) {
        if (busyAction != null) return
        val tag = when {
            shareAfter -> "SHARE"
            format == IdCardExportFormat.PDF_PRINT -> "PDF"
            else -> "IMG"
        }
        busyAction = tag
        scope.launch {
            IdCardExporter.exportIdCard(context, snapshot, format).fold(
                onSuccess = { res ->
                    busyAction = null
                    if (shareAfter) {
                        IdCardExporter.shareExportedCard(context, res, me.name.ifBlank { "Student" })
                    } else {
                        val msg = if (format == IdCardExportFormat.PDF_PRINT) {
                            if (s.isHindi) "ID कार्ड PDF सेव हो गया: ${res.savedLocation}"
                            else "ID Card PDF saved: ${res.savedLocation}"
                        } else {
                            if (s.isHindi) "ID कार्ड गैलरी में सेव हो गया: ${res.savedLocation}"
                            else "ID Card saved to Gallery: ${res.savedLocation}"
                        }
                        onShowMessage?.invoke(msg)
                    }
                },
                onFailure = { err ->
                    busyAction = null
                    onShowMessage?.invoke(
                        err.message ?: if (s.isHindi) "ID कार्ड डाउनलोड नहीं हो सका" else "Could not export ID card."
                    )
                }
            )
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Compact Top Strip: Label + Front/Back Flip Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    Icons.Rounded.Verified,
                    contentDescription = null,
                    tint = CardIndiaGreen,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (s.isHindi) "स्मार्ट छात्र पहचान पत्र (PVC)" else "Smart Student ID Card",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = ext.cardSurface,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { showBackSide = !showBackSide }
                    .testTag("id_card_flip_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Flip,
                        contentDescription = "Flip ID Card",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (showBackSide) {
                            if (s.isHindi) "आगे देखें" else "Show Front"
                        } else {
                            if (s.isHindi) "पीछे देखें" else "Show Back"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Authentic Aadhaar-Style PVC Card Surface (Front <-> Back animated flip)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("aadhaar_style_id_card"),
            shape = RoundedCornerShape(14.dp),
            color = Color.White,
            border = BorderStroke(1.2.dp, CardBorderLight),
            shadowElevation = if (ext.isDark) 4.dp else 3.dp
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Subtle Guilloché Security Wave Watermark Background
                Canvas(modifier = Modifier.matchParentSize()) {
                    val w = size.width
                    val h = size.height
                    for (i in 0..6) {
                        val baseY = h * 0.28f + i * (h * 0.11f)
                        val p = Path().apply {
                            moveTo(0f, baseY)
                            cubicTo(
                                w * 0.28f, baseY - 14f,
                                w * 0.72f, baseY + 14f,
                                w, baseY - 4f
                            )
                        }
                        drawPath(p, color = CardWatermarkTint, style = Stroke(width = 1.2.dp.toPx()))
                    }
                }

                AnimatedContent(
                    targetState = showBackSide,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "id_card_flip_anim"
                ) { isBack ->
                    if (!isBack) {
                        AadhaarCardFrontContent(
                            snapshot = snapshot,
                            qrBitmap = qrBitmap,
                            spacedCardNo = spacedCardNo,
                            photoUploading = photoUploading,
                            onEditPhotoClick = onEditPhotoClick,
                            onTapQr = { if (qrBitmap != null) showLargeQr = true }
                        )
                    } else {
                        AadhaarCardBackContent(
                            snapshot = snapshot,
                            qrBitmap = qrBitmap,
                            spacedCardNo = spacedCardNo,
                            onTapQr = { if (qrBitmap != null) showLargeQr = true }
                        )
                    }
                }
            }
        }

        // Compact 3-Button Action Strip: Download PDF | Save Image | Share
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IdCardActionButton(
                label = if (s.isHindi) "PDF डाउनलोड" else "Download PDF",
                icon = Icons.Rounded.PictureAsPdf,
                containerColor = CardNavy,
                contentColor = Color.White,
                borderColor = CardNavy,
                isLoading = busyAction == "PDF",
                enabled = busyAction == null,
                onClick = { runExport(IdCardExportFormat.PDF_PRINT, shareAfter = false) },
                modifier = Modifier.weight(1.15f).testTag("id_card_download_pdf_btn")
            )
            IdCardActionButton(
                label = if (s.isHindi) "इमेज सेव" else "Save Image",
                icon = Icons.Rounded.Image,
                containerColor = ext.cardSurface,
                contentColor = ext.textPrimary,
                borderColor = ext.cardBorder,
                isLoading = busyAction == "IMG",
                enabled = busyAction == null,
                onClick = { runExport(IdCardExportFormat.PNG_IMAGE, shareAfter = false) },
                modifier = Modifier.weight(1f).testTag("id_card_save_image_btn")
            )
            IdCardActionButton(
                label = if (s.isHindi) "शेयर" else "Share",
                icon = Icons.Rounded.Share,
                containerColor = ext.primarySoft,
                contentColor = MaterialTheme.colorScheme.primary,
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                isLoading = busyAction == "SHARE",
                enabled = busyAction == null,
                onClick = { runExport(IdCardExportFormat.PDF_PRINT, shareAfter = true) },
                modifier = Modifier.weight(0.8f).testTag("id_card_share_btn")
            )
        }
    }

    // Large Gate Scanner QR Dialog
    if (showLargeQr && qrBitmap != null) {
        Dialog(onDismissRequest = { showLargeQr = false }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = inst.name.ifBlank { "You Nex Student" },
                                style = MaterialTheme.typography.titleSmall,
                                color = CardInk,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${me.name.ifBlank { "Student" }} • Roll: ${me.displayRoll}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CardInkMuted
                            )
                        }
                        IconButton(onClick = { showLargeQr = false }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = CardInk)
                        }
                    }
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Large Student Gate QR Code",
                        modifier = Modifier
                            .size(240.dp)
                            .padding(4.dp)
                    )
                    Text(
                        text = spacedCardNo,
                        style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 1.2.sp),
                        color = CardInk,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (s.isHindi) "गेट अटेंडेंस स्कैनर के सामने दिखाएं" else "Show this QR code at the coaching gate scanner",
                        style = MaterialTheme.typography.labelSmall,
                        color = CardInkMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun AadhaarTricolorHeader(
    instituteName: String,
    logoUrl: String,
    subtitle: String,
    badgeLabel: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // Top Saffron Ribbon
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(CardSaffron)
        )
        // Center White / Soft Ivory Identity Band
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFFFFFDF9), Color(0xFFF8FAFC))
                    )
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (logoUrl.startsWith("http")) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = instituteName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .border(0.8.dp, CardBorderLight, RoundedCornerShape(6.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(CardNavy),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = instituteName.trim().firstOrNull()?.uppercase() ?: "Y",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = instituteName.uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, lineHeight = 14.sp),
                    color = CardNavy,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, lineHeight = 11.sp),
                    color = CardCrimson,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = CardNavy
            ) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
        // Bottom India Green Ribbon
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(CardIndiaGreen)
        )
    }
}

@Composable
private fun AadhaarCardFrontContent(
    snapshot: StudentPortalSnapshot,
    qrBitmap: android.graphics.Bitmap?,
    spacedCardNo: String,
    photoUploading: Boolean,
    onEditPhotoClick: (() -> Unit)?,
    onTapQr: () -> Unit
) {
    val s = LocalStrings.current
    val me = snapshot.student
    val inst = snapshot.tenantMeta

    Column(modifier = Modifier.fillMaxWidth()) {
        AadhaarTricolorHeader(
            instituteName = inst.name.ifBlank { "You Nex Coaching" },
            logoUrl = inst.logoUrl,
            subtitle = "STUDENT IDENTITY CARD  •  छात्र पहचान पत्र",
            badgeLabel = "VERIFIED"
        )

        // 3-Column Classic Aadhaar Body: Passport Photo | Details | Gate QR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Left: Rectangular Passport Photo + Status Pill
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(58.dp)
                        .height(72.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xFFE2E8F0))
                        .border(1.2.dp, CardNavy, RoundedCornerShape(7.dp))
                        .then(
                            if (onEditPhotoClick != null) {
                                Modifier
                                    .clickable(enabled = !photoUploading, onClick = onEditPhotoClick)
                                    .testTag("profile_upload_photo_btn")
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (me.photoUrl.startsWith("http")) {
                        AsyncImage(
                            model = me.photoUrl,
                            contentDescription = me.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Person,
                            contentDescription = null,
                            tint = CardNavy,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    if (photoUploading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        }
                    } else if (onEditPhotoClick != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(2.dp)
                                .size(17.dp)
                                .clip(CircleShape)
                                .background(CardNavy),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.CameraAlt,
                                contentDescription = "Update Profile Photo",
                                tint = Color.White,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xFFECFDF5)
                ) {
                    Text(
                        text = me.status.ifBlank { "ACTIVE" }.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                        color = CardIndiaGreen,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                    )
                }
            }

            Spacer(Modifier.width(9.dp))

            // Center: Student Identity Info
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = me.name.ifBlank { "Student" },
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, lineHeight = 16.sp),
                    color = CardInk,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (me.father.isNotBlank()) {
                    CardInfoLine(label = if (s.isHindi) "पिता" else "S/O", value = me.father)
                }
                CardInfoLine(label = if (s.isHindi) "रोल" else "Roll", value = me.displayRoll.ifBlank { me.id }, highlight = true)
                val courseBatch = listOf(me.course, me.batch).filter { it.isNotBlank() }.joinToString(" • ")
                if (courseBatch.isNotBlank()) {
                    CardInfoLine(label = if (s.isHindi) "बैच" else "Batch", value = courseBatch)
                }
                if (me.mobile.isNotBlank()) {
                    CardInfoLine(label = if (s.isHindi) "मो." else "Mob", value = me.mobile)
                }
            }

            Spacer(Modifier.width(6.dp))

            // Right: Crisp Gate QR Box
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardBorderLight),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onTapQr)
                        .testTag("qr_id_enlarge_trigger")
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Tap to enlarge Student Gate QR Code",
                            modifier = Modifier
                                .size(74.dp)
                                .padding(3.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(Icons.Rounded.ZoomIn, contentDescription = null, tint = CardNavy, modifier = Modifier.size(10.dp))
                    Text(
                        text = if (s.isHindi) "बड़ा QR" else "Tap QR",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                        color = CardNavy,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Signature Aadhaar Bottom Footer
        AadhaarCardFooter(
            spacedCardNo = spacedCardNo,
            tagline = "मेरी पहचान  •  मेरा भविष्य   |   MY IDENTITY • MY FUTURE"
        )
    }
}

@Composable
private fun AadhaarCardBackContent(
    snapshot: StudentPortalSnapshot,
    qrBitmap: android.graphics.Bitmap?,
    spacedCardNo: String,
    onTapQr: () -> Unit
) {
    val s = LocalStrings.current
    val me = snapshot.student
    val inst = snapshot.tenantMeta

    Column(modifier = Modifier.fillMaxWidth()) {
        AadhaarTricolorHeader(
            instituteName = inst.name.ifBlank { "You Nex Coaching" },
            logoUrl = inst.logoUrl,
            subtitle = "STUDENT VERIFICATION & DETAILS  •  सत्यापन विवरण",
            badgeLabel = "BACK"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.5.dp)
            ) {
                if (me.father.isNotBlank()) {
                    CardInfoLine(label = if (s.isHindi) "पिता/अभि." else "Guardian", value = me.father)
                }
                if (me.parentMobile.isNotBlank()) {
                    CardInfoLine(label = if (s.isHindi) "अभि. मो." else "Parent Mob", value = me.parentMobile)
                }
                if (me.email.isNotBlank()) {
                    CardInfoLine(label = "Email", value = me.email)
                }
                CardInfoLine(label = if (s.isHindi) "कोचिंग कोड" else "Inst. ID", value = inst.id.ifBlank { "YOUNEX" }, highlight = true)
                val branchInfo = listOf(inst.city, inst.mobile).filter { it.isNotBlank() }.joinToString(" • ")
                if (branchInfo.isNotBlank()) {
                    CardInfoLine(label = if (s.isHindi) "केंद्र" else "Branch", value = branchInfo)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (s.isHindi) {
                        "• परिसर व परीक्षा कक्ष में यह पहचान पत्र साथ रखना अनिवार्य है।"
                    } else {
                        "• Carry this ID card inside campus & CBT exam hall."
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, lineHeight = 11.sp),
                    color = CardInkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardBorderLight),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onTapQr)
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Verification QR Code",
                            modifier = Modifier
                                .size(78.dp)
                                .padding(3.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "VERIFY QR",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = CardInkMuted,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        val backTagline = if (inst.mobile.isNotBlank()) {
            "Helpline: ${inst.mobile}  •  If found, return to ${inst.name.ifBlank { "Coaching Office" }}"
        } else {
            "Verified Digital Student ID  •  ${inst.name.ifBlank { "You Nex Coaching" }}"
        }
        AadhaarCardFooter(spacedCardNo = spacedCardNo, tagline = backTagline)
    }
}

@Composable
private fun AadhaarCardFooter(
    spacedCardNo: String,
    tagline: String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = spacedCardNo,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 14.5.sp,
                letterSpacing = 1.6.sp,
                lineHeight = 17.sp
            ),
            color = CardInk,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        // Iconic Crimson Red Horizontal Rule
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .height(2.dp)
                .background(CardCrimson)
        )
        Text(
            text = tagline,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, lineHeight = 12.sp),
            color = CardInk,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun CardInfoLine(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 12.5.sp),
            color = CardInkMuted,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.5.sp),
            color = if (highlight) CardNavy else CardInk,
            fontWeight = if (highlight) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun IdCardActionButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(9.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 1.8.dp,
                    color = contentColor
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = contentColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
