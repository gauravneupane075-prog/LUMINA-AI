# LUMINA AI — AI Camera for Samsung F22 & M20

LUMINA AI is an offline-first Android camera project. This repository is designed to be worked on with **Claude Code + GitHub**. It includes a native Kotlin/Compose Android app starter, CameraX high-quality capture, ML Kit live object detection, a GitHub Actions build, and a Claude project brief.

> **Honest project status:** This is a starter implementation, not a finished professional camera. It currently contains live camera preview, front/rear switching, flash toggle, digital zoom, photo saving, and live object labels. It does **not** yet contain tuned scene recognition, aligned live bounding-box overlays, RAW/DNG capture, multi-frame HDR/night stacking, advanced retouching, object removal, video, or cloud AI. Those are staged tasks in `docs/ROADMAP.md` and `CLAUDE_MASTER_PROMPT.md`.

## Device targets

- Samsung Galaxy F22
- Samsung Galaxy M20
- Android `minSdk 24` to include the Android 8.x M20 generation. Confirm the exact installed Android build on each handset before testing.
- App ID: `com.lumina.ai`

The app selects CameraX capabilities at runtime. No software can add optical zoom, a larger sensor, OIS, or sensor-level RAW support where the handset hardware/driver does not expose it.

## Current starter features

- CameraX live preview.
- Still-image capture configured for `CAPTURE_MODE_MAXIMIZE_QUALITY`.
- Save to `Pictures/LuminaAI` in the gallery.
- Rear/front camera switch.
- Flash on/off.
- 1×–4× digital zoom control (actual supported zoom may differ by camera; verify on the physical device).
- ML Kit stream-mode object detection and coarse labels. Detection runs on-device, but the first model download may require Google Play services and internet. If the model is unavailable, the camera still works and the UI reports the issue.
- Dark Compose UI.
- GitHub Actions CI that runs lint/tests/build and uploads the debug APK as an artifact.

## Toolchain pinned in this starter

Versions are intentionally pinned rather than using dynamic `+` dependencies.

| Component | Version |
|---|---:|
| Android Gradle Plugin | 8.13.2 |
| Gradle | 8.14.8 |
| Kotlin | 2.3.21 |
| Compose BOM | 2026.11.01 |
| CameraX | 1.7.0 |
| ML Kit Object Detection | 17.0.2 |
| Compile / target SDK | 36 |
| Minimum SDK | 24 |
| Java toolchain | 17 |

The versions are selected from current Android/Jetpack/Gradle/Kotlin documentation as of 2026-12-02. Re-check official release and compatibility notes before upgrades.

Official reference pages used for the pinned stack:
- Android Gradle Plugin 8.13 release notes: https://developer.android.com/build/releases/agp-8-13-0-release-notes
- Gradle releases: https://gradle.org/releases/
- Kotlin releases and Gradle compatibility: https://kotlinlang.org/docs/releases.html and https://kotlinlang.org/docs/gradle-configure-project.html
- Compose BOM: https://developer.android.com/develop/ui/compose/bom
- CameraX releases: https://developer.android.com/jetpack/androidx/releases/camera
- ML Kit object detection: https://developers.google.com/ml-kit/vision/object-detection/android

## Open/build locally (Windows)

1. Install Android Studio stable and let its setup wizard install Android SDK 36 and Build Tools 36.0.0.
2. Extract this project ZIP to a normal writable folder, e.g. `C:\Projects\LUMINA_AI`.
3. Open Android Studio → **Open** → select the extracted `LUMINA_AI_Claude_GitHub_Starter` folder.
4. Allow Gradle sync and accept SDK license prompts.
5. The included `gradlew.bat` bootstraps the pinned Gradle distribution on first run. It needs internet only for the first Gradle download and dependency resolution.
6. Connect a physical Android phone with USB debugging enabled.
7. Press **Run** in Android Studio.

Command line from the project folder:

```powershell
.\gradlew.bat clean testDebugUnitTest lint assembleDebug
```

The debug APK will be at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

If Android Studio already has a compatible Gradle installation, the custom launcher is still safe to use; it downloads the pinned distribution into the Gradle user cache on first use. It is a small bootstrap launcher included in place of the binary Gradle wrapper JAR.

## Use GitHub + Claude Code

### A. Put the starter on GitHub

Beginner-friendly way:

1. Install GitHub Desktop: https://desktop.github.com/
2. Sign in to your GitHub account in the browser flow.
3. Extract this ZIP.
4. In GitHub Desktop choose **File → Add Local Repository** and select the extracted project folder. If it says the folder is not a repository, choose **Create a repository** and use the same folder.
5. Commit all files with message `Initial LUMINA AI Android starter`.
6. Click **Publish repository**. Choose a private repository while the project is still experimental.

Do not upload passwords, API keys, signing keystores, private photos, or personal information to GitHub.

### B. Open it with Claude Code

1. Install Claude Code using the official instructions: https://docs.anthropic.com/en/docs/claude-code/overview
2. Open a terminal in the project folder (GitHub Desktop: Repository → Open in Terminal).
3. Run `claude` and complete Anthropic's sign-in flow.
4. Claude Code reads `CLAUDE.md` automatically. Then paste the task from `CLAUDE_MASTER_PROMPT.md`.
5. Ask Claude to work on a feature branch, run the build and tests, inspect the Git diff, and commit only after verification.
6. Review Claude's changes, then push/sync the commit with GitHub Desktop.

Claude Code edits the local repository. GitHub stores the history and runs the Actions workflow. The Actions workflow creates the APK artifact after a successful build. Claude should not claim it tested the physical camera unless the phone was actually connected and used.

### C. Download the APK from GitHub Actions

1. Open the repository on GitHub.
2. Select **Actions** → latest successful **Android CI** run.
3. Scroll to **Artifacts**.
4. Download `lumina-ai-debug-apk` and extract `app-debug.apk`.
5. Transfer the APK to your phone and install it. Android may ask you to allow installs from that source.

Debug APKs are for testing. Before public distribution, add proper app signing, privacy disclosures, licensing checks, crash reporting choices, and device testing.

## Build/verification commands

```bash
./gradlew clean
./gradlew testDebugUnitTest
./gradlew lint
./gradlew assembleDebug
```

Windows:

```powershell
.\gradlew.bat clean
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lint
.\gradlew.bat assembleDebug
```

## Important limitations

- I cannot verify this build on your exact F22/M20 hardware from this ZIP. The GitHub workflow and Android Studio build are the validation steps.
- CameraX still-image output is limited by the phone's camera sensor, lens, firmware and supported stream combinations.
- ML Kit's default object detector identifies a limited number of objects and its built-in categories are broad. Detailed labels require a carefully selected custom on-device model.
- AI detection labels are presently displayed as chips. The bounding box coordinates are captured but are not yet transformed into correct PreviewView screen coordinates. Do not describe this as a completed tracking-box overlay.
- No online image upload is implemented. Optional cloud AI must be added only behind an explicit user action, privacy explanation, secure backend, and consent.
- No face retouching or generative editing is enabled in this starter.

## Project docs

- `CLAUDE.md` — instructions Claude Code should obey in every session.
- `CLAUDE_MASTER_PROMPT.md` — initial long-form prompt for Claude Code.
- `docs/PRODUCT_SPEC.md` — product requirements.
- `docs/ROADMAP.md` — staged implementation roadmap.
- `docs/DEVICE_TEST_MATRIX.md` — tests for the F22 and M20.
- `docs/AI_QUALITY_PRIVACY.md` — photo quality and privacy requirements.
- `docs/GITHUB_CLAUDE_WORKFLOW.md` — beginner GitHub + Claude workflow.
