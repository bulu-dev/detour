# Detour

Detour is an Android app that puts a pause between you and the apps that eat your time. Nothing gets deleted and nothing is locked away forever: you can still answer a message, but you have to choose it on purpose.

- **A pause before guarded apps.** Opening Instagram, YouTube, TikTok or any app you choose shows the Detour screen first. It has a reminder sentence, a breathing wait and a short sentence you type by hand. The sentence depends on why you open the app. Pasting is rejected, and a PIN is optional. The app then stays open for 2–15 minutes.
- **"Not now" is the big button.** Turning back counts as a win and is the number on the home screen.
- **Focus filters inside apps.** These work even while an app is unlocked:
  - YouTube: the Shorts player is blocked (bounces back), Shorts rows in the feeds are covered and the Shorts tab is hidden.
  - Instagram: the Reels tab and full-screen reels are blocked, and the Reels button is hidden. The Explore grid is covered, but the search box still works. An experimental rule covers reels in the home feed. An option lets reels play that someone sent you in a chat.
- **It gets harder the more you use it.** Each open adds 5 seconds of waiting, and from the 5th open of the day the sentence gets longer.
- **Strict mode.** Loosening settings (turning filters off, waiting less, removing guarded apps) requires typing a sentence and waiting 15 seconds.
- **Screen inspector.** A small capture button in YouTube/Instagram saves what the screen contains (view ids, labels, positions). When an app update breaks a filter, the names can be fixed under *Filters → Tune detection* without a new build.

Everything stays on the phone. The only network request is the update check you start yourself.

## Install

1. Download `detour-<version>.apk` from the [releases](https://github.com/bulu-dev/detour/releases) and open it.
2. Open Detour and tap **Accessibility settings**, then **Installed apps → Detour → on**.
3. If the switch is greyed out, Android blocks accessibility for apps installed from a file (Android 13+). Go to **App info → ⋮ (top right) → Allow restricted settings**, then go back to step 2.
4. Choose guarded apps in the **Apps** tab. Instagram, YouTube and TikTok are preselected if installed.

## How it works

Detour is an `AccessibilityService`:

- `TYPE_WINDOW_STATE_CHANGED` tells which app comes to the front. Guarded apps that are not unlocked get the gate (`GateActivity`).
- For YouTube and Instagram, the visible view tree is flattened (`DetourService.flatten`) and checked by a pure rule engine (`core/Engine.kt`). The engine either returns *block* (press back; if that repeats, tap the Home tab, then go to the launcher) or a list of rectangles to cover.
- Covers are `TYPE_ACCESSIBILITY_OVERLAY` windows placed exactly over those rectangles. Taps on a cover do nothing. Swipes are replayed underneath with `dispatchGesture`, so the feed still scrolls.

### Detection is a best guess

The view ids and labels in `core/Model.kt` (`Signals`) come from public knowledge of the apps (for example `reel_recycler`, `reel_progress_bar`, `clips_tab`, `action_bar_search_edit_text`), not from measuring a specific app version. Instagram and YouTube change these names often. When a filter misses:

1. Turn on **Filters → Screen inspector → Show capture button**.
2. Open the screen that should be hidden and tap the round button.
3. Open the capture under *Filters* and look for the view id or label. Add it under **Tune detection**, or share the capture so the defaults can be updated.

## Build

Requirements: JDK 17 and the Android SDK (compileSdk 37).

```bash
./gradlew :app:testDebugUnitTest            # rule engine, typing gate, unlock timing, config
./gradlew :app:testDebugUnitTest -Pshots=true --tests '*ShotsTest*'   # design screenshots -> shots/
./gradlew :app:assembleRelease              # signed if ~/.android-keys/detour.properties exists
./release.sh                                # tests, build, push, GitHub release with APK
```

## Assets

No images are bundled. The launcher icon and the in-app mark (a road bending around a blocked dot) are vector paths in `res/drawable/ic_launcher_*.xml` and `ui/TodayScreen.kt` (`LogoMark`). The covers and the toast are drawn with Canvas in `service/Covers.kt`. To change the icon, edit the path data. The 24×24 viewport is shared by the launcher icon and `LogoMark`.

## License

MIT
