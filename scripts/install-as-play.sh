#!/usr/bin/env bash
# Builds a module's debug APK and installs it with adb as if it came from the Play Store
# (installer = com.android.vending), so Android Auto shows it without "Unknown sources".
#
# Usage: scripts/install-as-play.sh [module]    (default: app; e.g. spike)
# With several devices connected, pick one with ANDROID_SERIAL=<serial>.
set -euo pipefail

module="${1:-app}"
root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$root"

if [[ -z "${JAVA_HOME:-}" && -d "/c/Program Files/Android/Android Studio/jbr" ]]; then
  export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
fi

if ! adb get-state >/dev/null 2>&1; then
  echo "No device found. Connect the phone with USB debugging on, then run this again." >&2
  adb devices -l >&2
  exit 1
fi

./gradlew ":${module}:assembleDebug" --console=plain -q

apk="${module}/build/outputs/apk/debug/${module}-debug.apk"
echo "Installing ${apk} with installer com.android.vending..."
adb install -r -i com.android.vending "$apk"

package="$(grep -m1 'applicationId' "${module}/build.gradle.kts" | sed -E 's/.*"(.*)".*/\1/')"
echo "Installer recorded on the device:"
adb shell pm list packages --user current -i 2>/dev/null | grep "package:${package}" || true
