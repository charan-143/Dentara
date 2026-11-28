package com.example.thornburydental.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.thornburydental.data.ToothCondition
import com.example.thornburydental.theme.*

/**
 * Returns an accessible icon vector associated with the clinical tooth condition.
 * Ensures the condition is perceivable without relying on color perception alone (WCAG 2.2 AA).
 */
fun toothConditionIcon(condition: ToothCondition): ImageVector {
    return when (condition) {
        ToothCondition.SOUND -> Icons.Default.CheckCircle
        ToothCondition.DECAY -> Icons.Default.Warning
        ToothCondition.FILLED -> Icons.Default.Build
        ToothCondition.CROWN -> Icons.Default.Star
        ToothCondition.MISSING -> Icons.Default.RemoveCircleOutline
        ToothCondition.IMPLANT -> Icons.Default.Shield
        ToothCondition.ROOT_CANAL -> Icons.Default.Healing
        ToothCondition.EXFOLIATED -> Icons.Default.HourglassEmpty
        ToothCondition.UNERUPTED -> Icons.Default.MoreHoriz
    }
}

/**
 * Accessible Clinical Condition Badge.
 * Combines high-contrast background wash, condition icon, letter abbreviation code,
 * and optional human-readable label.
 */
@Composable
fun ClinicalConditionBadge(
    condition: ToothCondition,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
    compact: Boolean = false
) {
    val accentColor = toothConditionColor(condition)
    val washColor = toothConditionWash(condition)
    val icon = toothConditionIcon(condition)

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = washColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = if (compact) 6.dp else 8.dp, vertical = if (compact) 3.dp else 4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = condition.label,
                tint = accentColor,
                modifier = Modifier.size(if (compact) 12.dp else 14.dp)
            )
            Text(
                text = condition.code,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 10.sp else 11.sp
                ),
                color = accentColor
            )
            if (showLabel && !compact) {
                Text(
                    text = condition.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp
                    ),
                    color = ThornburyInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Clinical Appointment Status Badge (Confirmed, Completed, Cancelled, In-Progress).
 */
@Composable
fun ClinicalStatusBadge(
    status: String,
    modifier: Modifier = Modifier
) {
    val norm = status.lowercase().trim()
    val (bgColor, textColor, icon) = when (norm) {
        "confirmed", "in_chair", "arrived" -> Triple(LightThornburySuccessWash, LightThornburySuccess, Icons.Default.CheckCircle)
        "completed" -> Triple(LightThornburyPrimaryWash, ThornburyPrimary, Icons.Default.TaskAlt)
        "cancelled" -> Triple(LightThornburyErrorWash, LightThornburyError, Icons.Default.Cancel)
        else -> Triple(LightThornburySurfaceSoft, LightThornburyMuted, Icons.Default.Schedule)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, textColor.copy(alpha = 0.3f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = status,
                tint = textColor,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = status.replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                color = textColor
            )
        }
    }
}

/**
 * Metric KPI Card for Clinical Dashboards.
 */
@Composable
fun ClinicalMetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    accentColor: Color = ThornburyPrimary,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ThornburySurfaceCard,
        border = BorderStroke(1.dp, ThornburyHairline),
        tonalElevation = 1.dp,
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = ThornburyMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = ThornburyInk
            )

            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = ThornburyMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Clean Clinical Section Header with optional badge and action button.
 */
@Composable
fun ClinicalSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ThornburyInk
            )
            if (count != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ThornburyPrimaryWash,
                    border = BorderStroke(1.dp, ThornburyHairline)
                ) {
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ThornburyPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        if (actionLabel != null && onActionClick != null) {
            TextButton(
                onClick = onActionClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                if (actionIcon != null) {
                    Icon(
                        imageVector = actionIcon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = ThornburyPrimary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ThornburyPrimary
                )
            }
        }
    }
}
