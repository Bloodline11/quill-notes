#!/usr/bin/env bash
# On-device QA on the emulator started by android-emulator-runner.
#  1. instrumented UI suite (com.shadow.quill.qa) with animations off
#  2. kill-and-relaunch: type, background, kill -9 the process, relaunch in a new process
#  3. a few real screenshots of the running app
set -uo pipefail
API="$1"
PKG=com.shadow.quill
RUNNER=com.shadow.quill.test/androidx.test.runner.AndroidJUnitRunner
OUT="qa/out/api-$API"
mkdir -p "$OUT/screenshots"
FAILED=0
SUMMARY="$OUT/summary.txt"
: > "$SUMMARY"
say() { echo "[$API] $*" | tee -a "$SUMMARY"; }
sh_() { adb shell "$@" 2>/dev/null | tr -d '\r'; }

adb wait-for-device
until [ "$(sh_ getprop sys.boot_completed)" = "1" ]; do sleep 2; done
sh_ settings put global window_animation_scale 0
sh_ settings put global transition_animation_scale 0
sh_ settings put global animator_duration_scale 0
sh_ settings put system screen_off_timeout 1800000
sh_ input keyevent KEYCODE_WAKEUP
sh_ wm dismiss-keyguard
adb install -r -g app/build/outputs/apk/debug/app-debug.apk | tail -1
adb install -r -g app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk | tail -1

run_instr() { # label, extra args...
  local label="$1"; shift
  timeout 1500 adb shell am instrument -w -r "$@" $RUNNER 2>&1 | tr -d '\r' > "$OUT/$label.txt"
  grep -E "^[0-9]+\) |Error:|Exception|expected:|AssertionError|Timed out|ComposeTimeout" "$OUT/$label.txt" | head -30 | cut -c1-260
  grep -E "^OK \(|^FAILURES|^Tests run|INSTRUMENTATION_FAILED|Process crashed" "$OUT/$label.txt" | tee -a "$SUMMARY"
  grep -q "^OK (" "$OUT/$label.txt"
}

if run_instr instrumented -e package com.shadow.quill.qa; then say "PASS  instrumented UI suite"
else
  cp "$OUT/instrumented.txt" "$OUT/instrumented-attempt1.txt"
  say "RETRY instrumented suite (see instrumented-attempt1.txt)"
  if run_instr instrumented -e package com.shadow.quill.qa; then say "PASS  instrumented UI suite (on retry)"; else say "FAIL  instrumented UI suite"; FAILED=1; fi
fi

# kill and relaunch
run_instr e2e-seed -e class com.shadow.quill.e2e.E2eSeed && say "PASS  e2e seed" || { say "FAIL  e2e seed"; FAILED=1; }
sh_ am kill $PKG
sh_ am force-stop $PKG
PID=$(sh_ pidof $PKG); [ -n "$PID" ] && sh_ kill -9 $PID
sleep 2
say "INFO  process after kill: '$(sh_ pidof $PKG)'"
run_instr e2e-verify -e class com.shadow.quill.e2e.E2eVerify && say "PASS  text survives kill and relaunch" || { say "FAIL  text survives kill and relaunch"; FAILED=1; }

# real device screenshots of the running app
sh_ am start -n $PKG/.ui.MainActivity >/dev/null; sleep 4
adb exec-out screencap -p > "$OUT/screenshots/home.png"
adb logcat -d -s AndroidRuntime:E > "$OUT/crashes.txt" 2>/dev/null || true
if grep -q "FATAL EXCEPTION" "$OUT/crashes.txt"; then say "INFO  crash lines present in logcat (see crashes.txt)"; fi
[ "$FAILED" = 0 ] && say "ALL PASS" || say "SOME FAILED"
exit $FAILED
