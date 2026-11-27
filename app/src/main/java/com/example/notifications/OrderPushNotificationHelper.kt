package com.example.notifications

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.local.NotificationSettings
import com.example.domain.model.OrderStatus
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging

data class ParsedPushPayload(
    val title: String,
    val body: String,
    val type: String,
    val orderId: String?,
    val orderReference: String?,
    val orderStatus: OrderStatus?,
    val statusNote: String? = null
)

/**
 * Centralizes Firebase Cloud Messaging (FCM) order-status payload parsing,
 * localized French push copy generation, topic subscriptions, and deep-link constants.
 */
object OrderPushNotificationHelper {

    const val ACTION_OPEN_ORDER_TRACKING = "com.example.action.OPEN_ORDER_TRACKING"
    const val EXTRA_ORDER_ID = "crypty_extra_order_id"
    const val EXTRA_NOTIFICATION_TYPE = "crypty_extra_notification_type"

    const val TOPIC_ORDER_UPDATES = "crypty_orders_updates"
    const val TOPIC_PROMOTIONS = "crypty_likasi_promos"

    fun parseOrderStatus(rawStatus: String?): OrderStatus? {
        val normalized = rawStatus
            ?.trim()
            ?.lowercase()
            ?.replace("-", "_")
            ?.replace(" ", "_")
            ?.takeIf { it.isNotEmpty() }
            ?: return null

        OrderStatus.entries.firstOrNull {
            it.apiKey.equals(normalized, ignoreCase = true) ||
                it.name.equals(normalized, ignoreCase = true)
        }?.let { return it }

        return when (normalized) {
            "preparation", "preparing", "preparation_en_cours", "in_preparation" ->
                OrderStatus.EN_PREPARATION
            "ready", "ready_for_pickup", "prete" ->
                OrderStatus.PRETE_A_RECUPERER
            "picked_up" ->
                OrderStatus.RECUPEREE
            "en_route", "on_the_way", "in_transit", "delivering", "out_for_delivery", "en_livraison" ->
                OrderStatus.EN_COURS_DE_LIVRAISON
            "delivered" ->
                OrderStatus.LIVREE
            "confirmed", "accepted" ->
                OrderStatus.CONFIRMEE
            "pending", "awaiting_confirmation" ->
                OrderStatus.EN_ATTENTE_CONFIRMATION
            "sent", "created" ->
                OrderStatus.COMMANDE_ENVOYEE
            "cancelled", "canceled" ->
                OrderStatus.ANNULEE
            "refunded" ->
                OrderStatus.REMBOURSEE
            else -> null
        }
    }

    fun buildOrderStatusCopy(
        status: OrderStatus,
        orderReference: String? = null,
        restaurantName: String? = null
    ): Pair<String, String> {
        val refTag = orderReference?.takeIf { it.isNotBlank() }
        val refSuffix = if (refTag != null) " $refTag" else ""
        val restPhrase = restaurantName?.takeIf { it.isNotBlank() }?.let { " chez $it" }.orEmpty()

        return when (status) {
            OrderStatus.COMMANDE_ENVOYEE ->
                "Commande$refSuffix envoyée" to
                    "Votre commande$restPhrase a bien été transmise à CRYPTY."
            OrderStatus.EN_ATTENTE_CONFIRMATION ->
                "Confirmation en attente • ${refTag ?: "CRYPTY"}" to
                    "Vérification en cours avec le restaurant$restPhrase."
            OrderStatus.CONFIRMEE ->
                "Commande$refSuffix confirmée" to
                    "Le restaurant$restPhrase a validé votre commande."
            OrderStatus.EN_PREPARATION ->
                "Préparation en cours • ${refTag ?: "CRYPTY"}" to
                    "Votre repas$restPhrase est actuellement en préparation en cuisine."
            OrderStatus.PRETE_A_RECUPERER ->
                "Commande$refSuffix prête" to
                    "Votre commande$restPhrase est prête et attend le livreur CRYPTY."
            OrderStatus.RECUPEREE ->
                "Commande$refSuffix récupérée" to
                    "Le livreur CRYPTY vient de récupérer votre repas."
            OrderStatus.EN_COURS_DE_LIVRAISON ->
                "Livreur en route • ${refTag ?: "CRYPTY"}" to
                    "Votre commande$restPhrase est en route vers votre adresse à Likasi !"
            OrderStatus.LIVREE ->
                "Commande$refSuffix livrée" to
                    "Votre commande$restPhrase a été livrée avec succès. Bon appétit !"
            OrderStatus.ANNULEE ->
                "Commande$refSuffix annulée" to
                    "Votre commande$restPhrase a été annulée."
            OrderStatus.REMBOURSEE ->
                "Commande$refSuffix remboursée" to
                    "Le remboursement de votre commande a été effectué."
        }
    }

    fun parsePushMessage(
        data: Map<String, String>,
        notificationTitle: String? = null,
        notificationBody: String? = null
    ): ParsedPushPayload? {
        val orderId = data["order_id"]?.takeIf { it.isNotBlank() }
            ?: data["orderId"]?.takeIf { it.isNotBlank() }
        val orderReference = data["order_reference"]?.takeIf { it.isNotBlank() }
            ?: data["reference"]?.takeIf { it.isNotBlank() }
        val restaurantName = data["restaurant_name"]?.takeIf { it.isNotBlank() }
            ?: data["restaurantName"]?.takeIf { it.isNotBlank() }
        val rawStatus = data["order_status"] ?: data["status"]
        val parsedStatus = parseOrderStatus(rawStatus)
        val statusNote = data["note"]?.takeIf { it.isNotBlank() }
            ?: data["status_note"]?.takeIf { it.isNotBlank() }

        val type = data["type"]?.takeIf { it.isNotBlank() }
            ?: if (orderId != null || parsedStatus != null) "order_update" else "general"

        val generatedCopy = parsedStatus?.let {
            buildOrderStatusCopy(it, orderReference, restaurantName)
        }

        val resolvedTitle = notificationTitle?.takeIf { it.isNotBlank() }
            ?: data["title"]?.takeIf { it.isNotBlank() }
            ?: generatedCopy?.first
            ?: "CRYPTY Likasi"

        val resolvedBody = notificationBody?.takeIf { it.isNotBlank() }
            ?: data["body"]?.takeIf { it.isNotBlank() }
            ?: data["message"]?.takeIf { it.isNotBlank() }
            ?: generatedCopy?.second
            ?: return null

        return ParsedPushPayload(
            title = resolvedTitle,
            body = resolvedBody,
            type = type,
            orderId = orderId,
            orderReference = orderReference,
            orderStatus = parsedStatus,
            statusNote = statusNote
        )
    }

    fun shouldShowSystemNotification(type: String, settings: NotificationSettings): Boolean {
        return when (type.lowercase()) {
            "promo", "promotion", "promotions" -> settings.promotionsEnabled
            "cart_reminder" -> settings.cartRemindersEnabled
            "order_update", "order_status", "order_created", "order_cancelled" -> settings.orderUpdatesEnabled
            else -> true
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isFirebaseConfigured(context: Context): Boolean = runCatching {
        FirebaseApp.getApps(context).isNotEmpty()
    }.getOrDefault(false)

    fun fetchFcmToken(context: Context, onToken: (String?) -> Unit) {
        if (!isFirebaseConfigured(context)) {
            onToken(null)
            return
        }
        runCatching {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    onToken(token?.takeIf { it.isNotBlank() })
                }
                .addOnFailureListener {
                    onToken(null)
                }
        }.onFailure {
            onToken(null)
        }
    }

    fun syncTopicSubscriptions(context: Context, settings: NotificationSettings) {
        if (!isFirebaseConfigured(context)) return
        runCatching {
            val messaging = FirebaseMessaging.getInstance()
            if (settings.orderUpdatesEnabled) {
                messaging.subscribeToTopic(TOPIC_ORDER_UPDATES)
            } else {
                messaging.unsubscribeFromTopic(TOPIC_ORDER_UPDATES)
            }
            if (settings.promotionsEnabled) {
                messaging.subscribeToTopic(TOPIC_PROMOTIONS)
            } else {
                messaging.unsubscribeFromTopic(TOPIC_PROMOTIONS)
            }
        }
    }

    fun maskToken(token: String?): String {
        val clean = token?.trim().orEmpty()
        if (clean.isEmpty()) return "Aucun token généré"
        if (clean.length <= 14) return clean
        return "${clean.take(8)}…${clean.takeLast(6)}"
    }
}
