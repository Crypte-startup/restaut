package com.example.ui.screens.orders

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.seed.LikasiDeliveryZones
import com.example.domain.model.Order
import com.example.domain.model.OrderStatus
import com.example.domain.model.PaymentMethod
import com.example.domain.model.SupportConfig
import com.example.ui.components.OrderStatusChip
import com.example.ui.theme.CryptyCharcoalMuted
import com.example.ui.theme.CryptyError
import com.example.ui.theme.CryptyErrorContainer
import com.example.ui.theme.CryptyInfoContainer
import com.example.ui.theme.CryptyOrange
import com.example.ui.theme.CryptyOrangeContainer
import com.example.ui.theme.CryptyOutline
import com.example.ui.theme.CryptySuccess
import com.example.ui.theme.CryptySuccessContainer
import com.example.ui.theme.CryptyWarning
import com.example.util.Formatters
import com.example.util.SupportWhatsAppHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderTrackingScreen(
    order: Order?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onCancelOrder: (reason: String) -> Unit,
    onReorder: (Order) -> Unit,
    onContactSupportForOrder: (String) -> Unit,
    onSubmitReview: (restaurantRating: Int, deliveryRating: Int, comment: String) -> Unit = { _, _, _ -> },
    onShareReceiptText: (Order) -> Unit = {},
    onExportReceiptPdf: (Order) -> Unit = {},
    lastSyncedEpochMs: Long? = null,
    isRefreshing: Boolean = false,
    onContactWhatsAppSupport: ((Order) -> Unit)? = null
) {
    var showCancelDialog by remember { mutableStateOf(false) }
    var cancelReason by remember { mutableStateOf("") }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = order?.reference ?: "Suivi de commande",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("tracking_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh, modifier = Modifier.testTag("tracking_refresh_button")) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Actualiser le statut")
                    }
                }
            )
        }
    ) { padding ->
        if (order == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Commande introuvable.")
            }
            return@Scaffold
        }

        OrderTrackingDetailContent(
            order = order,
            onRequestCancel = { showCancelDialog = true },
            onReorder = onReorder,
            onContactSupportForOrder = onContactSupportForOrder,
            onSubmitReview = onSubmitReview,
            onShareReceiptText = onShareReceiptText,
            onExportReceiptPdf = onExportReceiptPdf,
            lastSyncedEpochMs = lastSyncedEpochMs,
            isRefreshing = isRefreshing,
            onContactWhatsAppSupport = onContactWhatsAppSupport,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        )
    }

    if (showCancelDialog) {
        CancelOrderDialog(
            cancelReason = cancelReason,
            onReasonChange = { cancelReason = it },
            onConfirm = {
                showCancelDialog = false
                onCancelOrder(cancelReason)
            },
            onDismiss = { showCancelDialog = false }
        )
    }
}

@Composable
fun OrderTrackingDetailContent(
    order: Order,
    onRequestCancel: () -> Unit,
    onReorder: (Order) -> Unit,
    onContactSupportForOrder: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onSubmitReview: (restaurantRating: Int, deliveryRating: Int, comment: String) -> Unit = { _, _, _ -> },
    onShareReceiptText: (Order) -> Unit = {},
    onExportReceiptPdf: (Order) -> Unit = {},
    lastSyncedEpochMs: Long? = null,
    isRefreshing: Boolean = false,
    onContactWhatsAppSupport: ((Order) -> Unit)? = null
) {
    val context = LocalContext.current
    val isLiveActive = !order.orderStatus.isTerminal
    val deliveryZone = remember(order.deliveryAddress.neighborhood) {
        LikasiDeliveryZones.resolveZone(order.deliveryAddress.neighborhood)
    }

    LazyColumn(
        modifier = modifier.testTag("tracking_lazy_column"),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Real-time Status Hero Card (Préparation -> En cours -> Livrée)
        item {
            val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
            val pulseAlpha by pulseTransition.animateFloat(
                initialValue = 1f,
                targetValue = 0.28f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 900),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "pulse_alpha"
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CryptyOrangeContainer,
                border = BorderStroke(1.dp, CryptyOrange.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tracking_live_hero_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isLiveActive) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .alpha(pulseAlpha)
                                        .background(CryptyOrange)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Suivi en direct • Likasi",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = CryptyOrange,
                                    modifier = Modifier.testTag("tracking_live_badge")
                                )
                            } else {
                                Text(
                                    text = "Statut final",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CryptyCharcoalMuted
                                )
                            }
                        }
                        OrderStatusChip(status = order.orderStatus)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = order.orderStatus.descriptionFr,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    if (order.orderStatus != OrderStatus.ANNULEE && order.orderStatus != OrderStatus.REMBOURSEE) {
                        Spacer(modifier = Modifier.height(14.dp))
                        val macroStage = when (order.orderStatus) {
                            OrderStatus.COMMANDE_ENVOYEE,
                            OrderStatus.EN_ATTENTE_CONFIRMATION,
                            OrderStatus.CONFIRMEE,
                            OrderStatus.EN_PREPARATION,
                            OrderStatus.PRETE_A_RECUPERER -> 0
                            OrderStatus.RECUPEREE,
                            OrderStatus.EN_COURS_DE_LIVRAISON -> 1
                            OrderStatus.LIVREE -> 2
                            OrderStatus.ANNULEE,
                            OrderStatus.REMBOURSEE -> 0
                        }
                        val targetProgress = when (macroStage) {
                            0 -> 0.33f
                            1 -> 0.68f
                            else -> 1.0f
                        }
                        val animatedProgress by animateFloatAsState(
                            targetValue = targetProgress,
                            animationSpec = tween(durationMillis = 350),
                            label = "macro_progress"
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MacroDeliveryStagePill(
                                icon = Icons.Filled.Restaurant,
                                label = "Préparation",
                                active = macroStage == 0,
                                completed = macroStage > 0,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("macro_phase_preparation")
                            )
                            MacroDeliveryStagePill(
                                icon = Icons.Filled.DeliveryDining,
                                label = "En cours",
                                active = macroStage == 1,
                                completed = macroStage > 1,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("macro_phase_in_delivery")
                            )
                            MacroDeliveryStagePill(
                                icon = Icons.Filled.CheckCircle,
                                label = "Livré",
                                active = macroStage == 2,
                                completed = macroStage >= 2,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("macro_phase_delivered")
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            color = if (macroStage == 2) CryptySuccess else CryptyOrange,
                            trackColor = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(50))
                                .testTag("tracking_macro_progress_bar")
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (!order.scheduledSlotLabel.isNullOrBlank()) {
                                    "Créneau : ${order.scheduledSlotLabel}"
                                } else {
                                    "Délai estimé (${deliveryZone.neighborhood}) : ${deliveryZone.estimatedMinutes}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = CryptyOrange
                                )
                            } else if (lastSyncedEpochMs != null) {
                                Text(
                                    text = "MàJ ${Formatters.formatTime(lastSyncedEpochMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CryptyCharcoalMuted,
                                    modifier = Modifier.testTag("tracking_last_sync_label")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Livraison assurée à Likasi avec suivi GPS simulé de la progression du livreur vers votre position.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CryptyCharcoalMuted
                        )
                    }
                }
            }
        }

        // Cancellation / Refund banner if applicable
        if (order.orderStatus == OrderStatus.ANNULEE || order.orderStatus == OrderStatus.REMBOURSEE) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (order.orderStatus == OrderStatus.REMBOURSEE) CryptyInfoContainer else CryptyErrorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = order.orderStatus.labelFr,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (order.orderStatus == OrderStatus.ANNULEE) CryptyError else MaterialTheme.colorScheme.onSurface
                        )
                        order.cancellationReason?.let {
                            Text("Motif : $it", style = MaterialTheme.typography.bodySmall)
                        }
                        order.refundInfo?.let {
                            Text("Remboursement : $it", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // 8-Step Timeline
        if (order.orderStatus != OrderStatus.ANNULEE && order.orderStatus != OrderStatus.REMBOURSEE) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Progression de la commande",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        val currentIdx = order.orderStatus.stepIndex
                        OrderStatus.timelineSteps.forEachIndexed { idx, step ->
                            val completed = idx <= currentIdx
                            val isCurrent = idx == currentIdx
                            val eventNote = order.statusHistory.lastOrNull {
                                it.statusKey.equals(step.apiKey, ignoreCase = true)
                            }

                            Row(modifier = Modifier.fillMaxWidth()) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isCurrent -> CryptyOrange
                                                    completed -> CryptySuccess
                                                    else -> CryptyOutline
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (completed) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    if (idx < OrderStatus.timelineSteps.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .width(2.dp)
                                                .height(30.dp)
                                                .background(if (idx < currentIdx) CryptySuccess else CryptyOutline)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.padding(bottom = 12.dp)) {
                                    Text(
                                        text = step.labelFr,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        color = if (completed) MaterialTheme.colorScheme.onSurface else CryptyCharcoalMuted
                                    )
                                    if (eventNote != null) {
                                        Text(
                                            text = "${Formatters.formatTime(eventNote.timestampEpochMs)} • ${eventNote.note}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CryptyCharcoalMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Simulated Courier GPS Map (Restaurant -> Likasi route -> Client GPS)
        item {
            CourierLiveMapCard(order = order)
        }

        // Order Summary & Delivery Address
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(order.restaurantName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Référence : ${order.reference} • ${Formatters.formatDateTime(order.createdAtEpochMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CryptyCharcoalMuted
                    )
                    if (!order.scheduledSlotLabel.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Créneau souhaité : ${order.scheduledSlotLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CryptyOrange,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    HorizontalDivider()
                    order.items.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${item.quantity}x ${item.mealName}", style = MaterialTheme.typography.bodyMedium)
                                if (item.optionsSummary.isNotBlank()) {
                                    Text(item.optionsSummary, style = MaterialTheme.typography.bodySmall, color = CryptyCharcoalMuted)
                                }
                                if (item.specialInstructions.isNotBlank()) {
                                    Text("Note : ${item.specialInstructions}", style = MaterialTheme.typography.bodySmall, color = CryptyCharcoalMuted)
                                }
                            }
                            Text(
                                text = Formatters.formatCdf(item.unitPriceCdf * item.quantity),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Paiement (${order.paymentMethod.labelFr})", style = MaterialTheme.typography.bodySmall, color = CryptyCharcoalMuted)
                        Text(order.paymentStatus.labelFr, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                    if (order.paymentMethod == PaymentMethod.CASH_ON_DELIVERY && order.cashTenderedCdf != null) {
                        val change = (order.cashTenderedCdf - order.totalCdf).coerceAtLeast(0L)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Payments, contentDescription = null, tint = CryptySuccess, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Billet prévu : ${Formatters.formatCdf(order.cashTenderedCdf)} • Monnaie à préparer : ${Formatters.formatCdf(change)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CryptySuccess,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = Formatters.formatCdf(order.totalCdf),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = CryptyOrange
                        )
                    }
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text("Adresse de livraison (Likasi)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(order.deliveryAddress.formattedSummary(), style = MaterialTheme.typography.bodySmall)
                            if (order.deliveryAddress.instructions.isNotBlank()) {
                                Text(
                                    text = "Instructions de livraison : ${order.deliveryAddress.instructions}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CryptyOrange,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.testTag("tracking_delivery_instructions")
                                )
                            }
                            Text("Contact : ${order.contactPhone}", style = MaterialTheme.typography.bodySmall, color = CryptyCharcoalMuted)
                        }
                    }
                }
            }
        }

        // Receipt Share / Export PDF Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Reçu de commande",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Partagez le récapitulatif sur WhatsApp ou générez un reçu PDF.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CryptyCharcoalMuted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onShareReceiptText(order) },
                            border = BorderStroke(1.dp, CryptyOrange),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_receipt_text_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Partager", color = CryptyOrange, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        Button(
                            onClick = { onExportReceiptPdf(order) },
                            colors = ButtonDefaults.buttonColors(containerColor = CryptyOrange),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_receipt_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("PDF", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Post-delivery Rating & Review Card
        if (order.orderStatus == OrderStatus.LIVREE) {
            item {
                val existingReview = order.review
                if (existingReview != null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = CryptySuccessContainer,
                        border = BorderStroke(1.dp, CryptySuccess.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("submitted_review_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Merci pour votre avis !",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = CryptySuccess
                            )
                            Text(
                                text = "Restaurant (${order.restaurantName}) : ${existingReview.restaurantRating}/5 ★",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Livraison CRYPTY : ${existingReview.deliveryRating}/5 ★",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (existingReview.comment.isNotBlank()) {
                                Text(
                                    text = "« ${existingReview.comment} »",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CryptyCharcoalMuted
                                )
                            }
                            Text(
                                text = "Envoyé le ${Formatters.formatDateTime(existingReview.submittedAtEpochMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CryptyCharcoalMuted
                            )
                        }
                    }
                } else {
                    var restaurantRating by remember(order.id) { mutableIntStateOf(5) }
                    var deliveryRating by remember(order.id) { mutableIntStateOf(5) }
                    var comment by remember(order.id) { mutableStateOf("") }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, CryptyOrange.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("review_form_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Évaluer cette commande",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Votre retour aide nos partenaires à Likasi et améliore la livraison directe CRYPTY.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CryptyCharcoalMuted
                            )
                            RatingSelectorRow(
                                label = "Restaurant (${order.restaurantName})",
                                rating = restaurantRating,
                                tagPrefix = "restaurant_star",
                                onSelect = { restaurantRating = it }
                            )
                            RatingSelectorRow(
                                label = "Livraison CRYPTY",
                                rating = deliveryRating,
                                tagPrefix = "delivery_star",
                                onSelect = { deliveryRating = it }
                            )
                            OutlinedTextField(
                                value = comment,
                                onValueChange = { comment = it },
                                label = { Text("Commentaire (optionnel)") },
                                placeholder = { Text("Ex. Plat bien chaud, livraison ponctuelle...") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("review_comment_input")
                            )
                            Button(
                                onClick = { onSubmitReview(restaurantRating, deliveryRating, comment) },
                                colors = ButtonDefaults.buttonColors(containerColor = CryptyOrange),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("submit_review_button")
                            ) {
                                Text("Envoyer mon avis", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Actions: WhatsApp Contact Support, Ticket Support, Reorder, Cancel (when permitted)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        if (onContactWhatsAppSupport != null) {
                            onContactWhatsAppSupport(order)
                        } else {
                            SupportWhatsAppHelper.openWhatsAppSupport(
                                context = context,
                                supportConfig = SupportConfig(whatsappNumber = BuildConfig.SUPPORT_WHATSAPP),
                                order = order
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CryptySuccess),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("tracking_whatsapp_support_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Contact Support (WhatsApp • ${order.reference})",
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = { onContactSupportForOrder(order.id) },
                    border = BorderStroke(1.dp, CryptyOrange),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("tracking_support_button")
                ) {
                    Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = CryptyOrange)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Contacter le support pour cette commande", color = CryptyOrange, fontWeight = FontWeight.SemiBold)
                }

                if (order.orderStatus.isTerminal) {
                    Button(
                        onClick = { onReorder(order) },
                        colors = ButtonDefaults.buttonColors(containerColor = CryptyOrange),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("tracking_reorder_button")
                    ) {
                        Text("Recommander ces plats", fontWeight = FontWeight.Bold)
                    }
                }

                if (order.orderStatus.isCancellable) {
                    OutlinedButton(
                        onClick = onRequestCancel,
                        border = BorderStroke(1.dp, CryptyError),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("cancel_order_button")
                    ) {
                        Icon(Icons.Filled.Cancel, contentDescription = null, tint = CryptyError)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Annuler la commande", color = CryptyError, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RatingSelectorRow(
    label: String,
    rating: Int,
    tagPrefix: String,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "$label : $rating/5",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            (1..5).forEach { star ->
                val filled = star <= rating
                IconButton(
                    onClick = { onSelect(star) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("${tagPrefix}_$star")
                ) {
                    Icon(
                        imageVector = if (filled) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = "$label $star sur 5",
                        tint = if (filled) CryptyWarning else CryptyCharcoalMuted,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MacroDeliveryStagePill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    completed: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        completed -> CryptySuccess.copy(alpha = 0.16f)
        active -> CryptyOrange
        else -> Color.White.copy(alpha = 0.72f)
    }
    val fgColor = when {
        completed -> CryptySuccess
        active -> Color.White
        else -> CryptyCharcoalMuted
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (active || completed) FontWeight.Bold else FontWeight.Medium,
                color = fgColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun CancelOrderDialog(
    cancelReason: String,
    onReasonChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Annuler la commande ?", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Vous pouvez annuler tant que le restaurant n'a pas encore commencé la préparation.")
                OutlinedTextField(
                    value = cancelReason,
                    onValueChange = onReasonChange,
                    label = { Text("Motif (optionnel)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = CryptyError)
            ) {
                Text("Confirmer l'annulation")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Retour") }
        }
    )
}
