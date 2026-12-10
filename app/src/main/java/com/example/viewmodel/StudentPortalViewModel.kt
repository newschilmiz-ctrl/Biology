package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.model.InstituteMatch
import com.example.data.model.SessionData
import com.example.data.model.StudentPortalSnapshot
import com.example.data.repository.AuthLoginResult
import com.example.data.repository.StudentAuthRepository
import com.example.data.repository.StudentDataRepository
import com.example.data.session.SessionStore
import com.example.data.network.CloudinaryUploader
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthGateState { CHECKING, UNAUTHENTICATED, AUTHENTICATED }
enum class AuthMode { PASSWORD, EMAIL_OTP }

data class AuthUiState(
    val mode: AuthMode = AuthMode.PASSWORD,
    val email: String = "",
    val password: String = "",
    val otpCode: String = "",
    val otpSent: Boolean = false,
    val otpChallengeId: String = "",
    val otpMaskedEmail: String = "",
    val otpResendSeconds: Int = 0,
    val isForgotPasswordFlow: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val suggestOtpAction: Boolean = false,
    val instituteChoices: List<InstituteMatch> = emptyList(),
    val selectedInstitute: InstituteMatch? = null,
    val pendingInstituteAction: PendingInstituteAction = PendingInstituteAction.NONE,
    val showSetPasswordSheet: Boolean = false,
    val passwordSaving: Boolean = false
)

enum class PendingInstituteAction { NONE, PASSWORD_LOGIN, SEND_OTP }

class StudentPortalViewModel(
    private val sessionStore: SessionStore,
    private val authRepository: StudentAuthRepository,
    private val dataRepository: StudentDataRepository,
    private val uploader: CloudinaryUploader
) : ViewModel() {

    val session: StateFlow<SessionData> = sessionStore.sessionFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, SessionData())

    val portalState: StateFlow<StudentPortalSnapshot> = dataRepository.portalState

    private val _authGate = MutableStateFlow(AuthGateState.CHECKING)
    val authGate: StateFlow<AuthGateState> = _authGate.asStateFlow()

    private val _authUi = MutableStateFlow(AuthUiState())
    val authUi: StateFlow<AuthUiState> = _authUi.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _uploadProgress = MutableStateFlow<Float?>(null)
    val uploadProgress: StateFlow<Float?> = _uploadProgress.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private var otpTimerJob: Job? = null

    init {
        checkSavedSession()
    }

    private fun checkSavedSession() {
        viewModelScope.launch {
            _authGate.value = AuthGateState.CHECKING
            val saved = sessionStore.sessionFlow.first()
            delay(240) // Fast branded splash
            if (!saved.isLoggedIn) {
                val lastEmail = sessionStore.getLastEmail()
                if (lastEmail.isNotBlank()) {
                    _authUi.update { it.copy(email = lastEmail) }
                }
                _authGate.value = AuthGateState.UNAUTHENTICATED
                return@launch
            }

            // Optimistic instant Home launch (no waiting on slow networks)
            dataRepository.startSync(saved.tenantId, saved.studentId)
            _authGate.value = AuthGateState.AUTHENTICATED

            // Background revocation check
            launch {
                val valid = authRepository.validateSavedSession(
                    tenantId = saved.tenantId,
                    studentId = saved.studentId,
                    email = saved.email
                )
                if (valid.isFailure) {
                    val msg = valid.exceptionOrNull()?.message.orEmpty()
                    val explicitlyRevoked = msg.contains("Suspended", ignoreCase = true) ||
                        msg.contains("Disabled", ignoreCase = true) ||
                        msg.contains("Archived", ignoreCase = true) ||
                        msg.contains("Inactive", ignoreCase = true)
                    if (explicitlyRevoked) {
                        dataRepository.stopSync()
                        sessionStore.clearLoginSession()
                        val lastEmail = sessionStore.getLastEmail()
                        _authUi.value = AuthUiState(email = lastEmail, errorMessage = msg)
                        _authGate.value = AuthGateState.UNAUTHENTICATED
                    }
                }
            }
        }
    }

    // ==================== AUTH ACTIONS ====================

    fun onEmailChanged(value: String) {
        val current = _authUi.value
        if (current.otpSent) return // Prevent accidental edits while OTP is active
        _authUi.update {
            val changed = it.email.trim().lowercase() != value.trim().lowercase()
            it.copy(
                email = value,
                errorMessage = null,
                suggestOtpAction = false,
                selectedInstitute = if (changed) null else it.selectedInstitute
            )
        }
    }

    fun editOtpEmail() {
        otpTimerJob?.cancel()
        _authUi.update {
            it.copy(
                otpSent = false,
                otpCode = "",
                otpChallengeId = "",
                otpResendSeconds = 0,
                errorMessage = null,
                infoMessage = null,
                suggestOtpAction = false
            )
        }
    }

    fun clearSelectedInstitute() {
        otpTimerJob?.cancel()
        _authUi.update {
            it.copy(
                selectedInstitute = null,
                otpSent = false,
                otpCode = "",
                otpResendSeconds = 0,
                errorMessage = null,
                infoMessage = null
            )
        }
    }

    fun onPasswordChanged(value: String) {
        _authUi.update { it.copy(password = value, errorMessage = null, suggestOtpAction = false) }
    }

    fun onOtpChanged(value: String) {
        val digits = value.filter { it.isDigit() }.take(6)
        val prev = _authUi.value.otpCode
        _authUi.update { it.copy(otpCode = digits, errorMessage = null) }
        // Auto-verify immediately when 6th digit is typed or pasted
        if (digits.length == 6 && prev.length < 6 && _authUi.value.otpSent && !_authUi.value.isLoading) {
            verifyEmailOtp()
        }
    }

    fun onAuthModeChanged(mode: AuthMode) {
        _authUi.update {
            it.copy(
                mode = mode,
                isForgotPasswordFlow = false,
                errorMessage = null,
                infoMessage = null,
                suggestOtpAction = false
            )
        }
    }

    fun switchToOtpAndSend() {
        val email = _authUi.value.email.trim()
        _authUi.update {
            it.copy(
                mode = AuthMode.EMAIL_OTP,
                isForgotPasswordFlow = false,
                otpSent = false,
                otpCode = "",
                errorMessage = null,
                infoMessage = null,
                suggestOtpAction = false
            )
        }
        if (email.contains("@") && email.contains(".")) {
            sendEmailOtp()
        }
    }

    fun startForgotPasswordViaOtp() {
        val email = _authUi.value.email.trim()
        _authUi.update {
            it.copy(
                mode = AuthMode.EMAIL_OTP,
                isForgotPasswordFlow = true,
                otpSent = false,
                otpCode = "",
                errorMessage = null,
                suggestOtpAction = false,
                infoMessage = "Apna Student Email dalein aur OTP verify karke naya password set karein."
            )
        }
        if (email.contains("@") && email.contains(".")) {
            sendEmailOtp()
        }
    }

    fun dismissInstitutePicker() {
        _authUi.update {
            it.copy(
                instituteChoices = emptyList(),
                pendingInstituteAction = PendingInstituteAction.NONE
            )
        }
    }

    fun onInstituteSelected(match: InstituteMatch) {
        val action = _authUi.value.pendingInstituteAction
        _authUi.update {
            it.copy(
                selectedInstitute = match,
                instituteChoices = emptyList(),
                pendingInstituteAction = PendingInstituteAction.NONE
            )
        }
        when (action) {
            PendingInstituteAction.PASSWORD_LOGIN -> signInWithPassword(match)
            PendingInstituteAction.SEND_OTP -> sendEmailOtp(match)
            PendingInstituteAction.NONE -> Unit
        }
    }

    fun signInWithPassword(overrideMatch: InstituteMatch? = null) {
        val state = _authUi.value
        val email = state.email.trim()
        if (email.isBlank()) {
            _authUi.update { it.copy(errorMessage = "Kripya apna registered Student Email ID dalein.") }
            return
        }
        if (state.password.isBlank()) {
            _authUi.update { it.copy(errorMessage = "Kripya apna Password dalein.") }
            return
        }

        viewModelScope.launch {
            _authUi.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null, suggestOtpAction = false) }
            when (val res = authRepository.loginWithPassword(email, state.password, overrideMatch ?: state.selectedInstitute)) {
                is AuthLoginResult.Success -> {
                    dataRepository.startSync(res.tenantId, res.studentId)
                    _authUi.update {
                        it.copy(
                            isLoading = false,
                            password = "",
                            suggestOtpAction = false,
                            showSetPasswordSheet = res.needsPasswordSetup
                        )
                    }
                    _authGate.value = AuthGateState.AUTHENTICATED
                }
                is AuthLoginResult.MultipleInstitutesFound -> {
                    _authUi.update {
                        it.copy(
                            isLoading = false,
                            instituteChoices = res.matches,
                            pendingInstituteAction = PendingInstituteAction.PASSWORD_LOGIN
                        )
                    }
                }
                is AuthLoginResult.Error -> {
                    _authUi.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = res.message,
                            suggestOtpAction = res.suggestOtpLogin
                        )
                    }
                }
            }
        }
    }

    fun sendEmailOtp(overrideMatch: InstituteMatch? = null) {
        val state = _authUi.value
        val email = state.email.trim()
        if (email.isBlank()) {
            _authUi.update { it.copy(errorMessage = "Kripya apna registered Student Email ID dalein.") }
            return
        }
        val purpose = if (state.isForgotPasswordFlow) "reset_password" else "student_login"

        viewModelScope.launch {
            _authUi.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            val (result, matches) = authRepository.sendEmailOtp(
                rawEmail = email,
                purpose = purpose,
                selectedMatch = overrideMatch ?: state.selectedInstitute
            )
            if (matches != null && matches.size > 1) {
                _authUi.update {
                    it.copy(
                        isLoading = false,
                        instituteChoices = matches,
                        pendingInstituteAction = PendingInstituteAction.SEND_OTP
                    )
                }
                return@launch
            }
            if (!result.ok) {
                _authUi.update { it.copy(isLoading = false, errorMessage = result.error) }
                return@launch
            }
            val resolvedMatch = matches?.firstOrNull() ?: overrideMatch ?: state.selectedInstitute
            _authUi.update {
                it.copy(
                    isLoading = false,
                    otpSent = true,
                    otpCode = "",
                    otpChallengeId = result.challengeId,
                    otpMaskedEmail = result.maskedEmail.ifBlank { email },
                    selectedInstitute = resolvedMatch,
                    infoMessage = "6-digit OTP ${result.maskedEmail.ifBlank { email }} par bhej diya gaya hai."
                )
            }
            startOtpCooldownTimer(result.cooldownSec)
        }
    }

    fun verifyEmailOtp() {
        val state = _authUi.value
        val match = state.selectedInstitute
        if (match == null) {
            _authUi.update { it.copy(errorMessage = "Kripya pehle OTP bhejein.") }
            return
        }
        if (state.otpCode.length != 6) {
            _authUi.update { it.copy(errorMessage = "Kripya 6-digit OTP dalein.") }
            return
        }
        val purpose = if (state.isForgotPasswordFlow) "reset_password" else "student_login"

        viewModelScope.launch {
            _authUi.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = authRepository.verifyEmailOtpAndLogin(
                rawEmail = state.email,
                purpose = purpose,
                challengeId = state.otpChallengeId,
                otp = state.otpCode,
                match = match
            )) {
                is AuthLoginResult.Success -> {
                    otpTimerJob?.cancel()
                    dataRepository.startSync(res.tenantId, res.studentId)
                    _authUi.update {
                        it.copy(
                            isLoading = false,
                            otpCode = "",
                            otpSent = false,
                            showSetPasswordSheet = res.needsPasswordSetup
                        )
                    }
                    _authGate.value = AuthGateState.AUTHENTICATED
                }
                is AuthLoginResult.Error -> {
                    _authUi.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
                is AuthLoginResult.MultipleInstitutesFound -> {
                    _authUi.update { it.copy(isLoading = false, instituteChoices = res.matches) }
                }
            }
        }
    }

    private fun startOtpCooldownTimer(seconds: Int) {
        otpTimerJob?.cancel()
        otpTimerJob = viewModelScope.launch {
            for (sec in seconds downTo 0) {
                _authUi.update { it.copy(otpResendSeconds = sec) }
                if (sec > 0) delay(1000)
            }
        }
    }

    fun openSetPasswordSheet() {
        _authUi.update { it.copy(showSetPasswordSheet = true) }
    }

    fun dismissSetPasswordSheet() {
        _authUi.update { it.copy(showSetPasswordSheet = false) }
    }

    fun saveNewPassword(newPassword: String) {
        val currentSession = session.value
        if (!currentSession.isLoggedIn) return
        viewModelScope.launch {
            _authUi.update { it.copy(passwordSaving = true) }
            val result = authRepository.setStudentPassword(
                tenantId = currentSession.tenantId,
                studentId = currentSession.studentId,
                newPassword = newPassword
            )
            _authUi.update { it.copy(passwordSaving = false) }
            result.fold(
                onSuccess = {
                    _authUi.update { it.copy(showSetPasswordSheet = false) }
                    showMessage(if (session.value.lang == "hi") "पासवर्ड सफलतापूर्वक सेव हो गया।" else "Password updated successfully.")
                },
                onFailure = { err ->
                    showMessage(err.message ?: "Failed to update password.")
                }
            )
        }
    }

    // ==================== PREFERENCES & SESSION ====================

    fun toggleLanguage() {
        viewModelScope.launch {
            val next = if (session.value.lang == "hi") "en" else "hi"
            sessionStore.setLanguage(next)
        }
    }

    fun toggleDarkTheme() {
        viewModelScope.launch {
            sessionStore.setDarkTheme(!session.value.darkTheme)
        }
    }

    fun refreshPortalData() {
        viewModelScope.launch {
            _isRefreshing.value = true
            dataRepository.refreshNow()
            delay(650)
            _isRefreshing.value = false
        }
    }

    fun logout() {
        viewModelScope.launch {
            otpTimerJob?.cancel()
            dataRepository.stopSync()
            sessionStore.clearLoginSession()
            val lastEmail = sessionStore.getLastEmail()
            _authUi.value = AuthUiState(email = lastEmail)
            _authGate.value = AuthGateState.UNAUTHENTICATED
        }
    }

    // ==================== STUDENT MUTATIONS ====================

    fun toggleChapterRevised(rawKey: String, revised: Boolean) {
        viewModelScope.launch {
            dataRepository.toggleChapterRevised(rawKey, revised).onFailure {
                showMessage(it.message ?: "Could not update chapter status.")
            }
        }
    }

    fun toggleBookmark(materialId: String, currentlyBookmarked: Boolean) {
        viewModelScope.launch {
            dataRepository.toggleNoteBookmark(materialId, !currentlyBookmarked).fold(
                onSuccess = {
                    val isHi = session.value.lang == "hi"
                    val msg = if (!currentlyBookmarked) {
                        if (isHi) "नोट्स सेव लाइब्रेरी में जोड़े गए" else "Saved to your library"
                    } else {
                        if (isHi) "सेव लाइब्रेरी से हटाया गया" else "Removed from saved library"
                    }
                    showMessage(msg)
                },
                onFailure = { showMessage(it.message ?: "Bookmark update failed.") }
            )
        }
    }

    fun addStudyGoal(subject: String, task: String, targetDate: String) {
        viewModelScope.launch {
            dataRepository.addStudyGoal(subject, task, targetDate).fold(
                onSuccess = {
                    showMessage(if (session.value.lang == "hi") "नया अध्ययन लक्ष्य जोड़ा गया" else "Study goal added")
                },
                onFailure = { showMessage(it.message ?: "Could not add study goal.") }
            )
        }
    }

    fun toggleStudyGoal(goalId: String, done: Boolean) {
        viewModelScope.launch {
            dataRepository.toggleStudyGoal(goalId, done).onFailure {
                showMessage(it.message ?: "Could not update goal.")
            }
        }
    }

    fun deleteStudyGoal(goalId: String) {
        viewModelScope.launch {
            dataRepository.deleteStudyGoal(goalId).onFailure {
                showMessage(it.message ?: "Could not delete goal.")
            }
        }
    }

    fun submitHomework(
        homeworkId: String,
        textAnswer: String,
        attachmentUri: Uri?,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            var uploadedUrl = ""
            if (attachmentUri != null) {
                _uploadProgress.value = 0.05f
                val uploadRes = uploader.uploadUri(attachmentUri) { p ->
                    _uploadProgress.value = p
                }
                _uploadProgress.value = null
                uploadedUrl = uploadRes.getOrElse { err ->
                    showMessage(err.message ?: "File upload failed.")
                    onComplete(false)
                    return@launch
                }
            }

            dataRepository.submitHomework(homeworkId, textAnswer, uploadedUrl).fold(
                onSuccess = {
                    showMessage(if (session.value.lang == "hi") "होमवर्क सफलतापूर्वक सबमिट हो गया!" else "Homework submitted successfully!")
                    onComplete(true)
                },
                onFailure = { err ->
                    showMessage(err.message ?: "Submission failed.")
                    onComplete(false)
                }
            )
        }
    }

    fun askDoubt(
        subject: String,
        chapter: String,
        questionText: String,
        attachmentUri: Uri?,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            var uploadedUrl = ""
            if (attachmentUri != null) {
                _uploadProgress.value = 0.05f
                val uploadRes = uploader.uploadUri(attachmentUri) { p ->
                    _uploadProgress.value = p
                }
                _uploadProgress.value = null
                uploadedUrl = uploadRes.getOrElse { err ->
                    showMessage(err.message ?: "Attachment upload failed.")
                    onComplete(false)
                    return@launch
                }
            }

            dataRepository.askDoubt(subject, chapter, questionText, uploadedUrl).fold(
                onSuccess = {
                    showMessage(if (session.value.lang == "hi") "आपका डाउट टीचर को भेज दिया गया है!" else "Doubt sent to faculty!")
                    onComplete(true)
                },
                onFailure = { err ->
                    showMessage(err.message ?: "Could not submit doubt.")
                    onComplete(false)
                }
            )
        }
    }

    fun reopenDoubt(doubtId: String) {
        viewModelScope.launch {
            dataRepository.reopenDoubt(doubtId).fold(
                onSuccess = {
                    showMessage(if (session.value.lang == "hi") "डाउट पुनः खोला गया" else "Doubt reopened for teacher review")
                },
                onFailure = { showMessage(it.message ?: "Failed to reopen doubt.") }
            )
        }
    }

    fun requestAttendanceCorrection(
        date: String,
        newStatus: String,
        reason: String,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            dataRepository.requestAttendanceCorrection(date, newStatus, reason).fold(
                onSuccess = {
                    showMessage(if (session.value.lang == "hi") "सुधार अनुरोध भेज दिया गया" else "Attendance correction request sent")
                    onComplete(true)
                },
                onFailure = { err ->
                    showMessage(err.message ?: "Request failed.")
                    onComplete(false)
                }
            )
        }
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return StudentPortalViewModel(
                        sessionStore = container.sessionStore,
                        authRepository = container.authRepository,
                        dataRepository = container.dataRepository,
                        uploader = container.cloudinaryUploader
                    ) as T
                }
            }
    }
}
