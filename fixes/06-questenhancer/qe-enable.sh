#!/system/bin/sh
# Turn QuestEnhancer on in Vector and set its scope (user 0), then show the result.
# The scope matches the app's own list (res/values/arrays.xml): SystemUX, VrShell, Settings,
# Horizon and vrcast (cast fixes), vrusb (Always allow MTP). OCMS (fix 08, app auto-updates
# off) is opt-in: it stays in the scope if it was already there, as the Manager does.
# "scope set" replaces the whole list, so every app has to be named here.
# Takes effect when each app next starts (reboot, or force-stop the app).
CLI="sh /data/adb/modules/zygisk_vector/cli"
M=org.codeberg.anonymous950.questenhancer
L="com.oculus.systemux/0 com.oculus.vrshell/0 com.oculus.panelapp.settings/0 com.oculus.horizon/0 com.oculus.vrcast/0 com.oculus.os.vrusb/0"
$CLI scope ls $M 2>/dev/null | grep -q com.oculus.ocms && L="$L com.oculus.ocms/0"
echo "== enable"; $CLI modules enable $M
echo "== scope set"; $CLI scope set $M $L
echo "== modules ls"; $CLI modules ls
echo "== scope ls"; $CLI scope ls $M
echo "== status"; $CLI status
