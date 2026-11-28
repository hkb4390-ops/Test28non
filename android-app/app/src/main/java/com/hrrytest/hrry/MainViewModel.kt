package com.hrrytest.hrry

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class UploadProgressState(
    val active: Boolean = false,
    val title: String = "Uploading Questions",
    val uploaded: Int = 0,
    val total: Int = 0,
    val subtitle: String = ""
)

data class QuizResultState(
    val correct: Int = 0,
    val wrong: Int = 0,
    val skipped: Int = 0,
    val total: Int = 0,
    val accuracy: Int = 0,
    val earnedCoins: Int = 0,
    val bonusMsg: String = "",
    val oldCoins: Long = 0L,
    val newCoins: Long = 0L
)

data class HrryUiState(
    val screen: AppScreen = AppScreen.AUTH,
    val authLoading: Boolean = false,
    val authError: String? = null,
    val userProfile: UserProfile? = null,
    val isAdmin: Boolean = false,
    val subjects: List<SubjectItem> = emptyList(),
    val chapters: List<ChapterItem> = emptyList(),
    val tests: List<TestItem> = emptyList(),
    val allQuestions: List<QuestionItem> = emptyList(),
    val leaderboard: List<LeaderboardEntry> = emptyList(),
    val activeSubject: SubjectItem? = null,
    val activeChapter: ChapterItem? = null,
    val activeTest: TestItem? = null,
    val quizQuestions: List<QuestionItem> = emptyList(),
    val currentQuestionIndex: Int = 0,
    val userAnswers: List<Int?> = emptyList(),
    val revealedAnswers: List<Boolean> = emptyList(),
    val timeTakenSeconds: Int = 0,
    val autoVoiceEnabled: Boolean = true,
    val isSpeaking: Boolean = false,
    val quizResult: QuizResultState = QuizResultState(),
    val selectedHistoryAttempt: HistoryAttempt? = null,
    val uploadProgress: UploadProgressState = UploadProgressState(),
    val uploadReport: String? = null,
    val toastMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = FirebaseRepository()
    val voiceManager = VoiceAndSoundManager(application)

    private val _ui = MutableStateFlow(HrryUiState())
    val ui: StateFlow<HrryUiState> = _ui.asStateFlow()

    private var dataJobs: List<Job> = emptyList()
    private var timerJob: Job? = null

    init {
        viewModelScope.launch {
            voiceManager.isSpeaking.collectLatest { speaking ->
                _ui.update { it.copy(isSpeaking = speaking) }
            }
        }

        viewModelScope.launch {
            repo.observeAuthUser().collectLatest { fbUser ->
                cancelDataObservers()
                if (fbUser == null) {
                    timerJob?.cancel()
                    voiceManager.stopSpeaking()
                    _ui.update {
                        HrryUiState(
                            screen = AppScreen.AUTH,
                            autoVoiceEnabled = it.autoVoiceEnabled
                        )
                    }
                } else {
                    try {
                        repo.ensureUserProfile(fbUser)
                        repo.registerFcmToken(fbUser.uid)
                    } catch (_: Exception) {
                    }
                    _ui.update {
                        it.copy(
                            screen = if (it.screen == AppScreen.AUTH) AppScreen.HOME else it.screen,
                            isAdmin = fbUser.uid == ADMIN_UID,
                            authLoading = false,
                            authError = null
                        )
                    }
                    startDataObservers(fbUser.uid)
                }
            }
        }
    }

    private fun cancelDataObservers() {
        dataJobs.forEach { it.cancel() }
        dataJobs = emptyList()
    }

    private fun startDataObservers(uid: String) {
        val j1 = viewModelScope.launch {
            repo.observeUserProfile(uid).collectLatest { profile ->
                _ui.update { it.copy(userProfile = profile) }
            }
        }
        val j2 = viewModelScope.launch {
            repo.observeSubjects().collectLatest { list ->
                _ui.update { it.copy(subjects = list) }
            }
        }
        val j3 = viewModelScope.launch {
            repo.observeChapters().collectLatest { list ->
                _ui.update { it.copy(chapters = list) }
            }
        }
        val j4 = viewModelScope.launch {
            repo.observeTests().collectLatest { list ->
                _ui.update { it.copy(tests = list) }
            }
        }
        val j5 = viewModelScope.launch {
            repo.observeQuestions().collectLatest { list ->
                _ui.update { it.copy(allQuestions = list) }
            }
        }
        val j6 = viewModelScope.launch {
            repo.observeResults().collectLatest { results ->
                _ui.update { it.copy(leaderboard = buildLeaderboard(results)) }
            }
        }
        dataJobs = listOf(j1, j2, j3, j4, j5, j6)
    }

    private fun buildLeaderboard(raw: List<HistoryAttempt>): List<LeaderboardEntry> {
        val valid = raw.filter { it.total > 0 && it.name.isNotBlank() }
        val grouped = linkedMapOf<String, MutableList<HistoryAttempt>>()
        for (r in valid) {
            val key = if (r.uid.isNotBlank()) "uid:${r.uid}" else "name:${r.name.trim().lowercase()}"
            grouped.getOrPut(key) { mutableListOf() }.add(r)
        }

        return grouped.map { (key, attempts) ->
            var best = attempts.first()
            var bestPct = best.score.toDouble() / best.total
            var totalCoins = 0L
            var totalCorrect = 0
            var totalWrong = 0

            for (a in attempts) {
                totalCoins += a.coins
                totalCorrect += a.score
                totalWrong += (a.total - a.score).coerceAtLeast(0)
                val pct = a.score.toDouble() / a.total
                val isBetter = pct > bestPct ||
                    (pct == bestPct && a.score > best.score) ||
                    (pct == bestPct && a.score == best.score && a.timeTaken > 0 && (best.timeTaken == 0 || a.timeTaken < best.timeTaken))
                if (isBetter) {
                    best = a
                    bestPct = pct
                }
            }

            LeaderboardEntry(
                key = key,
                uid = best.uid,
                name = attempts.last().name,
                photoUrl = attempts.lastOrNull { it.photoUrl.isNotBlank() }?.photoUrl ?: "",
                bestScore = best.score,
                bestTotal = best.total,
                bestPct = bestPct,
                bestTimeSeconds = best.timeTaken,
                totalCoins = totalCoins,
                attemptsCount = attempts.size,
                totalCorrect = totalCorrect,
                totalWrong = totalWrong,
                history = attempts.sortedByDescending { it.timestamp }
            )
        }.sortedWith(
            compareByDescending<LeaderboardEntry> { it.bestPct }
                .thenByDescending { it.bestScore }
                .thenByDescending { it.totalCoins }
                .thenBy { if (it.bestTimeSeconds > 0) it.bestTimeSeconds else Int.MAX_VALUE }
        )
    }

    // ===== AUTH =====
    fun signInEmail(email: String, password: String) {
        if (email.isBlank() || password.length < 6) {
            _ui.update { it.copy(authError = "सही Email और कम से कम 6 अक्षरों का Password डालें।") }
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(authLoading = true, authError = null) }
            try {
                repo.signInWithEmail(email, password)
            } catch (e: Exception) {
                _ui.update { it.copy(authLoading = false, authError = e.localizedMessage ?: "Sign in failed") }
            }
        }
    }

    fun signUpEmail(name: String, email: String, password: String) {
        if (name.isBlank() || email.isBlank() || password.length < 6) {
            _ui.update { it.copy(authError = "नाम, Email और कम से कम 6 अक्षरों का Password दर्ज करें।") }
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(authLoading = true, authError = null) }
            try {
                repo.signUpWithEmail(name, email, password)
            } catch (e: Exception) {
                _ui.update { it.copy(authLoading = false, authError = e.localizedMessage ?: "Sign up failed") }
            }
        }
    }

    fun signInGoogleToken(idToken: String) {
        viewModelScope.launch {
            _ui.update { it.copy(authLoading = true, authError = null) }
            try {
                repo.signInWithGoogleToken(idToken)
            } catch (e: Exception) {
                _ui.update { it.copy(authLoading = false, authError = e.localizedMessage ?: "Google Sign-In failed") }
            }
        }
    }

    fun setAuthError(msg: String) {
        _ui.update { it.copy(authLoading = false, authError = msg) }
    }

    fun signOut() {
        timerJob?.cancel()
        voiceManager.stopSpeaking()
        repo.signOut()
    }

    // ===== NAVIGATION =====
    fun navigate(screen: AppScreen) {
        if (screen != AppScreen.QUIZ) {
            voiceManager.stopSpeaking()
            timerJob?.cancel()
        }
        _ui.update { it.copy(screen = screen, uploadReport = null) }
    }

    fun openSubject(subject: SubjectItem) {
        _ui.update { it.copy(activeSubject = subject, screen = AppScreen.CHAPTERS) }
    }

    fun openChapter(chapter: ChapterItem) {
        _ui.update { it.copy(activeChapter = chapter, screen = AppScreen.TESTS) }
    }

    fun startFreeTest(test: TestItem) {
        val qs = _ui.value.allQuestions.filter { it.testId == test.id }
        if (qs.isEmpty()) {
            showToast("इस टेस्ट में अभी कोई प्रश्न नहीं है।")
            return
        }
        voiceManager.stopSpeaking()
        _ui.update {
            it.copy(
                activeTest = test,
                quizQuestions = qs,
                currentQuestionIndex = 0,
                userAnswers = List(qs.size) { null },
                revealedAnswers = List(qs.size) { false },
                timeTakenSeconds = 0,
                screen = AppScreen.QUIZ
            )
        }
        startQuizTimer()
        if (_ui.value.autoVoiceEnabled) {
            voiceManager.speakQuestion(qs.first().question)
        }
    }

    fun retryActiveTest() {
        val test = _ui.value.activeTest ?: return
        startFreeTest(test)
    }

    private fun startQuizTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _ui.update { it.copy(timeTakenSeconds = it.timeTakenSeconds + 1) }
            }
        }
    }

    fun selectAnswer(optionIdx: Int) {
        val state = _ui.value
        val idx = state.currentQuestionIndex
        if (idx !in state.quizQuestions.indices || state.revealedAnswers[idx]) return

        val isCorrect = optionIdx == state.quizQuestions[idx].correctIndex
        if (isCorrect) voiceManager.playCorrectSound() else voiceManager.playWrongSound()

        val newAnswers = state.userAnswers.toMutableList().apply { this[idx] = optionIdx }
        val newRevealed = state.revealedAnswers.toMutableList().apply { this[idx] = true }
        _ui.update { it.copy(userAnswers = newAnswers, revealedAnswers = newRevealed) }
    }

    fun goToQuestion(newIdx: Int) {
        val state = _ui.value
        if (newIdx !in state.quizQuestions.indices) return
        _ui.update { it.copy(currentQuestionIndex = newIdx) }
        if (state.autoVoiceEnabled) {
            voiceManager.speakQuestion(state.quizQuestions[newIdx].question)
        } else {
            voiceManager.stopSpeaking()
        }
    }

    fun speakCurrentQuestion() {
        val state = _ui.value
        val q = state.quizQuestions.getOrNull(state.currentQuestionIndex) ?: return
        voiceManager.speakQuestion(q.question)
    }

    fun toggleAutoVoice() {
        val next = !_ui.value.autoVoiceEnabled
        _ui.update { it.copy(autoVoiceEnabled = next) }
        if (!next) voiceManager.stopSpeaking() else speakCurrentQuestion()
    }

    fun submitQuiz() {
        timerJob?.cancel()
        voiceManager.stopSpeaking()
        val state = _ui.value
        val user = state.userProfile ?: return
        val test = state.activeTest ?: return
        val qs = state.quizQuestions
        if (qs.isEmpty()) return

        var correct = 0
        var wrong = 0
        var skipped = 0
        state.userAnswers.forEachIndexed { idx, ans ->
            if (ans == null) skipped++
            else if (ans == qs[idx].correctIndex) correct++
            else wrong++
        }

        val total = qs.size
        val accuracy = if (total > 0) (correct * 100) / total else 0
        val attemptNum = (user.attempts[test.id] ?: 0) + 1
        val updatedAttempts = user.attempts.toMutableMap().apply { put(test.id, attemptNum) }

        var earned = 0
        var bonusMsg = ""
        if (attemptNum > 3) {
            bonusMsg = " (Max 3 reward attempts reached)"
        } else {
            val avg = state.timeTakenSeconds.toDouble() / total
            var bonus = 0
            if (correct > 0 && avg <= 12.0) {
                bonus = 10
                bonusMsg = " ⚡ Speed Bonus!"
            }
            earned = correct * 2 + bonus
            if (attemptNum > 1) {
                earned = (earned * 0.5).toInt()
                bonusMsg += " (50% Retry Reward)"
            }
        }

        val oldCoins = user.coins
        val newCoins = oldCoins + earned
        if (earned > 0) voiceManager.playCoinSound()

        val sdf = SimpleDateFormat("dd/MM/yyyy, hh:mm a", Locale("hi", "IN")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }

        val attempt = HistoryAttempt(
            uid = user.uid,
            testId = test.id,
            testName = test.name,
            subjectName = state.activeSubject?.name ?: "",
            name = user.name,
            email = user.email,
            photoUrl = user.photoUrl,
            date = sdf.format(Date()),
            score = correct,
            total = total,
            timeTaken = state.timeTakenSeconds,
            coins = earned,
            answers = state.userAnswers,
            questionsSnapshot = qs.map { QuestionSnapshot(it.question, it.optionsList, it.correctIndex) },
            timestamp = System.currentTimeMillis()
        )

        val updatedHistory = listOf(attempt) + user.history

        _ui.update {
            it.copy(
                screen = AppScreen.RESULT,
                quizResult = QuizResultState(
                    correct = correct,
                    wrong = wrong,
                    skipped = skipped,
                    total = total,
                    accuracy = accuracy,
                    earnedCoins = earned,
                    bonusMsg = bonusMsg,
                    oldCoins = oldCoins,
                    newCoins = newCoins
                )
            )
        }

        viewModelScope.launch {
            try {
                repo.submitTestAttempt(user, attempt, newCoins, updatedAttempts, updatedHistory)
            } catch (_: Exception) {
                showToast("Result saved offline; cloud sync failed.")
            }
        }
    }

    fun openHistoryDetail(attempt: HistoryAttempt) {
        _ui.update { it.copy(selectedHistoryAttempt = attempt, screen = AppScreen.HISTORY_DETAIL) }
    }

    // ===== ADMIN ACTIONS =====
    fun openAdminSubject(subject: SubjectItem) {
        _ui.update { it.copy(activeSubject = subject, screen = AppScreen.ADMIN_CHAPTERS, uploadReport = null) }
    }

    fun openAdminChapter(chapter: ChapterItem) {
        _ui.update { it.copy(activeChapter = chapter, screen = AppScreen.ADMIN_TESTS, uploadReport = null) }
    }

    fun openAdminTest(test: TestItem) {
        _ui.update { it.copy(activeTest = test, screen = AppScreen.ADMIN_QUESTIONS, uploadReport = null) }
    }

    fun addSubject(name: String) = launchAdminOp("Subject Added!") { repo.addSubject(name) }
    fun editSubject(id: String, name: String) = launchAdminOp("Subject Updated!") { repo.updateSubject(id, name) }
    fun deleteSubject(id: String) = launchAdminOp("Subject Deleted") { repo.deleteSubject(id) }

    fun addChapter(name: String) {
        val subId = _ui.value.activeSubject?.id ?: return
        launchAdminOp("Chapter Added!") { repo.addChapter(subId, name) }
    }
    fun editChapter(id: String, name: String) = launchAdminOp("Chapter Updated!") { repo.updateChapter(id, name) }
    fun deleteChapter(id: String) = launchAdminOp("Chapter Deleted") { repo.deleteChapter(id) }

    fun addTest(name: String) {
        val chapId = _ui.value.activeChapter?.id ?: return
        launchAdminOp("Test Created!") { repo.addTest(chapId, name) }
    }
    fun editTest(id: String, name: String) = launchAdminOp("Test Updated!") { repo.updateTest(id, name) }
    fun deleteTest(id: String) = launchAdminOp("Test Deleted") { repo.deleteTest(id) }
    fun deleteQuestion(id: String) = launchAdminOp("Question Deleted") { repo.deleteQuestion(id) }

    fun uploadBulkToSingleTest(rawText: String, onDone: () -> Unit) {
        val testId = _ui.value.activeTest?.id ?: return
        val res = McqParser.parse(rawText, testId)
        if (res.parsed.isEmpty()) {
            _ui.update { it.copy(uploadReport = "⚠️ कोई सही फॉर्मेट वाला प्रश्न नहीं मिला।") }
            return
        }
        viewModelScope.launch {
            var uploaded = 0
            var failed = 0
            val total = res.parsed.size
            _ui.update { it.copy(uploadProgress = UploadProgressState(true, "Uploading Questions", 0, total, "Syncing to Firebase...")) }
            for (q in res.parsed) {
                try {
                    repo.addQuestion(q)
                    uploaded++
                } catch (_: Exception) {
                    failed++
                }
                _ui.update {
                    it.copy(
                        uploadProgress = UploadProgressState(
                            true,
                            "Uploading Questions",
                            uploaded,
                            total,
                            "$uploaded / $total Uploaded"
                        )
                    )
                }
            }
            _ui.update {
                it.copy(
                    uploadProgress = UploadProgressState(false),
                    uploadReport = "✅ Uploaded: $uploaded | Skipped: ${res.skipped} | Failed: $failed"
                )
            }
            if (uploaded > 0) onDone()
            showToast("Uploaded $uploaded / $total MCQs!")
        }
    }

    fun uploadAutoSplitChapterTests(rawText: String, perTest: Int, prefix: String, onDone: () -> Unit) {
        val chapterId = _ui.value.activeChapter?.id ?: return
        val res = McqParser.parse(rawText)
        if (res.parsed.isEmpty()) {
            _ui.update { it.copy(uploadReport = "⚠️ कोई सही फॉर्मेट वाला प्रश्न नहीं मिला।") }
            return
        }
        val existingCount = _ui.value.tests.count { it.chapterId == chapterId }
        val batches = McqParser.buildBatches(res.parsed, perTest, prefix, existingCount + 1)

        viewModelScope.launch {
            var createdTests = 0
            var uploaded = 0
            var failed = 0
            val total = res.parsed.size
            _ui.update { it.copy(uploadProgress = UploadProgressState(true, "Creating Test Series", 0, total, "Starting...")) }

            for (batch in batches) {
                var newTestId = ""
                try {
                    newTestId = repo.addTest(chapterId, batch.testName)
                    if (newTestId.isNotBlank()) createdTests++
                } catch (_: Exception) {
                }
                if (newTestId.isBlank()) {
                    failed += batch.questions.size
                    continue
                }
                for (q in batch.questions) {
                    try {
                        repo.addQuestion(q.copy(testId = newTestId))
                        uploaded++
                    } catch (_: Exception) {
                        failed++
                    }
                    _ui.update {
                        it.copy(
                            uploadProgress = UploadProgressState(
                                true,
                                "Uploading Series",
                                uploaded,
                                total,
                                "${batch.testName} • $uploaded / $total"
                            )
                        )
                    }
                }
            }

            _ui.update {
                it.copy(
                    uploadProgress = UploadProgressState(false),
                    uploadReport = "✅ Tests Created: $createdTests | Uploaded Qs: $uploaded | Skipped: ${res.skipped} | Failed: $failed"
                )
            }
            if (uploaded > 0) onDone()
            showToast("Created $createdTests Tests & Uploaded $uploaded Qs!")
        }
    }

    private fun launchAdminOp(successMsg: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                showToast(successMsg)
            } catch (e: Exception) {
                showToast(e.localizedMessage ?: "Operation failed")
            }
        }
    }

    fun showToast(msg: String) {
        _ui.update { it.copy(toastMessage = msg) }
    }

    fun clearToast() {
        _ui.update { it.copy(toastMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
    }
}
