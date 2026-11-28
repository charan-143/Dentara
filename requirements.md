# Practix Android App — Requirements

## Summary
Practix is an offline-first, native Android clinical application built with Kotlin and Jetpack Compose for dental operatories. Designed primarily for 10"–12" landscape tablets mounted chairside (with responsive companion support for smartphones), Practix unifies interactive graphical odontogram charting, ambient clinical voice transcription (powered by local Whisper.cpp), and encrypted medical records (via SQLCipher). It eliminates the friction of traditional dental software by allowing dentists and dental assistants to document patient encounters in real time with minimal manual touch and zero cloud-privacy compromise.

---

## Problem framing

### Problem statement
Treating dentists and dental assistants need an ergonomic, distraction-free chairside interface that combines interactive dental charting with ambient voice transcription, because current clinical software demands excessive manual screen interaction that breaks sterile field discipline, slows down patient appointments, and increases documentation fatigue.

### Primary user snapshot
- **Dr. Alex (Treating Dentist):** Operates under high concentration with gloved hands. Needs instant visibility into patient medical alerts, ability to dictate clinical observations naturally during exams, and rapid one-tap sign-off of completed notes without navigating convoluted multi-level menus.
- **Sam (Dental Assistant / Co-pilot):** Coordinates alongside Dr. Alex at the shared chairside tablet. Interacts with the odontogram to tag surfaces (MODBL) as the dentist calls them out, reviews the generated ambient SOAP note draft, and formats it for immediate doctor approval.

### Key scenarios
1. **The Routine Hygiene & Comprehensive Exam:** Dr. Alex performs a full examination while ambient recording is active. As Dr. Alex calls out *"Caries on distal-occlusal of 16, missing 18"*, Sam selects tooth 16 (DO) on the visual odontogram. The AI transcribes the findings directly into the draft SOAP note under Objective findings.
2. **The High-Risk Medical Flag:** A patient with an active penicillin allergy and anticoagulant therapy sits in the operatory chair. The persistent alert badge on the patient header highlights amber/red, immediately alerting the team before any surgical extraction or antibiotic prescription is initiated.
3. **The Operatory Interruption & Quick Resume:** The dentist steps out to review an emergency X-ray. The tablet locks after 5 minutes of inactivity. Upon return, a quick thumbprint or 4-digit PIN restores the exact working state—chart selections, uncommitted draft notes, and audio buffer intact without data loss.

### How might we
- **HMW-1:** How might we provide a split-screen tablet workspace where tooth charting and ambient note documentation happen simultaneously without competing for screen real estate?
- **HMW-2:** How might we make tooth surface selection (MODBL) effortless and error-free even when tapping with stylus or gloved hands?
- **HMW-3:** How might we present ambient AI voice transcription so clinicians trust the accuracy and can verify, edit, and sign off within two taps?
- **HMW-4:** How might we ensure zero patient data exposure while keeping session unlocking instantaneous for fast-paced operatory workflows?

---

## Problem
In fast-paced dental operatories, dentists and assistants struggle with legacy desktop-centric software ported to mobile devices. Screens are overloaded with microscopic buttons, confusing navigation trees, and complex modal dialogs that are hostile to touch and stylus inputs. Clinicians are forced to break sterile gloves to click around, or defer note-taking until after clinic hours, resulting in doctor burnout and inaccurate records. Ambient voice capture tools frequently fail to integrate smoothly with the physical dental arch chart, leading to disconnected data silos.

---

## Goals and success metrics
- **Chairside Documentation Speed:** Reduce the time needed to record an exam and complete a signed clinical note to under 60 seconds.
- **Zero Sterile Field Violations:** Enable 80%+ of clinical note details to be captured hands-free via ambient voice or assisted co-pilot entry.
- **Data Integrity & Zero Loss:** 100% preservation of active audio buffers and uncommitted charting during interruptions, backgrounding, or auto-lock.
- **Clinical Safety Assurance:** Zero missed contraindications or allergy warnings prior to procedural confirmation.

---

## Users

### Primary user
- **Treating Dentist:** Direct care provider, authoritative signer of medical/dental records, focuses on the oral cavity and patient communication.

### Secondary users
- **Dental Assistant / Hygienist:** Operatory co-pilot entering tooth status, managing instruments, and curating generated transcripts.
- **Practice Receptionist / Office Staff:** Manages daily scheduling, patient check-in, and demographics intake.

### Roles and permissions
- **Dentist (Admin/Provider):** Full read/write/sign capabilities; can lock/sign medical records, prescribe treatments, and configure clinic presets.
- **Assistant (Clinical Co-Pilot):** Can record findings, input odontogram tags, draft SOAP notes, and initiate ambient recordings; cannot permanently sign off clinical notes without doctor approval.
- **Front Desk:** View appointments, edit demographics, check in patients; restricted access to clinical notes and periodontal charts.

### Context of use
- **Environment:** Brightly lit operatory with high background ambient noise (dental drills, ultrasonic scalers, high-volume suction).
- **Hardware:** 10"–12" Android tablet mounted on chairside arm or articulated wall mount; secondary Android phone for doctor review on the move.
- **Interaction Constraints:** Gloved hands, stylus interaction, voice dictation, quick 4-digit PIN or biometric unlock between rooms.

---

## Core jobs (ranked)
1. **Interactive Graphical Odontogram Charting:** Visually inspecting and recording conditions (caries, restorations, crowns, missing, implants) across anatomical adult (32) and primary (20) dental arches with surface precision (MODBL).
2. **Ambient Voice SOAP Note Capture:** Hands-free background recording and local transcription that turns conversational operatory audio into structured clinical notes.
3. **Medical Alert & Allergy Verification:** Instant visual identification of systemic conditions, allergies, and drug interactions in the patient header.
4. **Co-Pilot Draft Review & Doctor Sign-Off:** Seamless two-stage handoff where the assistant verifies the AI draft and the dentist signs off with one tap.
5. **Daily Schedule & Quick Patient Intake:** Rapid glance at the day's appointments, with 1-tap walk-in visit creation or QR/barcode patient scanning.

---

## Scope

### Must have
- Persistent two-pane master-detail tablet layout (Patient header + Odontogram on left; Live Treatment & SOAP record on right).
- Full interactive 32-tooth adult & 20-tooth pediatric odontogram with MODBL surface selection and quick-action condition palette.
- Ambient voice capture pill with real-time waveform, transcription status, and hands-free pause/resume.
- Dual-stage SOAP note editor (AI draft generation -> Assistant review -> Doctor 1-tap sign-off).
- Patient banner with high-contrast critical medical alerts and allergy flags.
- PIN / Biometric auto-lock (5-minute timer) with encrypted state preservation.
- Local SQLCipher database integration and offline Whisper.cpp speech transcription.

### Should have
- Phone companion layout (adaptive single-column view with tabbed switching between Chart and Notes).
- FDI / Universal tooth numbering system toggle in app settings.
- Dark theme optimized for darkened surgical/microscope operatories.
- Audio confidence highlights (yellow chips for ambiguous words flagged for manual review).

### Won't have (this version)
- Full cloud syncing / multi-clinic federated backend (focus is 100% reliable local-first operatory app).
- Complex 3D CBCT / DICOM volume rendering (standard 2D radiographic attachments only).
- Patient billing, insurance claims processing, or merchant credit card gateway.

---

## Content and data
- **Patient Profile:** Demographics, medical history, systemic risk flags, allergy list, emergency contacts.
- **Odontogram State:** Matrix of tooth states (11–48 / 1–32), surface conditions (Mesial, Occlusal/Incisal, Distal, Buccal/Facial, Lingual/Palatal), restorations, missing teeth, implants.
- **Clinical Encounters:** SOAP note structures (Subjective, Objective, Assessment, Plan), diagnosis codes, procedure line items, digital signature stamps, audit trail timestamps.
- **Audio & Transcripts:** Encrypted audio chunks, raw Whisper transcript tokens, AI clinical summary output.

---

## Platform and integrations
- **Operating System:** Android 10+ (API 29–36), optimized for Android 14/15/16.
- **Framework:** Jetpack Compose, Kotlin Coroutines, Jetpack Navigation.
- **Security & Storage:** SQLCipher for encrypted on-device SQLite storage; Android Keystore for key derivation.
- **Speech Engine:** Native whisper.cpp on-device C++ integration via JNI.

---

## Constraints
- **100% Offline Resilience:** Must operate with zero internet connectivity; all speech inference and database operations are strictly local.
- **Noise Immunity:** Operatory background noise (suction, high-speed handpieces) requires robust visual feedback and quick manual fallback chips.
- **Sterility & Touch Targets:** Touch targets must exceed 48dp (recommended 56–64dp for primary controls) to allow effortless gloved/stylus tapping.

---

## Brand and tone
- **Personality:** Calm, clinical precision; surgical clarity, professional, distraction-free, reliable.
- **Must never feel:** Cluttered, toy-like, cartoonish, sluggish, or like enterprise bureaucratic bloatware.
- **References (liked / disliked):**
  - *Liked:* Apple Health records / surgical monitors (high contrast, crisp typographic hierarchy, clear functional color coding).
  - *Disliked:* Legacy desktop dental software (grey bevels, endless nested dialogs, tiny 12px text, crowded spreadsheets).
- **Competitors:** Dentrix, Curve Dental, Open Dental (all heavily constrained by desktop-era paradigms).

---

## Lifecycle
- **Day 1 / Empty State:** Clean, welcoming dashboard with quick actions ("Start Walk-in Visit", "Load Demo Practice Data", "Scan Patient QR").
- **Day 100 / Active Practice:** Instant daily timeline view grouped by operatory chairs, quick search, recent patients carousel, status chips (Seated, In Treatment, Completed).
- **Session Auto-lock:** 5 minutes of idle time triggers PIN unlock screen while keeping current patient data hot in encrypted memory.

---

## Edge cases and states
- **High Operatory Noise:** AI indicates lower audio confidence via subtle amber waveform; clinician taps quick-entry symptom chips to supplement without frustration.
- **Critical Contraindications:** High-contrast pulsing alert badge in the patient header prevents procedure finalization until explicitly acknowledged.
- **Mid-Treatment Interruption:** Battery warning, app backgrounding, or incoming call preserves active recording buffer and unsaved charting seamlessly.

---

## Assumptions (signed off)
1. Default tooth notation is **FDI Two-Digit** with an instant toggle for **Universal (1–32)** in settings.
2. Default theme is **Crisp Clinical Light** with optional **Deep Slate Dark mode**.
3. Raw ambient audio is discarded 24 hours post doctor sign-off to preserve local device flash storage.

---

## Open questions
- None at this stage. All core architectural parameters and functional requirements have been validated.

---

## Decision log
| Decision | Options considered | Chosen | Why |
|---|---|---|---|
| Target Platform | Web vs. Android Native vs. Both | Practix Android Native | Chairside ergonomics, offline Whisper.cpp speech models, and SQLCipher hardware security require native Android. |
| Operatory Device Model | Mobile Phone vs. Handheld Tablet vs. Mounted 10"–12" Tablet | Mounted 10"–12" Tablet chairside with phone companion | Provides ample screen space for simultaneous Odontogram + SOAP notes without scrolling. |
| User Collaboration | Solo Doctor vs. Separate Devices vs. Shared Chairside Tablet | Shared Chairside Tablet (Dentist + Assistant) | Matches real-world operatory dynamics where assistant co-charts while doctor operates. |
| Note Documentation | Dictation Screen vs. Post-visit Review vs. Modal-free Ambient Capture | Modal-free Ambient Capture with 2-stage sign-off | Eliminates manual dictation screens; assistant preps draft and doctor 1-tap approves. |
| Layout Structure | Tabs vs. Drawers vs. 2-Pane Split-Screen | Persistent 2-Pane Split-Screen Master-Detail | Zero context switching: Odontogram and Treatment Notes are visible at all times. |
