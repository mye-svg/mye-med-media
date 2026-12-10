#!/usr/bin/env bash
# Captures screenshots from the installed APK on the CI emulator.
# Called from .github/workflows/build-native.yml. Every screen is opened through MainActivity
# extras (screen=...), which is how the app exposes deep links.
set -euxo pipefail

VER="${1:?version name}"
W=/home/runner/work/mye-med-media/mye-med-media
OUT=/tmp/shots
mkdir -p "$OUT"

APK=$(ls "$W"/mye-n-native-"$VER".apk | head -1)
echo "apk=$APK"
adb install -r "$APK"
adb shell pm list packages | grep com.medmaster.app

shot() { adb exec-out screencap -p > "$OUT/$1"; }

adb shell am force-stop com.medmaster.app
adb shell am start -W -n com.medmaster.app/.MainActivity
sleep 10
shot 1-home.png

adb shell am force-stop com.medmaster.app
adb shell am start -W -n com.medmaster.app/.MainActivity --es screen subjects --es section bms
sleep 5
shot 2-subjects.png

adb shell am force-stop com.medmaster.app
adb shell am start -W -n com.medmaster.app/.MainActivity --es screen chapters --es subj anat
sleep 5
shot 3-chapters.png

adb shell am force-stop com.medmaster.app
adb shell am start -W -n com.medmaster.app/.MainActivity --es screen part --es subj anat --ei chap 1 --ei part 1
sleep 12
shot 4-part-cards.png

adb shell input swipe 540 1500 540 500 400
sleep 3
shot 5-part-scrolled.png

adb shell am force-stop com.medmaster.app
adb shell am start -W -n com.medmaster.app/.MainActivity --es screen search --es q clavicle
sleep 6
shot 6-search.png

adb shell am force-stop com.medmaster.app
adb shell am start -W -n com.medmaster.app/.MainActivity --es screen lessons --es subj anat --ei chap 1 --ei part 1
sleep 6
shot 8-lessons.png

adb shell am force-stop com.medmaster.app
adb shell am start -W -n com.medmaster.app/.MainActivity --es screen pdf --es subj anat --ei chap 1 --ei part 1
sleep 14
shot 9-pdf.png

adb shell am force-stop com.medmaster.app
adb shell am start -W -n com.medmaster.app/.MainActivity --es screen audio --ei track 0
sleep 8
shot 10-audio.png

adb shell am force-stop com.medmaster.app
adb shell am start -W -n com.medmaster.app/.MainActivity --es screen update --ez probe true --ez check true
sleep 8
shot 11-update.png

# offline: cut the network, reopen the same part, the pictures come from the disk cache
adb shell svc wifi disable || true
adb shell svc data disable || true
sleep 3
adb shell am force-stop com.medmaster.app
adb shell am start -W -n com.medmaster.app/.MainActivity --es screen part --es subj anat --ei chap 1 --ei part 1
sleep 10
shot 7-part-offline.png
adb shell svc wifi enable || true

adb logcat -d -s MYE_REPO:W MYE_IMG:W MYE_UPDATER:W MYE_PDF:W MYE_AUDIO:W > "$OUT/logcat.txt" || true
ls -l "$OUT"
