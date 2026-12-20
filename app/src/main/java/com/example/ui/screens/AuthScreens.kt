package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ExamCategory
import com.example.data.ExamLogoCatalog
import com.example.data.LanguagePreference
import com.example.data.UserProfile
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.Mock4UBrandHeader
import com.example.ui.theme.*

@Composable
fun BootLoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandWhite)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = VioletDeep)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "🎓 Mock4U load ho raha hai…",
                style = MaterialTheme.typography.titleMedium,
                color = BrandMuted
            )
        }
    }
}

@Composable
fun AuthLoginScreen(
    isBusy: Boolean,
    errorMessage: String?,
    onGoogleSignIn: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(BrandPanelSoft, BrandWhite),
                    radius = 1200f
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(28.dp),
            color = BrandPanel,
            border = BorderStroke(1.dp, BrandBorder),
            shadowElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(26.dp)
            ) {
                Mock4UBrandHeader(markSize = 52.dp)

                Spacer(Modifier.height(30.dp))

                Text(
                    text = "🎯 YOUR EXAM. YOUR PACE.",
                    style = MaterialTheme.typography.labelMedium,
                    color = VioletAccent,
                    letterSpacing = 1.4.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Prepare smarter.",
                    style = MaterialTheme.typography.displayMedium,
                    color = BrandText
                )
                Text(
                    text = "Score higher. 🚀",
                    style = MaterialTheme.typography.displayMedium,
                    color = VioletDeep
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "📝 Mock tests, 📚 study notes aur 📊 performance insights — serious exam preparation ke liye ek hi jagah.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = BrandMuted
                )

                Spacer(Modifier.height(20.dp))

                // 6 real exam logos in a balanced 3x2 grid
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ExamLogoCatalog.authLogos.chunked(3).forEach { rowSpecs ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowSpecs.forEach { spec ->
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    color = BrandWhite,
                                    border = BorderStroke(1.dp, BrandBorder)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Image(
                                            painter = painterResource(id = spec.resId),
                                            contentDescription = "${spec.label} logo",
                                            modifier = Modifier.size(34.dp),
                                            contentScale = ContentScale.Fit
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = spec.label,
                                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                                            color = BrandMuted,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        color = StatusRedSoft,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.3f))
                    ) {
                        SelectionContainer {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusRed,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))

                GradientPrimaryButton(
                    text = if (isBusy) "Signing in..." else "Continue with Google",
                    enabled = !isBusy,
                    onClick = onGoogleSignIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("google_sign_in_button"),
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(BrandWhite),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "G",
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp,
                                color = HeroBlue
                            )
                        }
                    }
                )

                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Google login se tumhari progress ☁️ cloud me save hogi — profile, attempts aur scores sab safe rahenge.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrandMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun FounderIntroScreen(onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandWhite)
            .clickable(onClick = onDismiss)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_founder),
            contentDescription = "Founder Mock4U",
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentScale = ContentScale.Fit
        )
        TextButton(
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
                .heightIn(min = 48.dp)
        ) {
            Text("Skip →", color = VioletDeep, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun OnboardingScreen(
    initialProfile: UserProfile?,
    isBusy: Boolean,
    onSubmit: (name: String, phone: String, exam: ExamCategory, lang: LanguagePreference, city: String) -> Unit
) {
    var fullName by remember(initialProfile?.fullName) { mutableStateOf(initialProfile?.fullName.orEmpty()) }
    var phone by remember { mutableStateOf(initialProfile?.phone.orEmpty()) }
    var selectedExam by remember { mutableStateOf(initialProfile?.targetExam ?: ExamCategory.SSC) }
    var selectedLang by remember { mutableStateOf(initialProfile?.preferredLanguage ?: LanguagePreference.BILINGUAL) }
    var city by remember { mutableStateOf(initialProfile?.cityState.orEmpty()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandWhite)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            shape = RoundedCornerShape(24.dp),
            color = BrandPanel,
            border = BorderStroke(1.dp, BrandBorder),
            shadowElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Mock4UBrandHeader(markSize = 44.dp)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "👋 Set up your profile",
                    style = MaterialTheme.typography.headlineMedium,
                    color = BrandText
                )
                Text(
                    text = "A few details help us personalize your preparation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrandMuted
                )

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { if (it.length <= 120) fullName = it },
                    label = { Text("Full name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { if (it.length <= 20) phone = it },
                    label = { Text("Phone (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Target exam", style = MaterialTheme.typography.titleSmall, color = BrandTextSecondary)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExamCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedExam == cat,
                            onClick = { selectedExam = cat },
                            label = { Text(cat.key) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Text("Preferred language", style = MaterialTheme.typography.titleSmall, color = BrandTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LanguagePreference.entries.forEach { lang ->
                        FilterChip(
                            selected = selectedLang == lang,
                            onClick = { selectedLang = lang },
                            label = { Text(lang.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = city,
                    onValueChange = { if (it.length <= 120) city = it },
                    label = { Text("City / State (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(6.dp))
                GradientPrimaryButton(
                    text = if (isBusy) "Saving..." else "🚀 Continue to Mock4U",
                    enabled = !isBusy,
                    onClick = { onSubmit(fullName, phone, selectedExam, selectedLang, city) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_continue_button")
                )
            }
        }
    }
}
