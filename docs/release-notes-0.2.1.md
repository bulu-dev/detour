## Detour 0.2.1 – Xiaomi / HyperOS

- **The Detour screen now opens reliably on Xiaomi, Redmi and POCO.** These phones silently drop the first start from the background. Detour now tries a second time after 0.6 s, before it falls back to the full-screen cover.
- **New Xiaomi setup steps** (setup screen and Settings → Diagnostics):
  - "Display pop-up windows while running in the background", with a live check;
  - Autostart, with a live check;
  - a tip to lock Detour in Recents.
- If the second start lands on the open Detour screen, your typed text stays.
- The log now records the Xiaomi permission state, so problems are easier to find.
