package com.example.thornburydental

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.thornburydental.data.DentalRepository
import com.example.thornburydental.data.Patient
import com.example.thornburydental.theme.*
import com.example.thornburydental.ui.cds.CdsCopilotScreen
import com.example.thornburydental.ui.clinic.AddReportDialog
import com.example.thornburydental.ui.clinic.IssuePrescriptionDialog
import com.example.thornburydental.ui.clinic.PatientDetailChartScreen
import com.example.thornburydental.ui.clinic.PatientRosterScreen
import com.example.thornburydental.ui.clinic.ProfileScreen
import com.example.thornburydental.ui.clinic.RegisterPatientScreen
import com.example.thornburydental.ui.clinic.ScheduleScreen
import com.example.thornburydental.ui.clinic.TodayQueueScreen
import com.example.thornburydental.ui.onboarding.OnboardingWizardScreen
import com.example.thornburydental.ui.onboarding.WelcomeBrandScreen

enum class RootDestination {
    WELCOME,
    ONBOARDING_WIZARD,
    CLINIC
}

enum class AppDestination(val label: String, val icon: ImageVector) {
    TODAY("Today", Icons.Default.CalendarToday),
    PATIENTS("Patients", Icons.Default.Groups),
    CDS("Clinical AI", Icons.Default.Psychology),
    SCHEDULE("Schedule", Icons.Default.Event),
    PROFILE("Profile", Icons.Default.AccountCircle)
}

@Composable
fun MainNavigation() {
    val initialOnboardingDone = remember { DentalRepository.isOnboardingCompleted() }
    var rootDestination by remember {
        mutableStateOf(if (initialOnboardingDone) RootDestination.CLINIC else RootDestination.WELCOME)
    }
    var currentTab by remember { mutableStateOf(AppDestination.TODAY) }
    var activePatientId by remember { mutableStateOf<String?>(null) }
    var clinicalAiPatient by remember { mutableStateOf<Patient?>(null) }
    var prescriptionTargetPatient by remember { mutableStateOf<Patient?>(null) }
    var showRegisterPatientScreen by remember { mutableStateOf(false) }
    var reportPatientTarget by remember { mutableStateOf<Patient?>(null) }

    AnimatedContent(
        targetState = rootDestination,
        transitionSpec = {
            when {
                initialState == RootDestination.WELCOME && targetState == RootDestination.ONBOARDING_WIZARD -> {
                    (slideInHorizontally(
                        initialOffsetX = { fullWidth -> fullWidth },
                        animationSpec = tween(300, easing = FastOutSlowInEasing)
                    ) + fadeIn(animationSpec = tween(250))).togetherWith(
                        slideOutHorizontally(
                            targetOffsetX = { fullWidth -> -fullWidth / 4 },
                            animationSpec = tween(300, easing = FastOutSlowInEasing)
                        ) + fadeOut(animationSpec = tween(250))
                    ).apply {
                        targetContentZIndex = 1f
                    }
                }
                initialState == RootDestination.ONBOARDING_WIZARD && targetState == RootDestination.WELCOME -> {
                    (slideInHorizontally(
                        initialOffsetX = { fullWidth -> -fullWidth / 4 },
                        animationSpec = tween(300, easing = FastOutSlowInEasing)
                    ) + fadeIn(animationSpec = tween(250))).togetherWith(
                        slideOutHorizontally(
                            targetOffsetX = { fullWidth -> fullWidth },
                            animationSpec = tween(300, easing = FastOutSlowInEasing)
                        ) + fadeOut(animationSpec = tween(250))
                    ).apply {
                        targetContentZIndex = -1f
                    }
                }
                targetState == RootDestination.CLINIC -> {
                    (fadeIn(animationSpec = tween(350, easing = FastOutSlowInEasing)) + scaleIn(
                        initialScale = 0.95f,
                        animationSpec = tween(350, easing = FastOutSlowInEasing)
                    )).togetherWith(
                        fadeOut(animationSpec = tween(250, easing = FastOutSlowInEasing))
                    )
                }
                initialState == RootDestination.CLINIC && targetState == RootDestination.WELCOME -> {
                    fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(250))
                }
                else -> fadeIn(animationSpec = tween(250)) togetherWith fadeOut(animationSpec = tween(200))
            }
        },
        label = "RootDestinationTransition"
    ) { destination ->
        when (destination) {
            RootDestination.WELCOME -> {
                WelcomeBrandScreen(
                    onGetStarted = {
                        rootDestination = RootDestination.ONBOARDING_WIZARD
                    }
                )
            }
            RootDestination.ONBOARDING_WIZARD -> {
                OnboardingWizardScreen(
                    onOnboardingFinished = {
                        rootDestination = RootDestination.CLINIC
                    },
                    onCancelToWelcome = {
                        rootDestination = RootDestination.WELCOME
                    }
                )
            }
            RootDestination.CLINIC -> {
            val context = androidx.compose.ui.platform.LocalContext.current

            // Centralized tab click handler: handles pop-to-root and seamless branch transitions
            fun navigateToTab(destination: AppDestination) {
                if (currentTab == destination) {
                    // Reselecting active tab -> Pop to root
                    if (reportPatientTarget != null) {
                        reportPatientTarget = null
                    }
                    clinicalAiPatient = null
                    if (showRegisterPatientScreen) {
                        showRegisterPatientScreen = false
                    }
                    if (activePatientId != null) {
                        activePatientId = null
                    }
                } else {
                    // Switching tabs -> Dismiss child screens and switch branch
                    reportPatientTarget = null
                    clinicalAiPatient = null
                    showRegisterPatientScreen = false
                    activePatientId = null
                    currentTab = destination
                }
            }

            // Hierarchical Back Handling
            // 1. Report modal
            BackHandler(enabled = reportPatientTarget != null) {
                reportPatientTarget = null
            }

            // 2. Clinical AI child screen (depth 2)
            BackHandler(enabled = reportPatientTarget == null && clinicalAiPatient != null) {
                clinicalAiPatient = null
            }

            // 3. Register patient form (depth 1)
            BackHandler(enabled = reportPatientTarget == null && clinicalAiPatient == null && showRegisterPatientScreen) {
                showRegisterPatientScreen = false
            }

            // 4. Patient detail chart (depth 1)
            BackHandler(enabled = reportPatientTarget == null && clinicalAiPatient == null && !showRegisterPatientScreen && activePatientId != null) {
                activePatientId = null
            }

            // 5. Tab stack: Back from non-TODAY root tabs navigates to TODAY (depth 0)
            BackHandler(enabled = reportPatientTarget == null && clinicalAiPatient == null && !showRegisterPatientScreen && activePatientId == null && currentTab != AppDestination.TODAY) {
                currentTab = AppDestination.TODAY
            }

            // 6. Initial onboarding exit to welcome
            BackHandler(enabled = !initialOnboardingDone && reportPatientTarget == null && clinicalAiPatient == null && !showRegisterPatientScreen && activePatientId == null && currentTab == AppDestination.TODAY) {
                rootDestination = RootDestination.WELCOME
            }

            val windowSizeClass = rememberWindowWidthSizeClass()
            val isCompact = windowSizeClass == WindowWidthSizeClass.COMPACT

            CompositionLocalProvider(LocalWindowWidthSizeClass provides windowSizeClass) {
                @Composable
                fun ScreenContentHost(
                    modifier: Modifier = Modifier,
                    isCompact: Boolean = false
                ) {
                    val activeKey = when {
                        clinicalAiPatient != null -> "CLINICAL_AI"
                        showRegisterPatientScreen -> "REGISTER"
                        activePatientId != null -> "PATIENT_${activePatientId}"
                        else -> "TAB_${currentTab.name}"
                    }

                    AnimatedContent(
                        targetState = activeKey,
                        transitionSpec = {
                            val targetDepth = when {
                                targetState == "CLINICAL_AI" -> 2
                                targetState == "REGISTER" -> 1
                                targetState.startsWith("PATIENT_") -> 1
                                targetState.startsWith("TAB_") -> 0
                                else -> 0
                            }
                            val initialDepth = when {
                                initialState == "CLINICAL_AI" -> 2
                                initialState == "REGISTER" -> 1
                                initialState.startsWith("PATIENT_") -> 1
                                initialState.startsWith("TAB_") -> 0
                                else -> 0
                            }

                            when {
                                // PUSH: Moving deeper into hierarchy (e.g. Tab -> Register/Patient, or Patient -> Clinical AI)
                                targetDepth > initialDepth -> {
                                    (slideInHorizontally(
                                        initialOffsetX = { fullWidth -> fullWidth },
                                        animationSpec = tween(300, easing = FastOutSlowInEasing)
                                    ) + fadeIn(
                                        animationSpec = tween(250, easing = FastOutSlowInEasing)
                                    )).togetherWith(
                                        slideOutHorizontally(
                                            targetOffsetX = { fullWidth -> -fullWidth / 4 },
                                            animationSpec = tween(300, easing = FastOutSlowInEasing)
                                        ) + fadeOut(
                                            animationSpec = tween(250, easing = FastOutSlowInEasing)
                                        )
                                    ).apply {
                                        targetContentZIndex = 1f
                                    }
                                }

                                // POP: Returning up the hierarchy (e.g. Clinical AI -> Patient, or Patient/Register -> Tab)
                                targetDepth < initialDepth -> {
                                    (slideInHorizontally(
                                        initialOffsetX = { fullWidth -> -fullWidth / 4 },
                                        animationSpec = tween(300, easing = FastOutSlowInEasing)
                                    ) + fadeIn(
                                        animationSpec = tween(250, easing = FastOutSlowInEasing)
                                    )).togetherWith(
                                        slideOutHorizontally(
                                            targetOffsetX = { fullWidth -> fullWidth },
                                            animationSpec = tween(300, easing = FastOutSlowInEasing)
                                        ) + fadeOut(
                                            animationSpec = tween(250, easing = FastOutSlowInEasing)
                                        )
                                    ).apply {
                                        targetContentZIndex = -1f
                                    }
                                }

                                // SAME DEPTH: E.g., Register -> Patient after registration
                                initialState == "REGISTER" && targetState.startsWith("PATIENT_") -> {
                                    (slideInHorizontally(
                                        initialOffsetX = { fullWidth -> fullWidth },
                                        animationSpec = tween(300, easing = FastOutSlowInEasing)
                                    ) + fadeIn(
                                        animationSpec = tween(250, easing = FastOutSlowInEasing)
                                    )).togetherWith(
                                        slideOutHorizontally(
                                            targetOffsetX = { fullWidth -> -fullWidth / 4 },
                                            animationSpec = tween(300, easing = FastOutSlowInEasing)
                                        ) + fadeOut(
                                            animationSpec = tween(250, easing = FastOutSlowInEasing)
                                        )
                                    ).apply {
                                        targetContentZIndex = 1f
                                    }
                                }

                                // SAME DEPTH: Tab to Tab navigation
                                targetState.startsWith("TAB_") && initialState.startsWith("TAB_") -> {
                                    val targetTab = runCatching { AppDestination.valueOf(targetState.removePrefix("TAB_")) }.getOrNull()
                                    val initialTab = runCatching { AppDestination.valueOf(initialState.removePrefix("TAB_")) }.getOrNull()

                                    if (targetTab != null && initialTab != null && targetTab.ordinal != initialTab.ordinal) {
                                        val isForward = targetTab.ordinal > initialTab.ordinal
                                        val enterOffset = if (isForward) 0.15f else -0.15f
                                        val exitOffset = if (isForward) -0.15f else 0.15f

                                        (slideInHorizontally(
                                            initialOffsetX = { fullWidth -> (fullWidth * enterOffset).toInt() },
                                            animationSpec = tween(250, easing = FastOutSlowInEasing)
                                        ) + fadeIn(
                                            animationSpec = tween(250, easing = LinearOutSlowInEasing)
                                        )).togetherWith(
                                            slideOutHorizontally(
                                                targetOffsetX = { fullWidth -> (fullWidth * exitOffset).toInt() },
                                                animationSpec = tween(250, easing = FastOutSlowInEasing)
                                            ) + fadeOut(
                                                animationSpec = tween(200, easing = FastOutSlowInEasing)
                                            )
                                        )
                                    } else {
                                        fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(180))
                                    }
                                }

                                // Default fallback
                                else -> fadeIn(animationSpec = tween(250)) togetherWith fadeOut(animationSpec = tween(200))
                            }
                        },
                        modifier = modifier.fillMaxSize(),
                        label = "ScreenNavigationTransition"
                    ) { key ->
                        when {
                            key == "CLINICAL_AI" -> CdsCopilotScreen(
                                onBack = { clinicalAiPatient = null },
                                initialPatient = clinicalAiPatient
                            )
                            key == "REGISTER" -> {
                                RegisterPatientScreen(
                                    onBack = { showRegisterPatientScreen = false },
                                    onRegistered = { newPatient ->
                                        showRegisterPatientScreen = false
                                        activePatientId = newPatient.id
                                    }
                                )
                            }
                            key.startsWith("PATIENT_") -> {
                                val pId = key.removePrefix("PATIENT_")
                                PatientDetailChartScreen(
                                    patientId = pId,
                                    onBack = { activePatientId = null },
                                    onOpenIssuePrescription = { p -> prescriptionTargetPatient = p },
                                    onOpenAddReportScreen = { p -> reportPatientTarget = p },
                                    onOpenClinicalAi = { p -> clinicalAiPatient = p }
                                )
                            }
                            key.startsWith("TAB_") -> {
                                val tabName = key.removePrefix("TAB_")
                                val dest = runCatching { AppDestination.valueOf(tabName) }.getOrDefault(currentTab)
                                val tabModifier = if (isCompact) {
                                    Modifier.padding(bottom = 96.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
                                } else {
                                    Modifier
                                }
                                when (dest) {
                                    AppDestination.TODAY -> TodayQueueScreen(
                                        modifier = tabModifier,
                                        onOpenPatientChart = { patientId -> activePatientId = patientId }
                                    )
                                    AppDestination.PATIENTS -> PatientRosterScreen(
                                        modifier = tabModifier,
                                        onSelectPatient = { patientId -> activePatientId = patientId },
                                        onNavigateToRegisterPatient = { showRegisterPatientScreen = true }
                                    )
                                    AppDestination.CDS -> CdsCopilotScreen(
                                        modifier = tabModifier,
                                        onBack = { currentTab = AppDestination.TODAY }
                                    )
                                    AppDestination.SCHEDULE -> ScheduleScreen(
                                        modifier = tabModifier,
                                        onOpenPatientChart = { patientId -> activePatientId = patientId },
                                        onNavigateToRegisterPatient = { showRegisterPatientScreen = true }
                                    )
                                    AppDestination.PROFILE -> ProfileScreen(
                                        modifier = tabModifier,
                                        onSignOut = { rootDestination = RootDestination.WELCOME }
                                    )
                                }
                            }
                            else -> {
                                val tabModifier = if (isCompact) {
                                    Modifier.padding(bottom = 96.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
                                } else {
                                    Modifier
                                }
                                TodayQueueScreen(
                                    modifier = tabModifier,
                                    onOpenPatientChart = { patientId -> activePatientId = patientId }
                                )
                            }
                        }
                    }
                }

                val isChildScreen = activePatientId != null || showRegisterPatientScreen || clinicalAiPatient != null

                if (isCompact) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = ThornburyCanvas,
                        contentWindowInsets = WindowInsets.statusBars
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            ScreenContentHost(
                                modifier = Modifier.fillMaxSize(),
                                isCompact = true
                            )

                            AnimatedVisibility(
                                visible = !isChildScreen,
                                enter = slideInVertically(
                                    initialOffsetY = { it },
                                    animationSpec = tween(280, easing = FastOutSlowInEasing)
                                ) + fadeIn(animationSpec = tween(200)),
                                exit = slideOutVertically(
                                    targetOffsetY = { it },
                                    animationSpec = tween(240, easing = FastOutSlowInEasing)
                                ) + fadeOut(animationSpec = tween(180)),
                                modifier = Modifier.align(Alignment.BottomCenter)
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .navigationBarsPadding()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    shape = RoundedCornerShape(28.dp),
                                    color = ThornburySurfaceCard,
                                    tonalElevation = 4.dp,
                                    shadowElevation = 8.dp,
                                    border = BorderStroke(1.dp, ThornburyHairline)
                                ) {
                                    NavigationBar(
                                        containerColor = Color.Transparent,
                                        contentColor = ThornburyInk,
                                        tonalElevation = 0.dp,
                                        windowInsets = WindowInsets(0, 0, 0, 0),
                                        modifier = Modifier.height(72.dp)
                                    ) {
                                        AppDestination.values().forEach { destination ->
                                            val isSelected = currentTab == destination
                                            NavigationBarItem(
                                                selected = isSelected,
                                                onClick = { navigateToTab(destination) },
                                                icon = {
                                                    Icon(
                                                        imageVector = destination.icon,
                                                        contentDescription = destination.label,
                                                        modifier = Modifier.size(if (isSelected) 22.dp else 20.dp)
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        text = destination.label,
                                                        maxLines = 1,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                            fontSize = 11.sp
                                                        )
                                                    )
                                                },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = ThornburyPrimary,
                                                    selectedTextColor = ThornburyPrimaryText,
                                                    unselectedIconColor = ThornburyMuted,
                                                    unselectedTextColor = ThornburyMuted,
                                                    indicatorColor = ThornburyPrimaryWash
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Tablet & Wide Screen Navigation Rail layout
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ThornburyCanvas)
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(96.dp),
                            color = ThornburySurfaceSoft,
                            tonalElevation = 2.dp,
                            border = BorderStroke(1.dp, ThornburyHairlineSoft)
                        ) {
                            NavigationRail(
                                containerColor = Color.Transparent,
                                contentColor = ThornburyInk,
                                header = {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(top = 20.dp, bottom = 16.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = ThornburyPrimaryWash,
                                            border = BorderStroke(1.dp, ThornburyPrimary.copy(alpha = 0.25f))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MedicalServices,
                                                contentDescription = "Practix",
                                                tint = ThornburyPrimary,
                                                modifier = Modifier
                                                    .padding(10.dp)
                                                    .size(24.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "PRACTIX",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Black,
                                                letterSpacing = 1.4.sp
                                            ),
                                            color = ThornburyInk
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                Spacer(modifier = Modifier.weight(1f))
                                AppDestination.values().forEach { destination ->
                                    val isSelected = currentTab == destination
                                    NavigationRailItem(
                                        selected = isSelected,
                                        onClick = { navigateToTab(destination) },
                                        icon = {
                                            Icon(
                                                imageVector = destination.icon,
                                                contentDescription = destination.label,
                                                modifier = Modifier.size(if (isSelected) 22.dp else 20.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = destination.label,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            )
                                        },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = ThornburyPrimary,
                                            selectedTextColor = ThornburyPrimaryText,
                                            unselectedIconColor = ThornburyMuted,
                                            unselectedTextColor = ThornburyMuted,
                                            indicatorColor = ThornburyPrimaryWash
                                        ),
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1.5f))
                            }
                        }
                        ScreenContentHost(
                            modifier = Modifier.weight(1f),
                            isCompact = false
                        )
                    }
                }
            }

            // Modal prescribing dialog
            prescriptionTargetPatient?.let { patient ->
                IssuePrescriptionDialog(
                    patient = patient,
                    onDismiss = { prescriptionTargetPatient = null },
                    onSuccess = { prescriptionTargetPatient = null }
                )
            }

            // Modal Add Report Dialog (if ever invoked globally)
            reportPatientTarget?.let { patient ->
                AddReportDialog(
                    patient = patient,
                    onDismiss = { reportPatientTarget = null },
                    onSave = { kind, title, clinician, summary, attachments ->
                        DentalRepository.addReport(
                            patientId = patient.id,
                            kind = kind,
                            title = title,
                            summary = summary,
                            clinicianName = clinician,
                            attachments = attachments
                        )
                        reportPatientTarget = null
                    }
                )
            }
        }
    }
}
}
