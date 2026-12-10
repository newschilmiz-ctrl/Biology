package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MenuBook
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
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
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
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProfileSubSection
import com.example.ui.screens.SetPasswordBottomSheet
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StudyHubScreen
import com.example.ui.theme.LocalYouNexColors
import com.example.ui.theme.YouNexStudentTheme
import com.example.viewmodel.AuthGateState
import com.example.viewmodel.CbtExamViewModel
import com.example.viewmodel.StudentPortalViewModel

private enum class MainTab(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", Icons.Rounded.Home, Icons.Outlined.Home),
    STUDY("study", Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
    WORK("work", Icons.Rounded.Assignment, Icons.Outlined.Assignment),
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
                            onSelectInstitute = portalVm::onInstituteSelected,
                            onDismissInstitutePicker = portalVm::dismissInstitutePicker,
                            onToggleLanguage = portalVm::toggleLanguage,
                            onToggleTheme = portalVm::toggleDarkTheme
                        )

                        AuthGateState.AUTHENTICATED -> {
                            if (cbtState.test != null) {
                                CbtExamRunnerScreen(
                                    state = cbtState,
                                    onAcceptInstructions = cbtVm::setInstructionsAccepted,
                                    onStartRunner = cbtVm::startCbtRunner,
                                    onSelectOption = cbtVm::selectOption,
                                    onClearResponse = cbtVm::clearCurrentResponse,
                                    onMarkForReviewNext = cbtVm::markForReviewAndNext,
                                    onSaveAndNext = cbtVm::saveAndNext,
                                    onJumpToQuestion = cbtVm::goToQuestion,
                                    onSelectSection = cbtVm::selectSection,
                                    onRecordTabSwitch = cbtVm::recordTabSwitch,
                                    onSubmitExam = { cbtVm.submitExam(autoSubmitted = false) },
                                    onExit = cbtVm::closeExam
                                )
                            } else {
                                MainStudentScaffold(
                                    snapshot = portalState,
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
                                    onToggleBookmark = portalVm::toggleBookmark,
                                    onToggleChapterRevised = portalVm::toggleChapterRevised,
                                    onAddStudyGoal = portalVm::addStudyGoal,
                                    onToggleStudyGoal = portalVm::toggleStudyGoal,
                                    onDeleteStudyGoal = portalVm::deleteStudyGoal,
                                    onSubmitHomework = portalVm::submitHomework,
                                    onAskDoubt = portalVm::askDoubt,
                                    onReopenDoubt = portalVm::reopenDoubt,
                                    onOpenExam = { test -> cbtVm.openExam(test, session.studentId) },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainStudentScaffold(
    snapshot: com.example.data.model.StudentPortalSnapshot,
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
    onToggleBookmark: (String, Boolean) -> Unit,
    onToggleChapterRevised: (String, Boolean) -> Unit,
    onAddStudyGoal: (String, String, String) -> Unit,
    onToggleStudyGoal: (String, Boolean) -> Unit,
    onDeleteStudyGoal: (String) -> Unit,
    onSubmitHomework: (String, String, android.net.Uri?, (Boolean) -> Unit) -> Unit,
    onAskDoubt: (String, String, String, android.net.Uri?, (Boolean) -> Unit) -> Unit,
    onReopenDoubt: (String) -> Unit,
    onOpenExam: (com.example.data.model.McqTest) -> Unit,
    onRequestAttendanceCorrection: (String, String, String, (Boolean) -> Unit) -> Unit,
    onOpenSetPassword: () -> Unit,
    onDismissSetPassword: () -> Unit,
    onSaveNewPassword: (String) -> Unit,
    onLogout: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var studyInitialTab by remember { mutableIntStateOf(0) }
    var workInitialTab by remember { mutableIntStateOf(0) }
    var examsInitialTab by remember { mutableIntStateOf(0) }
    var profileSubSection by remember { mutableStateOf(ProfileSubSection.MENU) }
    var showQrIdSheet by remember { mutableStateOf(false) }
    var showNoticesSheet by remember { mutableStateOf(false) }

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
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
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
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = ext.cardSurface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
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
                                    label = {
                                        Text(
                                            text = tabLabel(tab),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = ext.primarySoft,
                                        unselectedIconColor = ext.textMuted,
                                        unselectedTextColor = ext.textMuted
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${tab.route}")
                                )
                            }
                        }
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
                            initialTab = studyInitialTab,
                            isRefreshing = isRefreshing,
                            onRefresh = onRefresh,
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
                            initialTab = workInitialTab,
                            uploadProgress = uploadProgress,
                            isRefreshing = isRefreshing,
                            onRefresh = onRefresh,
                            onSubmitHomework = onSubmitHomework,
                            onAskDoubt = onAskDoubt,
                            onReopenDoubt = onReopenDoubt,
                            onShowMessage = onShowMessage
                        )

                        MainTab.EXAMS -> ExamsAndResultsScreen(
                            snapshot = snapshot,
                            initialTab = examsInitialTab,
                            isRefreshing = isRefreshing,
                            onRefresh = onRefresh,
                            onOpenExam = onOpenExam,
                            onOpenFeeLedger = {
                                profileSubSection = ProfileSubSection.FEES
                                currentTab = MainTab.PROFILE
                            }
                        )

                        MainTab.PROFILE -> ProfileScreen(
                            snapshot = snapshot,
                            initialSubSection = profileSubSection,
                            isDarkTheme = isDarkTheme,
                            isRefreshing = isRefreshing,
                            onRefresh = onRefresh,
                            onToggleLanguage = onToggleLanguage,
                            onToggleDarkTheme = onToggleDarkTheme,
                            onOpenSetPassword = onOpenSetPassword,
                            onRequestAttendanceCorrection = onRequestAttendanceCorrection,
                            onLogout = onLogout,
                            onShowMessage = onShowMessage
                        )
                    }
                }
            }
        }
    }

    // Quick QR ID Bottom Sheet (triggered from Home Hero Card)
    if (showQrIdSheet) {
        ModalBottomSheet(onDismissRequest = { showQrIdSheet = false }, containerColor = ext.cardSurface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(s.digitalIdCard, style = MaterialTheme.typography.titleLarge, color = ext.textPrimary)
                DigitalQrIdCard(snapshot = snapshot)
            }
        }
    }

    // Notifications Bell Sheet
    if (showNoticesSheet) {
        ModalBottomSheet(onDismissRequest = { showNoticesSheet = false }, containerColor = ext.cardSurface) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(s.notificationsTitle, style = MaterialTheme.typography.titleLarge, color = ext.textPrimary)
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

    // Set / Change Password Bottom Sheet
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
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (logoUrl.startsWith("http")) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = instituteName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ext.primarySoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = instituteName,
                style = MaterialTheme.typography.titleMedium,
                color = ext.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            // Language Pill (हिं/EN)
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
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            IconButton(
                onClick = onToggleDarkTheme,
                modifier = Modifier.testTag("top_bar_theme_toggle")
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Toggle Dark Theme",
                    tint = ext.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onOpenNotices,
                modifier = Modifier.testTag("top_bar_notices_button")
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
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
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
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
