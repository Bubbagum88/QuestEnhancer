package org.codeberg.anonymous950.questenhancer

import android.accounts.Account
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * Debug only: make SystemUX behave as if the headset had no Meta account, so crashes that
 * happen only without one can be reproduced on a headset that has one.
 *
 * Off unless the system property debug.qe.sim_accountless is 1 when SystemUX starts:
 *   su -c setprop debug.qe.sim_accountless 1   (then restart SystemUX)
 * A reboot clears debug.* properties, which turns it off again. Nothing is written anywhere.
 *
 * Inside SystemUX only (Horizon, OCMS and Meta's servers still see the account):
 * 1. OCMS knows no apps: OVRLibrary.getAllApps() is empty and getApp() is null, as OCMS
 *    answers without an account. QuestEnhancer's own accountless Library (DockLibraryHooks)
 *    then takes over, as it would on an accountless headset.
 * 2. Account-only flags read their built-in default: a device-config boolean that came from
 *    Meta's server for the signed-in user (not "sessionless") is answered with the default.
 *    QuestEnhancer's own overrides (its accountless fixes included) still win, because they
 *    run first.
 * 3. No Meta account: VrAccountManager.getDefaultAccount() is null and
 *    AccountManager.getAccountsByType() is empty for Meta's account types.
 */
object SimAccountless {
    private const val TAG = "QuestEnhancer/SimAccountless"
    private const val PROP = "debug.qe.sim_accountless"
    private val META_TYPES = listOf("com.oculus", "com.meta", "com.facebook")

    fun enabled(): Boolean = try {
        XposedHelpers.callStaticMethod(
            Class.forName("android.os.SystemProperties"), "get", PROP, "0"
        ) == "1"
    } catch (t: Throwable) {
        false
    }

    fun install(cl: ClassLoader) {
        if (!enabled()) return
        XposedBridge.log("$TAG: ON (SystemUX acts as if there were no Meta account)")
        hook("OCMS app list") { hookOcms(cl) }
        hook("account flags") { hookFlags(cl) }
        hook("accounts") { hookAccounts(cl) }
    }

    private fun hook(name: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            XposedBridge.log("$TAG: $name not simulated: $t")
        }
    }

    // Lowest priority: runs last before Meta's code, so every other QuestEnhancer hook's
    // after-callback still sees (and can replace) the empty answer, as without an account.
    private fun hookOcms(cl: ClassLoader) {
        val ovrLibrary = XposedHelpers.findClass("com.oculus.libraryapi.OVRLibrary", cl)
        val appClass = XposedHelpers.findClass("com.oculus.library.model.App", cl)
        XposedHelpers.findAndHookMethod(ovrLibrary, "getAllApps", object : XC_MethodHook(PRIORITY_LOWEST) {
            override fun beforeHookedMethod(param: MethodHookParam) {
                param.result = java.lang.reflect.Array.newInstance(appClass, 0)
            }
        })
        XposedHelpers.findAndHookMethod(ovrLibrary, "getApp", String::class.java, object : XC_MethodHook(PRIORITY_LOWEST) {
            override fun beforeHookedMethod(param: MethodHookParam) {
                param.result = null
            }
        })
    }

    private fun hookFlags(cl: ClassLoader) {
        val client = XposedHelpers.findClass("com.oculus.deviceconfigclient.DeviceConfigClient", cl)
        val hook = object : XC_MethodHook(PRIORITY_LOWEST) {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val key = param.args[0] as String? ?: return
                if (!fromUserSession(param.thisObject, key)) return
                param.result = XposedHelpers.callMethod(param.thisObject, "getBooleanDefault", key)
            }
        }
        XposedHelpers.findAndHookMethod(client, "getBoolean", String::class.java, hook)
        XposedHelpers.findAndHookMethod(client, "getDeviceBoolean", String::class.java, hook)
    }

    /** Did this boolean come from Meta's server for the signed-in user? */
    private fun fromUserSession(client: Any, key: String): Boolean = try {
        val state = XposedHelpers.getObjectField(client, "mMemoryState")
        val values = XposedHelpers.callMethod(state, "getBooleanValues")
        val info = XposedHelpers.callMethod(client, "getValueFromMemoryState", values, key)
        info != null &&
            XposedHelpers.callMethod(info, "hasValueSetFromService") as Boolean &&
            !(XposedHelpers.callMethod(info, "isSessionless") as Boolean)
    } catch (t: Throwable) {
        false
    }

    private fun hookAccounts(cl: ClassLoader) {
        XposedBridge.hookAllMethods(
            XposedHelpers.findClass("com.oculus.os.VrAccountManager", cl), "getDefaultAccount",
            object : XC_MethodHook(PRIORITY_LOWEST) {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    param.result = null
                }
            })
        XposedHelpers.findAndHookMethod(
            android.accounts.AccountManager::class.java, "getAccountsByType", String::class.java,
            object : XC_MethodHook(PRIORITY_LOWEST) {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val type = param.args[0] as String? ?: return
                    if (META_TYPES.any { type == it || type.startsWith("$it.") }) {
                        param.result = arrayOf<Account>()
                    }
                }
            })
    }
}
