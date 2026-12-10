package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.data.model.HomeworkItem
import com.example.data.model.InstituteMatch
import com.example.data.model.McqTest
import com.example.data.model.StudyMaterial
import com.example.ui.components.EmptyStateCard
import com.example.ui.i18n.LocalStrings
import com.example.ui.i18n.ProvideBilingualStrings
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CbtExamRunnerScreen
import com.example.ui.screens.DigitalQrIdCard
import com.example.ui.screens.ExamsAndResultsScreen
import com.example.ui.screens.ExpandableNoticeCard
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.HomeworkAndDoubtsScreen
import com.example.ui.screens.InAppPdfViewerScreen
import com.example.ui.screens.PdfViewerTarget
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProfileSubSection
import com.example.ui.screens.SetPasswordBottomSheet
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StudyHubScreen
import com.example.ui.theme.LocalYouNexColors
import com.example.ui.theme.YouNexStudentTheme
import com.example.util.OfflineNoteRecord
import com.example.util.QrAndPdfUtils
import com.example.viewmodel.AuthGateState
import com.example.viewmodel.CbtExamViewModel
import com.example.viewmodel.StudentPortalViewModel

private enum class MainTab(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", Icons.Rounded.Home, Icons.Outlined.Home),
    STUDY("study", Icons.AutoMirrored.Rounded.MenuBook, Icons.AutoMirrored.Outlined.MenuBook),
    WORK("work", Icons.AutoMirrored.Rounded.Assignment, Icons.AutoMirrored.Outlined.Assignment),
    EXAMS("exams", Icons.Rounded.Quiz, Icons.Outlined.Quiz),
    PROFILE("profile", Icons.Rounded.Person, Icons.Outlined.Person)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as YouNexApp).container

        setContent {
            val portalVm: StudentPortalViewModel = viewModel(
                factory = StudentPortalViewModel.factory(container)
            )
            val cbtVm: CbtExamViewModel = viewModel(
                factory = CbtExamViewModel.factory(container)
            )

            val session by portalVm.session.collectAsStateWithLifecycle()
            val authGate by portalVm.authGate.collectAsStateWithLifecycle()
            val authUi by portalVm.authUi.collectAsStateWithLifecycle()
            val portalState by portalVm.portalState.collectAsStateWithLifecycle()
            val cbtState by cbtVm.state.collectAsStateWithLifecycle()
            val snackbarMsg by portalVm.snackbarMessage.collectAsStateWithLifecycle()
            val uploadProgress by portalVm.uploadProgress.collectAsStateWithLifecycle()
            val isRefreshing by portalVm.isRefreshing.collectAsStateWithLifecycle()
            val isOnline by portalVm.isOnline.collectAsStateWithLifecycle()
            val offlineNotes by portalVm.offlineNotes.collectAsStateWithLifecycle()
            val downloadingMaterialIds by portalVm.downloadingMaterialIds.collectAsStateWithLifecycle()
            val activeReminderKeys by portalVm.activeReminderKeys.collectAsStateWithLifecycle()
            val availableInstitutes by portalVm.availableInstitutes.collectAsStateWithLifecycle()
            val isLoadingInstitutes by portalVm.isLoadingInstitutes.collectAsStateWithLifecycle()
            val photoUploading by portalVm.photoUploading.collectAsStateWithLifecycle()

            var activePdfTarget by remember { mutableStateOf<PdfViewerTarget?>(null) }
            var pendingReminderAction by remember { mutableStateOf<(() -> Unit)?>(null) }

            DisposableEffect(session.darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (session.darkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (session.darkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            YouNexStudentTheme(darkTheme = session.darkTheme) {
                ProvideBilingualStrings(lang = session.lang) {
                    val context = LocalContext.current
                    val strings = LocalStrings.current

                    val notifPermissionLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestPermission()
                    ) { granted ->
                        if (granted) {
                            pendingReminderAction?.invoke()
                        } else {
                            portalVm.showMessage(
                                if (strings.isHindi) "रिमाइंडर पाने के लिए नोटिफिकेशन अनुमति चालू करें।"
                                else "Allow notifications to receive exam & homework reminders."
                            )
                        }
                        pendingReminderAction = null
                    }

                    fun runWithNotificationPermission(action: () -> Unit) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                pendingReminderAction = action
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                return
                            }
                        }
                        action()
                    }

                    fun triggerPublicPdfDownload(title: String, url: String) {
                        QrAndPdfUtils.downloadNoteToDevice(context, title, url).fold(
                            onSuccess = {
                                portalVm.showMessage(
                                    if (strings.isHindi) "नोट्स डाउनलोड शुरू हो गया (Downloads फ़ोल्डर में सहेजा जाएगा)।"
                                    else "Downloading note to Downloads folder..."
                                )
                            },
                            onFailure = { err ->
                                portalVm.showMessage(
                                    err.message ?: if (strings.isHindi) "डाउनलोड विफल हुआ।" else "Download failed."
                                )
                            }
                        )
                    }

                    when (authGate) {
                        AuthGateState.CHECKING -> SplashScreen()

                        AuthGateState.UNAUTHENTICATED -> AuthScreen(
                            uiState = authUi,
                            isDarkTheme = session.darkTheme,
                            onEmailChanged = portalVm::onEmailChanged,
                            onPasswordChanged = portalVm::onPasswordChanged,
                            onOtpChanged = portalVm::onOtpChanged,
                            onModeChanged = portalVm::onAuthModeChanged,
                            onSignInPassword = { portalVm.signInWithPassword() },
                            onSendOtp = { portalVm.sendEmailOtp() },
                            onVerifyOtp = portalVm::verifyEmailOtp,
                            onForgotPassword = portalVm::startForgotPasswordViaOtp,
                            onSwitchToOtpAndSend = portalVm::switchToOtpAndSend,
                            onEditOtpEmail = portalVm::editOtpEmail,
                            onClearSelectedInstitute = portalVm::clearSelectedInstitute,
                            onSelectInstitute = portalVm::onInstituteSelected,
                            onDismissInstitutePicker = portalVm::dismissInstitutePicker,
                            onToggleLanguage = portalVm::toggleLanguage,
                            onToggleTheme = portalVm::toggleDarkTheme
                        )

                        AuthGateState.AUTHENTICATED -> {
                            val pdf = activePdfTarget
                            when {
                                cbtState.test != null -> {
                                    CbtExamRunnerScreen(
                                        state = cbtState,
                                        onAcceptInstructions = cbtVm::setInstructionsAccepted,
                                        onStartRunner = cbtVm::startCbtRunner,
                                        onSelectOption = cbtVm::selectOption,
                                        onClearResponse = cbtVm::clearCurrentResponse,
                                        onPreviousQuestion = cbtVm::previousQuestion,
                                        onMarkForReviewNext = cbtVm::markForReviewAndNext,
                                        onSaveAndNext = cbtVm::saveAndNext,
                                        onJumpToQuestion = cbtVm::goToQuestion,
                                        onSelectSection = cbtVm::selectSection,
                                        onToggleLanguage = portalVm::toggleLanguage,
                                        onRecordTabSwitch = cbtVm::recordTabSwitch,
                                        onSubmitExam = { cbtVm.submitExam(autoSubmitted = false) },
                                        onExit = cbtVm::closeExam
                                    )
                                }

                                pdf != null -> {
                                    InAppPdfViewerScreen(
                                        target = pdf,
                                        onDownloadClick = { triggerPublicPdfDownload(pdf.title, pdf.url) },
                                        onClose = { activePdfTarget = null }
                                    )
                                }

                                else -> {
                                    MainStudentScaffold(
                                        snapshot = portalState,
                                        isOnline = isOnline,
                                        offlineNotes = offlineNotes,
                                        downloadingMaterialIds = downloadingMaterialIds,
                                        activeReminderKeys = activeReminderKeys,
                                        availableInstitutes = availableInstitutes,
                                        isLoadingInstitutes = isLoadingInstitutes,
                                        photoUploading = photoUploading,
                                        isDarkTheme = session.darkTheme,
                                        isRefreshing = isRefreshing,
                                        uploadProgress = uploadProgress,
                                        snackbarMessage = snackbarMsg,
                                        showSetPasswordSheet = authUi.showSetPasswordSheet,
                                        passwordSaving = authUi.passwordSaving,
                                        onConsumeSnackbar = portalVm::consumeSnackbar,
                                        onRefresh = portalVm::refreshPortalData,
                                        onToggleLanguage = portalVm::toggleLanguage,
                                        onToggleDarkTheme = portalVm::toggleDarkTheme,
                                        onOpenPdfInApp = { target -> activePdfTarget = target },
                                        onDownloadNoteOffline = portalVm::downloadMaterialOffline,
                                        onDeleteOfflineNote = portalVm::deleteOfflineNote,
                                        onToggleBookmark = portalVm::toggleBookmark,
                                        onToggleChapterRevised = portalVm::toggleChapterRevised,
                                        onAddStudyGoal = portalVm::addStudyGoal,
                                        onToggleStudyGoal = portalVm::toggleStudyGoal,
                                        onDeleteStudyGoal = portalVm::deleteStudyGoal,
                                        onToggleHomeworkReminder = { hw ->
                                            runWithNotificationPermission { portalVm.toggleHomeworkReminder(hw) }
                                        },
                                        onSubmitHomework = portalVm::submitHomework,
                                        onAskDoubt = portalVm::askDoubt,
                                        onReopenDoubt = portalVm::reopenDoubt,
                                        onOpenExam = { test -> cbtVm.openExam(test, session.studentId) },
                                        onToggleExamReminder = { test ->
                                            runWithNotificationPermission { portalVm.toggleExamReminder(test) }
                                        },
                                        onRefreshInstitutes = { portalVm.loadAvailableInstitutes() },
                                        onSwitchInstitute = portalVm::switchInstitute,
                                        onUpdateStudentPhoto = portalVm::updateStudentPhoto,
                                        onRequestAttendanceCorrection = portalVm::requestAttendanceCorrection,
                                        onOpenSetPassword = portalVm::openSetPasswordSheet,
                                        onDismissSetPassword = portalVm::dismissSetPasswordSheet,
                                        onSaveNewPassword = portalVm::saveNewPassword,
                                        onLogout = portalVm::logout,
                                        onShowMessage = portalVm::showMessage
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainStudentScaffold(
    snapshot: com.example.data.model.StudentPortalSnapshot,
    isOnline: Boolean,
    offlineNotes: List<OfflineNoteRecord>,
    downloadingMaterialIds: Set<String>,
    activeReminderKeys: Set<String>,
    availableInstitutes: List<InstituteMatch>,
    isLoadingInstitutes: Boolean,
    photoUploading: Boolean,
    isDarkTheme: Boolean,
    isRefreshing: Boolean,
    uploadProgress: Float?,
    snackbarMessage: String?,
    showSetPasswordSheet: Boolean,
    passwordSaving: Boolean,
    onConsumeSnackbar: () -> Unit,
    onRefresh: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleDarkTheme: () -> Unit,
    onOpenPdfInApp: (PdfViewerTarget) -> Unit,
    onDownloadNoteOffline: (StudyMaterial) -> Unit,
    onDeleteOfflineNote: (String) -> Unit,
    onToggleBookmark: (String, Boolean) -> Unit,
    onToggleChapterRevised: (String, Boolean) -> Unit,
    onAddStudyGoal: (String, String, String) -> Unit,
    onToggleStudyGoal: (String, Boolean) -> Unit,
    onDeleteStudyGoal: (String) -> Unit,
    onToggleHomeworkReminder: (HomeworkItem) -> Unit,
    onSubmitHomework: (String, String, Uri?, (Boolean) -> Unit) -> Unit,
    onAskDoubt: (String, String, String, Uri?, (Boolean) -> Unit) -> Unit,
    onReopenDoubt: (String) -> Unit,
    onOpenExam: (McqTest) -> Unit,
    onToggleExamReminder: (McqTest) -> Unit,
    onRefreshInstitutes: () -> Unit,
    onSwitchInstitute: (InstituteMatch, (Boolean) -> Unit) -> Unit,
    onUpdateStudentPhoto: (Uri) -> Unit,
    onRequestAttendanceCorrection: (String, String, String, (Boolean) -> Unit) -> Unit,
    onOpenSetPassword: () -> Unit,
    onDismissSetPassword: () -> Unit,
    onSaveNewPassword: (String) -> Unit,
    onLogout: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var studyInitialTab by remember { mutableIntStateOf(0) }
    var workInitialTab by remember { mutableIntStateOf(0) }
    var examsInitialTab by remember { mutableIntStateOf(0) }
    var profileSubSection by remember { mutableStateOf(ProfileSubSection.MENU) }
    var showQrIdSheet by remember { mutableStateOf(false) }
    var showNoticesSheet by remember { mutableStateOf(false) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    // Non-Home tabs return to Home first
    BackHandler(enabled = currentTab != MainTab.HOME) {
        currentTab = MainTab.HOME
    }

    // Double-Back to Exit on Home Tab
    BackHandler(enabled = currentTab == MainTab.HOME) {
        val now = System.currentTimeMillis()
        if (now - lastBackPressMs < 2000L) {
            (context as? ComponentActivity)?.finish()
        } else {
            lastBackPressMs = now
            onShowMessage(
                if (s.isHindi) "बाहर निकलने के लिए फिर से बैक दबाएं"
                else "Press back again to exit"
            )
        }
    }

    LaunchedEffect(snackbarMessage) {
        if (!snackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMessage)
            onConsumeSnackbar()
        }
    }

    fun tabLabel(tab: MainTab): String = when (tab) {
        MainTab.HOME -> s.navHome
        MainTab.STUDY -> s.navStudy
        MainTab.WORK -> s.navWork
        MainTab.EXAMS -> s.navExams
        MainTab.PROFILE -> s.navProfile
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail) {
                NavigationRail(
                    containerColor = ext.cardSurface,
                    modifier = Modifier.fillMaxHeight().statusBarsPadding()
                ) {
                    MainTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                currentTab = tab
                                if (tab == MainTab.PROFILE) profileSubSection = ProfileSubSection.MENU
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tabLabel(tab)
                                )
                            },
                            label = { Text(tabLabel(tab)) }
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        StudentTopAppBar(
                            instituteName = snapshot.tenantMeta.name.ifBlank { "You Nex Student" },
                            logoUrl = snapshot.tenantMeta.logoUrl,
                            studentPhotoUrl = snapshot.student.photoUrl,
                            studentInitial = snapshot.student.name.firstOrNull()?.uppercase() ?: "S",
                            noticeCount = snapshot.notifications.size,
                            isHindi = s.isHindi,
                            isDarkTheme = isDarkTheme,
                            onToggleLanguage = onToggleLanguage,
                            onToggleDarkTheme = onToggleDarkTheme,
                            onOpenNotices = { showNoticesSheet = true },
                            onOpenProfile = {
                                profileSubSection = ProfileSubSection.MENU
                                currentTab = MainTab.PROFILE
                            }
                        )
                        AnimatedVisibility(
                            visible = !isOnline,
                            enter = expandVertically(),
                            exit = shrinkVertically()
                        ) {
                            LiveOfflineStatusBanner(isHindi = s.isHindi)
                        }
                    }
                },
                bottomBar = {
                    if (!useNavRail) {
                        CompactStudentBottomBar(
                            currentTab = currentTab,
                            labelFor = ::tabLabel,
                            onSelectTab = { tab ->
                                currentTab = tab
                                if (tab == MainTab.PROFILE) profileSubSection = ProfileSubSection.MENU
                            }
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (currentTab) {
                        MainTab.HOME -> HomeDashboardScreen(
                            snapshot = snapshot,
                            isRefreshing = isRefreshing,
                            onRefresh = onRefresh,
                            onOpenQrId = { showQrIdSheet = true },
                            onOpenStudyNotes = {
                                studyInitialTab = 0
                                currentTab = MainTab.STUDY
                            },
                            onOpenSyllabus = {
                                studyInitialTab = 1
                                currentTab = MainTab.STUDY
                            },
                            onOpenHomework = {
                                workInitialTab = 0
                                currentTab = MainTab.WORK
                            },
                            onOpenDoubts = {
                                workInitialTab = 1
                                currentTab = MainTab.WORK
                            },
                            onOpenExams = {
                                examsInitialTab = 0
                                currentTab = MainTab.EXAMS
                            },
                            onOpenResults = {
                                examsInitialTab = 1
                                currentTab = MainTab.EXAMS
                            },
                            onOpenAttendance = {
                                profileSubSection = ProfileSubSection.ATTENDANCE
                                currentTab = MainTab.PROFILE
                            },
                            onOpenFees = {
                                profileSubSection = ProfileSubSection.FEES
                                currentTab = MainTab.PROFILE
                            }
                        )

                        MainTab.STUDY -> StudyHubScreen(
                            snapshot = snapshot,
                            offlineNotes = offlineNotes,
                            downloadingMaterialIds = downloadingMaterialIds,
                            initialTab = studyInitialTab,
                            isRefreshing = isRefreshing,
                            onRefresh = onRefresh,
                            onOpenPdfInApp = onOpenPdfInApp,
                            onDownloadNote = onDownloadNoteOffline,
                            onDeleteOfflineNote = onDeleteOfflineNote,
                            onToggleBookmark = onToggleBookmark,
                            onToggleChapterRevised = onToggleChapterRevised,
                            onAddStudyGoal = onAddStudyGoal,
                            onToggleStudyGoal = onToggleStudyGoal,
                            onDeleteStudyGoal = onDeleteStudyGoal,
                            onOpenFeeLedger = {
                                profileSubSection = ProfileSubSection.FEES
                                currentTab = MainTab.PROFILE
                            },
                            onShowMessage = onShowMessage
                        )

                        MainTab.WORK -> HomeworkAndDoubtsScreen(
                            snapshot = snapshot,
                            activeReminderKeys = activeReminderKeys,
                            initialTab = workInitialTab,
                            uploadProgress = uploadProgress,
                            isRefreshing = isRefreshing,
                            onRefresh = onRefresh,
                            onOpenPdfInApp = onOpenPdfInApp,
                            onToggleHomeworkReminder = onToggleHomeworkReminder,
                            onSubmitHomework = onSubmitHomework,
                            onAskDoubt = onAskDoubt,
                            onReopenDoubt = onReopenDoubt,
                            onShowMessage = onShowMessage
                        )

                        MainTab.EXAMS -> ExamsAndResultsScreen(
                            snapshot = snapshot,
                            activeReminderKeys = activeReminderKeys,
                            initialTab = examsInitialTab,
                            isRefreshing = isRefreshing,
                            onRefresh = onRefresh,
                            onOpenExam = onOpenExam,
                            onToggleExamReminder = onToggleExamReminder,
                            onOpenFeeLedger = {
                                profileSubSection = ProfileSubSection.FEES
                                currentTab = MainTab.PROFILE
                            }
                        )

                        MainTab.PROFILE -> ProfileScreen(
                            snapshot = snapshot,
                            availableInstitutes = availableInstitutes,
                            isLoadingInstitutes = isLoadingInstitutes,
                            photoUploading = photoUploading,
                            initialSubSection = profileSubSection,
                            isDarkTheme = isDarkTheme,
                            isRefreshing = isRefreshing,
                            onRefresh = onRefresh,
                            onToggleLanguage = onToggleLanguage,
                            onToggleDarkTheme = onToggleDarkTheme,
                            onOpenSetPassword = onOpenSetPassword,
                            onRefreshInstitutes = onRefreshInstitutes,
                            onSwitchInstitute = onSwitchInstitute,
                            onUpdateStudentPhoto = onUpdateStudentPhoto,
                            onRequestAttendanceCorrection = onRequestAttendanceCorrection,
                            onLogout = onLogout,
                            onShowMessage = onShowMessage
                        )
                    }
                }
            }
        }
    }

    if (showQrIdSheet) {
        ModalBottomSheet(onDismissRequest = { showQrIdSheet = false }, containerColor = ext.cardSurface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(s.digitalIdCard, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                DigitalQrIdCard(
                    snapshot = snapshot,
                    onShowMessage = onShowMessage
                )
            }
        }
    }

    if (showNoticesSheet) {
        ModalBottomSheet(onDismissRequest = { showNoticesSheet = false }, containerColor = ext.cardSurface) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(s.notificationsTitle, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                }
                if (snapshot.notifications.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Campaign,
                            title = s.notificationsTitle,
                            subtitle = s.noNotices
                        )
                    }
                } else {
                    items(snapshot.notifications, key = { it.id }) { notice ->
                        ExpandableNoticeCard(notice = notice)
                    }
                }
            }
        }
    }

    if (showSetPasswordSheet) {
        SetPasswordBottomSheet(
            isSaving = passwordSaving,
            onDismiss = onDismissSetPassword,
            onSavePassword = onSaveNewPassword
        )
    }
}

@Composable
private fun StudentTopAppBar(
    instituteName: String,
    logoUrl: String,
    studentPhotoUrl: String,
    studentInitial: String,
    noticeCount: Int,
    isHindi: Boolean,
    isDarkTheme: Boolean,
    onToggleLanguage: () -> Unit,
    onToggleDarkTheme: () -> Unit,
    onOpenNotices: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val ext = LocalYouNexColors.current

    Surface(
        color = ext.cardSurface,
        border = BorderStroke(0.5.dp, ext.cardBorder),
        shadowElevation = if (ext.isDark) 0.dp else 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (logoUrl.startsWith("http")) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = instituteName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ext.primarySoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = instituteName,
                style = MaterialTheme.typography.titleSmall,
                color = ext.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = ext.primarySoft,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onToggleLanguage)
                    .testTag("top_bar_language_pill")
            ) {
                Text(
                    text = if (isHindi) "हिं/EN" else "EN/हिं",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            IconButton(
                onClick = onToggleDarkTheme,
                modifier = Modifier.size(36.dp).testTag("top_bar_theme_toggle")
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Toggle Dark Theme",
                    tint = ext.textPrimary,
                    modifier = Modifier.size(19.dp)
                )
            }

            IconButton(
                onClick = onOpenNotices,
                modifier = Modifier.size(36.dp).testTag("top_bar_notices_button")
            ) {
                BadgedBox(
                    badge = {
                        if (noticeCount > 0) {
                            Badge(containerColor = ext.danger, contentColor = Color.White) {
                                Text(if (noticeCount > 9) "9+" else "$noticeCount")
                            }
                        }
                    }
                ) {
                    Icon(
                        Icons.Rounded.Notifications,
                        contentDescription = "Notices",
                        tint = ext.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onOpenProfile)
                    .testTag("top_bar_avatar"),
                contentAlignment = Alignment.Center
            ) {
                if (studentPhotoUrl.startsWith("http")) {
                    AsyncImage(
                        model = studentPhotoUrl,
                        contentDescription = "Student Profile",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = studentInitial,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactStudentBottomBar(
    currentTab: MainTab,
    labelFor: (MainTab) -> String,
    onSelectTab: (MainTab) -> Unit
) {
    val ext = LocalYouNexColors.current

    Surface(
        color = ext.cardSurface,
        border = BorderStroke(0.5.dp, ext.cardBorder),
        shadowElevation = if (ext.isDark) 0.dp else 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = currentTab == tab
                val label = labelFor(tab)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 3.dp)
                        .testTag("nav_tab_${tab.route}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) ext.primarySoft else Color.Transparent)
                            .padding(horizontal = 14.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = label,
                            tint = if (selected) MaterialTheme.colorScheme.primary else ext.textMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                        color = if (selected) MaterialTheme.colorScheme.primary else ext.textMuted,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveOfflineStatusBanner(isHindi: Boolean) {
    val ext = LocalYouNexColors.current
    Surface(
        color = ext.warningSoft,
        border = BorderStroke(0.5.dp, ext.warning.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_offline_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = "Offline Mode",
                tint = ext.warning,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (isHindi) "ऑफ़लाइन मोड — कैश्ड डेटा" else "Offline mode — cached data",
                style = MaterialTheme.typography.labelSmall,
                color = ext.warning,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
