package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ExamLogoCatalog
import com.example.ui.theme.*

@Composable
fun VioletGradientBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    startColor: Color = VioletDeep,
    endColor: Color = VioletBright,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.linearGradient(listOf(startColor, endColor))),
        content = content
    )
}

@Composable
fun Mock4UBrandHeader(
    modifier: Modifier = Modifier,
    markSize: Dp = 44.dp
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        VioletGradientBox(
            modifier = Modifier.size(markSize),
            cornerRadius = 14.dp
        ) {
            Text(
                text = "M4",
                color = BrandWhite,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (markSize >= 50.dp) 20.sp else 16.sp
                ),
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Column {
            Text(
                text = "Mock4U",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.6).sp
                ),
                color = BrandText
            )
            Text(
                text = "PRACTICE. ANALYZE. SUCCEED.",
                style = MaterialTheme.typography.labelSmall,
                color = BrandMuted,
                letterSpacing = 1.2.sp
            )
        }
    }
}

@Composable
fun LavenderCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    backgroundColor: Color = BrandPanel,
    borderColor: Color = BrandBorder,
    cornerRadius: Dp = 18.dp,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            ),
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun ExamLogoPill(
    category: String,
    examName: String = "",
    label: String = category.ifBlank { "EXAM" },
    modifier: Modifier = Modifier
) {
    val logoRes = ExamLogoCatalog.resolveLogoRes(category, examName)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(30.dp),
        color = BrandPanelSoft,
        border = BorderStroke(1.dp, BrandBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(BrandWhite)
                    .padding(1.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = logoRes),
                    contentDescription = "$label logo",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = VioletDeep,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color = BrandPanelSoft,
    contentColor: Color = VioletDeep,
    borderColor: Color = BrandBorder,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(30.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun GradientPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingContent: (@Composable () -> Unit)? = null
) {
    val bgBrush = if (enabled) {
        Brush.linearGradient(listOf(VioletDeep, VioletBright))
    } else {
        Brush.linearGradient(listOf(BrandMuted.copy(alpha = 0.4f), BrandMuted.copy(alpha = 0.4f)))
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(bgBrush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (leadingContent != null) leadingContent()
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = BrandWhite
            )
        }
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    valueColor: Color = BrandText,
    modifier: Modifier = Modifier
) {
    LavenderCard(
        modifier = modifier,
        contentPadding = 14.dp
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = BrandMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = valueColor,
            maxLines = 1
        )
    }
}

@Composable
fun SectionHeaderRow(
    title: String,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = BrandText,
            modifier = Modifier.weight(1f)
        )
        if (actionText != null && onActionClick != null) {
            TextButton(
                onClick = onActionClick,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelLarge,
                    color = VioletDeep
                )
            }
        }
    }
}

@Composable
fun EmptyDashedCard(
    message: String,
    emoji: String = "📭",
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BrandPanel)
            .border(1.dp, BrandBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = emoji, fontSize = 30.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = BrandMuted
            )
        }
    }
}

@Composable
fun AvatarBadge(
    initial: String,
    size: Dp = 40.dp,
    bgColor: Color = BrandPanelSoft,
    textColor: Color = VioletDeep
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial.take(1).uppercase().ifBlank { "M" },
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = textColor
        )
    }
}
