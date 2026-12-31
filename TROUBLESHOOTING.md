# Troubleshooting QuestEnhancer and the root stack

Read-only health checks for a rooted Quest 1 running QuestEnhancer under
Magisk + a standalone Zygisk implementation (e.g. ReZygisk) + Vector/LSPosed.
These answer the three questions that come up most: *is QuestEnhancer actually
loaded, why are its VrShell-side features different from its SystemUX-side
features, and is the Magisk app really broken when it says "root not
installed".* None of the commands here change anything.

Run the shell commands from a root shell:

```
adb shell
su          # pick "Forever" if it prompts for the grant
```

## Is QuestEnhancer actually loaded?

QuestEnhancer runs as a Vector/LSPosed (Xposed-API) module, injected into
Meta's SystemUX process — it is not a normal app you launch. The one command
that answers "did it load?" reads Vector's own per-boot log:

```
grep -i questenhancer /data/adb/lspd/log/modules_*.log
```

(the file name carries a per-boot timestamp, so use the `*` glob). A healthy
result, for the SystemUX process, shows:

- `Loading legacy module org.codeberg.anonymous950.questenhancer ... MainHook`
- one `QuestEnhancer: <feature>: installed` line per hook, followed by
  `... fired` lines as each one runs.

If that grep is empty, QuestEnhancer is not in the process. Check that the
module is enabled in Vector with SystemUX in its scope, that the root grant is
**Forever** (not Once), then restart SystemUX or reboot — hooks load only into
apps started *after* the module is enabled:

```
adb shell am force-stop com.oculus.systemux
```

## Why QuestEnhancer doesn't inject into VrShell (expected on Quest 1)

QuestEnhancer reaches VrShell behaviour from the SystemUX side; it is **not**
injected into the VrShell process itself, and that is expected, not a bug.
VrShell is 32-bit, and on this hardware the 32-bit zygote is spawned by a stub
zygote rather than by init, which Zygisk does not monitor — so no
Zygisk/Xposed module loads into any 32-bit Meta process. The log therefore
shows QuestEnhancer loading into the (64-bit) SystemUX process and never into
VrShell; features that need VrShell are implemented on the SystemUX side
instead. A missing VrShell-process entry in the log is normal.

## Magisk app says "root not installed" / the Superuser screen looks dead

On some Magisk forks this banner is purely cosmetic: the app's own su
self-check returns a non-zero code and trips the banner even though root and
the superuser database are fine. `adb shell su -c id` returning
`uid=0(root) ... context=u:r:magisk:s0` already shows root works. Confirm the
grant database read-only, from an interactive root shell:

```
magisk --sqlite "SELECT * FROM policies"
```

If it lists your granted UIDs with `policy=2` (allow) — the shell UID `2000`,
plus any app you've granted — the database is recording and persisting grants
and nothing is broken.

> **Do not tap Install / Direct Install to "repair" the banner.** On a headset
> with a patched boot image (custom boot logo, adb-restore bind, etc.) Direct
> Install repatches boot and discards those changes. The banner is cosmetic;
> leave it.

Quote the SQL with double quotes from an **interactive** root shell as shown
above, not `su -c "magisk --sqlite '...'"` from the host. Some forks' `su -c`
mis-parse the nested quoting (you'll see `Unrecognized argument: acct` and the
magisk usage text) and the query never runs.

## Boot-race note

If a root command fails with `Permission denied` on `/data/adb/modules` or
`/data/adb/service.d` right after a reboot while `su -c id` still shows
`uid=0`, the magiskd daemon is still settling (a known start-up race on stacks
that stand a standalone Zygisk on top of Magisk). Wait ~60s and retry; it is
transient and nothing is damaged.
