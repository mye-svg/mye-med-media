#!/bin/bash
# Two device tests only: the wrong-signature refusal (t2) and the APK download (t4).
# Every adb call is wrapped in a timeout: last run wedged inside an adb call and lost 47 minutes.
set -u

PKG_D=com.medmaster.app.debug
OUT=/tmp/results
CI="$(cd "$(dirname "$0")" && pwd)"
RES="$OUT/results2.txt"
mkdir -p "$OUT"
: > "$RES"

say() { echo "$*" | tee -a "$RES"; }
pass() { say "PASS $*"; }
fail() { say "FAIL $*"; FAILED=1; }
FAILED=0

A() { timeout 90s adb "$@"; }
set_mode() { echo "$1" > "$CI/mode"; }
content_hash() { A shell run-as "$PKG_D" sh -c 'md5sum files/content/www/index.html 2>/dev/null || echo none' | tr -d '\r'; }
wait_for() {
  local pat="$1" secs="${2:-120}" i=0
  while [ "$i" -lt "$secs" ]; do
    if A logcat -d 2>/dev/null | grep -q "$pat"; then return 0; fi
    sleep 3; i=$((i+3))
  done
  return 1
}

say "== devices =="; A devices
set_mode live

# ---------------------------------------------------------------- baseline: the live manifest updates the content
A install -r /tmp/out/appa-debug-200.apk >/dev/null
A logcat -c
A shell am start -n "$PKG_D/com.medmaster.app.MainActivity" >/dev/null 2>&1
if wait_for "content updated to" 240; then
  pass "baseline: live manifest verified and content replaced: $(A logcat -d | grep 'content updated to' | tail -1 | sed 's/^.*MYE_/MYE_/')"
else
  fail "baseline: the live content update did not happen, so the refusal test below has nothing to protect"
fi
H0=$(content_hash); say "  content before the refusal test: $H0"

# ---------------------------------------------------------------- t2: a manifest changed by one byte, original signature
A shell am force-stop "$PKG_D"
set_mode flipped
cat > /tmp/mye_test.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="manifest_url">http://127.0.0.1:8099/version.json</string>
    <string name="manifest_sig_url">http://127.0.0.1:8099/version.json.rsa.sig</string>
</map>
XML
A shell run-as "$PKG_D" mkdir -p shared_prefs
A shell run-as "$PKG_D" sh -c "cat > shared_prefs/mye_test.xml" < /tmp/mye_test.xml
PLANTED=$(A shell run-as "$PKG_D" cat shared_prefs/mye_test.xml 2>/dev/null | tr -d '\r' | tr '\n' ' ')
say "  planted prefs: $PLANTED"
echo "$PLANTED" | grep -q "127.0.0.1:8099" && pass "the test URL really landed in the app's prefs" || fail "the test URL did not land, the app would read the live site"
A shell run-as "$PKG_D" sh -c "sed -i 's/name=\"content_stamp\"/name=\"content_stamp_a\"/' shared_prefs/mye.xml" 2>/dev/null
STAMP=$(A shell run-as "$PKG_D" cat shared_prefs/mye.xml 2>/dev/null | grep -c content_stamp_a)
say "  stamp key renamed so the manifest looks newer: $STAMP"

A logcat -c
A shell am start -n "$PKG_D/com.medmaster.app.MainActivity" >/dev/null 2>&1
wait_for "content update refused" 120 || true
A logcat -d -s MYE_CONTENT:V | sed -e 's/^.*MYE_/MYE_/' > "$OUT/t2.log"
H1=$(content_hash); say "  content after the refusal test: $H1"

grep -q "manifest signature does not verify" "$OUT/t2.log" \
  && pass "t2 the device refused a manifest changed by one byte: $(grep 'does not verify' "$OUT/t2.log" | tail -1)" \
  || fail "t2 no refusal line: $(tail -3 "$OUT/t2.log" | tr '\n' ' ')"
[ "$H0" = "$H1" ] \
  && pass "t2 the content on the device was not touched: $H1" \
  || fail "t2 the content changed after a refusal ($H0 -> $H1)"
STAMP_AFTER=$(A shell run-as "$PKG_D" cat shared_prefs/mye.xml 2>/dev/null | grep -c content_stamp_a)
say "  stamp key still renamed (no update claimed): $STAMP_AFTER"

# ---------------------------------------------------------------- t4: the published APK comes down and passes the gate
A uninstall "$PKG_D" >/dev/null 2>&1 || true
A install -r /tmp/out/appa-debug-1.apk >/dev/null
A logcat -c
A shell am start -n "$PKG_D/com.medmaster.app.MainActivity" >/dev/null 2>&1
i=0
while [ "$i" -lt 300 ]; do
  if A shell run-as "$PKG_D" test -f cache/apk/update.apk 2>/dev/null; then break; fi
  sleep 5; i=$((i+5))
done
APK_LS=$(A shell run-as "$PKG_D" sh -c 'ls -l cache/apk/update.apk 2>/dev/null || echo none' | tr -d '\r')
say "  downloaded apk on device: $APK_LS"
A logcat -d -s MYE_APK:V | sed -e 's/^.*MYE_/MYE_/' > "$OUT/t4.log"
echo "$APK_LS" | grep -q "78036746" && pass "t4 the published APK downloaded and matched the signed size" || fail "t4 the download did not complete ($APK_LS)"
grep -q "update refused" "$OUT/t4.log" && fail "t4 the APK path refused: $(grep 'update refused' "$OUT/t4.log" | tail -1)" || pass "t4 no refusal on the APK path"

say "==== results ===="
cat "$RES"
[ "$FAILED" = "0" ] && say "BOTH DEVICE TESTS PASSED" || say "SOME DEVICE TESTS FAILED"
exit "$FAILED"
