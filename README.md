# Axyl

A minimal Android home-screen launcher for the Galaxy S26 Ultra, built with Kotlin,
Jetpack Compose, a single `Activity` and Preferences DataStore. The Home canvas is fully
transparent over the live wallpaper with edge-to-edge white system bars.

Axyl implements the full five-step launcher plus the Tier A/B enhancements: universal
search with a live calculator, app notification dots, app shortcut context menus, the
Today sheet (alarm, weather, agenda), a swipeable widget page beside Home, a persisted
Text contrast option, string resources ready for translation, RTL-safe mirrored layouts,
double-tap-to-lock, swipe-up search, hidden-app lock, icon shapes/tinted icons, and
guarded work-profile support. See [ROADMAP.md](ROADMAP.md) for completed phases and the
deferred publication checklist.

## Requirements

- JDK 17 (`JAVA_HOME`) and Android SDK Platform 37.1 + Build Tools 36.0.0 (`ANDROID_HOME`)
- Connected device or emulator with USB debugging; Android 13+ (API 33+)
- `build.sh` also auto-detects a local toolchain under `~/.local/share/wol-toolchain/`
  when present; otherwise export `JAVA_HOME` and `ANDROID_HOME`.

## Build, test and install

```bash
git clone https://github.com/Kungger-git/axyl-launcher.git
cd axyl-launcher

./build.sh              # unit tests, signed R8 release APK, signature + manifest checks
./build.sh --install    # the above, then installs and launches on the first adb device
```

`build.sh` generates a local release key in `keystore/` and `keystore.properties` on first
use (both are git-ignored; keep them private and together). It does not overwrite an
existing key. The signed APK is written to
`app/build/outputs/apk/release/app-release.apk`.

Manual equivalent:

```bash
export JAVA_HOME="/path/to/jdk17"
export ANDROID_HOME="/path/to/android-sdk"
./gradlew --no-daemon testDebugUnitTest assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell am start -n dev.axyl.launcher/.MainActivity
```

The JVM test suite (`testDebugUnitTest`) covers the launcher logic without a device:
search matching/ranking, the hand-written calculator parser, settings-shortcut filtering,
widget provider filtering/sizing, notification dot filtering/formatting, shortcut label
fallback, weather/alarm/calendar math, profile-key helpers, icon shape/tint rules,
backup round-trip/default handling (including Text contrast), RTL/left-handed mirroring,
and landscape scale/geometry/inset/rail/touch-target rules. Instrumented and device
checks are manual or run on a connected device.

GitHub Actions (`.github/workflows/ci.yml`) runs `./build.sh` on pushes to `main` and pull
requests: unit tests, signed R8 release build, signature verification and manifest checks.
CI uses an ephemeral release key generated on the runner; no repository signing secrets
are required or exposed.

On first launch Axyl asks once, through `RoleManager`, to become the default Home app.
If the prompt was declined, pick Axyl manually under Settings → Apps → Choose default
apps → Home app. To open the prompt again after clearing app data:

```bash
adb shell pm clear dev.axyl.launcher
adb shell am start -n dev.axyl.launcher/.MainActivity
```

## Default theme: Ember

Axyl's default color scheme is the `ember` design. Every token lives in
`EmberPalette` at the top of `app/src/main/java/dev/axyl/launcher/Tuning.kt`; the
semantic UI colors and the default accent derive from it. The Accent color picker offers
**Ember** as the default plus the eight alternate presets (Blue, Teal, Violet, Rose,
Amber, Green, Coral, Ice).

| Token | Value | Used for |
| --- | --- | --- |
| `bg` | `#0A0A0A` | Wallpaper-transparent base, sheet/scrim/panel background, launcher icon field |
| `bg_panel` | `#141414` | Sheet cards, media card, widget page indicator |
| `bg_elem` | `#1E1E1E` | Idle chips, buttons, controls |
| `overlay` | `#4E4E4E` | Switch off-track, unselected swatch borders |
| `border` | `#2A2A2A` | Slider track, dividers |
| `scrollbar` | `#5A5A5A` | Reserved palette token |
| `fg` | `#EEEEEE` | Clock, labels, titles, primary text and glyphs |
| `fg_muted` | `#808080` | Subtitles, hints, secondary text |
| `accent` | `#FAB283` | Default accent: scrubber bubble, switches, sliders, selections, tinted icons, interactive highlights |
| `secondary` | `#5C9CF5` | Theme secondary; second wave of the launcher icon |
| `accent_alt` | `#9D7CD8` | Theme tertiary |
| `red` | `#E06C75` | Destructive actions and theme error |
| `green` | `#7FD88F` | Palette token |
| `yellow` | `#F8C17B` | Palette token |
| `orange` | `#F5A742` | Palette token |
| `cyan` | `#56B6C2` | Palette token |
| bright red / green / yellow / blue / purple / cyan / white / black | `#E9989E` / `#A5E4B1` / `#FAD4A3` / `#8DBAF8` / `#BAA3E4` / `#89CCD4` / `#FFFFFF` / `#4E4E4E` | Palette tokens |

Foregrounds placed on an accent background (selected checks, the scrubber glyph, primary
menu buttons, switches/buttons, the media play control and the letter-tile fallback) pick
near-black or off-white by contrast ratio, so the light Ember accent stays readable.

## Features

### Home, favorites and app list

- `LauncherApps` enumerates launchable apps off the main thread, excludes Axyl itself, and
  refreshes on package add/remove/change and availability callbacks for all accessible
  profiles. Icons render off the main thread into an in-memory cache, favorites first.
- First run seeds eight favorites by label in the reference order (Camera, Claude,
  Spotify, JW Library, Maps, Brave, Termux, Settings), filling missing slots
  alphabetically from the remaining apps.
- Tapping a favorite launches its main activity via `LauncherApps.startMainActivity`.
  Long-pressing opens the app context menu: launcher shortcuts, Remove from Favorites,
  Rename, Hide, App info and Uninstall. Renames are searchable and persisted.
- The right-edge A-Z wave scrubber jumps between letter sections; the top entry opens the
  launcher section with Recently Installed and Home Screen Settings. Hidden apps are
  excluded from sections and search.
- The Home clock/date update from `ACTION_TIME_TICK`, time/timezone/date/locale-change
  broadcasts and `onResume` (no polling).

### Landscape layout

Landscape (`ROTATION_90` and `ROTATION_270`, including left-handed mirroring) is a native
two-pane composition designed at `832 x 384 dp` rather than a shrunken portrait canvas:
`Tuning.isLandscape(width, height)` switches `Tuning.layoutScale` to `landscapeScale`,
which returns `1.0` on the reference landscape device so text and icons keep their 38–44 dp
/ 15–16 sp sizing.

- **Home panes:** the primary pane holds the compressed clock/date header and a fixed
  two-column Favorites grid that scrolls vertically when items overflow (8 defaults become
  two columns of four); the secondary pane holds the glance cluster and media card; the
  rail sits inside the trailing 48 dp strip. When widgets are pinned, the separate widget
  page opens as a full-screen horizontal page beside Home in landscape too. Everything is
  inset from `WindowInsets.safeDrawing` so status/navigation bars and the cutout are
  respected in both landscape rotations.
- **Favorites scrolling:** in portrait, Favorites scroll under the pinned clock/glance with
  hard clipping at both edges, a soft top-only fade once scrolled and a scrollbar shown
  only while dragging. In landscape the fixed two-column grid scrolls under the compressed
  header; left-handed mode mirrors the columns and scrollbar side.
- **Rail:** glyph centres span the safe landscape band, centred vertically with pitch
  capped at 19 dp and glyph size scaled from that pitch between 11 and 16.5 sp. The
  48 dp gesture-exclusion/touch strip matches the rail bounds, and left-handed mode mirrors
  the strip, glyph wave direction and scrubber bubble.
- **Sections:** letter, `#` and Launcher sections use one full-safe-height scroll column
  with the same fixed header top for every section (no 800 dp portrait bottom clamp).
  Launcher rows are capped at 460 dp so "Recently Installed", "Home Screen Settings" and
  expanded recent apps are never truncated and scroll inside the safe bounds.
- **Overlays and pages:** the Widget sheet, Search, Today and app context menu are
  centered, width-capped surfaces (560–620 dp; context menu 368 dp) within safe insets.
  Search stays compact above the IME; Today and the main Widget sheet / Home Screen
  Settings pages use two-column layouts where helpful. The widget page is a chrome-free
  full-screen stack inset against safe bounds. Every interactive target in landscape —
  sheet rows/switches, chips, sliders, swatches, editor buttons, context-menu
  rows/buttons, media controls and rail strip — is at least 48 dp.
- **State across rotation:** the single `Activity` declares `configChanges` for
  orientation/screen size, and Compose state for the selected rail section, open
  sheet/page, overlay, widget page position, scroll positions and left-handed setting
  survives live rotation.
  Pure geometry lives in `ui/LandscapeLayout.kt` and is covered by
  `LandscapeLayoutTest` (scale, panes, insets in both rotations, rail span/pitch/font,
  section bounds, Launcher width, favorites grid, overlay caps, 48 dp targets and
  left-handed mirroring).

### Widget sheet and Home Screen Settings (Step 3–4)

Long-pressing the clock opens the Clock Style picker; the launcher-section settings row
(or an app's Home Screen Settings press action) opens the draggable settings sheet with a
synced scrim. Home Screen Settings has a Widgets row that opens the widget sheet pages:
Clock Style, Calendar, Weather, Add Custom Widget, Move Widget, Show Media Player, Show
Notification Dots, Show Battery Percentage, Edit Home and Home Screen Settings.

- **Clock Style:** Terminal, Stacked, Thin, Editorial, Word, Prompt, Analog, Kaiju,
  Orbital, CLI Readout and Split numeral styles (removed presets remain renderable for
  existing installs); System / 12-hour / 24-hour time format (System follows the device
  setting; both formats omit AM/PM).
- **Home Screen Settings:** icon size, row spacing, label size, nine accent colors
  (Ember default plus eight alternates), font (Nunito, Sans, Serif, Mono), icon pack
  discovery (ADW/Nova/GO/LauncherPro-style theme intents), wave amplitude/width,
  Text contrast (default off), haptics, left-handed mirroring, icon shape, tinted icons,
  double-tap to lock, lock hidden apps, hidden-app management, and JSON backup
  export/import.
- **Left-handed mode** mirrors the Home layout, sheet pages, Today sheet, search results
  and app rows. System RTL mirrors the layout too, with `HomeMirroring` combining
  left-handed mode and RTL exclusively so the two do not cancel each other.
- **Backup:** a versioned JSON file stores preferences and favorites. Missing fields fall
  back to defaults, malformed input is rejected without touching live settings, and
  pinned widget IDs stay device-local (never exported/imported).
- All measured dimensions, palette values, shadow settings, motion durations and
  thresholds live in `app/src/main/java/dev/axyl/launcher/Tuning.kt`.

### Widgets, calendar, weather, media and battery (Step 5)

- **Widgets:** Add Custom Widget lists every installed provider with a search field that
  filters by label, package and size (`WIDGET PROVIDERS (n of total)`, with a
  `No matching widgets` empty state). Pinned widgets render in a single `AppWidgetHost`
  on a chrome-free vertical-scrolling widget page beside Home, composed only when at
  least one widget is pinned: swipe right from Home normally (left in left-handed mode)
  to reveal it, swipe back or press Back/Home to return. Small/square providers use a
  centered 160×160 dp slot, wider ones a full-width slot clamped to 76–280 dp. A
  two-dot Ember indicator appears while swiping and on the widget page and fades on Home.
  Long-pressing empty widget-page background opens Move Widget; horizontal swipes do not
  start from the rail, media card or hosted widgets. Move Widget supports drag-reorder
  and removal. Configure buttons launch a widget's configuration activity and refresh the
  host view on `RESULT_OK` without changing ID, order or binding.
- **Calendar:** Show upcoming events shows a two-line glance on Home, with an optional
  date under the clock. `READ_CALENDAR` is requested only when you explicitly switch
  events on or tap Allow Calendar in Today/Calendar, never at launch. Events for the
  next 7 days come from visible calendars.
- **Weather:** optional Open-Meteo glance on Home (current temperature/condition, high/low)
  after a single location fix. `ACCESS_COARSE_LOCATION`/`ACCESS_FINE_LOCATION` are
  requested only after Weather is switched on; temperature unit is °C or °F. No API key
  or extra weather SDK is used, and no network request is made while Weather is off.
- **Media player:** optional compact media card using the active media session. Control
  requires notification-listener access (see permissions). Nothing prompts while the
  setting is off.
- **Battery percentage:** optional Home battery percentage next to the glance area.

### Tier A enhancements

- **A1 Universal Search:** open search by swiping up on empty Home background or from
  Favorites while the list is at the top, or by typing on a hardware keyboard while on
  Home. There is no visible search capsule. The overlay uses a dark scrim and rounded
  panel, auto-focuses the field,
  shows the keyboard, respects IME padding, and closes on Back, scrim tap or Cancel while
  resetting the query. Results are ranked and include:
  - visible apps (case/diacritic-insensitive label, package, word initials; prefix >
    word-prefix > substring > initials > package; renamed labels respected; capped at
    about 8 with scrolling, icon + label + package subtitle);
  - a live calculator (hand-written recursive-descent parser; `+ - * / % ( ) . ^`, unary
    minus, precedence, decimals; no `eval`/script engine; tap the result to copy it to the
    clipboard with brief confirmation; invalid/divide-by-zero input shows no result);
  - curated Settings shortcuts (Wi-Fi, Bluetooth, Battery, Display, Sound, Apps,
    Location, Hotspot, Lock screen, Accessibility, About phone) that open the matching
    Settings screen with failure handling;
  - a web fallback search (`Search the web for “<query>”`) via `Intent.ACTION_WEB_SEARCH`
    with browser fallback.
  Hidden apps are always excluded. Search is mutually exclusive with other overlays, and
  swipe-up search never starts on the rail, clock/glance, interactive widgets/media
  controls or overlays; inside Favorites scrolling wins unless the list is at the top.
- **A2 Notification dots:** optional `Show Notification Dots` badges favorite and list
  rows with active-notification counts (`99+` cap, in-memory only, never persisted or
  logged). Counts exclude group summaries and ongoing notifications, dedupe by key, and
  clear on listener disconnect/detach. Exact counts are available to accessibility
  (e.g. “2 notifications”). Dots share the notification-listener access with media
  controls; the widget sheet shows one access card when either feature is enabled.
- **A3 App shortcuts:** long-pressing any app loads its launcher shortcuts (dynamic and
  pinned, from `LauncherApps.getShortcuts`) off the main thread and shows up to five rows
  with icons and `shortLabel` (falling back to `longLabel`) above the Axyl actions.
  Tapping launches the shortcut with the app's user handle and dismisses the menu;
  failures toast. The menu is unchanged when there are no shortcuts.
- **A4 Today sheet:** tapping the date, glance (weather or events) or the Today row opens
  a rounded, scrollable Today sheet with pinned `Today` and `Done`, 70% scrim, Back/scrim/
  Done dismissal, and left-handed mirroring. It shows:
  - next-alarm row (only when an alarm exists) with 12/24-hour formatting and a relative
    day hint, refreshed on `ACTION_NEXT_ALARM_CLOCK_CHANGED` or resume/minute ticks;
  - weather section when Weather is on: permission card with Allow Location when denied,
    `Updating…` while loading, current conditions plus high/low, about six hourly steps,
    and a 7-day forecast in °C/°F; parsed data and formatting are unit-tested and degrade
    gracefully when hourly/daily fields are missing;
  - agenda when Show upcoming events is on: permission card with Allow Calendar when
    denied, events grouped by day (`Today`, `Tomorrow`, weekday+date) for the next 7 days
    up to 20 events, each with time, title and optional location, and an empty state.
    Turning the feature off shows the off hints instead.
  Tapping the clock opens system Clock/Alarms via `AlarmClock.ACTION_SHOW_ALARMS`;
  long-pressing the clock/date still opens the widget sheet.
- **A5 Widget polish:** provider search/filtering, configure actions on Move Widget rows,
  compact vs full-width widget slots, opaque widget panel with sibling scrim, and
  reliable reorder/remove/persistence.

### Tier B enhancements

- **B6 Gestures and hidden-app lock:**
  - **Double-tap to lock** (default off) requests Device Admin only when switched on, with
    only the `force-lock` policy. Once active, double-tapping empty Home background while
    Home is visible and no overlay is open calls `lockNow()`. If admin is revoked, the
    gesture re-requests admin and toasts without crashing. Cancelling the admin prompt
    reverts the toggle; switching it off removes active admin best-effort. The gesture is
    ignored on clock/glance/favorites/rail/media/widget cards and overlays.
  - **Swipe-up search** works from empty Home background beyond a gesture threshold and
    from Favorites only while the list is at the top. Swipe-down does nothing.
  - **Lock Hidden Apps** (default off) requires a secure device screen lock. Without one,
    toggling shows `Set a screen lock first` and stays off. When enabled, opening Hidden
    Apps shows a system device-credential confirmation (`Unlock Axyl` / `Authenticate to
    manage hidden apps`); only a successful authentication opens the page, cancel toasts
    `Authentication cancelled`.
- **B7 Icon shapes and tinted icons:** Home Screen Settings → Appearance offers System
  (default, exact historical rendering), Rounded square, Squircle and Circle, plus a
  Tinted icons switch (default off). Masking and tinting happen during off-main-thread
  icon rendering so favorites, sections, search, the favorites editor and context menus
  stay consistent, including icon-pack/legacy icons. Tinted mode uses the API 33
  `AdaptiveIconDrawable.getMonochrome()` layer tinted with the accent color on a subtle
  rounded accent background, falling back to the normal icon when a pack/icon has no
  monochrome layer. Changes re-render via cache version bumps without losing favorites.
- **B8 Work profile / Secure Folder (guarded):** `AppRepository` enumerates launchable
  apps from every profile returned by `LauncherApps.getProfiles()` (falling back to the
  owner if unavailable), keeps each app's `UserHandle`, loads icons per profile off the
  main thread, and refreshes on callbacks for all users. Locked/unavailable profiles are
  skipped gracefully and retried on resume. Secondary-profile app keys include the stable
  user identifier while personal-profile keys keep the original `package/className`
  format, so existing favorites, renames and hidden lists remain compatible. Secondary
  apps appear in the normal A-Z sections with a small profile badge; the context menu
  shows the profile name, shortcuts launch with the entry's user handle, and failures
  toast. Favorites, renames, hiding, search, icons, dots and context menus are
  profile-aware. **Verification note:** the test device exposed only the owner user (no
  work profile or Secure Folder was provisioned, and none was created so the device was
  not disturbed), so multi-profile behavior is compiled and unit-tested but not
  device-verified. See `apps/AppKeys.kt`, `apps/ProfileHandles.kt` and `apps/AppRepository.kt`.

### Accessibility, localization and RTL

- **Text contrast** (default off) is persisted in settings and backup/restore. It keeps
  the default Ember dark glass look but lifts primary/secondary text and glyphs to
  `TextHighContrastPrimary`/`TextHighContrastSecondary`; every sheet, overlay, editor and
  Home surface reads the live `axylPrimaryText`/`axylSecondaryText` colors.
- **Font scale and targets:** layout helpers honor the system font scale (glance stacking,
  folder columns, sheet wrapping), and interactive controls keep at least 48 dp touch
  targets with content descriptions and custom accessibility actions.
- **Strings:** user-facing copy lives in `app/src/main/res/values/strings.xml`, accessed
  from Compose via `axylString`/`axylPlural` (`ui/AxylStrings.kt`) or `Context.getString`
  in non-composable code. The launch vocabulary is English-only; pure domain formatting
  helpers keep English defaults for unit tests while UI callers pass localized labels.
  Manifest labels (`Press & Hold Demo`, notification listener) are string resources.
- **RTL:** the manifest declares `supportsRtl="true"`; Home switches layouts using
  `HomeMirroring.mirrored(leftHanded, rtl)`, start/end padding and alignment are used for
  translated surfaces, and directional back/chevron glyphs mirror under RTL via
  `LocalAxylRtl`. Emoji/arrows are avoided in resources in favor of text and vector glyphs.

## Permissions, privacy and network use

Axyl declares only the permissions its features need, and runtime/special access is
requested lazily only when the related feature is enabled. Nothing prompts on a clean
launch with all optional features off.

| Permission / access | Type | When used |
| --- | --- | --- |
| `REQUEST_DELETE_PACKAGES` | Normal, install-time | Hand an app to the system uninstaller from its context menu. |
| `com.android.alarm.permission.SET_ALARM` | Normal, install-time | Open system Clock/Alarms with `AlarmClock.ACTION_SHOW_ALARMS` when the clock is tapped. |
| `INTERNET` | Normal, install-time | Fetch local weather from Open-Meteo (`api.open-meteo.com`) only while Weather is on. |
| `READ_CALENDAR` | Runtime | Requested when upcoming events are switched on or Allow Calendar is tapped; reads visible-calendar events for Home/Today. |
| `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION` | Runtime | Requested after Weather is switched on; used for one location fix before the Open-Meteo request. |
| Notification listener access | Special access | Optional, shared by media controls and notification dots. Axyl's service is labelled “Axyl notifications and media controls”. Dot counts are kept in memory only; notification content is never logged or persisted; it is used only for active media-session controls and per-package badge counts. |
| Device Admin (`AxylDeviceAdminReceiver`) | Special access | Optional, requested only when Double-tap to lock is turned on. Requests only the `force-lock` policy. |
| Device credential confirmation | System prompt | Optional, when Lock Hidden Apps is on and Hidden Apps is opened; handled by `KeyguardManager.createConfirmDeviceCredentialIntent`. |

`<queries>` entries exist only for package visibility (launcher activities, common
icon-pack theme intents and app-widget providers). There are no ads, analytics, crash
reporters or other network endpoints. Backups are local user-driven files. No new runtime
third-party dependencies were added; `org.json:json` is test-only and is not packaged in
the APK.

## Project layout

```
app/src/main/AndroidManifest.xml
app/src/main/java/dev/axyl/launcher/
  MainActivity.kt          single Activity, window, permissions, overlays, backup, admin, profile launch
  ClockFormatter.kt        locale/timezone-aware time and date formatting
  Tuning.kt                every dimension, color, curve, duration and threshold constant
  admin/AxylDeviceAdminReceiver.kt   device-admin receiver for force-lock
  alarm/AlarmFormat.kt     pure next-alarm formatting
  apps/AppEntry.kt         immutable app + A-Z index + profile models
  apps/AppIndexer.kt       initial/sort-key helpers and first-run favorite seeding
  apps/AppKeys.kt          stable owner/secondary-profile key encoding
  apps/AppRepository.kt    multi-profile LauncherApps listing, callbacks, icon cache, shape/tint rendering
  apps/IconPacks.kt        icon-pack discovery and loading
  apps/LauncherIndex.kt    launcher-section app indexing
  apps/ProfileHandles.kt   UserHandle resolution per profile
  apps/ShortcutLabels.kt   shortcut label fallback rules
  apps/ShortcutLoader.kt   off-main-thread launcher shortcut loading
  calendar/CalendarEvents.kt   calendar querying and day grouping
  data/Customization.kt    enums (clock style, hour format, font, unit, icon shape) and sanitizers
  data/SettingsBackup.kt   versioned JSON backup encode/decode
  data/SettingsCodec.kt    string-list/map preference codecs
  data/SettingsRepository.kt   Preferences DataStore settings
  media/MediaHub.kt        active media session state and controls
  media/AxylNotificationListener.kt   shared notification listener service
  notifications/NotificationCenter.kt  in-memory per-package notification counts
  notifications/NotificationRules.kt   pure dot filtering/formatting rules
  search/Search.kt         app matching/ranking, calculator parser, settings shortcuts
  weather/Weather.kt       Open-Meteo parsing/formatting math
  weather/WeatherRepository.kt   location fix + Open-Meteo fetch
  widgets/Widgets.kt       AppWidgetHostManager, provider list and slot sizing
  widgets/WidgetSearch.kt  widget provider filter helper
  ui/HomeScreen.kt         transparent Home canvas, overlays, gestures
  ui/ClockWidget.kt        clock and date
  ui/FavoritesList.kt      favorite rows and rounded icon
  ui/AppRow.kt             app list rows with notification dots/profile badges
  ui/AppContextMenu.kt     shortcut + Axyl context menu
  ui/HomeGlance.kt         weather/events glance
  ui/HomeActions.kt        UI action callbacks
  ui/SearchOverlay.kt      universal search overlay
  ui/TodaySheet.kt         Today sheet (alarm/weather/agenda)
  ui/WidgetSheet.kt        draggable settings sheet and page routing
  ui/WidgetPage.kt         swipeable widget page, hosted views and page indicator
  ui/Step5Pages.kt         Calendar, Add/Move Widget pages
  ui/CustomizationPages.kt Clock Style, Favorites editor, Home Screen Settings, Icon Pack, Icon Shape, Hidden Apps
  ui/LandscapeLayout.kt    pure safe-inset/two-pane/rail/overlay/favorites landscape geometry
  ui/SheetMath.kt          sheet/scrim geometry helpers
  ui/RailCanvas.kt, ui/RailMath.kt   A-Z wave scrubber
  ui/HomeStyle.kt          design-viewport scaling, shadow, text style, mirroring/RTL local
  ui/AxylStrings.kt        resource lookup helpers for Compose strings/plurals
  ui/LocalizedText.kt      localized weather, day, temperature unit and settings labels
  ui/AxylFont.kt, ui/AxylTheme.kt (Ember palette + live Text contrast colors),
  ui/Glyphs.kt, ui/SheetGlyphs.kt, ui/Step5Glyphs.kt, ui/TierGlyphs.kt
app/src/test/java/dev/axyl/launcher/   JVM unit tests (existing + TierATest.kt + TierBTest.kt)
app/src/main/res/          strings.xml, manifest resources, theme, adaptive icon vectors, device_admin.xml
app/src/main/res/font/nunito_variable.ttf
.github/workflows/ci.yml   CI: tests, signed release build, signature and manifest checks
ROADMAP.md                 completed phases, next/deferred work and scope notes
licenses/Nunito-OFL.txt
```

## Dependency versions

Versions were checked against Google Maven / Maven Central metadata on 2026-12-26 and
are pinned in `gradle/libs.versions.toml`:

- Android Gradle Plugin 9.5.3 (built-in Kotlin), Gradle wrapper 9.9.4
- Kotlin Compose compiler plugin 2.5.0
- Compose BOM 2026.12.00 (UI 1.13.1, Material 3 1.5.0)
- Activity Compose 1.13.1, Core KTX 1.20.0, Lifecycle Runtime Compose 2.11.1
- DataStore Preferences 1.3.0, Coroutines Android 1.11.0
- JUnit 4.13.2 and `org.json:json:20240303` (unit tests only)

Compile SDK 37.1 (minor API level 1), target SDK 37, min SDK 33. Release builds run R8
with resource shrinking.

## Font

Nunito is bundled under the SIL Open Font License 1.1; see `licenses/Nunito-OFL.txt`.
