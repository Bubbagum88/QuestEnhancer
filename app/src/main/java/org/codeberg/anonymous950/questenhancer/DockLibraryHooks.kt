package org.codeberg.anonymous950.questenhancer

import android.content.Context
import android.content.pm.ApplicationInfo
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * Dock and Library tweaks, after LucentW's systemux-accountless (Quest 1, v50),
 * done as hooks instead of a patched SystemUX.apk:
 *
 * 1. Up to [maxPinned] pinned apps on the dock (5 to 10, the Manager's "Dock pins"
 *    slider) instead of Meta's hard-coded 5.
 * 2. No default apps (Messenger, Share) put on an empty dock, and removing the last
 *    pinned app no longer crashes SystemUX.
 * 3. Library without a Meta account: when Meta's app service (OCMS) knows no apps,
 *    the locally installed apps are listed instead, with their own icons. With an
 *    account nothing changes (sideloads stay in Unknown Sources, where MainHook
 *    adds Pin/Unpin).
 */
object DockLibraryHooks {
    private const val TAG = "QuestEnhancer/Dock"
    const val STOCK_PINNED = 5
    const val MOST_PINNED = 10

    @Volatile
    private var maxPinned = MOST_PINNED
    private const val PINNED_PREF_KEY = "aui_bar_apps_pinned"

    private const val DYNAMIC_APPS_VM = "com.oculus.panelapp.anytimeui.bar.apps.DynamicAppsViewModel"
    private const val OVR_LIBRARY = "com.oculus.libraryapi.OVRLibrary"
    private const val UNKNOWN_SOURCES_UTIL = $$"com.oculus.vrshell.util.UnknownSourcesUtil$Companion"
    private const val DYNAMIC_APPS_UTIL = "com.oculus.panelapp.anytimeui.utils.DynamicAppsUtil"
    private const val FAKE_APP_UTIL = "com.oculus.vrshell.util.FakeAppUtil"
    private const val APP = "com.oculus.library.model.App"
    private const val APP_EDITOR = "com.oculus.library.model.App\$Editor"

    // The docks' view models that are alive, oldest first. SystemUX runs one dock per
    // AnytimeUI panel: the home one, and an overlay one inside VR apps (with
    // dynamicDockInOverlay-v1, which MainHook's hasFeature turns on, it shows the pins too).
    private val liveDocks = java.util.Collections.synchronizedList(ArrayList<Any>())

    // A live dock, for the pinned count AppStateUtil reports. All docks hold the same pins.
    private val dockViewModel: Any? get() = synchronized(liveDocks) { liveDocks.lastOrNull() }

    // The Libraries' app fetchers that are alive (the home Library, and one inside a VR app).
    private val liveLibraries = java.util.Collections.synchronizedList(ArrayList<Any>())
    private const val LIBRARY_ORCHESTRATOR = "com.oculus.panelapp.library.fetchers.LibraryAppsOrchestrator"

    // Set while our own code (or Meta's unknown-sources scan) needs OCMS's real list.
    private val rawOcms = ThreadLocal<Boolean>()

    // What the last raw OCMS read on this thread returned: was it empty?
    private val lastOcmsEmpty = ThreadLocal<Boolean>()

    // Did OCMS know no apps at its last read? (No Meta account.)
    @Volatile
    private var accountless = false

    @Volatile
    private var loggedState = false

    /** Is a Meta account on the headset? (`dumpsys account` shows it as type com.oculus.) */
    private fun hasMetaAccount(context: Context): String = try {
        android.accounts.AccountManager.get(context).getAccountsByType("com.oculus").isNotEmpty().toString()
    } catch (t: Throwable) {
        "unknown ($t)"
    }

    fun install(cl: ClassLoader, pins: Int = MOST_PINNED) {
        maxPinned = pins.coerceIn(STOCK_PINNED, MOST_PINNED)
        hook("pin cap") { hookPinCap(cl) }
        hook("default pins") { hookDefaultPins(cl) }
        hook("last pin removed") { hookLastPinRemoved(cl) }
        hook("docks in sync") { hookDocksInSync(cl) }
        hook("dock width") { hookDockWidth(cl) }
        hook("status area width") { hookStatusWidth(cl) }
        hook("accountless library") { hookAccountlessLibrary(cl) }
    }

    private fun hook(name: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            // One missing method must not take the other tweaks (or SystemUX) down.
            XposedBridge.log("$TAG: $name not installed: $t")
        }
    }

    private fun pinnedCount(): Int {
        val vm = dockViewModel ?: return 0
        val pinned = XposedHelpers.callMethod(vm, "getPinnedApps") as Map<*, *>
        return pinned.size
    }

    // --- 1. pinned cap --------------------------------------------------------------
    private fun hookPinCap(cl: ClassLoader) {
        val vmClass = XposedHelpers.findClass(DYNAMIC_APPS_VM, cl)
        XposedBridge.hookAllConstructors(vmClass, object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                liveDocks.add(param.thisObject)
            }
        })

        // At SystemUX start the saved pins are read in full (stock caps only when saving).
        // Over the cap (the Dock pins slider was lowered): keep the first ones that fit,
        // unpin the rest, and save the shorter list.
        XposedHelpers.findAndHookMethod(vmClass, "initializePinnedApps", object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                @Suppress("UNCHECKED_CAST")
                val pinned = XposedHelpers.callMethod(param.thisObject, "getPinnedApps") as LinkedHashMap<String, Any?>
                if (pinned.size <= maxPinned) return
                val kept = LinkedHashMap<String, Any?>()
                for ((pkg, item) in pinned) if (kept.size < maxPinned) kept[pkg] = item
                XposedHelpers.callMethod(param.thisObject, "setPinnedApps", kept)
                XposedHelpers.callMethod(param.thisObject, "writeAppListPrefValue",
                    ArrayList(kept.keys), PINNED_PREF_KEY, maxPinned)
                XposedBridge.log("$TAG: ${pinned.size} pins over the cap of $maxPinned, unpinned ${pinned.keys - kept.keys}")
            }
        })

        // The saved list is cut to the cap passed here (5).
        XposedHelpers.findAndHookMethod(
            vmClass, "writeAppListPrefValue",
            java.util.List::class.java, String::class.java, Int::class.javaPrimitiveType,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (param.args[1] != PINNED_PREF_KEY) return
                    param.args[2] = maxPinned
                    // Diagnostic: who saves pins, and how many.
                    XposedBridge.log("$TAG: saving ${(param.args[0] as List<*>).size} pins (cap $maxPinned, " +
                        "${liveDocks.size} docks, dock ${System.identityHashCode(param.thisObject)})")
                }
            })

        // Pin requests from the Library menu: "size < 5" decides between add and remove.
        XposedHelpers.findAndHookMethod(
            $$"$$DYNAMIC_APPS_VM$initializeAppStateObserver$1", cl,
            "onPinnedAppStateShouldChange",
            String::class.java, Boolean::class.javaPrimitiveType,
            object : XC_MethodReplacement() {
                override fun replaceHookedMethod(param: MethodHookParam): Any? {
                    val vm = XposedHelpers.getObjectField(param.thisObject, "this$0")
                    val pinned = XposedHelpers.callMethod(vm, "getPinnedApps") as Map<*, *>
                    val pkg = param.args[0] as String
                    if (param.args[1] as Boolean && pinned.size < maxPinned) {
                        XposedHelpers.callMethod(vm, "addPinnedApp", pkg)
                    } else {
                        XposedHelpers.callMethod(vm, "removePinnedApp", pkg)
                    }
                    return null
                }
            })

        // "Dock is full" (greys out Pin in the Library) is reported as "size == 5".
        XposedHelpers.findAndHookMethod(
            "com.oculus.vrshell.util.AppStateUtil", cl, "onPinnedAppStateChanged",
            String::class.java, Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (param.args[1] as Boolean && dockViewModel != null) {
                        param.args[2] = pinnedCount() >= maxPinned
                    }
                }
            })
    }

    // --- 2. no default pins ---------------------------------------------------------
    private fun hookDefaultPins(cl: ClassLoader) {
        XposedHelpers.findAndHookMethod(
            DYNAMIC_APPS_VM, cl, "getDefaultPinnedApps",
            object : XC_MethodReplacement() {
                override fun replaceHookedMethod(param: MethodHookParam): Any = LinkedHashMap<Any?, Any?>()
            })
    }

    // --- 2b. the last pin removed ----------------------------------------------------
    // removePinnedApp saves the remaining pins as kotlin's toList(pinnedApps.keys) cast to
    // a MutableList. With no pins left toList returns kotlin's EmptyList, which is not a
    // MutableList, and the cast throws ClassCastException: SystemUX crashes. Stock never
    // gets there (Explore and Store are always pinned); we take those away
    // (getPermanentPinnedApps in MainHook). Everything else removePinnedApp does has run
    // before the cast, so only the save and its last line are left: do those here.
    private fun hookLastPinRemoved(cl: ClassLoader) {
        XposedHelpers.findAndHookMethod(DYNAMIC_APPS_VM, cl, "removePinnedApp", String::class.java,
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (param.throwable !is ClassCastException) return
                    val pinned = XposedHelpers.callMethod(param.thisObject, "getPinnedApps") as Map<*, *>
                    if (pinned.isNotEmpty()) return
                    // The pin is already off the dock: no crash, even if the save below fails.
                    param.result = null
                    try {
                        XposedHelpers.callMethod(param.thisObject, "writeAppListPrefValue",
                            ArrayList<String>(), PINNED_PREF_KEY, maxPinned)
                        XposedHelpers.setObjectField(param.thisObject, "evictedAppItem", null)
                        XposedBridge.log("$TAG: last pin removed (${param.args[0]}), saved an empty dock")
                    } catch (t: Throwable) {
                        XposedBridge.log("$TAG: last pin removed (${param.args[0]}), but not saved: $t")
                    }
                }
            })
    }

    // --- 2c. more than one dock -------------------------------------------------------
    // Meta's pin bookkeeping assumes one dock, but a VR app gets a second (overlay) one.
    // a) The Library learns the pins from AppStateUtil's one "broadcaster" slot, which the
    //    newest dock takes and ANY dock's destroy() empties: after the overlay dock goes, a
    //    Library opened at home hears of no pins and offers "Pin" for pinned apps.
    //    Hand the slot to a dock still alive instead.
    // b) Dragging an app off a dock removes it from that dock only; the other keeps it,
    //    reports it as pinned (the Library offers "Unpin" for an unpinned app) and saves
    //    it back. Send the removal to every dock, as the Library's Unpin already does.
    private fun hookDocksInSync(cl: ClassLoader) {
        val appStateUtil = XposedHelpers.findClass("com.oculus.vrshell.util.AppStateUtil", cl)
        XposedHelpers.findAndHookMethod(DYNAMIC_APPS_VM, cl, "destroy", object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                liveDocks.remove(param.thisObject)
                val next = dockViewModel ?: return
                XposedHelpers.callMethod(next, "initializeAppStateBroadcaster")
                XposedBridge.log("$TAG: a dock closed, ${liveDocks.size} left; pin state now from the one still open")
            }
        })
        XposedHelpers.findAndHookMethod(DYNAMIC_APPS_VM, cl, "removeAppFromBar", String::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val pinned = XposedHelpers.callMethod(param.thisObject, "getPinnedApps") as Map<*, *>
                    if (!pinned.containsKey(param.args[0])) return // a recent app: stock path
                    XposedHelpers.callStaticMethod(appStateUtil, "onPinnedAppStateShouldChange",
                        param.args[0], false)
                    param.result = null
                }
            })
    }

    // --- 2d. a dock wide enough for the pins ----------------------------------------
    // Meta sizes the dock's window for its 5 pins (AnytimeUIAndroidPanelApp.getBarViewWidth:
    // 799, or 672 for the older layout); with more pins the dock ran past its window. Widen
    // it by one app tile per pin over 5. Sized by the pins there are, not the cap: sized by
    // the cap, a dock with fewer pins had an empty space beside the clock. The window's size
    // is set when it is made, so it is set again (AndroidPanelApp.setLayerSize) whenever
    // the pins change.
    private fun hookDockWidth(cl: ClassLoader) {
        if (maxPinned <= STOCK_PINNED) return
        XposedHelpers.findAndHookMethod(
            "com.oculus.panelapp.anytimeui.AnytimeUIAndroidPanelApp", cl, "getBarViewWidth",
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val extra = pinnedCount(param.thisObject).coerceAtMost(maxPinned) - STOCK_PINNED
                    if (extra <= 0) return
                    param.result = (param.result as Int) + extra * tileWidth(param.thisObject)
                }
            })
        XposedBridge.log("$TAG: getBarViewWidth hook installed (maxPinned=$maxPinned)")
        // Diagnostic (one build): the dock gap on r251 was "resize never logged". These
        // tell us why in one go — whether each resize trigger even bound to a method on
        // this SystemUX build (bound=0 = the method name is gone/renamed, the top suspect),
        // and then whether each firing reached resizeDock. Pin changes are rare, so this
        // does not spam the log.
        for (method in listOf("initializePinnedApps", "addPinnedApp", "removePinnedApp")) {
            val bound = XposedBridge.hookAllMethods(XposedHelpers.findClass(DYNAMIC_APPS_VM, cl), method,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val panelApp = XposedHelpers.getObjectField(param.thisObject, "panelApp")
                        if (panelApp == null) {
                            XposedBridge.log("$TAG: resize trigger $method fired, but panelApp is null")
                            return
                        }
                        XposedBridge.log("$TAG: resize trigger $method fired")
                        // Pins can change off the UI thread (a Library request); views can't.
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            try {
                                resizeDock(panelApp)
                            } catch (t: Throwable) {
                                XposedBridge.log("$TAG: dock not resized after $method: $t")
                            }
                        }
                    }
                })
            XposedBridge.log("$TAG: resize trigger $method: ${bound.size} bound"
                    + if (bound.isEmpty()) " (method not found on this build)" else "")
        }
    }

    // --- 2e. no empty space after the clock -----------------------------------------
    // With the newer dock layout (oculus_sysux_aui_ia_update) Meta gives the status area
    // (profile, notifications, wifi, battery, clock) a fixed 274 wide
    // (BarView.getSystemStatusViewLayoutWidth, anytime_bar_system_status_width_ia), but its
    // buttons fill only 215 of it (hit targets 50 + 48 + 2 + 115, from the left), so an empty
    // space about one app tile wide sat between the clock and the first pin. Let the area
    // wrap its buttons instead. The older layout is left as it is.
    private fun hookStatusWidth(cl: ClassLoader) {
        XposedHelpers.findAndHookMethod(
            "com.oculus.panelapp.anytimeui.bar.BarView", cl, "getSystemStatusViewLayoutWidth",
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val panelApp = XposedHelpers.getObjectField(param.thisObject, "mPanelApp") ?: return
                    if (!(XposedHelpers.callMethod(panelApp, "isAuiIAUpdateEnabled") as Boolean)) return
                    val was = param.result
                    param.result = android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                    XposedBridge.log("$TAG: status area wraps its buttons (was $was px)")
                }
            })
    }

    /** Pins on [panelApp]'s dock (any live dock if it has none yet: all hold the same pins). */
    private fun pinnedCount(panelApp: Any): Int {
        val vm = synchronized(liveDocks) {
            liveDocks.lastOrNull { XposedHelpers.getObjectField(it, "panelApp") === panelApp } ?: liveDocks.lastOrNull()
        } ?: return STOCK_PINNED
        return (XposedHelpers.callMethod(vm, "getPinnedApps") as Map<*, *>).size
    }

    /** The dock tile's own width in dp (anytime_bar_app_tile_layout_width[_ia]: 50 or 58). */
    private fun tileWidth(panelApp: Any): Int {
        val ia = XposedHelpers.callMethod(panelApp, "isAuiIAUpdateEnabled") as Boolean
        val context = XposedHelpers.callMethod(panelApp, "getContext") as Context
        val res = context.resources
        val id = res.getIdentifier(
            if (ia) "anytime_bar_app_tile_layout_width_ia" else "anytime_bar_app_tile_layout_width",
            "dimen", context.packageName)
        return if (id != 0) (res.getDimension(id) / res.displayMetrics.density).toInt() else if (ia) 50 else 58
    }

    private fun resizeDock(panelApp: Any) {
        val layer = XposedHelpers.callMethod(panelApp, "getPanelLayer", "#main")
        if (layer == null) {
            XposedBridge.log("$TAG: resize skipped: no #main layer yet")
            return
        }
        val dp = XposedHelpers.callMethod(panelApp, "getBarViewWidth") as Int
        val context = XposedHelpers.callMethod(panelApp, "getContext") as Context
        val px = (dp * context.resources.displayMetrics.density + 0.5f).toInt()
        val current = XposedHelpers.callMethod(layer, "getWidthInPixels") as Int
        XposedBridge.log("$TAG: resize check: pins=${pinnedCount(panelApp)} barWidth=${dp}dp current=${current}px target=${px}px")
        if (current == px) return
        val height = XposedHelpers.callMethod(layer, "getHeightInPixels") as Int
        XposedHelpers.callMethod(panelApp, "setLayerSize", layer, px, height)
        XposedBridge.log("$TAG: dock resized for ${pinnedCount(panelApp)} pins ($dp wide)")
    }

    // --- 3. Library without a Meta account -----------------------------------------
    private fun hookAccountlessLibrary(cl: ClassLoader) {
        val ovrLibrary = XposedHelpers.findClass(OVR_LIBRARY, cl)
        val appClass = XposedHelpers.findClass(APP, cl)

        XposedHelpers.findAndHookMethod(ovrLibrary, "getAllApps", object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                val ocms = param.result as Array<*>?
                val empty = ocms == null || ocms.isEmpty()
                if (empty != accountless || !loggedState) {
                    loggedState = true
                    val context = XposedHelpers.getObjectField(param.thisObject, "mContext") as Context
                    XposedBridge.log("$TAG: Meta account (com.oculus): ${hasMetaAccount(context)}, Meta app list: ${ocms?.size ?: 0} apps, local-apps fallback: ${if (empty) "on" else "off"}")
                }
                accountless = empty
                if (rawOcms.get() == true) {
                    lastOcmsEmpty.set(empty)
                    return
                }
                if (!empty) return
                val context = XposedHelpers.getObjectField(param.thisObject, "mContext") as Context
                val local = localApps(cl, context)
                val result = java.lang.reflect.Array.newInstance(appClass, local.size)
                local.forEachIndexed { i, app -> java.lang.reflect.Array.set(result, i, app) }
                param.result = result
            }
        })

        XposedHelpers.findAndHookMethod(ovrLibrary, "getApp", String::class.java, object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                // Only without an account: with one, OCMS answers for its own apps.
                if (param.result != null || rawOcms.get() == true || !accountless) return
                val pkg = param.args[0] as String? ?: return
                val context = XposedHelpers.getObjectField(param.thisObject, "mContext") as Context
                val info = try {
                    context.packageManager.getApplicationInfo(pkg, 0)
                } catch (e: Exception) {
                    return
                }
                if (info.flags and ApplicationInfo.FLAG_SYSTEM != 0) return
                param.result = appForPackage(cl, context, pkg)
            }
        })

        // Without an account OCMS knows no apps and refuses every write ("Invalid
        // credentials or user id"), and SystemUX doesn't catch that: a Library tap
        // (LibraryApiUtil.markIsSeen_BLOCKING) crashed it, because getApp above made a
        // local app look like one of OCMS's. Nothing goes to OCMS (0 rows). The "new"
        // dot and recent activity go where Meta keeps them for its own fake tiles
        // (LibraryStateHelper.saveFakeAppState): the "<pkg>_is_unseen" and
        // "<pkg>_recent_activity" records FakeAppUtil already made for each local app.
        val fakeAppPrefs = XposedHelpers.getStaticObjectField(
            XposedHelpers.findClass(FAKE_APP_UTIL, cl), "Companion"
        )
        XposedHelpers.findAndHookMethod(ovrLibrary, "save", APP_EDITOR, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                if (!accountless) return
                param.result = 0
                // A callback that throws has its result dropped and the write would go
                // out: keep the local copy from ever throwing.
                try {
                    saveLocally(param)
                } catch (t: Throwable) {
                    XposedBridge.log("$TAG: Library state not kept: $t")
                }
            }

            private fun saveLocally(param: MethodHookParam) {
                val editor = param.args[0] ?: return
                val pkg = XposedHelpers.getObjectField(editor, "packageName") as String? ?: return
                val unseen = XposedHelpers.getObjectField(editor, "isUnseen") as java.util.Optional<*>
                val recent = XposedHelpers.getObjectField(editor, "recentActivityMs") as java.util.Optional<*>
                if (!unseen.isPresent && !recent.isPresent) return
                val context = XposedHelpers.getObjectField(param.thisObject, "mContext") as Context
                val prefs = XposedHelpers.callMethod(fakeAppPrefs, "getSharedPreferences", context)
                    as android.content.SharedPreferences
                val edit = prefs.edit()
                if (unseen.isPresent) edit.putBoolean(pkg + "_is_unseen", unseen.get() as Boolean)
                if (recent.isPresent) edit.putLong(pkg + "_recent_activity", recent.get() as Long)
                edit.apply()
                // OCMS would tell the Libraries the app changed; nothing does for this local
                // copy, so the "new" dot stayed until a Library was opened anew.
                refreshLibraries(pkg)
            }
        })

        // Without an account the Libraries' apps come from getAllApps above, which Meta
        // re-reads only when OCMS signals a change: an uninstalled app stayed listed (and in
        // the Library's saved cache) until SystemUX's data was cleared. Meta's own package
        // receiver re-reads only Unknown Sources; re-read the apps too.
        // Its own try: without it the Library still works, only less up to date.
        try {
            val orchestrator = XposedHelpers.findClass(LIBRARY_ORCHESTRATOR, cl)
            XposedBridge.hookAllConstructors(orchestrator, object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    liveLibraries.add(param.thisObject)
                }
            })
            XposedHelpers.findAndHookMethod(orchestrator, "destroy", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    liveLibraries.remove(param.thisObject)
                }
            })
            XposedHelpers.findAndHookMethod("$LIBRARY_ORCHESTRATOR\$1", cl, "onReceive",
                Context::class.java, android.content.Intent::class.java, object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!accountless) return
                        val intent = param.args[1] as android.content.Intent
                        XposedBridge.log("$TAG: ${intent.action} ${intent.data?.schemeSpecificPart}: Library apps re-read")
                        XposedHelpers.callMethod(XposedHelpers.getObjectField(param.thisObject, "this\$0"), "onAppsChanged", "")
                    }
                })
        } catch (t: Throwable) {
            XposedBridge.log("$TAG: Library refresh hooks not installed: $t")
        }

        // Meta's unknown-sources scan reads OCMS to leave out the apps it knows: give it
        // the real list, and note whether it was empty.
        XposedHelpers.findAndHookMethod(UNKNOWN_SOURCES_UTIL, cl, "getUnknownSources", Context::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    param.setObjectExtra("prevRaw", rawOcms.get())
                    rawOcms.set(true)
                    lastOcmsEmpty.set(false)
                }

                override fun afterHookedMethod(param: MethodHookParam) {
                    rawOcms.set(param.getObjectExtra("prevRaw") as Boolean?)
                }
            })

        // Without an account the local apps are already in the main grid: keep the
        // Library's Unknown Sources section empty so nothing is listed twice.
        XposedHelpers.findAndHookMethod(
            "com.oculus.panelapp.library.fetchers.LibraryUnknownSourcesFetcher", cl, "fetchAppsSync",
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (lastOcmsEmpty.get() == true && param.result != null) {
                        param.result = ArrayList<Any?>()
                    }
                }
            })

        // Local apps have no store art: draw their own icon on the Library tile.
        val fakeAppCompanion = XposedHelpers.getStaticObjectField(
            XposedHelpers.findClass(FAKE_APP_UTIL, cl), "Companion"
        )
        XposedHelpers.findAndHookMethod(
            "com.oculus.panelapp.library.adapters.LibraryContentAdapter", cl, "loadImage",
            APP, "com.oculus.panelapp.library.databinding.LibraryAppTileBinding",
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val app = param.args[0] ?: return
                    val binding = param.args[1] ?: return
                    if (!(XposedHelpers.callMethod(fakeAppCompanion, "isFromUnknownSource", app) as Boolean)) return
                    val context = XposedHelpers.getObjectField(param.thisObject, "mContext") as Context
                    // No icon: the app was uninstalled while still listed. Meta's own loader
                    // can't read an unknown_source:// address and crashes SystemUX, so it
                    // never gets one: the default icon until the list is re-read.
                    val icon = XposedHelpers.callMethod(fakeAppCompanion, "getAppIconForUnknownPackage", context, app)
                        ?: defaultIcon(context)
                    val image = XposedHelpers.getObjectField(binding, "imageView") as android.widget.ImageView
                    image.scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                    image.setImageDrawable(icon as android.graphics.drawable.Drawable?)
                    XposedHelpers.callMethod(binding, "setImageAvailable", icon != null)
                    param.result = null
                }
            })
    }

    private fun defaultIcon(context: Context): android.graphics.drawable.Drawable? {
        val id = context.resources.getIdentifier("anytime_bar_icon_default", "drawable", context.packageName)
        return if (id != 0) context.getDrawable(id) else null
    }

    /** Has every live Library re-read [pkg] (with an empty name, all its apps). */
    private fun refreshLibraries(pkg: String) {
        val libraries = synchronized(liveLibraries) { ArrayList(liveLibraries) }
        if (libraries.isEmpty()) return
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            for (library in libraries) try {
                XposedHelpers.callMethod(library, "onAppsChanged", pkg)
            } catch (t: Throwable) {
                XposedBridge.log("$TAG: Library not refreshed for $pkg: $t")
            }
        }
    }

    /** The locally installed (non-system) apps, as Library apps. */
    private fun localApps(cl: ClassLoader, context: Context): List<Any> {
        val companion = XposedHelpers.getStaticObjectField(
            XposedHelpers.findClass("com.oculus.vrshell.util.UnknownSourcesUtil", cl), "Companion"
        )
        val sources = XposedHelpers.callMethod(companion, "getUnknownSources", context) as List<*>
        return sources.mapNotNull { source ->
            val pkg = XposedHelpers.callMethod(source, "getPackageName") as String? ?: return@mapNotNull null
            appForPackage(cl, context, pkg)
        }
    }

    private fun appForPackage(cl: ClassLoader, context: Context, pkg: String): Any? {
        val util = XposedHelpers.newInstance(XposedHelpers.findClass(DYNAMIC_APPS_UTIL, cl))
        return XposedHelpers.callMethod(util, "getAppForUnknownPackageName", context, pkg)
    }
}
