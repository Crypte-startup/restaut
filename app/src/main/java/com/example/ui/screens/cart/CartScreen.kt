package com.example.ui.screens.cart

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.Address
import com.example.domain.model.CartItem
import com.example.domain.model.ExtraIngredient
import com.example.domain.model.Meal
import com.example.domain.model.MealOptionChoice
import com.example.domain.model.Restaurant
import com.example.ui.components.CryptyFoodImage
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.CryptyCharcoalMuted
import com.example.ui.theme.CryptyError
import com.example.ui.theme.CryptyErrorContainer
import com.example.ui.theme.CryptyOrange
import com.example.ui.theme.CryptyOrangeContainer
import com.example.ui.theme.CryptySuccess
import com.example.ui.viewmodel.CheckoutUiState
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartScreen(
    cartItems: List<CartItem>,
    restaurant: Restaurant?,
    checkoutState: CheckoutUiState,
    onBack: () -> Unit,
    onUpdateQuantity: (itemId: String, newQuantity: Int) -> Unit,
    onRemoveItem: (itemId: String) -> Unit,
    onUpdateOptions: (
        itemId: String,
        options: Map<String, MealOptionChoice>,
        extras: List<ExtraIngredient>,
        instructions: String
    ) -> Unit,
    onApplyPromo: (String) -> Unit,
    onClearCart: () -> Unit,
    onProceedToCheckout: () -> Unit,
    onBrowseRestaurants: () -> Unit,
    selectedAddress: Address? = null,
    allMeals: List<Meal> = emptyList(),
    onAddSuggestion: (Meal, Restaurant) -> Unit = { _, _ -> }
) {
    var promoInput by remember { mutableStateOf(checkoutState.promoCode) }
    var editingItem by remember { mutableStateOf<CartItem?>(null) }

    val serverUnavailableIds = checkoutState.validation?.unavailableMealIds?.toSet().orEmpty()
    val stockWarningsByItemId = remember(cartItems, allMeals, serverUnavailableIds) {
        cartItems.associate { item ->
            val liveMeal = allMeals.firstOrNull { it.id == item.meal.id } ?: item.meal
            val mealUnavailable = !liveMeal.available || (item.meal.id in serverUnavailableIds)
            val unavailOptions = item.selectedOptions.entries.mapNotNull { (gid, choice) ->
                val live = liveMeal.options.firstOrNull { it.id == gid }
                    ?.choices?.firstOrNull { it.id == choice.id }
                if (live != null && !live.available) live.label else null
            }
            val unavailExtras = item.selectedExtras.mapNotNull { ext ->
                val live = liveMeal.extras.firstOrNull { it.id == ext.id }
                if (live != null && !live.available) live.name else null
            }
            val msg = when {
                !liveMeal.available -> "Plat actuellement en rupture de stock"
                unavailOptions.isNotEmpty() -> "Option épuisée : ${unavailOptions.joinToString(", ")}"
                unavailExtras.isNotEmpty() -> "Supplément épuisé : ${unavailExtras.joinToString(", ")}"
                item.meal.id in serverUnavailableIds -> "Article ou option devenu indisponible"
                else -> null
            }
            item.id to msg
        }
    }
    val hasStockConflict = stockWarningsByItemId.values.any { it != null }

    val complementarySuggestions = remember(cartItems, allMeals, restaurant) {
        val restId = restaurant?.id ?: cartItems.firstOrNull()?.restaurantId
        if (restId == null || cartItems.isEmpty()) {
            emptyList()
        } else {
            val inCartIds = cartItems.map { it.meal.id }.toSet()
            val priority = listOf("Boissons", "Desserts", "Cuisine locale", "Sandwiches")
            allMeals.filter { it.restaurantId == restId && it.available && it.id !in inCartIds }
                .sortedWith(
                    compareBy<Meal> {
                        val idx = priority.indexOfFirst { cat -> cat.equals(it.category, ignoreCase = true) }
                        if (idx >= 0) idx else priority.size
                    }.thenByDescending { it.isPopular }.thenBy { it.priceCdf }
                )
                .take(6)
        }
    }

    LaunchedEffect(cartItems, selectedAddress?.neighborhood) {
        if (cartItems.isNotEmpty()) {
            onApplyPromo(promoInput)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text("Votre panier", fontWeight = FontWeight.Bold)
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("cart_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    if (cartItems.isNotEmpty()) {
                        TextButton(onClick = onClearCart, modifier = Modifier.testTag("clear_cart_button")) {
                            Text("Vider", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (cartItems.isNotEmpty()) {
                val summary = checkoutState.validation
                val displayTotal = summary?.totalCdf ?: (
                    cartItems.sumOf { it.lineTotalCdf } + (restaurant?.deliveryFeeCdf ?: 3500L)
                )
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(16.dp)
                    ) {
                        Button(
                            onClick = onProceedToCheckout,
                            enabled = !checkoutState.isValidating && !hasStockConflict,
                            colors = ButtonDefaults.buttonColors(containerColor = CryptyOrange),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("proceed_to_checkout_button")
                        ) {
                            Text(
                                text = if (hasStockConflict) {
                                    "Articles en rupture — ajustez le panier"
                                } else {
                                    "Commander • ${Formatters.formatCdf(displayTotal)}"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (cartItems.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.ShoppingBag,
                title = "Votre panier est vide",
                subtitle = "Parcourez les restaurants de Likasi pour composer votre commande.",
                actionLabel = "Découvrir les restaurants",
                onAction = onBrowseRestaurants,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .testTag("cart_lazy_column"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        color = CryptyOrangeContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Restaurant sélectionné",
                                style = MaterialTheme.typography.labelSmall,
                                color = CryptyCharcoalMuted
                            )
                            Text(
                                text = restaurant?.name ?: cartItems.first().restaurantName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (hasStockConflict) {
                    item {
                        Surface(
                            color = CryptyErrorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cart_stock_alert_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WarningAmber,
                                    contentDescription = "Alerte rupture de stock",
                                    tint = CryptyError
                                )
                                Text(
                                    text = "Un ou plusieurs éléments de votre panier sont épuisés. Modifiez les options ou supprimez l'article pour commander.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CryptyError,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                if (checkoutState.isValidating) {
                    item {
                        LinearProgressIndicator(
                            color = CryptyOrange,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                items(cartItems, key = { it.id }) { item ->
                    CartItemRow(
                        item = item,
                        stockWarning = stockWarningsByItemId[item.id],
                        onDecrease = { onUpdateQuantity(item.id, item.quantity - 1) },
                        onIncrease = { onUpdateQuantity(item.id, item.quantity + 1) },
                        onEdit = { editingItem = item },
                        onRemove = { onRemoveItem(item.id) }
                    )
                }

                if (complementarySuggestions.isNotEmpty() && restaurant != null) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cart_complementary_suggestions"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Complétez votre repas (${restaurant.name})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(complementarySuggestions, key = { "sugg_${it.id}" }) { suggestion ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .width(176.dp)
                                            .testTag("cart_suggestion_card_${suggestion.id}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            CryptyFoodImage(
                                                imageUrl = suggestion.image,
                                                drawableKey = suggestion.drawableKey,
                                                contentDescription = suggestion.name,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(78.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                            Text(
                                                text = suggestion.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${suggestion.category} • ${Formatters.formatCdf(suggestion.priceCdf)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CryptyOrange,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                            OutlinedButton(
                                                onClick = { onAddSuggestion(suggestion, restaurant) },
                                                border = BorderStroke(1.dp, CryptyOrange),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("cart_suggestion_add_${suggestion.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Add,
                                                    contentDescription = null,
                                                    tint = CryptyOrange,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Ajouter", color = CryptyOrange, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Promo code box
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Code promotionnel",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = promoInput,
                                    onValueChange = { promoInput = it.uppercase() },
                                    placeholder = { Text("Ex. LIKASI10") },
                                    leadingIcon = { Icon(Icons.Filled.LocalOffer, contentDescription = null, tint = CryptyOrange) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("promo_code_input")
                                )
                                OutlinedButton(
                                    onClick = { onApplyPromo(promoInput) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(54.dp)
                                        .testTag("apply_promo_button")
                                ) {
                                    Text("Appliquer", color = CryptyOrange)
                                }
                            }
                            checkoutState.validation?.promoMessage?.let { msg ->
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (checkoutState.validation.discountCdf > 0) CryptySuccess else CryptyCharcoalMuted
                                )
                            }
                        }
                    }
                }

                // Totals summary
                item {
                    val summary = checkoutState.validation
                    val subtotal = summary?.subtotalCdf ?: cartItems.sumOf { it.lineTotalCdf }
                    val delivery = summary?.deliveryFeeCdf ?: (restaurant?.deliveryFeeCdf ?: 3500L)
                    val serviceFee = summary?.serviceFeeCdf ?: 500L
                    val discount = summary?.discountCdf ?: 0L
                    val total = summary?.totalCdf ?: (subtotal + delivery + serviceFee - discount)

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val zoneName = summary?.deliveryNeighborhood ?: selectedAddress?.neighborhood ?: "Likasi"
                            SummaryLine("Sous-total", Formatters.formatCdf(subtotal))
                            SummaryLine("Frais de livraison ($zoneName)", Formatters.formatCdf(delivery))
                            if (serviceFee > 0) {
                                SummaryLine("Frais de service", Formatters.formatCdf(serviceFee))
                            }
                            if (discount > 0) {
                                SummaryLine("Réduction", "-${Formatters.formatCdf(discount)}", highlight = true)
                            }
                            if (summary?.zoneClosedMessage != null) {
                                Surface(
                                    color = CryptyErrorContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = summary.zoneClosedMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CryptyError,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = Formatters.formatCdf(total),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = CryptyOrange
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingItem?.let { item ->
        EditCartItemOptionsDialog(
            item = item,
            onDismiss = { editingItem = null },
            onSave = { opts, extras, instr ->
                onUpdateOptions(item.id, opts, extras, instr)
                editingItem = null
            }
        )
    }
}

@Composable
private fun CartItemRow(
    item: CartItem,
    stockWarning: String? = null,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (stockWarning != null) 1.5.dp else 1.dp,
            color = if (stockWarning != null) CryptyError else MaterialTheme.colorScheme.outline
        ),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CryptyFoodImage(
                    imageUrl = item.meal.image,
                    drawableKey = item.meal.drawableKey,
                    contentDescription = item.meal.name,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .alpha(if (stockWarning != null) 0.55f else 1f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.meal.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    val details = buildList {
                        addAll(item.selectedOptions.values.map { it.label })
                        addAll(item.selectedExtras.map { "+ ${it.name}" })
                    }.joinToString(" • ")
                    if (details.isNotBlank()) {
                        Text(details, style = MaterialTheme.typography.bodySmall, color = CryptyCharcoalMuted)
                    }
                    if (item.specialInstructions.isNotBlank()) {
                        Text(
                            text = "Note : ${item.specialInstructions}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CryptyOrange
                        )
                    }
                    if (stockWarning != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            color = CryptyErrorContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("cart_item_stock_warning_${item.id}")
                        ) {
                            Text(
                                text = stockWarning,
                                style = MaterialTheme.typography.labelSmall,
                                color = CryptyError,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = Formatters.formatCdf(item.lineTotalCdf),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = CryptyOrange
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = "Modifier les options", tint = CryptyCharcoalMuted)
                    }
                    IconButton(onClick = onRemove, modifier = Modifier.size(48.dp).testTag("remove_cart_item_${item.id}")) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDecrease, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Remove, contentDescription = "Diminuer")
                        }
                        Text(
                            text = "${item.quantity}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        IconButton(onClick = onIncrease, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Add, contentDescription = "Augmenter")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditCartItemOptionsDialog(
    item: CartItem,
    onDismiss: () -> Unit,
    onSave: (Map<String, MealOptionChoice>, List<ExtraIngredient>, String) -> Unit
) {
    val selectedOptions = remember(item.id) {
        mutableStateMapOf<String, MealOptionChoice>().apply { putAll(item.selectedOptions) }
    }
    val selectedExtras = remember(item.id) {
        mutableStateMapOf<String, Boolean>().apply {
            item.selectedExtras.forEach { put(it.id, true) }
        }
    }
    var instructions by remember(item.id) { mutableStateOf(item.specialInstructions) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modifier ${item.meal.name}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item.meal.options.forEach { grp ->
                    Text(grp.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    grp.choices.forEach { ch ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.alpha(if (ch.available) 1f else 0.5f)
                        ) {
                            RadioButton(
                                selected = selectedOptions[grp.id]?.id == ch.id,
                                onClick = { if (ch.available) selectedOptions[grp.id] = ch },
                                enabled = ch.available
                            )
                            Text(
                                text = if (ch.available) ch.label else "${ch.label} (Épuisé)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                if (item.meal.extras.isNotEmpty()) {
                    Text("Suppléments", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    item.meal.extras.forEach { ext ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.alpha(if (ext.available) 1f else 0.5f)
                        ) {
                            Checkbox(
                                checked = selectedExtras[ext.id] == true,
                                onCheckedChange = { if (ext.available) selectedExtras[ext.id] = it },
                                enabled = ext.available
                            )
                            Text(
                                text = if (ext.available) {
                                    "${ext.name} (+${Formatters.formatCdf(ext.priceCdf)})"
                                } else {
                                    "${ext.name} (Épuisé)"
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Instructions spéciales") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val extrasList = item.meal.extras.filter { selectedExtras[it.id] == true }
                    onSave(selectedOptions.toMap(), extrasList, instructions)
                },
                colors = ButtonDefaults.buttonColors(containerColor = CryptyOrange)
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
fun SummaryLine(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (highlight) CryptySuccess else CryptyCharcoalMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (highlight) CryptySuccess else MaterialTheme.colorScheme.onSurface
        )
    }
}
