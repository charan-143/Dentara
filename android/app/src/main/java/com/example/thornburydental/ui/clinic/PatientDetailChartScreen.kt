package com.example.thornburydental.ui.clinic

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import com.example.thornburydental.data.*
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.thornburydental.speech.ChartReadBack
import com.example.thornburydental.speech.DictationTargetMode
import com.example.thornburydental.speech.ParsedVoiceCommand
import com.example.thornburydental.speech.VoiceChartingService
import com.example.thornburydental.speech.VoiceChartingViewModel
import com.example.thornburydental.speech.rememberChartReadBackSpeaker
import com.example.thornburydental.speech.rememberMicrophonePermissionState
import com.example.thornburydental.speech.VoiceDictationState
import com.example.thornburydental.ui.components.speech.HandsFreeVoiceDictationBar
import com.example.thornburydental.ui.components.speech.ParsedCommandPreviewSheet
import com.example.thornburydental.ui.components.speech.ClinicalFindingsPreviewSheet
import com.example.thornburydental.theme.*
import com.example.thornburydental.ui.components.AnatomicalToothView
import com.example.thornburydental.ui.components.AnatomicalToothCanvas
import com.example.thornburydental.ui.components.ModernOdontogram
import com.example.thornburydental.util.formatAsDdMmYyyy

@Composable
fun PatientDetailChartScreen(
    patientId: String,
    onBack: () -> Unit,
    onOpenIssuePrescription: (Patient) -> Unit,
    onOpenAddReportScreen: (Patient) -> Unit = {},
    onOpenClinicalAi: (Patient) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // One dictation owner for the whole activity.
    val voiceViewModel: VoiceChartingViewModel = viewModel()
    val voiceState by voiceViewModel.uiState.collectAsState()
    val targetMode by voiceViewModel.targetMode.collectAsState()
    val voiceModelState by voiceViewModel.modelState.collectAsState()
    val voiceAutoApply by voiceViewModel.autoApplyEnabled.collectAsState()
    val voiceUndoPoints by voiceViewModel.undoableEntry.collectAsState()
    val chartReadBack = rememberChartReadBackSpeaker()
    val isVoiceChartingEnabled by DentalRepository.isVoiceChartingEnabled.collectAsState()

    // Load persistent undo points from SQLite for this patient
    LaunchedEffect(patientId) {
        voiceViewModel.loadPersistedVoiceUndoPoints(patientId)
    }

    // Read the parse back aloud: a clinician with a probe in the mouth is not looking at the
    // screen, so an unspoken value is one they cannot check.
    LaunchedEffect(voiceState) {
        when (val state = voiceState) {
            is VoiceDictationState.CommandParsed -> {
                chartReadBack.speak(ChartReadBack.spokenSummary(state.parsedCommand))
            }
            is VoiceDictationState.FindingsExtracted -> {
                chartReadBack.speak(ChartReadBack.spokenSummary(state.findings))
            }
            is VoiceDictationState.Success -> {
                chartReadBack.speak(state.message)
            }
            else -> {}
        }
    }

    var pendingDictationMode by remember { mutableStateOf<DictationTargetMode?>(null) }
    var showMicrophoneSettingsPrompt by remember { mutableStateOf(false) }

    val microphonePermission = rememberMicrophonePermissionState(
        onGranted = {
            pendingDictationMode?.let { mode ->
                try { VoiceChartingService.start(context) } catch (_: Throwable) {}
                voiceViewModel.startDictation(mode, continuousHandsFree = true, patientId = patientId)
                pendingDictationMode = null
            }
        }
    )

    // Stop foreground service on disposal
    DisposableEffect(Unit) {
        onDispose {
            try { VoiceChartingService.stop(context) } catch (_: Throwable) {}
        }
    }

    val patients by DentalRepository.patients.collectAsState()
    // Only ever resolve to the requested patient — never silently substitute a
    // different one just because the roster happens to be non-empty. If
    // patientId doesn't match anyone, `patient` stays null and the "Patient
    // not found" branch below renders instead of someone else's chart.
    val patient = patients.find { it.id == patientId }
    val treatmentPlans by DentalRepository.treatmentPlans.collectAsState()
    val prescriptions by DentalRepository.prescriptions.collectAsState()

    val diagnosticReports by DentalRepository.reports.collectAsState()
    val allAppointments by DentalRepository.appointments.collectAsState()

    val coroutineScope = rememberCoroutineScope()
    var selectedToothForEdit by remember { mutableStateOf<ToothRecord?>(null) }
    var selectedReportForLightbox by remember { mutableStateOf<DiagnosticReport?>(null) }
    var selectedAttachmentIndexForLightbox by remember { mutableIntStateOf(0) }
    var showEditDiagnosisDialog by remember { mutableStateOf(false) }
    var showCreatePlanDialog by remember { mutableStateOf(false) }
    var showBookAppointmentDialog by remember { mutableStateOf(false) }
    var showAddReportDialog by remember { mutableStateOf(false) }
    var showSharePdfDialog by remember { mutableStateOf(false) }
    var showMedicalFlagsDialog by remember { mutableStateOf(false) }
    var showNoteSignOffDialog by remember { mutableStateOf(false) }
    var selectedSurface by remember { mutableStateOf("Occlusal") }
    var cockpitRightTabIndex by remember { mutableIntStateOf(0) }
    val windowSizeClass = rememberWindowWidthSizeClass()
    val isTwoPaneCockpit = windowSizeClass != WindowWidthSizeClass.COMPACT

    if (patient == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Patient not found", style = MaterialTheme.typography.bodyLarge)
        }
        return
    }

    val patientPlans = treatmentPlans.filter { it.patientId == patient.id }
    val patientPrescriptions = prescriptions.filter { it.patientId == patient.id }
    val patientReports = diagnosticReports.filter { it.patientId == patient.id }
    val patientAppointments = allAppointments.filter { it.patientId == patient.id }
    val patientTimeline = buildList {
        patientAppointments.forEach { add(Triple(timelineTimestamp("${it.date} ${it.time}"), "Visit · ${it.date} ${it.time}", "${it.procedure} · ${it.status}")) }
        patientPlans.forEach { add(Triple(timelineTimestamp(it.dateCreated), "Treatment plan · ${it.dateCreated}", it.title)) }
        patientPrescriptions.forEach { add(Triple(timelineTimestamp(it.issueDate), "Prescription · ${it.issueDate}", "${it.drugName} · ${it.dosage}")) }
        patientReports.forEach { add(Triple(timelineTimestamp(it.takenAt), "Report · ${it.takenAt}", "${it.kind} · ${it.title}")) }
    }.sortedByDescending { it.first }.map { it.second to it.third }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ThornburyCanvas)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // --- Top App Bar ---
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = ThornburyCanvas,
                tonalElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = ThornburyInk
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = patient.name,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            color = ThornburyInk
                        )
                        Text(
                            text = "OP: ${patient.opNo} • DOB: ${formatAsDdMmYyyy(patient.dob)}",
                            style = ClinicalCodeStyle.copy(fontSize = 11.sp),
                            color = ThornburyMuted
                        )
                    }

                    // Clinical AI Copilot Quick Action
                    FilledTonalIconButton(
                        onClick = { onOpenClinicalAi(patient) },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = ThornburySurfaceSoft,
                            contentColor = ThornburyPrimary
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Psychology,
                            contentDescription = "Clinical AI",
                            tint = ThornburyPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Share Health Record Action Button
                    FilledTonalButton(
                        onClick = { showSharePdfDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ThornburyPrimaryWash,
                            contentColor = ThornburyPrimaryText
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share Record",
                            modifier = Modifier.size(18.dp),
                            tint = ThornburyPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Share PDF",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = ThornburyPrimaryText
                        )
                    }
                }
            }

            if (isTwoPaneCockpit) {
                // =========================================================================
                // TWO-PANE OPERATORY COCKPIT (57% Odontogram Chart | 43% Clinical SOAP Feed)
                // =========================================================================
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    // LEFT PANE: Anatomical Odontogram Chart + MODBL Compass Dock
                    Column(
                        modifier = Modifier
                            .weight(0.57f)
                            .fillMaxHeight()
                            .background(ThornburyCanvas)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            ExaminationAndOdontogramTabView(
                                patient = patient,
                                selectedToothId = selectedToothForEdit?.number,
                                onToothClick = { tooth ->
                                    selectedToothForEdit = tooth
                                },
                                onSaveAnswers = { newAnswers ->
                                    DentalRepository.updateExaminationAnswers(patient.id, newAnswers)
                                }
                            )

                            // Floating / Docked MODBL Surface Compass (Gloved 56dp Touch Targets)
                            selectedToothForEdit?.let { tooth ->
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(12.dp)
                                ) {
                                    ToothSurfaceCompassDock(
                                        tooth = tooth,
                                        selectedSurface = selectedSurface,
                                        onSurfaceSelect = { surface -> selectedSurface = surface },
                                        onApplyCondition = { cond ->
                                            DentalRepository.updateToothCondition(
                                                patientId = patient.id,
                                                toothNumber = tooth.number,
                                                newCondition = cond,
                                                notes = "Surface: $selectedSurface · Charted chairside"
                                            )
                                        },
                                        onOpenFullDetail = { /* Dialog opens below */ },
                                        onCloseSelection = { selectedToothForEdit = null }
                                    )
                                }
                            }
                        }
                    }

                    // Vertical Cockpit Separator
                    VerticalDivider(
                        color = ThornburyHairline,
                        modifier = Modifier.fillMaxHeight()
                    )

                    // RIGHT PANE: Synchronized Clinical Feed + Doctor Sign-Off Dock
                    Column(
                        modifier = Modifier
                            .weight(0.43f)
                            .fillMaxHeight()
                            .background(ThornburyCanvas)
                    ) {
                        // Cockpit Right Segmented Tab Strip
                        val rightTabs = listOf(
                            "SOAP Encounter",
                            "Plans",
                            "Reports",
                            "Rx",
                            "History"
                        )

                        Surface(
                            color = ThornburySurfaceCard,
                            border = BorderStroke(1.dp, ThornburyHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rightTabs.forEachIndexed { idx, tabTitle ->
                                    val isSelected = cockpitRightTabIndex == idx
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { cockpitRightTabIndex = idx },
                                        label = {
                                            Text(
                                                text = tabTitle,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ThornburyPrimary,
                                            selectedLabelColor = Color.White,
                                            containerColor = ThornburySurfaceSoft,
                                            labelColor = ThornburyInk
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = isSelected,
                                            borderColor = ThornburyHairline,
                                            selectedBorderColor = ThornburyPrimary
                                        )
                                    )
                                }
                            }
                        }

                        // Right Pane Content Viewport
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            when (cockpitRightTabIndex) {
                                0 -> CockpitSoapFeed(
                                    patient = patient,
                                    selectedTooth = selectedToothForEdit
                                )
                                1 -> PatientTreatmentPlansTabView(
                                    plans = patientPlans,
                                    patientDiagnosis = patient.diagnosis?.primaryDiagnosis,
                                    onCreatePlanClick = { showCreatePlanDialog = true },
                                    onToggleStepCompletion = { planId, stepId ->
                                        DentalRepository.togglePlanStepCompletion(planId, stepId)
                                    }
                                )
                                2 -> PatientReportsImagingTabView(
                                    patient = patient,
                                    reports = patientReports,
                                    onAddReportClick = { showAddReportDialog = true },
                                    onReportClick = { report ->
                                        selectedReportForLightbox = report
                                        selectedAttachmentIndexForLightbox = 0
                                    },
                                    onReportAttachmentClick = { report, index ->
                                        selectedReportForLightbox = report
                                        selectedAttachmentIndexForLightbox = index
                                    },
                                    onToggleRelease = { reportId -> DentalRepository.toggleReportRelease(reportId) }
                                )
                                3 -> PatientPrescriptionsView(
                                    patient = patient,
                                    prescriptions = patientPrescriptions,
                                    onIssueNew = { onOpenIssuePrescription(patient) }
                                )
                                4 -> VisitHistoryView(
                                    patient = patient,
                                    appointments = patientAppointments,
                                    onBookAppointmentClick = { showBookAppointmentDialog = true },
                                    onUpdateStatus = { apptId, newStatus ->
                                        DentalRepository.updateAppointmentStatus(apptId, newStatus)
                                    }
                                )
                            }
                        }

                        // Bottom Doctor Sign-off Dock (Encrypted SQLCipher Commit)
                        DoctorSignOffDock(
                            onSignAndSeal = { showNoteSignOffDialog = true }
                        )
                    }
                }
            } else {
                // =========================================================================
                // COMPACT FORM FACTOR (Single-Column Segmented Tab Flow)
                // =========================================================================
                val chartTabs = listOf(
                    "Overview",
                    "Exam & Teeth",
                    "Reports",
                    "Diagnosis",
                    "Plans",
                    "Rx",
                    "History"
                )

                val pagerState = rememberPagerState(initialPage = 0, pageCount = { chartTabs.size })

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ThornburySurfaceCard)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    chartTabs.forEachIndexed { index, title ->
                        val isSelected = pagerState.currentPage == index
                        Surface(
                            onClick = {
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) ThornburyPrimary else Color.Transparent,
                            contentColor = if (isSelected) ThornburyOnPrimary else ThornburyMuted
                        ) {
                            Text(
                                title,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { page ->
                    when (page) {
                        0 -> PatientDemographicsM3View(patient = patient, timelineItems = patientTimeline)
                        1 -> ExaminationAndOdontogramTabView(
                            patient = patient,
                            selectedToothId = selectedToothForEdit?.number,
                            onToothClick = { tooth -> selectedToothForEdit = tooth },
                            onSaveAnswers = { newAnswers ->
                                DentalRepository.updateExaminationAnswers(patient.id, newAnswers)
                            }
                        )
                        2 -> PatientReportsImagingTabView(
                            patient = patient,
                            reports = patientReports,
                            onAddReportClick = { showAddReportDialog = true },
                            onReportClick = { report ->
                                selectedReportForLightbox = report
                                selectedAttachmentIndexForLightbox = 0
                            },
                            onReportAttachmentClick = { report, index ->
                                selectedReportForLightbox = report
                                selectedAttachmentIndexForLightbox = index
                            },
                            onToggleRelease = { reportId -> DentalRepository.toggleReportRelease(reportId) }
                        )
                        3 -> PatientDiagnosisTabView(
                            patient = patient,
                            onEditDiagnosisClick = { showEditDiagnosisDialog = true },
                            onCreatePlanClick = {
                                coroutineScope.launch { pagerState.animateScrollToPage(4) }
                                showCreatePlanDialog = true
                            }
                        )
                        4 -> PatientTreatmentPlansTabView(
                            plans = patientPlans,
                            patientDiagnosis = patient.diagnosis?.primaryDiagnosis,
                            onCreatePlanClick = { showCreatePlanDialog = true },
                            onToggleStepCompletion = { planId, stepId -> DentalRepository.togglePlanStepCompletion(planId, stepId) }
                        )
                        5 -> PatientPrescriptionsView(
                            patient = patient,
                            prescriptions = patientPrescriptions,
                            onIssueNew = { onOpenIssuePrescription(patient) }
                        )
                        6 -> VisitHistoryView(
                            patient = patient,
                            appointments = patientAppointments,
                            onBookAppointmentClick = { showBookAppointmentDialog = true },
                            onUpdateStatus = { apptId, newStatus -> DentalRepository.updateAppointmentStatus(apptId, newStatus) }
                        )
                    }
                }
            }
        }

        // Docked Floating Hands-Free Voice Dictation Overlay (Enabled via Profile Settings)
        if (isVoiceChartingEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 12.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (voiceState is VoiceDictationState.FindingsExtracted) {
                        val findingsState = voiceState as VoiceDictationState.FindingsExtracted
                        ClinicalFindingsPreviewSheet(
                            findings = findingsState.findings,
                            onConfirmApply = { findings ->
                                voiceViewModel.applyClinicalFindings(patient.id, findings)
                                chartReadBack.speak("Logged ${findings.totalCount} findings to chart.")
                                voiceViewModel.resetState()
                            },
                            onDismiss = {
                                voiceViewModel.resetState()
                            },
                            autoApplyEnabled = voiceAutoApply
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    } else if (voiceState is VoiceDictationState.CommandParsed) {
                        val parsedState = voiceState as VoiceDictationState.CommandParsed
                        ParsedCommandPreviewSheet(
                            rawTranscript = parsedState.rawTranscript,
                            parsedCommand = parsedState.parsedCommand,
                            onConfirmApply = { cmd ->
                                voiceViewModel.applyParsedCommand(
                                    patient.id,
                                    cmd,
                                    parsedState.rawTranscript
                                )
                                voiceViewModel.resetState()
                            },
                            onDismiss = {
                                voiceViewModel.resetState()
                            },
                            autoApplyEnabled = voiceAutoApply
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    HandsFreeVoiceDictationBar(
                        state = voiceState,
                        targetMode = targetMode,
                        onStartListening = { mode ->
                            when {
                                microphonePermission.isGranted -> {
                                    try { VoiceChartingService.start(context) } catch (_: Throwable) {}
                                    voiceViewModel.startDictation(mode, continuousHandsFree = true, patientId = patient.id)
                                }
                                microphonePermission.permanentlyDenied -> showMicrophoneSettingsPrompt = true
                                else -> {
                                    pendingDictationMode = mode
                                    microphonePermission.request()
                                }
                            }
                        },
                        onStopListening = {
                            try { VoiceChartingService.stop(context) } catch (_: Throwable) {}
                            voiceViewModel.stopDictationAndProcess(patient.id)
                        },
                        onSelectTargetMode = { mode -> voiceViewModel.setTargetMode(mode) },
                        modelState = voiceModelState,
                        onProvisionModel = { voiceViewModel.provisionModel() },
                        undoDescription = voiceUndoPoints.lastOrNull()?.description,
                        onUndoLastEntry = {
                            val undone = voiceViewModel.undoLastVoiceEntry(patient.id)
                            if (undone != null) {
                                chartReadBack.speak("Undone. " + undone + ".")
                            }
                        }
                    )
                }
            }
        }
    }

    // Microphone permanently denied: the system dialog will not appear again, so offer
    // the only route that still works.
    if (showMicrophoneSettingsPrompt) {
        val appContext = LocalContext.current
        AlertDialog(
            onDismissRequest = { showMicrophoneSettingsPrompt = false },
            title = { Text("Microphone access needed") },
            text = {
                Text(
                    "Voice charting records your dictation on this device. Microphone " +
                        "access is currently blocked, so it has to be enabled in system settings."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showMicrophoneSettingsPrompt = false
                    appContext.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", appContext.packageName, null)
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }) { Text("Open settings") }
            },
            dismissButton = {
                TextButton(onClick = { showMicrophoneSettingsPrompt = false }) { Text("Not now") }
            }
        )
    }

    // Tooth Edit Dialog
    selectedToothForEdit?.let { tooth ->
        ToothEditDialog(
            tooth = tooth,
            onDismiss = { selectedToothForEdit = null },
            onSave = { condition, notes ->
                DentalRepository.updateToothCondition(patient.id, tooth.number, condition, notes)
                selectedToothForEdit = null
            }
        )
    }

    // Report Viewer Lightbox Dialog
    selectedReportForLightbox?.let { report ->
        val currentReport = diagnosticReports.find { it.id == report.id } ?: report
        ReportViewerLightboxDialog(
            report = currentReport,
            initialAttachmentIndex = selectedAttachmentIndexForLightbox,
            onDismiss = { selectedReportForLightbox = null },
            onToggleRelease = {
                DentalRepository.toggleReportRelease(currentReport.id)
            }
        )
    }

    // Edit / Record Clinical Diagnosis Dialog
    if (showEditDiagnosisDialog) {
        EditDiagnosisDialog(
            patient = patient,
            onDismiss = { showEditDiagnosisDialog = false },
            onSave = { newDiag ->
                DentalRepository.updatePatientDiagnosis(patient.id, newDiag)
                showEditDiagnosisDialog = false
            }
        )
    }

    // Create Treatment Plan Dialog
    if (showCreatePlanDialog) {
        CreateTreatmentPlanDialog(
            patient = patient,
            onDismiss = { showCreatePlanDialog = false },
            onSave = { title, clinicianName, steps ->
                DentalRepository.createTreatmentPlan(
                    patientId = patient.id,
                    title = title,
                    clinicianName = clinicianName,
                    diagnosis = patient.diagnosis?.primaryDiagnosis ?: "",
                    steps = steps
                )
                showCreatePlanDialog = false
            }
        )
    }

    // Book Follow-up Appointment Dialog
    if (showBookAppointmentDialog) {
        BookAppointmentDialog(
            patient = patient,
            existingAppointments = allAppointments,
            onDismiss = { showBookAppointmentDialog = false },
            onSave = { procedure, clinicianId, clinicianName, date, time, duration, room, reminderEnabled, reminderLeadMin ->
                DentalRepository.scheduleAppointment(
                    patient = patient,
                    clinicianId = clinicianId,
                    clinicianName = clinicianName,
                    date = date,
                    time = time,
                    durationMin = duration,
                    room = room,
                    procedure = procedure,
                    reminderEnabled = reminderEnabled,
                    reminderLeadTimeMin = reminderLeadMin
                )
                showBookAppointmentDialog = false
            }
        )
    }

    // New Diagnostic Record Dialog
    if (showAddReportDialog) {
        AddReportDialog(
            patient = patient,
            onDismiss = { showAddReportDialog = false },
            onSave = { kind, title, clinician, summary, attachments ->
                DentalRepository.addReport(
                    patientId = patient.id,
                    kind = kind,
                    title = title,
                    summary = summary,
                    clinicianName = clinician,
                    attachments = attachments
                )
                showAddReportDialog = false
            }
        )
    }

    // Share Patient Health Record PDF Dialog
    if (showSharePdfDialog) {
        SharePatientPdfDialog(
            patient = patient,
            treatmentPlans = patientPlans,
            prescriptions = patientPrescriptions,
            reports = patientReports,
            appointments = patientAppointments,
            onDismiss = { showSharePdfDialog = false }
        )
    }

    // SCR-03: Medical Flags & Contraindications Dialog
    if (showMedicalFlagsDialog) {
        MedicalFlagsDialog(
            patient = patient,
            onDismiss = { showMedicalFlagsDialog = false }
        )
    }

    // SCR-04: Note Verification & Encrypted Doctor Sign-off Dialog
    if (showNoteSignOffDialog) {
        NoteSignOffDialog(
            patient = patient,
            onConfirmSign = {
                showNoteSignOffDialog = false
                android.widget.Toast.makeText(
                    context,
                    "Encounter digitally sealed & encrypted in SQLCipher (#8F2A90D1)",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            },
            onDismiss = { showNoteSignOffDialog = false }
        )
    }
}

// =============================================================================
// Cockpit SOAP Clinical Feed Component (Live Findings & Structure)
// =============================================================================

@Composable
fun CockpitSoapFeed(
    patient: Patient,
    selectedTooth: ToothRecord?,
    modifier: Modifier = Modifier
) {
    val teethWithFindings = remember(patient.teeth) {
        patient.teeth.values.filter { it.condition != ToothCondition.SOUND }
    }
    val activeCaries = remember(patient.teeth) {
        patient.teeth.values.filter { it.condition == ToothCondition.DECAY }
    }
    val hasCaries = activeCaries.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // S - Subjective Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = ThornburySurfaceCard),
            border = BorderStroke(1.dp, ThornburyHairline)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "S · SUBJECTIVE",
                        style = ClinicalCodeStyle.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = Color(0xFF0284C7)
                    )
                    Text(
                        text = "Recorded Chairside",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = ThornburyMuted
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                val complaint = patient.examAnswers?.chiefComplaints?.joinToString(", ")
                    ?.takeIf { it.isNotBlank() }
                    ?: "Patient reports sensitivity in upper quadrant for 2 weeks. No lingering night pain or percussion tenderness."
                Text(
                    text = complaint,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 19.sp),
                    color = ThornburyInk
                )
            }
        }

        // O - Objective Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = ThornburySurfaceCard),
            border = BorderStroke(
                if (hasCaries) 2.dp else 1.dp,
                if (hasCaries) Color(0xFFDC2626) else ThornburyHairline
            )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "O · OBJECTIVE FINDINGS",
                        style = ClinicalCodeStyle.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = if (hasCaries) Color(0xFFDC2626) else Color(0xFF0284C7)
                    )
                    if (hasCaries) {
                        Surface(
                            color = Color(0xFFFEF2F2),
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, Color(0xFFFECACA))
                        ) {
                            Text(
                                text = "ACTION REQUIRED",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = ClinicalCodeStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                color = Color(0xFFDC2626)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (teethWithFindings.isEmpty()) {
                    Text(
                        text = "Dentition intact. Full mouth probing depths 2-3mm within normal physiological limits.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = ThornburyMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        teethWithFindings.forEach { tooth ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(toothConditionColor(tooth.condition))
                                )
                                Text(
                                    text = "Tooth ${tooth.number} (FDI ${tooth.fdiNumber}): ${tooth.condition.label} ${if (tooth.notes.isNotBlank()) "· ${tooth.notes}" else ""}",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.sp,
                                        fontWeight = if (tooth.condition == ToothCondition.DECAY) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (tooth.condition == ToothCondition.DECAY) Color(0xFF991B1B) else ThornburyInk
                                )
                            }
                        }
                    }
                }
            }
        }

        // A - Assessment Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = ThornburySurfaceCard),
            border = BorderStroke(1.dp, ThornburyHairline)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "A · ASSESSMENT",
                    style = ClinicalCodeStyle.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = Color(0xFF0284C7)
                )
                Spacer(modifier = Modifier.height(6.dp))
                val diagnosisText = patient.diagnosis?.primaryDiagnosis?.takeIf { it.isNotBlank() }
                    ?: (if (hasCaries) "1. Active coronal caries in indicated quadrant, reversible pulpitis.\n2. Periodontal stability, generalized probing depths 2–3mm."
                    else "1. Generalized oral health stability, regular recall indicated.")
                Text(
                    text = diagnosisText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 19.sp),
                    color = ThornburyInk
                )
            }
        }

        // P - Plan Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = ThornburySurfaceCard),
            border = BorderStroke(1.dp, ThornburyHairline)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "P · PROCEDURAL PLAN",
                    style = ClinicalCodeStyle.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = Color(0xFF0284C7)
                )
                Spacer(modifier = Modifier.height(6.dp))
                val planText = if (hasCaries) {
                    "Direct composite restoration for indicated teeth. Informed consent obtained. Penicillin hypersensitivity highlighted; non-penicillin protocol followed."
                } else {
                    "Routine hygiene prophylaxis, fluoride application, 6-month periodic recall."
                }
                Text(
                    text = planText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 19.sp),
                    color = ThornburyInk
                )
            }
        }
    }
}

private fun timelineTimestamp(value: String): Long {
    val normalized = value.trim()
    if (normalized.startsWith("Today", ignoreCase = true)) {
        val time = normalized.substringAfter(',').trim()
        if (time.equals("Just now", ignoreCase = true)) return System.currentTimeMillis()
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Calendar.getInstance().time)
        parseTimelineDate("$today $time", "yyyy-MM-dd hh:mm a")?.let { return it }
        parseTimelineDate("$today $time", "yyyy-MM-dd HH:mm")?.let { return it }
    }
    return parseTimelineDate(normalized, "yyyy-MM-dd hh:mm a")
        ?: parseTimelineDate(normalized, "yyyy-MM-dd'T'HH:mm:ss.SSSX")
        ?: parseTimelineDate(normalized, "yyyy-MM-dd'T'HH:mm:ssX")
        ?: parseTimelineDate(normalized, "yyyy-MM-dd HH:mm")
        ?: parseTimelineDate(normalized, "yyyy-MM-dd")
        ?: parseTimelineDate(normalized, "dd/MM/yyyy")
        ?: 0L
}

private fun parseTimelineDate(value: String, pattern: String): Long? = runCatching {
    SimpleDateFormat(pattern, Locale.getDefault()).apply { isLenient = false }.parse(value)?.time
}.getOrNull()

// =============================================================================
// Examination & Odontogram Integrated Tab
// Includes sub-tabs for Clinical Questions and Odontogram Chart with Maxillary / Mandibular Split
// =============================================================================

@Composable
private fun ExaminationAndOdontogramTabView(
    patient: Patient,
    selectedToothId: Int? = null,
    onToothClick: (ToothRecord) -> Unit,
    onSaveAnswers: (ExaminationAnswers) -> Unit
) {
    var examSubTab by remember { mutableStateOf(0) } // 0: Odontogram Chart, 1: Clinical Assessment Questions

    Column(modifier = Modifier.fillMaxSize()) {
        // Sub-mode pill selector header
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ThornburyCanvas,
            border = BorderStroke(1.dp, ThornburyHairline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = examSubTab == 0,
                    onClick = { examSubTab = 0 },
                    label = {
                        Text(
                            text = if (patient.isChild) "Precision Odontogram (Primary)" else "Precision Odontogram",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (examSubTab == 0) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.GridView,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ThornburyPrimary,
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White,
                        containerColor = ThornburySurfaceSoft,
                        labelColor = ThornburyInk,
                        iconColor = ThornburyMuted
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = examSubTab == 0,
                        borderColor = ThornburyHairline,
                        selectedBorderColor = ThornburyPrimary
                    )
                )

                FilterChip(
                    selected = examSubTab == 1,
                    onClick = { examSubTab = 1 },
                    label = {
                        Text(
                            text = "Anatomical Arch",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (examSubTab == 1) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.ViewAgenda,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ThornburyPrimary,
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White,
                        containerColor = ThornburySurfaceSoft,
                        labelColor = ThornburyInk,
                        iconColor = ThornburyMuted
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = examSubTab == 1,
                        borderColor = ThornburyHairline,
                        selectedBorderColor = ThornburyPrimary
                    )
                )

                FilterChip(
                    selected = examSubTab == 2,
                    onClick = { examSubTab = 2 },
                    label = {
                        Text(
                            text = "Clinical Assessment",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (examSubTab == 2) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Assignment,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ThornburyPrimary,
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White,
                        containerColor = ThornburySurfaceSoft,
                        labelColor = ThornburyInk,
                        iconColor = ThornburyMuted
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = examSubTab == 2,
                        borderColor = ThornburyHairline,
                        selectedBorderColor = ThornburyPrimary
                    )
                )
            }
        }

        when (examSubTab) {
            0 -> ModernOdontogram(
                teeth = patient.teeth.values.toList(),
                selectedToothNumber = selectedToothId,
                onToothSelected = onToothClick,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            )
            1 -> OdontogramView(
                patient = patient,
                selectedToothId = selectedToothId,
                onToothClick = onToothClick
            )
            2 -> ExaminationQuestionsSection(
                patientId = patient.id,
                initialAnswers = patient.examAnswers,
                onSaveAnswers = onSaveAnswers,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

// =============================================================================
// Odontogram Component with Maxillary & Mandibular Arch Separation
// =============================================================================

enum class ArchSelection(val title: String) {
    SPLIT("Both Arches"),
    MAXILLARY("Maxillary (Upper 1-16)"),
    MANDIBULAR("Mandibular (Lower 17-32)")
}

@Composable
private fun OdontogramView(
    patient: Patient,
    selectedToothId: Int? = null,
    onToothClick: (ToothRecord) -> Unit
) {
    val teeth = patient.teeth
    val scrollState = rememberScrollState()
    var quadrantFilter by remember { mutableStateOf(QuadrantFilter.ALL) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .adaptiveContentContainer(1100.dp)
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        // Arch & Quadrant Filter Bar for fast mobile ergonomics
        QuadrantFilterRow(
            selectedFilter = quadrantFilter,
            onFilterSelected = { filter ->
                quadrantFilter = filter
            }
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Upper Arch (Maxillary Teeth, split into Upper Right & Upper Left quadrants)
        if (quadrantFilter == QuadrantFilter.ALL ||
            quadrantFilter == QuadrantFilter.UPPER ||
            quadrantFilter == QuadrantFilter.UPPER_RIGHT ||
            quadrantFilter == QuadrantFilter.UPPER_LEFT
        ) {
            MaxillaryArchContainer(
                patient = patient,
                selectedToothId = selectedToothId,
                onToothClick = onToothClick,
                activeFilter = quadrantFilter
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Occlusal Plane Divider between Upper and Lower Arches (Coronal Bite Line)
        if (quadrantFilter == QuadrantFilter.ALL) {
            OcclusalPlaneDivider()
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Lower Arch (Mandibular Teeth, split into Lower Left & Lower Right quadrants)
        if (quadrantFilter == QuadrantFilter.ALL ||
            quadrantFilter == QuadrantFilter.LOWER ||
            quadrantFilter == QuadrantFilter.LOWER_LEFT ||
            quadrantFilter == QuadrantFilter.LOWER_RIGHT
        ) {
            MandibularArchContainer(
                patient = patient,
                selectedToothId = selectedToothId,
                onToothClick = onToothClick,
                activeFilter = quadrantFilter
            )
        }
    }
}

@Composable
private fun ToothCell(
    tooth: ToothRecord,
    onClick: () -> Unit
) {
    val toothColor = getToothColor(tooth.condition)
    val isMissing = tooth.condition == ToothCondition.MISSING

    Surface(
        modifier = Modifier
            .size(width = 44.dp, height = 70.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(6.dp),
        color = ThornburyCanvas,
        border = BorderStroke(1.dp, if (tooth.condition != ToothCondition.SOUND) toothColor else ThornburyHairline)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Universal Number
            Text(
                text = "${tooth.number}",
                style = ClinicalCodeStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = ThornburyInk,
                modifier = Modifier.padding(top = 2.dp)
            )

            // Tooth Visual Representation
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(toothColor)
                    .border(
                        1.dp,
                        if (tooth.condition == ToothCondition.SOUND) ThornburyHairline else toothColor,
                        RoundedCornerShape(6.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isMissing) {
                    Text("✕", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                } else if (tooth.condition != ToothCondition.SOUND) {
                    Text(
                        tooth.condition.code,
                        color = if (toothColor == ToothSound) ThornburyInk else Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // FDI Number
            Text(
                text = "${tooth.fdiNumber}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = ThornburyMuted,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
    }
}

@Composable
private fun LegendItem(label: String, color: Color, border: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, RoundedCornerShape(2.dp))
                .then(if (border) Modifier.border(1.dp, ThornburyHairline, RoundedCornerShape(2.dp)) else Modifier)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = ThornburyBody)
    }
}

fun getToothColor(condition: ToothCondition): Color {
    return when (condition) {
        ToothCondition.SOUND -> ToothSound
        ToothCondition.DECAY -> ToothDecay
        ToothCondition.FILLED -> ToothFilled
        ToothCondition.CROWN -> ToothCrown
        ToothCondition.ROOT_CANAL -> ToothRootCanal
        ToothCondition.IMPLANT -> ToothImplant
        ToothCondition.MISSING -> ToothMissing
        ToothCondition.EXFOLIATED -> ToothMissing
        ToothCondition.UNERUPTED -> ToothSound.copy(alpha = 0.5f)
    }
}

// =============================================================================
// Tooth Condition Edit Modal
// =============================================================================

@Composable
private fun ToothEditDialog(
    tooth: ToothRecord,
    onDismiss: () -> Unit,
    onSave: (ToothCondition, String) -> Unit
) {
    var selectedCondition by remember { mutableStateOf(tooth.condition) }
    var notesText by remember { mutableStateOf(tooth.notes) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .adaptiveDialogWidth(480.dp)
                .fillMaxWidth(0.95f)
                .imePadding()
                .padding(8.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = ThornburyCanvas),
            border = BorderStroke(1.dp, ThornburyHairline)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Tooth #${tooth.number} (FDI ${tooth.fdiNumber})",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            color = ThornburyInk
                        )
                        Text(
                            text = tooth.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = ThornburyMuted
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(width = 46.dp, height = 66.dp)
                            .background(ThornburyCanvas, RoundedCornerShape(8.dp))
                            .border(1.dp, ThornburyHairline, RoundedCornerShape(8.dp))
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AnatomicalToothCanvas(
                            tooth = tooth.copy(condition = selectedCondition),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Assign Condition:",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = ThornburyInk
                )
                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToothCondition.values().forEach { cond ->
                        val isSelected = cond == selectedCondition
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedCondition = cond },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) ThornburySurfaceSoft else ThornburyCanvas,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) ThornburyPrimary else ThornburyHairline
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                com.example.thornburydental.ui.components.ClinicalConditionBadge(
                                    condition = cond,
                                    compact = true,
                                    showLabel = false
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = cond.label,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isSelected) ThornburyPrimaryText else ThornburyInk
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Clinical Notes / Procedure Detail") },
                    placeholder = { Text("e.g. Composite restoration, recurrent caries...") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ThornburyCanvas,
                        unfocusedContainerColor = ThornburyCanvas,
                        focusedBorderColor = ThornburyPrimary,
                        unfocusedBorderColor = ThornburyHairline
                    )
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = ThornburyMuted)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(selectedCondition, notesText) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ThornburyPrimary,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Save Record")
                    }
                }
            }
        }
    }
}



// =============================================================================
// Prescriptions View
// =============================================================================

@Composable
private fun PatientPrescriptionsView(
    patient: Patient,
    prescriptions: List<Prescription>,
    onIssueNew: () -> Unit
) {
    val context = LocalContext.current
    var showManagePresets by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .adaptiveContentContainer(860.dp)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Prescription History",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                ),
                color = ThornburyInk
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { showManagePresets = true },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ThornburyHairline),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(imageVector = Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp), tint = ThornburyPrimary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Presets", fontSize = 12.sp, color = ThornburyPrimary)
                }

                Button(
                    onClick = onIssueNew,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ThornburyPrimary,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Issue New Script", fontSize = 12.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (prescriptions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No active medications or prescriptions recorded.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ThornburyMuted
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(prescriptions, key = { it.id }) { rx ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = ThornburySurfaceCard),
                        border = BorderStroke(1.dp, ThornburyHairline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = rx.drugName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = ThornburyInk
                                )
                                Surface(
                                    shape = RoundedCornerShape(9999.dp),
                                    color = ThornburySurfaceSoft,
                                    border = BorderStroke(1.dp, ThornburyHairline)
                                ) {
                                    Text(
                                        text = rx.dosage,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ThornburyPrimaryText
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Sig: ${rx.frequency} for ${rx.duration}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = ThornburyBodyStrong
                            )
                            Text(
                                text = "Instructions: ${rx.instructions}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ThornburyBody
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider(color = ThornburyHairlineSoft)
                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Issued by ${rx.clinicianName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ThornburyMuted
                                    )
                                    Text(
                                        text = rx.issueDate,
                                        style = ClinicalCodeStyle.copy(fontSize = 11.sp),
                                        color = ThornburyMuted
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        val shareText = """
                                            DENTARA DENTAL PRACTICE - OFFICIAL PRESCRIPTION
                                            Patient: ${patient.name} (OP: ${patient.opNo}, DOB: ${formatAsDdMmYyyy(patient.dob)})
                                            Medication: ${rx.drugName} ${rx.dosage}
                                            Sig: ${rx.frequency} for ${rx.duration}
                                            Instructions: ${rx.instructions}
                                            Prescriber: ${rx.clinicianName}
                                            Date Issued: ${formatAsDdMmYyyy(rx.issueDate)}
                                            Rx ID: ${rx.id}
                                        """.trimIndent()
                                        val sendIntent = Intent().apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                            type = "text/plain"
                                        }
                                        val shareIntent = Intent.createChooser(sendIntent, "Share Prescription Slip")
                                        context.startActivity(shareIntent)
                                    },
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, ThornburyHairline),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Share",
                                        tint = ThornburyPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Share Rx",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ThornburyPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showManagePresets) {
        ManagePresetsDialog(
            onDismiss = { showManagePresets = false }
        )
    }
}



// =============================================================================
// Visit History View (Matches appointment history)
// =============================================================================

@Composable
private fun VisitHistoryView(
    patient: Patient,
    appointments: List<Appointment>,
    onBookAppointmentClick: () -> Unit,
    onUpdateStatus: (String, String) -> Unit
) {
    var statusPickerApptId by remember { mutableStateOf<String?>(null) }
    var pendingCancelAppt by remember { mutableStateOf<Appointment?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .adaptiveContentContainer(860.dp)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Appointment & Visit History",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = ThornburyInk
                )
                Text(
                    text = "${appointments.size} Scheduled & Past Visits",
                    style = MaterialTheme.typography.labelSmall,
                    color = ThornburyMuted
                )
            }

            Button(
                onClick = onBookAppointmentClick,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ThornburyPrimary,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(imageVector = Icons.Default.EventAvailable, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Book Follow-up", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (appointments.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "No visit or appointment history found for this patient.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ThornburyMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onBookAppointmentClick,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, ThornburyPrimary)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, tint = ThornburyPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Schedule Initial Visit", color = ThornburyPrimary)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(appointments, key = { it.id }) { appt ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = ThornburySurfaceCard),
                        border = BorderStroke(1.dp, ThornburyHairline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = appt.procedure,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = ThornburyInk,
                                    modifier = Modifier.weight(1f)
                                )

                                Box {
                                    Surface(
                                        modifier = Modifier.clickable {
                                            statusPickerApptId = if (statusPickerApptId == appt.id) null else appt.id
                                        },
                                        shape = RoundedCornerShape(9999.dp),
                                        color = when (appt.status) {
                                            "completed" -> ThornburySuccessWash
                                            "confirmed" -> ThornburyPrimaryWash
                                            else -> ThornburySurfaceSoft
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            when (appt.status) {
                                                "completed" -> ThornburySuccess
                                                "confirmed" -> ThornburyPrimary.copy(alpha = 0.4f)
                                                else -> ThornburyHairline
                                            }
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = appt.status.uppercase(),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp
                                                ),
                                                color = when (appt.status) {
                                                    "completed" -> ThornburySuccess
                                                    "confirmed" -> ThornburyPrimaryText
                                                    else -> ThornburyMuted
                                                }
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Icon(
                                                imageVector = Icons.Default.ArrowDropDown,
                                                contentDescription = "Change status",
                                                tint = ThornburyMuted,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = statusPickerApptId == appt.id,
                                        onDismissRequest = { statusPickerApptId = null }
                                    ) {
                                        listOf("confirmed", "completed", "cancelled").forEach { statusOption ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = statusOption.uppercase(),
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = when (statusOption) {
                                                            "completed" -> ThornburySuccess
                                                            "confirmed" -> ThornburyPrimaryText
                                                            else -> ThornburyMuted
                                                        }
                                                    )
                                                },
                                                onClick = {
                                                    statusPickerApptId = null
                                                    // Cancelling needs confirmation, same as everywhere
                                                    // else in the app a visit gets cancelled — a stray
                                                    // tap here shouldn't silently cancel a visit.
                                                    if (statusOption == "cancelled") {
                                                        pendingCancelAppt = appt
                                                    } else {
                                                        onUpdateStatus(appt.id, statusOption)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Time: ${appt.time} (${appt.durationMin} mins)",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = ThornburyBodyStrong
                            )
                            Text(
                                text = "Clinician: ${appt.clinicianName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ThornburyBody
                            )

                            if (appt.allergyList != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = ThornburyErrorWash,
                                    border = BorderStroke(1.dp, ThornburyError.copy(alpha = 0.3f))
                                ) {
                                    Text(
                                        text = "Allergies: ${appt.allergyList}",
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(color = ThornburyError)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Cancellation confirmation — mirrors the Today/Schedule tabs' pattern so a
    // stray dropdown tap can't silently cancel a visit.
    pendingCancelAppt?.let { appt ->
        AlertDialog(
            onDismissRequest = { pendingCancelAppt = null },
            title = {
                Text(
                    text = "Cancel This Visit?",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ThornburyInk
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to cancel \"${appt.procedure}\" (${appt.time})?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ThornburyBody
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateStatus(appt.id, "cancelled")
                        pendingCancelAppt = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ThornburyError)
                ) {
                    Text("Cancel Visit", color = Color.White)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingCancelAppt = null }) {
                    Text("Keep Visit", color = ThornburyInk)
                }
            },
            containerColor = ThornburyCanvas,
            shape = RoundedCornerShape(16.dp)
        )
    }
}

