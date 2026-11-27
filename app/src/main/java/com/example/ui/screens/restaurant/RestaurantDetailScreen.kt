package com.example.ui.screens.restaurant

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.CartItem
import com.example.domain.model.Meal
import com.example.domain.model.Restaurant
import com.example.domain.model.RestaurantReview
import com.example.ui.adaptive.LocalCryptyWidthClass
import com.example.ui.adaptive.TwoPaneListDetailLayout
import com.example.ui.components.CryptyFoodImage
import com.example.ui.components.FloatingCartSummaryBar
import com.example.ui.components.MenuMealRow
import com.example.ui.theme.CryptyCharcoal
import com.example.ui.theme.CryptyCharcoalMuted
import com.example.ui.theme.CryptyError
import com.example.ui.theme.CryptyErrorContainer
import com.example.ui.theme.CryptyOrange
import com.example.ui.theme.CryptyOrangeContainer
import com.example.ui.theme.CryptySuccess
import com.example.ui.theme.CryptySuccessContainer
import com.example.ui.viewmodel.CachedRestaurantMenu
import com.example.util.Formatters

@Composable
fun RestaurantDetailScreen(
    restaurant: Restaurant?,
    meals: List<Meal>,
    cartItems: List<CartItem>,
    isFavorite: Boolean,
    favoriteMealIds: Set<String>,
    onBack: () -> Unit,
    onToggleFavoriteRestaurant: () -> Unit,
    onToggleFavoriteMeal: (String) -> Unit,
    onOpenMeal: (String) -> Unit,
    onQuickAddMeal: (Meal) -> Unit,
    onOpenCart: () -> Unit,
    reviews: List<RestaurantReview> = emptyList(),
    menuCacheState: CachedRestaurantMenu? = null,
    onRefreshMenu: (() -> Unit)? = null
) {
    if (restaurant == null) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Restaurant introuvable.")
            }
        }
        return
    }

    val widthClass = LocalCryptyWidthClass.current
    val displayRating = remember(reviews, restaurant.rating) {
        if (reviews.isNotEmpty()) reviews.map { it.restaurantRating }.average() else restaurant.rating
    }
    val menuCategories = remember(meals) {
        listOf("Tout") + meals.map { it.category }.distinct()
    }
    var selectedMenuCat by remember { mutableStateOf("Tout") }
    val displayedMeals = remember(meals, selectedMenuCat) {
        if (selectedMenuCat == "Tout") meals else meals.filter { it.category == selectedMenuCat }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (cartItems.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    FloatingCartSummaryBar(cartItems = cartItems, onClick = onOpenCart)
                }
            }
        }
    ) { padding ->
        if (widthClass.isTabletOrWide) {
            TwoPaneListDetailLayout(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = padding.calculateBottomPadding()),
                listWeight = 0.42f,
                detailWeight = 0.58f,
                listPane = {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                            ) {
                                CryptyFoodImage(
                                    imageUrl = restaurant.image,
                                    drawableKey = restaurant.drawableKey,
                                    contentDescription = restaurant.name,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent, Color.Black.copy(alpha = 0.35f))
                                            )
                                        )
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
                                        IconButton(
                                            onClick = onBack,
                                            modifier = Modifier.testTag("restaurant_back_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "Retour",
                                                tint = CryptyCharcoal
                                            )
                                        }
                                    }
                                    Surface(
                                        color = Color.White.copy(alpha = 0.94f),
                                        shape = CircleShape,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        IconButton(
                                            onClick = onToggleFavoriteRestaurant,
                                            modifier = Modifier.testTag("restaurant_detail_fav_button")
                                        ) {
                                            Icon(
                                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                                contentDescription = "Favori",
                                                tint = if (isFavorite) CryptyOrange else CryptyCharcoal
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        color = if (restaurant.isOpen) CryptySuccessContainer else CryptyErrorContainer,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = if (restaurant.isOpen) "Ouvert maintenant" else "Actuellement fermé",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (restaurant.isOpen) CryptySuccess else CryptyError,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                    if (displayRating != null) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.Star, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = if (reviews.isNotEmpty()) {
                                                    "${String.format("%.1f", displayRating)} (${reviews.size} avis)"
                                                } else {
                                                    String.format("%.1f", displayRating)
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = restaurant.name,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = restaurant.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CryptyCharcoalMuted
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(restaurant.address, style = MaterialTheme.typography.bodySmall, color = CryptyCharcoalMuted)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Horaires : ${restaurant.openingHours} • Livraison : ${Formatters.formatCdf(restaurant.deliveryFeeCdf)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CryptyCharcoalMuted
                                    )
                                }
                            }
                        }
                    }
                },
                detailPane = {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(menuCategories) { cat ->
                                    val selected = cat == selectedMenuCat
                                    FilterChip(
                                        selected = selected,
                                        onClick = { selectedMenuCat = cat },
                                        label = { Text(cat) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CryptyOrange,
                                            selectedLabelColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(50)
                                    )
                                }
                            }
                        }
                        if (menuCacheState != null && (menuCacheState.isOffline || menuCacheState.isRefreshing || menuCacheState.statusMessage != null)) {
                            item {
                                MenuCacheStatusBanner(
                                    cacheState = menuCacheState,
                                    onRefreshMenu = onRefreshMenu,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                        item {
                            Text(
                                text = "Menu (${displayedMeals.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        items(displayedMeals, key = { it.id }) { meal ->
                            MenuMealRow(
                                meal = meal,
                                isFavorite = meal.id in favoriteMealIds,
                                onToggleFavorite = { onToggleFavoriteMeal(meal.id) },
                                onClick = { onOpenMeal(meal.id) },
                                onQuickAdd = { onQuickAddMeal(meal) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        item {
                            RestaurantReviewsSection(
                                reviews = reviews,
                                displayRating = displayRating,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            )
        } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding())
                .testTag("restaurant_detail_lazy_column"),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                ) {
                    CryptyFoodImage(
                        imageUrl = restaurant.image,
                        drawableKey = restaurant.drawableKey,
                        contentDescription = restaurant.name,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent, Color.Black.copy(alpha = 0.35f))
                                )
                            )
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
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("restaurant_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Retour",
                                    tint = CryptyCharcoal
                                )
                            }
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.94f),
                            shape = CircleShape,
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(
                                onClick = onToggleFavoriteRestaurant,
                                modifier = Modifier.testTag("restaurant_detail_fav_button")
                            ) {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Favori",
                                    tint = if (isFavorite) CryptyOrange else CryptyCharcoal
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = if (restaurant.isOpen) CryptySuccessContainer else CryptyErrorContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (restaurant.isOpen) "Ouvert maintenant" else "Actuellement fermé",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (restaurant.isOpen) CryptySuccess else CryptyError,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        if (displayRating != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = if (reviews.isNotEmpty()) {
                                        "${String.format("%.1f", displayRating)} (${reviews.size} avis)"
                                    } else {
                                        String.format("%.1f", displayRating)
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = restaurant.name,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = restaurant.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CryptyCharcoalMuted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(restaurant.address, style = MaterialTheme.typography.bodySmall, color = CryptyCharcoalMuted)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Horaires : ${restaurant.openingHours} • Livraison : ${Formatters.formatCdf(restaurant.deliveryFeeCdf)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CryptyCharcoalMuted
                        )
                    }
                }
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(menuCategories) { cat ->
                        val selected = cat == selectedMenuCat
                        FilterChip(
                            selected = selected,
                            onClick = { selectedMenuCat = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CryptyOrange,
                                selectedLabelColor = Color.White
                            ),
                            shape = RoundedCornerShape(50)
                        )
                    }
                }
            }

            if (menuCacheState != null && (menuCacheState.isOffline || menuCacheState.isRefreshing || menuCacheState.statusMessage != null)) {
                item {
                    MenuCacheStatusBanner(
                        cacheState = menuCacheState,
                        onRefreshMenu = onRefreshMenu,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            item {
                Text(
                    text = "Menu (${displayedMeals.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            items(displayedMeals, key = { it.id }) { meal ->
                MenuMealRow(
                    meal = meal,
                    isFavorite = meal.id in favoriteMealIds,
                    onToggleFavorite = { onToggleFavoriteMeal(meal.id) },
                    onClick = { onOpenMeal(meal.id) },
                    onQuickAdd = { onQuickAddMeal(meal) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            item {
                RestaurantReviewsSection(
                    reviews = reviews,
                    displayRating = displayRating,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
        }
    }
}

@Composable
private fun RestaurantReviewsSection(
    reviews: List<RestaurantReview>,
    displayRating: Double?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("restaurant_reviews_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.RateReview, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Avis des clients (${reviews.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (displayRating != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "${String.format("%.1f", displayRating)} / 5",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = CryptyOrange
                    )
                }
            }
        }

        if (reviews.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("restaurant_reviews_empty")
            ) {
                Text(
                    text = "Aucun avis client publié pour le moment. Partagez votre note dès la réception de votre commande !",
                    style = MaterialTheme.typography.bodySmall,
                    color = CryptyCharcoalMuted,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            reviews.forEach { review ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("restaurant_review_card_${review.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = review.authorName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = Formatters.formatDateTime(review.submittedAtEpochMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = CryptyCharcoalMuted
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Cuisine ${review.restaurantRating}/5",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "• Livraison ${review.deliveryRating}/5",
                                style = MaterialTheme.typography.labelMedium,
                                color = CryptyCharcoalMuted
                            )
                        }
                        if (review.comment.isNotBlank()) {
                            Text(
                                text = review.comment,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuCacheStatusBanner(
    cacheState: CachedRestaurantMenu,
    onRefreshMenu: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CryptyOrangeContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CryptyOrange.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("menu_cache_status_banner")
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            if (cacheState.isRefreshing) {
                LinearProgressIndicator(
                    color = CryptyOrange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudOff,
                    contentDescription = null,
                    tint = CryptyOrange,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (cacheState.isRefreshing) {
                            "Actualisation du menu…"
                        } else {
                            cacheState.cacheSource.labelFr
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = CryptyOrange
                    )
                    val subtitle = buildString {
                        append(
                            cacheState.statusMessage
                                ?: "Consultation hors ligne disponible depuis le cache."
                        )
                        cacheState.lastSyncedEpochMs?.let { ts ->
                            append(" • Synchro : ")
                            append(Formatters.formatDateTime(ts))
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = CryptyCharcoalMuted
                    )
                }
                if (!cacheState.isRefreshing && onRefreshMenu != null) {
                    TextButton(
                        onClick = onRefreshMenu,
                        modifier = Modifier.testTag("menu_cache_retry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = CryptyOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Actualiser", color = CryptyOrange, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

