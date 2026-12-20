package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ActiveTestSession(
    val mock: MockTest,
    val pattern: ExamPattern,
    val language: LanguagePreference,
    val currentIndex: Int = 0,
    val answers: Map<String, Int> = emptyMap(),
    val marked: Set<String> = emptySet(),
    val visited: Set<String> = emptySet(),
    val questionTimes: Map<String, Int> = emptyMap(),
    val questionStartedAtMillis: Long = System.currentTimeMillis(),
    val testStartedAtMillis: Long = System.currentTimeMillis(),
    val secondsLeft: Int = mock.durationMinutes * 60
) {
    fun statusOf(q: Question): QuestionPaletteStatus {
        val ans = answers.containsKey(q.id)
        val mk = q.id in marked
        return when {
            ans && mk -> QuestionPaletteStatus.ANSWERED_AND_MARKED
            mk -> QuestionPaletteStatus.MARKED
            ans -> QuestionPaletteStatus.ANSWERED
            q.id in visited -> QuestionPaletteStatus.NOT_ANSWERED
            else -> QuestionPaletteStatus.NOT_VISITED
        }
    }
}

data class Mock4UUiState(
    val authReady: Boolean = false,
    val isAuthenticated: Boolean = false,
    val isAdmin: Boolean = false,
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val showFounderIntro: Boolean = false,
    val profile: UserProfile? = null,
    val currentTab: AppTab = AppTab.HOME,
    val showBellPanel: Boolean = false,

    val mockTests: List<MockTest> = emptyList(),
    val notes: List<StudyNote> = emptyList(),
    val vocabWords: List<VocabWord> = emptyList(),
    val vocabQuizzes: List<VocabQuiz> = emptyList(),
    val vocabAttempts: List<VocabQuizAttempt> = emptyList(),
    val notifications: List<AppNotification> = emptyList(),
    val notices: List<ExamNotice> = emptyList(),
    val magazines: List<Magazine> = emptyList(),
    val attempts: List<MockAttempt> = emptyList(),
    val allUsers: List<UserProfile> = emptyList(),

    val openNote: StudyNote? = null,
    val preTestConfig: PreTestConfig? = null,
    val activeTest: ActiveTestSession? = null,
    val activeResult: ActiveResult? = null,

    // Vocab Booster state
    val vocabIndex: Int = 0,
    val selectedVocabDate: String? = null,
    val vocabImageUrlCache: Map<String, String> = emptyMap(),
    val vocabUploadProgress: Float = 0f,
    val vocabUploadError: String? = null,
    val activeVocabQuiz: ActiveVocabQuizSession? = null,
    val activeVocabResult: ActiveVocabQuizResult? = null,

    // Push permission banner (never shown on first launch screen)
    val pushPromptDismissed: Boolean = false,

    val toastMessage: String? = null,
    val fileOpenUrl: String? = null,

    // In-app update checker (GitHub Releases)
    val availableUpdate: AppUpdateInfo? = null,
    val updateDismissed: Boolean = false,
    val checkingUpdate: Boolean = false,
    val updateStatusMessage: String? = null
) {
    val activeNotifications: List<AppNotification>
        get() = notifications.filter { it.isActiveNow() }

    val unreadBellCount: Int
        get() {
            val read = profile?.readNotificationIds?.toSet().orEmpty()
            return activeNotifications.count { it.id !in read }
        }

    val needsOnboarding: Boolean
        get() = isAuthenticated && !isAdmin && profile?.onboardingCompleted == false
}

class Mock4UViewModel(application: Application) : AndroidViewModel(application) {

    private val repo: Mock4URepository = FirestoreMock4URepository(application)
    private val _uiState = MutableStateFlow(Mock4UUiState())
    val uiState: StateFlow<Mock4UUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var vocabTimerJob: Job? = null
    private var introJob: Job? = null

    fun onAuthStateResolved(signedIn: Boolean) {
        if (!signedIn) {
            timerJob?.cancel()
            vocabTimerJob?.cancel()
            introJob?.cancel()
            _uiState.value = Mock4UUiState(authReady = true, isAuthenticated = false)
            return
        }
        val user = Firebase.auth.currentUser
        if (user == null || user.isAnonymous) {
            _uiState.value = Mock4UUiState(authReady = true, isAuthenticated = false)
            return
        }
        val admin = Mock4UAuthConfig.isVerifiedAdmin(user.email, user.isEmailVerified)
        viewModelScope.launch {
            _uiState.update { it.copy(authReady = true, isAuthenticated = true, isAdmin = admin, isLoading = true, showFounderIntro = true) }
            introJob?.cancel()
            introJob = launch {
                delay(2800)
                _uiState.update { it.copy(showFounderIntro = false) }
            }
            val profileResult = repo.ensureUserProfile(
                userId = user.uid,
                email = user.email.orEmpty(),
                displayName = user.displayName.orEmpty(),
                isVerifiedAdmin = admin
            )
            val profile = profileResult.getOrElse {
                UserProfile(
                    userId = user.uid,
                    email = user.email.orEmpty(),
                    role = if (admin) UserRole.ADMIN else UserRole.STUDENT,
                    fullName = user.displayName.orEmpty().ifBlank { "Student" },
                    onboardingCompleted = admin
                )
            }
            _uiState.update { it.copy(profile = profile) }
            refreshAllData()
            checkForAppUpdate(manual = false)
            if (Mock4UMessagingService.hasNotificationPermission(getApplication())) {
                registerCurrentFcmToken()
            }
        }
    }

    fun dismissFounderIntro() {
        introJob?.cancel()
        _uiState.update { it.copy(showFounderIntro = false) }
    }

    fun refreshAllData() {
        val state = _uiState.value
        val uid = Firebase.auth.currentUser?.uid ?: return
        val admin = state.isAdmin
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val mocks = repo.getMockTests(admin).getOrDefault(emptyList())
            val notes = repo.getNotes(admin).getOrDefault(emptyList())
            val vocab = repo.getVocabWords(admin).getOrDefault(emptyList())
            val vocabQuizzes = repo.getVocabQuizzes(admin).getOrDefault(emptyList())
            val vocabAttempts = repo.getVocabAttempts(uid, admin).getOrDefault(emptyList())
            val notifsRaw = repo.getNotifications().getOrDefault(emptyList())
            val notices = repo.getNotices().getOrDefault(emptyList())
            val mags = repo.getMagazines().getOrDefault(emptyList())
            val attempts = repo.getAttempts(uid, admin).getOrDefault(emptyList())
            val users = if (admin) repo.getAllUsersForAdmin().getOrDefault(emptyList()) else emptyList()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    mockTests = mocks,
                    notes = notes,
                    vocabWords = vocab,
                    vocabQuizzes = vocabQuizzes,
                    vocabAttempts = vocabAttempts,
                    notifications = notifsRaw,
                    notices = notices,
                    magazines = mags,
                    attempts = attempts,
                    allUsers = users
                )
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update {
            it.copy(
                currentTab = tab,
                openNote = null,
                activeResult = if (tab != it.currentTab) null else it.activeResult,
                showBellPanel = false
            )
        }
    }

    fun toggleBellPanel() {
        val st = _uiState.value
        val nextOpen = !st.showBellPanel
        _uiState.update { it.copy(showBellPanel = nextOpen) }
        if (nextOpen && st.profile != null) {
            val activeIds = st.activeNotifications.map { it.id }
            val merged = (st.profile.readNotificationIds + activeIds).distinct()
            if (merged.size != st.profile.readNotificationIds.size) {
                viewModelScope.launch {
                    repo.markNotificationsRead(st.profile.userId, merged).onSuccess { saved ->
                        _uiState.update { cur -> cur.copy(profile = cur.profile?.copy(readNotificationIds = saved)) }
                    }
                }
            }
        }
    }

    fun dismissBellPanel() = _uiState.update { it.copy(showBellPanel = false) }
    fun clearToast() = _uiState.update { it.copy(toastMessage = null) }
    fun clearFileOpenUrl() = _uiState.update { it.copy(fileOpenUrl = null) }
    fun showToast(msg: String) = _uiState.update { it.copy(toastMessage = msg) }
    fun dismissPushPrompt() = _uiState.update { it.copy(pushPromptDismissed = true) }

    fun registerCurrentFcmToken() {
        val uid = Firebase.auth.currentUser?.uid ?: return
        viewModelScope.launch {
            runCatching {
                Mock4UMessagingService.ensureChannel(getApplication())
                val token = FirebaseMessaging.getInstance().token.await()
                if (!token.isNullOrBlank()) {
                    repo.addFcmToken(uid, token)
                    _uiState.update { st ->
                        val existing = st.profile?.fcmTokens.orEmpty()
                        st.copy(
                            profile = st.profile?.copy(fcmTokens = (existing + token).distinct().takeLast(20)),
                            pushPromptDismissed = true
                        )
                    }
                }
            }.onFailure {
                // Non-fatal on emulators without Play Services or missing FCM setup.
            }
        }
    }

    fun dismissUpdateBanner() = _uiState.update { it.copy(updateDismissed = true) }

    fun checkForAppUpdate(manual: Boolean = false) {
        if (_uiState.value.checkingUpdate) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    checkingUpdate = true,
                    updateStatusMessage = if (manual) "Checking for updates..." else it.updateStatusMessage
                )
            }
            AppUpdateChecker.checkForUpdate()
                .onSuccess { info ->
                    if (info != null) {
                        _uiState.update {
                            it.copy(
                                checkingUpdate = false,
                                availableUpdate = info,
                                updateDismissed = if (manual) false else it.updateDismissed,
                                updateStatusMessage = "Update available: ${info.title}",
                                toastMessage = if (manual) "New update found: ${info.title}" else it.toastMessage
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                checkingUpdate = false,
                                availableUpdate = null,
                                updateStatusMessage = "You're on the latest version.",
                                toastMessage = if (manual) "You're already on the latest version." else it.toastMessage
                            )
                        }
                    }
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Unable to check for updates right now."
                    _uiState.update {
                        it.copy(
                            checkingUpdate = false,
                            updateStatusMessage = if (manual) msg else it.updateStatusMessage,
                            toastMessage = if (manual) msg else it.toastMessage
                        )
                    }
                }
        }
    }

    // ---------- Onboarding & Profile ----------

    fun completeOnboarding(
        fullName: String,
        phone: String,
        targetExam: ExamCategory,
        language: LanguagePreference,
        cityState: String
    ) {
        val cleanName = fullName.trim()
        if (cleanName.isBlank()) {
            showToast("Please enter your name")
            return
        }
        val current = _uiState.value.profile ?: return
        val updated = current.copy(
            fullName = cleanName,
            phone = phone.trim(),
            targetExam = targetExam,
            preferredLanguage = language,
            cityState = cityState.trim(),
            onboardingCompleted = true
        )
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repo.updateUserProfile(updated)
                .onSuccess {
                    _uiState.update { st -> st.copy(profile = it, isBusy = false, toastMessage = "Profile saved") }
                    refreshAllData()
                }
                .onFailure {
                    _uiState.update { st -> st.copy(isBusy = false, toastMessage = it.localizedMessage ?: "Failed to save profile") }
                }
        }
    }

    fun saveProfile(
        fullName: String,
        phone: String,
        targetExam: ExamCategory,
        language: LanguagePreference,
        cityState: String
    ) = completeOnboarding(fullName, phone, targetExam, language, cityState)

    fun toggleBookmark(noteId: String) {
        val p = _uiState.value.profile ?: return
        viewModelScope.launch {
            repo.toggleBookmark(p.userId, noteId, p.bookmarkedNoteIds).onSuccess { next ->
                _uiState.update { it.copy(profile = it.profile?.copy(bookmarkedNoteIds = next)) }
            }
        }
    }

    fun openNote(note: StudyNote) = _uiState.update { it.copy(openNote = note) }
    fun closeNote() = _uiState.update { it.copy(openNote = null) }

    fun openDbbyteFile(objectKey: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            DbbyteStorageClient.getPresignedDownloadUrl(objectKey)
                .onSuccess { url -> _uiState.update { it.copy(isBusy = false, fileOpenUrl = url) } }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, toastMessage = err.localizedMessage ?: "Unable to open file") } }
        }
    }

    // ---------- Pre-Test Pattern Selector & Consent ----------

    fun openPreTest(mockId: String) {
        val mock = _uiState.value.mockTests.firstOrNull { it.id == mockId } ?: return
        if (mock.questions.isEmpty()) {
            showToast("This mock test has no questions yet.")
            return
        }
        _uiState.update {
            it.copy(
                preTestConfig = PreTestConfig(mockId = mockId, pattern = ExamPattern.TCS, language = LanguagePreference.ENGLISH, agreed = false),
                showBellPanel = false
            )
        }
    }

    fun updatePrePattern(pattern: ExamPattern) = _uiState.update {
        it.copy(preTestConfig = it.preTestConfig?.copy(pattern = pattern))
    }

    fun updatePreLanguage(language: LanguagePreference) = _uiState.update {
        it.copy(preTestConfig = it.preTestConfig?.copy(language = language))
    }

    fun togglePreAgree() = _uiState.update {
        it.copy(preTestConfig = it.preTestConfig?.copy(agreed = !(it.preTestConfig.agreed)))
    }

    fun cancelPreTest() = _uiState.update { it.copy(preTestConfig = null) }

    fun startTestFromPre() {
        val pre = _uiState.value.preTestConfig ?: return
        if (!pre.agreed) {
            showToast("Please tick the agreement box to continue")
            return
        }
        val mock = _uiState.value.mockTests.firstOrNull { it.id == pre.mockId } ?: return
        if (mock.questions.isEmpty()) {
            showToast("This mock test has no questions yet.")
            return
        }
        val now = System.currentTimeMillis()
        val firstQ = mock.questions.first().id
        val session = ActiveTestSession(
            mock = mock,
            pattern = pre.pattern,
            language = pre.language,
            currentIndex = 0,
            visited = setOf(firstQ),
            questionStartedAtMillis = now,
            testStartedAtMillis = now,
            secondsLeft = mock.durationMinutes.coerceAtLeast(1) * 60
        )
        _uiState.update { it.copy(preTestConfig = null, activeTest = session, activeResult = null) }
        startTimerLoop()
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val active = _uiState.value.activeTest ?: break
                val next = active.secondsLeft - 1
                if (next <= 0) {
                    submitActiveTest(autoSubmitted = true)
                    break
                } else {
                    _uiState.update { it.copy(activeTest = it.activeTest?.copy(secondsLeft = next)) }
                }
            }
        }
    }

    private fun flushCurrentQuestionTime(session: ActiveTestSession): ActiveTestSession {
        val q = session.mock.questions.getOrNull(session.currentIndex) ?: return session
        val now = System.currentTimeMillis()
        val deltaSec = ((now - session.questionStartedAtMillis) / 1000L).toInt().coerceAtLeast(0)
        val updatedTimes = session.questionTimes.toMutableMap()
        updatedTimes[q.id] = (updatedTimes[q.id] ?: 0) + deltaSec
        return session.copy(questionTimes = updatedTimes, questionStartedAtMillis = now)
    }

    fun selectAnswer(optionIndex: Int) {
        val session = _uiState.value.activeTest ?: return
        val q = session.mock.questions.getOrNull(session.currentIndex) ?: return
        val updated = session.answers.toMutableMap().apply { put(q.id, optionIndex) }
        _uiState.update { it.copy(activeTest = session.copy(answers = updated)) }
    }

    fun clearCurrentAnswer() {
        val session = _uiState.value.activeTest ?: return
        val q = session.mock.questions.getOrNull(session.currentIndex) ?: return
        _uiState.update {
            it.copy(
                activeTest = session.copy(
                    answers = session.answers - q.id,
                    marked = session.marked - q.id
                )
            )
        }
    }

    fun toggleTestLanguage() {
        val session = _uiState.value.activeTest ?: return
        val next = if (session.language == LanguagePreference.HINDI) LanguagePreference.ENGLISH else LanguagePreference.HINDI
        _uiState.update { it.copy(activeTest = session.copy(language = next)) }
    }

    fun goToQuestion(index: Int) {
        val session = _uiState.value.activeTest ?: return
        val flushed = flushCurrentQuestionTime(session)
        val safeIdx = index.coerceIn(0, (flushed.mock.questions.size - 1).coerceAtLeast(0))
        val targetQ = flushed.mock.questions.getOrNull(safeIdx)?.id
        val visited = if (targetQ != null) flushed.visited + targetQ else flushed.visited
        _uiState.update { it.copy(activeTest = flushed.copy(currentIndex = safeIdx, visited = visited)) }
    }

    fun goToSection(subject: String) {
        val session = _uiState.value.activeTest ?: return
        val idx = session.mock.questions.indexOfFirst { it.subject.ifBlank { "General" } == subject }
        if (idx >= 0) goToQuestion(idx)
    }

    fun saveAndNext() {
        val session = _uiState.value.activeTest ?: return
        goToQuestion(session.currentIndex + 1)
    }

    fun markForReviewAndNext() {
        val session = _uiState.value.activeTest ?: return
        val q = session.mock.questions.getOrNull(session.currentIndex) ?: return
        val flushed = flushCurrentQuestionTime(session).copy(marked = session.marked + q.id)
        val nextIdx = (flushed.currentIndex + 1).coerceIn(0, (flushed.mock.questions.size - 1).coerceAtLeast(0))
        val targetQ = flushed.mock.questions.getOrNull(nextIdx)?.id
        val visited = if (targetQ != null) flushed.visited + targetQ else flushed.visited
        _uiState.update { it.copy(activeTest = flushed.copy(currentIndex = nextIdx, visited = visited)) }
    }

    fun submitActiveTest(autoSubmitted: Boolean = false) {
        val rawSession = _uiState.value.activeTest ?: return
        timerJob?.cancel()
        val session = flushCurrentQuestionTime(rawSession)
        val mock = session.mock
        val pos = mock.positiveMarks
        val neg = mock.negativeMarks
        val qs = mock.questions

        var correct = 0
        var wrong = 0
        val subjMap = mutableMapOf<String, SubjectStat>()
        val topicMap = mutableMapOf<String, TopicStat>()

        qs.forEach { q ->
            val sKey = sanitizeKeySegment(q.subject)
            val tKey = sanitizeKeySegment(q.topic.ifBlank { q.subject })
            val prevS = subjMap[sKey] ?: SubjectStat()
            val prevT = topicMap[tKey] ?: TopicStat(subject = sKey)
            val qTime = session.questionTimes[q.id] ?: 0
            val ans = session.answers[q.id]
            when {
                ans == null -> {
                    subjMap[sKey] = prevS.copy(unattempted = prevS.unattempted + 1, total = prevS.total + 1, timeSeconds = prevS.timeSeconds + qTime)
                    topicMap[tKey] = prevT.copy(total = prevT.total + 1)
                }
                ans == q.correctOptionIndex -> {
                    correct++
                    subjMap[sKey] = prevS.copy(correct = prevS.correct + 1, total = prevS.total + 1, timeSeconds = prevS.timeSeconds + qTime)
                    topicMap[tKey] = prevT.copy(total = prevT.total + 1)
                }
                else -> {
                    wrong++
                    subjMap[sKey] = prevS.copy(wrong = prevS.wrong + 1, total = prevS.total + 1, timeSeconds = prevS.timeSeconds + qTime)
                    topicMap[tKey] = prevT.copy(wrong = prevT.wrong + 1, total = prevT.total + 1)
                }
            }
        }

        val attempted = correct + wrong
        val score = correct * pos - wrong * neg
        val totalMarks = qs.size * pos
        val accuracy = if (attempted > 0) (correct.toDouble() / attempted) * 100.0 else 0.0
        val timeSpent = ((System.currentTimeMillis() - session.testStartedAtMillis) / 1000L).toInt().coerceAtLeast(0)
        val user = Firebase.auth.currentUser
        val profile = _uiState.value.profile

        val attempt = MockAttempt(
            id = "local-${System.currentTimeMillis()}",
            mockId = mock.id,
            mockTitle = mock.title,
            studentId = user?.uid.orEmpty(),
            studentName = profile?.fullName ?: user?.displayName ?: "Student",
            studentEmail = user?.email.orEmpty(),
            responses = session.answers,
            score = score,
            totalMarks = totalMarks,
            accuracyPercent = accuracy,
            attemptedCount = attempted,
            correctCount = correct,
            incorrectCount = wrong,
            unattemptedCount = (qs.size - attempted).coerceAtLeast(0),
            timeSpentSeconds = timeSpent,
            language = session.language.key,
            subjectStats = subjMap,
            topicStats = topicMap,
            questionTimes = session.questionTimes,
            submittedAtMillis = System.currentTimeMillis()
        )

        _uiState.update {
            it.copy(
                activeTest = null,
                activeResult = ActiveResult(attempt, mock, autoSubmitted, null),
                attempts = listOf(attempt) + it.attempts,
                toastMessage = if (autoSubmitted) "Time is up. Test submitted." else "Test submitted"
            )
        }

        if (user != null) {
            viewModelScope.launch {
                val cmp = repo.submitAttemptAndCompare(attempt).getOrNull()
                if (cmp != null) {
                    _uiState.update { st ->
                        st.copy(activeResult = st.activeResult?.copy(comparison = cmp))
                    }
                }
                refreshAllData()
            }
        }
    }

    fun closeResult() = _uiState.update { it.copy(activeResult = null, currentTab = AppTab.HOME) }

    // ---------- Vocab Booster ----------

    fun selectVocabDate(dateIso: String?) {
        _uiState.update { it.copy(selectedVocabDate = dateIso, vocabIndex = 0) }
    }

    fun vocabNext(maxSize: Int) {
        val st = _uiState.value
        val limit = minOf(maxSize, 10).coerceAtLeast(1)
        if (st.vocabIndex < limit - 1) {
            _uiState.update { it.copy(vocabIndex = it.vocabIndex + 1) }
        }
    }

    fun vocabPrev() = _uiState.update { it.copy(vocabIndex = (it.vocabIndex - 1).coerceAtLeast(0)) }

    fun ensureVocabImageUrl(objectKey: String) {
        val key = objectKey.trim()
        if (key.isEmpty()) return
        if (_uiState.value.vocabImageUrlCache.containsKey(key)) return
        viewModelScope.launch {
            DbbyteStorageClient.getPresignedDownloadUrl(key).onSuccess { url ->
                _uiState.update { st -> st.copy(vocabImageUrlCache = st.vocabImageUrlCache + (key to url)) }
            }
        }
    }

    fun startVocabQuiz(quiz: VocabQuiz, isRetryWeakOnly: Boolean = false) {
        if (quiz.questions.isEmpty()) {
            showToast("This vocab quiz has no questions yet.")
            return
        }
        val weakSet = _uiState.value.profile?.weakVocabWords?.map { it.lowercase() }?.toSet().orEmpty()
        val finalQuestions = if (!isRetryWeakOnly && weakSet.isNotEmpty()) {
            val baseWords = quiz.questions.map { it.word.lowercase() }.toSet()
            val carryOver = buildCarryOverWeakQuestions(weakSet - baseWords)
            (quiz.questions + carryOver).take(40)
        } else {
            quiz.questions
        }
        val effectiveQuiz = quiz.copy(questions = finalQuestions)
        val firstId = finalQuestions.first().id
        val session = ActiveVocabQuizSession(
            quiz = effectiveQuiz,
            language = _uiState.value.profile?.preferredLanguage
                ?.takeIf { it == LanguagePreference.HINDI || it == LanguagePreference.ENGLISH }
                ?: LanguagePreference.ENGLISH,
            currentIndex = 0,
            visited = setOf(firstId),
            startedAtMillis = System.currentTimeMillis(),
            secondsLeft = effectiveQuiz.durationMinutes.coerceAtLeast(1) * 60,
            isRetryWeakOnly = isRetryWeakOnly
        )
        _uiState.update { it.copy(activeVocabQuiz = session, activeVocabResult = null) }
        startVocabTimerLoop()
    }

    private fun buildCarryOverWeakQuestions(missingWeakWordsLower: Set<String>): List<VocabQuizQuestion> {
        if (missingWeakWordsLower.isEmpty()) return emptyList()
        val allQuizQs = _uiState.value.vocabQuizzes.flatMap { it.questions }
        val result = mutableListOf<VocabQuizQuestion>()
        val used = mutableSetOf<String>()
        for (weak in missingWeakWordsLower.take(5)) {
            val existingQ = allQuizQs.firstOrNull { it.word.equals(weak, ignoreCase = true) }
            if (existingQ != null && used.add(existingQ.word.lowercase())) {
                result += existingQ.copy(id = "sr_${existingQ.id}", isSpacedRepetition = true)
            } else {
                val wordObj = _uiState.value.vocabWords.firstOrNull { it.word.equals(weak, ignoreCase = true) }
                if (wordObj != null && used.add(wordObj.word.lowercase())) {
                    buildAutoQuestionForWord(wordObj, _uiState.value.vocabWords, "sr_${wordObj.id}")
                        ?.let { result += it.copy(isSpacedRepetition = true) }
                }
            }
        }
        return result
    }

    private fun buildAutoQuestionForWord(
        target: VocabWord,
        pool: List<VocabWord>,
        id: String
    ): VocabQuizQuestion? {
        val distractorsEn = pool
            .filter { it.id != target.id && it.displayMeaningEn.isNotBlank() && !it.displayMeaningEn.equals(target.displayMeaningEn, true) }
            .map { it.displayMeaningEn }
            .distinct()
            .take(3)
        if (distractorsEn.size < 3) return null
        val distractorsHi = pool
            .filter { it.id != target.id && it.displayMeaningHi.isNotBlank() && !it.displayMeaningHi.equals(target.displayMeaningHi, true) }
            .map { it.displayMeaningHi }
            .distinct()
            .take(3)
        val seed = kotlin.math.abs(target.word.hashCode()) % 4
        val optsEn = distractorsEn.toMutableList().apply { add(seed, target.displayMeaningEn) }
        val optsHi = if (distractorsHi.size == 3 && target.displayMeaningHi.isNotBlank()) {
            distractorsHi.toMutableList().apply { add(seed, target.displayMeaningHi) }
        } else optsEn
        val explEn = buildString {
            append("${target.word}: ${target.displayMeaningEn}.")
            if (target.synonym.isNotBlank()) append(" Synonym: ${target.synonym}.")
            if (target.trick.isNotBlank()) append(" Trick: ${target.trick}")
        }
        val explHi = buildString {
            append("${target.word}: ${target.displayMeaningHi}.")
            if (target.trick.isNotBlank()) append(" ट्रिक: ${target.trick}")
        }
        return VocabQuizQuestion(
            id = id,
            word = target.word,
            textEn = "Choose the correct meaning of '${target.word}':",
            textHi = "'${target.word}' का सही अर्थ चुनें:",
            optionsEn = optsEn,
            optionsHi = optsHi,
            correctOptionIndex = seed,
            explanationEn = explEn,
            explanationHi = explHi
        )
    }

    fun startAutoVocabQuiz(preferredWords: List<VocabWord> = emptyList()) {
        val allWords = _uiState.value.vocabWords
        val source = preferredWords.ifEmpty { allWords }.take(10)
        if (allWords.size < 4) {
            showToast("Kam se kam 4 vocab words publish hone chahiye auto quiz ke liye.")
            return
        }
        val qs = source.mapIndexedNotNull { idx, w ->
            buildAutoQuestionForWord(w, allWords, "auto_${idx}_${w.id}")
        }
        if (qs.isEmpty()) {
            showToast("Auto quiz ke liye alag meanings wale kam se kam 4 words chahiye.")
            return
        }
        val quiz = VocabQuiz(
            id = "auto_vocab_${todayDateIso()}",
            title = "Auto Vocab Quiz (${todayDateIso()})",
            publishDate = todayDateIso(),
            durationMinutes = maxOf(5, qs.size),
            positiveMarks = 2.0,
            negativeMarks = 0.5,
            published = true,
            questions = qs
        )
        startVocabQuiz(quiz, isRetryWeakOnly = false)
    }

    fun retryWrongWords(wrongWords: List<String>) {
        val clean = wrongWords.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (clean.isEmpty()) {
            showToast("No weak words to retry.")
            return
        }
        val allQuizQs = _uiState.value.vocabQuizzes.flatMap { it.questions }
        val lastQuizQs = _uiState.value.activeVocabResult?.quiz?.questions.orEmpty()
        val qs = clean.mapIndexedNotNull { idx, word ->
            val fromLast = lastQuizQs.firstOrNull { it.word.equals(word, ignoreCase = true) }
            val fromBank = allQuizQs.firstOrNull { it.word.equals(word, ignoreCase = true) }
            val match = fromLast ?: fromBank
            if (match != null) {
                match.copy(id = "retry_${idx}_${match.id}", isSpacedRepetition = true)
            } else {
                val wObj = _uiState.value.vocabWords.firstOrNull { it.word.equals(word, ignoreCase = true) }
                if (wObj != null) buildAutoQuestionForWord(wObj, _uiState.value.vocabWords, "retry_${idx}_${wObj.id}") else null
            }
        }
        if (qs.isEmpty()) {
            showToast("Could not build retry quiz for those words.")
            return
        }
        val quiz = VocabQuiz(
            id = "retry_weak_${System.currentTimeMillis()}",
            title = "Weak Words Revision (${qs.size})",
            publishDate = todayDateIso(),
            durationMinutes = maxOf(3, qs.size),
            positiveMarks = 2.0,
            negativeMarks = 0.0,
            published = true,
            questions = qs
        )
        startVocabQuiz(quiz, isRetryWeakOnly = true)
    }

    private fun startVocabTimerLoop() {
        vocabTimerJob?.cancel()
        vocabTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val active = _uiState.value.activeVocabQuiz ?: break
                val next = active.secondsLeft - 1
                if (next <= 0) {
                    submitVocabQuiz(autoSubmitted = true)
                    break
                } else {
                    _uiState.update { it.copy(activeVocabQuiz = it.activeVocabQuiz?.copy(secondsLeft = next)) }
                }
            }
        }
    }

    fun vocabQuizSelectAnswer(optionIndex: Int) {
        val session = _uiState.value.activeVocabQuiz ?: return
        val q = session.quiz.questions.getOrNull(session.currentIndex) ?: return
        _uiState.update { it.copy(activeVocabQuiz = session.copy(answers = session.answers + (q.id to optionIndex))) }
    }

    fun vocabQuizClearResponse() {
        val session = _uiState.value.activeVocabQuiz ?: return
        val q = session.quiz.questions.getOrNull(session.currentIndex) ?: return
        _uiState.update {
            it.copy(
                activeVocabQuiz = session.copy(
                    answers = session.answers - q.id,
                    marked = session.marked - q.id
                )
            )
        }
    }

    fun vocabQuizToggleLanguage() {
        val session = _uiState.value.activeVocabQuiz ?: return
        val next = if (session.language == LanguagePreference.HINDI) LanguagePreference.ENGLISH else LanguagePreference.HINDI
        _uiState.update { it.copy(activeVocabQuiz = session.copy(language = next)) }
    }

    fun vocabQuizGoTo(index: Int) {
        val session = _uiState.value.activeVocabQuiz ?: return
        val safeIdx = index.coerceIn(0, (session.quiz.questions.size - 1).coerceAtLeast(0))
        val targetId = session.quiz.questions.getOrNull(safeIdx)?.id
        val visited = if (targetId != null) session.visited + targetId else session.visited
        _uiState.update { it.copy(activeVocabQuiz = session.copy(currentIndex = safeIdx, visited = visited)) }
    }

    fun vocabQuizSaveAndNext() {
        val session = _uiState.value.activeVocabQuiz ?: return
        vocabQuizGoTo(session.currentIndex + 1)
    }

    fun vocabQuizMarkAndNext() {
        val session = _uiState.value.activeVocabQuiz ?: return
        val q = session.quiz.questions.getOrNull(session.currentIndex) ?: return
        val nextIdx = (session.currentIndex + 1).coerceIn(0, (session.quiz.questions.size - 1).coerceAtLeast(0))
        val targetId = session.quiz.questions.getOrNull(nextIdx)?.id
        val visited = if (targetId != null) session.visited + targetId else session.visited
        _uiState.update {
            it.copy(
                activeVocabQuiz = session.copy(
                    currentIndex = nextIdx,
                    marked = session.marked + q.id,
                    visited = visited
                )
            )
        }
    }

    fun cancelVocabQuiz() {
        vocabTimerJob?.cancel()
        _uiState.update { it.copy(activeVocabQuiz = null) }
    }

    fun submitVocabQuiz(autoSubmitted: Boolean = false) {
        val session = _uiState.value.activeVocabQuiz ?: return
        vocabTimerJob?.cancel()
        val quiz = session.quiz
        val qs = quiz.questions
        val pos = quiz.positiveMarks
        val neg = quiz.negativeMarks

        var correct = 0
        var wrong = 0
        val wrongWords = mutableListOf<String>()
        val rightWords = mutableListOf<String>()

        qs.forEach { q ->
            val ans = session.answers[q.id]
            when {
                ans == null -> Unit
                ans == q.correctOptionIndex -> {
                    correct++
                    if (q.word.isNotBlank()) rightWords += q.word.trim()
                }
                else -> {
                    wrong++
                    if (q.word.isNotBlank()) wrongWords += q.word.trim()
                }
            }
        }

        val attempted = correct + wrong
        val unattempted = (qs.size - attempted).coerceAtLeast(0)
        val score = correct * pos - wrong * neg
        val totalMarks = qs.size * pos
        val accuracy = if (attempted > 0) (correct.toDouble() / attempted) * 100.0 else 0.0
        val attemptPct = if (qs.isNotEmpty()) (attempted.toDouble() / qs.size) * 100.0 else 0.0
        val timeSpent = ((System.currentTimeMillis() - session.startedAtMillis) / 1000L).toInt().coerceAtLeast(0)
        val user = Firebase.auth.currentUser
        val profile = _uiState.value.profile

        val attempt = VocabQuizAttempt(
            id = "local-vq-${System.currentTimeMillis()}",
            quizId = quiz.id,
            quizTitle = quiz.title,
            studentId = user?.uid.orEmpty(),
            studentName = profile?.fullName ?: user?.displayName ?: "Student",
            studentEmail = user?.email.orEmpty(),
            responses = session.answers,
            score = score,
            totalMarks = totalMarks,
            accuracyPercent = accuracy,
            attemptPercent = attemptPct,
            attemptedCount = attempted,
            correctCount = correct,
            incorrectCount = wrong,
            unattemptedCount = unattempted,
            timeSpentSeconds = timeSpent,
            wrongWords = wrongWords.distinct(),
            language = session.language.key,
            submittedAtMillis = System.currentTimeMillis()
        )

        // Update spaced repetition weak word list locally & in Firestore
        val prevWeak = profile?.weakVocabWords.orEmpty()
        val rightLower = rightWords.map { it.lowercase() }.toSet()
        val nextWeak = (prevWeak.filterNot { it.lowercase() in rightLower } + wrongWords)
            .distinctBy { it.lowercase() }
            .take(300)

        _uiState.update {
            it.copy(
                activeVocabQuiz = null,
                activeVocabResult = ActiveVocabQuizResult(attempt, quiz, autoSubmitted, null),
                vocabAttempts = listOf(attempt) + it.vocabAttempts,
                profile = it.profile?.copy(weakVocabWords = nextWeak),
                toastMessage = if (autoSubmitted) "Samay samapt! Vocab quiz submit ho gaya." else "Vocab quiz submitted!"
            )
        }

        if (user != null) {
            viewModelScope.launch {
                val cmp = repo.submitVocabAttemptAndCompare(attempt).getOrNull()
                if (cmp != null) {
                    _uiState.update { st ->
                        st.copy(activeVocabResult = st.activeVocabResult?.copy(comparison = cmp))
                    }
                }
                repo.updateWeakVocabWords(user.uid, nextWeak)
                refreshAllData()
            }
        }
    }

    fun closeVocabQuizResult() = _uiState.update { it.copy(activeVocabResult = null) }

    // ---------- Admin Operations ----------

    fun publishMockFromJson(rawJson: String, onSuccess: () -> Unit = {}) {
        if (!_uiState.value.isAdmin) return
        val parsed = BulkImportParser.parseMockTestJson(rawJson)
        parsed.onFailure {
            showToast(it.localizedMessage ?: "Invalid Mock Test JSON")
            return
        }
        val mock = parsed.getOrThrow()
        publishMock(mock, onSuccess)
    }

    fun publishMock(mock: MockTest, onSuccess: () -> Unit = {}) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repo.createMockTest(mock)
                .onSuccess {
                    _uiState.update { st -> st.copy(isBusy = false, toastMessage = "Mock test published") }
                    onSuccess()
                    refreshAllData()
                }
                .onFailure {
                    _uiState.update { st -> st.copy(isBusy = false, toastMessage = it.localizedMessage ?: "Failed to publish mock") }
                }
        }
    }

    fun saveMockCutoff(mockId: String, cutoffText: String, nearMarginText: String) {
        if (!_uiState.value.isAdmin) return
        val cutoff = cutoffText.trim().toDoubleOrNull()
        if (cutoff == null) {
            showToast("Enter valid cut-off marks")
            return
        }
        val near = nearMarginText.trim().toDoubleOrNull() ?: 0.0
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repo.updateMockCutoff(mockId, cutoff, near)
                .onSuccess {
                    _uiState.update { st -> st.copy(isBusy = false, toastMessage = "Cut-off saved") }
                    refreshAllData()
                }
                .onFailure {
                    _uiState.update { st -> st.copy(isBusy = false, toastMessage = it.localizedMessage ?: "Failed to save cut-off") }
                }
        }
    }

    fun toggleMockPublished(mockId: String, published: Boolean) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repo.toggleMockPublished(mockId, published)
                .onSuccess { refreshAllData() }
                .onFailure { showToast(it.localizedMessage ?: "Failed to update mock") }
        }
    }

    fun deleteMock(mockId: String) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repo.deleteMockTest(mockId)
                .onSuccess {
                    showToast("Mock deleted")
                    refreshAllData()
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete mock") }
        }
    }

    fun publishNote(
        title: String,
        subject: String,
        examCategory: String,
        examName: String,
        chapter: String,
        summary: String,
        content: String,
        externalUrl: String,
        fileName: String? = null,
        fileMimeType: String? = null,
        fileBytes: ByteArray? = null,
        onSuccess: () -> Unit = {}
    ) {
        if (!_uiState.value.isAdmin) return
        val uid = Firebase.auth.currentUser?.uid ?: return
        val t = title.trim()
        val s = subject.trim()
        val c = content.trim()
        val url = externalUrl.trim()
        if (t.isBlank() || s.isBlank() || (c.isBlank() && fileBytes == null && url.isBlank())) {
            showToast("Title, subject and content or a file are required")
            return
        }
        if (url.isNotBlank() && !isSafeHttpUrl(url)) {
            showToast("URL must start with https:// or http://")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                var objectKey = ""
                var finalUrl = url
                var finalFileName = fileName.orEmpty()
                var finalType = if (url.isNotBlank()) NoteFileType.PDF else NoteFileType.TEXT
                var finalSize = 0L
                if (fileBytes != null && !fileMimeType.isNullOrBlank()) {
                    showToast("Uploading file to DBByte...")
                    val upload = DbbyteStorageClient.uploadFile(
                        category = "notes",
                        fileName = finalFileName.ifBlank { "note.pdf" },
                        contentType = fileMimeType,
                        bytes = fileBytes
                    )
                    objectKey = upload.getOrThrow()
                    finalUrl = ""
                    finalType = if (fileMimeType == "application/pdf") NoteFileType.PDF else NoteFileType.IMAGE
                    finalSize = fileBytes.size.toLong()
                }
                repo.createNote(
                    StudyNote(
                        title = t,
                        subject = s,
                        examCategory = examCategory,
                        examName = examName.trim(),
                        chapter = chapter.trim(),
                        summary = summary.trim(),
                        content = c,
                        fileName = finalFileName,
                        fileUrl = finalUrl,
                        storagePath = objectKey,
                        objectKey = objectKey,
                        fileType = finalType,
                        fileSize = finalSize,
                        published = true
                    ),
                    uploadedBy = uid
                ).getOrThrow()
                _uiState.update { it.copy(isBusy = false, toastMessage = "Study note published") }
                onSuccess()
                refreshAllData()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false, toastMessage = e.localizedMessage ?: "Failed to publish note") }
            }
        }
    }

    fun deleteNote(note: StudyNote) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repo.deleteNote(note)
                .onSuccess {
                    _uiState.update { st -> st.copy(openNote = if (st.openNote?.id == note.id) null else st.openNote, toastMessage = "Note deleted") }
                    refreshAllData()
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete note") }
        }
    }

    fun saveVocabWord(
        editingWord: VocabWord?,
        word: String,
        meaningEn: String,
        meaningHi: String,
        exampleEn: String,
        exampleHi: String,
        synonym: String,
        antonym: String,
        trick: String,
        emoji: String,
        examTags: List<String>,
        publishDate: String,
        imageName: String?,
        imageMimeType: String?,
        imageBytes: ByteArray?,
        removeExistingImage: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        if (!_uiState.value.isAdmin) return
        val w = word.trim()
        val mEn = meaningEn.trim()
        val mHi = meaningHi.trim()
        val exEn = exampleEn.trim()
        val exHi = exampleHi.trim()
        if (w.isBlank() || (mEn.isBlank() && mHi.isBlank()) || (exEn.isBlank() && exHi.isBlank())) {
            _uiState.update { it.copy(vocabUploadError = "Word, kam se kam ek meaning aur example zaroori hai.") }
            showToast("Word, meaning and example are required")
            return
        }
        val dateIso = publishDate.trim().takeIf { isValidIsoDate(it) } ?: todayDateIso()
        if (imageBytes != null) {
            if (imageMimeType !in setOf("image/png", "image/jpeg")) {
                _uiState.update { it.copy(vocabUploadError = "Sirf PNG ya JPG/JPEG image allowed hai.") }
                return
            }
            if (imageBytes.size.toLong() > DbbyteStorageClient.MAX_VOCAB_IMAGE_BYTES) {
                _uiState.update { it.copy(vocabUploadError = "Image size max 5 MB hona chahiye.") }
                return
            }
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, vocabUploadProgress = if (imageBytes != null) 0.05f else 0f, vocabUploadError = null) }
            try {
                var objectKey = if (removeExistingImage) "" else editingWord?.dbbyteKey.orEmpty()
                var fileName = if (removeExistingImage) "" else editingWord?.fileName.orEmpty()
                var fileType = if (removeExistingImage) "" else editingWord?.fileType.orEmpty()
                var fileSize = if (removeExistingImage) 0L else editingWord?.fileSize ?: 0L
                val oldKeyToDelete = if ((removeExistingImage || imageBytes != null) && !editingWord?.dbbyteKey.isNullOrBlank()) {
                    editingWord?.dbbyteKey.orEmpty()
                } else ""

                if (imageBytes != null && !imageMimeType.isNullOrBlank()) {
                    val safeName = "vocab-${(imageName ?: "word.png").ifBlank { "word.png" }}"
                    val upload = DbbyteStorageClient.uploadFile(
                        category = "materials",
                        fileName = safeName,
                        contentType = imageMimeType,
                        bytes = imageBytes,
                        maxBytes = DbbyteStorageClient.MAX_VOCAB_IMAGE_BYTES,
                        onProgress = { prog ->
                            _uiState.update { st -> st.copy(vocabUploadProgress = prog) }
                        }
                    )
                    objectKey = upload.getOrThrow()
                    fileName = safeName
                    fileType = imageMimeType
                    fileSize = imageBytes.size.toLong()
                }

                val model = VocabWord(
                    id = editingWord?.id.orEmpty(),
                    word = w,
                    meaning = mEn.ifBlank { mHi },
                    meaningEn = mEn,
                    meaningHi = mHi,
                    example = exEn.ifBlank { exHi },
                    exampleEn = exEn,
                    exampleHi = exHi,
                    synonym = synonym.trim(),
                    antonym = antonym.trim(),
                    trick = trick.trim(),
                    emoji = emoji.trim().ifBlank { "📘" },
                    examTags = examTags.distinct(),
                    publishDate = dateIso,
                    objectKey = objectKey,
                    storagePath = objectKey,
                    fileName = fileName,
                    fileType = fileType,
                    fileSize = fileSize,
                    published = true
                )

                if (editingWord != null) {
                    repo.updateVocabWord(model).getOrThrow()
                } else {
                    repo.createVocabWord(model).getOrThrow()
                }
                if (oldKeyToDelete.isNotBlank() && oldKeyToDelete != objectKey) {
                    DbbyteStorageClient.deleteFile(oldKeyToDelete)
                }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        vocabUploadProgress = 0f,
                        vocabUploadError = null,
                        toastMessage = if (editingWord != null) "Vocabulary word updated" else "Vocabulary word published"
                    )
                }
                onSuccess()
                refreshAllData()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = e.localizedMessage ?: "Failed to save word"
                _uiState.update {
                    it.copy(isBusy = false, vocabUploadProgress = 0f, vocabUploadError = err, toastMessage = err)
                }
            }
        }
    }

    fun deleteVocab(word: VocabWord) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repo.deleteVocabWord(word)
                .onSuccess {
                    _uiState.update { st ->
                        st.copy(
                            isBusy = false,
                            vocabImageUrlCache = st.vocabImageUrlCache - word.dbbyteKey,
                            toastMessage = "Word & image deleted"
                        )
                    }
                    refreshAllData()
                }
                .onFailure {
                    _uiState.update { st -> st.copy(isBusy = false, toastMessage = it.localizedMessage ?: "Failed to delete word") }
                }
        }
    }

    fun publishVocabQuizFromJson(rawJson: String, fallbackTitle: String, onSuccess: () -> Unit = {}) {
        if (!_uiState.value.isAdmin) return
        val parsed = BulkImportParser.parseVocabQuizJson(rawJson, fallbackTitle)
        parsed.onFailure {
            showToast(it.localizedMessage ?: "Invalid Vocab Quiz JSON")
            return
        }
        publishVocabQuiz(parsed.getOrThrow(), onSuccess)
    }

    fun publishVocabQuiz(quiz: VocabQuiz, onSuccess: () -> Unit = {}) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repo.createVocabQuiz(quiz)
                .onSuccess {
                    _uiState.update { st -> st.copy(isBusy = false, toastMessage = "Vocab quiz published!") }
                    onSuccess()
                    refreshAllData()
                }
                .onFailure {
                    _uiState.update { st -> st.copy(isBusy = false, toastMessage = it.localizedMessage ?: "Failed to publish quiz") }
                }
        }
    }

    fun deleteVocabQuiz(quizId: String) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repo.deleteVocabQuiz(quizId)
                .onSuccess {
                    showToast("Vocab quiz deleted")
                    refreshAllData()
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete quiz") }
        }
    }

    fun publishNotification(
        title: String,
        message: String,
        category: String,
        startAtMillis: Long?,
        endAtMillis: Long?,
        pinned: Boolean,
        sendPush: Boolean = false,
        pushLink: String = "",
        onSuccess: () -> Unit = {}
    ) {
        if (!_uiState.value.isAdmin) return
        if (title.isBlank() || message.isBlank()) {
            showToast("Title and message are required")
            return
        }
        if (pushLink.isNotBlank() && !isSafeHttpUrl(pushLink)) {
            showToast("Push link must start with https:// or http://")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val saveRes = repo.createNotification(
                AppNotification(
                    title = title,
                    message = message,
                    category = category,
                    pinned = pinned,
                    startAtMillis = startAtMillis,
                    endAtMillis = endAtMillis
                )
            )
            saveRes.onFailure {
                _uiState.update { st -> st.copy(isBusy = false, toastMessage = it.localizedMessage ?: "Failed to publish update") }
                return@launch
            }

            var toast = "Update published"
            if (sendPush) {
                val users = _uiState.value.allUsers
                val tokens = users.flatMap { it.fcmTokens }.distinct()
                if (tokens.isEmpty()) {
                    toast = "Update saved (no student push tokens registered yet)"
                } else {
                    DbbyteStorageClient.sendPushNotification(title, message, pushLink, tokens)
                        .onSuccess { pushRes ->
                            if (pushRes.deadTokens.isNotEmpty()) {
                                repo.removeDeadFcmTokens(pushRes.deadTokens, users)
                            }
                            toast = "Update published · Push sent: ${pushRes.sent}, failed: ${pushRes.failed}"
                        }
                        .onFailure { err ->
                            toast = "Update saved, push failed: ${err.localizedMessage ?: "Worker error"}"
                        }
                }
            }
            _uiState.update { st -> st.copy(isBusy = false, toastMessage = toast) }
            onSuccess()
            refreshAllData()
        }
    }

    fun deleteNotification(notificationId: String) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repo.deleteNotification(notificationId)
                .onSuccess {
                    showToast("Notification deleted")
                    refreshAllData()
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete") }
        }
    }

    fun publishNotice(title: String, desc: String, link: String, lastDate: String, onSuccess: () -> Unit = {}) {
        if (!_uiState.value.isAdmin) return
        if (title.isBlank()) {
            showToast("Notice title is required")
            return
        }
        if (link.isNotBlank() && !isSafeHttpUrl(link)) {
            showToast("Link must start with https:// or http://")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repo.createNotice(ExamNotice(title = title, desc = desc, link = link, lastDate = lastDate))
                .onSuccess {
                    _uiState.update { st -> st.copy(isBusy = false, toastMessage = "Notice published") }
                    onSuccess()
                    refreshAllData()
                }
                .onFailure {
                    _uiState.update { st -> st.copy(isBusy = false, toastMessage = it.localizedMessage ?: "Failed to publish notice") }
                }
        }
    }

    fun deleteNotice(noticeId: String) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repo.deleteNotice(noticeId)
                .onSuccess {
                    showToast("Notice deleted")
                    refreshAllData()
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete notice") }
        }
    }

    fun publishMagazine(
        title: String,
        month: String,
        externalUrl: String,
        fileName: String? = null,
        fileBytes: ByteArray? = null,
        onSuccess: () -> Unit = {}
    ) {
        if (!_uiState.value.isAdmin) return
        val uid = Firebase.auth.currentUser?.uid ?: return
        val t = title.trim()
        val url = externalUrl.trim()
        if (t.isBlank() || (fileBytes == null && url.isBlank())) {
            showToast("Title and a PDF file or link are required")
            return
        }
        if (url.isNotBlank() && !isSafeHttpUrl(url)) {
            showToast("URL must start with https:// or http://")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                var objectKey = ""
                var finalUrl = url
                var finalSize = 0L
                if (fileBytes != null) {
                    showToast("Uploading PDF to DBByte...")
                    objectKey = DbbyteStorageClient.uploadFile(
                        category = "magazines",
                        fileName = fileName?.ifBlank { "magazine.pdf" } ?: "magazine.pdf",
                        contentType = "application/pdf",
                        bytes = fileBytes
                    ).getOrThrow()
                    finalUrl = ""
                    finalSize = fileBytes.size.toLong()
                }
                repo.createMagazine(
                    Magazine(
                        title = t,
                        month = month.trim(),
                        fileUrl = finalUrl,
                        storagePath = objectKey,
                        objectKey = objectKey,
                        fileName = fileName.orEmpty(),
                        fileSize = finalSize
                    ),
                    uploadedBy = uid
                ).getOrThrow()
                _uiState.update { it.copy(isBusy = false, toastMessage = "Magazine published") }
                onSuccess()
                refreshAllData()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false, toastMessage = e.localizedMessage ?: "Failed to publish magazine") }
            }
        }
    }

    fun deleteMagazine(magazine: Magazine) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repo.deleteMagazine(magazine)
                .onSuccess {
                    showToast("Magazine deleted")
                    refreshAllData()
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete magazine") }
        }
    }
}
