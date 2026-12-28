#!/usr/bin/env bash
# Runs on the KVM emulator started by reactivecircus/android-emulator-runner.
# Installs the built APK, then runs the on-device Compose journey.
set +e
APK=$(ls apk/lasttime-*.apk | head -1)
echo "APK=$APK"
ls -l "$APK"
adb install -r "$APK"
echo "adb install rc=$?"
gradle connectedDebugAndroidTest --no-daemon --console=plain 2>&1 | tee /tmp/ui.log
rc=${PIPESTATUS[0]}
if [ "$rc" -ne 0 ]; then
  echo "=== failure excerpt ==="
  grep -E "FAILED|Assertion|Exception|Error|expected|Could not|tests completed" /tmp/ui.log | tail -30
  echo "=== xml failures ==="
  for f in app/build/outputs/androidTest-results/connected/debug/*.xml; do
    echo "### $f"
    sed -n '/<failure/,/<\/failure>/p' "$f" | head -80
  done
  echo "=== last 120 lines ==="
  tail -120 /tmp/ui.log
fi
exit "$rc"
