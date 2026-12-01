# Quest Shell

An open-source home UI for the Oculus Quest 1: app library, dock pins and,
over time, the settings and tweaks that QuestEnhancer adds to Meta's own
shell today. Accountless by design, and modular.

**Status: early preview.** Built and tested by CI only; it has not
been tried on a headset yet.

This is the `shell` branch of
[Bubbagum88/QuestEnhancer](https://github.com/Bubbagum88/QuestEnhancer). The
`main` branch is QuestEnhancer itself (the Xposed module and Quest 1 fixes);
the two branches are kept separate and are not merged into each other.

## What it is, and what it isn't

- **Our own code, written from scratch.** It contains no Meta code or
  binaries, and none may be added: this repository is public (GPL-3.0).
  It is not a modified copy of Meta's SystemUX.
- **Accountless.** The app list comes from Android itself, not from Meta's
  store service, and pins and settings live in the app's own storage. No
  Meta account, server or feature flag is involved.
- **Modular.** Each part (Library, dock, each setting) is its own module
  and can be left out of a build.
- **Not (yet) a replacement for Meta's dock.** On stock firmware it is a
  normal 2D app that opens as a window. Whether it can take the dock's place
  depends on VrShell, Meta's 3D shell, which we haven't studied yet.

## What works today

- **Library**: every installed app that can be launched, including VR apps
  that have no normal launcher entry, each marked VR or 2D. Search by name
  (Enter opens the first app found),
  filter (All apps, VR, 2D, Sideloaded, Store apps, System, Hidden) and sort (most
  or least recent, name A to Z or Z to A); filter and sort are remembered.
  "All apps" leaves out system apps; the System filter shows them.
- **Details** (long-press > Details): version, VR or 2D, where it came from
  (Meta store, sideloaded, system), APK size, total size, install and update
  dates, last used, total time used, and Open / App info / Uninstall.
- **Pins**: long-press an app to pin it. Any number, in your order (Move
  left / Move right).
- **Recents** in the dock, after the pins: the apps you opened last, from
  Android's usage history and launches from Quest Shell. 4 by default; pick
  0 to 8 in the dock. Pinned apps are not repeated. Long-press > Remove
  from recents.
- **Customize the dock** (Customize button under it): pick a layout (*Row*:
  one scrolling row; *Wrap*: tiles wrap onto more lines; *Two rows*: pins
  above, recents below), a tile size (Small, Medium, Large), and whether
  app names and VR/2D badges show. Reset goes back to the defaults.
- **Launch**, **App info** and **Uninstall** (the system's uninstall prompt)
  from the long-press menu.
- **Hide** and **Rename** (long-press). A hidden app leaves every list
  but the Library's *Hidden* filter, where long-press > Unhide brings it
  back; a pinned app stays in the dock. A renamed app is found by either
  name; Rename > Own name undoes it. Both are kept in Quest Shell's own
  storage. The idea comes from Lightning Launcher (see Credits).
- **Window size** for 2D apps (long-press > Window size): the app's own
  window, or phone, small 4:3, medium, large or huge 16:9, portrait or wide
  21:9, remembered per app. Not every app accepts a set size. Taken from
  Lightning Launcher (see Credits); not yet tried on a Quest 1.
- The list updates when apps are installed or removed.
- **Settings** (each section opens on its own):
  - *Brightness (test)*: writes Android's own brightness setting, to find
    out whether it reaches the Quest 1 panel at all (Meta's slider uses its
    VR runtime). Grant once: `adb shell appops set
    io.github.bubbagum88.questshell WRITE_SETTINGS allow`.
  - *Storage*: free space and the 10 biggest apps (with usage access, app
    data and cache count too).
  - *Android settings*: Android's own Developer options, Apps and Date &
    time pages, not Meta's.
  - Root sections (need root through Magisk; pick "Forever" in its
    prompt). They drive QuestEnhancer's own tools and keep no state of
    their own:
    - *Status LED*: effect, colour, brightness and speed while worn, and
      the charging effect and colour (`questled`, QuestEnhancer fix 09).
    - *Backlight*: hold the display at a value (`qebacklight`, fix 12).
    - *Controllers*: pair a right or left Touch controller with the
      firmware's `pairing_ctl`.
    - *Wireless adb*: adb over Wi-Fi on port 5555 from the next restart
      (`persist.adb.tcp.port`; a system setting, so it stays if Quest
      Shell is uninstalled).
    - *Telemetry*: Meta's own telemetry switches (the managed-device
      telemetry switch, Share additional data, Browser analytics, Crash
      reports), read and set in Meta's preferences store with
      `oculuspreferences`. Meta's settings, so they stay if Quest Shell is
      uninstalled.
- **Meta's Library** button (stock Quest firmware only) opens Meta's own
  Library. QuestEnhancer can make the dock's Library button open Quest
  Shell instead (Manager > Library tiles); this button keeps Meta's one
  click away.
- **Quick settings**: clock, headset battery, a media volume slider (it
  follows the volume buttons), and Wi-Fi and Bluetooth status with a
  shortcut to their settings. Wi-Fi and Bluetooth can't be switched from
  here: Android 10 doesn't let apps do that.

### Usage access (optional)

Recent-first sorting, "last used", total size and recents from apps opened
outside Quest Shell need Android's usage
access, a permission you grant once. Over adb:

```
adb shell appops set io.github.bubbagum88.questshell GET_USAGE_STATS allow
```

Without it, "recent" means most recently installed or updated, details
say "needs usage access", and dock recents only count apps opened from
Quest Shell.

## What it will do

Planned, in rough order; nothing below is built yet.

1. Try v0.1 on a headset and fix what that finds.
2. Bring QuestEnhancer's features over one at a time, each rewritten as a
   module of its own. Plain-Android ones come first (brightness, status LED,
   sounds), then settings pages. QuestEnhancer's hooks keep doing those jobs
   on Meta's shell until the module replacing them works.
3. Read how VrShell hosts panels and picks the dock, to see whether Quest
   Shell can sit in the dock's place on stock firmware.
4. For a future open OS (LineageOS with an open VR runtime, where Meta's
   shell doesn't exist), the same core with a VR front end.

## Install

You need a Quest 1 with developer mode on. Root is not needed for v0.1.

1. Open the latest successful run under
   [Actions](https://github.com/Bubbagum88/QuestEnhancer/actions?query=branch%3Ashell)
   for the `shell` branch and download the `questshell-r<run>-<commit>`
   artifact (a zip holding the APK).
2. Install it: `adb install questshell-r<run>-<commit>.apk`, or with SideQuest.
3. Find **Quest Shell** in the library under Unknown Sources.

Each CI build is signed with a new debug key, so installing a newer build
over an older one fails: uninstall the old one first (this clears your pins).

To remove it, uninstall it like any app. Its only data is its own pins
file, which Android deletes with the app, so nothing is left behind.

## How it's built

| Module | What it holds |
| --- | --- |
| `core` | The app catalog (with usage times, `Usage`), the details page, pin storage (rules in `PinOrder`, with unit tests), the shared app tile and long-press menu, and the `ShellFeature` / `ShellHost` interfaces. |
| `feature-dock` | The dock: pins and recents. Layouts are swappable: each implements `DockLayout` and is listed in `DockLayouts.ALL`; style in `DockStyle` (unit tests). |
| `feature-quicksettings` | Clock, battery, volume, Wi-Fi and Bluetooth (words in `StatusText`, with unit tests). Brightness, mic, guardian and the rest need Meta's settings and come later. |
| `feature-settings` | Settings sections, one class each (`SettingsSection`); rules in `SettingsText`, with unit tests. `RootSection` runs root tools off the main thread; their fixed choices and commands are in `RootOptions`, with unit tests. `core` has `Root` (`su -c`). |
| `feature-library` | The app grid with search, filter and sort (rules in `LibraryQuery`, with unit tests). |
| `app` | The window: stacks the features listed in `Features.java` and gives them the app list. |

Rules:

- A feature uses only `core`, never another feature, so any feature can be
  left out of a build without breaking the rest.
- To add a feature: a new `feature-NAME` module implementing `ShellFeature`,
  then one line each in `settings.gradle`, `app/build.gradle` and
  `Features.java`.
- Anything specific to Meta's firmware goes only in `core`, behind a clearly
  marked adapter, so the rest works on any Android.

### Build it yourself

Needs JDK 17 and the Android SDK (platform 34), with `ANDROID_HOME` set or
`sdk.dir=...` in a `local.properties` file. The Gradle wrapper fetches
Gradle 8.9 itself:

```
git clone -b shell https://github.com/Bubbagum88/QuestEnhancer questshell
cd questshell
./gradlew testDebugUnitTest :app:assembleDebug     (gradlew.bat on Windows)
```

The APK is `app/build/outputs/apk/debug/app-debug.apk`. CI runs the same
build on every push (`.github/workflows/build.yml`).

## Testing it

Reports from a headset are the most useful thing right now: whether your
apps all appear and are marked VR or 2D correctly, whether launching works
from the window, and whether pins survive a restart. Send what you saw to the maintainer,
Bubbagum88.

## Licence

GPL-3.0, see [LICENSE](LICENSE).

## Credits

- [Lightning Launcher](https://github.com/threethan/LightningLauncher) by
  Ethan Medeiros (threethan), GPL-3.0: the design of hiding and renaming
  apps, time used in Details, Enter in search opening the first result,
  and the window-size launch (`WindowLaunch`, `WindowSize` and core's
  manifest adapt its chain-load activities). Files that adapt its code say
  so at the top.
