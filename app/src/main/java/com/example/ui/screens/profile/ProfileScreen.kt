package com.example.ui.screens.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.domain.model.BackendMode
import com.example.domain.model.LoyaltySummary
import com.example.domain.model.User
import com.example.ui.theme.CryptyCharcoalMuted
import com.example.ui.theme.CryptyError
import com.example.ui.theme.CryptyOrange
import com.example.ui.theme.CryptyOrangeContainer
import com.example.ui.theme.CryptySuccess
import com.example.ui.theme.CryptySuccessContainer
import com.example.util.Formatters

@Composable
fun ProfileScreen(
    user: User?,
    backendMode: BackendMode,
    apiBaseUrl: String,
    isUploadingAvatar: Boolean = false,
    onUpdateProfile: (fullName: String, email: String, profileImage: String?) -> Unit,
    onUploadProfilePhoto: (Uri) -> Unit = {},
    onOpenAddresses: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit,
    onUpdateBackendConfig: (BackendMode, String) -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
    modifier: Modifier = Modifier,
    loyaltySummary: LoyaltySummary? = null,
    onApplyReferralCode: (String) -> Unit = {},
    onShareReferralCode: (String) -> Unit = {},
    onContactSupportWhatsApp: () -> Unit = {}
) {
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showBackendDialog by remember { mutableStateOf(false) }
    var referralInput by remember { mutableStateOf("") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null && user != null) {
                onUploadProfilePhoto(uri)
            }
        }
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp)
            .testTag("profile_lazy_column"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Mon profil",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // User Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        Surface(
                            shape = CircleShape,
                            color = CryptyOrangeContainer,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isUploadingAvatar) {
                                    CircularProgressIndicator(
                                        color = CryptyOrange,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(28.dp)
                                    )
                                } else if (!user?.profileImage.isNullOrBlank()) {
                                    AsyncImage(
                                        model = user!!.profileImage,
                                        contentDescription = "Avatar utilisateur",
                                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    val initials = user?.fullName?.split(" ")
                                        ?.mapNotNull { it.firstOrNull()?.uppercaseChar() }
                                        ?.take(2)?.joinToString("") ?: "C"
                                    Text(
                                        text = initials,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = CryptyOrange
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = CryptyOrange,
                            modifier = Modifier
                                .size(28.dp)
                                .testTag("change_avatar_button")
                                .clickable(enabled = !isUploadingAvatar) {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = "Changer la photo",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = user?.fullName ?: "Client CRYPTY",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = user?.phoneNumber ?: "+243",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CryptyOrange,
                            fontWeight = FontWeight.Medium
                        )
                        if (!user?.email.isNullOrBlank()) {
                            Text(
                                text = user!!.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = CryptyCharcoalMuted
                            )
                        }
                    }
                    IconButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier.testTag("edit_profile_button")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Modifier le profil", tint = CryptyOrange)
                    }
                }
            }
        }

        // Loyalty & Likasi Referral Card
        if (loyaltySummary != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_loyalty_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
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
                            Surface(
                                color = CryptyOrangeContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "${loyaltySummary.pointsBalance} pts",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = CryptyOrange,
                                    modifier = Modifier
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .testTag("loyalty_points_balance")
                                )
                            }
                        }

                        val progress = (loyaltySummary.pointsBalance.toFloat() / loyaltySummary.pointsCostForReward.toFloat())
                            .coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            color = CryptyOrange,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = if (loyaltySummary.canRedeemPoints) {
                                "Palier atteint : utilisez ${loyaltySummary.pointsCostForReward} pts au paiement pour -${Formatters.formatCdf(loyaltySummary.pointsRewardDiscountCdf)} sur votre livraison."
                            } else {
                                "${loyaltySummary.deliveredOrdersCount} commande(s) livrée(s) • Encore ${loyaltySummary.pointsCostForReward - loyaltySummary.pointsBalance} pts pour -${Formatters.formatCdf(loyaltySummary.pointsRewardDiscountCdf)} de livraison."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = CryptyCharcoalMuted
                        )

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mon code parrain à partager",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CryptyCharcoalMuted
                                )
                                Text(
                                    text = loyaltySummary.referralCode,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CryptyOrange,
                                    modifier = Modifier.testTag("own_referral_code_text")
                                )
                            }
                            OutlinedButton(
                                onClick = { onShareReferralCode(loyaltySummary.referralCode) },
                                border = BorderStroke(1.dp, CryptyOrange),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("share_referral_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Partager", color = CryptyOrange)
                            }
                        }

                        if (!loyaltySummary.appliedReferralCode.isNullOrBlank()) {
                            Surface(
                                color = CryptySuccessContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("referral_applied_badge")
                            ) {
                                Text(
                                    text = if (loyaltySummary.referralDiscountAvailableCdf > 0L) {
                                        "Code parrain ${loyaltySummary.appliedReferralCode} actif : -${Formatters.formatCdf(loyaltySummary.referralDiscountAvailableCdf)} sur votre prochaine livraison !"
                                    } else {
                                        "Code parrain ${loyaltySummary.appliedReferralCode} enregistré (réduction déjà utilisée)."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CryptySuccess,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = referralInput,
                                    onValueChange = { referralInput = it.uppercase() },
                                    placeholder = { Text("Code parrain d'un ami") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("referral_code_input")
                                )
                                Button(
                                    onClick = {
                                        onApplyReferralCode(referralInput)
                                        referralInput = ""
                                    },
                                    enabled = referralInput.trim().length >= 5,
                                    colors = ButtonDefaults.buttonColors(containerColor = CryptyOrange),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(54.dp)
                                        .testTag("apply_referral_button")
                                ) {
                                    Text("Activer", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Menu items group 1
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column {
                    ProfileMenuRow(Icons.Filled.LocationOn, "Adresses enregistrées (Likasi)", onOpenAddresses, "profile_addresses")
                    HorizontalDivider()
                    ProfileMenuRow(Icons.Filled.ReceiptLong, "Historique des commandes", onOpenOrders, "profile_orders")
                    HorizontalDivider()
                    ProfileMenuRow(Icons.Filled.Favorite, "Mes favoris", onOpenFavorites, "profile_favorites")
                    HorizontalDivider()
                    ProfileMenuRow(Icons.Filled.Notifications, "Notifications et préférences", onOpenNotifications, "profile_notifications")
                }
            }
        }

        // Menu items group 2
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column {
                    ProfileMenuRow(
                        icon = Icons.AutoMirrored.Filled.Chat,
                        title = "Contact Support (WhatsApp)",
                        subtitle = BuildConfig.SUPPORT_WHATSAPP.takeIf { it.isNotBlank() }?.let { "SAV Likasi • $it" },
                        onClick = onContactSupportWhatsApp,
                        tag = "profile_whatsapp_support"
                    )
                    HorizontalDivider()
                    ProfileMenuRow(Icons.Filled.SupportAgent, "Centre d'aide & Support", onOpenSupport, "profile_support")
                    HorizontalDivider()
                    ProfileMenuRow(
                        icon = Icons.Filled.Settings,
                        title = "Connexion Backend (${backendMode.labelFr})",
                        onClick = { showBackendDialog = true },
                        tag = "profile_backend_settings"
                    )
                    HorizontalDivider()
                    ProfileMenuRow(Icons.Filled.PrivacyTip, "Politique de confidentialité", onOpenPrivacy, "profile_privacy")
                    HorizontalDivider()
                    ProfileMenuRow(Icons.Filled.Description, "Conditions générales d'utilisation", onOpenTerms, "profile_terms")
                }
            }
        }

        // Logout & Delete Account
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onLogout,
                    border = BorderStroke(1.dp, CryptyOrange),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("logout_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = CryptyOrange)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Se déconnecter", color = CryptyOrange, fontWeight = FontWeight.Bold)
                }

                TextButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delete_account_button")
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = CryptyError)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Supprimer mon compte", color = CryptyError)
                }
            }
        }
    }
    }

    if (showEditDialog && user != null) {
        var nameInput by remember { mutableStateOf(user.fullName) }
        var emailInput by remember { mutableStateOf(user.email) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Modifier le profil", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Nom complet") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Adresse e-mail") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfile(nameInput, emailInput, user.profileImage)
                        showEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CryptyOrange)
                ) {
                    Text("Enregistrer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Annuler") }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Supprimer le compte ?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Cette action supprimera définitivement votre compte, vos adresses et vos favoris CRYPTY.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CryptyError)
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Annuler") }
            }
        )
    }

    if (showBackendDialog) {
        var selectedMode by remember { mutableStateOf(backendMode) }
        var urlInput by remember { mutableStateOf(apiBaseUrl) }
        AlertDialog(
            onDismissRequest = { showBackendDialog = false },
            title = { Text("Configuration Backend FastAPI", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BackendMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedMode = mode },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedMode == mode, onClick = { selectedMode = mode })
                            Text(mode.labelFr, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("URL HTTPS FastAPI") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateBackendConfig(selectedMode, urlInput)
                        showBackendDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CryptyOrange)
                ) {
                    Text("Appliquer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackendDialog = false }) { Text("Fermer") }
            }
        )
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    tag: String,
    subtitle: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = CryptyOrange)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = CryptyCharcoalMuted
                )
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CryptyCharcoalMuted)
    }
}
