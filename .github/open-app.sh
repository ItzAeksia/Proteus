#!/bin/bash
# Opens the finished app on the emulator. It has unused code taken out, which the other tests don't cover.
apk=$(ls Proteus-Lite-*.apk 2> /dev/null) || exit 0
app=io.github.itzaeksia.proteus.lite
adb uninstall "$app" > /dev/null 2>&1
adb install "$apk" || exit 1
adb shell am start -W -n "$app/io.github.itzaeksia.proteus.MainActivity"
sleep 6
adb exec-out screencap -p > report/opened.png
adb shell pidof "$app"
