#!/usr/bin/env bash
# Builds a module's debug APK and installs it so Android Auto shows it (P6.9, ADR-4).
#
# For the app, CapiCharge Installer does the install: this script pushes the APK into the
# installer's files folder and starts it, and the installer hands it to Android's own package
# installer with the Play Store named as installer. Confirm the install on the phone. (A plain
# `adb install -i com.android.vending` isn't enough: Android Auto sees that adb started it.)
# If CapiCharge Installer isn't on the phone yet, its own Dev build is installed first, with adb.
#
# Usage: scripts/install-as-play.sh [--adb] [module]    (default module: app)
#   --adb   install with adb as before: no confirmation on the phone, but the car hides the app
#           afterwards (the DHU doesn't check, so this is fine for DHU sessions).
#   Other modules (installer, spike) are always installed with adb.
# With several devices connected, pick one with ANDROID_SERIAL=<serial>.
set -euo pipefail
# Git Bash on Windows would turn phone paths like /sdcard/... into Windows paths.
export MSYS_NO_PATHCONV=1

use_adb=false
if [[ "${1:-}" == "--adb" ]]; then
  use_adb=true
  shift
fi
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

installed() { adb shell pm list packages --user current "$1" 2>/dev/null | tr -d '\r' | grep -qx "package:$1"; }
last_update() { adb shell dumpsys package "$1" 2>/dev/null | tr -d '\r' | grep -m1 'lastUpdateTime=' | sed 's/.*lastUpdateTime=//'; }
show_record() {
  echo "Install record of $1:"
  adb shell dumpsys package "$1" 2>/dev/null | tr -d '\r' |
    grep -E 'versionName=|initiatingPackageName=|installerPackageName=' | sed 's/^ */  /' | head -3
}

./gradlew ":${module}:assembleDebug" --console=plain -q
apk="${module}/build/outputs/apk/debug/${module}-debug.apk"
package="$(grep -m1 'applicationId =' "${module}/build.gradle.kts" | sed -E 's/.*"(.*)".*/\1/')"
suffix="$(grep -m1 'applicationIdSuffix' "${module}/build.gradle.kts" | sed -E 's/.*"(.*)".*/\1/' || true)"
package="${package}${suffix}"

if [[ "$module" != "app" || "$use_adb" == true ]]; then
  echo "Installing ${apk} with adb..."
  adb install -r -i com.android.vending "$apk"
  show_record "$package"
  exit 0
fi

# The installer that does the install: the released one, or an own build.
installer=""
for candidate in be.capicharge.installer be.capicharge.installer.debug; do
  if installed "$candidate"; then installer="$candidate"; break; fi
done
if [[ -z "$installer" ]]; then
  echo "CapiCharge Installer isn't on the phone yet: installing its Dev build with adb..."
  ./gradlew :installer:assembleDebug --console=plain -q
  adb install -r installer/build/outputs/apk/debug/installer-debug.apk
  installer="be.capicharge.installer.debug"
  # Lets it install apps without the "Install unknown apps" step (the user allows it once otherwise).
  adb shell appops set "$installer" REQUEST_INSTALL_PACKAGES allow
fi

name="capicharge-dev.apk"
folder="/sdcard/Android/data/${installer}/files"
before="$(last_update "$package" || true)"
adb shell mkdir -p "$folder"
adb push "$apk" "$folder/$name" >/dev/null
adb shell am start -W -a be.capicharge.installer.INSTALL_FILE -n "${installer}/be.capicharge.installer.InstallerActivity" \
  --es file "$name" >/dev/null
echo "CapiCharge Installer ($installer) is installing ${apk}: confirm it on the phone."

for _ in $(seq 1 90); do
  sleep 2
  now="$(last_update "$package" || true)"
  if [[ -n "$now" && "$now" != "$before" ]]; then
    show_record "$package"
    exit 0
  fi
done
echo "Not installed within 3 minutes. Look at the phone: was the install confirmed?" >&2
exit 1
