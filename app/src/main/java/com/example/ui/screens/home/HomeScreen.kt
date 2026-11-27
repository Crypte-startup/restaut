package com.example.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.DinnerDining
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalBar
import androidx.compose.material.icons.filled.LocalPizza
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OutdoorGrill
import androidx.compose.material.icons.filled.RamenDining
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SetMeal
import androidx.compose.material.icons.filled.SoupKitchen
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.draw.alpha
import com.example.R
import com.example.domain.model.Address
import com.example.domain.model.BackendConfig
import com.example.domain.model.BackendMode
import com.example.domain.model.FoodCategory
import com.example.domain.model.Meal
import com.example.domain.model.Order
import com.example.domain.model.OrderStatus
import com.example.domain.model.Restaurant
import com.example.domain.model.User
import com.example.ui.adaptive.LocalCryptyWidthClass
import com.example.ui.components.CryptyFoodImage
import com.example.ui.components.CryptyWordmark
import com.example.ui.components.DevelopmentModeBanner
import com.example.ui.components.OrderStatusChip
import com.example.ui.components.PopularMealCard
import com.example.ui.components.RestaurantCard
import com.example.ui.theme.CryptyCharcoal
import com.example.ui.theme.CryptyCharcoalMuted
import com.example.ui.theme.CryptyOrange
import com.example.ui.theme.CryptyOrangeContainer
import com.example.ui.theme.CryptySurfaceLow

@Composable
fun HomeScreen(
    user: User?,
    selectedAddress: Address?,
    restaurants: List<Restaurant>,
    meals: List<Meal>,
    selectedCategory: FoodCategory,
    favoriteRestaurantIds: Set<String>,
    unreadNotificationCount: Int,
    backendConfig: BackendConfig,
    backendMode: BackendMode,
    isSyncing: Boolean,
    onSelectCategory: (FoodCategory) -> Unit,
    onOpenAddressSelector: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenRestaurant: (String) -> Unit,
    onOpenMeal: (mealId: String, restaurantId: String) -> Unit,
    onQuickAddMeal: (Meal, Restaurant) -> Unit,
    onToggleFavoriteRestaurant: (String) -> Unit,
    modifier: Modifier = Modifier,
    activeOrders: List<Order> = emptyList(),
    onOpenOrderTracking: (String) -> Unit = {}
) {
    val widthClass = LocalCryptyWidthClass.current
    val featuredRestaurants = restaurants.filter { it.isFeatured }
    val filteredRestaurants = if (selectedCategory == FoodCategory.TOUT) {
        restaurants
    } else {
        restaurants.filter { rest ->
            rest.categories.any { it.equals(selectedCategory.label, ignoreCase = true) }
        }
    }
    val popularMeals = meals.filter {
        it.isPopular && (selectedCategory == FoodCategory.TOUT ||
            it.category.equals(selectedCategory.label, ignoreCase = true))
    }.ifEmpty { meals.filter { it.isPopular } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top Header: Logo, Delivery Address + Location selector, Notifications, Avatar
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CryptyWordmark()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("home_notifications_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadNotificationCount > 0) {
                                        Badge(containerColor = CryptyOrange) {
                                            Text(
                                                text = unreadNotificationCount.coerceAtMost(9).toString(),
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = "Notifications",
                                    tint = CryptyCharcoal
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Surface(
                            shape = CircleShape,
                            color = CryptyOrangeContainer,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_avatar_button")
                                .clickable(onClick = onOpenProfile)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                val avatarUrl = user?.profileImage
                                if (!avatarUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = avatarUrl,
                                        contentDescription = "Photo de profil",
                                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    val initials = user?.fullName
                                        ?.split(" ")
                                        ?.mapNotNull { it.firstOrNull()?.uppercaseChar() }
                                        ?.take(2)
                                        ?.joinToString("")
                                        ?.ifBlank { "C" } ?: "C"
                                    Text(
                                        text = initials,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = CryptyOrange
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Delivery address pill & Likasi location selector
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_address_selector")
                        .clickable(onClick = onOpenAddressSelector),
                    color = CryptySurfaceLow,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = "Adresse de livraison",
                            tint = CryptyOrange,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Livrer à Likasi",
                                style = MaterialTheme.typography.labelSmall,
                                color = CryptyCharcoalMuted
                            )
                            Text(
                                text = selectedAddress?.formattedSummary()
                                    ?: "Sélectionner un quartier à Likasi",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Changer d'adresse",
                            tint = CryptyCharcoal
                        )
                    }
                }

                if (backendMode == BackendMode.DEVELOPMENT_SANDBOX) {
                    Spacer(modifier = Modifier.height(10.dp))
                    DevelopmentModeBanner(onConfigureClick = onOpenProfile)
                }

                if (isSyncing) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        color = CryptyOrange,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Live Active Order Banner on Home
        val latestActiveOrder = activeOrders.firstOrNull { !it.orderStatus.isTerminal }
        if (latestActiveOrder != null) {
            item {
                LiveHomeOrderTrackingCard(
                    order = latestActiveOrder,
                    activeCount = activeOrders.size,
                    onTrackClick = { onOpenOrderTracking(latestActiveOrder.id) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // Search Bar CTA ("Que voulez-vous manger aujourd'hui ?")
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("home_search_bar")
                    .clickable(onClick = onOpenSearch),
                color = CryptySurfaceLow,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Rechercher",
                        tint = CryptyOrange
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Que voulez-vous manger aujourd'hui ?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CryptyCharcoalMuted
                    )
                }
            }
        }

        // Promotional Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(176.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable {
                        featuredRestaurants.firstOrNull()?.let { onOpenRestaurant(it.id) }
                    }
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_promo),
                    contentDescription = "Offre spéciale CRYPTY Likasi",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.78f),
                                    Color.Black.copy(alpha = 0.30f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(18.dp)
                        .fillMaxWidth(0.75f)
                ) {
                    Surface(
                        color = CryptyOrange,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "Code ${backendConfig.promoCodeHint} • -10%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = backendConfig.activePromoBannerTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = backendConfig.activePromoBannerSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 2
                    )
                }
            }
        }

        // 10 Food Categories
        item {
            Column {
                Text(
                    text = "Catégories",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(FoodCategory.entries) { cat ->
                        val selected = cat == selectedCategory
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCategory(cat) },
                            label = {
                                Text(
                                    text = cat.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = categoryIcon(cat),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CryptyOrange,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("category_chip_${cat.name}")
                        )
                    }
                }
            }
        }

        // Featured Restaurants Horizontal Carousel
        if (featuredRestaurants.isNotEmpty()) {
            item {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Restaurants en vedette",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Likasi",
                            style = MaterialTheme.typography.labelMedium,
                            color = CryptyOrange,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(featuredRestaurants, key = { it.id }) { rest ->
                            FeaturedRestaurantTile(
                                restaurant = rest,
                                onClick = { onOpenRestaurant(rest.id) }
                            )
                        }
                    }
                }
            }
        }

        // Popular Dishes
        if (popularMeals.isNotEmpty()) {
            item {
                Column {
                    Text(
                        text = "Plats populaires à Likasi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(popularMeals, key = { it.id }) { meal ->
                            val ownerRest = restaurants.firstOrNull { it.id == meal.restaurantId }
                            PopularMealCard(
                                meal = meal,
                                onClick = { onOpenMeal(meal.id, meal.restaurantId) },
                                onQuickAdd = {
                                    if (ownerRest != null) onQuickAddMeal(meal, ownerRest)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Restaurants Section Header
        item {
            Text(
                text = if (selectedCategory == FoodCategory.TOUT) {
                    "Tous les restaurants (${filteredRestaurants.size})"
                } else {
                    "${selectedCategory.label} (${filteredRestaurants.size})"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // Restaurant Cards (1 column on Compact, 2 on Medium, 3 on Expanded)
        val columns = widthClass.gridColumns
        if (columns <= 1) {
            items(filteredRestaurants, key = { it.id }) { restaurant ->
                RestaurantCard(
                    restaurant = restaurant,
                    isFavorite = restaurant.id in favoriteRestaurantIds,
                    onToggleFavorite = { onToggleFavoriteRestaurant(restaurant.id) },
                    onClick = { onOpenRestaurant(restaurant.id) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            val chunked = filteredRestaurants.chunked(columns)
            items(chunked.size, key = { idx -> "rest_row_$idx" }) { rowIdx ->
                val rowItems = chunked[rowIdx]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    rowItems.forEach { restaurant ->
                        Box(modifier = Modifier.weight(1f)) {
                            RestaurantCard(
                                restaurant = restaurant,
                                isFavorite = restaurant.id in favoriteRestaurantIds,
                                onToggleFavorite = { onToggleFavoriteRestaurant(restaurant.id) },
                                onClick = { onOpenRestaurant(restaurant.id) }
                            )
                        }
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedRestaurantTile(
    restaurant: Restaurant,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(268.dp)
            .testTag("featured_restaurant_${restaurant.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 2.dp
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp)
            ) {
                CryptyFoodImage(
                    imageUrl = restaurant.image,
                    drawableKey = restaurant.drawableKey,
                    contentDescription = restaurant.name,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = CryptyOrange,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Vedette",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = restaurant.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = restaurant.categories.take(3).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = CryptyCharcoalMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LiveHomeOrderTrackingCard(
    order: Order,
    activeCount: Int,
    onTrackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "home_live_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "home_pulse_alpha"
    )
    val progress = when (order.orderStatus) {
        OrderStatus.COMMANDE_ENVOYEE,
        OrderStatus.EN_ATTENTE_CONFIRMATION,
        OrderStatus.CONFIRMEE,
        OrderStatus.EN_PREPARATION,
        OrderStatus.PRETE_A_RECUPERER -> 0.35f
        OrderStatus.RECUPEREE,
        OrderStatus.EN_COURS_DE_LIVRAISON -> 0.72f
        OrderStatus.LIVREE -> 1.0f
        else -> 0.2f
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CryptyOrangeContainer,
        border = BorderStroke(1.2.dp, CryptyOrange.copy(alpha = 0.4f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_live_order_banner")
            .clickable(onClick = onTrackClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .alpha(pulseAlpha)
                            .background(CryptyOrange)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (activeCount > 1) {
                            "En direct • $activeCount commandes actives"
                        } else {
                            "Commande en direct • ${order.reference}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = CryptyOrange
                    )
                }
                OrderStatusChip(status = order.orderStatus)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = order.restaurantName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = order.orderStatus.descriptionFr,
                        style = MaterialTheme.typography.bodySmall,
                        color = CryptyCharcoalMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Button(
                    onClick = onTrackClick,
                    colors = ButtonDefaults.buttonColors(containerColor = CryptyOrange),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("home_track_order_button")
                ) {
                    Text("Suivre", fontWeight = FontWeight.Bold)
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = CryptyOrange,
                trackColor = Color.White.copy(alpha = 0.75f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
            )
        }
    }
}

private fun categoryIcon(category: FoodCategory): ImageVector = when (category) {
    FoodCategory.TOUT -> Icons.Filled.RestaurantMenu
    FoodCategory.BURGERS -> Icons.Filled.Fastfood
    FoodCategory.PIZZA -> Icons.Filled.LocalPizza
    FoodCategory.POULET -> Icons.Filled.DinnerDining
    FoodCategory.POISSON -> Icons.Filled.SetMeal
    FoodCategory.VIANDE -> Icons.Filled.OutdoorGrill
    FoodCategory.RIZ -> Icons.Filled.RamenDining
    FoodCategory.SANDWICHES -> Icons.Filled.BakeryDining
    FoodCategory.DESSERTS -> Icons.Filled.Cake
    FoodCategory.BOISSONS -> Icons.Filled.LocalBar
    FoodCategory.CUISINE_LOCALE -> Icons.Filled.SoupKitchen
}
