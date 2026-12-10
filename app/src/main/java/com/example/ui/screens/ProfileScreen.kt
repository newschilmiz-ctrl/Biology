package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.StudentPortalSnapshot
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.YouNexCard
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.HeroBlueEnd
import com.example.ui.theme.HeroNavyStart
import com.example.ui.theme.LocalYouNexColors
import com.example.util.QrAndPdfUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class ProfileSubSection { MENU, ATTENDANCE, FEES, TIMETABLE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    snapshot: StudentPortalSnapshot,
    initialSubSection: ProfileSubSection = ProfileSubSection.MENU,
    isDarkTheme: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleDarkTheme: () -> Unit,
    onOpenSetPassword: () -> Unit,
    onRequestAttendanceCorrection: (String, String, String, (Boolean) -> Unit) -> Unit,
    onLogout: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    val context = LocalContext.current

    var subSection by remember { mutableStateOf(initialSubSection) }
    LaunchedEffect(initialSubSection) { subSection = initialSubSection }

    var showLogoutDialog by remember { mutableStateOf(false) }

    if (subSection != ProfileSubSection.MENU) {
        BackHandler { subSection = ProfileSubSection.MENU }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        when (subSection) {
            ProfileSubSection.MENU -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        DigitalQrIdCard(snapshot = snapshot)
                    }

                    item {
                        YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 4.dp) {
                            ProfileMenuRow(
                                icon = Icons.AutoMirrored.Rounded.FactCheck,
                                iconTint = EmeraldSuccess,
                                iconBg = ext.successSoft,
                                title = s.myAttendance,
                                subtitle = "${snapshot.attendancePercent}% (${snapshot.attendance.size} records)",
                                onClick = { subSection = ProfileSubSection.ATTENDANCE },
                                testTag = "profile_menu_attendance"
                            )
                            MenuDivider()
                            ProfileMenuRow(
                                icon = Icons.Rounded.AccountBalanceWallet,
                                iconTint = if (snapshot.dueFee > 0) CrimsonDanger else MaterialTheme.colorScheme.primary,
                                iconBg = if (snapshot.dueFee > 0) ext.dangerSoft else ext.primarySoft,
                                title = s.feesAndReceipts,
                                subtitle = "Paid ₹${snapshot.student.paidFee.roundToInt()} • Due ₹${snapshot.dueFee.roundToInt()}",
                                onClick = { subSection = ProfileSubSection.FEES },
                                testTag = "profile_menu_fees"
                            )
                            MenuDivider()
                            ProfileMenuRow(
                                icon = Icons.Rounded.CalendarMonth,
                                iconTint = ext.secondaryAccent,
                                iconBg = ext.secondarySoft,
                                title = s.classTimetable,
                                subtitle = "${snapshot.timetable.size} scheduled slots",
                                onClick = { subSection = ProfileSubSection.TIMETABLE },
                                testTag = "profile_menu_timetable"
                            )
                        }
                    }

                    item {
                        Button(
                            onClick = {
                                QrAndPdfUtils.shareParentProgressReport(context, snapshot, s.isHindi)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .testTag("profile_whatsapp_share"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.shareParentReport, style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                    }

                    item {
                        YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 4.dp) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onToggleLanguage)
                                    .padding(horizontal = 10.dp, vertical = 9.dp)
                                    .testTag("profile_language_toggle"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(s.languageLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = ext.textPrimary, modifier = Modifier.weight(1f))
                                StatusPill(
                                    text = if (s.isHindi) "हिन्दी" else "English",
                                    containerColor = ext.primarySoft,
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            }
                            MenuDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onToggleDarkTheme)
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                                    .testTag("profile_dark_mode_toggle"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = ext.secondaryAccent, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(s.darkModeLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = ext.textPrimary, modifier = Modifier.weight(1f))
                                Switch(checked = isDarkTheme, onCheckedChange = { onToggleDarkTheme() })
                            }
                            MenuDivider()
                            ProfileMenuRow(
                                icon = Icons.Rounded.Key,
                                iconTint = MaterialTheme.colorScheme.primary,
                                iconBg = ext.primarySoft,
                                title = s.changePasswordLabel,
                                subtitle = if (snapshot.student.passwordHash.isBlank()) "Password not set yet" else "PBKDF2 protected",
                                onClick = onOpenSetPassword,
                                testTag = "profile_change_password"
                            )
                        }
                    }

                    item {
                        OutlinedButton(
                            onClick = { showLogoutDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .testTag("profile_logout_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.danger),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.logoutLabel, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    item { Spacer(Modifier.height(6.dp)) }
                }
            }

            ProfileSubSection.ATTENDANCE -> {
                AttendanceDetailView(
                    snapshot = snapshot,
                    onBack = { subSection = ProfileSubSection.MENU },
                    onRequestCorrection = onRequestAttendanceCorrection
                )
            }

            ProfileSubSection.FEES -> {
                FeesLedgerDetailView(
                    snapshot = snapshot,
                    onBack = { subSection = ProfileSubSection.MENU },
                    onShareReceipt = { payment ->
                        QrAndPdfUtils.generateAndShareFeeReceiptPdf(context, snapshot, payment)
                            .onFailure { onShowMessage(it.message ?: "Could not generate PDF receipt.") }
                    }
                )
            }

            ProfileSubSection.TIMETABLE -> {
                TimetableDetailView(
                    snapshot = snapshot,
                    onBack = { subSection = ProfileSubSection.MENU }
                )
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text(s.logoutLabel) },
            text = {
                Text(
                    if (s.isHindi) "क्या आप वाकई You Nex Student से लॉगआउट करना चाहते हैं?"
                    else "Are you sure you want to log out of You Nex Student?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonDanger)
                ) {
                    Text(s.logoutLabel, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(if (s.isHindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }
}

@Composable
fun DigitalQrIdCard(
    snapshot: StudentPortalSnapshot,
    modifier: Modifier = Modifier
) {
    val ext = LocalYouNexColors.current
    val me = snapshot.student
    val inst = snapshot.tenantMeta

    val qrPayload = remember(inst.id, me.id, me.displayRoll, me.name, me.batch) {
        QrAndPdfUtils.buildGateQrPayload(snapshot)
    }
    val qrBitmap = remember(qrPayload) {
        QrAndPdfUtils.generateQrBitmap(qrPayload, 360)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder),
        shadowElevation = if (ext.isDark) 0.dp else 2.dp
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(HeroNavyStart, HeroBlueEnd)))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = inst.name.ifBlank { "You Nex Coaching" },
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (inst.city.isNotBlank() || inst.mobile.isNotBlank()) {
                            Text(
                                text = listOf(inst.city, inst.mobile).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                    StatusPill(
                        text = "GATE ID",
                        containerColor = Color.White.copy(alpha = 0.2f),
                        contentColor = Color.White
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (me.photoUrl.startsWith("http")) {
                            AsyncImage(
                                model = me.photoUrl,
                                contentDescription = me.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(ext.primarySoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = me.name.ifBlank { "Student" },
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text("Roll: ${me.displayRoll}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (me.course.isNotBlank() || me.batch.isNotBlank()) {
                        Text(
                            text = listOf(me.course, me.batch).filter { it.isNotBlank() }.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (me.mobile.isNotBlank()) {
                        Text("Mob: ${me.mobile}", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                    }
                }

                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Student Gate QR Code",
                            modifier = Modifier
                                .size(92.dp)
                                .padding(4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    val ext = LocalYouNexColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = ext.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = ext.textMuted, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun MenuDivider() {
    val ext = LocalYouNexColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .height(1.dp)
            .background(ext.cardBorder)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttendanceDetailView(
    snapshot: StudentPortalSnapshot,
    onBack: () -> Unit,
    onRequestCorrection: (String, String, String, (Boolean) -> Unit) -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    var showCorrectionSheet by remember { mutableStateOf(false) }

    val presentCount = snapshot.attendance.count {
        it.status.equals("Present", true) || it.status.equals("P", true) || it.status.equals("Late", true)
    }
    val absentCount = (snapshot.attendance.size - presentCount).coerceAtLeast(0)
    val pct = snapshot.attendancePercent

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Text(s.myAttendance, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                }
                OutlinedButton(
                    onClick = { showCorrectionSheet = true },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(34.dp).testTag("attendance_request_correction_btn"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.Rounded.EditCalendar, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.requestCorrection, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        item {
            YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    AccuracyRingChart(
                        percentage = pct.toFloat(),
                        ringColor = if (pct < 75 && snapshot.attendance.isNotEmpty()) CrimsonDanger else EmeraldSuccess,
                        size = 54.dp
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$presentCount", style = MaterialTheme.typography.titleLarge, color = ext.success, fontWeight = FontWeight.Bold)
                        Text("Present", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$absentCount", style = MaterialTheme.typography.titleLarge, color = ext.danger, fontWeight = FontWeight.Bold)
                        Text("Absent", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${snapshot.attendance.size}", style = MaterialTheme.typography.titleLarge, color = ext.textPrimary, fontWeight = FontWeight.Bold)
                        Text("Total", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                    }
                }
            }
        }

        if (snapshot.attendance.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Rounded.FactCheck,
                    title = s.myAttendance,
                    subtitle = if (s.isHindi) "उपस्थिति रिकॉर्ड अभी उपलब्ध नहीं हैं।" else "No attendance records logged yet."
                )
            }
        } else {
            items(snapshot.attendance, key = { it.id }) { rec ->
                val isPresent = rec.status.equals("Present", true) || rec.status.equals("P", true)
                val isLate = rec.status.equals("Late", true)
                val (bg, fg) = when {
                    isPresent -> ext.successSoft to ext.success
                    isLate -> ext.warningSoft to ext.warning
                    else -> ext.dangerSoft to ext.danger
                }
                YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 9.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(rec.date, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = ext.textPrimary)
                            if (rec.markedAt.isNotBlank() || rec.remarks.isNotBlank()) {
                                Text(
                                    text = listOf(rec.markedAt, rec.remarks).filter { it.isNotBlank() }.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textMuted
                                )
                            }
                        }
                        StatusPill(rec.status, bg, fg)
                    }
                }
            }
        }
    }

    if (showCorrectionSheet) {
        val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
        var date by remember { mutableStateOf(today) }
        var newStatus by remember { mutableStateOf("Present") }
        var reason by remember { mutableStateOf("") }

        ModalBottomSheet(onDismissRequest = { showCorrectionSheet = false }, containerColor = ext.cardSurface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(s.requestCorrection, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Present", "Late", "Leave").forEach { opt ->
                        FilterChip(
                            selected = newStatus == opt,
                            onClick = { newStatus = opt },
                            label = { Text(opt) }
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(if (s.isHindi) "कारण लिखें" else "Reason for Correction") },
                    minLines = 2,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onRequestCorrection(date, newStatus, reason) { ok ->
                            if (ok) showCorrectionSheet = false
                        }
                    },
                    enabled = date.isNotBlank() && reason.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(s.requestCorrection)
                }
            }
        }
    }
}

@Composable
private fun FeesLedgerDetailView(
    snapshot: StudentPortalSnapshot,
    onBack: () -> Unit,
    onShareReceipt: (com.example.data.model.FeePayment) -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    val me = snapshot.student

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(s.feesAndReceipts, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FeeSummaryTile("Net Fee", "₹${me.netFee.roundToInt()}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                FeeSummaryTile("Paid", "₹${me.paidFee.roundToInt()}", ext.success, Modifier.weight(1f))
                FeeSummaryTile("Due", "₹${snapshot.dueFee.roundToInt()}", if (snapshot.dueFee > 0) ext.danger else ext.success, Modifier.weight(1f))
            }
        }

        if (me.discount > 0) {
            item {
                StatusPill(
                    text = "Discount Applied: ₹${me.discount.roundToInt()}",
                    containerColor = ext.secondarySoft,
                    contentColor = ext.secondaryAccent
                )
            }
        }

        if (snapshot.feePayments.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = s.feesAndReceipts,
                    subtitle = if (s.isHindi) "अभी कोई फीस भुगतान रसीद दर्ज नहीं है।" else "No fee payment receipts recorded yet."
                )
            }
        } else {
            items(snapshot.feePayments, key = { it.id }) { pay ->
                YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "₹${pay.amount.roundToInt()}",
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.success,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Receipt #${pay.receiptNo} • ${pay.date}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textMuted
                            )
                            if (pay.remarks.isNotBlank()) {
                                Text(pay.remarks, style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                            }
                        }
                        StatusPill(pay.mode, ext.primarySoft, MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { onShareReceipt(pay) },
                        modifier = Modifier.fillMaxWidth().height(36.dp).testTag("share_receipt_${pay.id}"),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(s.downloadReceipt, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun FeeSummaryTile(label: String, amount: String, color: Color, modifier: Modifier = Modifier) {
    val ext = LocalYouNexColors.current
    YouNexCard(modifier = modifier, contentPadding = 9.dp) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
        Spacer(Modifier.height(2.dp))
        Text(amount, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun TimetableDetailView(
    snapshot: StudentPortalSnapshot,
    onBack: () -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(s.classTimetable, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
            }
        }

        if (snapshot.timetable.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Schedule,
                    title = s.classTimetable,
                    subtitle = s.noClassesToday
                )
            }
        } else {
            items(snapshot.timetable, key = { it.id }) { slot ->
                YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(slot.subject.ifBlank { "Class" }, style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                            Text(
                                text = listOf(slot.day, slot.time).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            val facultyRoom = listOf(slot.faculty, slot.room).filter { it.isNotBlank() }.joinToString(" • ")
                            if (facultyRoom.isNotBlank()) {
                                Text(facultyRoom, style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                            }
                        }
                        StatusPill(slot.status.ifBlank { "Scheduled" }, ext.successSoft, ext.success)
                    }
                }
            }
        }
    }
}
