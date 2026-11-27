package com.example.ui.screens.orders

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Order
import com.example.domain.model.PaymentMethod
import com.example.ui.components.OrderStatusChip
import com.example.ui.theme.CryptyCharcoalMuted
import com.example.ui.theme.CryptyError
import com.example.ui.theme.CryptyOrange
import com.example.ui.theme.CryptyOrangeContainer
import com.example.ui.theme.CryptySuccess
import com.example.util.Formatters

@Composable
fun PastOrderDetailsDialog(
    order: Order,
    onDismiss: () -> Unit,
    onOneClickReorder: (Order) -> Unit,
    onOpenTracking: (String) -> Unit,
    onDeleteFromHistory: ((String) -> Unit)? = null
) {
    BackHandler(onBack = onDismiss)

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.48f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .heightIn(max = 440.dp)
                .testTag("past_order_details_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = order.restaurantName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${order.reference} • ${Formatters.formatDateTime(order.createdAtEpochMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CryptyCharcoalMuted
                        )
                    }
                    OrderStatusChip(status = order.orderStatus)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .testTag("past_order_details_dialog_body"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CryptyOrangeContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Storage,
                                contentDescription = null,
                                tint = CryptyOrange,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Commande archivée localement (Room)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = CryptyOrange
                            )
                        }
                    }

                    Text(
                        text = "Articles commandés (${order.items.sumOf { it.quantity }})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    order.items.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.quantity}x ${item.mealName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (item.optionsSummary.isNotBlank()) {
                                    Text(
                                        text = item.optionsSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CryptyCharcoalMuted
                                    )
                                }
                                if (item.specialInstructions.isNotBlank()) {
                                    Text(
                                        text = "Note : ${item.specialInstructions}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CryptyCharcoalMuted
                                    )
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

                    DetailAmountRow("Sous-total", Formatters.formatCdf(order.subtotalCdf))
                    DetailAmountRow("Livraison (${order.deliveryAddress.neighborhood})", Formatters.formatCdf(order.deliveryFeeCdf))
                    if (order.serviceFeeCdf > 0) {
                        DetailAmountRow("Frais de service", Formatters.formatCdf(order.serviceFeeCdf))
                    }
                    if (order.discountCdf > 0) {
                        DetailAmountRow(
                            label = if (!order.promoCode.isNullOrBlank()) "Remise (${order.promoCode})" else "Remise fidélité / promo",
                            value = "-${Formatters.formatCdf(order.discountCdf)}",
                            highlightColor = CryptySuccess
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total payé", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = Formatters.formatCdf(order.totalCdf),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = CryptyOrange
                        )
                    }

                    HorizontalDivider()

                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text("Adresse (Likasi)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(order.deliveryAddress.formattedSummary(), style = MaterialTheme.typography.bodySmall)
                            if (order.deliveryAddress.instructions.isNotBlank()) {
                                Text(
                                    text = "Instructions : ${order.deliveryAddress.instructions}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CryptyCharcoalMuted
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Payments, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${order.paymentMethod.labelFr} • ${order.paymentStatus.labelFr}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CryptyCharcoalMuted
                        )
                    }

                    if (order.paymentMethod == PaymentMethod.CASH_ON_DELIVERY && order.cashTenderedCdf != null) {
                        Text(
                            text = "Billet préparé : ${Formatters.formatCdf(order.cashTenderedCdf)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CryptySuccess
                        )
                    }

                    order.review?.let { rev ->
                        Text(
                            text = "Votre note : ${rev.restaurantRating}/5 Resto • ${rev.deliveryRating}/5 Livraison${if (rev.comment.isNotBlank()) " — \"${rev.comment}\"" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CryptySuccess,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    order.cancellationReason?.let { reason ->
                        Text(
                            text = "Motif d'annulation : $reason",
                            style = MaterialTheme.typography.bodySmall,
                            color = CryptyError
                        )
                    }
                }

                HorizontalDivider()

                Button(
                    onClick = {
                        onOneClickReorder(order)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CryptyOrange),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("past_order_detail_reorder_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Recommander en 1 clic", fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenTracking(order.id)
                        },
                        border = BorderStroke(1.dp, CryptyOrange),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .testTag("past_order_detail_tracking_button")
                    ) {
                        Text("Chronologie & PDF", color = CryptyOrange, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    if (order.orderStatus.isTerminal && onDeleteFromHistory != null) {
                        TextButton(
                            onClick = {
                                onDeleteFromHistory(order.id)
                                onDismiss()
                            },
                            modifier = Modifier.testTag("past_order_detail_delete_button")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = CryptyError, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Retirer", color = CryptyError, maxLines = 1)
                        }
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("past_order_detail_close_button")
                    ) {
                        Text("Fermer", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailAmountRow(
    label: String,
    value: String,
    highlightColor: Color? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = CryptyCharcoalMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = highlightColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}
