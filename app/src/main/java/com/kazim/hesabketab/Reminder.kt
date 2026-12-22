package com.kazim.hesabketab

import android.app.*
import android.content.*
import android.os.Build
import android.content.pm.PackageManager
import java.util.Calendar

class Reminder : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val minute = context.getSharedPreferences("options", 0).getInt("minute", -1)
        schedule(context, minute)
        if (minute < 0 || intent.action != null) return
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("daily", "یادآوری روزانه", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        manager.notify(1, Notification.Builder(context, "daily").setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("حساب و کتاب").setContentText("مصارف امروز را ثبت کردید؟")
            .setAutoCancel(true).setContentIntent(open).build())
    }
    companion object {
        fun schedule(context: Context, minute: Int) {
            val alarm = context.getSystemService(AlarmManager::class.java)
            val token = PendingIntent.getBroadcast(context, 0, Intent(context, Reminder::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            alarm.cancel(token)
            if (minute < 0) return
            val time = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, minute / 60)
                set(Calendar.MINUTE, minute % 60)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DATE, 1)
            }
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time.timeInMillis, token)
        }
    }
}
