# LUMINA AI

Offline-first AI camera app for Samsung Galaxy F22 and M20 (Kotlin, Jetpack Compose, CameraX).

## Status: Milestone 1 (starter camera) - NOT yet build-verified
Contains: permission screen, live preview, rear/front switch, tap-to-focus, flash (only if the camera has one),
zoom slider (only if the camera supports zoom), max-quality capture saved to `Pictures/LuminaAI`,
and an "Info" button showing camera diagnostics (hardware level, JPEG sizes, RAW support, etc.).

Not done yet: AI detection, scene recognition, image enhancement, gallery, cloud AI (see CLAUDE_MASTER_PROMPT.md).
Tested only by reading the code; it has not been compiled or run on a phone yet.

## Get the APK
GitHub > Actions > latest "Android CI" run > Artifacts > `lumina-ai-debug-apk`.
If the run fails, copy the error text and send it to Claude.

Versions (older, known-compatible): AGP 8.7.3, Gradle 8.9, Kotlin 2.0.21, CameraX 1.4.0, Compose BOM 2024.10.01.
`README_ORIGINAL.md` is your earlier README, which described a starter ZIP that was not in this repo.

## Feature status
| Feature | Status |
|---|---|
| Permission screen, preview, capture to Pictures/LuminaAI | Implemented (not built) |
| Rear/front flip, tap-to-focus, flash, zoom (only if supported) | Implemented (not built) |
| Camera diagnostics (Info button) | Implemented (not built) |
| App icon, storage check before saving | Implemented (not built) |
| Live lighting estimate + AI AUTO badge (status only, changes no camera setting) | Implemented (not built) |
| Object detection + overlay boxes | Not started |
| SceneAnalysisEngine / SceneDecision / AI AUTO badge | Not started |
| Scene classifier (offline model) | Not started |
| Manufacturer extensions (HDR/Night/Bokeh/Face Retouch, only if supported) | Not started |
| Photo enhancement pipeline + before/after | Not started |
| Video recording (CameraX Recorder, 1080p preferred with auto fallback, audio asked only when recording starts, torch, timer, Photo/Video selector) | Implemented (not built) |
| Cinematic looks (LUT/Media3 Transformer graded copy) | Not started |
| DeviceCapabilityProfile (F22/M20 runtime profile) | Not started |
| Gallery and editor | Not started |
| Optional cloud AI (explicit per-file opt-in) | Not started |

Specs: `CLAUDE_MASTER_PROMPT.md` (milestones) and `docs/AUTO_PHOTO_VIDEO_SPEC.md` (automatic photo and cinematic video).
