package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.Date

/**
 * Firestore repository backed strictly by the provisioned named database ID
 * and aligned 100% with the shared 449-line firestore.rules.
 */
class FirestoreMock4URepository(context: Context) : Mock4URepository {

    private val appContext = context.applicationContext

    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }

    private val usersCol by lazy { db.collection("users") }
    private val mocksCol by lazy { db.collection("mockTests") }
    private val notesCol by lazy { db.collection("notes") }
    private val vocabCol by lazy { db.collection("vocabWords") }
    private val vocabQuizzesCol by lazy { db.collection("vocabQuizzes") }
    private val vocabAttemptsCol by lazy { db.collection("vocabAttempts") }
    private val vocabScoresCol by lazy { db.collection("vocabScores") }
    private val notifCol by lazy { db.collection("notifications") }
    private val noticesCol by lazy { db.collection("notices") }
    private val magsCol by lazy { db.collection("magazines") }
    private val attemptsCol by lazy { db.collection("attempts") }
    private val scoresCol by lazy { db.collection("scores") }

    private fun tsMillis(doc: DocumentSnapshot, field: String): Long =
        doc.getTimestamp(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: 0L

    private fun tsMillisNullable(doc: DocumentSnapshot, field: String): Long? =
        doc.getTimestamp(field)?.toDate()?.time

    // ---------- Users ----------

    override suspend fun ensureUserProfile(
        userId: String,
        email: String,
        displayName: String,
        isVerifiedAdmin: Boolean
    ): Result<UserProfile> = try {
        val docRef = usersCol.document(userId)
        val snap = docRef.get().await()
        if (snap.exists()) {
            Result.success(snap.toUserProfile())
        } else {
            val cleanEmail = email.trim().lowercase()
            val role = if (isVerifiedAdmin) UserRole.ADMIN else UserRole.STUDENT
            val cleanName = displayName.trim().ifBlank { cleanEmail.substringBefore('@').ifBlank { "Student" } }.take(200)
            val data = hashMapOf<String, Any?>(
                "userId" to userId,
                "email" to cleanEmail,
                "role" to role.key,
                "fullName" to cleanName,
                "phone" to "",
                "targetExam" to ExamCategory.SSC.key,
                "preferredLanguage" to LanguagePreference.BILINGUAL.key,
                "cityState" to "",
                "onboardingCompleted" to isVerifiedAdmin,
                "bookmarkedNoteIds" to emptyList<String>(),
                "readNotificationIds" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(data).await()
            val now = System.currentTimeMillis()
            Result.success(
                UserProfile(
                    userId = userId,
                    email = cleanEmail,
                    role = role,
                    fullName = cleanName,
                    onboardingCompleted = isVerifiedAdmin,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "users/$userId")
        Result.failure(e)
    }

    override suspend fun updateUserProfile(profile: UserProfile): Result<UserProfile> = try {
        val docRef = usersCol.document(profile.userId)
        val update = hashMapOf<String, Any>(
            "fullName" to profile.fullName.trim().take(200),
            "phone" to profile.phone.trim().take(20),
            "targetExam" to profile.targetExam.key,
            "preferredLanguage" to profile.preferredLanguage.key,
            "cityState" to profile.cityState.trim().take(120),
            "onboardingCompleted" to profile.onboardingCompleted,
            "bookmarkedNoteIds" to profile.bookmarkedNoteIds.take(300),
            "readNotificationIds" to profile.readNotificationIds.take(500),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.update(update).await()
        Result.success(profile.copy(updatedAtMillis = System.currentTimeMillis()))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${profile.userId}")
        Result.failure(e)
    }

    override suspend fun toggleBookmark(
        userId: String,
        noteId: String,
        current: List<String>
    ): Result<List<String>> = try {
        val next = if (noteId in current) current - noteId else (current + noteId).distinct().take(300)
        usersCol.document(userId).update(
            mapOf(
                "bookmarkedNoteIds" to next,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(next)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    override suspend fun markNotificationsRead(
        userId: String,
        ids: List<String>
    ): Result<List<String>> = try {
        val clean = ids.distinct().takeLast(500)
        usersCol.document(userId).update(
            mapOf(
                "readNotificationIds" to clean,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(clean)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    // ---------- Mock Tests ----------

    override suspend fun getMockTests(isAdmin: Boolean): Result<List<MockTest>> = try {
        val snap = if (isAdmin) {
            mocksCol.get().await()
        } else {
            mocksCol.whereEqualTo("published", true).get().await()
        }
        val list = snap.documents.map { it.toMockTest() }
            .sortedByDescending { it.createdAtMillis }
        Result.success(list)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "mockTests")
        Result.failure(e)
    }

    override suspend fun createMockTest(mock: MockTest): Result<String> = try {
        val qMaps = mock.questions.take(100).mapIndexed { idx, q ->
            hashMapOf<String, Any>(
                "id" to q.id.ifBlank { "q${idx + 1}" },
                "subject" to q.subject.trim().ifBlank { "General" },
                "topic" to q.topic.trim(),
                "textEn" to q.textEn.trim(),
                "textHi" to q.textHi.trim(),
                "optionsEn" to q.optionsEn.take(4),
                "optionsHi" to (if (q.optionsHi.size == 4) q.optionsHi else emptyList()),
                "correctOptionIndex" to q.correctOptionIndex.coerceIn(0, 3),
                "explanationEn" to q.explanationEn.trim(),
                "explanationHi" to q.explanationHi.trim()
            )
        }
        val data = hashMapOf<String, Any?>(
            "title" to mock.title.trim().take(200),
            "examCategory" to mock.examCategory.trim().ifBlank { "SSC" }.take(40),
            "examName" to mock.examName.trim().take(80),
            "durationMinutes" to mock.durationMinutes.coerceIn(1, 600),
            "positiveMarks" to mock.positiveMarks.coerceIn(0.0, 100.0),
            "negativeMarks" to mock.negativeMarks.coerceIn(0.0, 100.0),
            "instructions" to mock.instructions.trim().take(5000),
            "published" to mock.published,
            "questions" to qMaps,
            "nearMargin" to mock.nearMargin,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (mock.cutoffMarks != null) {
            data["cutoffMarks"] = mock.cutoffMarks
        }
        val ref = mocksCol.add(data).await()
        Result.success(ref.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "mockTests")
        Result.failure(e)
    }

    override suspend fun updateMockCutoff(
        mockId: String,
        cutoffMarks: Double,
        nearMargin: Double
    ): Result<Unit> = try {
        mocksCol.document(mockId).update(
            mapOf(
                "cutoffMarks" to cutoffMarks,
                "nearMargin" to nearMargin,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "mockTests/$mockId")
        Result.failure(e)
    }

    override suspend fun toggleMockPublished(mockId: String, published: Boolean): Result<Unit> = try {
        mocksCol.document(mockId).update(
            mapOf(
                "published" to published,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "mockTests/$mockId")
        Result.failure(e)
    }

    override suspend fun deleteMockTest(mockId: String): Result<Unit> = try {
        mocksCol.document(mockId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "mockTests/$mockId")
        Result.failure(e)
    }

    // ---------- Study Notes ----------

    override suspend fun getNotes(isAdmin: Boolean): Result<List<StudyNote>> = try {
        val snap = if (isAdmin) {
            notesCol.get().await()
        } else {
            notesCol.whereEqualTo("published", true).get().await()
        }
        val list = snap.documents.map { it.toStudyNote() }
            .sortedByDescending { it.uploadedAtMillis }
        Result.success(list)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "notes")
        Result.failure(e)
    }

    override suspend fun createNote(note: StudyNote, uploadedBy: String): Result<String> = try {
        val safeUrl = note.fileUrl.trim().takeIf { it.isBlank() || isSafeHttpUrl(it) } ?: ""
        val key = note.dbbyteKey.trim().take(300)
        val data = hashMapOf<String, Any?>(
            "title" to note.title.trim().take(200),
            "subject" to note.subject.trim().take(60),
            "examCategory" to ExamCategory.fromKey(note.examCategory).key,
            "examName" to note.examName.trim().take(80),
            "chapter" to note.chapter.trim().take(100),
            "summary" to note.summary.trim().take(500),
            "content" to note.content.trim().take(20000),
            "fileName" to note.fileName.trim().take(200),
            "fileUrl" to safeUrl,
            "storagePath" to key,
            "objectKey" to key,
            "fileType" to note.fileType.key,
            "fileSize" to note.fileSize,
            "uploadedBy" to uploadedBy,
            "published" to note.published,
            "uploadedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val ref = notesCol.add(data).await()
        Result.success(ref.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "notes")
        Result.failure(e)
    }

    override suspend fun deleteNote(note: StudyNote): Result<Unit> = try {
        if (note.dbbyteKey.isNotBlank()) {
            DbbyteStorageClient.deleteFile(note.dbbyteKey)
        }
        notesCol.document(note.id).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "notes/${note.id}")
        Result.failure(e)
    }

    // ---------- Vocab Words ----------

    override suspend fun getVocabWords(isAdmin: Boolean): Result<List<VocabWord>> = try {
        val snap = if (isAdmin) {
            vocabCol.get().await()
        } else {
            vocabCol.whereEqualTo("published", true).get().await()
        }
        val list = snap.documents.map { it.toVocabWord() }
            .sortedByDescending { it.createdAtMillis }
        Result.success(list)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "vocabWords")
        Result.failure(e)
    }

    private fun vocabToMap(word: VocabWord, isCreate: Boolean): HashMap<String, Any?> {
        val mEn = word.displayMeaningEn.trim().take(300)
        val mHi = word.meaningHi.trim().take(300)
        val exEn = word.displayExampleEn.trim().take(600)
        val exHi = word.exampleHi.trim().take(600)
        val legacyMeaning = mEn.ifBlank { mHi }.ifBlank { "Meaning" }.take(300)
        val legacyExample = exEn.ifBlank { exHi }.ifBlank { "Example sentence" }.take(600)
        val key = word.dbbyteKey.trim().take(300)
        val dateIso = word.publishDate.trim().takeIf { isValidIsoDate(it) } ?: todayDateIso()
        val data = hashMapOf<String, Any?>(
            "word" to word.word.trim().take(80),
            "meaning" to legacyMeaning,
            "meaningEn" to mEn,
            "meaningHi" to mHi,
            "example" to legacyExample,
            "exampleEn" to exEn,
            "exampleHi" to exHi,
            "synonym" to word.synonym.trim().take(200),
            "antonym" to word.antonym.trim().take(200),
            "trick" to word.trick.trim().take(300),
            "emoji" to word.emoji.trim().ifBlank { "📘" }.take(32),
            "examTags" to word.examTags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(10),
            "publishDate" to dateIso,
            "objectKey" to key,
            "storagePath" to key,
            "fileName" to word.fileName.trim().take(200),
            "fileType" to word.fileType.trim().take(40),
            "fileSize" to word.fileSize.coerceIn(0L, DbbyteStorageClient.MAX_FILE_BYTES),
            "published" to true,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) data["createdAt"] = FieldValue.serverTimestamp()
        return data
    }

    override suspend fun createVocabWord(word: VocabWord): Result<String> = try {
        val ref = vocabCol.add(vocabToMap(word, isCreate = true)).await()
        Result.success(ref.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "vocabWords")
        Result.failure(e)
    }

    override suspend fun updateVocabWord(word: VocabWord): Result<Unit> = try {
        vocabCol.document(word.id).update(vocabToMap(word, isCreate = false)).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "vocabWords/${word.id}")
        Result.failure(e)
    }

    override suspend fun deleteVocabWord(word: VocabWord): Result<Unit> = try {
        if (word.dbbyteKey.isNotBlank()) {
            DbbyteStorageClient.deleteFile(word.dbbyteKey)
        }
        vocabCol.document(word.id).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "vocabWords/${word.id}")
        Result.failure(e)
    }

    // ---------- Vocab Quizzes & Attempts ----------

    override suspend fun getVocabQuizzes(isAdmin: Boolean): Result<List<VocabQuiz>> = try {
        val snap = if (isAdmin) {
            vocabQuizzesCol.get().await()
        } else {
            vocabQuizzesCol.whereEqualTo("published", true).get().await()
        }
        val list = snap.documents.map { it.toVocabQuiz() }
            .sortedByDescending { it.createdAtMillis }
        Result.success(list)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "vocabQuizzes")
        Result.failure(e)
    }

    override suspend fun createVocabQuiz(quiz: VocabQuiz): Result<String> = try {
        val qMaps = quiz.questions.take(100).mapIndexed { idx, q ->
            hashMapOf<String, Any>(
                "id" to q.id.ifBlank { "vq${idx + 1}" },
                "word" to q.word.trim().take(80),
                "textEn" to q.textEn.trim(),
                "textHi" to q.textHi.trim(),
                "optionsEn" to q.optionsEn.take(4),
                "optionsHi" to (if (q.optionsHi.size == 4) q.optionsHi else emptyList()),
                "correctOptionIndex" to q.correctOptionIndex.coerceIn(0, 3),
                "explanationEn" to q.explanationEn.trim(),
                "explanationHi" to q.explanationHi.trim()
            )
        }
        val dateIso = quiz.publishDate.trim().takeIf { isValidIsoDate(it) } ?: todayDateIso()
        val data = hashMapOf<String, Any>(
            "title" to quiz.title.trim().take(200),
            "publishDate" to dateIso,
            "durationMinutes" to quiz.durationMinutes.coerceIn(1, 180),
            "positiveMarks" to quiz.positiveMarks.coerceIn(0.0, 100.0),
            "negativeMarks" to quiz.negativeMarks.coerceIn(0.0, 100.0),
            "published" to quiz.published,
            "questions" to qMaps,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val ref = vocabQuizzesCol.add(data).await()
        Result.success(ref.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "vocabQuizzes")
        Result.failure(e)
    }

    override suspend fun deleteVocabQuiz(quizId: String): Result<Unit> = try {
        vocabQuizzesCol.document(quizId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "vocabQuizzes/$quizId")
        Result.failure(e)
    }

    override suspend fun getVocabAttempts(userId: String, isAdmin: Boolean): Result<List<VocabQuizAttempt>> = try {
        val snap = if (isAdmin) {
            vocabAttemptsCol.get().await()
        } else {
            vocabAttemptsCol.whereEqualTo("studentId", userId).get().await()
        }
        val list = snap.documents.map { it.toVocabQuizAttempt() }
            .sortedByDescending { it.submittedAtMillis }
        Result.success(list)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "vocabAttempts")
        Result.failure(e)
    }

    override suspend fun submitVocabAttemptAndCompare(attempt: VocabQuizAttempt): Result<ScoreComparison?> = try {
        val data = hashMapOf<String, Any>(
            "quizId" to attempt.quizId.take(200),
            "quizTitle" to attempt.quizTitle.take(200),
            "studentId" to attempt.studentId.take(128),
            "studentName" to attempt.studentName.take(200),
            "studentEmail" to attempt.studentEmail.take(254),
            "responses" to attempt.responses,
            "score" to attempt.score.coerceIn(-10000.0, 10000.0),
            "totalMarks" to attempt.totalMarks.coerceIn(0.0, 10000.0),
            "accuracyPercent" to attempt.accuracyPercent.coerceIn(0.0, 100.0),
            "attemptPercent" to attempt.attemptPercent.coerceIn(0.0, 100.0),
            "attemptedCount" to attempt.attemptedCount.coerceIn(0, 200),
            "correctCount" to attempt.correctCount.coerceIn(0, 200),
            "incorrectCount" to attempt.incorrectCount.coerceIn(0, 200),
            "unattemptedCount" to attempt.unattemptedCount.coerceIn(0, 200),
            "timeSpentSeconds" to attempt.timeSpentSeconds.coerceIn(0, 86400),
            "wrongWords" to attempt.wrongWords.distinct().take(100),
            "language" to attempt.language.take(20),
            "submittedAt" to FieldValue.serverTimestamp()
        )
        vocabAttemptsCol.add(data).await()

        val scoreId = "${attempt.quizId}_${attempt.studentId}"
        try {
            val scoreData = hashMapOf<String, Any>(
                "quizId" to attempt.quizId.take(200),
                "studentId" to attempt.studentId.take(128),
                "score" to attempt.score.coerceIn(-10000.0, 10000.0),
                "totalMarks" to attempt.totalMarks.coerceIn(0.0, 10000.0),
                "submittedAt" to FieldValue.serverTimestamp()
            )
            vocabScoresCol.document(scoreId).set(scoreData).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "vocabScores/$scoreId")
        }

        val scoresSnap = vocabScoresCol.whereEqualTo("quizId", attempt.quizId).get().await()
        val allScores = scoresSnap.documents.map { d ->
            ScoreEntry(
                mockId = d.getString("quizId").orEmpty(),
                studentId = d.getString("studentId").orEmpty(),
                score = d.getDouble("score") ?: 0.0,
                totalMarks = d.getDouble("totalMarks") ?: 0.0,
                submittedAtMillis = tsMillis(d, "submittedAt")
            )
        }
        val me = allScores.firstOrNull { it.studentId == attempt.studentId }
        val comparison = if (me != null && allScores.size >= 2) {
            val sv = me.score
            val below = allScores.count { it.score < sv }
            val eq = allScores.count { it.score == sv }
            val above = allScores.count { it.score > sv }
            ScoreComparison(
                averageScore = allScores.map { it.score }.average(),
                topperScore = allScores.maxOf { it.score },
                totalStudents = allScores.size,
                percentile = ((below + 0.5 * eq) / allScores.size) * 100.0,
                rank = above + 1,
                basedOnFirstAttempt = sv != attempt.score
            )
        } else null
        Result.success(comparison)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "vocabAttempts")
        Result.failure(e)
    }

    override suspend fun updateWeakVocabWords(userId: String, words: List<String>): Result<List<String>> = try {
        val clean = words.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(300)
        usersCol.document(userId).update(
            mapOf(
                "weakVocabWords" to clean,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(clean)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    override suspend fun addFcmToken(userId: String, token: String): Result<Unit> = try {
        val clean = token.trim()
        if (clean.isEmpty()) return Result.success(Unit)
        val snap = usersCol.document(userId).get().await()
        val existing = (snap.get("fcmTokens") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val next = (existing + clean).distinct().takeLast(20)
        if (next != existing) {
            usersCol.document(userId).update(
                mapOf(
                    "fcmTokens" to next,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    override suspend fun removeDeadFcmTokens(
        deadTokens: List<String>,
        users: List<UserProfile>
    ): Result<Unit> = try {
        val deadSet = deadTokens.toSet()
        if (deadSet.isEmpty()) return Result.success(Unit)
        users.forEach { u ->
            if (u.fcmTokens.any { it in deadSet }) {
                val cleaned = u.fcmTokens.filterNot { it in deadSet }
                usersCol.document(u.userId).update(
                    mapOf(
                        "fcmTokens" to cleaned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users")
        Result.failure(e)
    }

    // ---------- Notifications ----------

    override suspend fun getNotifications(): Result<List<AppNotification>> = try {
        val snap = notifCol
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .get().await()
        Result.success(snap.documents.map { it.toAppNotification() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "notifications")
        Result.failure(e)
    }

    override suspend fun createNotification(notification: AppNotification): Result<String> = try {
        val data = hashMapOf<String, Any?>(
            "title" to notification.title.trim().take(200),
            "message" to notification.message.trim().take(1500),
            "category" to NotificationCategory.normalize(notification.category),
            "pinned" to notification.pinned,
            "startAt" to notification.startAtMillis?.let { Timestamp(Date(it)) },
            "endAt" to notification.endAtMillis?.let { Timestamp(Date(it)) },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val ref = notifCol.add(data).await()
        Result.success(ref.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "notifications")
        Result.failure(e)
    }

    override suspend fun deleteNotification(notificationId: String): Result<Unit> = try {
        notifCol.document(notificationId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "notifications/$notificationId")
        Result.failure(e)
    }

    // ---------- Notices ----------

    override suspend fun getNotices(): Result<List<ExamNotice>> = try {
        val snap = noticesCol
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(30)
            .get().await()
        Result.success(snap.documents.map { it.toExamNotice() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "notices")
        Result.failure(e)
    }

    override suspend fun createNotice(notice: ExamNotice): Result<String> = try {
        val safeLink = notice.link.trim().takeIf { it.isBlank() || isSafeHttpUrl(it) } ?: ""
        val data = hashMapOf<String, Any?>(
            "title" to notice.title.trim().take(200),
            "desc" to notice.desc.trim().take(1000),
            "link" to safeLink,
            "lastDate" to notice.lastDate.trim().take(20),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val ref = noticesCol.add(data).await()
        Result.success(ref.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "notices")
        Result.failure(e)
    }

    override suspend fun deleteNotice(noticeId: String): Result<Unit> = try {
        noticesCol.document(noticeId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "notices/$noticeId")
        Result.failure(e)
    }

    // ---------- Magazines ----------

    override suspend fun getMagazines(): Result<List<Magazine>> = try {
        val snap = magsCol
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(30)
            .get().await()
        Result.success(snap.documents.map { it.toMagazine() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "magazines")
        Result.failure(e)
    }

    override suspend fun createMagazine(magazine: Magazine, uploadedBy: String): Result<String> = try {
        val safeUrl = magazine.fileUrl.trim().takeIf { it.isBlank() || isSafeHttpUrl(it) } ?: ""
        val key = magazine.dbbyteKey.trim().take(300)
        val data = hashMapOf<String, Any?>(
            "title" to magazine.title.trim().take(200),
            "month" to magazine.month.trim().take(40),
            "fileUrl" to safeUrl,
            "storagePath" to key,
            "objectKey" to key,
            "fileName" to magazine.fileName.trim().take(200),
            "fileType" to "PDF",
            "fileSize" to magazine.fileSize,
            "uploadedBy" to uploadedBy,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val ref = magsCol.add(data).await()
        Result.success(ref.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "magazines")
        Result.failure(e)
    }

    override suspend fun deleteMagazine(magazine: Magazine): Result<Unit> = try {
        if (magazine.dbbyteKey.isNotBlank()) {
            DbbyteStorageClient.deleteFile(magazine.dbbyteKey)
        }
        magsCol.document(magazine.id).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "magazines/${magazine.id}")
        Result.failure(e)
    }

    // ---------- Attempts & Scores (Rank/Percentile) ----------

    override suspend fun getAttempts(userId: String, isAdmin: Boolean): Result<List<MockAttempt>> = try {
        val snap = if (isAdmin) {
            attemptsCol.get().await()
        } else {
            attemptsCol.whereEqualTo("studentId", userId).get().await()
        }
        val list = snap.documents.map { it.toMockAttempt() }
            .sortedByDescending { it.submittedAtMillis }
        Result.success(list)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "attempts")
        Result.failure(e)
    }

    override suspend fun submitAttemptAndCompare(attempt: MockAttempt): Result<ScoreComparison?> = try {
        val subjectStatsMap = attempt.subjectStats.mapValues { (_, st) ->
            mapOf(
                "c" to st.correct,
                "w" to st.wrong,
                "u" to st.unattempted,
                "t" to st.total,
                "time" to st.timeSeconds
            )
        }
        val topicStatsMap = attempt.topicStats.mapValues { (_, ts) ->
            mapOf(
                "w" to ts.wrong,
                "n" to ts.total,
                "s" to ts.subject
            )
        }
        val attemptData = hashMapOf<String, Any>(
            "mockId" to attempt.mockId.take(200),
            "mockTitle" to attempt.mockTitle.take(200),
            "studentId" to attempt.studentId.take(128),
            "studentName" to attempt.studentName.take(200),
            "studentEmail" to attempt.studentEmail.take(254),
            "responses" to attempt.responses,
            "score" to attempt.score.coerceIn(-10000.0, 10000.0),
            "totalMarks" to attempt.totalMarks.coerceIn(0.0, 10000.0),
            "accuracyPercent" to attempt.accuracyPercent.coerceIn(0.0, 100.0),
            "attemptedCount" to attempt.attemptedCount.coerceIn(0, 200),
            "correctCount" to attempt.correctCount.coerceIn(0, 200),
            "incorrectCount" to attempt.incorrectCount.coerceIn(0, 200),
            "unattemptedCount" to attempt.unattemptedCount.coerceIn(0, 200),
            "timeSpentSeconds" to attempt.timeSpentSeconds.coerceIn(0, 86400),
            "submittedAt" to FieldValue.serverTimestamp(),
            "language" to attempt.language.take(20),
            "subjectStats" to subjectStatsMap,
            "topicStats" to topicStatsMap,
            "questionTimes" to attempt.questionTimes
        )
        attemptsCol.add(attemptData).await()

        // Upsert strict 5-field score document for rank/percentile comparison.
        val scoreId = "${attempt.mockId}_${attempt.studentId}"
        try {
            val scoreData = hashMapOf<String, Any>(
                "mockId" to attempt.mockId.take(200),
                "studentId" to attempt.studentId.take(128),
                "score" to attempt.score.coerceIn(-10000.0, 10000.0),
                "totalMarks" to attempt.totalMarks.coerceIn(0.0, 10000.0),
                "submittedAt" to FieldValue.serverTimestamp()
            )
            scoresCol.document(scoreId).set(scoreData).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "scores/$scoreId")
        }

        val scoresSnap = scoresCol.whereEqualTo("mockId", attempt.mockId).get().await()
        val allScores = scoresSnap.documents.map { d ->
            ScoreEntry(
                mockId = d.getString("mockId").orEmpty(),
                studentId = d.getString("studentId").orEmpty(),
                score = d.getDouble("score") ?: 0.0,
                totalMarks = d.getDouble("totalMarks") ?: 0.0,
                submittedAtMillis = tsMillis(d, "submittedAt")
            )
        }
        val me = allScores.firstOrNull { it.studentId == attempt.studentId }
        val comparison = if (me != null && allScores.size >= 2) {
            val sv = me.score
            val below = allScores.count { it.score < sv }
            val eq = allScores.count { it.score == sv }
            val above = allScores.count { it.score > sv }
            ScoreComparison(
                averageScore = allScores.map { it.score }.average(),
                topperScore = allScores.maxOf { it.score },
                totalStudents = allScores.size,
                percentile = ((below + 0.5 * eq) / allScores.size) * 100.0,
                rank = above + 1,
                basedOnFirstAttempt = sv != attempt.score
            )
        } else null
        Result.success(comparison)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "attempts")
        Result.failure(e)
    }

    // ---------- Admin Students Directory ----------

    override suspend fun getAllUsersForAdmin(): Result<List<UserProfile>> = try {
        val snap = usersCol.get().await()
        Result.success(snap.documents.map { it.toUserProfile() }.sortedByDescending { it.createdAtMillis })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "users")
        Result.failure(e)
    }

    // ---------- Mappers ----------

    private fun DocumentSnapshot.toUserProfile(): UserProfile {
        @Suppress("UNCHECKED_CAST")
        return UserProfile(
            userId = getString("userId") ?: id,
            email = getString("email").orEmpty(),
            role = UserRole.fromKey(getString("role")),
            fullName = getString("fullName").orEmpty().ifBlank { "Student" },
            phone = getString("phone").orEmpty(),
            targetExam = ExamCategory.fromKey(getString("targetExam")),
            preferredLanguage = LanguagePreference.fromKey(getString("preferredLanguage")),
            cityState = getString("cityState").orEmpty(),
            onboardingCompleted = getBoolean("onboardingCompleted") ?: false,
            bookmarkedNoteIds = (get("bookmarkedNoteIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            readNotificationIds = (get("readNotificationIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            weakVocabWords = (get("weakVocabWords") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            fcmTokens = (get("fcmTokens") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            createdAtMillis = tsMillis(this, "createdAt"),
            updatedAtMillis = tsMillis(this, "updatedAt")
        )
    }

    private fun DocumentSnapshot.toMockTest(): MockTest {
        val rawQs = (get("questions") as? List<*>) ?: emptyList<Any>()
        val questions = rawQs.mapIndexedNotNull { index, item ->
            val map = item as? Map<*, *> ?: return@mapIndexedNotNull null
            val optsEn = (map["optionsEn"] as? List<*>)?.map { it?.toString().orEmpty() }
                ?.let { if (it.size >= 4) it.take(4) else it + List(4 - it.size) { "" } }
                ?: listOf("", "", "", "")
            val optsHi = (map["optionsHi"] as? List<*>)?.map { it?.toString().orEmpty() } ?: emptyList()
            Question(
                id = "${index}_${map["id"]?.toString().orEmpty()}",
                subject = map["subject"]?.toString()?.ifBlank { "General" } ?: "General",
                topic = map["topic"]?.toString().orEmpty(),
                textEn = map["textEn"]?.toString().orEmpty(),
                textHi = map["textHi"]?.toString().orEmpty(),
                optionsEn = optsEn,
                optionsHi = optsHi,
                correctOptionIndex = (map["correctOptionIndex"] as? Number)?.toInt()?.coerceIn(0, 3) ?: 0,
                explanationEn = map["explanationEn"]?.toString().orEmpty(),
                explanationHi = map["explanationHi"]?.toString().orEmpty()
            )
        }
        val cutoffAny = get("cutoffMarks")
        val cutoff = when (cutoffAny) {
            is Number -> cutoffAny.toDouble()
            is String -> cutoffAny.toDoubleOrNull()
            else -> null
        }
        return MockTest(
            id = id,
            title = getString("title").orEmpty(),
            examCategory = getString("examCategory").orEmpty().ifBlank { "SSC" },
            examName = getString("examName").orEmpty(),
            durationMinutes = (getLong("durationMinutes") ?: 30L).toInt(),
            positiveMarks = getDouble("positiveMarks") ?: 1.0,
            negativeMarks = getDouble("negativeMarks") ?: 0.0,
            instructions = getString("instructions").orEmpty(),
            cutoffMarks = cutoff,
            nearMargin = getDouble("nearMargin") ?: 0.0,
            published = getBoolean("published") ?: false,
            questions = questions,
            createdAtMillis = tsMillis(this, "createdAt"),
            updatedAtMillis = tsMillis(this, "updatedAt")
        )
    }

    private fun DocumentSnapshot.toStudyNote(): StudyNote {
        val sp = getString("storagePath").orEmpty()
        val ok = getString("objectKey").orEmpty()
        return StudyNote(
            id = id,
            title = getString("title").orEmpty(),
            subject = getString("subject").orEmpty().ifBlank { "General" },
            examCategory = getString("examCategory").orEmpty().ifBlank { "SSC" },
            examName = getString("examName").orEmpty(),
            chapter = getString("chapter").orEmpty(),
            summary = getString("summary").orEmpty(),
            content = getString("content").orEmpty(),
            fileName = getString("fileName").orEmpty(),
            fileUrl = getString("fileUrl").orEmpty(),
            storagePath = sp,
            objectKey = ok.ifBlank { sp },
            fileType = NoteFileType.fromKey(getString("fileType")),
            fileSize = getLong("fileSize") ?: 0L,
            published = getBoolean("published") ?: false,
            uploadedAtMillis = tsMillis(this, "uploadedAt"),
            updatedAtMillis = tsMillis(this, "updatedAt")
        )
    }

    private fun DocumentSnapshot.toVocabWord(): VocabWord {
        val sp = getString("storagePath").orEmpty()
        val ok = getString("objectKey").orEmpty()
        val legacyMeaning = getString("meaning").orEmpty()
        val legacyExample = getString("example").orEmpty()
        return VocabWord(
            id = id,
            word = getString("word").orEmpty(),
            meaning = legacyMeaning,
            meaningEn = getString("meaningEn").orEmpty().ifBlank { legacyMeaning },
            meaningHi = getString("meaningHi").orEmpty(),
            example = legacyExample,
            exampleEn = getString("exampleEn").orEmpty().ifBlank { legacyExample },
            exampleHi = getString("exampleHi").orEmpty(),
            synonym = getString("synonym").orEmpty(),
            antonym = getString("antonym").orEmpty(),
            trick = getString("trick").orEmpty(),
            emoji = getString("emoji").orEmpty().ifBlank { "📘" },
            examTags = (get("examTags") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            publishDate = getString("publishDate").orEmpty(),
            objectKey = ok.ifBlank { sp },
            storagePath = sp,
            fileName = getString("fileName").orEmpty(),
            fileType = getString("fileType").orEmpty(),
            fileSize = getLong("fileSize") ?: 0L,
            published = getBoolean("published") ?: false,
            createdAtMillis = tsMillis(this, "createdAt"),
            updatedAtMillis = tsMillis(this, "updatedAt")
        )
    }

    private fun DocumentSnapshot.toVocabQuiz(): VocabQuiz {
        val rawQs = (get("questions") as? List<*>) ?: emptyList<Any>()
        val questions = rawQs.mapIndexedNotNull { index, item ->
            val map = item as? Map<*, *> ?: return@mapIndexedNotNull null
            val optsEn = (map["optionsEn"] as? List<*>)?.map { it?.toString().orEmpty() }
                ?.let { if (it.size >= 4) it.take(4) else it + List(4 - it.size) { "" } }
                ?: listOf("", "", "", "")
            val optsHi = (map["optionsHi"] as? List<*>)?.map { it?.toString().orEmpty() } ?: emptyList()
            VocabQuizQuestion(
                id = "${index}_${map["id"]?.toString().orEmpty()}",
                word = map["word"]?.toString().orEmpty(),
                textEn = map["textEn"]?.toString().orEmpty(),
                textHi = map["textHi"]?.toString().orEmpty(),
                optionsEn = optsEn,
                optionsHi = optsHi,
                correctOptionIndex = (map["correctOptionIndex"] as? Number)?.toInt()?.coerceIn(0, 3) ?: 0,
                explanationEn = map["explanationEn"]?.toString().orEmpty(),
                explanationHi = map["explanationHi"]?.toString().orEmpty()
            )
        }
        return VocabQuiz(
            id = id,
            title = getString("title").orEmpty(),
            publishDate = getString("publishDate").orEmpty(),
            durationMinutes = (getLong("durationMinutes") ?: 10L).toInt(),
            positiveMarks = getDouble("positiveMarks") ?: 2.0,
            negativeMarks = getDouble("negativeMarks") ?: 0.5,
            published = getBoolean("published") ?: false,
            questions = questions,
            createdAtMillis = tsMillis(this, "createdAt"),
            updatedAtMillis = tsMillis(this, "updatedAt")
        )
    }

    private fun DocumentSnapshot.toVocabQuizAttempt(): VocabQuizAttempt {
        val respRaw = get("responses") as? Map<*, *> ?: emptyMap<Any, Any>()
        val responses = respRaw.entries.mapNotNull { (k, v) ->
            val key = k as? String ?: return@mapNotNull null
            val num = (v as? Number)?.toInt() ?: return@mapNotNull null
            key to num
        }.toMap()
        return VocabQuizAttempt(
            id = id,
            quizId = getString("quizId").orEmpty(),
            quizTitle = getString("quizTitle").orEmpty(),
            studentId = getString("studentId").orEmpty(),
            studentName = getString("studentName").orEmpty(),
            studentEmail = getString("studentEmail").orEmpty(),
            responses = responses,
            score = getDouble("score") ?: 0.0,
            totalMarks = getDouble("totalMarks") ?: 0.0,
            accuracyPercent = getDouble("accuracyPercent") ?: 0.0,
            attemptPercent = getDouble("attemptPercent") ?: 0.0,
            attemptedCount = (getLong("attemptedCount") ?: 0L).toInt(),
            correctCount = (getLong("correctCount") ?: 0L).toInt(),
            incorrectCount = (getLong("incorrectCount") ?: 0L).toInt(),
            unattemptedCount = (getLong("unattemptedCount") ?: 0L).toInt(),
            timeSpentSeconds = (getLong("timeSpentSeconds") ?: 0L).toInt(),
            wrongWords = (get("wrongWords") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            language = getString("language").orEmpty().ifBlank { "ENGLISH" },
            submittedAtMillis = tsMillis(this, "submittedAt")
        )
    }

    private fun DocumentSnapshot.toAppNotification(): AppNotification = AppNotification(
        id = id,
        title = getString("title").orEmpty(),
        message = getString("message").orEmpty(),
        category = getString("category").orEmpty().ifBlank { NotificationCategory.ANNOUNCEMENT.key },
        pinned = getBoolean("pinned") ?: false,
        startAtMillis = tsMillisNullable(this, "startAt"),
        endAtMillis = tsMillisNullable(this, "endAt"),
        createdAtMillis = tsMillis(this, "createdAt"),
        updatedAtMillis = tsMillis(this, "updatedAt")
    )

    private fun DocumentSnapshot.toExamNotice(): ExamNotice = ExamNotice(
        id = id,
        title = getString("title").orEmpty(),
        desc = getString("desc").orEmpty(),
        link = getString("link").orEmpty(),
        lastDate = getString("lastDate").orEmpty(),
        createdAtMillis = tsMillis(this, "createdAt"),
        updatedAtMillis = tsMillis(this, "updatedAt")
    )

    private fun DocumentSnapshot.toMagazine(): Magazine {
        val sp = getString("storagePath").orEmpty()
        val ok = getString("objectKey").orEmpty()
        return Magazine(
            id = id,
            title = getString("title").orEmpty(),
            month = getString("month").orEmpty(),
            fileUrl = getString("fileUrl").orEmpty(),
            storagePath = sp,
            objectKey = ok.ifBlank { sp },
            fileName = getString("fileName").orEmpty(),
            fileSize = getLong("fileSize") ?: 0L,
            createdAtMillis = tsMillis(this, "createdAt"),
            updatedAtMillis = tsMillis(this, "updatedAt")
        )
    }

    private fun DocumentSnapshot.toMockAttempt(): MockAttempt {
        val respRaw = get("responses") as? Map<*, *> ?: emptyMap<Any, Any>()
        val responses = respRaw.entries.mapNotNull { (k, v) ->
            val key = k as? String ?: return@mapNotNull null
            val num = (v as? Number)?.toInt() ?: return@mapNotNull null
            key to num
        }.toMap()

        val subjRaw = get("subjectStats") as? Map<*, *> ?: emptyMap<Any, Any>()
        val subjectStats = subjRaw.entries.mapNotNull { (k, v) ->
            val key = k as? String ?: return@mapNotNull null
            val m = v as? Map<*, *> ?: return@mapNotNull null
            key to SubjectStat(
                correct = (m["c"] as? Number)?.toInt() ?: 0,
                wrong = (m["w"] as? Number)?.toInt() ?: 0,
                unattempted = (m["u"] as? Number)?.toInt() ?: 0,
                total = (m["t"] as? Number)?.toInt() ?: 0,
                timeSeconds = (m["time"] as? Number)?.toInt() ?: 0
            )
        }.toMap()

        val topicRaw = get("topicStats") as? Map<*, *> ?: emptyMap<Any, Any>()
        val topicStats = topicRaw.entries.mapNotNull { (k, v) ->
            val key = k as? String ?: return@mapNotNull null
            val m = v as? Map<*, *> ?: return@mapNotNull null
            key to TopicStat(
                wrong = (m["w"] as? Number)?.toInt() ?: 0,
                total = (m["n"] as? Number)?.toInt() ?: 0,
                subject = m["s"]?.toString().orEmpty()
            )
        }.toMap()

        val qtRaw = get("questionTimes") as? Map<*, *> ?: emptyMap<Any, Any>()
        val questionTimes = qtRaw.entries.mapNotNull { (k, v) ->
            val key = k as? String ?: return@mapNotNull null
            val num = (v as? Number)?.toInt() ?: return@mapNotNull null
            key to num
        }.toMap()

        return MockAttempt(
            id = id,
            mockId = getString("mockId").orEmpty(),
            mockTitle = getString("mockTitle").orEmpty(),
            studentId = getString("studentId").orEmpty(),
            studentName = getString("studentName").orEmpty(),
            studentEmail = getString("studentEmail").orEmpty(),
            responses = responses,
            score = getDouble("score") ?: 0.0,
            totalMarks = getDouble("totalMarks") ?: 0.0,
            accuracyPercent = getDouble("accuracyPercent") ?: 0.0,
            attemptedCount = (getLong("attemptedCount") ?: 0L).toInt(),
            correctCount = (getLong("correctCount") ?: 0L).toInt(),
            incorrectCount = (getLong("incorrectCount") ?: 0L).toInt(),
            unattemptedCount = (getLong("unattemptedCount") ?: 0L).toInt(),
            timeSpentSeconds = (getLong("timeSpentSeconds") ?: 0L).toInt(),
            language = getString("language").orEmpty().ifBlank { "ENGLISH" },
            subjectStats = subjectStats,
            topicStats = topicStats,
            questionTimes = questionTimes,
            submittedAtMillis = tsMillis(this, "submittedAt")
        )
    }
}
