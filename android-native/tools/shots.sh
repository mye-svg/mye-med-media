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
adb logcat -c || true
adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put secure show_first_crash_dialog 0 || true
adb install -r "$APK"
size=$(adb shell wm size | tail -1 | awk '{print $NF}')
w=${size%x*}; h=${size#*x}
adb shell pm list packages | grep com.medmaster.app

shot() { adb exec-out screencap -p > "$OUT/$1"; }

# `am start -W` blocks until the activity reports Displayed. On a wedged emulator that
# report never comes, and one launch then eats the whole run: on 9.2.86 the atlas launch
# hung 16 minutes and the hardening proof was never written. Cap every launch, and fall
# back to a start that does not wait, so a slow screen costs 90 seconds instead of the run.
launch() {
  if ! timeout 90s adb shell am start -W "$@"; then
    echo "LAUNCH: no Displayed report within 90s, retrying without -W"
    timeout 30s adb shell am start "$@" || echo "LAUNCH: start command failed"
  fi
}

# after every launch: if the process is gone the screen is the launcher, not the app
smoke() {
  local p
  p="$(adb shell pidof com.medmaster.app || true)"
  if [ -z "$p" ]; then
    echo "APP NOT RUNNING after $1"
    adb logcat -d -s AndroidRuntime:E | tail -60
  fi
}

if [[ ${2:-full} != focused ]]; then
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity
sleep 10
shot 1-home.png
smoke 1-home

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen subjects --es section bms
sleep 5
shot 2-subjects.png
smoke 2-subjects

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen chapters --es subj anat
sleep 5
shot 3-chapters.png
smoke 3-chapters

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen part --es subj anat --ei chap 1 --ei part 1
sleep 12
shot 4-part-cards.png
smoke 4-part-cards

adb shell input swipe 540 1500 540 500 400
sleep 3
shot 5-part-scrolled.png
smoke 5-part-scrolled

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen search --es q clavicle
sleep 6
shot 6-search.png
smoke 6-search

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen lessons --es subj anat --ei chap 1 --ei part 1
sleep 6
shot 8-lessons.png
smoke 8-lessons

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen pdf --es subj anat --ei chap 1 --ei part 1
sleep 14
shot 9-pdf.png
smoke 9-pdf

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen audio --ei track 0
sleep 8
shot 10-audio.png
smoke 10-audio

# --- question bank, quiz, mock exam, saved items, settings ---
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen bank
sleep 8
shot 31-bank.png
smoke 31-bank

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen quiz
sleep 35
shot 32-quiz.png
smoke 32-quiz
adb shell input tap 540 1000
sleep 4
shot 33-quiz-answered.png
smoke 33-quiz-answered

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen exam
sleep 35
shot 34-exam.png
smoke 34-exam

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen fav
sleep 6
shot 35-favorites.png
smoke 35-favorites

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen settings
sleep 6
shot 36-settings.png
smoke 36-settings

# --- Quran, reciters, tajweed, hadith, prayer times ---
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen quran
sleep 6
shot 37-quran.png
smoke 37-quran

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen quran --es mode hifz
sleep 6
shot 38-hifz.png
smoke 38-hifz

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen qiraat
sleep 6
shot 39-qiraat.png
smoke 39-qiraat

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen tajweed
sleep 6
shot 40-tajweed.png
smoke 40-tajweed

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen hadith
sleep 6
shot 41-hadith.png
smoke 41-hadith

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen prayer
sleep 6
shot 42-prayer.png
smoke 42-prayer

# --- calculators, ECG, mind map, timer, library ---
for pair in "calc:43-calc" "ecg:44-ecg" "mindmap:45-mindmap" "timer:46-timer" "library:47-library"; do
  scr="${pair%%:*}"; name="${pair##*:}"
  adb shell am force-stop com.medmaster.app
  launch -n com.medmaster.app/.MainActivity --es screen "$scr"
  sleep 6
  shot "$name.png"
  smoke "$name"
done

shot 11-update.png
smoke 11-update


# self-update, for real: allow installs, force a download of the published APK, wait for the installer
adb shell appops set com.medmaster.app REQUEST_INSTALL_PACKAGES allow || true
sleep 25
adb shell dumpsys activity activities | grep -m3 -i "mResumedActivity\|ResumedActivity" > "$OUT/resumed.txt" || true
adb shell pm list packages | grep -i packageinstaller >> "$OUT/resumed.txt" || true


adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen account
sleep 6
shot 14-account.png
smoke 14-account

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen allsubjects
sleep 6
shot 15-allsubjects.png
smoke 15-allsubjects

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es lang en
sleep 8
shot 16-home-en.png
smoke 16-home-en

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es lang en --es screen account
sleep 6
shot 17-account-en.png
smoke 17-account-en

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es lang ar
sleep 6
shot 18-home-ar-again.png
smoke 18-home-ar-again


adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen subjects --es section path
sleep 6
shot 19-subjects-path.png
smoke 19-subjects-path

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen subjects --es section sys
sleep 6
shot 20-subjects-sys.png
smoke 20-subjects-sys

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen subjects --es section intern
sleep 6
shot 21-subjects-intern.png
smoke 21-subjects-intern

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen subjects --es section rounds
sleep 6
shot 22-subjects-rounds.png
smoke 22-subjects-rounds

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen subjects --es section pgm
sleep 6
shot 23-subjects-pgm.png
smoke 23-subjects-pgm

# the whole index in one frame: start home again, then scroll the list to its end
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity
sleep 7
adb shell input swipe 360 1150 360 550 400
sleep 2
adb shell input swipe 360 1150 360 550 400
sleep 2
shot 24-home-bottom.png
smoke 24-home-bottom

# the rebuilt home: top of the page, the middle (chips, continue, filters) and the end of the page
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity
sleep 8
shot 25-home-top.png
smoke 25-home-top
adb shell input swipe 360 1200 360 720 400
sleep 2
shot 26-home-mid.png
smoke 26-home-mid
adb shell input swipe 360 1200 360 720 400
sleep 2
shot 27-home-more.png
smoke 27-home-more

# the menu screen (every group the old ☰ had) and one "coming soon" screen
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen menu
sleep 6
shot 28-menu.png
smoke 28-menu

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen soon
sleep 6
shot 29-soon.png
smoke 29-soon

# العملي: the practical cards, with the search box and the section filters
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen practical
sleep 14
shot 30-practical.png
smoke 30-practical

# offline: cut the network, reopen the same part, the pictures come from the disk cache
adb shell svc wifi disable || true
adb shell svc data disable || true
sleep 3
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen part --es subj anat --ei chap 1 --ei part 1
sleep 10
shot 7-part-offline.png
smoke 7-part-offline
adb shell svc wifi enable || true

adb logcat -d -s AndroidRuntime:E MYE_REPO:W MYE_IMG:W MYE_UPDATER:W MYE_PDF:W MYE_AUDIO:W > "$OUT/logcat.txt" || true
ls -l "$OUT"

# --- OSPE, games, medical search, plan, anatomy explorer ---
for pair in "ospe:48-ospe" "games:49-games" "medsearch:50-medsearch" "plan:51-plan" "anatomy:52-anatomy"; do
  scr="${pair%%:*}"; name="${pair##*:}"
  adb shell am force-stop com.medmaster.app
  launch -n com.medmaster.app/.MainActivity --es screen "$scr"
  sleep 8
  shot "$name.png"
  smoke "$name"
done

for pair in "drugs:53-drugs" "atlas:54-atlas"; do
  scr="${pair%%:*}"; name="${pair##*:}"
  adb shell am force-stop com.medmaster.app
  launch -n com.medmaster.app/.MainActivity --es screen "$scr"
  sleep 10
  shot "$name.png"
  smoke "$name"
done

fi

# the menu, top to bottom, so the whole entry list is on record
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen menu
sleep 7
for i in $(seq -w 1 8); do
  shot "70-menu-$i.png"
  adb shell input swipe 540 1700 540 500 400
  sleep 2
done
shot "71-menu-end.png"
smoke 71-menu-end

# the newer native screens: reference values, comparison tables, case of the day, USMLE, import,
# pin, share, rate and the two language courses
for scr in reference compare case match import pin share rate; do
  adb shell am force-stop com.medmaster.app
  launch -n com.medmaster.app/.MainActivity --es screen "$scr"
  sleep 4
  shot "60-$scr.png"
  smoke "60-$scr"
done

for tr in en de; do
  adb shell am force-stop com.medmaster.app
  launch -n com.medmaster.app/.MainActivity --es screen course --es track "$tr"
  sleep 4
  shot "61-course-$tr.png"
  smoke "61-course-$tr"
done

# the drug list with rows on screen, and a real search result
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen drugs
sleep 8
shot "62-drugs-list.png"
smoke 62-drugs-list

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen drugs
sleep 5
size=$(adb shell wm size | tail -1 | awk '{print $NF}')
w=${size%x*}; h=${size#*x}
adb shell input tap "$((w / 2))" "$((h * 18 / 100))"
adb shell input text panadol
adb shell input keyevent KEYCODE_BACK
sleep 2
shot "63-drugs-search.png"
smoke 63-drugs-search

for scr in terms diseases video sticker windows qibla; do
  adb shell am force-stop com.medmaster.app
  launch -n com.medmaster.app/.MainActivity --es screen "$scr"
  sleep 4
  shot "64-$scr.png"
  smoke "64-$scr"
done

if [[ ${2:-full} != focused ]]; then
# the whole menu, top to bottom, one frame after each scroll so nothing is missed
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen menu
sleep 7
for i in $(seq -w 1 14); do
  shot "70-menu-$i.png"
  adb shell input swipe 540 1700 540 500 400
  sleep 2
done
shot "71-menu-end.png"
smoke 71-menu-end

fi

# the four manifest-driven lists and the desktop download
for m in lessons sakina prophets drama; do
  adb shell am force-stop com.medmaster.app
  launch -n com.medmaster.app/.MainActivity --es screen catalog --es mode "$m"
  sleep 9
  shot "80-$m.png"
  smoke "80-$m"
done

adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen windows
sleep 5
shot "81-windows.png"
smoke 81-windows

ui_tap_first_clickable() {
  timeout 20s adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml > /tmp/ui.xml 2>/dev/null || true
  local xy
  xy=$(python3 - <<'PYX'
import re
try:
    s = open('/tmp/ui.xml', encoding='utf-8').read()
except Exception:
    raise SystemExit
for m in re.finditer(r'<node[^>]*>', s):
    tag = m.group(0)
    if 'clickable="true"' not in tag or 'EditText' in tag:
        continue
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
    if not b:
        continue
    x1, y1, x2, y2 = map(int, b.groups())
    if y1 < 200 or (x2 - x1) < 300 or (y2 - y1) < 80:
        continue
    print((x1 + x2) // 2, (y1 + y2) // 2)
    break
PYX
)
  if [ -n "$xy" ]; then adb shell input tap $xy; echo "tapped $xy"; else echo "no clickable row found"; fi
}

# Open each catalog from the list itself and see what a tap actually does.
for m in lessons sakina prophets drama; do
  adb shell am force-stop com.medmaster.app
  launch -n com.medmaster.app/.MainActivity --es screen catalog --es mode "$m"
  sleep 9
  ui_tap_first_clickable
  sleep 14
  shot "95-catalog-$m-open.png"
  if [ "$m" = drama ]; then
    # the series card opens the episode list; the next tap opens the first episode row
    cp "$OUT/95-catalog-$m-open.png" "$OUT/95-catalog-drama-episodes.png"
    # the only row on this screen is the first episode, right under the header
    adb shell input tap "$((w * 50 / 100))" "$((h * 21 / 100))"
    sleep 18
    shot "95-catalog-drama-play.png"
  fi
  adb shell dumpsys media.player > "$OUT/95-catalog-$m-player.txt" || true
  adb shell dumpsys audio > "$OUT/95-catalog-$m-audio.txt" || true
done

# Qibla with a real fix injected into the emulator's GPS.
adb shell cmd location set-location-enabled true || true
adb shell settings put secure location_mode 3 || true
adb shell pm grant com.medmaster.app android.permission.ACCESS_FINE_LOCATION || true
adb shell pm grant com.medmaster.app android.permission.ACCESS_COARSE_LOCATION || true
adb shell settings put secure mock_location 1 || true
# a test provider only answers after it is added; enabling it alone leaves last location=null
adb shell cmd location providers add-test-provider gps --latitude 31.1300 --longitude 30.9300 || true
adb shell cmd location providers add-test-provider network --latitude 31.1300 --longitude 30.9300 || true
adb shell cmd location providers add-test-provider fused --latitude 31.1300 --longitude 30.9300 || true
for prov in gps network fused; do
  adb shell cmd location providers set-test-provider-enabled $prov true || true
  adb shell cmd location providers set-test-provider-location $prov --location 31.1300,30.9300 || true
done
adb emu geo fix 30.9300 31.1300 || true
sleep 6
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen qibla
sleep 5
for prov in gps network fused; do
  adb shell cmd location providers set-test-provider-location $prov --location 31.1300,30.9300 || true
done
adb emu geo fix 30.9300 31.1300 || true
sleep 6
sleep 10
shot "96-qibla.png"
adb shell dumpsys location > "$OUT/96-qibla-location.txt" || true

# A real Windows installer download from the app's own button.
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen windows
sleep 7
ui_tap_first_clickable
sleep 30
# the home screen, for the counters
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity >/dev/null 2>&1 || true
sleep 7
shot "00-home.png"
smoke 00-home

# the account: the sign-in screen and the sync screen
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen signin >/dev/null 2>&1 || true
sleep 6
shot "99-signin.png"
smoke 99-signin
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen sync >/dev/null 2>&1 || true
sleep 5
shot "99-sync.png"
smoke 99-sync

# the update file check: the installed APK passes, a tampered copy is refused
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen update --ez verify true >/dev/null 2>&1 || true
sleep 12
shot "98-update-verify.png"
smoke 98-update-verify
# a release build cannot be read with run-as, so the report also goes to logcat as it is produced
adb logcat -d -s MYE_PROOF:I | sed -n 's/.*MYE_PROOF: //p' > "$OUT/98-update-proof.txt" || true

# The manifest path against the live channel, on the device: the signature over the bytes as served
# has to verify against the key built into this APK, and the offer has to be refused afterwards
# because the published build is older than the one installed here. Two separate facts, two lines.
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen update --ez check true >/dev/null 2>&1 || true
sleep 10
shot "98b-update-live.png"
smoke 98b-update-live
adb logcat -d | grep -E 'MYE_TRUST|MYE_UPDATER' | sed -e 's/^.*MYE_/MYE_/' > "$OUT/98b-update-log.txt" || true

# The download half of the update path against the published file: stream 78 MB to the phone, then
# run the installer's own gate on it (size, SHA-256, certificate). Installing is not attempted: there
# is no newer published native build, and Android refuses an older versionCode.
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen update --ez verifydl true >/dev/null 2>&1 || true
for i in $(seq 1 36); do
  adb logcat -d -s MYE_PROOF:I | grep -q "الملف المؤقت" && break
  sleep 5
done
sleep 2
shot "98c-update-download.png"
smoke 98c-update-download
adb logcat -d -s MYE_PROOF:I | sed -n 's/.*MYE_PROOF: //p' > "$OUT/98c-update-download.txt" || true

shot "97-windows-download.png"
adb shell ls -l /sdcard/Download > "$OUT/97-windows-files.txt" 2>&1 || true
adb shell dumpsys download > "$OUT/97-windows-downloadmgr.txt" 2>&1 || true

# Playback: a real mp4 from the live manifest, two frames apart, plus the audio state.
MP4=$(curl -sSL --fail --max-time 30 https://mye-med.pages.dev/data/sakina-videos.json \
  | jq -r '[.. | objects | select(.src? and (.src|startswith("http"))) | .src][0]' || true)
if [ -n "$MP4" ] && [ "$MP4" != "null" ]; then
  echo "playback url=$MP4"
  adb shell am force-stop com.medmaster.app
  timeout 90s adb shell "am start -W -n com.medmaster.app/.MainActivity --es screen player --es url '$MP4' --es title sakina" \
    || echo "LAUNCH: player start timed out"
  sleep 14
  shot 94-playback-1.png
  sleep 6
  shot 94-playback-2.png
  adb shell dumpsys audio > "$OUT/94-playback-audio.txt" || true
  adb shell dumpsys media.player > "$OUT/94-playback-player.txt" || true
  if cmp -s "$OUT/94-playback-1.png" "$OUT/94-playback-2.png"; then
    echo "PLAYBACK: frames identical"
  else
    echo "PLAYBACK: frames differ"
  fi
else
  echo "PLAYBACK: no video url in the manifest"
fi

# The layered atlas is inside the APK now: a clean install with no network must open it.
adb shell pm clear com.medmaster.app >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
adb shell svc wifi disable >/dev/null 2>&1 || true
adb shell svc data disable >/dev/null 2>&1 || true
sleep 3
launch -n com.medmaster.app/.MainActivity --es screen atlas >/dev/null 2>&1 || true
sleep 12
shot "87-atlas-bundled-offline.png"
smoke 87-atlas-bundled-offline
timeout 25s adb shell uiautomator dump /sdcard/atlas-bundled.xml >/dev/null 2>&1 || true
adb shell cat /sdcard/atlas-bundled.xml > "$OUT/87-atlas-bundled-offline.xml" 2>/dev/null || true
if grep -q "جاهز على الجهاز" "$OUT/87-atlas-bundled-offline.xml"; then
  echo "ATLAS: ready offline from the bundle"
else
  echo "ATLAS: NOT ready offline - the bundled atlas did not seed"
fi
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell svc wifi enable >/dev/null 2>&1 || true
adb shell svc data enable >/dev/null 2>&1 || true
sleep 5

# Real first-run downloads, then process restart with Wi-Fi and mobile data disabled.
# Start from a clean device so the cards show what a new reader sees, not a leftover partial file.
adb shell pm clear com.medmaster.app >/dev/null 2>&1 || true
atlas_open() {
  adb shell am force-stop com.medmaster.app
  launch -n com.medmaster.app/.MainActivity --es screen atlas
  sleep 6
}
atlas_tap() {
  adb shell input tap "$((w * $1 / 100))" "$((h * $2 / 100))"
}
atlas_wait() {
  local tag=$1 attempt
  for attempt in $(seq 1 30); do
    timeout 15s adb shell uiautomator dump /sdcard/atlas-test.xml >/tmp/atlas-uia.log 2>&1 || true
    if adb shell cat /sdcard/atlas-test.xml | grep -Eq 'جاهز على الجهاز|on the phone'; then
      shot "90-atlas-$tag-downloaded.png"
      return 0
    fi
    if adb shell cat /sdcard/atlas-test.xml | grep -Eq 'التنزيل فشل|Download failed'; then break; fi
    sleep 3
  done
  shot "90-atlas-$tag-download-not-confirmed.png"
  return 1
}
atlas_open
shot "89-atlas-fresh.png"
smoke 89-atlas-fresh
atlas_tap 71 35
atlas_wait new || { atlas_open; atlas_tap 71 35; atlas_wait new || true; }
atlas_tap 71 51
for attempt in $(seq 1 30); do
  timeout 15s adb shell uiautomator dump /sdcard/atlas-test.xml >/tmp/atlas-uia.log 2>&1 || true
  n=$(adb shell cat /sdcard/atlas-test.xml | grep -oE 'جاهز على الجهاز|on the phone' | wc -l || true)
  if [ "$n" -ge 2 ]; then break; fi
  if adb shell cat /sdcard/atlas-test.xml | grep -Eq 'التنزيل فشل|Download failed'; then break; fi
  sleep 3
done
shot "91-atlas-download-status.png"
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
adb shell svc data disable
for attempt in $(seq 1 20); do
  adb shell dumpsys connectivity > "$OUT/atlas-network.txt"
  if grep -Eiq 'Active default network: (none|null)' "$OUT/atlas-network.txt"; then break; fi
  sleep 2
done
adb shell dumpsys webviewupdate > "$OUT/atlas-webview.txt"
if ! grep -Eiq 'Active default network: (none|null)' "$OUT/atlas-network.txt"; then
  echo 'Network isolation did not pass; no offline result can be claimed.'
fi
for variant in new advanced; do
  atlas_open
  if [ "$variant" = new ]; then atlas_tap 30 35; else atlas_tap 30 51; fi
  sleep 20
  shot "92-atlas-$variant-airplane.png"
  if [ "$variant" = new ]; then
    adb shell input swipe "$((w * 62 / 100))" "$((h * 54 / 100))" "$((w * 30 / 100))" "$((h * 54 / 100))" 900
  else
    adb shell input swipe "$((w * 55 / 100))" "$((h * 45 / 100))" "$((w * 20 / 100))" "$((h * 45 / 100))" 900
    sleep 1
    adb shell input swipe "$((w * 55 / 100))" "$((h * 45 / 100))" "$((w * 20 / 100))" "$((h * 45 / 100))" 900
  fi
  sleep 2
  shot "93-atlas-$variant-rotated.png"
  adb shell dumpsys activity activities | grep -m1 mResumedActivity || true
done
adb logcat -d > "$OUT/logcat.txt"
adb shell cmd connectivity airplane-mode disable
adb shell svc wifi enable
adb shell svc data enable


# The Egyptian drug guide, opened the way a reader opens it: the list, one entry, then a search.
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen drugs >/dev/null 2>&1 || true
sleep 14
shot "88-drugs.png"
smoke 88-drugs
timeout 25s adb shell uiautomator dump /sdcard/drugs.xml >/dev/null 2>&1 || true
adb shell cat /sdcard/drugs.xml > "$OUT/88-drugs-text.xml" 2>/dev/null || true
adb shell input tap 360 700
sleep 3
shot "88-drugs-entry.png"
adb shell am force-stop com.medmaster.app
launch -n com.medmaster.app/.MainActivity --es screen drugs --es q panadol >/dev/null 2>&1 || true
sleep 14
shot "88-drugs-search.png"
smoke 88-drugs-search

# The update gate proof: every case the app claims to refuse, plus the file it must accept.
# The hardening rules, measured on this build: backups off, no custom scheme, no listening port,
# traversal refused by the asset loader, the WebView flags read back, and the CSP enforced.
adb shell am force-stop com.medmaster.app
adb logcat -c || true
launch -n com.medmaster.app/.MainActivity --es screen hardening >/dev/null 2>&1 || true
sleep 14
shot "96-hardening.png"
smoke 96-hardening
adb logcat -d -s MYE_HARDEN:I | sed -n 's/.*MYE_HARDEN: //p' > "$OUT/96-hardening.txt" || true
head -3 "$OUT/96-hardening.txt" || true

# An exported MainActivity must not let any other app push an address into the player.
adb shell am force-stop com.medmaster.app
adb logcat -c || true
adb shell am start -n com.medmaster.app/.MainActivity --es screen player --es url 'file:///etc/hosts' >/dev/null 2>&1 || true
sleep 4
adb shell dumpsys activity activities | grep -m1 -E "topResumedActivity|mResumedActivity" > "$OUT/95-player-refuse.txt" 2>&1 || echo "resumed activity line missing" > "$OUT/95-player-refuse.txt"
adb logcat -d -s MYE_LINKS:W MYE_ERR:W >> "$OUT/95-player-refuse.txt" 2>&1 || true
adb shell am force-stop com.medmaster.app
adb shell am start -n com.medmaster.app/.MainActivity --es screen player --es url 'https://example.com/not-ours.mp4' >/dev/null 2>&1 || true
sleep 4
adb shell dumpsys activity activities | grep -m1 -E "topResumedActivity|mResumedActivity" >> "$OUT/95-player-refuse.txt" 2>&1 || echo "resumed activity line missing" >> "$OUT/95-player-refuse.txt"
adb logcat -d -s MYE_LINKS:W MYE_ERR:W >> "$OUT/95-player-refuse.txt" 2>&1 || true
cat "$OUT/95-player-refuse.txt"
if grep -q "CatalogPlayerActivity" "$OUT/95-player-refuse.txt"; then
  echo "PLAYER ACCEPTED AN ADDRESS IT SHOULD REFUSE"
  exit 1
fi

# --- every proof must be present and must not show a failing case
if [ -s "$OUT/87-atlas-bundled-offline.xml" ] && ! grep -q "جاهز على الجهاز" "$OUT/87-atlas-bundled-offline.xml"; then
  echo "BUNDLED ATLAS NOT READY OFFLINE"
  exit 1
fi
if [ -s "$OUT/96-hardening.txt" ] && grep -q "النتيجة:" "$OUT/96-hardening.txt"; then
  if grep -q "✘" "$OUT/96-hardening.txt"; then
    echo "HARDENING PROOF FAILED - a rule did not hold on the device"
    cat "$OUT/96-hardening.txt"
    exit 1
  fi
else
  echo "HARDENING PROOF MISSING OR TRUNCATED"
  cat "$OUT/96-hardening.txt" 2>/dev/null || true
  exit 1
fi
if [ -s "$OUT/98-update-proof.txt" ] && grep -q "النتيجة:" "$OUT/98-update-proof.txt"; then
  head -3 "$OUT/98-update-proof.txt"
  if grep -q "✘" "$OUT/98-update-proof.txt"; then
    echo "UPDATE PROOF FAILED - a case did not behave as claimed"
    cat "$OUT/98-update-proof.txt"
    exit 1
  fi
else
  echo "UPDATE PROOF MISSING OR TRUNCATED - the report did not reach logcat"
  cat "$OUT/98-update-proof.txt" 2>/dev/null || true
  exit 1
fi

# the live manifest must verify with the key in this APK, and the older published build must be
# refused as not-newer. Either line missing means one of the two claims is not proven on the device.
if ! grep -q "manifest signature ok over" "$OUT/98b-update-log.txt"; then
  echo "LIVE MANIFEST SIGNATURE DID NOT VERIFY ON THE DEVICE"
  cat "$OUT/98b-update-log.txt" 2>/dev/null || true
  exit 1
fi
if ! grep -q "update refused: not-newer" "$OUT/98b-update-log.txt"; then
  echo "THE OLDER PUBLISHED BUILD WAS NOT REFUSED AS NOT-NEWER"
  cat "$OUT/98b-update-log.txt" 2>/dev/null || true
  exit 1
fi

# the published APK really came down and passed the installer's gate on this phone
if ! grep -q "البصمة والشهادة — مطابقة" "$OUT/98c-update-download.txt"; then
  echo "THE PUBLISHED APK DID NOT PASS THE DOWNLOAD GATE ON THE DEVICE"
  cat "$OUT/98c-update-download.txt" 2>/dev/null || true
  exit 1
fi
if ! grep -q "الحجم المنزّل = المعلن" "$OUT/98c-update-download.txt"; then
  echo "THE DOWNLOADED SIZE DID NOT MATCH THE SIGNED MANIFEST"
  cat "$OUT/98c-update-download.txt" 2>/dev/null || true
  exit 1
fi
if grep -q "✘" "$OUT/98c-update-download.txt"; then
  echo "DOWNLOAD PROOF HAS A FAILED CASE"
  cat "$OUT/98c-update-download.txt"
  exit 1
fi
