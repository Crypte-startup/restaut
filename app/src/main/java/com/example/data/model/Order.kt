package com.example.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class OrderStatus(
    val apiKey: String,
    val labelFr: String,
    val stepIndex: Int,
    val descriptionFr: String
) {
    @SerialName("commande_envoyee")
    COMMANDE_ENVOYEE(
        apiKey = "commande_envoyee",
        labelFr = "Commande envoyée",
        stepIndex = 0,
        descriptionFr = "Votre commande a été transmise à CRYPTY."
    ),
    @SerialName("en_attente_confirmation")
    EN_ATTENTE_CONFIRMATION(
        apiKey = "en_attente_confirmation",
        labelFr = "En attente de confirmation",
        stepIndex = 1,
        descriptionFr = "Vérification en cours avec le restaurant et le paiement."
    ),
    @SerialName("confirmee")
    CONFIRMEE(
        apiKey = "confirmee",
        labelFr = "Confirmée",
        stepIndex = 2,
        descriptionFr = "Commande validée et transmise en cuisine."
    ),
    @SerialName("en_preparation")
    EN_PREPARATION(
        apiKey = "en_preparation",
        labelFr = "En préparation",
        stepIndex = 3,
        descriptionFr = "Le restaurant prépare actuellement vos plats."
    ),
    @SerialName("prete_a_recuperer")
    PRETE_A_RECUPERER(
        apiKey = "prete_a_recuperer",
        labelFr = "Prête à récupérer",
        stepIndex = 4,
        descriptionFr = "Votre commande est prête au comptoir du restaurant."
    ),
    @SerialName("recuperee")
    RECUPEREE(
        apiKey = "recuperee",
        labelFr = "Récupérée",
        stepIndex = 5,
        descriptionFr = "Le fondateur CRYPTY a récupéré votre commande."
    ),
    @SerialName("en_cours_de_livraison")
    EN_COURS_DE_LIVRAISON(
        apiKey = "en_cours_de_livraison",
        labelFr = "En cours de livraison",
        stepIndex = 6,
        descriptionFr = "Le fondateur CRYPTY est en route vers votre adresse à Likasi."
    ),
    @SerialName("livree")
    LIVREE(
        apiKey = "livree",
        labelFr = "Livrée",
        stepIndex = 7,
        descriptionFr = "Commande remise avec succès. Bon appétit !"
    ),
    @SerialName("annulee")
    ANNULEE(
        apiKey = "annulee",
        labelFr = "Annulée",
        stepIndex = -1,
        descriptionFr = "Cette commande a été annulée."
    ),
    @SerialName("remboursee")
    REMBOURSEE(
        apiKey = "remboursee",
        labelFr = "Remboursée",
        stepIndex = -2,
        descriptionFr = "Le remboursement de cette commande a été effectué."
    );

    val isTerminal: Boolean
        get() = this == LIVREE || this == ANNULEE || this == REMBOURSEE

    val isCancellable: Boolean
        get() = this == COMMANDE_ENVOYEE || this == EN_ATTENTE_CONFIRMATION

    companion object {
        val timelineSteps: List<OrderStatus> = listOf(
            COMMANDE_ENVOYEE,
            EN_ATTENTE_CONFIRMATION,
            CONFIRMEE,
            EN_PREPARATION,
            PRETE_A_RECUPERER,
            RECUPEREE,
            EN_COURS_DE_LIVRAISON,
            LIVREE
        )

        fun fromApiKey(key: String): OrderStatus =
            entries.firstOrNull { it.apiKey.equals(key, ignoreCase = true) } ?: COMMANDE_ENVOYEE
    }
}

@Serializable
enum class PaymentMethod(
    val apiKey: String,
    val labelFr: String,
    val subtitleFr: String,
    val isMobileMoney: Boolean
) {
    @SerialName("mpesa")
    MPESA("mpesa", "M-Pesa", "Vodacom RDC • Vérification serveur requise", true),
    @SerialName("airtel_money")
    AIRTEL_MONEY("airtel_money", "Airtel Money", "Airtel RDC • Vérification serveur requise", true),
    @SerialName("orange_money")
    ORANGE_MONEY("orange_money", "Orange Money", "Orange RDC • Vérification serveur requise", true),
    @SerialName("cash_on_delivery")
    CASH_ON_DELIVERY("cash_on_delivery", "Paiement à la livraison", "Espèces en CDF à la réception", false);

    companion object {
        fun fromApiKey(key: String): PaymentMethod =
            entries.firstOrNull { it.apiKey.equals(key, ignoreCase = true) } ?: CASH_ON_DELIVERY
    }
}

@Serializable
enum class PaymentStatus(val apiKey: String, val labelFr: String) {
    @SerialName("pending")
    PENDING("pending", "En attente"),
    @SerialName("awaiting_verification")
    AWAITING_VERIFICATION("awaiting_verification", "Vérification serveur requise"),
    @SerialName("paid")
    PAID("paid", "Payé et vérifié"),
    @SerialName("cash_due")
    CASH_DUE("cash_due", "À régler à la livraison"),
    @SerialName("failed")
    FAILED("failed", "Échec du paiement"),
    @SerialName("refunded")
    REFUNDED("refunded", "Remboursé");

    companion object {
        fun fromApiKey(key: String): PaymentStatus =
            entries.firstOrNull { it.apiKey.equals(key, ignoreCase = true) } ?: PENDING
    }
}

@Serializable
data class OrderItemSnapshot(
    @SerialName("meal_id") val mealId: String,
    @SerialName("meal_name") val mealName: String,
    @SerialName("quantity") val quantity: Int,
    @SerialName("unit_price_cdf") val unitPriceCdf: Long,
    @SerialName("options_summary") val optionsSummary: String = "",
    @SerialName("special_instructions") val specialInstructions: String = "",
    @SerialName("selected_options") val selectedOptions: Map<String, MealOptionChoice> = emptyMap(),
    @SerialName("selected_extras") val selectedExtras: List<ExtraIngredient> = emptyList()
)

@Serializable
data class OrderStatusEvent(
    @SerialName("status") val statusKey: String,
    @SerialName("timestamp_epoch_ms") val timestampEpochMs: Long,
    @SerialName("note") val note: String = ""
)

@Serializable
data class OrderReview(
    @SerialName("restaurant_rating") val restaurantRating: Int,
    @SerialName("delivery_rating") val deliveryRating: Int,
    @SerialName("comment") val comment: String = "",
    @SerialName("submitted_at_epoch_ms") val submittedAtEpochMs: Long
)

@Serializable
data class Order(
    @SerialName("id") val id: String,
    @SerialName("reference") val reference: String,
    @SerialName("restaurant_id") val restaurantId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("items") val items: List<OrderItemSnapshot>,
    @SerialName("subtotal") val subtotal: Long,
    @SerialName("delivery_fee") val deliveryFee: Long,
    @SerialName("total") val total: Long,
    @SerialName("payment_method") val paymentMethod: PaymentMethod,
    @SerialName("payment_status") val paymentStatus: PaymentStatus,
    @SerialName("order_status") val orderStatus: OrderStatus,
    @SerialName("delivery_address") val deliveryAddress: Address,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("restaurant_name") val restaurantName: String = "",
    @SerialName("service_fee_cdf") val serviceFeeCdf: Long = 0L,
    @SerialName("discount_cdf") val discountCdf: Long = 0L,
    @SerialName("promo_code") val promoCode: String? = null,
    @SerialName("contact_phone") val contactPhone: String = "",
    @SerialName("status_history") val statusHistory: List<OrderStatusEvent> = emptyList(),
    @SerialName("refund_info") val refundInfo: String? = null,
    @SerialName("cancellation_reason") val cancellationReason: String? = null,
    @SerialName("scheduled_slot_label") val scheduledSlotLabel: String? = null,
    @SerialName("cash_tendered_cdf") val cashTenderedCdf: Long? = null,
    @SerialName("review") val review: OrderReview? = null
) {
    val subtotalCdf: Long get() = subtotal
    val deliveryFeeCdf: Long get() = deliveryFee
    val totalCdf: Long get() = total
    val createdAtEpochMs: Long get() = createdAt
}
