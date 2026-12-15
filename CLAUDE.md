# Working rules for agents (and anyone) changing QuestEnhancer

QuestEnhancer changes Meta's apps on real headsets. A wrong claim or a red main
costs testers an evening. Read [CONTRIBUTING.md](CONTRIBUTING.md) for how to
write and test a hook; these are the rules for every change.

## Before you open a PR

- **CI is green on your branch** (`build` and `fixes`). Never ask for a merge
  while a check is red, and never merge one. If main is red, fixing it comes first.
- **Say what was tested where.** The PR template's "Tested" section: headset
  (model, firmware, build), PC (`tools/check_defaults.py`, `fixes` tests), or
  not at all. Compiling is not testing.
- **Root cause, not workaround.** Say what was wrong and how you know (a log
  line, a test that failed before the fix). No skipped code paths or retries
  that hide a race.
- **One concern per PR.**
- **A test with each fix** wherever one can run without a headset.
- **Uninstalling QuestEnhancer leaves nothing behind** (files, props, modules,
  processes).

## Releases

Follow `RELEASING.md` (headset smoke test with `tools/qe-logs`, notes that say
what was and wasn't headset-tested, credits).
