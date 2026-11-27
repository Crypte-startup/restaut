package com.example.ui.screens.explore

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.seed.LikasiDeliveryZones
import com.example.domain.model.DeliveryZone
import com.example.domain.model.ExploreSortOption
import com.example.domain.model.FoodCategory
import com.example.domain.model.Meal
import com.example.domain.model.Restaurant
import com.example.ui.adaptive.LocalCryptyWidthClass
import com.example.ui.adaptive.TwoPaneListDetailLayout
import com.example.ui.components.CryptyFoodImage
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MenuMealRow
import com.example.ui.components.RestaurantCard
import com.example.ui.theme.CryptyCharcoalMuted
import com.example.ui.theme.CryptyOrange
import com.example.util.Formatters

@Composable
fun ExploreScreen(
    searchQuery: String,
    selectedCategory: FoodCategory,
    onlyOpen: Boolean,
    restaurants: List<Restaurant>,
    meals: List<Meal>,
    favoriteRestaurantIds: Set<String>,
    favoriteMealIds: Set<String>,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (FoodCategory) -> Unit,
    onToggleOnlyOpen: () -> Unit,
    onOpenRestaurant: (String) -> Unit,
    onOpenMeal: (String, String) -> Unit,
    onQuickAddMeal: (Meal, Restaurant) -> Unit,
    onToggleFavoriteRestaurant: (String) -> Unit,
    onToggleFavoriteMeal: (String) -> Unit,
    modifier: Modifier = Modifier,
    selectedNeighborhood: String? = null,
    deliveryZones: List<DeliveryZone> = emptyList(),
    sortOption: ExploreSortOption = ExploreSortOption.PERTINENCE,
    onSelectSortOption: (ExploreSortOption) -> Unit = {}
) {
    val widthClass = LocalCryptyWidthClass.current
    val q = searchQuery.trim().lowercase()

    fun effectiveDeliveryFee(rest: Restaurant): Long {
        if (selectedNeighborhood.isNullOrBlank()) return rest.deliveryFeeCdf
        return LikasiDeliveryZones.resolveZone(
            neighborhood = selectedNeighborhood,
            zones = deliveryZones,
            fallbackFeeCdf = rest.deliveryFeeCdf
        ).feeCdf
    }

    fun parseEstimatedMinutes(raw: String?): Int {
        if (raw.isNullOrBlank()) return Int.MAX_VALUE
        return Regex("\\d+").find(raw)?.value?.toIntOrNull() ?: Int.MAX_VALUE
    }

    val filteredRestaurants = restaurants.filter { rest ->
        val matchesOpen = !onlyOpen || rest.isOpen
        val matchesCategory = selectedCategory == FoodCategory.TOUT ||
            rest.categories.any { it.equals(selectedCategory.label, ignoreCase = true) }
        val matchesQuery = q.isEmpty() ||
            rest.name.lowercase().contains(q) ||
            rest.description.lowercase().contains(q) ||
            rest.address.lowercase().contains(q)
        matchesOpen && matchesCategory && matchesQuery
    }
    val matchedRestaurants = when (sortOption) {
        ExploreSortOption.PERTINENCE -> filteredRestaurants
        ExploreSortOption.MEILLEURE_NOTE -> filteredRestaurants.sortedByDescending { it.rating ?: 0.0 }
        ExploreSortOption.DELAI_COURT -> filteredRestaurants.sortedBy { parseEstimatedMinutes(it.estimatedDeliveryMinutes) }
        ExploreSortOption.FRAIS_BAS -> filteredRestaurants.sortedWith(
            compareBy<Restaurant>({ effectiveDeliveryFee(it) }, { it.deliveryFeeCdf })
        )
    }

    val matchedMeals = meals.filter { meal ->
        val owner = restaurants.firstOrNull { it.id == meal.restaurantId }
        val matchesOpen = !onlyOpen || (owner?.isOpen == true)
        val matchesCategory = selectedCategory == FoodCategory.TOUT ||
            meal.category.equals(selectedCategory.label, ignoreCase = true)
        val matchesQuery = q.isEmpty() ||
            meal.name.lowercase().contains(q) ||
            meal.description.lowercase().contains(q) ||
            meal.category.lowercase().contains(q)
        matchesOpen && matchesCategory && matchesQuery
    }

    var selectedPreviewRestaurantId by remember(matchedRestaurants, matchedMeals) {
        mutableStateOf(
            matchedRestaurants.firstOrNull()?.id
                ?: matchedMeals.firstOrNull()?.restaurantId
        )
    }
    val previewRestaurant = restaurants.firstOrNull { it.id == selectedPreviewRestaurantId }
        ?: matchedRestaurants.firstOrNull()
    val previewMeals = remember(previewRestaurant, meals) {
        if (previewRestaurant == null) emptyList()
        else meals.filter { it.restaurantId == previewRestaurant.id }
    }

    val listPane: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "Explorer à Likasi",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Rechercher un restaurant ou un plat...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = CryptyOrange) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Effacer la recherche")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("explore_search_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = onlyOpen,
                            onClick = onToggleOnlyOpen,
                            label = { Text("Ouverts maintenant") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CryptyOrange,
                                selectedLabelColor = Color.White
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("explore_open_filter")
                        )
                    }
                    items(FoodCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { onSelectCategory(cat) },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CryptyOrange,
                                selectedLabelColor = Color.White
                            ),
                            shape = RoundedCornerShape(50)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        Icon(
                            imageVector = Icons.Filled.Sort,
                            contentDescription = "Trier les restaurants",
                            tint = CryptyCharcoalMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    items(ExploreSortOption.entries) { option ->
                        FilterChip(
                            selected = sortOption == option,
                            onClick = { onSelectSortOption(option) },
                            label = { Text(option.labelFr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CryptyOrange,
                                selectedLabelColor = Color.White
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("explore_sort_${option.name}")
                        )
                    }
                }
                if (!selectedNeighborhood.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Frais affichés pour le quartier : $selectedNeighborhood",
                        style = MaterialTheme.typography.labelSmall,
                        color = CryptyCharcoalMuted,
                        modifier = Modifier.testTag("explore_neighborhood_caption")
                    )
                }
            }

            if (matchedRestaurants.isEmpty() && matchedMeals.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.SearchOff,
                    title = "Aucun résultat trouvé",
                    subtitle = "Essayez un autre mot-clé ou réinitialisez les filtres de catégorie.",
                    actionLabel = "Réinitialiser",
                    onAction = {
                        onSearchQueryChange("")
                        onSelectCategory(FoodCategory.TOUT)
                    }
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.testTag("explore_lazy_column")
                ) {
                    if (matchedRestaurants.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Restaurants (${matchedRestaurants.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        items(matchedRestaurants, key = { "exp_rest_${it.id}" }) { rest ->
                            val displayRest = if (!selectedNeighborhood.isNullOrBlank()) {
                                rest.copy(deliveryFeeCdf = effectiveDeliveryFee(rest))
                            } else {
                                rest
                            }
                            RestaurantCard(
                                restaurant = displayRest,
                                isFavorite = rest.id in favoriteRestaurantIds,
                                onToggleFavorite = { onToggleFavoriteRestaurant(rest.id) },
                                onClick = {
                                    if (widthClass.isTabletOrWide) {
                                        selectedPreviewRestaurantId = rest.id
                                    } else {
                                        onOpenRestaurant(rest.id)
                                    }
                                }
                            )
                        }
                    }

                    if (matchedMeals.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Plats (${matchedMeals.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(matchedMeals, key = { "exp_meal_${it.id}" }) { meal ->
                            val owner = restaurants.firstOrNull { it.id == meal.restaurantId }
                            MenuMealRow(
                                meal = meal,
                                isFavorite = meal.id in favoriteMealIds,
                                onToggleFavorite = { onToggleFavoriteMeal(meal.id) },
                                onClick = {
                                    if (widthClass.isTabletOrWide) {
                                        selectedPreviewRestaurantId = meal.restaurantId
                                    }
                                    onOpenMeal(meal.id, meal.restaurantId)
                                },
                                onQuickAdd = { if (owner != null) onQuickAddMeal(meal, owner) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (widthClass.isTabletOrWide) {
        TwoPaneListDetailLayout(
            modifier = modifier.testTag("explore_list_detail_layout"),
            listPane = listPane,
            detailPane = {
                if (previewRestaurant == null) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateView(
                            icon = Icons.Filled.RestaurantMenu,
                            title = "Sélectionnez un restaurant",
                            subtitle = "Parcourez le menu complet à droite sur grand écran."
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            CryptyFoodImage(
                                imageUrl = previewRestaurant.image,
                                drawableKey = previewRestaurant.drawableKey,
                                contentDescription = previewRestaurant.name,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(18.dp))
                            )
                        }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = previewRestaurant.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(onClick = { onOpenRestaurant(previewRestaurant.id) }) {
                                        Text("Ouvrir la fiche", color = CryptyOrange)
                                    }
                                }
                                Text(
                                    text = previewRestaurant.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CryptyCharcoalMuted
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(previewRestaurant.address, style = MaterialTheme.typography.bodySmall, color = CryptyCharcoalMuted)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${previewRestaurant.openingHours} • Livraison ${Formatters.formatCdf(previewRestaurant.deliveryFeeCdf)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CryptyCharcoalMuted
                                    )
                                }
                            }
                        }
                        item {
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Menu (${previewMeals.size} plats)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(previewMeals, key = { "preview_meal_${it.id}" }) { meal ->
                            MenuMealRow(
                                meal = meal,
                                isFavorite = meal.id in favoriteMealIds,
                                onToggleFavorite = { onToggleFavoriteMeal(meal.id) },
                                onClick = { onOpenMeal(meal.id, previewRestaurant.id) },
                                onQuickAdd = { onQuickAddMeal(meal, previewRestaurant) }
                            )
                        }
                    }
                }
            }
        )
    } else {
        Box(modifier = modifier.fillMaxSize()) {
            listPane()
        }
    }
}
