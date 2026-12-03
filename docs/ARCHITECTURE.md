# Architecture

> **2.0 approved target, not yet implemented:** [ADR-0001](decisions/ADR-0001-MODULAR-COMPANION-APKS.md) commits to a Full-only Launcher APK plus independently installed optional companion APKs, with a Launcher-led installer and verified data migration. See [staged roadmap](2.0/MODULARIZATION_ROADMAP.md), [distribution spec](2.0/COMPANION_DISTRIBUTION.md) and [PR127 handoff](2.0/PR127_HANDOFF.md). The module layout and embedded extras described below are **the current codebase**, not the new destination. Keep the historical technical details for recovery until the corresponding extraction is complete.

Current behavior: 1.0.0 preparation. Dated acceptance sections below retain historical context.

## Modules

```text
:app      application, io.github.aimindseye.tenseven (Compose UI, activities, repositories, generated Tabler glyphs)
:design   library, io.github.aimindseye.tenseven.design (theme, tokens, shared components, string tables), used by :app
```

`:app` contains the Sable Start source tree, the activities included, plus Tenseven's own code (BlackBerry 7 home,
Launcher Settings, default-app lookup, sound control, extra apps). SableOS builds the Sable files as
`SableLauncher` with its Android.bp (system SDK); Tenseven builds them with Gradle against the public SDK, so
anything that needs a system API is isolated behind a small helper (below).

### Source layout inside `:app`

Directory `app/src/main/java/io/github/aimindseye/tenseven` (packages renamed from upstream `org.sableos.start`):

| Directory | Package | What |
|---|---|---|
| `model/` | `io.github.aimindseye.tenseven.model` | Pure Kotlin policy, unit tested: home styles and layouts, app glyphs, quick bar, letter shortcuts, speed dial, command queries, Hub bar, text tables |
| `privacy/` | `io.github.aimindseye.tenseven.privacy` | The All Apps privacy row: the evaluator, summary policy and snapshot cache (pure Kotlin) |
| `platform/` | `io.github.aimindseye.tenseven.platform` | Android access: `LauncherAppsRepository`, `RecentTasksRepository`, `StartStateRepository`, `LiveSurfaceRepository`, `PeopleRepository`, `UsageRecentsRepository` (recent apps from usage events), `PrivacyFactsReader`, `DeviceStatsSampler`, and Tenseven's `PermissionChangeSignal` and `UserContexts` |
| `onboarding/` | `io.github.aimindseye.tenseven.onboarding` | Setup: `OnboardingPlan` (step order and when to explain Allow restricted settings, pure and tested) and `SetupStatus` (what is granted); the screen is `OnboardingActivity` |
| `iconpacks/` | `io.github.aimindseye.tenseven.iconpacks` | Nova and ADW icon packs: discovery, `appfilter` parsing, drawable loading; `IconPacks` holds the chosen pack (Appearance) and `loadLauncherIcon` uses it; mapping rules are pure and tested; ported from Mink |
| `conversations/` | `io.github.aimindseye.tenseven.conversations` | Notification access: `ConversationListenerService` reads message and email notifications into `ConversationHub` (in memory only); feeds the Hub bar counts; ported from Mink, see `third_party/minklauncher/PORTING.md` |
| `ui/` | `io.github.aimindseye.tenseven.ui` | Compose: `SableStartScreen` (BlackBerry 10 home, Hub, Command, All Apps), `Bb7HomeScreen` (BlackBerry 7 home, tray, menu), `SoundProfileButton`, `LineIcon` (Tabler-style line icons drawn from path data), glyphs and status rings |
| `live/` | `io.github.aimindseye.tenseven.live` | Models for the live tiles (calendar, mail, media) |
| `extras/` | `io.github.aimindseye.tenseven.extras` | Optional apps ported from SableOS: Calc Plus, Notes and Sound Profiles. Their manifest entries are disabled with their own task affinity; `ExtraAppsControl` switches them on. Each has its own palette and strings so it does not touch the launcher's |
| (root) | `io.github.aimindseye.tenseven` | `SableStartActivity` (HOME, both layouts, the BlackBerry 10 detour), `HomeStyleActivity`, `LauncherSettingsActivity` and `SettingsSections` (the setting groups shared with Setup), `HubSettingsActivity`, `LockLayerActivity`, `BackupActivity`, `OnboardingActivity`, `LauncherTheme` |

Tenseven-only files worth knowing: `model/GridColumns`, `model/HubApps`, `model/LockLayer`, `model/ThemePresets` (themes), `model/WidgetList`, `platform/WidgetHostController`, `platform/LockLayerLauncher` and `LockLayerState`, `platform/RecentLaunchesRepository`, `ui/WidgetsPage`, `ui/HubPeek`, `model/Bb7Home` (panels, grid maths), `model/LauncherSettings` (icon sizes, which widgets can be switched), `model/HomeLayout` (`GlanceWidgets`), `model/RingerProfile` (sound-mode cycle), `platform/DefaultApps` (finds the phone's own dialer, messages, mail, camera, calendar, browser, gallery and music apps), `platform/SoundProfileControl`, `platform/NextAlarm`.

### Two home layouts, one activity

`SableStartActivity` hosts both layouts in a pager (Widgets page, Hub, Home, app grid pages). The BlackBerry 7 layout is chosen in Launcher Settings. Command and Hub are BlackBerry 10 surfaces, so from BlackBerry 7 they open as a **detour**: `startBb10Detour(returnOnHome)` shows the BlackBerry 10 view, and `endBb10Detour()` returns once the user is back on Home, when the app goes to the background (`onPause`) or when Back is pressed on the Hub (`onBackToHomePage`). That ordering is what prevents a flash of the BlackBerry 10 screen when switching. The window is translucent so the BlackBerry 7 banner and tray sit over the wallpaper.

### Widgets page

`StartPages.WIDGETS` is the page left of Hub; when the page is on, every pager index is the page's own number plus one (`lead` in `SableStartScreen`). `WidgetHostController` wraps `AppWidgetHost`: allocate id, bind (Android's permission screen the first time), run the widget's setup screen, save the id (`StartStateRepository`, never backed up). The activity forwards `onActivityResult` and starts/stops listening in `onStart`/`onStop`. `ui/WidgetsPage` draws each widget in an `AndroidView` at the height it asks for (`WidgetSizing`); list policy is `model/WidgetList`. From the BlackBerry 7 home it is a detour like Hub (`widgetsGeneration`).

### Widgets: the page, and nothing on the home

One `WidgetHostController` (one `AppWidgetHost` id) serves the Widgets page (`WidgetTarget.PAGE`). The `HOME` target and `home_widget_ids` are kept for old saves. BB10 Active Frames can show available TenSeven-owned Calendar/Now playing summaries, but do not embed arbitrary third-party widgets. The built-in widgets (`GlanceWidgets`: Calendar, Alarm, Battery, Now playing; none on by default, switched in Launcher Settings) are drawn by `BuiltInWidgets` as the top of the Widgets page, passed into `WidgetsPage` as its `builtIn` slot. Edit mode dims an added widget and puts Up, Down, Shorter, Taller and Remove in a row under it. Edit Home ends in a bar that stays on screen (`EditBar`: Reset, Cancel, Done).

### Settings groups shared with Setup

`SettingsSections.kt` holds one composable per Launcher Settings group (`HomeStyleSection`, `IconGridSection`, `ThemeSection`, `WidgetsSection`, `HubSection`, `LockLayerSection`). Each reads and saves its own choices through `StartStateRepository`, draws no heading, and is used by both `LauncherSettingsActivity` and `OnboardingActivity`. Setup has a choice step (`SetupStep.isChoice`) for each group: always offered, never "not done", applied at once. `OnboardingPlanTest` fails if the choice steps and the groups drift apart. To add a setting: put it in a section, and add a step if it is a new group.

### Themes and the Home background

`LauncherTheme` replaces `SableGlobalTheme` in every Tenseven activity: the theme chosen in Launcher Settings (`appearance_mode`, `appearance_accent`, backed up) wins when set; otherwise the Sable global provider is read, which only exists on SableOS. `ThemePresets` is a pure model (unit tested). A theme sets accent, text and card colours only; it never sets a background or carries a wallpaper. Home and the lock screen have one background setting, `home_wallpaper`: the Android wallpaper (default) or plain black. It is read once as `HomeBackground` (`LocalHomeBackground` on Home; the lock screen reads the same setting) and every surface drawn over it (BlackBerry 7 banner and tray, BlackBerry 10 home and bar, `LauncherHome`, the lock cover) calls `overBackground`, which is transparent when the wallpaper is on. With the wallpaper on, `SableStartActivity` shows the wallpaper window flag; with it off the window is opaque black. There are no strips, scrims or dim levels, and the launcher no longer draws or sets wallpapers: "Change wallpaper" opens Android's picker. The retired `wallpaper_set` and `bb7_scrim` settings are still accepted when restoring an old backup and are ignored.

### Hub controls and the peek

`HubUnifiedNavigation` renders all ten category/utility actions in one horizontally scrolling
row. Actual window width determines how many fit, independent of device-brand guesses;
buttons retain their minimum 48 dp touch target. Per-app notification icons belong to Home,
where selecting one opens the matching Hub source filter. The peek uses rounded corners.


`ConversationListenerService` drops notifications from apps in `hub_excluded_apps` (`HubApps`) before they reach `ConversationHub`; `ConversationHub.clearNow()` is the "Clear the Hub now" button. Nothing about message text is persisted. `hub_peek_text` (off by default) decides whether the lock layer and the peek may show the latest message. The peek (`ui/HubPeek`) is an overlay on the BlackBerry 10 Start destination; a pointer handler on the Initial pass opens it from a drag that starts in the left 20 dp of Home and consumes the rest of that drag so the pager does not also move.

### Lock layer

The system keyguard cannot be replaced by a launcher, so the lock layer is a cover: `LockLayerActivity` is `showWhenLocked` and `turnScreenOn`, in its own task, with a translucent wallpaper theme. `ConversationListenerService` registers for `ACTION_SCREEN_ON` while notification access is connected and calls `LockLayerLauncher.showIfLocked`, which needs the setting on, `SYSTEM_ALERT_WINDOW` granted and the keyguard up; it shows a one-pixel overlay window around `startActivity` because Android 14+ only allows a background start while the app has a visible window. Counts come from `LockLayer.tally` over the active notifications (never their text). Unlocking calls `KeyguardManager.requestDismissKeyguard`, so the real lock is always what lets the user in; the camera uses the secure camera intent. A preview from Settings or Setup carries `EXTRA_RETURN_TO` and returns to the screen it came from.

### Default apps, not Sable apps

Starting icons, BlackBerry 10 tiles, Hub actions and the Mail, Calendar and Music glance cards resolve through `DefaultApps` (category intents, the default SMS and dialer roles, an image-capture intent) and need `<queries>` entries for package visibility. Nothing requires a Sable app. There is no weather tile: Tenseven makes no network requests, so the only route to live weather is hosting an Android widget (the Widgets page above).

### Settings and storage

Preferences live in `StartStateRepository` (SharedPreferences). `LauncherBackup.ALLOWED` lists the keys a backup may hold; `LauncherBackupTest` fails if the two sets differ, so adding a preference means adding it to both. Booleans are stored as numbers 0/1.

### Sound

`SoundProfileControl` reads and sets `AudioManager.ringerMode`. Silent and vibrate-only need Do Not Disturb access (`ACCESS_NOTIFICATION_POLICY`); changing tones, vibration and light in Sound Profiles needs `WRITE_SETTINGS`. Without access the button skips Silent rather than failing. The Sound Profiles extra opens from a tap on the speaker when it is switched on; a long press cycles quickly.

Rule that makes this testable: decisions live in `model/` and `privacy/` with unit tests; `platform/` and
`ui/` only gather facts and draw. Keep it that way for anything added.

## Home grid and drag

Home follows Launcher3's model. `LauncherWorkspace` stores each page as cells read row by row (`GAP` marks an
empty cell) plus folders; it is part of the backup. Widget places (`HomeWidgetSpot`: top-left cell and span) are
device-local in `WidgetHostStore`, like widget IDs. Shortcut moves skip cells a widget covers (`FreeCells`), and
shortcuts a widget lands on move to the next free cell. Pinned app shortcuts are Home keys of the form
`shortcut:<user>:<package>:<id>`, kept pinned through `LauncherApps` (`AppShortcuts`); `PinItemActivity` takes
other apps' pin requests.

Touch goes through one drag layer (`homeDragGestures`, like Launcher3's DragLayer) over the whole of Home, open
folder, item menu and widget sheet included: it reads events on the Initial pass, leaves taps and swipes alone,
and after a long press owns the rest of the gesture. `homeCarry` sits above All Apps and Home so an app held in
All Apps is carried onto Home. Drop rules are pure (`HomeDrop`, `HomeGrid`, `HomeResize`) and unit tested.

## Features that need the system, and what an ordinary install does

SableOS gives Sable Start signature permissions because the launcher is platform-signed. An ordinary install
cannot hold them, so each such feature has a fallback, and the Mink port named in the last column is what
replaces the missing data.

| Feature | On SableOS | Ordinary install today | Plan |
|---|---|---|---|
| Active Frames: list and live pictures of recent apps | `ActivityManager` recents plus hidden `IActivityTaskManager` calls (`READ_FRAME_BUFFER`, `REAL_GET_TASKS`) | Recent apps from launches and usage stats as icon cards in the same frame grid (usage access adds apps opened elsewhere) | Done |
| Close a frame (X / Backspace) | Dismiss TenSeven card only | Dismiss TenSeven card only, persisted | Safe default in P2-B |
| Recents key opens Active Frames | The system's Recents is redirected to `SHOW_ACTIVE_FRAMES` | Android keeps its own Recents; SableOS's key notes report the system opens its Overview even when an accessibility service consumes the key | A home key or letter opens Active Frames |
| Runtime-permission changes refresh the privacy rows | `OnPermissionsChangedListener` (system API) | `PermissionChangeSignal.register()` returns false; rows refresh on package events only | Refresh when returning to Home |
| Privacy row for work and private profile apps | `createContextAsUser` for that profile | `UserContexts.forUser` returns null; the row says "permissions · unavailable" | Accept; document |
| Lock and unlock Private Space | `MODIFY_QUIET_MODE` | Android decides whether a non-system launcher may do it; the call is already wrapped, so a refusal leaves the space as it was | Mink Private Space port; test on Android 15+ |
| Hub (messages, calls, contacts, notifications) | Sable Hub, Messages and Phone publish snapshot providers | Notification-based Hub (Mink conversations), in memory only | Done |
| Watch (Sable Watch) | Sable Hub, Calendar and Weather providers, read by Sable Watch directly | `HubCountsProvider` (`io.github.aimindseye.tenseven.hubcounts/apps`): the Hub bar's per-app counts, no text, behind the signature permission `READ_HUB_COUNTS`, so only a same-key app reads it; nothing while notification access is off | Implemented; production-signed Watch/Titan 2 acceptance pending |
| Appearance (theme, accent) | Settings hosts `org.sableos.appearance` | Launcher's own preferences (Launcher Settings): `LauncherTheme` uses the saved choice when there is one and the Sable provider otherwise; `ThemePresets` and `WallpaperSets` are pure models | Done |
| Lock layer | Not applicable (the phone's keyguard is Android's) | `LockLayerActivity` (show-when-locked cover, started on screen-on by the notification listener when the overlay permission is granted); it never replaces the keyguard and asks Android to dismiss it before opening anything | Written, not yet run on a phone |
| Speed dial | Sable Phone provider and `org.sableos.permission.SPEED_DIAL` | Not available; letter shortcuts for apps still work | Launcher-owned letter-to-contact map |
| Live tiles: calendar, mail, media | Sable app providers | The phone's default apps; calendar entries via `READ_CALENDAR`, Now Playing via notification access | Done; weather removed (see above) |

The SableOS build of the same sources keeps the manifest and Android.bp in the SableOS repository; the
ordinary-install manifest is `app/src/main/AndroidManifest.xml`, and `tests/run.sh` fails if it ever asks for
a signature permission.

## Icons

`AppGlyph` entries name Tabler outline icons (`AppGlyphs.kt`). `tools/tabler_icons.py` copies the SVGs from the
pinned npm package into `third_party/tabler-icons/`, writes `TablerGlyphPaths.kt` (one path string per SVG
element; elements are never joined, because a relative moveto starts from the previous element's last point)
and the adaptive launcher icon. `SableGlyphIcon` strokes those paths (width 2 in a 24-unit box, round caps and
joins) under the Sable lighting: white shading to an accent-tinted silver, over a soft shadow. An app that has
no glyph draws its own icon (its themed monochrome layer when it has one). Third-party app logos are covered in
[`BRAND_ASSETS.md`](BRAND_ASSETS.md).

## Key profiles

Sable Start reads keys by Android key code. The devices differ in what the trackpad sends (D-pad keys or a
pointer), where Sym, Menu and the convenience key are, and whether Alt-plus-letter gives a digit. A key profile
records those facts per device so the shortcuts can be trusted. Capture with `adb shell getevent -lt` or the
event viewer in Sable Keyboard, then add a row here:

| Device | Keyboard name (`InputDevice`) | Trackpad | Sym | Menu | Convenience key | Verified |
|---|---|---|---|---|---|---|
| Zinwa P26 | not captured | not captured | not captured | not captured | not captured | no |
| Zinwa Q27 | not captured | Navigation row with a trackpad key (press coverage) | not captured | not captured | not captured | no |
| Unihertz Titan 2 | not captured | Touch-sensitive keyboard (not captured in detail) | not captured | No Menu key: Alt+Enter opens the menu | not captured | Alt+Space (Command) and Alt+Enter (menu) work in hand testing |
| Unihertz Titan 2 Elite | not captured | Touch-sensitive keyboard, no arrows or trackpad (manual V1.0) | Sym remappable | not captured | Programmable side key | no |

`DeviceProfile` (`design/.../model/DeviceProfile.kt`, shared by the launcher, Phone and Calendar, read only by `platform/CurrentDeviceProfile.kt`) names Q27, Titan 2, Titan 2 Elite, P26, other keyboard phones and touch phones. It carries key and display facts only; layouts follow the window. The Q27 and Titan 2 Elite rows and profiles are from press coverage and the manual and are marked unverified until captured on a device.

Models without a dedicated profile use the keyboard and navigation capabilities Android reports.

## Sable Keyboard (companion app, separate)

Sable Keyboard is an input method (about 4,800 lines of Kotlin with unit tests, no permissions, works before first
unlock) with per-device Alt layers, AutoText, a candidate strip and optional clipboard history. It stays a
**separate APK** from the launcher:

- A keyboard sees everything you type. Keeping its permission list empty is its privacy promise; merging it into
  a launcher that holds contacts and notification access would break it.
- Updates and crashes of one must not restart the other, and people use one without the other.
- The two cooperate without depending on each other: on first run the launcher offers the system keyboard
  picker, and type-to-find on Home works with any keyboard.

To make it standalone: lower `minSdk` from 36 to 30 and find the calls that need 36; detect the device from the
keyboard it reports (`InputDevice`, model) instead of the `ro.sable.profile.id` property, with a manual choice
in settings; read the accent from its own preference when the SableOS appearance provider is absent; and give
it its own package and signature. Its layouts for Titan 2 and Q25 are marked unverified upstream.

## Backup, quick actions and the lock service

- `model/LauncherBackup` is the backup format: JSON with `format`, `version` and an allow-list of preference keys. A file with an unknown key, a wrong type or another version is refused whole, before anything changes. `BackupActivity` uses the system file picker, so no storage permission is requested. Restoring replaces the listed settings and restarts the launcher. Not included: setup state, letter shortcuts and speed dial (they hold contact names), permissions.
- `model/QuickActions` parses `-` (to-do), `/` (note) and `+` (event) in Command and recognises web addresses. To-dos and notes go to an app the user picks through the share sheet; events open the calendar's own new-event screen. Tenseven keeps nothing.
- `LockScreenAccessibilityService` is declared with no event types, no window content and no gestures. Double-tap detection sits on empty Home space only (tiles and rows consume their own taps). **Google Play:** an accessibility service that is not an accessibility tool must be declared and justified in Play Console; review that policy before any Play release. GitHub and F-Droid builds are not affected.


## Reminder and notification recovery boundaries

`tasks/TaskRepository` owns durable task changes, deduplication and repeat completion. It takes a
`TaskStore`, `TaskScheduler` and clock so these policies can be exercised with real temporary storage
and a recording scheduler in JVM tests. `tasks/TaskSchedule` owns timezone calculations, including
Android-11-compatible local-date conversion. `platform/TaskPlatform` wires the repository to Android
alarm and notification APIs. The registered `tasks.TaskAlarmReceiver` component delegates to that
adapter, preserving existing alarm identity and stored task files.

`conversations/NotificationRecoveryController` owns permission transitions, throttling, retry generations
and the bounded recovery sequence. Its tests simulate delayed grants, permission loss, stale callbacks
and already-connected listeners. `platform/NotificationConnectionRecovery` only supplies the Android
handler, elapsed clock and application context. `NotificationConnection` keeps the observable counts-only
status used by the UI. No Activity context is retained by recovery timers.

These Android adapters follow the existing platform coverage policy. The task domain and recovery
controller remain in the measured sources and have regression tests; no new coverage exclusions or
quality-gate thresholds were introduced. CI now reports Sonar gate conditions and source findings using
the existing Sonar credential, without exporting it, while the scanner continues to enforce the gate.

## P2-B Active Frames boundary

`ui/ActiveFramesPage.kt` owns the frame page, two-column grid, focus recovery,
card rendering and explicit Recent app / Preview / Live tile presentation. It
receives `FramesState` and callbacks; no binder task query or dismissal store is
owned by a composable. `SableStartScreen` routes the page; `SableStartActivity`
forwards lifecycle and app/profile invalidation to `platform/ActiveFramesHost`.

`frames/FramesCoordinator` owns resume/stop/destroy epochs, stale-result rejection,
immediate dismissal, and safe open decisions. `FramePolicy` merges incomplete
native tasks with launcher/Usage history, using exact package/profile identities
and stable keys. Per-card dismissal timestamps survive process recreation without hiding another task for the same app; a
newer personal foreground event or explicit exact-profile launcher launch can
restore a card. Metadata is bounded to 96 dismissals. No snapshots are persisted.
An unavailable or paused/private profile cannot fall back to another user's copy.

`ActiveFramesHost` binds a single background executor to Android repositories and
publishes on the main dispatcher. Its one-worker/one-pending-task queue drops obsolete pending reads during inventory bursts. Task resume is performed off the UI thread;
normal app launch is dispatched to the host UI thread. Pause and stop invalidate pending
work and clears frame/image presentation. Destroy shuts down the executor.
Snapshots are loaded only for composed cards, only while active and authorized,
with stale completion rejection, closed HardwareBuffers and a 512-pixel bound.
Android's non-real theme snapshots are not labelled Preview. The OS retains its
secure-content restrictions. A separate, explicitly consented MediaProjection session is described below.

The pure `PlatformCapabilities` contract and Android `PlatformCapabilityProbe`
are shared by frame settings and `RecentTasksRepository` operations. Native task
queries, resume and snapshots require detected grants (and bridge methods where
needed), not device models or a nonempty partial task result. The normal Full APK
requests no signature permissions. Close always dismisses the TenSeven card; it
never invokes removeTask or force-stop. The underlying app remains intact.

`FrameSettingsSection` is shared by Launcher Settings and setup, and appears only for BB10.
The current ordinary-install policy retains eight opened-app identities. Opening a ninth
replaces the oldest; summaries enrich matching cards without creating cards from historical
usage or incoming notifications. Calendar uses Hub-selected CalendarProvider calendars;
media matches session packages. Optional Hub excerpts and TenSeven Notes/Tasks/calculator
summaries respect their integration preferences. Office document linking has been removed.
The Widgets page remains separate. Capture consent is described below.

The UI workflow tests API 34 and 35, plus three responsive configurations. Its Hub regression
checks all ten actions at a narrow width and scrolls to each before exercising shortcuts.
Physical hardware acceptance remains distinct from emulator evidence.


### User-approved shared-screen preview

ScreenCaptureActivity requests fresh Android MediaProjection consent. The non-exported
ScreenCaptureService consumes a result once, starts its mediaProjection foreground
notification before obtaining projection, registers callbacks before creating one virtual
display, and resizes that display and ImageReader on captured-content changes.
ScreenCaptureState holds only the latest in-memory thumbnail; no consent or pixels are
persisted. The user-selected region is shown as a separate Shared screen card and is never
attributed to a recent task, package or profile. Home visibility freezes updates before
Home is drawn; lock, system revocation, Stop and process death end the session. A new
session always needs fresh consent. No audio is captured. Thumbnail dimensions/throttle
and Home/lock decisions are pure CapturePolicy logic. Physical consent and protected-screen
qualification are tracked in P2B_LIVE_CAPTURE_ACCEPTANCE.md.

## P2 engineering boundaries (2026-11-03)

The current source replaces the historical monolithic layout described above: SableStartScreen
is the navigation/composition host; HubPage, CommandScreen, AppsScreen, HomeAppGrid,
EditHomeScreen, AppPrivacyScreen, AppearanceScreen, HomeActionBar, HomeWidgets and
Bb10HomeChrome are separate presenters with immutable inputs and callbacks. Shared palette,
argument models, layout tokens and primitives have their own files.

LauncherRuntime owns inventory I/O, package/profile/privacy signals and their lifecycle cleanup;
InventoryCoordinator owns generation-based stale-result rejection. LauncherHomeState owns
Compose preference/session state. PlatformCapabilityState supplies lifecycle-refreshed typed
capabilities; HubRevision supplies a lifecycle-bound notification revision to inbox and Peek.

See P2_ENGINEERING_ACCEPTANCE.md for tests, accepted legacy static baseline, blocking quality
ratchet and the distinction between synthetic/emulator evidence and P3 hardware qualification.
P3 follows P2; KEY2 is removed from the active device list. The owner tests the Full APK once
both phases are delivered.

Owner scope update: Full APK minimum is Android 14 (API 34). P3 also includes Zinwa P26;
its OS, key events and display metrics remain to be captured. API-35 profile actions are
registered only behind an Android 15+ version guard. Emulator CI covers API 34 and 35.

### P3 device and widget boundaries

HomeViewport uses measured window/insets/text scale rather than device-model dimensions.
LauncherKeys owns standard Android fallback chords; DeviceCompatibility reports actual
input capabilities and offers an explicit foreground metadata probe. No OEM scan code
is guessed or globally intercepted. WidgetBinding/WidgetRecovery are pure transaction
and reconciliation policies; WidgetHostStore journals local pending setup/sizes before
Android UI. WidgetHostController validates stage/id/provider/profile before committing,
and WidgetAvailability clears hosted content outside resumed, unlocked Home.
Physical target qualification is tracked separately in P3_DEVICE_QUALIFICATION.md.

### L0 provider identity and qualification

The production URI remains content://io.github.aimindseye.tenseven.hubcounts/apps, with separate signature READ_HUB_COUNTS and WRITE_HUB_COUNTS permissions. Manifest applicationId placeholders and runtime package-derived URIs keep the L0 debug URI at content://io.github.aimindseye.tenseven.debug.l0.hubcounts/apps. Debug permission names use the same isolated application ID. Debug never claims production's provider or signing identity; production-signed Sable Watch does not authenticate to a debug-signed core merely by package-name matching.

Only package/count rows are returned. Notification access denial returns no cursor; insert/update/delete always reject writes. Count snapshots deduplicate observer notifications from Hub and lock-layer listeners; shutdown unregisters them. No Watch installation is required. Runtime signature enforcement and device behavior require Android instrumentation/owner acceptance; source integration is not device acceptance.

## Companion app widgets

Each companion offers ordinary Android app widgets (any launcher hosts them; `WidgetPickerOrder` lists the
companions first in TenSeven's picker). All of them follow the same rules:

- The provider receiver is exported only to the system (`android:permission="android.permission.BIND_APPWIDGET"`).
  Buttons inside a widget go to a separate, non-exported receiver or activity (`TasksWidgetActions`,
  `PinnedNoteActions`, `MediaWidgetActions`, `PhoneWidgetCallActivity`), so no other app can tick, play or call.
- Rows are plain `RemoteViews` added to a `LinearLayout` (no collection adapter), so each row keeps its own
  `PendingIntent`; a model object (`TasksTodayModel`, `PinnedNoteModel`, `CalendarAgendaModel`,
  `PhoneFavouritesModel`) decides what fits the widget's reported height and is unit-tested on its own.
- Colours come from `WidgetTheme` (design module). Each colour is sent as a day and a night value
  (`RemoteViews.setColorInt` / `setColorStateList` with two values), so the home screen picks the one that matches
  its own light or dark mode without a redraw, as stock Android widgets do. With Appearance fixed to Light or Dark
  both values are that palette. The root uses `@drawable/tenseven_widget_background` (system widget corner radius),
  tinted with `setBackgroundTintList`. The month grid is three bitmaps: rings and day numbers are drawn white and
  tinted, the busy arcs and today keep their own colours.
- Theme or accent changes: the launcher's `CompanionStyleProvider` sends `WidgetRestyleReceiver.ACTION` to each
  companion package. Each companion's restyle receiver is exported but protected by the launcher's signature
  permission `READ_APPEARANCE` (the launcher now also holds it, so its broadcast is accepted).

| App | Provider | Data and refresh |
|---|---|---|
| Phone | `PhoneFavouritesWidget` | Starred contacts and missed calls since Recents was last shown. Redrawn when a call ends and when Phone is left. |
| Calendar | `CalendarMonthWidgetReceiver`, `CalendarAgendaWidget` | `CalendarProviderQueries` and the app's calendar selection; the month rings come from `CalendarMonthRings`, shared with the app's month view. `CalendarWidgetSync` (a content-URI job) redraws both after any calendar change. |
| Notes | `PinnedNoteWidget` | One note per widget id, chosen in `PinnedNoteChooser` (the configure activity). A tick rewrites that checklist line with `Checklist.toggleLine`; Notes reloads from disk when it comes back. |
| Tasks | `TasksTodayWidget` | `TaskSchedule.sections`, Overdue and Today only. A tick runs `TaskRepository.complete`. Redrawn on every change in the app, the reminder receiver and time changes. |
| Media | `MediaNowPlayingWidget` | `PlaybackService` publishes what is playing (and the cover from `MediaArtwork`); the buttons drive the session through a `MediaController`. |
