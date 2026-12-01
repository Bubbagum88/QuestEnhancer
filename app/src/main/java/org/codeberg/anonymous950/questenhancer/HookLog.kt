package org.codeberg.anonymous950.questenhancer

import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XposedBridge
import java.util.concurrent.ConcurrentHashMap

/** One log line the first time each hook runs in a process, so Vector's log answers
 *  "did it run?" next to the "installed" line, without a line on every call. */
object HookLog {
    private val fired = ConcurrentHashMap.newKeySet<String>()

    fun fired(hook: String) {
        if (hook in fired || !fired.add(hook)) return
        XposedBridge.log("QuestEnhancer: $hook: fired")
    }

    /** [XC_MethodReplacement.returnConstant] that also logs its first call. */
    fun constant(hook: String, value: Any?): XC_MethodReplacement = object : XC_MethodReplacement() {
        override fun replaceHookedMethod(param: MethodHookParam): Any? {
            fired(hook)
            return value
        }
    }
}
