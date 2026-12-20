package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.*
import com.example.ui.Mock4UViewModel
import com.example.ui.components.VioletGradientBox
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            Mock4UTheme {
                Mock4UApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Mock4UApp(vm: Mock4UViewModel = viewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    var authBusy by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var hasNotifPerm by remember { mutableStateOf(Mock4UMessagingService.hasNotificationPermission(context)) }
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
        if (granted) {
            vm.registerCurrentFcmToken()
            vm.showToast("Notifications chalu ho gaye! Ab aapko har update milega.")
        } else {
            vm.dismissPushPrompt()
            vm.showToast("Notifications band hain. Baad me enable kar sakte hain.")
        }
    }

    fun openExternalUrl(url: String) {
        if (!isSafeHttpUrl(url)) {
            vm.showToast("Invalid URL")
            return
        }
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            vm.showToast("No browser available to open link")
        }
    }

    LaunchedEffect(Unit) {
        if (!isFirebaseInitialized(context)) {
            authError = "Firebase config missing (app/google-services.json). Real Google Login & database ke liye google-services.json GitHub repo ke app/ folder me daal kar APK dobara build karo."
            vm.onAuthStateResolved(false)
            return@LaunchedEffect
        }
        val current = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (current != null && !current.isAnonymous) {
            vm.onAuthStateResolved(true)
        } else {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { vm.onAuthStateResolved(true) },
                onUnauthenticated = { vm.onAuthStateResolved(false) },
                scope = scope
            )
        }
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearToast()
    }

    LaunchedEffect(state.fileOpenUrl) {
        val url = state.fileOpenUrl ?: return@LaunchedEffect
        openExternalUrl(url)
        vm.clearFileOpenUrl()
    }

    Scaffold(
        containerColor = BrandWhite,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        when {
            !state.authReady -> BootLoadingScreen()

            !state.isAuthenticated -> AuthLoginScreen(
                isBusy = authBusy,
                errorMessage = authError,
                onGoogleSignIn = {
                    authBusy = true
                    authError = null
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        scope = scope,
                        onAuthSuccess = {
                            authBusy = false
                            vm.onAuthStateResolved(true)
                        },
                        onAuthError = { err ->
                            authBusy = false
                            authError = err
                        },
                        onAuthCancelled = { authBusy = false }
                    )
                }
            )

            state.showFounderIntro -> FounderIntroScreen(onDismiss = vm::dismissFounderIntro)

            state.needsOnboarding -> OnboardingScreen(
                initialProfile = state.profile,
                isBusy = state.isBusy,
                onSubmit = vm::completeOnboarding
            )

            state.preTestConfig != null -> {
                val pre = state.preTestConfig!!
                val mock = state.mockTests.firstOrNull { it.id == pre.mockId }
                if (mock != null) {
                    PreTestInstructionsScreen(
                        mock = mock,
                        config = pre,
                        onPatternChange = vm::updatePrePattern,
                        onLanguageChange = vm::updatePreLanguage,
                        onToggleAgree = vm::togglePreAgree,
                        onBack = vm::cancelPreTest,
                        onStart = vm::startTestFromPre
                    )
                } else {
                    vm.cancelPreTest()
                }
            }

            state.activeTest != null -> MockTestPlayerScreen(
                session = state.activeTest!!,
                candidateName = state.profile?.fullName ?: "Candidate",
                onSelectAnswer = vm::selectAnswer,
                onClearResponse = vm::clearCurrentAnswer,
                onToggleLanguage = vm::toggleTestLanguage,
                onGoToQuestion = vm::goToQuestion,
                onGoToSection = vm::goToSection,
                onSaveNext = vm::saveAndNext,
                onMarkNext = vm::markForReviewAndNext,
                onSubmit = { vm.submitActiveTest(autoSubmitted = false) }
            )

            state.activeResult != null -> ResultAnalyticsScreen(
                result = state.activeResult!!,
                onBackHome = vm::closeResult
            )

            state.activeVocabQuiz != null -> VocabQuizPlayerScreen(
                session = state.activeVocabQuiz!!,
                candidateName = state.profile?.fullName ?: "Candidate",
                onSelectAnswer = vm::vocabQuizSelectAnswer,
                onClearResponse = vm::vocabQuizClearResponse,
                onToggleLanguage = vm::vocabQuizToggleLanguage,
                onGoToQuestion = vm::vocabQuizGoTo,
                onSaveNext = vm::vocabQuizSaveAndNext,
                onMarkNext = vm::vocabQuizMarkAndNext,
                onSubmit = { vm.submitVocabQuiz(autoSubmitted = false) },
                onExit = vm::cancelVocabQuiz
            )

            state.activeVocabResult != null -> VocabQuizResultScreen(
                result = state.activeVocabResult!!,
                onRetryWrongWords = vm::retryWrongWords,
                onBackToVocab = vm::closeVocabQuizResult
            )

            else -> {
                val tabs = remember(state.isAdmin) {
                    buildList {
                        add(Triple(AppTab.HOME, "Home", Icons.Default.Home))
                        add(Triple(AppTab.MOCKS, "Mocks", Icons.Default.Quiz))
                        add(Triple(AppTab.NOTES, "Notes", Icons.Default.MenuBook))
                        add(Triple(AppTab.ACCOUNT, "Account", Icons.Default.Person))
                        if (state.isAdmin) {
                            add(Triple(AppTab.ADMIN, "Admin", Icons.Default.AdminPanelSettings))
                        }
                    }
                }
                Scaffold(
                    containerColor = BrandWhite,
                    topBar = {
                        Surface(
                            color = BrandWhite,
                            shadowElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .windowInsetsPadding(WindowInsets.statusBars)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    VioletGradientBox(modifier = Modifier.size(38.dp), cornerRadius = 11.dp) {
                                        Text("M4", color = BrandWhite, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.align(Alignment.Center))
                                    }
                                    Column {
                                        Text(
                                            text = state.currentTab.label,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = BrandText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (state.currentTab == AppTab.ADMIN) "🛠️ Management Workspace" else "Mock4U",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VioletAccent
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    // Notification Bell with live unread count badge
                                    Box {
                                        IconButton(
                                            onClick = vm::toggleBellPanel,
                                            modifier = Modifier.testTag("bell_button")
                                        ) {
                                            Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = VioletDeep)
                                        }
                                        if (state.unreadBellCount > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(top = 6.dp, end = 6.dp)
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(StatusRed),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = state.unreadBellCount.coerceAtMost(99).toString(),
                                                    color = BrandWhite,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    IconButton(onClick = { vm.refreshAllData() }) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = BrandMuted)
                                    }
                                }
                            }
                        }
                    },
                    bottomBar = {
                        NavigationBar(
                            containerColor = BrandWhite,
                            tonalElevation = 2.dp
                        ) {
                            tabs.forEach { (tab, label, icon) ->
                                val selected = state.currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { vm.selectTab(tab) },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = VioletDeep,
                                        selectedTextColor = VioletDeep,
                                        indicatorColor = BrandPanelSoft,
                                        unselectedIconColor = BrandMuted,
                                        unselectedTextColor = BrandMuted
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        val updateInfo = state.availableUpdate
                        if (updateInfo != null && !state.updateDismissed) {
                            Surface(
                                color = BrandPanelSoft,
                                border = BorderStroke(1.dp, BrandBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.SystemUpdate,
                                        contentDescription = "Update available",
                                        tint = VioletDeep
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "New update available (${updateInfo.title})",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = BrandText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Install directly over your current app — no uninstall needed.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BrandMuted,
                                            maxLines = 2
                                        )
                                    }
                                    TextButton(
                                        onClick = vm::dismissUpdateBanner,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Later", color = BrandMuted)
                                    }
                                    Button(
                                        onClick = { openExternalUrl(updateInfo.downloadUrl) },
                                        colors = ButtonDefaults.buttonColors(containerColor = VioletDeep, contentColor = BrandWhite),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("banner_update_button")
                                    ) {
                                        Text("Update")
                                    }
                                }
                            }
                        }

                        // Gentle in-app Hindi notification prompt (NOT on first launch screen)
                        if (
                            !hasNotifPerm &&
                            !state.pushPromptDismissed &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            (state.currentTab == AppTab.VOCAB || state.currentTab == AppTab.NOTIFICATIONS || state.showBellPanel)
                        ) {
                            Surface(
                                color = BrandPanelSoft,
                                border = BorderStroke(1.dp, VioletAccent.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = "Enable notifications", tint = VioletDeep)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Updates phone par paayein", style = MaterialTheme.typography.titleSmall, color = BrandText)
                                        Text(
                                            "Naye mock test, aaj ke 10 vocab words aur exam alerts seedhe phone par paane ke liye notification allow karein.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BrandMuted
                                        )
                                    }
                                    TextButton(onClick = vm::dismissPushPrompt, modifier = Modifier.heightIn(min = 48.dp)) {
                                        Text("Baad me", color = BrandMuted)
                                    }
                                    Button(
                                        onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                        colors = ButtonDefaults.buttonColors(containerColor = VioletDeep, contentColor = BrandWhite),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("allow_push_notifications_btn")
                                    ) {
                                        Text("Allow")
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                        when (state.currentTab) {
                            AppTab.HOME -> HomeDashboardScreen(
                                profile = state.profile,
                                mocks = state.mockTests,
                                notes = state.notes,
                                notices = state.notices,
                                attempts = state.attempts,
                                onNavigateTab = vm::selectTab,
                                onStartMock = vm::openPreTest,
                                onOpenNote = { n -> vm.selectTab(AppTab.NOTES); vm.openNote(n) },
                                onOpenUrl = ::openExternalUrl
                            )

                            AppTab.MOCKS -> MockTestsScreen(
                                mocks = state.mockTests,
                                onStartMock = vm::openPreTest
                            )

                            AppTab.NOTES -> NotesScreen(
                                notes = state.notes,
                                bookmarkedIds = state.profile?.bookmarkedNoteIds.orEmpty(),
                                openNote = state.openNote,
                                isAdmin = state.isAdmin,
                                onOpenNote = vm::openNote,
                                onCloseNote = vm::closeNote,
                                onToggleBookmark = vm::toggleBookmark,
                                onOpenDbbyteFile = vm::openDbbyteFile,
                                onOpenExternalUrl = ::openExternalUrl,
                                onDeleteNote = vm::deleteNote
                            )

                            AppTab.VOCAB -> VocabBoosterScreen(
                                words = state.vocabWords,
                                quizzes = state.vocabQuizzes,
                                attempts = state.vocabAttempts,
                                weakWords = state.profile?.weakVocabWords.orEmpty(),
                                selectedDate = state.selectedVocabDate,
                                currentIndex = state.vocabIndex,
                                imageUrlCache = state.vocabImageUrlCache,
                                onSelectDate = vm::selectVocabDate,
                                onEnsureImageUrl = vm::ensureVocabImageUrl,
                                onPrev = vm::vocabPrev,
                                onNext = vm::vocabNext,
                                onStartQuiz = { qz -> vm.startVocabQuiz(qz, isRetryWeakOnly = false) },
                                onStartAutoQuiz = vm::startAutoVocabQuiz,
                                onRetryWeakWords = vm::retryWrongWords
                            )

                            AppTab.MAGAZINES -> MagazinesScreen(
                                magazines = state.magazines,
                                isAdmin = state.isAdmin,
                                onOpenDbbyteFile = vm::openDbbyteFile,
                                onOpenUrl = ::openExternalUrl,
                                onDeleteMagazine = vm::deleteMagazine
                            )

                            AppTab.NOTICES -> NoticesScreen(
                                notices = state.notices,
                                onlyWithLinks = false,
                                isAdmin = state.isAdmin,
                                onOpenUrl = ::openExternalUrl,
                                onDeleteNotice = vm::deleteNotice
                            )

                            AppTab.LINKS -> NoticesScreen(
                                notices = state.notices,
                                onlyWithLinks = true,
                                isAdmin = state.isAdmin,
                                onOpenUrl = ::openExternalUrl,
                                onDeleteNotice = vm::deleteNotice
                            )

                            AppTab.NOTIFICATIONS -> NotificationsScreen(
                                notifications = if (state.isAdmin) state.notifications else state.activeNotifications
                            )

                            AppTab.ACCOUNT -> AccountScreen(
                                profile = state.profile,
                                isAdmin = state.isAdmin,
                                isBusy = state.isBusy,
                                attempts = state.attempts,
                                availableUpdate = state.availableUpdate,
                                checkingUpdate = state.checkingUpdate,
                                updateStatusMessage = state.updateStatusMessage,
                                onCheckForUpdate = { vm.checkForAppUpdate(manual = true) },
                                onOpenUrl = ::openExternalUrl,
                                onSaveProfile = vm::saveProfile,
                                onSignOut = {
                                    signOutGoogle(credentialManager, scope) {
                                        vm.onAuthStateResolved(false)
                                    }
                                }
                            )

                            AppTab.ADMIN -> if (state.isAdmin) {
                                AdminPanel(
                                    mocks = state.mockTests,
                                    notes = state.notes,
                                    vocabWords = state.vocabWords,
                                    vocabQuizzes = state.vocabQuizzes,
                                    notices = state.notices,
                                    magazines = state.magazines,
                                    notifications = state.notifications,
                                    attempts = state.attempts,
                                    users = state.allUsers,
                                    isBusy = state.isBusy,
                                    vocabUploadProgress = state.vocabUploadProgress,
                                    vocabUploadError = state.vocabUploadError,
                                    onPublishMockJson = vm::publishMockFromJson,
                                    onSaveCutoff = vm::saveMockCutoff,
                                    onDeleteMock = vm::deleteMock,
                                    onPublishNote = vm::publishNote,
                                    onDeleteNote = vm::deleteNote,
                                    onSaveVocab = vm::saveVocabWord,
                                    onDeleteVocab = vm::deleteVocab,
                                    onPublishVocabQuizJson = vm::publishVocabQuizFromJson,
                                    onPublishVocabQuizSingle = vm::publishVocabQuiz,
                                    onDeleteVocabQuiz = vm::deleteVocabQuiz,
                                    onPublishNotice = vm::publishNotice,
                                    onDeleteNotice = vm::deleteNotice,
                                    onPublishMagazine = vm::publishMagazine,
                                    onDeleteMagazine = vm::deleteMagazine,
                                    onPublishNotification = vm::publishNotification,
                                    onDeleteNotification = vm::deleteNotification,
                                    onToast = vm::showToast
                                )
                            } else {
                                vm.selectTab(AppTab.HOME)
                            }
                        }

                        // Bell Notification Panel Overlay
                        if (state.showBellPanel) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(BrandText.copy(alpha = 0.25f))
                                    .clickable(onClick = vm::dismissBellPanel)
                                    .padding(16.dp),
                                contentAlignment = Alignment.TopEnd
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .widthIn(max = 360.dp)
                                        .fillMaxWidth()
                                        .clickable(enabled = false) {},
                                    shape = RoundedCornerShape(16.dp),
                                    color = BrandWhite,
                                    border = BorderStroke(1.dp, BrandBorder),
                                    shadowElevation = 8.dp
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Notifications", style = MaterialTheme.typography.titleMedium, color = BrandText)
                                            TextButton(onClick = { vm.selectTab(AppTab.NOTIFICATIONS) }) {
                                                Text("View all", color = VioletDeep)
                                            }
                                        }
                                        val live = state.activeNotifications
                                        if (live.isEmpty()) {
                                            Text("No active notifications", style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                                        } else {
                                            live.take(5).forEach { n ->
                                                HorizontalDivider(color = BrandPanelSoft)
                                                Column {
                                                    Text(n.title, style = MaterialTheme.typography.titleSmall, color = BrandText)
                                                    Text(n.message, style = MaterialTheme.typography.bodySmall, color = BrandMuted, maxLines = 2)
                                                    Text(
                                                        if (n.endAtMillis != null) "Till ${formatDateIn(n.endAtMillis)}" else "No end date",
                                                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                                        color = VioletAccent
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (state.isLoading) {
                            LinearProgressIndicator(
                                color = VioletBright,
                                trackColor = BrandPanelSoft,
                                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)
                            )
                        }
                        }
                    }
                }
            }
        }
    }
}
