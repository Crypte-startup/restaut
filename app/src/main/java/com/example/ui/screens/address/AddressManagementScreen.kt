package com.example.ui.screens.address

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.seed.LikasiDeliveryZones
import com.example.domain.model.Address
import com.example.domain.model.DeliveryZone
import com.example.ui.theme.CryptyCharcoalMuted
import com.example.ui.theme.CryptyError
import com.example.ui.theme.CryptyErrorContainer
import com.example.ui.theme.CryptyOrange
import com.example.ui.theme.CryptyOrangeContainer
import com.example.util.Formatters
import com.example.util.Validators
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddressManagementScreen(
    userId: String,
    userPhone: String,
    addresses: List<Address>,
    selectedAddressId: String?,
    onBack: () -> Unit,
    onSelectAddress: (String) -> Unit,
    onDeleteAddress: (String) -> Unit,
    onSaveAddress: (Address) -> Unit,
    deliveryZones: List<DeliveryZone> = LikasiDeliveryZones.defaultZones
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var editingAddressId by remember { mutableStateOf<String?>(null) }
    var label by remember { mutableStateOf("Domicile") }
    var neighborhood by remember { mutableStateOf("Centre-Ville") }
    var avenue by remember { mutableStateOf("") }
    var landmark by remember { mutableStateOf("") }
    var phone by remember(userPhone) { mutableStateOf(userPhone) }
    var instructions by remember { mutableStateOf("") }
    var latitude by remember { mutableStateOf<Double?>(LikasiDeliveryZones.defaultCenterLikasi.first) }
    var longitude by remember { mutableStateOf<Double?>(LikasiDeliveryZones.defaultCenterLikasi.second) }
    var isDefaultAddress by remember { mutableStateOf(true) }
    var hasManualPin by remember { mutableStateOf(false) }
    var gpsStatus by remember { mutableStateOf<String?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }

    fun resetFormToNew() {
        editingAddressId = null
        label = "Domicile"
        neighborhood = "Centre-Ville"
        avenue = ""
        landmark = ""
        phone = userPhone
        instructions = ""
        latitude = LikasiDeliveryZones.defaultCenterLikasi.first
        longitude = LikasiDeliveryZones.defaultCenterLikasi.second
        isDefaultAddress = true
        hasManualPin = false
        gpsStatus = null
        formError = null
    }

    fun startEditing(addr: Address) {
        val zoneCoords = LikasiDeliveryZones.coordinatesForNeighborhood(addr.neighborhood)
        editingAddressId = addr.id
        label = addr.label
        neighborhood = addr.neighborhood
        avenue = addr.avenue
        landmark = addr.landmark
        phone = addr.phoneNumber.ifBlank { userPhone }
        instructions = addr.instructions
        latitude = addr.latitude ?: zoneCoords.first
        longitude = addr.longitude ?: zoneCoords.second
        isDefaultAddress = addr.isDefault
        hasManualPin = addr.latitude != null && addr.longitude != null
        gpsStatus = "Modification de « ${addr.label} » — ajustez la carte ou les champs."
        formError = null
        val formHeaderIndex = if (addresses.isNotEmpty()) 1 + addresses.size else 0
        coroutineScope.launch {
            listState.animateScrollToItem(formHeaderIndex)
        }
    }

    @SuppressLint("MissingPermission")
    fun fetchCurrentGps() {
        val client = LocationServices.getFusedLocationProviderClient(context)
        gpsStatus = "Recherche de votre position GPS à Likasi..."
        client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    latitude = loc.latitude
                    longitude = loc.longitude
                    hasManualPin = true
                    gpsStatus = "Position détectée : ${String.format(Locale.US, "%.4f, %.4f", loc.latitude, loc.longitude)}"
                } else {
                    gpsStatus = "Signal GPS indisponible. Placez le repère directement sur la carte OpenStreetMap."
                }
            }
            .addOnFailureListener {
                gpsStatus = "Impossible de lire le GPS. Utilisez la carte OpenStreetMap ou la saisie manuelle."
            }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchCurrentGps()
        } else {
            gpsStatus = "Permission de localisation refusée. Placez votre repère manuellement sur la carte."
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Adresses à Likasi", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("address_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("address_lazy_column"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (addresses.isNotEmpty()) {
                item {
                    Text(
                        text = "Adresses enregistrées",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(addresses, key = { it.id }) { addr ->
                    val isSelected = addr.id == selectedAddressId || (selectedAddressId == null && addr.isDefault)
                    val isBeingEdited = addr.id == editingAddressId
                    val addrZone = LikasiDeliveryZones.resolveZone(addr.neighborhood, deliveryZones)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = when {
                            isBeingEdited -> CryptyOrangeContainer
                            isSelected -> CryptyOrangeContainer.copy(alpha = 0.65f)
                            else -> MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (isSelected || isBeingEdited) 1.5.dp else 1.dp,
                            color = if (isSelected || isBeingEdited) CryptyOrange else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("saved_address_${addr.id}")
                            .clickable {
                                onSelectAddress(addr.id)
                                onBack()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = CryptyOrange
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(addr.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (addr.isDefault) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = CryptyOrange.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "Par défaut",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = CryptyOrange,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (addrZone.isAvailable) CryptyOrangeContainer else CryptyErrorContainer
                                    ) {
                                        Text(
                                            text = if (addrZone.isAvailable) Formatters.formatCdf(addrZone.feeCdf) else "Fermée",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (addrZone.isAvailable) CryptyOrange else CryptyError,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(addr.formattedSummary(), style = MaterialTheme.typography.bodySmall)
                                if (addr.instructions.isNotBlank()) {
                                    Text(addr.instructions, style = MaterialTheme.typography.bodySmall, color = CryptyCharcoalMuted)
                                }
                                if (addr.latitude != null && addr.longitude != null) {
                                    Text(
                                        text = "GPS : ${String.format(Locale.US, "%.4f, %.4f", addr.latitude, addr.longitude)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CryptyCharcoalMuted
                                    )
                                }
                            }
                            IconButton(
                                onClick = { startEditing(addr) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("edit_address_${addr.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Modifier l'adresse ${addr.label}",
                                    tint = CryptyOrange
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (editingAddressId == addr.id) resetFormToNew()
                                    onDeleteAddress(addr.id)
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("delete_address_${addr.id}")
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Supprimer", tint = CryptyCharcoalMuted)
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (editingAddressId != null) {
                                "Modifier l'adresse : ${label.ifBlank { neighborhood }}"
                            } else {
                                "Ajouter une nouvelle adresse"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f).testTag("address_form_title")
                        )
                        if (editingAddressId != null) {
                            TextButton(
                                onClick = { resetFormToNew() },
                                modifier = Modifier.testTag("cancel_edit_address_button")
                            ) {
                                Text("Annuler", color = CryptyOrange, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Text(
                        text = "À Likasi, un numéro de parcelle n'est pas obligatoire : posez votre repère sur la carte OpenStreetMap et indiquez votre quartier.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CryptyCharcoalMuted
                    )
                }
            }

            // GPS button + Interactive OpenStreetMap Likasi Map Pin Selector
            item {
                val activeLat = latitude ?: LikasiDeliveryZones.defaultCenterLikasi.first
                val activeLng = longitude ?: LikasiDeliveryZones.defaultCenterLikasi.second
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                val hasCoarse = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                val hasFine = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_FINE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasCoarse || hasFine) {
                                    fetchCurrentGps()
                                } else {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                            Manifest.permission.ACCESS_FINE_LOCATION
                                        )
                                    )
                                }
                            },
                            border = BorderStroke(1.dp, CryptyOrange),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("use_gps_button")
                        ) {
                            Icon(Icons.Filled.GpsFixed, contentDescription = null, tint = CryptyOrange)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Utiliser ma position GPS actuelle", color = CryptyOrange, fontWeight = FontWeight.SemiBold)
                        }

                        if (gpsStatus != null) {
                            Text(gpsStatus!!, style = MaterialTheme.typography.bodySmall, color = CryptyOrange)
                        }

                        Text(
                            text = "Carte interactive OpenStreetMap — Likasi (touchez ou glissez le repère) :",
                            style = MaterialTheme.typography.labelMedium,
                            color = CryptyCharcoalMuted
                        )

                        LikasiOsmMapPicker(
                            latitude = activeLat,
                            longitude = activeLng,
                            onCoordinatePicked = { lat, lng ->
                                latitude = lat
                                longitude = lng
                                hasManualPin = true
                                gpsStatus = "Repère placé : ${String.format(Locale.US, "%.4f, %.4f", lat, lng)}"
                            }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Coordonnées : ${String.format(Locale.US, "%.4f, %.4f", activeLat, activeLng)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CryptyCharcoalMuted,
                                modifier = Modifier.testTag("map_coordinates_label")
                            )
                            TextButton(
                                onClick = {
                                    val zoneCoords = LikasiDeliveryZones.coordinatesForNeighborhood(neighborhood)
                                    latitude = zoneCoords.first
                                    longitude = zoneCoords.second
                                    hasManualPin = false
                                    gpsStatus = "Carte centrée sur ${neighborhood.ifBlank { "Likasi" }}."
                                },
                                modifier = Modifier.testTag("center_neighborhood_button")
                            ) {
                                Text(
                                    text = "Centrer sur ${neighborhood.ifBlank { "Likasi" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CryptyOrange,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Neighborhood quick chips with dynamic delivery fees & closure alerts
            item {
                val activeZones = deliveryZones.ifEmpty { LikasiDeliveryZones.defaultZones }
                val currentZone = LikasiDeliveryZones.resolveZone(neighborhood, activeZones)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Quartier à Likasi & tarif livraison", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeZones.forEach { zone ->
                            val chipLabel = if (zone.isAvailable) {
                                "${zone.neighborhood} • ${Formatters.formatCdf(zone.feeCdf)}"
                            } else {
                                "${zone.neighborhood} (Fermée)"
                            }
                            FilterChip(
                                selected = neighborhood.equals(zone.neighborhood, ignoreCase = true),
                                onClick = {
                                    neighborhood = zone.neighborhood
                                    formError = null
                                    if (!hasManualPin && editingAddressId == null) {
                                        val zoneCoords = LikasiDeliveryZones.coordinatesForNeighborhood(zone.neighborhood)
                                        latitude = zoneCoords.first
                                        longitude = zoneCoords.second
                                    }
                                },
                                label = { Text(chipLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (zone.isAvailable) CryptyOrange else CryptyError,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("zone_chip_${zone.neighborhood}")
                            )
                        }
                    }
                    if (!currentZone.isAvailable) {
                        Surface(
                            color = CryptyErrorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("closed_zone_banner")
                        ) {
                            Text(
                                text = currentZone.closureReason
                                    ?: "Le quartier ${currentZone.neighborhood} est temporairement fermé à la livraison.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = CryptyError,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "Tarif livraison (${currentZone.neighborhood}) : ${Formatters.formatCdf(currentZone.feeCdf)} • ${currentZone.estimatedMinutes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CryptyOrange,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    OutlinedTextField(
                        value = neighborhood,
                        onValueChange = { neighborhood = it; formError = null },
                        label = { Text("Quartier *") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("address_neighborhood_input")
                    )
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Libellé (Maison, Bureau...)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("address_label_input")
                    )
                    OutlinedTextField(
                        value = avenue,
                        onValueChange = { avenue = it; formError = null },
                        label = { Text("Avenue ou route (optionnel)") },
                        placeholder = { Text("Ex. Avenue du Stade") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("address_avenue_input")
                    )
                    OutlinedTextField(
                        value = landmark,
                        onValueChange = { landmark = it; formError = null },
                        label = { Text("Point de repère *") },
                        placeholder = { Text("Ex. Près du rond-point Panda / en face de l'église") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("address_landmark_input")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it; formError = null },
                        label = { Text("Téléphone de réception (+243)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("address_phone_input")
                    )
                    OutlinedTextField(
                        value = instructions,
                        onValueChange = { instructions = it },
                        label = { Text("Instructions de livraison") },
                        placeholder = { Text("Ex. Portail bleu, appeler à l'arrivée") },
                        maxLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("address_instructions_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Définir comme adresse par défaut",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Switch(
                            checked = isDefaultAddress,
                            onCheckedChange = { isDefaultAddress = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = CryptyOrange
                            ),
                            modifier = Modifier.testTag("address_default_switch")
                        )
                    }

                    if (formError != null) {
                        Text(formError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            val err = Validators.validateLikasiAddressError(neighborhood, avenue, landmark, phone)
                            if (err != null) {
                                formError = err
                                return@Button
                            }
                            val savedId = editingAddressId.orEmpty()
                            onSaveAddress(
                                Address(
                                    id = savedId,
                                    userId = userId,
                                    label = label.ifBlank { neighborhood },
                                    neighborhood = neighborhood.trim(),
                                    avenue = avenue.trim(),
                                    landmark = landmark.trim(),
                                    latitude = latitude,
                                    longitude = longitude,
                                    instructions = instructions.trim(),
                                    phoneNumber = phone.trim(),
                                    isDefault = isDefaultAddress
                                )
                            )
                            editingAddressId = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CryptyOrange),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("save_address_button")
                    ) {
                        Text(
                            text = if (editingAddressId != null) {
                                "Enregistrer les modifications"
                            } else {
                                "Enregistrer cette adresse"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LikasiOsmMapPicker(
    latitude: Double,
    longitude: Double,
    onCoordinatePicked: (Double, Double) -> Unit
) {
    val context = LocalContext.current
    val isInspectionOrRobolectric = LocalInspectionMode.current ||
        Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    if (isInspectionOrRobolectric) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFF3F5F8),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .testTag("likasi_osm_map")
                .clickable {
                    // Deterministic coordinate nudge for Compose unit tests
                    onCoordinatePicked(latitude + 0.0012, longitude + 0.0015)
                }
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                Text(
                    text = "OpenStreetMap • Likasi",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = CryptyCharcoalMuted,
                    modifier = Modifier.align(Alignment.TopStart)
                )
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = "Repère de livraison",
                        tint = CryptyOrange,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = String.format(Locale.US, "%.4f, %.4f", latitude, longitude),
                        style = MaterialTheme.typography.labelSmall,
                        color = CryptyCharcoalMuted
                    )
                }
            }
        }
        return
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val mapView = remember {
        Configuration.getInstance().apply {
            osmdroidBasePath = File(context.cacheDir, "osmdroid")
            osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
            userAgentValue = context.packageName
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 12.0
            maxZoomLevel = 19.0
            controller.setZoom(15.5)
            controller.setCenter(GeoPoint(latitude, longitude))
        }
    }

    val marker = remember(mapView) {
        Marker(mapView).apply {
            position = GeoPoint(latitude, longitude)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            isDraggable = true
            title = "Point de livraison CRYPTY"
            setOnMarkerDragListener(object : Marker.OnMarkerDragListener {
                override fun onMarkerDrag(marker: Marker) {}
                override fun onMarkerDragEnd(marker: Marker) {
                    val pos = marker.position
                    onCoordinatePicked(pos.latitude, pos.longitude)
                }

                override fun onMarkerDragStart(marker: Marker) {}
            })
        }
    }

    DisposableEffect(mapView, marker) {
        val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                marker.position = p
                mapView.invalidate()
                onCoordinatePicked(p.latitude, p.longitude)
                return true
            }

            override fun longPressHelper(p: GeoPoint): Boolean {
                marker.position = p
                mapView.invalidate()
                onCoordinatePicked(p.latitude, p.longitude)
                return true
            }
        })
        if (!mapView.overlays.contains(eventsOverlay)) {
            mapView.overlays.add(eventsOverlay)
        }
        if (!mapView.overlays.contains(marker)) {
            mapView.overlays.add(marker)
        }
        onDispose {
            mapView.overlays.clear()
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .height(230.dp)
            .clip(RoundedCornerShape(14.dp))
            .testTag("likasi_osm_map")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { mapView },
                update = { mv ->
                    val currentPos = marker.position
                    if (abs(currentPos.latitude - latitude) > 0.00001 || abs(currentPos.longitude - longitude) > 0.00001) {
                        val target = GeoPoint(latitude, longitude)
                        marker.position = target
                        mv.controller.animateTo(target)
                        mv.invalidate()
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "OpenStreetMap • Likasi",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                MapControlButton(
                    icon = Icons.Filled.Add,
                    contentDescription = "Zoom avant",
                    testTag = "osm_zoom_in_button",
                    onClick = { mapView.controller.zoomIn() }
                )
                MapControlButton(
                    icon = Icons.Filled.Remove,
                    contentDescription = "Zoom arrière",
                    testTag = "osm_zoom_out_button",
                    onClick = { mapView.controller.zoomOut() }
                )
                MapControlButton(
                    icon = Icons.Filled.MyLocation,
                    contentDescription = "Recentrer sur le repère",
                    testTag = "osm_recenter_button",
                    onClick = {
                        val target = GeoPoint(latitude, longitude)
                        mapView.controller.setZoom(16.0)
                        mapView.controller.animateTo(target)
                    }
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "© OpenStreetMap",
                    style = MaterialTheme.typography.labelSmall,
                    color = CryptyCharcoalMuted
                )
            }
        }
    }
}

@Composable
private fun MapControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .testTag(testTag)
        ) {
            Icon(icon, contentDescription = contentDescription, tint = CryptyOrange)
        }
    }
}
