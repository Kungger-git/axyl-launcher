# Axyl roadmap

Axyl is a personal daily-driver launcher being prepared for broad publication. The
staged roadmap below is complete through Phase 3; future work is listed at the end.

## Completed

### Phase 0 — WIP finalize
- Confined row press highlights to the rounded pill.
- Added hit-box UI tests and cleaned up the working tree.

### Phase 1 — Home polish
- Portrait favorites scroll under the pinned clock/glance, with hard clipping, a soft
  top fade once scrolled and a drag-only scrollbar.
- Landscape favorites form a fixed two-column grid with vertical scrolling.
- Swipe-up anywhere on Home (except rail, clock/glance and interactive areas) and from
  Favorites at the top opens universal search; hardware-keyboard typing still works.
- Added the in-repo `axyl-change-qa` device QA skill.

### Phase 2 — Widget page
- Replaced the modal widgets panel with an independent, chrome-free widget page to the
  left of Home (mirrored in left-handed mode; full-screen in landscape).
- Widget page is created only when at least one widget is pinned, preserves hosted
  `AppWidgetHostView`s across swipes/rotation and uses reduced-motion-aware settling.
- Two-dot indicator fades in while swiping/on the widget page and fades on Home.
- Empty widget-page background long-press opens Move Widget; Add Custom Widget is
  reachable from the Home Screen Settings Widgets row.

### Phase 3 — Accessibility, localization groundwork, CI and docs
- **Text contrast:** new persisted `Text contrast` setting (default off), included in
  settings backup/restore. High-contrast Ember tokens lift primary and secondary text
  and icons without changing the dark glass identity.
- **String resources:** user-facing copy moved to `res/values/strings.xml` (English-only
  at launch) with `axylString` / `axylPlural` helpers; manifest labels are resources.
- **RTL safety:** system RTL mirrors Home geometry together with left-handed mode
  (`HomeMirroring`), directional back/chevron glyphs mirror under RTL, layouts use
  start/end padding and `supportsRtl="true"` is declared.
- **Accessibility audit:** system font scale continues to be honored, touch targets stay
  at least 48 dp, and new controls carry content descriptions/action labels.
- **Engineering:** GitHub Actions CI runs `build.sh` (unit tests, signed release APK,
  signature and manifest checks) using an ephemeral runner key without repository
  signing secrets. Added this roadmap and refreshed README/AGENTS.

## Next / deferred

- **Distribution:** GitHub Releases/Play publishing, versioned changelog, v1.0 milestone
  tagging.
- **Release automation:** optional CI release job storing `AXYL_KEYSTORE` and password
  values only in protected repository secrets; never commit signing files.
- **Privacy:** privacy policy and Play data-safety form matching the permissions table.
- **Localization:** translate extracted strings beyond English and audit translated
  layouts at large font scales.
- **Quality:** optional emulator CI for Compose UI/instrumented tests; more automated
  device smoke coverage.
- **Device verification:** multi-profile/work-profile behavior remains compiled and
  unit-tested only because the test device exposes no secondary profile.

## Explicitly out of scope for now

- Tablet/large-screen layouts.
- Onboarding hints or a visible search capsule.
- Search feature expansion beyond the current universal search.
- True free-form Home-canvas widget placement/resizing.
- A custom notification panel.
