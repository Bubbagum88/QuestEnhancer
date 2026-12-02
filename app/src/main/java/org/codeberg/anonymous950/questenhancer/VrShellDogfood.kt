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
 * Also allows access to the shell debug settings.
 *
 * Safety, while the switch is on:
 * - the OTA ("Summary") tab is not set up and is hidden, and the panel's OTA helper
 *   never starts the updater, so the panel can't update this rooted firmware;
 * - the Developer Settings tab's "auth" button no longer shows or logs the Meta access
 *   token.
 *
 * Off by default. VrShell reads its boot config once, so it takes a VrShell restart.
 * Logs under QE/Dogfood, including every dogfood or trusted-user flag VrShell reads.
 */
object VrShellDogfood {
    private const val TAG = "QE/Dogfood"
    private const val DOGFOOD_KEY = "oculus_systemshell:oculus_fb_dogfood_program"
    private const val TRUSTED_USER_KEY = "oculus_systemshell:oculus_is_trusted_user"
    private const val PKG = "com.oculus.panelapp.dogfood"

    private val preferences = XSharedPreferences(BuildConfig.APPLICATION_ID, "xposed_preferences")

    fun install(cl: ClassLoader) {
        if (!preferences.getBoolean("unlock_dogfood_panel", false)) return

        // 1. the dogfood flag, in every VrShell process that builds a boot config
        val logged = mutableSetOf<String>()
        XposedHelpers.findAndHookMethod(
            "com.oculus.deviceconfigclient.DeviceConfigClient", cl, "getBoolean", String::class.java,
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val key = param.args[0] as String ?: return
                    val original = param.result
                    if (key == DOGFOOD_KEY || key == TRUSTED_USER_KEY) {
                        param.result = true
                        if (logged.add(key)) Log.i(TAG, "$key: $original -> ${param.result}")
                    }
                }
            })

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
