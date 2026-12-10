package com.example.data.repository

import com.example.data.model.FirebaseRoots
import com.example.data.model.InstituteMatch
import com.example.data.model.OtpSendResult
import com.example.data.model.OtpVerifyResult
import com.example.data.model.StudentProfile
import com.example.data.model.TenantMeta
import com.example.data.network.OtpApiService
import com.example.data.repository.SnapshotParsers.str
import com.example.data.security.CryptoUtils
import com.example.data.session.SessionStore
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface DirectoryLookupResult {
    data class SingleMatch(val match: InstituteMatch) : DirectoryLookupResult
    data class MultipleInstitutesFound(val matches: List<InstituteMatch>) : DirectoryLookupResult
    data class Error(val message: String) : DirectoryLookupResult
}

sealed interface AuthLoginResult {
    data class Success(
        val tenantId: String,
        val studentId: String,
        val email: String,
        val needsPasswordSetup: Boolean,
        val tenantMeta: TenantMeta,
        val student: StudentProfile
    ) : AuthLoginResult

    data class MultipleInstitutesFound(val matches: List<InstituteMatch>) : AuthLoginResult
    data class Error(
        val message: String,
        val suggestOtpLogin: Boolean = false
    ) : AuthLoginResult
}

class StudentAuthRepository(
    private val database: FirebaseDatabase,
    private val sessionStore: SessionStore,
    private val otpApiService: OtpApiService
) {

    private val saasRoot get() = database.reference.child(FirebaseRoots.SAAS_ROOT)
    private val tenantRoot get() = database.reference.child(FirebaseRoots.TENANT_ROOT)

    suspend fun lookupEmailDirectory(rawEmail: String): DirectoryLookupResult = withContext(Dispatchers.IO) {
        val cleanEmail = CryptoUtils.normalizeEmail(rawEmail)
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return@withContext DirectoryLookupResult.Error("Kripya sahi Student Email ID dalein.")
        }

        val hash = CryptoUtils.emailHash(cleanEmail)
        val entriesSnap = runCatching {
            saasRoot.child("authDirectory").child(hash).child("entries").awaitOnce()
        }.getOrElse { err ->
            val msg = if (err is TimeoutCancellationException) {
                "Internet slow ya offline hai. Kripya network check karke dobara koshish karein."
            } else {
                "Server se connect nahi ho paya: ${err.localizedMessage ?: "Network error"}"
            }
            return@withContext DirectoryLookupResult.Error(msg)
        }

        val matches = mutableListOf<InstituteMatch>()
        for (child in entriesSnap.children) {
            val portal = child.str("portal")
            val status = child.str("status", default = "Active")
            if (!portal.equals("student", ignoreCase = true)) continue
            if (status.equals("Inactive", ignoreCase = true) || status.equals("Archived", ignoreCase = true)) {
                continue
            }
            val tenantId = child.str("tenantId")
            val accountId = child.str("accountId", "studentId")
            if (tenantId.isBlank() || accountId.isBlank()) continue

            // Enrich with coaching metadata for Institute Picker
            val coachingSnap = runCatching {
                saasRoot.child("coachings").child(tenantId).awaitOnce()
            }.getOrNull()

            val coachingName = coachingSnap?.str("name", "coachingName")
                ?.ifBlank { child.str("coachingName", "instituteName", default = tenantId) }
                ?: child.str("coachingName", "instituteName", default = tenantId)
            val city = coachingSnap?.str("city", "address").orEmpty()
            val logoUrl = coachingSnap?.str("logoUrl", "logo").orEmpty()

            matches.add(
                InstituteMatch(
                    tenantId = tenantId,
                    accountId = accountId,
                    coachingName = coachingName,
                    city = city,
                    logoUrl = logoUrl,
                    studentName = child.str("name", "studentName"),
                    batch = child.str("batch", "batchName"),
                    status = status
                )
            )
        }

        when {
            matches.isEmpty() -> DirectoryLookupResult.Error(
                "Is Email ID par koi active Student account nahi mila."
            )
            matches.size == 1 -> DirectoryLookupResult.SingleMatch(matches.first())
            else -> DirectoryLookupResult.MultipleInstitutesFound(matches)
        }
    }

    suspend fun loginWithPassword(
        rawEmail: String,
        password: String,
        selectedMatch: InstituteMatch? = null
    ): AuthLoginResult = withContext(Dispatchers.IO) {
        val cleanEmail = CryptoUtils.normalizeEmail(rawEmail)
        if (password.isBlank()) {
            return@withContext AuthLoginResult.Error("Kripya apna Password dalein.")
        }

        val match = selectedMatch ?: when (val lookup = lookupEmailDirectory(cleanEmail)) {
            is DirectoryLookupResult.SingleMatch -> lookup.match
            is DirectoryLookupResult.MultipleInstitutesFound -> {
                return@withContext AuthLoginResult.MultipleInstitutesFound(lookup.matches)
            }
            is DirectoryLookupResult.Error -> {
                return@withContext AuthLoginResult.Error(lookup.message)
            }
        }

        val validation = validateCoachingAndStudent(match.tenantId, match.accountId, cleanEmail)
        val (tenantMeta, student) = validation.getOrElse { err ->
            val msg = if (err is TimeoutCancellationException) {
                "Internet slow ya offline hai. Kripya network check karke dobara koshish karein."
            } else {
                err.message ?: "Account validation failed."
            }
            return@withContext AuthLoginResult.Error(msg)
        }

        if (student.passwordHash.isBlank()) {
            return@withContext AuthLoginResult.Error(
                message = "Aapka Password abhi set nahi hai. Email OTP se 1-tap login karein aur apna naya Password set karein.",
                suggestOtpLogin = true
            )
        }

        val verified = CryptoUtils.verifyPbkdf2Password(password, student.passwordHash)
        if (!verified) {
            return@withContext AuthLoginResult.Error(
                message = "Galat Password. Dobara check karein ya Email OTP se turant login karein.",
                suggestOtpLogin = true
            )
        }

        sessionStore.saveLoginSession(
            tenantId = match.tenantId,
            studentId = student.id,
            email = cleanEmail
        )

        AuthLoginResult.Success(
            tenantId = match.tenantId,
            studentId = student.id,
            email = cleanEmail,
            needsPasswordSetup = false,
            tenantMeta = tenantMeta,
            student = student
        )
    }

    suspend fun sendEmailOtp(
        rawEmail: String,
        purpose: String,
        selectedMatch: InstituteMatch? = null
    ): Pair<OtpSendResult, List<InstituteMatch>?> = withContext(Dispatchers.IO) {
        val cleanEmail = CryptoUtils.normalizeEmail(rawEmail)
        val match = selectedMatch ?: when (val lookup = lookupEmailDirectory(cleanEmail)) {
            is DirectoryLookupResult.SingleMatch -> lookup.match
            is DirectoryLookupResult.MultipleInstitutesFound -> {
                return@withContext Pair(
                    OtpSendResult(ok = false, error = "Select coaching institute"),
                    lookup.matches
                )
            }
            is DirectoryLookupResult.Error -> {
                return@withContext Pair(OtpSendResult(ok = false, error = lookup.message), null)
            }
        }

        val validation = validateCoachingAndStudent(match.tenantId, match.accountId, cleanEmail)
        val (tenantMeta, _) = validation.getOrElse { err ->
            val msg = if (err is TimeoutCancellationException) {
                "Internet slow ya offline hai. Kripya network check karke dobara koshish karein."
            } else {
                err.message ?: "Account validation failed."
            }
            return@withContext Pair(
                OtpSendResult(ok = false, error = msg),
                null
            )
        }

        val scriptUrl = fetchOtpScriptUrl()
        if (scriptUrl.isBlank()) {
            return@withContext Pair(
                OtpSendResult(ok = false, error = "OTP server URL configure nahi hai. Coaching admin se sampark karein."),
                null
            )
        }

        val sendResult = otpApiService.sendOtp(
            scriptUrl = scriptUrl,
            email = cleanEmail,
            purpose = purpose,
            instituteName = tenantMeta.name
        )
        Pair(sendResult, listOf(match))
    }

    suspend fun verifyEmailOtpAndLogin(
        rawEmail: String,
        purpose: String,
        challengeId: String,
        otp: String,
        match: InstituteMatch
    ): AuthLoginResult = withContext(Dispatchers.IO) {
        val cleanEmail = CryptoUtils.normalizeEmail(rawEmail)
        val scriptUrl = fetchOtpScriptUrl()
        if (scriptUrl.isBlank()) {
            return@withContext AuthLoginResult.Error("OTP server URL configure nahi hai.")
        }

        val verifyResult: OtpVerifyResult = otpApiService.verifyOtp(
            scriptUrl = scriptUrl,
            email = cleanEmail,
            purpose = purpose,
            challengeId = challengeId,
            otp = otp
        )

        if (!verifyResult.ok || !verifyResult.verified) {
            return@withContext AuthLoginResult.Error(
                verifyResult.error.ifBlank { "Galat ya expired OTP. Kripya dobara koshish karein." }
            )
        }

        val validation = validateCoachingAndStudent(match.tenantId, match.accountId, cleanEmail)
        val (tenantMeta, student) = validation.getOrElse { err ->
            return@withContext AuthLoginResult.Error(err.message ?: "Account validation failed.")
        }

        sessionStore.saveLoginSession(
            tenantId = match.tenantId,
            studentId = student.id,
            email = cleanEmail
        )

        AuthLoginResult.Success(
            tenantId = match.tenantId,
            studentId = student.id,
            email = cleanEmail,
            needsPasswordSetup = student.passwordHash.isBlank() || purpose == "reset_password",
            tenantMeta = tenantMeta,
            student = student
        )
    }

    suspend fun setStudentPassword(
        tenantId: String,
        studentId: String,
        newPassword: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(newPassword.length >= 6) { "Password kam se kam 6 characters ka hona chahiye." }
            val hash = CryptoUtils.createPbkdf2PasswordHash(newPassword)
            tenantRoot.child(tenantId)
                .child("students")
                .child(studentId)
                .child("passwordHash")
                .setValueAwait(hash)
        }
    }

    suspend fun validateSavedSession(
        tenantId: String,
        studentId: String,
        email: String
    ): Result<Pair<TenantMeta, StudentProfile>> = withContext(Dispatchers.IO) {
        validateCoachingAndStudent(tenantId, studentId, email)
    }

    private suspend fun validateCoachingAndStudent(
        tenantId: String,
        accountId: String,
        cleanEmail: String
    ): Result<Pair<TenantMeta, StudentProfile>> = runCatching {
        val coachingSnap = saasRoot.child("coachings").child(tenantId).awaitOnce()
        require(coachingSnap.exists()) { "Coaching institute record nahi mila." }
        val tenantMeta = SnapshotParsers.parseTenantMeta(tenantId, coachingSnap)
        require(!tenantMeta.status.equals("Suspended", ignoreCase = true)) {
            "Is Coaching ka portal abhi Suspended hai. Admin se sampark karein."
        }

        var studentSnap = tenantRoot.child(tenantId).child("students").child(accountId).awaitOnce()
        var resolvedStudentId = accountId

        // Fallback scan by email if student key moved
        if (!studentSnap.exists() && cleanEmail.isNotBlank()) {
            val allStudents = tenantRoot.child(tenantId).child("students").awaitOnce()
            for (candidate in allStudents.children) {
                val candEmail = CryptoUtils.normalizeEmail(candidate.str("email", "studentEmail"))
                if (candEmail == cleanEmail) {
                    studentSnap = candidate
                    resolvedStudentId = candidate.key ?: accountId
                    break
                }
            }
        }

        require(studentSnap.exists()) { "Student profile is coaching mein nahi mila." }
        val student = SnapshotParsers.parseStudentProfile(resolvedStudentId, studentSnap)

        require(!student.status.equals("Archived", ignoreCase = true) &&
            !student.status.equals("Inactive", ignoreCase = true)) {
            "Aapka Student account Inactive ya Archived hai."
        }
        require(!student.appAccess.equals("Disabled", ignoreCase = true)) {
            "Aapka App Access disable kiya gaya hai. Coaching office se sampark karein."
        }

        Pair(tenantMeta, student)
    }

    private suspend fun fetchOtpScriptUrl(): String {
        return runCatching {
            val snap = saasRoot.child("settings").child("emailOtp").child("scriptUrl").awaitOnce()
            snap.value?.toString()?.trim().orEmpty()
        }.getOrDefault("")
    }
}

suspend fun com.google.firebase.database.Query.awaitOnce(timeoutMs: Long = 12_000L): DataSnapshot =
    withTimeout(timeoutMs) {
        suspendCancellableCoroutine { cont ->
            get().addOnSuccessListener { snapshot ->
                if (cont.isActive) cont.resume(snapshot)
            }.addOnFailureListener { exc ->
                if (cont.isActive) cont.resumeWithException(exc)
            }
        }
    }

suspend fun com.google.firebase.database.DatabaseReference.setValueAwait(
    value: Any?,
    timeoutMs: Long = 15_000L
): Unit = withTimeout(timeoutMs) {
    suspendCancellableCoroutine { cont ->
        setValue(value).addOnSuccessListener {
            if (cont.isActive) cont.resume(Unit)
        }.addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
    }
}

suspend fun com.google.firebase.database.DatabaseReference.updateChildrenAwait(
    updates: Map<String, Any?>,
    timeoutMs: Long = 15_000L
): Unit = withTimeout(timeoutMs) {
    suspendCancellableCoroutine { cont ->
        updateChildren(updates).addOnSuccessListener {
            if (cont.isActive) cont.resume(Unit)
        }.addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
    }
}
