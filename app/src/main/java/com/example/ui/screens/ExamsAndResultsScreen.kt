package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.ReceiptLong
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
import androidx.compose.ui.unit.dp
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamsAndResultsScreen(
    snapshot: StudentPortalSnapshot,
    initialTab: Int = 0,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenExam: (McqTest) -> Unit,
    onOpenFeeLedger: () -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current

    var selectedTab by remember { mutableIntStateOf(initialTab) }
    LaunchedEffect(initialTab) { selectedTab = initialTab }

    var reviewPair by remember { mutableStateOf<Pair<McqTest, ExamAttempt>?>(null) }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExamSegmentPill(
                    label = "${s.tabOnlineTests} (${snapshot.mcqTests.size})",
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f).testTag("exams_tab_tests")
                )
                ExamSegmentPill(
                    label = s.tabResults,
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f).testTag("exams_tab_results")
                )
            }

            if (selectedTab == 0) {
                if (snapshot.isFeeLocked) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        FeeLockedCard(dueAmount = snapshot.dueFee, onViewFeeLedger = onOpenFeeLedger)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                McqTestCard(
                                    test = test,
                                    attempt = attempt,
                                    onAction = { onOpenExam(test) }
                                )
                            }
                        }
                    }
                }
            } else {
                // Results & Scorecards tab
                val publishedAttemptCards = remember(snapshot.mcqTests, snapshot.examAttempts) {
                    snapshot.mcqTests.mapNotNull { test ->
                        val att = snapshot.examAttempts[test.id]
                        if (att != null && test.resultPublished) test to att else null
                    }
                }
                val publishedResults = remember(snapshot.results) {
                    snapshot.results.filter { it.published }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (publishedResults.isEmpty() && publishedAttemptCards.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.EmojiEvents,
                                title = s.tabResults,
                                subtitle = s.noResults
                            )
                        }
                    } else {
                        items(publishedResults, key = { it.id }) { res ->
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

                        // Published attempts that don't yet have a separate results node entry
                        val existingTestIds = publishedResults.map { it.testId }.toSet()
                        val extraAttempts = publishedAttemptCards.filter { it.first.id !in existingTestIds }
                        items(extraAttempts, key = { it.first.id }) { (test, attempt) ->
                            val pct = if (attempt.totalMarks > 0) (attempt.score / attempt.totalMarks) * 100.0 else 0.0
                            val synthetic = ExamResultEntry(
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
                            PublishedResultCard(
                                result = synthetic,
                                canReviewSolutions = test.questions.isNotEmpty(),
                                onReviewSolutions = { reviewPair = test to attempt }
                            )
                        }
                    }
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
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else ext.cardSurface,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else ext.textPrimary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun McqTestCard(
    test: McqTest,
    attempt: ExamAttempt?,
    onAction: () -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    val now = System.currentTimeMillis()
    val phase = when {
        test.startAt > 0L && now < test.startAt -> ExamPhase.UPCOMING
        test.endAt > 0L && now > test.endAt -> ExamPhase.ENDED
        else -> ExamPhase.LIVE
    }

    val (pillText, pillBg, pillFg) = when {
        attempt != null -> Triple(if (s.isHindi) "जमा किया गया" else "Submitted", ext.successSoft, ext.success)
        phase == ExamPhase.LIVE -> Triple("● LIVE", ext.dangerSoft, ext.danger)
        phase == ExamPhase.UPCOMING -> Triple(if (s.isHindi) "आगामी" else "Upcoming", ext.warningSoft, ext.warning)
        else -> Triple(if (s.isHindi) "समाप्त" else "Ended", ext.cardBorder, ext.textMuted)
    }

    YouNexCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(test.title, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(test.subject, ext.primarySoft, MaterialTheme.colorScheme.primary)
                    StatusPill("${test.durationMinutes} min", ext.secondarySoft, ext.secondaryAccent)
                }
            }
            StatusPill(pillText, pillBg, pillFg)
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "${test.questions.size} Qs • ${test.totalMarks.roundToInt()} Marks",
                style = MaterialTheme.typography.bodySmall,
                color = ext.textMuted
            )
            Text(
                text = "+${test.positiveMarks} / -${test.negativeMarks}",
                style = MaterialTheme.typography.bodySmall,
                color = ext.textMuted
            )
        }
        if (test.startAt > 0L) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Schedule: ${formatEpochShort(test.startAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = ext.textMuted
            )
        }

        Spacer(Modifier.height(12.dp))
        val ctaLabel = when {
            attempt != null && test.resultPublished -> if (s.isHindi) "स्कोरकार्ड देखें" else "View Scorecard"
            attempt != null -> if (s.isHindi) "सबमिशन रसीद देखें" else "View Submission Receipt"
            phase == ExamPhase.UPCOMING -> if (s.isHindi) "वेटिंग रूम खोलें" else "Enter Waiting Room"
            phase == ExamPhase.LIVE -> s.startExamBtn
            else -> if (s.isHindi) "परीक्षा समाप्त" else "Exam Ended"
        }

        Button(
            onClick = onAction,
            enabled = attempt != null || phase != ExamPhase.ENDED,
            modifier = Modifier.fillMaxWidth().height(46.dp).testTag("open_exam_${test.id}"),
            shape = RoundedCornerShape(12.dp)
        ) {
            val icon = when {
                attempt != null -> Icons.Rounded.ReceiptLong
                phase == ExamPhase.UPCOMING -> Icons.Rounded.Schedule
                else -> Icons.Rounded.PlayArrow
            }
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(ctaLabel, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun AccuracyRingChart(
    percentage: Float,
    ringColor: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalYouNexColors.current
    val track = ext.cardBorder
    Box(modifier = modifier.size(74.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 8.dp.toPx()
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
        Text(
            text = "${percentage.roundToInt()}%",
            style = MaterialTheme.typography.titleSmall,
            color = ext.textPrimary,
            fontWeight = FontWeight.ExtraBold
        )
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

    YouNexCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AccuracyRingChart(
                percentage = result.accuracy.toFloat(),
                ringColor = EmeraldSuccess
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(result.testTitle, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                Text(
                    text = "Score: ${"%.1f".format(result.score)} / ${result.totalMarks.roundToInt()} (${result.percentage.roundToInt()}%)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (result.rank > 0) {
                        StatusPill("Rank #${result.rank}", ext.secondarySoft, ext.secondaryAccent)
                    }
                    StatusPill("✓ ${result.correctCount}", ext.successSoft, ext.success)
                    StatusPill("✕ ${result.wrongCount}", ext.dangerSoft, ext.danger)
                }
            }
        }

        if (canReviewSolutions) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onReviewSolutions,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (s.isHindi) "प्रश्न-दर-प्रश्न हल देखें" else "Review Question-by-Question Solutions")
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
    val labels = listOf("A", "B", "C", "D")

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = if (s.isHindi) "विस्तृत हल समीक्षा" else "Solution Review — ${test.title}",
                style = MaterialTheme.typography.titleLarge,
                color = ext.textPrimary
            )
        }
        items(test.questions.indices.toList()) { idx ->
            val q = test.questions[idx]
            val chosen = attempt.answers[q.id]
            val isCorrect = chosen != null && chosen == q.correctIndex
            YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Q.${idx + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    val (lbl, bg, fg) = when {
                        chosen == null -> Triple("Skipped", ext.cardBorder, ext.textMuted)
                        isCorrect -> Triple("Correct", ext.successSoft, ext.success)
                        else -> Triple("Incorrect", ext.dangerSoft, ext.danger)
                    }
                    StatusPill(lbl, bg, fg)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (s.isHindi && q.questionTextHi.isNotBlank()) q.questionTextHi else q.questionText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                q.options.forEachIndexed { optIdx, optText ->
                    val isRightOpt = optIdx == q.correctIndex
                    val isChosenOpt = optIdx == chosen
                    val bg = when {
                        isRightOpt -> ext.successSoft
                        isChosenOpt && !isRightOpt -> ext.dangerSoft
                        else -> Color.Transparent
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = bg,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = "${labels.getOrElse(optIdx) { "${optIdx + 1}" }}. $optText",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textPrimary,
                            fontWeight = if (isRightOpt || isChosenOpt) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
                if (q.explanation.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Explanation: ${q.explanation}",
                        style = MaterialTheme.typography.bodySmall,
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
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(epochMs))
    }.getOrDefault("-")
}
