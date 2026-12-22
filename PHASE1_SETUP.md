# Kabeesh AI — Phase 1 (Local-Only) Architecture & Setup

## Runtime Note (Important)
This repository is an **Android Kotlin / Jetpack Compose Gradle project** (`app/`, `gradle/`, `build.gradle.kts`, `settings.gradle.kts`). There is no `client/`, `server/`, `package.json`, or Node/Vite TypeScript app inside this workspace.

Rather than deleting or overwriting the existing Android Firebase/AI implementation, **Phase 1 was built directly as the default Local-Only mode** inside the Android app using free, open-source libraries (**Kotlin, Jetpack Compose, Material 3, Room SQLite, Coroutines/Flow**).

---

## Architecture Overview

- **Default Entry Point (`LocalWorkspaceShell`)**
  - Launches immediately into a dark-mode workspace labeled `LOCAL-ONLY` (sidebar/tablet) or `LOCAL` (phone).
  - Makes **zero** paid API calls, **zero** cloud writes, and displays **zero** fake AI agents or fake metrics.
- **Local Persistence (`app/src/main/java/com/example/local/`)**
  - `LocalDatabase.kt`: Room SQLite database (`kabeesh_local.db`) with three tables:
    - `local_tasks` (permanent recurring tasks + monthly cycle tasks with archive flag and streak tracking)
    - `local_milestones` (7-phase Brilliant App Reverse Engineering tracker with notes and deliverable checklists)
    - `local_meta` (display name, active `YYYY-MM` month key, starter seed status)
  - `LocalWorkspaceRepository.kt`: CRUD operations, starter template seeding (all starting at 0% / incomplete), honest same-day streak tracking, and monthly rollover (`archiveMonthAndRollOver`) that archives **only** active `MONTHLY` tasks and **never** modifies or deletes `PERMANENT` tasks.
  - `LocalWorkspaceViewModel.kt`: Lifecycle-safe `StateFlow` state management feeding the Compose UI.
- **Responsive UI**
  - Width `>= 720.dp`: Fixed sidebar navigation (`Dashboard`, `Tasks`, `Study`, `Progress`, `Settings`).
  - Phone widths: `ModalNavigationDrawer` + bottom `NavigationBar` + system `BackHandler` returning to Dashboard.
  - Reuses `DashboardScreen`, `TasksScreen`, `StudyScreen`, and `AnalyticsScreen` with `localOnlyMode = true` / `showAiActions = false` so no Firestore/AI claims leak into local mode.
- **Preserved Optional Cloud Mode**
  - All existing Firebase Auth (Google Sign-In via Credential Manager), Cloud Firestore, and Firebase AI Logic code remains intact and untouched.
  - Users can explicitly switch to Google Cloud Sign-In from **Settings -> Switch to Google Cloud Workspace**.

---

## Phase 1 Features Implemented

1. Modern responsive dark-mode dashboard with real task/milestone counts and completion bars.
2. Responsive sidebar navigation (fixed sidebar on wide screens, slide-out drawer + bottom bar on phones).
3. Permanent Tasks section with daily/weekly/custom recurrence, complete/incomplete toggle, pause/resume, edit, delete, and streak tracking.
4. Monthly Tasks section with active/archived filter chips, deadlines, priorities, and monthly rollover that archives old monthly items without touching permanent tasks.
5. Study category focused on the **Brilliant App — Reverse Engineering Project**.
6. 7-phase milestone tracker (`Research`, `UI/UX Analysis`, `Feature Documentation`, `Architecture`, `Development`, `Testing`, `GitHub Publishing`) with status selector, deliverable checklists, and editable notes.
7. Progress screen computed live from local SQLite records (zero synthetic data).
8. Durable Room SQLite persistence across app restarts.

---

## Build, Run & Test Commands

Run from the repository root (no API keys or `local.properties` required for Phase 1):

```bash
# Build debug APK
./gradlew :app:assembleDebug

# Run all JVM unit & Robolectric persistence tests
./gradlew :app:testDebugUnitTest

# Run only the local Room SQLite persistence test suite
./gradlew :app:testDebugUnitTest --tests "com.example.LocalWorkspacePersistenceTest"
```

To install/preview in AI Studio Build, use the Streaming Android Emulator preview. For local Android Studio usage, open the root folder, let Gradle sync, and run the `app` configuration on an emulator or USB device.

---

## Honest Limitations & Scope

- **No TypeScript/Web App in This Repo**: If you also want a browser-based TypeScript + Vite + Express/SQLite companion app, it should be created in a separate web workspace or repository.
- **No External Platform Mutations**: GitHub, LinkedIn, Unstop, Devpost, and Dev.to integrations are not active in Phase 1 Local-Only mode (no fake connections or OAuth tokens).
- **No AI Calls in Local-Only Mode**: Phase 1 deliberately hides AI agent chat and actions so no fake AI responses are shown. Real Gemini multi-agent chat exists only in the opt-in Google Cloud Workspace mode.
- **No Backup Sync in Local-Only Mode**: Data stored in `kabeesh_local.db` stays strictly on the device; uninstalling the app removes local records.

## Monthly rollover checks

Use JDK 21 for Gradle when running the local tests. [Robolectric 4.16.1 requires Java 21 for Android 16 (API 36)](https://github.com/robolectric/robolectric/blob/robolectric-4.16.1/robolectric/src/main/java/org/robolectric/plugins/DefaultSdkProvider.java#L77). CI run [#16](https://github.com/kabeesh395-oss/Personal-ai-/actions/runs/51111501675) used JDK 17 and six test classes failed during sandbox initialization. The tests remain on API 36. The app still compiles and targets API 37, which requires separate emulator or device verification.

The local database transaction checks the saved month before archiving. Repeating the active month returns zero changes. A request for an older month fails before any writes. The Android verification workflow installs `platforms;android-37.0` for the module's API 37 minor 0 setting. Run `./gradlew :app:testDebugUnitTest :app:assembleDebug` to check persistence and build the debug APK. A green result does not establish cloud or device readiness.

Local builds may omit `google-services.json`. Automatic Google login then reports unauthenticated and manual sign-in reports missing configuration. Testing real Google sign-in requires the correct Firebase project and OAuth client for the signing key. No credential fallback is shipped.
