#!/bin/sh
# Collect QuestEnhancer's state and logs from the headset (Linux / macOS, adb on PATH).
#   cd path/to/QuestEnhancer
#   sh tools/qe-logs/qe-logs.sh [-s SERIAL] [--full]
# Run it right after the bug happens: logcat only keeps the last few minutes.
set -e
SEL=""
MODE=""
while [ $# -gt 0 ]; do
  case "$1" in
    -s) SEL="-s $2"; shift 2 ;;
    --full) MODE=full; shift ;;
    *) echo "unknown option $1"; exit 1 ;;
  esac
done
HERE=$(cd "$(dirname "$0")" && pwd)
OUT="qe-logs-$(date +%Y%m%d-%H%M%S)"
RS=/data/local/tmp/qe-logs-device.sh
RO=/data/local/tmp/qe-logs

if ! adb $SEL get-state >/dev/null 2>&1; then
  echo "No headset found by adb. Connect it, allow USB debugging, and try again (two headsets: -s SERIAL)."
  exit 1
fi
adb $SEL push "$HERE/qe-logs-device.sh" $RS >/dev/null
if adb $SEL shell "su -c id" 2>/dev/null | grep -q "uid=0"; then
  echo "Root: yes"
  adb $SEL shell "su -c 'sh $RS $RO $MODE'"
  ROOT=1
else
  echo "Root: no (in Magisk > Superuser, allow Shell for a full report). Collecting what adb can see."
  adb $SEL shell "sh $RS $RO $MODE"
  ROOT=0
fi
mkdir -p "$OUT"
adb $SEL pull "$RO/." "$OUT" >/dev/null
adb $SEL shell "rm -rf $RO $RS" >/dev/null 2>&1 || true
[ $ROOT = 1 ] && adb $SEL shell "su -c 'rm -rf $RO'" >/dev/null 2>&1 || true
if command -v zip >/dev/null; then
  zip -qr "$OUT.zip" "$OUT"
  echo "Saved: $PWD/$OUT.zip"
else
  tar czf "$OUT.tar.gz" "$OUT"
  echo "Saved: $PWD/$OUT.tar.gz"
fi
echo "Attach it to your bug report. state.txt says which build and switches were in use."
