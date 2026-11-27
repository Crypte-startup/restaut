package com.example.ui.screens.orders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Order
import com.example.domain.model.OrderStatus
import com.example.ui.adaptive.LocalCryptyWidthClass
import com.example.ui.adaptive.TwoPaneListDetailLayout
import com.example.ui.components.EmptyStateView
import com.example.ui.components.OrderStatusChip
import com.example.ui.theme.CryptyCharcoalMuted
import com.example.ui.theme.CryptyOrange
import com.example.ui.theme.CryptyOrangeContainer
import com.example.ui.theme.CryptySuccess
import com.example.ui.theme.CryptySuccessContainer
import com.example.util.Formatters

private enum class OrderHistoryStatusFilter(val labelFr: String) {
    TOUTES("Tous"),
    EN_PREPARATION("En préparation"),
    EN_LIVRAISON("En cours"),
    LIVREES("Livrées"),
    ANNULEES("Annulées")
}

@Composable
fun OrdersScreen(
    orders: List<Order>,
    onOpenOrderTracking: (String) -> Unit,
    onReorder: (Order) -> Unit,
    onBrowseRestaurants: () -> Unit,
    modifier: Modifier = Modifier,
    onRefreshOrder: (String) -> Unit = {},
    onCancelOrder: (orderId: String, reason: String) -> Unit = { _, _ -> },
    onContactSupportForOrder: (String) -> Unit = {},
    onSubmitReview: (orderId: String, restaurantRating: Int, deliveryRating: Int, comment: String) -> Unit = { _, _, _, _ -> },
    onShareReceiptText: (Order) -> Unit = {},
    onExportReceiptPdf: (Order) -> Unit = {},
    lastSyncedEpochMs: Long? = null,
    isRefreshing: Boolean = false,
    onContactWhatsAppSupport: ((Order) -> Unit)? = null,
    onDeleteHistoryOrder: ((String) -> Unit)? = null
) {
    val widthClass = LocalCryptyWidthClass.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(OrderHistoryStatusFilter.TOUTES) }
    val activeOrders = orders.filter { !it.orderStatus.isTerminal }
    val pastOrders = orders.filter { it.orderStatus.isTerminal }

    val q = searchQuery.trim().lowercase()
    val hasActiveFilter = q.isNotEmpty() || statusFilter != OrderHistoryStatusFilter.TOUTES
    val baseList = if (hasActiveFilter) orders else if (selectedTab == 0) activeOrders else pastOrders
    val displayed = remember(baseList, q, statusFilter) {
        baseList.filter { order ->
            val matchesQuery = q.isEmpty() ||
                order.reference.lowercase().contains(q) ||
                order.restaurantName.lowercase().contains(q) ||
                order.items.any { it.mealName.lowercase().contains(q) }
            val matchesStatus = when (statusFilter) {
                OrderHistoryStatusFilter.TOUTES -> true
                OrderHistoryStatusFilter.EN_PREPARATION -> order.orderStatus in setOf(
                    OrderStatus.EN_ATTENTE_CONFIRMATION,
                    OrderStatus.COMMANDE_ENVOYEE,
                    OrderStatus.CONFIRMEE,
                    OrderStatus.EN_PREPARATION,
                    OrderStatus.PRETE_A_RECUPERER
                )
                OrderHistoryStatusFilter.EN_LIVRAISON -> order.orderStatus in setOf(
                    OrderStatus.RECUPEREE,
                    OrderStatus.EN_COURS_DE_LIVRAISON
                )
                OrderHistoryStatusFilter.LIVREES -> order.orderStatus == OrderStatus.LIVREE
                OrderHistoryStatusFilter.ANNULEES -> order.orderStatus in setOf(
                    OrderStatus.ANNULEE,
                    OrderStatus.REMBOURSEE
                )
            }
            matchesQuery && matchesStatus
        }
    }

    var selectedOrderId by remember(displayed) {
        mutableStateOf(displayed.firstOrNull()?.id)
    }
    val selectedOrder = orders.firstOrNull { it.id == selectedOrderId } ?: displayed.firstOrNull()
    var cancelOrderId by remember { mutableStateOf<String?>(null) }
    var cancelReason by remember { mutableStateOf("") }
    var inspectingOrder by remember { mutableStateOf<Order?>(null) }

    val listPane: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Mes commandes",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Rechercher (CRY-..., restaurant, plat)") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = CryptyOrange) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("orders_clear_search_button")
                            ) {
                                Icon(Icons.Filled.Clear, contentDescription = "Effacer la recherche")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("orders_search_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(OrderHistoryStatusFilter.entries) { filter ->
                        FilterChip(
                            selected = statusFilter == filter,
                            onClick = { statusFilter = filter },
                            label = { Text(filter.labelFr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CryptyOrange,
                                selectedLabelColor = Color.White
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("orders_status_filter_${filter.name}")
                        )
                    }
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = CryptyOrange,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = CryptyOrange
                    )
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = {
                        selectedTab = 0
                        statusFilter = OrderHistoryStatusFilter.TOUTES
                    },
                    text = { Text("En cours (${activeOrders.size})", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("orders_active_tab")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        statusFilter = OrderHistoryStatusFilter.TOUTES
                    },
                    text = { Text("Historique (${pastOrders.size})", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("orders_history_tab")
                )
            }

            if (displayed.isEmpty()) {
                if (hasActiveFilter) {
                    EmptyStateView(
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        title = "Aucune commande correspondante",
                        subtitle = "Aucune commande ne correspond à votre recherche ou au filtre sélectionné.",
                        actionLabel = "Réinitialiser les filtres",
                        onAction = {
                            searchQuery = ""
                            statusFilter = OrderHistoryStatusFilter.TOUTES
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("orders_reset_filters_button")
                    )
                } else {
                    EmptyStateView(
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        title = if (selectedTab == 0) "Aucune commande en cours" else "Aucun historique de commande",
                        subtitle = if (selectedTab == 0) {
                            "Commandez votre prochain repas à Likasi et suivez chaque étape en direct."
                        } else {
                            "Vos commandes livrées ou annulées apparaîtront ici."
                        },
                        actionLabel = "Explorer les menus",
                        onAction = onBrowseRestaurants,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.testTag("orders_lazy_column")
                ) {
                    if (selectedTab == 1 && pastOrders.isNotEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CryptyOrangeContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("orders_room_history_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Storage,
                                        contentDescription = null,
                                        tint = CryptyOrange
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Historique enregistré localement (Room) • ${pastOrders.size} commande(s)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CryptyOrange
                                    )
                                }
                            }
                        }
                    }
                    items(displayed, key = { it.id }) { order ->
                        OrderHistoryCard(
                            order = order,
                            isSelected = widthClass.isTabletOrWide && selectedOrder?.id == order.id,
                            onOpenTracking = {
                                if (widthClass.isTabletOrWide) {
                                    selectedOrderId = order.id
                                    onRefreshOrder(order.id)
                                } else {
                                    onOpenOrderTracking(order.id)
                                }
                            },
                            onInspectDetails = { inspectingOrder = order },
                            onReorder = { onReorder(order) }
                        )
                    }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (widthClass.isTabletOrWide) {
            TwoPaneListDetailLayout(
                modifier = Modifier.fillMaxSize().testTag("orders_list_detail_layout"),
                listPane = listPane,
                detailPane = {
                    if (selectedOrder == null) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateView(
                                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                                title = "Sélectionnez une commande",
                                subtitle = "Consultez la progression en temps réel et les détails de livraison ici.",
                                actionLabel = if (orders.isEmpty()) "Explorer les menus" else null,
                                onAction = if (orders.isEmpty()) onBrowseRestaurants else null
                            )
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Suivi • ${selectedOrder.reference}",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = selectedOrder.restaurantName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CryptyCharcoalMuted
                                    )
                                }
                                IconButton(onClick = { onRefreshOrder(selectedOrder.id) }) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Actualiser le statut", tint = CryptyOrange)
                                }
                            }
                            HorizontalDivider()
                            OrderTrackingDetailContent(
                                order = selectedOrder,
                                onRequestCancel = {
                                    cancelReason = ""
                                    cancelOrderId = selectedOrder.id
                                },
                                onReorder = onReorder,
                                onContactSupportForOrder = onContactSupportForOrder,
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 100.dp),
                                onSubmitReview = { restRating, delivRating, comment ->
                                    onSubmitReview(selectedOrder.id, restRating, delivRating, comment)
                                },
                                onShareReceiptText = onShareReceiptText,
                                onExportReceiptPdf = onExportReceiptPdf,
                                lastSyncedEpochMs = lastSyncedEpochMs,
                                isRefreshing = isRefreshing,
                                onContactWhatsAppSupport = onContactWhatsAppSupport,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            )
        } else {
            listPane()
        }

        cancelOrderId?.let { oid ->
            CancelOrderDialog(
                cancelReason = cancelReason,
                onReasonChange = { cancelReason = it },
                onConfirm = {
                    cancelOrderId = null
                    onCancelOrder(oid, cancelReason)
                },
                onDismiss = { cancelOrderId = null }
            )
        }

        inspectingOrder?.let { detailOrder ->
            PastOrderDetailsDialog(
                order = detailOrder,
                onDismiss = { inspectingOrder = null },
                onOneClickReorder = onReorder,
                onOpenTracking = { oid ->
                    if (widthClass.isTabletOrWide) {
                        selectedOrderId = oid
                        onRefreshOrder(oid)
                    } else {
                        onOpenOrderTracking(oid)
                    }
                },
                onDeleteFromHistory = onDeleteHistoryOrder
            )
        }
    }
}

@Composable
private fun OrderHistoryCard(
    order: Order,
    isSelected: Boolean = false,
    onOpenTracking: () -> Unit,
    onInspectDetails: () -> Unit,
    onReorder: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_card_${order.id}")
            .clickable(onClick = onOpenTracking),
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) CryptyOrangeContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) CryptyOrange else MaterialTheme.colorScheme.outline
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(order.restaurantName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${order.reference} • ${Formatters.formatDateTime(order.createdAtEpochMs)} • ${order.deliveryAddress.neighborhood}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CryptyCharcoalMuted
                    )
                }
                OrderStatusChip(status = order.orderStatus)
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = order.items.joinToString(", ") {
                    val opt = if (it.optionsSummary.isNotBlank()) " (${it.optionsSummary})" else ""
                    "${it.quantity}x ${it.mealName}$opt"
                },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2
            )

            if (order.orderStatus == OrderStatus.LIVREE) {
                Spacer(modifier = Modifier.height(6.dp))
                val rev = order.review
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (rev != null) CryptySuccessContainer else CryptyOrangeContainer
                ) {
                    Text(
                        text = if (rev != null) {
                            "★ ${rev.restaurantRating}/5 Resto • ${rev.deliveryRating}/5 Livraison"
                        } else {
                            "★ À évaluer"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (rev != null) CryptySuccess else CryptyOrange,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (order.refundInfo != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = order.refundInfo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = Formatters.formatCdf(order.totalCdf),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = CryptyOrange
                )
                TextButton(
                    onClick = onOpenTracking,
                    modifier = Modifier.testTag("track_button_${order.id}")
                ) {
                    Text("Suivre", color = CryptyOrange, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onInspectDetails,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("order_details_button_${order.id}")
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = CryptyCharcoalMuted)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Détails", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onReorder,
                    border = BorderStroke(1.dp, CryptyOrange),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("reorder_button_${order.id}")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = CryptyOrange)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Recommander", color = CryptyOrange, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    }
}
