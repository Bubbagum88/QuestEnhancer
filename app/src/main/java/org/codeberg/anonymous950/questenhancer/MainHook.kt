package org.codeberg.anonymous950.questenhancer

import android.content.Context
import android.view.View
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam
import java.util.function.Function
import kotlin.reflect.KClass
import kotlin.reflect.full.companionObjectInstance

class MainHook : IXposedHookLoadPackage {
    private val preferences = XSharedPreferences(BuildConfig.APPLICATION_ID, "xposed_preferences")

    override fun handleLoadPackage(lpparam: LoadPackageParam) {
        // Horizon: casting diagnostics
        if (lpparam.packageName == "com.oculus.horizon") {
            HorizonCastHooks.install(lpparam.classLoader)
            try {
                CastTeardownHooks.installHorizon(lpparam.classLoader)
            } catch (t: Throwable) {
                XposedBridge.log("QuestEnhancer/CastTeardown: Horizon hook not installed: $t")
            }
            HookStats.install(lpparam.classLoader, "horizon", HORIZON_STATS)
            return
        }
        // vrcast: Chromecast answer bitrate (off unless its properties are set)
        if (lpparam.packageName == "com.oculus.vrcast") {
            try {
                VrCastHooks.install(lpparam.classLoader)
            } catch (t: Throwable) {
                XposedBridge.log("QuestEnhancer/Cast: vrcast hook not installed: $t")
            }
            try {
                CastTeardownHooks.installVrCast(lpparam.classLoader)
            } catch (t: Throwable) {
                XposedBridge.log("QuestEnhancer/CastTeardown: vrcast hook not installed: $t")
            }
            return
        }
        // OCMS: keep Meta's app auto-updates off
        if (lpparam.packageName == "com.oculus.ocms") {
            try {
                OcmsUpdateHooks.install(lpparam.classLoader)
            } catch (t: Throwable) {
                XposedBridge.log("QuestEnhancer/OcmsUpdates: hook not installed: $t")
            }
            return
        }
        if (lpparam.packageName == "com.oculus.os.vrusb") {
            try {
                VrUsbHooks.install(lpparam.classLoader)
            } catch (t: Throwable) {
                XposedBridge.log("QuestEnhancer/VrUsb: hook not installed: $t")
            }
            return
        }
        // VrShell: panel launch logging for Betta's dock work (off unless its property is set),
        // and the dogfood panel unlock (off unless its switch is on)
        if (lpparam.packageName == "com.oculus.vrshell") {
            try {
                VrShellPanelLog.install(lpparam.classLoader)
            } catch (t: Throwable) {
                XposedBridge.log("QuestEnhancer/VrShellPanels: hook not installed: $t")
            }
            // Let Betta host the dock bar (off unless persist.qe.betta_dock_trust=1)
            try {
                VrShellDockTrust.install(lpparam.classLoader)
            } catch (t: Throwable) {
                XposedBridge.log("QuestEnhancer/VrShellDockTrust: hook not installed: $t")
            }
            try {
                VrShellDogfood.install(lpparam.classLoader)
            } catch (t: Throwable) {
                XposedBridge.log("QuestEnhancer/Dogfood: hook not installed: $t")
            }
            return
        }
        // system_server: let Betta be accepted as a well-known VrShell panel by
        // making the PackageManager report a Meta-trusted signature for Betta's
        // package. This is the reachable path — VrShell itself (32-bit) can't be
        // hooked on this device. Off unless persist.qe.betta_dock_trust=1.
        if (lpparam.packageName == "android") {
            try {
                SystemServerPanelTrust.install(lpparam.classLoader)
            } catch (t: Throwable) {
                XposedBridge.log("QuestEnhancer/SysServerPanelTrust: hook not installed: $t")
            }
            return
        }
        if (!TARGET_PACKAGES.contains(lpparam.packageName)) {
            return
        }

        // make sure not to reload again, otherwise functions might change their results in the middle of SystemUX execution
        // I'm not sure if this causes a problem but better safe than sorry
        preferences.reload()

        // Force the device-config flags first, and keep the dock/Library hooks (which
        // include the no-account crash fix) independent, so a single renamed class on
        // some SystemUX build can only disable its own group, not every later hook.
        safely("device config overrides") {
        val deviceConfigOverride = DeviceConfigOverride()
        // The hand tracking flags may change how SystemUX runs hand tracking, not only
        // show settings; the Manager's "Hand tracking flags" switch leaves them to Meta.
        val handFlags = preferences.getBoolean("hand_tracking_flags", true)
        deviceConfigOverride.putAll(SYSTEMUX_SETTINGS_PAGES.filter { handFlags || it !in HAND_TRACKING_FLAGS }.associateWith {
            DeviceConfigValue.Boolean(
                true
            )
        })
        // Flags Meta's server sends only to a signed-in account (checked against an
        // account's DeviceConfigCache); the Manager's "Accountless fixes" switch leaves them to Meta.
        if (preferences.getBoolean("accountless_flags", true)) {
            deviceConfigOverride.putAll(ACCOUNTLESS_FLAGS.mapValues { (_, value) -> DeviceConfigValue(value) })
        }
        deviceConfigOverride.putAll(SYSTEMUX_OPTIONS.mapValues { (_, value) ->
            DeviceConfigValue(
                value
            )
        })
        deviceConfigOverride.putAll(SYSTEMUX_OPTIONS_DOUBLE.mapValues { (_, value) ->
            DeviceConfigValue(
                value
            )
        })
        deviceConfigOverride.putAll(SYSTEMUX_OPTIONS_STRING.mapValues { (_, value) ->
            DeviceConfigValue(
                value
            )
        })

        // Privacy-sensitive flags upstream forced true as "TODO: figure this out". A read of the
        // decompiled SystemUX (quest1-DECOMP meta-apps/) shows what each one actually does, so each
        // now has its own switch in the Manager. Defaults keep the previous behaviour, except the
        // health/fitness upload gate, which defaults off.
        //
        // is_trusted_user: SystemUX tags every People-You-May-Know analytics event with is_employee =
        // this flag (OcPymkLogger), and the file viewer only runs the linked-FB-account query for a
        // trusted user. Horizon also reads it to turn on debug mode + the ACRA crash reporter, and
        // quest1-DECOMP spec 60 reads it as what makes the dock bar's debug tab exist. Default on
        // keeps the debug tab; turn off to stop labelling this headset's events as employee events.
        if (preferences.getBoolean("report_trusted_user", true)) {
            deviceConfigOverride["oculus_shared_core:is_trusted_user"] = DeviceConfigValue(true)
        }
        // vr_camera_ignore_allowlist: OVRMediaServiceManager grants the VR (casting/passthrough)
        // camera to an app if it is on Meta's allowlist OR this flag is set, so forcing it true lets
        // every app read the VR camera. Default on keeps casting of sideloaded apps working; turn off
        // to restore Meta's per-app allowlist.
        if (preferences.getBoolean("vr_camera_all_apps", true)) {
            deviceConfigOverride["oculus_casting:vr_camera_ignore_allowlist"] = DeviceConfigValue(true)
        }
        // health_payer_project_enabled: the safety switch the fitness tracker's upload worker checks
        // before it uploads health/fitness activity to Meta over GraphQL (HealthtechFitnessActivityUploadWorker).
        // There is no user feature behind it, so default off (do not force it); turn on only to let
        // Meta's health data sync run. A separate per-user sync preference still gates the actual upload.
        if (preferences.getBoolean("enable_health_data_upload", false)) {
            deviceConfigOverride["healthtech_oculus:health_payer_project_enabled"] = DeviceConfigValue(true)
        }

        // things only "trusted users" can do (own group: a missing method on another
        // SystemUX build must not cost the device config overrides installed below)
        safely("trusted-user settings (date and time)") {
        XposedHelpers.findAndHookMethod(
            "com.oculus.panelapp.quicksettings.QuickSettingsViewModel",
            lpparam.classLoader,
            "getCanChangeDateTime",
            HookLog.constant("trusted-user settings (date and time)", true)
        )
        }
        safely("trusted-user settings (internal)") {
        XposedHelpers.findAndHookMethod(
            "com.oculus.panelapp.settings.ui.AndroidSettingsViewModel",
            lpparam.classLoader,
            "isInternal",
            HookLog.constant("trusted-user settings (internal)", true)
        )
        }

        fun deviceConfigMethodHook(
            type: KClass<out DeviceConfigValue>,
            getMethod: String,
            deviceGetMethod: String,
            defaultMethod: String
        ) {
            val expectedType =
                requireNotNull((type.companionObjectInstance as HasType).type) { "cannot get null" }
            val methodHook = object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val key = param.args[0] as String?
                    if (key == null) {
                        XposedBridge.log("null key passed to device config")
                    } else {
                        deviceConfigOverride[key]?.let { override ->
                            HookLog.fired("device config overrides")
                            val value = override.getType(type)
                            if (value == null) {
                                XposedBridge.log(
                                    "invalid type for $key: expected ${expectedType.simpleName}, got ${override.type!!.simpleName}"
                                )
                            } else {
                                if (value.value == null) {
                                    param.result = XposedHelpers.callMethod(
                                        param.thisObject, defaultMethod, key
                                    )
                                } else {
                                    param.result = value.value
                                }
                            }
                        }
                    }
                }
            }
            XposedHelpers.findAndHookMethod(
                "com.oculus.deviceconfigclient.DeviceConfigClient",
                lpparam.classLoader,
                getMethod,
                String::class.java,
                methodHook
            )
            XposedHelpers.findAndHookMethod(
                "com.oculus.deviceconfigclient.DeviceConfigClient",
                lpparam.classLoader,
                deviceGetMethod,
                String::class.java,
                methodHook
            )
        }
        safely("device config boolean overrides") {
        deviceConfigMethodHook(
            DeviceConfigValue.Boolean::class, "getBoolean", "getDeviceBoolean", "getBooleanDefault"
        )
        }
        safely("device config double overrides") {
        deviceConfigMethodHook(
            DeviceConfigValue.Double::class, "getDouble", "getDeviceDouble", "getDoubleDefault"
        )
        }
        safely("device config long overrides") {
        deviceConfigMethodHook(
            DeviceConfigValue.Long::class, "getLong", "getDeviceLong", "getLongDefault"
        )
        }
        safely("device config string overrides") {
        deviceConfigMethodHook(
            DeviceConfigValue.String::class, "getString", "getDeviceString", "getStringDefault"
        )
        }
        }

        safely("dock and library") {
        // dock: 10 pins, no default pins; Library without a Meta account
        val pins = preferences.getInt("dock_max_pins", DockLibraryHooks.MOST_PINNED)
        // Diagnostic: a run that can't read the settings falls back to 10 pins.
        XposedBridge.log("QuestEnhancer/Dock: ${lpparam.processName} dock pins $pins " +
            "(settings readable: ${preferences.file.canRead()}, saved: ${preferences.contains("dock_max_pins")})")
        DockLibraryHooks.install(lpparam.classLoader, pins)
        LibraryTileHooks.install(lpparam.classLoader)
        }

        // Debug/opt-in tools, kept in their own group so they can never take the
        // real hooks down: SimAccountless only acts on debug.qe.sim_accountless,
        // HookStats only logs when debug.qe.hook_stats is set.
        safely("debug tools") {
        SimAccountless.install(lpparam.classLoader)
        HookStats.install(lpparam.classLoader, "systemux", SYSTEMUX_STATS)
        }

        safely("Unknown Sources menu (pin, lock, uninstall)") {
        val appStateUtil =
            XposedHelpers.findClass("com.oculus.vrshell.util.AppStateUtil", lpparam.classLoader)
        val appUtils = XposedHelpers.findClass(
            "com.oculus.panelapp.library.utils.LibraryAppUtils", lpparam.classLoader
        )
        val appBuilderClass =
            XposedHelpers.findClass($$"com.oculus.library.model.App$Builder", lpparam.classLoader)

        val menuEnum = XposedHelpers.findClass(
            "com.oculus.panelapp.library.models.LibraryAppTileContextMenuItem", lpparam.classLoader
        )
        val UNINSTALL = XposedHelpers.getStaticObjectField(menuEnum, "UNINSTALL")
        val LOCK = XposedHelpers.getStaticObjectField(menuEnum, "LOCK")
        val UNLOCK = XposedHelpers.getStaticObjectField(menuEnum, "UNLOCK")
        val PIN = XposedHelpers.getStaticObjectField(menuEnum, "PIN")
        val UNPIN = XposedHelpers.getStaticObjectField(menuEnum, "UNPIN")
        val REMOVE = XposedHelpers.getStaticObjectField(menuEnum, "REMOVE")

        // add pin/unpin to unknown sources
        XposedHelpers.findAndHookMethod(
            "com.oculus.panelapp.library.adapters.LibraryContentAdapter",
            lpparam.classLoader,
            $$"lambda$maybeBindUninstallMenu$23$LibraryContentAdapter",
            "com.oculus.tablet.library.common.models.UnknownSource",
            Int::class.javaPrimitiveType,
            View::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    HookLog.fired("Unknown Sources menu (pin, lock, uninstall)")
                    val dropdown = XposedHelpers.getObjectField(param.thisObject, "mDropdown")
                    XposedHelpers.setAdditionalInstanceField(
                        dropdown, "unknownSource", param.args[0]
                    )
                    XposedHelpers.setAdditionalInstanceField(
                        dropdown, "adapter", param.thisObject
                    )
                }

                override fun afterHookedMethod(param: MethodHookParam) {
                    HookLog.fired("Unknown Sources menu (pin, lock, uninstall)")
                    val unknownSource = param.args[0]
                    val position = param.args[1] as Int
                    val dropdown = XposedHelpers.getObjectField(param.thisObject, "mDropdown")
                    XposedHelpers.callMethod(
                        dropdown, "setOnItemClick", object : Function<Any?, Any?> {
                            override fun apply(item: Any?): Any? {
                                // wrapper around the non-unknown sources' click handler
                                val packageName = XposedHelpers.callMethod(
                                    unknownSource, "getPackageName"
                                ) as String?
                                val displayName = XposedHelpers.callMethod(
                                    unknownSource, "getApplicationName"
                                ) as String?

                                if (item === LOCK || item === UNLOCK) {
                                    // TODO: does this actually work?
                                    val panelApp = XposedHelpers.getObjectField(
                                        param.thisObject, "mPanelApp"
                                    )
                                    val viewModel = XposedHelpers.getObjectField(
                                        param.thisObject, "mViewModel"
                                    )
                                    val appLockHelper =
                                        XposedHelpers.callMethod(viewModel, "getAppLockHelper")

                                    XposedHelpers.callStaticMethod(
                                        appUtils,
                                        "showLockUnlockReAuthDialog",
                                        panelApp,
                                        appLockHelper,
                                        displayName,
                                        packageName,
                                        "",
                                        item
                                    )
                                } else if (item === UNINSTALL) {
                                    val context = XposedHelpers.getObjectField(
                                        param.thisObject, "mContext"
                                    ) as Context?
                                    val panelApp = XposedHelpers.getObjectField(
                                        param.thisObject, "mPanelApp"
                                    )
                                    val funnelLogger = XposedHelpers.getObjectField(
                                        param.thisObject, "mLibraryFunnelLogHelper"
                                    )

                                    XposedHelpers.callStaticMethod(
                                        appUtils,
                                        "showUninstallDialog",
                                        context,
                                        panelApp,
                                        displayName,
                                        packageName,
                                        false,
                                        funnelLogger,
                                        position
                                    )
                                } else if (item === PIN || item === UNPIN) {
                                    XposedHelpers.callStaticMethod(
                                        appStateUtil,
                                        "onPinnedAppStateShouldChange",
                                        packageName,
                                        item === PIN
                                    )
                                } else if (item === REMOVE) {
                                    XposedHelpers.callStaticMethod(
                                        appStateUtil,
                                        "onRecentAppStateShouldChange",
                                        packageName,
                                        false
                                    )
                                }
                                return null
                            }
                        })

                    XposedHelpers.removeAdditionalInstanceField(dropdown, "unknownSource")
                    XposedHelpers.removeAdditionalInstanceField(dropdown, "adapter")
                }
            })
        // add more options to the context menu of unknown sources, including pin/unpin
        XposedHelpers.findAndHookMethod(
            "com.oculus.ocui.OCDropdown",
            lpparam.classLoader,
            "setItems",
            MutableList::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    HookLog.fired("Unknown Sources menu (pin, lock, uninstall)")
                    val unknownSource = XposedHelpers.getAdditionalInstanceField(
                        param.thisObject, "unknownSource"
                    )
                    val adapter =
                        XposedHelpers.getAdditionalInstanceField(param.thisObject, "adapter")
                    if (unknownSource != null && adapter != null) {
                        val packageName =
                            XposedHelpers.callMethod(unknownSource, "getPackageName") as String?
                        val viewModel = XposedHelpers.getObjectField(adapter, "mViewModel")

                        @Suppress("UNCHECKED_CAST") val list = param.args[0] as MutableList<Any>
                        // normally it just has uninstall, so remove it, otherwise it would be at the top
                        list.clear()

                        val appLockHelper = XposedHelpers.callMethod(viewModel, "getAppLockHelper")
                        if (XposedHelpers.callMethod(
                                appLockHelper, "isAppLockFeatureEnabled"
                            ) as Boolean
                        ) {
                            val isLocked = XposedHelpers.callMethod(
                                appLockHelper, "isAppLocked", packageName
                            ) as Boolean
                            list.add(if (isLocked) UNLOCK else LOCK)
                        }

                        // addPinOptionToMenu() expects an App, so create a dummy
                        val builder = XposedHelpers.newInstance(appBuilderClass)
                        XposedHelpers.callMethod(builder, "withPackageName", packageName)
                        XposedHelpers.callMethod(builder, "withEntitlementHash", "00000000")
                        val dummyApp = XposedHelpers.callMethod(builder, "build")

                        list.add(UNINSTALL)

                        XposedHelpers.callStaticMethod(
                            appUtils, "addPinOptionToMenu", dummyApp, viewModel, param.args[0]
                        )
                    }
                }
            })

        }

        safely("unknown apps stay pinned") {
        // always allow unknown apps to stay pinned
        XposedHelpers.findAndHookMethod(
            "com.oculus.panelapp.anytimeui.bar.apps.DynamicAppsViewModel",
            lpparam.classLoader,
            "buildBarAppItemFromPackageName",
            String::class.java,
            String::class.java,
            Boolean::class.javaPrimitiveType,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    HookLog.fired("unknown apps stay pinned")
                    param.args[2] = true
                }
            })

        }

        // Store and Explore as fake apps: off by default. A fake app's Library tile opens the
        // app's old shell panel (com.oculus.store/.PanelService) instead of launching it, and
        // skips the tile's download/update/install action. Store 341 has no PanelService, so
        // with this on the Store tile did nothing (VrShell: "Invalid package info for
        // com.oculus.store", headset bisect 2026-12-14) and Store/Explore could not be
        // downloaded from the Library. The context menu hook below only serves fake apps.
        val storeExploreFake = preferences.getBoolean("store_explore_fake_apps", false)
        if (storeExploreFake) safely("Explore and Store as fake apps") {
        // make them fake apps so they don't have all the context menu options that can't be chosen (such as see details and permissions)
        XposedHelpers.findAndHookMethod(
            $$"com.oculus.vrshell.util.FakeAppUtil$Companion",
            lpparam.classLoader,
            "isFakeAppInLibrary",
            String::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    HookLog.fired("Explore and Store as fake apps")
                    val packageName = param.args[0] as String?
                    when (packageName) {
                        "com.oculus.explore", "com.oculus.store" -> {
                            param.result = true
                        }
                    }
                }
            })

        }

        if (storeExploreFake) safely("Explore and Store context menu") {
        // TODO: why is this even necessary?
        // for some reason, I need this patch for explore and store to even have a context menu
        // but this should happen anyway with the other code
        XposedHelpers.findAndHookMethod(
            "com.oculus.panelapp.library.utils.LibraryAppUtils",
            lpparam.classLoader,
            "hasContextMenu",
            "com.oculus.library.model.App",
            "com.oculus.panelapp.library.LibraryViewModel",
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    HookLog.fired("Explore and Store context menu")
                    val app = param.args[0]
                    if (app != null) {
                        val packageName =
                            XposedHelpers.getObjectField(app, "packageName") as String?
                        if ("com.oculus.explore" == packageName || "com.oculus.store" == packageName) {
                            param.result = true
                        }
                    }
                }
            })

        }

        safely("no permanent dock pins") {
        // remove all pinned apps
        XposedHelpers.findAndHookMethod(
            "com.oculus.panelapp.anytimeui.bar.apps.DynamicAppsViewModel",
            lpparam.classLoader,
            "getPermanentPinnedApps",
            HookLog.constant("no permanent dock pins", LinkedHashMap<Any?, Any?>())
        )
        }

        safely("Explore and Store removable from the dock") {
        val appStateUtil =
            XposedHelpers.findClass("com.oculus.vrshell.util.AppStateUtil", lpparam.classLoader)
        // Explore and Store are also in AppStateUtil's own sets, which Meta's code reads
        // directly (not through the getter): drag-to-remove on the dock checks
        // getUnremovableApps(), a copy made from them at class load. Empty the sets
        // themselves, so a pinned Explore or Store can be dragged off like any other app.
        for (field in listOf("permanentUnremovableApps", "unremovableApps")) {
            @Suppress("UNCHECKED_CAST")
            (XposedHelpers.getStaticObjectField(appStateUtil, field) as MutableSet<String>)
                .removeAll(setOf("com.oculus.store", "com.oculus.explore"))
        }

        }

        safely("device config cache updates switch") {
        XposedHelpers.findAndHookMethod(
            "com.oculus.deviceconfigclient.DeviceConfigClientUtil",
            lpparam.classLoader,
            "shouldUpdateDeviceConfigCache",
            "com.facebook.mobileconfig.factory.MobileConfigValueSource",
            HookLog.constant("device config cache updates switch",
                !preferences.getBoolean(
                    "block_device_config_updates", false
                )
            )
        )

        }

        safely("Guardian off without confirmation") {
        // remove the confirmation dialog when disabling the guardian because it's unnecessary
        XposedHelpers.findAndHookMethod(
            "com.oculus.panelapp.settings.sections.SettingsSystemDeveloperSection",
            lpparam.classLoader,
            "confirmGuardianChange",
            "com.oculus.panelapp.settings.SettingsPanelApp",
            Boolean::class.javaPrimitiveType,
            "com.oculus.panelapp.settings.ui.SettingsToggleActionType",
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    HookLog.fired("Guardian off without confirmation")
                    val settingsManager =
                        XposedHelpers.getObjectField(param.thisObject, "settingsManager")
                    val previousValue = XposedHelpers.callMethod(
                        settingsManager, "getBoolean", "guardian_paused", false
                    ) as Boolean
                    XposedHelpers.callMethod(
                        settingsManager, "setBoolean", "guardian_paused", !previousValue
                    )
                    param.result = null
                }
            })

        }

        safely("hidden Guardian settings") {
        val GUARDIAN_CONFIG_SHOW_DEBUG_UI_TOGGLE = 0x1d

        // enable secret guardian settings
        XposedHelpers.findAndHookMethod(
            "com.oculus.common.guardian.GuardianModule",
            lpparam.classLoader,
            "getGuardianConfigValue",
            Int::class.javaPrimitiveType,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    HookLog.fired("hidden Guardian settings")
                    val key = param.args[0] as Int
                    if (key == GUARDIAN_CONFIG_SHOW_DEBUG_UI_TOGGLE) {
                        param.result = 1.0f
                    }
                }
            })

        }

        safely("no Unknown Sources warning") {
        // hide the unknown sources warning
        val itemTypeClass = XposedHelpers.findClass(
            $$"com.oculus.panelapp.library.models.LibraryItem$ItemType", lpparam.classLoader
        )
        val headerUnknownSourcesEnum =
            XposedHelpers.getStaticObjectField(itemTypeClass, "HEADER_UNKNOWN_SOURCES")
        XposedHelpers.findAndHookMethod(
            "com.oculus.panelapp.library.LibraryViewModel",
            lpparam.classLoader,
            "addUnknownSources",
            MutableList::class.java,
            object : XC_MethodHook() {
                @Throws(Throwable::class)
                override fun afterHookedMethod(param: MethodHookParam) {
                    HookLog.fired("no Unknown Sources warning")
                    val resultList = param.result as MutableList<*>

                    val iterator: MutableIterator<*> = resultList.iterator()
                    while (iterator.hasNext()) {
                        val item = iterator.next()
                        if (item != null) {
                            val itemType = XposedHelpers.callMethod(item, "getItemType")
                            if (itemType == headerUnknownSourcesEnum) {
                                iterator.remove()
                            }
                        }
                    }
                }
            })

        }

        safely("all shell features") {
        // enable all shell features, except controlBar-v1: it says whether VrShell draws a
        // control bar under this panel, which rounds the panel's bottom corners. Panels with
        // it round only their top corners (QuickSettingsPanelApp, DestinationUiPanelApp);
        // forced on inside VR apps, where VrShell draws none, their bottom corners were square.
        XposedHelpers.findAndHookMethod(
            "com.oculus.vrshell.panels.ShellFeatureSets",
            lpparam.classLoader,
            "hasFeature",
            String::class.java,
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    HookLog.fired("all shell features")
                    if (param.args[0] == "controlBar-v1") {
                        // What VrShell really sent, once per panel, to check this on a headset.
                        if (XposedHelpers.getAdditionalInstanceField(param.thisObject, "qeLogged") == null) {
                            XposedHelpers.setAdditionalInstanceField(param.thisObject, "qeLogged", true)
                            XposedBridge.log("QuestEnhancer/Shell: VrShell features ${XposedHelpers.getObjectField(param.thisObject, "mShellFeatureSets")}, control bar: ${param.result}")
                        }
                        return
                    }
                    param.result = true
                }
            }
        )

        }

        safely("dock apps without login") {
        // remove local account restrictions
        XposedHelpers.findAndHookMethod(
            "com.oculus.panelapp.anytimeui.bar.apps.BarAppItem",
            lpparam.classLoader,
            "getAppRequiresLogin",
            HookLog.constant("dock apps without login", false)
        )
        }

        safely("SystemUX configuration flags") {
        XposedHelpers.findAndHookConstructor(
            "com.oculus.common.systemuxconfig.SystemUXConfiguration",
            lpparam.classLoader,
            $$"com.oculus.common.systemuxconfig.SystemUXConfiguration$Builder",
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    HookLog.fired("SystemUX configuration flags")
                    buildList {
                        addAll(
                            listOf(
                                "canDefaultApplicationBeRestarted",
                                "hasAuiNotificationsTab",
                                "isBrowserAppTileInLibraryVisible",
                                "isCaptureSectionVisible",
                                "isCastingButtonVisible",
                                "isEnterLocalAccountModeSettingVisible",
                                "isEventsAppTileInLibraryVisible",
                                "isExitLocalAccountModeSettingVisible",
                                "isGuardianUIEnabled",
                                "isOCMSFetchAppsEnabled",
                                "isPermitMultiUserAccountsUIEnabled",
                                "isWifiEditable",
                                "supports3DoFAppsLibrary",
                                "supportsDogfoodHub",
                                "supportsFitAndFocus"
                            )
                        )
                        if (preferences.getBoolean(
                                "hide_uninstalled_apps", false
                            )
                        ) add("isOnlyDisplayInstalledAppsInLibraryEnabled")
                    }.forEach {
                        XposedHelpers.setBooleanField(param.thisObject, it, true)
                    }
                }
            })

        }

        safely("battery icon range") {
        // prevents a crash when battery level is higher than 100% or lower than 0%, this cannot happen normally but I'm fixing it anyway
        XposedHelpers.findAndHookMethod(
            "com.oculus.common.status.StatusViewModel",
            lpparam.classLoader,
            "getBatteryIcon",
            Float::class.javaPrimitiveType,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    HookLog.fired("battery icon range")
                    val level = param.args[0] as Float
                    if (level > 1.0f) {
                        param.args[0] = 1.0f
                    } else if (level < 0.0f) {
                        param.args[0] = 0.0f
                    }
                }
            })

        }

        safely("dock debug bar switch") {
        XposedHelpers.findAndHookMethod(
            "com.oculus.panelapp.anytimeui.AnytimeUIAndroidPanelApp",
            lpparam.classLoader,
            "isDebugBarEnabled",
            HookLog.constant("dock debug bar switch", preferences.getBoolean("enable_dock_debug_bar", false))
        )

        // The debug bar slides out to the left of the status area, but Meta widens the dock's
        // window for it by only 140 (IA dock) or 192, and the bar's contents stay centred, so half
        // of that lands on each side and the debug bar is cut off on the left. Widen it again by
        // the same amount when the debug bar is on.
        if (preferences.getBoolean("enable_dock_debug_bar", false)) safely("dock debug bar width") {
            XposedHelpers.findAndHookMethod(
                "com.oculus.panelapp.anytimeui.AnytimeUIAndroidPanelApp",
                lpparam.classLoader,
                "getBarViewWidth",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val ia = XposedHelpers.callMethod(param.thisObject, "isAuiIAUpdateEnabled") as Boolean
                        param.result = (param.result as Int) + if (ia) 140 else 192
                    }
                })
        }

        // With the newer dock layout (oculus_sysux_aui_ia_update, which Accountless fixes
        // forces on), Meta opens the debug bar from a hover listener on the profile button's
        // hit target; with the older layout it sits on the whole status area. Since the newer
        // layout, the profile opens on stray trigger releases while the debug bar is on.
        // Put the listener back where the older layout had it, and leave the profile button
        // alone.
        if (preferences.getBoolean("enable_dock_debug_bar", false)) safely("debug bar hover") {
            XposedHelpers.findAndHookMethod(
                "com.oculus.panelapp.anytimeui.bar.BarView",
                lpparam.classLoader,
                "initializeDebugBar",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        HookLog.fired("debug bar hover")
                        val panelApp = XposedHelpers.getObjectField(param.thisObject, "mPanelApp") ?: return
                        val status = XposedHelpers.getObjectField(param.thisObject, "mStatusView") as? View ?: return
                        if (!(XposedHelpers.callMethod(panelApp, "isAuiIAUpdateEnabled") as Boolean)) return
                        val delegator = XposedHelpers.callMethod(status, "getSystemStatusBindingDelegator")
                        val profile = XposedHelpers.callMethod(delegator, "getProfileButtonHitTarget") as View
                        val listener = XposedHelpers.callMethod(profile, "getOnHoverListener") as? View.OnHoverListener
                            ?: return
                        profile.setOnHoverListener(null)
                        status.setOnHoverListener(listener)
                        XposedBridge.log("QuestEnhancer/Dock: debug bar opens from the status area, not the profile button")
                    }
                })
        }
        }
    }

    /** Installs one hook (or one group that only works whole) so that a failure loses only
     *  that hook, keeps Meta's own behaviour there, and says so in one line. */
    private fun safely(label: String, block: () -> Unit) {
        try {
            block()
            XposedBridge.log("QuestEnhancer: $label: installed")
        } catch (t: Throwable) {
            XposedBridge.log("QuestEnhancer: $label: NOT installed: $t")
        }
    }

    companion object {
        private val TAG = "MainHook"

        private val TARGET_PACKAGES = setOf<String?>("com.oculus.systemux")

        // Methods QuestEnhancer hooks, watched by HookStats when debug.qe.hook_stats is 1.
        // Constructors and one-time setup hooks are left out.
        private val SYSTEMUX_STATS = listOf(
            "com.oculus.deviceconfigclient.DeviceConfigClient#getBoolean",
            "com.oculus.deviceconfigclient.DeviceConfigClient#getDeviceBoolean",
            "com.oculus.deviceconfigclient.DeviceConfigClient#getDouble",
            "com.oculus.deviceconfigclient.DeviceConfigClient#getDeviceDouble",
            "com.oculus.deviceconfigclient.DeviceConfigClient#getLong",
            "com.oculus.deviceconfigclient.DeviceConfigClient#getDeviceLong",
            "com.oculus.deviceconfigclient.DeviceConfigClient#getString",
            "com.oculus.deviceconfigclient.DeviceConfigClient#getDeviceString",
            "com.oculus.deviceconfigclient.DeviceConfigClientUtil#shouldUpdateDeviceConfigCache",
            "com.oculus.vrshell.panels.ShellFeatureSets#hasFeature",
            "com.oculus.panelapp.anytimeui.bar.apps.BarAppItem#getAppRequiresLogin",
            "com.oculus.common.status.StatusViewModel#getBatteryIcon",
            "com.oculus.common.guardian.GuardianModule#getGuardianConfigValue",
            "com.oculus.panelapp.anytimeui.AnytimeUIAndroidPanelApp#isDebugBarEnabled",
            "com.oculus.panelapp.quicksettings.QuickSettingsViewModel#getCanChangeDateTime",
            "com.oculus.panelapp.settings.ui.AndroidSettingsViewModel#isInternal",
            "com.oculus.ocui.OCDropdown#setItems",
            "com.oculus.panelapp.library.LibraryViewModel#addUnknownSources",
            "com.oculus.panelapp.library.LibraryViewModel#getItems",
            "com.oculus.panelapp.library.utils.LibraryAppUtils#hasContextMenu",
            "com.oculus.panelapp.library.utils.LibraryFakeAppUtils#getFakeAppsForLibrary",
            "com.oculus.panelapp.library.adapters.LibraryContentAdapter#loadImage",
            "com.oculus.panelapp.library.fetchers.LibraryUnknownSourcesFetcher#fetchAppsSync",
            "com.oculus.vrshell.util.FakeAppUtil${'$'}Companion#isFakeAppInLibrary",
            "com.oculus.vrshell.util.UnknownSourcesUtil${'$'}Companion#getUnknownSources",
            "com.oculus.vrshell.util.AppStateUtil#getPermanentUnremovableApps",
            "com.oculus.vrshell.util.AppStateUtil#onPinnedAppStateChanged",
            "com.oculus.libraryapi.OVRLibrary#getAllApps",
            "com.oculus.libraryapi.OVRLibrary#getApp",
            "com.oculus.panelapp.anytimeui.bar.apps.DynamicAppsViewModel#buildBarAppItemFromPackageName",
            "com.oculus.panelapp.anytimeui.bar.apps.DynamicAppsViewModel#getPermanentPinnedApps",
            "com.oculus.panelapp.anytimeui.bar.apps.DynamicAppsViewModel#getDefaultPinnedApps",
            "com.oculus.panelapp.anytimeui.bar.apps.DynamicAppsViewModel#initializePinnedApps",
            "com.oculus.panelapp.anytimeui.bar.apps.DynamicAppsViewModel#writeAppListPrefValue",
        )

        private val HORIZON_STATS = listOf(
            "org.webrtc.MediaCodecVideoEncoder#setRates",
            "org.webrtc.MediaCodecVideoEncoder#encodeTexture",
            "org.webrtc.MediaCodecVideoEncoder#initEncode",
            "android.media.MediaCodec#configure",
            "android.opengl.GLES20#glClear",
            "com.oculus.horizon.platformplugin.PlatformPluginManager#nativeStopLiveStreaming",
        )

        // settings options to enable, including secret settings
        // you can always turn them off so just enable everything
        // Account-only flags SystemUX reads for features that work on the headset itself.
        // Meta's server sends these only to a signed-in account (all were true in an account's
        // SystemUX DeviceConfigCache, 2026-11-29); without one they read false. Account
        // services (parties, Messenger, Assistant, cloud backup, surveys) are left out.
        private val ACCOUNTLESS_FLAGS = mapOf(
            // Pin/Unpin in the Library, and the dock loading saved pins at start
            // (LibraryViewModel.isPinningFeatureEnabled, DynamicAppsViewModel.initializePinnedApps)
            "oculus_systemux:oculus_sysux_aui_bar_customization" to true,
            // the current dock layout (AnytimeUIAndroidPanelApp: narrower bar, 68 high, BarLayoutUtil)
            "oculus_systemux:oculus_sysux_aui_ia_update" to true,
            // larger touch areas on the control bar buttons (ControlBarViewModel.isHitSlopEnabled)
            "oculus_systemux:oculus_systemux_controlbar_hitslop_buttons" to true,
            // text labels under the Quick Settings buttons (QuickSettingsViewModel.getButtonLabelsEnabled)
            "oculus_systemux:oculus_quick_settings_button_labels_toggle" to true,
            // a notification toast stays while pointed at (AnytimeUIAndroidPanelApp.onHoverEnter/Exit)
            "oculus_notifications:toast_hover_pause_available" to true,
            // notifications grouped in the feed (NotificationFeedView mGroupNotifs)
            "oculus_notifications:vr_notif_feed_group" to true,
            // Library: tile move animations
            "oculus_systemux:oculus_sysux_library_animations" to true,
            // Files: videos open in the immersive player (FileViewerPanelApp)
            "oculus_mobile_system_utilities:oculus_systemux_fileviewer_use_immersive_player" to true,
            // Files: back from a preview returns to the share panel (FileViewerViewModel)
            "oculus_mobile_core_2022:enable_file_preview_back_to_share_panel" to true,
            // Storage settings also list apps halfway through an update (SettingsDeviceStorageSection)
            "oculus_shared_core:oculus_ocms_enable_in_place_installs" to true,
            // no party lookups for Launch Together in the Library: they need an account
            // (LibraryCopresenceHelper.initLaunchTogether)
            "oculus_shared_systemshell:disable_copresent_library_and_prelaunch" to true,
        )

        private val HAND_TRACKING_FLAGS = setOf(
            "oculus_systemux:oculus_mobile_hand2_override",
            "oculus_systemux:oculus_mobile_enable_hand_emulation_of_controllers",
            "oculus_systemux:oculus_mobile_double_tap_hand_autotransition",
        )

        private val SYSTEMUX_SETTINGS_PAGES = setOf(
            "oculus_systemux:oculus_developer", // developer mode, important
            "oculus_systemux:oculus_mobile_settings_app_library_section",
            "oculus_systemux:oculus_settings_connected_services_section",
            "oculus_systemux:oculus_settings_discord_connection_section_item",
            "oculus_systemux:oculus_mobile_settings_use_test_environments",
            "oculus_systemux:oculus_settings_security_browser_password_manager_enabled",
            "oculus_systemux:oc_assistant_weather_enable_wea_1zg7",
            "oculus_systemux:oc_arcata_privacy_settings",
            "oculus_systemux:oc_timeedit",
            "vr_youth_platform:break_time_feature_enabled",
            "oculus_systemux:oculus_mobile_boost_your_height",
            "oculus_systemux:oculus_mobile_swap_controller_thumbsticks",
            "oculus_systemux:oculus_mobile_double_tap_hand_autotransition",
            "oculus_systemux:oculus_ax_setting_controller_settings_calibration",
            "oculus_systemux:oculus_ax_setting_controller_settings_up_angle",
            "oculus_systemux:vrs_rewind_enabled",
            "oculus_systemux:oculus_ax_setting_audio_balance",
            "oculus_systemux:oc_accessibility_closed_captions",
            "oculus_systemux:oculus_ax_setting_display_contrast",
            "oculus_systemux:oculus_ax_setting_mono_audio",
            "oculus_systemux:oculus_ax_text_to_speech",
            "oculus_systemux:oc_assistant_accessibil_voice_cont_0oaz",
            "oculus_systemux:oculus_ax_voice_controller_click_on_dwell",
            "oculus_systemux:accessibility_lying_down_mode",
            "oculus_systemux:oculus_sysux_app_lock_settings_section",
            "oculus_systemux:oculus_ocui_display_theme_setting_visible",
            "oculus_systemux:oc_assistant_keyboard_fl",
            "oculus_systemux:oc_assistant_keyboard_dictation_fl",
            "oculus_systemux:oc_assistant_keyboard_fl_new_setting_enabled",
            "oculus_systemux:oc_assistant_dictation_fl_new_setting_enabled",
            "oculus_shared_systemshell:oculus_vrshell_keyboard_qe_autocorrect",
            "oculus_systemux:assistant_exclusive_mic_hack",
            "oculus_systemux:xros_audio_assist_desk_mode",
            "oculus_systemux:assistant_oculus_doubletap_setting",
            "oculus_systemux:in_app_assistant_on_oculus",
            "oculus_systemux:assistant_oculus_response_setting",
            "oculus_systemux:oc_assistant_tts_selection",
            "oculus_systemux:assistant_view_commands_on_oculus",
            "oculus_systemux:oc_assistant_voice_transcripts_storage",
            "oculus_systemux:oc_assistant_wakeword_enabled",
            "oculus_casting:capture_settings_section",
            "oculus_systemux:oculus_configurable_mtp_dialog",
            "oculus_systemux:oculus_mobile_guardian_surface_creation_gk",
            "oculus_systemux:oculus_sysux_direct_touch_setting",
            "oculus_systemux:oculus_mobile_guardian_mr_desk_gk",
            "oculus_systemux:xros_audio_enable_background_audio_playback",
            "oculus_systemux:oculus_mobile_hand2_override",
            "oculus_systemux:oculus_mobile_enable_hand_emulation_of_controllers",
            "oculus_systemux:oculus_settings_idle_shutdown_enabled",
            "oculus_systemux:oculus_intrusion_detection",
            "oculus_casting:meta_quest_camera_panel_enabled",
            "oculus_casting:camera_panel_take_photo_icon_enabled",
            "oculus_systemux:oculus_controllers_key_mapping",
            "oculus_systemux:oculus_vrshell_remote_tracked_keyboard_setting",
            "oculus_systemux:oculus_guardian_room_capture",
            "oculus_systemux:oculus_settings_help_center",
            "oculus_systemux:oculus_quick_settings_oculus_move_toggle",
            "oculus_notifications:vr_auto_dnd",
            "oculus_notifications:vr_pwa_notif_settings",
            "oculus_casting:livestream_setting_dialog_enabled",
            "oculus_systemux:oculus_customizable_environments_gating",
            "oculus_systemshell:parsu_enable_horizon_vr_settings",
            "oculus_systemux:oculus_vrshell_direct_interaction_enabled",
            "oculus_systemux:oculus_quick_settings_display_mode_switch_button",
            "oculus_systemux:oculus_vrshell_physical_keyboard_layout_settings",
            "oculus_systemux_phone_notifications:feed_tab_enabled",
            "oculus_systemux:oculus_quest_profile_sharing",
            "oculus_guardian:oculus_guardian_reality_tuner_slider",
            "oculus_systemux:oculus_settings_virtual_workspace_section_enabled"
        )
        private val SYSTEMUX_OPTIONS = mapOf(
            "oculus_systemux:assistant_on_oculus" to true, // TODO: MAKE THIS CONFIGURABLE IN CASE PEOPLE DON'T WANT THE ASSISTANT
            "oculus_systemux:oculus_sysux_aui_bar_apps_history" to true, // TODO: maybe make this configurable in case they don't like history
            "oculus_systemux:oculus_sysux_back_button" to true, // TODO: make this configurable, enables back button for non-VR apps
            "oculus_systemux:oculus_gls" to true, // enable AR simulation mode
            "oculus_systemux:oculus_systemux_destination_ui_persistent_invite_button" to true,
            "oculus_systemux:oculus_sysux_aui_bar_3d_apps" to true, // allows 3D apps to appear on recents, not sure why this is configurable
            "oculus_systemux:oculus_sysux_aui_bar_customization_drag" to true, // allows customizing drag-and-drop
            // (the four account-only UI flags from #29 now live in ACCOUNTLESS_FLAGS, under the Accountless-fixes switch)
            "oculus_identity_local_account_mode:local_account_display_local_apps" to true, // shows all apps in local account mode
            "oculus_systemux:oculus_mobile_aui_v2_qp_killswitch" to true, // AD BLOCKER!  YAY!
            "oculus_systemux:oculus_social_party_fb_upsell" to false, // blocks some of it begging you to get a Facebook account
            "oculus_shared_social:simile_social_blocking_upsell" to false, // also blocks some of it begging you to get a Facebook account
            "oculus_systemux:aui_show_unknown_sources_in_dynamic_app_bar" to true, // allows unknown sources to be pinned, but doesn't actually work and gets cleared on boot, along with not showing up in the context menu.  this module fixes it and adds them to the context menu.
            "oculus_systemux:oculus_sysux_aui_bar_history_remove_from_recent" to true, // allows removing from recent
            "oculus_systemux:settings_security_section_twilight_reauth_enabled" to false, // prevents the companion app from requiring reauthentication
            "arvr_social_identity:vr_allow_follow_requests_to_follow_back" to true, // allows you to follow back someone who followed you
            "arvr_social_identity:vr_profile_follow_request_entry_point_enabled" to true, // allows you to view follow requests in the first place
            "arvr_social_identity:vr_follower_perform_optimistic_updates" to true, // causes following to immediately update instead of waiting for the server, optional
            "arvr_social_identity:vr_profile_mutual_context_follow_request" to true, // shows mutual connections in other people's profiles
            "oculus_shared_social:vr_travel_invites_v2_enabled" to true, // allows others to be invited inside the in-game pause menu, optional
            "oculus_shared_social:messaging_notif_badge_data_source" to true, // TODO: figure this out
            "oculus_shared_social:numeric_badge_for_unread_messages" to true, // Messenger shows a numeric count for unread messages instead of a dot, optional
            "oculus_systemux:oculus_sysux_active_app_indicator_improvements" to true, // improves the app indicator, no reason to disable
            "oculus_systemux:quest_expanded_toast_buttons" to true, // unused
            "oculus_systemux:oc_assistant_enable_ww_gen_two" to true, // TODO: investigate this more, it seems to prevent rebooting when switching wake words among other things
            "oculus_systemux:oculus_enable_ari" to true, // enables VR Air Bridge support
            "oculus_mobile_core_2022:enable_resumable_upload" to true,
            "oculus_mobile_core_2022:enable_camera_panel_status_update" to true,
            "oculus_shared_systemshell:oculus_vrshell_enable_test_keyboards" to true, // allows keyboards from apps marked as test to be selected
            "oculus_systemux:oculus_fitness_tracking_dogfooding" to true, // TODO: figure this out
            // healthtech_oculus:health_payer_project_enabled and oculus_casting:vr_camera_ignore_allowlist
            // moved below, under their own switches (they gate real data/camera behaviour). See the
            // "privacy-sensitive forced flags" block after the SYSTEMUX_OPTIONS puts.
            "oculus_notifications:show_vr_notif_inspector" to true, // TODO: make this configurable, it's a debug feature
            // TODO: figure these out
            "oculus_shared_reactvr_apps:oculus_pc_allow_mirroring_application_passthrough" to true,
            "oculus_shared_reactvr_apps:oculus_video_allow_screen_capture" to true,
            "oculus_shared_reactvr_apps:oculus_pc_link_allow_unknown_sources" to true,
            "oculus_systemux:oc_is_social_notif_inline_cta_enabled" to true, // allows doing certain actions directly from the notification
            "oculus_systemux:oculus_ocms_enable_force_uninstall" to true, // if an app gets stuck while installing, this lets you abort it
            "oculus_systemux:oculus_sysux_library_prioritize_downloads" to true, // allows manually prioritizing downloads
            "oculus_shared_reactvr_apps:oculus_living_room_enable_copresence" to true,
            "oculus_casting:meta_quest_camera_panel_enabled" to true,
            "oculus_casting:camera_panel_take_photo_icon_enabled" to true,
            "oculus_shared_social:oculus_parties_enable_aui_mic_switcher_controls" to true,
            "oculus_shared_social:oculus_parties_enable_auto_mic_mixing" to false,
            "oculus_systemux:oculus_systemux_library_show_unknown_sources_for_copresence" to true, // allows you to choose unknown sources for coprescense
            // oculus_shared_core:is_trusted_user moved below, under the "Report as a trusted user" switch.
            "oculus_systemux:oculus_party_per_person_mute" to true,
            "oculus_systemux:oculus_sysux_phone_notifs_iconography" to true, // shows custom icons for phone notifications
            "arvr_social_identity:simile_follow_request_banner_enabled" to true
            // misc
//            "oculus_social_platform_deviceconfig:oc_ask_to_join" to true,
//            "oculus_social_platform_deviceconfig:messenger_vr_disable_static_reply" to false,
//            "oculus_social_platform_deviceconfig:messenger_in_vr_audio_messages" to true,
//            "oculus_social_platform_deviceconfig:oculus_vr_messenger_calling_ignore_signature" to true,
//            "oculus_social_platform_deviceconfig:oculus_vr_messenger_calling_turn_on_ux_logging" to false,
//            "oculus_social_platform_deviceconfig:oc_assistant_enable_static_replies_on_message_older_than_1_day" to true,
//            "oculus_social_platform_deviceconfig:oc_assistant_enable_static_replies_on_new_thread_only" to false,
//            "oculus_social_platform_deviceconfig:messenger_vr_reply_features" to true,
//            "oculus_social_platform_deviceconfig:messenger_in_vr_send_reactions" to true,
//            "oculus_social_platform_deviceconfig:messenger_vr_should_show_chat_settings" to true,
//            "oculus_social_platform_deviceconfig:oculus_vr_messenger_calling_show_home_destination" to true,
//            "oculus_social_platform_deviceconfig:messenger_vr_start_party_entrypoint" to true,
//            "oculus_social_platform_deviceconfig:vr_messenger_unsend_message" to true,
//            "oculus_social_platform_deviceconfig:messenger_vr_reply_message" to true,
//            "oculus_social_platform_deviceconfig:mivr_app_split" to true,
//            "oculus_social_platform_deviceconfig:mivr_image_send" to true,
//            "oculus_social_platform_deviceconfig:mivr_oc_communicator" to true,
//            "oculus_social_platform_deviceconfig:mivr_oc_communicator_features" to true,
//            "oculus_social_platform_deviceconfig:mivr_oc_communicator_read" to true,
//            "oculus_social_platform_deviceconfig:mivr_oc_communicator_write" to true,
//            "oculus_social_platform_deviceconfig:mivr_oc_communicator_message_requests" to true,
//            "oculus_social_platform_deviceconfig:mivr_oc_communicator_thread_type_debug_only" to false,
//            "oculus_social_platform_deviceconfig:mivr_oc_communicator_image_send" to true,
//            "oculus_social_platform_deviceconfig:enable_mivr_oc_communicator_call" to true,
//            "oculus_social_platform_deviceconfig:mivr_tti_measurement" to false,
//            "oculus_social_platform_deviceconfig:oc_chat_add_friend_button" to true,
//            "oculus_social_platform_deviceconfig:oc_chat_navigate_to_profile_from_chat_icon" to true,
//            "oculus_shared_social:system_copresence_version_gates" to true,
//            "oculus_shared_reactvr_apps:oculus_living_room_enable_copresence" to true,
//            "oculus_social_platform_deviceconfig:oculus_parties_show_edit_avatar_shortcut_in_participant_list" to true,
//            "oculus_shared_social:oculus_parties_enable_aui_mic_switcher_controls" to true,
//            "oculus_social_platform_deviceconfig:oculus_parties_invite_from_fb_entrypoint" to true,
//            "oculus_social_platform_deviceconfig:oculus_party_debug_menu" to true,
//            "oculus_social_platform_deviceconfig:enabled_1to1_chat_entrypoint_button_for_invitees_in_party_view" to true,
//            "oculus_social_platform_deviceconfig:oculus_party_enable_profile_and_friend_actions" to true,
//            "oculus_social_platform_deviceconfig:rp_vr_is_call_transfer_enabled" to true,
//            "oculus_social_platform_deviceconfig:roster_invite_dialog_add_friend_button_state" to true
        )
        private val SYSTEMUX_OPTIONS_STRING = mapOf(
            // requires opt in before auto syncing local headset recordings and screenshots!
            // valid options are "opt-in", "opt-out" and "none" (which hides the setting and force enables it)
            "oculus_mobile_core_2022:vr_auto_sync_nux_option" to "opt-in"
        )
        private val SYSTEMUX_OPTIONS_DOUBLE = mapOf(
            "oculus_shared_systemshell:oculus_copresence_environment_loading_fake_progress_millis" to 0.0 // for some reason, they want there to be a fake loading bar when a copresence environment that's already installed is loaded, why?!
        )
    }
}
