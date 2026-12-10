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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
    onMarkForReviewNext: () -> Unit,
    onSaveAndNext: () -> Unit,
    onJumpToQuestion: (Int) -> Unit,
    onSelectSection: (String) -> Unit,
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
            containerColor = MaterialTheme.colorScheme.background
        ) { inner ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onExit) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Text(test.title, style = MaterialTheme.typography.titleLarge, color = ext.textPrimary)
                }

                if (!test.resultPublished) {
                    // Submission Receipt (Result hidden until published)
                    YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 24.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(ext.successSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.ReceiptLong,
                                    contentDescription = null,
                                    tint = ext.success,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            Text(
                                text = s.submissionReceiptTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                color = ext.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            StatusPill(submitted.status, ext.successSoft, ext.success)
                            Text(
                                text = s.resultPendingNote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textMuted,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            ReceiptMetaRow("Answered", "${submitted.answers.size}")
                            ReceiptMetaRow("Time Taken", formatHms(submitted.timeTakenSec))
                            ReceiptMetaRow("Submitted At", formatEpochShort(submitted.submittedAt))
                            ReceiptMetaRow("Proctor Tab Switches", "${submitted.tabSwitches}")
                        }
                    }
                } else {
                    // Published Scorecard
                    val pct = if (submitted.totalMarks > 0) (submitted.score / submitted.totalMarks) * 100.0 else 0.0
                    YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 22.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AccuracyRingChart(percentage = submitted.accuracy.toFloat(), ringColor = EmeraldSuccess)
                            Text(
                                text = "${"%.1f".format(submitted.score)} / ${submitted.totalMarks.roundToInt()}",
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Score ${pct.roundToInt()}% • Accuracy ${submitted.accuracy.roundToInt()}%",
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.textMuted
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                StatusPill("Correct: ${submitted.correctCount}", ext.successSoft, ext.success)
                                StatusPill("Wrong: ${submitted.wrongCount}", ext.dangerSoft, ext.danger)
                                StatusPill("Skipped: ${submitted.unattemptedCount}", ext.cardBorder, ext.textMuted)
                            }
                            if (test.questions.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { showSolutionReview = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(if (s.isHindi) "सभी प्रश्नों के हल देखें" else "Review Question-by-Question Solutions")
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("cbt_done_button"),
                    shape = RoundedCornerShape(12.dp)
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
            containerColor = MaterialTheme.colorScheme.background
        ) { inner ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onExit) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Text(s.waitingRoomTitle, style = MaterialTheme.typography.titleLarge, color = ext.textPrimary)
                }

                YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 20.dp) {
                    Text(test.title, style = MaterialTheme.typography.headlineSmall, color = ext.textPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill("${test.durationMinutes} min", ext.primarySoft, MaterialTheme.colorScheme.primary)
                        StatusPill("${state.questions.size} Questions", ext.secondarySoft, ext.secondaryAccent)
                        StatusPill("+${test.positiveMarks} / -${test.negativeMarks}", ext.warningSoft, ext.warning)
                    }

                    if (state.phase == ExamPhase.UPCOMING) {
                        Spacer(Modifier.height(20.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ext.dangerSoft,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(s.startsIn, style = MaterialTheme.typography.labelLarge, color = ext.danger)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = formatHms(state.waitingCountdownSec),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = ext.danger,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = if (s.isHindi) "00:00:00 पर परीक्षा अपने आप शुरू हो जाएगी" else "CBT exam auto-launches at 00:00:00",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textMuted
                                )
                            }
                        }
                    }
                }

                YouNexCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (s.isHindi) "महत्वपूर्ण निर्देश (SSC / TCS iON)" else "CBT Exam Instructions",
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    val instr = test.instructions.ifBlank {
                        "1. Each question carries +${test.positiveMarks} marks and -${test.negativeMarks} negative marking.\n" +
                            "2. Switching apps/tabs is monitored live and recorded.\n" +
                            "3. The test auto-submits when the countdown reaches 00:00:00.\n" +
                            "4. Use the 5-color Question Palette to jump between questions anytime."
                    }
                    Text(instr, style = MaterialTheme.typography.bodyMedium, color = ext.textMuted)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onAcceptInstructions(!state.instructionsAccepted) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = state.instructionsAccepted,
                        onCheckedChange = onAcceptInstructions,
                        modifier = Modifier.testTag("cbt_accept_instructions")
                    )
                    Text(s.acceptInstructions, style = MaterialTheme.typography.bodyMedium, color = ext.textPrimary)
                }

                Button(
                    onClick = onStartRunner,
                    enabled = state.phase == ExamPhase.LIVE && state.instructionsAccepted && state.questions.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("cbt_start_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(s.startExamBtn, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        return
    }

    // 3. LIVE CBT RUNNER SCREEN (SSC / TCS iON STYLE)
    val currentQuestion = state.questions.getOrNull(state.currentQuestionIndex)
    val optionLabels = listOf("A", "B", "C", "D", "E")

    Scaffold(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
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
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = test.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (state.tabSwitches > 0) {
                                Text(
                                    text = "Tab switches: ${state.tabSwitches}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.danger
                                )
                            }
                        }

                        // Red Countdown Timer Pill
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ext.dangerSoft,
                            border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, tint = ext.danger, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = formatHms(state.remainingSeconds),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.danger,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = { showPaletteSheet = true },
                            modifier = Modifier.testTag("cbt_palette_toggle")
                        ) {
                            Icon(Icons.Rounded.GridView, contentDescription = s.questionPalette, tint = MaterialTheme.colorScheme.primary)
                        }
                    }

                    // Horizontal Section Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.sections.forEach { sec ->
                            val selected = sec == state.currentSection
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectSection(sec) }
                            ) {
                                Text(
                                    text = sec,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) Color.White else ext.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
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
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onClearResponse,
                            modifier = Modifier.weight(0.85f).height(46.dp).testTag("cbt_clear_button"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Text(s.clearBtn, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onMarkForReviewNext,
                            modifier = Modifier.weight(1.15f).height(46.dp).testTag("cbt_mark_review_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, AcademicViolet),
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Text(s.markReviewNextBtn, style = MaterialTheme.typography.labelMedium, color = AcademicViolet)
                        }
                        Button(
                            onClick = onSaveAndNext,
                            modifier = Modifier.weight(1.15f).height(46.dp).testTag("cbt_save_next_button"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Text(s.saveNextBtn, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Button(
                        onClick = { showSubmitConfirm = true },
                        enabled = !state.isSubmitting,
                        modifier = Modifier.fillMaxWidth().height(46.dp).testTag("cbt_submit_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess)
                    ) {
                        if (state.isSubmitting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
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
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                YouNexCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Question ${state.currentQuestionIndex + 1} of ${state.questions.size}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        StatusPill(
                            text = "+${currentQuestion.marks} / -${currentQuestion.negativeMarks}",
                            containerColor = ext.successSoft,
                            contentColor = ext.success
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = qText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = ext.textPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    if (currentQuestion.imageUrl.startsWith("http")) {
                        Spacer(Modifier.height(12.dp))
                        AsyncImage(
                            model = currentQuestion.imageUrl,
                            contentDescription = "Question figure",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                }

                // Crisp A/B/C/D Radio Option Cards
                opts.forEachIndexed { optIdx, optLabelText ->
                    val isSelected = selectedOpt == optIdx
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectOption(optIdx) }
                            .testTag("cbt_option_$optIdx"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) ext.primarySoft else ext.cardSurface,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else ext.cardBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { onSelectOption(optIdx) }
                            )
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else ext.cardBorder,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = optionLabels.getOrElse(optIdx) { "${optIdx + 1}" },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) Color.White else ext.textPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = optLabelText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textPrimary,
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
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(s.questionPalette, style = MaterialTheme.typography.titleLarge, color = ext.textPrimary)

                // Legend
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PaletteLegendItem("Answered (${counts[QuestionVisitState.ANSWERED] ?: 0})", EmeraldSuccess)
                    PaletteLegendItem("Not Answered (${counts[QuestionVisitState.NOT_ANSWERED] ?: 0})", CrimsonDanger)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PaletteLegendItem("Not Visited (${counts[QuestionVisitState.NOT_VISITED] ?: 0})", Color(0xFF94A3B8))
                    PaletteLegendItem("Marked (${counts[QuestionVisitState.MARKED_FOR_REVIEW] ?: 0})", AcademicViolet)
                }
                PaletteLegendItem(
                    "Answered & Marked (${counts[QuestionVisitState.ANSWERED_AND_MARKED] ?: 0})",
                    AcademicViolet,
                    hasGreenDot = true
                )

                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(bg)
                                .border(
                                    width = if (isCurrent) 3.dp else 0.dp,
                                    color = if (isCurrent) ext.textPrimary else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    onJumpToQuestion(index)
                                    showPaletteSheet = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            if (vState == QuestionVisitState.ANSWERED_AND_MARKED) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(10.dp)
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
                    "Answered: ${state.selectedAnswers.size} / ${state.questions.size}\n" +
                        "Unattempted: ${state.questions.size - state.selectedAnswers.size}\n\n" +
                        if (s.isHindi) "सबमिट करने के बाद उत्तर बदले नहीं जा सकेंगे।"
                        else "Once submitted, you cannot change your answers."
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
}

@Composable
private fun PaletteLegendItem(label: String, color: Color, hasGreenDot: Boolean = false) {
    val ext = LocalYouNexColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        ) {
            if (hasGreenDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(EmeraldSuccess)
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = ext.textPrimary)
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
        Text(value, style = MaterialTheme.typography.labelLarge, color = ext.textPrimary)
    }
}

fun formatHms(totalSec: Long): String {
    val safe = totalSec.coerceAtLeast(0L)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return "%02d:%02d:%02d".format(h, m, s)
}
