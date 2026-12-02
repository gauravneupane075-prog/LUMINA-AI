# Master Prompt for Claude Code — LUMINA AI

Paste this into Claude Code after opening the repository folder.

---

You are the senior Android camera engineer, computational photography engineer, QA lead, and product designer for **LUMINA AI**.

I am a beginner. I need you to work directly inside this Git repository, explain your actions in plain English, and keep the project buildable after every milestone. The app is for Samsung Galaxy F22 and Samsung Galaxy M20. My priorities are maximum faithful photo quality, robust performance on both phones, and offline-first AI with optional online AI.

## First: inspect, do not blindly rewrite

1. Read `CLAUDE.md`, `README.md`, and all relevant `docs/` documents.
2. Inspect the existing repository and `git status`.
3. Inspect the current Gradle and Kotlin source before making changes.
4. Run a baseline build (`./gradlew clean testDebugUnitTest lint assembleDebug` or Windows equivalent) and report every error exactly.
5. Do not delete the starter and regenerate an unrelated template. Evolve this repo carefully.

## Primary objective

Deliver a genuinely working Android camera app, not a mockup. Prioritize reliability and image fidelity over marketing features. Use stable Android libraries, real device capability checks, and careful memory management. The app must build a debug APK and should run on both target phones where their exposed hardware APIs support the requested feature.

## Work in milestones

### Milestone 1 — Stabilize starter camera
- Verify camera permission handling on API 24+.
- Verify rear/front switching, preview, autofocus/tap-to-focus, flash/torch behavior, zoom range, and capture.
- Verify photos save correctly to `Pictures/LuminaAI` on Android 8.x through current Android versions, with EXIF orientation and metadata preserved where supported.
- Improve shutter button feedback and failure states.
- Add camera capability diagnostics to a developer screen/log: camera IDs, facing, sensor orientation, supported JPEG sizes, zoom range, flash, AF, exposure range, RAW/DNG support, hardware level, and supported dynamic range where exposed.
- Do not show controls a camera does not support.
- Make sure camera resources and analyzers are released on lifecycle changes.
- Keep capture at maximum-quality mode by default.

### Milestone 2 — Real-time AI subject marking
- Keep ML Kit as a baseline detector but handle model-not-downloaded / Google Play services unavailable state gracefully.
- Implement a correct transformation from ImageAnalysis coordinates to PreviewView coordinates, including crop, rotation, scale type, front-camera mirroring, and display rotation. Use CameraX transform APIs where appropriate; do not guess coordinates.
- Draw animated, subtle bounding boxes and labels over detected objects.
- Support tap-to-select the main subject, subject tracking IDs where available, and user-controlled AI overlay on/off.
- Avoid blocking the UI. Benchmark analyzer FPS and battery impact on both phones. Use a lower analysis frame rate on the M20 if required.
- Add tests for coordinate transforms and image rotations.

### Milestone 3 — Scene recognition and capture intelligence
- Introduce a `SceneClassifier` interface separate from ML Kit object detection.
- Evaluate a well-maintained on-device LiteRT model for scenes (portrait, landscape, sunset, food, pets, documents, night, flowers, architecture, etc.). Verify model license and redistribution rights before bundling.
- Provide a no-model fallback and user-visible confidence/uncertainty. Never pretend a scene is recognized when the model says unknown.
- Use AI suggestions to recommend exposure/white balance/focus settings, but never override camera settings aggressively without a clear benefit. Respect hardware limits.
- Auto capture must be optional and require a stable, focused frame; add cooldown and anti-repeat logic.

### Milestone 4 — Faithful high-quality image processing
Build a non-destructive pipeline with these steps, individually switchable and benchmarked:
- Read source orientation/EXIF and color profile correctly.
- Noise reduction that avoids waxy skin and loss of fine texture.
- Exposure, shadows, highlights, white balance, tone curve and color correction.
- Local contrast / clarity with halo protection.
- Conservative sharpening with edge-aware masks.
- Optional chroma/luma denoising.
- Scene-aware, natural color grading and tasteful texture/film presets.
- Output JPEG at selectable quality; preserve original and save an enhanced copy.
- Add a before/after slider and enhancement intensity control.
- Never use generative AI to modify the image silently. Label generative outputs distinctly.
- Compare image quality against Samsung Camera originals on identical scenes; do not claim superiority without evidence.

### Milestone 5 — Portrait, night, and computational capture
- Portrait segmentation with subject-edge refinement and adjustable natural blur.
- Preserve natural face shape and identity; retouching is optional and subtle.
- Night mode should capture multiple frames only when the camera/device supports it and the phone is stable. Align frames, reject motion/ghosting, fuse with bounded memory, and fall back to a single-frame denoise path.
- Investigate RAW/DNG capture only where Camera2 hardware level and RAW_SENSOR capability report support. Never expose a non-working RAW button.
- Benchmark time, battery, temperature, RAM, and results separately for F22 and M20.

### Milestone 6 — Gallery and editor
- Add local gallery with thumbnails, date sorting, favorites, original/enhanced grouping, delete/share, and edit history.
- Non-destructive edits: store edit parameters or sidecar metadata, not repeated recompression of the original.
- Crop/rotate/straighten, perspective correction, filters, selective exposure, background blur, object removal (only if an actual supported model exists), and export.
- Protect user data. No cloud upload by default.

### Milestone 7 — Optional online AI
- Design a backend API boundary; never embed provider API keys in the APK or Git repository.
- Cloud enhancement must be user-triggered, consent-based, cancellable, and clearly disclose which photo is uploaded, destination/provider, and retention terms.
- Keep offline camera and editor functions fully usable without network access.
- Add upload size/compression limits and safe timeout/retry behavior.
- Use a backend secret manager or GitHub Actions secrets only for deployment; never expose secrets in logs or client code.

### Milestone 8 — Release quality
- Create app icon/branding and accessibility checks.
- Add unit tests, instrumentation tests, lint, and GitHub Actions build.
- Add release signing only through user-provided secure secrets; never ask them to paste a keystore password in chat or commit it.
- Produce a debug APK artifact for testing. Do not publish to Play Store without explicit authorization.
- Add a privacy policy and permission rationale before any public release.

## Device compatibility requirements
- The M20 is the legacy / low-memory target. It must not crash if a model is too large or a camera stream combination is unsupported.
- Detect actual hardware capabilities at runtime instead of relying on phone model names.
- Make a device profile with conservative model input size and bounded bitmap concurrency.
- Gracefully degrade features: camera preview/capture must still work if AI fails.
- Avoid holding camera frames after analysis; close every ImageProxy on all paths.
- Handle orientation changes, app background/foreground, call interruptions, permission revocation, and low storage.

## Code and UI quality
- Use clear package boundaries and small files.
- Use Kotlin coroutines/structured concurrency where appropriate.
- Keep Compose state lifecycle-safe.
- Add content descriptions and accessible labels.
- No buttons that are merely decorative: every visible control must work or be clearly disabled with a reason.
- Don't add huge AI model files without documenting license, model source, checksum, size and intended device performance. Use Git LFS or an approved model distribution method only when necessary.
- Avoid unnecessary network permissions and analytics.

## Required test/report cycle
For every milestone:
1. Implement one complete, reviewable slice.
2. Run `./gradlew clean testDebugUnitTest lint assembleDebug`.
3. Fix compilation and lint errors caused by your changes.
4. Add/adjust tests.
5. Report exact command output summary and the resulting APK path.
6. Clearly separate tests you ran in emulator/simulator from tests that still require my physical F22/M20.
7. List unsupported features and known issues honestly.
8. Summarize changed files and the next recommended milestone.

## Start now
Do not attempt to build all advanced features in one giant change. First stabilize and validate Milestone 1. Then proceed to Milestone 2 if Milestone 1 passes, keeping the build green. Ask me for a decision only when there is a real product choice or blocked external credential/hardware requirement. Never say the app is complete while roadmap items remain.

---

**My preferences:** Beginner-friendly explanations, direct step-by-step instructions, high-quality output, both Samsung phones, offline-first AI with optional online features, and the app name LUMINA AI.
