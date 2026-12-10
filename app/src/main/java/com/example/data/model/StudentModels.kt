package com.example.data.model

object FirebaseRoots {
    const val RTDB_URL = "https://coinapp-aba24-default-rtdb.firebaseio.com"
    const val SAAS_ROOT = "edusaas_v1"
    const val TENANT_ROOT = "edusaas_tenants"
}

data class SessionData(
    val tenantId: String = "",
    val studentId: String = "",
    val email: String = "",
    val lang: String = "en",
    val darkTheme: Boolean = false
) {
    val isLoggedIn: Boolean get() = tenantId.isNotBlank() && studentId.isNotBlank()
}

data class InstituteMatch(
    val tenantId: String,
    val accountId: String,
    val coachingName: String = "",
    val city: String = "",
    val logoUrl: String = "",
    val studentName: String = "",
    val batch: String = "",
    val status: String = "Active"
)

data class TenantMeta(
    val id: String = "",
    val name: String = "You Nex Coaching",
    val city: String = "",
    val mobile: String = "",
    val logoUrl: String = "",
    val status: String = "Active",
    val planId: String = "",
    val planName: String = "",
    val activeFeatures: Map<String, Boolean> = emptyMap(),
    val featureOverrides: Map<String, Boolean> = emptyMap()
)

data class SaasPlan(
    val id: String = "",
    val name: String = "",
    val features: Map<String, Boolean> = emptyMap()
)

data class StudentProfile(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val mobile: String = "",
    val admNo: String = "",
    val rollNo: String = "",
    val batch: String = "",
    val course: String = "",
    val photoUrl: String = "",
    val father: String = "",
    val parentMobile: String = "",
    val status: String = "Active",
    val appAccess: String = "Enabled",
    val passwordHash: String = "",
    val totalFee: Double = 0.0,
    val discount: Double = 0.0,
    val paidFee: Double = 0.0
) {
    val displayRoll: String get() = rollNo.ifBlank { admNo.ifBlank { id } }
    val netFee: Double get() = maxOf(0.0, totalFee - discount)
    val dueFee: Double get() = maxOf(0.0, netFee - paidFee)
}

data class CourseItem(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val duration: String = ""
)

data class BatchItem(
    val id: String = "",
    val name: String = "",
    val course: String = "",
    val timing: String = "",
    val faculty: String = ""
)

data class TimetableEntry(
    val id: String = "",
    val day: String = "",
    val time: String = "",
    val subject: String = "",
    val faculty: String = "",
    val room: String = "",
    val batch: String = "",
    val status: String = "Scheduled"
)

data class AttendanceRecord(
    val id: String = "",
    val date: String = "",
    val status: String = "", // Present, Absent, Late, Leave
    val batch: String = "",
    val markedAt: String = "",
    val remarks: String = ""
)

data class StudyMaterial(
    val id: String = "",
    val title: String = "",
    val subject: String = "General",
    val chapter: String = "",
    val fileUrl: String = "",
    val type: String = "PDF",
    val batch: String = "All Batches",
    val published: Boolean = true,
    val createdAt: String = "",
    val description: String = ""
)

data class HomeworkItem(
    val id: String = "",
    val title: String = "",
    val subject: String = "General",
    val chapter: String = "",
    val description: String = "",
    val batch: String = "All Batches",
    val dueDate: String = "",
    val maxMarks: Int = 20,
    val fileUrl: String = "",
    val createdAt: String = "",
    val teacherName: String = ""
)

data class HomeworkSubmission(
    val homeworkId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val admNo: String = "",
    val textAnswer: String = "",
    val fileUrl: String = "",
    val status: String = "Submitted", // Submitted, Checked
    val marks: Double? = null,
    val maxMarks: Int = 20,
    val teacherRemark: String = "",
    val submittedAt: Long = 0L
)

data class DoubtItem(
    val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val admNo: String = "",
    val batch: String = "",
    val subject: String = "",
    val chapter: String = "",
    val questionText: String = "",
    val questionImg: String = "",
    val solutionText: String = "",
    val solutionImg: String = "",
    val teacherName: String = "",
    val status: String = "Open", // Open, Answered, Resolved, Reopened
    val createdAt: Long = 0L,
    val answeredAt: Long = 0L
)

enum class ExamPhase { UPCOMING, LIVE, ENDED }

enum class QuestionVisitState {
    NOT_VISITED,
    NOT_ANSWERED,
    ANSWERED,
    MARKED_FOR_REVIEW,
    ANSWERED_AND_MARKED
}

data class McqQuestion(
    val id: String = "",
    val originalIndex: Int = 0,
    val section: String = "General",
    val questionText: String = "",
    val questionTextHi: String = "",
    val imageUrl: String = "",
    val options: List<String> = emptyList(),
    val optionsHi: List<String> = emptyList(),
    val correctIndex: Int = -1, // Stripped in runner; merged from examKeys only on published review or submit evaluation
    val explanation: String = "",
    val marks: Double = 1.0,
    val negativeMarks: Double = 0.0
)

data class McqTest(
    val id: String = "",
    val title: String = "",
    val subject: String = "All Subjects",
    val batch: String = "All Batches",
    val instructions: String = "",
    val durationMinutes: Int = 60,
    val totalMarks: Double = 100.0,
    val positiveMarks: Double = 2.0,
    val negativeMarks: Double = 0.5,
    val startAt: Long = 0L,
    val endAt: Long = 0L,
    val shuffleQuestions: Boolean = true,
    val maxTabSwitches: Int = 0,
    val resultPublished: Boolean = false,
    val published: Boolean = true,
    val questions: List<McqQuestion> = emptyList()
)

data class ExamAttempt(
    val testId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val admNo: String = "",
    val answers: Map<String, Int> = emptyMap(),
    val score: Double = 0.0,
    val totalMarks: Double = 0.0,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val unattemptedCount: Int = 0,
    val accuracy: Double = 0.0,
    val tabSwitches: Int = 0,
    val timeTakenSec: Long = 0L,
    val submittedAt: Long = 0L,
    val status: String = "Submitted"
)

data class ExamResultEntry(
    val id: String = "",
    val testId: String = "",
    val testTitle: String = "",
    val studentId: String = "",
    val score: Double = 0.0,
    val totalMarks: Double = 100.0,
    val percentage: Double = 0.0,
    val accuracy: Double = 0.0,
    val rank: Int = 0,
    val totalStudents: Int = 0,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val unattemptedCount: Int = 0,
    val published: Boolean = true,
    val date: String = ""
)

data class NoticeItem(
    val id: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "General",
    val batch: String = "All Batches",
    val date: String = "",
    val createdAt: Long = 0L,
    val urgent: Boolean = false
)

data class FeePayment(
    val id: String = "",
    val receiptNo: String = "",
    val studentId: String = "",
    val amount: Double = 0.0,
    val mode: String = "Cash",
    val date: String = "",
    val remarks: String = "",
    val createdAt: Long = 0L
)

data class LessonPlanItem(
    val id: String = "",
    val subject: String = "General",
    val chapter: String = "",
    val topic: String = "",
    val batch: String = "All Batches",
    val status: String = "Planned",
    val targetDate: String = ""
)

data class StudyGoal(
    val id: String = "",
    val subject: String = "",
    val task: String = "",
    val targetDate: String = "",
    val done: Boolean = false
)

data class OtpSendResult(
    val ok: Boolean,
    val challengeId: String = "",
    val maskedEmail: String = "",
    val expiresInSec: Int = 300,
    val cooldownSec: Int = 45,
    val error: String = ""
)

data class OtpVerifyResult(
    val ok: Boolean,
    val verified: Boolean = false,
    val verificationToken: String = "",
    val error: String = ""
)

data class StudentPortalSnapshot(
    val isLoading: Boolean = true,
    val tenantMeta: TenantMeta = TenantMeta(),
    val saasPlans: Map<String, SaasPlan> = emptyMap(),
    val student: StudentProfile = StudentProfile(),
    val courses: List<CourseItem> = emptyList(),
    val batches: List<BatchItem> = emptyList(),
    val timetable: List<TimetableEntry> = emptyList(),
    val attendance: List<AttendanceRecord> = emptyList(),
    val materials: List<StudyMaterial> = emptyList(),
    val homework: List<HomeworkItem> = emptyList(),
    val homeworkSubmissions: Map<String, HomeworkSubmission> = emptyMap(),
    val doubts: List<DoubtItem> = emptyList(),
    val mcqTests: List<McqTest> = emptyList(),
    val examAttempts: Map<String, ExamAttempt> = emptyMap(),
    val results: List<ExamResultEntry> = emptyList(),
    val notifications: List<NoticeItem> = emptyList(),
    val feePayments: List<FeePayment> = emptyList(),
    val lessonPlans: List<LessonPlanItem> = emptyList(),
    val revisedChapters: Map<String, Boolean> = emptyMap(),
    val bookmarkedMaterialIds: Set<String> = emptySet(),
    val studyGoals: List<StudyGoal> = emptyList(),
    val errorMessage: String? = null
) {
    fun hasInstituteFeature(featureKey: String): Boolean {
        tenantMeta.featureOverrides[featureKey]?.let { return it }
        tenantMeta.activeFeatures[featureKey]?.let { return it }
        val plan = saasPlans[tenantMeta.planId]
        if (plan != null) {
            plan.features[featureKey]?.let { return it }
        }
        return false
    }

    val dueFee: Double get() = student.dueFee

    val isFeeLocked: Boolean
        get() = hasInstituteFeature("fee_defaulter_lock") && dueFee > 0.0

    val attendancePercent: Int
        get() {
            if (attendance.isEmpty()) return 0
            val presentCount = attendance.count {
                it.status.equals("Present", ignoreCase = true) ||
                    it.status.equals("P", ignoreCase = true) ||
                    it.status.equals("Late", ignoreCase = true)
            }
            return ((presentCount.toDouble() / attendance.size) * 100.0).toInt()
        }

    val pendingHomeworkCount: Int
        get() = homework.count { hw -> !homeworkSubmissions.containsKey(hw.id) }

    val syllabusProgressPercent: Int
        get() {
            if (lessonPlans.isEmpty()) return 0
            val done = lessonPlans.count { item ->
                val key = com.example.data.security.CryptoUtils.sanitizeFirebaseKey("${item.subject}_${item.chapter}")
                revisedChapters[key] == true || revisedChapters[item.id] == true
            }
            return ((done.toDouble() / lessonPlans.size) * 100.0).toInt()
        }
}
