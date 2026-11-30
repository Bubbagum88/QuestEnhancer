# Quest Shell (preview)

The start of an open-source replacement for Meta's home UI (SystemUX's
Library and dock), accountless by design. Our own code only: no Meta code
or binaries, and none may be added (this repository is public, GPL-3.0).

Version 0.1 is a plain 2D app. On stock firmware it opens as a panel, like
any other 2D app, from Unknown Sources in the library.

- **Library**: every installed app that can be launched, read from Android's
  package manager (no store, no account). Apps with a VR activity
  (`com.oculus.intent.category.VR`, or the old Gear VR mode meta-data) are
  marked VR, others 2D. System apps are hidden unless "System apps" is ticked.
- **Pins**: long-press any app to pin it. Any number, in your order (Move
  left / Move right). Kept in this app's own preferences, so no Meta flag or
  account is involved.
- **Launch**, **App info** and **Uninstall** (the system's uninstall prompt).

## Modules

Each part of the shell is its own Gradle module, and features use only
`core`, never each other, so any feature can be left out of a build.

| Module | What it holds |
| --- | --- |
| `core` | App catalog (`Catalog`), pins storage (`Pins`, rules in `PinOrder`), the shared tile and long-press menu, and the `ShellFeature` / `ShellHost` interfaces. Unit tests in `core/src/test`. |
| `feature-dock` | The pinned row. |
| `feature-library` | The app grid. |
| `app` | The window: stacks the features listed in `Features.java` and feeds them the app list. |

To add a feature: a new `feature-NAME` module implementing `ShellFeature`
(with its own README), then one line each in `settings.gradle`,
`app/build.gradle` and `Features.java`. Only `core` may hold anything
specific to Meta's firmware, behind a clearly marked adapter.

What it does not do yet: replace Meta's dock in place. VrShell decides
which panel is the dock, and VrShell has not been read yet (see the
design notes in the private research repo).

Uninstalling it leaves nothing behind: its only data is its own
preferences file, which Android deletes with the app.

CI builds a debug-signed APK (`questshell-N.apk`). Each CI run signs with a
new debug key, so updating may need an uninstall first, which also clears
the pins.

Status: built by CI only; not yet tried on a headset.
