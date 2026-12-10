package com.example.data.repository

import android.util.Log
import com.example.data.model.ExamAttempt
import com.example.data.model.FirebaseRoots
import com.example.data.model.StudentPortalSnapshot
import com.example.data.security.CryptoUtils
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExamKeyEntry(
    val correctIndex: Int,
    val explanation: String = "",
    val marks: Double? = null
)

class StudentDataRepository(
    private val database: FirebaseDatabase
) {
    private val _portalState = MutableStateFlow(StudentPortalSnapshot(isLoading = true))
    val portalState: StateFlow<StudentPortalSnapshot> = _portalState.asStateFlow()

    private val activeListeners = mutableListOf<Pair<DatabaseReference, ValueEventListener>>()

    private var currentTenantId: String = ""
    private var currentStudentId: String = ""

    // Raw snapshots cached for re-filtering whenever student's batch, keys, or attempts update live
    private var rawTimetable: DataSnapshot? = null
    private var rawMaterials: DataSnapshot? = null
    private var rawHomework: DataSnapshot? = null
    private var rawMcqTests: DataSnapshot? = null
    private var rawExamKeys: DataSnapshot? = null
    private var parsedExamKeys: Map<String, Map<Int, SnapshotParsers.ParsedExamKeyItem>> = emptyMap()
    private var rawNotifications: DataSnapshot? = null
    private var rawLessonPlans: DataSnapshot? = null

    private val saasRoot get() = database.reference.child(FirebaseRoots.SAAS_ROOT)
    private fun tenantNode(tenantId: String) =
        database.reference.child(FirebaseRoots.TENANT_ROOT).child(tenantId)

    @Synchronized
    fun startSync(tenantId: String, studentId: String) {
        if (tenantId == currentTenantId && studentId == currentStudentId && activeListeners.isNotEmpty()) {
            return
        }
        stopSync()
        currentTenantId = tenantId
        currentStudentId = studentId
        _portalState.value = StudentPortalSnapshot(isLoading = true)

        val tNode = tenantNode(tenantId)

        // 1. Coaching metadata
        attach(saasRoot.child("coachings").child(tenantId)) { snap ->
            val meta = SnapshotParsers.parseTenantMeta(tenantId, snap)
            _portalState.update { it.copy(tenantMeta = meta, isLoading = false) }
        }

        // 2. SaaS plans
        attach(saasRoot.child("plans")) { snap ->
            val plans = SnapshotParsers.parseSaasPlans(snap)
            _portalState.update { it.copy(saasPlans = plans) }
        }

        // 3. Live student profile
        attach(tNode.child("students").child(studentId)) { snap ->
            val profile = SnapshotParsers.parseStudentProfile(studentId, snap)
            _portalState.update { state ->
                val updated = state.copy(student = profile, isLoading = false)
                applyBatchScopedSnapshots(updated, profile.batch)
            }
        }

        // 4. Courses
        attach(tNode.child("courses")) { snap ->
            _portalState.update { it.copy(courses = SnapshotParsers.parseCourses(snap)) }
        }

        // 5. Batches
        attach(tNode.child("batches")) { snap ->
            _portalState.update { it.copy(batches = SnapshotParsers.parseBatches(snap)) }
        }

        // 6. Timetable
        attach(tNode.child("timetable")) { snap ->
            rawTimetable = snap
            _portalState.update { state ->
                state.copy(timetable = SnapshotParsers.parseTimetable(snap, state.student.batch))
            }
        }

        // 7. Attendance
        attach(tNode.child("attendance")) { snap ->
            _portalState.update {
                it.copy(attendance = SnapshotParsers.parseAttendance(snap, studentId))
            }
        }

        // 8. Study Materials (PDF & Notes only)
        attach(tNode.child("materials")) { snap ->
            rawMaterials = snap
            _portalState.update { state ->
                state.copy(materials = SnapshotParsers.parseStudyMaterials(snap, state.student.batch))
            }
        }

        // 9. Homework
        attach(tNode.child("homework")) { snap ->
            rawHomework = snap
            _portalState.update { state ->
                state.copy(homework = SnapshotParsers.parseHomework(snap, state.student.batch))
            }
        }

        // 10. Homework Submissions
        attach(tNode.child("homeworkSubmissions")) { snap ->
            _portalState.update {
                it.copy(homeworkSubmissions = SnapshotParsers.parseHomeworkSubmissions(snap, studentId))
            }
        }

        // 11. Doubts
        attach(tNode.child("doubts")) { snap ->
            _portalState.update {
                it.copy(doubts = SnapshotParsers.parseDoubts(snap, studentId))
            }
        }

        // 12. MCQ Tests
        attach(tNode.child("mcqTests")) { snap ->
            rawMcqTests = snap
            _portalState.update { state -> reparseMcqTests(state) }
        }

        // 12b. Exam Answer Keys (separate RTDB node used by Coaching Admin Panel; merged into UI ONLY when resultPublished == true)
        attach(tNode.child("examKeys")) { snap ->
            rawExamKeys = snap
            parsedExamKeys = SnapshotParsers.parseAllExamKeys(snap)
            _portalState.update { state -> reparseMcqTests(state) }
        }

        // 13. Exam Attempts
        attach(tNode.child("examAttempts")) { snap ->
            val attempts = SnapshotParsers.parseExamAttempts(snap, studentId)
            _portalState.update { state ->
                reparseMcqTests(state.copy(examAttempts = attempts))
            }
        }

        // 14. Exam Monitoring (keep reference warm for proctoring)
        attach(tNode.child("examMonitoring")) { _ -> }

        // 15. Results
        attach(tNode.child("results")) { snap ->
            _portalState.update {
                it.copy(results = SnapshotParsers.parseResults(snap, studentId))
            }
        }

        // 16. Notifications
        attach(tNode.child("notifications")) { snap ->
            rawNotifications = snap
            _portalState.update { state ->
                state.copy(notifications = SnapshotParsers.parseNotifications(snap, state.student.batch))
            }
        }

        // 17. Fee Payments
        attach(tNode.child("feePayments")) { snap ->
            _portalState.update {
                it.copy(feePayments = SnapshotParsers.parseFeePayments(snap, studentId))
            }
        }

        // 18. Lesson Plans / Syllabus
        attach(tNode.child("lessonPlans")) { snap ->
            rawLessonPlans = snap
            _portalState.update { state ->
                state.copy(lessonPlans = SnapshotParsers.parseLessonPlans(snap, state.student.batch))
            }
        }

        // 19. Learning Progress (chapter revision flags)
        attach(tNode.child("learningProgress").child(studentId).child("chapters")) { snap ->
            val map = mutableMapOf<String, Boolean>()
            for (c in snap.children) {
                val key = c.key ?: continue
                map[key] = c.value == true || c.value?.toString().equals("true", ignoreCase = true)
            }
            _portalState.update { it.copy(revisedChapters = map) }
        }

        // 20. Bookmarks
        attach(tNode.child("bookmarks").child(studentId)) { snap ->
            val ids = mutableSetOf<String>()
            for (c in snap.children) {
                val key = c.key ?: continue
                if (c.value == true || c.value?.toString().equals("true", ignoreCase = true)) {
                    ids.add(key)
                }
            }
            _portalState.update { it.copy(bookmarkedMaterialIds = ids) }
        }

        // 21. Study Plans / Daily Goals
        attach(tNode.child("studyPlans").child(studentId)) { snap ->
            _portalState.update {
                it.copy(studyGoals = SnapshotParsers.parseStudyGoals(snap))
            }
        }
    }

    private fun reparseMcqTests(state: StudentPortalSnapshot): StudentPortalSnapshot {
        val raw = rawMcqTests ?: return state
        return state.copy(
            mcqTests = SnapshotParsers.parseMcqTests(
                snap = raw,
                myBatch = state.student.batch,
                examKeysByTest = parsedExamKeys,
                attemptedTestIds = state.examAttempts.keys
            )
        )
    }

    private fun applyBatchScopedSnapshots(
        state: StudentPortalSnapshot,
        batch: String
    ): StudentPortalSnapshot {
        var next = state
        rawTimetable?.let { next = next.copy(timetable = SnapshotParsers.parseTimetable(it, batch)) }
        rawMaterials?.let { next = next.copy(materials = SnapshotParsers.parseStudyMaterials(it, batch)) }
        rawHomework?.let { next = next.copy(homework = SnapshotParsers.parseHomework(it, batch)) }
        rawMcqTests?.let {
            next = next.copy(
                mcqTests = SnapshotParsers.parseMcqTests(
                    snap = it,
                    myBatch = batch,
                    examKeysByTest = parsedExamKeys,
                    attemptedTestIds = next.examAttempts.keys
                )
            )
        }
        rawNotifications?.let { next = next.copy(notifications = SnapshotParsers.parseNotifications(it, batch)) }
        rawLessonPlans?.let { next = next.copy(lessonPlans = SnapshotParsers.parseLessonPlans(it, batch)) }
        return next
    }

    @Synchronized
    fun stopSync() {
        for ((ref, listener) in activeListeners) {
            ref.removeEventListener(listener)
        }
        activeListeners.clear()
        rawTimetable = null
        rawMaterials = null
        rawHomework = null
        rawMcqTests = null
        rawExamKeys = null
        parsedExamKeys = emptyMap()
        rawNotifications = null
        rawLessonPlans = null
        currentTenantId = ""
        currentStudentId = ""
        _portalState.value = StudentPortalSnapshot(isLoading = false)
    }

    fun refreshNow() {
        val tId = currentTenantId
        val sId = currentStudentId
        if (tId.isNotBlank() && sId.isNotBlank()) {
            stopSync()
            startSync(tId, sId)
        }
    }

    private fun attach(ref: DatabaseReference, onData: (DataSnapshot) -> Unit) {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                runCatching { onData(snapshot) }
                    .onFailure { err ->
                        Log.w("StudentDataRepo", "Parse error on ${ref.path}: ${err.message}")
                    }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w("StudentDataRepo", "Listener cancelled on ${ref.path}: ${error.message}")
                _portalState.update { it.copy(isLoading = false) }
            }
        }
        ref.addValueEventListener(listener)
        activeListeners.add(ref to listener)
    }

    // ==================== EXACT STUDENT WRITE MUTATIONS ====================

    suspend fun toggleChapterRevised(rawKey: String, revised: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireActiveSession()
                val sanitizedKey = CryptoUtils.sanitizeFirebaseKey(rawKey)
                tenantNode(currentTenantId)
                    .child("learningProgress")
                    .child(currentStudentId)
                    .child("chapters")
                    .child(sanitizedKey)
                    .setValueAwait(revised)
            }
        }

    suspend fun toggleNoteBookmark(materialId: String, bookmarked: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireActiveSession()
                tenantNode(currentTenantId)
                    .child("bookmarks")
                    .child(currentStudentId)
                    .child(materialId)
                    .setValueAwait(if (bookmarked) true else null)
            }
        }

    suspend fun addStudyGoal(subject: String, task: String, targetDate: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireActiveSession()
                require(task.isNotBlank()) { "Study goal task cannot be empty." }
                val ts = System.currentTimeMillis()
                val id = "SP_$ts"
                val payload = mapOf(
                    "id" to id,
                    "subject" to subject.trim().ifBlank { "General" },
                    "task" to task.trim(),
                    "targetDate" to targetDate.trim(),
                    "done" to false
                )
                tenantNode(currentTenantId)
                    .child("studyPlans")
                    .child(currentStudentId)
                    .child(id)
                    .setValueAwait(payload)
            }
        }

    suspend fun toggleStudyGoal(goalId: String, done: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireActiveSession()
                tenantNode(currentTenantId)
                    .child("studyPlans")
                    .child(currentStudentId)
                    .child(goalId)
                    .child("done")
                    .setValueAwait(done)
            }
        }

    suspend fun deleteStudyGoal(goalId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireActiveSession()
                tenantNode(currentTenantId)
                    .child("studyPlans")
                    .child(currentStudentId)
                    .child(goalId)
                    .setValueAwait(null)
            }
        }

    suspend fun submitHomework(
        homeworkId: String,
        textAnswer: String,
        fileUrl: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireActiveSession()
            val me = _portalState.value.student
            val validatedUrl = if (fileUrl.isBlank()) "" else {
                CryptoUtils.safeHttpUrl(fileUrl) ?: error("Invalid uploaded file URL.")
            }
            require(textAnswer.isNotBlank() || validatedUrl.isNotBlank()) {
                "Please write an answer summary or attach a file."
            }
            val payload = mapOf(
                "studentId" to currentStudentId,
                "studentName" to me.name,
                "admNo" to me.displayRoll,
                "textAnswer" to textAnswer.trim(),
                "fileUrl" to validatedUrl,
                "status" to "Submitted",
                "submittedAt" to System.currentTimeMillis()
            )
            tenantNode(currentTenantId)
                .child("homeworkSubmissions")
                .child(homeworkId)
                .child(currentStudentId)
                .setValueAwait(payload)
        }
    }

    suspend fun askDoubt(
        subject: String,
        chapter: String,
        questionText: String,
        questionImg: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireActiveSession()
            val me = _portalState.value.student
            val validatedUrl = if (questionImg.isBlank()) "" else {
                CryptoUtils.safeHttpUrl(questionImg) ?: error("Invalid uploaded file URL.")
            }
            require(questionText.isNotBlank() || validatedUrl.isNotBlank()) {
                "Please enter your doubt question or attach a photo."
            }
            val ts = System.currentTimeMillis()
            val id = "DBT_$ts"
            val payload = mapOf(
                "id" to id,
                "studentId" to currentStudentId,
                "studentName" to me.name,
                "admNo" to me.displayRoll,
                "batch" to me.batch,
                "subject" to subject.trim().ifBlank { "General" },
                "chapter" to chapter.trim(),
                "questionText" to questionText.trim(),
                "questionImg" to validatedUrl,
                "status" to "Open",
                "createdAt" to ts
            )
            tenantNode(currentTenantId)
                .child("doubts")
                .child(id)
                .setValueAwait(payload)
        }
    }

    suspend fun reopenDoubt(doubtId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireActiveSession()
            tenantNode(currentTenantId)
                .child("doubts")
                .child(doubtId)
                .child("status")
                .setValueAwait("Reopened")
        }
    }

    suspend fun requestAttendanceCorrection(
        date: String,
        newStatus: String,
        reason: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireActiveSession()
            require(date.isNotBlank() && reason.isNotBlank()) {
                "Date and reason are required."
            }
            val me = _portalState.value.student
            val ts = System.currentTimeMillis()
            val id = "ATTREQ_$ts"
            val timeFormatted = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(ts))
            val payload = mapOf(
                "id" to id,
                "stuId" to currentStudentId,
                "studentName" to me.name,
                "batch" to me.batch,
                "date" to date.trim(),
                "newStatus" to newStatus.trim(),
                "reason" to reason.trim(),
                "approvalStatus" to "Pending Student Request",
                "time" to timeFormatted
            )
            tenantNode(currentTenantId)
                .child("attendanceRequests")
                .child(id)
                .setValueAwait(payload)
        }
    }

    private fun formatAdminTimestamp(epochMs: Long): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(epochMs))
    }

    /**
     * Fetches the authoritative answer keys for [testId] at submission time from
     * `examKeys/{testId}`, falling back to the cached snapshot or legacy embedded
     * keys inside `mcqTests/{testId}/questions`.
     */
    suspend fun fetchExamKeysForTest(testId: String): Map<Int, ExamKeyEntry> = withContext(Dispatchers.IO) {
        val fromRemote = runCatching {
            requireActiveSession()
            val snap = tenantNode(currentTenantId)
                .child("examKeys")
                .child(testId)
                .awaitOnce(timeoutMs = 10_000L)
            SnapshotParsers.parseExamKeyForTest(snap)
        }.getOrDefault(emptyMap())

        val resolved = when {
            fromRemote.isNotEmpty() -> fromRemote
            !parsedExamKeys[testId].isNullOrEmpty() -> parsedExamKeys[testId].orEmpty()
            else -> {
                val cachedTestSnap = rawMcqTests?.child(testId)
                val fromCachedTest = cachedTestSnap?.let { SnapshotParsers.parseEmbeddedKeysFromTestSnapshot(it) }.orEmpty()
                if (fromCachedTest.isNotEmpty()) {
                    fromCachedTest
                } else {
                    runCatching {
                        requireActiveSession()
                        val remoteTestSnap = tenantNode(currentTenantId)
                            .child("mcqTests")
                            .child(testId)
                            .awaitOnce(timeoutMs = 8_000L)
                        SnapshotParsers.parseEmbeddedKeysFromTestSnapshot(remoteTestSnap)
                    }.getOrDefault(emptyMap())
                }
            }
        }

        resolved.mapValues { (_, item) ->
            ExamKeyEntry(
                correctIndex = item.correctIndex,
                explanation = item.explanation,
                marks = item.marks
            )
        }
    }

    /**
     * Pushes live proctoring telemetry to `examMonitoring/{testId}/{studentId}` in the exact
     * schema expected by the Coaching Admin Panel (`draftAnswers`, `lastSeen`, `startedAt`,
     * `status`, `studentId`, `studentName`, `tabSwitches`) plus real-time progress fields
     * and an `onDisconnect()` hook so drops are flagged immediately.
     */
    suspend fun syncExamMonitoring(
        testId: String,
        startedAt: Long,
        draftAnswers: List<String>,
        answeredCount: Int,
        markedCount: Int,
        totalQuestions: Int,
        currentQuestion: Int,
        remainingSec: Long,
        tabSwitches: Int,
        status: String = "In Progress",
        lastEvent: String = "",
        registerDisconnect: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireActiveSession()
            val me = _portalState.value.student
            val now = System.currentTimeMillis()
            val ref = tenantNode(currentTenantId)
                .child("examMonitoring")
                .child(testId)
                .child(currentStudentId)

            val payload = mutableMapOf<String, Any?>(
                "studentId" to currentStudentId,
                "studentName" to me.name,
                "admNo" to me.displayRoll,
                "batch" to me.batch,
                "status" to status,
                "startedAt" to startedAt,
                "lastSeen" to formatAdminTimestamp(now),
                "lastHeartbeatAt" to now,
                "draftAnswers" to draftAnswers,
                "answeredCount" to answeredCount,
                "markedCount" to markedCount,
                "totalQuestions" to totalQuestions,
                "currentQuestion" to currentQuestion,
                "remainingSec" to remainingSec,
                "tabSwitches" to tabSwitches,
                "platform" to "Android App"
            )
            if (lastEvent.isNotBlank()) {
                payload["lastEvent"] = lastEvent
            }

            if (registerDisconnect) {
                runCatching {
                    ref.onDisconnect().updateChildren(
                        mapOf(
                            "status" to "Disconnected",
                            "lastHeartbeatAt" to ServerValue.TIMESTAMP
                        )
                    )
                }
            }

            ref.setValueAwait(payload)
        }
    }

    /**
     * Submits the evaluated CBT attempt in BOTH the exact Coaching Admin Panel schema
     * (`answers` as ordered letter array `["A","B",...]`, `correct`, `wrong`, `skipped`,
     * `attemptedCount`, `markedCount`, `score`, `objectiveScore`, `totalMarks`, `totalQuestions`,
     * `evaluationStatus`, `hasSubjective`, `submitReason`, `submittedAt`) and Android metadata fields.
     */
    suspend fun submitExamAttempt(
        attempt: ExamAttempt,
        answerLetters: List<String>,
        markedCount: Int,
        totalQuestions: Int,
        startedAt: Long,
        autoSubmitted: Boolean,
        submitReasonOverride: String? = null,
        publishToResultsNode: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireActiveSession()
            val me = _portalState.value.student
            val now = attempt.submittedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
            val formattedTime = formatAdminTimestamp(now)
            val attemptedCount = attempt.correctCount + attempt.wrongCount
            val submitReason = submitReasonOverride
                ?: if (autoSubmitted) "Auto-Submitted (Time Up)" else "Student Submitted"

            val payload = mapOf(
                // Coaching Admin Panel exact schema fields
                "answers" to answerLetters,
                "attemptedCount" to attemptedCount,
                "correct" to attempt.correctCount,
                "wrong" to attempt.wrongCount,
                "skipped" to attempt.unattemptedCount,
                "markedCount" to markedCount,
                "score" to attempt.score,
                "objectiveScore" to attempt.score,
                "totalMarks" to attempt.totalMarks,
                "totalQuestions" to totalQuestions,
                "hasSubjective" to false,
                "evaluationStatus" to "Evaluated",
                "submitReason" to submitReason,
                "submittedAt" to formattedTime,
                "studentId" to currentStudentId,
                "studentName" to me.name,
                "tabSwitches" to attempt.tabSwitches,
                // Android app supplemental metadata
                "testId" to attempt.testId,
                "admNo" to me.displayRoll,
                "batch" to me.batch,
                "correctCount" to attempt.correctCount,
                "wrongCount" to attempt.wrongCount,
                "unattemptedCount" to attempt.unattemptedCount,
                "accuracy" to attempt.accuracy,
                "timeTakenSec" to attempt.timeTakenSec,
                "submittedAtMs" to now,
                "status" to attempt.status.ifBlank { "Submitted" },
                "platform" to "Android App"
            )

            tenantNode(currentTenantId)
                .child("examAttempts")
                .child(attempt.testId)
                .child(currentStudentId)
                .setValueAwait(payload)

            // Sync results/{testId}/{studentId} scalar score when test results are published (best-effort)
            if (publishToResultsNode) {
                runCatching {
                    tenantNode(currentTenantId)
                        .child("results")
                        .child(attempt.testId)
                        .child(currentStudentId)
                        .setValueAwait(attempt.score)
                }
            }

            // Cancel onDisconnect and mark Live Monitoring session as Submitted (best-effort)
            runCatching {
                val monRef = tenantNode(currentTenantId)
                    .child("examMonitoring")
                    .child(attempt.testId)
                    .child(currentStudentId)
                monRef.onDisconnect().cancel()
                monRef.setValueAwait(
                    mapOf(
                        "studentId" to currentStudentId,
                        "studentName" to me.name,
                        "admNo" to me.displayRoll,
                        "batch" to me.batch,
                        "status" to "Submitted",
                        "startedAt" to startedAt,
                        "lastSeen" to formattedTime,
                        "lastHeartbeatAt" to now,
                        "draftAnswers" to answerLetters,
                        "answeredCount" to attemptedCount,
                        "markedCount" to markedCount,
                        "totalQuestions" to totalQuestions,
                        "remainingSec" to 0L,
                        "tabSwitches" to attempt.tabSwitches,
                        "score" to attempt.score,
                        "submitReason" to submitReason,
                        "platform" to "Android App"
                    )
                )
            }
            Unit
        }
    }

    suspend fun updateStudentPhotoUrl(photoUrl: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireActiveSession()
            require(photoUrl.startsWith("http")) { "Invalid photo URL." }
            tenantNode(currentTenantId)
                .child("students")
                .child(currentStudentId)
                .child("photoUrl")
                .setValueAwait(photoUrl)
        }
    }

    private fun requireActiveSession() {
        require(currentTenantId.isNotBlank() && currentStudentId.isNotBlank()) {
            "Active student session required."
        }
    }
}
