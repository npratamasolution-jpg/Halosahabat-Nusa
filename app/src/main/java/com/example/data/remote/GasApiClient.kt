package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.example.data.model.AcCatalogUnit
import com.example.data.model.AcPdfReport
import com.example.data.model.AdminNotification
import com.example.data.model.ClientOption
import com.example.data.model.GasResponse
import com.example.data.model.LiveInternetNewsItem
import com.example.data.model.MaintenanceRecord
import com.example.data.model.OrderSummaryItem
import com.example.util.ImageUrlHelper
import com.example.util.PhoneNumberHelper
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.StringReader
import java.math.BigDecimal
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

class GasApiClient {

  private val moshi: Moshi = Moshi.Builder()
    .addLast(KotlinJsonAdapterFactory())
    .build()

  private val mapType = Types.newParameterizedType(
    Map::class.java,
    String::class.java,
    Any::class.java,
  )
  private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)
  private val responseAdapter = moshi.adapter(GasResponse::class.java)

  private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
    .followRedirects(true)
    .followSslRedirects(true)
    .retryOnConnectionFailure(true)
    .connectionPool(okhttp3.ConnectionPool(6, 5, TimeUnit.MINUTES))
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(25, TimeUnit.SECONDS)
    .writeTimeout(20, TimeUnit.SECONDS)
    .addInterceptor(
      HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
      }
    )
    .build()

  suspend fun postAction(
    webAppUrl: String,
    action: String,
    token: String = "",
    payload: Map<String, Any?> = emptyMap(),
  ): Result<GasResponse> = withContext(Dispatchers.IO) {
    val trimmedUrl = webAppUrl.trim()
    if (trimmedUrl.isBlank() || !trimmedUrl.startsWith("https://")) {
      return@withContext Result.failure(
        IllegalStateException("URL Google Apps Script Web App belum diatur. Silakan atur di menu Pengaturan.")
      )
    }

    runCatching {
      val apiToken = BuildConfig.GAS_API_TOKEN
        .takeIf { it.isNotBlank() && it != "MY_GAS_API_TOKEN" }
        .orEmpty()
      if (apiToken.isEmpty()) {
        Log.w("GasApiClient", "GAS_API_TOKEN belum dikonfigurasi pada Secrets panel.")
      }
      val bodyMap = mapOf(
        "action" to action,
        "token" to token,
        "api_token" to apiToken,
        "payload" to payload,
      )
      val jsonBody = mapAdapter.toJson(bodyMap)
      val request = Request.Builder()
        .url(trimmedUrl)
        .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .header("Accept", "application/json")
        .build()

      okHttpClient.newCall(request).execute().use { response ->
        val raw = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
          throw IllegalStateException("HTTP ${response.code}: Gagal menghubungi Google Apps Script.")
        }
        val parsed = responseAdapter.fromJson(raw)
          ?: throw IllegalStateException("Respons server tidak valid (bukan JSON Web App).")
        parsed
      }
    }
  }

  /**
   * Mengambil berita & informasi harga AC terbaru langsung dari internet (Google News RSS)
   * untuk memperkaya sinkronisasi katalog Balikpapan & produk AC dunia terkini.
   */
  suspend fun fetchLiveInternetAcNews(query: String): Result<List<LiveInternetNewsItem>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val encodedQuery = java.net.URLEncoder.encode(query, "UTF-8")
        val url = "https://news.google.com/rss/search?q=$encodedQuery&hl=id&gl=ID&ceid=ID:id"
        val request = Request.Builder().url(url).get().build()
        okHttpClient.newCall(request).execute().use { resp ->
          val xml = resp.body?.string().orEmpty()
          if (!resp.isSuccessful || xml.isBlank()) {
            return@runCatching emptyList()
          }
          parseRssItems(xml).take(6)
        }
      }
    }

  private fun parseRssItems(xml: String): List<LiveInternetNewsItem> {
    val results = mutableListOf<LiveInternetNewsItem>()
    val factory = XmlPullParserFactory.newInstance()
    val parser = factory.newPullParser()
    parser.setInput(StringReader(xml))

    var eventType = parser.eventType
    var insideItem = false
    var title = ""
    var link = ""
    var pubDate = ""
    var source = "Internet Feed"

    while (eventType != XmlPullParser.END_DOCUMENT) {
      when (eventType) {
        XmlPullParser.START_TAG -> {
          val tag = parser.name
          if (tag == "item") {
            insideItem = true
            title = ""
            link = ""
            pubDate = ""
            source = "Internet Feed"
          } else if (insideItem) {
            when (tag) {
              "title" -> title = parser.nextText().trim()
              "link" -> link = parser.nextText().trim()
              "pubDate" -> pubDate = parser.nextText().trim()
              "source" -> source = parser.nextText().trim()
            }
          }
        }
        XmlPullParser.END_TAG -> {
          if (parser.name == "item" && insideItem) {
            if (title.isNotBlank()) {
              results.add(
                LiveInternetNewsItem(
                  title = title,
                  source = source,
                  publishedAt = pubDate,
                  link = link,
                )
              )
            }
            insideItem = false
          }
        }
      }
      eventType = parser.next()
    }
    return results
  }

  fun parseCatalogItems(rawList: List<Map<String, Any?>>?): List<AcCatalogUnit> =
    rawList.orEmpty().map { m ->
      AcCatalogUnit(
        unitId = m["unit_id"]?.toString().orEmpty(),
        brand = m["brand"]?.toString().orEmpty(),
        modelName = m["model_name"]?.toString().orEmpty(),
        scale = m["scale"]?.toString().orEmpty().ifBlank { "Residensial" },
        pk = m["pk"]?.toString().orEmpty(),
        btu = m["btu"]?.toString().orEmpty(),
        inverterType = m["inverter_type"]?.toString().orEmpty(),
        priceBalikpapanIdr = (m["price_balikpapan_idr"] as? Number)?.toDouble()
          ?: m["price_balikpapan_idr"]?.toString()?.toDoubleOrNull()
          ?: 0.0,
        priceSource = m["price_source"]?.toString().orEmpty(),
        specs = m["specs"]?.toString().orEmpty(),
        imageUrl = extractCatalogImageUrl(m),
        stockStatus = m["stock_status"]?.toString().orEmpty(),
        syncedAt = m["synced_at"]?.toString().orEmpty(),
      )
    }

  private fun extractCatalogImageUrl(row: Map<String, Any?>): String {
    val candidate = row["image_url"]
      ?: row["imageUrl"]
      ?: row["Image URL"]
      ?: row["IMAGE_URL"]
      ?: row["Image Url"]
      ?: row["image"]
      ?: row.entries.firstOrNull {
        val norm = it.key.trim().lowercase().replace(" ", "_")
        norm == "image_url" || norm == "gambar_url" || norm == "url_gambar" || norm == "foto_url"
      }?.value
    return ImageUrlHelper.normalizeImageUrl(candidate?.toString())
  }

  fun parseMaintenanceRecords(rawList: List<Map<String, Any?>>?): List<MaintenanceRecord> =
    rawList.orEmpty().map { m ->
      MaintenanceRecord(
        recordId = m["record_id"]?.toString().orEmpty(),
        userId = m["user_id"]?.toString().orEmpty(),
        username = m["username"]?.toString().orEmpty(),
        unitLabel = m["unit_label"]?.toString().orEmpty(),
        brand = m["brand"]?.toString().orEmpty(),
        capacityPkBtu = m["capacity_pk_btu"]?.toString().orEmpty(),
        serviceType = m["service_type"]?.toString().orEmpty(),
        lastServiceDate = m["last_service_date"]?.toString().orEmpty(),
        nextScheduleDate = m["next_schedule_date"]?.toString().orEmpty(),
        technician = m["technician"]?.toString().orEmpty(),
        notes = m["notes"]?.toString().orEmpty(),
        status = m["status"]?.toString().orEmpty(),
      )
    }

  fun parseNotifications(rawList: List<Map<String, Any?>>?): List<AdminNotification> =
    rawList.orEmpty().map { m ->
      AdminNotification(
        notifId = m["notif_id"]?.toString().orEmpty(),
        targetRole = m["target_role"]?.toString().orEmpty(),
        title = m["title"]?.toString().orEmpty(),
        message = m["message"]?.toString().orEmpty(),
        orderType = m["order_type"]?.toString().orEmpty(),
        orderId = m["order_id"]?.toString().orEmpty(),
        isRead = m["is_read"],
        createdAt = m["created_at"]?.toString().orEmpty(),
      )
    }

  private fun readPhone(raw: Any?): String {
    val rawStr = when (raw) {
      null -> ""
      is Number -> runCatching { BigDecimal.valueOf(raw.toDouble()).toPlainString() }.getOrDefault(raw.toString())
      else -> raw.toString()
    }.trim().removePrefix("'")
    val formatted = PhoneNumberHelper.formatWithPlus62(rawStr)
    return formatted.ifBlank { rawStr }
  }

  fun parseCombinedOrders(response: GasResponse): List<OrderSummaryItem> {
    val all = mutableListOf<OrderSummaryItem>()
    response.cleaningOrders.orEmpty().forEach { m ->
      val acType = m["ac_type"]?.toString().orEmpty().trim()
      val baseSummary = "Cuci AC: ${m["cleaning_type"]} • ${m["ac_brand"]} (${m["ac_capacity"]})"
      val summary = if (acType.isNotBlank() && !baseSummary.contains(acType, ignoreCase = true)) {
        "$baseSummary • $acType"
      } else baseSummary
      all.add(
        OrderSummaryItem(
          orderId = m["order_id"]?.toString().orEmpty(),
          orderType = "CLEANING",
          clientName = m["client_name"]?.toString().orEmpty(),
          whatsapp = readPhone(m["whatsapp"]),
          fullAddress = m["full_address"]?.toString().orEmpty(),
          latitude = (m["latitude"] as? Number)?.toDouble() ?: 0.0,
          longitude = (m["longitude"] as? Number)?.toDouble() ?: 0.0,
          detailSummary = summary,
          status = m["status"]?.toString().orEmpty(),
          createdAt = m["created_at"]?.toString().orEmpty(),
          updatedAt = m["updated_at"]?.toString().orEmpty(),
        )
      )
    }
    response.serviceOrders.orEmpty().forEach { m ->
      val acType = m["ac_type"]?.toString().orEmpty().trim()
      val baseSummary = "Servis: ${m["ac_brand"]} (${m["ac_capacity"]}) • Keluhan: ${m["complaint"]}"
      val summary = if (acType.isNotBlank() && !baseSummary.contains(acType, ignoreCase = true)) {
        "$baseSummary • $acType"
      } else baseSummary
      all.add(
        OrderSummaryItem(
          orderId = m["order_id"]?.toString().orEmpty(),
          orderType = "SERVICE",
          clientName = m["client_name"]?.toString().orEmpty(),
          whatsapp = readPhone(m["whatsapp"]),
          fullAddress = m["full_address"]?.toString().orEmpty(),
          latitude = (m["latitude"] as? Number)?.toDouble() ?: 0.0,
          longitude = (m["longitude"] as? Number)?.toDouble() ?: 0.0,
          detailSummary = summary,
          status = m["status"]?.toString().orEmpty(),
          createdAt = m["created_at"]?.toString().orEmpty(),
          updatedAt = m["updated_at"]?.toString().orEmpty(),
        )
      )
    }
    response.bongkarPasangOrders.orEmpty().forEach { m ->
      val acType = m["ac_type"]?.toString().orEmpty().trim()
      val baseSummary = "Bongkar ${m["dismantle_brand"]} (${m["dismantle_capacity"]}) -> Pasang ${m["install_brand"]} (${m["install_condition"]}, ${m["install_capacity"]})"
      val summary = if (acType.isNotBlank() && !baseSummary.contains(acType, ignoreCase = true)) {
        "$baseSummary • $acType"
      } else baseSummary
      all.add(
        OrderSummaryItem(
          orderId = m["order_id"]?.toString().orEmpty(),
          orderType = "BONGKAR_PASANG",
          clientName = m["client_name"]?.toString().orEmpty(),
          whatsapp = readPhone(m["whatsapp"]),
          fullAddress = m["full_address"]?.toString().orEmpty(),
          latitude = (m["latitude"] as? Number)?.toDouble() ?: 0.0,
          longitude = (m["longitude"] as? Number)?.toDouble() ?: 0.0,
          detailSummary = summary,
          status = m["status"]?.toString().orEmpty(),
          createdAt = m["created_at"]?.toString().orEmpty(),
          updatedAt = m["updated_at"]?.toString().orEmpty(),
        )
      )
    }
    response.unitOrders.orEmpty().forEach { m ->
      all.add(
        OrderSummaryItem(
          orderId = m["order_id"]?.toString().orEmpty(),
          orderType = "UNIT_AC",
          clientName = m["client_name"]?.toString().orEmpty(),
          whatsapp = readPhone(m["whatsapp"]),
          fullAddress = m["full_address"]?.toString().orEmpty(),
          latitude = (m["latitude"] as? Number)?.toDouble() ?: 0.0,
          longitude = (m["longitude"] as? Number)?.toDouble() ?: 0.0,
          detailSummary = "Unit ${m["qty"]}x ${m["brand"]} ${m["model_name"]} (${m["scale"]})",
          status = m["status"]?.toString().orEmpty(),
          createdAt = m["created_at"]?.toString().orEmpty(),
          updatedAt = m["updated_at"]?.toString().orEmpty(),
        )
      )
    }
    return all.sortedByDescending { it.createdAt }
  }

  fun parseAcPdfReports(rawList: List<Map<String, Any?>>?): List<AcPdfReport> =
    rawList.orEmpty().map { m ->
      AcPdfReport(
        reportId = m["report_id"]?.toString().orEmpty(),
        clientUserId = m["client_user_id"]?.toString().orEmpty(),
        clientUsername = m["client_username"]?.toString().orEmpty(),
        title = m["title"]?.toString().orEmpty(),
        category = m["category"]?.toString().orEmpty(),
        notes = m["notes"]?.toString().orEmpty(),
        fileName = m["file_name"]?.toString().orEmpty(),
        fileSizeBytes = (m["file_size_bytes"] as? Number)?.toLong()
          ?: m["file_size_bytes"]?.toString()?.toLongOrNull()
          ?: 0L,
        driveFileId = m["drive_file_id"]?.toString().orEmpty(),
        fileUrl = m["file_url"]?.toString().orEmpty(),
        downloadUrl = m["download_url"]?.toString().orEmpty(),
        uploadedBy = m["uploaded_by"]?.toString().orEmpty(),
        createdAt = m["created_at"]?.toString().orEmpty(),
      )
    }

  fun parseClientOptions(rawList: List<Map<String, Any?>>?): List<ClientOption> =
    rawList.orEmpty().map { m ->
      ClientOption(
        userId = m["user_id"]?.toString().orEmpty(),
        username = m["username"]?.toString().orEmpty(),
        email = m["email"]?.toString().orEmpty(),
      )
    }

  suspend fun downloadPdfBytesFromUrl(url: String): Result<ByteArray> =
    withContext(Dispatchers.IO) {
      runCatching {
        val request = Request.Builder().url(url).get().build()
        okHttpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            throw IllegalStateException("HTTP ${response.code}")
          }
          val bytes = response.body?.bytes() ?: ByteArray(0)
          if (bytes.size < 4 || String(bytes.take(4).toByteArray()) != "%PDF") {
            throw IllegalStateException("Respons bukan file PDF langsung.")
          }
          bytes
        }
      }
    }
}
