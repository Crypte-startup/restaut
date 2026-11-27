package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.CryptyApplication
import com.example.MainActivity
import com.example.R
import com.example.domain.model.OrderStatus
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CryptyFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val app = applicationContext as? CryptyApplication ?: return
        serviceScope.launch {
            app.repository.saveFcmToken(token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val parsed = OrderPushNotificationHelper.parsePushMessage(
            data = message.data,
            notificationTitle = message.notification?.title,
            notificationBody = message.notification?.body
        ) ?: return

        val app = applicationContext as? CryptyApplication
        if (app != null) {
            serviceScope.launch {
                val shouldNotify = app.repository.handleIncomingFcmPush(parsed)
                if (shouldNotify) {
                    showSystemNotification(
                        context = applicationContext,
                        title = parsed.title,
                        body = parsed.body,
                        orderId = parsed.orderId,
                        type = parsed.type
                    )
                }
            }
        } else {
            showSystemNotification(
                context = applicationContext,
                title = parsed.title,
                body = parsed.body,
                orderId = parsed.orderId,
                type = parsed.type
            )
        }
    }

    companion object {
        const val CHANNEL_ID = "crypty_orders_channel"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.default_notification_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Mises à jour de vos commandes et offres CRYPTY à Likasi"
                }
                manager.createNotificationChannel(channel)
            }
        }

        fun buildOrderTrackingPendingIntent(
            context: Context,
            orderId: String?,
            type: String = "order_update"
        ): PendingIntent {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
                putExtra(OrderPushNotificationHelper.EXTRA_NOTIFICATION_TYPE, type)
                if (!orderId.isNullOrBlank()) {
                    action = OrderPushNotificationHelper.ACTION_OPEN_ORDER_TRACKING
                    putExtra(OrderPushNotificationHelper.EXTRA_ORDER_ID, orderId)
                }
            }
            val requestCode = orderId?.hashCode() ?: 1001
            return PendingIntent.getActivity(
                context,
                requestCode,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun showOrderStatusNotification(
            context: Context,
            orderId: String,
            orderReference: String,
            restaurantName: String?,
            status: OrderStatus
        ) {
            val (title, body) = OrderPushNotificationHelper.buildOrderStatusCopy(
                status = status,
                orderReference = orderReference,
                restaurantName = restaurantName
            )
            showSystemNotification(
                context = context,
                title = title,
                body = body,
                orderId = orderId,
                type = "order_update"
            )
        }

        fun showSystemNotification(
            context: Context,
            title: String,
            body: String,
            orderId: String? = null,
            type: String = "order_update"
        ) {
            ensureChannel(context)
            if (!OrderPushNotificationHelper.hasNotificationPermission(context)) return

            val pendingIntent = buildOrderTrackingPendingIntent(
                context = context,
                orderId = orderId,
                type = type
            )
            val notificationId = if (!orderId.isNullOrBlank()) {
                (orderId.hashCode() and 0x7FFFFFFF).coerceAtLeast(1)
            } else {
                ((System.currentTimeMillis() % Int.MAX_VALUE).toInt()).coerceAtLeast(1)
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

            NotificationManagerCompat.from(context)
                .notify(notificationId, notification)
        }
    }
}

