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
