# TenSeven Deliverable 1 launcher review

The redesign uses the approved compact Home on Titan 2 and targets Zinwa Q27 and Titan 2 Elite. The existing Android app ID is retained. The launcher uses installed Android apps, including the default dialer. Phone and Calendar integration and the Calendar widget are part of Deliverable 2.

| Design IDs | Implementation and review evidence |
| --- | --- |
| NAV-01–05 | Swipe up or use the chevron to open All Apps. Press a printable key on Home or in All Apps to open full-screen Search with that character. Back restores the originating page and keyboard focus. The TenSeven icon opens Launcher Settings. |
| SET-01–04 | First-run setup covers the Home role, Home preview, icon size, weather, widgets, permissions and Review. Each permission explains the feature it enables. Request overlay access from Lock screen settings when enabling the lock cover. Review shows current status and links to Hub & Peek, Lock screen and Optional apps. Those links return to Review. |
| FOL-01–05 | Create a folder by dragging a shortcut onto another shortcut or using the shortcut menu. Add multiple entries from the filtered picker, rename, reorder and remove. The folder logic and backup tests cover ordered membership, legacy migration and restore. |
| WEA-01–03 | Confirm that choosing a city does not request location access. Verify the explicit approximate-location permission flow, city fallback, and Open-Meteo attribution. |
| WID-01 | Swipe left from Home to reach a second page for widgets and shortcuts on a fresh install or after upgrading a one-page layout. Add an installed provider to each Home page, cancel a bind, then configure, resize, move across pages and remove. Confirm widgets and page assignments on restart. Android widget IDs remain device-local. |
| HUB-01–02 | Verify the envelope in its connected, waiting, and unavailable states. Exercise the existing Hub search, Compose and filters. |
| LCK-01–05, SND-01 | Retest the retained lock cover and Android authentication with notification previews off and on. Check collapse, secure Camera, lock preview, ringer modes and Do Not Disturb access. |
| CALL-01 | Verify the green Phone button opens the Android default dialer and End call is disabled. Ringing and active call actions are part of Deliverable 2. |
| VIS-01–02 | Compare the default appearance with Android colors, a custom theme, different wallpapers and an icon pack. Compare Small, Medium and Large icons in Home and All Apps. Verify the compact layout, focus and icon sizes on each of the three target devices. |

Hardware results and GitHub CI are recorded in the PR. The required acceptance threshold is 80% line coverage on new executable lines.

## Deliverable 2

| Design IDs | Implementation and review evidence |
| --- | --- |
| CALL-01–03 | Without TenSeven Phone as the default Phone app, green Phone opens the default dialer and End call is dimmed and skipped by focus. With it, ringing shows Answer and a red Decline; an active call shows Return to call and a red End call. The launcher reads the call from TenSeven Phone's call-state provider, guarded by a signature permission, and refreshes when Phone reports a change or Home resumes. |
| WID-02 | Calendar supplies the **Calendar month** app widget (listed first in the widget picker, with the other TenSeven widgets) with the month view's busy rings (`D5CalendarBusy`). A day tap opens that day's agenda; the month title opens Calendar. It follows Calendar's selected calendars and week start and refreshes every 30 minutes, on time, time zone or language changes, and when Calendar closes. Its receiver accepts broadcasts only from the system (`BIND_APPWIDGET`). |
| APP-02 | Launcher Settings → Optional apps shows whether Phone and Calendar are installed, opens them, and links to Android's default-apps screen for the Phone role. |
| Home | A Home page without widgets places its shortcuts above the bottom bar. |
| FOL-01–05 | Dropping a shortcut on another now creates or opens the folder: the drop target is measured where the finger is, not where the row was before it moved, and a first-run layout write no longer overwrites a folder just made. In Edit Home a hint names the two ways to group, a tap opens the shortcut menu, and the menu's **Create folder or add to folder…** opens **Put in a folder with…**. |
| VIS-02 | Phone, Calendar and the Deliverable 3 apps follow Launcher Settings: dark or light, the accent (Sable Blue by default) and the text size (Default is 1.15 times Android's font size). The launcher shares these through a read-only provider guarded by a signature permission; each app reapplies them when it returns to the screen. |

## Deliverable 3

| Design IDs | Implementation and review evidence |
| --- | --- |
| APP-03 | Four more companion APKs: **TenSeven Notes** (notes, checklists, Tasks view, share, import and export), **TenSeven Tasks** (tasks, due dates and reminders; Notes hands a checklist item to it with R), **TenSeven Media** (songs, albums, playlists, online radio, podcasts, FM where the phone has it, and the Favourites list the launcher's Favourites tile opens) and **TenSeven Compass** (heading, 16-point direction and accuracy, with Space or Enter to hold the reading; no permissions). Each installs separately, follows the launcher appearance (VIS-02) and is listed under Launcher Settings → Optional apps. |
| Signing | Release builds of every companion use the launcher's keystore (`keystore.properties` or the `TENSEVEN_*` variables), so the signature-permission contracts hold. Package IDs are listed in [BUILD.md](../BUILD.md#companion-apps). |
