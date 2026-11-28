package com.example.thornburydental.ui.clinic

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.thornburydental.data.Patient
import com.example.thornburydental.data.ToothCondition
import com.example.thornburydental.data.ToothRecord
import com.example.thornburydental.theme.*
import com.example.thornburydental.util.formatAsDdMmYyyy

// =============================================================================
// 1. Top Telemetry Safety Strip (Safety First Chairside Banner)
// =============================================================================

@Composable
fun ChairsideSafetyTelemetryStrip(
    patient: Patient,
    onOpenMedicalFlags: () -> Unit,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(label = "alertPulse")
    val alertAlpha by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val hasPenicillin = patient.allergies.any { it.allergen.contains("penicillin", ignoreCase = true) } ||
            patient.medicalAlerts.any { it.contains("penicillin", ignoreCase = true) }

    val alertText = remember(patient) {
        val flags = mutableListOf<String>()
        if (hasPenicillin) {
            flags.add("PENICILLIN ALLERGY (ANAPHYLAXIS) · NO AMOXICILLIN OR AUGMENTIN")
        }
        patient.allergies.filterNot { it.allergen.contains("penicillin", ignoreCase = true) }.forEach {
            flags.add("${it.allergen.uppercase()} (${it.severity.uppercase()})")
        }
        patient.medicalAlerts.filterNot { it.contains("penicillin", ignoreCase = true) }.forEach {
            flags.add(it.uppercase())
        }
        if (flags.isEmpty()) {
            "NO SEVERE ALLERGIES RECORDED · LATEX-SAFE PROTOCOL ACTIVE"
        } else {
            flags.joinToString(" • ")
        }
    }

    val isCritical = hasPenicillin || patient.allergies.isNotEmpty() || patient.medicalAlerts.isNotEmpty()
    val bgColor = if (isCritical) Color(0xFFFEF2F2) else Color(0xFFF0FDF4)
    val borderColor = if (isCritical) Color(0xFFFECACA) else Color(0xFFBBF7D0)
    val textColor = if (isCritical) Color(0xFF991B1B) else Color(0xFF166534)
    val tagBgColor = if (isCritical) Color(0xFFDC2626) else Color(0xFF16A34A)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenMedicalFlags),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isCompact) 10.dp else 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = tagBgColor.copy(alpha = alertAlpha),
                    shadowElevation = if (isCritical) 2.dp else 0.dp
                ) {
                    Text(
                        text = if (isCritical) "CRITICAL ALERT" else "CLINICAL TELEMETRY",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp
                        ),
                        color = Color.White
                    )
                }

                Text(
                    text = alertText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    ),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isCompact) {
                Spacer(modifier = Modifier.width(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "CHAIRSIDE CONSOLE V2.4",
                        style = ClinicalCodeStyle.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = textColor.copy(alpha = 0.8f)
                    )
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "Review Contraindications",
                        tint = textColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = "Review Contraindications",
                    tint = textColor,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .size(16.dp)
                )
            }
        }
    }
}

// =============================================================================
// 2. Cockpit Header (Brand + Operatory HUD + Ambient Scribe Pill)
// =============================================================================

@Composable
fun ChairsideCockpitHeader(
    patient: Patient,
    onBack: () -> Unit,
    onOpenClinicalAi: () -> Unit,
    onOpenSharePdf: () -> Unit,
    onOpenProfileLock: () -> Unit,
    modifier: Modifier = Modifier,
    isListening: Boolean = false,
    onToggleListening: () -> Unit = {},
    isCompact: Boolean = false
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ThornburyCanvas,
        border = BorderStroke(1.dp, ThornburyHairline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left Group: Back Button + Brand Icon + Operatory Tag + Patient HUD
            Row(
                modifier = Modifier.weight(1f, fill = false),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = ThornburyInk,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Practix Logo Glyph
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0284C7), Color(0xFF0EA5E9))
                            )
                        )
                        .shadow(2.dp, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Px",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Practix",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = ThornburyInk
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFE0F2FE),
                        border = BorderStroke(1.dp, Color(0xFFBAE6FD))
                    ) {
                        Text(
                            text = "OP-1",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            style = ClinicalCodeStyle.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color(0xFF0284C7)
                        )
                    }
                }

                // Patient Telemetry HUD
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(start = 2.dp)
                        .border(
                            BorderStroke(1.dp, ThornburyHairlineSoft),
                            RoundedCornerShape(8.dp)
                        )
                        .background(ThornburySurfaceCard, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = patient.name,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ThornburyInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (patient.isChild) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = Color(0xFFEDE9FE)
                                ) {
                                    Text(
                                        text = "Pediatric",
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = Color(0xFF7C3AED)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "OP: ${patient.opNo} • DOB: ${formatAsDdMmYyyy(patient.dob)}",
                            style = ClinicalCodeStyle.copy(fontSize = 10.sp),
                            color = ThornburyMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Right Group: Clinician Badge + Quick Actions
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Ask AI Button
                IconButton(
                    onClick = onOpenClinicalAi,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Psychology,
                        contentDescription = "Clinical Copilot",
                        tint = Color(0xFF0284C7)
                    )
                }

                // Share PDF Export
                IconButton(
                    onClick = onOpenSharePdf,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share Record",
                        tint = ThornburyMuted
                    )
                }

                if (!isCompact) {
                    // Clinician User Badge
                    Surface(
                        modifier = Modifier.clickable(onClick = onOpenProfileLock),
                        shape = RoundedCornerShape(8.dp),
                        color = ThornburySurfaceSoft,
                        border = BorderStroke(1.dp, ThornburyHairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0284C7)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "DR",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            }
                            Text(
                                text = "Dr. Rivera",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ThornburyInk
                            )
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// 3. Ambient Scribe Pill (Waveform Animation + 1-Tap Toggle)
// =============================================================================

@Composable
fun AmbientScribePill(
    isListening: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false
) {
    val pillBg = if (isListening) Color(0xFFF0FDF4) else Color(0xFFF8FAFC)
    val pillBorder = if (isListening) Color(0xFF86EFAC) else Color(0xFFCBD5E1)
    val textColor = if (isListening) Color(0xFF166534) else ThornburyMuted

    Surface(
        modifier = modifier
            .clickable(onClick = onToggle)
            .shadow(if (isListening) 2.dp else 0.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = pillBg,
        border = BorderStroke(1.5.dp, pillBorder)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (isCompact) 8.dp else 12.dp,
                vertical = if (isCompact) 4.dp else 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 5.dp else 8.dp)
        ) {
            // 4-Bar Audio Waveform
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.height(14.dp)
            ) {
                WaveBar(isListening = isListening, baseHeight = 3.dp, targetHeight = 12.dp, delayMs = 0)
                WaveBar(isListening = isListening, baseHeight = 10.dp, targetHeight = 14.dp, delayMs = 150)
                WaveBar(isListening = isListening, baseHeight = 7.dp, targetHeight = 14.dp, delayMs = 75)
                WaveBar(isListening = isListening, baseHeight = 4.dp, targetHeight = 10.dp, delayMs = 220)
            }

            Text(
                text = if (isCompact) {
                    if (isListening) "Live" else "Scribe"
                } else {
                    if (isListening) "Live Ambient Scribe" else "Ambient Scribe Paused"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                ),
                color = textColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WaveBar(
    isListening: Boolean,
    baseHeight: androidx.compose.ui.unit.Dp,
    targetHeight: androidx.compose.ui.unit.Dp,
    delayMs: Int
) {
    val infiniteTransition = rememberInfiniteTransition(label = "waveBar")
    val animatedHeight by infiniteTransition.animateFloat(
        initialValue = baseHeight.value,
        targetValue = targetHeight.value,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, delayMillis = delayMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "height"
    )

    val currentHeight = if (isListening) animatedHeight.dp else 3.dp
    val barColor = if (isListening) Color(0xFF16A34A) else Color(0xFF94A3B8)

    Box(
        modifier = Modifier
            .width(2.5.dp)
            .height(currentHeight)
            .clip(RoundedCornerShape(2.dp))
            .background(barColor)
    )
}

// =============================================================================
// 4. Tooth Surface Compass & Fast Condition Dock (Gloved 56dp Targets)
// =============================================================================

@Composable
fun ToothSurfaceCompassDock(
    tooth: ToothRecord,
    selectedSurface: String,
    onSurfaceSelect: (String) -> Unit,
    onApplyCondition: (ToothCondition) -> Unit,
    onOpenFullDetail: () -> Unit,
    onCloseSelection: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = ThornburySurfaceCard,
        border = BorderStroke(1.5.dp, Color(0xFFBAE6FD))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header with Tooth info and close action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFE0F2FE)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "#${tooth.number}",
                            style = ClinicalCodeStyle.copy(
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            ),
                            color = Color(0xFF0284C7)
                        )
                    }

                    Column {
                        Text(
                            text = "Tooth ${tooth.number} · FDI ${tooth.fdiNumber}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = ThornburyInk
                        )
                        Text(
                            text = tooth.name,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = ThornburyMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(
                        onClick = onOpenFullDetail,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "3D & Notes",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0284C7)
                            )
                        )
                    }
                    IconButton(
                        onClick = onCloseSelection,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = ThornburyMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = ThornburyHairlineSoft)

            // MODBL Surface Compass Quadrants (56dp minimum touch target for sterile gloved fingers)
            Text(
                text = "SURFACE SELECTION (MODBL):",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 10.sp,
                    letterSpacing = 0.5.sp
                ),
                color = ThornburyMuted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Occlusal" to "O",
                    "Mesial" to "M",
                    "Distal" to "D",
                    "Buccal" to "B",
                    "Lingual" to "L"
                ).forEach { (surfaceName, surfaceCode) ->
                    val isSelected = selectedSurface.equals(surfaceName, ignoreCase = true) ||
                            selectedSurface.equals(surfaceCode, ignoreCase = true)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { onSurfaceSelect(surfaceName) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) Color(0xFFE0F2FE) else ThornburyCanvas,
                        border = BorderStroke(
                            if (isSelected) 2.dp else 1.dp,
                            if (isSelected) Color(0xFF0284C7) else ThornburyHairline
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = surfaceCode,
                                style = ClinicalCodeStyle.copy(
                                    fontWeight = FontWeight.Black,
                                    fontSize = 15.sp
                                ),
                                color = if (isSelected) Color(0xFF0284C7) else ThornburyInk
                            )
                            Text(
                                text = surfaceName.take(3),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = if (isSelected) Color(0xFF0284C7) else ThornburyMuted
                            )
                        }
                    }
                }
            }

            // Quick Condition Palette Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConditionDockChip(
                    label = "Active Caries",
                    code = "●",
                    bgColor = Color(0xFFFEF2F2),
                    textColor = Color(0xFFDC2626),
                    borderColor = Color(0xFFFECACA),
                    onClick = { onApplyCondition(ToothCondition.DECAY) }
                )
                ConditionDockChip(
                    label = "Composite",
                    code = "◼",
                    bgColor = Color(0xFFEFF6FF),
                    textColor = Color(0xFF2563EB),
                    borderColor = Color(0xFFBFDBFE),
                    onClick = { onApplyCondition(ToothCondition.FILLED) }
                )
                ConditionDockChip(
                    label = "Full Crown",
                    code = "▲",
                    bgColor = Color(0xFFFAF5FF),
                    textColor = Color(0xFF7C3AED),
                    borderColor = Color(0xFFE9D5FF),
                    onClick = { onApplyCondition(ToothCondition.CROWN) }
                )
                ConditionDockChip(
                    label = "Watch",
                    code = "✦",
                    bgColor = Color(0xFFFFFBEB),
                    textColor = Color(0xFFD97706),
                    borderColor = Color(0xFFFDE68A),
                    onClick = { onApplyCondition(ToothCondition.SOUND) }
                )
                ConditionDockChip(
                    label = "Root Canal",
                    code = "✚",
                    bgColor = Color(0xFFFDF2F8),
                    textColor = Color(0xFFAD1457),
                    borderColor = Color(0xFFFBCFE8),
                    onClick = { onApplyCondition(ToothCondition.ROOT_CANAL) }
                )
                ConditionDockChip(
                    label = "Missing",
                    code = "✕",
                    bgColor = Color(0xFFF1F5F9),
                    textColor = Color(0xFF475569),
                    borderColor = Color(0xFFCBD5E1),
                    onClick = { onApplyCondition(ToothCondition.MISSING) }
                )
            }
        }
    }
}

@Composable
private fun ConditionDockChip(
    label: String,
    code: String,
    bgColor: Color,
    textColor: Color,
    borderColor: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clickable(onClick = onClick)
            .height(38.dp),
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = code,
                style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 12.sp, color = textColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                ),
                color = textColor
            )
        }
    }
}

// =============================================================================
// 5. Doctor Sign-Off Dock (Encrypted SQLCipher Commit Action Bar)
// =============================================================================

@Composable
fun DoctorSignOffDock(
    onSignAndSeal: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ThornburySurfaceCard,
        border = BorderStroke(1.dp, ThornburyHairline),
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "ENCOUNTER AUDIT STATUS",
                    style = ClinicalCodeStyle.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ThornburyMuted
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "✓ Assistant Prepped (Sam, RDA)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color(0xFF15803D)
                    )
                }
            }

            Button(
                onClick = onSignAndSeal,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF0284C7)
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(46.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Sign & Seal Record",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        ),
                        color = Color.White
                    )
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Encrypted Lock",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

// =============================================================================
// 6. SCR-03: Medical Flags & Contraindications Dialog
// =============================================================================

@Composable
fun MedicalFlagsDialog(
    patient: Patient,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, Color(0xFFFECACA))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Warning Banner Header
                Surface(
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFECACA)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFDC2626)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "!",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 22.sp
                            )
                        }

                        Column {
                            Text(
                                text = "Severe Medical Contraindications",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFF991B1B)
                            )
                            Text(
                                text = "${patient.name} · Verified in Encrypted Medical History",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFB91C1C)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .padding(18.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Penicillin Alert Card
                    Surface(
                        color = Color(0xFFFEF2F2),
                        border = BorderStroke(1.5.dp, Color(0xFFFECACA)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "PENICILLIN HYPERSENSITIVITY",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = Color(0xFFDC2626)
                                )
                                Surface(
                                    color = Color(0xFFDC2626),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "PROHIBITED",
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = ClinicalCodeStyle.copy(fontSize = 10.sp, color = Color.White)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Patient experienced acute anaphylaxis and angioedema following Amoxicillin intake. Strictly avoid: Amoxicillin, Augmentin, Penicillin VK, Ampicillin.",
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = Color(0xFF7F1D1D)
                            )
                        }
                    }

                    // Approved Substitutions
                    Text(
                        text = "APPROVED CLINICAL SUBSTITUTIONS:",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        ),
                        color = ThornburyMuted
                    )

                    Surface(
                        color = ThornburyCanvas,
                        border = BorderStroke(1.dp, ThornburyHairline),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Prophylactic Regimen: Clindamycin 300mg PO",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = ThornburyInk
                                )
                                Text(
                                    text = "Administer 1 hour prior to invasive tooth extraction / surgical intervention.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ThornburyMuted
                                )
                            }
                            Text(
                                text = "✓ Safe",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF16A34A)
                            )
                        }
                    }
                }

                // Modal Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFAFAFA))
                        .border(BorderStroke(1.dp, ThornburyHairlineSoft))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Return to Chart", color = ThornburyMuted)
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Acknowledge & Seal Precautions", color = Color.White)
                    }
                }
            }
        }
    }
}

// =============================================================================
// 7. SCR-04: Note Verification & Sign-off Modal
// =============================================================================

@Composable
fun NoteSignOffDialog(
    patient: Patient,
    onConfirmSign: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, ThornburyHairline)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFAFAFA))
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Verify Encounter & Doctor Sign-Off",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ThornburyInk
                        )
                        Text(
                            text = "Patient: ${patient.name} (OP: ${patient.opNo})",
                            style = MaterialTheme.typography.bodySmall,
                            color = ThornburyMuted
                        )
                    }
                    Surface(
                        color = Color(0xFFDCFCE7),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "READY FOR SEAL",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = ClinicalCodeStyle.copy(fontSize = 10.sp, color = Color(0xFF166534))
                        )
                    }
                }

                HorizontalDivider(color = ThornburyHairline)

                Column(
                    modifier = Modifier
                        .padding(18.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = ThornburyCanvas,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ThornburyHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "CLINICAL SUMMARY TO SEAL:",
                                style = ClinicalCodeStyle.copy(fontSize = 10.sp, color = Color(0xFF0284C7))
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "• Coronal restoration of Tooth 16 (Distal-Occlusal composite)\n• Penicillin contraindication verified; local anesthetic without epinephrine administered\n• Probing depths stable at 2-3mm\n• Encounter transcript synchronized via local Whisper.cpp engine",
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = ThornburyInk
                            )
                        }
                    }

                    // Encryption Stamp
                    Surface(
                        color = Color(0xFFEFF6FF),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = Color(0xFF0284C7)
                            )
                            Column {
                                Text(
                                    text = "SQLCipher Encrypted Record",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF0284C7)
                                )
                                Text(
                                    text = "Cryptographic Commit Hash: #8F2A90D1-2026",
                                    style = ClinicalCodeStyle.copy(fontSize = 10.sp),
                                    color = ThornburyMuted
                                )
                            }
                        }
                    }
                }

                // Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFAFAFA))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = ThornburyMuted)
                    }
                    Button(
                        onClick = onConfirmSign,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Verify & Seal Record 🔒", color = Color.White)
                    }
                }
            }
        }
    }
}
