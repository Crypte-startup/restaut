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
import com.example.CryptyApplication
import com.example.MainActivity
import com.example.R
import com.example.domain.model.CartItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Discreet local notification scheduler for abandoned carts in Likasi.
 * Uses non-exact AlarmManager scheduling (no restricted exact-alarm permissions)
 * and honors NotificationSettings.cartRemindersEnabled + Android 13 POST_NOTIFICATIONS.
 */
object CartReminderScheduler {
    const val CART_CHANNEL_ID = "crypty_cart_reminder_channel"
    const val CART_NOTIFICATION_ID = 42077
    const val DEFAULT_IDLE_THRESHOLD_MS = 30 * 60 * 1000L // 30 minutes
    private const val REQUEST_CODE = 42078

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CART_CHANNEL_ID,
                "Rappels de panier CRYPTY",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Rappels discrets lorsqu'un panier reste en attente"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun scheduleOrCancel(
        context: Context,
        cartItems: List<CartItem>,
        delayMs: Long = DEFAULT_IDLE_THRESHOLD_MS
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, CartReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        if (cartItems.isEmpty()) return

        ensureChannel(context)
        val triggerAt = System.currentTimeMillis() + delayMs
        alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, CartReminderReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pendingIntent)
    }

    fun showDiscreetCartNotification(
        context: Context,
        totalQuantity: Int,
        restaurantName: String
    ) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE + 1,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val itemLabel = if (totalQuantity > 1) "$totalQuantity articles" else "1 article"
        val notification = NotificationCompat.Builder(context, CART_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Votre panier vous attend")
            .setContentText("$itemLabel chez $restaurantName à Likasi — finalisez quand vous voulez.")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(CART_NOTIFICATION_ID, notification)
    }
}

class CartReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as? CryptyApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val reminderInfo = app.repository.checkAndTriggerAbandonedCartReminder()
                if (reminderInfo != null) {
                    CartReminderScheduler.showDiscreetCartNotification(
                        context = context,
                        totalQuantity = reminderInfo.first,
                        restaurantName = reminderInfo.second
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
