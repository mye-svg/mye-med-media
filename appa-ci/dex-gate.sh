#!/usr/bin/env bash
# The release dex must not contain the test hook. This builds both source sets into real dex files
# (javac + d8, min-api 24 - the same steps gradle takes with minifyEnabled false) and greps them.
# The debug dex is the positive control: if it does not contain the hook, the grep is broken.
#
# Needs: JAVA_HOME pointing at a JDK 17 (javac + java), and curl once for org.json.
# R8_JAR: a d8 jar; default /tmp/r8.jar, fetched from Google's maven if missing.
set -uo pipefail

ROOT=$(cd "$(dirname "$0")/.." && pwd)
cd "$ROOT"
JAVAC=${JAVA_HOME:+$JAVA_HOME/bin/}javac
JAVA=${JAVA_HOME:+$JAVA_HOME/bin/}java
R8_JAR=${R8_JAR:-/tmp/r8.jar}
JSON_JAR=${JSON_JAR:-/tmp/json.jar}
TOKENS="mye_test manifest_url manifest_sig_url fail_rename"
MAIN=appa/app/src/main/java/com/medmaster/app

[ -x "$(command -v "$JAVAC")" ] || { echo "no javac (set JAVA_HOME to a JDK)"; exit 2; }
[ -f "$JSON_JAR" ] || curl -fsSL -o "$JSON_JAR" https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar || exit 2
if [ ! -f "$R8_JAR" ]; then
  V=$(curl -fsSL https://dl.google.com/dl/android/maven2/com/android/tools/r8/maven-metadata.xml | grep -o '<version>8\.[0-9.]*</version>' | tail -3 | head -1 | sed 's/<[^>]*>//g')
  curl -fsSL -o "$R8_JAR" "https://dl.google.com/dl/android/maven2/com/android/tools/r8/$V/r8-$V.jar" || exit 2
fi

STUBS=$(find appa-jvm/stubs -name '*.java')
fail=0
for variant in release debug; do
  cls=/tmp/dexgate-$variant-classes; dex=/tmp/dexgate-$variant-dex
  rm -rf "$cls" "$dex"; mkdir -p "$cls" "$dex"
  "$JAVAC" -nowarn -encoding UTF-8 -d "$cls" -cp "$JSON_JAR" $STUBS \
    $MAIN/ContentUpdater.java $MAIN/Net.java $MAIN/ApkUpdater.java \
    appa/app/src/$variant/java/com/medmaster/app/TestUrls.java || { echo "FAIL $variant does not compile"; exit 1; }
  "$JAVA" -cp "$R8_JAR" com.android.tools.r8.D8 --min-api 24 --output "$dex" $(find "$cls" -name '*.class') || { echo "FAIL $variant does not dex"; exit 1; }
  echo "===== $variant dex: $(stat -c %s "$dex/classes.dex") bytes"
  strings "$dex/classes.dex" | grep -E '^"?Lcom/medmaster/app/(ContentUpdater|ApkUpdater|TestUrls|Net);' | sort -u | sed 's/^/  class /'
  for t in $TOKENS; do
    n=$(grep -ac "$t" "$dex/classes.dex")
    printf '  %-18s %s\n' "$t" "$n"
    if [ "$variant" = release ] && [ "$n" != 0 ]; then echo "  FAIL the release dex carries $t"; fail=1; fi
    if [ "$variant" = debug ] && [ "$n" = 0 ]; then echo "  FAIL the debug dex lost $t, so this grep proves nothing"; fail=1; fi
  done
done
echo "===== patched code really is in there: $(strings /tmp/dexgate-release-dex/classes.dex | grep -c 'version\.json\.rsa\.sig') occurrence(s) of version.json.rsa.sig"
[ "$fail" = 0 ] && echo "DEX GATE PASSED" || echo "DEX GATE FAILED"
exit "$fail"
