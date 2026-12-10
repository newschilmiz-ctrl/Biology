package com.example.data.repository

import com.example.data.model.AttendanceRecord
import com.example.data.model.BatchItem
import com.example.data.model.CourseItem
import com.example.data.model.DoubtItem
import com.example.data.model.ExamAttempt
import com.example.data.model.ExamResultEntry
import com.example.data.model.FeePayment
import com.example.data.model.HomeworkItem
import com.example.data.model.HomeworkSubmission
import com.example.data.model.LessonPlanItem
import com.example.data.model.McqQuestion
import com.example.data.model.McqTest
import com.example.data.model.NoticeItem
import com.example.data.model.SaasPlan
import com.example.data.model.StudentProfile
import com.example.data.model.StudyGoal
import com.example.data.model.StudyMaterial
import com.example.data.model.TenantMeta
import com.example.data.model.TimetableEntry
import com.google.firebase.database.DataSnapshot
import java.text.SimpleDateFormat
import java.util.Locale

internal object SnapshotParsers {

    fun DataSnapshot.str(vararg keys: String, default: String = ""): String {
        for (k in keys) {
            val child = child(k)
            if (child.exists()) {
                val v = child.value
                if (v != null) {
                    val s = v.toString().trim()
                    if (s.isNotEmpty() && s != "null") return s
                }
            }
        }
        return default
    }

    fun DataSnapshot.dbl(vararg keys: String, default: Double = 0.0): Double {
        for (k in keys) {
            val v = child(k).value ?: continue
            when (v) {
                is Number -> return v.toDouble()
                is String -> v.trim().replace(",", "").toDoubleOrNull()?.let { return it }
            }
        }
        return default
    }

    fun DataSnapshot.lng(vararg keys: String, default: Long = 0L): Long {
        for (k in keys) {
            val v = child(k).value ?: continue
            when (v) {
                is Number -> return normalizeEpochMillis(v.toLong())
                is String -> {
                    val trimmed = v.trim()
                    trimmed.toLongOrNull()?.let { return normalizeEpochMillis(it) }
                    parseIsoOrDateToEpoch(trimmed)?.let { return it }
                }
            }
        }
        return default
    }

    private fun normalizeEpochMillis(raw: Long): Long {
        // Normalize Unix timestamps in seconds (e.g. 1733800000) to milliseconds
        return if (raw in 1_000_000_000L..99_999_999_999L) raw * 1000L else raw
    }

    fun DataSnapshot.intVal(vararg keys: String, default: Int = 0): Int {
        for (k in keys) {
            val v = child(k).value ?: continue
            when (v) {
                is Number -> return v.toInt()
                is String -> {
                    val cleaned = v.trim().replace(",", "")
                    cleaned.toDoubleOrNull()?.let { return it.toInt() }
                    Regex("\\d+").find(cleaned)?.value?.toIntOrNull()?.let { return it }
                }
            }
        }
        return default
    }

    fun DataSnapshot.boolVal(vararg keys: String, default: Boolean = false): Boolean {
        for (k in keys) {
            val v = child(k).value ?: continue
            when (v) {
                is Boolean -> return v
                is String -> {
                    val low = v.trim().lowercase()
                    if (low == "true" || low == "1" || low == "yes" || low == "published" || low == "live" || low == "active") return true
                    if (low == "false" || low == "0" || low == "no" || low == "draft" || low == "archived") return false
                }
                is Number -> return v.toInt() != 0
            }
        }
        return default
    }

    fun DataSnapshot.boolMap(key: String): Map<String, Boolean> {
        val node = child(key)
        if (!node.exists()) return emptyMap()
        val result = mutableMapOf<String, Boolean>()
        for (c in node.children) {
            val k = c.key ?: continue
            val v = c.value
            val b = when (v) {
                is Boolean -> v
                is String -> v.equals("true", ignoreCase = true) || v == "1"
                is Number -> v.toInt() != 0
                else -> false
            }
            result[k] = b
        }
        return result
    }

    fun parseIsoOrDateToEpoch(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null

        // ISO-8601 UTC strings ending with 'Z'
        if (trimmed.endsWith("Z", ignoreCase = true)) {
            val utcPatterns = listOf(
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm'Z'"
            )
            for (pattern in utcPatterns) {
                val parsed = runCatching {
                    SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = java.util.TimeZone.getTimeZone("UTC")
                    }.parse(trimmed)?.time
                }.getOrNull()
                if (parsed != null) return parsed
            }
        }

        // ISO-8601 with explicit offset (e.g. +05:30)
        val offsetPatterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mmXXX"
        )
        for (pattern in offsetPatterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).parse(trimmed)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }

        val localPatterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "dd-MM-yyyy HH:mm:ss",
            "dd-MM-yyyy HH:mm",
            "dd/MM/yyyy HH:mm",
            "dd MMM yyyy hh:mm a",
            "yyyy-MM-dd hh:mm a",
            "yyyy-MM-dd"
        )
        for (pattern in localPatterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).parse(trimmed)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    fun parseTenantMeta(tenantId: String, snap: DataSnapshot): TenantMeta {
        return TenantMeta(
            id = tenantId,
            name = snap.str("name", "coachingName", "instituteName", default = "You Nex Coaching"),
            city = snap.str("city", "address"),
            mobile = snap.str("mobile", "phone", "contact"),
            logoUrl = snap.str("logoUrl", "logo"),
            status = snap.str("status", default = "Active"),
            planId = snap.str("planId", "plan"),
            planName = snap.str("planName"),
            activeFeatures = snap.boolMap("activeFeatures"),
            featureOverrides = snap.boolMap("featureOverrides")
        )
    }

    fun parseSaasPlans(snap: DataSnapshot): Map<String, SaasPlan> {
        val map = mutableMapOf<String, SaasPlan>()
        for (c in snap.children) {
            val id = c.key ?: continue
            map[id] = SaasPlan(
                id = id,
                name = c.str("name", default = id),
                features = c.boolMap("features").ifEmpty { c.boolMap("activeFeatures") }
            )
        }
        return map
    }

    fun parseStudentProfile(studentId: String, snap: DataSnapshot): StudentProfile {
        return StudentProfile(
            id = snap.str("id", default = studentId).ifBlank { studentId },
            name = snap.str("name", "studentName", "fullName", default = "Student"),
            email = snap.str("email", "studentEmail"),
            mobile = snap.str("mobile", "phone", "studentMobile"),
            admNo = snap.str("admNo", "admissionNo", "regNo"),
            rollNo = snap.str("rollNo", "roll", "admNo"),
            batch = snap.str("batch", "batchName"),
            course = snap.str("course", "courseName", "className"),
            photoUrl = snap.str("photoUrl", "photo", "avatarUrl"),
            father = snap.str("father", "fatherName", "parentName"),
            parentMobile = snap.str("parentMobile", "fatherMobile", "guardianMobile"),
            status = snap.str("status", default = "Active"),
            appAccess = snap.str("appAccess", default = "Enabled"),
            passwordHash = snap.str("passwordHash"),
            totalFee = snap.dbl("totalFee", "feesTotal", "courseFee"),
            discount = snap.dbl("discount", "feeDiscount"),
            paidFee = snap.dbl("paidFee", "feesPaid", "totalPaid")
        )
    }

    fun parseCourses(snap: DataSnapshot): List<CourseItem> =
        snap.children.mapNotNull { c ->
            val id = c.key ?: return@mapNotNull null
            CourseItem(
                id = id,
                name = c.str("name", "title", default = id),
                description = c.str("description"),
                duration = c.str("duration")
            )
        }

    fun parseBatches(snap: DataSnapshot): List<BatchItem> =
        snap.children.mapNotNull { c ->
            val id = c.key ?: return@mapNotNull null
            BatchItem(
                id = id,
                name = c.str("name", "batchName", default = id),
                course = c.str("course", "courseName"),
                timing = c.str("timing", "time"),
                faculty = c.str("faculty", "teacher")
            )
        }

    fun parseTimetable(snap: DataSnapshot, myBatch: String): List<TimetableEntry> {
        val list = mutableListOf<TimetableEntry>()
        for (c in snap.children) {
            val id = c.key ?: continue
            val batch = c.str("batch", "batchName", default = "All Batches")
            if (matchesBatch(batch, myBatch)) {
                list.add(
                    TimetableEntry(
                        id = id,
                        day = c.str("day", "dayOfWeek", default = "Daily"),
                        time = c.str("time", "slot", "timing"),
                        subject = c.str("subject", "title"),
                        faculty = c.str("faculty", "teacher", "teacherName"),
                        room = c.str("room", "roomNo", default = "Classroom"),
                        batch = batch,
                        status = c.str("status", default = "Scheduled")
                    )
                )
            }
        }
        return list
    }

    /**
     * Supports both flat attendance records and date-keyed attendance maps:
     * attendance/{date}/{studentId} OR attendance/{recordId} with stuId/studentId.
     */
    fun parseAttendance(snap: DataSnapshot, studentId: String): List<AttendanceRecord> {
        val records = mutableListOf<AttendanceRecord>()
        for (child in snap.children) {
            val key = child.key ?: continue
            val directStu = child.str("studentId", "stuId")
            if (directStu.isNotEmpty()) {
                if (directStu == studentId) {
                    records.add(
                        AttendanceRecord(
                            id = key,
                            date = child.str("date", default = key),
                            status = child.str("status", default = "Present"),
                            batch = child.str("batch"),
                            markedAt = child.str("markedAt", "time"),
                            remarks = child.str("remarks", "note")
                        )
                    )
                }
            } else {
                // Possibly keyed by date -> studentId -> record/status
                val stuNode = child.child(studentId)
                if (stuNode.exists()) {
                    val statusStr = if (stuNode.hasChildren()) {
                        stuNode.str("status", default = "Present")
                    } else {
                        stuNode.value?.toString()?.trim().orEmpty().ifBlank { "Present" }
                    }
                    records.add(
                        AttendanceRecord(
                            id = "${key}_$studentId",
                            date = if (stuNode.hasChildren()) stuNode.str("date", default = key) else key,
                            status = statusStr,
                            batch = if (stuNode.hasChildren()) stuNode.str("batch") else "",
                            markedAt = if (stuNode.hasChildren()) stuNode.str("markedAt", "time") else "",
                            remarks = if (stuNode.hasChildren()) stuNode.str("remarks") else ""
                        )
                    )
                } else {
                    // Or keyed by date -> batch -> studentId
                    for (sub in child.children) {
                        val nested = sub.child(studentId)
                        if (nested.exists()) {
                            val statusStr = if (nested.hasChildren()) {
                                nested.str("status", default = "Present")
                            } else {
                                nested.value?.toString()?.trim().orEmpty().ifBlank { "Present" }
                            }
                            records.add(
                                AttendanceRecord(
                                    id = "${key}_${sub.key}_$studentId",
                                    date = key,
                                    status = statusStr,
                                    batch = sub.key.orEmpty(),
                                    markedAt = if (nested.hasChildren()) nested.str("time", "markedAt") else "",
                                    remarks = if (nested.hasChildren()) nested.str("remarks") else ""
                                )
                            )
                        }
                    }
                }
            }
        }
        return records.sortedByDescending { it.date }
    }

    /**
     * Strictly filter to PDF/Notes only where published != false and batch matches.
     * Excludes video / live lecture entries per specification.
     */
    fun parseStudyMaterials(snap: DataSnapshot, myBatch: String): List<StudyMaterial> {
        val list = mutableListOf<StudyMaterial>()
        for (c in snap.children) {
            val id = c.key ?: continue
            val published = if (c.child("published").exists()) c.boolVal("published", default = true) else true
            if (!published) continue

            val typeRaw = c.str("type", "category", "materialType", default = "PDF")
            val lowerType = typeRaw.lowercase()
            if (lowerType.contains("video") || lowerType.contains("youtube") || lowerType.contains("live") || lowerType.contains("recording")) {
                continue
            }

            val batch = c.str("batch", "batchName", default = "All Batches")
            if (!matchesBatch(batch, myBatch)) continue

            list.add(
                StudyMaterial(
                    id = id,
                    title = c.str("title", "name", default = "Study Notes"),
                    subject = c.str("subject", default = "General"),
                    chapter = c.str("chapter", "topic"),
                    fileUrl = c.str("fileUrl", "url", "pdfUrl", "link"),
                    type = typeRaw.uppercase().ifBlank { "PDF" },
                    batch = batch,
                    published = published,
                    createdAt = c.str("createdAt", "date"),
                    description = c.str("description", "remarks")
                )
            )
        }
        return list.sortedByDescending { it.createdAt }
    }

    fun parseHomework(snap: DataSnapshot, myBatch: String): List<HomeworkItem> {
        val list = mutableListOf<HomeworkItem>()
        for (c in snap.children) {
            val id = c.key ?: continue
            val batch = c.str("batch", "batchName", default = "All Batches")
            if (!matchesBatch(batch, myBatch)) continue
            list.add(
                HomeworkItem(
                    id = id,
                    title = c.str("title", "topic", default = "Homework"),
                    subject = c.str("subject", default = "General"),
                    chapter = c.str("chapter"),
                    description = c.str("description", "instructions", "details"),
                    batch = batch,
                    dueDate = c.str("dueDate", "lastDate", "deadline"),
                    maxMarks = c.intVal("maxMarks", "marks", default = 20),
                    fileUrl = c.str("fileUrl", "worksheetUrl", "url", "pdfUrl"),
                    createdAt = c.str("createdAt", "date"),
                    teacherName = c.str("teacherName", "faculty", "assignedBy")
                )
            )
        }
        return list.sortedByDescending { it.createdAt }
    }

    fun parseHomeworkSubmissions(snap: DataSnapshot, studentId: String): Map<String, HomeworkSubmission> {
        val map = mutableMapOf<String, HomeworkSubmission>()
        for (hwNode in snap.children) {
            val hwId = hwNode.key ?: continue
            val subNode = hwNode.child(studentId)
            if (subNode.exists()) {
                val marksRaw = if (subNode.child("marks").exists() || subNode.child("obtainedMarks").exists()) {
                    subNode.dbl("marks", "obtainedMarks")
                } else null
                map[hwId] = HomeworkSubmission(
                    homeworkId = hwId,
                    studentId = studentId,
                    studentName = subNode.str("studentName"),
                    admNo = subNode.str("admNo"),
                    textAnswer = subNode.str("textAnswer", "answer", "note"),
                    fileUrl = subNode.str("fileUrl", "answerFile", "url"),
                    status = subNode.str("status", default = "Submitted"),
                    marks = marksRaw,
                    maxMarks = subNode.intVal("maxMarks", default = 20),
                    teacherRemark = subNode.str("teacherRemark", "remark", "feedback"),
                    submittedAt = subNode.lng("submittedAt", "createdAt")
                )
            }
        }
        return map
    }

    fun parseDoubts(snap: DataSnapshot, studentId: String): List<DoubtItem> {
        val list = mutableListOf<DoubtItem>()
        for (c in snap.children) {
            val id = c.key ?: continue
            val owner = c.str("studentId", "stuId")
            if (owner != studentId) continue
            list.add(
                DoubtItem(
                    id = id,
                    studentId = owner,
                    studentName = c.str("studentName"),
                    admNo = c.str("admNo"),
                    batch = c.str("batch"),
                    subject = c.str("subject", default = "General"),
                    chapter = c.str("chapter"),
                    questionText = c.str("questionText", "question", "text"),
                    questionImg = c.str("questionImg", "imageUrl", "fileUrl"),
                    solutionText = c.str("solutionText", "answer", "reply", "teacherReply"),
                    solutionImg = c.str("solutionImg", "answerImg", "solutionFile"),
                    teacherName = c.str("teacherName", "answeredBy", "faculty"),
                    status = c.str("status", default = "Open"),
                    createdAt = c.lng("createdAt"),
                    answeredAt = c.lng("answeredAt", "updatedAt")
                )
            )
        }
        return list.sortedByDescending { it.createdAt }
    }

    data class ParsedExamKeyItem(
        val correctIndex: Int,
        val explanation: String = "",
        val marks: Double? = null
    )

    fun parseExamKeyForTest(snap: DataSnapshot): Map<Int, ParsedExamKeyItem> {
        if (!snap.exists()) return emptyMap()
        val result = mutableMapOf<Int, ParsedExamKeyItem>()
        var fallbackIdx = 0
        for (c in snap.children) {
            val keyIdx = c.key?.toIntOrNull() ?: fallbackIdx
            val ansIdx = if (c.hasChildren()) {
                parseCorrectIndexValue(
                    c.child("ans").value
                        ?: c.child("correctIndex").value
                        ?: c.child("correctOption").value
                        ?: c.child("answer").value
                        ?: c.child("correct").value
                        ?: c.child("key").value,
                    emptyList()
                )
            } else {
                parseCorrectIndexValue(c.value, emptyList())
            }
            val exp = if (c.hasChildren()) c.str("exp", "explanation", "solution", "answerNote") else ""
            val marks = if (c.hasChildren() && c.child("marks").exists()) c.dbl("marks") else null
            if (ansIdx >= 0 || exp.isNotBlank() || marks != null) {
                result[keyIdx] = ParsedExamKeyItem(correctIndex = ansIdx, explanation = exp, marks = marks)
            }
            fallbackIdx++
        }
        return result
    }

    fun parseAllExamKeys(snap: DataSnapshot): Map<String, Map<Int, ParsedExamKeyItem>> {
        if (!snap.exists()) return emptyMap()
        val map = mutableMapOf<String, Map<Int, ParsedExamKeyItem>>()
        for (testNode in snap.children) {
            val testId = testNode.key ?: continue
            val parsed = parseExamKeyForTest(testNode)
            if (parsed.isNotEmpty()) map[testId] = parsed
        }
        return map
    }

    /**
     * Fallback extractor for legacy tests where answer keys (`ans` / `correctIndex`)
     * were stored directly inside `mcqTests/{testId}/questions` rather than `examKeys/{testId}`.
     */
    fun parseEmbeddedKeysFromTestSnapshot(testSnap: DataSnapshot): Map<Int, ParsedExamKeyItem> {
        if (!testSnap.exists()) return emptyMap()
        val defaultPos = testSnap.dbl("positiveMarks", "defaultMarks", "marksPerQuestion", "correctMarks", default = 2.0)
        val defaultNeg = testSnap.dbl("negativeMarks", "negativeMark", "negativeMarking", "wrongMarks", default = 0.0)
        val rawQuestions = mutableListOf<McqQuestion>()
        val directNodes = listOf("questions", "items", "mcqs", "questionList")
        for (qKey in directNodes) {
            val qSnap = testSnap.child(qKey)
            if (qSnap.exists() && qSnap.childrenCount > 0) {
                rawQuestions.addAll(parseMcqQuestions(qSnap, defaultPos, defaultNeg))
                break
            }
        }
        if (rawQuestions.isEmpty() && testSnap.child("sections").exists()) {
            for (sec in testSnap.child("sections").children) {
                val secName = sec.str("name", "title", default = sec.key ?: "General")
                val secQs = sec.child("questions").takeIf { it.exists() } ?: sec
                rawQuestions.addAll(parseMcqQuestions(secQs, defaultPos, defaultNeg, defaultSection = secName))
            }
        }
        val map = mutableMapOf<Int, ParsedExamKeyItem>()
        for (q in rawQuestions) {
            if (q.correctIndex >= 0) {
                map[q.originalIndex] = ParsedExamKeyItem(
                    correctIndex = q.correctIndex,
                    explanation = q.explanation,
                    marks = q.marks
                )
            }
        }
        return map
    }

    fun parseMcqTests(
        snap: DataSnapshot,
        myBatch: String,
        examKeysByTest: Map<String, Map<Int, ParsedExamKeyItem>> = emptyMap(),
        attemptedTestIds: Set<String> = emptySet()
    ): List<McqTest> {
        val list = mutableListOf<McqTest>()
        for (c in snap.children) {
            val id = c.key ?: continue
            if (id.equals("undefined", ignoreCase = true) || id.equals("null", ignoreCase = true)) continue
            val statusStr = c.str("status")
            val resultPublished = c.boolVal("resultPublished", "resultsPublished", "showResult", "publishResult", default = false)
            val published = if (c.child("published").exists()) c.boolVal("published", default = true) else true
            val hasAttempt = id in attemptedTestIds

            if (statusStr.equals("Archived", true) || statusStr.equals("Deleted", true)) {
                continue
            }
            // Keep unpublished/draft tests visible ONLY if results are published or student already attempted them
            val isDraftOnly = statusStr.equals("Draft", true) || !published
            if (isDraftOnly && !resultPublished && !hasAttempt) {
                continue
            }
            val batch = c.str("batch", "batchName", default = "All Batches")
            if (!matchesBatch(batch, myBatch)) continue

            val defaultPos = c.dbl("positiveMarks", "defaultMarks", "marksPerQuestion", "correctMarks", default = 2.0)
            val defaultNeg = c.dbl("negativeMarks", "negativeMark", "negativeMarking", "wrongMarks", default = 0.0)

            // Support questions under questions / items / mcqs / questionList OR nested inside sections
            val rawQuestions = mutableListOf<McqQuestion>()
            val directNodes = listOf("questions", "items", "mcqs", "questionList")
            for (qKey in directNodes) {
                val qSnap = c.child(qKey)
                if (qSnap.exists() && qSnap.childrenCount > 0) {
                    rawQuestions.addAll(parseMcqQuestions(qSnap, defaultPos, defaultNeg))
                    break
                }
            }
            if (rawQuestions.isEmpty() && c.child("sections").exists()) {
                for (sec in c.child("sections").children) {
                    val secName = sec.str("name", "title", default = sec.key ?: "General")
                    val secQs = sec.child("questions").takeIf { it.exists() } ?: sec
                    rawQuestions.addAll(parseMcqQuestions(secQs, defaultPos, defaultNeg, defaultSection = secName))
                }
            }

            // Security: ONLY merge examKeys into UI model once results are officially published!
            val keyMap = if (resultPublished) examKeysByTest[id].orEmpty() else emptyMap()
            val questions = rawQuestions.map { q ->
                val k = keyMap[q.originalIndex]
                if (k != null) {
                    q.copy(
                        correctIndex = if (q.correctIndex >= 0) q.correctIndex else k.correctIndex,
                        explanation = q.explanation.ifBlank { k.explanation },
                        marks = k.marks ?: q.marks
                    )
                } else {
                    if (resultPublished) q else q.copy(correctIndex = -1)
                }
            }

            if (questions.isEmpty() && !hasAttempt) continue

            val totalMarks = c.dbl("totalMarks", "maxMarks", default = 0.0).takeIf { it > 0 }
                ?: (questions.sumOf { it.marks }.takeIf { it > 0 } ?: 100.0)

            val durationMin = c.intVal("durationMinutes", "duration", "durationMin", "timeLimit", "timeMinutes", default = 60).coerceAtLeast(1)

            // Parse startAt & endAt including separate date + startTime / endTime combinations
            val baseDate = c.str("date", "examDate", "testDate")
            var startAt = c.lng("startAt", "startTime", "scheduledAt", "startTimestamp")
            if (startAt == 0L && baseDate.isNotBlank()) {
                val startClock = c.str("startTime", "time")
                startAt = parseIsoOrDateToEpoch(
                    if (startClock.isNotBlank()) "$baseDate $startClock" else baseDate
                ) ?: 0L
            }
            var endAt = c.lng("endAt", "endTime", "endTimestamp", "expiresAt")
            if (endAt == 0L && baseDate.isNotBlank()) {
                val endClock = c.str("endTime")
                if (endClock.isNotBlank()) {
                    endAt = parseIsoOrDateToEpoch("$baseDate $endClock") ?: 0L
                }
            }
            // Guard against misconfigured endAt <= startAt
            if (startAt > 0L && endAt > 0L && endAt <= startAt) {
                endAt = startAt + durationMin * 60_000L
            }

            list.add(
                McqTest(
                    id = id,
                    title = c.str("title", "name", "testName", default = "Online CBT Test"),
                    subject = c.str("subject", default = questions.firstOrNull()?.section?.ifBlank { "All Subjects" } ?: "All Subjects"),
                    batch = batch,
                    instructions = c.str("instructions", "description"),
                    durationMinutes = durationMin,
                    totalMarks = totalMarks,
                    positiveMarks = defaultPos,
                    negativeMarks = defaultNeg,
                    startAt = startAt,
                    endAt = endAt,
                    shuffleQuestions = if (c.child("shuffleQuestions").exists()) c.boolVal("shuffleQuestions", default = false) else false,
                    maxTabSwitches = c.intVal("maxTabSwitches", default = 0),
                    resultPublished = resultPublished,
                    published = published && !statusStr.equals("Draft", true),
                    questions = questions
                )
            )
        }
        return list.sortedByDescending { it.startAt }
    }

    private fun parseMcqQuestions(
        node: DataSnapshot,
        defaultMarks: Double,
        defaultNeg: Double,
        defaultSection: String = "General"
    ): List<McqQuestion> {
        val list = mutableListOf<McqQuestion>()
        var idx = 0
        for (q in node.children) {
            if (!q.hasChildren()) continue
            val qId = q.str("id", "qId", default = q.key ?: "q_$idx")
            val options = mutableListOf<String>()
            val optsNode = q.child("options").takeIf { it.exists() && it.childrenCount > 0 }
                ?: q.child("choices").takeIf { it.exists() && it.childrenCount > 0 }
            if (optsNode != null) {
                val keyedChildren = optsNode.children.toList()
                // Preserve numeric order (0,1,2,3) or alphabetical order (A,B,C,D)
                val sorted = keyedChildren.sortedWith(
                    compareBy(
                        { it.key?.toIntOrNull() ?: Int.MAX_VALUE },
                        { it.key.orEmpty() }
                    )
                )
                for (opt in sorted) {
                    val txt = if (opt.hasChildren()) {
                        opt.str("text", "label", "value")
                    } else {
                        opt.value?.toString()?.trim().orEmpty()
                    }
                    if (txt.isNotEmpty()) options.add(txt)
                }
            } else {
                val keyGroups = listOf(
                    listOf("optionA", "optionB", "optionC", "optionD"),
                    listOf("optA", "optB", "optC", "optD"),
                    listOf("opt1", "opt2", "opt3", "opt4"),
                    listOf("option1", "option2", "option3", "option4"),
                    listOf("a", "b", "c", "d"),
                    listOf("A", "B", "C", "D"),
                    listOf("o1", "o2", "o3", "o4")
                )
                for (group in keyGroups) {
                    val extracted = group.map { q.str(it) }.filter { it.isNotEmpty() }
                    if (extracted.size >= 2) {
                        options.addAll(extracted)
                        break
                    }
                }
            }

            val optionsHi = mutableListOf<String>()
            val optsHiNode = q.child("optionsHi")
            if (optsHiNode.exists()) {
                for (opt in optsHiNode.children) {
                    optionsHi.add(opt.value?.toString()?.trim().orEmpty())
                }
            }

            val text = q.str("questionText", "question", "text", "q", "title", "prompt", "questionEn", "en")
            val correctIdx = parseCorrectIndex(q, options)
            val originalIdx = q.key?.toIntOrNull() ?: idx
            if (text.isNotEmpty() && options.isNotEmpty()) {
                list.add(
                    McqQuestion(
                        id = qId,
                        originalIndex = originalIdx,
                        section = q.str("section", "subject", default = defaultSection),
                        questionText = text,
                        questionTextHi = q.str("questionTextHi", "questionHi", "hi"),
                        imageUrl = q.str("imageUrl", "img", "questionImg"),
                        options = options,
                        optionsHi = optionsHi,
                        correctIndex = correctIdx,
                        explanation = q.str("explanation", "exp", "solution", "answerNote"),
                        marks = q.dbl("marks", default = defaultMarks),
                        negativeMarks = q.dbl("negativeMarks", "negativeMark", default = defaultNeg)
                    )
                )
            }
            idx++
        }
        return list
    }

    private fun parseCorrectIndex(q: DataSnapshot, options: List<String>): Int {
        val raw = q.child("correctIndex").value
            ?: q.child("correctOption").value
            ?: q.child("answerIndex").value
            ?: q.child("correctAns").value
            ?: q.child("ans").value
            ?: q.child("answer").value
            ?: q.child("correct").value
            ?: q.child("rightOption").value
            ?: q.child("key").value
            ?: return -1
        return parseCorrectIndexValue(raw, options)
    }

    fun parseCorrectIndexValue(raw: Any?, options: List<String> = emptyList()): Int {
        if (raw == null) return -1
        val maxSize = if (options.isNotEmpty()) options.size else 5
        return when (raw) {
            is Number -> {
                val n = raw.toInt()
                when {
                    n in 0 until maxSize -> n
                    n == maxSize -> n - 1
                    else -> -1
                }
            }
            is String -> {
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) return -1
                val upper = trimmed.uppercase().removePrefix("OPTION").removePrefix("OPT").trim(' ', '_', '-')
                upper.toIntOrNull()?.let { n ->
                    return when {
                        n in 0 until maxSize -> n
                        n == maxSize -> n - 1
                        else -> -1
                    }
                }
                when (upper) {
                    "A" -> 0
                    "B" -> 1
                    "C" -> 2
                    "D" -> 3
                    "E" -> 4
                    else -> if (options.isNotEmpty()) {
                        options.indexOfFirst { it.equals(trimmed, ignoreCase = true) }
                    } else -1
                }
            }
            else -> -1
        }
    }

    fun parseExamAttempts(snap: DataSnapshot, studentId: String): Map<String, ExamAttempt> {
        val map = mutableMapOf<String, ExamAttempt>()
        for (testNode in snap.children) {
            val testId = testNode.key ?: continue
            val attemptNode = testNode.child(studentId)
            if (attemptNode.exists()) {
                val answersMap = mutableMapOf<String, Int>()
                for (a in attemptNode.child("answers").children) {
                    val qId = a.key ?: continue
                    val idx = parseCorrectIndexValue(a.value)
                    if (idx >= 0) answersMap[qId] = idx
                }
                val correct = attemptNode.intVal("correct", "correctCount")
                val wrong = attemptNode.intVal("wrong", "wrongCount")
                val unattempted = attemptNode.intVal("skipped", "unattemptedCount", "unattempted")
                val attemptedTotal = correct + wrong
                val computedAcc = if (attemptedTotal > 0) (correct.toDouble() / attemptedTotal.toDouble()) * 100.0 else 0.0
                val acc = if (attemptNode.child("accuracy").exists()) attemptNode.dbl("accuracy") else computedAcc
                val submittedMs = attemptNode.lng("submittedAtMs", "submittedAt")

                map[testId] = ExamAttempt(
                    testId = testId,
                    studentId = studentId,
                    studentName = attemptNode.str("studentName"),
                    admNo = attemptNode.str("admNo"),
                    answers = answersMap,
                    score = attemptNode.dbl("score", "objectiveScore", "marks"),
                    totalMarks = attemptNode.dbl("totalMarks"),
                    correctCount = correct,
                    wrongCount = wrong,
                    unattemptedCount = unattempted,
                    accuracy = acc,
                    tabSwitches = attemptNode.intVal("tabSwitches"),
                    timeTakenSec = attemptNode.lng("timeTakenSec"),
                    submittedAt = submittedMs,
                    status = attemptNode.str("status", "submitReason", default = "Submitted")
                )
            }
        }
        return map
    }

    fun parseResults(snap: DataSnapshot, studentId: String): List<ExamResultEntry> {
        val list = mutableListOf<ExamResultEntry>()
        for (c in snap.children) {
            val id = c.key ?: continue
            val directStu = c.str("studentId", "stuId")
            if (directStu == studentId) {
                val score = c.dbl("score", "obtainedMarks", "marks")
                val total = c.dbl("totalMarks", "maxMarks", default = 100.0).coerceAtLeast(1.0)
                val pct = c.dbl("percentage", default = (score / total) * 100.0)
                list.add(
                    ExamResultEntry(
                        id = id,
                        testId = c.str("testId", "examId", default = id),
                        testTitle = c.str("testTitle", "examName", "title", default = "Exam Result"),
                        studentId = studentId,
                        score = score,
                        totalMarks = total,
                        percentage = pct,
                        accuracy = c.dbl("accuracy", default = pct),
                        rank = c.intVal("rank"),
                        totalStudents = c.intVal("totalStudents"),
                        correctCount = c.intVal("correct", "correctCount"),
                        wrongCount = c.intVal("wrong", "wrongCount"),
                        unattemptedCount = c.intVal("skipped", "unattemptedCount", "unattempted"),
                        published = if (c.child("published").exists()) c.boolVal("published", default = true) else true,
                        date = c.str("date", "createdAt")
                    )
                )
            } else if (c.child(studentId).exists()) {
                val r = c.child(studentId)
                if (r.hasChildren()) {
                    val score = r.dbl("score", "obtainedMarks", "marks")
                    val total = r.dbl("totalMarks", "maxMarks", default = 100.0).coerceAtLeast(1.0)
                    val pct = r.dbl("percentage", default = (score / total) * 100.0)
                    list.add(
                        ExamResultEntry(
                            id = "${id}_$studentId",
                            testId = id,
                            testTitle = r.str("testTitle", "examName", "title", default = c.str("title", default = "Exam Result")),
                            studentId = studentId,
                            score = score,
                            totalMarks = total,
                            percentage = pct,
                            accuracy = r.dbl("accuracy", default = pct),
                            rank = r.intVal("rank"),
                            totalStudents = r.intVal("totalStudents"),
                            correctCount = r.intVal("correct", "correctCount"),
                            wrongCount = r.intVal("wrong", "wrongCount"),
                            unattemptedCount = r.intVal("skipped", "unattemptedCount", "unattempted"),
                            published = if (r.child("published").exists()) r.boolVal("published", default = true) else true,
                            date = r.str("date", "createdAt")
                        )
                    )
                } else {
                    // Handle Coaching Admin Panel scalar format: results/{testId}/{studentId} = 35
                    val numericScore = when (val v = r.value) {
                        is Number -> v.toDouble()
                        is String -> v.trim().toDoubleOrNull()
                        else -> null
                    }
                    if (numericScore != null) {
                        list.add(
                            ExamResultEntry(
                                id = "${id}_$studentId",
                                testId = id,
                                testTitle = c.str("title", default = id),
                                studentId = studentId,
                                score = numericScore,
                                totalMarks = 0.0, // Enriched from mcqTests / examAttempts in UI
                                percentage = 0.0,
                                accuracy = 0.0,
                                published = true,
                                date = ""
                            )
                        )
                    }
                }
            }
        }
        return list.sortedByDescending { it.date }
    }

    fun parseNotifications(snap: DataSnapshot, myBatch: String): List<NoticeItem> {
        val list = mutableListOf<NoticeItem>()
        for (c in snap.children) {
            val id = c.key ?: continue
            val batch = c.str("batch", "targetBatch", default = "All Batches")
            if (!matchesBatch(batch, myBatch)) continue
            list.add(
                NoticeItem(
                    id = id,
                    title = c.str("title", "heading", default = "Notice"),
                    message = c.str("message", "body", "description", "text"),
                    category = c.str("category", "type", default = "Notice"),
                    batch = batch,
                    date = c.str("date", "dateStr"),
                    createdAt = c.lng("createdAt", "timestamp"),
                    urgent = c.boolVal("urgent", "important", default = false)
                )
            )
        }
        return list.sortedByDescending { it.createdAt }
    }

    fun parseFeePayments(snap: DataSnapshot, studentId: String): List<FeePayment> {
        val list = mutableListOf<FeePayment>()
        for (c in snap.children) {
            val id = c.key ?: continue
            val owner = c.str("studentId", "stuId")
            if (owner != studentId) continue
            list.add(
                FeePayment(
                    id = id,
                    receiptNo = c.str("receiptNo", "receipt", default = id),
                    studentId = owner,
                    amount = c.dbl("amount", "paidAmount"),
                    mode = c.str("mode", "paymentMode", default = "Cash"),
                    date = c.str("date", "paidDate"),
                    remarks = c.str("remarks", "note"),
                    createdAt = c.lng("createdAt", "timestamp")
                )
            )
        }
        return list.sortedByDescending { it.createdAt }
    }

    fun parseLessonPlans(snap: DataSnapshot, myBatch: String): List<LessonPlanItem> {
        val list = mutableListOf<LessonPlanItem>()
        for (c in snap.children) {
            val id = c.key ?: continue
            val batch = c.str("batch", "batchName", default = "All Batches")
            if (!matchesBatch(batch, myBatch)) continue
            list.add(
                LessonPlanItem(
                    id = id,
                    subject = c.str("subject", default = "General"),
                    chapter = c.str("chapter", "unit", "title", default = "Chapter"),
                    topic = c.str("topic", "description"),
                    batch = batch,
                    status = c.str("status", default = "Planned"),
                    targetDate = c.str("targetDate", "date")
                )
            )
        }
        return list
    }

    fun parseStudyGoals(snap: DataSnapshot): List<StudyGoal> {
        val list = mutableListOf<StudyGoal>()
        for (c in snap.children) {
            val id = c.key ?: continue
            val task = c.str("task", "title")
            if (task.isEmpty()) continue
            list.add(
                StudyGoal(
                    id = id,
                    subject = c.str("subject", default = "General"),
                    task = task,
                    targetDate = c.str("targetDate", "date"),
                    done = c.boolVal("done", "completed", default = false)
                )
            )
        }
        return list.sortedBy { it.done }
    }

    fun matchesBatch(itemBatch: String, myBatch: String): Boolean {
        val cleanItem = itemBatch.trim()
        if (cleanItem.isEmpty() ||
            cleanItem.equals("All Batches", ignoreCase = true) ||
            cleanItem.equals("All", ignoreCase = true) ||
            myBatch.isBlank()
        ) {
            return true
        }
        return cleanItem.equals(myBatch.trim(), ignoreCase = true)
    }
}
