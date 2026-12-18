# EtherealLauncher Agent Instructions

## Hard Architecture Rules
1. **500-Line File Cap**: Every `.kt` file under `app/src/main/java/jp/kirin/ethereal/` MUST stay <=500 lines (target 300-450). If a change would push a file over 500 lines, extract a cohesive layer first before adding features.
2. **Layer Boundaries**:
   - `HomeGridMath.kt` / `SearchUtil.kt`: Pure calculations and snapping math only (no Compose UI / AndroidView dependencies; keep unit-testable).
   - `LauncherState.kt` / `SettingsStore.kt` / `HomeLayoutStore.kt` / `WidgetHostManager.kt`: State holders and persistence (Single Source of Truth).
   - `HomeGrid*.kt` / `HomeContent.kt` / `DrawerUi.kt` / `*Dialog.kt`: Focused UI layers and gestures.
3. **Strict Portrait/Landscape Independence**:
   - Never hardcode `landscape = false` or omit passing `landscape` into `SettingsStore`, `HomeLayoutStore`, or `WidgetHostManager` calls.
   - All per-orientation keys (`_landscape`, `p_L_`, `grid_L_`) must remain consistent across read/write/UI callbacks.
4. **Persisted Data Compatibility**:
   - Widget rects MUST always be written in 5-value sub-cell format (`\"u,col,row,spanX,spanY\"`). Never write legacy 4-value cell format.
   - Keep `StringSet` preferences serialized as `JSONArray` in `BackupManager` to avoid `ClassCastException` crash loops.
5. **No Duplicate Drag/Placement Math**:
   - All widget drag, snap, collision, and edge auto-scroll math goes through shared helpers in `HomeGridMath.kt` / `HomeGridWidgetLayer.kt`.

## Build & Verification Rules
- **Debug check**: `./gradlew :app:assembleDebug` (or Docker `ghcr.io/cirruslabs/android-sdk:36` with `/gdist/gradle-8.11.1/bin/gradle`).
- **Release loop**: Bump `versionCode`/`versionName` in `app/build.gradle.kts` -> `:app:assembleRelease` -> `adb install -r` on F5 (`DHF5128GB25170584`) -> verify launch & zero crash in `logcat -b crash` -> commit, tag, and GitHub Release.
- See the `ethereal-launcher-dev` and `coding-standards` skills for device test recipes and full coding guidelines.