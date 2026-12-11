package app.kin.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.kin.KinApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Restores scheduled task reminders and refreshes active persisted timers after a device reboot
 * or app update so offline schedules stay reliable without opening KIN first.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val app = context.applicationContext as? KinApplication ?: return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val pref = app.preferences.flow.first()
                if (pref.reminders) {
                    app.repository.rescheduleAll()
                }
                val activeBreak = app.database.dao().currentBreak()
                if (activeBreak != null) {
                    val refreshed = app.breaks.refresh(activeBreak.id)
                    if (refreshed?.phase == "RUNNING") {
                        app.scheduler.breakTimer(refreshed, app.breaks.remaining(refreshed))
                    } else if (refreshed?.phase == "DUE") {
                        BreakNotifications.due(app, refreshed)
                    }
                }
                val activeFocus = app.database.dao().currentFocus()
                if (activeFocus != null) {
                    app.repository.refreshFocus(activeFocus.id)
                    val refreshed = app.database.dao().currentFocus()
                    if (refreshed != null && !refreshed.ended) {
                        if (refreshed.running) {
                            app.scheduler.focus(refreshed.id, app.repository.remaining(refreshed))
                        } else if (app.database.dao().activeFocusBreak(refreshed.id) == null) {
                            val pauseLeft = app.repository.pauseRemaining(refreshed)
                            if (pauseLeft > 0L) app.scheduler.focusPause(refreshed.id, pauseLeft)
                        }
                    }
                }
            } catch (_: Exception) {
                // Best-effort boot recovery; opening KIN also recovers all clocks.
            } finally {
                pending.finish()
            }
        }
    }
}
