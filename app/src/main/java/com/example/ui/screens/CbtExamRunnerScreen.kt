package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.model.ExamPhase
import com.example.data.model.QuestionVisitState
import com.example.ui.components.StatusPill
import com.example.ui.components.YouNexCard
import com.example.ui.components.ZoomableImageDialog
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.AcademicViolet
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalYouNexColors
import com.example.viewmodel.CbtRunnerState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CbtExamRunnerScreen(
    state: CbtRunnerState,
    onAcceptInstructions: (Boolean) -> Unit,
    onStartRunner: () -> Unit,
    onSelectOption: (Int) -> Unit,
    onClearResponse: () -> Unit,
    onPreviousQuestion: () -> Unit,
    onMarkForReviewNext: () -> Unit,
    onSaveAndNext: () -> Unit,
    onJumpToQuestion: (Int) -> Unit,
    onSelectSection: (String) -> Unit,
    onToggleLanguage: () -> Unit,
    onRecordTabSwitch: () -> Unit,
    onSubmitExam: () -> Unit,
    onExit: () -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    val test = state.test

    var showPaletteSheet by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }
    var showSolutionReview by remember { mutableStateOf(false) }
    var zoomQuestionImageUrl by remember { mutableStateOf<String?>(null) }

    // Track background / tab switches during live CBT
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, state.isRunnerActive) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && state.isRunnerActive && state.submittedAttempt == null) {
                onRecordTabSwitch()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler {
        if (state.isRunnerActive && state.submittedAttempt == null) {
            showSubmitConfirm = true
        } else {
            onExit()
        }
    }

    if (test == null) {
        onExit()
        return
    }

    // 1. Submitted Receipt OR Published Scorecard
    val submitted = state.submittedAttempt
    if (submitted != null) {
        Scaffold(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background
        ) { inner ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onExit, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = test.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!test.resultPublished) {
                    YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 16.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(ext.successSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ReceiptLong,
                                    contentDescription = null,
                                    tint = ext.success,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = s.submissionReceiptTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            StatusPill(submitted.status, ext.successSoft, ext.success)
                            Text(
                                text = s.resultPendingNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textMuted,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(2.dp))
                            val answeredDisplay = maxOf(submitted.answers.size, submitted.correctCount + submitted.wrongCount)
                            ReceiptMetaRow(if (s.isHindi) "उत्तर दिए गए" else "Answered", "$answeredDisplay")
                            ReceiptMetaRow(if (s.isHindi) "लिया गया समय" else "Time Taken", formatHms(submitted.timeTakenSec))
                            ReceiptMetaRow(if (s.isHindi) "जमा समय" else "Submitted At", formatEpochShort(submitted.submittedAt))
                            ReceiptMetaRow(if (s.isHindi) "टैब स्विच" else "Tab Switches", "${submitted.tabSwitches}")
                        }
                    }
                } else {
                    val pct = if (submitted.totalMarks > 0) (submitted.score / submitted.totalMarks) * 100.0 else 0.0
                    YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 16.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AccuracyRingChart(
                                percentage = submitted.accuracy.toFloat(),
                                ringColor = EmeraldSuccess,
                                size = 68.dp,
                                label = if (s.isHindi) "सटीकता" else "Acc"
                            )
                            Text(
                                text = "${"%.1f".format(submitted.score)} / ${submitted.totalMarks.roundToInt()}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (s.isHindi) {
                                    "स्कोर ${pct.roundToInt()}% • सटीकता ${submitted.accuracy.roundToInt()}%"
                                } else {
                                    "Score ${pct.roundToInt()}% • Accuracy ${submitted.accuracy.roundToInt()}%"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.textMuted
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                StatusPill((if (s.isHindi) "सही: " else "Correct: ") + "${submitted.correctCount}", ext.successSoft, ext.success)
                                StatusPill((if (s.isHindi) "गलत: " else "Wrong: ") + "${submitted.wrongCount}", ext.dangerSoft, ext.danger)
                                StatusPill((if (s.isHindi) "छोड़े: " else "Skipped: ") + "${submitted.unattemptedCount}", ext.cardBorder, ext.textMuted)
                            }
                            if (test.questions.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { showSolutionReview = true },
                                    modifier = Modifier.fillMaxWidth().height(40.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(if (s.isHindi) "सभी प्रश्नों के हल देखें" else "Review Solutions", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth().height(44.dp).testTag("cbt_done_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(if (s.isHindi) "परीक्षा सूची पर वापस जाएं" else "Back to Exams")
                }
            }
        }

        if (showSolutionReview) {
            ModalBottomSheet(onDismissRequest = { showSolutionReview = false }, containerColor = ext.cardSurface) {
                SolutionReviewSheetContent(test = test, attempt = submitted)
            }
        }
        return
    }

    // 2. Waiting Room & Instructions Screen
    if (!state.isRunnerActive) {
        Scaffold(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background
        ) { inner ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onExit, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Text(s.waitingRoomTitle, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                }

                YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                    Text(test.title, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill("${test.durationMinutes} min", ext.primarySoft, MaterialTheme.colorScheme.primary)
                        StatusPill("${state.questions.size} Qs", ext.secondarySoft, ext.secondaryAccent)
                        StatusPill("+${test.positiveMarks} / -${test.negativeMarks}", ext.warningSoft, ext.warning)
                    }

                    if (state.phase == ExamPhase.UPCOMING) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.dangerSoft,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(s.startsIn, style = MaterialTheme.typography.labelMedium, color = ext.danger)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = formatHms(state.waitingCountdownSec),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = ext.danger,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = if (s.isHindi) "00:00:00 पर परीक्षा अपने आप शुरू हो जाएगी" else "CBT exam auto-launches at 00:00:00",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textMuted
                                )
                            }
                        }
                    }
                }

                if (state.questions.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.dangerSoft,
                        border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = ext.danger, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (s.isHindi) "इस टेस्ट में अभी कोई प्रश्न नहीं जोड़ा गया है। कृपया कोचिंग एडमिन से संपर्क करें।" else "No questions found in this test yet. Please contact your coaching admin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.danger
                            )
                        }
                    }
                }

                state.errorMessage?.let { err ->
                    CbtErrorBanner(message = err)
                }

                YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
                    Text(
                        text = if (s.isHindi) "महत्वपूर्ण निर्देश (SSC / TCS iON)" else "CBT Exam Instructions",
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.textPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    val instr = test.instructions.ifBlank {
                        "1. +${test.positiveMarks} marks for correct, -${test.negativeMarks} for wrong answer.\n" +
                            "2. Switching apps/tabs is monitored live.\n" +
                            "3. Test auto-submits at 00:00:00.\n" +
                            "4. Tap any question number at the top to jump directly."
                    }
                    Text(instr, style = MaterialTheme.typography.bodySmall, color = ext.textMuted)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onAcceptInstructions(!state.instructionsAccepted) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = state.instructionsAccepted,
                        onCheckedChange = onAcceptInstructions,
                        modifier = Modifier.testTag("cbt_accept_instructions")
                    )
                    Text(s.acceptInstructions, style = MaterialTheme.typography.bodySmall, color = ext.textPrimary)
                }

                Button(
                    onClick = onStartRunner,
                    enabled = state.phase == ExamPhase.LIVE && state.instructionsAccepted && state.questions.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(46.dp).testTag("cbt_start_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(s.startExamBtn, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        return
    }

    // 3. LIVE CBT RUNNER SCREEN (SSC / TCS iON STYLE — COMPACT & FAST)
    val currentQuestion = state.questions.getOrNull(state.currentQuestionIndex)
    val optionLabels = listOf("A", "B", "C", "D", "E")
    val stripListState = rememberLazyListState()

    LaunchedEffect(state.currentQuestionIndex) {
        if (state.currentQuestionIndex in state.questions.indices) {
            stripListState.animateScrollToItem((state.currentQuestionIndex - 2).coerceAtLeast(0))
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(
                color = ext.cardSurface,
                shadowElevation = 2.dp
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = test.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (state.liveSyncOk) ext.successSoft else ext.warningSoft,
                                    modifier = Modifier.testTag("cbt_live_monitor_badge")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(if (state.liveSyncOk) EmeraldSuccess else ext.warning)
                                        )
                                        Text(
                                            text = if (state.liveSyncOk) {
                                                if (s.isHindi) "लाइव" else "Live"
                                            } else {
                                                if (s.isHindi) "सिंक" else "Sync"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (state.liveSyncOk) ext.success else ext.warning,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (s.isHindi) {
                                    "प्र.${state.currentQuestionIndex + 1}/${state.questions.size} • उत्तर: ${state.selectedAnswers.size}" +
                                        if (state.tabSwitches > 0) " • स्विच: ${state.tabSwitches}" else ""
                                } else {
                                    "Q.${state.currentQuestionIndex + 1}/${state.questions.size} • Ans: ${state.selectedAnswers.size}" +
                                        if (state.tabSwitches > 0) " • Switches: ${state.tabSwitches}" else ""
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.tabSwitches > 0) ext.danger else ext.textMuted
                            )
                        }

                        // Compact EN/हिं Language Toggle
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ext.primarySoft,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onToggleLanguage)
                                .testTag("cbt_language_toggle")
                        ) {
                            Text(
                                text = if (s.isHindi) "हिं" else "EN",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Spacer(Modifier.width(6.dp))

                        // Red Countdown Timer Pill
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ext.dangerSoft,
                            border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, tint = ext.danger, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = formatHms(state.remainingSeconds),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.danger,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        Spacer(Modifier.width(4.dp))
                        IconButton(
                            onClick = { showPaletteSheet = true },
                            modifier = Modifier.size(36.dp).testTag("cbt_palette_toggle")
                        ) {
                            Icon(Icons.Rounded.GridView, contentDescription = s.questionPalette, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                    }

                    // Live Proctoring Warning Banner when tab/app switch occurs
                    if (state.tabSwitches > 0) {
                        val limitSuffix = if (test.maxTabSwitches > 0) " / ${test.maxTabSwitches}" else ""
                        Surface(
                            color = ext.dangerSoft,
                            modifier = Modifier.fillMaxWidth().testTag("cbt_proctor_warning_strip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = ext.danger,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (s.isHindi) {
                                        "लाइव मॉनिटरिंग चेतावनी: ऐप स्विच (${state.tabSwitches}$limitSuffix) एडमिन पैनल में दर्ज"
                                    } else {
                                        "Live Monitoring Alert: Tab switch (${state.tabSwitches}$limitSuffix) logged to Admin Panel"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.danger,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Section Tabs (shown if > 1 section)
                    if (state.sections.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.sections.forEach { sec ->
                                val selected = sec == state.currentSection
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder.copy(alpha = 0.45f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable { onSelectSection(sec) }
                                ) {
                                    Text(
                                        text = sec,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) Color.White else ext.textPrimary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 1-Tap Horizontal Question Number Strip
                    LazyRow(
                        state = stripListState,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(state.questions.size) { index ->
                            val q = state.questions[index]
                            val vState = state.visitStates[q.id] ?: QuestionVisitState.NOT_VISITED
                            val isCurrent = index == state.currentQuestionIndex
                            val bg = when (vState) {
                                QuestionVisitState.ANSWERED -> EmeraldSuccess
                                QuestionVisitState.NOT_ANSWERED -> CrimsonDanger
                                QuestionVisitState.NOT_VISITED -> Color(0xFF94A3B8)
                                QuestionVisitState.MARKED_FOR_REVIEW,
                                QuestionVisitState.ANSWERED_AND_MARKED -> AcademicViolet
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(bg)
                                    .border(
                                        width = if (isCurrent) 2.dp else 0.dp,
                                        color = if (isCurrent) ext.textPrimary else Color.Transparent,
                                        shape = RoundedCornerShape(7.dp)
                                    )
                                    .clickable { onJumpToQuestion(index) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                if (vState == QuestionVisitState.ANSWERED_AND_MARKED) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(2.dp)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(EmeraldSuccess)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = ext.cardSurface,
                border = BorderStroke(1.dp, ext.cardBorder),
                shadowElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPreviousQuestion,
                            enabled = state.currentQuestionIndex > 0,
                            modifier = Modifier.height(38.dp).testTag("cbt_prev_button"),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous", modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(
                            onClick = onClearResponse,
                            modifier = Modifier.weight(0.75f).height(38.dp).testTag("cbt_clear_button"),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Text(s.clearBtn, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onMarkForReviewNext,
                            modifier = Modifier.weight(1.05f).height(38.dp).testTag("cbt_mark_review_button"),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, AcademicViolet),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Text(s.markReviewNextBtn, style = MaterialTheme.typography.labelSmall, color = AcademicViolet, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = onSaveAndNext,
                            modifier = Modifier.weight(1.05f).height(38.dp).testTag("cbt_save_next_button"),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Text(
                                text = if (state.currentQuestionIndex == state.questions.lastIndex) (if (s.isHindi) "सेव करें" else "Save") else s.saveNextBtn,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    }
                    Button(
                        onClick = { showSubmitConfirm = true },
                        enabled = !state.isSubmitting,
                        modifier = Modifier.fillMaxWidth().height(40.dp).testTag("cbt_submit_button"),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        if (state.isSubmitting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Text(s.submitTestBtn, style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (currentQuestion != null) {
            val selectedOpt = state.selectedAnswers[currentQuestion.id]
            val qText = if (s.isHindi && currentQuestion.questionTextHi.isNotBlank()) {
                currentQuestion.questionTextHi
            } else {
                currentQuestion.questionText
            }
            val opts = if (s.isHindi && currentQuestion.optionsHi.size == currentQuestion.options.size) {
                currentQuestion.optionsHi
            } else {
                currentQuestion.options
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.errorMessage?.let { err ->
                    CbtErrorBanner(
                        message = err,
                        onRetry = onSubmitExam
                    )
                }

                YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (s.isHindi) {
                                "प्रश्न ${state.currentQuestionIndex + 1} / ${state.questions.size}"
                            } else {
                                "Question ${state.currentQuestionIndex + 1} of ${state.questions.size}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        StatusPill(
                            text = "+${currentQuestion.marks} / -${currentQuestion.negativeMarks}",
                            containerColor = ext.successSoft,
                            contentColor = ext.success
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = qText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    if (currentQuestion.imageUrl.startsWith("http")) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { zoomQuestionImageUrl = currentQuestion.imageUrl }
                                .testTag("cbt_question_image")
                        ) {
                            AsyncImage(
                                model = currentQuestion.imageUrl,
                                contentDescription = "Question figure",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(Icons.Rounded.ZoomIn, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                    Text(
                                        text = if (s.isHindi) "ज़ूम करें" else "Tap to zoom",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact A/B/C/D Option Rows
                opts.forEachIndexed { optIdx, optLabelText ->
                    val isSelected = selectedOpt == optIdx
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectOption(optIdx) }
                            .testTag("cbt_option_$optIdx"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) ext.primarySoft else ext.cardSurface,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else ext.cardBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else ext.cardBorder,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = optionLabels.getOrElse(optIdx) { "${optIdx + 1}" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) Color.White else ext.textPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = optLabelText,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textPrimary,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    // 5-Color SSC Question Palette Bottom Sheet
    if (showPaletteSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPaletteSheet = false },
            containerColor = ext.cardSurface
        ) {
            val counts = remember(state.visitStates, state.questions) {
                QuestionVisitState.entries.associateWith { st ->
                    state.questions.count { (state.visitStates[it.id] ?: QuestionVisitState.NOT_VISITED) == st }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(s.questionPalette, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PaletteLegendItem((if (s.isHindi) "उत्तर दिया" else "Answered") + " (${counts[QuestionVisitState.ANSWERED] ?: 0})", EmeraldSuccess)
                    PaletteLegendItem((if (s.isHindi) "अनुत्तरित" else "Not Answered") + " (${counts[QuestionVisitState.NOT_ANSWERED] ?: 0})", CrimsonDanger)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PaletteLegendItem((if (s.isHindi) "नहीं देखा" else "Not Visited") + " (${counts[QuestionVisitState.NOT_VISITED] ?: 0})", Color(0xFF94A3B8))
                    PaletteLegendItem((if (s.isHindi) "समीक्षा" else "Marked") + " (${counts[QuestionVisitState.MARKED_FOR_REVIEW] ?: 0})", AcademicViolet)
                }
                PaletteLegendItem(
                    (if (s.isHindi) "उत्तर सहित समीक्षा" else "Answered & Marked") + " (${counts[QuestionVisitState.ANSWERED_AND_MARKED] ?: 0})",
                    AcademicViolet,
                    hasGreenDot = true
                )

                LazyVerticalGrid(
                    columns = GridCells.Fixed(6),
                    modifier = Modifier.fillMaxWidth().height(230.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.questions.size) { index ->
                        val q = state.questions[index]
                        val vState = state.visitStates[q.id] ?: QuestionVisitState.NOT_VISITED
                        val isCurrent = index == state.currentQuestionIndex
                        val bg = when (vState) {
                            QuestionVisitState.ANSWERED -> EmeraldSuccess
                            QuestionVisitState.NOT_ANSWERED -> CrimsonDanger
                            QuestionVisitState.NOT_VISITED -> Color(0xFF94A3B8)
                            QuestionVisitState.MARKED_FOR_REVIEW,
                            QuestionVisitState.ANSWERED_AND_MARKED -> AcademicViolet
                        }

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(bg)
                                .border(
                                    width = if (isCurrent) 2.5.dp else 0.dp,
                                    color = if (isCurrent) ext.textPrimary else Color.Transparent,
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .clickable {
                                    onJumpToQuestion(index)
                                    showPaletteSheet = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            if (vState == QuestionVisitState.ANSWERED_AND_MARKED) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(3.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(EmeraldSuccess)
                                        .border(1.dp, Color.White, CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSubmitConfirm) {
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ext.warning) },
            title = { Text(if (s.isHindi) "परीक्षा सबमिट करें?" else "Submit CBT Test?") },
            text = {
                Text(
                    if (s.isHindi) {
                        "उत्तर दिए: ${state.selectedAnswers.size} / ${state.questions.size}\n" +
                            "अनुत्तरित: ${state.questions.size - state.selectedAnswers.size}\n\n" +
                            "सबमिट करने के बाद उत्तर बदले नहीं जा सकेंगे।"
                    } else {
                        "Answered: ${state.selectedAnswers.size} / ${state.questions.size}\n" +
                            "Unattempted: ${state.questions.size - state.selectedAnswers.size}\n\n" +
                            "Once submitted, you cannot change your answers."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitConfirm = false
                        onSubmitExam()
                    }
                ) {
                    Text(s.submitTestBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) {
                    Text(if (s.isHindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }

    zoomQuestionImageUrl?.let { imgUrl ->
        ZoomableImageDialog(
            imageUrl = imgUrl,
            title = if (s.isHindi) "प्रश्न आकृति ${state.currentQuestionIndex + 1}" else "Question ${state.currentQuestionIndex + 1} Figure",
            onDismiss = { zoomQuestionImageUrl = null }
        )
    }
}

@Composable
private fun CbtErrorBanner(
    message: String,
    onRetry: (() -> Unit)? = null
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ext.dangerSoft,
        border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = ext.danger, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = ext.danger, modifier = Modifier.weight(1f))
            if (onRetry != null) {
                TextButton(onClick = onRetry, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text(
                        text = if (s.isHindi) "पुनः प्रयास" else "Retry",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.danger,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PaletteLegendItem(label: String, color: Color, hasGreenDot: Boolean = false) {
    val ext = LocalYouNexColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        ) {
            if (hasGreenDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(EmeraldSuccess)
                )
            }
        }
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = ext.textPrimary)
    }
}

@Composable
private fun ReceiptMetaRow(label: String, value: String) {
    val ext = LocalYouNexColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = ext.textMuted)
        Text(value, style = MaterialTheme.typography.labelMedium, color = ext.textPrimary, fontWeight = FontWeight.SemiBold)
    }
}

fun formatHms(totalSec: Long): String {
    val safe = totalSec.coerceAtLeast(0L)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return "%02d:%02d:%02d".format(h, m, s)
}
