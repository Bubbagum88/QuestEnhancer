package org.codeberg.anonymous950.questenhancer

import android.util.Log
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import java.io.File

/**
 * Lets Betta host VrShell's dock bar and other well-known panels.
 *
 * VrShell accepts a well-known panel only from the system uid (1000) or from an
 * APK with a Meta-trusted signature (PanelAppConnection.verifyFirstPartyUID,
 * ShellApplication.isPackageFirstPartyTrusted; both go through
 * PanelVerifier.checkApkSignature). Betta — whether as its own package
 * (redirect mode) or installed as com.oculus.systemux with our key
 * (takeover mode) — is neither, so VrShell drops it ("unverified panel
 * service"). This hook marks the result trusted, and ONLY for Betta's own
 * package names, so the bar can be Betta's.
 *
 * It flips an already-false trust to true for [ALLOWED]; it never makes an
 * untrusted result for any other package trusted, and never weakens a check.
 *
 * OFF by default. On only when `persist.qe.betta_dock_trust` is "1" AND the
 * kill-switch file `/data/local/tmp/betta-safe` is absent (adb-writable, no
 * root), both read per call. Enabling needs a VrShell restart; the kill
 * switch takes effect without one. See quest1-DECOMP spec 17 and
 * research/shell/vrshell-dock-host.md.
 */
object VrShellDockTrust {
    private const val TAG = "QE/VrShellDockTrust"
    private const val PROP = "persist.qe.betta_dock_trust"
    private const val SAFE_FILE = "/data/local/tmp/betta-safe"

    /** Only these packages are ever lifted to trusted. Betta's own, and the
     *  name it takes in takeover mode. Meta's real systemux is already
     *  Meta-signed, so allowing the name here is a no-op in meta mode. */
    private val ALLOWED = setOf(
        "io.github.bubbagum88.betta",
        "com.oculus.systemux",
    )

    private fun active(): Boolean {
        if (File(SAFE_FILE).exists()) return false
        return try {
            XposedHelpers.callStaticMethod(
                Class.forName("android.os.SystemProperties"), "get", PROP, "0"
            ) == "1"
        } catch (t: Throwable) {
            false
        }
    }

    fun install(cl: ClassLoader) {
        val verifier = XposedHelpers.findClass(
            "com.oculus.common.securityutil.PanelVerifier", cl
        )
        // Both overloads (by uid, and by package/component string) build a
        // SigCertInfo; lift its trust after the fact when it names an allowed
        // package and was refused.
        val hooks = XposedBridge.hookAllMethods(verifier, "checkApkSignature",
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (!active()) return
                    val info = param.result ?: return
                    try {
                        val trusted = XposedHelpers.getBooleanField(info, "mIsTrusted")
                        if (trusted) return
                        @Suppress("UNCHECKED_CAST")
                        val names = XposedHelpers.getObjectField(info, "mPackageNames")
                            as? Collection<String> ?: return
                        if (names.none { it in ALLOWED }) return
                        XposedHelpers.setBooleanField(info, "mIsTrusted", true)
                        Log.i(TAG, "lifted panel trust for $names")
                    } catch (t: Throwable) {
                        Log.w(TAG, "could not read/lift SigCertInfo: $t")
                    }
                }
            })
        if (hooks.isEmpty()) {
            Log.w(TAG, "PanelVerifier.checkApkSignature not found; no hook")
        } else {
            Log.i(TAG, "installed (gated by $PROP and $SAFE_FILE)")
        }
    }
}
