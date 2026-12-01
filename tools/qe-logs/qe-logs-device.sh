#!/system/bin/sh
# Runs on the headset (pushed and started by qe-logs.ps1 or qe-logs.sh on the PC).
# Writes the state QuestEnhancer was tested in, and its logs, to one folder:
#   state.txt    build, Vector, scope, root grant, switch values, Magisk modules
#   qe.txt       logcat lines from QuestEnhancer, Vector and crashes
#   crash.txt    the whole crash buffer
#   vector.txt   QuestEnhancer's lines in Vector's own log files (root only)
#   logcat.txt   the whole logcat (only with "full" as the second argument)
# Usage: sh qe-logs-device.sh OUTDIR [full]
OUT=${1:-/data/local/tmp/qe-logs}
FULL=$2
PKG=org.codeberg.anonymous950.questenhancer
mkdir -p "$OUT"
rm -f "$OUT"/*.txt

ROOT=no
[ "$(id -u)" = "0" ] && ROOT=yes

{
echo "== captured"; date; uptime
echo "== root for this capture: $ROOT"
echo "== headset"
echo "model $(getprop ro.product.model) / $(getprop ro.product.device)"
echo "build $(getprop ro.build.display.id) (incremental $(getprop ro.build.version.incremental))"
echo "android $(getprop ro.build.version.release)"
echo "== QuestEnhancer"
dumpsys package $PKG | grep -E "versionName|versionCode|lastUpdateTime|userId=" | sed 's/^ *//' | sort -u
echo "== other system apps"
for p in com.oculus.systemux com.oculus.vrshell com.oculus.horizon com.oculus.ocms com.oculus.vrcast com.oculus.os.vrusb; do
  echo "$p $(dumpsys package $p | grep -m1 versionName | sed 's/^ *//') pid=$(pidof $p)"
done
echo "== debug properties"
getprop | grep -E "debug\.qe\.|persist\.qe\." || echo "(none set)"
if [ "$ROOT" = yes ]; then
  echo "== Magisk"
  magisk -v; magisk -V
  echo "zygisk: $(magisk --sqlite "SELECT value FROM settings WHERE key='zygisk'")"
  UID_QE=$(stat -c %u /data/data/$PKG 2>/dev/null)
  echo "QuestEnhancer uid: $UID_QE"
  echo "root grant (policy 2 = allow, until 0 = Forever): $(magisk --sqlite "SELECT * FROM policies WHERE uid=$UID_QE")"
  echo "== Magisk modules (state: disable/remove/update files)"
  for m in /data/adb/modules/*; do
    s=""; for f in disable remove update; do [ -e "$m/$f" ] && s="$s $f"; done
    echo "$(basename "$m") $(grep -m1 '^version=' "$m/module.prop" 2>/dev/null)$s"
  done
  CLI=/data/adb/modules/zygisk_vector/cli
  if [ -f "$CLI" ]; then
    echo "== Vector"
    sh $CLI status
    echo "-- modules"; sh $CLI modules ls
    echo "-- QuestEnhancer scope"; sh $CLI scope ls $PKG 2>&1
  else
    echo "== Vector: no cli at $CLI"
  fi
  echo "== switch values (xposed_preferences)"
  found=no
  for f in $(find /data/misc /data/data/$PKG /data/user_de/0/$PKG -name "xposed_preferences.xml" -path "*$PKG*" 2>/dev/null); do
    echo "-- $f"; cat "$f"; echo; found=yes
  done
  [ "$found" = no ] && echo "(no saved file: every switch is at its default)"
else
  echo "== Magisk, Vector, root grant, switch values: need root (run again after granting Shell root in Magisk)"
fi
} > "$OUT/state.txt" 2>&1

logcat -d -b main,system,crash 2>/dev/null \
  | grep -E "QuestEnhancer|QE[A-Za-z]*[:(]|Vector|LSPosed|Xposed|AndroidRuntime|FATAL|DEBUG  *:|ANR in|has died|Process .* \(pid" \
  > "$OUT/qe.txt"
logcat -d -b crash > "$OUT/crash.txt" 2>&1
[ "$FULL" = full ] && logcat -d -b main,system,crash > "$OUT/logcat.txt" 2>&1

if [ "$ROOT" = yes ]; then
  for f in $(find /data/adb/vector /data/adb/lspd -name "*.log" 2>/dev/null); do
    echo "--- $f"; grep -iE "questenhancer|QE[A-Za-z]*:" "$f" | tail -300
  done > "$OUT/vector.txt" 2>&1
fi
chmod -R 755 "$OUT"
chmod 644 "$OUT"/*.txt
echo "QE logs: $(ls "$OUT" | tr '\n' ' ')"
