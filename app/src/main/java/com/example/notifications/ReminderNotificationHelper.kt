package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.AccountingFormatters
import com.example.model.CurrencyOption
import com.example.model.PaymentReminder
import com.example.model.ReminderStatus
import java.util.Calendar

object ReminderNotificationHelper {
  const val CHANNEL_ID = "cashbook_payment_reminders"
  private const val EXTRA_TITLE = "extra_title"
  private const val EXTRA_BODY = "extra_body"
  private const val EXTRA_NOTIF_ID = "extra_notif_id"

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          "Payment & Receipt Reminders",
          NotificationManager.IMPORTANCE_HIGH,
        ).apply {
          description = "Alerts for upcoming and overdue customer receipts, supplier payments, purchases, and expenses."
        }
      manager.createNotificationChannel(channel)
    }
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
  }

  fun scheduleReminder(context: Context, reminder: PaymentReminder, currency: CurrencyOption) {
    if (reminder.status == ReminderStatus.COMPLETED.wireValue) {
      cancelReminder(context, reminder.id)
      return
    }
    val triggerAt = parseLocalDateTimeMillis(reminder.reminderDateIso, reminder.reminderTime) ?: return
    if (triggerAt <= System.currentTimeMillis()) return

    val amountLabel =
      if (reminder.amountPaise > 0L) {
        " (${AccountingFormatters.formatCurrency(reminder.amountPaise, currency)})"
      } else {
        ""
      }
    val partyPrefix = reminder.partyName?.takeIf { it.isNotBlank() }?.let { "$it • " }.orEmpty()
    val body = "${partyPrefix}Due ${AccountingFormatters.formatIsoDate(reminder.dueDateIso)}$amountLabel"

    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent =
      Intent(context, ReminderNotificationReceiver::class.java).apply {
        putExtra(EXTRA_TITLE, reminder.title)
        putExtra(EXTRA_BODY, body)
        putExtra(EXTRA_NOTIF_ID, reminder.id.hashCode())
      }
    val pending =
      PendingIntent.getBroadcast(
        context,
        reminder.id.hashCode(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
  }

  fun cancelReminder(context: Context, reminderId: String) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, ReminderNotificationReceiver::class.java)
    val pending =
      PendingIntent.getBroadcast(
        context,
        reminderId.hashCode(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    alarmManager.cancel(pending)
  }

  fun postImmediateNotification(
    context: Context,
    notificationId: Int,
    title: String,
    body: String,
  ): Boolean {
    if (!hasNotificationPermission(context)) return false
    ensureChannel(context)

    val launchIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val contentIntent =
      PendingIntent.getActivity(
        context,
        notificationId,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val notification =
      NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(contentIntent)
        .build()

    NotificationManagerCompat.from(context).notify(notificationId, notification)
    return true
  }

  private fun parseLocalDateTimeMillis(dateIso: String, timeHm: String): Long? {
    val dParts = dateIso.split("-")
    val tParts = timeHm.split(":")
    if (dParts.size != 3 || tParts.size != 2) return null
    return try {
      val cal = Calendar.getInstance()
      cal.set(
        dParts[0].toInt(),
        dParts[1].toInt() - 1,
        dParts[2].toInt(),
        tParts[0].toInt().coerceIn(0, 23),
        tParts[1].toInt().coerceIn(0, 59),
        0,
      )
      cal.set(Calendar.MILLISECOND, 0)
      cal.timeInMillis
    } catch (_: Exception) {
      null
    }
  }

  internal fun extractPayload(intent: Intent): Triple<Int, String, String> {
    val id = intent.getIntExtra(EXTRA_NOTIF_ID, (System.currentTimeMillis() % 100000).toInt())
    val title = intent.getStringExtra(EXTRA_TITLE) ?: "Payment Reminder"
    val body = intent.getStringExtra(EXTRA_BODY) ?: "You have a pending payment or receipt due."
    return Triple(id, title, body)
  }
}

class ReminderNotificationReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val (id, title, body) = ReminderNotificationHelper.extractPayload(intent)
    ReminderNotificationHelper.postImmediateNotification(context, id, title, body)
  }
}
