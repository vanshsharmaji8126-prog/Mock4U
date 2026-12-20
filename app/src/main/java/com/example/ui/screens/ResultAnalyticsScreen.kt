package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun ResultAnalyticsScreen(
    result: ActiveResult,
    onBackHome: () -> Unit
) {
    BackHandler(onBack = onBackHome)
    val attempt = result.attempt
    val mock = result.mock
    val cmp = result.comparison
    val isHindi = attempt.language == LanguagePreference.HINDI.key
    val n = mock.questions.size.coerceAtLeast(1)
    val cutoff = mock.cutoffMarks
    val nearMargin = mock.nearMargin
    val cutoffStatus: CutoffStatus? = when {
        cutoff == null -> null
        attempt.score >= cutoff -> CutoffStatus.CLEAR
        attempt.score >= cutoff - nearMargin -> CutoffStatus.NEAR
        else -> CutoffStatus.BELOW
    }

    val subjectRows = remember(attempt) {
        attempt.subjectStats.entries.map { (k, v) ->
            Triple(k, v, v.correct * mock.positiveMarks - v.wrong * mock.negativeMarks)
        }
    }
    val weakSubjects = remember(subjectRows) { subjectRows.filter { it.second.accuracyPercent < 60.0 }.sortedBy { it.second.accuracyPercent } }
    val worstTopic = remember(attempt) { attempt.topicStats.entries.filter { it.value.wrong > 0 }.maxByOrNull { it.value.wrong } }
    val slowestSubj = remember(subjectRows) { subjectRows.maxByOrNull { it.second.avgTimeSeconds } }
    val totalTrackedTime = remember(subjectRows) { subjectRows.sumOf { it.second.timeSeconds }.coerceAtLeast(1) }

    val badQs = remember(result) {
        mock.questions.mapIndexedNotNull { i, q ->
            val a = attempt.responses[q.id]
            if (a != null && a != q.correctOptionIndex) q to i else null
        }
    }
    val okQs = remember(result) {
        mock.questions.mapIndexedNotNull { i, q ->
            val a = attempt.responses[q.id]
            if (a != null && a == q.correctOptionIndex) q to i else null
        }
    }
    val skipQs = remember(result) {
        mock.questions.mapIndexedNotNull { i, q ->
            if (attempt.responses[q.id] == null) q to i else null
        }
    }

    val mins = max(1.0, attempt.timeSpentSeconds / 60.0)
    val attPct = (attempt.attemptedCount.toDouble() / n) * 100.0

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
                val (pillBg, pillText) = when (cutoffStatus) {
                    CutoffStatus.CLEAR -> StatusGreen to "Cutoff Clear"
                    CutoffStatus.NEAR -> StatusAmber to "Near Cutoff"
                    CutoffStatus.BELOW -> StatusRed to "Below Cutoff"
                    null -> BrandWhite.copy(alpha = 0.2f) to "Cutoff not set by admin"
                }
                StatusPill(
                    text = pillText,
                    containerColor = pillBg,
                    contentColor = BrandWhite,
                    borderColor = Color.Transparent
                )
                Spacer(Modifier.height(10.dp))
                Text(attempt.mockTitle, style = MaterialTheme.typography.titleLarge, color = BrandWhite)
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
                if (cutoff != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Cutoff $cutoff" + if (nearMargin > 0.0) " · Near range $nearMargin" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = HeroTextMuted
                    )
                }
            }
        }

        // Founder Motivational Card
        if (cutoffStatus != null) {
            val leftBorder = when (cutoffStatus) {
                CutoffStatus.CLEAR -> StatusGreenBright
                CutoffStatus.NEAR -> StatusAmber
                CutoffStatus.BELOW -> StatusRed
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = BrandWhite,
                border = BorderStroke(1.dp, BrandBorder)
            ) {
                Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                    Box(modifier = Modifier.width(6.dp).fillMaxHeight().background(leftBorder))
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_devi_small),
                            contentDescription = "Maa Saraswati",
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(2.dp, VioletBright, RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("MESSAGE FROM FOUNDER", style = MaterialTheme.typography.labelSmall, color = VioletAccent)
                            Spacer(Modifier.height(4.dp))
                            Text("“${cutoffStatus.message}”", style = MaterialTheme.typography.bodySmall, color = BrandTextBody)
                            Spacer(Modifier.height(4.dp))
                            Text("— Founder, Mock4U", style = MaterialTheme.typography.labelMedium, color = BrandText)
                        }
                    }
                }
            }
        }

        // 9-Stat Grid (3x3)
        val stats9 = listOf(
            Triple("Total Marks", "%.2f".format(attempt.totalMarks), BrandText),
            Triple("Obtained", "%.2f".format(attempt.score), BrandText),
            Triple("Correct", "${attempt.correctCount}", StatusGreen),
            Triple("Wrong", "${attempt.incorrectCount}", StatusRed),
            Triple("Unattempted", "${attempt.unattemptedCount}", BrandText),
            Triple("Total Qs", "${mock.questions.size}", BrandText),
            Triple("Accuracy", "%.1f%%".format(attempt.accuracyPercent), BrandText),
            Triple("Attempt %", "%.1f%%".format(attPct), BrandText),
            Triple("Time Taken", formatTimerMmSs(attempt.timeSpentSeconds), BrandText)
        )
        stats9.chunked(3).forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { (label, value, color) ->
                    StatTile(label = label, value = value, valueColor = color, modifier = Modifier.weight(1f))
                }
            }
        }

        // Accuracy & Percentile Gauges + Rank Box
        SectionHeaderRow("🎯 Accuracy & percentile")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularGaugeCard(
                percent = attempt.accuracyPercent,
                color = StatusGreen,
                label = "Accuracy",
                sub = "${attempt.correctCount}/${attempt.attemptedCount} att.",
                modifier = Modifier.weight(1f)
            )
            if (cmp != null) {
                CircularGaugeCard(
                    percent = cmp.percentile,
                    color = StatusAmber,
                    label = "Percentile",
                    sub = "${cmp.totalStudents} students",
                    modifier = Modifier.weight(1f)
                )
            } else {
                LavenderCard(modifier = Modifier.weight(1f), contentPadding = 12.dp) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp)
                    ) {
                        Text("Percentile", style = MaterialTheme.typography.titleSmall, color = BrandText)
                        Spacer(Modifier.height(6.dp))
                        Text("Waiting for data", style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                    }
                }
            }
            LavenderCard(modifier = Modifier.weight(1f), contentPadding = 12.dp) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)
                ) {
                    Text("Rank", style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (cmp != null) "#${cmp.rank}" else "—",
                        style = MaterialTheme.typography.displayMedium,
                        color = RankGold
                    )
                    Text(
                        text = if (cmp != null) "of ${cmp.totalStudents}" else "Pending",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandMuted
                    )
                }
            }
        }

        // Smart Insights 6-tile grid
        SectionHeaderRow("💡 Smart insights")
        val insights = listOf(
            Triple("⚡", "Speed", "%.1f Q/min".format(attempt.attemptedCount / mins)),
            Triple("⏱", "Avg / question", "${(attempt.timeSpentSeconds.toDouble() / n).roundToInt()} sec"),
            Triple("✂", "Lost to negatives", "%.2f".format(attempt.incorrectCount * mock.negativeMarks)),
            Triple("🎯", "Top % of students", if (cmp != null) "%.1f%%".format(max(1.0, 100.0 - cmp.percentile)) else "—"),
            Triple("📊", "Class average", if (cmp != null) "%.2f".format(cmp.averageScore) else "—"),
            Triple("🏆", "Topper score", if (cmp != null) "%.2f".format(cmp.topperScore) else "—")
        )
        insights.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { (ico, lbl, statValue) ->
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = BrandPanelSoft
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(ico, fontSize = 18.sp)
                            Text(lbl, style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                            Spacer(Modifier.height(2.dp))
                            Text(statValue, style = MaterialTheme.typography.titleMedium, color = VioletAccent)
                        }
                    }
                }
            }
        }

        // Performance Charts
        SectionHeaderRow("📊 Performance charts")
        LavenderCard {
            Text("Question split", style = MaterialTheme.typography.titleMedium, color = BrandText)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DonutChart(
                    parts = listOf(
                        attempt.correctCount to StatusGreen,
                        attempt.incorrectCount to StatusRed,
                        attempt.unattemptedCount to BrandPanelSoft
                    ),
                    centerText = "${mock.questions.size}"
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LegendRow(StatusGreen, "Correct ${attempt.correctCount}")
                    LegendRow(StatusRed, "Wrong ${attempt.incorrectCount}")
                    LegendRow(BrandBorder, "Unattempted ${attempt.unattemptedCount}")
                }
            }
        }

        LavenderCard {
            Text("Marks overview", style = MaterialTheme.typography.titleMedium, color = BrandText)
            Spacer(Modifier.height(8.dp))
            MetricBar("Obtained", if (attempt.totalMarks > 0) (attempt.score / attempt.totalMarks) * 100.0 else 0.0, "%.2f".format(attempt.score), StatusPurple)
            MetricBar("Maximum", 100.0, "%.2f".format(attempt.totalMarks), BrandBorder)
            if (cutoff != null) {
                MetricBar("Cutoff", if (attempt.totalMarks > 0) (cutoff / attempt.totalMarks) * 100.0 else 0.0, "$cutoff", StatusAmber)
            }
        }

        if (subjectRows.isNotEmpty()) {
            LavenderCard {
                Text("Subject-wise performance", style = MaterialTheme.typography.titleMedium, color = BrandText)
                Spacer(Modifier.height(8.dp))
                subjectRows.forEach { (name, st, marks) ->
                    MetricBar(name, st.accuracyPercent, "%.2f marks · %.0f%%".format(marks, st.accuracyPercent), HeroBlue)
                }
            }
            LavenderCard {
                Text("Time analysis", style = MaterialTheme.typography.titleMedium, color = BrandText)
                Spacer(Modifier.height(8.dp))
                subjectRows.forEach { (name, st, _) ->
                    val pct = (st.timeSeconds.toDouble() / totalTrackedTime) * 100.0
                    MetricBar(name, pct, "${formatTimerMmSs(st.timeSeconds)} · ${st.avgTimeSeconds.roundToInt()}s/q", StatusPurple)
                }
            }
        }

        // Where to improve
        LavenderCard {
            Text("📌 Where to improve", style = MaterialTheme.typography.titleMedium, color = BrandText)
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (weakSubjects.isNotEmpty()) {
                    "Weak subjects (below 60%): ${weakSubjects.joinToString { it.first }}. Practice these more."
                } else "No subject is below 60% accuracy.",
                style = MaterialTheme.typography.bodyMedium,
                color = BrandTextBody
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (worstTopic != null) {
                    "Most mistakes in topic: ${worstTopic.key} (${worstTopic.value.wrong} wrong)."
                } else "No wrong answers in any topic.",
                style = MaterialTheme.typography.bodyMedium,
                color = BrandTextBody
            )
            if (slowestSubj != null && slowestSubj.second.timeSeconds > 0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Most time per question went to ${slowestSubj.first} (~${slowestSubj.second.avgTimeSeconds.roundToInt()} sec each).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrandTextBody
                )
            }
        }

        // Collapsible Question Analysis
        SectionHeaderRow("🔍 Question analysis")
        CollapsibleQuestionGroup("Incorrect questions", StatusRed, badQs, attempt, isHindi, defaultOpen = true)
        CollapsibleQuestionGroup("Correct questions", StatusGreen, okQs, attempt, isHindi, defaultOpen = false)
        CollapsibleQuestionGroup("Unattempted questions", BrandMuted, skipQs, attempt, isHindi, defaultOpen = false)

        Spacer(Modifier.height(6.dp))
        GradientPrimaryButton(
            text = "Back to overview",
            onClick = onBackHome,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun CircularGaugeCard(
    percent: Double,
    color: Color,
    label: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    val clamped = percent.coerceIn(0.0, 100.0)
    LavenderCard(modifier = modifier, contentPadding = 10.dp) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Butt)
                    drawArc(color = BrandBorder, startAngle = 0f, sweepAngle = 360f, useCenter = false, style = stroke)
                    drawArc(color = color, startAngle = -90f, sweepAngle = (360f * (clamped / 100.0)).toFloat(), useCenter = false, style = stroke)
                }
                Text(
                    text = if (clamped % 1.0 == 0.0) "${clamped.toInt()}%" else "%.1f%%".format(clamped),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = BrandText
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, color = BrandText)
            Text(sub, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp), color = BrandMuted)
        }
    }
}

@Composable
private fun DonutChart(parts: List<Pair<Int, Color>>, centerText: String) {
    val total = parts.sumOf { it.first }.coerceAtLeast(1)
    Box(modifier = Modifier.size(124.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Butt)
            val inset = stroke.width / 2
            val arcSize = Size(size.width - stroke.width, size.height - stroke.width)
            var start = -90f
            parts.forEach { (value, color) ->
                val sweep = (value.toFloat() / total) * 360f
                if (sweep > 0f) {
                    drawArc(
                        color = color,
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = stroke
                    )
                    start += sweep
                }
            }
        }
        Text(centerText, style = MaterialTheme.typography.headlineMedium, color = BrandText)
    }
}

@Composable
private fun LegendRow(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(color))
        Text(text, style = MaterialTheme.typography.bodySmall, color = BrandText)
    }
}

@Composable
private fun MetricBar(label: String, pct: Double, rightText: String, color: Color) {
    val clamped = min(100.0, max(0.0, pct)).toFloat() / 100f
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = BrandText)
            Text(rightText, style = MaterialTheme.typography.bodySmall, color = BrandMuted)
        }
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(BrandPanelSoft)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(9.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun CollapsibleQuestionGroup(
    title: String,
    accent: Color,
    items: List<Pair<Question, Int>>,
    attempt: MockAttempt,
    isHindi: Boolean,
    defaultOpen: Boolean
) {
    var expanded by remember { mutableStateOf(defaultOpen) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            shape = RoundedCornerShape(12.dp),
            color = BrandPanel,
            border = BorderStroke(1.dp, BrandBorder)
        ) {
            Row(modifier = Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.width(5.dp).fillMaxHeight().background(accent))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = BrandText)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill("${items.size}")
                        Icon(
                            if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (expanded) "Collapse" else "Expand",
                            tint = BrandMuted
                        )
                    }
                }
            }
        }
        if (expanded) {
            if (items.isEmpty()) {
                EmptyDashedCard("None", emoji = "✨")
            } else {
                items.forEach { (q, idx) ->
                    val ans = attempt.responses[q.id]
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
                    val expl = if (isHindi) q.explanationHi.ifBlank { q.explanationEn } else q.explanationEn.ifBlank { q.explanationHi }
                    val spentSec = attempt.questionTimes[q.id] ?: 0
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = BrandPanel,
                        border = BorderStroke(1.dp, BrandBorder)
                    ) {
                        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                            Box(modifier = Modifier.width(5.dp).fillMaxHeight().background(accent))
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StatusPill("Q${idx + 1} · ${q.subject.ifBlank { "General" }}")
                                    if (spentSec > 0) StatusPill("⏱ ${spentSec}s")
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(qText, style = MaterialTheme.typography.titleSmall, color = BrandText)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Your answer: ${if (ans != null) opts.getOrElse(ans) { "—" } else "Not attempted"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (ans == q.correctOptionIndex) StatusGreen else StatusRed
                                )
                                Text(
                                    "Correct answer: ${opts.getOrElse(q.correctOptionIndex) { "—" }}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = StatusGreen
                                )
                                if (expl.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(expl, style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
