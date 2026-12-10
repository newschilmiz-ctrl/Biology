package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ExamResultEntry
import com.example.data.model.McqQuestion
import com.example.data.model.StudentPortalSnapshot
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.YouNexCard
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalYouNexColors
import com.example.ui.theme.RoyalBlue
import kotlin.math.roundToInt

data class MistakeEntry(
    val key: String,
    val testTitle: String,
    val subject: String,
    val questionIndex: Int,
    val question: McqQuestion,
    val chosenIndex: Int?, // null = skipped, non-null = wrong
    val submittedAt: Long
)

data class SubjectPerformanceStat(
    val subject: String,
    val avgPercent: Int,
    val testCount: Int
)

fun buildMistakeEntries(snapshot: StudentPortalSnapshot): List<MistakeEntry> {
    val list = mutableListOf<MistakeEntry>()
    snapshot.mcqTests.forEach { test ->
        val att = snapshot.examAttempts[test.id] ?: return@forEach
        if (!test.resultPublished) return@forEach
        test.questions.forEachIndexed { idx, q ->
            if (q.correctIndex < 0) return@forEachIndexed
            val chosen = att.answers[q.originalIndex.toString()] ?: att.answers[q.id]
            if (chosen == null || chosen != q.correctIndex) {
                list.add(
                    MistakeEntry(
                        key = "${test.id}_${q.id}_$idx",
                        testTitle = test.title,
                        subject = test.subject.ifBlank { q.section.ifBlank { "General" } },
                        questionIndex = idx + 1,
                        question = q,
                        chosenIndex = chosen,
                        submittedAt = att.submittedAt
                    )
                )
            }
        }
    }
    return list.sortedByDescending { it.submittedAt }
}

@Composable
fun PerformanceAnalyticsCard(
    results: List<ExamResultEntry>,
    snapshot: StudentPortalSnapshot
) {
    if (results.isEmpty()) return
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current

    val avgScorePct = remember(results) {
        results.map { it.percentage }.average().roundToInt().coerceIn(0, 100)
    }
    val avgAccuracyPct = remember(results) {
        results.map { it.accuracy }.average().roundToInt().coerceIn(0, 100)
    }
    val bestPct = remember(results) {
        (results.maxOfOrNull { it.percentage } ?: 0.0).roundToInt().coerceIn(0, 100)
    }

    // Score trend points (oldest -> newest, up to 6)
    val trendPoints = remember(results) {
        results.take(6).reversed().map { entry ->
            val shortLabel = entry.testTitle.trim().take(8)
            shortLabel to entry.percentage.toFloat().coerceIn(0f, 100f)
        }
    }

    // Subject-wise accuracy / score breakdown
    val subjectStats = remember(results, snapshot.mcqTests) {
        val testSubjectById = snapshot.mcqTests.associate { it.id to it.subject }
        results.groupBy { entry ->
            testSubjectById[entry.testId]?.ifBlank { "General" } ?: "General"
        }.map { (subj, group) ->
            SubjectPerformanceStat(
                subject = subj,
                avgPercent = group.map { it.percentage }.average().roundToInt().coerceIn(0, 100),
                testCount = group.size
            )
        }.sortedByDescending { it.avgPercent }
    }

    YouNexCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("results_analytics_card"),
        contentPadding = 11.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ext.primarySoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (s.isHindi) "प्रदर्शन विश्लेषण" else "Performance Analytics",
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            StatusPill(
                text = if (s.isHindi) "${results.size} टेस्ट" else "${results.size} Tests",
                containerColor = ext.secondarySoft,
                contentColor = ext.secondaryAccent
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MiniAnalyticBox(
                label = if (s.isHindi) "औसत स्कोर" else "Avg Score",
                value = "$avgScorePct%",
                accent = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            MiniAnalyticBox(
                label = if (s.isHindi) "सटीकता" else "Accuracy",
                value = "$avgAccuracyPct%",
                accent = EmeraldSuccess,
                modifier = Modifier.weight(1f)
            )
            MiniAnalyticBox(
                label = if (s.isHindi) "सर्वश्रेष्ठ" else "Best",
                value = "$bestPct%",
                accent = ext.secondaryAccent,
                modifier = Modifier.weight(1f)
            )
        }

        // Native Compose Canvas Score Trend Graph
        if (trendPoints.size >= 2) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (s.isHindi) "स्कोर ट्रेंड (%)" else "Score Trend (%)",
                style = MaterialTheme.typography.labelSmall,
                color = ext.textMuted,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            ScoreTrendLineCanvas(
                points = trendPoints,
                lineColor = RoyalBlue,
                gridColor = ext.cardBorder
            )
        }

        // Subject-Wise Performance Bars
        if (subjectStats.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (s.isHindi) "विषय-वार प्रदर्शन" else "Subject-Wise Breakdown",
                style = MaterialTheme.typography.labelSmall,
                color = ext.textMuted,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                subjectStats.forEach { stat ->
                    val (barColor, tagText, tagBg) = when {
                        stat.avgPercent >= 75 -> Triple(
                            EmeraldSuccess,
                            if (s.isHindi) "मज़बूत" else "Strong",
                            ext.successSoft
                        )
                        stat.avgPercent >= 50 -> Triple(
                            AmberWarning,
                            if (s.isHindi) "ठीक" else "Average",
                            ext.warningSoft
                        )
                        else -> Triple(
                            CrimsonDanger,
                            if (s.isHindi) "सुधार करें" else "Focus",
                            ext.dangerSoft
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stat.subject,
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${stat.avgPercent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = barColor,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                StatusPill(tagText, tagBg, barColor)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(ext.cardBorder)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((stat.avgPercent / 100f).coerceIn(0.05f, 1f))
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(barColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniAnalyticBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalYouNexColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(9.dp),
        color = if (ext.isDark) Color(0xFF0F172A) else Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = ext.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ScoreTrendLineCanvas(
    points: List<Pair<String, Float>>,
    lineColor: Color,
    gridColor: Color
) {
    val ext = LocalYouNexColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f || points.size < 2) return@Canvas

            // Draw 3 subtle horizontal gridlines (0%, 50%, 100%)
            listOf(0f, 0.5f, 1f).forEach { frac ->
                val y = h * (1f - frac)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val stepX = w / (points.size - 1).coerceAtLeast(1)
            val coords = points.mapIndexed { idx, (_, pct) ->
                val x = idx * stepX
                val y = h - ((pct.coerceIn(0f, 100f) / 100f) * h)
                Offset(x, y)
            }

            // Soft area fill under line
            val fillPath = Path().apply {
                moveTo(coords.first().x, h)
                coords.forEach { pt -> lineTo(pt.x, pt.y) }
                lineTo(coords.last().x, h)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.25f), Color.Transparent),
                    startY = 0f,
                    endY = h
                )
            )

            // Trend line
            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 1 until coords.size) {
                    lineTo(coords[i].x, coords[i].y)
                }
            }
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Data point dots
            coords.forEach { pt ->
                drawCircle(color = Color.White, radius = 4.5.dp.toPx(), center = pt)
                drawCircle(color = lineColor, radius = 3.dp.toPx(), center = pt)
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEach { (label, pct) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${pct.roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = lineColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                        color = ext.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun MistakeNotebookSection(
    mistakes: List<MistakeEntry>
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current

    var typeFilter by remember { mutableStateOf("ALL") } // ALL, WRONG, SKIPPED
    var subjectFilter by remember { mutableStateOf("") }

    val subjects = remember(mistakes) {
        mistakes.map { it.subject }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val wrongCount = remember(mistakes) { mistakes.count { it.chosenIndex != null } }
    val skippedCount = remember(mistakes) { mistakes.count { it.chosenIndex == null } }

    val filtered = remember(mistakes, typeFilter, subjectFilter) {
        mistakes.filter { item ->
            val matchType = when (typeFilter) {
                "WRONG" -> item.chosenIndex != null
                "SKIPPED" -> item.chosenIndex == null
                else -> true
            }
            val matchSub = subjectFilter.isBlank() || item.subject.equals(subjectFilter, ignoreCase = true)
            matchType && matchSub
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (mistakes.isNotEmpty()) {
            // Compact filter strip: All / Wrong / Skipped + Subjects
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MistakeFilterChip(
                        label = if (s.isHindi) "सभी (${mistakes.size})" else "All (${mistakes.size})",
                        selected = typeFilter == "ALL",
                        activeColor = MaterialTheme.colorScheme.primary,
                        onClick = { typeFilter = "ALL" }
                    )
                    MistakeFilterChip(
                        label = if (s.isHindi) "गलत ($wrongCount)" else "Wrong ($wrongCount)",
                        selected = typeFilter == "WRONG",
                        activeColor = ext.danger,
                        onClick = { typeFilter = "WRONG" }
                    )
                    MistakeFilterChip(
                        label = if (s.isHindi) "छोड़े ($skippedCount)" else "Skipped ($skippedCount)",
                        selected = typeFilter == "SKIPPED",
                        activeColor = ext.warning,
                        onClick = { typeFilter = "SKIPPED" }
                    )
                    subjects.forEach { subj ->
                        MistakeFilterChip(
                            label = subj,
                            selected = subjectFilter == subj,
                            activeColor = ext.secondaryAccent,
                            onClick = { subjectFilter = if (subjectFilter == subj) "" else subj }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.CheckCircle,
                    title = if (s.isHindi) "मिस्टेक नोटबुक" else "Mistake Notebook",
                    subtitle = if (mistakes.isEmpty()) {
                        if (s.isHindi) "प्रकाशित CBT टेस्ट में गलत या छोड़े गए प्रश्न अपने आप यहाँ सेव होंगे।"
                        else "Wrong and skipped questions from published CBT tests automatically appear here for revision."
                    } else {
                        if (s.isHindi) "इस फ़िल्टर में कोई प्रश्न नहीं मिला।"
                        else "No mistakes match this filter."
                    }
                )
            }
        } else {
            items(filtered, key = { it.key }) { item ->
                MistakeQuestionCard(entry = item)
            }
        }
        item { Spacer(Modifier.height(6.dp)) }
    }
}

@Composable
private fun MistakeFilterChip(
    label: String,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    val ext = LocalYouNexColors.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) activeColor else ext.cardSurface,
        border = BorderStroke(1.dp, if (selected) activeColor else ext.cardBorder),
        modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) Color.White else ext.textPrimary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MistakeQuestionCard(entry: MistakeEntry) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    var revealAnswer by remember(entry.key) { mutableStateOf(false) }

    val q = entry.question
    val labels = listOf("A", "B", "C", "D")
    val displayOptions = if (s.isHindi && q.optionsHi.size == q.options.size) q.optionsHi else q.options
    val questionBody = if (s.isHindi && q.questionTextHi.isNotBlank()) q.questionTextHi else q.questionText
    val isWrong = entry.chosenIndex != null

    YouNexCard(
        modifier = Modifier.fillMaxWidth().testTag("mistake_card_${entry.key}"),
        contentPadding = 10.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                StatusPill(entry.subject, ext.primarySoft, MaterialTheme.colorScheme.primary)
                Text(
                    text = "${entry.testTitle} • Q.${entry.questionIndex}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(6.dp))
            StatusPill(
                text = if (isWrong) (if (s.isHindi) "गलत" else "Wrong") else (if (s.isHindi) "छोड़ा" else "Skipped"),
                containerColor = if (isWrong) ext.dangerSoft else ext.warningSoft,
                contentColor = if (isWrong) ext.danger else ext.warning
            )
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = questionBody,
            style = MaterialTheme.typography.bodySmall,
            color = ext.textPrimary,
            fontWeight = FontWeight.Medium
        )

        if (isWrong && entry.chosenIndex != null) {
            val chosenText = displayOptions.getOrNull(entry.chosenIndex).orEmpty()
            val chosenLbl = labels.getOrElse(entry.chosenIndex) { "${entry.chosenIndex + 1}" }
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = ext.dangerSoft,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = ext.danger, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = (if (s.isHindi) "आपका उत्तर: " else "Your Answer: ") + "$chosenLbl. $chosenText",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.danger,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(Modifier.height(7.dp))
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (revealAnswer) ext.successSoft else ext.primarySoft,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { revealAnswer = !revealAnswer }
                .testTag("reveal_mistake_${entry.key}")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (revealAnswer) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = null,
                    tint = if (revealAnswer) ext.success else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (revealAnswer) {
                        if (s.isHindi) "सही उत्तर छिपाएं" else "Hide Answer & Explanation"
                    } else {
                        if (s.isHindi) "सही उत्तर और व्याख्या देखें" else "Reveal Correct Answer & Explanation"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (revealAnswer) ext.success else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        AnimatedVisibility(visible = revealAnswer) {
            val rightText = displayOptions.getOrNull(q.correctIndex).orEmpty()
            val rightLbl = labels.getOrElse(q.correctIndex) { "${q.correctIndex + 1}" }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = ext.successSoft,
                    border = BorderStroke(1.dp, ext.success.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ext.success, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = (if (s.isHindi) "सही उत्तर: " else "Correct: ") + "$rightLbl. $rightText",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.success,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (q.explanation.isNotBlank()) {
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
