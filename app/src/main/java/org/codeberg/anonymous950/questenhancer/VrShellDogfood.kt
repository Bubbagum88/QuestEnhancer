package org.codeberg.anonymous950.questenhancer

import android.util.Log
import android.view.View
import android.widget.TextView
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedHelpers

/**
 * "Open the Dogfood panel": the debug bar's Dogfooding Settings button opens VrShell's
 * built-in dogfood panel (com.oculus.panelapp.dogfood.DogfoodPanelService). VrShell refuses
 * it ("User is not authorized for panel") unless the device config says the user is in
 * Meta's dogfood program. VrShell's native code gets its device configs from the boot
 * config that ShellApplication builds at start through DeviceConfigClient.getBoolean
 * (BootConfig.configureDeviceConfigs), so this answers true for that one key there.
 *
 * "Open the shell debug settings" (its own switch): the internal settings' "shell debug
 * settings" button opens VrShell's ShellDebugPanelService, which VrShell refuses unless
 * oculus_systemshell:oculus_is_trusted_user is true. This answers true for that key, in
 * VrShell only (SystemUX's own trusted-user flag is MainHook's). Found by Anonymous941.
 * The panel can override device configs and Meta preferences; those are kept by Meta's
 * services, not by QuestEnhancer, so they stay after an uninstall unless cleared there.
 *
 * Safety, while the switch is on:
 * - the OTA ("Summary") tab is not set up and is hidden, and the panel's OTA helper
 *   never starts the updater, so the panel can't update this rooted firmware;
 * - the Developer Settings tab's "auth" button no longer shows or logs the Meta access
 *   token.
 *
 * Both off by default. VrShell reads its boot config once, so each takes a VrShell restart.
 * Logs under QE/Dogfood the first time each forced flag is read.
 */
object VrShellDogfood {
    private const val TAG = "QE/Dogfood"
    private const val DOGFOOD_KEY = "oculus_systemshell:oculus_fb_dogfood_program"
    private const val TRUSTED_USER_KEY = "oculus_systemshell:oculus_is_trusted_user"
    private const val PKG = "com.oculus.panelapp.dogfood"

    private val preferences = XSharedPreferences(BuildConfig.APPLICATION_ID, "xposed_preferences")

    fun install(cl: ClassLoader) {
        val dogfood = preferences.getBoolean("unlock_dogfood_panel", false)
        val shellDebug = preferences.getBoolean("unlock_shell_debug", false)
        if (!dogfood && !shellDebug) return
        val forced = buildSet {
            if (dogfood) add(DOGFOOD_KEY)
            if (shellDebug) add(TRUSTED_USER_KEY)
        }

        // 1. the switched-on flags, in every VrShell process that builds a boot config
        val logged = mutableSetOf<String>()
        XposedHelpers.findAndHookMethod(
            "com.oculus.deviceconfigclient.DeviceConfigClient", cl, "getBoolean", String::class.java,
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val key = param.args[0] as? String ?: return
                    if (key !in forced) return
                    val original = param.result
                    param.result = true
                    if (logged.add(key)) Log.i(TAG, "$key: $original -> true")
                }
            })
        if (shellDebug) Log.i(TAG, "shell debug settings unlock on")
        if (!dogfood) return

        // 2. no OTA from the panel: the tab isn't set up, and the helper never starts the updater
        XposedHelpers.findAndHookMethod(
            "$PKG.tabs.DogfoodOTATab", cl, "initialize",
            "$PKG.DogfoodPanelApp", "$PKG.tabs.DogfoodTabHost",
            object : XC_MethodReplacement() {
                override fun replaceHookedMethod(param: MethodHookParam): Any? {
                    (param.thisObject as View).visibility = View.GONE
                    Log.i(TAG, "OTA tab hidden")
                    return null
                }
            })
        XposedHelpers.findAndHookMethod(
            "$PKG.OTAUpdateHelper", cl, "tryOTAUpdate\$1a552345", android.content.Context::class.java,
            object : XC_MethodReplacement() {
                override fun replaceHookedMethod(param: MethodHookParam): Any? {
                    Log.i(TAG, "OTA update from the dogfood panel refused")
                    return false
                }
            })

        // 3. never show or log the Meta access token
        XposedHelpers.findAndHookMethod(
            "$PKG.tabs.DogfoodDeveloperSettingsTab", cl, "lambda\$initialize\$0\$DogfoodDeveloperSettingsTab",
            "$PKG.DogfoodPanelApp", View::class.java,
            object : XC_MethodReplacement() {
                override fun replaceHookedMethod(param: MethodHookParam): Any? {
                    val tab = param.thisObject as View
                    val id = tab.resources.getIdentifier(
                        "dogfood_developer_settings_token_dump", "id", tab.context.packageName
                    )
                    (tab.findViewById<View>(id) as? TextView)?.text = "Hidden by QuestEnhancer"
                    return null
                }
            })

        Log.i(TAG, "dogfood panel unlock on")
    }
}
