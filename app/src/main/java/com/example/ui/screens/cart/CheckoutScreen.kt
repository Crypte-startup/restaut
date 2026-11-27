package com.example.ui.screens.cart

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.seed.LikasiDeliveryZones
import com.example.domain.model.Address
import com.example.domain.model.BackendConfig
import com.example.domain.model.CartItem
import com.example.domain.model.LoyaltySummary
import com.example.domain.model.PaymentMethod
import com.example.domain.model.Restaurant
import com.example.ui.theme.CryptyCharcoalMuted
import com.example.ui.theme.CryptyError
import com.example.ui.theme.CryptyErrorContainer
import com.example.ui.theme.CryptyOrange
import com.example.ui.theme.CryptyOrangeContainer
import com.example.ui.theme.CryptySuccess
import com.example.ui.theme.CryptySuccessContainer
import com.example.ui.viewmodel.CheckoutUiState
import com.example.util.DeliverySlotHelper
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CheckoutScreen(
    cartItems: List<CartItem>,
    restaurant: Restaurant?,
    selectedAddress: Address?,
    userPhone: String,
    backendConfig: BackendConfig,
    checkoutState: CheckoutUiState,
    onBack: () -> Unit,
    onChangeAddress: () -> Unit,
    onSelectPaymentMethod: (PaymentMethod) -> Unit,
    onRevalidateCart: () -> Unit,
    onConfirmOrder: (contactPhone: String) -> Unit,
    onSelectSlot: (slotId: String, slotLabel: String?) -> Unit = { _, _ -> },
    onCashBillChange: (String) -> Unit = {},
    onDeliveryInstructionsChange: (String) -> Unit = {},
    loyaltySummary: LoyaltySummary? = null,
    onToggleRedeemLoyalty: (Boolean) -> Unit = {}
) {
    var contactPhone by remember(userPhone, selectedAddress) {
        mutableStateOf(
            selectedAddress?.phoneNumber?.takeIf { it.isNotBlank() } ?: userPhone
        )
    }

    LaunchedEffect(selectedAddress?.id) {
        val savedInstr = selectedAddress?.instructions.orEmpty()
        if (checkoutState.deliveryInstructions.isBlank() && savedInstr.isNotBlank()) {
            onDeliveryInstructionsChange(savedInstr)
        }
    }

    LaunchedEffect(cartItems, selectedAddress?.neighborhood) {
        onRevalidateCart()
    }

    val summary = checkoutState.validation
    val activeZone = selectedAddress?.let { addr ->
        LikasiDeliveryZones.resolveZone(
            neighborhood = addr.neighborhood,
            zones = backendConfig.deliveryZones,
            fallbackFeeCdf = restaurant?.deliveryFeeCdf ?: 3500L
        )
    }
    val subtotal = summary?.subtotalCdf ?: cartItems.sumOf { it.lineTotalCdf }
    val delivery = summary?.deliveryFeeCdf ?: (activeZone?.feeCdf ?: restaurant?.deliveryFeeCdf ?: 3500L)
    val serviceFee = summary?.serviceFeeCdf ?: backendConfig.serviceFeeCdf
    val discount = summary?.discountCdf ?: 0L
    val total = summary?.totalCdf ?: (subtotal + delivery + serviceFee - discount)
    val zoneClosedMsg = summary?.zoneClosedMessage ?: activeZone?.takeIf { !it.isAvailable }?.closureReason

    val deliverySlots = remember(restaurant?.openingHours, restaurant?.isOpen) {
        DeliverySlotHelper.generateSlots(
            openingHours = restaurant?.openingHours ?: "09h00 - 22h00",
            isOpen = restaurant?.isOpen ?: true
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Validation de commande", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("checkout_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = { onConfirmOrder(contactPhone) },
                        enabled = !checkoutState.isSubmitting &&
                            !checkoutState.isValidating &&
                            cartItems.isNotEmpty() &&
                            zoneClosedMsg == null,
                        colors = ButtonDefaults.buttonColors(containerColor = CryptyOrange),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("confirm_order_button")
                    ) {
                        if (checkoutState.isSubmitting) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        } else {
                            Text(
                                text = if (zoneClosedMsg != null) {
                                    "Zone fermée — changez d'adresse"
                                } else {
                                    "Confirmer la commande • ${Formatters.formatCdf(total)}"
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .testTag("checkout_lazy_column"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Delivery Address + Dynamic Neighborhood Fee / Closure Banner
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            width = if (zoneClosedMsg != null) 1.5.dp else 1.dp,
                            color = if (zoneClosedMsg != null) CryptyError else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = CryptyOrange)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Adresse de livraison (Likasi)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = onChangeAddress, modifier = Modifier.testTag("checkout_change_address")) {
                                    Text("Modifier", color = CryptyOrange)
                                }
                            }
                            if (selectedAddress != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(selectedAddress.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    if (activeZone != null) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (activeZone.isAvailable) CryptyOrangeContainer else CryptyErrorContainer
                                        ) {
                                            Text(
                                                text = if (activeZone.isAvailable) {
                                                    "${activeZone.neighborhood} • ${Formatters.formatCdf(activeZone.feeCdf)}"
                                                } else {
                                                    "${activeZone.neighborhood} • Zone fermée"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (activeZone.isAvailable) CryptyOrange else CryptyError,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                                Text(selectedAddress.formattedSummary(), style = MaterialTheme.typography.bodyMedium)
                                if (selectedAddress.instructions.isNotBlank()) {
                                    Text(
                                        text = "Instructions : ${selectedAddress.instructions}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CryptyCharcoalMuted
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onChangeAddress,
                                    border = BorderStroke(1.dp, CryptyOrange),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Ajouter une adresse à Likasi", color = CryptyOrange)
                                }
                            }

                            if (zoneClosedMsg != null) {
                                Surface(
                                    color = CryptyErrorContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("checkout_closed_zone_alert")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = CryptyError, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = zoneClosedMsg,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CryptyError,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Pre-order / Delivery Time Slot section
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Schedule, contentDescription = null, tint = CryptyOrange)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("Heure de livraison", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Horaires ${restaurant?.name ?: "restaurant"} : ${restaurant?.openingHours ?: "09h00 - 22h00"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CryptyCharcoalMuted
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                deliverySlots.forEach { slot ->
                                    val selected = checkoutState.selectedSlotId == slot.id
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            onSelectSlot(
                                                slot.id,
                                                if (slot.isAsap) null else slot.label
                                            )
                                        },
                                        label = { Text(slot.shortLabel) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CryptyOrange,
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("slot_chip_${slot.id}")
                                    )
                                }
                            }
                            checkoutState.selectedSlotLabel?.let { label ->
                                Text(
                                    text = "Pré-commande sélectionnée : $label",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CryptyOrange,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // Contact Phone & Special Delivery Instructions
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = contactPhone,
                                onValueChange = { contactPhone = it },
                                label = { Text("Téléphone de contact (+243)") },
                                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null, tint = CryptyOrange) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("checkout_phone_input")
                            )

                            HorizontalDivider()

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.EditNote, contentDescription = null, tint = CryptyOrange)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Instructions spéciales pour la livraison",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Précisez l'accès, le portail ou un repère pour faciliter la remise.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CryptyCharcoalMuted
                                    )
                                }
                            }

                            val instructionPresets = listOf(
                                "Laisser au portail",
                                "Appeler à l'arrivée",
                                "Remettre au gardien",
                                "Entrée latérale"
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                instructionPresets.forEachIndexed { idx, preset ->
                                    val isPresent = checkoutState.deliveryInstructions.contains(preset, ignoreCase = true)
                                    FilterChip(
                                        selected = isPresent,
                                        onClick = {
                                            val current = checkoutState.deliveryInstructions.trim()
                                            val updated = when {
                                                current.isEmpty() -> preset
                                                isPresent -> current
                                                else -> "$current, $preset"
                                            }
                                            onDeliveryInstructionsChange(updated)
                                        },
                                        label = { Text(preset) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CryptyOrange,
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("instruction_chip_$idx")
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = checkoutState.deliveryInstructions,
                                onValueChange = onDeliveryInstructionsChange,
                                label = { Text("Instructions de livraison (optionnel)") },
                                placeholder = { Text("Ex. Laisser au portail, porte bleue à gauche...") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(14.dp),
                                trailingIcon = {
                                    if (checkoutState.deliveryInstructions.isNotEmpty()) {
                                        IconButton(
                                            onClick = { onDeliveryInstructionsChange("") },
                                            modifier = Modifier.testTag("clear_delivery_instructions_button")
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Effacer les instructions")
                                        }
                                    }
                                },
                                supportingText = {
                                    Text("${checkoutState.deliveryInstructions.length}/240 caractères")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("checkout_delivery_instructions_input")
                            )
                        }
                    }
                }

                // Restaurant & Meals summary
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = restaurant?.name ?: cartItems.firstOrNull()?.restaurantName.orEmpty(),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            HorizontalDivider()
                            cartItems.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${item.quantity}x ${item.meal.name}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = Formatters.formatCdf(item.lineTotalCdf),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                // Payment Methods (Admin-configurable) + Cash Change Preparation
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Payments, contentDescription = null, tint = CryptyOrange)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Mode de paiement", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            backendConfig.paymentMethods.forEach { cfg ->
                                val selected = checkoutState.selectedPaymentMethod == cfg.method
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = cfg.enabled) { onSelectPaymentMethod(cfg.method) }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = { if (cfg.enabled) onSelectPaymentMethod(cfg.method) },
                                        enabled = cfg.enabled,
                                        colors = RadioButtonDefaults.colors(selectedColor = CryptyOrange),
                                        modifier = Modifier.testTag("payment_radio_${cfg.method.apiKey}")
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cfg.method.labelFr,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (cfg.enabled) MaterialTheme.colorScheme.onSurface else CryptyCharcoalMuted
                                        )
                                        Text(
                                            text = if (cfg.enabled) cfg.method.subtitleFr
                                            else (cfg.disabledReason ?: "Désactivé par l'administrateur"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CryptyCharcoalMuted
                                        )
                                    }
                                }
                            }

                            if (checkoutState.selectedPaymentMethod == PaymentMethod.CASH_ON_DELIVERY) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Avec quel billet allez-vous payer ? (optionnel)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Permet au fondateur CRYPTY de préparer la monnaie exacte avant son départ.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CryptyCharcoalMuted
                                        )
                                        val suggestedBills = listOf(10_000L, 20_000L, 50_000L)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            FilterChip(
                                                selected = checkoutState.cashBillInput.isBlank(),
                                                onClick = { onCashBillChange("") },
                                                label = { Text("Montant exact") },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = CryptyOrange,
                                                    selectedLabelColor = Color.White
                                                )
                                            )
                                            suggestedBills.forEach { bill ->
                                                val isBillSelected = checkoutState.cashBillInput == bill.toString()
                                                FilterChip(
                                                    selected = isBillSelected,
                                                    onClick = { onCashBillChange(bill.toString()) },
                                                    label = { Text(Formatters.formatCdf(bill)) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = CryptyOrange,
                                                        selectedLabelColor = Color.White
                                                    ),
                                                    modifier = Modifier.testTag("bill_chip_$bill")
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = checkoutState.cashBillInput,
                                            onValueChange = onCashBillChange,
                                            label = { Text("Autre montant en CDF (ex. 25000)") },
                                            suffix = { Text("CDF") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("cash_bill_input")
                                        )
                                        val billAmt = checkoutState.cashBillInput.toLongOrNull()
                                        if (billAmt != null) {
                                            if (billAmt >= total) {
                                                Text(
                                                    text = "Monnaie à prévoir : ${Formatters.formatCdf(billAmt - total)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = CryptySuccess,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            } else {
                                                Text(
                                                    text = "Ce montant est inférieur au total (${Formatters.formatCdf(total)}).",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = CryptyError
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (checkoutState.selectedPaymentMethod.isMobileMoney) {
                                Surface(
                                    color = CryptyOrangeContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Sécurité paiement : la transaction ${checkoutState.selectedPaymentMethod.labelFr} sera vérifiée côté serveur avant confirmation définitive.",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Loyalty & Referral benefits
                if (loyaltySummary != null && (loyaltySummary.referralDiscountAvailableCdf > 0L || loyaltySummary.pointsBalance > 0)) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("checkout_loyalty_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = CryptyOrange)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Fidélité & Parrainage Likasi",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (loyaltySummary.referralDiscountAvailableCdf > 0L) {
                                    Surface(
                                        color = CryptySuccessContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Parrainage (${loyaltySummary.appliedReferralCode}) : -${Formatters.formatCdf(loyaltySummary.referralDiscountAvailableCdf)} sur la livraison",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CryptySuccess,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Utiliser ${loyaltySummary.pointsCostForReward} pts (-${Formatters.formatCdf(loyaltySummary.pointsRewardDiscountCdf)})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Votre solde : ${loyaltySummary.pointsBalance} pts",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CryptyCharcoalMuted
                                        )
                                    }
                                    Switch(
                                        checked = checkoutState.redeemLoyaltyPoints,
                                        onCheckedChange = onToggleRedeemLoyalty,
                                        enabled = loyaltySummary.canRedeemPoints,
                                        colors = SwitchDefaults.colors(checkedThumbColor = CryptyOrange),
                                        modifier = Modifier.testTag("checkout_redeem_points_switch")
                                    )
                                }
                            }
                        }
                    }
                }

                // Price Breakdown
                item {
                    val zoneLabel = summary?.deliveryNeighborhood ?: selectedAddress?.neighborhood ?: "Likasi"
                    val loyaltyDiscount = summary?.loyaltyDiscountCdf ?: 0L
                    val promoDiscount = (discount - loyaltyDiscount).coerceAtLeast(0L)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryLine("Sous-total", Formatters.formatCdf(subtotal))
                            SummaryLine("Livraison ($zoneLabel)", Formatters.formatCdf(delivery))
                            if (serviceFee > 0) SummaryLine("Frais de service", Formatters.formatCdf(serviceFee))
                            if (promoDiscount > 0) SummaryLine("Réduction (${checkoutState.promoCode})", "-${Formatters.formatCdf(promoDiscount)}", highlight = true)
                            if (loyaltyDiscount > 0) SummaryLine("Fidélité & Parrainage", "-${Formatters.formatCdf(loyaltyDiscount)}", highlight = true)
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Total à payer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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

                if (checkoutState.errorMessage != null && checkoutState.errorMessage != zoneClosedMsg) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = checkoutState.errorMessage,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
