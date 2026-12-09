#!/usr/bin/env bash
# Builds the signed release APK, pushes main and publishes a GitHub release with the APK.
# Usage: ./release.sh            (version taken from app/build.gradle.kts, notes from docs/release-notes-<v>.md)
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-C:/Users/User/Tools/jdk/jdk-17.0.21.0.2+1}"
VER=$(grep -oP 'versionName = "\K[^"]+' app/build.gradle.kts)
# The tag must point at the code in the APK: commit everything first. if [ -n "$(git status --porcelain)" ]; then echo "Uncommitted changes - commit first." >&2; exit 1; fi
./gradlew :app:testDebugUnitTest :app:assembleRelease -q
APK="detour-$VER.apk"
cp app/build/outputs/apk/release/app-release.apk "$APK"
if ! git remote get-url origin >/dev/null 2>&1; then
  gh repo create bulu-dev/detour --public --source . --remote origin \
    --description "Android app that puts a pause in front of distracting apps and hides YouTube Shorts, Instagram Reels and Explore."
fi
git push -u origin HEAD:main
gh release create "v$VER" "$APK" --title "Detour $VER" --notes-file "docs/release-notes-$VER.md"
rm -f "$APK"
