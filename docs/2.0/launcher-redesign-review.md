# TenSeven Deliverable 1 launcher review

The redesign uses the approved compact Home on Titan 2 and targets Zinwa Q27 and Titan 2 Elite. The existing Android app ID is retained. The launcher uses installed Android apps, including the default dialer. Phone and Calendar integration and the Calendar widget are part of Deliverable 2.

| Design IDs | Implementation and review evidence |
| --- | --- |
| NAV-01–05 | Open the scrolling All Apps grid by swipe or chevron, navigate Home pages, swipe into Peek and Hub, type to enter full-screen Search, and launch Settings via the TenSeven icon. Verify the originating page and keyboard focus after Back. |
| SET-01–04 | Exercise the Home-role chooser, Home preview and widget picker, existing Android permission actions, and Review links. The setup test checks all four stages and recreation on the Permissions stage. |
| FOL-01–05 | Create a folder by dragging a shortcut onto another shortcut or using the shortcut menu. Add multiple entries from the filtered picker, rename, reorder and remove. The folder logic and backup tests cover ordered membership, legacy migration and restore. |
| WEA-01–03 | Confirm that choosing a city does not request location access. Verify the explicit approximate-location permission flow, city fallback, and Open-Meteo attribution. |
| WID-01 | Add an installed provider to each Home page, cancel a bind, then configure, resize, move across pages and remove. Confirm widgets and page assignments on restart. Android widget IDs remain device-local. |
| HUB-01–02 | Verify the envelope in its connected, waiting, and unavailable states. Exercise the existing Hub search, Compose and filters. |
| LCK-01–05, SND-01 | Retest the retained lock cover and Android authentication with notification previews off and on. Check collapse, secure Camera, lock preview, ringer modes and Do Not Disturb access. |
| CALL-01 | Verify the green Phone button opens the Android default dialer and End call is disabled. Ringing and active call actions are part of Deliverable 2. |
| VIS-01–02 | Compare the default appearance with Android colors, a custom theme, different wallpapers and an icon pack. Verify compact layout and focus on the three target devices individually. |

Hardware results and GitHub CI are recorded in the PR. The required acceptance threshold is 80% line coverage on new executable lines.
