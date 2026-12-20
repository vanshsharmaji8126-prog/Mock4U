package com.example.data

import com.example.R

enum class ExamCategory(val key: String, val label: String) {
    SSC("SSC", "SSC"),
    RAILWAYS("RAILWAYS", "Railways"),
    BANKING("BANKING", "Banking"),
    DEFENCE("DEFENCE", "Defence"),
    STATE("STATE", "State / Police");

    companion object {
        fun fromKey(value: String?): ExamCategory =
            entries.firstOrNull { it.key.equals(value?.trim(), ignoreCase = true) } ?: SSC
    }
}

enum class LanguagePreference(val key: String, val label: String) {
    ENGLISH("ENGLISH", "English"),
    HINDI("HINDI", "हिन्दी"),
    BILINGUAL("BILINGUAL", "Bilingual");

    companion object {
        fun fromKey(value: String?): LanguagePreference =
            entries.firstOrNull { it.key.equals(value?.trim(), ignoreCase = true) } ?: ENGLISH
    }
}

enum class UserRole(val key: String) {
    STUDENT("STUDENT"),
    ADMIN("ADMIN");

    companion object {
        fun fromKey(value: String?): UserRole =
            entries.firstOrNull { it.key.equals(value?.trim(), ignoreCase = true) } ?: STUDENT
    }
}

enum class ExamPattern(
    val key: String,
    val title: String,
    val subtitle: String,
    val headerTitle: String,
    val instructionNote: String
) {
    TCS(
        key = "TCS",
        title = "TCS iON",
        subtitle = "Blue header · right-side palette · section tabs",
        headerTitle = "TCS iON · Online Examination",
        instructionNote = "Sections are shown at the top. You may move between sections freely."
    ),
    NTA(
        key = "NTA",
        title = "NTA (JEE / CUET / NET)",
        subtitle = "White layout · blue accents · question paper view",
        headerTitle = "National Testing Agency · Computer Based Test",
        instructionNote = "Use Mark for Review & Next to flag questions. Palette is on the drawer/sheet."
    ),
    EDU(
        key = "EDU",
        title = "Eduquity",
        subtitle = "Green theme · compact palette · clear response",
        headerTitle = "Eduquity · Online Assessment",
        instructionNote = "Use Clear Response to remove an answer. Final submit asks for confirmation."
    )
}

enum class QuestionPaletteStatus {
    NOT_VISITED,
    NOT_ANSWERED,
    ANSWERED,
    MARKED,
    ANSWERED_AND_MARKED
}

enum class NoteFileType(val key: String) {
    TEXT("TEXT"),
    PDF("PDF"),
    IMAGE("IMAGE");

    companion object {
        fun fromKey(value: String?): NoteFileType =
            entries.firstOrNull { it.key.equals(value?.trim(), ignoreCase = true) } ?: TEXT
    }
}

enum class NotificationCategory(val key: String) {
    ANNOUNCEMENT("Announcement"),
    NEW_MOCK("New Mock"),
    EXAM_ALERT("Exam Alert");

    companion object {
        val all = entries.map { it.key }
        fun normalize(value: String?): String =
            entries.firstOrNull { it.key.equals(value?.trim(), ignoreCase = true) }?.key ?: ANNOUNCEMENT.key
    }
}

enum class CutoffStatus(val label: String, val message: String) {
    CLEAR(
        label = "Cutoff Clear",
        message = "Congratulations! You’ve cleared the cut-off! Keep believing in yourself, stay focused, and best of luck for your future. Your journey has just begun!"
    ),
    NEAR(
        label = "Near Cutoff",
        message = "You were very close to your goal! Just a little more effort, better accuracy, and consistent practice can take you across the finish line. Keep pushing forward!"
    ),
    BELOW(
        label = "Below Cutoff",
        message = "Don’t lose hope. Every great achievement begins with small efforts. Learn from your mistakes, keep practicing, and never give up. Your hard work will pay off!"
    )
}

data class UserProfile(
    val userId: String = "",
    val email: String = "",
    val role: UserRole = UserRole.STUDENT,
    val fullName: String = "Student",
    val phone: String = "",
    val targetExam: ExamCategory = ExamCategory.SSC,
    val preferredLanguage: LanguagePreference = LanguagePreference.BILINGUAL,
    val cityState: String = "",
    val onboardingCompleted: Boolean = false,
    val bookmarkedNoteIds: List<String> = emptyList(),
    val readNotificationIds: List<String> = emptyList(),
    val weakVocabWords: List<String> = emptyList(),
    val fcmTokens: List<String> = emptyList(),
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class Question(
    val id: String = "",
    val subject: String = "General",
    val topic: String = "",
    val textEn: String = "",
    val textHi: String = "",
    val optionsEn: List<String> = listOf("", "", "", ""),
    val optionsHi: List<String> = emptyList(),
    val correctOptionIndex: Int = 0,
    val explanationEn: String = "",
    val explanationHi: String = ""
)

data class MockTest(
    val id: String = "",
    val title: String = "",
    val examCategory: String = "SSC",
    val examName: String = "",
    val durationMinutes: Int = 30,
    val positiveMarks: Double = 2.0,
    val negativeMarks: Double = 0.5,
    val instructions: String = "",
    val cutoffMarks: Double? = null,
    val nearMargin: Double = 0.0,
    val published: Boolean = true,
    val questions: List<Question> = emptyList(),
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val totalMarks: Double get() = questions.size * positiveMarks
}

data class SubjectStat(
    val correct: Int = 0,
    val wrong: Int = 0,
    val unattempted: Int = 0,
    val total: Int = 0,
    val timeSeconds: Int = 0
) {
    val accuracyPercent: Double get() = if (total > 0) (correct.toDouble() / total) * 100.0 else 0.0
    val avgTimeSeconds: Double get() = if (total > 0) timeSeconds.toDouble() / total else 0.0
}

data class TopicStat(
    val wrong: Int = 0,
    val total: Int = 0,
    val subject: String = "General"
)

data class ScoreComparison(
    val averageScore: Double,
    val topperScore: Double,
    val totalStudents: Int,
    val percentile: Double,
    val rank: Int,
    val basedOnFirstAttempt: Boolean
)

data class MockAttempt(
    val id: String = "",
    val mockId: String = "",
    val mockTitle: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentEmail: String = "",
    val responses: Map<String, Int> = emptyMap(),
    val score: Double = 0.0,
    val totalMarks: Double = 0.0,
    val accuracyPercent: Double = 0.0,
    val attemptedCount: Int = 0,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val unattemptedCount: Int = 0,
    val timeSpentSeconds: Int = 0,
    val language: String = "ENGLISH",
    val subjectStats: Map<String, SubjectStat> = emptyMap(),
    val topicStats: Map<String, TopicStat> = emptyMap(),
    val questionTimes: Map<String, Int> = emptyMap(),
    val submittedAtMillis: Long = 0L
)

data class ScoreEntry(
    val mockId: String = "",
    val studentId: String = "",
    val score: Double = 0.0,
    val totalMarks: Double = 0.0,
    val submittedAtMillis: Long = 0L
)

data class ActiveResult(
    val attempt: MockAttempt,
    val mock: MockTest,
    val autoSubmitted: Boolean,
    val comparison: ScoreComparison?
)

data class StudyNote(
    val id: String = "",
    val title: String = "",
    val subject: String = "General",
    val examCategory: String = "SSC",
    val examName: String = "",
    val chapter: String = "",
    val summary: String = "",
    val content: String = "",
    val fileName: String = "",
    val fileUrl: String = "",
    val storagePath: String = "",
    val objectKey: String = "",
    val fileType: NoteFileType = NoteFileType.TEXT,
    val fileSize: Long = 0L,
    val published: Boolean = true,
    val uploadedAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val dbbyteKey: String get() = objectKey.ifBlank { storagePath }
}

data class AppNotification(
    val id: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = NotificationCategory.ANNOUNCEMENT.key,
    val pinned: Boolean = false,
    val startAtMillis: Long? = null,
    val endAtMillis: Long? = null,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    fun isActiveNow(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val afterStart = startAtMillis == null || startAtMillis <= nowMillis
        val beforeEnd = endAtMillis == null || endAtMillis >= nowMillis
        return afterStart && beforeEnd
    }
}

data class VocabWord(
    val id: String = "",
    val word: String = "",
    val meaning: String = "",
    val meaningEn: String = "",
    val meaningHi: String = "",
    val example: String = "",
    val exampleEn: String = "",
    val exampleHi: String = "",
    val synonym: String = "",
    val antonym: String = "",
    val trick: String = "",
    val emoji: String = "📘",
    val examTags: List<String> = emptyList(),
    val publishDate: String = "",
    val objectKey: String = "",
    val storagePath: String = "",
    val fileName: String = "",
    val fileType: String = "",
    val fileSize: Long = 0L,
    val published: Boolean = true,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val dbbyteKey: String get() = objectKey.ifBlank { storagePath }
    val displayMeaningEn: String get() = meaningEn.ifBlank { meaning }
    val displayMeaningHi: String get() = meaningHi.ifBlank { meaningEn.ifBlank { meaning } }
    val displayExampleEn: String get() = exampleEn.ifBlank { example }
    val displayExampleHi: String get() = exampleHi.ifBlank { exampleEn.ifBlank { example } }
    val effectiveDate: String get() = publishDate.ifBlank {
        if (createdAtMillis > 0L) formatDateIso(createdAtMillis) else todayDateIso()
    }
}

object VocabExamTags {
    val all = listOf("SSC", "CDS", "NDA", "Bank", "Railway")
}

data class VocabQuizQuestion(
    val id: String = "",
    val word: String = "",
    val textEn: String = "",
    val textHi: String = "",
    val optionsEn: List<String> = listOf("", "", "", ""),
    val optionsHi: List<String> = emptyList(),
    val correctOptionIndex: Int = 0,
    val explanationEn: String = "",
    val explanationHi: String = "",
    val isSpacedRepetition: Boolean = false
) {
    fun toQuestion(): Question = Question(
        id = id,
        subject = word.ifBlank { "Vocab" },
        topic = if (isSpacedRepetition) "Revision" else "Vocab Quiz",
        textEn = textEn,
        textHi = textHi,
        optionsEn = optionsEn,
        optionsHi = optionsHi,
        correctOptionIndex = correctOptionIndex,
        explanationEn = explanationEn,
        explanationHi = explanationHi
    )
}

data class VocabQuiz(
    val id: String = "",
    val title: String = "",
    val publishDate: String = "",
    val durationMinutes: Int = 10,
    val positiveMarks: Double = 2.0,
    val negativeMarks: Double = 0.5,
    val published: Boolean = true,
    val questions: List<VocabQuizQuestion> = emptyList(),
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val totalMarks: Double get() = questions.size * positiveMarks
}

data class VocabQuizAttempt(
    val id: String = "",
    val quizId: String = "",
    val quizTitle: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentEmail: String = "",
    val responses: Map<String, Int> = emptyMap(),
    val score: Double = 0.0,
    val totalMarks: Double = 0.0,
    val accuracyPercent: Double = 0.0,
    val attemptPercent: Double = 0.0,
    val attemptedCount: Int = 0,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val unattemptedCount: Int = 0,
    val timeSpentSeconds: Int = 0,
    val wrongWords: List<String> = emptyList(),
    val language: String = "ENGLISH",
    val submittedAtMillis: Long = 0L
)

data class ActiveVocabQuizSession(
    val quiz: VocabQuiz,
    val language: LanguagePreference = LanguagePreference.ENGLISH,
    val currentIndex: Int = 0,
    val answers: Map<String, Int> = emptyMap(),
    val marked: Set<String> = emptySet(),
    val visited: Set<String> = emptySet(),
    val startedAtMillis: Long = System.currentTimeMillis(),
    val secondsLeft: Int = (quiz.durationMinutes.coerceAtLeast(1)) * 60,
    val isRetryWeakOnly: Boolean = false
) {
    fun statusOf(q: VocabQuizQuestion): QuestionPaletteStatus {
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

data class ActiveVocabQuizResult(
    val attempt: VocabQuizAttempt,
    val quiz: VocabQuiz,
    val autoSubmitted: Boolean,
    val comparison: ScoreComparison?
)

data class ExamNotice(
    val id: String = "",
    val title: String = "",
    val desc: String = "",
    val link: String = "",
    val lastDate: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class Magazine(
    val id: String = "",
    val title: String = "",
    val month: String = "",
    val fileUrl: String = "",
    val storagePath: String = "",
    val objectKey: String = "",
    val fileName: String = "",
    val fileSize: Long = 0L,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val dbbyteKey: String get() = objectKey.ifBlank { storagePath }
}

data class PreTestConfig(
    val mockId: String,
    val pattern: ExamPattern = ExamPattern.TCS,
    val language: LanguagePreference = LanguagePreference.ENGLISH,
    val agreed: Boolean = false
)

enum class AppTab(val label: String) {
    HOME("Home"),
    MOCKS("Mock Tests"),
    NOTES("Notes"),
    VOCAB("Vocab"),
    MAGAZINES("Current Affairs"),
    NOTICES("Notices"),
    LINKS("Important Links"),
    NOTIFICATIONS("Updates"),
    ACCOUNT("Account"),
    ADMIN("Admin")
}

object ExamLogoCatalog {
    data class LogoSpec(val resId: Int, val label: String, val key: String)

    val authLogos = listOf(
        LogoSpec(R.drawable.logo_ssc, "SSC", "SSC"),
        LogoSpec(R.drawable.logo_indian_railways, "Railways", "RAILWAYS"),
        LogoSpec(R.drawable.logo_ibps, "IBPS", "BANKING"),
        LogoSpec(R.drawable.logo_sbi, "SBI", "SBI"),
        LogoSpec(R.drawable.logo_indian_army, "Defence", "DEFENCE"),
        LogoSpec(R.drawable.logo_up_police, "Police", "STATE")
    )

    fun resolveLogoRes(category: String?, examName: String = ""): Int {
        val up = examName.uppercase()
        val cat = category?.uppercase().orEmpty()
        return when {
            "SBI" in up -> R.drawable.logo_sbi
            "IBPS" in up -> R.drawable.logo_ibps
            "RRB" in up || "RAILWAY" in up || cat == "RAILWAYS" -> R.drawable.logo_indian_railways
            "SSC" in up || cat == "SSC" -> R.drawable.logo_ssc
            "AGNIVEER" in up || "ARMY" in up || "NDA" in up || cat == "DEFENCE" -> R.drawable.logo_indian_army
            "POLICE" in up || cat == "STATE" -> R.drawable.logo_up_police
            cat == "BANKING" -> R.drawable.logo_ibps
            else -> R.drawable.logo_ssc
        }
    }
}

fun isSafeHttpUrl(url: String?): Boolean {
    val trimmed = url?.trim().orEmpty()
    return trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("http://", ignoreCase = true)
}

fun sanitizeKeySegment(raw: String?): String =
    raw?.replace(Regex("[./\\[\\]*~]"), " ")?.trim()?.ifBlank { "General" } ?: "General"

fun formatTimerMmSs(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    val mins = s / 60
    val secs = s % 60
    return "%02d:%02d".format(mins, secs)
}

fun formatDateIn(millis: Long): String {
    if (millis <= 0L) return "Recently"
    val fmt = java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale("en", "IN"))
    return fmt.format(java.util.Date(millis))
}

fun parseDateStringToDisplay(dateStr: String): String {
    if (dateStr.isBlank()) return ""
    return try {
        val parser = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val date = parser.parse(dateStr) ?: return dateStr
        java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale("en", "IN")).format(date)
    } catch (_: Exception) {
        dateStr
    }
}

fun formatDateIso(millis: Long): String {
    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    return fmt.format(java.util.Date(millis))
}

fun todayDateIso(): String = formatDateIso(System.currentTimeMillis())

fun isValidIsoDate(dateStr: String): Boolean =
    Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(dateStr.trim())
