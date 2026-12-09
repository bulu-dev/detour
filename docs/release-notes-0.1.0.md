First version of Detour.

**Pause before guarded apps**
- Detour screen with a reminder sentence, a breathing wait, a reason and a hand-typed sentence (pasting is rejected), optional PIN
- Unlock for 2, 5, 10 or 15 minutes. Leaving the app for more than 45 seconds locks it again
- The wait grows with every open of the day, and from the 5th open the sentence gets longer
- "Not now" is the main button and the number on the home screen

**Focus filters (work even while an app is unlocked)**
- YouTube: Shorts player blocked, Shorts rows in feeds covered, Shorts tab hidden
- Instagram: Reels tab and full-screen reels blocked, Reels button hidden, Explore grid covered (search still works). Optional: allow reels sent in chats. Experimental: reels in the home feed
- All switchable under Filters. Detection names can be edited under Tune detection

**More**
- Strict mode: loosening settings needs a typed sentence and 15 seconds
- Screen inspector: capture button in YouTube/Instagram to fix detection after app updates
- Stats for today and the last 7 days, soft dark mode, update check

Detection is a first guess without a test phone: if a filter misses something, use the screen inspector and share the capture.

**Setup:** after installing, turn on Detour under Accessibility → Installed apps. If the switch is greyed out, go to App info → ⋮ → Allow restricted settings first.
