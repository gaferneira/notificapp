#!/usr/bin/env bash
# Runs the cross-app E2E checks (app/src/androidTest/.../e2e) against one device or emulator.
#
# Usage: ANDROID_SERIAL=emulator-5554 scripts/qa-e2e.sh [TestClassName]
#
# Installs the debug app, its test APK and the QA fixture with `installDebug` (keeps existing app
# data) and runs the tests with `am instrument`. It deliberately avoids `connectedAndroidTest`,
# which uninstalls the app afterwards. Tests only create and delete rules named "QA E2E ...", and
# also delete the QA-marker notifications the fixture posted (with their rule history and extracted data).
set -euo pipefail

if [ -z "${ANDROID_SERIAL:-}" ]; then
  echo "Set ANDROID_SERIAL to the target device (see 'adb devices'). Use an emulator, not a personal phone." >&2
  exit 1
fi

cd "$(dirname "$0")/.."

./gradlew :app:installDebug :app:installDebugAndroidTest :qa-fixture:installDebug

filter=(-e package dev.gaferneira.notificapp.e2e)
if [ $# -gt 0 ]; then
  filter=(-e class "dev.gaferneira.notificapp.e2e.$1")
fi

output=$(adb -s "$ANDROID_SERIAL" shell am instrument -w "${filter[@]}" \
  dev.gaferneira.notificapp.test/androidx.test.runner.AndroidJUnitRunner)
echo "$output"

if ! grep -q "^OK (" <<<"$output"; then
  echo >&2
  echo "E2E failed. Failure screenshots and UI dumps:" >&2
  echo "  adb -s $ANDROID_SERIAL pull /sdcard/Android/data/dev.gaferneira.notificapp/files/e2e-failures" >&2
  exit 1
fi
