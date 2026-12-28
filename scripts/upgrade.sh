#!/usr/bin/env bash
set -euo pipefail
pkg=com.codepad.editor.preview
trap 'adb logcat -d -b crash > crash.log || true' EXIT
observe(){
  for n in {1..10}; do
    adb shell uiautomator dump /sdcard/screen.xml || true
    adb exec-out cat /sdcard/screen.xml > "$1.xml" || true
    if grep -q "$2" "$1.xml"; then
      adb exec-out screencap -p > "$1.png"
      return 0
    fi
    sleep 2
  done
  adb exec-out screencap -p > "$1.png"
  cat "$1.xml"
  exit 1
}
start(){
  adb shell am start -W -n "$pkg/com.codepad.MainActivity"
  sleep 5
  adb shell pidof "$pkg"
  observe "$1" "$2"
}
adb shell input keyevent 82
adb install earlier/composeApp/build/outputs/apk/debug/*.apk
start before "android.widget.EditText"
python3 - <<'PY'
import re, subprocess, xml.etree.ElementTree as ET
node=ET.parse("before.xml").find(".//node[@class='android.widget.EditText']")
x,y,r,b=map(int,re.findall(r"\d+",node.get("bounds")))
subprocess.run(["adb","shell","input","tap",str((x+r)//2),str((y+b)//2)],check=True)
PY
sleep 1
adb shell input text UpgradeCheck
sleep 4
observe typed UpgradeCheck
adb shell am force-stop "$pkg"
adb install -r composeApp/build/outputs/apk/debug/*.apk
start after UpgradeCheck
adb shell am force-stop "$pkg"
start restart UpgradeCheck
