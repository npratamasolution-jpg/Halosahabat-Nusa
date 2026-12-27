package com.example.ui.account

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.OrderSummaryItem
import com.example.ui.components.IndonesiaPhoneTextField
import com.example.ui.components.RealtimeLocationSection
import com.example.ui.viewmodel.MainUiState
import com.example.util.PhoneNumberHelper
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(
  uiState: MainUiState,
  initialTab: String? = null,
  onInitialTabConsumed: () -> Unit = {},
  onPickProfilePhoto: (Uri) -> Unit = {},
  onUpdateProfile: (String, String, Double, Double) -> Unit,
  onUpdateOrderStatus: (String, String, String) -> Unit,
  onDeleteOrder: (String, String) -> Unit,
  onMarkNotifRead: (String) -> Unit,
  onLogout: () -> Unit,
  onRefresh: () -> Unit = {},
) {
  val context = LocalContext.current
  val userId = uiState.settings.user.userId
  var hasEditedForm by remember(userId) { mutableStateOf(false) }
  var whatsappDigits by remember(userId) {
    mutableStateOf(PhoneNumberHelper.stripToLocalDigits(uiState.settings.user.whatsapp))
  }
  var defaultAddress by remember(userId) {
    mutableStateOf(uiState.settings.user.defaultAddress)
  }
  var defaultLat by remember(userId) {
    mutableDoubleStateOf(uiState.settings.user.defaultLatitude)
  }
  var defaultLng by remember(userId) {
    mutableDoubleStateOf(uiState.settings.user.defaultLongitude)
  }

  LaunchedEffect(uiState.settings.user) {
    if (!hasEditedForm) {
      whatsappDigits = PhoneNumberHelper.stripToLocalDigits(uiState.settings.user.whatsapp)
      defaultAddress = uiState.settings.user.defaultAddress
      defaultLat = uiState.settings.user.defaultLatitude
      defaultLng = uiState.settings.user.defaultLongitude
    }
  }
  var localError by remember { mutableStateOf<String?>(null) }
  var showPhotoSourceDialog by remember { mutableStateOf(false) }
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
  var selectedTab by remember { mutableStateOf(if (uiState.isAdmin) "ADMIN_ORDERS" else "MY_ORDERS") }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      onPickProfilePhoto(uri)
    }
  }

  val cameraLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture(),
  ) { success ->
    val captured = pendingCameraUri
    if (success && captured != null) {
      onPickProfilePhoto(captured)
    }
    pendingCameraUri = null
  }

  val launchCamera = {
    runCatching {
      val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
      val file = File(dir, "profile_cam_${System.currentTimeMillis()}.jpg")
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      pendingCameraUri = uri
      cameraLauncher.launch(uri)
    }.onFailure { err ->
      localError = err.message ?: "Tidak dapat membuka kamera."
    }
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      launchCamera()
    } else {
      localError = "Izin kamera diperlukan untuk mengambil foto profil."
    }
  }

  val photoFile = remember(uiState.settings.profilePhotoPath) {
    uiState.settings.profilePhotoPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
  }
  val remotePhotoUrl = uiState.settings.user.photoUrl.takeIf { it.isNotBlank() }
  val photoModel: Any? = photoFile ?: remotePhotoUrl
  val hasProfilePhoto = photoModel != null

  val missingFields = remember(
    hasProfilePhoto,
    uiState.settings.user.whatsapp,
    uiState.settings.user.defaultAddress,
  ) {
    buildList {
      if (!hasProfilePhoto) add("Foto Profil")
      if (!PhoneNumberHelper.isValidIndonesiaNumber(uiState.settings.user.whatsapp)) add("No WhatsApp (+62)")
      if (uiState.settings.user.defaultAddress.isBlank()) add("Alamat Default")
    }
  }

  LaunchedEffect(initialTab) {
    if (!initialTab.isNullOrBlank()) {
      selectedTab = initialTab
      onInitialTabConsumed()
    }
  }

  PullToRefreshBox(
    isRefreshing = uiState.isRefreshingAll,
    onRefresh = onRefresh,
    indicator = {},
    modifier = Modifier.fillMaxSize(),
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
    // Profile Header Card
    item {
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier = Modifier
                .size(72.dp)
                .testTag("profile_photo_picker")
                .clickable { showPhotoSourceDialog = true },
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier = Modifier
                  .size(68.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primaryContainer)
                  .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                if (photoModel != null) {
                  AsyncImage(
                    model = photoModel,
                    contentDescription = "Foto Profil",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                } else {
                  Icon(
                    imageVector = if (uiState.isAdmin) Icons.Filled.AdminPanelSettings else Icons.Filled.Person,
                    contentDescription = "Tambah Foto Profil",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp),
                  )
                }
              }
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = 2.dp,
                modifier = Modifier
                  .size(24.dp)
                  .align(Alignment.BottomEnd),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Filled.AddAPhoto,
                    contentDescription = "Ubah Foto Profil",
                    modifier = Modifier.size(14.dp),
                  )
                }
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = uiState.settings.user.username,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = uiState.settings.user.email,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 4.dp),
              ) {
                Surface(
                  color = MaterialTheme.colorScheme.secondaryContainer,
                  shape = RoundedCornerShape(8.dp),
                ) {
                  Text(
                    text = "Role: ${uiState.settings.user.role}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                  )
                }
                OutlinedButton(
                  onClick = { showPhotoSourceDialog = true },
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  modifier = Modifier.testTag("change_profile_photo_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.AddAPhoto,
                    contentDescription = "Tambahkan Foto Profil",
                    modifier = Modifier.size(14.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = if (!hasProfilePhoto) "Tambah Foto" else "Ganti Foto",
                    style = MaterialTheme.typography.labelSmall,
                  )
                }
              }
            }
          }

          if (missingFields.isNotEmpty()) {
            Surface(
              color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_incomplete_banner"),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.WarningAmber,
                  contentDescription = "Data Akun Belum Lengkap",
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text = "Data belum lengkap: ${missingFields.joinToString(", ")}. Lengkapi agar notifikasi pengingat berhenti.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
            }
          }

          IndonesiaPhoneTextField(
            valueDigits = whatsappDigits,
            onDigitsChange = {
              whatsappDigits = it
              hasEditedForm = true
              localError = null
            },
            label = "No WhatsApp Default",
            testTag = "account_whatsapp_input",
          )
          RealtimeLocationSection(
            address = defaultAddress,
            onAddressChange = {
              defaultAddress = it
              hasEditedForm = true
              localError = null
            },
            latitude = defaultLat,
            longitude = defaultLng,
            onLocationPicked = { lat, lng, addr ->
              defaultLat = lat
              defaultLng = lng
              if (addr.isNotBlank()) defaultAddress = addr
              hasEditedForm = true
              localError = null
            },
            autoLocateOnStart = false,
            addressLabel = "Alamat Default",
            addressPlaceholder = "Tekan GPS Realtime untuk mengisi alamat otomatis dari peta",
            addressTestTag = "account_address_input",
          )

          if (!localError.isNullOrBlank()) {
            Text(
              text = localError.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = {
                if (whatsappDigits.length < 8) {
                  localError = "Masukkan minimal 8 digit nomor WhatsApp setelah +62."
                } else {
                  localError = null
                  onUpdateProfile(
                    PhoneNumberHelper.formatWithPlus62(whatsappDigits),
                    defaultAddress.trim(),
                    defaultLat,
                    defaultLng,
                  )
                }
              },
              enabled = !uiState.isLoading,
              modifier = Modifier
                .weight(1f)
                .testTag("save_profile_button"),
            ) {
              if (uiState.isLoading) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
              } else {
                Icon(Icons.Filled.Save, contentDescription = "Simpan Profil", modifier = Modifier.size(18.dp))
              }
              Spacer(modifier = Modifier.width(6.dp))
              Text("Simpan Profil")
            }
            OutlinedButton(
              onClick = onLogout,
              colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
              modifier = Modifier.testTag("logout_button"),
            ) {
              Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Keluar", modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Keluar")
            }
          }
        }
      }
    }
    }
  }

  if (showPhotoSourceDialog) {
    AlertDialog(
      onDismissRequest = { showPhotoSourceDialog = false },
      title = {
        Text(
          text = "Pilih Foto Profil",
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Tambahkan foto profil langsung dari kamera atau unggah dari galeri.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Button(
            onClick = {
              showPhotoSourceDialog = false
              val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA,
              ) == PackageManager.PERMISSION_GRANTED
              if (granted) {
                launchCamera()
              } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
              }
            },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("photo_source_camera"),
          ) {
            Icon(
              imageVector = Icons.Filled.PhotoCamera,
              contentDescription = "Ambil dari Kamera",
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Ambil dari Kamera")
          }
          OutlinedButton(
            onClick = {
              showPhotoSourceDialog = false
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("photo_source_gallery"),
          ) {
            Icon(
              imageVector = Icons.Filled.PhotoLibrary,
              contentDescription = "Upload dari Galeri",
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Upload dari Galeri")
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = { showPhotoSourceDialog = false }) {
          Text("Batal")
        }
      },
    )
  }
}
