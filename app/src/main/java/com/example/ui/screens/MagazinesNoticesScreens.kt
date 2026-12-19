package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.EmptyDashedCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LavenderCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.*

@Composable
fun MagazinesScreen(
    magazines: List<Magazine>,
    isAdmin: Boolean,
    onOpenDbbyteFile: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onDeleteMagazine: (Magazine) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (magazines.isEmpty()) {
            item { EmptyDashedCard("No magazines uploaded yet.", emoji = "📰") }
        } else {
            items(magazines, key = { it.id }) { mag ->
                LavenderCard {
                    StatusPill(mag.month.ifBlank { "Edition" })
                    Spacer(Modifier.height(8.dp))
                    Text(mag.title, style = MaterialTheme.typography.titleMedium, color = BrandText)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when {
                            mag.dbbyteKey.isNotBlank() -> GradientPrimaryButton(
                                text = "Read / Download ↗",
                                onClick = { onOpenDbbyteFile(mag.dbbyteKey) }
                            )
                            isSafeHttpUrl(mag.fileUrl) -> GradientPrimaryButton(
                                text = "Read / Download ↗",
                                onClick = { onOpenUrl(mag.fileUrl) }
                            )
                            else -> Spacer(Modifier.width(1.dp))
                        }
                        if (isAdmin) {
                            IconButton(onClick = { onDeleteMagazine(mag) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete magazine", tint = StatusRed)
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
fun NoticesScreen(
    notices: List<ExamNotice>,
    onlyWithLinks: Boolean,
    isAdmin: Boolean,
    onOpenUrl: (String) -> Unit,
    onDeleteNotice: (String) -> Unit
) {
    val displayed = if (onlyWithLinks) notices.filter { isSafeHttpUrl(it.link) } else notices
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (displayed.isEmpty()) {
            item {
                EmptyDashedCard(
                    message = if (onlyWithLinks) "No important links have been published yet." else "No notices right now.",
                    emoji = if (onlyWithLinks) "🔗" else "📢"
                )
            }
        } else {
            items(displayed, key = { it.id }) { notice ->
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
                    Text(notice.title, style = MaterialTheme.typography.titleMedium, color = BrandText)
                    if (notice.desc.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(notice.desc, style = MaterialTheme.typography.bodyMedium, color = BrandMuted)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSafeHttpUrl(notice.link)) {
                            GradientPrimaryButton(
                                text = "Apply / Open link ↗",
                                onClick = { onOpenUrl(notice.link) }
                            )
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }
                        if (isAdmin) {
                            IconButton(onClick = { onDeleteNotice(notice.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete notice", tint = StatusRed)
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
fun NotificationsScreen(
    notifications: List<AppNotification>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (notifications.isEmpty()) {
            item { EmptyDashedCard("No updates yet.", emoji = "🔔") }
        } else {
            items(notifications, key = { it.id }) { item ->
                LavenderCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(item.category)
                        Text(formatDateIn(item.createdAtMillis), style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = BrandText)
                    Spacer(Modifier.height(4.dp))
                    Text(item.message, style = MaterialTheme.typography.bodyMedium, color = BrandMuted)
                    if (item.endAtMillis != null) {
                        Spacer(Modifier.height(6.dp))
                        Text("Visible till ${formatDateIn(item.endAtMillis)}", style = MaterialTheme.typography.bodySmall, color = VioletAccent)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
