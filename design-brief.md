# Practix Android App — Design Brief

## 1. Product Overview & Problem Statement
Practix is an offline-first, native Android clinical application built with Jetpack Compose, designed for dental operatories. It integrates interactive graphical odontogram charting, ambient clinical voice transcription (via local Whisper.cpp), and encrypted medical records (via SQLCipher). 

**Problem Statement:** Treating dentists and dental assistants need an ergonomic, distraction-free chairside interface combining interactive dental charting with ambient voice transcription, because existing software demands excessive manual screen manipulation that breaks sterile field discipline, slows down appointments, and causes documentation fatigue.

---

## 2. Primary Users & Context of Use
- **Primary Users:** Treating Dentists (primary clinical authority, gloved hands, dictates findings) and Dental Assistants (chairside co-pilot, records surfaces, verifies transcripts).
- **Physical Context:** Brightly lit operatory with high ambient noise (handpieces, suction). The tablet (10"–12" landscape) is mounted on a chairside swing arm or wall mount, operated via gloved touch, stylus, or voice.
- **Secondary Form Factor:** Android smartphone companion for doctors on the move (single-column tabbed layout).

---

## 3. Chosen Concept & Mental Model
- **Concept:** **The Operatory Cockpit** (Persistent Two-Pane Master-Detail).
- **Mental Model:** Anesthesia monitor / Flight cockpit. Everything required during active patient care is visible at a single glance with zero modal layering or context loss. Left side is the anatomical patient state; right side is the chronological clinical documentation.

---

## 4. Condensed Core Job Flows
1. **Interactive Charting:** Tap tooth on arch -> select surface (Mesial, Occlusal, Distal, Buccal, Lingual) -> select condition chip (Caries, Composite, Amalgam, Crown, Extraction) -> visual arch renders status -> finding automatically appends to the active SOAP note.
2. **Ambient Voice Documentation:** Tap floating audio pill to start ambient recording -> real-time audio waveform indicates active Whisper inference -> transcription streams into structured SOAP draft (Subjective, Objective, Assessment, Plan).
3. **Medical Alert Verification:** Persistent red/amber banner in header surfaces allergies/systemic conditions -> tapping opens quick details -> procedure warnings require explicit 1-tap confirmation.
4. **Co-pilot Review & Doctor Sign-Off:** Assistant verifies generated notes -> toggles "Ready for Sign-Off" -> Dentist performs 1-tap PIN or biometric verification to seal the encounter in SQLCipher.

---

## 5. Navigation Model & Screen Inventory

### Navigation Architecture
- **Global Header:** Operatory ID, Patient Demographics, Critical Alert Pill, Ambient Voice Waveform Pill, Lock/Switch User.
- **Left Pane (55%):** Permanent/Primary Dental Arch, Surface Chooser, Diagnostic Condition Palette.
- **Right Pane (45%):** Tabbed Clinical Feed (SOAP Note Editor / Treatment History / Radiographs), Sign-off Action Bar.

### Screen Inventory (Journey Order)
1. **SCR-05: Operatory Unlock (Supporting):** PIN/Biometric quick-entry pad, operatory assignment, active session recovery.
2. **SCR-02: Daily Operatory Queue (Supporting):** Chronological patient list, check-in status, walk-in quick button.
3. **SCR-01: Chairside Cockpit (HERO SCREEN - Design First):** Split-screen Odontogram + Ambient SOAP note + Alert banner.
4. **SCR-03: Medical Flags & Contraindications (Supporting):** Alert modal displaying penicillin/latex allergies, anticoagulant medications, with acknowledgment action.
5. **SCR-04: Note Verification & Sign-off (Key Screen):** Full SOAP preview, digital signature stamp, encrypted commit confirmation.

---

## 6. Hero Screen: SCR-01 (Chairside Cockpit)
- **Why it is the Hero Screen:** 90% of the user’s cognitive energy and chairside time is spent on this screen. It defines the visual weight, color contrast, touch target ergonomics, typography, and density for the entire product.
- **Primary Action:** Tap tooth surface to chart / Toggle ambient recording.
- **Key Visual Elements:**
  - High-contrast anatomical dental arch (teeth 11–48 in FDI notation, or 1–32 Universal).
  - Clear MODBL surface quadrant buttons with 56dp minimum touch targets.
  - Ambient microphone state chip with subtle live audio waveform animation.
  - Clean, structured SOAP note editor cards with real-time streaming tokens.

---

## 7. UX Principles
1. **Zero Context Switching:** Never navigate away from the dental chart during an active procedure.
2. **High-Contrast Safety:** Medical alerts must be instantly recognizable from 4 feet away.
3. **Draft Preservation:** Active recordings and uncommitted tooth surfaces are guaranteed never to be lost on timeout.
4. **Sterile Touch Optimization:** Minimum touch target size 56dp, generous padding between buttons to prevent gloved mis-taps.

---

## 8. Brand, Tone & Visual Design Rules
- **Personality:** Calm, clinical precision; surgical clarity, distraction-free, reliable.
- **Must Never Feel:** Crowded, chaotic, cartoonish, sluggish, or enterprise-bloated.
- **Visual Foundation:**
  - *Canvas:* Crisp clinical neutral light `#F8FAFC` (Slate-50) for glare resistance under dental lights; high-contrast borders `#E2E8F0`.
  - *Primary Surgical Accent:* Deep clinical cyan/teal `#0891B2` (Teal-600) for active states and primary actions.
  - *Critical Alert:* Vivid crimson `#DC2626` (Red-600) for allergies; Warning amber `#D97706` (Amber-600) for watch teeth.
  - *Dental Conditions:* Color-coded standard clinical markers (Blue `#2563EB` for existing restorations; Red `#DC2626` for active caries; Purple `#7C3AED` for crowns).
  - *Typography:* High-legibility grotesque sans (Inter / Roboto) with tabular figures for tooth numbers.

---

## 9. Platform, Breakpoints & Accessibility
- **Platform:** Native Android (Jetpack Compose).
- **Target Breakpoint:** Tablet Landscape (1280x800dp / 1920x1200dp).
- **Phone Breakpoint:** 360–412dp width (folds two panes into bottom navigation tabs: [Chart] [Notes] [Schedule]).
- **Accessibility:** WCAG AA 4.5:1 contrast minimum, 56dp+ touch targets, dynamic type scaling support.

---

## 10. Scope Boundaries
- **Must Haves:** 2-pane cockpit, 32/20 tooth odontogram, MODBL surfaces, ambient Whisper mic pill, structured SOAP editor, 2-stage sign-off, PIN auto-lock.
- **Won't Haves (Do Not Design):** Multi-clinic billing systems, insurance claim clearinghouses, 3D CBCT volume slicers.
