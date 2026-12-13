#!/bin/bash
# The six tests for the manifest-signature patch, run against real APKs on a real emulator.
#
# Builds used (VERSION_CODE matters, see the report):
#   appa-debug-200.apk    debug, versionCode 200  -> tests 1,2,3,5,6 use it
#   appa-release-200.apk  release, versionCode 200 -> test 6
#   appa-debug-1.apk      debug, versionCode 1    -> test 4 (must be older than the published 105)
set -u

PKG_D=com.medmaster.app.debug
PKG_R=com.medmaster.app
OUT=/tmp/results
CI="$(cd "$(dirname "$0")" && pwd)"
RES="$OUT/results.txt"
mkdir -p "$OUT"
: > "$RES"

say() { echo "$*" | tee -a "$RES"; }
pass() { say "PASS $*"; }
fail() { say "FAIL $*"; FAILED=1; }
FAILED=0

set_mode() { echo "$1" > "$CI/mode"; }
req_count() { [ -f "$CI/requests.log" ] && wc -l < "$CI/requests.log" || echo 0; }
log_of() { adb logcat -d -s MYE_CONTENT:V MYE_APK:V "$@" | sed -e 's/^.*MYE_/MYE_/'; }

plant_debug_prefs() {  # url sigurl fail_rename
  local url="$1" sig="$2" fr="${3:-false}"
  cat > /tmp/mye_test.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="manifest_url">$url</string>
    <string name="manifest_sig_url">$sig</string>
    <boolean name="fail_rename" value="$fr" />
</map>
XML
  adb shell run-as "$PKG_D" mkdir -p shared_prefs
  adb shell run-as "$PKG_D" sh -c "cat > shared_prefs/mye_test.xml" < /tmp/mye_test.xml
  say "  planted prefs: $(adb shell run-as "$PKG_D" cat shared_prefs/mye_test.xml | tr -d '\r' | tr '\n' ' ')"
}

launch() {  # pkg
  adb shell am force-stop "$1"
  adb shell am start -n "$1/com.medmaster.app.MainActivity" >/dev/null 2>&1
}

wait_for() {  # pattern seconds
  local pat="$1" secs="${2:-90}" i=0
  while [ "$i" -lt "$secs" ]; do
    if adb logcat -d | grep -q "$pat"; then return 0; fi
    sleep 3; i=$((i+3))
  done
  return 1
}

content_hash() { adb shell run-as "$PKG_D" sh -c 'md5sum files/content/www/index.html 2>/dev/null || echo none' | tr -d '\r'; }

echo "== devices =="; adb devices

# ---------------------------------------------------------------- test 1: valid manifest
set_mode live
adb logcat -c
adb install -r /tmp/out/appa-debug-200.apk >/dev/null
adb shell pm clear "$PKG_D" >/dev/null 2>&1 || true
plant_debug_prefs "http://127.0.0.1:8099/version.json" "http://127.0.0.1:8099/version.json.rsa.sig" false
launch "$PKG_D"
if wait_for "content updated to" 240; then
  pass "1 valid manifest accepted and content replaced: $(log_of | grep 'content updated to' | tail -1)"
else
  fail "1 content was not updated within 240s"
fi
H1=$(content_hash); say "  files/content/www/index.html after test 1: $H1"
log_of > "$OUT/t1.log"
grep -q "manifest signature ok over" "$OUT/t1.log" && pass "1 signature verified over the served bytes: $(grep 'manifest signature ok over' "$OUT/t1.log" | tail -1)" || fail "1 no signature-ok line"

# ---------------------------------------------------------------- test 2: one byte changed
set_mode flipped
adb logcat -c
adb shell am force-stop "$PKG_D"
adb shell run-as "$PKG_D" sh -c "sed -i 's/name=\"content_stamp\"/name=\"content_stamp_used\"/' shared_prefs/mye.xml" 2>/dev/null
launch "$PKG_D"
wait_for "content update refused" 90 || true
H2=$(content_hash)
log_of > "$OUT/t2.log"
if grep -q "manifest signature does not verify" "$OUT/t2.log"; then pass "2 changed manifest refused: $(grep 'does not verify' "$OUT/t2.log" | tail -1)"; else fail "2 changed manifest was not refused"; fi
[ "$H1" = "$H2" ] && pass "2 previous content untouched: $H2" || fail "2 content changed after a refusal ($H1 -> $H2)"

# ---------------------------------------------------------------- test 3: signature missing
set_mode nosig
adb logcat -c
adb shell am force-stop "$PKG_D"
adb shell run-as "$PKG_D" sh -c "sed -i 's/name=\"content_stamp_used\"/name=\"content_stamp_x\"/' shared_prefs/mye.xml" 2>/dev/null
launch "$PKG_D"
wait_for "content update refused" 90 || true
H3=$(content_hash)
log_of > "$OUT/t3.log"
if grep -qE "manifest signature (unavailable|missing)" "$OUT/t3.log"; then pass "3 unsigned manifest refused: $(grep -E 'signature (unavailable|missing)' "$OUT/t3.log" | tail -1)"; else fail "3 unsigned manifest was not refused"; fi
[ "$H2" = "$H3" ] && pass "3 previous content untouched: $H3" || fail "3 content changed after a refusal ($H2 -> $H3)"

# ---------------------------------------------------------------- test 5: rename fails, old content stays
set_mode live
adb logcat -c
adb shell am force-stop "$PKG_D"
adb shell run-as "$PKG_D" sh -c "sed -i 's/name=\"content_stamp_x\"/name=\"content_stamp_y\"/' shared_prefs/mye.xml" 2>/dev/null
plant_debug_prefs "http://127.0.0.1:8099/version.json" "http://127.0.0.1:8099/version.json.rsa.sig" true
launch "$PKG_D"
wait_for "cannot move the new content into place" 240 || true
H5=$(content_hash)
log_of > "$OUT/t5.log"
if grep -q "rolled back" "$OUT/t5.log"; then pass "5 failed swap rolled back: $(grep 'rolled back' "$OUT/t5.log" | tail -1)"; else fail "5 no rollback line"; fi
[ "$H3" = "$H5" ] && pass "5 previous content still served after the failed swap: $H5" || fail "5 content changed despite the failed swap ($H3 -> $H5)"

# ---------------------------------------------------------------- test 4: the APK download passes
adb logcat -c
adb uninstall "$PKG_D" >/dev/null 2>&1 || true
adb install -r /tmp/out/appa-debug-1.apk >/dev/null
launch "$PKG_D"
# the download is 78 MB; poll the file itself rather than a log line that only appears on failure
i=0
while [ "$i" -lt 300 ]; do
  if adb shell run-as "$PKG_D" test -f cache/apk/update.apk 2>/dev/null; then break; fi
  sleep 5; i=$((i+5))
done
adb logcat -d -s MYE_APK:V | sed -e 's/^.*MYE_/MYE_/' > "$OUT/t4.log"
APK_LS=$(adb shell run-as "$PKG_D" sh -c 'ls -l cache/apk/update.apk 2>/dev/null || echo none' | tr -d '\r')
say "  downloaded apk on device: $APK_LS"
echo "$APK_LS" | grep -q "78036746" && pass "4 published APK downloaded and matched the signed size" || fail "4 APK download did not complete ($APK_LS)"
grep -q "update refused" "$OUT/t4.log" && fail "4 the APK path refused: $(grep 'update refused' "$OUT/t4.log" | tail -1)" || pass "4 no refusal on the APK path"

# ---------------------------------------------------------------- test 6: release build ignores the hooks
BEFORE=$(req_count)
adb uninstall "$PKG_R" >/dev/null 2>&1 || true
adb install -r /tmp/out/appa-release-200.apk >/dev/null
adb root >/dev/null 2>&1; sleep 3
adb shell am start -n "$PKG_R/com.medmaster.app.MainActivity" >/dev/null 2>&1; sleep 8
adb shell am force-stop "$PKG_R"
cat > /tmp/mye_test_rel.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="manifest_url">http://127.0.0.1:8099/version.json</string>
    <string name="manifest_sig_url">http://127.0.0.1:8099/version.json.rsa.sig</string>
    <boolean name="fail_rename" value="true" />
</map>
XML
adb push /tmp/mye_test_rel.xml /data/local/tmp/mye_test_rel.xml >/dev/null
UID_APP=$(adb shell stat -c %u /data/data/$PKG_R | tr -d '\r')
adb shell "mkdir -p /data/data/$PKG_R/shared_prefs"
adb shell "cp /data/local/tmp/mye_test_rel.xml /data/data/$PKG_R/shared_prefs/mye_test.xml"
adb shell "chown $UID_APP:$UID_APP /data/data/$PKG_R/shared_prefs/mye_test.xml; chmod 660 /data/data/$PKG_R/shared_prefs/mye_test.xml"
adb shell "restorecon -R /data/data/$PKG_R/shared_prefs" >/dev/null 2>&1 || true
say "  release prefs planted: $(adb shell cat /data/data/$PKG_R/shared_prefs/mye_test.xml | tr -d '\r' | tr '\n' ' ')"
adb logcat -c
launch "$PKG_R"
wait_for "manifest signature ok over" 120 || true
sleep 10
adb logcat -d -s MYE_CONTENT:V | sed -e 's/^.*MYE_/MYE_/' > "$OUT/t6.log"
AFTER=$(req_count)
say "  local server requests during test 6: $((AFTER-BEFORE)) (before=$BEFORE after=$AFTER)"
[ "$BEFORE" = "$AFTER" ] && pass "6 release build made zero requests to the planted URL" || fail "6 release build called the planted URL ($((AFTER-BEFORE)) requests)"
grep -q "manifest signature ok over" "$OUT/t6.log" && pass "6 release build verified the real manifest: $(grep 'manifest signature ok over' "$OUT/t6.log" | tail -1)" || fail "6 release build did not verify the real manifest"

echo
say "==== results ===="
cat "$RES"
[ "$FAILED" = "0" ] && say "ALL SIX PASSED" || say "SOME TESTS FAILED"
exit "$FAILED"
