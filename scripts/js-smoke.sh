#!/usr/bin/env bash
set -euo pipefail
pkg=com.codepad.editor.preview
trap 'adb logcat -d -b crash > crash.log || true' EXIT
adb shell input keyevent 82
adb install preview/composeApp-debug.apk
adb shell run-as "$pkg" mkdir -p files/recovery
printf '%s' '{"name":"example.js","text":"console.log(1234*5678)","encoding":"UTF-8","cursor":0}' | adb shell "run-as $pkg sh -c 'cat >files/recovery/1.draft'"
adb shell am start -W -n "$pkg/com.codepad.MainActivity"
sleep 4
python3 - <<'PY'
import re,subprocess,time,pathlib
from xml.etree import ElementTree as ET
def find(label,phase,click=True):
    for attempt in range(7):
        time.sleep(1)
        subprocess.run(["adb","shell","uiautomator","dump","/sdcard/view.xml"],check=False)
        raw=subprocess.check_output(["adb","exec-out","cat","/sdcard/view.xml"])
        pathlib.Path(phase+".xml").write_bytes(raw)
        for n in ET.fromstring(raw).iter("node"):
            if label in [n.get(k) for k in ("text","content-desc","class")]:
                x,y,r,b=map(int,re.findall(r"\d+",n.get("bounds")))
                if not x<r or not y<b:continue
                pathlib.Path(phase+".png").write_bytes(subprocess.check_output(["adb","exec-out","screencap","-p"]))
                if click: subprocess.check_call(["adb","shell","input","tap",str((x+r)//2),str((y+b)//2)])
                return
    raise RuntimeError(label)
find('فرمان‌ها','example')
find('android.widget.EditText','commands')
subprocess.check_call(['adb','shell','input','text','run'])
find('اجرای محلی','matching')
find('اجرا','confirm')
find(str(1234*5678),'output',False)
PY
