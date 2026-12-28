# Axyl Launcher — Agent Guide

Axyl is a minimal Android home-screen launcher for the Galaxy S26 Ultra: Kotlin, Jetpack
Compose, one `Activity`, Preferences DataStore, transparent Home canvas. Package
`dev.axyl.launcher`; minSdk 33, targetSdk 37. Keep the existing stack: **no new
third-party dependencies** (runtime or test; `org.json:json` is the sole existing
test-only exception) and no rewrites/migrations.

## Invariants (verified in code and past task prompts)
- Portrait layout/measurements stay unchanged. Support responsive landscape in both
  `ROTATION_90` and `ROTATION_270`, plus left-handed mirroring; do not lock portrait.
- Selected rail section, open sheet/overlay, scroll positions and left-handed setting
  survive live rotation. Keep content clear of system bars/cutouts; touch targets ≥48 dp.
- Never delete or regenerate `keystore/axyl-release.jks` or `keystore.properties`; keep
  signing values, device serials, IPs and pairing codes out of the repo and logs.
- Never log or persist notification content. Only keys/packages/flags and in-memory
  counts are allowed; optional permissions are requested lazily only when enabled.
- `Tuning.kt` is the source of dimensions, colors, motion and thresholds; Ember is the
  default theme. Keep pure geometry in testable helpers covering both orientations and
  mirroring. Do not change package id, signing, or unrelated features.
- Never clear app data, change the default HOME app, touch alarms/calendar, or grant
  admin/listener/permissions during testing without asking.
- For a new feature, give a short plan first. Preserve existing behavior/tests.

## File map (files >500 lines: search with `rg -n`, read by range; never reread whole)
- `build.sh` — tests + signed R8 release APK + signature/manifest checks (`--install`
  installs/launches). Releases use a private local key; keep it intact.
- `.github/workflows/ci.yml` — CI runs `./build.sh` with an ephemeral runner key; never
  inject or commit signing secrets. `ROADMAP.md` — completed phases and deferred work.
- `gradle/libs.versions.toml` — pinned dependency/tool versions. `app/build.gradle.kts` —
  app config, Compose/DataStore deps, release signing, R8.
- `app/src/main/AndroidManifest.xml` — HOME activity, press demo, device-admin receiver,
  notification listener, permissions/queries.
- `MainActivity.kt` (1115 lines) — sole Activity: window, permissions, overlays, backup,
  admin, profile launch, hardware search.
- `Tuning.kt` (767 lines) — Ember palette; all dimensions/colors/motion/thresholds;
  layout scale and landscape constants.
- `ClockFormatter.kt` — locale/timezone-aware time and date formatting.
- `admin/AxylDeviceAdminReceiver.kt` — force-lock device-admin receiver.
- `alarm/AlarmFormat.kt` — pure next-alarm formatting.
- `apps/` — `AppRepository.kt` (399 lines: multi-profile LauncherApps listing, icon cache,
  shape/tint rendering), `AppEntry.kt`, `AppIndexer.kt` (seeding/sort keys),
  `AppKeys.kt`, `LauncherIndex.kt`, `ProfileHandles.kt`, `ShortcutLabels.kt`,
  `ShortcutLoader.kt`, `IconPacks.kt`.
- `calendar/CalendarEvents.kt` — calendar queries and day grouping.
- `clock/` — `ClockTime.kt` shared state/words; `ClockTimeSource.kt` single time source.
- `data/` — `SettingsRepository.kt` (417 lines: DataStore settings), `Customization.kt`
  and `ClockPreferences.kt` (enums/rules), `SettingsBackup.kt`, `SettingsCodec.kt`.
- `media/` — `MediaHub.kt` active media session/controls; `AxylNotificationListener.kt`
  shared listener bridge.
- `notifications/` — `NotificationRules.kt` filtering/count rules; `NotificationCenter.kt`
  in-memory counts only.
- `search/Search.kt` — app matching/ranking, calculator parser, settings shortcuts.
- `system/SystemStatus.kt` — live connectivity and load/memory telemetry for clocks and previews.
- `weather/` — `Weather.kt` parsing/format math; `WeatherRepository.kt` location +
  Open-Meteo request.
- `widgets/` — `Widgets.kt` host/providers/sizing/order; `WidgetSearch.kt` filter helper.
- `ui/HomeScreen.kt` (1168 lines) — transparent Home canvas, gestures, overlays, rail
  selection, state across rotation.
- `ui/CustomizationPages.kt` (1797 lines) — Clock Style, Favorites editor, Home Screen
  Settings, Icon Pack/Shape, Hidden Apps.
- `ui/TodaySheet.kt` (1032 lines) — Today alarm/weather/agenda sheet.
- `ui/WidgetSheet.kt` (952 lines) — draggable settings sheet and page routing.
- `ui/press/PressActionSheet.kt` (791 lines) — long-press action sheet UI.
- `ui/ClockPicker.kt` (762 lines) — clock-style picker and preview controls.
- `ui/Step5Pages.kt` (713 lines) — Calendar, Add/Move Widget pages.
- `ui/HomeGlance.kt` (612 lines) — weather/events/media/battery glance and media card.
- `ui/AppContextMenu.kt` (552 lines) — shortcuts + Axyl app context menu.
- `ui/SearchOverlay.kt` (512 lines) — universal search overlay.
- `ui/LandscapeLayout.kt` — pure landscape insets/panes/rail/overlay/favorites geometry;
  `HomeStyle.kt` scaling/font/shadow; `SheetMath.kt`, `RailMath.kt` pure helpers.
- `ui/` remaining — `ClockWidget.kt` clock host, `FavoritesList.kt` (scrolling portrait
  list and fixed-two-column landscape grid), `HomeGestures.kt` (pure swipe/scroll math),
  `AppRow.kt`, `GroupSection.kt`, `RailCanvas.kt`, `OverlayDialog.kt`, `WidgetPage.kt`,
  `HomeActions.kt`, `Glyphs.kt`, `SheetGlyphs.kt`, `Step5Glyphs.kt`, `TierGlyphs.kt`,
  `AxylFont.kt`, `AxylTheme.kt` (live `axylPrimaryText`/`axylSecondaryText` + Text
  contrast), `AxylStrings.kt`/`LocalizedText.kt` (resource lookup and localized labels).
  `HomeStyle.kt` also holds `HomeMirroring` (left-handed XOR RTL) and `LocalAxylRtl`.
- `ui/clock/` — registry/model/render; `ClockStyleRegistry`, `ClockModel`, `ClockLayout`,
  `ClockRender`, and style files (Terminal, Stacked, Thin, Editorial, Word, Prompt,
  Analog, Kaiju, Orbital, Readout, Split, Legacy).
- `ui/press/` — press-and-hold gesture, action model/controller, depth/motion, launch,
  glyphs, `PressDemoActivity.kt`.
- `app/src/test/java/dev/axyl/launcher/` — 15 JVM suites for search/calculator,
  settings/backup (incl. Text contrast), shortcuts, notifications,
  weather/alarm/calendar, icons/profiles, landscape/rail/sheet/press/clock/telemetry and
  Home gestures/scroll/mirroring math.
- `app/src/main/res/`, `licenses/` — `values/strings.xml` (user-facing copy; English at
  launch), theme/vectors/fonts and OFL licenses. Use resources and start/end layout; keep
  directional glyphs mirrored via `LocalAxylRtl`.

## Token rules and skills
- Edit files with the edit tool, not Python/sed heredocs. Do not reread unchanged files;
  find symbols with `rg -n` and read ranges. Cap noisy commands with `head`/`tail`/`rg -m`.
- Use `android-device` for connect/ui.py/screenshots/logcat, `android-build` for
  test/release/install, `android-qa` for state save/restore and smoke checks, and
  `session-handoff` for wrap-up/new-session prompts. Read `../HANDOFF.md` on "continue".
