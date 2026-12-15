# Releasing QuestEnhancer

A release is only as reliable as the checks behind it. Do these in order; a
release that skips one says so in its notes.

1. **CI is green on the commit you are releasing** (`build` and `fixes`), and
   `python3 tools/check_defaults.py` passes.
2. **Smoke test on a headset** (the build you will publish, not an older one):
   - Install the APK, restart the headset, confirm Vector shows QuestEnhancer
     on with its scope ticked and the root grant is "Forever".
   - Open the dock, Library and Settings; try each switch changed since the
     last release.
   - Run `tools/qe-logs` right after. `state.txt` must show the right build;
     `qe.txt` must show an install line per hook and no `crash.txt` entries.
3. **Compare with QuestEnhancer off** for anything that looks like Meta's own bug.
4. **Release notes** (use `docs`/previous notes as the layout) say, per change:
   tested on a headset (model, firmware), tested on a PC only, or not tested.
   Never "fixed" for something only compiled.
5. **Credits**: everyone whose code, report or testing is in this release,
   including upstream (Anonymous941 / Anonymous950).
6. **Cleanup rule**: uninstalling leaves nothing behind (run the cleanup
   check on the headset).
7. isaac publishes the release on GitHub.
