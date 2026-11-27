package com.example.data.seed

import com.example.domain.model.ExtraIngredient
import com.example.domain.model.FoodCategory
import com.example.domain.model.Meal
import com.example.domain.model.MealOptionChoice
import com.example.domain.model.MealOptionGroup
import com.example.domain.model.Restaurant

/**
 * Local offline/development catalog for Likasi, Haut-Katanga (RDC).
 * Used as the initial offline cache and in Development Sandbox mode when the FastAPI server
 * is not connected. In Production mode, CryptyRepository syncs live data from FastAPI/PostgreSQL.
 */
object LikasiCatalogSeed {

    val likasiNeighborhoods: List<String> = LikasiDeliveryZones.defaultZones.map { it.neighborhood }

    val restaurants: List<Restaurant> = listOf(
        Restaurant(
            id = "rest_panda_grill",
            name = "Le Brasero de Panda",
            description = "Poulet braisé au feu de bois, makemba dorés et grillades du Katanga.",
            image = "",
            drawableKey = "poulet",
            address = "Av. du Stade, Quartier Panda, Likasi",
            openingHours = "09h00 - 22h30",
            isOpen = true,
            rating = 4.8,
            estimatedDeliveryMinutes = "25 - 35 min",
            deliveryFeeCdf = 3500L,
            categories = listOf(
                FoodCategory.POULET.label,
                FoodCategory.VIANDE.label,
                FoodCategory.RIZ.label,
                FoodCategory.CUISINE_LOCALE.label,
                FoodCategory.BOISSONS.label
            ),
            isFeatured = true
        ),
        Restaurant(
            id = "rest_likasi_burger",
            name = "Likasi Smash & Pizza",
            description = "Smash burgers artisanaux, pizzas cuites sur pierre et sandwiches chauds.",
            image = "",
            drawableKey = "burger",
            address = "Boulevard de l'Indépendance, Centre-Ville, Likasi",
            openingHours = "10h30 - 23h00",
            isOpen = true,
            rating = 4.7,
            estimatedDeliveryMinutes = "20 - 30 min",
            deliveryFeeCdf = 3000L,
            categories = listOf(
                FoodCategory.BURGERS.label,
                FoodCategory.PIZZA.label,
                FoodCategory.SANDWICHES.label,
                FoodCategory.DESSERTS.label,
                FoodCategory.BOISSONS.label
            ),
            isFeatured = true
        ),
        Restaurant(
            id = "rest_maman_kankolongo",
            name = "Chez Maman Kankolongo",
            description = "Saveurs authentiques de Likasi : tilapia grillé, fufu, sombe et bukari.",
            image = "",
            drawableKey = "tilapia",
            address = "Près du Marché Central, Quartier Kikula, Likasi",
            openingHours = "08h30 - 21h00",
            isOpen = true,
            rating = 4.9,
            estimatedDeliveryMinutes = "30 - 40 min",
            deliveryFeeCdf = 4000L,
            categories = listOf(
                FoodCategory.POISSON.label,
                FoodCategory.CUISINE_LOCALE.label,
                FoodCategory.RIZ.label,
                FoodCategory.BOISSONS.label
            ),
            isFeatured = true
        ),
        Restaurant(
            id = "rest_shituru_bistro",
            name = "Bistro Shituru Express",
            description = "Brochettes tendres, chawarma, riz pilaf et pâtisseries maison.",
            image = "",
            drawableKey = "hero_promo",
            address = "Route de Shituru, en face de la station, Likasi",
            openingHours = "10h00 - 22h00",
            isOpen = true,
            rating = 4.6,
            estimatedDeliveryMinutes = "25 - 35 min",
            deliveryFeeCdf = 3500L,
            categories = listOf(
                FoodCategory.VIANDE.label,
                FoodCategory.SANDWICHES.label,
                FoodCategory.RIZ.label,
                FoodCategory.DESSERTS.label
            ),
            isFeatured = false
        ),
        Restaurant(
            id = "rest_buluo_patisserie",
            name = "La Table de Buluo",
            description = "Desserts frais, jus naturels pressés, poulet rôti et pauses gourmandes.",
            image = "",
            drawableKey = "poulet",
            address = "Avenue des Mines, Quartier Buluo, Likasi",
            openingHours = "12h00 - 20h00",
            isOpen = false,
            rating = 4.5,
            estimatedDeliveryMinutes = "35 - 45 min",
            deliveryFeeCdf = 4500L,
            categories = listOf(
                FoodCategory.DESSERTS.label,
                FoodCategory.BOISSONS.label,
                FoodCategory.POULET.label
            ),
            isFeatured = false
        )
    )

    private val accompanimentGroup = MealOptionGroup(
        id = "opt_accomp",
        name = "Accompagnement au choix",
        required = true,
        choices = listOf(
            MealOptionChoice("acc_makemba", "Bananes plantains (Makemba)", 0L),
            MealOptionChoice("acc_frites", "Frites croustillantes", 1000L),
            MealOptionChoice("acc_riz", "Riz parfumé aux herbes", 1500L),
            MealOptionChoice("acc_chikwangue", "Chikwangue fraîche", 0L)
        )
    )

    private val spiceLevelGroup = MealOptionGroup(
        id = "opt_piment",
        name = "Niveau de piment",
        required = true,
        choices = listOf(
            MealOptionChoice("pim_doux", "Sans piment", 0L),
            MealOptionChoice("pim_moyen", "Piment doux maison", 0L),
            MealOptionChoice("pim_fort", "Pili-pili du chef", 500L)
        )
    )

    private val commonExtras = listOf(
        ExtraIngredient("ext_mayo", "Sauce mayonnaise maison", 1000L),
        ExtraIngredient("ext_avocat", "Tranches d'avocat frais", 2000L),
        ExtraIngredient("ext_oignons", "Oignons caramélisés", 1000L),
        ExtraIngredient("ext_fromage", "Supplément fromage fondant", 2500L)
    )

    val meals: List<Meal> = listOf(
        Meal(
            id = "meal_poulet_braise",
            restaurantId = "rest_panda_grill",
            name = "Demi-Poulet Braisé au Feu de Bois",
            description = "Mariné 12h aux herbes fraîches, ail et citron vert, servi avec makemba dorés.",
            image = "",
            drawableKey = "poulet",
            price = 18500L,
            category = FoodCategory.POULET.label,
            available = true,
            isPopular = true,
            options = listOf(accompanimentGroup, spiceLevelGroup),
            extras = commonExtras
        ),
        Meal(
            id = "meal_brochettes_boeuf",
            restaurantId = "rest_panda_grill",
            name = "Brochettes de Boeuf Katangaises (x4)",
            description = "Tendre filet de boeuf grillé sur braise avec poivrons et oignons rouges.",
            image = "",
            drawableKey = "hero_promo",
            price = 16000L,
            category = FoodCategory.VIANDE.label,
            available = true,
            isPopular = true,
            options = listOf(accompanimentGroup, spiceLevelGroup),
            extras = commonExtras
        ),
        Meal(
            id = "meal_riz_poulet_panda",
            restaurantId = "rest_panda_grill",
            name = "Riz Cantonais au Poulet Fumé",
            description = "Riz sauté aux légumes croquants, oeuf et dés de poulet braisé.",
            image = "",
            drawableKey = "poulet",
            price = 14500L,
            category = FoodCategory.RIZ.label,
            available = true,
            isPopular = false,
            options = listOf(spiceLevelGroup),
            extras = commonExtras
        ),
        Meal(
            id = "meal_double_smash",
            restaurantId = "rest_likasi_burger",
            name = "Double Smash Burger CRYPTY",
            description = "Double steak haché frais, cheddar affiné fondu, pain brioché toasté et sauce secrète.",
            image = "",
            drawableKey = "burger",
            price = 19500L,
            category = FoodCategory.BURGERS.label,
            available = true,
            isPopular = true,
            options = listOf(
                MealOptionGroup(
                    id = "opt_burger_menu",
                    name = "Formule",
                    required = true,
                    choices = listOf(
                        MealOptionChoice("b_solo", "Burger seul", 0L),
                        MealOptionChoice("b_frites", "Avec frites dorées", 3500L),
                        MealOptionChoice("b_menu", "Menu complet + boisson fraîche", 6000L)
                    )
                )
            ),
            extras = commonExtras
        ),
        Meal(
            id = "meal_pizza_reine",
            restaurantId = "rest_likasi_burger",
            name = "Pizza Royale Poulet & Poivrons",
            description = "Pâte artisanale fine, sauce tomate mijotée, mozzarella, poulet grillé et origan.",
            image = "",
            drawableKey = "burger",
            price = 24000L,
            category = FoodCategory.PIZZA.label,
            available = true,
            isPopular = true,
            options = listOf(
                MealOptionGroup(
                    id = "opt_pizza_size",
                    name = "Taille",
                    required = true,
                    choices = listOf(
                        MealOptionChoice("p_moy", "Moyenne (28 cm)", 0L),
                        MealOptionChoice("p_grd", "Grande (34 cm)", 6000L)
                    )
                )
            ),
            extras = commonExtras
        ),
        Meal(
            id = "meal_club_sandwich",
            restaurantId = "rest_likasi_burger",
            name = "Club Sandwich Poulet Grillé",
            description = "Pain de mie grillé triple étage, filet de poulet, oeuf, tomate et laitue croquante.",
            image = "",
            drawableKey = "burger",
            price = 12500L,
            category = FoodCategory.SANDWICHES.label,
            available = true,
            isPopular = false,
            options = listOf(spiceLevelGroup),
            extras = commonExtras
        ),
        Meal(
            id = "meal_tilapia_grille",
            restaurantId = "rest_maman_kankolongo",
            name = "Tilapia Entier Grillé (Liboke / Braise)",
            description = "Poisson frais assaisonné aux épices locales, citron rôti et riz aux herbes.",
            image = "",
            drawableKey = "tilapia",
            price = 22000L,
            category = FoodCategory.POISSON.label,
            available = true,
            isPopular = true,
            options = listOf(accompanimentGroup, spiceLevelGroup),
            extras = listOf(
                ExtraIngredient("ext_kwanga", "Portion de chikwangue supplémentaire", 2000L),
                ExtraIngredient("ext_pondu", "Bol de pondu (sombe) maison", 3500L)
            )
        ),
        Meal(
            id = "meal_fufu_sombe",
            restaurantId = "rest_maman_kankolongo",
            name = "Bukari & Pondu au Poisson Fumé",
            description = "Plat traditionnel complet : fufu chaud, feuilles de manioc mijotées et poisson fumé.",
            image = "",
            drawableKey = "tilapia",
            price = 15000L,
            category = FoodCategory.CUISINE_LOCALE.label,
            available = true,
            isPopular = true,
            options = listOf(spiceLevelGroup),
            extras = listOf(
                ExtraIngredient("ext_makemba_side", "Supplément makemba", 2500L)
            )
        ),
        Meal(
            id = "meal_chawarma_shituru",
            restaurantId = "rest_shituru_bistro",
            name = "Chawarma Libanais Boeuf & Poulet",
            description = "Pain libanais chaud garni de viande marinée, frites et crème à l'ail.",
            image = "",
            drawableKey = "burger",
            price = 13500L,
            category = FoodCategory.SANDWICHES.label,
            available = true,
            isPopular = false,
            options = listOf(spiceLevelGroup),
            extras = commonExtras
        ),
        Meal(
            id = "meal_fondant_choco",
            restaurantId = "rest_likasi_burger",
            name = "Fondant au Chocolat Noir",
            description = "Coeur coulant au chocolat servi tiède avec éclats de noisettes.",
            image = "",
            drawableKey = "hero_promo",
            price = 9500L,
            category = FoodCategory.DESSERTS.label,
            available = true,
            isPopular = false
        ),
        Meal(
            id = "meal_jus_tangawisi",
            restaurantId = "rest_maman_kankolongo",
            name = "Jus Frais Gingembre & Ananas (500 ml)",
            description = "Pressé le matin même sans conservateurs, servi bien glacé.",
            image = "",
            drawableKey = "hero_promo",
            price = 4500L,
            category = FoodCategory.BOISSONS.label,
            available = true,
            isPopular = false
        ),
        Meal(
            id = "meal_bissap",
            restaurantId = "rest_panda_grill",
            name = "Jus de Bissap Frais Menthe (500 ml)",
            description = "Infusion glacée de fleurs d'hibiscus légèrement sucrée à la menthe.",
            image = "",
            drawableKey = "hero_promo",
            price = 4000L,
            category = FoodCategory.BOISSONS.label,
            available = true,
            isPopular = false
        )
    )
}
