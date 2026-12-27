package com.example.ui.maintenance

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CatalogReferenceData
import com.example.data.model.MaintenanceRecord
import com.example.ui.components.SearchableSelectorField
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaintenanceCardScreen(
  uiState: MainUiState,
  onSaveCard: (
    recordId: String,
    unitLabel: String,
    brand: String,
    capacityPkBtu: String,
    serviceType: String,
    lastServiceDate: String,
    nextScheduleDate: String,
    technician: String,
    notes: String,
    status: String,
  ) -> Unit,
  onDeleteCard: (String) -> Unit,
  onRefresh: () -> Unit = {},
  onBack: (() -> Unit)? = null,
) {
  if (onBack != null) {
    BackHandler(onBack = onBack)
  }

  var editingRecord by remember { mutableStateOf<MaintenanceRecord?>(null) }
  var showFormDialog by remember { mutableStateOf(false) }

  val contentBlock: @Composable (PaddingValues) -> Unit = { extraPadding ->
    PullToRefreshBox(
      isRefreshing = uiState.isRefreshingAll,
      onRefresh = onRefresh,
      indicator = {},
      modifier = Modifier
        .fillMaxSize()
        .padding(extraPadding),
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            if (onBack == null) {
              Text(
                text = "Riwayat & Jadwal Maintenance",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
              )
            }
            Text(
              text = "Catatan riwayat perawatan & jadwal berkala unit AC",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (uiState.isAdmin) {
            Button(
              onClick = {
                editingRecord = null
                showFormDialog = true
              },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.testTag("add_maintenance_card_button"),
            ) {
              Icon(Icons.Filled.Add, contentDescription = "Tambah Kartu", modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Tambah")
            }
          }
        }
      }

    if (uiState.maintenanceCards.isEmpty()) {
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Badge,
              contentDescription = "Kartu Maintenance Kosong",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(40.dp),
            )
            Text(
              text = "Belum ada kartu maintenance AC.",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = if (uiState.isAdmin) {
                "Tambahkan unit AC client agar jadwal maintenance tercatat."
              } else {
                "Catatan kartu maintenance Anda akan otomatis muncul setelah teknisi/admin memperbarui data."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (uiState.isAdmin) {
              OutlinedButton(
                onClick = {
                  editingRecord = null
                  showFormDialog = true
                },
              ) {
                Text("Catat Unit AC Pertama")
              }
            }
          }
        }
      }
    } else {
      items(uiState.maintenanceCards, key = { it.recordId }) { record ->
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = record.unitLabel.ifBlank { "Unit AC" },
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "${record.brand} • ${record.capacityPkBtu}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                  fontWeight = FontWeight.SemiBold,
                )
              }
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
              ) {
                Text(
                  text = record.status.ifBlank { "TERJADWAL" },
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Filled.History, contentDescription = "Servis Terakhir", modifier = Modifier.size(16.dp))
                Text(
                  text = "Terakhir: ${record.lastServiceDate.ifBlank { "-" }}",
                  style = MaterialTheme.typography.bodySmall,
                )
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Filled.Event, contentDescription = "Jadwal Berikutnya", modifier = Modifier.size(16.dp))
                Text(
                  text = "Berikutnya: ${record.nextScheduleDate.ifBlank { "-" }}",
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }

            if (record.serviceType.isNotBlank() || record.technician.isNotBlank()) {
              Text(
                text = "Layanan: ${record.serviceType} • Teknisi: ${record.technician.ifBlank { "-" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (record.notes.isNotBlank()) {
              Text(
                text = "Catatan: ${record.notes}",
                style = MaterialTheme.typography.bodySmall,
              )
            }

            if (uiState.isAdmin) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
              ) {
                IconButton(
                  onClick = {
                    editingRecord = record
                    showFormDialog = true
                  },
                  modifier = Modifier.testTag("edit_maintenance_${record.recordId}"),
                ) {
                  Icon(Icons.Filled.Edit, contentDescription = "Edit Kartu Maintenance")
                }
                IconButton(
                  onClick = { onDeleteCard(record.recordId) },
                  modifier = Modifier.testTag("delete_maintenance_${record.recordId}"),
                ) {
                  Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Hapus Kartu Maintenance",
                    tint = MaterialTheme.colorScheme.error,
                  )
                }
              }
            }
          }
        }
      }
    }
      }
    }
  }

  if (onBack != null) {
    Scaffold(
      topBar = {
        TopAppBar(
          title = {
            Text(
              text = "Riwayat & Jadwal Maintenance",
              fontWeight = FontWeight.Bold,
            )
          },
          navigationIcon = {
            IconButton(
              onClick = onBack,
              modifier = Modifier.testTag("maintenance_history_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Kembali",
              )
            }
          },
        )
      },
    ) { innerPadding ->
      contentBlock(innerPadding)
    }
  } else {
    contentBlock(PaddingValues(0.dp))
  }

  if (showFormDialog) {
    MaintenanceFormDialog(
      initial = editingRecord,
      onDismiss = { showFormDialog = false },
      onSave = { unitLabel, brand, capacity, serviceType, lastDate, nextDate, technician, notes, status ->
        showFormDialog = false
        onSaveCard(
          editingRecord?.recordId.orEmpty(),
          unitLabel,
          brand,
          capacity,
          serviceType,
          lastDate,
          nextDate,
          technician,
          notes,
          status,
        )
      },
    )
  }
}

@Composable
private fun MaintenanceFormDialog(
  initial: MaintenanceRecord?,
  onDismiss: () -> Unit,
  onSave: (String, String, String, String, String, String, String, String, String) -> Unit,
) {
  var unitLabel by remember(initial) { mutableStateOf(initial?.unitLabel.orEmpty()) }
  var brand by remember(initial) { mutableStateOf(initial?.brand.orEmpty()) }
  var capacity by remember(initial) { mutableStateOf(initial?.capacityPkBtu.orEmpty()) }
  var serviceType by remember(initial) { mutableStateOf(initial?.serviceType ?: "Cuci AC Premium") }
  var lastDate by remember(initial) { mutableStateOf(initial?.lastServiceDate.orEmpty()) }
  var nextDate by remember(initial) { mutableStateOf(initial?.nextScheduleDate.orEmpty()) }
  var technician by remember(initial) { mutableStateOf(initial?.technician ?: "Tim Teknis Nusa") }
  var notes by remember(initial) { mutableStateOf(initial?.notes.orEmpty()) }
  var status by remember(initial) { mutableStateOf(initial?.status ?: "TERJADWAL") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (initial == null) "Tambah Kartu Maintenance" else "Perbarui Kartu Maintenance",
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        item {
          OutlinedTextField(
            value = unitLabel,
            onValueChange = { unitLabel = it },
            label = { Text("Nama / Lokasi Unit (cth: Kamar Utama)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        item {
          SearchableSelectorField(
            label = "Merek AC",
            selectedValue = brand,
            options = CatalogReferenceData.worldAcBrands,
            testTag = "maintenance_brand_selector",
            onSelect = { brand = it },
          )
        }
        item {
          SearchableSelectorField(
            label = "Kapasitas AC (PK & BTU)",
            selectedValue = capacity,
            options = CatalogReferenceData.worldAcCapacities,
            testTag = "maintenance_capacity_selector",
            onSelect = { capacity = it },
          )
        }
        item {
          OutlinedTextField(
            value = serviceType,
            onValueChange = { serviceType = it },
            label = { Text("Jenis Pekerjaan") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        item {
          OutlinedTextField(
            value = lastDate,
            onValueChange = { lastDate = it },
            label = { Text("Tanggal Servis Terakhir (YYYY-MM-DD)") },
            placeholder = { Text("2026-12-01") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        item {
          OutlinedTextField(
            value = nextDate,
            onValueChange = { nextDate = it },
            label = { Text("Jadwal Akan Datang (YYYY-MM-DD)") },
            placeholder = { Text("2027-03-01") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        item {
          OutlinedTextField(
            value = technician,
            onValueChange = { technician = it },
            label = { Text("Teknisi") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        item {
          OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Catatan Kondisi AC") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        item {
          OutlinedTextField(
            value = status,
            onValueChange = { status = it },
            label = { Text("Status (TERJADWAL / SELESAI)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(unitLabel, brand, capacity, serviceType, lastDate, nextDate, technician, notes, status)
        },
        enabled = unitLabel.isNotBlank() && brand.isNotBlank(),
      ) {
        Text("Simpan")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Batal") }
    },
  )
}
