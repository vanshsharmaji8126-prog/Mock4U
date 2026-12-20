package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import java.util.UUID

@Composable
fun AdminVocabManagerSection(
    vocabWords: List<VocabWord>,
    vocabQuizzes: List<VocabQuiz>,
    isBusy: Boolean,
    uploadProgress: Float,
    uploadError: String?,
    onSaveVocab: (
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
        imageMime: String?,
        imageBytes: ByteArray?,
        removeExistingImage: Boolean,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteVocab: (VocabWord) -> Unit,
    onPublishQuizJson: (String, String, () -> Unit) -> Unit,
    onPublishQuizSingle: (VocabQuiz, () -> Unit) -> Unit,
    onDeleteQuiz: (String) -> Unit,
    onToast: (String) -> Unit
) {
    var editingWord by remember { mutableStateOf<VocabWord?>(null) }
    var wordToDelete by remember { mutableStateOf<VocabWord?>(null) }
    var quizToDelete by remember { mutableStateOf<VocabQuiz?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1) Add / Edit Vocab Word Form
        AdminVocabWordFormCard(
            editingWord = editingWord,
            isBusy = isBusy,
            uploadProgress = uploadProgress,
            uploadError = uploadError,
            onCancelEdit = { editingWord = null },
            onSave = { word, mEn, mHi, exEn, exHi, syn, ant, trick, emoji, tags, date, imgName, imgMime, imgBytes, removeOld, reset ->
                onSaveVocab(
                    editingWord, word, mEn, mHi, exEn, exHi, syn, ant, trick, emoji, tags, date,
                    imgName, imgMime, imgBytes, removeOld
                ) {
                    editingWord = null
                    reset()
                }
            },
            onToast = onToast
        )

        // 2) Manage Published Words (Edit + Delete with confirmation)
        SectionHeaderRow("Manage vocabulary words (${vocabWords.size})")
        if (vocabWords.isEmpty()) {
            EmptyDashedCard("No vocabulary words published yet.", emoji = "🔤")
        } else {
            vocabWords.forEach { w ->
                LavenderCard(contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${if (w.dbbyteKey.isNotBlank()) "🖼️ " else "${w.emoji} "}${w.word}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = BrandText
                            )
                            Text(
                                w.displayMeaningEn + if (w.meaningHi.isNotBlank()) " · ${w.meaningHi}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = BrandMuted
                            )
                            Text(
                                "${w.effectiveDate}${if (w.examTags.isNotEmpty()) " · ${w.examTags.joinToString(", ")}" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = VioletAccent
                            )
                        }
                        Row {
                            IconButton(
                                onClick = { editingWord = w },
                                modifier = Modifier.testTag("admin_edit_vocab_${w.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit word", tint = VioletDeep)
                            }
                            IconButton(
                                onClick = { wordToDelete = w },
                                modifier = Modifier.testTag("admin_delete_vocab_${w.id}")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete word", tint = StatusRed)
                            }
                        }
                    }
                }
            }
        }

        // 3) Vocab Quiz JSON Import + Single Question Builder
        AdminVocabQuizBuilderCard(
            isBusy = isBusy,
            onPublishJson = onPublishQuizJson,
            onPublishSingle = onPublishQuizSingle,
            onToast = onToast
        )

        // 4) Manage Published Vocab Quizzes
        SectionHeaderRow("Published vocab quizzes (${vocabQuizzes.size})")
        if (vocabQuizzes.isEmpty()) {
            EmptyDashedCard("No vocab quizzes published yet. Auto quiz fallback active.", emoji = "📝")
        } else {
            vocabQuizzes.forEach { qz ->
                LavenderCard(contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(qz.title, style = MaterialTheme.typography.titleSmall, color = BrandText)
                            Text(
                                "${qz.questions.size} Q · ${qz.durationMinutes} min · ${qz.publishDate.ifBlank { "Any date" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = BrandMuted
                            )
                        }
                        IconButton(onClick = { quizToDelete = qz }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete vocab quiz", tint = StatusRed)
                        }
                    }
                }
            }
        }
    }

    // Confirm Delete Word
    wordToDelete?.let { w ->
        AlertDialog(
            onDismissRequest = { wordToDelete = null },
            title = { Text("Delete '${w.word}'?") },
            text = {
                Text(
                    if (w.dbbyteKey.isNotBlank()) "Ye word Firestore se aur iski PNG image DBByte storage se permanently delete ho jayegi."
                    else "Ye word Firestore se permanently delete ho jayega."
                )
            },
            dismissButton = {
                TextButton(onClick = { wordToDelete = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        wordToDelete = null
                        onDeleteVocab(w)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusRed, contentColor = BrandWhite),
                    modifier = Modifier.testTag("confirm_delete_vocab_btn")
                ) { Text("Delete") }
            }
        )
    }

    // Confirm Delete Quiz
    quizToDelete?.let { qz ->
        AlertDialog(
            onDismissRequest = { quizToDelete = null },
            title = { Text("Delete quiz '${qz.title}'?") },
            text = { Text("Ye vocab quiz students ke liye hat jayega.") },
            dismissButton = {
                TextButton(onClick = { quizToDelete = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        quizToDelete = null
                        onDeleteQuiz(qz.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusRed, contentColor = BrandWhite)
                ) { Text("Delete") }
            }
        )
    }
}

@Composable
private fun AdminVocabWordFormCard(
    editingWord: VocabWord?,
    isBusy: Boolean,
    uploadProgress: Float,
    uploadError: String?,
    onCancelEdit: () -> Unit,
    onSave: (
        String, String, String, String, String, String, String, String, String, List<String>, String,
        String?, String?, ByteArray?, Boolean, () -> Unit
    ) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    var word by remember(editingWord?.id) { mutableStateOf(editingWord?.word.orEmpty()) }
    var meaningEn by remember(editingWord?.id) { mutableStateOf(editingWord?.displayMeaningEn.orEmpty()) }
    var meaningHi by remember(editingWord?.id) { mutableStateOf(editingWord?.meaningHi.orEmpty()) }
    var exampleEn by remember(editingWord?.id) { mutableStateOf(editingWord?.displayExampleEn.orEmpty()) }
    var exampleHi by remember(editingWord?.id) { mutableStateOf(editingWord?.exampleHi.orEmpty()) }
    var synonym by remember(editingWord?.id) { mutableStateOf(editingWord?.synonym.orEmpty()) }
    var antonym by remember(editingWord?.id) { mutableStateOf(editingWord?.antonym.orEmpty()) }
    var trick by remember(editingWord?.id) { mutableStateOf(editingWord?.trick.orEmpty()) }
    var emoji by remember(editingWord?.id) { mutableStateOf(editingWord?.emoji?.ifBlank { "📘" } ?: "📘") }
    var examTags by remember(editingWord?.id) { mutableStateOf(editingWord?.examTags.orEmpty()) }
    var publishDate by remember(editingWord?.id) { mutableStateOf(editingWord?.publishDate?.ifBlank { todayDateIso() } ?: todayDateIso()) }

    var pickedName by remember(editingWord?.id) { mutableStateOf<String?>(null) }
    var pickedMime by remember(editingWord?.id) { mutableStateOf<String?>(null) }
    var pickedBytes by remember(editingWord?.id) { mutableStateOf<ByteArray?>(null) }
    var removeOldImage by remember(editingWord?.id) { mutableStateOf(false) }
    var localImgError by remember(editingWord?.id) { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker (PNG/JPG only, max 5 MB)
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        localImgError = null
        val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        if (mime !in setOf("image/png", "image/jpeg")) {
            localImgError = "Sirf PNG ya JPG/JPEG image allowed hai."
            onToast(localImgError!!)
            return@rememberLauncherForActivityResult
        }
        val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        if (bytes == null || bytes.isEmpty()) {
            localImgError = "Image read nahi ho paayi."
            return@rememberLauncherForActivityResult
        }
        if (bytes.size.toLong() > DbbyteStorageClient.MAX_VOCAB_IMAGE_BYTES) {
            localImgError = "Image size max 5 MB hona chahiye (selected: ${bytes.size / (1024 * 1024)} MB+)."
            onToast(localImgError!!)
            return@rememberLauncherForActivityResult
        }
        val ext = if (mime == "image/png") "png" else "jpg"
        val rawName = queryVocabFileName(context, uri) ?: "word.$ext"
        pickedName = if (rawName.endsWith(".png", true) || rawName.endsWith(".jpg", true) || rawName.endsWith(".jpeg", true)) rawName else "$rawName.$ext"
        pickedMime = mime
        pickedBytes = bytes
        removeOldImage = false
    }

    fun resetFields() {
        word = ""; meaningEn = ""; meaningHi = ""; exampleEn = ""; exampleHi = ""
        synonym = ""; antonym = ""; trick = ""; emoji = "📘"; examTags = emptyList()
        publishDate = todayDateIso()
        pickedName = null; pickedMime = null; pickedBytes = null; removeOldImage = false; localImgError = null
    }

    LavenderCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (editingWord != null) "✏️ Edit Word: ${editingWord.word}" else "🔤 Add Vocabulary Word",
                style = MaterialTheme.typography.titleMedium,
                color = BrandText
            )
            if (editingWord != null) {
                TextButton(onClick = onCancelEdit, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancel", color = StatusRed)
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = word, onValueChange = { if (it.length <= 80) word = it }, label = { Text("Word *") }, singleLine = true, modifier = Modifier.weight(1f).testTag("admin_vocab_word_input"))
            OutlinedTextField(value = emoji, onValueChange = { if (it.length <= 8) emoji = it }, label = { Text("Emoji") }, singleLine = true, modifier = Modifier.width(84.dp))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = meaningEn, onValueChange = { if (it.length <= 300) meaningEn = it }, label = { Text("Meaning (English) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = meaningHi, onValueChange = { if (it.length <= 300) meaningHi = it }, label = { Text("Meaning (Hindi)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = exampleEn, onValueChange = { if (it.length <= 600) exampleEn = it }, label = { Text("Example (English) *") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = exampleHi, onValueChange = { if (it.length <= 600) exampleHi = it }, label = { Text("Example (Hindi)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = synonym, onValueChange = { if (it.length <= 200) synonym = it }, label = { Text("Synonym") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = antonym, onValueChange = { if (it.length <= 200) antonym = it }, label = { Text("Antonym") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = trick, onValueChange = { if (it.length <= 300) trick = it }, label = { Text("Memory trick (yaad rakhne ki trick)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = publishDate, onValueChange = { publishDate = it }, label = { Text("Publish Date (Daily 10: YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))

        Text("Exam Tags (multi-select)", style = MaterialTheme.typography.labelSmall, color = BrandMuted)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VocabExamTags.all.forEach { tag ->
                val selected = tag in examTags
                FilterChip(
                    selected = selected,
                    onClick = { examTags = if (selected) examTags - tag else examTags + tag },
                    label = { Text(tag) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        // PNG/JPG Upload Picker (max 5 MB, DBByte Worker)
        OutlinedButton(
            onClick = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("admin_vocab_pick_image_btn")
        ) {
            Icon(Icons.Default.Image, contentDescription = "Pick image", modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            val btnLabel = when {
                pickedName != null -> "Selected: $pickedName (${(pickedBytes?.size ?: 0) / 1024} KB)"
                editingWord != null && editingWord.dbbyteKey.isNotBlank() && !removeOldImage -> "Replace image (current attached)"
                else -> "Upload PNG/JPG image (max 5 MB, optional)"
            }
            Text(btnLabel, maxLines = 1)
        }
        if (editingWord != null && editingWord.dbbyteKey.isNotBlank() && !removeOldImage && pickedBytes == null) {
            TextButton(onClick = { removeOldImage = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Remove existing image", color = StatusRed)
            }
        }
        if (uploadProgress in 0.01f..0.99f) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { uploadProgress },
                color = VioletDeep,
                trackColor = BrandPanelSoft,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Uploading image: ${(uploadProgress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = VioletAccent)
        }
        val errText = localImgError ?: uploadError
        if (!errText.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Surface(
                color = StatusRed.copy(alpha = 0.08f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(errText, color = StatusRed, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
            }
        }

        Spacer(Modifier.height(12.dp))
        GradientPrimaryButton(
            text = when {
                isBusy -> "Saving..."
                editingWord != null -> "Update Word"
                else -> "Publish Word"
            },
            enabled = !isBusy,
            onClick = {
                onSave(
                    word, meaningEn, meaningHi, exampleEn, exampleHi, synonym, antonym, trick, emoji,
                    examTags, publishDate, pickedName, pickedMime, pickedBytes, removeOldImage, ::resetFields
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_vocab_save_btn")
        )
    }
}

@Composable
private fun AdminVocabQuizBuilderCard(
    isBusy: Boolean,
    onPublishJson: (String, String, () -> Unit) -> Unit,
    onPublishSingle: (VocabQuiz, () -> Unit) -> Unit,
    onToast: (String) -> Unit
) {
    var mode by remember { mutableStateOf(0) } // 0 = JSON, 1 = Single Question Form
    var quizTitle by remember { mutableStateOf("Daily Vocab Quiz (${todayDateIso()})") }
    var jsonText by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    // Single-question builder state
    var sqWord by remember { mutableStateOf("") }
    var sqTextEn by remember { mutableStateOf("") }
    var sqTextHi by remember { mutableStateOf("") }
    var sqOpt0 by remember { mutableStateOf("") }
    var sqOpt1 by remember { mutableStateOf("") }
    var sqOpt2 by remember { mutableStateOf("") }
    var sqOpt3 by remember { mutableStateOf("") }
    var sqCorrect by remember { mutableStateOf(0) }
    var sqExplEn by remember { mutableStateOf("") }
    var sqExplHi by remember { mutableStateOf("") }
    var draftQuestions by remember { mutableStateOf<List<VocabQuizQuestion>>(emptyList()) }

    LavenderCard {
        Text("🧪 Vocab Quiz Builder", style = MaterialTheme.typography.titleMedium, color = BrandText)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mode == 0, onClick = { mode = 0; validationError = null }, label = { Text("JSON Import") }, modifier = Modifier.heightIn(min = 48.dp))
            FilterChip(selected = mode == 1, onClick = { mode = 1; validationError = null }, label = { Text("Single Q Form (${draftQuestions.size})") }, modifier = Modifier.heightIn(min = 48.dp))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = quizTitle, onValueChange = { if (it.length <= 200) quizTitle = it }, label = { Text("Quiz Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))

        if (mode == 0) {
            Text(
                "Har question me word, question/textEn, exact 4 options aur correctOptionIndex (0-3) zaroori hai.",
                style = MaterialTheme.typography.bodySmall,
                color = BrandMuted
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = jsonText,
                onValueChange = { jsonText = it; validationError = null },
                label = { Text("Vocab Quiz JSON") },
                minLines = 6,
                maxLines = 12,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_vocab_quiz_json_input")
            )
            if (!validationError.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(validationError!!, color = StatusRed, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(10.dp))
            GradientPrimaryButton(
                text = if (isBusy) "Publishing..." else "Validate & Publish Quiz",
                enabled = !isBusy,
                onClick = {
                    val check = BulkImportParser.parseVocabQuizJson(jsonText, quizTitle)
                    check.onFailure { validationError = it.localizedMessage ?: "Invalid JSON" }
                    check.onSuccess {
                        validationError = null
                        onPublishJson(jsonText, quizTitle) { jsonText = "" }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_publish_vocab_quiz_btn")
            )
        } else {
            OutlinedTextField(value = sqWord, onValueChange = { sqWord = it }, label = { Text("Word *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = sqTextEn, onValueChange = { sqTextEn = it }, label = { Text("Question (EN) *") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = sqTextHi, onValueChange = { sqTextHi = it }, label = { Text("Question (HI)") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = sqOpt0, onValueChange = { sqOpt0 = it }, label = { Text("Option A *") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = sqOpt1, onValueChange = { sqOpt1 = it }, label = { Text("Option B *") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = sqOpt2, onValueChange = { sqOpt2 = it }, label = { Text("Option C *") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = sqOpt3, onValueChange = { sqOpt3 = it }, label = { Text("Option D *") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Correct:", style = MaterialTheme.typography.labelSmall, color = BrandMuted)
                listOf("A", "B", "C", "D").forEachIndexed { idx, lbl ->
                    FilterChip(selected = sqCorrect == idx, onClick = { sqCorrect = idx }, label = { Text(lbl) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            OutlinedTextField(value = sqExplEn, onValueChange = { sqExplEn = it }, label = { Text("Explanation (EN)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = sqExplHi, onValueChange = { sqExplHi = it }, label = { Text("Explanation (HI)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val opts = listOf(sqOpt0.trim(), sqOpt1.trim(), sqOpt2.trim(), sqOpt3.trim())
                    if (sqWord.isBlank() || sqTextEn.isBlank() || opts.any { it.isBlank() }) {
                        onToast("Word, Question aur saare 4 options zaroori hain")
                        return@OutlinedButton
                    }
                    draftQuestions = draftQuestions + VocabQuizQuestion(
                        id = "sq_${draftQuestions.size + 1}_${UUID.randomUUID().toString().take(5)}",
                        word = sqWord.trim(),
                        textEn = sqTextEn.trim(),
                        textHi = sqTextHi.trim().ifBlank { sqTextEn.trim() },
                        optionsEn = opts,
                        optionsHi = opts,
                        correctOptionIndex = sqCorrect,
                        explanationEn = sqExplEn.trim(),
                        explanationHi = sqExplHi.trim().ifBlank { sqExplEn.trim() }
                    )
                    sqWord = ""; sqTextEn = ""; sqTextHi = ""
                    sqOpt0 = ""; sqOpt1 = ""; sqOpt2 = ""; sqOpt3 = ""
                    sqExplEn = ""; sqExplHi = ""; sqCorrect = 0
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add question", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Question to Quiz (${draftQuestions.size} added)")
            }
            Spacer(Modifier.height(8.dp))
            GradientPrimaryButton(
                text = if (isBusy) "Publishing..." else "Publish Quiz (${draftQuestions.size} Q)",
                enabled = !isBusy && draftQuestions.isNotEmpty(),
                onClick = {
                    val quiz = VocabQuiz(
                        title = quizTitle.trim().ifBlank { "Vocab Quiz (${todayDateIso()})" },
                        publishDate = todayDateIso(),
                        durationMinutes = maxOf(5, draftQuestions.size),
                        positiveMarks = 2.0,
                        negativeMarks = 0.5,
                        published = true,
                        questions = draftQuestions
                    )
                    onPublishSingle(quiz) { draftQuestions = emptyList() }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun queryVocabFileName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
}
