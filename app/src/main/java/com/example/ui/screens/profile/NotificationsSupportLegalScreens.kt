package com.example.ui.screens.profile

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.local.NotificationSettings
import com.example.domain.model.AppNotification
import com.example.domain.model.Order
import com.example.domain.model.SupportConfig
import com.example.notifications.OrderPushNotificationHelper
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.CryptyCharcoalMuted
import com.example.ui.theme.CryptyOrange
import com.example.ui.theme.CryptyOrangeContainer
import com.example.ui.theme.CryptySuccess
import com.example.ui.theme.CryptySuccessContainer
import com.example.util.Formatters
import com.example.util.SupportWhatsAppHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    notifications: List<AppNotification>,
    settings: NotificationSettings,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onUpdateSettings: (orderUpdates: Boolean, promotions: Boolean, cartReminders: Boolean) -> Unit,
    fcmToken: String? = null,
    isFirebaseConfigured: Boolean? = null,
    onRefreshFcmToken: () -> Unit = {},
    onOpenOrderTracking: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    var hasSystemNotifPermission by remember {
        mutableStateOf(OrderPushNotificationHelper.hasNotificationPermission(context))
    }
    val firebaseReady = isFirebaseConfigured ?: remember(context) {
        OrderPushNotificationHelper.isFirebaseConfigured(context)
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasSystemNotifPermission = granted }
    )

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Notifications", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("notifications_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    if (notifications.any { !it.isRead }) {
                        TextButton(onClick = onMarkAllRead) {
                            Text("Tout lire", color = CryptyOrange)
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("notifications_lazy_column"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Préférences", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Mises à jour des commandes", style = MaterialTheme.typography.bodyMedium)
                                Text("Préparation en cours, livreur en route, commande livrée", style = MaterialTheme.typography.bodySmall, color = CryptyCharcoalMuted)
                            }
                            Switch(
                                checked = settings.orderUpdatesEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (!hasPerm) notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    onUpdateSettings(enabled, settings.promotionsEnabled, settings.cartRemindersEnabled)
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = CryptyOrange),
                                modifier = Modifier.testTag("notif_order_updates_switch")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Offres et promotions", style = MaterialTheme.typography.bodyMedium)
                                Text("Codes promo et nouveaux restaurants à Likasi", style = MaterialTheme.typography.bodySmall, color = CryptyCharcoalMuted)
                            }
                            Switch(
                                checked = settings.promotionsEnabled,
                                onCheckedChange = { enabled ->
                                    onUpdateSettings(settings.orderUpdatesEnabled, enabled, settings.cartRemindersEnabled)
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = CryptyOrange),
                                modifier = Modifier.testTag("notif_promos_switch")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Rappels de panier en attente", style = MaterialTheme.typography.bodyMedium)
                                Text("Notification discrète si vous laissez des plats dans votre panier", style = MaterialTheme.typography.bodySmall, color = CryptyCharcoalMuted)
                            }
                            Switch(
                                checked = settings.cartRemindersEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (!hasPerm) notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    onUpdateSettings(settings.orderUpdatesEnabled, settings.promotionsEnabled, enabled)
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = CryptyOrange),
                                modifier = Modifier.testTag("notif_cart_reminder_switch")
                            )
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (firebaseReady && hasSystemNotifPermission) CryptySuccessContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (firebaseReady && hasSystemNotifPermission) CryptySuccess else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notif_fcm_status_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = if (firebaseReady && hasSystemNotifPermission) CryptySuccess else CryptyOrange
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Notifications push Firebase (FCM)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (firebaseReady) {
                                        "Canal commande actif • Token : ${OrderPushNotificationHelper.maskToken(fcmToken)}"
                                    } else {
                                        "En attente de google-services.json dans app/ (console Firebase)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CryptyCharcoalMuted,
                                    modifier = Modifier.testTag("notif_fcm_status_subtitle")
                                )
                            }
                        }

                        if (!hasSystemNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Text(
                                text = "Autorisez les notifications Android pour recevoir l'alerte dès que votre commande passe en préparation ou en route.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CryptyOrange
                            )
                            Button(
                                onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                colors = ButtonDefaults.buttonColors(containerColor = CryptyOrange),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("notif_grant_permission_button")
                            ) {
                                Text("Autoriser les notifications", fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedButton(
                            onClick = onRefreshFcmToken,
                            border = BorderStroke(1.dp, CryptyOrange),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("notif_sync_fcm_button")
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, tint = CryptyOrange)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Synchroniser le token FCM", color = CryptyOrange, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (notifications.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Filled.NotificationsNone,
                        title = "Aucune notification",
                        subtitle = "Vous recevrez ici les alertes sur l'avancement de vos commandes CRYPTY."
                    )
                }
            } else {
                items(notifications, key = { it.id }) { notif ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (notif.isRead) MaterialTheme.colorScheme.surface else CryptyOrangeContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onMarkRead(notif.id)
                                val targetOrderId = notif.orderId
                                if (!targetOrderId.isNullOrBlank() && onOpenOrderTracking != null) {
                                    onOpenOrderTracking(targetOrderId)
                                }
                            }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = notif.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = Formatters.formatDateTime(notif.createdAtEpochMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CryptyCharcoalMuted
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(notif.message, style = MaterialTheme.typography.bodySmall)
                            if (!notif.orderId.isNullOrBlank() && onOpenOrderTracking != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Appuyer pour suivre la commande →",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CryptyOrange,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportScreen(
    orderId: String?,
    supportConfig: SupportConfig,
    onBack: () -> Unit,
    onSubmitTicket: (orderId: String?, subject: String, description: String, onSent: () -> Unit) -> Unit,
    activeOrder: Order? = null,
    onContactWhatsAppSupport: ((Order?) -> Unit)? = null
) {
    val context = LocalContext.current
    val resolvedOrderRef = activeOrder?.reference ?: orderId
    var subject by remember(resolvedOrderRef) {
        mutableStateOf(
            if (resolvedOrderRef != null) "Aide pour la commande $resolvedOrderRef" else ""
        )
    }
    var description by remember { mutableStateOf("") }

    val faqList = remember {
        listOf(
            "Comment fonctionne la livraison CRYPTY à Likasi ?" to
                "Toutes les livraisons sont récupérées et remises personnellement par le fondateur de CRYPTY. Vous suivez chaque étape réelle dans l'onglet Commandes.",
            "Puis-je commander dans plusieurs restaurants en même temps ?" to
                "Non, une commande correspond à un seul restaurant afin de garantir la fraîcheur et la rapidité de livraison.",
            "Comment fonctionne le paiement Mobile Money ?" to
                "M-Pesa, Airtel Money et Orange Money passent par une vérification côté serveur CRYPTY. Aucune commande Mobile Money n'est validée sans confirmation serveur.",
            "Mon quartier n'a pas de numéro de rue, comment faire ?" to
                "Dans Gestion des adresses, indiquez votre quartier (Panda, Kikula, Shituru, Centre-Ville...) et un point de repère clair ainsi que votre position GPS."
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Aide & Support", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("support_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Direct Phone & WhatsApp (Configurable only, never invented!)
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Contacter l'équipe CRYPTY", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Disponibilité : ${supportConfig.supportHours}", style = MaterialTheme.typography.bodySmall, color = CryptyCharcoalMuted)

                        if (activeOrder != null) {
                            Surface(
                                color = CryptyOrangeContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics(mergeDescendants = true) {}
                                    .testTag("support_active_order_badge")
                            ) {
                                Text(
                                    text = "Commande en cours détectée : ${activeOrder.reference} • ${activeOrder.restaurantName} (${activeOrder.orderStatus.labelFr})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CryptyOrange,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        val phoneConfigured = supportConfig.phoneNumber.isNotBlank()
                        val resolvedWhatsapp = supportConfig.whatsappNumber.ifBlank { BuildConfig.SUPPORT_WHATSAPP }
                        val whatsappConfigured = resolvedWhatsapp.isNotBlank()

                        if (whatsappConfigured) {
                            Text(
                                text = "WhatsApp SAV Likasi : $resolvedWhatsapp",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = CryptyCharcoalMuted,
                                modifier = Modifier.testTag("support_whatsapp_number_text")
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (phoneConfigured) {
                                OutlinedButton(
                                    onClick = {
                                        context.startActivity(
                                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:${supportConfig.phoneNumber}"))
                                        )
                                    },
                                    border = BorderStroke(1.dp, CryptyOrange),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Phone, contentDescription = null, tint = CryptyOrange)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Appeler", color = CryptyOrange)
                                }
                            }
                            Button(
                                onClick = {
                                    if (onContactWhatsAppSupport != null) {
                                        onContactWhatsAppSupport(activeOrder)
                                    } else {
                                        SupportWhatsAppHelper.openWhatsAppSupport(
                                            context = context,
                                            supportConfig = supportConfig.copy(whatsappNumber = resolvedWhatsapp),
                                            order = activeOrder
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CryptySuccess),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("support_whatsapp_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (activeOrder != null) {
                                        "Contact Support • WhatsApp"
                                    } else {
                                        "Contact Support (WhatsApp)"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (!phoneConfigured && !whatsappConfigured) {
                            Text(
                                text = "Le message WhatsApp inclura automatiquement votre numéro de commande en cours pour le SAV à Likasi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CryptyCharcoalMuted
                            )
                        }
                    }
                }
            }

            // FAQ Accordion
            item {
                Text("Questions fréquentes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(faqList) { (question, answer) ->
                var expanded by remember { mutableStateOf(false) }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(question, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Icon(
                                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null
                            )
                        }
                        if (expanded) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(answer, style = MaterialTheme.typography.bodySmall, color = CryptyCharcoalMuted)
                        }
                    }
                }
            }

            // Report a problem form
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Signaler un problème", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (orderId != null) {
                            Text("Commande concernée : $orderId", style = MaterialTheme.typography.labelMedium, color = CryptyOrange)
                        }
                        OutlinedTextField(
                            value = subject,
                            onValueChange = { subject = it },
                            label = { Text("Sujet") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("support_subject_input")
                        )
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text("Décrivez votre demande") },
                            minLines = 3,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("support_description_input")
                        )
                        Button(
                            onClick = {
                                onSubmitTicket(orderId, subject, description) {
                                    description = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CryptyOrange),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("support_submit_button")
                        ) {
                            Text("Envoyer au support", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalScreen(
    docType: String,
    onBack: () -> Unit
) {
    val isPrivacy = docType == "privacy"
    val title = if (isPrivacy) "Politique de confidentialité" else "Conditions d'utilisation"
    val body = if (isPrivacy) {
        """
        CRYPTY Likasi attache une importance primordiale à la protection de vos données personnelles.
        
        1. Données collectées : numéro de téléphone (+243), nom complet, adresses de livraison à Likasi (quartier, avenue, point de repère, coordonnées GPS si autorisées) et historique de commandes.
        2. Utilisation : ces données servent exclusivement à préparer vos commandes avec les restaurants partenaires et à assurer leur livraison personnelle à Likasi.
        3. Sécurité : les échanges avec l'API FastAPI sont chiffrés via HTTPS et protégés par authentification JWT. Aucune donnée bancaire ou code secret Mobile Money n'est stocké dans l'application.
        4. Vos droits : vous pouvez modifier votre profil ou supprimer votre compte à tout moment depuis l'onglet Profil.
        """.trimIndent()
    } else {
        """
        Conditions Générales d'Utilisation — CRYPTY (Likasi, RDC).
        
        1. Objet : CRYPTY met en relation les clients situés à Likasi avec des restaurants partenaires et assure la livraison directe des repas.
        2. Commandes : une commande ne peut contenir des plats que d'un seul restaurant à la fois. Les prix sont affichés en Francs Congolais (CDF) et revérifiés côté serveur avant validation.
        3. Paiements : les paiements Mobile Money (M-Pesa, Airtel Money, Orange Money) nécessitent une vérification serveur avant confirmation définitive. Le paiement à la livraison s'effectue en CDF à la réception.
        4. Annulation : une commande peut être annulée tant qu'elle n'a pas été confirmée en préparation par le restaurant.
        """.trimIndent()
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(title, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(18.dp)
        ) {
            item {
                Text(text = body, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
