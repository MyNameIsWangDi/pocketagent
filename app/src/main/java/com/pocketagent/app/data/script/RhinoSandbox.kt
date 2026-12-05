package com.pocketagent.app.data.script

import org.mozilla.javascript.ClassShutter
import org.mozilla.javascript.Context
import org.mozilla.javascript.ContextFactory
import org.mozilla.javascript.EvaluatorException
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.WrapFactory
import java.util.concurrent.atomic.AtomicInteger

/**
 * 统一的 Rhino JS 沙箱工厂：
 * - 禁用 ClassShutter（禁止脚本访问任意 Java/Android 类）
 * - 使用 SafeWrapFactory（禁止自动包裹宿主 Java 对象暴露 .getClass()）
 * - 强制解释器模式 + 字节码指令计数上限，打断死循环
 */
internal object RhinoSandbox {

    val DENY_ALL_CLASS_SHUTTER = ClassShutter { false }

    val SAFE_WRAP_FACTORY = object : WrapFactory() {
        init {
            isJavaPrimitiveWrap = false
        }

        override fun wrapAsJavaObject(
            cx: Context,
            scope: Scriptable,
            javaObject: Any?,
            staticType: Class<*>?
        ): Scriptable = cx.newObject(scope)
    }

    fun newGuardedFactory(
        maxInstructions: Int,
        timeoutMessage: String = "脚本执行步数超限（疑似死循环）"
    ): ContextFactory {
        val used = AtomicInteger(0)
        return object : ContextFactory() {
            override fun hasFeature(cx: Context, featureIndex: Int): Boolean =
                if (featureIndex == 0) true else super.hasFeature(cx, featureIndex)

            override fun makeContext(): Context {
                val cx = super.makeContext()
                runCatching { cx.optimizationLevel = -1 }
                runCatching { cx.languageVersion = Context.VERSION_ES6 }
                runCatching { cx.setClassShutter(DENY_ALL_CLASS_SHUTTER) }
                runCatching { cx.wrapFactory = SAFE_WRAP_FACTORY }
                return cx
            }

            override fun observeInstructionCount(cx: Context, instructionCount: Int) {
                if (used.addAndGet(instructionCount) > maxInstructions) {
                    throw EvaluatorException(timeoutMessage)
                }
            }
        }
    }
}
