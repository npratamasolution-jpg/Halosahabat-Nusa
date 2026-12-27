package com.example.ui.cart

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.ShoppingCartCheckout
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.OrderSummaryItem
import com.example.ui.components.IndonesiaPhoneTextField
import com.example.ui.components.RealtimeLocationSection
import com.example.ui.viewmodel.MainUiState
import com.example.util.CurrencyFormatter
import com.example.util.DateTimeFormatterHelper
import com.example.util.PhoneNumberHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartScreen(
  uiState: MainUiState,
  onBack: () -> Unit,
  onUpdateQty: (String, Int) -> Unit,
  onRemoveItem: (String) -> Unit,
  onCheckout: (String, String, String, Double, Double) -> Unit,
) {
  BackHandler(onBack = onBack)

  var selectedTab by remember { mutableIntStateOf(0) } // 0 = Aktif, 1 = Riwayat Selesai
  var clientName by remember { mutableStateOf(uiState.settings.user.username) }
  var whatsapp by remember { mutableStateOf(PhoneNumberHelper.stripToLocalDigits(uiState.settings.user.whatsapp)) }
  var fullAddress by remember { mutableStateOf(uiState.settings.user.defaultAddress) }
  var latitude by remember { mutableDoubleStateOf(0.0) }
  var longitude by remember { mutableDoubleStateOf(0.0) }
  var localError by remember { mutableStateOf<String?>(null) }

  val activeOrders = remember(uiState.myOrders) {
    uiState.myOrders.filterNot { it.status.equals("SELESAI", ignoreCase = true) }
  }
  val completedOrders = remember(uiState.myOrders) {
    uiState.myOrders.filter { it.status.equals("SELESAI", ignoreCase = true) }
  }
  val activeTabCount = uiState.totalCartUnitsCount + activeOrders.size

  val totalEstimate = remember(uiState.cartItems) {
    uiState.cartItems.sumOf { it.unit.priceBalikpapanIdr * it.quantity }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Keranjang Saya", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("cart_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      TabRow(
        selectedTabIndex = selectedTab,
        containerColor = MaterialTheme.colorScheme.surface,
      ) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          icon = {
            Icon(
              imageVector = Icons.Filled.ShoppingCart,
              contentDescription = "Keranjang dan Order Aktif",
              modifier = Modifier.size(18.dp),
            )
          },
          text = {
            Text(
              text = if (activeTabCount > 0) "Order Aktif ($activeTabCount)" else "Order Aktif",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal,
            )
          },
          modifier = Modifier.testTag("cart_tab_active"),
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          icon = {
            Icon(
              imageVector = Icons.Filled.History,
              contentDescription = "Riwayat Order Selesai",
              modifier = Modifier.size(18.dp),
            )
          },
          text = {
            Text(
              text = if (completedOrders.isNotEmpty()) "Riwayat Selesai (${completedOrders.size})" else "Riwayat Selesai",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal,
            )
          },
          modifier = Modifier.testTag("cart_tab_completed"),
        )
      }

      if (selectedTab == 0) {
        if (uiState.cartItems.isEmpty() && activeOrders.isEmpty()) {
          CartEmptyState(
            icon = Icons.Filled.ShoppingCartCheckout,
            title = "Keranjang & order aktif kosong",
            subtitle = "Semua pesanan jasa AC maupun unit AC baru yang sedang berjalan akan tampil di sini.",
          )
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (uiState.cartItems.isNotEmpty()) {
              item {
                Text(
                  text = "Unit AC Siap Checkout (${uiState.totalCartUnitsCount} Unit)",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
              }

              items(uiState.cartItems, key = { "cart_${it.unit.unitId}" }) { item ->
                Card(
                  shape = RoundedCornerShape(18.dp),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = "${item.unit.brand} ${item.unit.modelName}",
                          style = MaterialTheme.typography.titleSmall,
                          fontWeight = FontWeight.Bold,
                        )
                        Text(
                          text = "${item.unit.scale} • ${item.unit.pk} (${item.unit.btu})",
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                      IconButton(
                        onClick = { onRemoveItem(item.unit.unitId) },
                        modifier = Modifier.testTag("cart_remove_${item.unit.unitId}"),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.DeleteOutline,
                          contentDescription = "Hapus dari keranjang",
                          tint = MaterialTheme.colorScheme.error,
                        )
                      }
                    }

                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = CurrencyFormatter.formatIdr(item.unit.priceBalikpapanIdr * item.quantity),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                      )
                      Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                          onClick = { onUpdateQty(item.unit.unitId, -1) },
                          modifier = Modifier.testTag("cart_minus_${item.unit.unitId}"),
                        ) {
                          Icon(Icons.Filled.Remove, contentDescription = "Kurangi jumlah")
                        }
                        Text(
                          text = item.quantity.toString(),
                          style = MaterialTheme.typography.titleSmall,
                          fontWeight = FontWeight.Bold,
                        )
                        IconButton(
                          onClick = { onUpdateQty(item.unit.unitId, 1) },
                          modifier = Modifier.testTag("cart_plus_${item.unit.unitId}"),
                        ) {
                          Icon(Icons.Filled.Add, contentDescription = "Tambah jumlah")
                        }
                      }
                    }
                  }
                }
              }

              item {
                Surface(
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                  shape = RoundedCornerShape(16.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text("Total Estimasi (${uiState.totalCartUnitsCount} Unit)", fontWeight = FontWeight.SemiBold)
                    Text(
                      text = CurrencyFormatter.formatIdr(totalEstimate),
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
              }

              item {
                OutlinedTextField(
                  value = clientName,
                  onValueChange = { clientName = it },
                  label = { Text("Nama Client") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
              }

              item {
                IndonesiaPhoneTextField(
                  valueDigits = whatsapp,
                  onDigitsChange = { whatsapp = it },
                  label = "No WhatsApp",
                  testTag = "cart_whatsapp_input",
                )
              }

              item {
                RealtimeLocationSection(
                  address = fullAddress,
                  onAddressChange = { fullAddress = it },
                  latitude = latitude,
                  longitude = longitude,
                  onLocationPicked = { lat, lng, addr ->
                    latitude = lat
                    longitude = lng
                    if (addr.isNotBlank()) fullAddress = addr
                  },
                )
              }

              if (!localError.isNullOrBlank()) {
                item {
                  Text(text = localError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
              }

              item {
                Button(
                  onClick = {
                    if (clientName.isBlank() || whatsapp.isBlank() || fullAddress.isBlank()) {
                      localError = "Mohon lengkapi nama client, no WhatsApp, dan alamat lengkap."
                    } else {
                      localError = null
                      onCheckout(clientName, whatsapp, fullAddress, latitude, longitude)
                    }
                  },
                  enabled = !uiState.isLoading,
                  shape = RoundedCornerShape(16.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("cart_checkout_button"),
                ) {
                  if (uiState.isLoading) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(20.dp),
                      strokeWidth = 2.dp,
                      color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                  }
                  Text("Checkout Semua Unit AC", fontWeight = FontWeight.Bold)
                }
              }
            }

            if (activeOrders.isNotEmpty()) {
              item {
                Spacer(modifier = Modifier.height(if (uiState.cartItems.isNotEmpty()) 6.dp else 0.dp))
                Text(
                  text = "Daftar Order Aktif (${activeOrders.size})",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.testTag("cart_orders_section_title"),
                )
              }

              items(activeOrders, key = { "active_${it.orderType}_${it.orderId}" }) { order ->
                CartOrderSummaryCard(order = order)
              }
            }
          }
        }
      } else {
        if (completedOrders.isEmpty()) {
          CartEmptyState(
            icon = Icons.Filled.CheckCircle,
            title = "Belum ada riwayat order selesai",
            subtitle = "Order yang statusnya sudah diubah menjadi SELESAI oleh Admin akan otomatis berpindah ke sini.",
          )
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            item {
              Text(
                text = "Riwayat Order Selesai (${completedOrders.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("cart_completed_section_title"),
              )
            }
            items(completedOrders, key = { "done_${it.orderType}_${it.orderId}" }) { order ->
              CartOrderSummaryCard(order = order)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CartEmptyState(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = title,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(56.dp),
    )
    Spacer(modifier = Modifier.height(12.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun CartOrderSummaryCard(order: OrderSummaryItem) {
  val (typeLabel, typeIcon) = when (order.orderType.uppercase()) {
    "CLEANING" -> "Jasa Cleaning AC" to Icons.Filled.CleaningServices
    "SERVICE" -> "Jasa Servis AC" to Icons.Filled.Build
    "BONGKAR_PASANG" -> "Bongkar Pasang AC" to Icons.Filled.Construction
    else -> "Order Unit AC Baru" to Icons.Filled.LocalShipping
  }

  val statusUpper = order.status.uppercase()
  val (statusBg, statusFg) = when {
    statusUpper.contains("SELESAI") -> Color(0xFFDCFCE7) to Color(0xFF166534)
    statusUpper.contains("PROSES") -> Color(0xFFDBEAFE) to Color(0xFF1E40AF)
    else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
  }

  Card(
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("cart_order_card_${order.orderId}"),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = typeIcon,
            contentDescription = typeLabel,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = typeLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Surface(
          color = statusBg,
          contentColor = statusFg,
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = order.status.ifBlank { "MENUNGGU" },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }

      Text(
        text = "${order.orderId} • ${order.clientName}",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = order.detailSummary,
        style = MaterialTheme.typography.bodySmall,
      )
      val formattedWa = PhoneNumberHelper.formatWithPlus62(order.whatsapp)
        .ifBlank { order.whatsapp }
      Text(
        text = "WA: $formattedWa • ${order.fullAddress}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (order.createdAt.isNotBlank()) {
        Text(
          text = DateTimeFormatterHelper.formatLocalDateTime(order.createdAt),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
