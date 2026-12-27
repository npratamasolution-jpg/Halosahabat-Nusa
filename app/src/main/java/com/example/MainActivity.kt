package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SignalWifi4Bar
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.AcCatalogUnit
import com.example.ui.account.AccountScreen
import com.example.ui.admin.IncomingOrdersScreen
import com.example.ui.auth.AuthFlowScreen
import com.example.ui.cart.CartScreen
import com.example.ui.components.DraggableLiveChatOverlay
import com.example.ui.components.NotificationsDialog
import com.example.ui.home.HomeScreen
import com.example.ui.maintenance.MaintenanceCardScreen
import com.example.ui.maintenance_pdf.MaintenancePdfScreen
import com.example.ui.order.BongkarPasangOrderScreen
import com.example.ui.order.CleaningOrderScreen
import com.example.ui.order.ServiceOrderScreen
import com.example.ui.order.UnitAcOrderScreen
import com.example.ui.reports.MyReportsScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.HaloClientNusaTheme
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.MainViewModel
import com.example.util.NotificationHelper

object AppRoutes {
  const val HOME = "home"
  const val MAINTENANCE = "maintenance_card"
  const val MAINTENANCE_HISTORY = "maintenance_history"
  const val MY_REPORTS = "my_reports"
  const val ACCOUNT = "account"
  const val SETTINGS = "settings"
  const val CART = "cart"
  const val ADMIN_ORDERS = "admin_orders"
  const val ORDER_CLEANING = "order_cleaning"
  const val ORDER_SERVICE = "order_service"
  const val ORDER_BONGKAR_PASANG = "order_bongkar_pasang"
  const val ORDER_UNIT_AC = "order_unit_ac"
}

private data class TopNavItem(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

class MainActivity : ComponentActivity() {
  private val openNotificationsFromIntent = mutableStateOf(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    NotificationHelper.ensureChannel(this)
    if (intent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_NOTIFICATIONS, false) == true) {
      openNotificationsFromIntent.value = true
      intent?.removeExtra(NotificationHelper.EXTRA_OPEN_NOTIFICATIONS)
    }
    enableEdgeToEdge()
    setContent {
      val viewModel: MainViewModel = viewModel()
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      val openNotificationsRequested by openNotificationsFromIntent

      HaloClientNusaTheme(
        themeStyle = uiState.settings.themeStyle,
        appearanceMode = uiState.settings.appearanceMode,
      ) {
        HaloClientNusaRoot(
          uiState = uiState,
          viewModel = viewModel,
          openNotificationsRequested = openNotificationsRequested,
          onOpenNotificationsConsumed = { openNotificationsFromIntent.value = false },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_NOTIFICATIONS, false)) {
      openNotificationsFromIntent.value = true
      intent.removeExtra(NotificationHelper.EXTRA_OPEN_NOTIFICATIONS)
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HaloClientNusaRoot(
  uiState: MainUiState,
  viewModel: MainViewModel,
  openNotificationsRequested: Boolean = false,
  onOpenNotificationsConsumed: () -> Unit = {},
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var hasPromptedNotificationPermission by remember { mutableStateOf(false) }

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted && uiState.isLoggedIn) {
      viewModel.syncSilentlyOnMenuSwitch()
    }
  }

  DisposableEffect(lifecycleOwner, viewModel) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> viewModel.onAppForegrounded()
        Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  if (!uiState.isLoggedIn) {
    AuthFlowScreen(
      uiState = uiState,
      onLogin = viewModel::login,
      onRegister = viewModel::register,
      onVerifyOtp = viewModel::verifyOtp,
      onResendOtp = viewModel::resendOtp,
      onRequestReset = viewModel::requestPasswordReset,
      onConfirmReset = viewModel::confirmPasswordReset,
      onSwitchStep = viewModel::setAuthStep,
    )
    return
  }

  LaunchedEffect(uiState.isLoggedIn, uiState.settings.notificationsEnabled) {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      uiState.isLoggedIn &&
      uiState.settings.notificationsEnabled &&
      !hasPromptedNotificationPermission &&
      !NotificationHelper.hasNotificationPermission(context)
    ) {
      hasPromptedNotificationPermission = true
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.HOME
  val snackbarHostState = remember { SnackbarHostState() }
  var selectedUnitForOrder by remember { mutableStateOf<AcCatalogUnit?>(null) }
  var showNotificationsDialog by remember { mutableStateOf(false) }

  LaunchedEffect(openNotificationsRequested, uiState.isLoggedIn) {
    if (openNotificationsRequested && uiState.isLoggedIn) {
      showNotificationsDialog = true
      viewModel.syncSilentlyOnMenuSwitch()
      onOpenNotificationsConsumed()
    }
  }

  LaunchedEffect(currentRoute, uiState.isLoggedIn) {
    if (uiState.isLoggedIn) {
      viewModel.syncSilentlyOnMenuSwitch()
    }
  }

  LaunchedEffect(uiState.statusMessage, uiState.errorMessage) {
    val msg = uiState.errorMessage ?: uiState.statusMessage
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearMessages()
    }
  }

  val topNavItems = remember(uiState.isAdmin) {
    listOf(
      TopNavItem(AppRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
      TopNavItem(
        AppRoutes.MAINTENANCE,
        "Kartu Maintenance",
        Icons.Filled.Badge,
        Icons.Outlined.Badge,
        "nav_maintenance",
      ),
      TopNavItem(
        AppRoutes.MY_REPORTS,
        if (uiState.isAdmin) "Laporan AC Client" else "Laporan AC Saya",
        Icons.Filled.Assignment,
        Icons.Outlined.Assignment,
        "nav_my_reports",
      ),
      TopNavItem(AppRoutes.ACCOUNT, "Akun Saya", Icons.Filled.Person, Icons.Outlined.Person, "nav_account"),
    )
  }

  val isTopLevelRoute = currentRoute in topNavItems.map { it.route }

  val bellRotation = if (uiState.unreadNotificationCount > 0) {
    val infiniteTransition = rememberInfiniteTransition(label = "bell_wobble")
    val anim by infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 0f,
      animationSpec = infiniteRepeatable(
        animation = keyframes {
          durationMillis = 1600
          0f at 0
          -20f at 100
          20f at 200
          -16f at 300
          16f at 400
          -10f at 500
          10f at 600
          0f at 700
          0f at 1600
        },
        repeatMode = RepeatMode.Restart,
      ),
      label = "bell_angle",
    )
    anim
  } else {
    0f
  }

  val navigateToTopLevel: (String) -> Unit = { route ->
    if (route == AppRoutes.HOME) {
      val popped = navController.popBackStack(AppRoutes.HOME, inclusive = false)
      if (!popped) {
        navController.navigate(AppRoutes.HOME) {
          popUpTo(navController.graph.startDestinationId) { inclusive = false }
          launchSingleTop = true
        }
      }
    } else {
      navController.navigate(route) {
        popUpTo(AppRoutes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
      }
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Row(modifier = Modifier.fillMaxSize()) {
      if (useRail && isTopLevelRoute) {
        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
          topNavItems.forEach { item ->
            val selected = currentRoute == item.route
            NavigationRailItem(
              selected = selected,
              onClick = { navigateToTopLevel(item.route) },
              icon = {
                Icon(
                  imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                  contentDescription = item.label,
                )
              },
              label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              colors = NavigationRailItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
              ),
              modifier = Modifier.testTag(item.testTag),
            )
          }
        }
      }

      Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
          if (isTopLevelRoute) {
            TopAppBar(
              title = {
                val online = uiState.isOnline
                val runningSubtitle = if (uiState.isAdmin) {
                  "Mode Admin • Pantau order masuk & kartu maintenance"
                } else {
                  "Layanan AC terpercaya • Residensial, Komersial & Industrial"
                }
                val runningBannerText = "Halo, ${uiState.settings.user.username}  •  $runningSubtitle"
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                ) {
                  Icon(
                    imageVector = if (online) Icons.Filled.SignalWifi4Bar else Icons.Filled.WifiOff,
                    contentDescription = if (online) "Jaringan Online" else "Jaringan Offline",
                    tint = if (online) Color(0xFF16A34A) else Color(0xFFDC2626),
                    modifier = Modifier
                      .size(22.dp)
                      .testTag("network_status_badge"),
                  )
                  Text(
                    text = runningBannerText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                      .weight(1f)
                      .basicMarquee(
                        iterations = Int.MAX_VALUE,
                        initialDelayMillis = 400,
                      )
                      .testTag("greeting_username_text"),
                  )
                }
              },
              colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
              ),
              actions = {
                if (uiState.isAdmin) {
                  val pendingOrdersCount = uiState.adminOrders.count {
                    !it.status.equals("SELESAI", ignoreCase = true)
                  }
                  IconButton(
                    onClick = { navController.navigate(AppRoutes.ADMIN_ORDERS) },
                    modifier = Modifier.testTag("top_admin_orders_button"),
                  ) {
                    BadgedBox(
                      badge = {
                        if (pendingOrdersCount > 0) {
                          Badge { Text(pendingOrdersCount.toString()) }
                        }
                      },
                    ) {
                      Icon(
                        imageVector = Icons.Filled.Inbox,
                        contentDescription = "Order Masuk",
                      )
                    }
                  }
                } else {
                  IconButton(
                    onClick = { navController.navigate(AppRoutes.CART) },
                    modifier = Modifier.testTag("top_cart_button"),
                  ) {
                    BadgedBox(
                      badge = {
                        if (uiState.totalCartBadgeCount > 0) {
                          Badge { Text(uiState.totalCartBadgeCount.toString()) }
                        }
                      },
                    ) {
                      Icon(
                        imageVector = Icons.Filled.ShoppingCart,
                        contentDescription = "Keranjang Saya",
                      )
                    }
                  }
                }
                IconButton(
                  onClick = { showNotificationsDialog = true },
                  modifier = Modifier.testTag("top_notifications_button"),
                ) {
                  BadgedBox(
                    badge = {
                      if (uiState.unreadNotificationCount > 0) {
                        Badge { Text(uiState.unreadNotificationCount.toString()) }
                      }
                    },
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Notifications,
                      contentDescription = "Notifikasi",
                      modifier = Modifier.graphicsLayer { rotationZ = bellRotation },
                    )
                  }
                }
                IconButton(
                  onClick = { navController.navigate(AppRoutes.SETTINGS) },
                  modifier = Modifier.testTag("top_settings_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Pengaturan",
                  )
                }
                IconButton(
                  onClick = { viewModel.refreshAllData(showFeedback = true) },
                  enabled = !uiState.isRefreshingAll,
                  modifier = Modifier.testTag("top_sync_all_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Sync,
                    contentDescription = "Segarkan dan Sinkronkan Semua Data",
                    tint = if (uiState.isRefreshingAll) {
                      MaterialTheme.colorScheme.primary
                    } else {
                      MaterialTheme.colorScheme.onSurface
                    },
                  )
                }
              },
            )
          }
        },
        bottomBar = {
          if (!useRail && isTopLevelRoute) {
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surface,
              tonalElevation = 4.dp,
            ) {
              topNavItems.forEach { item ->
                val selected = currentRoute == item.route
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateToTopLevel(item.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                      contentDescription = item.label,
                    )
                  },
                  label = {
                    Text(
                      text = item.label,
                      maxLines = 2,
                      textAlign = TextAlign.Center,
                      overflow = TextOverflow.Ellipsis,
                      style = MaterialTheme.typography.labelSmall,
                    )
                  },
                  colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
                  modifier = Modifier.testTag(item.testTag),
                )
              }
            }
          }
        },
      ) { innerPadding ->
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
          contentAlignment = Alignment.TopCenter,
        ) {
          NavHost(
            navController = navController,
            startDestination = AppRoutes.HOME,
            modifier = Modifier
              .widthIn(max = 920.dp)
              .fillMaxSize(),
          ) {
            composable(AppRoutes.HOME) {
              HomeScreen(
                uiState = uiState,
                onSearchQueryChange = viewModel::updateSearchQuery,
                onSelectScale = viewModel::selectCatalogScale,
                onSyncInternet = viewModel::refreshLiveInternetNews,
                onRefreshAll = { viewModel.refreshAllData(showFeedback = false) },
                onOpenCleaningForm = { navController.navigate(AppRoutes.ORDER_CLEANING) },
                onOpenServiceForm = { navController.navigate(AppRoutes.ORDER_SERVICE) },
                onOpenBongkarPasangForm = { navController.navigate(AppRoutes.ORDER_BONGKAR_PASANG) },
                onOrderUnitAc = { unit ->
                  selectedUnitForOrder = unit
                  navController.navigate(AppRoutes.ORDER_UNIT_AC)
                },
                onAddToCart = viewModel::addToCart,
                onOpenNotifications = { showNotificationsDialog = true },
                onOpenMaintenanceCard = { navController.navigate(AppRoutes.MAINTENANCE_HISTORY) },
              )
            }

            composable(AppRoutes.MAINTENANCE) {
              MaintenancePdfScreen(
                uiState = uiState,
                onRefresh = { viewModel.refreshAllData(showFeedback = false) },
                onUploadPdf = viewModel::uploadMaintenancePdf,
                onPreviewPdf = viewModel::prepareMaintenancePdfForPreview,
                onDownloadPdf = viewModel::downloadMaintenancePdf,
                onDeleteDocument = viewModel::deleteMaintenancePdf,
              )
            }

            composable(AppRoutes.MAINTENANCE_HISTORY) {
              MaintenanceCardScreen(
                uiState = uiState,
                onSaveCard = viewModel::saveMaintenanceCard,
                onDeleteCard = viewModel::deleteMaintenanceCard,
                onRefresh = { viewModel.refreshAllData(showFeedback = false) },
                onBack = { navController.popBackStack() },
              )
            }

            composable(AppRoutes.MY_REPORTS) {
              MyReportsScreen(
                uiState = uiState,
                onRefresh = { viewModel.refreshAllData(showFeedback = false) },
                onUploadPdf = viewModel::uploadAcReportPdf,
                onPreviewPdf = viewModel::prepareReportPdfForPreview,
                onDownloadPdf = viewModel::downloadAcReportPdf,
                onDeleteReport = viewModel::deleteAcReportPdf,
              )
            }

            composable(AppRoutes.ACCOUNT) {
              AccountScreen(
                uiState = uiState,
                onPickProfilePhoto = viewModel::saveProfilePhoto,
                onUpdateProfile = { wa, addr, lat, lng ->
                  viewModel.updateProfile(wa, addr, lat, lng) {
                    navigateToTopLevel(AppRoutes.HOME)
                  }
                },
                onUpdateOrderStatus = viewModel::updateOrderStatus,
                onDeleteOrder = viewModel::deleteOrder,
                onMarkNotifRead = viewModel::markNotificationRead,
                onLogout = viewModel::logout,
                onRefresh = { viewModel.refreshAllData(showFeedback = false) },
              )
            }

            composable(AppRoutes.ADMIN_ORDERS) {
              IncomingOrdersScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onRefresh = { viewModel.refreshAllData(showFeedback = false) },
                onUpdateOrderStatus = viewModel::updateOrderStatus,
                onDeleteOrder = viewModel::deleteOrder,
              )
            }

            composable(AppRoutes.CART) {
              CartScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onUpdateQty = viewModel::updateCartQuantity,
                onRemoveItem = viewModel::removeFromCart,
                onCheckout = { name, wa, addr, lat, lng ->
                  viewModel.checkoutCart(name, wa, addr, lat, lng) {
                    navController.popBackStack()
                  }
                },
              )
            }

            composable(AppRoutes.SETTINGS) {
              SettingsScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onSaveGasUrl = { url -> viewModel.saveGasWebAppUrl(url, true) },
                onSelectTheme = viewModel::saveTheme,
                onSavePollingAndNotifications = viewModel::savePollingAndNotifications,
              )
            }

            composable(AppRoutes.ORDER_CLEANING) {
              CleaningOrderScreen(
                settings = uiState.settings,
                isLoading = uiState.isLoading,
                onBack = { navController.popBackStack() },
                onSubmit = { name, wa, addr, lat, lng, brand, cap, acType, type ->
                  viewModel.submitCleaningOrder(name, wa, addr, lat, lng, brand, cap, acType, type) {
                    navController.popBackStack()
                  }
                },
              )
            }

            composable(AppRoutes.ORDER_SERVICE) {
              ServiceOrderScreen(
                settings = uiState.settings,
                isLoading = uiState.isLoading,
                onBack = { navController.popBackStack() },
                onSubmit = { name, wa, addr, lat, lng, brand, cap, acType, complaint ->
                  viewModel.submitServiceOrder(name, wa, addr, lat, lng, brand, cap, acType, complaint) {
                    navController.popBackStack()
                  }
                },
              )
            }

            composable(AppRoutes.ORDER_BONGKAR_PASANG) {
              BongkarPasangOrderScreen(
                settings = uiState.settings,
                isLoading = uiState.isLoading,
                onBack = { navController.popBackStack() },
                onSubmit = { name, wa, addr, lat, lng, dBrand, iBrand, cond, dLoc, iLoc, dCap, iCap, acType, mats ->
                  viewModel.submitBongkarPasangOrder(
                    name, wa, addr, lat, lng, dBrand, iBrand, cond, dLoc, iLoc, dCap, iCap, acType, mats,
                  ) {
                    navController.popBackStack()
                  }
                },
              )
            }

            composable(AppRoutes.ORDER_UNIT_AC) {
              val unit = selectedUnitForOrder
              if (unit != null) {
                UnitAcOrderScreen(
                  unit = unit,
                  settings = uiState.settings,
                  isLoading = uiState.isLoading,
                  onBack = { navController.popBackStack() },
                  onSubmit = { name, wa, addr, lat, lng, qty ->
                    viewModel.submitUnitOrder(name, wa, addr, lat, lng, unit, qty) {
                      navController.popBackStack()
                    }
                  },
                )
              }
            }
          }
        }
      }
    }

    val chatContext = when (currentRoute) {
      AppRoutes.ORDER_CLEANING -> "Jasa Cleaning AC"
      AppRoutes.ORDER_SERVICE -> "Jasa Servis AC"
      AppRoutes.ORDER_BONGKAR_PASANG -> "Jasa Bongkar Pasang AC"
      AppRoutes.ORDER_UNIT_AC -> selectedUnitForOrder?.let { "Unit ${it.brand} ${it.modelName}" }
      AppRoutes.CART -> "Keranjang Unit AC"
      AppRoutes.ADMIN_ORDERS -> "Order Masuk Admin"
      else -> null
    }
    DraggableLiveChatOverlay(
      modifier = Modifier.navigationBarsPadding(),
      extraContext = chatContext,
      adminWhatsapp = uiState.settings.adminWhatsapp,
      adminChatMessage = uiState.settings.adminChatMessage,
      defaultBottomPadding = if (isTopLevelRoute && !useRail) 96.dp else 24.dp,
    )
  }

  if (showNotificationsDialog) {
    NotificationsDialog(
      notifications = uiState.notifications,
      isAdmin = uiState.isAdmin,
      onMarkRead = viewModel::markNotificationRead,
      onDismiss = { showNotificationsDialog = false },
    )
  }
}
