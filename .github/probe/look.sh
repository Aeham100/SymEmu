# sourced: s(), look(), and the rounds of the control app
s() { timeout 60 adb shell "$@" 2>&1 | tr -d '\r'; }
mkdir -p out; n=0
look() { n=$((n+1)); f=out/$1-$(printf %02d $n)-$2.png; adb exec-out screencap -p > "$f"; python3 .github/probe/look.py "$f" "$1 $2"; }
control() {
  adb install -r control/control.apk
  for m in same once fixed fixedcanvas nogeo viewsize; do
    s am force-stop t.control; s am start -W -n t.control/.C --es m $m | grep -E 'Error'; sleep 6; look "$1" "$m-start"
    s input tap 360 1400; sleep 2; look "$1" "$m-tap"; s input tap 360 1400; sleep 2; look "$1" "$m-tap-again"
    s input keyevent 3; sleep 2; s am start -n t.control/.C > /dev/null; sleep 3; look "$1" "$m-back"
  done
  adb logcat -d | grep -a "CONTROL" | cut -c30-120 | uniq -c | head -20
}
