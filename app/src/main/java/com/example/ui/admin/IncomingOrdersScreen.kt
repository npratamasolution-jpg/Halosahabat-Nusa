package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.OrderSummaryItem
import com.example.ui.components.GoogleMapTileView
import com.example.ui.viewmodel.MainUiState
import com.example.util.DateTimeFormatterHelper
import com.example.util.MaintenanceScheduleHelper
import com.example.util.MapsHelper
import com.example.util.PhoneNumberHelper
import com.example.util.WhatsAppHelper
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncomingOrdersScreen(
  uiState: MainUiState,
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  onUpdateOrderStatus: (String, String, String) -> Unit,
  onDeleteOrder: (String, String) -> Unit,
) {
  BackHandler(onBack = onBack)

  var selectedTab by remember { mutableIntStateOf(0) } // 0 = Masuk, 1 = Diproses, 2 = Selesai

  val waitingOrders = remember(uiState.adminOrders) {
    uiState.adminOrders.filter { order ->
      val st = order.status.trim().uppercase()
      !st.contains("SELESAI") && !st.contains("PROSES")
    }
  }
  val processingOrders = remember(uiState.adminOrders) {
    uiState.adminOrders.filter { order ->
      val st = order.status.trim().uppercase()
      st.contains("PROSES") && !st.contains("SELESAI")
    }
  }
  val completedOrders = remember(uiState.adminOrders) {
    uiState.adminOrders.filter { order ->
      order.status.trim().uppercase().contains("SELESAI")
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = when (selectedTab) {
              0 -> "Order Masuk (${waitingOrders.size})"
              1 -> "Order Diproses (${processingOrders.size})"
              else -> "Order Selesai (${completedOrders.size})"
            },
            fontWeight = FontWeight.Bold,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("admin_orders_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Kembali",
            )
          }
        },
        actions = {
          IconButton(
            onClick = onRefresh,
            modifier = Modifier.testTag("admin_orders_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = "Segarkan Order Masuk",
            )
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
              imageVector = Icons.Filled.Inbox,
              contentDescription = "Order Masuk",
              modifier = Modifier.size(18.dp),
            )
          },
          text = {
            Text(
              text = if (waitingOrders.isNotEmpty()) {
                "Order Masuk\n(${waitingOrders.size})"
              } else {
                "Order Masuk"
              },
              style = MaterialTheme.typography.labelSmall,
              textAlign = TextAlign.Center,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal,
            )
          },
          modifier = Modifier.testTag("admin_orders_tab_active"),
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          icon = {
            Icon(
              imageVector = Icons.Filled.Sync,
              contentDescription = "Order Diproses",
              modifier = Modifier.size(18.dp),
            )
          },
          text = {
            Text(
              text = if (processingOrders.isNotEmpty()) {
                "Order Diproses\n(${processingOrders.size})"
              } else {
                "Order Diproses"
              },
              style = MaterialTheme.typography.labelSmall,
              textAlign = TextAlign.Center,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal,
            )
          },
          modifier = Modifier.testTag("admin_orders_tab_processing"),
        )
        Tab(
          selected = selectedTab == 2,
          onClick = { selectedTab = 2 },
          icon = {
            Icon(
              imageVector = Icons.Filled.CheckCircle,
              contentDescription = "Order Selesai",
              modifier = Modifier.size(18.dp),
            )
          },
          text = {
            Text(
              text = if (completedOrders.isNotEmpty()) {
                "Order Selesai\n(${completedOrders.size})"
              } else {
                "Order Selesai"
              },
              style = MaterialTheme.typography.labelSmall,
              textAlign = TextAlign.Center,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Normal,
            )
          },
          modifier = Modifier.testTag("admin_orders_tab_completed"),
        )
      }

      val displayedOrders = when (selectedTab) {
        0 -> waitingOrders
        1 -> processingOrders
        else -> completedOrders
      }
      PullToRefreshBox(
        isRefreshing = uiState.isRefreshingAll,
        onRefresh = onRefresh,
        indicator = {},
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
      ) {
        if (displayedOrders.isEmpty()) {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 32.dp),
          ) {
            item {
              AdminOrdersEmptyState(
                icon = when (selectedTab) {
                  0 -> Icons.Filled.Inbox
                  1 -> Icons.Filled.Sync
                  else -> Icons.Filled.CheckCircle
                },
                title = when (selectedTab) {
                  0 -> "Belum ada order masuk"
                  1 -> "Belum ada order diproses"
                  else -> "Belum ada order selesai"
                },
                subtitle = when (selectedTab) {
                  0 -> "Semua pesanan baru dari client yang menunggu konfirmasi akan tampil di sini."
                  1 -> "Order yang statusnya diubah menjadi DIPROSES akan otomatis berpindah ke sini."
                  else -> "Riwayat order yang statusnya sudah diubah menjadi SELESAI akan otomatis berpindah ke sini."
                },
              )
            }
          }
        } else {
          val sectionPrefix = when (selectedTab) {
            0 -> "waiting"
            1 -> "processing"
            else -> "done"
          }
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item {
            Text(
              text = when (selectedTab) {
                0 -> "Daftar Order Masuk (${waitingOrders.size})"
                1 -> "Daftar Order Diproses (${processingOrders.size})"
                else -> "Riwayat Order Selesai (${completedOrders.size})"
              },
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.testTag(
                when (selectedTab) {
                  0 -> "admin_orders_active_section_title"
                  1 -> "admin_orders_processing_section_title"
                  else -> "admin_orders_completed_section_title"
                },
              ),
            )
          }
          items(
            items = displayedOrders,
            key = { "${sectionPrefix}_${it.orderType}_${it.orderId}" },
          ) { order ->
            IncomingOrderCard(
              order = order,
              isLoading = uiState.isLoading,
              onStatusChange = { newStatus ->
                onUpdateOrderStatus(order.orderType, order.orderId, newStatus)
              },
              onDelete = {
                onDeleteOrder(order.orderType, order.orderId)
              },
            )
          }
        }
        }
      }
    }
  }
}

@Composable
private fun AdminOrdersEmptyState(
  icon: ImageVector,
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
private fun IncomingOrderCard(
  order: OrderSummaryItem,
  isLoading: Boolean,
  onStatusChange: (String) -> Unit,
  onDelete: () -> Unit,
) {
  val context = LocalContext.current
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
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("admin_order_card_${order.orderId}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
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
      if (formattedWa.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color(0xFFDCFCE7).copy(alpha = 0.7f),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable {
              WhatsAppHelper.openChatWithNumber(
                context = context,
                rawPhone = formattedWa,
              )
            }
            .testTag("admin_order_wa_link_${order.orderId}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(
              modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(Color(0xFF25D366)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                painter = painterResource(id = R.drawable.ic_whatsapp),
                contentDescription = "Buka WhatsApp Client",
                tint = Color.White,
                modifier = Modifier.size(13.dp),
              )
            }
            Text(
              text = "WA: $formattedWa",
              style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                textDecoration = TextDecoration.Underline,
              ),
              color = Color(0xFF15803D),
            )
          }
        }
      }
      if (order.fullAddress.isNotBlank()) {
        Text(
          text = order.fullAddress,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (order.latitude != 0.0 || order.longitude != 0.0) {
        val coordLabel = String.format(Locale.US, "%.6f, %.6f", order.latitude, order.longitude)
        val openOrderMap: () -> Unit = {
          MapsHelper.openCoordinates(
            context = context,
            latitude = order.latitude,
            longitude = order.longitude,
            label = "${order.clientName} (${order.orderId})",
          )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clickable(onClick = openOrderMap)
              .testTag("admin_order_gps_link_${order.orderId}"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.LocationOn,
                contentDescription = "Buka Lokasi di Google Maps",
                tint = Color(0xFFEA4335),
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "GPS: $coordLabel",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.SemiBold,
                  textDecoration = TextDecoration.Underline,
                ),
                color = MaterialTheme.colorScheme.primary,
              )
              Icon(
                imageVector = Icons.Filled.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp),
              )
            }
          }

          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(150.dp)
              .clip(RoundedCornerShape(12.dp))
              .clickable(onClick = openOrderMap)
              .testTag("admin_order_map_preview_${order.orderId}"),
          ) {
            GoogleMapTileView(
              latitude = order.latitude,
              longitude = order.longitude,
              initialZoom = 16,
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
                text = "Buka di Maps",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1A73E8),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }
      }
      if (order.createdAt.isNotBlank()) {
        Text(
          text = DateTimeFormatterHelper.formatLocalDateTime(order.createdAt),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      val derivedMaintenance = if (order.orderType.equals("CLEANING", ignoreCase = true) && statusUpper == "SELESAI") {
        MaintenanceScheduleHelper.deriveForOrder(order)
      } else {
        null
      }
      if (derivedMaintenance != null) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_order_maintenance_schedule_${order.orderId}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.EventAvailable,
              contentDescription = "Jadwal Maintenance Berikutnya",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "Terakhir: ${derivedMaintenance.lastServiceDate} • Berikutnya (+3 bln): ${derivedMaintenance.nextScheduleDate}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }

      val isCompleted = statusUpper.contains("SELESAI")
      if (isCompleted) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color(0xFFDCFCE7).copy(alpha = 0.65f),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_order_locked_${order.orderId}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = "Status order terkunci",
              tint = Color(0xFF166534),
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "Order telah selesai • status terkunci & tidak dapat diubah atau dihapus.",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = Color(0xFF166534),
            )
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          listOf("MENUNGGU", "DIPROSES", "SELESAI").forEach { statusOption ->
            val isCurrent = statusUpper == statusOption
            if (isCurrent) {
              Button(
                onClick = {},
                enabled = false,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                colors = ButtonDefaults.buttonColors(
                  disabledContainerColor = statusBg,
                  disabledContentColor = statusFg,
                ),
                modifier = Modifier
                  .weight(1f)
                  .testTag("admin_status_${order.orderId}_${statusOption.lowercase()}"),
              ) {
                Text(
                  text = statusOption,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                )
              }
            } else {
              OutlinedButton(
                onClick = { onStatusChange(statusOption) },
                enabled = !isLoading,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier
                  .weight(1f)
                  .testTag("admin_status_${order.orderId}_${statusOption.lowercase()}"),
              ) {
                Text(
                  text = statusOption,
                  style = MaterialTheme.typography.labelSmall,
                  maxLines = 1,
                )
              }
            }
          }
          IconButton(
            onClick = onDelete,
            enabled = !isLoading,
            modifier = Modifier.testTag("admin_delete_order_${order.orderId}"),
          ) {
            Icon(
              imageVector = Icons.Filled.Delete,
              contentDescription = "Hapus Order",
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }
  }
}
