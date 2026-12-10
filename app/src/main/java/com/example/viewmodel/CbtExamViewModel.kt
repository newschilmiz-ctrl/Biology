package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.model.ExamAttempt
import com.example.data.model.ExamPhase
import com.example.data.model.McqQuestion
import com.example.data.model.McqTest
import com.example.data.model.QuestionVisitState
import com.example.data.repository.StudentDataRepository
import com.example.data.security.CryptoUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Sanitized question exposed to the live CBT UI with answer key stripped.
 */
data class CbtDisplayQuestion(
    val id: String,
    val originalIndex: Int = 0,
    val section: String,
    val questionText: String,
    val questionTextHi: String,
    val imageUrl: String,
    val options: List<String>,
    val optionsHi: List<String>,
    val marks: Double,
    val negativeMarks: Double
)

data class CbtRunnerState(
    val test: McqTest? = null,
    val phase: ExamPhase = ExamPhase.ENDED,
    val waitingCountdownSec: Long = 0L,
    val instructionsAccepted: Boolean = false,
    val isRunnerActive: Boolean = false,
    val questions: List<CbtDisplayQuestion> = emptyList(),
    val sections: List<String> = emptyList(),
    val currentSection: String = "",
    val currentQuestionIndex: Int = 0,
    val selectedAnswers: Map<String, Int> = emptyMap(),
    val visitStates: Map<String, QuestionVisitState> = emptyMap(),
    val remainingSeconds: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val tabSwitches: Int = 0,
    val startedAtMs: Long = 0L,
    val liveSyncOk: Boolean = false,
    val lastMonitoringSyncMs: Long = 0L,
    val isSubmitting: Boolean = false,
    val submittedAttempt: ExamAttempt? = null,
    val errorMessage: String? = null
)

class CbtExamViewModel(
    private val dataRepository: StudentDataRepository
) : ViewModel() {

    private val _state = MutableStateFlow(CbtRunnerState())
    val state: StateFlow<CbtRunnerState> = _state.asStateFlow()

    // Private answer key cache kept out of UI state while exam is live
    private var answerKeyByQuestionId: Map<String, McqQuestion> = emptyMap()
    private var countdownJob: Job? = null
    private var heartbeatJob: Job? = null
    private var liveSyncDebounceJob: Job? = null
    private var currentStudentId: String = ""

    fun computeExamPhase(test: McqTest, nowMs: Long = System.currentTimeMillis()): ExamPhase {
        return when {
            test.startAt > 0L && nowMs < test.startAt -> ExamPhase.UPCOMING
            test.endAt > 0L && nowMs > test.endAt -> ExamPhase.ENDED
            else -> ExamPhase.LIVE
        }
    }

    fun openExam(test: McqTest, studentId: String) {
        stopTimers()
        currentStudentId = studentId
        val now = System.currentTimeMillis()
        val phase = computeExamPhase(test, now)
        val existingAttempt = dataRepository.portalState.value.examAttempts[test.id]

        if (existingAttempt != null) {
            _state.value = CbtRunnerState(
                test = test,
                phase = phase,
                submittedAttempt = existingAttempt
            )
            return
        }

        val orderedQuestions = if (test.shuffleQuestions && test.questions.size > 1) {
            CryptoUtils.seededShuffle(test.questions, "${test.id}|$studentId")
        } else {
            test.questions
        }

        answerKeyByQuestionId = orderedQuestions.associateBy { it.id }

        // Strip answer keys before displaying in CBT runner
        val displayQuestions = orderedQuestions.map { q ->
            CbtDisplayQuestion(
                id = q.id,
                originalIndex = q.originalIndex,
                section = q.section.ifBlank { "General" },
                questionText = q.questionText,
                questionTextHi = q.questionTextHi,
                imageUrl = q.imageUrl,
                options = q.options,
                optionsHi = q.optionsHi,
                marks = q.marks,
                negativeMarks = q.negativeMarks
            )
        }
        val sections = displayQuestions.map { it.section }.distinct().ifEmpty { listOf("General") }
        val initialVisitStates = displayQuestions.associate { it.id to QuestionVisitState.NOT_VISITED }

        val waitingSec = if (phase == ExamPhase.UPCOMING && test.startAt > now) {
            ((test.startAt - now) / 1000L).coerceAtLeast(0L)
        } else 0L

        _state.value = CbtRunnerState(
            test = test,
            phase = phase,
            waitingCountdownSec = waitingSec,
            instructionsAccepted = true,
            isRunnerActive = false,
            questions = displayQuestions,
            sections = sections,
            currentSection = sections.first(),
            currentQuestionIndex = 0,
            selectedAnswers = emptyMap(),
            visitStates = initialVisitStates,
            remainingSeconds = calculateInitialRemainingSec(test, now)
        )

        if (phase == ExamPhase.UPCOMING) {
            startWaitingRoomCountdown()
        }
    }

    fun setInstructionsAccepted(accepted: Boolean) {
        _state.update { it.copy(instructionsAccepted = accepted) }
    }

    fun startCbtRunner() {
        val current = _state.value
        val test = current.test ?: return
        if (current.questions.isEmpty()) {
            _state.update { it.copy(errorMessage = "No questions available in this test.") }
            return
        }
        val now = System.currentTimeMillis()
        val firstId = current.questions.first().id
        val updatedVisits = current.visitStates.toMutableMap().apply {
            if (this[firstId] == QuestionVisitState.NOT_VISITED) {
                this[firstId] = QuestionVisitState.NOT_ANSWERED
            }
        }
        val remaining = calculateInitialRemainingSec(test, now)
        _state.update {
            it.copy(
                phase = ExamPhase.LIVE,
                isRunnerActive = true,
                visitStates = updatedVisits,
                remainingSeconds = remaining,
                elapsedSeconds = 0L,
                startedAtMs = now,
                liveSyncOk = false,
                errorMessage = null
            )
        }
        startExamTimer()
        pushLiveMonitoringNow(registerDisconnect = true, lastEvent = "Exam Started")
        startHeartbeatLoop()
    }

    private fun startWaitingRoomCountdown() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            while (true) {
                val test = _state.value.test ?: break
                val diffSec = ((test.startAt - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                _state.update { it.copy(waitingCountdownSec = diffSec) }
                if (diffSec <= 0L) {
                    // Auto-launch CBT Runner at 00:00:00
                    startCbtRunner()
                    break
                }
                delay(1000L)
            }
        }
    }

    private fun startExamTimer() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val cur = _state.value
                if (!cur.isRunnerActive || cur.submittedAttempt != null) break
                val test = cur.test ?: break
                val now = System.currentTimeMillis()
                val reachedEndAt = test.endAt > 0L && now >= test.endAt
                val nextRemaining = (cur.remainingSeconds - 1L).coerceAtLeast(0L)
                _state.update {
                    it.copy(
                        remainingSeconds = nextRemaining,
                        elapsedSeconds = it.elapsedSeconds + 1L
                    )
                }
                if (nextRemaining <= 0L || reachedEndAt) {
                    submitExam(autoSubmitted = true)
                    break
                }
            }
        }
    }

    private fun startHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = viewModelScope.launch {
            while (true) {
                delay(10_000L)
                val cur = _state.value
                if (!cur.isRunnerActive || cur.submittedAttempt != null) break
                pushLiveMonitoringInternal(registerDisconnect = false, lastEvent = "")
            }
        }
    }

    private fun scheduleDebouncedMonitoringSync(lastEvent: String = "") {
        liveSyncDebounceJob?.cancel()
        liveSyncDebounceJob = viewModelScope.launch {
            delay(1_200L)
            val cur = _state.value
            if (cur.isRunnerActive && cur.submittedAttempt == null && !cur.isSubmitting) {
                pushLiveMonitoringInternal(registerDisconnect = false, lastEvent = lastEvent)
            }
        }
    }

    private fun pushLiveMonitoringNow(registerDisconnect: Boolean = false, lastEvent: String = "") {
        viewModelScope.launch {
            pushLiveMonitoringInternal(registerDisconnect = registerDisconnect, lastEvent = lastEvent)
        }
    }

    private suspend fun pushLiveMonitoringInternal(
        registerDisconnect: Boolean,
        lastEvent: String
    ) {
        val cur = _state.value
        val test = cur.test ?: return
        if (!cur.isRunnerActive || cur.submittedAttempt != null) return

        val draftLetters = buildOrderedLetterAnswers(test, cur.questions, cur.selectedAnswers)
        val markedCount = countMarkedQuestions(cur.visitStates)
        val started = cur.startedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()

        val result = dataRepository.syncExamMonitoring(
            testId = test.id,
            startedAt = started,
            draftAnswers = draftLetters,
            answeredCount = cur.selectedAnswers.size,
            markedCount = markedCount,
            totalQuestions = cur.questions.size,
            currentQuestion = cur.currentQuestionIndex + 1,
            remainingSec = cur.remainingSeconds,
            tabSwitches = cur.tabSwitches,
            status = "In Progress",
            lastEvent = lastEvent,
            registerDisconnect = registerDisconnect
        )
        _state.update {
            it.copy(
                liveSyncOk = result.isSuccess,
                lastMonitoringSyncMs = if (result.isSuccess) System.currentTimeMillis() else it.lastMonitoringSyncMs
            )
        }
    }

    fun selectOption(optionIndex: Int) {
        val cur = _state.value
        val q = cur.questions.getOrNull(cur.currentQuestionIndex) ?: return
        val nextAnswers = cur.selectedAnswers.toMutableMap().apply { put(q.id, optionIndex) }
        val prevState = cur.visitStates[q.id] ?: QuestionVisitState.NOT_ANSWERED
        val nextVisit = if (prevState == QuestionVisitState.MARKED_FOR_REVIEW || prevState == QuestionVisitState.ANSWERED_AND_MARKED) {
            QuestionVisitState.ANSWERED_AND_MARKED
        } else {
            QuestionVisitState.ANSWERED
        }
        val nextVisits = cur.visitStates.toMutableMap().apply { put(q.id, nextVisit) }
        _state.update { it.copy(selectedAnswers = nextAnswers, visitStates = nextVisits) }
        scheduleDebouncedMonitoringSync(lastEvent = "Answered Q${cur.currentQuestionIndex + 1}")
    }

    fun clearCurrentResponse() {
        val cur = _state.value
        val q = cur.questions.getOrNull(cur.currentQuestionIndex) ?: return
        val nextAnswers = cur.selectedAnswers.toMutableMap().apply { remove(q.id) }
        val nextVisits = cur.visitStates.toMutableMap().apply { put(q.id, QuestionVisitState.NOT_ANSWERED) }
        _state.update { it.copy(selectedAnswers = nextAnswers, visitStates = nextVisits) }
        scheduleDebouncedMonitoringSync(lastEvent = "Cleared Q${cur.currentQuestionIndex + 1}")
    }

    fun markForReviewAndNext() {
        val cur = _state.value
        val q = cur.questions.getOrNull(cur.currentQuestionIndex) ?: return
        val hasAnswer = cur.selectedAnswers.containsKey(q.id)
        val reviewState = if (hasAnswer) {
            QuestionVisitState.ANSWERED_AND_MARKED
        } else {
            QuestionVisitState.MARKED_FOR_REVIEW
        }
        val nextVisits = cur.visitStates.toMutableMap().apply { put(q.id, reviewState) }
        _state.update { it.copy(visitStates = nextVisits) }
        if (cur.currentQuestionIndex < cur.questions.lastIndex) {
            goToQuestion(cur.currentQuestionIndex + 1)
        } else {
            scheduleDebouncedMonitoringSync(lastEvent = "Marked Q${cur.currentQuestionIndex + 1}")
        }
    }

    fun previousQuestion() {
        val cur = _state.value
        if (cur.currentQuestionIndex > 0) {
            goToQuestion(cur.currentQuestionIndex - 1)
        }
    }

    fun saveAndNext() {
        val cur = _state.value
        val q = cur.questions.getOrNull(cur.currentQuestionIndex) ?: return
        val hasAnswer = cur.selectedAnswers.containsKey(q.id)
        val nextState = if (hasAnswer) QuestionVisitState.ANSWERED else QuestionVisitState.NOT_ANSWERED
        val nextVisits = cur.visitStates.toMutableMap().apply { put(q.id, nextState) }
        _state.update { it.copy(visitStates = nextVisits) }
        if (cur.currentQuestionIndex < cur.questions.lastIndex) {
            goToQuestion(cur.currentQuestionIndex + 1)
        } else {
            scheduleDebouncedMonitoringSync(lastEvent = "Saved Q${cur.currentQuestionIndex + 1}")
        }
    }

    fun goToQuestion(index: Int) {
        val cur = _state.value
        if (index !in cur.questions.indices) return
        val q = cur.questions[index]
        val nextVisits = cur.visitStates.toMutableMap().apply {
            if (this[q.id] == null || this[q.id] == QuestionVisitState.NOT_VISITED) {
                this[q.id] = QuestionVisitState.NOT_ANSWERED
            }
        }
        _state.update {
            it.copy(
                currentQuestionIndex = index,
                currentSection = q.section,
                visitStates = nextVisits
            )
        }
        scheduleDebouncedMonitoringSync()
    }

    fun selectSection(section: String) {
        val idx = _state.value.questions.indexOfFirst { it.section == section }
        if (idx >= 0) goToQuestion(idx)
    }

    fun recordTabSwitch() {
        val cur = _state.value
        if (!cur.isRunnerActive || cur.submittedAttempt != null || cur.isSubmitting) return
        val nextCount = cur.tabSwitches + 1
        _state.update { it.copy(tabSwitches = nextCount) }
        val test = cur.test ?: return
        pushLiveMonitoringNow(
            registerDisconnect = false,
            lastEvent = "Tab Switched (#$nextCount)"
        )
        if (test.maxTabSwitches > 0 && nextCount >= test.maxTabSwitches) {
            submitExam(
                autoSubmitted = true,
                submitReasonOverride = "Auto-Submitted (Tab Switch Limit Exceeded)"
            )
        }
    }

    fun submitExam(
        autoSubmitted: Boolean = false,
        submitReasonOverride: String? = null
    ) {
        val cur = _state.value
        val test = cur.test ?: return
        if (cur.isSubmitting || cur.submittedAttempt != null) return

        stopTimers()
        _state.update { it.copy(isSubmitting = true, errorMessage = null) }

        viewModelScope.launch {
            // Fetch authoritative answer keys from `examKeys/{testId}` right at evaluation time
            val fetchedKeys = dataRepository.fetchExamKeysForTest(test.id)

            var rawScore = 0.0
            var totalPossible = 0.0
            var correct = 0
            var wrong = 0
            var unattempted = 0
            val answersByOriginalIndex = mutableMapOf<String, Int>()

            for (dq in cur.questions) {
                val keyItem = fetchedKeys[dq.originalIndex]
                val cachedFullQ = answerKeyByQuestionId[dq.id]
                val correctIdx = when {
                    keyItem != null && keyItem.correctIndex >= 0 -> keyItem.correctIndex
                    cachedFullQ != null && cachedFullQ.correctIndex >= 0 -> cachedFullQ.correctIndex
                    else -> -1
                }
                val pos = keyItem?.marks ?: cachedFullQ?.marks ?: dq.marks.takeIf { it > 0.0 } ?: test.positiveMarks
                val neg = cachedFullQ?.negativeMarks ?: dq.negativeMarks
                totalPossible += pos

                val chosen = cur.selectedAnswers[dq.id]
                if (chosen == null) {
                    unattempted++
                } else {
                    answersByOriginalIndex[dq.originalIndex.toString()] = chosen
                    if (correctIdx >= 0) {
                        if (chosen == correctIdx) {
                            correct++
                            rawScore += pos
                        } else {
                            wrong++
                            rawScore -= neg
                        }
                    }
                }
            }

            // Round score to 2 decimal places to avoid floating-point artifacts
            val cleanScore = (rawScore * 100.0).roundToInt() / 100.0
            val attempted = correct + wrong
            val accuracy = if (attempted > 0) {
                ((correct.toDouble() / attempted.toDouble()) * 1000.0).roundToInt() / 10.0
            } else 0.0

            val answerLetters = buildOrderedLetterAnswers(test, cur.questions, cur.selectedAnswers)
            val markedCount = countMarkedQuestions(cur.visitStates)
            val started = cur.startedAtMs.takeIf { it > 0L } ?: (System.currentTimeMillis() - cur.elapsedSeconds * 1000L)

            val attempt = ExamAttempt(
                testId = test.id,
                studentId = currentStudentId,
                answers = answersByOriginalIndex,
                score = cleanScore,
                totalMarks = totalPossible.coerceAtLeast(test.totalMarks),
                correctCount = correct,
                wrongCount = wrong,
                unattemptedCount = unattempted,
                accuracy = accuracy,
                tabSwitches = cur.tabSwitches,
                timeTakenSec = cur.elapsedSeconds,
                submittedAt = System.currentTimeMillis(),
                status = if (autoSubmitted) "Auto-Submitted" else "Submitted"
            )

            dataRepository.submitExamAttempt(
                attempt = attempt,
                answerLetters = answerLetters,
                markedCount = markedCount,
                totalQuestions = cur.questions.size,
                startedAt = started,
                autoSubmitted = autoSubmitted,
                submitReasonOverride = submitReasonOverride,
                publishToResultsNode = test.resultPublished
            ).fold(
                onSuccess = {
                    _state.update {
                        it.copy(
                            isSubmitting = false,
                            isRunnerActive = false,
                            submittedAttempt = attempt
                        )
                    }
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = err.message ?: "Could not submit exam. Please retry."
                        )
                    }
                }
            )
        }
    }

    fun closeExam() {
        stopTimers()
        answerKeyByQuestionId = emptyMap()
        _state.value = CbtRunnerState()
    }

    private fun buildOrderedLetterAnswers(
        test: McqTest,
        displayQuestions: List<CbtDisplayQuestion>,
        selectedAnswers: Map<String, Int>
    ): List<String> {
        val totalSlots = maxOf(
            test.questions.size,
            (displayQuestions.maxOfOrNull { it.originalIndex } ?: -1) + 1
        ).coerceAtLeast(0)
        val arr = MutableList(totalSlots) { "" }
        for (dq in displayQuestions) {
            val chosen = selectedAnswers[dq.id] ?: continue
            if (dq.originalIndex in arr.indices) {
                arr[dq.originalIndex] = optionIndexToLetter(chosen)
            }
        }
        return arr
    }

    private fun optionIndexToLetter(index: Int): String = when (index) {
        0 -> "A"
        1 -> "B"
        2 -> "C"
        3 -> "D"
        4 -> "E"
        else -> ""
    }

    private fun countMarkedQuestions(visitStates: Map<String, QuestionVisitState>): Int {
        return visitStates.values.count {
            it == QuestionVisitState.MARKED_FOR_REVIEW || it == QuestionVisitState.ANSWERED_AND_MARKED
        }
    }

    private fun calculateInitialRemainingSec(test: McqTest, nowMs: Long): Long {
        val durationSec = test.durationMinutes * 60L
        return if (test.endAt > nowMs) {
            minOf(durationSec, (test.endAt - nowMs) / 1000L).coerceAtLeast(1L)
        } else {
            durationSec
        }
    }

    private fun stopTimers() {
        countdownJob?.cancel()
        countdownJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        liveSyncDebounceJob?.cancel()
        liveSyncDebounceJob = null
    }

    override fun onCleared() {
        stopTimers()
        super.onCleared()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CbtExamViewModel(container.dataRepository) as T
                }
            }
    }
}
