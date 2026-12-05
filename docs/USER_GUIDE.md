# TenSeven Launcher user guide

> **2.0:** Phone, Calendar, Tasks/Remind, Notes, Calculator, Sound Profiles and Games are separate APKs, installed like any other app. Setup does not install or check for them. See [ADR-0001](decisions/ADR-0001-MODULAR-COMPANION-APKS.md) and [release/install specification](2.0/COMPANION_DISTRIBUTION.md).

This branch documents the upcoming 2.0 changes. The installation download and screenshots
below still refer to released version 1.0.0; they do not show the new navigation or action panels.

Requires Android 14 or newer. Both home layouts work with touch; keyboard-equipped phones
also offer letter shortcuts and focus navigation. Screenshots below are owner-supplied
1.0.0 captures from a Unihertz Titan 2, taken on November 3, 2026. Tap an image to view it
at full size. See [capture notes](images/v1.0.0/README.md) for coverage and limitations.

## Install and first setup

Download `TenSeven-Launcher-1.0.0.apk` from the
[GitHub release](https://github.com/aimindseye/tenseven-launcher/releases/tag/v1.0.0) on your phone,
open it and follow Android's installation and Play Protect scanning prompts. ADB and a computer
are not required. Then choose TenSeven as Android's default Home app. The debug build is a
separate app. Lite is retired. Setup explains each optional permission and shares
its settings controls with Launcher Settings. Permissions can be skipped and enabled later.
Active Frames setup applies only to the BlackBerry 10 home style and follows notification access.

Setup opens by itself the first time the launcher starts. It is Launcher Settings itself, walked
in order with Back and Next: 1. Permissions (default Home first), 2. Appearance & Home, 3. Hub & Peek,
4. Lock screen and 5. Optional apps. The last step's **Open Home** finishes setup; **Set up later** on
the first step skips it. Each step is the same page you reach later from Launcher Settings, so a choice
made in setup shows there unchanged.
Companion apps such as Phone and Calendar are installed separately, like any other app. Run it again from Launcher Settings → Advanced → Setup, the
BB7 Full Menu (**Setup and permissions**) or Command. Launcher Settings opens from the launcher's
own icon in the app list, the BB7 Full Menu, the BB10 menu and Command. The Widgets page left of
Hub is off unless you turn it on in Appearance & Home.

| Permission or choice | What it enables |
|---|---|
| Notification access for TenSeven | Hub notifications, notification counts/excerpts and available media sessions |
| Hub source filters (optional) | Automatically include Android-delivered notifications, or use a manual selection |
| Calendar permission and selected calendars in Hub settings | Upcoming events and Calendar summaries |
| Usage access | Observing apps opened outside TenSeven; not access to their screens |
| Contacts | People search and contact actions |
| Display over other apps plus notification access | Optional lock layer over Android's own lock |
| Android capture consent | A separate user-approved screen-sharing preview |

Notification access is not required for basic app launching or ordinary Active Frames cards.
If sideloading blocks a permission, Android Settings → Apps → TenSeven Launcher → three-dot
menu → Allow restricted settings may be needed before granting access. Device menus vary.


| Home style chooser | Launcher Settings with BB7 selected |
|---|---|
| <a href="images/v1.0.0/home-style.png"><img src="images/v1.0.0/home-style.png" width="240" alt="Home style chooser"></a> | <a href="images/v1.0.0/launcher-settings-01.png"><img src="images/v1.0.0/launcher-settings-01.png" width="240" alt="Launcher Settings with BB7 selected"></a> |

## Home layouts and notification icons

Choose BlackBerry 7 or BlackBerry 10 in Launcher Settings. BB7 provides a banner, home icons
and app panels; BB10 provides Hub, Active Frames and app pages. Phone, Search and Camera
are available from the BB10 bottom bar. The optional Widgets page sits to the left of Hub.

Grid columns/rows, icon size and text adapt to the available window and saved choices.
Icon size has five choices, Small, Medium, Large, Larger and Largest; Larger is the default. Launcher
text size (Appearance & Home) is Small, Default or Large. Default is a little larger than Android's own
text, and none of them change Android's system font size.
Home notification display can be compact or show all enabled notification-app icons, independently
for each home style. In compact mode, `+N` opens Hub. Tapping an individual app icon opens
that app's notifications in Hub. This does not add per-app buttons to Hub's navigation strip.

Choose status dials in Launcher Settings; storage is an option alongside network, CPU, RAM,
battery and signal. The speaker opens enabled Sound Profiles or cycles Android sound modes;
Do Not Disturb permission may be needed for Silent.


| BlackBerry 10 Home | BlackBerry 7 Home | BB10 app grid |
|---|---|---|
| <a href="images/v1.0.0/home-bb10.png"><img src="images/v1.0.0/home-bb10.png" width="240" alt="BlackBerry 10 Home"></a> | <a href="images/v1.0.0/home-bb7.png"><img src="images/v1.0.0/home-bb7.png" width="240" alt="BlackBerry 7 Home"></a> | <a href="images/v1.0.0/home-bb10-swipe-left.png"><img src="images/v1.0.0/home-bb10-swipe-left.png" width="240" alt="BB10 app grid"></a> |


| BB7 home shortcut | BB7 All panel | BB7 menu |
|---|---|---|
| <a href="images/v1.0.0/bb7-desktop-icons.png"><img src="images/v1.0.0/bb7-desktop-icons.png" width="240" alt="BB7 home shortcut"></a> | <a href="images/v1.0.0/bb7-tray-all.png"><img src="images/v1.0.0/bb7-tray-all.png" width="240" alt="BB7 All panel"></a> | <a href="images/v1.0.0/bb7-menu.png"><img src="images/v1.0.0/bb7-menu.png" width="240" alt="BB7 menu"></a> |


| Notification display choice and storage option | Performance dials with storage enabled |
|---|---|
| <a href="images/v1.0.0/launcher-settings-02.png"><img src="images/v1.0.0/launcher-settings-02.png" width="240" alt="Notification display choice and storage option"></a> | <a href="images/v1.0.0/notification-display-settings.png"><img src="images/v1.0.0/notification-display-settings.png" width="240" alt="Performance dials with storage enabled"></a> |

| BB7 icon size and grid choices |
|---|
| <a href="images/v1.0.0/launcher-settings-03.png"><img src="images/v1.0.0/launcher-settings-03.png" width="240" alt="BB7 icon size and grid choices"></a> |

The notification setting is shown with show-all disabled; the storage dial is shown enabled in the second capture.

## Phone and Calendar companions

TenSeven Phone and TenSeven Calendar install separately. Launcher Settings → Optional apps shows
which are installed.

The bottom bar's green Phone opens your default phone app. With TenSeven Phone installed and set
as Android's default Phone app, the bottom bar follows the call: while a call rings, green Phone
answers and the red End call declines; during a call, green Phone returns to the call screen and
End call ends it. With no call, End call is dimmed and keyboard focus skips it. TenSeven Phone
shares the call only with apps signed with the same key (the matching TenSeven Launcher build).

### Work events and tasks in Personal

With a Work space from TenSeven Spaces and TenSeven Calendar installed in both Personal and Work, open Calendar >
Settings > **Work calendar · Connect** and allow it. TenSeven apps in Personal, such as Cosgrove, then see your Work
events next to your personal ones. Open the Work copy of Calendar once to give it Calendar access there. For TenSeven
Tasks, allow it in Android Settings > Connected work & personal apps. See
[TENSEVEN_AGENDA.md](2.0/TENSEVEN_AGENDA.md).

### Widgets from the TenSeven apps

Each TenSeven app (except Compass) adds widgets. Add them from Home: touch and hold an empty spot, **Add**,
**Widgets**; TenSeven's widgets are listed first. If one is missing, open its app once after installing it.
They follow Launcher Settings' light or dark choice and accent, and work in any launcher.

| App | Widget | What it shows and does |
|---|---|---|
| Phone | **Favourites** | Your starred contacts with their photo or initials: tap one to call (or to open it on the dial pad when TenSeven Phone is not your phone app). The header counts calls missed since you last looked at Recents; tap it to open Recents on Missed. |
| Calendar | **Calendar month** | This month with the same busy rings as the Calendar app's month view: one arc per event around the 24-hour day, in its calendar's colour, with today filled in. Tap a day for its agenda, or the month name to open Calendar. |
| Calendar | **Calendar agenda** | Your events for the next two weeks under their days, each with its calendar's colour. Tap an event or a day for that day's agenda; **+** starts a new event. |
| Notes | **Pinned note** | One note, chosen when you add the widget. Tick its checklist items right on Home; tap any other line to open the note. |
| Tasks | **Tasks today** | Overdue tasks, then today's. Tick the box to mark one done (a repeating task moves to its next date); tap a task to open it; **+** starts a new task. |
| Media | **Now playing** | The song or station playing, with its cover, previous, play or pause and next. On a taller widget, your Favourite radio stations sit underneath: tap one to play it. |

The calendar widgets follow the calendars and week start chosen in Calendar and redraw a few seconds after any
calendar on the phone changes. The others redraw as soon as their app changes something. A widget shows as many
rows as fit and says how many more there are; make it taller to see them.

The widgets look like other Android widgets: rounded corners, and with Appearance set to **Follow system** they
turn light or dark together with the phone. When Appearance is fixed to Light or Dark they stay that way, and they
always use your accent. Changing the theme or accent in Launcher Settings redraws them straight away.

On a Home page with no widget, shortcuts sit just above the bottom bar.

With **Wallpaper background** on, text and icons on Home, Hub and the lock screen are white with a soft shadow
and never thin, in either Light or Dark, so they read over any photo. Menus opened there are dark. Hub and
Hub Peek keep a solid page in your Light or Dark theme and accent.

Home starts empty: the bottom bar already opens the core apps. Add the
shortcuts you want from Edit Home or All Apps. Updating from 1.0.1 or earlier clears Home once if it still
holds only the default apps it started with; a Home you changed is kept as it is.

## Notes, Tasks, Media and Compass

These four apps also install separately and are listed under Launcher Settings → Optional apps.

- **TenSeven Notes**: notes with colour labels and checklists. C writes a new note, S searches, K shows every
  open checklist item; in that list R hands the item to TenSeven Tasks. Share text to Notes to start a note.
- **TenSeven Tasks**: tasks with due dates and reminders.
- **TenSeven Media**: your songs, albums and playlists, online radio, podcasts and, on phones with a tuner, FM.
  On a stock Titan 2 (no SableOS patch) FM drives the stock FM Radio app's tuner for power, tuning, seek and
  presets; recording, RDS and the speaker switch stay in the stock app, reached with Open FM Radio, and Output
  opens the system sound panel.
  The launcher's Favourites tile opens Media's Favourites.
- **TenSeven Compass**: the heading in degrees and as a direction. Space or Enter holds the reading. It needs
  no permissions.

Setup's last step and Launcher Settings → Optional apps list every TenSeven app with its version. An app
from an earlier release says it is older than the launcher; one signed with another key (a test build, say)
says so too and must be uninstalled first. The launcher does not install apps itself: install the APK files
from the release download (the folder `tools/build-release.sh` writes), launcher first, with
`adb install -r` or by opening each file on the phone. Uninstalling the launcher leaves the other apps in place.

Phone, Calendar and these apps follow Launcher Settings: dark or light, the accent colour and the text size.
A change shows the next time you return to the app.

## Moving shortcuts, folders and widgets

Home works like Android's own launcher. Each page is a grid: shortcuts, folders and widgets keep the cells you
put them in, and a cell can stay empty. Touch and hold anything on Home until it lifts (about half a second,
with a short buzz), then drag it; it follows your finger. This works on the normal Home screen as well as in
Edit Home. Holding an empty spot opens Edit Home.

- **Onto the middle of another shortcut:** a ring shows; let go to make a folder (or to add it to that folder).
- **Into a cell:** the cell lights up; let go to move it there. An empty cell takes it and its old cell stays
  empty; an occupied cell makes the others shift along, past any widget.
- **Onto Remove from Home** (over the date): takes it off Home. An app stays in All Apps.
- **Resting at the left or right edge** for a moment: a strip names the page; let go to move it there. Past the
  last page this makes a new page.

Let go without moving to get the item's menu: the app's own shortcuts (such as a new message or a contact) and
**Create folder or add to folder…**, **Move** and **Remove from Home**. Tap an app shortcut to open it, or hold
it and drag it onto Home. Apps that offer **Add to Home screen** (a contact, a chat, a web page or a widget) put
it on the first Home page after you confirm. App shortcuts need TenSeven to be the default Home app.

**From All Apps:** hold an app and drag it; All Apps closes and you drop the app on Home. Let go without moving
to get the app's actions as before.

**Folders** open over Home with their apps in a grid. Edit the name at the top, tap an app to open it, and use
**Add apps** to fill it. Hold an app to move it inside the folder, or drag it out of the folder onto Home or onto
Remove. A folder left with one app turns back into that app. Apps added to a folder leave Home.

**Widgets:** in Edit Home choose **Add**, **Widgets**. The sheet lists every widget by app with its preview and
size in cells. Tap one to put it in the first free place, or hold it and drag it where it should go. Shortcuts
never sit under a widget: one in the way moves to the next free cell. Hold a widget to move it like a shortcut.
Hold and let go (or tap it in Edit Home) to select it: handles on its four sides resize it cell by cell, within
what the widget allows. Tap elsewhere to finish. Widgets added before this release keep their order at the top
of the page, full width, with the shortcuts moved down once.

**Keyboard and trackpad:** press Menu on a shortcut, folder app or widget for its menu. **Move** puts a shortcut
in move mode: arrow keys pick a cell (or a side, for the next page), Enter drops it, Back cancels. A widget's
menu has **Wider**, **Narrower**, **Taller**, **Shorter**, **Move to Home page…** and **Remove from Home**.

## Hub and peek

Hub navigation has ten actions: Hub, Messages, Email, Unread, Search, Calls, Calendar,
Snoozed, Remind and Contacts. They occupy one horizontal row. Swipe sideways on narrower
windows to reach the remaining actions; touch targets stay usable. Notification totals may
increase a button's width. No separate row of individual notification-app icons is shown.

After granting Android notification access, Hub automatically displays notifications delivered
to TenSeven. No separate app assignment is required. Hub settings offers optional app filters
and a manual-selection mode. Android can restrict notifications or redact their content; an
app with notifications disabled or no active notification contributes no entry.

Select a row to open its action panel. Available actions come from the source notification: reply,
reply all, forward or other provider actions appear only when supported. Text actions require
Send; selecting a row alone does not read or launch it. Hub also offers local mark-read, snooze
and reminder controls. Ordinary notifications appear in All, not Messages or Email. Snoozed items
and reminders have their own shortcuts. Calendar permission and calendar selection are in
Hub settings, independently of notification access. Drag inward from the left edge of BB10
Home to open the rounded peek panel. Notification text is hidden while the device is locked.


| Hub with all ten navigation actions on one row | Rounded Hub peek |
|---|---|
| <a href="images/v1.0.0/hub-page.png"><img src="images/v1.0.0/hub-page.png" width="240" alt="Hub with all ten navigation actions on one row"></a> | <a href="images/v1.0.0/hub-peek.png"><img src="images/v1.0.0/hub-peek.png" width="240" alt="Rounded Hub peek"></a> |


| Snoozed conversation | Remind view |
|---|---|
| <a href="images/v1.0.0/hub-snoozed.png"><img src="images/v1.0.0/hub-snoozed.png" width="240" alt="Snoozed conversation"></a> | <a href="images/v1.0.0/hub-remind.png"><img src="images/v1.0.0/hub-remind.png" width="240" alt="Remind view"></a> |

## Active Frames

Active Frames belong to BB10 Home. They show the last eight apps opened, including ordinary
cards without summaries. Opening a ninth replaces the oldest card. Closing a card removes
it from TenSeven; it does not force-stop the app. An empty frame window stays empty: old
usage history, calendar events and incoming notifications do not create extra app cards.

| Card information | Setup and limitations |
|---|---|
| Recent app | No summary setup needed; opens the corresponding app/profile |
| Media, podcasts, audiobooks | Enable notification access. The player must publish a media session or supported metadata |
| FM Radio and other players | Opt in to notification-text fallback in App integrations when the player lacks session metadata; station details appear only if the app publishes them |
| Calendar | Grant Calendar access and choose calendars in Hub settings; enable live tiles |
| Mail and messaging | Enable notification access and opt in to notification excerpts in App integrations; optional Hub source filters apply |
| Notes, Tasks/Remind, Calculator companions | Install them separately and enable the integration; summaries reflect their own data |
| Word, Excel, PowerPoint | Ordinary recent-app cards. File linking was removed; no private document or automatic latest-file preview |

Live tiles enrich matching cards. They do not replace Android's app lifecycle: Back can exit
an app's activity, Home can leave it in the background, and each media app chooses whether
to continue playback and expose its session. A card labelled Recent app is expected when
no summary data is available. The launcher cannot keep another app playing or force it open.


| Media summaries inside existing app frames | No app frames, with usage-access guidance |
|---|---|
| <a href="images/v1.0.0/active-frames.png"><img src="images/v1.0.0/active-frames.png" width="240" alt="Media summaries inside existing app frames"></a> | <a href="images/v1.0.0/home-empty.png"><img src="images/v1.0.0/home-empty.png" width="240" alt="No app frames, with usage-access guidance"></a> |


| Active Frames App integrations |
|---|
| <a href="images/v1.0.0/frame-integrations.png"><img src="images/v1.0.0/frame-integrations.png" width="240" alt="Active Frames App integrations"></a> |

The integrations capture shows player sources and notification excerpts; the TenSeven-app controls continue below the visible area.

## Widgets and editing

Enable the Widgets page and optional built-in Calendar, Alarm, Battery and Now playing cards
in Launcher Settings. Add an installed app's widget through the picker and finish Android's
bind/configuration prompts. Edit widgets to move Up/Down, make Shorter/Taller or Remove.
Configuration cancellation should not leave a phantom widget. Widget IDs belong to this
installation and are not portable backup data. Edit Home has Reset, Cancel and Done controls.


| Built-in glance cards | Added clock widget | Shorter, Taller, Up, Down and Remove controls |
|---|---|---|
| <a href="images/v1.0.0/widgets-page.png"><img src="images/v1.0.0/widgets-page.png" width="240" alt="Built-in glance cards"></a> | <a href="images/v1.0.0/widgets-page-with-widget.png"><img src="images/v1.0.0/widgets-page-with-widget.png" width="240" alt="Added clock widget"></a> | <a href="images/v1.0.0/widgets-page-edit.png"><img src="images/v1.0.0/widgets-page-edit.png" width="240" alt="Shorter, Taller, Up, Down and Remove controls"></a> |


| Edit Home with Reset, Cancel and Done |
|---|
| <a href="images/v1.0.0/edit-home.png"><img src="images/v1.0.0/edit-home.png" width="240" alt="Edit Home with Reset, Cancel and Done"></a> |

## Keyboard and device profiles

Alt+Space opens Command. Type on Home to search when enabled; hold assigned letters to
launch an app. Alt+Enter opens the BB7 menu. Navigate focus with arrows/trackpad and use
Enter to select; device-specific key availability varies. Launcher Settings → Device
compatibility shows the detected profile and a foreground key probe. Profiles influence
keyboard/window policies; responsive layout also uses actual width, density and font scale.
A profile name is not proof the hardware has passed qualification. KEY2 is not in active P3 scope.


| Titan 2 profile and foreground keyboard diagnostics |
|---|
| <a href="images/v1.0.0/device-compatibility.png"><img src="images/v1.0.0/device-compatibility.png" width="240" alt="Titan 2 profile and foreground keyboard diagnostics"></a> |

## Command and app privacy

All Apps lists applications and their available permission/profile information. Space opens
an app's privacy details. Command searches apps, people, settings and actions; `assign` and
`unassign` manage letter shortcuts. Private Space/work apps remain subject to Android access.


| Command search | All Apps | Selected app privacy and actions |
|---|---|---|
| <a href="images/v1.0.0/command.png"><img src="images/v1.0.0/command.png" width="240" alt="Command search"></a> | <a href="images/v1.0.0/all-apps.png"><img src="images/v1.0.0/all-apps.png" width="240" alt="All Apps"></a> | <a href="images/v1.0.0/app-privacy-row.png"><img src="images/v1.0.0/app-privacy-row.png" width="240" alt="Selected app privacy and actions"></a> |

### Command prefixes

Type the prefix first, with nothing before it, then your text. Each one shows as a row in Command; press Enter on the row to run it. The first three are the quick
actions that came from the MinkLauncher Magic Box; the rest narrow the search and are Tenseven's own.

| Type | What it does | Example |
|---|---|---|
| `-text` | Shows a to-do row; Enter opens Android's "send to" list so you pick the app that keeps it. Tenseven keeps nothing | `-Buy milk` |
| `/text` | Shows a note row; Enter sends the text to the app you pick the same way | `/Draft the release notes` |
| `+text` | Shows an event row; Enter opens your calendar's new-event screen with that title | `+Dinner Friday at 7` |
| A web address | Shows an open-address row; Enter opens it in the browser (`https://` is added when missing) | `example.com/page`, `www.example.org` |
| `?name` | Searches apps only | `?cam` |
| `@name` or `#name` | Searches people only | `@alex` |
| `!action` | Searches actions only | `!` then the first letters of an action |
| `/settings text` | Searches Settings only | `/settings wifi` |
| `/apps text` | Apps only, the same as `?` | `/apps clock` |
| `/hub text` | Searches the Hub only | `/hub invoice` |
| `/private`, `/dual`, `/work` | Lists the apps of one profile: Private Space, Dual (cloned) apps, or the work profile | `/work mail` |
| A phone number | Shows a call row; Enter opens the dialer with the number (it does not dial for you). Its menu also offers a message and Add to contacts. Needs three digits or more | `917 555 0100` |

- A `/` that starts one of the scope words (`settings`, `apps`, `hub`, `private`, `dual`, `work`) is that scope, not a
  note. To write a note that starts with one of those words, put something else first.
- A prefix with nothing after it does nothing yet; keep typing.
- A number that starts with `+` is read as an event, so type it without the plus (or use `#` first).
- Without a prefix, Command searches everything: apps, people, Settings and actions, with the apps you open most first.
- Not included from Mink: the `*` prefix for AI. Tenseven has no network access.

## Themes, extras, lock and backup

Launcher Settings provides themes, theme-file import/export, the Home background (wallpaper or black), icon/grid choices,
extras and backup/restore. Notes, Tasks/Remind and Calc Plus keep their own local data; these
are distinct from Command's send-to-another-app note/to-do actions described above.
Optional games and Sound Profiles follow the launcher theme.

The lock layer is a visual cover, not a replacement for Android authentication. Preview it
before enabling it. Back up settings through Launcher Settings; restore does not transfer
Android permission grants, widget IDs or a live screen-capture consent session.


| Theme and wallpaper choices | Appearance and icon-pack choices |
|---|---|
| <a href="images/v1.0.0/launcher-settings-05.png"><img src="images/v1.0.0/launcher-settings-05.png" width="240" alt="Theme and wallpaper choices"></a> | <a href="images/v1.0.0/appearance.png"><img src="images/v1.0.0/appearance.png" width="240" alt="Appearance and icon-pack choices"></a> |


| Notes | Tasks and Remind | Calc Plus |
|---|---|---|
| <a href="images/v1.0.0/notes.png"><img src="images/v1.0.0/notes.png" width="240" alt="Notes"></a> | <a href="images/v1.0.0/tasks.png"><img src="images/v1.0.0/tasks.png" width="240" alt="Tasks and Remind"></a> | <a href="images/v1.0.0/calc-plus.png"><img src="images/v1.0.0/calc-plus.png" width="240" alt="Calc Plus"></a> |


| Sound Profiles | 2048 | Sudoku |
|---|---|---|
| <a href="images/v1.0.0/sound-profiles.png"><img src="images/v1.0.0/sound-profiles.png" width="240" alt="Sound Profiles"></a> | <a href="images/v1.0.0/game-2048.png"><img src="images/v1.0.0/game-2048.png" width="240" alt="2048"></a> | <a href="images/v1.0.0/game-sudoku.png"><img src="images/v1.0.0/game-sudoku.png" width="240" alt="Sudoku"></a> |


| Lock-layer controls and Device compatibility entry | Lock layer after waking the phone |
|---|---|
| <a href="images/v1.0.0/launcher-settings-bb7-10.png"><img src="images/v1.0.0/launcher-settings-bb7-10.png" width="240" alt="Lock-layer controls and Device compatibility entry"></a> | <a href="images/v1.0.0/lock-layer-on-wake.png"><img src="images/v1.0.0/lock-layer-on-wake.png" width="240" alt="Lock layer after waking the phone"></a> |

## Troubleshooting

- Missing summaries: check notification access, optional Hub source filters, Calendar selection and live-tile settings as applicable.
- A player shows Recent app: check whether it still exposes playback/session metadata after leaving it.
- No Office document text: expected; the launcher cannot inspect Word/Excel/PowerPoint private content.
- Missing Hub shortcut: scroll its single navigation row sideways.
- APK update rejected: verify the package, version code and registered signing identity; do not regenerate the release key.

## Theme files

A theme file is a small text file (JSON, under 64 KB) named like `ocean.tenseventheme.json`. It is only read as data: it
can set colours, and nothing in it is ever run. Only `format`, `version`, `name`, `mode` and `accent`
are required; the rest take the defaults of the mode.

```json
{
  "format": "tenseven-theme",
  "version": 1,
  "name": "Ocean",
  "mode": "dark",
  "accent": "#00A8DF",
  "onAccent": "#FFFFFF",
  "palette": { "background": "#001018", "card": "#0B1A22", "tile": "#122632", "line": "#1E3A48",
               "text": "#FFFFFF", "muted": "#9EB4C0", "dim": "#5B7280" }
}
```

- `mode` is `dark`, `light` or `follow-system`. Colours are `#RRGGBB`. A `wallpaper` entry in an older file is ignored; the background is chosen in Launcher Settings (Wallpaper background on: your Android wallpaper behind Home and the lock screen; off: plain black).
- Tenseven refuses a file whose text, muted or accent colour would be hard to see: text needs a contrast of 4.5 on the
  background, muted and accent 3, and `onAccent` 2.5 on the accent.
- Up to 12 imported themes are kept. They are saved with a backup. Check the preview before applying a theme.
