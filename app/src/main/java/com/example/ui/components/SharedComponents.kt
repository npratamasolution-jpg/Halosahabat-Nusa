package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminNotification
import com.example.ui.theme.WhatsAppGreen
import com.example.util.LocationHelper
import com.example.util.PhoneNumberHelper
import com.example.util.WhatsAppHelper
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun DraggableLiveChatOverlay(
  modifier: Modifier = Modifier,
  extraContext: String? = null,
  adminWhatsapp: String = "",
  adminChatMessage: String = "",
  defaultBottomPadding: Dp = 92.dp,
) {
  val context = LocalContext.current
  val density = LocalDensity.current

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val maxW = with(density) { maxWidth.toPx() }
    val maxH = with(density) { maxHeight.toPx() }
    val marginPx = with(density) { 12.dp.toPx() }
    val bottomReservePx = with(density) { defaultBottomPadding.toPx() }
    var btnSize by remember { mutableStateOf(IntSize.Zero) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(maxW, maxH, btnSize) {
      if (btnSize.width > 0 && btnSize.height > 0) {
        val maxAllowedX = (maxW - btnSize.width - marginPx).coerceAtLeast(marginPx)
        val maxAllowedY = (maxH - btnSize.height - marginPx).coerceAtLeast(marginPx)
        if (!initialized) {
          offsetX = maxAllowedX
          offsetY = (maxH - btnSize.height - bottomReservePx).coerceIn(marginPx, maxAllowedY)
          initialized = true
        } else {
          offsetX = offsetX.coerceIn(marginPx, maxAllowedX)
          offsetY = offsetY.coerceIn(marginPx, maxAllowedY)
        }
      }
    }

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier
        .onSizeChanged { btnSize = it }
        .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
        .pointerInput(maxW, maxH, btnSize) {
          detectDragGestures { change, dragAmount ->
            change.consume()
            val maxAllowedX = (maxW - btnSize.width - marginPx).coerceAtLeast(marginPx)
            val maxAllowedY = (maxH - btnSize.height - marginPx).coerceAtLeast(marginPx)
            offsetX = (offsetX + dragAmount.x).coerceIn(marginPx, maxAllowedX)
            offsetY = (offsetY + dragAmount.y).coerceIn(marginPx, maxAllowedY)
          }
        }
        .clickable {
          WhatsAppHelper.openAdminLiveChat(
            context = context,
            extraContext = extraContext,
            adminPhoneOverride = adminWhatsapp,
            defaultMessageOverride = adminChatMessage,
          )
        }
        .testTag("live_chat_admin_fab"),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 6.dp,
        modifier = Modifier.size(56.dp),
      ) {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.SupportAgent,
            contentDescription = "Live Chat Admin WhatsApp",
            modifier = Modifier.size(30.dp),
          )
        }
      }
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 4.dp,
      ) {
        Text(
          text = "Chat Admin",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
      }
    }
  }
}

@Composable
fun IndonesiaPhoneTextField(
  valueDigits: String,
  onDigitsChange: (String) -> Unit,
  label: String = "No WhatsApp",
  modifier: Modifier = Modifier,
  testTag: String = "whatsapp_input",
) {
  OutlinedTextField(
    value = valueDigits,
    onValueChange = { raw ->
      onDigitsChange(PhoneNumberHelper.stripToLocalDigits(raw))
    },
    label = { Text(label) },
    leadingIcon = {
      Box(
        modifier = Modifier.padding(start = 12.dp, end = 4.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "+62",
          style = MaterialTheme.typography.bodyLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    },
    placeholder = { Text("812xxxxxxxx") },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
    singleLine = true,
    modifier = modifier
      .fillMaxWidth()
      .testTag(testTag),
  )
}

@Composable
fun NotificationsDialog(
  notifications: List<AdminNotification>,
  isAdmin: Boolean,
  onMarkRead: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (isAdmin) "Notifikasi Admin" else "Notifikasi",
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      if (notifications.isEmpty()) {
        Text(
          text = if (isAdmin) "Belum ada notifikasi order baru untuk Admin."
          else "Belum ada notifikasi perubahan dari Admin.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 360.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(notifications, key = { it.notifId }) { notif ->
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(
                containerColor = if (notif.readFlag) {
                  MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                } else {
                  MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                },
              ),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = notif.title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = notif.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                  )
                }
                Text(notif.message, style = MaterialTheme.typography.bodySmall)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = notif.createdAt.take(16).replace("T", " "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  if (!notif.readFlag) {
                    TextButton(onClick = { onMarkRead(notif.notifId) }) {
                      Text("Tandai Baca")
                    }
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onDismiss) {
        Text("Tutup")
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchableSelectorField(
  label: String,
  selectedValue: String,
  options: List<String>,
  placeholder: String = "Pilih...",
  testTag: String,
  onSelect: (String) -> Unit,
) {
  var showSheet by remember { mutableStateOf(false) }
  var searchText by remember { mutableStateOf("") }

  OutlinedTextField(
    value = selectedValue,
    onValueChange = {},
    readOnly = true,
    label = { Text(label) },
    placeholder = { Text(placeholder) },
    trailingIcon = {
      IconButton(
        onClick = { showSheet = true },
        modifier = Modifier.testTag("${testTag}_open"),
      ) {
        Icon(
          imageVector = Icons.Filled.ArrowDropDown,
          contentDescription = "Pilih $label",
        )
      }
    },
    modifier = Modifier
      .fillMaxWidth()
      .testTag(testTag)
      .clickable { showSheet = true },
    enabled = true,
    singleLine = true,
  )

  if (showSheet) {
    ModalBottomSheet(onDismissRequest = { showSheet = false }) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
          value = searchText,
          onValueChange = { searchText = it },
          leadingIcon = {
            Icon(Icons.Filled.Search, contentDescription = "Cari $label")
          },
          trailingIcon = {
            if (searchText.isNotEmpty()) {
              IconButton(onClick = { searchText = "" }) {
                Icon(Icons.Filled.Close, contentDescription = "Hapus pencarian")
              }
            }
          },
          placeholder = { Text("Cari $label...") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(12.dp))
        val filtered = remember(searchText, options) {
          if (searchText.isBlank()) options
          else options.filter { it.contains(searchText, ignoreCase = true) }
        }
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 360.dp),
        ) {
          items(filtered) { item ->
            val isSelected = item == selectedValue
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  onSelect(item)
                  showSheet = false
                  searchText = ""
                }
                .padding(horizontal = 12.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = item,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
              )
              if (isSelected) {
                Icon(
                  imageVector = Icons.Filled.Check,
                  contentDescription = "Terpilih",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
          }
        }
        Spacer(modifier = Modifier.height(24.dp))
      }
    }
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RealtimeLocationSection(
  address: String,
  onAddressChange: (String) -> Unit,
  latitude: Double,
  longitude: Double,
  onLocationPicked: (Double, Double, String) -> Unit,
  autoLocateOnStart: Boolean = false,
  addressLabel: String = "Alamat Lengkap",
  addressPlaceholder: String = "Tekan GPS Realtime untuk mengisi alamat otomatis dari peta",
  addressTestTag: String = "address_input",
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var isLocating by remember { mutableStateOf(false) }
  var locationError by remember { mutableStateOf<String?>(null) }
  var accuracyMeters by remember { mutableFloatStateOf(0f) }
  var showMapDialog by remember { mutableStateOf(false) }
  var hasTriggeredAutoLocate by remember { mutableStateOf(false) }

  val runHighAccuracyLocate: () -> Unit = {
    isLocating = true
    locationError = null
    scope.launch {
      LocationHelper.getHighAccuracyLocation(context).fold(
        onSuccess = { res ->
          accuracyMeters = res.accuracyMeters
          onLocationPicked(res.latitude, res.longitude, res.addressText)
          if (!LocationHelper.hasFineLocationPermission(context)) {
            locationError = "Mode lokasi perkiraan aktif. Aktifkan 'Lokasi Tepat / Presisi' agar titik peta makin akurat."
          }
          isLocating = false
        },
        onFailure = { err ->
          locationError = err.message
          isLocating = false
        },
      )
    }
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { grants ->
    val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    if (granted) {
      runHighAccuracyLocate()
    } else {
      locationError = "Izin lokasi GPS ditolak. Aktifkan izin lokasi untuk penitikan peta akurasi tinggi."
    }
  }

  LaunchedEffect(autoLocateOnStart) {
    if (autoLocateOnStart && !hasTriggeredAutoLocate && latitude == 0.0 && longitude == 0.0) {
      hasTriggeredAutoLocate = true
      if (LocationHelper.hasLocationPermission(context)) {
        runHighAccuracyLocate()
      } else {
        permissionLauncher.launch(
          arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
          ),
        )
      }
    }
  }

  val hasPin = latitude != 0.0 || longitude != 0.0

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    OutlinedTextField(
      value = address,
      onValueChange = onAddressChange,
      label = { Text(addressLabel) },
      placeholder = { Text(addressPlaceholder) },
      minLines = 2,
      maxLines = 4,
      modifier = Modifier
        .fillMaxWidth()
        .testTag(addressTestTag),
    )

    Card(
      colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
      ),
      shape = RoundedCornerShape(16.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier
              .size(34.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
          ) {
            if (isLocating) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            } else {
              Icon(
                imageVector = Icons.Filled.LocationOn,
                contentDescription = "Koordinat Maps",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Penitikan Lokasi Maps Realtime (Akurasi Tinggi)",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = when {
                isLocating -> "Sedang mencari titik GPS akurasi tinggi secara otomatis..."
                hasPin && accuracyMeters > 0f ->
                  String.format(Locale.US, "Titik GPS: %.6f, %.6f (±%.0f m)", latitude, longitude, accuracyMeters)
                hasPin ->
                  String.format(Locale.US, "Titik GPS: %.6f, %.6f", latitude, longitude)
                else ->
                  "Belum ada titik GPS. Ambil lokasi saat ini atau pilih di peta."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (hasPin) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(175.dp)
              .clip(RoundedCornerShape(12.dp))
              .clickable { showMapDialog = true }
              .testTag("location_minimap_preview"),
          ) {
            GoogleMapTileView(
              latitude = latitude,
              longitude = longitude,
              accuracyMeters = accuracyMeters,
              initialZoom = 17,
              interactive = false,
              showControls = false,
              modifier = Modifier.matchParentSize(),
            )
            Surface(
              color = Color.White.copy(alpha = 0.94f),
              shape = RoundedCornerShape(6.dp),
              shadowElevation = 2.dp,
              modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp),
            ) {
              Text(
                text = "Google Maps",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF3C4043),
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
              )
            }
            Surface(
              color = Color.White.copy(alpha = 0.94f),
              shape = RoundedCornerShape(8.dp),
              shadowElevation = 2.dp,
              modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp),
            ) {
              Text(
                text = "Ketuk untuk geser pin",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1A73E8),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = {
              if (LocationHelper.hasLocationPermission(context)) {
                runHighAccuracyLocate()
              } else {
                permissionLauncher.launch(
                  arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                  ),
                )
              }
            },
            enabled = !isLocating,
            modifier = Modifier
              .weight(1f)
              .testTag("gps_locate_button"),
          ) {
            if (isLocating) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            } else {
              Icon(
                imageVector = Icons.Filled.MyLocation,
                contentDescription = "Ambil GPS Akurasi Tinggi",
                modifier = Modifier.size(18.dp),
              )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text("GPS Realtime")
          }

          OutlinedButton(
            onClick = { showMapDialog = true },
            modifier = Modifier
              .weight(1f)
              .testTag("open_map_picker_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Map,
              contentDescription = "Buka Peta Interaktif",
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Pilih di Peta")
          }
        }

        AnimatedVisibility(visible = !locationError.isNullOrBlank()) {
          Text(
            text = locationError.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    }
  }

  if (showMapDialog) {
    InteractiveMapPickerDialog(
      initialLat = if (latitude != 0.0) latitude else -1.2379, // Default Balikpapan
      initialLng = if (longitude != 0.0) longitude else 116.8529,
      initialAccuracyMeters = accuracyMeters,
      onDismiss = { showMapDialog = false },
      onConfirm = { pickedLat, pickedLng ->
        showMapDialog = false
        accuracyMeters = 0f
        scope.launch {
          val resolved = LocationHelper.reverseGeocode(context, pickedLat, pickedLng)
          onLocationPicked(pickedLat, pickedLng, resolved)
        }
      },
    )
  }
}

@Composable
fun InteractiveMapPickerDialog(
  initialLat: Double,
  initialLng: Double,
  initialAccuracyMeters: Float = 0f,
  onDismiss: () -> Unit,
  onConfirm: (Double, Double) -> Unit,
) {
  var pickedLat by remember { mutableDoubleStateOf(initialLat) }
  var pickedLng by remember { mutableDoubleStateOf(initialLng) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = "Titik Lokasi Google Maps",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Geser atau ketuk peta untuk memindahkan pin merah ke titik lokasi Anda:",
          style = MaterialTheme.typography.bodySmall,
        )
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(340.dp)
            .clip(RoundedCornerShape(16.dp)),
        ) {
          GoogleMapTileView(
            latitude = pickedLat,
            longitude = pickedLng,
            accuracyMeters = initialAccuracyMeters,
            initialZoom = 17,
            interactive = true,
            showControls = true,
            onLocationChanged = { lat, lng ->
              pickedLat = lat
              pickedLng = lng
            },
            modifier = Modifier.matchParentSize(),
          )
        }
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = String.format(Locale.US, "Koordinat: %.6f, %.6f", pickedLat, pickedLng),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(10.dp),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(pickedLat, pickedLng) },
        modifier = Modifier.testTag("confirm_map_pin_button"),
      ) {
        Text("Gunakan Titik Ini")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Batal")
      }
    },
  )
}

@Composable
fun GasUrlConfigDialog(
  currentUrl: String,
  onDismiss: () -> Unit,
  onSaveAndTest: (String) -> Unit,
) {
  var urlInput by remember(currentUrl) { mutableStateOf(currentUrl) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text("Hubungkan Google Apps Script", fontWeight = FontWeight.Bold)
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Masukkan URL Web App Google Apps Script (/exec) dari Google Spreadsheet DB_Halo_Client_Nusa Anda:",
          style = MaterialTheme.typography.bodySmall,
        )
        OutlinedTextField(
          value = urlInput,
          onValueChange = { urlInput = it },
          label = { Text("URL Web App Apps Script") },
          placeholder = { Text("https://script.google.com/macros/s/.../exec") },
          singleLine = false,
          maxLines = 3,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("gas_url_dialog_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSaveAndTest(urlInput)
          onDismiss()
        },
        modifier = Modifier.testTag("gas_url_dialog_save"),
      ) {
        Text("Simpan & Tes")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Tutup")
      }
    },
  )
}
