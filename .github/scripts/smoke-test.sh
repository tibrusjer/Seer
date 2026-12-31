#!/usr/bin/env bash
# Installs the release build on the running emulator and checks that it stays open.
# R8 changes the release build in ways that unit tests and the debug build don't show.
set -euo pipefail

app=com.limadd.seerr
unsigned=app/build/outputs/apk/release/app-release-unsigned.apk
build_tools=$(find "$ANDROID_HOME/build-tools" -mindepth 1 -maxdepth 1 | sort -V | tail -1)

# Only for this test. Published releases are signed with another key, which isn't available here.
keytool -genkeypair -keystore smoke.jks -storepass smoketest -alias smoke \
  -keyalg RSA -validity 1 -dname "CN=Smoke test"
"$build_tools/apksigner" sign --ks smoke.jks --ks-pass pass:smoketest --out smoke.apk "$unsigned"

adb install smoke.apk
adb shell pm grant "$app" android.permission.POST_NOTIFICATIONS
adb logcat -b crash -c
adb shell am start -W -n "$app/.MainActivity"
sleep 15

crashes=$(adb logcat -d -b crash)
if grep -q "$app" <<<"$crashes" || ! adb shell pidof "$app"; then
  echo "The release build doesn't stay open:"
  echo "$crashes"
  exit 1
fi
echo "The release build starts."
