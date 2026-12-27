package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.data.model.UserProfile
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.ThemeAppearanceMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "halo_client_nusa_prefs")

data class AppSettingsState(
  val gasWebAppUrl: String = BuildConfig.DEFAULT_GAS_WEB_APP_URL,
  val themeStyle: AppThemeStyle = AppThemeStyle.WHITE_ORANGE,
  val appearanceMode: ThemeAppearanceMode = ThemeAppearanceMode.LIGHT,
  val pollingIntervalSec: Int = 15,
  val notificationsEnabled: Boolean = true,
  val sessionToken: String = "",
  val user: UserProfile = UserProfile(),
  val profilePhotoPath: String = "",
  val lastSyncLabel: String = "",
  val adminWhatsapp: String = "+6281364796931",
  val adminChatMessage: String = "",
)

class AppPreferences(private val context: Context) {

  private object Keys {
    val GAS_URL = stringPreferencesKey("gas_web_app_url")
    val THEME_STYLE = stringPreferencesKey("theme_style")
    val APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
    val POLLING_SEC = intPreferencesKey("polling_interval_sec")
    val NOTIF_ENABLED = booleanPreferencesKey("notifications_enabled")
    val SESSION_TOKEN = stringPreferencesKey("session_token")
    val USER_ID = stringPreferencesKey("user_id")
    val USERNAME = stringPreferencesKey("username")
    val EMAIL = stringPreferencesKey("email")
    val ROLE = stringPreferencesKey("role")
    val WHATSAPP = stringPreferencesKey("whatsapp")
    val ADDRESS = stringPreferencesKey("default_address")
    val PHOTO_URL = stringPreferencesKey("photo_url")
    val ADMIN_WHATSAPP = stringPreferencesKey("admin_whatsapp")
    val ADMIN_CHAT_MESSAGE = stringPreferencesKey("admin_chat_message")
  }

  private fun profilePhotoKey(userId: String) =
    stringPreferencesKey("profile_photo_${userId.ifBlank { "default" }}")

  private fun defaultLatKey(userId: String) =
    doublePreferencesKey("default_lat_${userId.ifBlank { "default" }}")

  private fun defaultLngKey(userId: String) =
    doublePreferencesKey("default_lng_${userId.ifBlank { "default" }}")

  private fun notifiedIdsKey(userId: String) =
    stringSetPreferencesKey("notified_ids_${userId.ifBlank { "default" }}")

  private fun lastProfileAlertKey(userId: String) =
    longPreferencesKey("last_profile_alert_${userId.ifBlank { "default" }}")

  private fun lastSyncLabelKey(userId: String) =
    stringPreferencesKey("last_sync_label_${userId.ifBlank { "default" }}")

  val settingsFlow: Flow<AppSettingsState> = context.dataStore.data.map { prefs ->
    val style = runCatching {
      AppThemeStyle.valueOf(prefs[Keys.THEME_STYLE] ?: AppThemeStyle.WHITE_ORANGE.name)
    }.getOrDefault(AppThemeStyle.WHITE_ORANGE)

    val mode = runCatching {
      ThemeAppearanceMode.valueOf(prefs[Keys.APPEARANCE_MODE] ?: ThemeAppearanceMode.LIGHT.name)
    }.getOrDefault(ThemeAppearanceMode.LIGHT)

    val userId = prefs[Keys.USER_ID] ?: ""
    val photoPath = if (userId.isNotBlank()) prefs[profilePhotoKey(userId)] ?: "" else ""
    val savedLat = if (userId.isNotBlank()) prefs[defaultLatKey(userId)] ?: 0.0 else 0.0
    val savedLng = if (userId.isNotBlank()) prefs[defaultLngKey(userId)] ?: 0.0 else 0.0
    val savedLastSync = if (userId.isNotBlank()) prefs[lastSyncLabelKey(userId)] ?: "" else ""

    AppSettingsState(
      gasWebAppUrl = prefs[Keys.GAS_URL]?.takeIf { it.isNotBlank() } ?: BuildConfig.DEFAULT_GAS_WEB_APP_URL,
      themeStyle = style,
      appearanceMode = mode,
      pollingIntervalSec = prefs[Keys.POLLING_SEC] ?: 15,
      notificationsEnabled = prefs[Keys.NOTIF_ENABLED] ?: true,
      sessionToken = prefs[Keys.SESSION_TOKEN] ?: "",
      user = UserProfile(
        userId = userId,
        username = prefs[Keys.USERNAME] ?: "",
        email = prefs[Keys.EMAIL] ?: "",
        role = prefs[Keys.ROLE] ?: "CLIENT",
        whatsapp = prefs[Keys.WHATSAPP] ?: "",
        defaultAddress = prefs[Keys.ADDRESS] ?: "",
        defaultLatitude = savedLat,
        defaultLongitude = savedLng,
        photoUrl = prefs[Keys.PHOTO_URL] ?: "",
      ),
      profilePhotoPath = photoPath,
      lastSyncLabel = savedLastSync,
      adminWhatsapp = prefs[Keys.ADMIN_WHATSAPP]?.takeIf { it.isNotBlank() } ?: "+6281364796931",
      adminChatMessage = prefs[Keys.ADMIN_CHAT_MESSAGE] ?: "",
    )
  }

  suspend fun saveGasWebAppUrl(url: String) {
    context.dataStore.edit { it[Keys.GAS_URL] = url.trim() }
  }

  suspend fun saveTheme(style: AppThemeStyle, mode: ThemeAppearanceMode) {
    context.dataStore.edit {
      it[Keys.THEME_STYLE] = style.name
      it[Keys.APPEARANCE_MODE] = mode.name
    }
  }

  suspend fun savePollingAndNotifications(intervalSec: Int, enabled: Boolean) {
    context.dataStore.edit {
      it[Keys.POLLING_SEC] = intervalSec.coerceIn(10, 300)
      it[Keys.NOTIF_ENABLED] = enabled
    }
  }

  suspend fun saveSession(token: String, user: UserProfile) {
    context.dataStore.edit {
      it[Keys.SESSION_TOKEN] = token
      it[Keys.USER_ID] = user.userId
      it[Keys.USERNAME] = user.username
      it[Keys.EMAIL] = user.email
      it[Keys.ROLE] = user.role
      it[Keys.WHATSAPP] = user.whatsapp
      it[Keys.ADDRESS] = user.defaultAddress
      it[Keys.PHOTO_URL] = user.photoUrl
      if (user.defaultLatitude != 0.0 || user.defaultLongitude != 0.0) {
        it[defaultLatKey(user.userId)] = user.defaultLatitude
        it[defaultLngKey(user.userId)] = user.defaultLongitude
      }
    }
  }

  suspend fun syncUserFromServer(user: UserProfile) {
    if (user.userId.isBlank() || user.username.isBlank()) return
    context.dataStore.edit {
      it[Keys.USER_ID] = user.userId
      it[Keys.USERNAME] = user.username
      it[Keys.EMAIL] = user.email
      it[Keys.ROLE] = user.role
      it[Keys.WHATSAPP] = user.whatsapp
      it[Keys.ADDRESS] = user.defaultAddress
      it[Keys.PHOTO_URL] = user.photoUrl
      if (user.defaultLatitude != 0.0 || user.defaultLongitude != 0.0) {
        it[defaultLatKey(user.userId)] = user.defaultLatitude
        it[defaultLngKey(user.userId)] = user.defaultLongitude
      }
    }
  }

  suspend fun updateUserProfileLocal(
    userId: String,
    whatsapp: String,
    address: String,
    latitude: Double,
    longitude: Double,
    photoUrl: String? = null,
  ) {
    context.dataStore.edit {
      it[Keys.WHATSAPP] = whatsapp
      it[Keys.ADDRESS] = address
      if (userId.isNotBlank()) {
        it[defaultLatKey(userId)] = latitude
        it[defaultLngKey(userId)] = longitude
      }
      if (!photoUrl.isNullOrBlank()) {
        it[Keys.PHOTO_URL] = photoUrl
      }
    }
  }

  suspend fun saveProfilePhotoPath(userId: String, path: String) {
    context.dataStore.edit {
      it[profilePhotoKey(userId)] = path
    }
  }

  suspend fun getNotifiedIds(userId: String): Set<String> {
    if (userId.isBlank()) return emptySet()
    val prefs = context.dataStore.data.first()
    return prefs[notifiedIdsKey(userId)].orEmpty()
  }

  suspend fun addNotifiedIds(userId: String, newIds: Set<String>) {
    if (userId.isBlank() || newIds.isEmpty()) return
    context.dataStore.edit {
      val key = notifiedIdsKey(userId)
      val merged = (it[key].orEmpty().toList() + newIds.toList()).distinct()
      val capped = if (merged.size > 200) merged.takeLast(200) else merged
      it[key] = capped.toSet()
    }
  }

  suspend fun clearNotifiedIds(userId: String) {
    if (userId.isBlank()) return
    context.dataStore.edit {
      it.remove(notifiedIdsKey(userId))
      it.remove(lastProfileAlertKey(userId))
      it.remove(lastSyncLabelKey(userId))
    }
  }

  suspend fun getLastProfileAlertTime(userId: String): Long {
    if (userId.isBlank()) return 0L
    val prefs = context.dataStore.data.first()
    return prefs[lastProfileAlertKey(userId)] ?: 0L
  }

  suspend fun setLastProfileAlertTime(userId: String, timestampMs: Long) {
    if (userId.isBlank()) return
    context.dataStore.edit {
      it[lastProfileAlertKey(userId)] = timestampMs
    }
  }

  suspend fun saveLastSyncLabel(userId: String, label: String) {
    if (userId.isBlank() || label.isBlank()) return
    context.dataStore.edit {
      it[lastSyncLabelKey(userId)] = label
    }
  }

  suspend fun saveAdminContact(whatsapp: String, message: String) {
    val cleanWa = whatsapp.trim()
    val cleanMsg = message.trim()
    if (cleanWa.isBlank() && cleanMsg.isBlank()) return
    context.dataStore.edit {
      if (cleanWa.isNotBlank()) it[Keys.ADMIN_WHATSAPP] = cleanWa
      if (cleanMsg.isNotBlank()) it[Keys.ADMIN_CHAT_MESSAGE] = cleanMsg
    }
  }

  suspend fun clearSession() {
    context.dataStore.edit {
      it.remove(Keys.SESSION_TOKEN)
      it.remove(Keys.USER_ID)
      it.remove(Keys.USERNAME)
      it.remove(Keys.EMAIL)
      it.remove(Keys.ROLE)
      it.remove(Keys.WHATSAPP)
      it.remove(Keys.ADDRESS)
      it.remove(Keys.PHOTO_URL)
    }
  }
}
