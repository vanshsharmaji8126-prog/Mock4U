package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.ActiveTestSession
import com.example.ui.components.AvatarBadge
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MockTestPlayerScreen(
    session: ActiveTestSession,
    candidateName: String,
    onSelectAnswer: (Int) -> Unit,
    onClearResponse: () -> Unit,
    onToggleLanguage: () -> Unit,
    onGoToQuestion: (Int) -> Unit,
    onGoToSection: (String) -> Unit,
    onSaveNext: () -> Unit,
    onMarkNext: () -> Unit,
    onSubmit: () -> Unit
) {
    var showPaletteSheet by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }

    BackHandler { showSubmitConfirm = true }

    val qs = session.mock.questions
    val q = qs.getOrNull(session.currentIndex) ?: return
    val isHindi = session.language == LanguagePreference.HINDI
    val qText = if (isHindi) q.textHi.ifBlank { q.textEn } else q.textEn.ifBlank { q.textHi }
    val enValid = q.optionsEn.size == 4 && q.optionsEn.all { it.isNotBlank() }
    val hiValid = q.optionsHi.size == 4 && q.optionsHi.all { it.isNotBlank() }
    val opts = when {
        isHindi && hiValid -> q.optionsHi
        isHindi && enValid -> q.optionsEn
        !isHindi && enValid -> q.optionsEn
        !isHindi && hiValid -> q.optionsHi
        else -> List(4) { i ->
            val primary = if (isHindi) q.optionsHi.getOrNull(i) else q.optionsEn.getOrNull(i)
            val fallback = if (isHindi) q.optionsEn.getOrNull(i) else q.optionsHi.getOrNull(i)
            primary?.takeIf { it.isNotBlank() } ?: fallback.orEmpty()
        }
    }
    val selectedOpt = session.answers[q.id]
    val currentSubject = q.subject.ifBlank { "General" }
    val subjects = remember(qs) { qs.map { it.subject.ifBlank { "General" } }.distinct() }

    val headerBg = when (session.pattern) {
        ExamPattern.TCS -> TcsHeaderBg
        ExamPattern.NTA -> BrandWhite
        ExamPattern.EDU -> EduHeaderBg
    }
    val headerFg = if (session.pattern == ExamPattern.NTA) BrandText else BrandWhite
    val sideBg = when (session.pattern) {
        ExamPattern.TCS -> TcsSideBg
        ExamPattern.NTA -> BrandWhite
        ExamPattern.EDU -> EduSideBg
    }

    val countAns = qs.count { session.statusOf(it) == QuestionPaletteStatus.ANSWERED }
    val countNoAns = qs.count { session.statusOf(it) == QuestionPaletteStatus.NOT_ANSWERED }
    val countMark = qs.count {
        val s = session.statusOf(it)
        s == QuestionPaletteStatus.MARKED || s == QuestionPaletteStatus.ANSWERED_AND_MARKED
    }
    val countNv = qs.count { session.statusOf(it) == QuestionPaletteStatus.NOT_VISITED }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ExamBgNeutral)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Pattern-specific Exam Header
        Surface(
            color = headerBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = session.pattern.headerTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = headerFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = session.mock.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = headerFg.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AvatarBadge(
                            initial = candidateName,
                            size = 34.dp,
                            bgColor = if (session.pattern == ExamPattern.NTA) NtaAccentBlue else BrandWhite,
                            textColor = if (session.pattern == ExamPattern.NTA) BrandWhite else BrandText
                        )
                    }
                }
                if (session.pattern == ExamPattern.NTA) {
                    Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(NtaAccentBlue))
                }
            }
        }

        // Toolbar: Q counter, Lang toggle, Timer, Palette button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BrandWhite)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill("${session.mock.examCategory} · Q ${session.currentIndex + 1}/${qs.size}")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = onToggleLanguage,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (isHindi) "English" else "Hindi", fontWeight = FontWeight.Bold, color = VioletDeep)
                }
                Surface(
                    color = StatusRedSoft,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.25f))
                ) {
                    Text(
                        text = formatTimerMmSs(session.secondsLeft),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = StatusRed,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                IconButton(
                    onClick = { showPaletteSheet = true },
                    modifier = Modifier.testTag("open_palette_button")
                ) {
                    Icon(Icons.Default.GridView, contentDescription = "Question palette", tint = VioletDeep)
                }
            }
        }

        // Section Tabs
        if (subjects.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BrandPanel)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                subjects.forEach { subj ->
                    FilterChip(
                        selected = subj == currentSubject,
                        onClick = { onGoToSection(subj) },
                        label = { Text(subj) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        // Main Question Area
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = BrandWhite,
                border = BorderStroke(1.dp, BrandBorder)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(currentSubject.uppercase(), style = MaterialTheme.typography.labelMedium, color = VioletAccent)
                        Text("+${session.mock.positiveMarks} / −${session.mock.negativeMarks}", style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(qText, style = MaterialTheme.typography.titleMedium.copy(lineHeight = 23.sp), color = BrandText)
                    Spacer(Modifier.height(16.dp))

                    opts.forEachIndexed { idx, optText ->
                        val isSelected = selectedOpt == idx
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .clickable { onSelectAnswer(idx) }
                                .testTag("option_${idx}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) VioletDeep else BrandWhite,
                            border = BorderStroke(1.5.dp, if (isSelected) VioletBright else BrandBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { onSelectAnswer(idx) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = BrandWhite,
                                        unselectedColor = VioletDeep
                                    )
                                )
                                Text(
                                    text = "${'A' + idx}. $optText",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal),
                                    color = if (isSelected) BrandWhite else BrandText
                                )
                            }
                        }
                    }
                }
            }
        }

        // Action Bar
        Surface(
            color = BrandWhite,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onClearResponse,
                        modifier = Modifier.heightIn(min = 48.dp).weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BrandBorder)
                    ) {
                        Text("Clear", color = VioletDeep, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onMarkNext,
                        modifier = Modifier.heightIn(min = 48.dp).weight(1.4f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = StatusPurpleSoft),
                        border = BorderStroke(1.dp, StatusPurple.copy(alpha = 0.4f))
                    ) {
                        Text("Mark & Next", color = StatusPurple, maxLines = 1)
                    }
                    Button(
                        onClick = { showSubmitConfirm = true },
                        modifier = Modifier.heightIn(min = 48.dp).weight(1f).testTag("submit_test_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusRedSoft, contentColor = StatusRed)
                    ) {
                        Text("Submit", maxLines = 1, fontWeight = FontWeight.Bold)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onGoToQuestion(session.currentIndex - 1) },
                        enabled = session.currentIndex > 0,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("← Prev")
                    }
                    GradientPrimaryButton(
                        text = if (session.currentIndex == qs.lastIndex) "Save Answer" else "Save & Next →",
                        onClick = onSaveNext,
                        modifier = Modifier.weight(1f).testTag("save_next_button")
                    )
                }
            }
        }
    }

    if (showPaletteSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPaletteSheet = false },
            containerColor = sideBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Question palette", style = MaterialTheme.typography.titleLarge, color = BrandText)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill("Answered $countAns", PaletteAnswered, BrandWhite, PaletteAnswered)
                    StatusPill("Not Answered $countNoAns", PaletteNotAnswered, BrandWhite, PaletteNotAnswered)
                    StatusPill("Marked $countMark", PaletteMarked, BrandWhite, PaletteMarked)
                    StatusPill("Not Visited $countNv", PaletteNotVisited, BrandText, BrandBorder)
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 52.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 320.dp)
                ) {
                    itemsIndexed(qs) { idx, item ->
                        val status = session.statusOf(item)
                        val isCurrent = idx == session.currentIndex
                        val bg = when (status) {
                            QuestionPaletteStatus.ANSWERED -> PaletteAnswered
                            QuestionPaletteStatus.NOT_ANSWERED -> PaletteNotAnswered
                            QuestionPaletteStatus.MARKED, QuestionPaletteStatus.ANSWERED_AND_MARKED -> PaletteMarked
                            QuestionPaletteStatus.NOT_VISITED -> PaletteNotVisited
                        }
                        val fg = if (status == QuestionPaletteStatus.NOT_VISITED) BrandText else BrandWhite
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bg)
                                .then(
                                    if (isCurrent) Modifier.border(3.dp, VioletDeep, RoundedCornerShape(10.dp))
                                    else Modifier.border(1.dp, BrandBorder, RoundedCornerShape(10.dp))
                                )
                                .clickable {
                                    onGoToQuestion(idx)
                                    showPaletteSheet = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${idx + 1}",
                                fontWeight = FontWeight.Bold,
                                color = fg
                            )
                            if (status == QuestionPaletteStatus.ANSWERED_AND_MARKED) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .background(PaletteAnsweredStrip)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSubmitConfirm) {
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            title = { Text("Submit Mock Test?") },
            text = { Text("Answered: $countAns · Marked: $countMark · Unattempted: ${qs.size - session.answers.size}. Submit now?") },
            confirmButton = {
                Button(onClick = { showSubmitConfirm = false; onSubmit() }) {
                    Text("Submit")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
