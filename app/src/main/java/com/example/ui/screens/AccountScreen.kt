package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun AccountScreen(
    profile: UserProfile?,
    isAdmin: Boolean,
    isBusy: Boolean,
    attempts: List<MockAttempt>,
    availableUpdate: AppUpdateInfo?,
    checkingUpdate: Boolean,
    updateStatusMessage: String?,
    onCheckForUpdate: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onSaveProfile: (name: String, phone: String, exam: ExamCategory, lang: LanguagePreference, city: String) -> Unit,
    onSignOut: () -> Unit
) {
    var name by remember(profile?.fullName) { mutableStateOf(profile?.fullName.orEmpty()) }
    var phone by remember(profile?.phone) { mutableStateOf(profile?.phone.orEmpty()) }
    var exam by remember(profile?.targetExam) { mutableStateOf(profile?.targetExam ?: ExamCategory.SSC) }
    var lang by remember(profile?.preferredLanguage) { mutableStateOf(profile?.preferredLanguage ?: LanguagePreference.BILINGUAL) }
    var city by remember(profile?.cityState) { mutableStateOf(profile?.cityState.orEmpty()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LavenderCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill(if (isAdmin) "👑 VERIFIED ADMIN" else "🎓 STUDENT PROFILE")
                        Spacer(Modifier.height(8.dp))
                        Text(profile?.fullName ?: "Your profile", style = MaterialTheme.typography.headlineMedium, color = BrandText)
                        Text(profile?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                    }
                    AvatarBadge(initial = profile?.fullName ?: "S", size = 56.dp)
                }

                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 120) name = it },
                    label = { Text("Full name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { if (it.length <= 20) phone = it },
                    label = { Text("Phone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text("Target exam", style = MaterialTheme.typography.titleSmall, color = BrandTextSecondary)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExamCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = exam == cat,
                            onClick = { exam = cat },
                            label = { Text(cat.key) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Preferred language", style = MaterialTheme.typography.titleSmall, color = BrandTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LanguagePreference.entries.forEach { lp ->
                        FilterChip(
                            selected = lang == lp,
                            onClick = { lang = lp },
                            label = { Text(lp.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = city,
                    onValueChange = { if (it.length <= 120) city = it },
                    label = { Text("City / State") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(14.dp))
                GradientPrimaryButton(
                    text = if (isBusy) "Saving..." else "Save profile",
                    enabled = !isBusy,
                    onClick = { onSaveProfile(name, phone, exam, lang, city) },
                    modifier = Modifier.fillMaxWidth().testTag("save_profile_button")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusRed)
                ) {
                    Text("🚪 Sign out")
                }
            }
        }

        item {
            LavenderCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("App updates", style = MaterialTheme.typography.titleMedium, color = BrandText)
                        Text(
                            text = "Installed: v${BuildConfig.VERSION_NAME} (Build #${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandMuted
                        )
                    }
                    if (availableUpdate != null) {
                        StatusPill("NEW #${availableUpdate.buildNumber}", StatusGreenSoft, StatusGreen, StatusGreen.copy(alpha = 0.25f))
                    }
                }
                if (!updateStatusMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = updateStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (availableUpdate != null) StatusGreen else BrandMuted
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCheckForUpdate,
                        enabled = !checkingUpdate,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("check_update_button")
                    ) {
                        Text(if (checkingUpdate) "Checking..." else "Check updates")
                    }
                    if (availableUpdate != null) {
                        Button(
                            onClick = { onOpenUrl(availableUpdate.downloadUrl) },
                            colors = ButtonDefaults.buttonColors(containerColor = VioletDeep, contentColor = BrandWhite),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("download_update_button")
                        ) {
                            Text("Update now")
                        }
                    }
                }
            }
        }

        item {
            LavenderCard {
                Text("Privacy & support", style = MaterialTheme.typography.titleMedium, color = BrandText)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Mock4U stores only your Google login details and exam progress securely in Firebase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrandMuted
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onOpenUrl("https://vanshsharmaji8126-prog.github.io/Mock4U/privacy-policy.html") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("privacy_policy_button")
                    ) {
                        Text("Privacy policy")
                    }
                    OutlinedButton(
                        onClick = { onOpenUrl("mailto:vanshsharmaji8126@gmail.com?subject=Mock4U%20Support%20or%20Account%20Deletion") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("support_email_button")
                    ) {
                        Text("Support / Delete")
                    }
                }
            }
        }

        item { SectionHeaderRow("🕘 Previous attempts") }
        if (attempts.isEmpty()) {
            item { EmptyDashedCard("Your completed mock tests and results will appear here.", emoji = "📊") }
        } else {
            items(attempts, key = { it.id }) { a ->
                LavenderCard(contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(a.mockTitle, style = MaterialTheme.typography.titleSmall, color = BrandText)
                            Text(formatDateIn(a.submittedAtMillis), style = MaterialTheme.typography.bodySmall, color = BrandMuted)
                        }
                        StatusPill("%.2f / %.2f".format(a.score, a.totalMarks))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill("Accuracy %.1f%%".format(a.accuracyPercent), StatusGreenSoft, StatusGreen, StatusGreen.copy(alpha = 0.25f))
                        StatusPill("Attempted ${a.attemptedCount}")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
