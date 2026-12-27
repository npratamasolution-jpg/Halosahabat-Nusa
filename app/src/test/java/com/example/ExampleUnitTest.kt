package com.example

import com.example.data.CatalogReferenceData
import com.example.data.model.GasResponse
import com.example.data.remote.GasApiClient
import com.example.util.CurrencyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun catalogReferenceData_containsRequiredOptions() {
    assertTrue(CatalogReferenceData.worldAcBrands.contains("Daikin"))
    assertTrue(CatalogReferenceData.worldAcBrands.contains("Mitsubishi Electric"))
    assertTrue(CatalogReferenceData.cleaningServiceTypes.containsAll(listOf("Cuci AC Biasa", "Cuci AC Premium", "Cuci AC Overhaul")))
    assertTrue(CatalogReferenceData.acPipePkOptions.first() == "0.5 PK")
    assertTrue(CatalogReferenceData.acPipePkOptions.last() == "10 PK")
    assertTrue(CatalogReferenceData.drainPipeTypes.containsAll(listOf("Selang Fleksibel", "Pipa PVC", "Selang Air Biasa")))
  }

  @Test
  fun gasApiClient_parsesCatalogAndOrders() {
    val client = GasApiClient()
    val units = client.parseCatalogItems(
      listOf(
        mapOf(
          "unit_id" to "AC-RES-001",
          "brand" to "Daikin",
          "model_name" to "Flash Inverter",
          "scale" to "Residensial",
          "pk" to "1 PK",
          "btu" to "9.000 BTU/h",
          "price_balikpapan_idr" to 5200000,
        )
      )
    )
    assertEquals(1, units.size)
    assertEquals("Daikin", units.first().brand)
    assertEquals(5200000.0, units.first().priceBalikpapanIdr, 0.01)

    val combined = client.parseCombinedOrders(
      GasResponse(
        success = true,
        cleaningOrders = listOf(
          mapOf(
            "order_id" to "CLN-01",
            "client_name" to "Budi",
            "whatsapp" to "08123456789",
            "full_address" to "Balikpapan Baru",
            "latitude" to -1.24,
            "longitude" to 116.86,
            "cleaning_type" to "Cuci AC Premium",
            "ac_brand" to "Daikin",
            "ac_capacity" to "1 PK (9.000 BTU/h)",
            "status" to "MENUNGGU",
            "created_at" to "2026-12-16T05:00:00Z",
          )
        ),
      )
    )
    assertEquals(1, combined.size)
    assertEquals("CLN-01", combined.first().orderId)
  }

  @Test
  fun currencyFormatter_handlesZeroAndPositive() {
    assertEquals("Hubungi Admin", CurrencyFormatter.formatIdr(0.0))
    assertTrue(CurrencyFormatter.formatIdr(4500000.0).contains("4.500.000"))
  }

  @Test
  fun phoneNumberHelper_alwaysFormatsWithPlus62() {
    assertEquals("81234567890", com.example.util.PhoneNumberHelper.stripToLocalDigits("081234567890"))
    assertEquals("81234567890", com.example.util.PhoneNumberHelper.stripToLocalDigits("+6281234567890"))
    assertEquals("81234567890", com.example.util.PhoneNumberHelper.stripToLocalDigits("6281234567890"))
    assertEquals("81234567890", com.example.util.PhoneNumberHelper.stripToLocalDigits("'+6281234567890"))
    assertEquals("81234567890", com.example.util.PhoneNumberHelper.stripToLocalDigits("6281234567890.0"))
    assertEquals("81234567890", com.example.util.PhoneNumberHelper.stripToLocalDigits("6.28123456789E12"))
    assertEquals("+6281234567890", com.example.util.PhoneNumberHelper.formatWithPlus62("081234567890"))
    assertEquals("+6281234567890", com.example.util.PhoneNumberHelper.formatWithPlus62("81234567890"))
    assertEquals("", com.example.util.PhoneNumberHelper.formatWithPlus62("0"))
  }

  @Test
  fun dateTimeFormatterHelper_convertsUtcToLocalTimezone() {
    val previousTz = java.util.TimeZone.getDefault()
    try {
      java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Makassar")) // UTC+8
      val formatted = com.example.util.DateTimeFormatterHelper.formatLocalDateTime("2026-12-16T05:30:00.000Z")
      assertTrue("Expected local WITA time 13:30, got: $formatted", formatted.contains("16") && formatted.contains("13:30"))

      val localFormatted = com.example.util.DateTimeFormatterHelper.formatLocalDateTime("2026-12-16 14:45")
      assertTrue("Expected 14:45, got: $localFormatted", localFormatted.contains("14:45"))
    } finally {
      java.util.TimeZone.setDefault(previousTz)
    }
  }

  @Test
  fun maintenanceScheduleHelper_onlyUsesCompletedCleaningOrdersAndAddsThreeMonths() {
    val previousTz = java.util.TimeZone.getDefault()
    try {
      java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Makassar"))
      val orders = listOf(
        // Completed SERVICE (must be ignored)
        com.example.data.model.OrderSummaryItem(
          orderId = "SRV-01",
          orderType = "SERVICE",
          clientName = "Andi",
          whatsapp = "+6281234567890",
          fullAddress = "Balikpapan",
          latitude = 0.0,
          longitude = 0.0,
          detailSummary = "Servis: Daikin (1 PK)",
          status = "SELESAI",
          createdAt = "2026-12-18 10:00",
        ),
        // Non-completed CLEANING (must be ignored)
        com.example.data.model.OrderSummaryItem(
          orderId = "CLN-PENDING",
          orderType = "CLEANING",
          clientName = "Budi",
          whatsapp = "+6281234567891",
          fullAddress = "Balikpapan",
          latitude = 0.0,
          longitude = 0.0,
          detailSummary = "Cuci AC: Cuci AC Premium • Panasonic (1 PK)",
          status = "DIPROSES",
          createdAt = "2026-12-18 11:00",
        ),
        // Earlier completed CLEANING
        com.example.data.model.OrderSummaryItem(
          orderId = "CLN-OLD",
          orderType = "CLEANING",
          clientName = "Citra",
          whatsapp = "+6281234567892",
          fullAddress = "Balikpapan",
          latitude = 0.0,
          longitude = 0.0,
          detailSummary = "Cuci AC: Cuci AC Biasa • Gree (0.5 PK)",
          status = "SELESAI",
          createdAt = "2026-10-05 09:00",
        ),
        // Latest completed CLEANING (Nov 30 -> clamps to Feb 28)
        com.example.data.model.OrderSummaryItem(
          orderId = "CLN-LATEST",
          orderType = "CLEANING",
          clientName = "Dina",
          whatsapp = "+6281234567893",
          fullAddress = "Balikpapan",
          latitude = 0.0,
          longitude = 0.0,
          detailSummary = "Cuci AC: Cuci AC Premium • Daikin (1.5 PK)",
          status = "SELESAI",
          createdAt = "2026-11-28 09:00",
          updatedAt = "2026-11-30 15:00",
        ),
      )

      val records = com.example.util.MaintenanceScheduleHelper.deriveFromCompletedCleaningOrders(orders)
      assertEquals(2, records.size)
      assertEquals("MNT-CLN-LATEST", records.first().recordId)
      assertEquals("Daikin", records.first().brand)
      assertEquals("Cuci AC Premium", records.first().serviceType)
      assertTrue("Expected 30 Nov 2026, got: ${records.first().lastServiceDate}", records.first().lastServiceDate.contains("30") && records.first().lastServiceDate.contains("2026"))
      assertTrue("Expected 28 Feb 2027, got: ${records.first().nextScheduleDate}", records.first().nextScheduleDate.contains("28") && records.first().nextScheduleDate.contains("2027"))
    } finally {
      java.util.TimeZone.setDefault(previousTz)
    }
  }
}
