package org.codeberg.anonymous950.questenhancer

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.util.Log
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import java.io.File
import java.security.MessageDigest

/**
 * Lets Betta be accepted as a well-known VrShell panel (the dock) WITHOUT
 * hooking VrShell itself.
 *
 * Why not hook VrShell: VrShell is a 32-bit process forked from a zygote that
 * Meta spawns through `stub_zygote`, which no current Zygisk can inject on this
 * device (see memory quest-zygisk-32bit-blocker). So [VrShellDockTrust], which
 * flips the trust result inside VrShell, never loads and never runs.
 *
 * What VrShell's check actually does (read from the decompiled source,
 * com.oculus.common.securityutil.PanelVerifier / SigCertVerifier): it asks the
 * PackageManager for the panel package's signature, computes its SHA-1/SHA-256
 * fingerprint, and checks membership in a HARDCODED list of trusted Oculus cert
 * fingerprints. It does NOT re-verify the APK was signed by that key — it only
 * fingerprints whatever signature the PackageManager reports.
 *
 * So the reachable lever is the PackageManager, which lives in system_server —
 * a 64-bit process the hook CAN reach. For the one spoofed package this hook
 * makes getPackageInfo(...) report a real, Meta-trusted PUBLIC certificate
 * (read at runtime from an already-installed first-party app; no private key is
 * ever used or needed). VrShell's own unchanged check then fingerprints a
 * trusted cert and accepts Betta's panel.
 *
 * Deliberately narrow: it rewrites the reported signature for exactly
 * [SPOOF_PACKAGES] and nothing else, only when a signature flag was requested,
 * and only after verifying the donor cert's fingerprint is itself in the public
 * trusted set. It adds no package to the trusted set and weakens no other
 * package's signature.
 *
 * OFF by default. Shares [VrShellDockTrust]'s control surface: on only when
 * `persist.qe.betta_dock_trust` is "1" AND the kill-switch file
 * `/data/local/tmp/betta-safe` is absent (both read per call). Takes effect on
 * the next getPackageInfo call; the kill switch disables it live.
 *
 * `android` is not in the module's default scope: a Betta tester adds it in
 * Vector by hand, so QuestEnhancer stays out of system_server for everyone else.
 */
object SystemServerPanelTrust {
    private const val TAG = "QE/SysServerPanelTrust"
    private const val PROP = "persist.qe.betta_dock_trust"
    private const val SAFE_FILE = "/data/local/tmp/betta-safe"

    private const val GET_SIGNATURES = 0x40                 // PackageManager.GET_SIGNATURES
    private const val GET_SIGNING_CERTIFICATES = 0x08000000 // PackageManager.GET_SIGNING_CERTIFICATES

    /** The only package(s) whose reported signature is ever rewritten. Betta in
     *  takeover mode runs under com.oculus.systemux. (Redirect mode would add
     *  io.github.bubbagum88.betta here — left out to keep the scope minimal.) */
    private val SPOOF_PACKAGES = setOf("com.oculus.systemux")

    /** Donor apps to borrow a trusted public cert from, tried in order. Each is
     *  a first-party Meta app expected to be present on v50; the first one whose
     *  cert fingerprint is actually in [TRUSTED_SHA256] is used. */
    private val DONOR_CANDIDATES = listOf(
        "com.oculus.vrshell",
        "com.oculus.shellenv",
        "com.oculus.ocms",
        "com.oculus.os.vrusb",
        "com.oculus.systemdriver",
        "com.oculus.vrshell.desktop",
    )

    /** Public SHA-256 cert fingerprints VrShell trusts (from the decompiled
     *  TrustedSignatureFingerprints — public identifiers, carried as data). A
     *  donor is only used if its cert hashes to one of these, so the spoof is
     *  guaranteed to satisfy VrShell's own check. */
    private val TRUSTED_SHA256 = setOf(
        "fac61745dc0903786fb9ede62a962b399f7348f0bb6f899b8332667591033b9c", // FBANDROID_DEBUG
        "aced62d3ec7e1e1bbcfd17418908dfad77b55a730c55592e3a815fb3cae2d9e1", // OCULUS_PRIVAPPS
        "dc2f834e3c1942378b14f076c82cd1ab59ea6566bff4730b2047e98efc9f9daf", // OCULUS_APPS
        "86c8c709964343f9d803ba4575980b96eec28f9b0ffe579dbbeb82a01c46b110", // OCULUS_APPSV2
        "012f8165c191efe8fb0d6d4606aa4abac14d77d1d97d5340860c9f81045aa157", // OCULUS_CORE
        "65212908f06f1b8a7dece8fb15827fa6a70e2ef5a98b07dd67805c3643c5d3c3", // OCULUS_PROD
        "359e34044991d38fc11d6d6abf904b0b0737efc4dfd2927a83632bcfac643111", // OCULUS_TV
        "adb3c1ac7d8ae78c9c067696baf23ca53c5dec221bf9a9b25432eba81f7b341a", // OCULUS_DEVFEATURES
        "6631568ad0f84212370c35fb8c2e2401d0ce7df1a0b48d0aa9fd0c83bd4d933b", // OCULUS_BUNDLES
    )

    @Volatile private var donorSig: Signature? = null
    @Volatile private var donorSigningInfo: Any? = null
    @Volatile private var donorResolved = false
    private var warnedNoDonor = false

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

    private fun sha256Hex(sig: Signature): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) sb.append(String.format("%02x", b))
        return sb.toString()
    }

    /** Lazily find a donor first-party cert and cache it. Runs through the
     *  normal PackageManager; the donor is never one of [SPOOF_PACKAGES], so
     *  this hook does not alter the donor's own reported signature. */
    private fun resolveDonor(ctx: Context) {
        if (donorResolved) return
        synchronized(this) {
            if (donorResolved) return
            val pm = ctx.packageManager
            for (donor in DONOR_CANDIDATES) {
                try {
                    val pi = pm.getPackageInfo(donor, GET_SIGNATURES or GET_SIGNING_CERTIFICATES)
                    @Suppress("DEPRECATION")
                    val sig = pi.signatures?.firstOrNull() ?: continue
                    val fp = sha256Hex(sig)
                    if (fp in TRUSTED_SHA256) {
                        donorSig = sig
                        donorSigningInfo = try { XposedHelpers.getObjectField(pi, "signingInfo") } catch (t: Throwable) { null }
                        Log.i(TAG, "donor=$donor fingerprint=$fp (trusted) chosen")
                        donorResolved = true
                        return
                    } else {
                        Log.i(TAG, "donor candidate $donor fingerprint=$fp not in trusted set; skipping")
                    }
                } catch (t: Throwable) {
                    // donor not installed / not readable; try the next
                }
            }
            // Leave donorResolved=false so a later call can retry once more apps
            // are queryable, but warn only once to avoid log spam.
            if (!warnedNoDonor) {
                Log.w(TAG, "no trusted donor cert found among $DONOR_CANDIDATES; spoof inactive")
                warnedNoDonor = true
            }
        }
    }

    fun install(cl: ClassLoader) {
        val pms = XposedHelpers.findClassIfExists(
            "com.android.server.pm.PackageManagerService", cl
        )
        if (pms == null) {
            // Not system_server (e.g. another process of the "android" package).
            return
        }
        val hooks = XposedBridge.hookAllMethods(pms, "getPackageInfo",
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    // getPackageInfo runs constantly in system_server: the cheap
                    // checks (package name, flags) come first, so for every other
                    // app this returns before any file or prop is read.
                    try {
                        val pkg = param.args.getOrNull(0) as? String ?: return
                        if (pkg !in SPOOF_PACKAGES) return
                        val flags = (param.args.getOrNull(1) as? Number)?.toInt() ?: return
                        if (flags and (GET_SIGNATURES or GET_SIGNING_CERTIFICATES) == 0) return
                        val result = param.result as? PackageInfo ?: return
                        if (!active()) return

                        val ctx = systemContext() ?: return
                        resolveDonor(ctx)
                        val sig = donorSig ?: return

                        // Rewrite exactly what VrShell reads: one trusted cert.
                        XposedHelpers.setObjectField(result, "signatures", arrayOf(sig))
                        donorSigningInfo?.let {
                            try { XposedHelpers.setObjectField(result, "signingInfo", it) } catch (_: Throwable) {}
                        }
                        Log.i(TAG, "spoofed signature for $pkg (flags=0x${Integer.toHexString(flags)})")
                    } catch (t: Throwable) {
                        Log.w(TAG, "could not spoof signature: $t")
                    }
                }
            })
        if (hooks.isEmpty()) {
            Log.w(TAG, "PackageManagerService.getPackageInfo not found; no hook")
        } else {
            Log.i(TAG, "installed in system_server (gated by $PROP and $SAFE_FILE)")
        }
    }

    private fun systemContext(): Context? = try {
        val at = XposedHelpers.callStaticMethod(
            Class.forName("android.app.ActivityThread"), "currentActivityThread"
        )
        XposedHelpers.callMethod(at, "getSystemContext") as? Context
    } catch (t: Throwable) {
        null
    }
}
