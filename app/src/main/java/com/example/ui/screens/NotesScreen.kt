package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.StudyNote
import com.example.data.isSafeHttpUrl
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun NotesScreen(
    notes: List<StudyNote>,
    bookmarkedIds: List<String>,
    openNote: StudyNote?,
    isAdmin: Boolean,
    onOpenNote: (StudyNote) -> Unit,
    onCloseNote: () -> Unit,
    onToggleBookmark: (String) -> Unit,
    onOpenDbbyteFile: (String) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onDeleteNote: (StudyNote) -> Unit
) {
    if (openNote != null) {
        BackHandler(onBack = onCloseNote)
        NoteDetailView(
            note = openNote,
            isBookmarked = openNote.id in bookmarkedIds,
            onClose = onCloseNote,
            onToggleBookmark = { onToggleBookmark(openNote.id) },
            onOpenDbbyteFile = onOpenDbbyteFile,
            onOpenExternalUrl = onOpenExternalUrl
        )
        return
    }

    var filterBookmarked by remember { mutableStateOf(false) }
    val filtered = remember(notes, bookmarkedIds, filterBookmarked) {
        if (filterBookmarked) notes.filter { it.id in bookmarkedIds } else notes
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("📚 Study library", style = MaterialTheme.typography.titleLarge, color = BrandText)
                StatusPill("${notes.size} resources")
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !filterBookmarked,
                    onClick = { filterBookmarked = false },
                    label = { Text("All (${notes.size})") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = filterBookmarked,
                    onClick = { filterBookmarked = true },
                    label = { Text("Saved (${notes.count { it.id in bookmarkedIds }})") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyDashedCard(
                    message = if (filterBookmarked) "No bookmarked notes yet." else "No published study notes yet.",
                    emoji = "📚"
                )
            }
        } else {
            items(filtered, key = { it.id }) { note ->
                val isSaved = note.id in bookmarkedIds
                LavenderCard(onClick = { onOpenNote(note) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val badgeLabel = buildString {
                            append(note.examCategory.ifBlank { "GENERAL" })
                            if (note.examName.isNotBlank()) append(" · ${note.examName}")
                            append(" · ${note.subject}")
                            if (note.chapter.isNotBlank()) append(" · ${note.chapter}")
                        }
                        ExamLogoPill(
                            category = note.examCategory,
                            examName = note.examName.ifBlank { note.title },
                            label = badgeLabel,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        IconButton(onClick = { onToggleBookmark(note.id) }) {
                            Icon(
                                if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = if (isSaved) "Remove bookmark" else "Bookmark note",
                                tint = VioletDeep
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(note.title, style = MaterialTheme.typography.titleMedium, color = BrandText)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        note.summary.ifBlank { "Study material and revision notes." },
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandMuted,
                        maxLines = 2
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(note.fileType.key)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onOpenNote(note) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("open_note_${note.id}"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BrandBorder)
                            ) {
                                Text("Open notes", color = VioletDeep)
                            }
                            if (isAdmin) {
                                IconButton(onClick = { onDeleteNote(note) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete note", tint = StatusRed)
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun NoteDetailView(
    note: StudyNote,
    isBookmarked: Boolean,
    onClose: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenDbbyteFile: (String) -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExamLogoPill(note.examCategory, note.examName.ifBlank { note.title }, "${note.examCategory} · ${note.subject}")
            Row {
                IconButton(onClick = onToggleBookmark) {
                    Icon(
                        if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Bookmark",
                        tint = VioletDeep
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "Close note", tint = BrandText)
                }
            }
        }

        LavenderCard {
            Text(note.title, style = MaterialTheme.typography.headlineMedium, color = BrandText)
            if (note.chapter.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text("Chapter: ${note.chapter}", style = MaterialTheme.typography.bodySmall, color = VioletAccent)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                note.content.ifBlank { note.summary.ifBlank { "No text content attached." } },
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Normal),
                color = BrandTextBody
            )
            if (note.dbbyteKey.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                GradientPrimaryButton(
                    text = "📄 Open / download file ↗",
                    onClick = { onOpenDbbyteFile(note.dbbyteKey) },
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (isSafeHttpUrl(note.fileUrl)) {
                Spacer(Modifier.height(16.dp))
                GradientPrimaryButton(
                    text = "📄 Open attached file ↗",
                    onClick = { onOpenExternalUrl(note.fileUrl) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
