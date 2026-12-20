package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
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
import com.example.ui.components.*
import com.example.ui.theme.*

/**
 * TCS iON style Vocab Quiz player matching MockTestPlayerScreen UX.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VocabQuizPlayerScreen(
    session: ActiveVocabQuizSession,
    candidateName: String,
    onSelectAnswer: (Int) -> Unit,
    onClearResponse: () -> Unit,
    onToggleLanguage: () -> Unit,
    onGoToQuestion: (Int) -> Unit,
    onSaveNext: () -> Unit,
    onMarkNext: () -> Unit,
    onSubmit: () -> Unit,
    onExit: () -> Unit
) {
    var showPaletteSheet by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }

    BackHandler { showSubmitConfirm = true }

    val qs = session.quiz.questions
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
        // TCS iON Blue Header
        Surface(color = TcsHeaderBg, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TCS iON · Vocab Quiz",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = BrandWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = session.quiz.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandWhite.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                AvatarBadge(
                    initial = candidateName,
                    size = 34.dp,
                    bgColor = BrandWhite,
                    textColor = BrandText
                )
            }
        }

        // Toolbar: Q counter, Word tag, Language toggle, Timer, Palette
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BrandWhite)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill("Q ${session.currentIndex + 1}/${qs.size}")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onToggleLanguage,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("vocab_quiz_lang_toggle")
                ) {
                    Text(if (isHindi) "HI / EN" else "EN / HI", color = VioletDeep, fontWeight = FontWeight.Bold)
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (session.secondsLeft <= 60) StatusRed else TcsHeaderBg
                ) {
                    Text(
                        text = formatTimerMmSs(session.secondsLeft),
                        color = BrandWhite,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                IconButton(
                    onClick = { showPaletteSheet = true },
                    modifier = Modifier.testTag("vocab_quiz_palette_button")
                ) {
                    Icon(Icons.Default.GridView, contentDescription = "Question palette", tint = VioletDeep)
                }
            }
        }

        // Question Body
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = BrandWhite,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BrandBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = if (q.isSpacedRepetition) "REVISION · ${q.word}" else q.word.ifBlank { "Vocab" },
                            containerColor = if (q.isSpacedRepetition) StatusAmber.copy(alpha = 0.16f) else BrandPanelSoft,
                            contentColor = if (q.isSpacedRepetition) BrandText else VioletDeep
                        )
                        Text(
                            "+${session.quiz.positiveMarks} / -${session.quiz.negativeMarks}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandMuted
                        )
                    }
                    Text(
                        text = qText,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = BrandText
                    )
                    opts.forEachIndexed { idx, optText ->
                        val selected = selectedOpt == idx
                        val letter = ('A' + idx).toString()
                        Surface(
                            color = if (selected) BrandPanelSoft else BrandWhite,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, if (selected) TcsHeaderBg else BrandBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectAnswer(idx) }
                                .testTag("vocab_quiz_opt_$idx")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = null,
                                    colors = RadioButtonDefaults.colors(selectedColor = TcsHeaderBg)
                                )
                                Text(
                                    text = "$letter. $optText",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = BrandText
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Controls matching TCS iON exam bar
        Surface(color = BrandWhite, shadowElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { onGoToQuestion(session.currentIndex - 1) },
                        enabled = session.currentIndex > 0,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("vocab_quiz_prev_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Previous", maxLines = 1, fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = onClearResponse,
                        enabled = selectedOpt != null,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("vocab_quiz_clear_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Clear", maxLines = 1, fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = onMarkNext,
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("vocab_quiz_mark_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Mark & Next", maxLines = 1, fontSize = 12.sp) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onSaveNext,
                        enabled = session.currentIndex < qs.lastIndex,
                        colors = ButtonDefaults.buttonColors(containerColor = TcsHeaderBg, contentColor = BrandWhite),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                            .testTag("vocab_quiz_save_next_btn")
                    ) { Text("Save & Next", fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { showSubmitConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusGreen, contentColor = BrandWhite),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("vocab_quiz_submit_btn")
                    ) { Text("Submit Test", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }

    if (showPaletteSheet) {
        ModalBottomSheet(onDismissRequest = { showPaletteSheet = false }, containerColor = TcsSideBg) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Question Palette", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = BrandText)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PaletteLegendChip("Ans ($countAns)", PaletteAnswered)
                    PaletteLegendChip("Not Ans ($countNoAns)", PaletteNotAnswered)
                    PaletteLegendChip("Marked ($countMark)", PaletteMarked)
                    PaletteLegendChip("New ($countNv)", PaletteNotVisited)
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 280.dp)
                ) {
                    itemsIndexed(qs) { idx, item ->
                        val status = session.statusOf(item)
                        val bg = when (status) {
                            QuestionPaletteStatus.ANSWERED -> PaletteAnswered
                            QuestionPaletteStatus.NOT_ANSWERED -> PaletteNotAnswered
                            QuestionPaletteStatus.MARKED, QuestionPaletteStatus.ANSWERED_AND_MARKED -> PaletteMarked
                            QuestionPaletteStatus.NOT_VISITED -> PaletteNotVisited
                        }
                        val fg = if (status == QuestionPaletteStatus.NOT_VISITED) BrandText else BrandWhite
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bg)
                                .border(
                                    width = if (idx == session.currentIndex) 2.5.dp else 0.dp,
                                    color = if (idx == session.currentIndex) BrandText else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    onGoToQuestion(idx)
                                    showPaletteSheet = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${idx + 1}", color = fg, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showSubmitConfirm) {
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            title = { Text("Submit Vocab Quiz?") },
            text = {
                Text("Answered: $countAns  ·  Not Answered: $countNoAns  ·  Marked: $countMark  ·  Not Visited: $countNv\n\nKya aap quiz submit karna chahte hain?")
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showSubmitConfirm = false; onExit() }) { Text("Exit", color = StatusRed) }
                    TextButton(onClick = { showSubmitConfirm = false }) { Text("Continue") }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitConfirm = false
                        onSubmit()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusGreen, contentColor = BrandWhite),
                    modifier = Modifier.testTag("vocab_quiz_confirm_submit_btn")
                ) { Text("Submit Now") }
            }
        )
    }
}

@Composable
private fun PaletteLegendChip(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = BrandText, fontSize = 10.sp)
    }
}

/**
 * Mock-test style Analysis screen for Vocab Quiz with Rank/Percentile,
 * Weak Words retry button, and Hindi/English question-by-question review.
 */
@Composable
fun VocabQuizResultScreen(
    result: ActiveVocabQuizResult,
    onRetryWrongWords: (List<String>) -> Unit,
    onBackToVocab: () -> Unit
) {
    BackHandler(onBack = onBackToVocab)
    val attempt = result.attempt
    val quiz = result.quiz
    val cmp = result.comparison
    var showHindi by remember(attempt.language) { mutableStateOf(attempt.language == LanguagePreference.HINDI.key) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandWhite)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Score Card
        VioletGradientBox(
            startColor = VioletDeep,
            endColor = HeroBlue,
            cornerRadius = 22.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                StatusPill(
                    text = if (result.autoSubmitted) "TIME UP · AUTO SUBMITTED" else "VOCAB QUIZ ANALYSIS",
                    containerColor = BrandWhite.copy(alpha = 0.2f),
                    contentColor = BrandWhite
                )
                Spacer(Modifier.height(10.dp))
                Text(attempt.quizTitle, style = MaterialTheme.typography.titleLarge, color = BrandWhite)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "%.2f".format(attempt.score),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 38.sp),
                        color = BigScoreGold
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "/ %.2f".format(attempt.totalMarks),
                        style = MaterialTheme.typography.titleMedium,
                        color = HeroTextMuted,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                if (cmp != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Rank #${cmp.rank} / ${cmp.totalStudents}  ·  Percentile ${"%.1f".format(cmp.percentile)}%  ·  Topper ${"%.1f".format(cmp.topperScore)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = BrandWhite
                    )
                } else {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Rank & Percentile tab dikhega jab kam se kam 2 students ye quiz denge.",
                        style = MaterialTheme.typography.labelSmall,
                        color = HeroTextMuted
                    )
                }
            }
        }

        // KPI Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Correct", "${attempt.correctCount}", modifier = Modifier.weight(1f))
            StatTile("Wrong", "${attempt.incorrectCount}", modifier = Modifier.weight(1f))
            StatTile("Skipped", "${attempt.unattemptedCount}", modifier = Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Accuracy", "${"%.1f".format(attempt.accuracyPercent)}%", modifier = Modifier.weight(1f))
            StatTile("Attempt", "${"%.1f".format(attempt.attemptPercent)}%", modifier = Modifier.weight(1f))
            StatTile("Time", formatTimerMmSs(attempt.timeSpentSeconds), modifier = Modifier.weight(1f))
        }

        // Weak Words section with Retry Wrong Words button
        if (attempt.wrongWords.isNotEmpty()) {
            Surface(
                color = StatusRed.copy(alpha = 0.06f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Weak Words (${attempt.wrongWords.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = StatusRed
                    )
                    Text(
                        attempt.wrongWords.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrandText
                    )
                    Text(
                        "Ye words aapke agle vocab quiz me automatically repeat honge.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandMuted
                    )
                    Button(
                        onClick = { onRetryWrongWords(attempt.wrongWords) },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusRed, contentColor = BrandWhite),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("vocab_result_retry_wrong_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Retry wrong words", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry Wrong Words")
                    }
                }
            }
        }

        // Language toggle for explanations
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeaderRow("Question Analysis (${quiz.questions.size})")
            TextButton(onClick = { showHindi = !showHindi }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (showHindi) "Switch to EN" else "Switch to HI", color = VioletDeep, fontWeight = FontWeight.Bold)
            }
        }

        quiz.questions.forEachIndexed { idx, q ->
            val userAns = attempt.responses[q.id]
            val isCorrect = userAns == q.correctOptionIndex
            val isSkipped = userAns == null
            val qText = if (showHindi) q.textHi.ifBlank { q.textEn } else q.textEn.ifBlank { q.textHi }
            val opts = if (showHindi && q.optionsHi.size == 4) q.optionsHi else q.optionsEn
            val expl = if (showHindi) q.explanationHi.ifBlank { q.explanationEn } else q.explanationEn.ifBlank { q.explanationHi }
            val cardBorder = when {
                isCorrect -> StatusGreen
                isSkipped -> BrandBorder
                else -> StatusRed
            }

            Surface(
                color = BrandWhite,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatusPill(
                            text = "Q${idx + 1} · ${q.word}",
                            containerColor = BrandPanelSoft,
                            contentColor = VioletDeep
                        )
                        Text(
                            text = when {
                                isCorrect -> "Correct ✓"
                                isSkipped -> "Skipped"
                                else -> "Wrong ✗"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = when {
                                isCorrect -> StatusGreen
                                isSkipped -> BrandMuted
                                else -> StatusRed
                            }
                        )
                    }
                    Text(qText, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = BrandText)
                    opts.forEachIndexed { oi, opt ->
                        val isRightOpt = oi == q.correctOptionIndex
                        val isUserWrongOpt = userAns == oi && !isRightOpt
                        val bg = when {
                            isRightOpt -> StatusGreen.copy(alpha = 0.14f)
                            isUserWrongOpt -> StatusRed.copy(alpha = 0.14f)
                            else -> Color.Transparent
                        }
                        val fg = when {
                            isRightOpt -> StatusGreen
                            isUserWrongOpt -> StatusRed
                            else -> BrandText
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${'A' + oi}. $opt" + when {
                                    isRightOpt -> "  ✓"
                                    isUserWrongOpt -> "  (Your answer)"
                                    else -> ""
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (isRightOpt || isUserWrongOpt) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = fg
                            )
                        }
                    }
                    if (expl.isNotBlank()) {
                        HorizontalDivider(color = BrandPanelSoft)
                        Text(
                            "Explanation: $expl",
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandMuted
                        )
                    }
                }
            }
        }

        GradientPrimaryButton(
            text = "Back to Vocab Booster",
            onClick = onBackToVocab,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vocab_result_back_btn")
        )
        Spacer(Modifier.height(24.dp))
    }
}
