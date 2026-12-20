package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun VocabBoosterScreen(
    words: List<VocabWord>,
    quizzes: List<VocabQuiz>,
    attempts: List<VocabQuizAttempt>,
    weakWords: List<String>,
    selectedDate: String?,
    currentIndex: Int,
    imageUrlCache: Map<String, String>,
    onSelectDate: (String?) -> Unit,
    onEnsureImageUrl: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: (Int) -> Unit,
    onStartQuiz: (VocabQuiz) -> Unit,
    onStartAutoQuiz: (List<VocabWord>) -> Unit,
    onRetryWeakWords: (List<String>) -> Unit
) {
    val today = remember { todayDateIso() }
    val allDates = remember(words) {
        words.map { it.effectiveDate }.distinct().sortedDescending()
    }
    val effectiveDate = remember(selectedDate, allDates, today) {
        when {
            selectedDate != null && selectedDate in allDates -> selectedDate
            today in allDates -> today
            allDates.isNotEmpty() -> allDates.first()
            else -> today
        }
    }
    val dateWords = remember(words, effectiveDate) {
        val grouped = words.filter { it.effectiveDate == effectiveDate }
        (if (grouped.isNotEmpty()) grouped else words).take(10)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Daily header
        VioletGradientBox(
            startColor = VioletDeep,
            endColor = HeroBlue,
            cornerRadius = 18.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                StatusPill(
                    text = if (effectiveDate == today) "AAJ KE 10 WORD" else "REVISION · ${parseDateStringToDisplay(effectiveDate)}",
                    containerColor = BrandWhite.copy(alpha = 0.2f),
                    contentColor = BrandWhite
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Vocab Booster",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = BrandWhite
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Image + Hindi/English meaning + Memory trick se roz 10 words pakke karein.",
                    style = MaterialTheme.typography.bodySmall,
                    color = HeroTextMuted
                )
            }
        }

        // Date-wise revision selector
        if (allDates.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                allDates.forEach { d ->
                    val label = if (d == today) "Aaj (${parseDateStringToDisplay(d)})" else parseDateStringToDisplay(d)
                    FilterChip(
                        selected = d == effectiveDate,
                        onClick = { onSelectDate(d) },
                        label = { Text(label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("vocab_date_$d")
                    )
                }
            }
        }

        // Word Card (Image FIRST, then Word, Meaning, Example, Synonyms/Antonyms, Memory Trick, Tags)
        if (dateWords.isEmpty()) {
            EmptyDashedCard(
                message = "Aaj ke vocabulary words jald hi Admin publish karenge.",
                emoji = "🔤"
            )
        } else {
            val safeIdx = currentIndex.coerceIn(0, dateWords.lastIndex)
            val w = dateWords[safeIdx]
            val atLast = safeIdx == dateWords.lastIndex

            LaunchedEffect(w.dbbyteKey) {
                if (w.dbbyteKey.isNotBlank()) {
                    onEnsureImageUrl(w.dbbyteKey)
                }
            }
            val resolvedImgUrl = if (w.dbbyteKey.isNotBlank()) imageUrlCache[w.dbbyteKey] else null

            LavenderCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = 20.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill("WORD ${safeIdx + 1} OF ${dateWords.size}")
                    Text(
                        parseDateStringToDisplay(w.effectiveDate),
                        style = MaterialTheme.typography.labelSmall,
                        color = BrandMuted
                    )
                }

                Spacer(Modifier.height(14.dp))

                // 1) IMAGE FIRST (with emoji fallback when no image uploaded)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(BrandPanelSoft)
                        .border(1.dp, BrandBorder, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        !resolvedImgUrl.isNullOrBlank() -> AsyncImage(
                            model = resolvedImgUrl,
                            contentDescription = w.word,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp)
                                .testTag("vocab_word_image")
                        )
                        w.dbbyteKey.isNotBlank() -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), color = VioletDeep, strokeWidth = 2.5.dp)
                            Spacer(Modifier.height(6.dp))
                            Text("Loading image...", style = MaterialTheme.typography.labelSmall, color = BrandMuted)
                        }
                        else -> Text(w.emoji.ifBlank { "📘" }, fontSize = 72.sp)
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 2) WORD
                Text(
                    text = w.word,
                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = VioletDeep,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                // Exam Tags
                if (w.examTags.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                    ) {
                        w.examTags.forEach { tag ->
                            StatusPill(
                                text = tag,
                                containerColor = BrandPanelSoft,
                                contentColor = VioletDeep
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 3) MEANING (Hindi & English separate)
                Surface(
                    color = BrandWhite,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BrandBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("MEANING", style = MaterialTheme.typography.labelSmall, color = VioletAccent)
                        if (w.displayMeaningEn.isNotBlank()) {
                            Text("EN: ${w.displayMeaningEn}", style = MaterialTheme.typography.titleSmall, color = BrandText)
                        }
                        if (w.meaningHi.isNotBlank()) {
                            Text("HI: ${w.meaningHi}", style = MaterialTheme.typography.titleSmall, color = BrandText)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // 4) EXAMPLE SENTENCES (English & Hindi)
                Surface(
                    color = BrandWhite,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BrandBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("EXAMPLE", style = MaterialTheme.typography.labelSmall, color = VioletAccent)
                        if (w.displayExampleEn.isNotBlank()) {
                            Text("“${w.displayExampleEn}”", style = MaterialTheme.typography.bodyMedium, color = BrandText)
                        }
                        if (w.exampleHi.isNotBlank()) {
                            Text("“${w.exampleHi}”", style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                        }
                    }
                }

                // Synonym & Antonym
                if (w.synonym.isNotBlank() || w.antonym.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (w.synonym.isNotBlank()) {
                            Surface(
                                color = StatusGreen.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, StatusGreen.copy(alpha = 0.35f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("SYNONYM", style = MaterialTheme.typography.labelSmall, color = StatusGreen)
                                    Text(w.synonym, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = BrandText)
                                }
                            }
                        }
                        if (w.antonym.isNotBlank()) {
                            Surface(
                                color = StatusRed.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.35f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("ANTONYM", style = MaterialTheme.typography.labelSmall, color = StatusRed)
                                    Text(w.antonym, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = BrandText)
                                }
                            }
                        }
                    }
                }

                // Memory trick
                if (w.trick.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = StatusAmber.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Lightbulb, contentDescription = "Memory trick", tint = StatusAmber, modifier = Modifier.size(20.dp))
                            Column {
                                Text("Yaad Rakhne Ki Trick", style = MaterialTheme.typography.labelSmall, color = BrandText)
                                Text(w.trick, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = BrandText)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onPrev,
                        enabled = safeIdx > 0,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("vocab_prev_button"),
                        shape = RoundedCornerShape(13.dp)
                    ) { Text("Previous") }
                    GradientPrimaryButton(
                        text = if (!atLast) "Next Word →" else "Start Auto Quiz",
                        onClick = {
                            if (!atLast) onNext(dateWords.size)
                            else onStartAutoQuiz(dateWords)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vocab_next_button")
                    )
                }
            }
        }

        // Weak Words Spaced Repetition Card
        if (weakWords.isNotEmpty()) {
            Surface(
                color = StatusRed.copy(alpha = 0.06f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Weak Words (${weakWords.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = StatusRed
                    )
                    Text(
                        weakWords.take(10).joinToString(", ") + if (weakWords.size > 10) "..." else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandText
                    )
                    Text(
                        "Ye words agle quiz me automatically wapas aayenge jab tak sahi na hon.",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrandMuted
                    )
                    Button(
                        onClick = { onRetryWeakWords(weakWords) },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusRed, contentColor = BrandWhite),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("retry_weak_words_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Retry weak words", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry Wrong Words")
                    }
                }
            }
        }

        // Published Vocab Quizzes (Admin JSON quizzes)
        SectionHeaderRow("Vocab Quizzes (${quizzes.size})")
        if (quizzes.isNotEmpty()) {
            quizzes.forEach { quiz ->
                LavenderCard(contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(quiz.title, style = MaterialTheme.typography.titleSmall, color = BrandText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${quiz.questions.size} Q · ${quiz.durationMinutes} min · +${quiz.positiveMarks} / -${quiz.negativeMarks}",
                                style = MaterialTheme.typography.bodySmall,
                                color = BrandMuted
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onStartQuiz(quiz) },
                            colors = ButtonDefaults.buttonColors(containerColor = VioletDeep, contentColor = BrandWhite),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("start_vocab_quiz_${quiz.id}")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Start quiz", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Start")
                        }
                    }
                }
            }
        }

        // Auto Quiz Fallback button
        OutlinedButton(
            onClick = { onStartAutoQuiz(dateWords.ifEmpty { words }) },
            enabled = words.size >= 4,
            shape = RoundedCornerShape(13.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("start_auto_vocab_quiz_button")
        ) {
            Text(
                if (words.size >= 4) "Practice Auto Quiz (Published Words)"
                else "Auto Quiz ke liye kam se kam 4 words chahiye",
                color = VioletDeep
            )
        }

        // Score History
        if (attempts.isNotEmpty()) {
            SectionHeaderRow("Quiz Score History (${attempts.size})")
            attempts.take(6).forEach { att ->
                LavenderCard(contentPadding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.History, contentDescription = "Attempt", tint = VioletAccent, modifier = Modifier.size(20.dp))
                            Column {
                                Text(att.quizTitle, style = MaterialTheme.typography.titleSmall, color = BrandText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${formatDateIn(att.submittedAtMillis)} · Acc ${"%.0f".format(att.accuracyPercent)}% · ${att.correctCount}✓ ${att.incorrectCount}✗",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrandMuted
                                )
                            }
                        }
                        Text(
                            "${"%.1f".format(att.score)}/${"%.0f".format(att.totalMarks)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = VioletDeep
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}
