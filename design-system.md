# Practix Design System — Surgical Precision

## 1. Design Philosophy
The Practix design system is engineered for sterile, high-concentration clinical dental environments. It unites instrument-grade optical clarity, zero-ambiguity medical safety cues, and gloved touch ergonomics.

---

## 2. Color Palette & Semantic Tokens

### Core Neutral Canvas & Surfaces
| Token Name | Hex Value | Semantic Role |
|---|---|---|
| `color.canvas.bg` | `#F8FAFC` (Slate-50) | High-glare resistant app background |
| `color.surface.default` | `#FFFFFF` | Primary card & pane surface |
| `color.surface.subtle` | `#F1F5F9` (Slate-100) | Secondary background, toolbar strip, pills |
| `color.border.default` | `#E2E8F0` (Slate-200) | Standard 1px panel boundaries |
| `color.border.strong` | `#CBD5E1` (Slate-300) | Tooth facet outlines & input borders |
| `color.text.primary` | `#0F172A` (Slate-900) | Primary clinical typography |
| `color.text.muted` | `#64748B` (Slate-500) | Secondary captions & metadata |
| `color.text.soft` | `#94A3B8` (Slate-400) | Timestamps, inactive states |

### Surgical & Status Accents
| Token Name | Hex Value | Semantic Role |
|---|---|---|
| `color.primary.default` | `#0284C7` (Sky-600) | Primary brand accent, selected tooth outlines, primary CTAs |
| `color.primary.hover` | `#0369A1` (Sky-700) | Active tap state for primary actions |
| `color.primary.subtle` | `#E0F2FE` (Sky-100) | Selection focus halos & badge backgrounds |
| `color.danger.default` | `#DC2626` (Red-600) | Critical medical alerts, active caries condition |
| `color.danger.subtle` | `#FEF2F2` (Red-50) | Critical allergy top banner & warning chips |
| `color.danger.border` | `#FECACA` (Red-200) | Allergy banner border |
| `color.success.default` | `#16A34A` (Green-600) | Active Whisper ambient recording, verified checks |
| `color.success.subtle` | `#DCFCE7` (Green-100) | Live voice pill background & verified status tags |
| `color.warning.default` | `#D97706` (Amber-600) | Watch areas, reversible pulpitis warnings |
| `color.warning.subtle` | `#FEF3C7` (Amber-100) | Watch condition chip background |

### Dental Condition Standard Colors
| Condition | Surface Color | Border / Accent | ISO / Clinical Standard |
|---|---|---|---|
| **Active Caries** | `#DC2626` (Red-600) | `#991B1B` | Universal diagnostic red for untreated decay |
| **Existing Restoration** | `#2563EB` (Blue-600) | `#1D4ED8` | Universal blue for sound composite/amalgam |
| **Crown / Onlay** | `#7C3AED` (Purple-600) | `#5B21B6` | Standard prosthetic restoration violet |
| **Watch / Incipient** | `#D97706` (Amber-600) | `#B45309` | Monitoring alert amber |
| **Missing / Extracted** | `#E2E8F0` + `✕` | `#64748B` | Neutral slate fill with bold overlay cross |

---

## 3. Typography Scale

Engineered for high readability from 3–4 feet away on mounted operatory tablets.

| Role | Size | Weight | Line Height | Letter Spacing | Font Family |
|---|---|---|---|---|---|
| **Display / Patient Name** | 16px | 800 (Bold) | 1.2 | -0.2px | Inter / System Sans |
| **Section Header** | 13px | 800 (Bold) | 1.3 | 0px | Inter / System Sans |
| **Body Primary** | 13px | 400 (Regular) | 1.5 | 0px | Inter / System Sans |
| **Body Strong / Labels** | 12px | 700 (SemiBold)| 1.4 | +0.2px | Inter / System Sans |
| **Tooth Numbers / ISO** | 11px | 700 (Mono) | 1.0 | +0.5px | JetBrains Mono (Tabular) |
| **Safety Strip Alert** | 12px | 800 (Bold) | 1.2 | +0.4px | Inter / System Sans |

---

## 4. Spacing & Touch Ergonomics

- **Baseline Unit:** `4px` grid (`4`, `8`, `12`, `16`, `20`, `24`, `32`, `48`, `64`).
- **Minimum Touch Target Size:**
  - Standard action buttons: **48dp × 48dp** minimum.
  - Primary operatory CTAs ("Sign & Seal"): **52dp** height with generous padding.
  - Tooth Card Bounding Box: **40dp × 56dp** to prevent neighbor mis-taps.
  - Radial Compass Petals: **44dp × 40dp** with expanded invisible tap boundaries.
- **Border Radii:**
  - Small pills & chips: `6px` – `8px`.
  - Condition buttons & inputs: `10px` – `12px`.
  - Cards & panels: `14px` – `16px`.
  - Tablet shell container: `20px`.
  - Pill badges & radial compass: `50%` (Pill / Circular).

---

## 5. Core Components & Interaction States

### 1. The Safety Telemetry Strip
- **Purpose:** 100% glanceable warning for critical patient allergies and drug contraindications.
- **States:**
  - *Default Alert:* High-contrast `#FEF2F2` background with `#DC2626` badge and subtle 2s pulsing halo.
  - *Acknowledged:* Fixed static state once clinician confirms acknowledgment.

### 2. The 5-Surface Anatomical Tooth Card
- **Structure:** 5 facets (Mesial, Occlusal, Distal, Buccal, Lingual).
- **States:**
  - *Default:* `#F8FAFC` surface fill, `#CBD5E1` 0.8px outline.
  - *Hover / Pointer:* `#BAE6FD` preview highlight.
  - *Selected:* 2px `#0284C7` border with `#E0F2FE` focus halo.
  - *Charted:* Permanent fill matching condition (Red for caries, Blue for restoration).

### 3. The Radial Surface Compass (Signature Component)
- **Structure:** 220px circular overlay summoned directly over the selected tooth, featuring center tooth ID and 4 directional petals (O, M, D, B/L).
- **Dismissal:** Dedicated tap-outside backdrop overlay closes the compass smoothly with zero lingering modal friction.

### 4. Ambient Scribe Mic Pill
- **Structure:** Pill containing 4 animated audio waveform bars + dynamic status label.
- **States:**
  - *Listening:* Green `#F0FDF4` surface, `#16A34A` dancing waveform bars, "Live Ambient Scribe".
  - *Paused:* Slate `#F8FAFC` surface, muted static bars, "Ambient Scribe Paused".

### 5. Structured SOAP Card Stream
- **Structure:** Independent cards for Subjective, Objective, Assessment, Plan.
- **States:**
  - *Standard:* Crisp white background with subtle slate border.
  - *Active Finding:* 2px `#DC2626` high-contrast border and highlighted finding label.

### 6. Sign & Seal Action Bar
- **Structure:** Bottom right docked bar with assistant readiness indicator and 52dp primary Doctor Sign button with lock icon.
