package com.example.ui.screens.favorites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Meal
import com.example.domain.model.Restaurant
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MenuMealRow
import com.example.ui.components.RestaurantCard
import com.example.ui.theme.CryptyOrange

@Composable
fun FavoritesScreen(
    restaurants: List<Restaurant>,
    meals: List<Meal>,
    favoriteRestaurantIds: Set<String>,
    favoriteMealIds: Set<String>,
    onToggleFavoriteRestaurant: (String) -> Unit,
    onToggleFavoriteMeal: (String) -> Unit,
    onOpenRestaurant: (String) -> Unit,
    onOpenMeal: (String, String) -> Unit,
    onQuickAddMeal: (Meal, Restaurant) -> Unit,
    onExploreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val favRestaurants = restaurants.filter { it.id in favoriteRestaurantIds }
    val favMeals = meals.filter { it.id in favoriteMealIds }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = "Mes favoris",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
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
                onClick = { selectedTab = 0 },
                text = { Text("Restaurants (${favRestaurants.size})", fontWeight = FontWeight.SemiBold) },
                modifier = Modifier.testTag("favorites_restaurants_tab")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Plats (${favMeals.size})", fontWeight = FontWeight.SemiBold) },
                modifier = Modifier.testTag("favorites_meals_tab")
            )
        }

        if (selectedTab == 0) {
            if (favRestaurants.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.FavoriteBorder,
                    title = "Aucun restaurant favori",
                    subtitle = "Ajoutez vos restaurants préférés de Likasi en appuyant sur le coeur.",
                    actionLabel = "Explorer Likasi",
                    onAction = onExploreClick,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(favRestaurants, key = { it.id }) { rest ->
                        RestaurantCard(
                            restaurant = rest,
                            isFavorite = true,
                            onToggleFavorite = { onToggleFavoriteRestaurant(rest.id) },
                            onClick = { onOpenRestaurant(rest.id) }
                        )
                    }
                }
            }
        } else {
            if (favMeals.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.FavoriteBorder,
                    title = "Aucun plat favori",
                    subtitle = "Sauvegardez vos plats préférés pour les retrouver rapidement.",
                    actionLabel = "Découvrir les plats",
                    onAction = onExploreClick,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(favMeals, key = { it.id }) { meal ->
                        val owner = restaurants.firstOrNull { it.id == meal.restaurantId }
                        MenuMealRow(
                            meal = meal,
                            isFavorite = true,
                            onToggleFavorite = { onToggleFavoriteMeal(meal.id) },
                            onClick = { onOpenMeal(meal.id, meal.restaurantId) },
                            onQuickAdd = { if (owner != null) onQuickAddMeal(meal, owner) }
                        )
                    }
                }
            }
        }
    }
}
