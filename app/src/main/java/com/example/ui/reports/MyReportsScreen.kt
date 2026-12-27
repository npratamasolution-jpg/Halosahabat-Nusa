package com.example.ui.reports

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AcPdfReport
import com.example.data.model.ClientOption
import com.example.ui.viewmodel.MainUiState
import com.example.util.PdfFileHelper
import com.example.util.PickedPdfFile
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyReportsScreen(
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
  onDeleteReport: (String) -> Unit,
  screenTitle: String? = null,
  screenSubtitle: String? = null,
  emptyTitle: String? = null,
  emptySubtitle: String? = null,
  defaultCategory: String = "Cleaning AC",
  uploadDialogTitle: String? = null,
  documents: List<AcPdfReport> = uiState.acPdfReports,
  isUploading: Boolean = uiState.isUploadingReport,
  backendNeedsUpdate: Boolean = uiState.reportsBackendNeedsUpdate,
  categories: List<String> = listOf("Cleaning AC", "Servis AC", "Bongkar Pasang", "Laporan Unit AC"),
  titleTestTag: String = "reports_screen_title",
  refreshButtonTestTag: String = "reports_refresh_button",
  addButtonTestTag: String = "add_ac_report_pdf_button",
  backendOutdatedText: String = "Server Google Apps Script perlu diperbarui & di-Deploy ulang dengan file Code.gs terbaru agar fitur upload, preview, dan download PDF Laporan AC aktif.",
) {
  var showUploadDialog by remember { mutableStateOf(false) }
  var previewTarget by remember { mutableStateOf<Pair<AcPdfReport, File>?>(null) }

  val resolvedTitle = screenTitle ?: if (uiState.isAdmin) "Laporan AC Client" else "Laporan AC Saya"
  val resolvedSubtitle = screenSubtitle ?: if (uiState.isAdmin) {
    "Upload dan kelola dokumen laporan PDF AC untuk client"
  } else {
    "Dokumen laporan AC (PDF) dari Admin — Preview & Download"
  }
  val resolvedEmptyTitle = emptyTitle ?: if (uiState.isAdmin) {
    "Belum ada laporan PDF client"
  } else {
    "Belum ada laporan PDF dari Admin"
  }
  val resolvedEmptySubtitle = emptySubtitle ?: if (uiState.isAdmin) {
    "Tekan tombol Tambahkan untuk mengunggah dokumen laporan PDF AC untuk client."
  } else {
    "File laporan PDF hasil pengerjaan dari Admin akan tampil di sini untuk di-preview dan di-download."
  }

  PullToRefreshBox(
    isRefreshing = uiState.isRefreshingAll,
    onRefresh = onRefresh,
    indicator = {},
    modifier = Modifier.fillMaxSize(),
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
          Text(
            text = resolvedTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag(titleTestTag),
          )
          Text(
            text = resolvedSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onRefresh,
            modifier = Modifier.testTag(refreshButtonTestTag),
          ) {
            Icon(Icons.Filled.Refresh, contentDescription = "Segarkan $resolvedTitle")
          }
          if (uiState.isAdmin) {
            Spacer(modifier = Modifier.width(4.dp))
            Button(
              onClick = { showUploadDialog = true },
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
              modifier = Modifier.testTag(addButtonTestTag),
            ) {
              Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Tambahkan $resolvedTitle",
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text("Tambahkan")
            }
          }
        }
      }
    }

    if (backendNeedsUpdate) {
      item {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = backendOutdatedText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    }

    if (documents.isEmpty()) {
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
              imageVector = Icons.Filled.PictureAsPdf,
              contentDescription = "Belum Ada Laporan PDF",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(44.dp),
            )
            Text(
              text = resolvedEmptyTitle,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = resolvedEmptySubtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (uiState.isAdmin) {
              Button(onClick = { showUploadDialog = true }) {
                Text(if (uploadDialogTitle != null) "Tambahkan PDF" else "Tambahkan Laporan PDF")
              }
            } else {
              OutlinedButton(onClick = onRefresh) {
                Text("Muat Ulang")
              }
            }
          }
        }
      }
    } else {
      items(documents, key = { it.reportId }) { report ->
        PdfReportCard(
          report = report,
          isAdmin = uiState.isAdmin,
          isLoading = uiState.isLoading,
          onPreview = {
            onPreviewPdf(report) { file ->
              previewTarget = report to file
            }
          },
          onDownload = { onDownloadPdf(report) },
          onDelete = { onDeleteReport(report.reportId) },
        )
      }
    }
    }
  }

  if (showUploadDialog && uiState.isAdmin) {
    UploadAcReportPdfDialog(
      clients = uiState.clientOptions,
      isUploading = isUploading,
      dialogTitle = uploadDialogTitle ?: "Tambahkan Laporan PDF Client",
      defaultCategory = defaultCategory,
      categories = categories,
      onDismiss = { showUploadDialog = false },
      onUpload = { title, category, notes, clientId, clientName, fileName, bytes ->
        onUploadPdf(title, category, notes, clientId, clientName, fileName, bytes) {
          showUploadDialog = false
        }
      },
    )
  }

  previewTarget?.let { (report, file) ->
    PdfPreviewDialog(
      report = report,
      pdfFile = file,
      onDismiss = { previewTarget = null },
      onDownload = { onDownloadPdf(report) },
    )
  }
}

@Composable
private fun PdfReportCard(
  report: AcPdfReport,
  isAdmin: Boolean,
  isLoading: Boolean,
  onPreview: () -> Unit,
  onDownload: () -> Unit,
  onDelete: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("pdf_report_card_${report.reportId}"),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.PictureAsPdf,
            contentDescription = "Dokumen PDF",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(26.dp),
          )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (report.category.isNotBlank()) {
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp),
              ) {
                Text(
                  text = report.category,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
            }
            if (isAdmin && report.clientUsername.isNotBlank()) {
              Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
              ) {
                Text(
                  text = "Client: ${report.clientUsername}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
            }
          }
          Text(
            text = report.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${report.fileName} • ${formatFileSize(report.fileSizeBytes)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (report.notes.isNotBlank()) {
        Text(
          text = report.notes,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = report.createdAt.take(16).replace("T", " "),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedButton(
            onClick = onPreview,
            enabled = !isLoading,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.testTag("preview_pdf_${report.reportId}"),
          ) {
            Icon(Icons.Filled.Visibility, contentDescription = "Preview PDF", modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Preview", style = MaterialTheme.typography.labelMedium)
          }

          Button(
            onClick = onDownload,
            enabled = !isLoading,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.testTag("download_pdf_${report.reportId}"),
          ) {
            Icon(Icons.Filled.Download, contentDescription = "Download PDF", modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Download", style = MaterialTheme.typography.labelMedium)
          }

          if (isAdmin) {
            IconButton(
              onClick = onDelete,
              modifier = Modifier.testTag("delete_pdf_${report.reportId}"),
            ) {
              Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = "Hapus Laporan PDF",
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun UploadAcReportPdfDialog(
  clients: List<ClientOption>,
  isUploading: Boolean,
  dialogTitle: String = "Tambahkan Laporan PDF Client",
  defaultCategory: String = "Cleaning AC",
  categories: List<String> = listOf("Cleaning AC", "Servis AC", "Bongkar Pasang", "Laporan Unit AC"),
  onDismiss: () -> Unit,
  onUpload: (
    title: String,
    category: String,
    notes: String,
    clientUserId: String,
    clientUsername: String,
    fileName: String,
    pdfBytes: ByteArray,
  ) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var title by remember { mutableStateOf("") }
  var category by remember(defaultCategory, categories) {
    mutableStateOf(if (defaultCategory in categories) defaultCategory else categories.first())
  }
  var notes by remember { mutableStateOf("") }
  var selectedClientId by remember { mutableStateOf("ALL") }
  var selectedClientName by remember { mutableStateOf("Semua Client") }
  var pickedPdf by remember { mutableStateOf<PickedPdfFile?>(null) }
  var pickError by remember { mutableStateOf<String?>(null) }

  val pdfPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        PdfFileHelper.readPdfFromUri(context, uri).fold(
          onSuccess = { picked ->
            pickedPdf = picked
            val autoTitle = picked.fileName
              .replace(Regex("(?i)\\.pdf$"), "")
              .trim()
            if (autoTitle.isNotBlank()) {
              title = autoTitle
            }
            pickError = null
          },
          onFailure = { err ->
            pickError = err.message ?: "Gagal membaca file PDF."
          },
        )
      }
    }
  }

  AlertDialog(
    onDismissRequest = { if (!isUploading) onDismiss() },
    title = {
      Text(dialogTitle, fontWeight = FontWeight.Bold)
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Pilih Client Tujuan",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          item {
            FilterChip(
              selected = selectedClientId == "ALL",
              onClick = {
                selectedClientId = "ALL"
                selectedClientName = "Semua Client"
              },
              label = { Text("Semua Client") },
            )
          }
          items(clients, key = { it.userId }) { c ->
            FilterChip(
              selected = selectedClientId == c.userId,
              onClick = {
                selectedClientId = c.userId
                selectedClientName = c.username
              },
              label = { Text(c.username) },
            )
          }
        }

        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Judul Laporan") },
          placeholder = { Text("Contoh: Laporan Cleaning AC Gedung A") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("upload_pdf_title_input"),
        )

        Text(
          text = "Kategori Laporan",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(categories) { cat ->
            FilterChip(
              selected = category == cat,
              onClick = { category = cat },
              label = { Text(cat) },
            )
          }
        }

        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Catatan (Opsional)") },
          maxLines = 3,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("upload_pdf_notes_input"),
        )

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = !isUploading) {
              pdfPickerLauncher.launch(arrayOf("application/pdf"))
            }
            .testTag("pick_pdf_file_button"),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.UploadFile,
              contentDescription = "Pilih File PDF",
              tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = pickedPdf?.fileName ?: "Pilih File PDF dari Perangkat",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = pickedPdf?.let { formatFileSize(it.bytes.size.toLong()) }
                  ?: "Format .pdf (maks. 15 MB)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        if (!pickError.isNullOrBlank()) {
          Text(
            text = pickError.orEmpty(),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val file = pickedPdf
          if (title.isBlank()) {
            pickError = "Judul laporan wajib diisi."
            return@Button
          }
          if (file == null) {
            pickError = "Silakan pilih file PDF terlebih dahulu."
            return@Button
          }
          onUpload(
            title.trim(),
            category,
            notes.trim(),
            selectedClientId,
            selectedClientName,
            file.fileName,
            file.bytes,
          )
        },
        enabled = !isUploading,
        modifier = Modifier.testTag("confirm_upload_pdf_button"),
      ) {
        if (isUploading) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(modifier = Modifier.width(6.dp))
        }
        Text("Upload PDF")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        enabled = !isUploading,
      ) {
        Text("Batal")
      }
    },
  )
}

@Composable
private fun PdfPreviewDialog(
  report: AcPdfReport,
  pdfFile: File,
  onDismiss: () -> Unit,
  onDownload: () -> Unit,
) {
  var pages by remember(pdfFile.absolutePath) { mutableStateOf<List<Bitmap>>(emptyList()) }
  var renderError by remember(pdfFile.absolutePath) { mutableStateOf<String?>(null) }

  DisposableEffect(pdfFile.absolutePath) {
    val job = kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
      val result = withContext(Dispatchers.IO) {
        runCatching {
          val rendered = mutableListOf<Bitmap>()
          ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
              for (i in 0 until renderer.pageCount) {
                renderer.openPage(i).use { page ->
                  val targetW = 1080
                  val targetH = ((targetW.toFloat() / page.width.coerceAtLeast(1)) * page.height)
                    .toInt()
                    .coerceAtLeast(1)
                  val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                  bmp.eraseColor(Color.WHITE)
                  page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                  rendered.add(bmp)
                }
              }
            }
          }
          rendered.toList()
        }
      }
      result.fold(
        onSuccess = { pages = it },
        onFailure = { renderError = it.message ?: "Gagal merender halaman PDF." },
      )
    }
    onDispose {
      job.cancel()
      pages.forEach { if (!it.isRecycled) it.recycle() }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier
        .fillMaxSize()
        .padding(12.dp),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = report.title,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${report.fileName} (${pages.size} halaman)",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = onDownload,
              modifier = Modifier.testTag("preview_download_pdf_button"),
            ) {
              Icon(Icons.Filled.Download, contentDescription = "Download PDF")
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("preview_close_pdf_button"),
            ) {
              Icon(Icons.Filled.Close, contentDescription = "Tutup Preview")
            }
          }
        }

        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
          contentAlignment = Alignment.Center,
        ) {
          when {
            renderError != null -> {
              Text(
                text = renderError.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(16.dp),
              )
            }
            pages.isEmpty() -> {
              CircularProgressIndicator()
            }
            else -> {
              LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                itemsIndexed(pages) { index, bmp ->
                  Card(
                    shape = RoundedCornerShape(10.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Column {
                      Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Halaman ${index + 1}",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                          .fillMaxWidth()
                          .aspectRatio(bmp.width.toFloat() / bmp.height.coerceAtLeast(1)),
                      )
                      Text(
                        text = "Halaman ${index + 1} / ${pages.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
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
}

private fun formatFileSize(bytes: Long): String {
  if (bytes <= 0L) return "PDF"
  val kb = bytes / 1024.0
  return if (kb < 1024.0) "${kb.toInt().coerceAtLeast(1)} KB"
  else String.format(java.util.Locale.US, "%.1f MB", kb / 1024.0)
}
