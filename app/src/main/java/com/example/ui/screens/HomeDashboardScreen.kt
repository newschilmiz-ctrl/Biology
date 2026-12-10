package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.NoticeItem
import com.example.data.model.StudentPortalSnapshot
import com.example.ui.components.DashboardShimmerSkeleton
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.YouNexCard
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.AcademicViolet
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.HeroBlueEnd
import com.example.ui.theme.HeroNavyStart
import com.example.ui.theme.LocalYouNexColors
import com.example.ui.theme.RoyalBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class QuickActionTile(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val bg: Color,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeDashboardScreen(
    snapshot: StudentPortalSnapshot,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenQrId: () -> Unit,
    onOpenStudyNotes: () -> Unit,
    onOpenSyllabus: () -> Unit,
    onOpenHomework: () -> Unit,
    onOpenDoubts: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenResults: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenFees: () -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    val haptic = LocalHapticFeedback.current

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        if (snapshot.isLoading && snapshot.student.id.isBlank()) {
            DashboardShimmerSkeleton()
            return@PullToRefreshBox
        }

        val now = System.currentTimeMillis()
        val upcomingTestsCount = snapshot.mcqTests.count { test ->
            !snapshot.examAttempts.containsKey(test.id) && (test.endAt == 0L || test.endAt > now)
        }
        val todayDayName = remember {
            SimpleDateFormat("EEEE", Locale.US).format(Date())
        }
        val todaysClasses = remember(snapshot.timetable, todayDayName) {
            val matched = snapshot.timetable.filter {
                it.day.equals(todayDayName, ignoreCase = true) ||
                    it.day.equals("Daily", ignoreCase = true) ||
                    it.day.equals("Mon-Sat", ignoreCase = true) ||
                    it.day.startsWith(todayDayName.take(3), ignoreCase = true)
            }
            matched.ifEmpty { snapshot.timetable.take(4) }
        }

        val quickActions = listOf(
            QuickActionTile("notes", s.qaNotes, Icons.Rounded.Description, RoyalBlue, Color(0xFFEFF6FF), onOpenStudyNotes),
            QuickActionTile("exams", s.qaExams, Icons.Rounded.Quiz, AcademicViolet, Color(0xFFF5F3FF), onOpenExams),
            QuickActionTile("hw", s.qaHomework, Icons.AutoMirrored.Rounded.Assignment, AmberWarning, Color(0xFFFFFBEB), onOpenHomework),
            QuickActionTile("doubt", s.qaDoubt, Icons.Rounded.Forum, EmeraldSuccess, Color(0xFFECFDF5), onOpenDoubts),
            QuickActionTile("syllabus", s.qaSyllabus, Icons.Rounded.Checklist, Color(0xFF0284C7), Color(0xFFF0F9FF), onOpenSyllabus),
            QuickActionTile("results", s.qaResults, Icons.Rounded.EmojiEvents, Color(0xFFDB2777), Color(0xFFFDF2F8), onOpenResults),
            QuickActionTile("att", s.qaAttendance, Icons.AutoMirrored.Rounded.FactCheck, Color(0xFF0D9488), Color(0xFFF0FDFA), onOpenAttendance),
            QuickActionTile("fees", s.qaFees, Icons.Rounded.AccountBalanceWallet, CrimsonDanger, Color(0xFFFEF2F2), onOpenFees)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Compact Gradient Institute Hero Card
            item {
                InstituteHeroCard(
                    snapshot = snapshot,
                    welcomePrefix = s.welcomePrefix,
                    qrLabel = s.qrIdBtn,
                    onQrClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenQrId()
                    }
                )
            }

            // Optional Due Fee Alert Ribbon
            if (snapshot.isFeeLocked) {
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.dangerSoft,
                        border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenFees)
                            .testTag("home_fee_lock_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ext.danger, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = s.feeLockedTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.danger,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (s.isHindi) "बकाया ₹${snapshot.dueFee.toInt()} — फीस खाता देखें" else "Pending ₹${snapshot.dueFee.toInt()} — Tap to view Fee Ledger",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.danger
                                )
                            }
                        }
                    }
                }
            }

            // 2. Compact 4x2 Quick-Action Grid
            item {
                YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = s.quickActionsTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        quickActions.chunked(4).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowItems.forEach { tile ->
                                    QuickActionItem(
                                        tile = tile,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Compact 2-Column KPI Cards Grid
            item {
                val lowAttendance = snapshot.attendance.isNotEmpty() && snapshot.attendancePercent < 75
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KpiMetricCard(
                            title = s.kpiAttendance,
                            value = "${snapshot.attendancePercent}%",
                            subtitle = if (lowAttendance) {
                                if (s.isHindi) "75% से कम!" else "Below 75%"
                            } else {
                                "${snapshot.attendance.size} " + if (s.isHindi) "दिन" else "days"
                            },
                            accentColor = if (lowAttendance) ext.danger else ext.success,
                            softBg = if (lowAttendance) ext.dangerSoft else ext.successSoft,
                            icon = Icons.Rounded.EventAvailable,
                            onClick = onOpenAttendance,
                            modifier = Modifier.weight(1f).testTag("kpi_attendance_card")
                        )
                        KpiMetricCard(
                            title = s.kpiPendingHw,
                            value = "${snapshot.pendingHomeworkCount}",
                            subtitle = if (s.isHindi) "कुल ${snapshot.homework.size}" else "of ${snapshot.homework.size} tasks",
                            accentColor = if (snapshot.pendingHomeworkCount > 0) ext.warning else ext.success,
                            softBg = if (snapshot.pendingHomeworkCount > 0) ext.warningSoft else ext.successSoft,
                            icon = Icons.AutoMirrored.Rounded.Assignment,
                            onClick = onOpenHomework,
                            modifier = Modifier.weight(1f).testTag("kpi_homework_card")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KpiMetricCard(
                            title = s.kpiUpcomingExams,
                            value = "$upcomingTestsCount",
                            subtitle = if (s.isHindi) "CBT टेस्ट" else "CBT open",
                            accentColor = ext.secondaryAccent,
                            softBg = ext.secondarySoft,
                            icon = Icons.Rounded.Quiz,
                            onClick = onOpenExams,
                            modifier = Modifier.weight(1f).testTag("kpi_exams_card")
                        )
                        KpiMetricCard(
                            title = s.kpiSyllabusProgress,
                            value = "${snapshot.syllabusProgressPercent}%",
                            subtitle = "${snapshot.revisedChapters.count { it.value }}/${snapshot.lessonPlans.size} " + if (s.isHindi) "अध्याय" else "chapters",
                            accentColor = MaterialTheme.colorScheme.primary,
                            softBg = ext.primarySoft,
                            icon = Icons.Rounded.Checklist,
                            onClick = onOpenSyllabus,
                            modifier = Modifier.weight(1f).testTag("kpi_syllabus_card")
                        )
                    }
                }
            }

            // 4. Compact Today's Classes Card
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = s.todaysClasses,
                            style = MaterialTheme.typography.titleSmall,
                            color = ext.textPrimary
                        )
                        StatusPill(
                            text = todayDayName,
                            containerColor = ext.primarySoft,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (todaysClasses.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Rounded.Schedule,
                            title = s.todaysClasses,
                            subtitle = s.noClassesToday
                        )
                    } else {
                        YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                            todaysClasses.forEachIndexed { idx, slot ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(ext.primarySoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(9.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = slot.subject.ifBlank { "Class" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ext.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val meta = listOf(slot.time, slot.faculty, slot.room)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" • ")
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    StatusPill(
                                        text = slot.status.ifBlank { if (s.isHindi) "निर्धारित" else "Scheduled" },
                                        containerColor = ext.successSoft,
                                        contentColor = ext.success
                                    )
                                }
                                if (idx < todaysClasses.lastIndex) {
                                    Spacer(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(1.dp)
                                            .background(ext.cardBorder)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Compact Latest Notices Feed
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = s.latestNotices,
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.textPrimary
                    )
                    if (snapshot.notifications.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Rounded.Campaign,
                            title = s.latestNotices,
                            subtitle = s.noNotices
                        )
                    } else {
                        snapshot.notifications.take(5).forEach { notice ->
                            ExpandableNoticeCard(notice = notice)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(6.dp)) }
        }
    }
}

@Composable
private fun InstituteHeroCard(
    snapshot: StudentPortalSnapshot,
    welcomePrefix: String,
    qrLabel: String,
    onQrClick: () -> Unit
) {
    val me = snapshot.student
    val inst = snapshot.tenantMeta

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(HeroNavyStart, HeroBlueEnd)
                )
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (inst.logoUrl.startsWith("http")) {
                        AsyncImage(
                            model = inst.logoUrl,
                            contentDescription = inst.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = inst.name.ifBlank { "You Nex Coaching" },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Compact Glass QR ID Button
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = Color.White.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.32f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(onClick = onQrClick)
                        .testTag("home_qr_id_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.QrCode2,
                            contentDescription = qrLabel,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = qrLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                text = "$welcomePrefix, ${me.name.ifBlank { "Student" }}",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (me.displayRoll.isNotBlank()) HeroChip(text = "Roll: ${me.displayRoll}")
                if (me.course.isNotBlank()) HeroChip(text = me.course)
                if (me.batch.isNotBlank()) HeroChip(text = me.batch)
            }
        }
    }
}

@Composable
private fun HeroChip(text: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color.White.copy(alpha = 0.16f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun QuickActionItem(
    tile: QuickActionTile,
    modifier: Modifier = Modifier
) {
    val ext = LocalYouNexColors.current
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                tile.onClick()
            }
            .padding(vertical = 4.dp)
            .testTag("quick_action_${tile.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = RoundedCornerShape(11.dp),
            color = if (ext.isDark) tile.tint.copy(alpha = 0.18f) else tile.bg,
            border = BorderStroke(1.dp, if (ext.isDark) tile.tint.copy(alpha = 0.3f) else Color.Transparent)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = tile.label,
                    tint = tile.tint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = tile.label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
            color = ext.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun KpiMetricCard(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    softBg: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalYouNexColors.current
    YouNexCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = 10.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = ext.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(softBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(14.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accentColor,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = ext.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
    }
}

@Composable
fun ExpandableNoticeCard(
    notice: NoticeItem,
    modifier: Modifier = Modifier
) {
    val ext = LocalYouNexColors.current
    var expanded by remember { mutableStateOf(false) }

    YouNexCard(
        modifier = modifier.fillMaxWidth(),
        onClick = { expanded = !expanded },
        contentPadding = 10.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (notice.urgent) ext.dangerSoft else ext.primarySoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Campaign,
                    contentDescription = null,
                    tint = if (notice.urgent) ext.danger else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = notice.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ext.textPrimary,
                        maxLines = if (expanded) 3 else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (notice.urgent) {
                        StatusPill("URGENT", ext.dangerSoft, ext.danger)
                    }
                }
                if (notice.date.isNotBlank() || notice.category.isNotBlank()) {
                    Text(
                        text = listOf(notice.category, notice.date).filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textMuted
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = ext.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        AnimatedVisibility(visible = expanded && notice.message.isNotBlank()) {
            Text(
                text = notice.message,
                style = MaterialTheme.typography.bodySmall,
                color = ext.textPrimary,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}
