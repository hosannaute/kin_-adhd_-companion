package app.kin.services

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import app.kin.domain.UsageEventCursor
import app.kin.domain.UsageEventRecord
import app.kin.domain.UsageSessionTracker

data class LaunchableApp(val packageName: String, val label: String)

object UsageAccess {
    @Suppress("DEPRECATION")
    fun granted(context: Context): Boolean = try {
        context.getSystemService(AppOpsManager::class.java).checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
    } catch (_: SecurityException) { false }

    // The package: deep link isn't supported by every Android/OEM version. The standard
    // list is supported on our minimum API; the user explicitly chooses KIN there.
    fun settingsIntent() = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    @Suppress("DEPRECATION")
    fun apps(context: Context): List<LaunchableApp> = context.packageManager.queryIntentActivities(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { LaunchableApp(it.activityInfo.packageName, it.loadLabel(context.packageManager).toString()) }
        .filter { it.packageName != context.packageName }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
}

/** Queries at most once per service tick (~15 seconds); app time, never content/scroll gestures. */
class UsagePoller(private val context: Context, private val tracker: UsageSessionTracker) {
    private val cursor = UsageEventCursor()
    fun reset() { cursor.reset(SystemClock.elapsedRealtime(), tracker) }

    @Suppress("DEPRECATION") // MOVE_* also works on API 26–28; newer ACTIVITY_* names have the same event values.
    fun poll(selected: Set<String>): String? {
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        if (!UsageAccess.granted(context)) { reset(); return null }
        val (begin, initial) = cursor.queryWindow(nowWall, nowElapsed, tracker)
        val rawEvents = context.getSystemService(UsageStatsManager::class.java).queryEvents(begin, nowWall)
        val records = rawEvents?.let { events ->
            buildList {
                val event = UsageEvents.Event()
                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    val pkg = event.packageName ?: continue
                    when (event.eventType) {
                        UsageEvents.Event.MOVE_TO_FOREGROUND ->
                            add(UsageEventRecord(event.timeStamp, true, pkg, event.className))
                        UsageEvents.Event.MOVE_TO_BACKGROUND ->
                            add(UsageEventRecord(event.timeStamp, false, pkg, event.className))
                    }
                }
            }
        }
        cursor.consume(records, nowWall, nowElapsed, begin, initial, tracker)
        return tracker.prompt(nowElapsed, selected)
    }
}
