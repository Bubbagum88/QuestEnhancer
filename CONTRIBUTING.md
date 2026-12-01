# Contributing and debugging

QuestEnhancer changes Meta's own apps from the inside. Almost every bug so far
came from the same place: QuestEnhancer made something possible that Meta's
code never allows, and Meta's code assumed it could not happen. An empty dock,
an Explore pin that can be dragged off, a setting that was never saved, a
Library without a Meta account. These rules come from fixing those bugs.

## Writing a hook

1. **Find the stock assumption before you break it.** For each hook, write down
   in a comment what Meta's code assumes is always true at that spot (the dock
   always has Store and Explore; there is always an account; this list is never
   empty). Then test the edge cases the hook opens up: zero items, the maximum,
   the switch off, and the setting never saved.
2. **Defaults are explicit and agree everywhere.** A switch's default lives in
   two places: the hook's `preferences.getBoolean("key", default)` and
   `preferenceDefault` / `valueDefault` in
   [`app/src/main/assets/catalog/tweaks.json`](app/src/main/assets/catalog/tweaks.json),
   which is what the Manager shows. They must be the same, or the Manager shows
   one thing while the hook does another (the dock debug bar was on in the hook
   but off in the Manager). CI checks this with
   `python3 tools/check_defaults.py`. A switch that hasn't been saved yet reads the
   default, so "never set" is a real case to test. Anything risky or new
   defaults to off.
3. **Hooks fail safe.** Install each hook in its own `try`, so a class or
   method renamed on another SystemUX build only loses that one hook and logs
   one line, instead of taking every later hook down with it. Inside a
   callback, if anything is unexpected (null, wrong type, a field missing),
   leave Meta's result alone rather than throw or guess.
4. **Log so one command answers "did it run?".** Each hook logs one line when
   it installs (or fails to) and one line the first time it fires, starting
   with `QuestEnhancer/<Area>:` (for example `QuestEnhancer/Dock:`). Don't log
   on every frame or every call.
5. **Clean up after yourself.** Uninstalling QuestEnhancer must leave nothing
   behind: files, properties, Magisk modules, processes. Anything a change
   writes outside the app's own data needs an undo in "Remove everything" and
   in [15-qe-cleanup](fixes/15-qe-cleanup).

## Testing a change

1. **Record the state first.** Before testing, note the build, whether
   QuestEnhancer is on in Vector with its scope ticked, the root grant
   (Forever, not Once), and the switch values. `tools/qe-logs` writes all of
   that to `state.txt`. Testing on the wrong state (the module left off by an
   earlier test, a lost root grant) has cost us whole evenings.
2. **Change one thing per test, then undo it.** If a test turns the module or
   a switch off, turn it back on and restart the affected app before the next
   test.
3. **Hooks load only into apps started after the change.** After installing a
   new build or changing a switch, restart the headset or force-stop the app:
   ```
   cd C:\platform-tools
   .\adb shell am force-stop com.oculus.systemux
   ```
4. **Compare with QuestEnhancer off.** If a bug might be Meta's own, turn
   QuestEnhancer off in Vector, restart, and try again.
5. **Add a regression check with each fix** where one can run without a
   headset, so the same bug fails CI if it comes back (as the cleanup test
   does for the stray `remove` file).

## Reporting a bug

Use the **Bug report** form under Issues. It asks for the build, the steps,
what you expected and what happened, and the logs.

Take the logs right after the bug happens; logcat only keeps the last few
minutes. The scripts in [`tools/qe-logs`](tools/qe-logs) collect everything
in one go: the state (`state.txt`), QuestEnhancer's and Vector's log lines,
and the crash buffer, into one zip.

Windows (PowerShell, in the folder with `adb.exe`):

```
cd C:\platform-tools
powershell -ExecutionPolicy Bypass -File C:\path\to\QuestEnhancer\tools\qe-logs\qe-logs.ps1
```

Linux or macOS:

```
cd path/to/QuestEnhancer
sh tools/qe-logs/qe-logs.sh
```

Options: `-Device SERIAL` (`-s SERIAL` on Linux) when two headsets are
connected, `-Full` (`--full`) to add the whole logcat. The whole logcat can
hold Wi-Fi names and account details, so read it before sharing it publicly.

Root makes the report complete (Vector's state, the root grant, the switch
values). For that, allow **Shell** in Magisk > Superuser. Without root the
scripts still collect the logs.

## Pull requests

Small pull requests, one concern each. Say in the description what was tested
on a headset and what was only built. CI builds the APK for every push.
