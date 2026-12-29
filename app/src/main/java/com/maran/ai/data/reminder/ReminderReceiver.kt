package com.maran.ai.data.reminder

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.maran.ai.MaranApplication
import com.maran.ai.R
import com.maran.ai.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? MaranApplication ?: return

        when (intent.action) {
            ACTION_TRIGGER_REMINDER -> {
                val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "You have a reminder!"

                showNotification(context, reminderId, title)

                // Trigger Avatar companion ALERT state for the reminder
                com.maran.ai.avatar.manager.AvatarStateManager.getInstance().setAlert("Reminder: $title")

                // Mark reminder completed in encrypted database
                if (reminderId != -1L) {
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            app.database.reminderDao().setCompleted(reminderId, true)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }
            }

            Intent.ACTION_BOOT_COMPLETED -> {
                // Reschedule any active upcoming reminders after phone restart
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val upcoming = app.database.reminderDao().getUpcomingRemindersSync(System.currentTimeMillis())
                        upcoming.forEach { reminder ->
                            app.reminderScheduler.schedule(
                                reminderId = reminder.id,
                                title = reminder.title,
                                triggerAtMillis = reminder.remindAt
                            )
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    private fun showNotification(context: Context, reminderId: Long, title: String) {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            reminderId.toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("MARAN AI Reminder")
            .setContentText(title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(title))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notificationId = if (reminderId != -1L) reminderId.toInt() else System.currentTimeMillis().toInt()
        notificationManager.notify(notificationId, notification)
    }

    companion object {
        const val ACTION_TRIGGER_REMINDER = "com.maran.ai.ACTION_TRIGGER_REMINDER"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TIME = "extra_time"
    }
}
