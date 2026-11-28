# Practix (Android App) — Project status

## Path
Not yet formally locked in `CLAUDE.md`. Steps 2, 3, 5, 6, and 7 were completed on 22 Nov 2026; an existing native Android codebase in `android/` predates those design specs (`android/STATUS.md` updated 21 Nov 2026).

## Skipped steps
| Step | Skipped on | Why |
|---|---|---|
| — | — | None formally recorded yet (steps 1 and 4 have no standalone files). |

## Notes
- `android/STATUS.md` (21 Nov 2026) predates `requirements.md`, `design-system.md`, and `designs/final/` (22 Nov 2026).
- `android/STATUS.md` flags unverified builds/tests and open readiness limits (no on-device Gemma inference runtime initialized, no encrypted key recovery/export flow, API-key storage and real-device/clinical validation unverified).
- `design-tokens.json` exists instead of `design-tokens.css`.

## Last check
2026-11-28 — Step 7 (UI: roll out the screens) is complete; Step 11 (Native app) has an existing `android/` codebase from 21 Nov with unverified status. Recommended `/native-app` (or `/android-build-and-launch` / `/ux-review`) to align and verify the Practix Android app against the 22 Nov design specs.
