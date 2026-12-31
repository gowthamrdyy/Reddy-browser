#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" src/org/reddybrowser/mobile/Motion.java src/org/reddybrowser/mobile/Navigation.java src/org/reddybrowser/mobile/Session.java src/org/reddybrowser/mobile/PreviewPolicy.java src/org/reddybrowser/mobile/SleepPolicy.java src/org/reddybrowser/mobile/DownloadPolicy.java src/org/reddybrowser/mobile/LibraryData.java src/org/reddybrowser/mobile/Profile.java src/org/reddybrowser/mobile/Protection.java src/org/reddybrowser/mobile/SiteFilters.java src/org/reddybrowser/mobile/SiteRoute.java src/org/reddybrowser/mobile/PrivateStore.java src/org/reddybrowser/mobile/StudyData.java src/org/reddybrowser/mobile/ProfileArchive.java src/org/reddybrowser/mobile/ReleaseVersion.java test/*.java
java -cp "$out" NavigationTest
java -ea -cp "$out" MotionTest
java -ea -cp "$out" SessionTest
java -ea -cp "$out" ProfileRouteTest
java -ea -cp "$out" StudyTest
java -ea -cp "$out" ArchiveTest
java -ea -cp "$out" DownloadTest
java -ea -cp "$out" LibraryTest
java -ea -cp "$out" ProtectionTest
java -ea -cp "$out" SiteRouteTest
java -ea -cp "$out" PreviewTest
java -ea -cp "$out" SleepTest
if [[ -f lab/PilotTest.java ]]; then
    javac -encoding UTF-8 -d "$out" lab/Pilot.java lab/PilotTest.java
    java -ea -cp "$out" org.reddybrowser.mobile.PilotTest
fi
