package com.example.data

interface Mock4URepository {
    suspend fun ensureUserProfile(
        userId: String,
        email: String,
        displayName: String,
        isVerifiedAdmin: Boolean
    ): Result<UserProfile>

    suspend fun updateUserProfile(profile: UserProfile): Result<UserProfile>
    suspend fun toggleBookmark(userId: String, noteId: String, current: List<String>): Result<List<String>>
    suspend fun markNotificationsRead(userId: String, ids: List<String>): Result<List<String>>

    suspend fun getMockTests(isAdmin: Boolean): Result<List<MockTest>>
    suspend fun createMockTest(mock: MockTest): Result<String>
    suspend fun updateMockCutoff(mockId: String, cutoffMarks: Double, nearMargin: Double): Result<Unit>
    suspend fun toggleMockPublished(mockId: String, published: Boolean): Result<Unit>
    suspend fun deleteMockTest(mockId: String): Result<Unit>

    suspend fun getNotes(isAdmin: Boolean): Result<List<StudyNote>>
    suspend fun createNote(note: StudyNote, uploadedBy: String): Result<String>
    suspend fun deleteNote(note: StudyNote): Result<Unit>

    suspend fun getVocabWords(isAdmin: Boolean): Result<List<VocabWord>>
    suspend fun createVocabWord(word: VocabWord): Result<String>
    suspend fun deleteVocabWord(wordId: String): Result<Unit>

    suspend fun getNotifications(): Result<List<AppNotification>>
    suspend fun createNotification(notification: AppNotification): Result<String>
    suspend fun deleteNotification(notificationId: String): Result<Unit>

    suspend fun getNotices(): Result<List<ExamNotice>>
    suspend fun createNotice(notice: ExamNotice): Result<String>
    suspend fun deleteNotice(noticeId: String): Result<Unit>

    suspend fun getMagazines(): Result<List<Magazine>>
    suspend fun createMagazine(magazine: Magazine, uploadedBy: String): Result<String>
    suspend fun deleteMagazine(magazine: Magazine): Result<Unit>

    suspend fun getAttempts(userId: String, isAdmin: Boolean): Result<List<MockAttempt>>
    suspend fun submitAttemptAndCompare(attempt: MockAttempt): Result<ScoreComparison?>

    suspend fun getAllUsersForAdmin(): Result<List<UserProfile>>
}
