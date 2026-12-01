package org.codeberg.anonymous950.questenhancer

import android.util.Log
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * Logging only, for Betta's dock work: which panels VrShell asks for, whether it treats
 * them as well-known, the environment it hands them, and every first-party check.
 * Changes nothing VrShell does. Off unless `debug.qe.vrshell_panel_log` is 1, read once
 * when VrShell starts (so it takes a VrShell restart either way).
 *
 * Read the log with: adb logcat -s QE/VrShellPanels
 * See quest1-DECOMP research/shell/vrshell-dock-host.md.
 */
object VrShellPanelLog {
    private const val TAG = "QE/VrShellPanels"
    private const val PROP = "debug.qe.vrshell_panel_log"
    private const val SHELL_APP = "com.oculus.vrshell.ShellApplication"
    private const val PANEL_CONNECTION = "com.oculus.vrshell.PanelAppConnection"

    fun enabled(): Boolean = try {
        XposedHelpers.callStaticMethod(
            Class.forName("android.os.SystemProperties"), "get", PROP, "0"
        ) == "1"
    } catch (t: Throwable) {
        false
    }

    fun install(cl: ClassLoader) {
        if (!enabled()) return
        val shellApp = XposedHelpers.findClass(SHELL_APP, cl)
        hookAll(shellApp, "getPanelAppConfiguration") { param ->
            "getPanelAppConfiguration ${param.args.getOrNull(0)}/${param.args.getOrNull(1)}" +
                " isWellKnown=${param.args.getOrNull(2)} -> ${describeConfig(param.result)}"
        }
        hookAll(shellApp, "sendApkPanelLaunchIntent") { param ->
            "sendApkPanelLaunchIntent ${param.args.getOrNull(0)}/${param.args.getOrNull(1)}" +
                " panelId=${param.args.getOrNull(2)} env=${describeEnv(param.args.lastOrNull())}" +
                " -> ${param.result}"
        }
        hookAll(shellApp, "isPackageFirstPartyTrusted") { param ->
            "isPackageFirstPartyTrusted ${param.args.getOrNull(0)} -> ${param.result}"
        }
        hookAll(XposedHelpers.findClass(PANEL_CONNECTION, cl), "verifyFirstPartyUID") { param ->
            val failure = param.result
            "verifyFirstPartyUID uid=${param.args.getOrNull(0)} pkg=${callOrNull(param.thisObject, "getPackageName")}" +
                " -> ${if (failure == null) "trusted" else "refused: $failure"}"
        }
        Log.i(TAG, "VrShell panel logging on")
    }

    /** Logs [describe]'s line after each call; never changes arguments or results. */
    private fun hookAll(cls: Class<*>, method: String, describe: (XC_MethodHook.MethodHookParam) -> String) {
        val hooks = XposedBridge.hookAllMethods(cls, method, object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                try {
                    val error = param.throwable
                    Log.i(TAG, describe(param) + if (error != null) " threw $error" else "")
                } catch (t: Throwable) {
                    Log.w(TAG, "$method: could not log: $t")
                }
            }
        })
        if (hooks.isEmpty()) Log.w(TAG, "$method not found in ${cls.name}")
    }

    private fun describeConfig(config: Any?): String {
        if (config == null) return "null"
        val fields = listOf(
            "packageName", "packageUid", "componentType", "validService",
            "isWellKnownPanelType", "needsActivityToken", "reprojectedActivity", "versionCode"
        )
        return fields.joinToString(" ", "{", "}") { "$it=${fieldOrNull(config, it)}" }
    }

    /** Env is key, value, key, value...; values of ids (session, user) are left out. */
    private fun describeEnv(env: Any?): String {
        val strings = env as? Array<*> ?: return "?"
        return strings.toList().chunked(2).joinToString(" ", "{", "}") { pair ->
            val key = pair.getOrNull(0)?.toString() ?: "?"
            val hidden = key.contains("session", true) || key.contains("user", true)
            if (hidden) "$key=<hidden>" else "$key=${pair.getOrNull(1)}"
        }
    }

    private fun fieldOrNull(obj: Any, name: String): Any? = try {
        XposedHelpers.getObjectField(obj, name)
    } catch (t: Throwable) {
        "?"
    }

    private fun callOrNull(obj: Any?, name: String): Any? = try {
        if (obj == null) null else XposedHelpers.callMethod(obj, name)
    } catch (t: Throwable) {
        "?"
    }
}
