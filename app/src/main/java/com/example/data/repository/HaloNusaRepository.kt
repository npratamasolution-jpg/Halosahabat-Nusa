package com.example.data.repository

import android.util.Base64
import com.example.data.model.AcCatalogUnit
import com.example.data.model.AcPdfReport
import com.example.data.model.AdminNotification
import com.example.data.model.ClientOption
import com.example.data.model.GasResponse
import com.example.data.model.LiveInternetNewsItem
import com.example.data.model.MaintenanceRecord
import com.example.data.model.MaterialItemInput
import com.example.data.model.OrderSummaryItem
import com.example.data.model.UserProfile
import com.example.data.preferences.AppPreferences
import com.example.data.remote.GasApiClient
import com.example.util.ProfilePhotoHelper
import kotlinx.coroutines.flow.first

class HaloNusaRepository(
  private val apiClient: GasApiClient,
  private val prefs: AppPreferences,
) {

  private suspend fun currentUrl(): String = prefs.settingsFlow.first().gasWebAppUrl
  private suspend fun currentToken(): String = prefs.settingsFlow.first().sessionToken

  suspend fun testConnection(url: String): Result<GasResponse> =
    apiClient.postAction(webAppUrl = url, action = "ping")

  suspend fun login(username: String, password: String): Result<GasResponse> {
    val result = apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "login",
      payload = mapOf("username" to username, "password" to password),
    )
    result.getOrNull()?.let { res ->
      if (res.success && res.token.isNotBlank() && res.user != null) {
        prefs.saveSession(res.token, res.user)
      }
    }
    return result
  }

  suspend fun register(
    username: String,
    password: String,
    confirmPassword: String,
    email: String,
  ): Result<GasResponse> = apiClient.postAction(
    webAppUrl = currentUrl(),
    action = "register",
    payload = mapOf(
      "username" to username,
      "password" to password,
      "confirmPassword" to confirmPassword,
      "email" to email,
    ),
  )

  suspend fun verifyOtp(identifier: String, otp: String): Result<GasResponse> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "verifyOtp",
      payload = mapOf("identifier" to identifier, "otp" to otp),
    )

  suspend fun resendOtp(identifier: String): Result<GasResponse> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "resendOtp",
      payload = mapOf("identifier" to identifier),
    )

  suspend fun requestPasswordReset(email: String): Result<GasResponse> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "requestPasswordReset",
      payload = mapOf("email" to email),
    )

  suspend fun confirmPasswordReset(
    email: String,
    otp: String,
    newPassword: String,
  ): Result<GasResponse> = apiClient.postAction(
    webAppUrl = currentUrl(),
    action = "confirmPasswordReset",
    payload = mapOf("email" to email, "otp" to otp, "newPassword" to newPassword),
  )

  suspend fun fetchHomeDashboard(): Result<GasResponse> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "getHomeDashboard",
      token = currentToken(),
    )

  suspend fun fetchSyncAll(): Result<GasResponse> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "syncAll",
      token = currentToken(),
    )

  fun parseSyncCatalog(resp: GasResponse): List<AcCatalogUnit> = apiClient.parseCatalogItems(resp.items)
  fun parseSyncMaintenance(resp: GasResponse): List<MaintenanceRecord> = apiClient.parseMaintenanceRecords(resp.maintenanceCards)
  fun parseSyncAcReports(resp: GasResponse): List<AcPdfReport> = apiClient.parseAcPdfReports(resp.acReports)
  fun parseSyncMaintenancePdfs(resp: GasResponse): List<AcPdfReport> = apiClient.parseAcPdfReports(resp.maintenancePdfs)
  fun parseSyncOrders(resp: GasResponse): List<OrderSummaryItem> = apiClient.parseCombinedOrders(resp)
  fun parseSyncNotifications(resp: GasResponse): List<AdminNotification> = apiClient.parseNotifications(resp.notifications)
  fun parseSyncClients(resp: GasResponse): List<ClientOption> = apiClient.parseClientOptions(resp.clients)

  suspend fun saveAdminContact(whatsapp: String, message: String) {
    prefs.saveAdminContact(whatsapp, message)
  }

  suspend fun fetchCatalog(scale: String, query: String): Result<List<AcCatalogUnit>> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "getCatalog",
      token = currentToken(),
      payload = mapOf(
        "scale" to if (scale == "Semua") "ALL" else scale,
        "query" to query,
        "page" to 1,
        "pageSize" to 200,
      ),
    ).mapCatching { resp ->
      if (!resp.success) throw IllegalStateException(resp.message)
      apiClient.parseCatalogItems(resp.items)
    }

  suspend fun syncUserFromServer(user: UserProfile) {
    prefs.syncUserFromServer(user)
  }

  suspend fun logoutRemote() {
    runCatching {
      val token = currentToken()
      if (token.isNotBlank()) {
        apiClient.postAction(
          webAppUrl = currentUrl(),
          action = "logout",
          token = token,
        )
      }
    }
  }

  suspend fun syncInternetCatalog(): Result<GasResponse> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "syncInternetCatalog",
      token = currentToken(),
    )

  suspend fun fetchLiveInternetNews(): Result<List<LiveInternetNewsItem>> =
    apiClient.fetchLiveInternetAcNews("harga AC Daikin Panasonic Gree Balikpapan inverter terbaru")

  suspend fun createCleaningOrder(
    clientName: String,
    whatsapp: String,
    fullAddress: String,
    latitude: Double,
    longitude: Double,
    acBrand: String,
    acCapacity: String,
    acType: String,
    cleaningType: String,
  ): Result<GasResponse> = apiClient.postAction(
    webAppUrl = currentUrl(),
    action = "createCleaningOrder",
    token = currentToken(),
    payload = mapOf(
      "clientName" to clientName,
      "whatsapp" to whatsapp,
      "fullAddress" to fullAddress,
      "latitude" to latitude,
      "longitude" to longitude,
      "acBrand" to acBrand,
      "acCapacity" to acCapacity,
      "acType" to acType,
      "cleaningType" to if (acType.isNotBlank()) "$cleaningType ($acType)" else cleaningType,
    ),
  )

  suspend fun createServiceOrder(
    clientName: String,
    whatsapp: String,
    fullAddress: String,
    latitude: Double,
    longitude: Double,
    acBrand: String,
    acCapacity: String,
    acType: String,
    complaint: String,
  ): Result<GasResponse> = apiClient.postAction(
    webAppUrl = currentUrl(),
    action = "createServiceOrder",
    token = currentToken(),
    payload = mapOf(
      "clientName" to clientName,
      "whatsapp" to whatsapp,
      "fullAddress" to fullAddress,
      "latitude" to latitude,
      "longitude" to longitude,
      "acBrand" to acBrand,
      "acCapacity" to if (acType.isNotBlank()) "$acCapacity - $acType" else acCapacity,
      "acType" to acType,
      "complaint" to complaint,
    ),
  )

  suspend fun createBongkarPasangOrder(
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
  ): Result<GasResponse> = apiClient.postAction(
    webAppUrl = currentUrl(),
    action = "createBongkarPasangOrder",
    token = currentToken(),
    payload = mapOf(
      "clientName" to clientName,
      "whatsapp" to whatsapp,
      "fullAddress" to fullAddress,
      "latitude" to latitude,
      "longitude" to longitude,
      "dismantleBrand" to dismantleBrand,
      "installBrand" to installBrand,
      "installCondition" to if (acType.isNotBlank()) "$installCondition ($acType)" else installCondition,
      "acType" to acType,
      "dismantleLocation" to dismantleLocation,
      "installLocation" to installLocation,
      "dismantleCapacity" to dismantleCapacity,
      "installCapacity" to installCapacity,
      "materials" to materials.map {
        mapOf(
          "name" to it.name,
          "unit" to it.unit,
          "quantity" to it.quantity,
          "variant" to it.variant,
        )
      },
    ),
  )

  suspend fun createUnitOrder(
    clientName: String,
    whatsapp: String,
    fullAddress: String,
    latitude: Double,
    longitude: Double,
    unit: AcCatalogUnit,
    qty: Int,
  ): Result<GasResponse> = apiClient.postAction(
    webAppUrl = currentUrl(),
    action = "createUnitOrder",
    token = currentToken(),
    payload = mapOf(
      "clientName" to clientName,
      "whatsapp" to whatsapp,
      "fullAddress" to fullAddress,
      "latitude" to latitude,
      "longitude" to longitude,
      "unitId" to unit.unitId,
      "brand" to unit.brand,
      "modelName" to unit.modelName,
      "scale" to unit.scale,
      "capacity" to "${unit.pk} (${unit.btu})",
      "qty" to qty,
      "unitPriceIdr" to unit.priceBalikpapanIdr,
    ),
  )

  suspend fun fetchMyOrders(): Result<List<OrderSummaryItem>> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "getMyOrders",
      token = currentToken(),
    ).mapCatching { resp ->
      if (!resp.success) throw IllegalStateException(resp.message)
      apiClient.parseCombinedOrders(resp)
    }

  suspend fun fetchAllOrdersAdmin(): Result<List<OrderSummaryItem>> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "getAllOrdersAdmin",
      token = currentToken(),
    ).mapCatching { resp ->
      if (!resp.success) throw IllegalStateException(resp.message)
      apiClient.parseCombinedOrders(resp)
    }

  suspend fun updateOrderStatus(
    orderType: String,
    orderId: String,
    status: String,
  ): Result<GasResponse> = apiClient.postAction(
    webAppUrl = currentUrl(),
    action = "updateOrderStatus",
    token = currentToken(),
    payload = mapOf("orderType" to orderType, "orderId" to orderId, "status" to status),
  )

  suspend fun deleteOrder(orderType: String, orderId: String): Result<GasResponse> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "deleteOrder",
      token = currentToken(),
      payload = mapOf("orderType" to orderType, "orderId" to orderId),
    )

  suspend fun fetchMaintenanceCards(): Result<List<MaintenanceRecord>> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "getMaintenanceCards",
      token = currentToken(),
    ).mapCatching { resp ->
      if (!resp.success) throw IllegalStateException(resp.message)
      apiClient.parseMaintenanceRecords(resp.items)
    }

  suspend fun upsertMaintenanceRecord(
    recordId: String = "",
    unitLabel: String,
    brand: String,
    capacityPkBtu: String,
    serviceType: String,
    lastServiceDate: String,
    nextScheduleDate: String,
    technician: String,
    notes: String,
    status: String,
  ): Result<GasResponse> = apiClient.postAction(
    webAppUrl = currentUrl(),
    action = "upsertMaintenanceRecord",
    token = currentToken(),
    payload = mapOf(
      "recordId" to recordId,
      "unitLabel" to unitLabel,
      "brand" to brand,
      "capacityPkBtu" to capacityPkBtu,
      "serviceType" to serviceType,
      "lastServiceDate" to lastServiceDate,
      "nextScheduleDate" to nextScheduleDate,
      "technician" to technician,
      "notes" to notes,
      "status" to status,
    ),
  )

  suspend fun deleteMaintenanceRecord(recordId: String): Result<GasResponse> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "deleteMaintenanceRecord",
      token = currentToken(),
      payload = mapOf("recordId" to recordId),
    )

  suspend fun fetchNotifications(): Result<List<AdminNotification>> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "getNotifications",
      token = currentToken(),
    ).mapCatching { resp ->
      if (!resp.success) throw IllegalStateException(resp.message)
      apiClient.parseNotifications(resp.items)
    }

  suspend fun markNotificationRead(notifId: String): Result<GasResponse> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "markNotificationRead",
      token = currentToken(),
      payload = mapOf("notifId" to notifId),
    )

  suspend fun updateProfile(
    userId: String,
    whatsapp: String,
    defaultAddress: String,
    defaultLatitude: Double = 0.0,
    defaultLongitude: Double = 0.0,
    localPhotoPath: String = "",
  ): Result<GasResponse> {
    val payload = mutableMapOf<String, Any?>(
      "whatsapp" to whatsapp,
      "defaultAddress" to defaultAddress,
      "defaultLatitude" to defaultLatitude,
      "defaultLongitude" to defaultLongitude,
    )
    if (localPhotoPath.isNotBlank()) {
      ProfilePhotoHelper.encodeCompressedJpegBase64(localPhotoPath)?.let { (fileName, base64) ->
        payload["photoBase64"] = base64
        payload["photoFileName"] = fileName
        payload["photoMimeType"] = "image/jpeg"
      }
    }
    val res = apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "updateProfile",
      token = currentToken(),
      payload = payload,
    )
    val resp = res.getOrNull()
    if (resp?.success == true) {
      prefs.updateUserProfileLocal(
        userId = userId,
        whatsapp = whatsapp,
        address = defaultAddress,
        latitude = defaultLatitude,
        longitude = defaultLongitude,
        photoUrl = resp.photoUrl.takeIf { it.isNotBlank() },
      )
    }
    return res
  }

  suspend fun fetchClientsForAdmin(): Result<List<ClientOption>> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "getClients",
      token = currentToken(),
    ).mapCatching { resp ->
      if (!resp.success) throw IllegalStateException(resp.message)
      apiClient.parseClientOptions(resp.items)
    }

  suspend fun fetchAcReports(): Result<List<AcPdfReport>> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "getAcReports",
      token = currentToken(),
    ).mapCatching { resp ->
      if (!resp.success) throw IllegalStateException(resp.message)
      apiClient.parseAcPdfReports(resp.items)
    }

  suspend fun uploadAcReportPdf(
    title: String,
    category: String,
    notes: String,
    clientUserId: String,
    clientUsername: String,
    fileName: String,
    pdfBytes: ByteArray,
  ): Result<GasResponse> {
    val encoded = Base64.encodeToString(pdfBytes, Base64.NO_WRAP)
    return apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "uploadAcReportPdf",
      token = currentToken(),
      payload = mapOf(
        "title" to title,
        "category" to category,
        "notes" to notes,
        "clientUserId" to clientUserId,
        "clientUsername" to clientUsername,
        "fileName" to fileName,
        "pdfBase64" to encoded,
      ),
    )
  }

  suspend fun downloadAcReportBytes(report: AcPdfReport): Result<ByteArray> {
    if (report.downloadUrl.startsWith("http")) {
      val direct = apiClient.downloadPdfBytesFromUrl(report.downloadUrl)
      if (direct.isSuccess) return direct
    }
    return apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "getReportPdfBase64",
      token = currentToken(),
      payload = mapOf("reportId" to report.reportId),
    ).mapCatching { resp ->
      if (!resp.success || resp.pdfBase64.isBlank()) {
        throw IllegalStateException(resp.message.ifBlank { "Gagal mengunduh file PDF." })
      }
      Base64.decode(resp.pdfBase64, Base64.DEFAULT)
    }
  }

  suspend fun deleteAcReportPdf(reportId: String): Result<GasResponse> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "deleteAcReportPdf",
      token = currentToken(),
      payload = mapOf("reportId" to reportId),
    )

  suspend fun fetchMaintenancePdfs(): Result<List<AcPdfReport>> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "getMaintenancePdfs",
      token = currentToken(),
    ).mapCatching { resp ->
      if (!resp.success) throw IllegalStateException(resp.message)
      apiClient.parseAcPdfReports(resp.items)
    }

  suspend fun uploadMaintenancePdf(
    title: String,
    category: String,
    notes: String,
    clientUserId: String,
    clientUsername: String,
    fileName: String,
    pdfBytes: ByteArray,
  ): Result<GasResponse> {
    val encoded = Base64.encodeToString(pdfBytes, Base64.NO_WRAP)
    return apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "uploadMaintenancePdf",
      token = currentToken(),
      payload = mapOf(
        "title" to title,
        "category" to category,
        "notes" to notes,
        "clientUserId" to clientUserId,
        "clientUsername" to clientUsername,
        "fileName" to fileName,
        "pdfBase64" to encoded,
      ),
    )
  }

  suspend fun downloadMaintenancePdfBytes(report: AcPdfReport): Result<ByteArray> {
    if (report.downloadUrl.startsWith("http")) {
      val direct = apiClient.downloadPdfBytesFromUrl(report.downloadUrl)
      if (direct.isSuccess) return direct
    }
    return apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "getMaintenancePdfBase64",
      token = currentToken(),
      payload = mapOf("reportId" to report.reportId),
    ).mapCatching { resp ->
      if (!resp.success || resp.pdfBase64.isBlank()) {
        throw IllegalStateException(resp.message.ifBlank { "Gagal mengunduh file PDF Kartu Maintenance." })
      }
      Base64.decode(resp.pdfBase64, Base64.DEFAULT)
    }
  }

  suspend fun deleteMaintenancePdf(reportId: String): Result<GasResponse> =
    apiClient.postAction(
      webAppUrl = currentUrl(),
      action = "deleteMaintenancePdf",
      token = currentToken(),
      payload = mapOf("reportId" to reportId),
    )
}
