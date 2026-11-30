package org.codeberg.anonymous950.questenhancer

import android.os.SystemClock
import android.util.Log
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import java.lang.reflect.Member

/**
 * Optional hook cost measurement: how often each method QuestEnhancer hooks is called,
 * and how much time QuestEnhancer's own callbacks add to it.
 *
 * Off unless the system property debug.qe.hook_stats is 1 when the app starts:
 *   su -c setprop debug.qe.hook_stats 1
 * then restart the app (SystemUX, Horizon: force-stop or reboot). debug.* properties are
 * gone after a reboot, so nothing stays behind.
 *
 * Each watched method gets two extra callbacks: one at the highest priority, which runs
 * around everything (all callbacks + Meta's original code), and one at the lowest, which
 * runs right around the original. The difference is the time QuestEnhancer's callbacks
 * took. Every 10 s the totals are written to logcat (tag QEHookStats) and reset:
 *   method calls | all ms | original ms | QE callbacks ms
 * The bridge's own per-call cost isn't in these numbers; the call count shows how often
 * it is paid.
 */
object HookStats {
    private const val TAG = "QEHookStats"
    private const val PROP = "debug.qe.hook_stats"
    private const val REPORT_MS = 10_000L

    private class Stat(val name: String) {
        var calls = 0L
        var allNs = 0L
        var origNs = 0L
    }

    private val lock = Any()
    private val stats = LinkedHashMap<Member, Stat>()
    private var windowStart = 0L
    private var process = ""

    fun enabled(): Boolean = try {
        XposedHelpers.callStaticMethod(
            Class.forName("android.os.SystemProperties"), "get", PROP, "0"
        ) == "1"
    } catch (t: Throwable) {
        false
    }

    /** [targets] are "class#method"; every overload of each is watched. */
    fun install(cl: ClassLoader, processName: String, targets: List<String>) {
        if (!enabled()) return
        process = processName
        var watched = 0
        for (target in targets) {
            val (className, method) = target.split('#', limit = 2)
            try {
                val cls = XposedHelpers.findClass(className, cl)
                val members = cls.declaredMethods.filter { it.name == method }
                for (m in members) {
                    synchronized(lock) { stats[m] = Stat("${cls.simpleName}.$method") }
                    XposedBridge.hookMethod(m, outer)
                    XposedBridge.hookMethod(m, inner)
                    watched++
                }
                if (members.isEmpty()) XposedBridge.log("$TAG: no $target")
            } catch (t: Throwable) {
                XposedBridge.log("$TAG: $target not watched: $t")
            }
        }
        XposedBridge.log("$TAG: watching $watched methods in $processName (logcat tag $TAG)")
    }

    // Around everything: all callbacks and the original.
    private val outer = object : XC_MethodHook(PRIORITY_HIGHEST) {
        override fun beforeHookedMethod(param: MethodHookParam) {
            param.setObjectExtra("qe_stat_all", SystemClock.elapsedRealtimeNanos())
        }

        override fun afterHookedMethod(param: MethodHookParam) {
            val t0 = param.getObjectExtra("qe_stat_all") as Long? ?: return
            val now = SystemClock.elapsedRealtimeNanos()
            val orig = param.getObjectExtra("qe_stat_orig") as Long? ?: 0L
            record(param.method, now - t0, orig, now)
        }
    }

    // Right around the original (a callback that returns early skips it: orig stays 0).
    private val inner = object : XC_MethodHook(PRIORITY_LOWEST) {
        override fun beforeHookedMethod(param: MethodHookParam) {
            param.setObjectExtra("qe_stat_in", SystemClock.elapsedRealtimeNanos())
        }

        override fun afterHookedMethod(param: MethodHookParam) {
            val t0 = param.getObjectExtra("qe_stat_in") as Long? ?: return
            param.setObjectExtra("qe_stat_orig", SystemClock.elapsedRealtimeNanos() - t0)
        }
    }

    private fun record(method: Member, allNs: Long, origNs: Long, now: Long) {
        synchronized(lock) {
            val s = stats[method] ?: return
            s.calls++
            s.allNs += allNs
            s.origNs += origNs
            if (windowStart == 0L) windowStart = now
            if (now - windowStart < REPORT_MS * 1_000_000) return
            val secs = (now - windowStart) / 1e9
            val lines = stats.values.filter { it.calls > 0 }.sortedByDescending { it.calls }
            Log.i(TAG, "$process: ${lines.size} methods called in %.1f s".format(secs))
            for (l in lines) {
                Log.i(
                    TAG, "%s %d | %.2f | %.2f | %.2f".format(
                        l.name, l.calls, l.allNs / 1e6, l.origNs / 1e6, (l.allNs - l.origNs) / 1e6
                    )
                )
                l.calls = 0; l.allNs = 0; l.origNs = 0
            }
            windowStart = now
        }
    }
}
