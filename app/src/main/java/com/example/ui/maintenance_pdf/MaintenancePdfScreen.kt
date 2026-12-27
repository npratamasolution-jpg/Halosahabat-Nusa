package com.example.ui.maintenance_pdf

import androidx.compose.runtime.Composable
import com.example.data.model.AcPdfReport
import com.example.ui.reports.MyReportsScreen
import com.example.ui.viewmodel.MainUiState
import java.io.File

/**
 * Folder & layar khusus dokumen PDF **Kartu Maintenance AC**.
 * Terpisah sepenuhnya dari menu Laporan AC Client / Laporan AC Saya
 * (baik di folder aplikasi, state, sheet Google Spreadsheet, maupun folder Google Drive).
 */
@Composable
fun MaintenancePdfScreen(
  uiState: MainUiState,
  onRefresh: () -> Unit,
  onUploadPdf: (
    title: String,
    category: String,
    notes: String,
    clientUserId: String,
    clientUsername: String,
    fileName: String,
    pdfBytes: ByteArray,
    onSuccess: () -> Unit,
  ) -> Unit,
  onPreviewPdf: (AcPdfReport, (File) -> Unit) -> Unit,
  onDownloadPdf: (AcPdfReport) -> Unit,
  onDeleteDocument: (String) -> Unit,
) {
  MyReportsScreen(
    uiState = uiState,
    onRefresh = onRefresh,
    onUploadPdf = onUploadPdf,
    onPreviewPdf = onPreviewPdf,
    onDownloadPdf = onDownloadPdf,
    onDeleteReport = onDeleteDocument,
    screenTitle = "Kartu Maintenance AC",
    screenSubtitle = if (uiState.isAdmin) {
      "Upload dan kelola dokumen PDF Kartu Maintenance (folder terpisah)"
    } else {
      "Dokumen PDF Kartu Maintenance dari Admin — Preview & Download"
    },
    emptyTitle = if (uiState.isAdmin) {
      "Belum ada PDF Kartu Maintenance"
    } else {
      "Belum ada PDF Kartu Maintenance dari Admin"
    },
    emptySubtitle = if (uiState.isAdmin) {
      "Tekan tombol Tambahkan untuk mengunggah file PDF Kartu Maintenance ke folder khusus."
    } else {
      "File PDF Kartu Maintenance yang diunggah Admin akan tampil di sini untuk di-preview dan di-download."
    },
    defaultCategory = "Kartu Maintenance AC",
    uploadDialogTitle = "Tambahkan PDF Kartu Maintenance",
    documents = uiState.maintenancePdfDocs,
    isUploading = uiState.isUploadingMaintenancePdf,
    backendNeedsUpdate = uiState.maintenanceDocsBackendNeedsUpdate,
    categories = listOf(
      "Kartu Maintenance AC",
      "Cleaning AC Berkala",
      "Servis AC Berkala",
      "Maintenance Tahunan",
    ),
    titleTestTag = "maintenance_pdf_screen_title",
    refreshButtonTestTag = "maintenance_pdf_refresh_button",
    addButtonTestTag = "add_maintenance_pdf_button",
    backendOutdatedText = "Server Google Apps Script perlu diperbarui & di-Deploy ulang dengan file Code.gs terbaru agar folder khusus Kartu Maintenance PDF aktif.",
  )
}
