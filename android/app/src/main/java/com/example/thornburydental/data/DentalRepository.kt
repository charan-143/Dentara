package com.example.thornburydental.data

import android.util.Log
import com.example.thornburydental.data.db.LocalDatabaseManager
import com.example.thornburydental.data.cds.ClinicalCorpusRepository
import com.example.thornburydental.speech.ClinicalFindings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.thornburydental.util.addDaysToIsoDate
import com.example.thornburydental.util.parseTimeToMinutes
import com.example.thornburydental.util.todayIsoDate
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// =============================================================================
// Thornbury Dental Repository
// Single source of truth containing realistic clinical seed data backed by SQLite
// =============================================================================

/**
 * A patient's chart as it stood immediately before one voice command wrote to it.
 *
 * Held in memory only, for the length of the session. Undo exists so a misheard reading can
 * be reverted in one action; without it the only remedy is to find the wrong value inside a
 * notes string and correct it by hand, which is exactly the situation hands-free charting is
 * supposed to avoid.
 */
data class VoiceUndoPoint(
    val patientId: String,
    /** What will be reverted, phrased for a button label. */
    val description: String,
    val capturedAtEpochMs: Long,
    internal val examAnswers: ExaminationAnswers?,
    internal val teeth: Map<Int, ToothRecord>
)

enum class ClinicianAccentProfile(val displayName: String, val speechLocaleCode: String, val description: String) {
    STANDARD_ENGLISH("Standard English (US/CA)", "en-US", "Standard North American dental terminology & phonetic models"),
    BRITISH_COMMONWEALTH("British / Commonwealth", "en-GB", "UK, Australian, NZ accent models with Commonwealth terminology"),
    SOUTH_ASIAN("Indian / South Asian English", "en-IN", "Phonetic adaptations for retroflex dental numbers & consonant cadences"),
    LATIN_BILINGUAL("Hispanic / Bilingual English", "en-US", "Acoustic calibration for vowel lenition and Spanish dental nomenclature"),
    EAST_ASIAN("East Asian Accent", "en-US", "Tuned for syllable-timed prosody and l/r phoneme clustering in operatory"),
    EUROPEAN_SCANDINAVIAN("European / Scandinavian", "en-US", "Nordic and Germanic clinical pronunciation calibration")
}

object DentalRepository {

    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    // -------------------------------------------------------------------
    // Lightweight, session-scoped app preferences (not yet persisted to
    // disk — they reset on process restart, unlike patient/clinical data).
    // -------------------------------------------------------------------
    private val _isDarkModeEnabled = MutableStateFlow(false)
    val isDarkModeEnabled: StateFlow<Boolean> = _isDarkModeEnabled.asStateFlow()
    fun setDarkModeEnabled(enabled: Boolean) {
        _isDarkModeEnabled.value = enabled
        LocalDatabaseManager.appContext?.getSharedPreferences("dentara_app_prefs", android.content.Context.MODE_PRIVATE)
            ?.edit()
            ?.putBoolean("dark_mode_enabled", enabled)
            ?.apply()
    }

    private val _isBiometricAuthEnabled = MutableStateFlow(false)
    val isBiometricAuthEnabled: StateFlow<Boolean> = _isBiometricAuthEnabled.asStateFlow()
    fun setBiometricAuthEnabled(enabled: Boolean) {
        _isBiometricAuthEnabled.value = enabled
        LocalDatabaseManager.appContext?.getSharedPreferences("dentara_app_prefs", android.content.Context.MODE_PRIVATE)
            ?.edit()
            ?.putBoolean("biometric_auth_enabled", enabled)
            ?.apply()
        com.example.thornburydental.data.security.AppSessionLifecycleObserver.isGatingEnabled = enabled
        if (!enabled) {
            com.example.thornburydental.data.security.AppSessionLifecycleObserver.unlockSession()
        }
    }

    private val _biometricLockTimeoutMinutes = MutableStateFlow(0)
    val biometricLockTimeoutMinutes: StateFlow<Int> = _biometricLockTimeoutMinutes.asStateFlow()
    fun setBiometricLockTimeoutMinutes(minutes: Int) {
        _biometricLockTimeoutMinutes.value = minutes
        LocalDatabaseManager.appContext?.getSharedPreferences("dentara_app_prefs", android.content.Context.MODE_PRIVATE)
            ?.edit()
            ?.putInt("biometric_lock_timeout_min", minutes)
            ?.apply()
        com.example.thornburydental.data.security.AppSessionLifecycleObserver.lockTimeoutMs = minutes * 60 * 1000L
    }

    /**
     * Which numbering scheme voice dictation interprets spoken tooth numbers in. Never inferred:
     * the schemes overlap, so guessing charts findings against the wrong tooth.
     */
    private val _toothNumberingSystem = MutableStateFlow(ToothNumberingSystem.DEFAULT)
    val toothNumberingSystem: StateFlow<ToothNumberingSystem> = _toothNumberingSystem.asStateFlow()
    fun setToothNumberingSystem(system: ToothNumberingSystem) {
        _toothNumberingSystem.value = system
        LocalDatabaseManager.appContext?.getSharedPreferences("dentara_app_prefs", android.content.Context.MODE_PRIVATE)
            ?.edit()
            ?.putString("tooth_numbering_system", system.name)
            ?.apply()
    }

    /**
     * Whether a confidently parsed dictation may be written to the chart without the
     * clinician confirming it.
     *
     * Off by default. Unattended writing is the whole hazard of voice charting: a misheard
     * reading nobody looked at is indistinguishable from a measured one. A clinic that wants
     * true hands-free operation can turn this on, accepting that read-back and undo are then
     * the only safeguards.
     */
    private val _isVoiceAutoApplyEnabled = MutableStateFlow(false)
    val isVoiceAutoApplyEnabled: StateFlow<Boolean> = _isVoiceAutoApplyEnabled.asStateFlow()
    fun setVoiceAutoApplyEnabled(enabled: Boolean) {
        // Clinical findings always require clinician approval before entering a patient record.
        _isVoiceAutoApplyEnabled.value = false
        LocalDatabaseManager.appContext?.getSharedPreferences("dentara_app_prefs", android.content.Context.MODE_PRIVATE)
            ?.edit()
            ?.putBoolean("voice_auto_apply_enabled", false)
            ?.apply()
    }

    private val _isVoiceChartingEnabled = MutableStateFlow(false)
    val isVoiceChartingEnabled: StateFlow<Boolean> = _isVoiceChartingEnabled.asStateFlow()
    fun setVoiceChartingEnabled(enabled: Boolean) {
        _isVoiceChartingEnabled.value = enabled
        LocalDatabaseManager.appContext?.getSharedPreferences("dentara_app_prefs", android.content.Context.MODE_PRIVATE)
            ?.edit()
            ?.putBoolean("voice_charting_enabled", enabled)
            ?.apply()
    }

    private val _isPerioAudioToneEnabled = MutableStateFlow(true)
    val isPerioAudioToneEnabled: StateFlow<Boolean> = _isPerioAudioToneEnabled.asStateFlow()
    fun setPerioAudioToneEnabled(enabled: Boolean) {
        _isPerioAudioToneEnabled.value = enabled
        LocalDatabaseManager.appContext?.getSharedPreferences("dentara_app_prefs", android.content.Context.MODE_PRIVATE)
            ?.edit()
            ?.putBoolean("perio_audio_tone_enabled", enabled)
            ?.apply()
    }

    private val _clinicianAccentProfile = MutableStateFlow(ClinicianAccentProfile.STANDARD_ENGLISH)
    val clinicianAccentProfile: StateFlow<ClinicianAccentProfile> = _clinicianAccentProfile.asStateFlow()
    fun setClinicianAccentProfile(profile: ClinicianAccentProfile) {
        _clinicianAccentProfile.value = profile
        LocalDatabaseManager.appContext?.getSharedPreferences("dentara_app_prefs", android.content.Context.MODE_PRIVATE)
            ?.edit()
            ?.putString("clinician_accent_profile", profile.name)
            ?.apply()
    }

    private val _ambientNoiseGateDb = MutableStateFlow(38.0f)
    val ambientNoiseGateDb: StateFlow<Float> = _ambientNoiseGateDb.asStateFlow()
    fun setAmbientNoiseGateDb(db: Float) {
        _ambientNoiseGateDb.value = db
        LocalDatabaseManager.appContext?.getSharedPreferences("dentara_app_prefs", android.content.Context.MODE_PRIVATE)
            ?.edit()
            ?.putFloat("ambient_noise_gate_db", db)
            ?.apply()
    }

    private val _maskSuctionAcousticBoost = MutableStateFlow(true)
    val maskSuctionAcousticBoost: StateFlow<Boolean> = _maskSuctionAcousticBoost.asStateFlow()
    fun setMaskSuctionAcousticBoost(enabled: Boolean) {
        _maskSuctionAcousticBoost.value = enabled
        LocalDatabaseManager.appContext?.getSharedPreferences("dentara_app_prefs", android.content.Context.MODE_PRIVATE)
            ?.edit()
            ?.putBoolean("mask_suction_boost", enabled)
            ?.apply()
    }

    private val _voiceCalibrationCompleted = MutableStateFlow(false)
    val voiceCalibrationCompleted: StateFlow<Boolean> = _voiceCalibrationCompleted.asStateFlow()
    fun setVoiceCalibrationCompleted(completed: Boolean) {
        _voiceCalibrationCompleted.value = completed
        LocalDatabaseManager.appContext?.getSharedPreferences("dentara_app_prefs", android.content.Context.MODE_PRIVATE)
            ?.edit()
            ?.putBoolean("voice_calibration_completed", completed)
            ?.apply()
    }

    fun initializePreferencesSynchronously(context: android.content.Context) {
        val prefs = context.getSharedPreferences("dentara_app_prefs", android.content.Context.MODE_PRIVATE)
        val savedDarkMode = prefs.getBoolean("dark_mode_enabled", false)
        _isDarkModeEnabled.value = savedDarkMode

        val savedBioAuth = prefs.getBoolean("biometric_auth_enabled", false)
        _isBiometricAuthEnabled.value = savedBioAuth

        val savedTimeoutMin = prefs.getInt("biometric_lock_timeout_min", 0)
        _biometricLockTimeoutMinutes.value = savedTimeoutMin

        val savedVoiceCharting = prefs.getBoolean("voice_charting_enabled", false)
        _isVoiceChartingEnabled.value = savedVoiceCharting

        _toothNumberingSystem.value =
            ToothNumberingSystem.fromNameOrDefault(prefs.getString("tooth_numbering_system", null))

        _isVoiceAutoApplyEnabled.value = prefs.getBoolean("voice_auto_apply_enabled", false)

        _isPerioAudioToneEnabled.value = prefs.getBoolean("perio_audio_tone_enabled", true)
        val savedAccentName = prefs.getString("clinician_accent_profile", ClinicianAccentProfile.STANDARD_ENGLISH.name)
        _clinicianAccentProfile.value = try {
            ClinicianAccentProfile.valueOf(savedAccentName ?: ClinicianAccentProfile.STANDARD_ENGLISH.name)
        } catch (_: Exception) {
            ClinicianAccentProfile.STANDARD_ENGLISH
        }
        _ambientNoiseGateDb.value = prefs.getFloat("ambient_noise_gate_db", 38.0f)
        _maskSuctionAcousticBoost.value = prefs.getBoolean("mask_suction_boost", true)
        _voiceCalibrationCompleted.value = prefs.getBoolean("voice_calibration_completed", false)

        com.example.thornburydental.data.security.AppSessionLifecycleObserver.initPreferences(context)
    }

    private val _defaultSurgeryRoom = MutableStateFlow("Surgery 1")
    val defaultSurgeryRoom: StateFlow<String> = _defaultSurgeryRoom.asStateFlow()
    fun setDefaultSurgeryRoom(room: String) {
        _defaultSurgeryRoom.value = room
    }

    private val _clinicianDisplayName = MutableStateFlow("Dr. Ingrid Halvorsen")
    val clinicianDisplayName: StateFlow<String> = _clinicianDisplayName.asStateFlow()

    fun updateClinicianName(name: String) {
        val trimmed = name.trim().ifBlank { "Dr. Ingrid Halvorsen" }
        _clinicianDisplayName.value = trimmed
        AuthRepository.updateCurrentUserName(trimmed)
        val currentPrefs = _userPreferences.value ?: UserProfilePreferences()
        val updatedPrefs = currentPrefs.copy(fullName = trimmed)
        _userPreferences.value = updatedPrefs
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.userPreferencesDao.savePreferences(updatedPrefs)
            }
        }
    }

    private val _morningReminderEnabled = MutableStateFlow(true)
    val morningReminderEnabled: StateFlow<Boolean> = _morningReminderEnabled.asStateFlow()

    private val _morningReminderTime = MutableStateFlow("08:00")
    val morningReminderTime: StateFlow<String> = _morningReminderTime.asStateFlow()

    private val _chairsideReminderDefaultMin = MutableStateFlow(15)
    val chairsideReminderDefaultMin: StateFlow<Int> = _chairsideReminderDefaultMin.asStateFlow()

    fun updateMorningReminderSettings(enabled: Boolean, timeString: String) {
        _morningReminderEnabled.value = enabled
        _morningReminderTime.value = timeString
        val currentPrefs = _userPreferences.value ?: UserProfilePreferences()
        val updated = currentPrefs.copy(
            morningReminderEnabled = enabled,
            morningReminderTime = timeString
        )
        _userPreferences.value = updated
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.userPreferencesDao.savePreferences(updated)
            }
        }
        val ctx = LocalDatabaseManager.appContext
        if (ctx != null) {
            if (enabled) {
                com.example.thornburydental.reminder.ReminderManager.scheduleDailyMorningBriefing(ctx, timeString)
            } else {
                com.example.thornburydental.reminder.ReminderManager.cancelDailyMorningBriefing(ctx)
            }
        }
    }

    fun updateChairsideReminderDefault(leadMin: Int) {
        _chairsideReminderDefaultMin.value = leadMin
        val currentPrefs = _userPreferences.value ?: UserProfilePreferences()
        val updated = currentPrefs.copy(chairsideReminderDefaultMin = leadMin)
        _userPreferences.value = updated
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.userPreferencesDao.savePreferences(updated)
            }
        }
    }

    // Note: this flag is not yet wired to any real reminder/notification
    // scheduling (no such system exists in the app yet) — it only makes the
    // switch stop silently resetting between screens. Building actual
    // appointment-reminder notifications is a separate feature, not a gap fix.
    private val _appointmentRemindersEnabled = MutableStateFlow(true)
    val appointmentRemindersEnabled: StateFlow<Boolean> = _appointmentRemindersEnabled.asStateFlow()
    fun setAppointmentRemindersEnabled(enabled: Boolean) {
        _appointmentRemindersEnabled.value = enabled
    }

    init {
        initializeFromDatabase()
        startBackgroundSync()
    }

    private val _isDatabaseReady = MutableStateFlow(false)
    val isDatabaseReady: StateFlow<Boolean> = _isDatabaseReady.asStateFlow()

    fun initializeFromDatabase() {
        repositoryScope.launch(Dispatchers.IO) {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.warmupDatabase()
                LocalDatabaseManager.purgeDevelopmentSeedData()
                reloadFromDatabase()
            }
            _isDatabaseReady.value = true
        }
    }

    suspend fun reloadFromDatabase() = withContext(Dispatchers.IO) {
        if (!LocalDatabaseManager.isInitialized) return@withContext
        try {
            val dbPatients = LocalDatabaseManager.patientDao.getAllPatients()
            _patients.value = dbPatients
            val dbAppointments = LocalDatabaseManager.appointmentDao.getAllAppointments()
            _appointments.value = dbAppointments
            val dbPlans = LocalDatabaseManager.treatmentPlanDao.getAllTreatmentPlans()
            _treatmentPlans.value = dbPlans
            val dbPrescriptions = LocalDatabaseManager.prescriptionDao.getAllPrescriptions()
            _prescriptions.value = dbPrescriptions
            val dbReports = LocalDatabaseManager.reportDao.getAllReports()
            _reports.value = dbReports
            val dbPrefs = LocalDatabaseManager.userPreferencesDao.getPreferences()
            if (dbPrefs != null) {
                _userPreferences.value = dbPrefs
                if (dbPrefs.fullName.isNotBlank()) {
                    _clinicianDisplayName.value = dbPrefs.fullName
                    AuthRepository.updateCurrentUserName(dbPrefs.fullName)
                }
                _morningReminderEnabled.value = dbPrefs.morningReminderEnabled
                _morningReminderTime.value = dbPrefs.morningReminderTime
                _chairsideReminderDefaultMin.value = dbPrefs.chairsideReminderDefaultMin
            }
            val dbPresets = LocalDatabaseManager.medicationPresetDao.getAllPresets()
            if (dbPresets.isNotEmpty()) {
                _medicationPresets.value = dbPresets
            }

            LocalDatabaseManager.appContext?.let { ctx ->
                initializePreferencesSynchronously(ctx)
            }
        } catch (e: Exception) {
            Log.e("DentalRepository", "Error reloading from local database", e)
        }
    }

    private fun startBackgroundSync() {
        repositoryScope.launch {
            refreshFromNetwork()
        }
    }

    suspend fun refreshFromNetwork() {
        NetworkClient.fetchPatients().onSuccess { fetched ->
            if (fetched.isNotEmpty()) {
                _patients.update { existing ->
                    val existingIds = existing.map { it.id }.toSet()
                    val newItems = fetched.filter { it.id !in existingIds }
                    if (LocalDatabaseManager.isInitialized) {
                        newItems.forEach { LocalDatabaseManager.patientDao.insertPatient(it) }
                    }
                    existing + newItems
                }
            }
        }

        NetworkClient.fetchAppointments().onSuccess { fetched ->
            if (fetched.isNotEmpty()) {
                _appointments.update { existing ->
                    val existingIds = existing.map { it.id }.toSet()
                    val newItems = fetched.filter { it.id !in existingIds }
                    if (LocalDatabaseManager.isInitialized) {
                        newItems.forEach { LocalDatabaseManager.appointmentDao.insertAppointment(it) }
                    }
                    existing + newItems
                }
            }
        }

        NetworkClient.fetchPrescriptions().onSuccess { fetched ->
            if (fetched.isNotEmpty()) {
                _prescriptions.update { existing ->
                    val existingIds = existing.map { it.id }.toSet()
                    val newItems = fetched.filter { it.id !in existingIds }
                    if (LocalDatabaseManager.isInitialized) {
                        newItems.forEach { LocalDatabaseManager.prescriptionDao.insertPrescription(it) }
                    }
                    existing + newItems
                }
            }
        }

        NetworkClient.fetchTreatmentPlans().onSuccess { fetched ->
            if (fetched.isNotEmpty()) {
                _treatmentPlans.update { existing ->
                    val existingIds = existing.map { it.id }.toSet()
                    val newItems = fetched.filter { it.id !in existingIds }
                    if (LocalDatabaseManager.isInitialized) {
                        newItems.forEach { LocalDatabaseManager.treatmentPlanDao.insertTreatmentPlan(it) }
                    }
                    existing + newItems
                }
            }
        }

        NetworkClient.fetchReports().onSuccess { fetched ->
            if (fetched.isNotEmpty()) {
                _reports.update { existing ->
                    val existingIds = existing.map { it.id }.toSet()
                    val newItems = fetched.filter { it.id !in existingIds }
                    if (LocalDatabaseManager.isInitialized) {
                        newItems.forEach { LocalDatabaseManager.reportDao.insertReport(it) }
                    }
                    existing + newItems
                }
            }
        }
    }

    val clinicians: List<Clinician>
        get() {
            val name = _clinicianDisplayName.value.ifBlank {
                val current = AuthRepository.currentUser.value
                if (current != null && current.role == UserRole.CLINICIAN && current.name.isNotBlank()) {
                    current.name
                } else {
                    "Dr. Ingrid Halvorsen"
                }
            }
            val current = AuthRepository.currentUser.value
            val id = if (current != null && current.role == UserRole.CLINICIAN) {
                current.id
            } else {
                "c1"
            }
            return listOf(
                Clinician(
                    id = id,
                    name = name,
                    credentials = "BDS (Hons), MFDS RCSEd, MClinDent (Periodontology)",
                    specialty = "Comprehensive Dental Care & Surgery",
                    room = "Surgery 1",
                    bio = "Lead clinician providing comprehensive dental diagnosis, treatment planning, and surgical care."
                )
            )
        }

    fun generateDefaultTeeth(isChild: Boolean = false): Map<Int, ToothRecord> {
        val map = mutableMapOf<Int, ToothRecord>()
        if (isChild) {
            // Child / Pediatric Primary Dentition (20 teeth: FDI 51-55, 61-65, 71-75, 81-85)
            val primaryUpperRight = listOf(
                55 to "Primary Maxillary Right Second Molar",
                54 to "Primary Maxillary Right First Molar",
                53 to "Primary Maxillary Right Canine",
                52 to "Primary Maxillary Right Lateral Incisor",
                51 to "Primary Maxillary Right Central Incisor"
            )
            val primaryUpperLeft = listOf(
                61 to "Primary Maxillary Left Central Incisor",
                62 to "Primary Maxillary Left Lateral Incisor",
                63 to "Primary Maxillary Left Canine",
                64 to "Primary Maxillary Left First Molar",
                65 to "Primary Maxillary Left Second Molar"
            )
            val primaryLowerLeft = listOf(
                71 to "Primary Mandibular Left Central Incisor",
                72 to "Primary Mandibular Left Lateral Incisor",
                73 to "Primary Mandibular Left Canine",
                74 to "Primary Mandibular Left First Molar",
                75 to "Primary Mandibular Left Second Molar"
            )
            val primaryLowerRight = listOf(
                81 to "Primary Mandibular Right Central Incisor",
                82 to "Primary Mandibular Right Lateral Incisor",
                83 to "Primary Mandibular Right Canine",
                84 to "Primary Mandibular Right First Molar",
                85 to "Primary Mandibular Right Second Molar"
            )

            (primaryUpperRight + primaryUpperLeft).forEach { (fdi, name) ->
                map[fdi] = ToothRecord(
                    number = fdi,
                    fdiNumber = fdi,
                    name = name,
                    arch = "Maxillary (Upper Primary Arch)",
                    condition = ToothCondition.SOUND,
                    isPrimary = true,
                    permanentSuccessorFdi = ToothNumberingSystem.getPermanentSuccessorFdi(fdi)
                )
            }
            (primaryLowerLeft + primaryLowerRight).forEach { (fdi, name) ->
                map[fdi] = ToothRecord(
                    number = fdi,
                    fdiNumber = fdi,
                    name = name,
                    arch = "Mandibular (Lower Primary Arch)",
                    condition = ToothCondition.SOUND,
                    isPrimary = true,
                    permanentSuccessorFdi = ToothNumberingSystem.getPermanentSuccessorFdi(fdi)
                )
            }
        } else {
            // Adult Permanent Dentition (32 teeth: FDI 11-18, 21-28, 31-38, 41-48)
            val q1UpperRight = listOf(
                18 to "Maxillary Right Third Molar (Wisdom)",
                17 to "Maxillary Right Second Molar",
                16 to "Maxillary Right First Molar",
                15 to "Maxillary Right Second Premolar",
                14 to "Maxillary Right First Premolar",
                13 to "Maxillary Right Canine (Cuspid)",
                12 to "Maxillary Right Lateral Incisor",
                11 to "Maxillary Right Central Incisor"
            )
            val q2UpperLeft = listOf(
                21 to "Maxillary Left Central Incisor",
                22 to "Maxillary Left Lateral Incisor",
                23 to "Maxillary Left Canine (Cuspid)",
                24 to "Maxillary Left First Premolar",
                25 to "Maxillary Left Second Premolar",
                26 to "Maxillary Left First Molar",
                27 to "Maxillary Left Second Molar",
                28 to "Maxillary Left Third Molar (Wisdom)"
            )
            val q3LowerLeft = listOf(
                31 to "Mandibular Left Central Incisor",
                32 to "Mandibular Left Lateral Incisor",
                33 to "Mandibular Left Canine (Cuspid)",
                34 to "Mandibular Left First Premolar",
                35 to "Mandibular Left Second Premolar",
                36 to "Mandibular Left First Molar",
                37 to "Mandibular Left Second Molar",
                38 to "Mandibular Left Third Molar (Wisdom)"
            )
            val q4LowerRight = listOf(
                41 to "Mandibular Right Central Incisor",
                42 to "Mandibular Right Lateral Incisor",
                43 to "Mandibular Right Canine (Cuspid)",
                44 to "Mandibular Right First Premolar",
                45 to "Mandibular Right Second Premolar",
                46 to "Mandibular Right First Molar",
                47 to "Mandibular Right Second Molar",
                48 to "Mandibular Right Third Molar (Wisdom)"
            )

            (q1UpperRight + q2UpperLeft).forEach { (fdi, name) ->
                map[fdi] = ToothRecord(
                    number = fdi,
                    fdiNumber = fdi,
                    name = name,
                    arch = "Maxillary (Upper Arch)",
                    condition = ToothCondition.SOUND
                )
            }
            (q3LowerLeft + q4LowerRight).forEach { (fdi, name) ->
                map[fdi] = ToothRecord(
                    number = fdi,
                    fdiNumber = fdi,
                    name = name,
                    arch = "Mandibular (Lower Arch)",
                    condition = ToothCondition.SOUND
                )
            }
        }
        return map
    }


    private val _patients = MutableStateFlow<List<Patient>>(emptyList())
    val patients: StateFlow<List<Patient>> = _patients.asStateFlow()

    private val _appointments = MutableStateFlow<List<Appointment>>(emptyList())
    val appointments: StateFlow<List<Appointment>> = _appointments.asStateFlow()

    private val _draftPlans = MutableStateFlow<List<DraftPlan>>(emptyList())
    val draftPlans: StateFlow<List<DraftPlan>> = _draftPlans.asStateFlow()

    private val _heldResults = MutableStateFlow<List<HeldResult>>(emptyList())
    val heldResults: StateFlow<List<HeldResult>> = _heldResults.asStateFlow()

    private val _prescriptions = MutableStateFlow<List<Prescription>>(emptyList())
    val prescriptions: StateFlow<List<Prescription>> = _prescriptions.asStateFlow()

    private val _medicationPresets = MutableStateFlow(MedicationPreset.defaultPresets)
    val medicationPresets: StateFlow<List<MedicationPreset>> = _medicationPresets.asStateFlow()

    private val _treatmentPlans = MutableStateFlow<List<TreatmentPlan>>(emptyList())
    val treatmentPlans: StateFlow<List<TreatmentPlan>> = _treatmentPlans.asStateFlow()

    fun computeCanonicalPlanHash(planId: String, patientId: String, diagnosis: String, steps: List<PlanStep>): String {
        val input = "$planId|$patientId|$diagnosis|" + steps.sortedBy { it.id }.joinToString(";") {
            "${it.id}:${it.toothNumber ?: ""}:${it.procedureCode}:${it.fee}:${it.completed}"
        }
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(input.toByteArray(Charsets.UTF_8))
        return "sha256:" + hash.joinToString("") { "%02x".format(it) }
    }

    fun updateAppointmentStatus(id: String, newStatus: String) {
        _appointments.update { list ->
            list.map {
                if (it.id == id) it.copy(status = newStatus) else it
            }
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.appointmentDao.updateAppointmentStatus(id, newStatus)
            }
            NetworkClient.updateAppointmentStatus(id, newStatus)
        }
    }

    fun swapAppointmentTimes(firstId: String, secondId: String): Boolean {
        val current = _appointments.value
        val first = current.firstOrNull { it.id == firstId } ?: return false
        val second = current.firstOrNull { it.id == secondId } ?: return false
        if (first.status != "confirmed" || second.status != "confirmed") return false

        val movedFirst = first.copy(date = second.date, time = second.time)
        val movedSecond = second.copy(date = first.date, time = first.time)
        val remaining = current.filter { it.id != firstId && it.id != secondId }
        if (hasAppointmentConflict(movedFirst, remaining) || hasAppointmentConflict(movedSecond, remaining) ||
            hasAppointmentConflict(movedFirst, listOf(movedSecond))) return false

        val updated = current.map {
            when (it.id) {
                firstId -> movedFirst
                secondId -> movedSecond
                else -> it
            }
        }.sortedWith(compareBy({ it.date }, { appt -> parseTimeToMinutes(appt.time) }))
        _appointments.value = updated
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.appointmentDao.swapAppointmentSchedules(
                    firstId, movedFirst.date, movedFirst.time,
                    secondId, movedSecond.date, movedSecond.time
                )
            }
            NetworkClient.swapAppointmentTimes(
                firstId, movedFirst.date, movedFirst.time,
                secondId, movedSecond.date, movedSecond.time
            )
        }
        LocalDatabaseManager.appContext?.let { context ->
            com.example.thornburydental.reminder.ReminderManager.cancelPatientArrivalReminder(context, firstId)
            com.example.thornburydental.reminder.ReminderManager.cancelPatientArrivalReminder(context, secondId)
            if (movedFirst.reminderEnabled) com.example.thornburydental.reminder.ReminderManager.schedulePatientArrivalReminder(context, movedFirst)
            if (movedSecond.reminderEnabled) com.example.thornburydental.reminder.ReminderManager.schedulePatientArrivalReminder(context, movedSecond)
        }
        return true
    }

    private fun hasAppointmentConflict(candidate: Appointment, others: List<Appointment>): Boolean {
        return hasAppointmentConflict(candidate.date, candidate.time, candidate.durationMin, candidate.room, candidate.clinicianId, others)
    }

    fun hasAppointmentConflict(
        date: String,
        time: String,
        durationMin: Int,
        room: String,
        clinicianId: String,
        others: List<Appointment>
    ): Boolean {
        val start = parseTimeToMinutes(time)
        if (start !in 0..1439 || durationMin <= 0) return true
        return others.any { other ->
            if (other.status != "confirmed" || other.date != date) return@any false
            if (other.room != room && other.clinicianId != clinicianId) return@any false
            val otherStart = parseTimeToMinutes(other.time)
            if (otherStart !in 0..1439 || other.durationMin <= 0) return@any true
            start.toLong() < otherStart.toLong() + other.durationMin && start.toLong() + durationMin > otherStart
        }
    }

    fun scheduleAppointment(
        patient: Patient,
        clinicianId: String,
        clinicianName: String,
        date: String = todayIsoDate(),
        time: String,
        durationMin: Int,
        room: String = "Surgery 1",
        procedure: String,
        reminderEnabled: Boolean = false,
        reminderLeadTimeMin: Int = 15
    ): Appointment {
        val allergyStr = if (patient.allergies.isNotEmpty()) {
            patient.allergies.joinToString(", ") { it.allergen }
        } else null

        val newAppt = Appointment(
            id = "a-${System.currentTimeMillis()}",
            patientId = patient.id,
            patientName = patient.name,
            patientOpNo = patient.opNo,
            patientDob = patient.dob,
            clinicianId = clinicianId,
            clinicianName = clinicianName,
            date = date,
            time = time,
            durationMin = durationMin,
            room = room,
            procedure = procedure,
            allergyList = allergyStr,
            status = "confirmed",
            reminderEnabled = reminderEnabled,
            reminderLeadTimeMin = reminderLeadTimeMin
        )
        // Insert in chronological (date, then time-of-day) order, not just
        // prepended — see AppointmentDao's getAllAppointments()/
        // getAppointmentsForPatient() for the same fix on the DB-backed load path.
        _appointments.update { (listOf(newAppt) + it).sortedWith(compareBy({ appt -> appt.date }, { appt -> parseTimeToMinutes(appt.time) })) }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.appointmentDao.insertAppointment(newAppt)
            }
            NetworkClient.bookAppointment(
                patientId = patient.id,
                clinicianName = clinicianName,
                time = time,
                durationMin = durationMin,
                room = room,
                procedure = procedure
            )
        }
        val ctx = LocalDatabaseManager.appContext
        if (ctx != null && reminderEnabled) {
            com.example.thornburydental.reminder.ReminderManager.schedulePatientArrivalReminder(ctx, newAppt)
        }
        return newAppt
    }

    fun updateAppointmentReminder(id: String, enabled: Boolean, leadTimeMin: Int) {
        var targetAppt: Appointment? = null
        _appointments.update { list ->
            list.map { appt ->
                if (appt.id == id) {
                    val updated = appt.copy(reminderEnabled = enabled, reminderLeadTimeMin = leadTimeMin)
                    targetAppt = updated
                    updated
                } else appt
            }
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.appointmentDao.updateAppointmentReminder(id, enabled, leadTimeMin)
            }
        }
        val ctx = LocalDatabaseManager.appContext
        if (ctx != null) {
            if (enabled && targetAppt != null) {
                com.example.thornburydental.reminder.ReminderManager.schedulePatientArrivalReminder(ctx, targetAppt)
            } else {
                com.example.thornburydental.reminder.ReminderManager.cancelPatientArrivalReminder(ctx, id)
            }
        }
    }

    fun bookAppointment(
        patient: Patient,
        clinicianId: String,
        clinicianName: String,
        date: String = todayIsoDate(),
        time: String,
        durationMin: Int,
        room: String = "Surgery 1",
        procedure: String,
        reminderEnabled: Boolean = false,
        reminderLeadTimeMin: Int = 15
    ): Appointment = scheduleAppointment(
        patient = patient,
        clinicianId = clinicianId,
        clinicianName = clinicianName,
        date = date,
        time = time,
        durationMin = durationMin,
        room = room,
        procedure = procedure,
        reminderEnabled = reminderEnabled,
        reminderLeadTimeMin = reminderLeadTimeMin
    )

    fun universalToFdi(universalNum: Int): Int {
        return when (universalNum) {
            in 1..8 -> 19 - universalNum
            in 9..16 -> 12 + universalNum
            in 17..24 -> 55 - universalNum
            in 25..32 -> 16 + universalNum
            else -> universalNum
        }
    }

    fun updateToothCondition(patientId: String, toothNumber: Int, newCondition: ToothCondition, notes: String) {
        _patients.update { list ->
            list.map { p ->
                if (p.id == patientId) {
                    val updatedTeeth = p.teeth.toMutableMap()
                    val fdiKey = universalToFdi(toothNumber)
                    val targetKey = if (updatedTeeth.containsKey(toothNumber)) {
                        toothNumber
                    } else if (updatedTeeth.containsKey(fdiKey)) {
                        fdiKey
                    } else {
                        updatedTeeth.entries.firstOrNull { it.value.number == toothNumber || it.value.fdiNumber == toothNumber }?.key
                    }
                    if (targetKey != null) {
                        val current = updatedTeeth[targetKey]!!
                        updatedTeeth[targetKey] = current.copy(
                            condition = newCondition,
                            notes = if (notes.isNotBlank()) notes else current.notes
                        )
                    }
                    p.copy(teeth = updatedTeeth)
                } else {
                    p
                }
            }
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.toothDao.updateToothCondition(patientId, toothNumber, newCondition, notes)
            }
        }
    }

    /**
     * Updates patient's periodontal pocket depths and bleeding status from voice dictation.
     */
    /** Deepest undo history kept, so a long charting session cannot grow unboundedly. */
    private const val MAX_VOICE_UNDO_DEPTH = 20

    private val _voiceUndoPoints = MutableStateFlow<List<VoiceUndoPoint>>(emptyList())
    val voiceUndoPoints: StateFlow<List<VoiceUndoPoint>> = _voiceUndoPoints.asStateFlow()

    /**
     * Snapshots a patient's chart before a voice command writes to it.
     *
     * Called once per utterance, not per reading, so undoing a multi-tooth dictation reverts
     * the whole thing rather than peeling it back one tooth at a time.
     */
    fun captureVoiceUndoPoint(patientId: String, description: String) {
        val patient = _patients.value.firstOrNull { it.id == patientId } ?: return
        val point = VoiceUndoPoint(
            patientId = patientId,
            description = description,
            capturedAtEpochMs = System.currentTimeMillis(),
            examAnswers = patient.examAnswers,
            teeth = patient.teeth
        )
        _voiceUndoPoints.value = (_voiceUndoPoints.value + point).takeLast(MAX_VOICE_UNDO_DEPTH)
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.voiceUndoDao.insertUndoPoint(point)
            }
        }
    }

    /**
     * Loads persisted voice undo snapshots from SQLite for a patient upon opening their chart.
     */
    fun loadPersistedVoiceUndoPoints(patientId: String) {
        if (!LocalDatabaseManager.isInitialized) return
        val persisted = LocalDatabaseManager.voiceUndoDao.getUndoPointsForPatient(patientId)
        if (persisted.isNotEmpty()) {
            _voiceUndoPoints.value = persisted.takeLast(MAX_VOICE_UNDO_DEPTH)
        }
    }

    /**
     * Reverts the most recent voice entry, restoring the chart to its state just before it.
     *
     * @return what was undone, for confirmation back to the clinician, or null when the undo
     *         history is empty.
     */
    fun undoLastVoiceEntry(patientId: String? = null): String? {
        val point = _voiceUndoPoints.value.lastOrNull()
            ?: (if (patientId != null && LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.voiceUndoDao.getUndoPointsForPatient(patientId).lastOrNull()
            } else null)
            ?: return null

        _voiceUndoPoints.value = _voiceUndoPoints.value.filterNot { it.capturedAtEpochMs == point.capturedAtEpochMs }

        var changedTeeth: Map<Int, ToothRecord> = emptyMap()
        _patients.update { list ->
            list.map { patient ->
                if (patient.id != point.patientId) return@map patient
                // Only the teeth the write actually altered need restoring, so undo does not
                // rewrite a whole dentition.
                changedTeeth = point.teeth.filter { (number, before) ->
                    patient.teeth[number] != before
                }
                patient.copy(examAnswers = point.examAnswers, teeth = point.teeth)
            }
        }

        // A patient with no prior answers restores to empty ones: the JSON column cannot hold
        // the absence of a record, and empty is what nothing-recorded reads as.
        val restoredExam = point.examAnswers ?: ExaminationAnswers()
        val teethToRestore = changedTeeth
        repositoryScope.launch {
            if (!LocalDatabaseManager.isInitialized) return@launch
            LocalDatabaseManager.voiceUndoDao.popLatestUndoPoint(point.patientId)
            LocalDatabaseManager.patientDao.updateExaminationAnswers(point.patientId, restoredExam)
            teethToRestore.forEach { (number, tooth) ->
                LocalDatabaseManager.toothDao.updateToothCondition(
                    point.patientId, number, tooth.condition, tooth.notes
                )
            }
        }

        if (_isPerioAudioToneEnabled.value) {
            com.example.thornburydental.speech.PerioAudioFeedbackManager.playUndoTone()
        }

        return point.description
    }

    /**
     * Records one dictated probing reading.
     *
     * @param siteLabel the probing site, e.g. "Buccal". Empty when none was stated. Part of
     *        the entry identity, so recording buccal and mesial for one tooth keeps both
     *        rather than the second overwriting the first.
     * @param provenance audit record for this value. Null only for non-voice callers.
     */
    fun applyVoicePeriodontalPocket(
        patientId: String,
        toothNumber: Int,
        depthMm: Int,
        isBleeding: Boolean = false,
        siteLabel: String = "",
        provenance: VoiceChartEntry? = null
    ) {
        val sitePart = if (siteLabel.isBlank()) "" else " $siteLabel"
        val entryPrefix = "Tooth $toothNumber$sitePart:"
        val pocketStr = "$entryPrefix ${depthMm}mm" + if (isBleeding) " (Bleeding)" else ""

        // The lambda must stay free of side effects. StateFlow.update re-runs it whenever
        // the compare-and-set loses, and the previous version called updateExaminationAnswers
        // from inside it - which guaranteed that loss and ran the non-idempotent tooth-note
        // append twice.
        val committed = _patients.updateAndGet { list ->
            list.map { patient ->
                if (patient.id != patientId) return@map patient

                val currentExam = patient.examAnswers ?: ExaminationAnswers()

                val updatedPockets =
                    (currentExam.periodontalPockets.filterNot { it.startsWith(entryPrefix) } + pocketStr)
                        .distinct()

                val bleedingTag = "Tooth $toothNumber bleeding"
                val updatedBleeding = if (isBleeding) {
                    (currentExam.periodontalBleeding + bleedingTag).distinct()
                } else {
                    currentExam.periodontalBleeding
                }

                val updatedExam = currentExam.copy(
                    periodontalPockets = updatedPockets,
                    periodontalBleeding = updatedBleeding,
                    voiceEntries = if (provenance == null) {
                        currentExam.voiceEntries
                    } else {
                        currentExam.voiceEntries + provenance.copy(applied = pocketStr)
                    }
                )

                val updatedTeeth = patient.teeth.toMutableMap()
                val targetKey = resolveToothKey(updatedTeeth, toothNumber)
                if (targetKey != null) {
                    val currentTooth = updatedTeeth.getValue(targetKey)
                    val noteEntry = "Pocket$sitePart: ${depthMm}mm" + if (isBleeding) " [BOP]" else ""
                    // Replace rather than append: re-probing the same site during one visit
                    // should correct the reading, not accumulate a history in a notes string.
                    val keptNotes = currentTooth.notes
                        .split(" | ")
                        .filter { it.isNotBlank() && !it.startsWith("Pocket$sitePart:") }
                    val updatedNote = (keptNotes + noteEntry).joinToString(" | ")
                    updatedTeeth[targetKey] = currentTooth.copy(notes = updatedNote)
                }

                patient.copy(examAnswers = updatedExam, teeth = updatedTeeth)
            }
        }

        // Persist from the committed state, once, outside the update loop.
        val patient = committed.firstOrNull { it.id == patientId } ?: return
        val exam = patient.examAnswers ?: return
        repositoryScope.launch {
            if (!LocalDatabaseManager.isInitialized) return@launch
            LocalDatabaseManager.patientDao.updateExaminationAnswers(patientId, exam)
            // Tooth notes used to be dropped here, so a dictated reading disappeared from the
            // tooth record on restart while surviving in the exam answers.
            val toothKey = resolveToothKey(patient.teeth, toothNumber)
            if (toothKey != null) {
                val tooth = patient.teeth.getValue(toothKey)
                LocalDatabaseManager.toothDao.updateToothCondition(
                    patientId, toothKey, tooth.condition, tooth.notes
                )
            }
        }

        // Auditory confirmation beeps: low beep for 1-3mm, alert tone for 5+mm or bleeding
        if (_isPerioAudioToneEnabled.value) {
            com.example.thornburydental.speech.PerioAudioFeedbackManager.playPocketConfirmed(depthMm, isBleeding)
        }
    }

    /**
     * Finds the teeth-map key for a spoken tooth number, whichever scheme the map is keyed in.
     */
    private fun resolveToothKey(teeth: Map<Int, ToothRecord>, toothNumber: Int): Int? =
        if (teeth.containsKey(toothNumber)) {
            toothNumber
        } else {
            teeth.entries.firstOrNull {
                it.value.number == toothNumber || it.value.fdiNumber == toothNumber
            }?.key
        }

    /**
     * Appends a dictated narrative note to the section it was addressed to.
     *
     * @param targetSection which field the note belongs in. The parser routes a spoken
     *        "Diagnosis:" heading here; this parameter did not exist before, so the parser
     *        computed a target section that the repository then ignored, and every dictated
     *        note landed in clinicianNotes regardless.
     * @param provenance audit record for this note. Null only for non-voice callers.
     */
    fun appendVoiceClinicalNote(
        patientId: String,
        noteText: String,
        targetSection: String = "clinicianNotes",
        provenance: VoiceChartEntry? = null
    ) {
        val trimmed = noteText.trim()
        if (trimmed.isBlank()) return

        val toDiagnosis = targetSection == "diagnosis"
        val sectionLabel = if (toDiagnosis) "diagnosis notes" else "clinical notes"

        // Side-effect-free lambda; persistence happens once, after the state is committed.
        val committed = _patients.updateAndGet { list ->
            list.map { patient ->
                if (patient.id != patientId) return@map patient

                val currentExam = patient.examAnswers ?: ExaminationAnswers()
                val sectionApplied = if (toDiagnosis) {
                    currentExam.copy(
                        otherDiagnosesNotes = appendNoteLine(currentExam.otherDiagnosesNotes, trimmed)
                    )
                } else {
                    currentExam.copy(
                        clinicianNotes = appendNoteLine(currentExam.clinicianNotes, trimmed)
                    )
                }

                val updatedExam = if (provenance == null) {
                    sectionApplied
                } else {
                    sectionApplied.copy(
                        voiceEntries = sectionApplied.voiceEntries + provenance.copy(
                            applied = "Added to " + sectionLabel + ": " + trimmed
                        )
                    )
                }

                patient.copy(examAnswers = updatedExam)
            }
        }

        val exam = committed.firstOrNull { it.id == patientId }?.examAnswers ?: return
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.patientDao.updateExaminationAnswers(patientId, exam)
            }
        }
    }

    private fun appendNoteLine(existing: String, addition: String): String {
        val current = existing.trim()
        return if (current.isEmpty()) addition else current + "\n• " + addition
    }

    /**
     * Applies a complete batch of structured clinical findings extracted by AI / voice charting.
     * Logs each discrete clinical entity into its separate dedicated field:
     * - Tooth Conditions -> Odontogram
     * - Pocket Depths & Bleeding -> Periodontal Chart
     * - Recommended Procedures -> Treatment Plan
     * - Complaints, Pain, Sensitivity, Soft Tissue, Calculus, Caries Risk, Diagnosis -> Respective Examination Fields
     * - Extra unclassified remarks -> Clinical Notes
     */
    fun applyClinicalFindings(
        patientId: String,
        findings: ClinicalFindings,
        clinicianName: String? = null
    ): Boolean {
        if (findings.isEmpty) return false

        val undoDesc = buildString {
            append("Voice Dictation (")
            val parts = mutableListOf<String>()
            if (findings.demographics != null && findings.demographics.hasAnyField) parts.add("demographics")
            if (findings.toothConditions.isNotEmpty()) parts.add("${findings.toothConditions.size} teeth")
            if (findings.perioMeasurements.isNotEmpty()) parts.add("${findings.perioMeasurements.size} perio sites")
            if (findings.treatmentPlanItems.isNotEmpty()) parts.add("${findings.treatmentPlanItems.size} plans")
            if (findings.examFindings.chiefComplaints.isNotEmpty()) parts.add("${findings.examFindings.chiefComplaints.size} complaints")
            if (findings.examFindings.extraNotes.isNotEmpty()) parts.add("${findings.examFindings.extraNotes.size} notes")
            append(parts.joinToString(", "))
            append(")")
        }
        captureVoiceUndoPoint(patientId, undoDesc)

        val activeClinician = clinicianName ?: clinicianDisplayName.value
        val provenance = VoiceChartEntry(
            clinicianName = activeClinician,
            transcript = findings.rawTranscript,
            confidence = findings.confidence,
            reviewRequired = findings.requiresReview
        )

        // 1. Apply tooth conditions to Odontogram
        for (cond in findings.toothConditions) {
            val surfaceNote = if (cond.surface.isNotBlank()) "Surface: ${cond.surface}" else ""
            val fullNote = listOf(surfaceNote, cond.notes).filter { it.isNotBlank() }.joinToString(" | ")
            updateToothCondition(patientId, cond.toothNumber, cond.condition, fullNote)
        }

        // 2. Apply periodontal pocket depths and BOP
        for (perio in findings.perioMeasurements) {
            applyVoicePeriodontalPocket(
                patientId = patientId,
                toothNumber = perio.toothNumber,
                depthMm = perio.depthMm,
                isBleeding = perio.isBleeding,
                siteLabel = perio.site,
                provenance = provenance
            )
        }

        // 3. Apply Treatment Plan Items to Treatment Plans
        if (findings.treatmentPlanItems.isNotEmpty()) {
            val steps = findings.treatmentPlanItems.mapIndexed { idx, item ->
                PlanStep(
                    id = "step-${System.currentTimeMillis()}-$idx",
                    toothNumber = item.toothNumber,
                    toothNumbers = if (item.toothNumber != null) listOf(item.toothNumber) else emptyList(),
                    procedure = item.procedure,
                    code = if (item.code.isNotBlank()) item.code else "D0100",
                    fee = if (item.estimatedCost > 0) item.estimatedCost else 150.0,
                    completed = false
                )
            }
            createTreatmentPlan(
                patientId = patientId,
                title = "Voice Dictated Treatment Plan",
                clinicianName = activeClinician,
                diagnosis = findings.examFindings.diagnosis.ifBlank { "Clinical Dictation Plan" },
                steps = steps
            )
        }

        // 4. Update discrete Clinical Examination Fields, separate Patient Diagnosis, and Demographics
        val exam = findings.examFindings
        val demo = findings.demographics
        _patients.updateAndGet { list ->
            list.map { patient ->
                if (patient.id != patientId) return@map patient

                val updatedName = if (demo != null && demo.name.isNotBlank()) demo.name else patient.name
                val updatedDob = if (demo != null && demo.dob.isNotBlank()) {
                    demo.dob
                } else if (demo != null && demo.ageYears != null) {
                    val cal = Calendar.getInstance()
                    cal.add(Calendar.YEAR, -demo.ageYears)
                    SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(cal.time)
                } else patient.dob
                val updatedPhone = if (demo != null && demo.phone.isNotBlank()) demo.phone else patient.phone
                val updatedEmail = if (demo != null && demo.email.isNotBlank()) demo.email else patient.email
                val updatedAddress = if (demo != null && demo.address.isNotBlank()) demo.address else patient.address
                val updatedIsChild = demo?.isChild ?: patient.isChild
                val teethChanged = patient.isChild != updatedIsChild
                val newTeeth = if (teethChanged) generateDefaultTeeth(updatedIsChild) else patient.teeth
                val updatedMedHistory = if (demo != null && demo.medicalHistory.isNotBlank()) {
                    if (patient.medicalHistory.isBlank()) demo.medicalHistory else "${patient.medicalHistory}\n${demo.medicalHistory}"
                } else patient.medicalHistory
                val updatedFamHistory = if (demo != null && demo.familyHistory.isNotBlank()) {
                    if (patient.familyHistory.isBlank()) demo.familyHistory else "${patient.familyHistory}\n${demo.familyHistory}"
                } else patient.familyHistory
                val updatedPastDental = if (demo != null && demo.pastDentalHistory.isNotBlank()) {
                    if (patient.pastDentalHistory.isBlank()) demo.pastDentalHistory else "${patient.pastDentalHistory}\n${demo.pastDentalHistory}"
                } else patient.pastDentalHistory
                val newAllergies = demo?.allergies?.map {
                    Allergy(
                        allergen = it.allergen,
                        severity = it.severity,
                        reaction = it.reaction
                    )
                } ?: emptyList()
                val updatedAllergies = (patient.allergies + newAllergies).distinctBy { it.allergen.lowercase() }
                val updatedAlerts = (patient.medicalAlerts + (demo?.medicalAlerts ?: emptyList())).distinct()

                val currentExam = patient.examAnswers ?: ExaminationAnswers()

                val updatedComplaints = (currentExam.chiefComplaints + exam.chiefComplaints).distinct()
                val updatedComplaintOther = if (exam.chiefComplaintOther.isNotBlank()) exam.chiefComplaintOther else currentExam.chiefComplaintOther
                val updatedPain = if (exam.painSeverity.isNotBlank()) exam.painSeverity else currentExam.painSeverity
                val updatedSensitivity = (currentExam.sensitivityTriggers + exam.sensitivityTriggers).distinct()
                val updatedRecession = (currentExam.gingivalRecession + exam.gingivalRecession).distinct()
                val updatedSoftTissue = (currentExam.softTissue + exam.softTissue).distinct()
                val updatedCalculus = (currentExam.calculus + exam.calculus).distinct()
                val updatedStains = (currentExam.stains + exam.stains).distinct()
                val updatedTmj = (currentExam.tmjAssessment + exam.tmjAssessment).distinct()
                val updatedHabits = (currentExam.functionalHabits + exam.functionalHabits).distinct()
                val updatedCariesRisk = if (exam.cariesRisk.isNotBlank()) exam.cariesRisk else currentExam.cariesRisk
                val updatedBrushing = when {
                    exam.brushingFrequency.isNotBlank() -> exam.brushingFrequency
                    exam.oralHygiene.isNotBlank() -> exam.oralHygiene
                    else -> currentExam.brushingFrequency
                }
                val updatedFlossing = if (exam.flossingFrequency.isNotBlank()) exam.flossingFrequency else currentExam.flossingFrequency
                val updatedDiagnosesConditions = if (exam.diagnosis.isNotBlank()) {
                    (currentExam.otherDiagnosesConditions + exam.diagnosis).distinct()
                } else {
                    currentExam.otherDiagnosesConditions
                }

                // ONLY extra / general notes go into clinicianNotes!
                val updatedClinicianNotes = if (exam.extraNotes.isNotEmpty()) {
                    appendNoteLine(currentExam.clinicianNotes, exam.extraNotes.joinToString("\n• "))
                } else {
                    currentExam.clinicianNotes
                }

                val newExamAnswers = currentExam.copy(
                    chiefComplaints = updatedComplaints,
                    chiefComplaintOther = updatedComplaintOther,
                    painSeverity = updatedPain,
                    sensitivityTriggers = updatedSensitivity,
                    gingivalRecession = updatedRecession,
                    softTissue = updatedSoftTissue,
                    calculus = updatedCalculus,
                    stains = updatedStains,
                    tmjAssessment = updatedTmj,
                    functionalHabits = updatedHabits,
                    cariesRisk = updatedCariesRisk,
                    brushingFrequency = updatedBrushing,
                    flossingFrequency = updatedFlossing,
                    otherDiagnosesConditions = updatedDiagnosesConditions,
                    clinicianNotes = updatedClinicianNotes,
                    voiceEntries = currentExam.voiceEntries + provenance.copy(
                        applied = "Voice dictation logged across discrete clinical fields"
                    )
                )

                // Dedicated Patient Diagnosis record
                val newDiagnosis = if (exam.diagnosis.isNotBlank()) {
                    PatientDiagnosis(
                        primaryDiagnosis = exam.diagnosis,
                        clinicalFindings = "Recorded via clinical voice dictation",
                        prognosis = exam.prognosis.ifBlank { "Good" },
                        dateRecorded = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date()),
                        lastUpdated = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date()),
                        clinicianName = activeClinician
                    )
                } else {
                    patient.diagnosis
                }

                patient.copy(
                    name = updatedName,
                    dob = updatedDob,
                    phone = updatedPhone,
                    email = updatedEmail,
                    address = updatedAddress,
                    isChild = updatedIsChild,
                    teeth = newTeeth,
                    medicalHistory = updatedMedHistory,
                    familyHistory = updatedFamHistory,
                    pastDentalHistory = updatedPastDental,
                    allergies = updatedAllergies,
                    medicalAlerts = updatedAlerts,
                    examAnswers = newExamAnswers,
                    diagnosis = newDiagnosis
                )
            }
        }

        // Persist patient demographics, exam answers, teeth & diagnosis to SQLite
        val updatedPatient = _patients.value.firstOrNull { it.id == patientId }
        if (updatedPatient != null) {
            repositoryScope.launch {
                if (LocalDatabaseManager.isInitialized) {
                    LocalDatabaseManager.patientDao.insertPatient(updatedPatient)
                }
            }
        }

        return true
    }

    fun issuePrescription(
        patient: Patient,
        clinicianName: String,
        drugName: String,
        dosage: String,
        frequency: String,
        duration: String,
        instructions: String,
        overrideReason: String? = null,
        safetyReviewSummary: String? = null,
        medicationReviewConfirmed: Boolean = false,
        saveAsPreset: Boolean = false,
        presetCategory: String = "Custom"
    ): Prescription {
        require(medicationReviewConfirmed && !safetyReviewSummary.isNullOrBlank()) {
            "Clinician medication review confirmation and context are required before prescribing."
        }
        val safetyReport = ClinicalCorpusRepository.evaluatePrescriptionContext(patient, drugName)
        require(!safetyReport.isBlocked || !overrideReason.isNullOrBlank()) {
            "A clinician must enter a justification before overriding a medication safety block."
        }
        if (saveAsPreset && drugName.isNotBlank()) {
            val exists = _medicationPresets.value.any { it.name.equals(drugName.trim(), ignoreCase = true) }
            if (!exists) {
                addMedicationPreset(
                    name = drugName,
                    dosage = dosage,
                    frequency = frequency,
                    duration = duration,
                    instructions = instructions,
                    category = presetCategory
                )
            }
        }
        var createdRx: Prescription? = null
        _prescriptions.update { current ->
            val newRx = Prescription(
                id = "rx-${(8400 + current.size + 1)}",
                patientId = patient.id,
                patientName = patient.name,
                clinicianName = clinicianName,
                drugName = drugName,
                dosage = dosage,
                frequency = frequency,
                duration = duration,
                instructions = instructions,
                issueDate = "Today, Just now",
                overrideReason = overrideReason?.trim()?.takeIf { it.isNotEmpty() },
                safetyReviewSummary = safetyReviewSummary.trim().takeIf { it.isNotEmpty() }
            )
            createdRx = newRx
            listOf(newRx) + current
        }
        val rx = createdRx!!
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.prescriptionDao.insertPrescription(rx)
            }
            val durationDays = duration.filter { it.isDigit() }.toIntOrNull() ?: 5
            NetworkClient.issuePrescription(
                patientId = patient.id,
                drug = drugName,
                dose = dosage,
                frequency = frequency,
                durationDays = durationDays,
                indication = instructions,
                overrideReason = overrideReason,
                safetyReviewSummary = safetyReviewSummary,
                clinicianConfirmation = medicationReviewConfirmed
            )
        }
        return rx
    }

    fun addMedicationPreset(
        name: String,
        dosage: String,
        frequency: String,
        duration: String,
        instructions: String,
        category: String = "Custom"
    ): MedicationPreset {
        val newPreset = MedicationPreset(
            id = "preset-${System.currentTimeMillis()}",
            name = name.trim(),
            dosage = dosage.trim(),
            frequency = frequency.trim(),
            duration = duration.trim(),
            instructions = instructions.trim(),
            category = category.trim().ifBlank { "Custom" },
            isCustom = true
        )
        _medicationPresets.update { current ->
            current + newPreset
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.medicationPresetDao.insertPreset(newPreset)
            }
        }
        return newPreset
    }

    fun updateMedicationPreset(preset: MedicationPreset) {
        _medicationPresets.update { current ->
            current.map { if (it.id == preset.id) preset else it }
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.medicationPresetDao.updatePreset(preset)
            }
        }
    }

    fun deleteMedicationPreset(presetId: String) {
        _medicationPresets.update { current ->
            current.filterNot { it.id == presetId }
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.medicationPresetDao.deletePreset(presetId)
            }
        }
    }

    fun resetMedicationPresetsToDefaults() {
        val defaults = MedicationPreset.defaultPresets
        _medicationPresets.value = defaults
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.medicationPresetDao.resetToDefaults(defaults)
            }
        }
    }

    fun togglePlanLock(planId: String) {
        var updatedLock = true
        var updatedHash = ""
        _treatmentPlans.update { list ->
            list.map { plan ->
                if (plan.id == planId) {
                    val nextLock = !plan.isLocked
                    val newHash = if (nextLock) {
                        computeCanonicalPlanHash(plan.id, plan.patientId, plan.diagnosis, plan.steps)
                    } else {
                        "sha256:UNLOCKED_EDITING_STAGE"
                    }
                    updatedLock = nextLock
                    updatedHash = newHash
                    plan.copy(isLocked = nextLock, tamperHash = newHash)
                } else plan
            }
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.treatmentPlanDao.togglePlanLock(planId, updatedLock, updatedHash)
            }
        }
    }

    fun togglePlanStepCompletion(planId: String, stepId: String) {
        _treatmentPlans.update { list ->
            list.map { plan ->
                if (plan.id == planId) {
                    val updatedSteps = plan.steps.map { step ->
                        if (step.id == stepId) step.copy(completed = !step.completed) else step
                    }
                    plan.copy(steps = updatedSteps)
                } else plan
            }
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.treatmentPlanDao.toggleStepCompletion(planId, stepId)
            }
        }
    }

    fun createTreatmentPlan(
        patientId: String,
        title: String = "Comprehensive Treatment Plan",
        clinicianName: String,
        diagnosis: String = "",
        steps: List<PlanStep>
    ): TreatmentPlan {
        val planId = "plan-" + System.currentTimeMillis()
        val tamperHash = computeCanonicalPlanHash(planId, patientId, diagnosis, steps)
        val dateCreated = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())

        val newPlan = TreatmentPlan(
            id = planId,
            patientId = patientId,
            title = title,
            clinicianName = clinicianName,
            diagnosis = diagnosis,
            dateCreated = dateCreated,
            isLocked = true,
            tamperHash = tamperHash,
            steps = steps,
            addenda = emptyList()
        )
        _treatmentPlans.update { listOf(newPlan) + it }
        val details = steps.joinToString("; ") { "${it.procedure} (${it.code})" }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.treatmentPlanDao.insertTreatmentPlan(newPlan)
            }
            NetworkClient.createTreatmentPlan(
                patientId = patientId,
                diagnosis = diagnosis,
                details = details
            )
        }
        return newPlan
    }

    /**
     * Updates or records the singular, persistent clinical diagnosis for a patient.
     * Persisted to SQLite and updated in reactive state.
     */
    fun updatePatientDiagnosis(patientId: String, diagnosis: PatientDiagnosis) {
        _patients.update { list ->
            list.map { p ->
                if (p.id == patientId) {
                    p.copy(diagnosis = diagnosis)
                } else p
            }
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.patientDao.updateDiagnosis(patientId, diagnosis)
            }
        }
    }

    fun addPlanAddendum(planId: String, author: String, note: String) {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        var createdAddendum: PlanAddendum? = null
        _treatmentPlans.update { list ->
            list.map { plan ->
                if (plan.id == planId) {
                    val newAddendum = PlanAddendum(
                        id = "add-${System.currentTimeMillis()}",
                        author = author,
                        text = note,
                        date = dateStr
                    )
                    createdAddendum = newAddendum
                    plan.copy(addenda = plan.addenda + newAddendum)
                } else plan
            }
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized && createdAddendum != null) {
                LocalDatabaseManager.treatmentPlanDao.addPlanAddendum(planId, createdAddendum)
            }
        }
    }

    /**
     * Safety cross-check: Checks whether the chosen drug triggers an allergy warning for the patient.
     */
    fun checkAllergyConflict(patient: Patient, drugName: String): String? {
        val lowerDrug = drugName.lowercase()
        for (allergy in patient.allergies) {
            val lowerAllergen = allergy.allergen.lowercase()
            if (lowerDrug.contains(lowerAllergen) ||
                ((lowerDrug.contains("amoxicillin") || lowerDrug.contains("co-amoxiclav") || lowerDrug.contains("ampicillin")) && lowerAllergen.contains("penicillin")) ||
                (lowerDrug.contains("penicillin") && (lowerAllergen.contains("amoxicillin") || lowerAllergen.contains("co-amoxiclav") || lowerAllergen.contains("ampicillin"))) ||
                ((lowerDrug.contains("ibuprofen") || lowerDrug.contains("aspirin") || lowerDrug.contains("naproxen")) && lowerAllergen.contains("nsaid"))
            ) {
                return "ALLERGY WARNING: Patient has recorded ${allergy.severity} allergy to ${allergy.allergen} (${allergy.reaction})."
            }
        }
        return null
    }

    // =========================================================================
    // Diagnostic Reports & Imaging
    // =========================================================================
    private val _reports = MutableStateFlow<List<DiagnosticReport>>(emptyList())
    val reports: StateFlow<List<DiagnosticReport>> = _reports.asStateFlow()

    fun addDiagnosticReport(
        patientId: String,
        clinicianName: String,
        kind: String,
        title: String,
        summary: String,
        releasedImmediately: Boolean = false,
        image: String? = null
    ): DiagnosticReport {
        val timestamp = "Today, " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val newReport = DiagnosticReport(
            id = "rp-${System.currentTimeMillis()}",
            patientId = patientId,
            clinicianName = clinicianName,
            kind = kind,
            title = title,
            summary = summary,
            takenAt = timestamp,
            releasedAt = if (releasedImmediately) timestamp else null,
            image = image
        )
        _reports.update { listOf(newReport) + it }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.reportDao.insertReport(newReport)
            }
        }
        return newReport
    }

    fun addReport(
        patientId: String,
        kind: String,
        title: String,
        summary: String,
        clinicianName: String = AuthRepository.currentUser.value?.name ?: "Dr. Ingrid Halvorsen",
        attachments: List<ReportAttachment> = emptyList()
    ): DiagnosticReport {
        val timestamp = "Today, " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val newReport = DiagnosticReport(
            id = "rp-${System.currentTimeMillis()}",
            patientId = patientId,
            clinicianName = clinicianName,
            kind = kind,
            title = title,
            summary = summary,
            takenAt = timestamp,
            releasedAt = null,
            image = null,
            attachments = attachments
        )
        _reports.update { listOf(newReport) + it }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.reportDao.insertReport(newReport)
            }
            NetworkClient.uploadReport(
                patientId = patientId,
                kind = kind,
                title = title,
                clinician = clinicianName,
                summary = summary,
                attachments = attachments
            )
        }
        return newReport
    }

    fun toggleReportRelease(reportId: String) {
        _reports.update { list ->
            list.map { report ->
                if (report.id == reportId) {
                    report.copy(
                        releasedAt = if (report.releasedAt == null) "Today, Just now" else null
                    )
                } else {
                    report
                }
            }
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.reportDao.toggleReportRelease(reportId)
            }
        }
    }

    /**
     * Reads the bytes behind a content:// Uri and uploads them to the backend's
     * /uploads endpoint, returning a ReportAttachment whose `uri` is the resulting
     * remote (server-hosted) URL rather than the local content:// Uri.
     */
    /**
     * Saves a user-picked document/image as a real report attachment.
     *
     * This app runs fully offline, on a single phone, with no companion server it can rely on
     * being reachable - so attachments are copied into this app's own private on-device storage
     * (`context.filesDir`) rather than uploaded anywhere. That storage survives app restarts and
     * needs no permissions or network connectivity, matching how the rest of this repository
     * (patients, reports, etc.) is already persisted locally via [LocalDatabaseManager].
     */
    suspend fun uploadAttachment(
        context: android.content.Context,
        uri: android.net.Uri,
        displayName: String,
        mimeType: String,
        sizeStr: String
    ): Result<ReportAttachment> = withContext(Dispatchers.IO) {
        try {
            val attachmentsDir = java.io.File(context.filesDir, "report_attachments").apply { mkdirs() }
            val id = "att-${System.currentTimeMillis()}-${(0..999).random()}"
            val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val destFile = java.io.File(attachmentsDir, "$id-$safeName")

            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
                true
            } ?: false

            if (!copied) {
                return@withContext Result.failure(java.io.IOException("Could not read the selected file"))
            }

            // Generate encrypted low-res WebP thumbnail for images / radiographs
            val isImageOrDicom = mimeType.startsWith("image/") ||
                    displayName.endsWith(".jpg", ignoreCase = true) ||
                    displayName.endsWith(".jpeg", ignoreCase = true) ||
                    displayName.endsWith(".png", ignoreCase = true) ||
                    displayName.endsWith(".dcm", ignoreCase = true)

            val thumbFile = if (isImageOrDicom) {
                try {
                    com.example.thornburydental.data.security.EncryptedThumbnailManager.generateAndEncryptThumbnail(
                        context = context,
                        sourceFile = destFile,
                        attachmentId = id
                    )
                } catch (e: Exception) {
                    Log.w("DentalRepository", "Failed to generate thumbnail for $id", e)
                    null
                }
            } else null

            Result.success(
                ReportAttachment(
                    id = id,
                    name = displayName,
                    sizeStr = sizeStr,
                    mimeType = mimeType,
                    uri = destFile.absolutePath,
                    thumbnailUri = thumbFile?.absolutePath
                )
            )
        } catch (e: Exception) {
            Log.e("DentalRepository", "uploadAttachment: failed to save selected file locally", e)
            Result.failure(e)
        }
    }

    // =========================================================================
    // Patient Registration & Demographics Management
    // =========================================================================
    fun registerPatient(
        name: String,
        opNo: String?,
        dob: String,
        phone: String,
        email: String,
        address: String,
        allergies: List<Allergy>,
        medicalAlerts: List<String>,
        medicalHistory: String,
        isChild: Boolean = false
    ): Patient {
        var createdPatient: Patient? = null
        _patients.update { current ->
            val nextNum = current.size + 1
            val newId = "p${System.currentTimeMillis()}"
            val finalOpNo = if (opNo.isNullOrBlank()) "OP-${40000 + nextNum}" else opNo

            val newPatient = Patient(
                id = newId,
                opNo = finalOpNo,
                name = name,
                dob = dob,
                phone = phone,
                email = email,
                address = address,
                isChild = isChild,
                medicalHistory = medicalHistory,
                familyHistory = "None recorded at registration.",
                pastDentalHistory = "Initial registration visit.",
                lastVisit = "Today (New)",
                medicalAlerts = medicalAlerts,
                allergies = allergies,
                teeth = generateDefaultTeeth(isChild)
            )
            createdPatient = newPatient
            listOf(newPatient) + current
        }
        val p = createdPatient!!
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.patientDao.insertPatient(p)
            }
            NetworkClient.createPatient(
                name = p.name,
                opNo = p.opNo,
                dob = p.dob,
                phone = p.phone,
                email = p.email,
                address = p.address
            )
        }
        return p
    }

    fun updatePatientDemographics(
        patientId: String,
        opNo: String?,
        name: String,
        phone: String,
        email: String,
        address: String,
        medicalHistory: String,
        familyHistory: String,
        pastDentalHistory: String,
        dob: String? = null,
        isChild: Boolean = false
    ) {
        _patients.update { list ->
            list.map { p ->
                if (p.id == patientId) {
                    val teethChanged = p.isChild != isChild
                    val newTeeth = if (teethChanged) generateDefaultTeeth(isChild) else p.teeth
                    p.copy(
                        opNo = opNo ?: p.opNo,
                        name = name,
                        phone = phone,
                        email = email,
                        address = address,
                        isChild = isChild,
                        medicalHistory = medicalHistory,
                        familyHistory = familyHistory,
                        pastDentalHistory = pastDentalHistory,
                        dob = dob ?: p.dob,
                        teeth = newTeeth
                    )
                } else p
            }
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.patientDao.updatePatientDemographics(
                    patientId = patientId,
                    opNo = opNo,
                    name = name,
                    phone = phone,
                    email = email,
                    address = address,
                    medicalHistory = medicalHistory,
                    familyHistory = familyHistory,
                    pastDentalHistory = pastDentalHistory,
                    dob = dob,
                    isChild = isChild
                )
            }
        }
    }

    fun updateExaminationAnswers(patientId: String, answers: ExaminationAnswers) {
        _patients.update { list ->
            list.map { p ->
                if (p.id == patientId) {
                    p.copy(examAnswers = answers)
                } else p
            }
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.patientDao.updateExaminationAnswers(patientId, answers)
            }
        }
    }

    fun addPatientAllergy(patientId: String, allergen: String, severity: String, reaction: String) {
        val newAllergy = Allergy(
            allergen = allergen.trim(),
            severity = severity.trim(),
            reaction = reaction.trim()
        )
        _patients.update { list ->
            list.map { patient ->
                if (patient.id == patientId) {
                    patient.copy(allergies = patient.allergies + newAllergy)
                } else {
                    patient
                }
            }
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.patientDao.addAllergy(patientId, newAllergy)
            }
        }
    }

    fun removePatientAllergy(patientId: String, allergen: String) {
        val trimmed = allergen.trim()
        _patients.update { list ->
            list.map { patient ->
                if (patient.id == patientId) {
                    patient.copy(allergies = patient.allergies.filterNot { it.allergen.equals(trimmed, ignoreCase = true) })
                } else {
                    patient
                }
            }
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.patientDao.removeAllergy(patientId, trimmed)
            }
        }
    }

    fun addPatientMedicalAlert(patientId: String, alert: String) {
        val trimmed = alert.trim()
        if (trimmed.isEmpty()) return
        _patients.update { list ->
            list.map { patient ->
                if (patient.id == patientId) {
                    patient.copy(medicalAlerts = patient.medicalAlerts + trimmed)
                } else {
                    patient
                }
            }
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.patientDao.addMedicalAlert(patientId, trimmed)
            }
        }
    }

    fun removePatientMedicalAlert(patientId: String, alert: String) {
        val trimmed = alert.trim()
        _patients.update { list ->
            list.map { patient ->
                if (patient.id == patientId) {
                    patient.copy(medicalAlerts = patient.medicalAlerts.filterNot { it.equals(trimmed, ignoreCase = true) })
                } else {
                    patient
                }
            }
        }
        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.patientDao.removeMedicalAlert(patientId, trimmed)
            }
        }
    }

    // --- User Profile & Preferences Management ---

    private val _userPreferences = MutableStateFlow<UserProfilePreferences?>(null)
    val userPreferences: StateFlow<UserProfilePreferences?> = _userPreferences.asStateFlow()

    fun saveUserPreferences(prefs: UserProfilePreferences) {
        _userPreferences.value = prefs
        if (prefs.fullName.isNotBlank()) {
            _clinicianDisplayName.value = prefs.fullName
            AuthRepository.updateCurrentUserName(prefs.fullName)
        }
        _morningReminderEnabled.value = prefs.morningReminderEnabled
        _morningReminderTime.value = prefs.morningReminderTime
        _chairsideReminderDefaultMin.value = prefs.chairsideReminderDefaultMin

        repositoryScope.launch {
            if (LocalDatabaseManager.isInitialized) {
                LocalDatabaseManager.userPreferencesDao.savePreferences(prefs)
            }
        }

        val ctx = LocalDatabaseManager.appContext
        if (ctx != null) {
            if (prefs.morningReminderEnabled) {
                com.example.thornburydental.reminder.ReminderManager.scheduleDailyMorningBriefing(ctx, prefs.morningReminderTime)
            } else {
                com.example.thornburydental.reminder.ReminderManager.cancelDailyMorningBriefing(ctx)
            }
        }
    }

    fun isOnboardingCompleted(): Boolean {
        if (_userPreferences.value?.isOnboardingCompleted == true) return true
        return if (LocalDatabaseManager.isInitialized) {
            LocalDatabaseManager.userPreferencesDao.isOnboardingCompleted()
        } else {
            false
        }
    }

    fun completeOnboarding(prefs: UserProfilePreferences) {
        val completed = prefs.copy(isOnboardingCompleted = true)
        saveUserPreferences(completed)
    }

    internal fun seedTestFixturesForUnitTests(
        testPatients: List<Patient> = emptyList(),
        testAppointments: List<Appointment> = emptyList(),
        testPrescriptions: List<Prescription> = emptyList(),
        testTreatmentPlans: List<TreatmentPlan> = emptyList(),
        testReports: List<DiagnosticReport> = emptyList()
    ) {
        _patients.value = testPatients
        _appointments.value = testAppointments
        _prescriptions.value = testPrescriptions
        _treatmentPlans.value = testTreatmentPlans
        _reports.value = testReports
    }
}


