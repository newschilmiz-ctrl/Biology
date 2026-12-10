package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ExamAttempt
import com.example.data.model.ExamPhase
import com.example.data.model.ExamResultEntry
import com.example.data.model.McqTest
import com.example.data.model.StudentPortalSnapshot
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeeLockedCard
import com.example.ui.components.StatusPill
import com.example.ui.components.YouNexCard
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalYouNexColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamsAndResultsScreen(
    snapshot: StudentPortalSnapshot,
    activeReminderKeys: Set<String>,
    initialTab: Int = 0,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenExam: (McqTest) -> Unit,
    onToggleExamReminder: (McqTest) -> Unit,
    onOpenFeeLedger: () -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current

    var selectedTab by remember { mutableIntStateOf(initialTab) }
    LaunchedEffect(initialTab) { selectedTab = initialTab }

    // Live 1-second clock so Upcoming tests automatically flip to LIVE in real time
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    var reviewPair by remember { mutableStateOf<Pair<McqTest, ExamAttempt>?>(null) }
    val mistakes = remember(snapshot.mcqTests, snapshot.examAttempts) {
        buildMistakeEntries(snapshot)
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact 3-Pill Segmented Bar: Tests | Results | Mistakes
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp),
                color = ext.cardSurface,
                border = BorderStroke(1.dp, ext.cardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    ExamSegmentPill(
                        label = if (s.isHindi) "टेस्ट (${snapshot.mcqTests.size})" else "Tests (${snapshot.mcqTests.size})",
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.weight(1f).testTag("exams_tab_tests")
                    )
                    ExamSegmentPill(
                        label = if (s.isHindi) "परिणाम" else "Results",
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.weight(0.95f).testTag("exams_tab_results")
                    )
                    ExamSegmentPill(
                        label = if (s.isHindi) "गलतियाँ (${mistakes.size})" else "Mistakes (${mistakes.size})",
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        modifier = Modifier.weight(1.1f).testTag("exams_tab_mistakes")
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    if (snapshot.isFeeLocked) {
                        Box(modifier = Modifier.padding(12.dp)) {
                            FeeLockedCard(dueAmount = snapshot.dueFee, onViewFeeLedger = onOpenFeeLedger)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (snapshot.mcqTests.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Rounded.Quiz,
                                        title = s.tabOnlineTests,
                                        subtitle = s.noExams
                                    )
                                }
                            } else {
                                items(snapshot.mcqTests, key = { it.id }) { test ->
                                    val attempt = snapshot.examAttempts[test.id]
                                    val hasReminder = "exam_${test.id}" in activeReminderKeys
                                    McqTestCard(
                                        test = test,
                                        attempt = attempt,
                                        nowMs = nowMs,
                                        hasReminder = hasReminder,
                                        onToggleReminder = { onToggleExamReminder(test) },
                                        onAction = { onOpenExam(test) }
                                    )
                                }
                            }
                            item { Spacer(Modifier.height(6.dp)) }
                        }
                    }
                }

                1 -> {
                    val publishedAttemptCards = remember(snapshot.mcqTests, snapshot.examAttempts) {
                        snapshot.mcqTests.mapNotNull { test ->
                            val att = snapshot.examAttempts[test.id]
                            if (att != null && test.resultPublished) test to att else null
                        }
                    }
                    val publishedResults = remember(snapshot.results, snapshot.mcqTests, snapshot.examAttempts) {
                        val testById = snapshot.mcqTests.associateBy { it.id }
                        snapshot.results
                            .filter { res ->
                                val linkedTest = testById[res.testId]
                                // If linked to an MCQ test, strictly respect its resultPublished flag
                                if (linkedTest != null) linkedTest.resultPublished else res.published
                            }
                            .map { res ->
                                val linkedTest = testById[res.testId]
                                val linkedAttempt = snapshot.examAttempts[res.testId]
                                val resolvedTitle = if (res.testTitle.isBlank() || res.testTitle == "Exam Result") {
                                    linkedTest?.title ?: res.testTitle
                                } else res.testTitle
                                val resolvedTotal = when {
                                    res.totalMarks > 0.0 -> res.totalMarks
                                    linkedAttempt != null && linkedAttempt.totalMarks > 0.0 -> linkedAttempt.totalMarks
                                    linkedTest != null && linkedTest.totalMarks > 0.0 -> linkedTest.totalMarks
                                    else -> 0.0
                                }
                                val resolvedScore = if (res.score == 0.0 && linkedAttempt != null && linkedAttempt.score != 0.0) {
                                    linkedAttempt.score
                                } else res.score
                                val resolvedPct = when {
                                    res.percentage > 0.0 -> res.percentage
                                    resolvedTotal > 0.0 -> (resolvedScore / resolvedTotal) * 100.0
                                    else -> 0.0
                                }
                                val resolvedCorrect = if (res.correctCount == 0 && linkedAttempt != null) linkedAttempt.correctCount else res.correctCount
                                val resolvedWrong = if (res.wrongCount == 0 && linkedAttempt != null) linkedAttempt.wrongCount else res.wrongCount
                                val resolvedUnatt = if (res.unattemptedCount == 0 && linkedAttempt != null) linkedAttempt.unattemptedCount else res.unattemptedCount
                                val resolvedAcc = when {
                                    res.accuracy > 0.0 -> res.accuracy
                                    linkedAttempt != null && linkedAttempt.accuracy > 0.0 -> linkedAttempt.accuracy
                                    (resolvedCorrect + resolvedWrong) > 0 ->
                                        (resolvedCorrect.toDouble() / (resolvedCorrect + resolvedWrong).toDouble()) * 100.0
                                    else -> resolvedPct
                                }
                                val resolvedDate = res.date.ifBlank {
                                    linkedAttempt?.let { formatEpochShort(it.submittedAt) }.orEmpty()
                                }
                                res.copy(
                                    testTitle = resolvedTitle,
                                    score = resolvedScore,
                                    totalMarks = resolvedTotal,
                                    percentage = resolvedPct,
                                    accuracy = resolvedAcc,
                                    correctCount = resolvedCorrect,
                                    wrongCount = resolvedWrong,
                                    unattemptedCount = resolvedUnatt,
                                    date = resolvedDate
                                )
                            }
                    }
                    val existingTestIds = remember(publishedResults) { publishedResults.map { it.testId }.toSet() }
                    val extraSyntheticResults = remember(publishedAttemptCards, existingTestIds) {
                        publishedAttemptCards.filter { it.first.id !in existingTestIds }.map { (test, attempt) ->
                            val pct = if (attempt.totalMarks > 0) (attempt.score / attempt.totalMarks) * 100.0 else 0.0
                            ExamResultEntry(
                                id = test.id,
                                testId = test.id,
                                testTitle = test.title,
                                studentId = attempt.studentId,
                                score = attempt.score,
                                totalMarks = attempt.totalMarks,
                                percentage = pct,
                                accuracy = attempt.accuracy,
                                correctCount = attempt.correctCount,
                                wrongCount = attempt.wrongCount,
                                unattemptedCount = attempt.unattemptedCount,
                                published = true,
                                date = formatEpochShort(attempt.submittedAt)
                            )
                        }
                    }
                    val allDisplayResults = remember(publishedResults, extraSyntheticResults) {
                        publishedResults + extraSyntheticResults
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (allDisplayResults.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.EmojiEvents,
                                    title = s.tabResults,
                                    subtitle = s.noResults
                                )
                            }
                        } else {
                            // Feature #3: Subject-Wise Performance & Score Trend Analytics Card
                            item {
                                PerformanceAnalyticsCard(
                                    results = allDisplayResults,
                                    snapshot = snapshot
                                )
                            }
                            items(allDisplayResults, key = { it.id }) { res ->
                                val matchingTest = snapshot.mcqTests.find { it.id == res.testId }
                                val matchingAttempt = snapshot.examAttempts[res.testId]
                                PublishedResultCard(
                                    result = res,
                                    canReviewSolutions = matchingTest != null && matchingAttempt != null && matchingTest.questions.isNotEmpty(),
                                    onReviewSolutions = {
                                        if (matchingTest != null && matchingAttempt != null) {
                                            reviewPair = matchingTest to matchingAttempt
                                        }
                                    }
                                )
                            }
                        }
                        item { Spacer(Modifier.height(6.dp)) }
                    }
                }

                2 -> {
                    // Feature #1: Auto Mistake Notebook
                    MistakeNotebookSection(mistakes = mistakes)
                }
            }
        }
    }

    reviewPair?.let { (test, attempt) ->
        ModalBottomSheet(
            onDismissRequest = { reviewPair = null },
            containerColor = ext.cardSurface
        ) {
            SolutionReviewSheetContent(test = test, attempt = attempt)
        }
    }
}

@Composable
private fun ExamSegmentPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalYouNexColors.current
    Surface(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) Color.White else ext.textMuted,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun McqTestCard(
    test: McqTest,
    attempt: ExamAttempt?,
    nowMs: Long,
    hasReminder: Boolean,
    onToggleReminder: () -> Unit,
    onAction: () -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    val phase = when {
        !test.published -> ExamPhase.ENDED
        test.startAt > 0L && nowMs < test.startAt -> ExamPhase.UPCOMING
        test.endAt > 0L && nowMs > test.endAt -> ExamPhase.ENDED
        else -> ExamPhase.LIVE
    }

    val (pillText, pillBg, pillFg) = when {
        attempt != null -> Triple(if (s.isHindi) "जमा" else "Submitted", ext.successSoft, ext.success)
        phase == ExamPhase.LIVE -> Triple("● LIVE", ext.dangerSoft, ext.danger)
        phase == ExamPhase.UPCOMING -> {
            val leftSec = ((test.startAt - nowMs) / 1000L).coerceAtLeast(0L)
            val txt = if (leftSec < 3600L) "In ${formatHms(leftSec)}" else if (s.isHindi) "आगामी" else "Upcoming"
            Triple(txt, ext.warningSoft, ext.warning)
        }
        else -> Triple(if (s.isHindi) "समाप्त" else "Ended", ext.cardBorder, ext.textMuted)
    }

    YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = test.title,
                style = MaterialTheme.typography.titleSmall,
                color = ext.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            StatusPill(pillText, pillBg, pillFg)
        }

        Spacer(Modifier.height(5.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPill(test.subject, ext.primarySoft, MaterialTheme.colorScheme.primary)
            StatusPill("${test.durationMinutes}m", ext.secondarySoft, ext.secondaryAccent)
            Text(
                text = "${test.questions.size} Qs • ${test.totalMarks.roundToInt()}M • +${test.positiveMarks}/-${test.negativeMarks}",
                style = MaterialTheme.typography.labelSmall,
                color = ext.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (test.startAt > 0L) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${formatEpochShort(test.startAt)}" + if (test.endAt > 0L) " – ${formatEpochShort(test.endAt)}" else "",
                style = MaterialTheme.typography.labelSmall,
                color = ext.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(8.dp))
        val ctaLabel = when {
            attempt != null && test.resultPublished -> if (s.isHindi) "स्कोरकार्ड देखें" else "View Scorecard"
            attempt != null -> if (s.isHindi) "सबमिशन रसीद देखें" else "View Submission Receipt"
            phase == ExamPhase.UPCOMING -> if (s.isHindi) "वेटिंग रूम खोलें" else "Enter Waiting Room"
            phase == ExamPhase.LIVE -> s.startExamBtn
            else -> if (s.isHindi) "परीक्षा समाप्त" else "Exam Ended"
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onAction,
                enabled = attempt != null || phase != ExamPhase.ENDED,
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .testTag("open_exam_${test.id}"),
                shape = RoundedCornerShape(9.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
            ) {
                val icon = when {
                    attempt != null -> Icons.AutoMirrored.Rounded.ReceiptLong
                    phase == ExamPhase.UPCOMING -> Icons.Rounded.Schedule
                    else -> Icons.Rounded.PlayArrow
                }
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(ctaLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }

            if (attempt == null && phase == ExamPhase.UPCOMING) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (hasReminder) ext.warningSoft else ext.primarySoft,
                    border = BorderStroke(
                        1.dp,
                        if (hasReminder) ext.warning.copy(alpha = 0.45f) else ext.cardBorder
                    ),
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(onClick = onToggleReminder)
                        .testTag("remind_exam_${test.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (hasReminder) Icons.Rounded.NotificationsActive else Icons.Outlined.NotificationsNone,
                            contentDescription = if (hasReminder) "Cancel Exam Reminder" else "Set Exam Reminder",
                            tint = if (hasReminder) ext.warning else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AccuracyRingChart(
    percentage: Float,
    ringColor: Color,
    size: Dp = 56.dp,
    label: String? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalYouNexColors.current
    val track = ext.cardBorder
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 5.5.dp.toPx()
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = (percentage.coerceIn(0f, 100f) / 100f) * 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${percentage.roundToInt()}%",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = if (label != null) 11.5.sp else 12.sp,
                    lineHeight = 13.sp
                ),
                color = ext.textPrimary,
                fontWeight = FontWeight.ExtraBold
            )
            if (!label.isNullOrBlank()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, lineHeight = 10.sp),
                    color = ext.textMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PublishedResultCard(
    result: ExamResultEntry,
    canReviewSolutions: Boolean,
    onReviewSolutions: () -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current

    YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AccuracyRingChart(
                percentage = result.accuracy.toFloat(),
                ringColor = EmeraldSuccess,
                size = 56.dp,
                label = if (s.isHindi) "सटीकता" else "Acc"
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = result.testTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val scorePrefix = if (s.isHindi) "स्कोर" else "Score"
                Text(
                    text = "$scorePrefix: ${"%.1f".format(result.score)} / ${result.totalMarks.roundToInt()} (${result.percentage.roundToInt()}%)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (result.rank > 0) {
                        val rankTxt = if (s.isHindi) "रैंक #${result.rank}" else "Rank #${result.rank}"
                        StatusPill(rankTxt, ext.secondarySoft, ext.secondaryAccent)
                    }
                    StatusPill("✓ ${result.correctCount}", ext.successSoft, ext.success)
                    StatusPill("✕ ${result.wrongCount}", ext.dangerSoft, ext.danger)
                }
            }
        }

        if (canReviewSolutions) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onReviewSolutions,
                modifier = Modifier.fillMaxWidth().height(36.dp),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (s.isHindi) "प्रश्न-दर-प्रश्न हल देखें" else "Review Solutions",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun SolutionReviewSheetContent(
    test: McqTest,
    attempt: ExamAttempt
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    val labels = listOf("A", "B", "C", "D", "E")

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(
                text = if (s.isHindi) "विस्तृत हल समीक्षा" else "Solution Review — ${test.title}",
                style = MaterialTheme.typography.titleMedium,
                color = ext.textPrimary
            )
        }
        items(test.questions.indices.toList()) { idx ->
            val q = test.questions[idx]
            val chosen = attempt.answers[q.originalIndex.toString()] ?: attempt.answers[q.id]
            val isCorrect = chosen != null && q.correctIndex >= 0 && chosen == q.correctIndex
            val displayOptions = if (s.isHindi && q.optionsHi.size == q.options.size) q.optionsHi else q.options
            YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (s.isHindi) "प्रश्न ${idx + 1}" else "Q.${idx + 1}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    val (lbl, bg, fg) = when {
                        chosen == null -> Triple(if (s.isHindi) "छोड़ा" else "Skipped", ext.cardBorder, ext.textMuted)
                        isCorrect -> Triple(if (s.isHindi) "सही" else "Correct", ext.successSoft, ext.success)
                        else -> Triple(if (s.isHindi) "गलत" else "Incorrect", ext.dangerSoft, ext.danger)
                    }
                    StatusPill(lbl, bg, fg)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (s.isHindi && q.questionTextHi.isNotBlank()) q.questionTextHi else q.questionText,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textPrimary,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(6.dp))
                displayOptions.forEachIndexed { optIdx, optText ->
                    val isRightOpt = optIdx == q.correctIndex
                    val isChosenOpt = optIdx == chosen
                    val bg = when {
                        isRightOpt -> ext.successSoft
                        isChosenOpt && !isRightOpt -> ext.dangerSoft
                        else -> Color.Transparent
                    }
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = bg,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 1.5.dp)
                    ) {
                        Text(
                            text = "${labels.getOrElse(optIdx) { "${optIdx + 1}" }}. $optText",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textPrimary,
                            fontWeight = if (isRightOpt || isChosenOpt) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (q.explanation.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = (if (s.isHindi) "व्याख्या: " else "Explanation: ") + q.explanation,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textMuted
                    )
                }
            }
        }
    }
}

fun formatEpochShort(epochMs: Long): String {
    if (epochMs <= 0L) return "-"
    return runCatching {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(epochMs))
    }.getOrDefault("-")
}
