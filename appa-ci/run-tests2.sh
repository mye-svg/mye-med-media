#!/bin/bash
# Two device tests: the wrong-signature refusal (t2) and the APK download (t4).
#
# Quoting matters: `adb shell run-as pkg sh -c md5sum file` sends a command LINE to the device
# shell, which then reads `-l` as $0 and drops the redirect, so the whole thing has to go as ONE
# quoted argument. The first attempt got that wrong and produced an empty hash that "passed".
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
# one string, so the device shell parses it exactly as written
R() { timeout 90s adb shell "run-as $PKG_D sh -c '$1'"; }
set_mode() { echo "$1" > "$CI/mode"; }
content_hash() { R 'md5sum files/content/www/index.html 2>/dev/null || echo none' | tr -d '\r' | tr -d '\n'; }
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
H0=$(content_hash); say "  content before the refusal test: [$H0]"
echo "$H0" | grep -qE '^[0-9a-f]{32}$' && pass "the content hash is a real hash, so the comparison below means something" || fail "the content hash is empty or unreadable: [$H0]"

# ---------------------------------------------------------------- t2: a manifest changed by one byte, original signature
A shell am force-stop "$PKG_D" >/dev/null 2>&1
set_mode flipped
cat > /tmp/mye_test.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="manifest_url">http://127.0.0.1:8099/version.json</string>
    <string name="manifest_sig_url">http://127.0.0.1:8099/version.json.rsa.sig</string>
</map>
XML
R 'mkdir -p shared_prefs'
timeout 90s adb shell "run-as $PKG_D sh -c 'cat > shared_prefs/mye_test.xml'" < /tmp/mye_test.xml
PLANTED=$(R 'cat shared_prefs/mye_test.xml' | tr -d '\r' | tr '\n' ' ')
say "  planted prefs: $PLANTED"
echo "$PLANTED" | grep -q "127.0.0.1:8099" && pass "the test URL really landed in the app's prefs" || fail "the test URL did not land, the app would read the live site"
R "sed -i 's/name=\"content_stamp\"/name=\"content_stamp_a\"/' shared_prefs/mye.xml" >/dev/null 2>&1
STAMP=$(R 'cat shared_prefs/mye.xml' | grep -c content_stamp_a)
say "  stamp key renamed so the manifest looks newer: $STAMP"
[ "$STAMP" = "1" ] && pass "the stored stamp was cleared for the test" || fail "the stamp was not renamed, the app may see no update to make"

A logcat -c
A shell am start -n "$PKG_D/com.medmaster.app.MainActivity" >/dev/null 2>&1
wait_for "content update refused" 120 || true
A logcat -d -s MYE_CONTENT:V | sed -e 's/^.*MYE_/MYE_/' > "$OUT/t2.log"
H1=$(content_hash); say "  content after the refusal test: [$H1]"

grep -q "manifest signature does not verify" "$OUT/t2.log" \
  && pass "t2 the device refused a manifest changed by one byte: $(grep 'does not verify' "$OUT/t2.log" | tail -1)" \
  || fail "t2 no refusal line: $(tail -3 "$OUT/t2.log" | tr '\n' ' ')"
if echo "$H0" | grep -qE '^[0-9a-f]{32}$' && [ "$H0" = "$H1" ]; then
  pass "t2 the content on the device was not touched: $H1"
else
  fail "t2 the content changed after a refusal, or the hash was unreadable ($H0 -> $H1)"
fi
STAMP_AFTER=$(R 'cat shared_prefs/mye.xml' | grep -c content_stamp_a)
[ "$STAMP_AFTER" = "1" ] && pass "t2 no update was recorded (the stamp stayed cleared)" || fail "t2 the app wrote a stamp despite the refusal"

# ---------------------------------------------------------------- t4: the published APK comes down and passes the gate
A uninstall "$PKG_D" >/dev/null 2>&1 || true
A install -r /tmp/out/appa-debug-1.apk >/dev/null
A logcat -c
A shell am start -n "$PKG_D/com.medmaster.app.MainActivity" >/dev/null 2>&1
i=0
while [ "$i" -lt 300 ]; do
  if R 'test -f cache/apk/update.apk && echo yes' | grep -q yes; then break; fi
  sleep 5; i=$((i+5))
done
APK_SIZE=$(R 'stat -c %s cache/apk/update.apk 2>/dev/null || echo none' | tr -d '\r\n')
say "  downloaded apk size on device: [$APK_SIZE]"
A logcat -d -s MYE_APK:V | sed -e 's/^.*MYE_/MYE_/' > "$OUT/t4.log"
[ "$APK_SIZE" = "78036746" ] && pass "t4 the published APK downloaded and matched the signed size ($APK_SIZE bytes)" || fail "t4 the download did not complete (size $APK_SIZE)"
grep -q "update refused" "$OUT/t4.log" && fail "t4 the APK path refused: $(grep 'update refused' "$OUT/t4.log" | tail -1)" || pass "t4 no refusal on the APK path"

say "==== results ===="
cat "$RES"
[ "$FAILED" = "0" ] && say "BOTH DEVICE TESTS PASSED" || say "SOME DEVICE TESTS FAILED"
exit "$FAILED"
