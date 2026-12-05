package com.pocketagent.app

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 极简崩溃留痕：把未捕获异常写进 filesDir/last_crash.txt，下次启动读出来给用户看/复制。
 *
 * 目的只有一个——「进软件闪退一次，再进就好了」这种只发生一次的崩溃，
 * 不去抓 logcat 根本看不到栈；留个文件，下次打开就能把原因交出来。
 */
object CrashGuard {

    private const val TAG = "CrashGuard"
    private const val FILE_NAME = "last_crash.txt"
    private const val MAX_CHARS = 20_000

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date())
                val text = buildString {
                    appendLine("time=$time")
                    appendLine("thread=${thread.name}")
                    appendLine("version=${runCatching { appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName }.getOrNull()}")
                    appendLine(Log.getStackTraceString(throwable))
                }
                File(appContext.filesDir, FILE_NAME).writeText(text.take(MAX_CHARS))
            }
            Log.e(TAG, "uncaught", throwable)
            // 交回系统，保持正常的崩溃行为（不要在这里吞掉）
            previous?.uncaughtException(thread, throwable)
        }
    }

    /** 取出上次崩溃内容并删除，避免每次启动都弹。 */
    fun consumeLast(context: Context): String? {
        val file = File(context.applicationContext.filesDir, FILE_NAME)
        if (!file.exists()) return null
        val text = runCatching { file.readText() }.getOrNull()
        runCatching { file.delete() }
        return text?.takeIf { it.isNotBlank() }
    }
}
