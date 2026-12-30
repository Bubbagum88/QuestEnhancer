# Forced device-config flags: what they do

QuestEnhancer's `MainHook` forces a long list of Meta "device config" (gatekeeper)
flags on by overriding `DeviceConfigClient.getBoolean(...)` inside SystemUX. Most
are harmless UI unlocks. A handful were inherited from upstream with a
`// TODO: figure this out` comment and no switch.

This note records what those actually do, read from the decompiled SystemUX and
related apps in [quest1-DECOMP](https://github.com/Bubbagum88/quest1-DECOMP)
(`meta-apps/*/decompiled/sources/`). It is behaviour only — no Meta code is
reproduced here. Verify against the current decomp before trusting a line:cite.

## Now under their own switches (Manager → QuestEnhancer hooks → "Privacy")

| Flag | What forcing it true does | Switch | Default |
|---|---|---|---|
| `oculus_shared_core:is_trusted_user` | SystemUX tags the headset as an employee and labels telemetry | `report_trusted_user` | on |
| `oculus_casting:vr_camera_ignore_allowlist` | Lets every app read the VR (casting/passthrough) camera | `vr_camera_all_apps` | on |
| `healthtech_oculus:health_payer_project_enabled` | Enables the health/fitness data upload gate | `enable_health_data_upload` | **off** |

### `is_trusted_user` — telemetry label + employee gate (data-collection)
- `OcPymkLogger` reads `is_trusted_user` (and a social-platform twin) and sets
  `is_employee = (either is true)` as an extra on **every** "people you may know"
  analytics event (`com.oculus.systemux/.../ocpymklogger/OcPymkLogger.java` ~L88,
  L172; logged from `ProfileView` and `FollowTabletPanelController`). Forcing the
  flag true marks this headset's PYMK telemetry as employee events.
- `FileViewerView` passes it as the `isEmployee` argument; `FileViewerViewModel.initFBAccountStatus()`
  only runs the linked-FB-account query (`fetchLinkedAccountsInfoForViewer`) for an
  employee (`com.oculus.systemux/.../panelapp/fileviewer/` ~L210, L384).
- Horizon reads the same `MC.oculus_shared_core.is_trusted_user` to turn on debug
  mode (`DebugMode.A4M`) and to set up the ACRA crash reporter
  (`StandaloneApplicationLike` ~L70).
- quest1-DECOMP **spec 60** reads this flag as what makes the dock bar's debug tab
  exist. So turning the switch **off** also hides the debug bar tab — that is the
  trade. The two accountless "trusted-user" method hooks (`getCanChangeDateTime`,
  `isInternal`) are left on regardless; they are accountless unlocks, not telemetry.

### `vr_camera_ignore_allowlist` — VR camera allowlist bypass (privacy)
- `OVRMediaServiceManager` broadcasts `vr_camera_allowed=true` to a package when the
  package is on `vRCameraAppAllowlist` **or** this flag is set
  (`com.oculus.horizon/.../service_media/OVRMediaServiceManager.java` ~L1891). Forcing
  it true grants the VR casting/passthrough camera feed to every app, not just Meta's
  allowlisted ones. Off restores the per-app allowlist. Left on by default so casting
  and recording of sideloaded apps keep working.

### `health_payer_project_enabled` — health/fitness upload gate (data-collection)
- `HealthtechFitnessActivityUploadWorker.getSafetySwitch()` returns this key; the
  worker's `doWorkImpl` runs only when it is true, constructing
  `HealthtechFitnessActivityUploader(context).upload()`, which sends fitness activity
  off-device over GraphQL (`com.oculus.fitnesstracker/.../healthtech/`). A separate
  per-user preference (`HEALTHTECH_DATA_SYNCING_ENABLED`) is also checked at runtime,
  so forcing the gate true does not by itself upload — but there is no user feature
  behind it, so QuestEnhancer no longer forces it on. Default **off**.

## Still forced true, but inert or cosmetic in this decomp (left as-is)

Classified from the same decomp; no switch added.

- `oculus_casting:meta_quest_camera_panel_enabled` — cosmetic only: picks which
  drawable the capture notification shows (`InHmdNotificationManager` ~L240,
  `OVRMediaServiceNotification` ~L233). No capture behaviour change.
- `oculus_systemux:oculus_fitness_tracking_dogfooding` — declared in the gatekeeper
  registry only; no consumer reads it.
- `oculus_notifications:show_vr_notif_inspector` — declared/held in generated
  constant classes only; no live consumer (name implies a debug inspector UI).
- `oculus_casting:camera_panel_take_photo_icon_enabled` — constant holders only; no
  read site.
- `oculus_systemux:oculus_intrusion_detection` (in the settings-pages list) —
  constant holders only; no read site (name is security-related but inert here).
- `oculus_shared_reactvr_apps:oculus_video_allow_screen_capture` — appears only in a
  VrShell `BootConfigs` subscription list, not read in these APKs; the consumer is
  native/ReactVR, outside the decompiled Java. Privacy-relevant by name but
  unverifiable here. Candidate for a future switch once the native side is mapped.
- `oculus_shared_reactvr_apps:oculus_pc_allow_mirroring_application_passthrough`,
  `oculus_shared_reactvr_apps:oculus_pc_link_allow_unknown_sources` — not present in
  this decomp at all; cannot be assessed.

## Method

`DeviceConfigClient.getBoolean("ns:key", ...)` is hooked in `MainHook`; the override
map keys are `namespace:flag`. To find a consumer in the decomp, grep the part after
the colon across `meta-apps/*/decompiled/sources/`, then chase the actual call site
(`getDeviceBoolean`, `.A0G(...)`, `.A2b(MC....)`, `DeviceConfigHelper.getBoolean(...)`)
— the `MC.java`/`DC.java`/`SystemUXDeviceConfig.java` files are generated registries,
not consumers.
