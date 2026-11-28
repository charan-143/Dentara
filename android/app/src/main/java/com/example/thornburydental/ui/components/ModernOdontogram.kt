package com.example.thornburydental.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.thornburydental.data.ToothCondition
import com.example.thornburydental.data.ToothRecord
import com.example.thornburydental.theme.*

enum class OdontogramViewMode(val label: String) {
    UPPER_ARCH("Upper Arch"),
    LOWER_ARCH("Lower Arch"),
    FULL_MOUTH("Full Mouth"),
    QUADRANTS("Quadrants")
}

/**
 * Modern High-Precision Dental Odontogram.
 * Guarantees minimum 48dp touch targets, dual-encoding (color + icon glyphs),
 * and quadrant switching so clinicians never mis-chart on compact mobile displays.
 */
@Composable
fun ModernOdontogram(
    teeth: List<ToothRecord>,
    selectedToothNumber: Int?,
    onToothSelected: (ToothRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    var viewMode by remember { mutableStateOf(OdontogramViewMode.UPPER_ARCH) }
    var selectedQuadrant by remember { mutableIntStateOf(1) } // 1, 2, 3, 4

    val upperTeeth = remember(teeth) { teeth.filter { isMaxillaryTooth(it) }.sortedBy { it.number } }
    val lowerTeeth = remember(teeth) { teeth.filter { !isMaxillaryTooth(it) }.sortedBy { it.number } }

    val activeTeeth = remember(viewMode, selectedQuadrant, upperTeeth, lowerTeeth, teeth) {
        when (viewMode) {
            OdontogramViewMode.UPPER_ARCH -> upperTeeth
            OdontogramViewMode.LOWER_ARCH -> lowerTeeth
            OdontogramViewMode.FULL_MOUTH -> teeth
            OdontogramViewMode.QUADRANTS -> {
                when (selectedQuadrant) {
                    1 -> upperTeeth.filter { it.fdiNumber in 11..18 || it.number in 1..8 }
                    2 -> upperTeeth.filter { it.fdiNumber in 21..28 || it.number in 9..16 }
                    3 -> lowerTeeth.filter { it.fdiNumber in 31..38 || it.number in 17..24 }
                    else -> lowerTeeth.filter { it.fdiNumber in 41..48 || it.number in 25..32 }
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ThornburySurfaceCard)
            .border(BorderStroke(1.dp, ThornburyHairline), RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        // --- View Mode Selector Pills ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OdontogramViewMode.values().forEach { mode ->
                val isSelected = viewMode == mode
                Surface(
                    onClick = { viewMode = mode },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) ThornburyPrimary else ThornburySurfaceSoft,
                    contentColor = if (isSelected) Color.White else ThornburyInk,
                    border = BorderStroke(1.dp, if (isSelected) ThornburyPrimary else ThornburyHairline)
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Sub-selector for Quadrant mode
        if (viewMode == OdontogramViewMode.QUADRANTS) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    1 to "UR (Q1)",
                    2 to "UL (Q2)",
                    3 to "LL (Q3)",
                    4 to "LR (Q4)"
                ).forEach { (quadNum, label) ->
                    val isQuadSelected = selectedQuadrant == quadNum
                    Surface(
                        onClick = { selectedQuadrant = quadNum },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isQuadSelected) ThornburyPrimaryWash else ThornburyCanvas,
                        border = BorderStroke(1.dp, if (isQuadSelected) ThornburyPrimary else ThornburyHairline),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isQuadSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 11.sp
                            ),
                            color = if (isQuadSelected) ThornburyPrimary else ThornburyInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // --- Active Tooth Grid / Flow ---
        val gridMinSize = if (viewMode == OdontogramViewMode.FULL_MOUTH) 48.dp else 56.dp
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = gridMinSize),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp)
        ) {
            items(activeTeeth, key = { it.number }) { tooth ->
                val isSelected = selectedToothNumber == tooth.number
                ModernToothCard(
                    tooth = tooth,
                    isSelected = isSelected,
                    onClick = { onToothSelected(tooth) }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = ThornburyHairlineSoft)
        Spacer(modifier = Modifier.height(10.dp))

        // --- Clinical A11y Legend Row ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                ToothCondition.SOUND,
                ToothCondition.DECAY,
                ToothCondition.FILLED,
                ToothCondition.CROWN,
                ToothCondition.ROOT_CANAL,
                ToothCondition.IMPLANT,
                ToothCondition.MISSING
            ).forEach { cond ->
                ClinicalConditionBadge(condition = cond, compact = true, showLabel = true)
            }
        }
    }
}

/**
 * Individual High-Precision Tooth Card.
 * Complies with 48dp touch target, shows tooth anatomical visual, FDI/Universal tags,
 * and dual-encoded status icon.
 */
@Composable
fun ModernToothCard(
    tooth: ToothRecord,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val condColor = toothConditionColor(tooth.condition)
    val condIcon = toothConditionIcon(tooth.condition)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) ThornburyPrimaryWash else ThornburyCanvas,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) ThornburyPrimary else ThornburyHairline
        ),
        tonalElevation = if (isSelected) 3.dp else 0.dp,
        modifier = modifier
            .defaultMinSize(minWidth = 52.dp, minHeight = 84.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            // Tooth numbers header (Universal top, FDI badge bottom)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#${tooth.number}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    ),
                    color = if (isSelected) ThornburyPrimary else ThornburyInk
                )

                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(condColor.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = condIcon,
                        contentDescription = tooth.condition.label,
                        tint = condColor,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Anatomical tooth representation
            Box(
                modifier = Modifier
                    .size(36.dp),
                contentAlignment = Alignment.Center
            ) {
                AnatomicalToothCanvas(
                    tooth = tooth,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // FDI and Condition pill
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = toothConditionWash(tooth.condition),
                border = BorderStroke(0.5.dp, condColor.copy(alpha = 0.4f))
            ) {
                Text(
                    text = if (tooth.fdiNumber > 0) "${tooth.fdiNumber} · ${tooth.condition.code}" else tooth.condition.code,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = condColor,
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                )
            }
        }
    }
}
