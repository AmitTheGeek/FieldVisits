#!/bin/sh
set -eu
cd "$(dirname "$0")"
adb_bin=adb
if ! command -v adb >/dev/null; then
  adb_bin="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}/platform-tools/adb"
fi
"$adb_bin" get-state
./gradlew :app:installDebug
"$adb_bin" shell am start -n dev.fieldvisits/.MainActivity
