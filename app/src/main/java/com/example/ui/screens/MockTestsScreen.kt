package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun MockTestsScreen(
    mocks: List<MockTest>,
    onStartMock: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf("ALL") }
    val categories = remember(mocks) {
        listOf("ALL") + (ExamCategory.entries.map { it.key } + mocks.map { it.examCategory.uppercase() }).distinct()
    }
    val filtered = remember(mocks, selectedCategory) {
        if (selectedCategory == "ALL") mocks
        else mocks.filter { it.examCategory.equals(selectedCategory, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(if (cat == "ALL") "All" else cat) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyDashedCard(
                    message = "No mock tests are available yet. Check back soon.",
                    emoji = "📭"
                )
            }
        } else {
            items(filtered, key = { it.id }) { mock ->
                MockTestCard(
                    mock = mock,
                    onStart = { onStartMock(mock.id) },
                    onShare = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "${mock.title} (${mock.examCategory}) on Mock4U — ${mock.questions.size} Questions, ${mock.durationMinutes} min!"
                            )
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share Mock Test"))
                    }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun MockTestCard(
    mock: MockTest,
    onStart: () -> Unit,
    onShare: () -> Unit
) {
    LavenderCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExamLogoPill(
                category = mock.examCategory,
                examName = mock.examName.ifBlank { mock.title },
                label = mock.examCategory.ifBlank { "EXAM" }
            )
            Text(
                text = "${mock.questions.size} Questions",
                style = MaterialTheme.typography.bodySmall,
                color = BrandMuted
            )
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = mock.title,
            style = MaterialTheme.typography.titleMedium,
            color = BrandText
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = mock.instructions.ifBlank { "Practice under exam-like conditions and review your performance." },
            style = MaterialTheme.typography.bodySmall,
            color = BrandMuted,
            maxLines = 2
        )

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusPill("⏱️ ${mock.durationMinutes} min")
            StatusPill("+${mock.positiveMarks} / −${mock.negativeMarks}")
            if (mock.cutoffMarks != null) {
                StatusPill("Cutoff ${mock.cutoffMarks}", containerColor = StatusAmberSoft, contentColor = StatusAmberDark, borderColor = StatusAmberBorder)
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GradientPrimaryButton(
                text = "▶️ Start mock test",
                onClick = onStart,
                modifier = Modifier
                    .weight(1f)
                    .testTag("start_mock_button_${mock.id}")
            )
            OutlinedButton(
                onClick = onShare,
                modifier = Modifier.heightIn(min = 48.dp),
                border = BorderStroke(1.dp, BrandBorder),
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = BrandPanelSoft, contentColor = VioletDeep)
            ) {
                Icon(Icons.Default.Share, contentDescription = "Share mock test", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun PreTestInstructionsScreen(
    mock: MockTest,
    config: PreTestConfig,
    onPatternChange: (ExamPattern) -> Unit,
    onLanguageChange: (LanguagePreference) -> Unit,
    onToggleAgree: () -> Unit,
    onBack: () -> Unit,
    onStart: () -> Unit
) {
    BackHandler(onBack = onBack)
    val p = mock.positiveMarks
    val n = mock.negativeMarks
    val instructions = remember(mock.id, config.pattern) {
        listOf(
            "Total duration is ${mock.durationMinutes} minutes. The timer counts down and the test auto-submits at 00:00.",
            "Each correct answer gives +$p marks. Each wrong answer deducts $n marks. Unattempted questions carry no marks.",
            "Save & Next saves your answer. Mark for Review keeps the question flagged for later.",
            "You can switch between Hindi and English at any time during the test.",
            "Do not close the app while the timer is running. Press Submit only when you are fully done.",
            config.pattern.instructionNote
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandWhite)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VioletGradientBox(modifier = Modifier.size(46.dp), cornerRadius = 14.dp) {
                Text("M4", color = BrandWhite, fontWeight = FontWeight.ExtraBold, modifier = Modifier.align(Alignment.Center))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(mock.title, style = MaterialTheme.typography.titleLarge, color = BrandText)
                Text("${mock.examCategory} · Read the instructions carefully", style = MaterialTheme.typography.bodySmall, color = BrandMuted)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Duration", "${mock.durationMinutes} min", modifier = Modifier.weight(1f))
            StatTile("Questions", "${mock.questions.size}", modifier = Modifier.weight(1f))
            StatTile("Marking", "+$p/−$n", modifier = Modifier.weight(1f))
        }

        LavenderCard {
            Text("📋 General Instructions", style = MaterialTheme.typography.titleMedium, color = BrandText)
            Spacer(Modifier.height(10.dp))
            instructions.forEachIndexed { idx, line ->
                Text(
                    text = "${idx + 1}. $line",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrandTextBody,
                    modifier = Modifier.padding(vertical = 3.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusPill("Not Visited", PaletteNotVisited, BrandText, BrandBorder)
                StatusPill("Not Answered", PaletteNotAnswered, BrandWhite, PaletteNotAnswered)
                StatusPill("Answered", PaletteAnswered, BrandWhite, PaletteAnswered)
                StatusPill("Marked for Review", PaletteMarked, BrandWhite, PaletteMarked)
            }
        }

        LavenderCard {
            Text("🖥️ Choose exam pattern", style = MaterialTheme.typography.titleMedium, color = BrandText)
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExamPattern.entries.forEach { pat ->
                    val topColor = when (pat) {
                        ExamPattern.TCS -> TcsHeaderBg
                        ExamPattern.NTA -> NtaAccentBlue
                        ExamPattern.EDU -> EduAccentGreen
                    }
                    val selected = config.pattern == pat
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPatternChange(pat) }
                            .testTag("pattern_card_${pat.key}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) BrandPanelSoft else BrandWhite,
                        border = BorderStroke(2.dp, if (selected) VioletBright else BrandBorder)
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .background(topColor)
                            )
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(pat.title, style = MaterialTheme.typography.titleSmall, color = BrandText)
                                Spacer(Modifier.height(2.dp))
                                Text(pat.subtitle, style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                            }
                        }
                    }
                }
            }
        }

        LavenderCard {
            Text("Language", style = MaterialTheme.typography.titleMedium, color = BrandText)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(LanguagePreference.HINDI, LanguagePreference.ENGLISH).forEach { lang ->
                    FilterChip(
                        selected = config.language == lang,
                        onClick = { onLanguageChange(lang) },
                        label = { Text(lang.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        // Yellow Bilingual Consent Banner
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleAgree)
                .testTag("pre_test_consent_banner"),
            shape = RoundedCornerShape(14.dp),
            color = StatusAmberSoft,
            border = BorderStroke(1.dp, StatusAmberBorder)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Checkbox(
                    checked = config.agreed,
                    onCheckedChange = { onToggleAgree() },
                    colors = CheckboxDefaults.colors(checkedColor = StatusAmberDark)
                )
                Text(
                    text = "I have read and understood all the instructions and agree to follow them. / मैंने सभी निर्देश पढ़ लिए हैं और मैं उनसे सहमत हूँ।",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = StatusAmberDark
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(13.dp),
                border = BorderStroke(1.dp, BrandBorder)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Back", color = VioletDeep)
            }
            GradientPrimaryButton(
                text = "Start test →",
                onClick = onStart,
                modifier = Modifier
                    .weight(1f)
                    .testTag("pre_test_start_button")
            )
        }

        Spacer(Modifier.height(18.dp))
    }
}
