**Per-app settings**

- Tap an app in the Apps tab to give it its own wait, unlock time, growing wait, re-lock on leave, typing sentence and PIN prompt.
- An app's own values win over the global ones. Each setting shows whether it is "own" or "global", what the global value would be, and a Reset back to global.
- Strict mode also covers per-app settings: changes that make an app easier to open are locked.
- The growing wait now counts each app's opens on its own, so a rarely used app is not punished for another one.

**Stats**

- New "By app today" section on Today: turned back and opened, for each app.
- Per-app numbers also show on each app's settings page.

**Saving**

- Settings, stats and unlocks are now written to storage immediately and synchronously on every change. Closing or killing the app cannot lose them.
