package com.example.ui.screens.restaurant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.ExtraIngredient
import com.example.domain.model.Meal
import com.example.domain.model.MealOptionChoice
import com.example.domain.model.Restaurant
import com.example.ui.components.CryptyFoodImage
import com.example.ui.theme.CryptyCharcoal
import com.example.ui.theme.CryptyCharcoalMuted
import com.example.ui.theme.CryptyError
import com.example.ui.theme.CryptyErrorContainer
import com.example.ui.theme.CryptyOrange
import com.example.util.Formatters

@Composable
fun MealDetailScreen(
    meal: Meal?,
    restaurant: Restaurant?,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToCart: (
        quantity: Int,
        selectedOptions: Map<String, MealOptionChoice>,
        selectedExtras: List<ExtraIngredient>,
        instructions: String
    ) -> Unit
) {
    if (meal == null || restaurant == null) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Plat introuvable.")
            }
        }
        return
    }

    var quantity by remember { mutableIntStateOf(1) }
    val selectedOptions = remember(meal.id) {
        mutableStateMapOf<String, MealOptionChoice>().apply {
            meal.options.forEach { group ->
                if (group.required) {
                    group.choices.firstOrNull { it.available }?.let { put(group.id, it) }
                }
            }
        }
    }
    val selectedExtraIds = remember(meal.id) { mutableStateMapOf<String, Boolean>() }
    var specialInstructions by remember { mutableStateOf("") }

    val selectedExtrasList = meal.extras.filter { selectedExtraIds[it.id] == true && it.available }
    val missingRequiredOption = meal.options.any { group ->
        group.required && selectedOptions[group.id]?.available != true
    }
    val hasUnavailableSelection = !meal.available || missingRequiredOption
    val unitPriceCdf = meal.priceCdf +
        selectedOptions.values.sumOf { it.priceDeltaCdf } +
        selectedExtrasList.sumOf { it.priceCdf }
    val totalCdf = unitPriceCdf * quantity

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (quantity > 1) quantity-- },
                                modifier = Modifier.size(48.dp).testTag("meal_qty_minus")
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Diminuer la quantité")
                            }
                            Text(
                                text = "$quantity",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            IconButton(
                                onClick = { quantity++ },
                                modifier = Modifier.size(48.dp).testTag("meal_qty_plus")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Augmenter la quantité")
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onAddToCart(
                                quantity,
                                selectedOptions.toMap(),
                                selectedExtrasList,
                                specialInstructions
                            )
                        },
                        enabled = meal.available && restaurant.isOpen && !hasUnavailableSelection,
                        colors = ButtonDefaults.buttonColors(containerColor = CryptyOrange),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("add_to_cart_button")
                    ) {
                        Text(
                            text = if (!restaurant.isOpen) {
                                "Restaurant fermé"
                            } else if (!meal.available) {
                                "Indisponible"
                            } else if (hasUnavailableSelection) {
                                "Option en rupture"
                            } else {
                                "Ajouter • ${Formatters.formatCdf(totalCdf)}"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding())
                .verticalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
            ) {
                CryptyFoodImage(
                    imageUrl = meal.image,
                    drawableKey = meal.drawableKey,
                    contentDescription = meal.name,
                    modifier = Modifier.fillMaxSize()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.94f),
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("meal_detail_back")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour", tint = CryptyCharcoal)
                        }
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.94f),
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(onClick = onToggleFavorite, modifier = Modifier.testTag("meal_detail_fav")) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Favori",
                                tint = if (isFavorite) CryptyOrange else CryptyCharcoal
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = restaurant.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = CryptyOrange,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = meal.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = Formatters.formatCdf(meal.priceCdf),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = CryptyOrange
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = meal.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CryptyCharcoalMuted
                )
                if (!meal.available) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Ce plat est temporairement indisponible.",
                        style = MaterialTheme.typography.labelLarge,
                        color = CryptyError
                    )
                }

                meal.options.forEach { group ->
                    Spacer(modifier = Modifier.height(18.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (group.required) {
                            Text(
                                text = "Obligatoire",
                                style = MaterialTheme.typography.labelSmall,
                                color = CryptyOrange,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    group.choices.forEach { choice ->
                        val isSelected = selectedOptions[group.id]?.id == choice.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (choice.available) 1f else 0.55f)
                                .clickable(enabled = choice.available) { selectedOptions[group.id] = choice }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { if (choice.available) selectedOptions[group.id] = choice },
                                enabled = choice.available,
                                colors = RadioButtonDefaults.colors(selectedColor = CryptyOrange),
                                modifier = Modifier.testTag("option_choice_${choice.id}")
                            )
                            Text(
                                text = choice.label,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            if (!choice.available) {
                                Surface(
                                    color = CryptyErrorContainer,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("option_choice_unavailable_${choice.id}")
                                ) {
                                    Text(
                                        text = "Rupture de stock",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CryptyError,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            } else if (choice.priceDeltaCdf > 0) {
                                Text(
                                    text = "+${Formatters.formatCdf(choice.priceDeltaCdf)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CryptyCharcoalMuted
                                )
                            }
                        }
                    }
                }

                if (meal.extras.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(18.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Ingrédients supplémentaires",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    meal.extras.forEach { extra ->
                        val checked = selectedExtraIds[extra.id] == true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (extra.available) 1f else 0.55f)
                                .clickable(enabled = extra.available) { selectedExtraIds[extra.id] = !checked }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { if (extra.available) selectedExtraIds[extra.id] = it },
                                enabled = extra.available,
                                colors = CheckboxDefaults.colors(checkedColor = CryptyOrange),
                                modifier = Modifier.testTag("extra_checkbox_${extra.id}")
                            )
                            Text(
                                text = extra.name,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            if (!extra.available) {
                                Surface(
                                    color = CryptyErrorContainer,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("extra_unavailable_${extra.id}")
                                ) {
                                    Text(
                                        text = "Rupture de stock",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CryptyError,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = "+${Formatters.formatCdf(extra.priceCdf)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CryptyCharcoalMuted
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Instructions spéciales",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = specialInstructions,
                    onValueChange = { specialInstructions = it },
                    placeholder = { Text("Ex. bien cuit, sauce à part, peu salé...") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("meal_special_instructions_input")
                )
            }
        }
    }
}
