package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AcCatalogUnit
import com.example.data.model.AcPdfReport
import com.example.data.model.AdminNotification
import com.example.data.model.CartItem
import com.example.data.model.ClientOption
import com.example.data.model.LiveInternetNewsItem
import com.example.data.model.MaintenanceRecord
import com.example.data.model.MaterialItemInput
import com.example.data.model.OrderSummaryItem
import com.example.data.model.SlideshowAd
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.AppSettingsState
import com.example.data.remote.GasApiClient
import com.example.data.repository.HaloNusaRepository
import com.example.sync.BackgroundSyncScheduler
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.ThemeAppearanceMode
import com.example.util.MaintenanceScheduleHelper
import com.example.util.NetworkMonitor
import com.example.util.NotificationHelper
import com.example.util.PdfFileHelper
import com.example.util.PhoneNumberHelper
import com.example.util.ProfilePhotoHelper
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class AuthStep {
  LOGIN,
  REGISTER,
  VERIFY_OTP,
  RESET_PASSWORD,
}

data class MainUiState(
  val settings: AppSettingsState = AppSettingsState(),
  val authStep: AuthStep = AuthStep.LOGIN,
  val failedLoginCount: Int = 0,
  val showForgotPassword: Boolean = false,
  val pendingVerificationIdentifier: String = "",
  val pendingVerificationEmail: String = "",
  val isLoading: Boolean = false,
  val isRefreshingAll: Boolean = false,
  val isSyncingInternet: Boolean = false,
  val isOnline: Boolean = true,
  val isUploadingReport: Boolean = false,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
  val searchQuery: String = "",
  val selectedCatalogScale: String = "Semua",
  val slideshowAds: List<SlideshowAd> = emptyList(),
  val lastMaintenance: MaintenanceRecord? = null,
  val nextMaintenance: MaintenanceRecord? = null,
  val catalogUnits: List<AcCatalogUnit> = emptyList(),
  val liveInternetNews: List<LiveInternetNewsItem> = emptyList(),
  val maintenanceCards: List<MaintenanceRecord> = emptyList(),
  val acPdfReports: List<AcPdfReport> = emptyList(),
  val maintenancePdfDocs: List<AcPdfReport> = emptyList(),
  val isUploadingMaintenancePdf: Boolean = false,
  val clientOptions: List<ClientOption> = emptyList(),
  val reportsBackendNeedsUpdate: Boolean = false,
  val maintenanceDocsBackendNeedsUpdate: Boolean = false,
  val myOrders: List<OrderSummaryItem> = emptyList(),
  val adminOrders: List<OrderSummaryItem> = emptyList(),
  val notifications: List<AdminNotification> = emptyList(),
  val unreadNotificationCount: Int = 0,
  val cartItems: List<CartItem> = emptyList(),
  val lastSyncLabel: String = "",
) {
  val isLoggedIn: Boolean
    get() = settings.sessionToken.isNotBlank() && settings.user.username.isNotBlank()

  val isAdmin: Boolean
    get() = settings.user.role.equals("ADMIN", ignoreCase = true)

  val totalCartUnitsCount: Int
    get() = cartItems.sumOf { it.quantity }

  val activeOrdersCount: Int
    get() = myOrders.count { !it.status.equals("SELESAI", ignoreCase = true) }

  val totalCartBadgeCount: Int
    get() = cartItems.sumOf { it.quantity } + activeOrdersCount
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

  private val prefs = AppPreferences(application.applicationContext)
  private val apiClient = GasApiClient()
  private val repository = HaloNusaRepository(apiClient, prefs)

  private val _uiState = MutableStateFlow(
    MainUiState(isOnline = NetworkMonitor.isCurrentlyOnline(application.applicationContext))
  )
  val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

  private var pollingJob: Job? = null
  private var menuSyncJob: Job? = null
  private val notifiedIds = mutableSetOf<String>()
  private var loadedNotifiedUserId: String = ""
  private var hasAlertedIncompleteProfileThisRun: Boolean = false
  private var lastForegroundSyncAtMs: Long = 0L
  private val syncMutex = Mutex()
  private var remoteNotifications: List<AdminNotification> = emptyList()
  private var localOrderNotifications: List<AdminNotification> = emptyList()
  private var serverMaintenanceCards: List<MaintenanceRecord> = emptyList()

  companion object {
    const val PROFILE_INCOMPLETE_NOTIF_ID = "LOCAL-COMPLETE-PROFILE"
    const val AUTO_SYNC_INTERVAL_MS = 15_000L
    const val FOREGROUND_SYNC_DEBOUNCE_MS = 2_000L
    const val BACKGROUND_CATCHUP_DELAY_SEC = 60L
  }

  init {
    observeNetworkStatus()
    observeSettings()
    refreshLiveInternetNews()
  }

  fun missingProfileFields(settings: AppSettingsState = _uiState.value.settings): List<String> = buildList {
    val hasLocalPhoto = settings.profilePhotoPath.isNotBlank() && File(settings.profilePhotoPath).exists()
    val hasDrivePhoto = settings.user.photoUrl.isNotBlank()
    if (!hasLocalPhoto && !hasDrivePhoto) {
      add("Foto Profil")
    }
    if (!PhoneNumberHelper.isValidIndonesiaNumber(settings.user.whatsapp)) {
      add("No WhatsApp (+62)")
    }
    if (settings.user.defaultAddress.isBlank()) {
      add("Alamat Default")
    }
  }

  private fun buildProfileIncompleteNotification(settings: AppSettingsState): AdminNotification? {
    val missing = missingProfileFields(settings)
    if (missing.isEmpty()) return null
    return AdminNotification(
      notifId = PROFILE_INCOMPLETE_NOTIF_ID,
      targetRole = settings.user.role,
      title = "Lengkapi Data Akun Saya",
      message = "Data berikut belum lengkap: ${missing.joinToString(", ")}. Buka menu Akun Saya untuk melengkapinya.",
      orderType = "PROFILE",
      orderId = "AKUN-SAYA",
      isRead = false,
      createdAt = "Wajib dilengkapi",
    )
  }

  private fun applyMergedNotifications(triggerProfileSystemAlert: Boolean) {
    val state = _uiState.value
    val isLoggedIn = state.isLoggedIn
    if (!isLoggedIn) {
      _uiState.update { it.copy(notifications = emptyList(), unreadNotificationCount = 0) }
      NotificationHelper.cancelNotification(getApplication(), PROFILE_INCOMPLETE_NOTIF_ID.hashCode())
      return
    }
    val profileNotif = buildProfileIncompleteNotification(state.settings)
    val mergedRemote = remoteNotifications.filterNot { it.notifId == PROFILE_INCOMPLETE_NOTIF_ID }
    val merged = buildList {
      if (profileNotif != null) {
        add(profileNotif)
      } else {
        NotificationHelper.cancelNotification(getApplication(), PROFILE_INCOMPLETE_NOTIF_ID.hashCode())
      }
      addAll(localOrderNotifications)
      addAll(mergedRemote)
    }
    val unread = merged.count { !it.readFlag }
    _uiState.update { it.copy(notifications = merged, unreadNotificationCount = unread) }

    if (profileNotif != null && triggerProfileSystemAlert && state.settings.notificationsEnabled) {
      if (!hasAlertedIncompleteProfileThisRun) {
        hasAlertedIncompleteProfileThisRun = true
        NotificationHelper.showOrderNotification(
          context = getApplication(),
          id = PROFILE_INCOMPLETE_NOTIF_ID.hashCode(),
          title = profileNotif.title,
          message = profileNotif.message,
        )
        val userId = state.settings.user.userId
        if (userId.isNotBlank()) {
          viewModelScope.launch {
            prefs.setLastProfileAlertTime(userId, System.currentTimeMillis())
          }
        }
      }
    }
  }

  private fun nowFormatted(): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())

  private fun recordNewOrderForCartAndNotify(
    orderId: String,
    orderType: String,
    orderLabel: String,
    clientName: String,
    whatsapp: String,
    fullAddress: String,
    latitude: Double,
    longitude: Double,
    detailSummary: String,
    status: String = "MENUNGGU",
  ) {
    val timestamp = nowFormatted()
    val summaryItem = OrderSummaryItem(
      orderId = orderId,
      orderType = orderType,
      clientName = clientName,
      whatsapp = whatsapp,
      fullAddress = fullAddress,
      latitude = latitude,
      longitude = longitude,
      detailSummary = detailSummary,
      status = status,
      createdAt = timestamp,
    )
    _uiState.update { state ->
      val deduped = state.myOrders.filterNot { it.orderType == orderType && it.orderId == orderId }
      state.copy(myOrders = listOf(summaryItem) + deduped)
    }

    val notif = AdminNotification(
      notifId = "LOCAL-ORD-$orderType-$orderId-${System.currentTimeMillis()}",
      targetRole = _uiState.value.settings.user.role,
      title = "Status Order: $orderLabel",
      message = "Order $orderId ($detailSummary) telah disimpan. Status saat ini: $status.",
      orderType = orderType,
      orderId = orderId,
      isRead = false,
      createdAt = timestamp,
    )
    localOrderNotifications = (listOf(notif) + localOrderNotifications).take(30)
    applyMergedNotifications(triggerProfileSystemAlert = false)

    if (_uiState.value.settings.notificationsEnabled) {
      NotificationHelper.showOrderNotification(
        context = getApplication(),
        id = notif.notifId.hashCode(),
        title = notif.title,
        message = notif.message,
      )
    }
  }

  private fun observeNetworkStatus() {
    viewModelScope.launch {
      NetworkMonitor.observeOnlineStatus(getApplication()).collect { online ->
        val wasOffline = !_uiState.value.isOnline
        _uiState.update { it.copy(isOnline = online) }
        if (online && wasOffline && _uiState.value.isLoggedIn) {
          refreshAllData(showFeedback = false)
        }
      }
    }
  }

  private fun observeSettings() {
    viewModelScope.launch {
      prefs.settingsFlow.collect { settings ->
        val wasLoggedIn = _uiState.value.isLoggedIn
        _uiState.update { state ->
          state.copy(
            settings = settings,
            lastSyncLabel = if (state.lastSyncLabel.isBlank()) settings.lastSyncLabel else state.lastSyncLabel,
          )
        }
        val nowLoggedIn = settings.sessionToken.isNotBlank() && settings.user.username.isNotBlank()
        if (nowLoggedIn && !wasLoggedIn) {
          val userId = settings.user.userId
          if (userId != loadedNotifiedUserId) {
            notifiedIds.clear()
            notifiedIds.addAll(prefs.getNotifiedIds(userId))
            loadedNotifiedUserId = userId
          }
          hasAlertedIncompleteProfileThisRun = false
          if (settings.notificationsEnabled) {
            BackgroundSyncScheduler.schedulePeriodicSync(getApplication())
          }
          applyMergedNotifications(triggerProfileSystemAlert = true)
          refreshAllData(showFeedback = false)
          startPollingLoop()
        } else if (!nowLoggedIn && wasLoggedIn) {
          pollingJob?.cancel()
          BackgroundSyncScheduler.cancelAllSync(getApplication())
          notifiedIds.clear()
          loadedNotifiedUserId = ""
          hasAlertedIncompleteProfileThisRun = false
          remoteNotifications = emptyList()
          localOrderNotifications = emptyList()
          applyMergedNotifications(triggerProfileSystemAlert = false)
        } else if (nowLoggedIn) {
          applyMergedNotifications(triggerProfileSystemAlert = false)
        }
      }
    }
  }

  fun onAppForegrounded() {
    val state = _uiState.value
    if (!state.isLoggedIn) return
    if (state.settings.notificationsEnabled) {
      BackgroundSyncScheduler.schedulePeriodicSync(getApplication())
    }
    val now = System.currentTimeMillis()
    if (now - lastForegroundSyncAtMs >= FOREGROUND_SYNC_DEBOUNCE_MS) {
      refreshAllData(showFeedback = false)
    }
    if (pollingJob?.isActive != true) {
      startPollingLoop()
    }
  }

  fun onAppBackgrounded() {
    val state = _uiState.value
    if (!state.isLoggedIn) return
    if (state.settings.notificationsEnabled) {
      BackgroundSyncScheduler.schedulePeriodicSync(getApplication())
      BackgroundSyncScheduler.enqueueImmediateSync(
        context = getApplication(),
        initialDelaySeconds = BACKGROUND_CATCHUP_DELAY_SEC,
      )
    }
  }

  private fun startPollingLoop() {
    pollingJob?.cancel()
    pollingJob = viewModelScope.launch {
      while (isActive) {
        val intervalMs = (_uiState.value.settings.pollingIntervalSec.coerceIn(10, 300) * 1000L)
        delay(intervalMs)
        val actuallyOnline = NetworkMonitor.checkInternetReachability(
          context = getApplication(),
          forceProbe = !_uiState.value.isOnline,
        )
        val wasOffline = !_uiState.value.isOnline
        if (_uiState.value.isOnline != actuallyOnline) {
          _uiState.update { it.copy(isOnline = actuallyOnline) }
        }
        val state = _uiState.value
        if (state.isLoggedIn && actuallyOnline && state.settings.gasWebAppUrl.isNotBlank()) {
          if (wasOffline || (menuSyncJob?.isActive != true && !syncMutex.isLocked)) {
            syncAuthenticatedDataInternal()
          }
        }
      }
    }
  }

  private suspend fun pollNotificationsAndDashboard() {
    val userId = _uiState.value.settings.user.userId
    if (userId.isNotBlank()) {
      val persisted = prefs.getNotifiedIds(userId)
      notifiedIds.addAll(persisted)
      loadedNotifiedUserId = userId
    }
    repository.fetchNotifications().onSuccess { notifs ->
      remoteNotifications = notifs
      val unreadNew = notifs.filter { !it.readFlag && it.notifId !in notifiedIds }
      if (_uiState.value.settings.notificationsEnabled && unreadNew.isNotEmpty()) {
        unreadNew.asReversed().forEachIndexed { index, item ->
          NotificationHelper.showOrderNotification(
            context = getApplication(),
            id = item.notifId.hashCode(),
            title = item.title,
            message = item.message,
            postSummary = index == unreadNew.lastIndex,
          )
        }
      }
      if (unreadNew.isNotEmpty()) {
        val newIds = unreadNew.map { it.notifId }.toSet()
        notifiedIds.addAll(newIds)
        if (userId.isNotBlank()) {
          prefs.addNotifiedIds(userId, newIds)
        }
      }
    }
    applyMergedNotifications(triggerProfileSystemAlert = true)
  }

  fun clearMessages() {
    _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
  }

  fun setAuthStep(step: AuthStep) {
    _uiState.update { it.copy(authStep = step, errorMessage = null, statusMessage = null) }
  }

  fun updateSearchQuery(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
  }

  fun selectCatalogScale(scale: String) {
    _uiState.update { it.copy(selectedCatalogScale = scale) }
    if (_uiState.value.settings.gasWebAppUrl.isNotBlank()) {
      viewModelScope.launch {
        repository.fetchCatalog(scale, _uiState.value.searchQuery).onSuccess { units ->
          _uiState.update { it.copy(catalogUnits = units) }
        }
      }
    }
  }

  fun saveGasWebAppUrl(url: String, testImmediately: Boolean = true) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
      prefs.saveGasWebAppUrl(url)
      if (testImmediately && url.isNotBlank()) {
        repository.testConnection(url).fold(
          onSuccess = { resp ->
            _uiState.update {
              it.copy(
                isLoading = false,
                statusMessage = if (resp.success) "Terhubung ke Google Apps Script (${resp.timestamp})" else resp.message,
                errorMessage = if (!resp.success) resp.message else null,
              )
            }
          },
          onFailure = { err ->
            _uiState.update {
              it.copy(isLoading = false, errorMessage = err.message ?: "Gagal terhubung ke Apps Script.")
            }
          },
        )
      } else {
        _uiState.update { it.copy(isLoading = false, statusMessage = "URL Web App disimpan.") }
      }
    }
  }

  fun saveTheme(style: AppThemeStyle, mode: ThemeAppearanceMode) {
    viewModelScope.launch {
      prefs.saveTheme(style, mode)
    }
  }

  fun savePollingAndNotifications(intervalSec: Int, enabled: Boolean) {
    viewModelScope.launch {
      prefs.savePollingAndNotifications(intervalSec, enabled)
      _uiState.update { it.copy(statusMessage = "Pengaturan sinkronisasi & notifikasi disimpan.") }
      if (_uiState.value.isLoggedIn) {
        startPollingLoop()
        if (enabled) {
          BackgroundSyncScheduler.schedulePeriodicSync(getApplication())
          BackgroundSyncScheduler.enqueueImmediateSync(getApplication())
        } else {
          BackgroundSyncScheduler.cancelAllSync(getApplication())
        }
      }
    }
  }

  fun login(username: String, password: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
      repository.login(username.trim(), password).fold(
        onSuccess = { resp ->
          if (resp.success) {
            _uiState.update {
              it.copy(
                isLoading = false,
                failedLoginCount = 0,
                showForgotPassword = false,
                statusMessage = "Selamat datang, ${resp.user?.username ?: username}!",
              )
            }
          } else if (resp.requiresVerification) {
            _uiState.update {
              it.copy(
                isLoading = false,
                authStep = AuthStep.VERIFY_OTP,
                pendingVerificationIdentifier = resp.email.ifBlank { username },
                pendingVerificationEmail = resp.email,
                errorMessage = resp.message,
              )
            }
          } else {
            val newFail = maxOf(_uiState.value.failedLoginCount + 1, resp.failedAttempts)
            _uiState.update {
              it.copy(
                isLoading = false,
                failedLoginCount = newFail,
                showForgotPassword = resp.showForgotPassword || newFail >= 5,
                errorMessage = resp.message.ifBlank { "Username atau password salah." },
              )
            }
          }
        },
        onFailure = { err ->
          val newFail = _uiState.value.failedLoginCount + 1
          _uiState.update {
            it.copy(
              isLoading = false,
              failedLoginCount = newFail,
              showForgotPassword = newFail >= 5,
              errorMessage = err.message ?: "Gagal masuk.",
            )
          }
        },
      )
    }
  }

  fun register(username: String, password: String, confirmPassword: String, email: String) {
    if (username.isBlank() || email.isBlank() || password.length < 6) {
      _uiState.update { it.copy(errorMessage = "Lengkapi username, email valid, dan password minimal 6 karakter.") }
      return
    }
    if (password != confirmPassword) {
      _uiState.update { it.copy(errorMessage = "Password dan ulangi password tidak sama.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
      repository.register(username.trim(), password, confirmPassword, email.trim()).fold(
        onSuccess = { resp ->
          if (resp.success) {
            _uiState.update {
              it.copy(
                isLoading = false,
                authStep = AuthStep.VERIFY_OTP,
                pendingVerificationIdentifier = email.trim(),
                pendingVerificationEmail = email.trim(),
                statusMessage = resp.message,
              )
            }
          } else {
            _uiState.update { it.copy(isLoading = false, errorMessage = resp.message) }
          }
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Gagal mendaftar.") }
        },
      )
    }
  }

  fun verifyOtp(otp: String) {
    val identifier = _uiState.value.pendingVerificationIdentifier
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
      repository.verifyOtp(identifier, otp.trim()).fold(
        onSuccess = { resp ->
          if (resp.success) {
            _uiState.update {
              it.copy(
                isLoading = false,
                authStep = AuthStep.LOGIN,
                statusMessage = resp.message,
              )
            }
          } else {
            _uiState.update { it.copy(isLoading = false, errorMessage = resp.message) }
          }
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Verifikasi gagal.") }
        },
      )
    }
  }

  fun resendOtp() {
    val identifier = _uiState.value.pendingVerificationIdentifier
    if (identifier.isBlank()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
      repository.resendOtp(identifier).fold(
        onSuccess = { resp ->
          _uiState.update {
            it.copy(
              isLoading = false,
              statusMessage = if (resp.success) resp.message else null,
              errorMessage = if (!resp.success) resp.message else null,
            )
          }
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
        },
      )
    }
  }

  fun requestPasswordReset(email: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
      repository.requestPasswordReset(email.trim()).fold(
        onSuccess = { resp ->
          _uiState.update {
            it.copy(
              isLoading = false,
              statusMessage = if (resp.success) resp.message else null,
              errorMessage = if (!resp.success) resp.message else null,
            )
          }
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
        },
      )
    }
  }

  fun confirmPasswordReset(email: String, otp: String, newPassword: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
      repository.confirmPasswordReset(email.trim(), otp.trim(), newPassword).fold(
        onSuccess = { resp ->
          if (resp.success) {
            _uiState.update {
              it.copy(
                isLoading = false,
                authStep = AuthStep.LOGIN,
                failedLoginCount = 0,
                showForgotPassword = false,
                statusMessage = resp.message,
              )
            }
          } else {
            _uiState.update { it.copy(isLoading = false, errorMessage = resp.message) }
          }
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
        },
      )
    }
  }

  fun logout(reasonMessage: String? = null) {
    viewModelScope.launch {
      val currentUserId = _uiState.value.settings.user.userId
      pollingJob?.cancel()
      menuSyncJob?.cancel()
      BackgroundSyncScheduler.cancelAllSync(getApplication())
      NotificationHelper.cancelAll(getApplication())
      repository.logoutRemote()
      notifiedIds.clear()
      loadedNotifiedUserId = ""
      hasAlertedIncompleteProfileThisRun = false
      remoteNotifications = emptyList()
      localOrderNotifications = emptyList()
      serverMaintenanceCards = emptyList()
      if (currentUserId.isNotBlank()) {
        prefs.clearNotifiedIds(currentUserId)
      }
      prefs.clearSession()
      _uiState.update {
        it.copy(
          authStep = AuthStep.LOGIN,
          slideshowAds = emptyList(),
          lastMaintenance = null,
          nextMaintenance = null,
          catalogUnits = emptyList(),
          maintenanceCards = emptyList(),
          acPdfReports = emptyList(),
          maintenancePdfDocs = emptyList(),
          clientOptions = emptyList(),
          myOrders = emptyList(),
          adminOrders = emptyList(),
          notifications = emptyList(),
          unreadNotificationCount = 0,
          cartItems = emptyList(),
          lastSyncLabel = "",
          isRefreshingAll = false,
          isLoading = false,
          statusMessage = if (reasonMessage.isNullOrBlank()) "Anda telah keluar dari akun." else null,
          errorMessage = reasonMessage,
        )
      }
    }
  }

  fun refreshAllData(showFeedback: Boolean = false) {
    viewModelScope.launch {
      if (!_uiState.value.isLoggedIn || _uiState.value.settings.gasWebAppUrl.isBlank()) return@launch
      if (_uiState.value.isRefreshingAll) return@launch
      _uiState.update { it.copy(isRefreshingAll = true) }
      try {
        val actuallyOnline = NetworkMonitor.checkInternetReachability(
          context = getApplication(),
          forceProbe = true,
        )
        _uiState.update { it.copy(isOnline = actuallyOnline) }
        if (!actuallyOnline) {
          if (showFeedback) {
            _uiState.update { it.copy(errorMessage = "Tidak ada koneksi internet untuk sinkronisasi.") }
          }
          return@launch
        }
        val newsJob = launch {
          repository.fetchLiveInternetNews().onSuccess { news ->
            _uiState.update { it.copy(liveInternetNews = news) }
          }
        }
        syncAuthenticatedDataInternal()
        newsJob.join()
        if (showFeedback) {
          _uiState.update { it.copy(statusMessage = "Semua data aplikasi berhasil disinkronkan.") }
        }
      } finally {
        _uiState.update { it.copy(isRefreshingAll = false) }
      }
    }
  }

  fun refreshAuthenticatedData() {
    viewModelScope.launch {
      if (!_uiState.value.isLoggedIn || _uiState.value.settings.gasWebAppUrl.isBlank()) return@launch
      _uiState.update { it.copy(isLoading = true) }
      syncAuthenticatedDataInternal()
      _uiState.update { it.copy(isLoading = false) }
    }
  }

  fun syncSilentlyOnMenuSwitch() {
    if (!_uiState.value.isLoggedIn) return
    applyMergedNotifications(triggerProfileSystemAlert = true)
    menuSyncJob?.cancel()
    menuSyncJob = viewModelScope.launch {
      val actuallyOnline = NetworkMonitor.checkInternetReachability(getApplication())
      _uiState.update { it.copy(isOnline = actuallyOnline) }
      if (!actuallyOnline || _uiState.value.settings.gasWebAppUrl.isBlank()) return@launch
      syncAuthenticatedDataInternal()
    }
  }

  private suspend fun syncAuthenticatedDataInternal() {
    syncMutex.withLock {
      syncAuthenticatedDataBody()
    }
  }

  private fun isSessionExpiredError(message: String?): Boolean {
    val msg = message.orEmpty().lowercase()
    return msg.contains("token sesi") || msg.contains("sesi berakhir") || msg.contains("kedaluwarsa")
  }

  private suspend fun applyIncomingNotifications(notifs: List<AdminNotification>) {
    val userId = _uiState.value.settings.user.userId
    if (userId.isNotBlank()) {
      val persisted = prefs.getNotifiedIds(userId)
      notifiedIds.addAll(persisted)
      loadedNotifiedUserId = userId
    }
    remoteNotifications = notifs
    val unreadNew = notifs.filter { !it.readFlag && it.notifId !in notifiedIds }
    if (_uiState.value.settings.notificationsEnabled && unreadNew.isNotEmpty()) {
      unreadNew.asReversed().forEachIndexed { index, item ->
        NotificationHelper.showOrderNotification(
          context = getApplication(),
          id = item.notifId.hashCode(),
          title = item.title,
          message = item.message,
          postSummary = index == unreadNew.lastIndex,
        )
      }
    }
    if (unreadNew.isNotEmpty()) {
      val newIds = unreadNew.map { it.notifId }.toSet()
      notifiedIds.addAll(newIds)
      if (userId.isNotBlank()) {
        prefs.addNotifiedIds(userId, newIds)
      }
    }
    applyMergedNotifications(triggerProfileSystemAlert = true)
  }

  private suspend fun applyServerUserAndAdminContact(
    serverUser: com.example.data.model.UserProfile?,
    adminWhatsapp: String,
    adminChatMessage: String,
  ) {
    if (adminWhatsapp.isNotBlank() || adminChatMessage.isNotBlank()) {
      repository.saveAdminContact(adminWhatsapp, adminChatMessage)
    }
    if (serverUser != null && serverUser.userId.isNotBlank()) {
      repository.syncUserFromServer(serverUser)
    }
    _uiState.update { state ->
      val updatedUser = if (serverUser != null && serverUser.userId.isNotBlank()) {
        serverUser.copy(
          defaultLatitude = if (serverUser.defaultLatitude != 0.0 || serverUser.defaultLongitude != 0.0) {
            serverUser.defaultLatitude
          } else {
            state.settings.user.defaultLatitude
          },
          defaultLongitude = if (serverUser.defaultLatitude != 0.0 || serverUser.defaultLongitude != 0.0) {
            serverUser.defaultLongitude
          } else {
            state.settings.user.defaultLongitude
          },
        )
      } else {
        state.settings.user
      }
      state.copy(
        settings = state.settings.copy(
          user = updatedUser,
          adminWhatsapp = adminWhatsapp.ifBlank { state.settings.adminWhatsapp },
          adminChatMessage = adminChatMessage.ifBlank { state.settings.adminChatMessage },
        ),
      )
    }
  }

  private suspend fun syncAuthenticatedDataBody() {
    var anySyncSucceeded = false
    var expiredSessionMsg: String? = null
    var needsLegacyFallback = false

    // Fast path: 1x HTTP request untuk seluruh data spreadsheet
    repository.fetchSyncAll().fold(
      onSuccess = { resp ->
        _uiState.update { it.copy(isOnline = true) }
        if (resp.success) {
          anySyncSucceeded = true
          val isAdminNow = _uiState.value.isAdmin || resp.user?.role.equals("ADMIN", ignoreCase = true)
          applyServerUserAndAdminContact(resp.user, resp.adminWhatsapp, resp.adminChatMessage)
          serverMaintenanceCards = repository.parseSyncMaintenance(resp)
          val combinedOrders = repository.parseSyncOrders(resp)
          val catalog = repository.parseSyncCatalog(resp)
          val acReports = repository.parseSyncAcReports(resp)
          val maintenancePdfs = repository.parseSyncMaintenancePdfs(resp)
          val notifications = repository.parseSyncNotifications(resp)
          val clients = if (isAdminNow) repository.parseSyncClients(resp) else emptyList()

          _uiState.update { state ->
            state.copy(
              slideshowAds = resp.slideshow.orEmpty(),
              catalogUnits = catalog,
              acPdfReports = acReports,
              maintenancePdfDocs = maintenancePdfs,
              reportsBackendNeedsUpdate = false,
              maintenanceDocsBackendNeedsUpdate = false,
              myOrders = if (isAdminNow) state.myOrders else combinedOrders,
              adminOrders = if (isAdminNow) combinedOrders else state.adminOrders,
              clientOptions = if (isAdminNow) clients else state.clientOptions,
            )
          }
          applyDerivedCleaningMaintenanceSchedule()
          applyIncomingNotifications(notifications)
        } else if (isSessionExpiredError(resp.message)) {
          expiredSessionMsg = resp.message
        } else if (resp.message.contains("Action tidak valid", ignoreCase = true)) {
          needsLegacyFallback = true
        }
      },
      onFailure = { err ->
        val msg = err.message.orEmpty()
        if (isSessionExpiredError(msg)) {
          expiredSessionMsg = msg
        } else if (err is IOException) {
          val reachable = NetworkMonitor.checkInternetReachability(
            context = getApplication(),
            forceProbe = true,
          )
          _uiState.update { it.copy(isOnline = reachable) }
        } else {
          needsLegacyFallback = true
        }
      },
    )

    if (expiredSessionMsg != null) {
      logout("Sesi Anda telah berakhir di server. Silakan masuk kembali agar seluruh data spreadsheet tersinkronisasi.")
      return
    }

    // Fallback paralel jika Code.gs versi lama belum memiliki action 'syncAll'
    if (needsLegacyFallback) {
      val isAdminNow = _uiState.value.isAdmin
      supervisorScope {
        val dashDeferred = async { repository.fetchHomeDashboard() }
        val catalogDeferred = async { repository.fetchCatalog("ALL", "") }
        val maintDeferred = async { repository.fetchMaintenanceCards() }
        val reportsDeferred = async { repository.fetchAcReports() }
        val maintPdfsDeferred = async { repository.fetchMaintenancePdfs() }
        val myOrdersDeferred = async { repository.fetchMyOrders() }
        val adminOrdersDeferred = if (isAdminNow) async { repository.fetchAllOrdersAdmin() } else null
        val clientsDeferred = if (isAdminNow) async { repository.fetchClientsForAdmin() } else null
        val notifsDeferred = async { repository.fetchNotifications() }

        dashDeferred.await().fold(
          onSuccess = { resp ->
            _uiState.update { it.copy(isOnline = true) }
            if (resp.success) {
              anySyncSucceeded = true
              applyServerUserAndAdminContact(resp.user, resp.adminWhatsapp, resp.adminChatMessage)
              _uiState.update { it.copy(slideshowAds = resp.slideshow.orEmpty()) }
            } else if (isSessionExpiredError(resp.message)) {
              expiredSessionMsg = resp.message
            }
          },
          onFailure = { err ->
            if (isSessionExpiredError(err.message)) expiredSessionMsg = err.message
          },
        )

        catalogDeferred.await()
          .onSuccess { units ->
            anySyncSucceeded = true
            _uiState.update { it.copy(catalogUnits = units) }
          }
          .onFailure { err ->
            if (isSessionExpiredError(err.message)) expiredSessionMsg = err.message
          }

        maintDeferred.await()
          .onSuccess { cards ->
            anySyncSucceeded = true
            serverMaintenanceCards = cards
          }
          .onFailure { err ->
            if (isSessionExpiredError(err.message)) expiredSessionMsg = err.message
          }

        reportsDeferred.await().fold(
          onSuccess = { reports ->
            anySyncSucceeded = true
            _uiState.update { it.copy(acPdfReports = reports, reportsBackendNeedsUpdate = false) }
          },
          onFailure = { err ->
            val msg = err.message.orEmpty()
            if (isSessionExpiredError(msg)) expiredSessionMsg = msg
            else if (msg.contains("Action tidak valid", ignoreCase = true)) {
              _uiState.update { it.copy(reportsBackendNeedsUpdate = true) }
            }
          },
        )

        maintPdfsDeferred.await().fold(
          onSuccess = { docs ->
            anySyncSucceeded = true
            _uiState.update { it.copy(maintenancePdfDocs = docs, maintenanceDocsBackendNeedsUpdate = false) }
          },
          onFailure = { err ->
            val msg = err.message.orEmpty()
            if (isSessionExpiredError(msg)) expiredSessionMsg = msg
            else if (msg.contains("Action tidak valid", ignoreCase = true)) {
              _uiState.update { it.copy(maintenanceDocsBackendNeedsUpdate = true) }
            }
          },
        )

        myOrdersDeferred.await()
          .onSuccess { orders ->
            anySyncSucceeded = true
            _uiState.update { it.copy(myOrders = orders) }
          }
          .onFailure { err ->
            if (isSessionExpiredError(err.message)) expiredSessionMsg = err.message
          }

        adminOrdersDeferred?.await()
          ?.onSuccess { orders ->
            anySyncSucceeded = true
            _uiState.update { it.copy(adminOrders = orders) }
          }
          ?.onFailure { err ->
            if (isSessionExpiredError(err.message)) expiredSessionMsg = err.message
          }

        clientsDeferred?.await()
          ?.onSuccess { clients ->
            anySyncSucceeded = true
            _uiState.update { it.copy(clientOptions = clients) }
          }
          ?.onFailure { err ->
            if (isSessionExpiredError(err.message)) expiredSessionMsg = err.message
          }

        if (expiredSessionMsg != null) {
          logout("Sesi Anda telah berakhir di server. Silakan masuk kembali agar seluruh data spreadsheet tersinkronisasi.")
          return@supervisorScope
        }

        applyDerivedCleaningMaintenanceSchedule()

        notifsDeferred.await()
          .onSuccess { notifs ->
            anySyncSucceeded = true
            applyIncomingNotifications(notifs)
          }
          .onFailure {
            applyMergedNotifications(triggerProfileSystemAlert = true)
          }
      }
    }

    if (anySyncSucceeded) {
      lastForegroundSyncAtMs = System.currentTimeMillis()
      val syncTime = nowFormatted()
      val userId = _uiState.value.settings.user.userId
      _uiState.update { it.copy(lastSyncLabel = syncTime) }
      if (userId.isNotBlank()) {
        prefs.saveLastSyncLabel(userId, syncTime)
      }
    }
  }

  private fun applyDerivedCleaningMaintenanceSchedule() {
    _uiState.update { state ->
      val sourceOrders = if (state.isAdmin) state.adminOrders else state.myOrders
      val derivedCards = MaintenanceScheduleHelper.deriveFromCompletedCleaningOrders(sourceOrders)
      val derivedIds = derivedCards.map { it.recordId }.toSet()
      val nonCleaningAutoIds = sourceOrders
        .filter { it.orderType.equals("CLEANING", ignoreCase = true) && !it.status.equals("SELESAI", ignoreCase = true) }
        .map { "MNT-${it.orderId}" }
        .toSet()
      val latestSchedule = derivedCards.firstOrNull()
      val mergedCards = derivedCards + serverMaintenanceCards.filterNot {
        it.recordId in derivedIds || it.recordId in nonCleaningAutoIds
      }
      state.copy(
        lastMaintenance = latestSchedule,
        nextMaintenance = latestSchedule,
        maintenanceCards = mergedCards,
      )
    }
  }

  fun refreshLiveInternetNews() {
    viewModelScope.launch {
      _uiState.update { it.copy(isSyncingInternet = true) }
      repository.fetchLiveInternetNews().onSuccess { news ->
        _uiState.update { it.copy(liveInternetNews = news) }
      }
      if (_uiState.value.isLoggedIn && _uiState.value.settings.gasWebAppUrl.isNotBlank()) {
        repository.syncInternetCatalog().onSuccess { resp ->
          _uiState.update {
            it.copy(
              lastSyncLabel = resp.syncedAt,
              statusMessage = if (resp.success) resp.message else it.statusMessage,
            )
          }
          refreshAuthenticatedData()
        }
      }
      _uiState.update { it.copy(isSyncingInternet = false) }
    }
  }

  fun submitCleaningOrder(
    clientName: String,
    whatsapp: String,
    fullAddress: String,
    latitude: Double,
    longitude: Double,
    acBrand: String,
    acCapacity: String,
    acType: String,
    cleaningType: String,
    onSuccess: () -> Unit,
  ) {
    val formattedWa = PhoneNumberHelper.formatWithPlus62(whatsapp)
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
      repository.createCleaningOrder(
        clientName, formattedWa, fullAddress, latitude, longitude, acBrand, acCapacity, acType, cleaningType,
      ).fold(
        onSuccess = { resp ->
          if (resp.success) {
            val id = resp.orderId.ifBlank { "CLN-${System.currentTimeMillis() % 100000}" }
            recordNewOrderForCartAndNotify(
              orderId = id,
              orderType = "CLEANING",
              orderLabel = "Jasa Cleaning AC",
              clientName = clientName,
              whatsapp = formattedWa,
              fullAddress = fullAddress,
              latitude = latitude,
              longitude = longitude,
              detailSummary = "$cleaningType ($acType) • $acBrand ($acCapacity)",
            )
            _uiState.update { it.copy(isLoading = false, statusMessage = "Order Cleaning AC disimpan (Status: MENUNGGU) & ditambahkan ke Keranjang Saya.") }
            refreshAuthenticatedData()
            onSuccess()
          } else {
            _uiState.update { it.copy(isLoading = false, errorMessage = resp.message) }
          }
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
        },
      )
    }
  }

  fun submitServiceOrder(
    clientName: String,
    whatsapp: String,
    fullAddress: String,
    latitude: Double,
    longitude: Double,
    acBrand: String,
    acCapacity: String,
    acType: String,
    complaint: String,
    onSuccess: () -> Unit,
  ) {
    val formattedWa = PhoneNumberHelper.formatWithPlus62(whatsapp)
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
      repository.createServiceOrder(
        clientName, formattedWa, fullAddress, latitude, longitude, acBrand, acCapacity, acType, complaint,
      ).fold(
        onSuccess = { resp ->
          if (resp.success) {
            val id = resp.orderId.ifBlank { "SRV-${System.currentTimeMillis() % 100000}" }
            val detail = buildString {
              append("$acBrand ($acCapacity) • $acType")
              if (complaint.isNotBlank()) append(" • Keluhan: $complaint")
            }
            recordNewOrderForCartAndNotify(
              orderId = id,
              orderType = "SERVICE",
              orderLabel = "Jasa Servis AC",
              clientName = clientName,
              whatsapp = formattedWa,
              fullAddress = fullAddress,
              latitude = latitude,
              longitude = longitude,
              detailSummary = detail,
            )
            _uiState.update { it.copy(isLoading = false, statusMessage = "Order Servis AC disimpan (Status: MENUNGGU) & ditambahkan ke Keranjang Saya.") }
            refreshAuthenticatedData()
            onSuccess()
          } else {
            _uiState.update { it.copy(isLoading = false, errorMessage = resp.message) }
          }
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
        },
      )
    }
  }

  fun submitBongkarPasangOrder(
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
    onSuccess: () -> Unit,
  ) {
    val formattedWa = PhoneNumberHelper.formatWithPlus62(whatsapp)
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
      repository.createBongkarPasangOrder(
        clientName, formattedWa, fullAddress, latitude, longitude,
        dismantleBrand, installBrand, installCondition,
        dismantleLocation, installLocation, dismantleCapacity, installCapacity, acType, materials,
      ).fold(
        onSuccess = { resp ->
          if (resp.success) {
            val id = resp.orderId.ifBlank { "BKP-${System.currentTimeMillis() % 100000}" }
            val matText = if (materials.isNotEmpty()) {
              " • Material: ${materials.joinToString { "${it.name} ${it.quantity} ${it.unit}" }}"
            } else ""
            val detail = "Bongkar: ${dismantleBrand.ifBlank { "-" }} (${dismantleCapacity.ifBlank { "-" }}) • Pasang: ${installBrand.ifBlank { "-" }} $installCondition ($acType, ${installCapacity.ifBlank { "-" }})$matText"
            recordNewOrderForCartAndNotify(
              orderId = id,
              orderType = "BONGKAR_PASANG",
              orderLabel = "Bongkar Pasang AC",
              clientName = clientName,
              whatsapp = formattedWa,
              fullAddress = fullAddress,
              latitude = latitude,
              longitude = longitude,
              detailSummary = detail,
            )
            _uiState.update { it.copy(isLoading = false, statusMessage = "Order Bongkar Pasang AC disimpan (Status: MENUNGGU) & ditambahkan ke Keranjang Saya.") }
            refreshAuthenticatedData()
            onSuccess()
          } else {
            _uiState.update { it.copy(isLoading = false, errorMessage = resp.message) }
          }
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
        },
      )
    }
  }

  fun submitUnitOrder(
    clientName: String,
    whatsapp: String,
    fullAddress: String,
    latitude: Double,
    longitude: Double,
    unit: AcCatalogUnit,
    qty: Int,
    onSuccess: () -> Unit,
  ) {
    val formattedWa = PhoneNumberHelper.formatWithPlus62(whatsapp)
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
      repository.createUnitOrder(
        clientName, formattedWa, fullAddress, latitude, longitude, unit, qty,
      ).fold(
        onSuccess = { resp ->
          if (resp.success) {
            val id = resp.orderId.ifBlank { "UNT-${System.currentTimeMillis() % 100000}" }
            recordNewOrderForCartAndNotify(
              orderId = id,
              orderType = "UNIT_AC",
              orderLabel = "Order Unit AC Baru",
              clientName = clientName,
              whatsapp = formattedWa,
              fullAddress = fullAddress,
              latitude = latitude,
              longitude = longitude,
              detailSummary = "${unit.brand} ${unit.modelName} (${unit.pk}) x$qty",
            )
            _uiState.update { it.copy(isLoading = false, statusMessage = "Order Unit AC disimpan (Status: MENUNGGU) & ditambahkan ke Keranjang Saya.") }
            refreshAuthenticatedData()
            onSuccess()
          } else {
            _uiState.update { it.copy(isLoading = false, errorMessage = resp.message) }
          }
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
        },
      )
    }
  }

  fun updateOrderStatus(orderType: String, orderId: String, newStatus: String) {
    val normalizedStatus = newStatus.uppercase()
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
      repository.updateOrderStatus(orderType, orderId, normalizedStatus).fold(
        onSuccess = { resp ->
          if (resp.success) {
            val timestamp = nowFormatted()
            _uiState.update { state ->
              state.copy(
                isLoading = false,
                adminOrders = state.adminOrders.map {
                  if (it.orderType == orderType && it.orderId == orderId) {
                    it.copy(status = normalizedStatus, updatedAt = timestamp)
                  } else it
                },
                myOrders = state.myOrders.map {
                  if (it.orderType == orderType && it.orderId == orderId) {
                    it.copy(status = normalizedStatus, updatedAt = timestamp)
                  } else it
                },
                statusMessage = resp.message.ifBlank {
                  "Status order $orderId diubah menjadi $normalizedStatus & notifikasi telah dikirim."
                },
              )
            }
            applyDerivedCleaningMaintenanceSchedule()
            val notif = AdminNotification(
              notifId = "LOCAL-STATUS-$orderType-$orderId-$normalizedStatus-${System.currentTimeMillis()}",
              targetRole = _uiState.value.settings.user.role,
              title = "Perubahan Status Order: $normalizedStatus",
              message = "Order $orderId ($orderType) diperbarui menjadi $normalizedStatus. Notifikasi telah dikirim ke client.",
              orderType = orderType,
              orderId = orderId,
              isRead = false,
              createdAt = timestamp,
            )
            localOrderNotifications = (listOf(notif) + localOrderNotifications).take(30)
            applyMergedNotifications(triggerProfileSystemAlert = false)
            if (_uiState.value.settings.notificationsEnabled) {
              NotificationHelper.showOrderNotification(
                context = getApplication(),
                id = notif.notifId.hashCode(),
                title = notif.title,
                message = notif.message,
              )
            }
            refreshAuthenticatedData()
          } else {
            _uiState.update { it.copy(isLoading = false, errorMessage = resp.message) }
          }
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
        },
      )
    }
  }

  fun deleteOrder(orderType: String, orderId: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true) }
      repository.deleteOrder(orderType, orderId).fold(
        onSuccess = { resp ->
          _uiState.update { state ->
            state.copy(
              isLoading = false,
              adminOrders = state.adminOrders.filterNot { it.orderType == orderType && it.orderId == orderId },
              myOrders = state.myOrders.filterNot { it.orderType == orderType && it.orderId == orderId },
              statusMessage = resp.message,
            )
          }
          applyDerivedCleaningMaintenanceSchedule()
          refreshAuthenticatedData()
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
        },
      )
    }
  }

  fun saveMaintenanceCard(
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
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true) }
      repository.upsertMaintenanceRecord(
        recordId, unitLabel, brand, capacityPkBtu, serviceType,
        lastServiceDate, nextScheduleDate, technician, notes, status,
      ).fold(
        onSuccess = { resp ->
          _uiState.update {
            it.copy(
              isLoading = false,
              statusMessage = if (resp.success) resp.message else null,
              errorMessage = if (!resp.success) resp.message else null,
            )
          }
          refreshAuthenticatedData()
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
        },
      )
    }
  }

  fun deleteMaintenanceCard(recordId: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true) }
      repository.deleteMaintenanceRecord(recordId).fold(
        onSuccess = { resp ->
          _uiState.update { it.copy(isLoading = false, statusMessage = resp.message) }
          refreshAuthenticatedData()
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
        },
      )
    }
  }

  fun markNotificationRead(notifId: String) {
    if (notifId == PROFILE_INCOMPLETE_NOTIF_ID) {
      val missing = missingProfileFields()
      _uiState.update {
        it.copy(
          statusMessage = if (missing.isEmpty()) {
            "Data akun Anda sudah lengkap."
          } else {
            "Lengkapi ${missing.joinToString(", ")} di menu Akun Saya untuk menutup notifikasi ini."
          }
        )
      }
      return
    }
    if (localOrderNotifications.any { it.notifId == notifId }) {
      localOrderNotifications = localOrderNotifications.map {
        if (it.notifId == notifId) it.copy(isRead = true) else it
      }
      applyMergedNotifications(triggerProfileSystemAlert = false)
      return
    }
    viewModelScope.launch {
      repository.markNotificationRead(notifId)
      pollNotificationsAndDashboard()
    }
  }

  fun saveProfilePhoto(uri: Uri) {
    viewModelScope.launch {
      val userId = _uiState.value.settings.user.userId.ifBlank { _uiState.value.settings.user.username }
      ProfilePhotoHelper.saveProfilePhoto(getApplication(), userId, uri).fold(
        onSuccess = { savedPath ->
          prefs.saveProfilePhotoPath(_uiState.value.settings.user.userId, savedPath)
          _uiState.update { it.copy(statusMessage = "Foto profil berhasil diperbarui.") }
        },
        onFailure = { err ->
          _uiState.update { it.copy(errorMessage = err.message ?: "Gagal menyimpan foto profil.") }
        },
      )
    }
  }

  fun addToCart(unit: AcCatalogUnit) {
    _uiState.update { state ->
      val existing = state.cartItems.find { it.unit.unitId == unit.unitId }
      val updated = if (existing != null) {
        state.cartItems.map {
          if (it.unit.unitId == unit.unitId) it.copy(quantity = it.quantity + 1) else it
        }
      } else {
        state.cartItems + CartItem(unit = unit, quantity = 1)
      }
      state.copy(
        cartItems = updated,
        statusMessage = "${unit.brand} ${unit.modelName} ditambahkan ke Keranjang Saya.",
      )
    }
  }

  fun updateCartQuantity(unitId: String, delta: Int) {
    _uiState.update { state ->
      val updated = state.cartItems.mapNotNull { item ->
        if (item.unit.unitId == unitId) {
          val next = item.quantity + delta
          if (next <= 0) null else item.copy(quantity = next)
        } else {
          item
        }
      }
      state.copy(cartItems = updated)
    }
  }

  fun removeFromCart(unitId: String) {
    _uiState.update { state ->
      state.copy(cartItems = state.cartItems.filterNot { it.unit.unitId == unitId })
    }
  }

  fun checkoutCart(
    clientName: String,
    whatsapp: String,
    fullAddress: String,
    latitude: Double,
    longitude: Double,
    onSuccess: () -> Unit,
  ) {
    val items = _uiState.value.cartItems
    if (items.isEmpty()) return
    val normalizedWa = PhoneNumberHelper.formatWithPlus62(whatsapp)
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
      var allSuccess = true
      var lastError: String? = null
      for (cartItem in items) {
        val result = repository.createUnitOrder(
          clientName, normalizedWa, fullAddress, latitude, longitude, cartItem.unit, cartItem.quantity,
        )
        val resp = result.getOrNull()
        if (result.isFailure || resp?.success != true) {
          allSuccess = false
          lastError = result.exceptionOrNull()?.message ?: resp?.message ?: "Gagal menyimpan salah satu unit."
        } else {
          val id = resp.orderId.ifBlank { "UNT-${System.currentTimeMillis() % 100000}" }
          recordNewOrderForCartAndNotify(
            orderId = id,
            orderType = "UNIT_AC",
            orderLabel = "Order Unit AC Baru",
            clientName = clientName,
            whatsapp = normalizedWa,
            fullAddress = fullAddress,
            latitude = latitude,
            longitude = longitude,
            detailSummary = "${cartItem.unit.brand} ${cartItem.unit.modelName} (${cartItem.unit.pk}) x${cartItem.quantity}",
          )
        }
      }
      if (allSuccess) {
        _uiState.update {
          it.copy(
            isLoading = false,
            cartItems = emptyList(),
            statusMessage = "Checkout ${items.size} jenis unit AC berhasil (Status: MENUNGGU) & masuk daftar order Keranjang Saya.",
          )
        }
        refreshAuthenticatedData()
        onSuccess()
      } else {
        _uiState.update { it.copy(isLoading = false, errorMessage = lastError) }
        refreshAuthenticatedData()
      }
    }
  }

  fun updateProfile(
    whatsapp: String,
    defaultAddress: String,
    defaultLatitude: Double = 0.0,
    defaultLongitude: Double = 0.0,
    onSuccess: () -> Unit = {},
  ) {
    val userId = _uiState.value.settings.user.userId
    val normalizedWa = PhoneNumberHelper.formatWithPlus62(whatsapp)
    val cleanAddress = defaultAddress.trim()
    val photoPath = _uiState.value.settings.profilePhotoPath
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
      repository.updateProfile(
        userId = userId,
        whatsapp = normalizedWa,
        defaultAddress = cleanAddress,
        defaultLatitude = defaultLatitude,
        defaultLongitude = defaultLongitude,
        localPhotoPath = photoPath,
      ).fold(
        onSuccess = { resp ->
          _uiState.update { state ->
            val updatedUser = if (resp.success) {
              state.settings.user.copy(
                whatsapp = normalizedWa,
                defaultAddress = cleanAddress,
                defaultLatitude = defaultLatitude,
                defaultLongitude = defaultLongitude,
                photoUrl = resp.photoUrl.ifBlank { state.settings.user.photoUrl },
              )
            } else {
              state.settings.user
            }
            state.copy(
              isLoading = false,
              settings = state.settings.copy(user = updatedUser),
              statusMessage = if (resp.success) resp.message else null,
              errorMessage = if (!resp.success) resp.message else null,
            )
          }
          applyMergedNotifications(triggerProfileSystemAlert = false)
          if (resp.success) {
            onSuccess()
          }
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
        },
      )
    }
  }

  fun uploadAcReportPdf(
    title: String,
    category: String,
    notes: String,
    clientUserId: String,
    clientUsername: String,
    fileName: String,
    pdfBytes: ByteArray,
    onSuccess: () -> Unit,
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isUploadingReport = true, errorMessage = null, statusMessage = null) }
      repository.uploadAcReportPdf(
        title, category, notes, clientUserId, clientUsername, fileName, pdfBytes,
      ).fold(
        onSuccess = { resp ->
          _uiState.update {
            it.copy(
              isUploadingReport = false,
              statusMessage = if (resp.success) resp.message else null,
              errorMessage = if (!resp.success) resp.message else null,
            )
          }
          if (resp.success) {
            refreshAuthenticatedData()
            onSuccess()
          }
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(isUploadingReport = false, errorMessage = err.message ?: "Gagal mengupload PDF.")
          }
        },
      )
    }
  }

  fun prepareReportPdfForPreview(
    report: AcPdfReport,
    onReady: (File) -> Unit,
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      repository.downloadAcReportBytes(report).fold(
        onSuccess = { bytes ->
          PdfFileHelper.writeCachePdf(getApplication(), report.reportId, bytes).fold(
            onSuccess = { file ->
              _uiState.update { it.copy(isLoading = false) }
              onReady(file)
            },
            onFailure = { err ->
              _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            },
          )
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(isLoading = false, errorMessage = err.message ?: "Gagal memuat preview PDF.")
          }
        },
      )
    }
  }

  fun downloadAcReportPdf(report: AcPdfReport) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
      repository.downloadAcReportBytes(report).fold(
        onSuccess = { bytes ->
          PdfFileHelper.saveToDownloads(
            context = getApplication(),
            fileName = report.fileName.ifBlank { "${report.title}.pdf" },
            bytes = bytes,
          ).fold(
            onSuccess = { msg ->
              _uiState.update { it.copy(isLoading = false, statusMessage = msg) }
            },
            onFailure = { err ->
              _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            },
          )
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(isLoading = false, errorMessage = err.message ?: "Gagal mengunduh file PDF.")
          }
        },
      )
    }
  }

  fun deleteAcReportPdf(reportId: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      repository.deleteAcReportPdf(reportId).fold(
        onSuccess = { resp ->
          _uiState.update {
            it.copy(
              isLoading = false,
              statusMessage = if (resp.success) resp.message else null,
              errorMessage = if (!resp.success) resp.message else null,
            )
          }
          if (resp.success) refreshAuthenticatedData()
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
        },
      )
    }
  }

  fun uploadMaintenancePdf(
    title: String,
    category: String,
    notes: String,
    clientUserId: String,
    clientUsername: String,
    fileName: String,
    pdfBytes: ByteArray,
    onSuccess: () -> Unit,
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isUploadingMaintenancePdf = true, errorMessage = null, statusMessage = null) }
      repository.uploadMaintenancePdf(
        title, category, notes, clientUserId, clientUsername, fileName, pdfBytes,
      ).fold(
        onSuccess = { resp ->
          _uiState.update {
            it.copy(
              isUploadingMaintenancePdf = false,
              statusMessage = if (resp.success) resp.message else null,
              errorMessage = if (!resp.success) resp.message else null,
            )
          }
          if (resp.success) {
            refreshAuthenticatedData()
            onSuccess()
          }
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(
              isUploadingMaintenancePdf = false,
              errorMessage = err.message ?: "Gagal mengupload PDF Kartu Maintenance.",
            )
          }
        },
      )
    }
  }

  fun prepareMaintenancePdfForPreview(
    report: AcPdfReport,
    onReady: (File) -> Unit,
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      repository.downloadMaintenancePdfBytes(report).fold(
        onSuccess = { bytes ->
          PdfFileHelper.writeCachePdf(getApplication(), report.reportId, bytes).fold(
            onSuccess = { file ->
              _uiState.update { it.copy(isLoading = false) }
              onReady(file)
            },
            onFailure = { err ->
              _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            },
          )
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(isLoading = false, errorMessage = err.message ?: "Gagal memuat preview PDF Kartu Maintenance.")
          }
        },
      )
    }
  }

  fun downloadMaintenancePdf(report: AcPdfReport) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
      repository.downloadMaintenancePdfBytes(report).fold(
        onSuccess = { bytes ->
          PdfFileHelper.saveToDownloads(
            context = getApplication(),
            fileName = report.fileName.ifBlank { "${report.title}.pdf" },
            bytes = bytes,
          ).fold(
            onSuccess = { msg ->
              _uiState.update { it.copy(isLoading = false, statusMessage = msg) }
            },
            onFailure = { err ->
              _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            },
          )
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(isLoading = false, errorMessage = err.message ?: "Gagal mengunduh file PDF Kartu Maintenance.")
          }
        },
      )
    }
  }

  fun deleteMaintenancePdf(reportId: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      repository.deleteMaintenancePdf(reportId).fold(
        onSuccess = { resp ->
          _uiState.update {
            it.copy(
              isLoading = false,
              statusMessage = if (resp.success) resp.message else null,
              errorMessage = if (!resp.success) resp.message else null,
            )
          }
          if (resp.success) refreshAuthenticatedData()
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
        },
      )
    }
  }
}
