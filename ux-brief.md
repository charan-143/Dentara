# Practix Android App — UX Brief

## 1. Executive Summary & Problem Playback
- **Target App:** Practix native Android app (Jetpack Compose, Kotlin, SQLCipher, Whisper.cpp).
- **Primary Problem:** High chairside cognitive load, sterile field violations from excessive screen interactions, clumsy touch targets for gloved hands, and fragmented note-taking workflows during active treatment.
- **Primary Users:** Treating Dentists (primary clinician & legal signer) and Dental Assistants (operatory co-pilot) sharing a mounted 10"–12" tablet chairside.
- **Selected Concept:** **Concept 1: The Operatory Cockpit** — a persistent split-screen master-detail workspace enabling simultaneous visual dental arch charting (left pane) and ambient voice-to-SOAP documentation (right pane).

---

## 2. Solution Concepts Explored & Trade-Off Analysis

### Concept 1: The Operatory Cockpit (Chosen)
- **Model:** Persistent two-pane split console (Patient Alert & Odontogram on left; Ambient Voice & Treatment Encounter Log on right).
- **Optimizes for:** Zero modal switching, parallel dual-operator entry (assistant charts while doctor dictates), complete situational awareness.
- **Trade-offs:** Demands 10"–12" landscape canvas; on phone screens, folds cleanly into quick-toggle tabs.

### Concept 2: The Step-Wise Clinical Navigator (Rejected)
- **Model:** Linear wizard (Intake -> Full-screen Charting -> Audio Dictation -> Sign-off).
- **Why it lost:** Too rigid for dynamic clinical emergencies; switching between viewing past odontogram status and recording current procedural notes required backwards navigation.

### Concept 3: The Ambient Voice Scribe (Rejected as Primary)
- **Model:** Pure voice-first interaction where speech auto-populates teeth without touch.
- **Why it lost:** Unacceptable vulnerability to loud operatory drill/suction noise. High risk of clinical errors without manual touch verification.

### Decision Matrix

| Evaluation Criteria | Concept 1: Cockpit (Chosen) | Concept 2: Navigator | Concept 3: Voice Scribe |
|---|---|---|---|
| **Chairside Time to Value** | 🟢 Immediate (0-tap view) | 🟡 Slower (step gating) | 🟢 Immediate |
| **Gloved Touch Ergonomics** | 🟢 High (dedicated large surfaces) | 🟢 High (giant buttons) | 🟢 Very High (voice) |
| **High-Noise Drill Tolerance**| 🟢 Immune (direct co-charting) | 🟢 Immune | 🔴 Vulnerable |
| **Dual-User Collaboration** | 🟢 Exceptional (split tasks) | 🔴 Poor (single focus) | 🟡 Moderate |
| **Context Switching Friction**| 🟢 Zero (all-in-one screen) | 🔴 High (wizard steps) | 🟢 Low |

---

## 3. User Journey Map

```mermaid
journey
    title Practix Chairside Clinician Journey
    section Morning Prep
      Wake operatory tablet with PIN: 5: Dentist, Assistant
      Review daily schedule & operatory queue: 4: Dentist, Assistant
    section Patient Intake
      Seat patient & view persistent alert banner: 5: Dentist, Assistant
      Acknowledge medical flags (e.g. penicillin allergy): 4: Dentist
    section Examination & Charting
      Tap 'Start Ambient Capture' pill: 5: Assistant
      Doctor calls tooth conditions aloud: 5: Dentist
      Assistant taps Odontogram surfaces (MODBL): 5: Assistant
    section Clinical Note Verification
      Review AI-generated SOAP draft in right pane: 4: Assistant
      Make minor terminology adjustments: 4: Assistant
      Dentist reviews & executes 1-tap PIN sign-off: 5: Dentist
    section Turnover
      Encounter encrypted & committed to SQLCipher: 5: Assistant
      Tablet auto-resets to next patient ready-state: 5: Assistant
```

---

## 4. Core User Flows

### Flow 1: Odontogram Surface Charting (Happy, Alt & Recovery)
```mermaid
flowchart TD
    A[Select Tooth on Arch] --> B{Select Surface MODBL}
    B -->|Standard Finding| C[Tap Condition Chip: Caries / Composite / Crown]
    C --> D[Visual Arch Updates Instantly]
    D --> E[Finding Appended to Right-Pane Objective Log]
    
    %% Alternative Path
    A -->|Quick Full-Tooth Tag| F[Long-Press Tooth: Mark Missing / Implant]
    F --> D
    
    %% Error / Recovery Path
    C -->|Accidental Tap| G[Tap Undo Toast / Tap Surface to Clear]
    G --> D
```

### Flow 2: Ambient Voice Capture to SOAP Note
```mermaid
flowchart TD
    A1[Tap Floating Mic Pill] --> B1[Whisper Engine Runs Locally]
    B1 --> C1[Top Waveform Shows Live Audio Activity]
    C1 -->|Speech Detected| D1[Real-time Streamed Tokens -> Draft SOAP]
    
    %% Noise Handling Path
    C1 -->|Loud Drill Noise Detected| E1[Waveform Shows Amber Caution Indicator]
    E1 --> F1[Clinician uses Quick-Tag Chips as Fallback]
    
    D1 --> G1[Assistant Reviews & Edits Draft]
    G1 --> H1[Dentist Signs Off with Biometric / PIN]
    H1 --> I1[Encounter Sealed in SQLCipher]
```

---

## 5. Information Architecture & Navigation

```
[ Global System Bar ]
├── Operatory Identity ("Operatory 1")
├── Patient Header (Name, Age, DOB, Primary Insurance)
├── Medical Alert Badge (Pulsing Red/Amber for Critical Allergies/Meds)
├── Ambient Mic Pill (State, Audio Waveform, Timer)
└── Session Lock / Switch Provider (PIN Lockout)

[ Main Split-Screen Workspace ]
├── Left Pane (55% Width): Physical & Anatomical State
│   ├── Arch Selector (Permanent Adult 32 / Primary Pediatric 20)
│   ├── Interactive Odontogram (Maxillary & Mandibular Arches)
│   │   └── Surface Selector (Mesial, Occlusal/Incisal, Distal, Buccal, Lingual)
│   ├── Condition Palette (Caries, Existing Restoration, Watch, Extraction, Crown)
│   └── Periodontal Quick Glance (Probing Depths > 4mm Indicator)
│
└── Right Pane (45% Width): Chronological Encounter Record
    ├── View Switcher Tabs (Live SOAP Note | Treatment History | Documents/X-Rays)
    ├── Structured SOAP Editor
    │   ├── S (Subjective): Chief Complaint, Patient History
    │   ├── O (Objective): Tooth Findings & Clinical Observations
    │   ├── A (Assessment): Diagnoses & Caries Risk Assessment
    │   └── P (Plan): Proposed Procedures, Materials, Follow-up
    └── Action Footer
        ├── Assistant Review Ready Toggle
        └── Dentist 1-Tap Sign & Seal Button
```

---

## 6. Screen Inventory

| Screen Name | Type | Primary Action | Key Content Priority | Glanceable Information |
|---|---|---|---|---|
| **SCR-01: Chairside Cockpit** | **Hero Screen** | Tap Odontogram / Toggle Voice | 1. Medical Alert Banner<br>2. 32-Tooth Arch<br>3. Live SOAP Note | Active alerts, selected tooth surfaces, live mic status |
| **SCR-02: Daily Operatory Queue** | Supporting | Tap Patient to Seat | 1. Chronological appointment cards<br>2. Patient status chips<br>3. Walk-in button | Late/Ready/Seated status, chair turnover clock |
| **SCR-03: Patient Medical Modal** | Supporting | Acknowledge Flags | 1. Critical allergy contraindications<br>2. Systemic conditions<br>3. Medications | High-contrast red/amber alert chips |
| **SCR-04: Note Sign-off Dialog** | Key Screen | Confirm Sign & Encrypt | 1. SOAP executive summary<br>2. Provider signature PIN pad | Unsigned warning, tamper-evident timestamp |
| **SCR-05: PIN / Lockout Screen** | Supporting | Enter 4-Digit PIN | 1. Active provider avatar<br>2. Numeric key keypad<br>3. Biometric sensor prompt | Locked status, operatory assignment, active session preservation |

---

## 7. UX Principles
1. **Never Obscure the Dental Arch:** The Odontogram is the spatial compass of the mouth. Tool palettes and note drawers must never cover active teeth.
2. **One Tap to Safety:** Medical alerts must be visible from across the room and require exactly 0 taps to notice.
3. **Drafts are Sacred:** Never lose a single spoken word or charted surface, even on sudden battery exhaustion or auto-lock.
4. **Touch Ergonomics for Gloves:** Minimum tap target is 56dp for primary tools; spacing prevents accidental neighbor taps.
