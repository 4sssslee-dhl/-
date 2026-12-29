package inc.`fun`.joyride

import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import inc.`fun`.joyride.skydive.SafetyPolicy
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/** Only the home screen and apps the user picked are visible to the AI. */
internal class SafetySettings(private val context: Context) {
    companion object {
        private const val ALLOWED = "allowed_apps"
        private val suggested = setOf(
            "com.google.android.youtube", "com.google.android.apps.youtube.music", "com.google.android.apps.maps",
            "com.nhn.android.nmap", "net.daum.android.map", "com.skt.tmap.ku", "com.samsung.android.app.notes",
            "com.sec.android.app.clockpackage", "com.sec.android.app.popupcalculator")
    }
    data class App(val pkg: String, val label: String)

    private val store = context.getSharedPreferences("safety", Context.MODE_PRIVATE)
    private val names = mutableMapOf<String, String>()
    val reviewed get() = store.contains(ALLOWED)
    var allowed: Set<String>
        get() = store.getStringSet(ALLOWED, null)?.toSet() ?: suggested
        set(value) = store.edit { putStringSet(ALLOWED, value) }

    fun label(pkg: String) = names.getOrPut(pkg) {
        runCatching {
            context.packageManager.run { getApplicationInfo(pkg, 0).loadLabel(this).toString() }
        }.getOrDefault(pkg)
    }

    private fun isHome(pkg: String) = context.packageManager.resolveActivity(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName == pkg

    fun visible(pkg: String) = !SafetyPolicy.locked(pkg, label(pkg)) && (pkg in allowed || isHome(pkg))

    /** Finance, payment, authentication and settings apps are never offered. */
    fun choices(): List<App> = context.packageManager.queryIntentActivities(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { it.activityInfo.packageName }.distinct()
        .filter { it != context.packageName }
        .map { App(it, label(it)) }
        .filterNot { SafetyPolicy.locked(it.pkg, it.label) }
        .sortedWith(compareBy({ it.pkg !in allowed }, { it.label }))
}

/** Kept on this phone only. Never records what was typed or shown. */
internal object SafetyLog {
    private const val KEEP = 200
    private val writer = Executors.newSingleThreadExecutor()
    private fun file(context: Context) = File(context.noBackupFilesDir, "safety-log.txt")

    fun add(context: Context, app: String, event: String) {
        val app0 = context.applicationContext
        val line = SimpleDateFormat("MM-dd HH:mm:ss", Locale.KOREA).format(Date()) + "  $app · $event"
        writer.execute {
            runCatching {
                val file = file(app0)
                val old = if (file.exists()) file.readLines() else emptyList()
                file.writeText((old + line).takeLast(KEEP).joinToString("\n"))
            }
        }
    }
    fun read(context: Context): List<String> =
        runCatching { file(context).readLines().filter { it.isNotBlank() }.reversed() }.getOrDefault(emptyList())
    fun clear(context: Context) {
        val app0 = context.applicationContext
        writer.execute { file(app0).delete() }
    }
}
