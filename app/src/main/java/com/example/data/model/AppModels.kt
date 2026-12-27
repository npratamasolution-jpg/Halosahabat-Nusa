package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class UserProfile(
  val userId: String = "",
  val username: String = "",
  val email: String = "",
  val role: String = "CLIENT",
  val whatsapp: String = "",
  val defaultAddress: String = "",
  val defaultLatitude: Double = 0.0,
  val defaultLongitude: Double = 0.0,
  val photoUrl: String = "",
)

@JsonClass(generateAdapter = true)
data class SlideshowAd(
  @Json(name = "ad_id") val adId: String = "",
  val title: String = "",
  val brand: String = "",
  val subtitle: String = "",
  @Json(name = "image_url") val imageUrl: String = "",
  @Json(name = "product_url") val productUrl: String = "",
  val category: String = "",
  @Json(name = "synced_at") val syncedAt: String = "",
)

@JsonClass(generateAdapter = true)
data class AcCatalogUnit(
  @Json(name = "unit_id") val unitId: String = "",
  val brand: String = "",
  @Json(name = "model_name") val modelName: String = "",
  val scale: String = "Residensial",
  val pk: String = "",
  val btu: String = "",
  @Json(name = "inverter_type") val inverterType: String = "",
  @Json(name = "price_balikpapan_idr") val priceBalikpapanIdr: Double = 0.0,
  @Json(name = "price_source") val priceSource: String = "",
  val specs: String = "",
  @Json(name = "image_url") val imageUrl: String = "",
  @Json(name = "stock_status") val stockStatus: String = "",
  @Json(name = "synced_at") val syncedAt: String = "",
)

@JsonClass(generateAdapter = true)
data class MaintenanceRecord(
  @Json(name = "record_id") val recordId: String = "",
  @Json(name = "user_id") val userId: String = "",
  val username: String = "",
  @Json(name = "unit_label") val unitLabel: String = "",
  val brand: String = "",
  @Json(name = "capacity_pk_btu") val capacityPkBtu: String = "",
  @Json(name = "service_type") val serviceType: String = "",
  @Json(name = "last_service_date") val lastServiceDate: String = "",
  @Json(name = "next_schedule_date") val nextScheduleDate: String = "",
  val technician: String = "",
  val notes: String = "",
  val status: String = "",
)

@JsonClass(generateAdapter = true)
data class AdminNotification(
  @Json(name = "notif_id") val notifId: String = "",
  @Json(name = "target_role") val targetRole: String = "",
  val title: String = "",
  val message: String = "",
  @Json(name = "order_type") val orderType: String = "",
  @Json(name = "order_id") val orderId: String = "",
  @Json(name = "is_read") val isRead: Any? = null,
  @Json(name = "created_at") val createdAt: String = "",
) {
  val readFlag: Boolean
    get() = when (isRead) {
      is Boolean -> isRead
      is String -> isRead.equals("true", ignoreCase = true)
      else -> false
    }
}

@JsonClass(generateAdapter = true)
data class MaterialItemInput(
  val name: String,
  val unit: String,
  val quantity: String,
  val variant: String = "",
)

@JsonClass(generateAdapter = true)
data class OrderSummaryItem(
  val orderId: String,
  val orderType: String,
  val clientName: String,
  val whatsapp: String,
  val fullAddress: String,
  val latitude: Double,
  val longitude: Double,
  val detailSummary: String,
  val status: String,
  val createdAt: String,
  val updatedAt: String = "",
)

@JsonClass(generateAdapter = true)
data class AcPdfReport(
  val reportId: String = "",
  val clientUserId: String = "",
  val clientUsername: String = "",
  val title: String = "",
  val category: String = "",
  val notes: String = "",
  val fileName: String = "",
  val fileSizeBytes: Long = 0L,
  val driveFileId: String = "",
  val fileUrl: String = "",
  val downloadUrl: String = "",
  val uploadedBy: String = "",
  val createdAt: String = "",
)

@JsonClass(generateAdapter = true)
data class ClientOption(
  val userId: String = "",
  val username: String = "",
  val email: String = "",
)

@JsonClass(generateAdapter = true)
data class GasResponse(
  val success: Boolean = false,
  val message: String = "",
  val timestamp: String = "",
  val token: String = "",
  val user: UserProfile? = null,
  val failedAttempts: Int = 0,
  val showForgotPassword: Boolean = false,
  val requiresVerification: Boolean = false,
  val email: String = "",
  val username: String = "",
  val orderId: String = "",
  val syncedAt: String = "",
  val liveHeadline: String = "",
  val fileName: String = "",
  val pdfBase64: String = "",
  val photoUrl: String = "",
  val slideshow: List<SlideshowAd>? = null,
  val adminWhatsapp: String = "",
  val adminChatMessage: String = "",
  val lastMaintenance: MaintenanceRecord? = null,
  val nextMaintenance: MaintenanceRecord? = null,
  val unreadAdminNotifications: Int = 0,
  val items: List<Map<String, Any?>>? = null,
  val maintenanceCards: List<Map<String, Any?>>? = null,
  val acReports: List<Map<String, Any?>>? = null,
  val maintenancePdfs: List<Map<String, Any?>>? = null,
  val notifications: List<Map<String, Any?>>? = null,
  val clients: List<Map<String, Any?>>? = null,
  val cleaningOrders: List<Map<String, Any?>>? = null,
  val serviceOrders: List<Map<String, Any?>>? = null,
  val bongkarPasangOrders: List<Map<String, Any?>>? = null,
  val unitOrders: List<Map<String, Any?>>? = null,
)

data class LiveInternetNewsItem(
  val title: String,
  val source: String,
  val publishedAt: String,
  val link: String,
)

data class CartItem(
  val unit: AcCatalogUnit,
  val quantity: Int = 1,
)
