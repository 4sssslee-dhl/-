# 가상 기기에서 앱을 켜고 라디오와 팟캐스트가 실제로 재생되는지 본다
k() { adb shell input keyevent $1; sleep ${2:-1}; }
shot() { adb exec-out screencap -p > shots/$1.png; }
sound() { echo "== $1"; adb shell dumpsys audio | grep -E "kr.studiodhl|u/pid.*state:started" | grep -iE "started|requestAudioFocus" | tail -3; adb shell dumpsys activity services kr.studiodhl.radio | grep -E "isForeground" ; }
adb shell wm size 480x640; adb shell wm density 240; sleep 3
adb install -g radio/build/outputs/apk/debug/radio-debug.apk
adb logcat -c; adb shell am start -W -n kr.studiodhl.radio/.MainActivity; sleep 6; shot 1-home
k 22; k 66 15; shot 2-radio
k 66 20; shot 3-radio-play; sound radio
k 22 15; shot 4-next; sound next
k 4 2; k 4 2; shot 5-home
k 21; k 21; k 66 20; shot 6-chart
k 66 15; shot 7-episodes
k 66 20; shot 8-episode; sound podcast
k 22 8; shot 9-skip
k 66 3; shot 10-pause; sound paused; k 66 3
k 3 8; sound background
adb shell am start -W -n kr.studiodhl.radio/.MainActivity; sleep 3; k 4 2; k 4 2; k 4 2; shot 11-back
for i in 1 2 3 4 5 6 7 8; do k 21 0.6; done; shot 12-wrap
echo "== crashes"; adb logcat -d | grep -E "FATAL|AndroidRuntime|W Radio|E Radio" | head -40
adb logcat -d -s Radio | head -40
