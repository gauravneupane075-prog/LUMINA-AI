# LUMINA AI — Automatic Photography & Cinematic Video Specification

This document is the product and engineering contract for the main differentiator of LUMINA AI: automatic scene-aware photo and video capture. It is not permission to fake capabilities. Every feature must query hardware support, implement a real fallback, and be tested on both target phones.

## Product experience

The default mode is **AI AUTO**. The user should normally only need to point the phone and press the shutter or record button. LUMINA AI continuously evaluates the scene and makes small, stable, capability-aware decisions in the background. Advanced controls remain available but are not required for normal use.

The app should feel like a skilled camera operator:
- It recognizes the broad scene and the main subject.
- It measures light and motion rather than guessing from a label alone.
- It preserves highlights, shadows, skin tones and natural colour.
- It chooses a supported capture path and explains when a desired feature is unavailable.
- It produces an optional cinematic grade without destroying the untouched original.

## A. Live scene and lighting intelligence

Implement `SceneAnalysisEngine` as a standalone module. Do not put all logic in a Compose screen.

### Inputs
- CameraX ImageAnalysis frames, downscaled for preview analysis.
- Luminance histogram / mean / percentile values and highlight-shadow clipping estimates.
- Scene classifier probabilities (portrait, landscape, sunset, night, indoor, backlit, food, document, pet/animal, architecture, flower/plant, unknown).
- ML Kit / custom detector subject rectangles, confidence and tracking ID where available.
- Face landmarks/eye-open state only for photography assistance; never face identity recognition.
- Camera exposure state, compensation range, zoom bounds, flash, AF, stabilization, dynamic range and camera hardware capabilities.
- Motion / gyro information when available and permission-free.

### Outputs
A typed `SceneDecision` should contain:
- sceneType and confidence (including UNKNOWN).
- primarySubject / selected subject if confidently detected.
- lightingCondition: bright, balanced, low-light, backlit, high-contrast, mixed-light or unknown.
- recommendations: bounded exposure compensation, metering point, flash recommendation, photo extension preference, video profile preference, and optional composition hint.
- A short user-facing status such as "Backlit portrait · protecting highlights".

### Lighting behavior
- Let the camera's normal continuous auto-exposure (AE), auto-focus (AF) and auto-white-balance (AWB) do their jobs by default. Do not replace proven camera 3A with an unvalidated home-made exposure algorithm.
- Read actual exposure compensation bounds and supported metering capabilities before applying changes.
- Use subject-aware AF/AE/AWB metering where available, especially face/primary-subject metering.
- Use histogram analysis to detect likely blown highlights, very dark shadows, strong backlight and clipping. Apply small bounded EV corrections only when the measured data justify them.
- Smooth decisions with hysteresis and time windows. Never oscillate exposure or white balance on every frame. Require a meaningful scene/light change before applying another adjustment.
- Do not flash automatically when it would be distracting or harmful; use flash auto only when the device API and UX allow it. Show the flash state clearly.
- For indoor lighting, avoid visible brightness pulsing. Respect camera anti-banding support and locale mains frequency where a setting is exposed; do not assume every camera exposes manual anti-banding.
- For low light, prefer supported manufacturer Night extension for still photos or supported low-light boost for preview/video; otherwise use the best stable single-frame pipeline. Multi-frame stacking must account for movement and ghosting.

## B. Photo capture pipeline

### Capture defaults
- Use maximum supported still resolution with quality-oriented capture mode, while checking actual output sizes.
- Save the untouched original first. Enhancements always create a separate output.
- Preserve rotation, EXIF and colour-space information where possible.
- Keep the capture pipeline independent from preview AI; preview analysis must not lower full-resolution still quality.
- Use RAW/DNG only if Camera2 reports the required RAW_SENSOR capability and the actual output path is implemented and tested.

### Capability-aware manufacturer extensions
Query available CameraX extensions at runtime. Use Auto, HDR, Night, Bokeh or Face Retouch only when the specific camera/device reports support and the extension works with the current use cases. Do not show unsupported buttons.

Important: CameraX camera extensions are for preview and still image capture, not video recording. Do not claim that the Night/HDR extension is being applied to a video stream. Video requires its own capture/effect path.

### Automatic still decision examples
- Landscape in bright sun: preserve sky highlights, control saturation, avoid fake clarity.
- Backlit person: face-aware metering / supported HDR; protect skin tone and window/sky highlights.
- Night city: use supported Night still extension or motion-aware multi-frame path; avoid moving-subject ghosting.
- Food: neutral white balance and restrained microcontrast; avoid unnatural orange/red shifts.
- Document: detect page, perspective-correct, remove shadows and export a readable high-contrast copy.
- Flowers/pets/objects: focus on the main subject; do not over-blur uncertain edges.

## C. Automatic cinematic video

Implement a real CameraX VideoCapture / Recorder workflow. Video mode is a first-class camera mode, not a button that only opens another app.

### Capability discovery before selecting a profile
- Query supported video qualities for each active camera with CameraX QualitySelector / VideoCapabilities.
- Query supported dynamic ranges, frame-rate ranges, stabilization and stream combinations when exposed.
- Prefer the highest stable quality that the selected phone can sustain. Offer a safe fallback if binding fails.
- Never assume F22 and M20 support the same resolution, frame rate, HDR, stabilization or simultaneous preview/analysis/recording combination.
- If the camera cannot bind Preview + VideoCapture + ImageAnalysis together, reduce analysis rate/resolution or temporarily disable analysis while recording. Never make record start fail just because AI preview analysis is too heavy.

### Cinematic auto policy
- Default to a stable supported frame rate (normally 30 fps unless a tested 24 fps profile is genuinely supported). Do not fake 24 fps by duplicating/dropping frames.
- If manual sensor exposure is genuinely supported, the engine may offer a motion-picture shutter target near the 180-degree rule (approximately 1/(2 × frame rate)), but it must respect flicker/anti-banding and exposure limits. If unsupported, leave AE in control and do not pretend a shutter lock occurred.
- Prefer continuous AF at the start; prevent distracting focus hunting when possible using supported focus controls and gentle subject tracking.
- Keep exposure and white balance changes smooth. Locking WB/exposure can help a cinematic shot but can fail when moving between very different light sources; implement it as a scene-aware, reversible policy, not an unconditional lock.
- Enable EIS/OIS/video stabilization only when the device and recording configuration support it. Never render a stabilization control as active when no stabilization is applied.
- Preserve audio. The manifest may declare microphone permission, but request microphone permission only when the user starts a recording with audio enabled. Handle mute, permission denial, storage exhaustion, pause/resume if supported, and interrupted recording.
- Save the original video recording first.

### Cinematic look and post-processing
- Provide tasteful, adjustable looks: Natural Pro, Cinema Warm, Cinema Teal, Film Soft, Night Cinema, and Black & White.
- Implement colour looks as documented LUT/shader/effect parameters. Do not use arbitrary saturation/contrast sliders as a substitute for a colour pipeline.
- If a tested real-time effect path can be applied consistently to preview and recording, use it. Otherwise apply the look after recording with Jetpack Media3 Transformer and export a separate graded copy. Show the user that export is processing and preserve the original clip.
- Preserve audio sync, rotation, timestamps as applicable, and reasonable bitrate. Never re-encode repeatedly.
- A cinematic look cannot manufacture optical depth of field, real OIS, sensor dynamic range, or true missing detail. Do not market an effect as hardware capability.

## D. Offline photo enhancement engine

Create a modular and testable image pipeline. The default output should be attractive but realistic.

Suggested order:
1. Decode with correct EXIF orientation and colour profile.
2. Estimate scene/light and choose a conservative profile.
3. Correct exposure and white balance with highlight/shadow protection.
4. Apply noise reduction appropriate to ISO / image texture, preserving detail.
5. Apply restrained local contrast and edge-aware sharpening.
6. Apply scene-specific colour grade / optional film texture.
7. Encode output with documented quality and save separately.

Add adjustable Auto Strength and before/after comparison. No destructive overwrite of originals. Generative fill / replacement must be a separate, labelled tool and never silently run as faithful enhancement.

## E. Performance profiles for F22 and M20

Build a `DeviceCapabilityProfile` from runtime capability queries, not hard-coded model-name assumptions.
- Keep preview AI light, downscaled and throttled with STRATEGY_KEEP_ONLY_LATEST.
- Never queue unlimited frames or keep stale ImageProxy instances.
- Run heavy full-resolution photo enhancement on a bounded background worker, not the main thread.
- Use one or a small bounded number of full-resolution buffers. Release bitmaps and native resources promptly.
- Reduce AI analysis frequency / model input size before degrading camera capture quality.
- The M20 must still have a usable camera if ML model initialization fails or video + analysis cannot be bound together.
- Monitor thermal state and stop optional expensive processing if the device overheats.
- Record real latency, dropped frames, output resolution, frame rate, memory, temperature and battery observations for each phone.

## F. UI requirements

Main camera screen:
- AI AUTO badge showing active scene / lighting status.
- Photo / Video mode selector.
- Subject outline overlay toggle and selected-subject feedback.
- Shutter button in Photo mode; start/stop recording and timer in Video mode.
- Camera switch, gallery thumbnail, flash/torch, zoom and settings.
- Minimal cinematic-look selector in Video mode with intensity control.
- Clear capability hint if an option is unavailable (for example: "4K not supported by this camera; using FHD").

Settings:
- Auto enhance after capture (on/off).
- Preserve original (always on; not removable in standard workflow).
- Video quality: Auto / supported options.
- Cinematic look default and strength.
- AI overlay / scene analysis rate.
- Offline-only / optional online enhancement controls.

## G. Required test evidence

Before describing a feature as implemented:
- It compiles and passes unit tests / lint.
- It has meaningful tests for pure decision logic and image/video parameters.
- It has been tested on the actual device if behavior depends on hardware; otherwise label it "CI/build verified; physical device validation pending".
- Add before/after examples captured under repeatable lighting conditions, with consent and no unnecessary personal data.
- Test bright daylight, backlight, indoor tungsten/LED, mixed light, dusk, night, moving person, landscape, food, pet/object and document.
- For video, test start/stop, audio, long recording, low storage, app interruptions, rotation, front/rear camera, supported quality fallback, thermal behavior and audio/video sync.
- Compare against the Samsung stock camera in the same scene and disclose tradeoffs. Do not claim universal superiority.

## H. Hard constraints

- No promise that every requested feature can be enabled on both devices. Hardware/firmware decides what is available.
- No automatic cloud upload. Cloud AI is an explicit, per-file opt-in behind a secure backend; no API secrets in the APK.
- No fake buttons, fake camera settings, placeholder filters presented as real processing, or fabricated benchmark numbers.
- Keep main buildable after each milestone and update the docs and feature status table when implementation changes.
