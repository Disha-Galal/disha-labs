#!/usr/bin/env bash
# DISHA LABS - فحص مشروع Disha Media Player داخل أوبونتو
set -euo pipefail
cd "$(dirname "$0")/.."
blocked='android\.permission\.(INTERNET|ACCESS_NETWORK_STATE|MANAGE_EXTERNAL_STORAGE|WRITE_[A-Z_]+)'
check() {
  test -s "$1"
  if grep -E "$blocked" "$1"; then
    echo "خطأ: صلاحية محظورة في $1" >&2
    exit 1
  fi
}
grep -v 'tools:node="remove"' app/src/main/AndroidManifest.xml | grep -E "$blocked" && exit 1
grep -q 'android.permission.READ_MEDIA_AUDIO' app/src/main/AndroidManifest.xml
grep -q 'android.permission.READ_MEDIA_VIDEO' app/src/main/AndroidManifest.xml
if grep -rn 'setTrackTypeDisabled(C.TRACK_TYPE_VIDEO' app/src/main/java/; then
  echo "خطأ: ما زال مسار الفيديو معطلاً صراحةً" >&2
  exit 1
fi
test -s app/src/main/AndroidManifest.xml
if [[ ${1:-} != --audit-only ]]; then
  ./gradlew clean testDebugUnitTest lintDebug assembleDebug --no-daemon
fi
grep -E 'tests="[1-9][0-9]*"' core/build/test-results/test/TEST-*.xml
check app/build/intermediates/merged_manifests/debug/processDebugManifest/AndroidManifest.xml
tools="${ANDROID_HOME:?}/build-tools/35.0.0"
apk="${2:-app/build/outputs/apk/debug/app-debug.apk}"
"$tools/apksigner" verify --verbose "$apk"
"$tools/aapt2" dump permissions "$apk" | tee app/build/permissions.txt
check app/build/permissions.txt
grep -q 'android.permission.READ_MEDIA_VIDEO' app/build/permissions.txt
./gradlew -q :app:dependencies --configuration debugRuntimeClasspath >app/build/runtime.txt
if grep -Ei 'FAILED|firebase|play-services-ads|analytics|appsflyer|adjust-android|facebook-android|admob|crashlytics|mixpanel' app/build/runtime.txt; then
  echo "راجع اعتماديات التشغيل" >&2
  exit 1
fi
sha256sum "$apk"
stat -c '%s' "$apk"
