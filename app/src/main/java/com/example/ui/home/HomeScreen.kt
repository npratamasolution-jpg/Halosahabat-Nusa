package com.example.ui.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.CatalogReferenceData
import com.example.data.model.AcCatalogUnit
import com.example.data.model.SlideshowAd
import com.example.ui.viewmodel.MainUiState
import com.example.util.CurrencyFormatter
import com.example.util.ImageUrlHelper
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
  uiState: MainUiState,
  onSearchQueryChange: (String) -> Unit,
  onSelectScale: (String) -> Unit,
  onSyncInternet: () -> Unit,
  onRefreshAll: () -> Unit,
  onOpenCleaningForm: () -> Unit,
  onOpenServiceForm: () -> Unit,
  onOpenBongkarPasangForm: () -> Unit,
  onOrderUnitAc: (AcCatalogUnit) -> Unit,
  onAddToCart: (AcCatalogUnit) -> Unit,
  onOpenNotifications: () -> Unit,
  onOpenMaintenanceCard: () -> Unit,
) {
  val context = LocalContext.current
  val query = uiState.searchQuery.trim()

  val fallbackSlides = remember {
    listOf(
      SlideshowAd(
        adId = "LOCAL-1",
        title = "AC Inverter Hemat Energi Dunia",
        brand = "Daikin • Panasonic • LG",
        subtitle = "Residensial modern dengan efisiensi listrik & udara bersih",
        category = "Residensial",
      ),
      SlideshowAd(
        adId = "LOCAL-2",
        title = "Solusi AC Komersial 360°",
        brand = "Gree • Midea • Carrier",
        subtitle = "Cassette & Standing Floor untuk kantor, ruko & restoran Balikpapan",
        category = "Komersial",
      ),
      SlideshowAd(
        adId = "LOCAL-3",
        title = "Sistem HVAC Industrial & VRF",
        brand = "Mitsubishi Electric • York • Trane",
        subtitle = "Kapasitas tinggi untuk pabrik, hotel & proyek Kalimantan Timur",
        category = "Industrial",
      ),
    )
  }

  val slides = if (uiState.slideshowAds.isNotEmpty()) uiState.slideshowAds else fallbackSlides
  val pagerState = rememberPagerState(pageCount = { slides.size })

  LaunchedEffect(slides.size) {
    while (true) {
      delay(4500L)
      if (slides.isNotEmpty()) {
        val next = (pagerState.currentPage + 1) % slides.size
        pagerState.animateScrollToPage(next)
      }
    }
  }

  val filteredCatalog = remember(uiState.catalogUnits, uiState.selectedCatalogScale, query) {
    uiState.catalogUnits.filter { unit ->
      val scaleMatch = uiState.selectedCatalogScale == "Semua" ||
        unit.scale.equals(uiState.selectedCatalogScale, ignoreCase = true)
      val queryMatch = query.isBlank() ||
        "${unit.brand} ${unit.modelName} ${unit.scale} ${unit.pk} ${unit.specs}"
          .contains(query, ignoreCase = true)
      scaleMatch && queryMatch
    }
  }

  PullToRefreshBox(
    isRefreshing = uiState.isRefreshingAll,
    onRefresh = onRefreshAll,
    indicator = {},
    modifier = Modifier.fillMaxSize(),
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
    // 1. Kolom Pencarian Produk & Jasa
    item {
      OutlinedTextField(
        value = uiState.searchQuery,
        onValueChange = onSearchQueryChange,
        leadingIcon = {
          Icon(Icons.Filled.Search, contentDescription = "Cari Produk AC")
        },
        trailingIcon = {
          if (uiState.searchQuery.isNotEmpty()) {
            IconButton(onClick = { onSearchQueryChange("") }) {
              Icon(Icons.Filled.Close, contentDescription = "Bersihkan pencarian")
            }
          }
        },
        placeholder = { Text("cari disini") },
        shape = RoundedCornerShape(16.dp),
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("home_search_input"),
      )
    }

    // 3. Slideshow Gambar Iklan Produk AC Terupdate
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Produk AC Terupdate",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )

        HorizontalPager(
          state = pagerState,
          modifier = Modifier.fillMaxWidth(),
        ) { page ->
          val ad = slides[page]
          val fallbackDrawable = when {
            ad.category.equals("Komersial", ignoreCase = true) -> R.drawable.img_ac_commercial
            ad.category.equals("Industrial", ignoreCase = true) -> R.drawable.img_ac_industrial
            else -> R.drawable.img_ac_residential
          }

          val adImageUrl = remember(ad.imageUrl) {
            ImageUrlHelper.normalizeImageUrl(ad.imageUrl)
          }
          Card(
            shape = RoundedCornerShape(22.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(190.dp)
              .clickable {
                if (ad.productUrl.startsWith("http")) {
                  runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ad.productUrl)))
                  }
                }
              },
          ) {
            Box(modifier = Modifier.fillMaxSize()) {
              if (adImageUrl.isNotBlank()) {
                AsyncImage(
                  model = ImageRequest.Builder(context)
                    .data(adImageUrl)
                    .crossfade(true)
                    .build(),
                  contentDescription = ad.title,
                  contentScale = ContentScale.Crop,
                  error = painterResource(id = fallbackDrawable),
                  placeholder = painterResource(id = fallbackDrawable),
                  modifier = Modifier.fillMaxSize(),
                )
              } else {
                Image(
                  painter = painterResource(id = fallbackDrawable),
                  contentDescription = ad.title,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              }
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(
                    Brush.verticalGradient(
                      colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.78f),
                      )
                    )
                  )
              )
              Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                  .align(Alignment.TopStart)
                  .padding(12.dp),
              ) {
                Text(
                  text = "${ad.category} • ${ad.brand}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
              Column(
                modifier = Modifier
                  .align(Alignment.BottomStart)
                  .padding(16.dp),
              ) {
                Text(
                  text = ad.title,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = ad.subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = Color.White.copy(alpha = 0.9f),
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        // Page indicator dots
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
        ) {
          repeat(slides.size) { idx ->
            val selected = pagerState.currentPage == idx
            Box(
              modifier = Modifier
                .padding(horizontal = 3.dp)
                .size(width = if (selected) 20.dp else 7.dp, height = 7.dp)
                .clip(CircleShape)
                .background(
                  if (selected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                )
            )
          }
        }
      }
    }

    // 4. Dashboard Riwayat Maintenance Terakhir & Jadwal Maintenance Akan Datang (berdampingan)
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        DashboardMaintenanceCard(
          title = "Maintenance Terakhir",
          icon = Icons.Filled.History,
          containerColor = MaterialTheme.colorScheme.surface,
          dateText = uiState.lastMaintenance?.lastServiceDate?.ifBlank { "-" } ?: "Belum ada",
          detailText = uiState.lastMaintenance?.let {
            "${it.unitLabel} • ${it.brand}"
          } ?: "Muncul setelah order Jasa Cleaning AC selesai",
          modifier = Modifier
            .weight(1f)
            .testTag("dashboard_last_maintenance_card"),
          onClick = onOpenMaintenanceCard,
        )
        DashboardMaintenanceCard(
          title = "Jadwal Akan Datang",
          icon = Icons.Filled.EventAvailable,
          containerColor = MaterialTheme.colorScheme.surface,
          dateText = uiState.nextMaintenance?.nextScheduleDate?.ifBlank { "-" } ?: "Belum terjadwal",
          detailText = uiState.nextMaintenance?.let {
            "${it.unitLabel} • ${it.brand}"
          } ?: "Otomatis +3 bulan dari cleaning terakhir",
          modifier = Modifier
            .weight(1f)
            .testTag("dashboard_next_maintenance_card"),
          onClick = onOpenMaintenanceCard,
        )
      }
    }

    // 5. Menu Order Jasa AC (Cleaning, Servis, Bongkar Pasang)
    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Order Produk Jasa AC",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          ServiceMenuTile(
            title = "Jasa Cleaning AC",
            icon = Icons.Filled.CleaningServices,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .testTag("menu_order_cleaning_ac"),
            onClick = onOpenCleaningForm,
          )
          ServiceMenuTile(
            title = "Jasa Servis AC",
            icon = Icons.Filled.Build,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .testTag("menu_order_service_ac"),
            onClick = onOpenServiceForm,
          )
          ServiceMenuTile(
            title = "Bongkar Pasang AC",
            icon = Icons.Filled.Construction,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .testTag("menu_order_bongkar_pasang_ac"),
            onClick = onOpenBongkarPasangForm,
          )
        }
      }
    }

    // 6. Menu Order Unit AC Baru
    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Order Unit AC Baru",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(CatalogReferenceData.acScales) { scale ->
            FilterChip(
              selected = uiState.selectedCatalogScale == scale,
              onClick = { onSelectScale(scale) },
              label = { Text(scale) },
              modifier = Modifier.testTag("catalog_scale_${scale.lowercase()}"),
            )
          }
        }
      }
    }

    if (filteredCatalog.isEmpty()) {
      item {
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.AcUnit,
              contentDescription = "Katalog Kosong",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(34.dp),
            )
            Text(
              text = if (uiState.settings.gasWebAppUrl.isBlank()) {
                "Hubungkan URL Google Apps Script di Pengaturan lalu tekan Sync untuk memuat katalog AC Balikpapan dari Spreadsheet."
              } else {
                "Belum ada unit AC yang sesuai filter. Tekan 'Sync Internet' atau segarkan data."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = onSyncInternet) {
              Text("Sinkronkan Katalog")
            }
          }
        }
      }
    } else {
      items(filteredCatalog, key = { it.unitId }) { unit ->
        CatalogUnitCard(
          unit = unit,
          isAdmin = uiState.isAdmin,
          onOrderClick = { onOrderUnitAc(unit) },
          onAddToCart = { onAddToCart(unit) },
        )
      }
    }

    // 7. Sorotan Berita & Info Harga AC Aktual dari Internet
    if (uiState.liveInternetNews.isNotEmpty()) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Update Pasar & Teknologi AC dari Internet",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          uiState.liveInternetNews.take(3).forEach { news ->
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  if (news.link.startsWith("http")) {
                    runCatching {
                      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(news.link)))
                    }
                  }
                },
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Public,
                  contentDescription = "Berita Internet AC",
                  tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = news.title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${news.source} • ${news.publishedAt.take(16)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Icon(
                  imageVector = Icons.Filled.OpenInNew,
                  contentDescription = "Buka tautan",
                  modifier = Modifier.size(16.dp),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun DashboardMaintenanceCard(
  title: String,
  icon: ImageVector,
  containerColor: Color,
  dateText: String,
  detailText: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    colors = CardDefaults.cardColors(containerColor = containerColor),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = modifier.clickable(onClick = onClick),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = title,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = dateText,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
      )
      Text(
        text = detailText,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun ServiceMenuTile(
  title: String,
  icon: ImageVector,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = modifier.clickable(onClick = onClick),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(26.dp),
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        minLines = 2,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun CatalogUnitCard(
  unit: AcCatalogUnit,
  isAdmin: Boolean,
  onOrderClick: () -> Unit,
  onAddToCart: () -> Unit,
) {
  val context = LocalContext.current
  val unitImageUrl = remember(unit.imageUrl) {
    ImageUrlHelper.normalizeImageUrl(unit.imageUrl)
  }
  val fallbackRes = when {
    unit.scale.equals("Komersial", ignoreCase = true) -> R.drawable.img_ac_commercial
    unit.scale.equals("Industrial", ignoreCase = true) -> R.drawable.img_ac_industrial
    else -> R.drawable.img_ac_residential
  }

  Card(
    shape = RoundedCornerShape(20.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (unitImageUrl.isNotBlank()) {
          AsyncImage(
            model = ImageRequest.Builder(context)
              .data(unitImageUrl)
              .crossfade(true)
              .build(),
            contentDescription = "${unit.brand} ${unit.modelName}",
            contentScale = ContentScale.Crop,
            error = painterResource(id = fallbackRes),
            placeholder = painterResource(id = fallbackRes),
            modifier = Modifier
              .size(86.dp)
              .clip(RoundedCornerShape(14.dp)),
          )
        } else {
          Image(
            painter = painterResource(id = fallbackRes),
            contentDescription = "${unit.brand} ${unit.modelName}",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(86.dp)
              .clip(RoundedCornerShape(14.dp)),
          )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(8.dp),
            ) {
              Text(
                text = unit.scale,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
            if (unit.pk.isNotBlank()) {
              Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
              ) {
                Text(
                  text = "${unit.pk} • ${unit.btu}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
            }
          }

          Text(
            text = "${unit.brand} ${unit.modelName}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "${unit.inverterType} • ${unit.specs}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = CurrencyFormatter.formatIdr(unit.priceBalikpapanIdr),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "${unit.priceSource.ifBlank { "Harga Balikpapan" }} • ${unit.stockStatus}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          if (!isAdmin) {
            IconButton(
              onClick = onAddToCart,
              modifier = Modifier.testTag("add_cart_${unit.unitId}"),
            ) {
              Icon(
                imageVector = Icons.Filled.AddShoppingCart,
                contentDescription = "Tambah ke Keranjang Saya",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Button(
            onClick = onOrderClick,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .defaultMinSize(minWidth = 1.dp, minHeight = 32.dp)
              .height(32.dp)
              .testTag("order_unit_${unit.unitId}"),
          ) {
            Icon(
              imageVector = Icons.Filled.ShoppingCart,
              contentDescription = null,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "Order Unit",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    }
  }
}
