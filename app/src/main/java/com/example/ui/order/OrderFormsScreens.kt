package com.example.ui.order

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Image
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.R
import com.example.data.CatalogReferenceData
import com.example.data.model.AcCatalogUnit
import com.example.data.model.MaterialItemInput
import com.example.data.preferences.AppSettingsState
import com.example.ui.components.IndonesiaPhoneTextField
import com.example.ui.components.RealtimeLocationSection
import com.example.ui.components.SearchableSelectorField
import com.example.util.CurrencyFormatter
import com.example.util.ImageUrlHelper
import com.example.util.PhoneNumberHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleaningOrderScreen(
  settings: AppSettingsState,
  isLoading: Boolean,
  onBack: () -> Unit,
  onSubmit: (
    clientName: String,
    whatsapp: String,
    fullAddress: String,
    latitude: Double,
    longitude: Double,
    acBrand: String,
    acCapacity: String,
    acType: String,
    cleaningType: String,
  ) -> Unit,
) {
  BackHandler(onBack = onBack)

  var clientName by remember { mutableStateOf(settings.user.username) }
  var whatsapp by remember { mutableStateOf(PhoneNumberHelper.stripToLocalDigits(settings.user.whatsapp)) }
  var fullAddress by remember { mutableStateOf("") }
  var latitude by remember { mutableDoubleStateOf(0.0) }
  var longitude by remember { mutableDoubleStateOf(0.0) }
  var acBrand by remember { mutableStateOf("") }
  var acCapacity by remember { mutableStateOf("") }
  var acType by remember { mutableStateOf(CatalogReferenceData.acInverterTypes.first()) }
  var cleaningType by remember { mutableStateOf(CatalogReferenceData.cleaningServiceTypes.first()) }
  var localError by remember { mutableStateOf<String?>(null) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Order Jasa Cleaning AC", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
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
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        ClientIdentitySection(
          clientName = clientName,
          onClientNameChange = { clientName = it },
          whatsapp = whatsapp,
          onWhatsappChange = { whatsapp = it },
          fullAddress = fullAddress,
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

      item {
        SearchableSelectorField(
          label = "Merek AC",
          selectedValue = acBrand,
          options = CatalogReferenceData.worldAcBrands,
          placeholder = "Pilih merek AC...",
          testTag = "cleaning_brand_selector",
          onSelect = { acBrand = it },
        )
      }

      item {
        SearchableSelectorField(
          label = "Kapasitas AC (PK & BTU)",
          selectedValue = acCapacity,
          options = CatalogReferenceData.worldAcCapacities,
          placeholder = "Pilih kapasitas PK & BTU...",
          testTag = "cleaning_capacity_selector",
          onSelect = { acCapacity = it },
        )
      }

      item {
        AcInverterTypeSection(
          selectedType = acType,
          testTagPrefix = "cleaning_ac_type",
          onSelect = { acType = it },
        )
      }

      item {
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Pilihan Layanan Cuci AC",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            CatalogReferenceData.cleaningServiceTypes.forEach { option ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
              ) {
                RadioButton(
                  selected = cleaningType == option,
                  onClick = { cleaningType = option },
                  modifier = Modifier.testTag("cleaning_type_${option.lowercase().replace(" ", "_")}"),
                )
                Text(
                  text = option,
                  style = MaterialTheme.typography.bodyLarge,
                  modifier = Modifier.padding(start = 4.dp),
                )
              }
            }
          }
        }
      }

      if (!localError.isNullOrBlank()) {
        item {
          Text(
            text = localError.orEmpty(),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }

      item {
        SaveOrderButton(
          isLoading = isLoading,
          testTag = "save_cleaning_order_button",
          onClick = {
            if (clientName.isBlank() || whatsapp.isBlank() || fullAddress.isBlank() ||
              acBrand.isBlank() || acCapacity.isBlank()
            ) {
              localError = "Mohon lengkapi nama client, no WhatsApp, alamat, merek AC, dan kapasitas AC."
            } else {
              localError = null
              onSubmit(clientName, whatsapp, fullAddress, latitude, longitude, acBrand, acCapacity, acType, cleaningType)
            }
          },
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ServiceOrderScreen(
  settings: AppSettingsState,
  isLoading: Boolean,
  onBack: () -> Unit,
  onSubmit: (
    clientName: String,
    whatsapp: String,
    fullAddress: String,
    latitude: Double,
    longitude: Double,
    acBrand: String,
    acCapacity: String,
    acType: String,
    complaint: String,
  ) -> Unit,
) {
  BackHandler(onBack = onBack)

  var clientName by remember { mutableStateOf(settings.user.username) }
  var whatsapp by remember { mutableStateOf(PhoneNumberHelper.stripToLocalDigits(settings.user.whatsapp)) }
  var fullAddress by remember { mutableStateOf("") }
  var latitude by remember { mutableDoubleStateOf(0.0) }
  var longitude by remember { mutableDoubleStateOf(0.0) }
  var acBrand by remember { mutableStateOf("") }
  var acCapacity by remember { mutableStateOf("") }
  var acType by remember { mutableStateOf(CatalogReferenceData.acInverterTypes.first()) }
  var complaint by remember { mutableStateOf("") } // Dibiarkan kosong secara default
  var localError by remember { mutableStateOf<String?>(null) }

  val listState = rememberLazyListState()
  val coroutineScope = rememberCoroutineScope()
  val complaintBringIntoView = remember { BringIntoViewRequester() }
  var complaintFocused by remember { mutableStateOf(false) }
  var complaintFieldSize by remember { mutableStateOf(IntSize.Zero) }
  val density = LocalDensity.current
  val imeBottomPx = WindowInsets.ime.getBottom(density)
  val extraBottomPx = with(density) { 24.dp.toPx() }

  LaunchedEffect(complaintFocused, imeBottomPx, complaintFieldSize.height) {
    if (complaintFocused && imeBottomPx > 0) {
      listState.animateScrollToItem(index = 4)
      delay(120L)
      val width = complaintFieldSize.width.toFloat().coerceAtLeast(1f)
      val height = (complaintFieldSize.height.toFloat() + extraBottomPx).coerceAtLeast(1f)
      complaintBringIntoView.bringIntoView(
        Rect(left = 0f, top = 0f, right = width, bottom = height)
      )
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Order Jasa Servis AC", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
          }
        },
      )
    },
  ) { innerPadding ->
    LazyColumn(
      state = listState,
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .imePadding(),
      contentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = if (imeBottomPx > 0) 32.dp else 100.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        ClientIdentitySection(
          clientName = clientName,
          onClientNameChange = { clientName = it },
          whatsapp = whatsapp,
          onWhatsappChange = { whatsapp = it },
          fullAddress = fullAddress,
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

      item {
        SearchableSelectorField(
          label = "Merek AC",
          selectedValue = acBrand,
          options = CatalogReferenceData.worldAcBrands,
          placeholder = "Pilih merek AC...",
          testTag = "service_brand_selector",
          onSelect = { acBrand = it },
        )
      }

      item {
        SearchableSelectorField(
          label = "Kapasitas AC (PK & BTU)",
          selectedValue = acCapacity,
          options = CatalogReferenceData.worldAcCapacities,
          placeholder = "Pilih kapasitas PK & BTU...",
          testTag = "service_capacity_selector",
          onSelect = { acCapacity = it },
        )
      }

      item {
        AcInverterTypeSection(
          selectedType = acType,
          testTagPrefix = "service_ac_type",
          onSelect = { acType = it },
        )
      }

      item(key = "service_complaint_item") {
        OutlinedTextField(
          value = complaint,
          onValueChange = { complaint = it },
          label = { Text("Keluhan AC") },
          minLines = 3,
          maxLines = 6,
          modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(complaintBringIntoView)
            .onSizeChanged { complaintFieldSize = it }
            .onFocusChanged { focusState ->
              complaintFocused = focusState.isFocused
              if (focusState.isFocused) {
                coroutineScope.launch {
                  delay(180L)
                  listState.animateScrollToItem(index = 4)
                  val width = complaintFieldSize.width.toFloat().coerceAtLeast(1f)
                  val height = (complaintFieldSize.height.toFloat() + extraBottomPx).coerceAtLeast(1f)
                  complaintBringIntoView.bringIntoView(
                    Rect(left = 0f, top = 0f, right = width, bottom = height)
                  )
                }
              }
            }
            .testTag("service_complaint_input"),
        )
      }

      if (!localError.isNullOrBlank()) {
        item {
          Text(
            text = localError.orEmpty(),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }

      item {
        SaveOrderButton(
          isLoading = isLoading,
          testTag = "save_service_order_button",
          onClick = {
            if (clientName.isBlank() || whatsapp.isBlank() || fullAddress.isBlank() ||
              acBrand.isBlank() || acCapacity.isBlank()
            ) {
              localError = "Mohon lengkapi nama client, no WhatsApp, alamat, merek AC, dan kapasitas AC."
            } else {
              localError = null
              onSubmit(clientName, whatsapp, fullAddress, latitude, longitude, acBrand, acCapacity, acType, complaint)
            }
          },
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BongkarPasangOrderScreen(
  settings: AppSettingsState,
  isLoading: Boolean,
  onBack: () -> Unit,
  onSubmit: (
    clientName: String,
    whatsapp: String,
    fullAddress: String,
    latitude: Double,
    longitude: Double,
    dismantleBrand: String,
    installBrand: String,
    installCondition: String,
    dismantleLocation: String,
    installLocation: String,
    dismantleCapacity: String,
    installCapacity: String,
    acType: String,
    materials: List<MaterialItemInput>,
  ) -> Unit,
) {
  BackHandler(onBack = onBack)

  var clientName by remember { mutableStateOf(settings.user.username) }
  var whatsapp by remember { mutableStateOf(PhoneNumberHelper.stripToLocalDigits(settings.user.whatsapp)) }
  var fullAddress by remember { mutableStateOf("") }
  var latitude by remember { mutableDoubleStateOf(0.0) }
  var longitude by remember { mutableDoubleStateOf(0.0) }

  var dismantleBrand by remember { mutableStateOf("") }
  var installBrand by remember { mutableStateOf("") }
  var installCondition by remember { mutableStateOf(CatalogReferenceData.installAcConditions.first()) }
  var acType by remember { mutableStateOf(CatalogReferenceData.acInverterTypes.first()) }
  var dismantleLocation by remember { mutableStateOf("") } // Kosong
  var installLocation by remember { mutableStateOf("") } // Kosong
  var dismantleCapacity by remember { mutableStateOf("") }
  var installCapacity by remember { mutableStateOf("") }

  // Tambahan Material State
  var useBracketOutdoor by remember { mutableStateOf(false) }
  var qtyBracketOutdoor by remember { mutableStateOf("1") }

  var useBracketIndoor by remember { mutableStateOf(false) }
  var qtyBracketIndoor by remember { mutableStateOf("1") }

  var useDinabolt by remember { mutableStateOf(false) }
  var qtyDinabolt by remember { mutableStateOf("4") }

  var useKabelAc by remember { mutableStateOf(false) }
  var qtyKabelAc by remember { mutableStateOf("5") }

  var usePipaAc by remember { mutableStateOf(false) }
  var qtyPipaAc by remember { mutableStateOf("3") }
  var pipaAcPk by remember { mutableStateOf(CatalogReferenceData.acPipePkOptions.first()) }

  var usePipaDrainase by remember { mutableStateOf(false) }
  var qtyPipaDrainase by remember { mutableStateOf("3") }
  var drainaseType by remember { mutableStateOf(CatalogReferenceData.drainPipeTypes.first()) }

  var localError by remember { mutableStateOf<String?>(null) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Order Bongkar Pasang AC", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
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
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        ClientIdentitySection(
          clientName = clientName,
          onClientNameChange = { clientName = it },
          whatsapp = whatsapp,
          onWhatsappChange = { whatsapp = it },
          fullAddress = fullAddress,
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

      item {
        SearchableSelectorField(
          label = "Merek AC yang Akan Dibongkar",
          selectedValue = dismantleBrand,
          options = CatalogReferenceData.worldAcBrands,
          placeholder = "Pilih merek AC yang dibongkar...",
          testTag = "dismantle_brand_selector",
          onSelect = { dismantleBrand = it },
        )
      }

      item {
        SearchableSelectorField(
          label = "Merek AC yang Akan Dipasang",
          selectedValue = installBrand,
          options = CatalogReferenceData.worldAcBrands,
          placeholder = "Pilih merek AC yang dipasang...",
          testTag = "install_brand_selector",
          onSelect = { installBrand = it },
        )
      }

      item {
        AcInverterTypeSection(
          selectedType = acType,
          testTagPrefix = "bongkar_pasang_ac_type",
          onSelect = { acType = it },
        )
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Kondisi AC Dipasang:",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          CatalogReferenceData.installAcConditions.forEach { cond ->
            FilterChip(
              selected = installCondition == cond,
              onClick = { installCondition = cond },
              label = { Text(cond) },
              modifier = Modifier.testTag("install_cond_${cond.lowercase().replace(" ", "_")}"),
            )
          }
        }
      }

      item {
        OutlinedTextField(
          value = dismantleLocation,
          onValueChange = { dismantleLocation = it },
          label = { Text("Lokasi Bongkar AC") },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("dismantle_location_input"),
        )
      }

      item {
        OutlinedTextField(
          value = installLocation,
          onValueChange = { installLocation = it },
          label = { Text("Lokasi Pasang AC") },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("install_location_input"),
        )
      }

      item {
        SearchableSelectorField(
          label = "Kapasitas AC yang Akan Dibongkar (PK & BTU)",
          selectedValue = dismantleCapacity,
          options = CatalogReferenceData.worldAcCapacities,
          placeholder = "Pilih kapasitas bongkar...",
          testTag = "dismantle_capacity_selector",
          onSelect = { dismantleCapacity = it },
        )
      }

      item {
        SearchableSelectorField(
          label = "Kapasitas AC yang Akan Dipasang (PK & BTU)",
          selectedValue = installCapacity,
          options = CatalogReferenceData.worldAcCapacities,
          placeholder = "Pilih kapasitas pasang...",
          testTag = "install_capacity_selector",
          onSelect = { installCapacity = it },
        )
      }

      // Kolom Tambahan Material
      item {
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "Tambahan Material (Opsional)",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )

            MaterialQtyRow(
              checked = useBracketOutdoor,
              onCheckedChange = { useBracketOutdoor = it },
              label = "Bracket Outdoor",
              unit = "Pcs",
              qty = qtyBracketOutdoor,
              onQtyChange = { qtyBracketOutdoor = it },
            )
            MaterialQtyRow(
              checked = useBracketIndoor,
              onCheckedChange = { useBracketIndoor = it },
              label = "Bracket Indoor",
              unit = "Pcs",
              qty = qtyBracketIndoor,
              onQtyChange = { qtyBracketIndoor = it },
            )
            MaterialQtyRow(
              checked = useDinabolt,
              onCheckedChange = { useDinabolt = it },
              label = "Dinabolt",
              unit = "Pcs",
              qty = qtyDinabolt,
              onQtyChange = { qtyDinabolt = it },
            )
            MaterialQtyRow(
              checked = useKabelAc,
              onCheckedChange = { useKabelAc = it },
              label = "Kabel AC",
              unit = "Meter",
              qty = qtyKabelAc,
              onQtyChange = { qtyKabelAc = it },
            )

            HorizontalDivider()

            MaterialQtyRow(
              checked = usePipaAc,
              onCheckedChange = { usePipaAc = it },
              label = "Pipa AC",
              unit = "Meter",
              qty = qtyPipaAc,
              onQtyChange = { qtyPipaAc = it },
            )
            if (usePipaAc) {
              SearchableSelectorField(
                label = "Ukuran Pipa AC (0.5 PK s/d 10 PK)",
                selectedValue = pipaAcPk,
                options = CatalogReferenceData.acPipePkOptions,
                testTag = "pipa_ac_pk_selector",
                onSelect = { pipaAcPk = it },
              )
            }

            HorizontalDivider()

            MaterialQtyRow(
              checked = usePipaDrainase,
              onCheckedChange = { usePipaDrainase = it },
              label = "Pipa Drainase",
              unit = "Meter",
              qty = qtyPipaDrainase,
              onQtyChange = { qtyPipaDrainase = it },
            )
            if (usePipaDrainase) {
              SearchableSelectorField(
                label = "Jenis Pipa Drainase",
                selectedValue = drainaseType,
                options = CatalogReferenceData.drainPipeTypes,
                testTag = "pipa_drainase_type_selector",
                onSelect = { drainaseType = it },
              )
            }
          }
        }
      }

      if (!localError.isNullOrBlank()) {
        item {
          Text(
            text = localError.orEmpty(),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }

      item {
        SaveOrderButton(
          isLoading = isLoading,
          testTag = "save_bongkar_pasang_order_button",
          onClick = {
            if (clientName.isBlank() || whatsapp.isBlank() || fullAddress.isBlank()) {
              localError = "Mohon lengkapi nama client, no WhatsApp, dan alamat lengkap."
            } else {
              localError = null
              val materials = buildList {
                if (useBracketOutdoor) add(MaterialItemInput("Bracket Outdoor", "Pcs", qtyBracketOutdoor))
                if (useBracketIndoor) add(MaterialItemInput("Bracket Indoor", "Pcs", qtyBracketIndoor))
                if (useDinabolt) add(MaterialItemInput("Dinabolt", "Pcs", qtyDinabolt))
                if (useKabelAc) add(MaterialItemInput("Kabel AC", "Meter", qtyKabelAc))
                if (usePipaAc) add(MaterialItemInput("Pipa AC", "Meter", qtyPipaAc, pipaAcPk))
                if (usePipaDrainase) add(MaterialItemInput("Pipa Drainase", "Meter", qtyPipaDrainase, drainaseType))
              }
              onSubmit(
                clientName, whatsapp, fullAddress, latitude, longitude,
                dismantleBrand, installBrand, installCondition,
                dismantleLocation, installLocation, dismantleCapacity, installCapacity,
                acType,
                materials,
              )
            }
          },
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnitAcOrderScreen(
  unit: AcCatalogUnit,
  settings: AppSettingsState,
  isLoading: Boolean,
  onBack: () -> Unit,
  onSubmit: (
    clientName: String,
    whatsapp: String,
    fullAddress: String,
    latitude: Double,
    longitude: Double,
    qty: Int,
  ) -> Unit,
) {
  BackHandler(onBack = onBack)

  var clientName by remember { mutableStateOf(settings.user.username) }
  var whatsapp by remember { mutableStateOf(PhoneNumberHelper.stripToLocalDigits(settings.user.whatsapp)) }
  var fullAddress by remember { mutableStateOf(settings.user.defaultAddress) }
  var latitude by remember { mutableDoubleStateOf(0.0) }
  var longitude by remember { mutableDoubleStateOf(0.0) }
  var qty by remember { mutableIntStateOf(1) }
  var localError by remember { mutableStateOf<String?>(null) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Order Unit AC Baru", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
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
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        val context = LocalContext.current
        val unitImageUrl = remember(unit.imageUrl) { ImageUrlHelper.normalizeImageUrl(unit.imageUrl) }
        val fallbackRes = when {
          unit.scale.equals("Komersial", ignoreCase = true) -> R.drawable.img_ac_commercial
          unit.scale.equals("Industrial", ignoreCase = true) -> R.drawable.img_ac_industrial
          else -> R.drawable.img_ac_residential
        }
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp)),
                )
              } else {
                Image(
                  painter = painterResource(id = fallbackRes),
                  contentDescription = "${unit.brand} ${unit.modelName}",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp)),
                )
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = "${unit.brand} ${unit.modelName}",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "${unit.scale} • ${unit.pk} (${unit.btu}) • ${unit.inverterType}",
                  style = MaterialTheme.typography.bodySmall,
                )
                Text(
                  text = "Harga Balikpapan: ${CurrencyFormatter.formatIdr(unit.priceBalikpapanIdr)} / unit",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text("Jumlah Unit:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
              IconButton(
                onClick = { if (qty > 1) qty-- },
                modifier = Modifier.testTag("unit_qty_minus"),
              ) {
                Icon(Icons.Filled.Remove, contentDescription = "Kurangi jumlah")
              }
              Text(
                text = qty.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              IconButton(
                onClick = { qty++ },
                modifier = Modifier.testTag("unit_qty_plus"),
              ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah jumlah")
              }
            }
            Text(
              text = "Estimasi Total: ${CurrencyFormatter.formatIdr(unit.priceBalikpapanIdr * qty)}",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }

      item {
        ClientIdentitySection(
          clientName = clientName,
          onClientNameChange = { clientName = it },
          whatsapp = whatsapp,
          onWhatsappChange = { whatsapp = it },
          fullAddress = fullAddress,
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
        SaveOrderButton(
          isLoading = isLoading,
          testTag = "save_unit_order_button",
          onClick = {
            if (clientName.isBlank() || whatsapp.isBlank() || fullAddress.isBlank()) {
              localError = "Mohon lengkapi nama client, no WhatsApp, dan alamat lengkap."
            } else {
              localError = null
              onSubmit(clientName, whatsapp, fullAddress, latitude, longitude, qty)
            }
          },
        )
      }
    }
  }
}

@Composable
private fun ClientIdentitySection(
  clientName: String,
  onClientNameChange: (String) -> Unit,
  whatsapp: String,
  onWhatsappChange: (String) -> Unit,
  fullAddress: String,
  onAddressChange: (String) -> Unit,
  latitude: Double,
  longitude: Double,
  onLocationPicked: (Double, Double, String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    OutlinedTextField(
      value = clientName,
      onValueChange = onClientNameChange,
      label = { Text("Nama Client") },
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("client_name_input"),
    )
    IndonesiaPhoneTextField(
      valueDigits = whatsapp,
      onDigitsChange = onWhatsappChange,
      label = "No WhatsApp",
      testTag = "whatsapp_input",
    )
    RealtimeLocationSection(
      address = fullAddress,
      onAddressChange = onAddressChange,
      latitude = latitude,
      longitude = longitude,
      onLocationPicked = onLocationPicked,
      autoLocateOnStart = false,
      addressLabel = "Alamat Lengkap",
      addressPlaceholder = "Tekan GPS Realtime untuk mengisi alamat otomatis dari peta",
      addressTestTag = "address_input",
    )
  }
}

@Composable
private fun AcInverterTypeSection(
  selectedType: String,
  testTagPrefix: String,
  onSelect: (String) -> Unit,
) {
  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = "Jenis AC",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        CatalogReferenceData.acInverterTypes.forEach { option ->
          val selected = selectedType == option
          FilterChip(
            selected = selected,
            onClick = { onSelect(option) },
            leadingIcon = if (selected) {
              {
                Icon(
                  imageVector = Icons.Filled.CheckCircle,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              }
            } else {
              null
            },
            label = {
              Text(
                text = option,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
              )
            },
            modifier = Modifier
              .weight(1f)
              .testTag("${testTagPrefix}_${option.lowercase().replace(" ", "_")}"),
          )
        }
      }
    }
  }
}

@Composable
private fun MaterialQtyRow(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  label: String,
  unit: String,
  qty: String,
  onQtyChange: (String) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f),
    ) {
      Checkbox(checked = checked, onCheckedChange = onCheckedChange)
      Text(text = "$label ($unit)", style = MaterialTheme.typography.bodyMedium)
    }
    if (checked) {
      OutlinedTextField(
        value = qty,
        onValueChange = { onQtyChange(it.filter { ch -> ch.isDigit() || ch == '.' }) },
        label = { Text(unit) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.width(105.dp),
      )
    }
  }
}

@Composable
private fun SaveOrderButton(
  isLoading: Boolean,
  testTag: String,
  onClick: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.CheckCircle,
        contentDescription = "Info Notifikasi Admin",
        tint = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = "Setelah disimpan, order otomatis masuk ke Google Spreadsheet dan notifikasi dikirim ke Admin.",
        style = MaterialTheme.typography.bodySmall,
      )
    }
  }
  Spacer(modifier = Modifier.height(10.dp))
  Button(
    onClick = onClick,
    enabled = !isLoading,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier
      .fillMaxWidth()
      .height(52.dp)
      .testTag(testTag),
  ) {
    if (isLoading) {
      CircularProgressIndicator(
        modifier = Modifier.size(20.dp),
        strokeWidth = 2.dp,
        color = MaterialTheme.colorScheme.onPrimary,
      )
      Spacer(modifier = Modifier.width(8.dp))
    } else {
      Icon(Icons.Filled.Save, contentDescription = "Simpan Order")
      Spacer(modifier = Modifier.width(8.dp))
    }
    Text("Simpan Order", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
  }
}
