package com.example.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.ThemeAppearanceMode
import com.example.ui.viewmodel.MainUiState
import com.example.util.NotificationHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  uiState: MainUiState,
  onBack: () -> Unit,
  onSaveGasUrl: (String) -> Unit,
  onSelectTheme: (AppThemeStyle, ThemeAppearanceMode) -> Unit,
  onSavePollingAndNotifications: (Int, Boolean) -> Unit,
) {
  BackHandler(onBack = onBack)

  var gasUrl by remember(uiState.settings.gasWebAppUrl) {
    mutableStateOf(uiState.settings.gasWebAppUrl)
  }
  var pollingSec by remember(uiState.settings.pollingIntervalSec) {
    mutableFloatStateOf(uiState.settings.pollingIntervalSec.toFloat())
  }
  var notificationsEnabled by remember(uiState.settings.notificationsEnabled) {
    mutableStateOf(uiState.settings.notificationsEnabled)
  }

  val notifPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    notificationsEnabled = granted
    onSavePollingAndNotifications(pollingSec.toInt(), granted)
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Pengaturan", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("settings_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
          }
        },
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {

    // 1. Pilihan Tema Modern Kekinian
    item {
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Filled.Palette, contentDescription = "Tema Warna", tint = MaterialTheme.colorScheme.primary)
            Text(
              text = "Tema Warna Modern & Tampilan",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ThemeAppearanceMode.entries.forEach { mode ->
              FilterChip(
                selected = uiState.settings.appearanceMode == mode,
                onClick = { onSelectTheme(uiState.settings.themeStyle, mode) },
                label = { Text(mode.label) },
                modifier = Modifier.testTag("appearance_${mode.name.lowercase()}"),
              )
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppThemeStyle.entries.forEach { style ->
              val selected = uiState.settings.themeStyle == style
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(16.dp),
                  )
                  .clickable { onSelectTheme(style, uiState.settings.appearanceMode) }
                  .padding(12.dp)
                  .testTag("theme_style_${style.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                    Box(
                      modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(style.previewPrimary),
                    )
                    Box(
                      modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(style.previewSecondary),
                    )
                  }
                  Column {
                    Text(style.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                      text = style.subtitle,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                if (selected) {
                  Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Tema terpilih",
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }
        }
      }
    }

    // 2. Sinkronisasi & Notifikasi Latar Belakang
    item {
      val context = LocalContext.current
      val hasOsPermission = NotificationHelper.hasNotificationPermission(context)
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Sync,
              contentDescription = "Sinkronisasi Otomatis",
              tint = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "Sinkronisasi & Notifikasi Latar Belakang",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Notifikasi saat aplikasi ditutup",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = if (notificationsEnabled && hasOsPermission) {
                  "Aktif otomatis • Data disinkronkan saat aplikasi dibuka dan berkala di latar belakang."
                } else if (!hasOsPermission) {
                  "Izin notifikasi belum aktif. Nyalakan sakelar untuk mengizinkan notifikasi."
                } else {
                  "Notifikasi latar belakang sedang dinonaktifkan."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
              checked = notificationsEnabled && hasOsPermission,
              onCheckedChange = { checked ->
                if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasNotificationPermission(context)) {
                  notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                  notificationsEnabled = checked
                  onSavePollingAndNotifications(pollingSec.toInt(), checked)
                }
              },
              modifier = Modifier.testTag("background_notifications_switch"),
            )
          }

          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "Interval sinkronisasi saat aplikasi terbuka: ${pollingSec.toInt()} detik",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(
              value = pollingSec,
              onValueChange = { pollingSec = it },
              onValueChangeFinished = {
                onSavePollingAndNotifications(pollingSec.toInt(), notificationsEnabled)
              },
              valueRange = 10f..60f,
              steps = 9,
              modifier = Modifier.testTag("sync_interval_slider"),
            )
          }

          if (uiState.lastSyncLabel.isNotBlank()) {
            Text(
              text = "Sinkronisasi terakhir: ${uiState.lastSyncLabel}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    item {
      Text(
        text = "Halosahabat Nusa v${BuildConfig.VERSION_NAME}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    }
  }
}
