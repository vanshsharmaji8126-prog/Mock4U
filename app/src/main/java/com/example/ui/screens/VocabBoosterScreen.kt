package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VocabWord
import com.example.ui.components.EmptyDashedCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LavenderCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.*

@Composable
fun VocabBoosterScreen(
    words: List<VocabWord>,
    currentIndex: Int,
    quizActive: Boolean,
    quizQuestion: Int,
    quizAnswers: Map<Int, Int>,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSelectQuizAnswer: (Int) -> Unit,
    onQuizPrev: () -> Unit,
    onQuizNext: () -> Unit,
    onRestart: () -> Unit,
    onRetryQuiz: () -> Unit
) {
    val lessonWords = remember(words) { words.take(10) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (lessonWords.isEmpty()) {
            EmptyDashedCard(
                message = "Vocabulary lessons will appear here once published by the Admin.",
                emoji = "🔤"
            )
            return
        }

        if (quizActive) {
            if (quizQuestion >= lessonWords.size) {
                val score = lessonWords.indices.count { i -> quizAnswers[i] == i }
                LavenderCard(modifier = Modifier.widthIn(max = 560.dp), contentPadding = 24.dp) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StatusPill("QUIZ ANALYSIS")
                        Spacer(Modifier.height(14.dp))
                        Text("🏆", fontSize = 56.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("$score / ${lessonWords.size}", style = MaterialTheme.typography.displayLarge, color = VioletDeep)
                        Spacer(Modifier.height(4.dp))
                        Text("🔤 Your Vocabulary Score", style = MaterialTheme.typography.titleLarge, color = BrandText)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (score == lessonWords.size) "Excellent work!" else "Review the meanings and try again to improve your score.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BrandMuted,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(20.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = onRestart,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(13.dp)
                            ) { Text("Review Words", color = VioletDeep) }
                            GradientPrimaryButton(
                                text = "Retry Quiz",
                                onClick = onRetryQuiz,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            } else {
                val w = lessonWords[quizQuestion]
                val options = remember(lessonWords, quizQuestion) {
                    val others = lessonWords.mapIndexed { idx, item -> idx to item.meaning }
                        .filter { it.first != quizQuestion }
                        .take(3)
                    (listOf(quizQuestion to w.meaning) + others).sortedBy { it.first }
                }
                val chosen = quizAnswers[quizQuestion]
                LavenderCard(modifier = Modifier.widthIn(max = 560.dp), contentPadding = 20.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatusPill("QUIZ ${quizQuestion + 1} OF ${lessonWords.size}")
                        Text("Choose meaning", style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                    }
                    Spacer(Modifier.height(14.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text("📝", fontSize = 48.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(w.word, style = MaterialTheme.typography.displayMedium, color = VioletDeep, textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(18.dp))
                    options.forEach { (idx, meaning) ->
                        val selected = chosen == idx
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .clickable { onSelectQuizAnswer(idx) }
                                .testTag("vocab_option_$idx"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) BrandPanelSoft else BrandWhite,
                            border = BorderStroke(1.5.dp, if (selected) VioletBright else BrandBorder)
                        ) {
                            Text(
                                text = meaning,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
                                color = BrandText,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onQuizPrev,
                            enabled = quizQuestion > 0,
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(13.dp)
                        ) { Text("Previous") }
                        GradientPrimaryButton(
                            text = if (quizQuestion == lessonWords.lastIndex) "View Analysis" else "Next Question →",
                            enabled = chosen != null,
                            onClick = onQuizNext,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            val safeIdx = currentIndex.coerceIn(0, lessonWords.lastIndex)
            val w = lessonWords[safeIdx]
            val atLast = safeIdx == lessonWords.lastIndex
            LavenderCard(modifier = Modifier.widthIn(max = 560.dp), contentPadding = 24.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatusPill("WORD ${safeIdx + 1} OF ${lessonWords.size}")
                    Text("Vocab Booster", style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                }
                Spacer(Modifier.height(20.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(w.emoji.ifBlank { "📘" }, fontSize = 60.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(w.word, style = MaterialTheme.typography.displayMedium, color = VioletDeep, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Text(w.meaning, style = MaterialTheme.typography.titleMedium, color = BrandText, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Text("“${w.example}”", style = MaterialTheme.typography.bodyMedium, color = BrandMuted, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(24.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onPrev,
                        enabled = safeIdx > 0,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(13.dp)
                    ) { Text("Previous") }
                    GradientPrimaryButton(
                        text = when {
                            !atLast -> "Next Word →"
                            words.size >= 10 -> "Start Quiz"
                            else -> "10 Words Required"
                        },
                        enabled = !atLast || words.size >= 10,
                        onClick = onNext,
                        modifier = Modifier.weight(1f).testTag("vocab_next_button")
                    )
                }
            }
        }
    }
}
