package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlin.math.roundToInt

private data class HomeTileData(
    val tab: AppTab,
    val emoji: String,
    val title: String,
    val subtitle: String
)

private val homeTiles = listOf(
    HomeTileData(AppTab.NOTES, "📚", "Study Notes", "Subject-wise notes and resources"),
    HomeTileData(AppTab.MOCKS, "📝", "Mock Tests", "Practice and analyze your score"),
    HomeTileData(AppTab.VOCAB, "🔤", "Vocab Booster", "Learn words and take quizzes"),
    HomeTileData(AppTab.MAGAZINES, "📰", "Current Affairs", "Monthly PDFs and updates"),
    HomeTileData(AppTab.NOTICES, "📢", "Notices", "Exam alerts and announcements"),
    HomeTileData(AppTab.LINKS, "🔗", "Important Links", "Official websites and useful links")
)

@Composable
fun HomeDashboardScreen(
    profile: UserProfile?,
    mocks: List<MockTest>,
    notes: List<StudyNote>,
    notices: List<ExamNotice>,
    attempts: List<MockAttempt>,
    onNavigateTab: (AppTab) -> Unit,
    onStartMock: (String) -> Unit,
    onOpenNote: (StudyNote) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val firstName = profile?.fullName?.substringBefore(" ").orEmpty().ifBlank { "Student" }
    val avgAccuracy = if (attempts.isNotEmpty()) {
        attempts.map { it.accuracyPercent }.average().roundToInt()
    } else 0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Welcome Hero Banner
        item {
            VioletGradientBox(
                startColor = VioletDeep,
                endColor = HeroBlue,
                cornerRadius = 22.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "YOUR PREPARATION SPACE",
                        style = MaterialTheme.typography.labelSmall,
                        color = HeroTextMuted,
                        letterSpacing = 1.4.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "👋 Welcome back, $firstName!",
                        style = MaterialTheme.typography.headlineMedium,
                        color = BrandWhite
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Choose a section to continue your preparation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HeroTextMuted
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { onNavigateTab(AppTab.MOCKS) },
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandWhite, contentColor = VioletDeep),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("hero_start_mock_button")
                    ) {
                        Text("▶️ Start a Mock Test", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 6-Tile Home Grid (2 columns on compact)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                homeTiles.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { tile ->
                            HomeSectionTile(
                                tile = tile,
                                onClick = { onNavigateTab(tile.tab) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 4 KPI Stats
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Available mocks", "${mocks.size}", modifier = Modifier.weight(1f))
                    StatTile("Tests completed", "${attempts.size}", modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Average accuracy", "$avgAccuracy%", modifier = Modifier.weight(1f))
                    StatTile("Study resources", "${notes.size}", modifier = Modifier.weight(1f))
                }
            }
        }

        // Recent Study Notes
        item {
            SectionHeaderRow(
                title = "📚 Recent Study Notes",
                actionText = "View All",
                onActionClick = { onNavigateTab(AppTab.NOTES) }
            )
        }
        if (notes.isEmpty()) {
            item { EmptyDashedCard("No study notes have been published yet.", emoji = "📚") }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    notes.take(3).forEach { note ->
                        LavenderCard(onClick = { onOpenNote(note) }) {
                            ExamLogoPill(
                                category = note.examCategory,
                                examName = note.examName.ifBlank { note.title },
                                label = "${note.examCategory} · ${note.subject}"
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(note.title, style = MaterialTheme.typography.titleMedium, color = BrandText)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                note.summary.ifBlank { "Study material and revision notes." },
                                style = MaterialTheme.typography.bodySmall,
                                color = BrandMuted,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }

        // Recommended Practice Mock Tests
        item {
            SectionHeaderRow(
                title = "🏋️ Recommended practice",
                actionText = "View All",
                onActionClick = { onNavigateTab(AppTab.MOCKS) }
            )
        }
        if (mocks.isEmpty()) {
            item { EmptyDashedCard("No mock tests available yet. Check back soon.", emoji = "📭") }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    mocks.take(3).forEach { mock ->
                        LavenderCard(onClick = { onStartMock(mock.id) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ExamLogoPill(mock.examCategory, mock.examName.ifBlank { mock.title })
                                Text("${mock.questions.size} Q · ${mock.durationMinutes} min", style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(mock.title, style = MaterialTheme.typography.titleMedium, color = BrandText)
                        }
                    }
                }
            }
        }

        // Latest Exam Notices
        item {
            SectionHeaderRow(
                title = "🔔 Latest Updates",
                actionText = "View All",
                onActionClick = { onNavigateTab(AppTab.NOTICES) }
            )
        }
        if (notices.isEmpty()) {
            item { EmptyDashedCard("No notices right now.", emoji = "📢") }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    notices.take(3).forEach { notice ->
                        LavenderCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    if (notice.lastDate.isNotBlank()) "Last date: ${parseDateStringToDisplay(notice.lastDate)}"
                                    else "Notice"
                                )
                                Text(formatDateIn(notice.createdAtMillis), style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(notice.title, style = MaterialTheme.typography.titleSmall, color = BrandText)
                            if (notice.desc.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(notice.desc, style = MaterialTheme.typography.bodySmall, color = BrandMuted, maxLines = 2)
                            }
                            if (isSafeHttpUrl(notice.link)) {
                                Spacer(Modifier.height(8.dp))
                                TextButton(
                                    onClick = { onOpenUrl(notice.link) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Apply / Open link ↗", color = VioletDeep, fontWeight = FontWeight.Bold)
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
private fun HomeSectionTile(
    tile: HomeTileData,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 148.dp)
            .clickable(onClick = onClick)
            .testTag("home_tile_${tile.tab.name.lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        color = BrandPanel,
        border = BorderStroke(1.dp, BrandBorder),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(VioletDeep, VioletBright))),
                contentAlignment = Alignment.Center
            ) {
                Text(tile.emoji, fontSize = 21.sp)
            }
            Text(
                text = tile.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = BrandText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = tile.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = BrandMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "Open section →",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                color = VioletAccent
            )
        }
    }
}
