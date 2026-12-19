package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Locale

private enum class AdminSection(val label: String) {
    MOCKS("Mocks"),
    NOTES("Notes"),
    VOCAB("Vocab"),
    NOTICES("Notices"),
    MAGS("Magazines"),
    UPDATES("Updates"),
    STUDENTS("Students")
}

@Composable
fun AdminPanel(
    mocks: List<MockTest>,
    notes: List<StudyNote>,
    vocabWords: List<VocabWord>,
    notices: List<ExamNotice>,
    magazines: List<Magazine>,
    notifications: List<AppNotification>,
    attempts: List<MockAttempt>,
    users: List<UserProfile>,
    isBusy: Boolean,
    onPublishMockJson: (String, () -> Unit) -> Unit,
    onSaveCutoff: (mockId: String, cutoff: String, nearMargin: String) -> Unit,
    onDeleteMock: (String) -> Unit,
    onPublishNote: (
        title: String, subject: String, examCategory: String, examName: String,
        chapter: String, summary: String, content: String, url: String,
        fileName: String?, mime: String?, bytes: ByteArray?, onSuccess: () -> Unit
    ) -> Unit,
    onDeleteNote: (StudyNote) -> Unit,
    onPublishVocab: (word: String, meaning: String, example: String, emoji: String, () -> Unit) -> Unit,
    onDeleteVocab: (String) -> Unit,
    onPublishNotice: (title: String, desc: String, link: String, lastDate: String, () -> Unit) -> Unit,
    onDeleteNotice: (String) -> Unit,
    onPublishMagazine: (title: String, month: String, url: String, fileName: String?, bytes: ByteArray?, () -> Unit) -> Unit,
    onDeleteMagazine: (Magazine) -> Unit,
    onPublishNotification: (title: String, message: String, category: String, startAt: Long?, endAt: Long?, pinned: Boolean, () -> Unit) -> Unit,
    onDeleteNotification: (String) -> Unit,
    onToast: (String) -> Unit
) {
    var activeSection by remember { mutableStateOf(AdminSection.MOCKS) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 4 KPI Stats
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Mock tests", "${mocks.size}", modifier = Modifier.weight(1f))
                    StatTile("Study notes", "${notes.size}", modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Notifications", "${notifications.size}", modifier = Modifier.weight(1f))
                    StatTile("Student attempts", "${attempts.size}", modifier = Modifier.weight(1f))
                }
            }
        }

        // Section Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminSection.entries.forEach { sec ->
                    FilterChip(
                        selected = activeSection == sec,
                        onClick = { activeSection = sec },
                        label = { Text(sec.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        when (activeSection) {
            AdminSection.MOCKS -> {
                item {
                    AdminCreateMockCard(isBusy = isBusy, onPublish = onPublishMockJson)
                }
                item { SectionHeaderRow("Manage mock tests (${mocks.size})") }
                if (mocks.isEmpty()) {
                    item { EmptyDashedCard("No mock tests in the database.", emoji = "📝") }
                } else {
                    items(mocks, key = { it.id }) { mock ->
                        AdminMockManageCard(
                            mock = mock,
                            onSaveCutoff = { c, n -> onSaveCutoff(mock.id, c, n) },
                            onDelete = { onDeleteMock(mock.id) }
                        )
                    }
                }
            }

            AdminSection.NOTES -> {
                item {
                    AdminCreateNoteCard(isBusy = isBusy, onPublish = onPublishNote, onToast = onToast)
                }
                item { SectionHeaderRow("Published notes (${notes.size})") }
                items(notes, key = { it.id }) { note ->
                    LavenderCard(contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(note.title, style = MaterialTheme.typography.titleSmall, color = BrandText)
                                Text("${note.examCategory} · ${note.subject} · ${note.fileType.key}", style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                            }
                            IconButton(onClick = { onDeleteNote(note) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete note", tint = StatusRed)
                            }
                        }
                    }
                }
            }

            AdminSection.VOCAB -> {
                item { AdminCreateVocabCard(isBusy = isBusy, onPublish = onPublishVocab) }
                item { SectionHeaderRow("Vocabulary words (${vocabWords.size})") }
                items(vocabWords, key = { it.id }) { w ->
                    LavenderCard(contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${w.emoji} ${w.word}", style = MaterialTheme.typography.titleSmall, color = BrandText)
                                Text(w.meaning, style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                            }
                            IconButton(onClick = { onDeleteVocab(w.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete word", tint = StatusRed)
                            }
                        }
                    }
                }
            }

            AdminSection.NOTICES -> {
                item { AdminCreateNoticeCard(isBusy = isBusy, onPublish = onPublishNotice) }
                item { SectionHeaderRow("Important notices (${notices.size})") }
                items(notices, key = { it.id }) { n ->
                    LavenderCard(contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(n.title, style = MaterialTheme.typography.titleSmall, color = BrandText)
                                if (n.lastDate.isNotBlank()) Text("Last date: ${n.lastDate}", style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                            }
                            IconButton(onClick = { onDeleteNotice(n.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete notice", tint = StatusRed)
                            }
                        }
                    }
                }
            }

            AdminSection.MAGS -> {
                item { AdminCreateMagazineCard(isBusy = isBusy, onPublish = onPublishMagazine, onToast = onToast) }
                item { SectionHeaderRow("Current Affairs Magazines (${magazines.size})") }
                items(magazines, key = { it.id }) { m ->
                    LavenderCard(contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.title, style = MaterialTheme.typography.titleSmall, color = BrandText)
                                Text(m.month.ifBlank { "Edition" }, style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                            }
                            IconButton(onClick = { onDeleteMagazine(m) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete magazine", tint = StatusRed)
                            }
                        }
                    }
                }
            }

            AdminSection.UPDATES -> {
                item { AdminCreateNotificationCard(isBusy = isBusy, onPublish = onPublishNotification) }
                item { SectionHeaderRow("Notification control (${notifications.size})") }
                items(notifications, key = { it.id }) { n ->
                    val live = n.isActiveNow()
                    LavenderCard(contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(n.title, style = MaterialTheme.typography.titleSmall, color = BrandText)
                                Text(
                                    "${if (n.startAtMillis != null) formatDateIn(n.startAtMillis) else "Now"} → ${if (n.endAtMillis != null) formatDateIn(n.endAtMillis) else "No end"} · ${if (live) "Live" else "Hidden"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (live) StatusGreen else BrandMuted
                                )
                            }
                            IconButton(onClick = { onDeleteNotification(n.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete notification", tint = StatusRed)
                            }
                        }
                    }
                }
            }

            AdminSection.STUDENTS -> {
                item { SectionHeaderRow("Registered users (${users.size})") }
                if (users.isEmpty()) {
                    item { EmptyDashedCard("No student profiles loaded.", emoji = "👥") }
                } else {
                    items(users, key = { it.userId }) { u ->
                        LavenderCard(contentPadding = 14.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    AvatarBadge(u.fullName, size = 38.dp)
                                    Column {
                                        Text(u.fullName, style = MaterialTheme.typography.titleSmall, color = BrandText)
                                        Text(u.email, style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                                    }
                                }
                                StatusPill("${u.targetExam.key} · ${u.role.key}")
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun AdminCreateMockCard(isBusy: Boolean, onPublish: (String, () -> Unit) -> Unit) {
    var jsonText by remember { mutableStateOf("") }
    LavenderCard {
        Text("🛠️ Create mock test (JSON)", style = MaterialTheme.typography.titleMedium, color = BrandText)
        Spacer(Modifier.height(4.dp))
        Text("Paste valid JSON with title, examCategory, durationMinutes, positiveMarks, negativeMarks, instructions and questions.", style = MaterialTheme.typography.bodySmall, color = BrandMuted)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = jsonText,
            onValueChange = { jsonText = it },
            label = { Text("Mock test JSON") },
            minLines = 6,
            maxLines = 12,
            modifier = Modifier.fillMaxWidth().testTag("admin_mock_json_input")
        )
        Spacer(Modifier.height(12.dp))
        GradientPrimaryButton(
            text = if (isBusy) "Publishing..." else "Publish mock",
            enabled = !isBusy,
            onClick = { onPublish(jsonText) { jsonText = "" } },
            modifier = Modifier.fillMaxWidth().testTag("admin_publish_mock_button")
        )
    }
}

@Composable
private fun AdminMockManageCard(
    mock: MockTest,
    onSaveCutoff: (String, String) -> Unit,
    onDelete: () -> Unit
) {
    var cutoff by remember(mock.id, mock.cutoffMarks) { mutableStateOf(mock.cutoffMarks?.toString().orEmpty()) }
    var near by remember(mock.id, mock.nearMargin) { mutableStateOf(if (mock.nearMargin > 0.0) mock.nearMargin.toString() else "") }
    LavenderCard(contentPadding = 14.dp) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(mock.title, style = MaterialTheme.typography.titleSmall, color = BrandText)
                Text("${mock.examCategory} · ${mock.questions.size} Q · ${if (mock.published) "Published" else "Draft"}", style = MaterialTheme.typography.bodySmall, color = BrandMuted)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete mock", tint = StatusRed)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = cutoff,
                onValueChange = { cutoff = it },
                label = { Text("Cut-off") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = near,
                onValueChange = { near = it },
                label = { Text("Near") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { onSaveCutoff(cutoff, near) },
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save")
            }
        }
    }
}

@Composable
private fun AdminCreateNoteCard(
    isBusy: Boolean,
    onPublish: (String, String, String, String, String, String, String, String, String?, String?, ByteArray?, () -> Unit) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("SSC") }
    var examName by remember { mutableStateOf("") }
    var chapter by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var pickedName by remember { mutableStateOf<String?>(null) }
    var pickedMime by remember { mutableStateOf<String?>(null) }
    var pickedBytes by remember { mutableStateOf<ByteArray?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val mime = context.contentResolver.getType(uri).orEmpty()
        if (mime !in setOf("application/pdf", "image/png", "image/jpeg")) {
            onToast("Only PDF, PNG, JPG and JPEG files are allowed")
            return@rememberLauncherForActivityResult
        }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        if (bytes == null || bytes.size > DbbyteStorageClient.MAX_FILE_BYTES) {
            onToast("File must be under 10 MB")
            return@rememberLauncherForActivityResult
        }
        pickedName = queryDisplayName(context, uri) ?: "note.pdf"
        pickedMime = mime
        pickedBytes = bytes
    }

    LavenderCard {
        Text("📚 Add study note", style = MaterialTheme.typography.titleMedium, color = BrandText)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = title, onValueChange = { if (it.length <= 160) title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = subject, onValueChange = { if (it.length <= 60) subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExamCategory.entries.forEach { cat ->
                FilterChip(selected = category == cat.key, onClick = { category = cat.key }, label = { Text(cat.key) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = examName, onValueChange = { if (it.length <= 80) examName = it }, label = { Text("Specific Exam") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = chapter, onValueChange = { if (it.length <= 100) chapter = it }, label = { Text("Chapter") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = summary, onValueChange = { if (it.length <= 500) summary = it }, label = { Text("Summary") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = content, onValueChange = { if (it.length <= 20000) content = it }, label = { Text("Content") }, minLines = 3, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { launcher.launch(arrayOf("application/pdf", "image/png", "image/jpeg")) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Icon(Icons.Default.UploadFile, contentDescription = "Pick file", modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(pickedName ?: "Pick PDF/PNG/JPG (DBByte, max 10 MB)")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Or file URL (https://...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        GradientPrimaryButton(
            text = if (isBusy) "Publishing..." else "Publish note",
            enabled = !isBusy,
            onClick = {
                onPublish(title, subject, category, examName, chapter, summary, content, url, pickedName, pickedMime, pickedBytes) {
                    title = ""; subject = ""; examName = ""; chapter = ""; summary = ""; content = ""; url = ""
                    pickedName = null; pickedMime = null; pickedBytes = null
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AdminCreateVocabCard(isBusy: Boolean, onPublish: (String, String, String, String, () -> Unit) -> Unit) {
    var word by remember { mutableStateOf("") }
    var meaning by remember { mutableStateOf("") }
    var example by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("📘") }
    LavenderCard {
        Text("🔤 Add Vocabulary Word", style = MaterialTheme.typography.titleMedium, color = BrandText)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = word, onValueChange = { if (it.length <= 80) word = it }, label = { Text("Word") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = emoji, onValueChange = { if (it.length <= 8) emoji = it }, label = { Text("Emoji") }, singleLine = true, modifier = Modifier.width(84.dp))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = meaning, onValueChange = { if (it.length <= 240) meaning = it }, label = { Text("Meaning") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = example, onValueChange = { if (it.length <= 500) example = it }, label = { Text("Example sentence") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        GradientPrimaryButton(
            text = if (isBusy) "Publishing..." else "Publish Word",
            enabled = !isBusy,
            onClick = { onPublish(word, meaning, example, emoji) { word = ""; meaning = ""; example = ""; emoji = "📘" } },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AdminCreateNoticeCard(isBusy: Boolean, onPublish: (String, String, String, String, () -> Unit) -> Unit) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var lastDate by remember { mutableStateOf("") }
    LavenderCard {
        Text("📢 Add important notice", style = MaterialTheme.typography.titleMedium, color = BrandText)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = title, onValueChange = { if (it.length <= 160) title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = desc, onValueChange = { if (it.length <= 1000) desc = it }, label = { Text("Details") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = link, onValueChange = { link = it }, label = { Text("Apply / official link (https://...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = lastDate, onValueChange = { lastDate = it }, label = { Text("Last date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        GradientPrimaryButton(
            text = if (isBusy) "Publishing..." else "Publish notice",
            enabled = !isBusy,
            onClick = { onPublish(title, desc, link, lastDate) { title = ""; desc = ""; link = ""; lastDate = "" } },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AdminCreateMagazineCard(
    isBusy: Boolean,
    onPublish: (String, String, String, String?, ByteArray?, () -> Unit) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var month by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var pickedName by remember { mutableStateOf<String?>(null) }
    var pickedBytes by remember { mutableStateOf<ByteArray?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val mime = context.contentResolver.getType(uri).orEmpty()
        if (mime != "application/pdf") {
            onToast("Only PDF files are allowed")
            return@rememberLauncherForActivityResult
        }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        if (bytes == null || bytes.size > DbbyteStorageClient.MAX_FILE_BYTES) {
            onToast("File must be under 10 MB")
            return@rememberLauncherForActivityResult
        }
        pickedName = queryDisplayName(context, uri) ?: "magazine.pdf"
        pickedBytes = bytes
    }

    LavenderCard {
        Text("📰 Add current affairs magazine", style = MaterialTheme.typography.titleMedium, color = BrandText)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = title, onValueChange = { if (it.length <= 160) title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = month, onValueChange = { if (it.length <= 40) month = it }, label = { Text("Month / edition (e.g. December 2026)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { launcher.launch(arrayOf("application/pdf")) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Icon(Icons.Default.UploadFile, contentDescription = "Pick PDF", modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(pickedName ?: "Pick PDF (DBByte, max 10 MB)")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Or PDF link (https://...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        GradientPrimaryButton(
            text = if (isBusy) "Publishing..." else "Publish magazine",
            enabled = !isBusy,
            onClick = {
                onPublish(title, month, url, pickedName, pickedBytes) {
                    title = ""; month = ""; url = ""; pickedName = null; pickedBytes = null
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AdminCreateNotificationCard(
    isBusy: Boolean,
    onPublish: (String, String, String, Long?, Long?, Boolean, () -> Unit) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(NotificationCategory.ANNOUNCEMENT.key) }
    var startStr by remember { mutableStateOf("") }
    var endStr by remember { mutableStateOf("") }
    var pinned by remember { mutableStateOf(false) }

    fun parseDate(raw: String): Long? = runCatching {
        if (raw.isBlank()) null
        else SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(raw.trim())?.time
    }.getOrNull()

    LavenderCard {
        Text("🔔 Post an update", style = MaterialTheme.typography.titleMedium, color = BrandText)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = title, onValueChange = { if (it.length <= 160) title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = message, onValueChange = { if (it.length <= 1500) message = it }, label = { Text("Message") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NotificationCategory.all.forEach { cat ->
                FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = startStr, onValueChange = { startStr = it }, label = { Text("From YYYY-MM-DD") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = endStr, onValueChange = { endStr = it }, label = { Text("Until YYYY-MM-DD") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = pinned, onCheckedChange = { pinned = it })
            Text("Pin notification", style = MaterialTheme.typography.bodySmall, color = BrandText)
        }
        Spacer(Modifier.height(8.dp))
        GradientPrimaryButton(
            text = if (isBusy) "Publishing..." else "Publish update",
            enabled = !isBusy,
            onClick = {
                onPublish(title, message, category, parseDate(startStr), parseDate(endStr), pinned) {
                    title = ""; message = ""; startStr = ""; endStr = ""; pinned = false
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
}
