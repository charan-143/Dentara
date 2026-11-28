package com.example.thornburydental.ui.clinic

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.thornburydental.data.Patient
import com.example.thornburydental.theme.*
import com.example.thornburydental.util.calculateAge
import com.example.thornburydental.util.formatAsDdMmYyyy

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatientRosterScreen(
    onSelectPatient: (String) -> Unit,
    onNavigateToRegisterPatient: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: PatientRosterViewModel = viewModel()
) {
    val patients by viewModel.patients.collectAsStateWithLifecycle()
    val appointments by viewModel.appointments.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("all") } // "all", "upcoming"

    val upcomingPatientIds = remember(appointments) {
        appointments.filter { it.status == "confirmed" }.map { it.patientId }.toSet()
    }
    val upcomingCount = remember(patients, upcomingPatientIds) {
        patients.count { upcomingPatientIds.contains(it.id) }
    }

    val filteredPatients = remember(patients, searchQuery, filterMode, upcomingPatientIds) {
        patients.filter { p ->
            val matchesFilter = when (filterMode) {
                "upcoming" -> upcomingPatientIds.contains(p.id)
                else -> true
            }
            if (!matchesFilter) return@filter false

            if (searchQuery.isNotBlank()) {
                val q = searchQuery.trim().lowercase()
                p.name.lowercase().contains(q) ||
                p.opNo.lowercase().contains(q) ||
                p.email.lowercase().contains(q) ||
                p.phone.lowercase().contains(q)
            } else true
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ThornburyCanvas)
    ) {
        // Top Header
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ThornburyCanvas,
            tonalElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 20.dp)
            ) {
                // Title and Register Patient Action Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Patient Records",
                            style = MaterialTheme.typography.headlineMedium,
                            color = ThornburyInk
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AnimatedContent(
                                targetState = patients.size,
                                transitionSpec = {
                                    fadeIn() togetherWith fadeOut()
                                },
                                label = "TotalPatientsAnim"
                            ) { count ->
                                Text(
                                    text = "$count registered patients",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = ThornburyPrimaryText
                                )
                            }
                            Text(
                                text = " • Encrypted clinical records",
                                style = MaterialTheme.typography.bodySmall,
                                color = ThornburyMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Button(
                        onClick = onNavigateToRegisterPatient,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ThornburyPrimary,
                            contentColor = ThornburyOnPrimary
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp, pressedElevation = 3.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Register",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Expressive Pill Search Field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search by name, OP number, or phone...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ThornburyMuted
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = ThornburyPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        AnimatedVisibility(
                            visible = searchQuery.isNotEmpty(),
                            enter = fadeIn() + scaleIn(),
                            exit = fadeOut() + scaleOut()
                        ) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear",
                                    tint = ThornburyMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ThornburySurfaceCard,
                        unfocusedContainerColor = ThornburySurfaceSoft,
                        focusedBorderColor = ThornburyPrimary,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = ThornburyInk,
                        unfocusedTextColor = ThornburyInk,
                        cursorColor = ThornburyPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Material 3 FilterChips Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val filterChips = listOf(
                        Triple("all", "All Patients", patients.size),
                        Triple("upcoming", "Upcoming Surgery", upcomingCount)
                    )

                    filterChips.forEach { (key, label, count) ->
                        val isSelected = filterMode == key
                        val targetBg by animateColorAsState(
                            targetValue = if (isSelected) ThornburyPrimary else ThornburySurfaceSoft,
                            animationSpec = tween(220),
                            label = "PatientFilterChipColor"
                        )

                        FilterChip(
                            selected = isSelected,
                            onClick = { filterMode = key },
                            label = {
                                Text(
                                    text = "$label ($count)",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                            },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = ThornburyOnPrimary
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = targetBg,
                                labelColor = ThornburyBody,
                                selectedContainerColor = ThornburyPrimary,
                                selectedLabelColor = ThornburyOnPrimary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = ThornburyHairline,
                                selectedBorderColor = ThornburyPrimary
                            ),
                            shape = RoundedCornerShape(9999.dp),
                            modifier = Modifier.heightIn(min = 42.dp)
                        )
                    }
                }
            }
        }

        // Patients List / Grid
        if (filteredPatients.isEmpty()) {
            EmptyPatientsCard(
                searchQuery = searchQuery,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 310.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(filteredPatients, key = { it.id }) { patient ->
                    val hasUpcoming = upcomingPatientIds.contains(patient.id)
                    Box(modifier = Modifier.animateItem()) {
                        PatientListItemCard(
                            patient = patient,
                            hasUpcoming = hasUpcoming,
                            onClick = { onSelectPatient(patient.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PatientListItemCard(
    patient: Patient,
    hasUpcoming: Boolean = false,
    onClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .animateContentSize(animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy)),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = ThornburySurfaceCard),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp, pressedElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            // Header Row: Avatar, Name, Age & Last Visit Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = ThornburyPrimaryWash,
                        border = BorderStroke(1.dp, ThornburyPrimary.copy(alpha = 0.25f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = patient.name.take(2).uppercase(),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = ThornburyPrimaryText
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = patient.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = ThornburyInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "(${calculateAge(patient.dob)} yrs)",
                                style = MaterialTheme.typography.bodySmall,
                                color = ThornburyMuted
                            )
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = "OP: ${patient.opNo} • DOB: ${formatAsDdMmYyyy(patient.dob)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp
                            ),
                            color = ThornburyMuted
                        )
                        if (patient.lastVisit.isNotBlank()) {
                            Text("Last visit · ${patient.lastVisit}", style = MaterialTheme.typography.labelSmall, color = ThornburyMuted)
                        }
                    }
                }

                Surface(shape = CircleShape, color = ThornburyPrimaryWash) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Open patient chart", tint = ThornburyPrimary, modifier = Modifier.padding(10.dp).size(20.dp))
                }
            }

            // Clinical Safety & Status Tags Row
            if (patient.allergies.isNotEmpty() || hasUpcoming || patient.isChild) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (patient.allergies.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ThornburyErrorWash,
                            border = BorderStroke(0.5.dp, ThornburyError.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = ThornburyError,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Allergy: ${patient.allergies.first().allergen}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    color = ThornburyError,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (hasUpcoming) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ThornburySuccessWash,
                            border = BorderStroke(0.5.dp, ThornburySuccess.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "Scheduled Today",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = ThornburySuccess,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (patient.isChild) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ThornburyPurpleWash,
                            border = BorderStroke(0.5.dp, ThornburyPurpleText.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "Pediatric (FDI Primary)",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = ThornburyPurpleText,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Contact Info
            if (patient.phone.isNotBlank() || patient.email.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ContactPhone, contentDescription = null, tint = ThornburyPrimary, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = listOf(patient.phone, patient.email).filter(String::isNotBlank).joinToString("  ·  "),
                        style = MaterialTheme.typography.bodySmall,
                        color = ThornburyBody,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyPatientsCard(
    searchQuery: String,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "EmptyPatientFloating")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "FloatingAnimation"
    )

    OutlinedCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = ThornburySurfaceSoft.copy(alpha = 0.5f)),
        border = BorderStroke(1.dp, ThornburyHairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                modifier = Modifier
                    .size(64.dp)
                    .offset(y = floatOffset.dp),
                shape = CircleShape,
                color = ThornburySurfaceCard,
                border = BorderStroke(1.dp, ThornburyHairline)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.PersonSearch,
                        contentDescription = null,
                        tint = ThornburyPrimaryText,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = if (searchQuery.isNotBlank()) "No matching patients" else "No patients found",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ThornburyInk
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (searchQuery.isNotBlank()) {
                    "No patient records match \"$searchQuery\". Try checking the name, OP, or phone number."
                } else {
                    "No patient records in this category."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = ThornburyMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}
