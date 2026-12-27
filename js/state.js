import {
  DEFAULT_ADMIN_MESSAGE,
  DEFAULT_ADMIN_WA,
  DEFAULT_GAS_WEB_APP_URL,
} from "./config.js";

const STORAGE_KEY = "halo_client_nusa_web_state_v1";

function loadPersisted() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    return raw ? JSON.parse(raw) : {};
  } catch {
    return {};
  }
}

const persisted = loadPersisted();

export const state = {
  settings: {
    gasWebAppUrl: persisted.gasWebAppUrl || DEFAULT_GAS_WEB_APP_URL,
    apiToken: persisted.apiToken || "",
    themeStyle: persisted.themeStyle || "WHITE_ORANGE",
    appearanceMode: persisted.appearanceMode || "LIGHT",
    pollingIntervalSec: Number(persisted.pollingIntervalSec) || 15,
    notificationsEnabled: persisted.notificationsEnabled !== false,
    sessionToken: persisted.sessionToken || "",
    user: persisted.user || {
      userId: "",
      username: "",
      email: "",
      role: "CLIENT",
      whatsapp: "",
      defaultAddress: "",
      defaultLatitude: 0,
      defaultLongitude: 0,
      photoUrl: "",
    },
    adminWhatsapp: persisted.adminWhatsapp || DEFAULT_ADMIN_WA,
    adminChatMessage: persisted.adminChatMessage || DEFAULT_ADMIN_MESSAGE,
    lastSyncLabel: persisted.lastSyncLabel || "",
    localProfilePhotos:
      persisted.localProfilePhotos && typeof persisted.localProfilePhotos === "object"
        ? persisted.localProfilePhotos
        : {},
  },
  notifiedIds: Array.isArray(persisted.notifiedIds) ? persisted.notifiedIds : [],
  cartItems: Array.isArray(persisted.cartItems) ? persisted.cartItems : [],

  // Runtime state
  route: "home", // home | maintenance | maintenance_history | my_reports | account | settings | cart | admin_orders | order_cleaning | order_service | order_bongkar_pasang | order_unit_ac
  authStep: "LOGIN", // LOGIN | REGISTER | VERIFY_OTP | RESET_PASSWORD
  failedLoginCount: 0,
  showForgotPassword: false,
  pendingVerificationEmail: "",
  isLoading: false,
  isRefreshingAll: false,
  isOnline: navigator.onLine,
  isUploadingReport: false,
  isUploadingMaintenancePdf: false,
  searchQuery: "",
  selectedCatalogScale: "Semua",
  slideIndex: 0,
  cartTab: 0,
  adminOrdersTab: 0,
  accountTab: "MY_ORDERS",
  selectedUnitForOrder: null,

  // Data from spreadsheet
  slideshowAds: [],
  catalogUnits: [],
  serverMaintenanceCards: [],
  maintenanceCards: [],
  lastMaintenance: null,
  nextMaintenance: null,
  acPdfReports: [],
  maintenancePdfDocs: [],
  clientOptions: [],
  myOrders: [],
  adminOrders: [],
  remoteNotifications: [],
  localOrderNotifications: [],
  notifications: [],
  unreadNotificationCount: 0,
  reportsBackendNeedsUpdate: false,
  maintenanceDocsBackendNeedsUpdate: false,
};

export function persistState() {
  try {
    const data = {
      gasWebAppUrl: state.settings.gasWebAppUrl,
      apiToken: state.settings.apiToken,
      themeStyle: state.settings.themeStyle,
      appearanceMode: state.settings.appearanceMode,
      pollingIntervalSec: state.settings.pollingIntervalSec,
      notificationsEnabled: state.settings.notificationsEnabled,
      sessionToken: state.settings.sessionToken,
      user: state.settings.user,
      adminWhatsapp: state.settings.adminWhatsapp,
      adminChatMessage: state.settings.adminChatMessage,
      lastSyncLabel: state.settings.lastSyncLabel,
      localProfilePhotos: state.settings.localProfilePhotos,
      notifiedIds: state.notifiedIds.slice(-200),
      cartItems: state.cartItems,
    };
    localStorage.setItem(STORAGE_KEY, JSON.stringify(data));
  } catch {
    // Abaikan jika penyimpanan browser penuh / diblokir
  }
}

export function profilePhotoKey(user = state.settings.user) {
  return String(user?.userId || user?.username || "").trim().toLowerCase();
}

export function getLocalProfilePhoto(user = state.settings.user) {
  const key = profilePhotoKey(user);
  if (!key) return "";
  return state.settings.localProfilePhotos?.[key] || "";
}

export function setLocalProfilePhoto(dataUrl, user = state.settings.user) {
  const key = profilePhotoKey(user);
  if (!key) return;
  if (!state.settings.localProfilePhotos || typeof state.settings.localProfilePhotos !== "object") {
    state.settings.localProfilePhotos = {};
  }
  state.settings.localProfilePhotos[key] = dataUrl || "";
  persistState();
}

export function isLoggedIn() {
  return Boolean(state.settings.sessionToken && state.settings.user.username);
}

export function isAdmin() {
  return String(state.settings.user.role || "").toUpperCase() === "ADMIN";
}

export function totalCartUnitsCount() {
  return state.cartItems.reduce((sum, item) => sum + (Number(item.quantity) || 0), 0);
}

export function activeMyOrdersCount() {
  return state.myOrders.filter((o) => !String(o.status).toUpperCase().includes("SELESAI")).length;
}

export function totalCartBadgeCount() {
  return totalCartUnitsCount() + activeMyOrdersCount();
}

export function pendingAdminOrdersCount() {
  return state.adminOrders.filter((o) => !String(o.status).toUpperCase().includes("SELESAI")).length;
}

export function applyThemeToDocument() {
  const root = document.documentElement;
  root.setAttribute("data-theme", state.settings.themeStyle || "WHITE_ORANGE");
  let mode = state.settings.appearanceMode || "LIGHT";
  if (mode === "SYSTEM") {
    mode = window.matchMedia?.("(prefers-color-scheme: dark)").matches ? "DARK" : "LIGHT";
  }
  root.setAttribute("data-mode", mode);
  const metaTheme = document.querySelector('meta[name="theme-color"]');
  if (metaTheme) {
    const primaryColors = {
      WHITE_ORANGE: "#E65100",
      APRICOT_MINIMAL: "#EA580C",
      SUNSET_AMBER: "#D9480F",
      CHARCOAL_ORANGE: "#FF6B00",
    };
    metaTheme.setAttribute("content", primaryColors[state.settings.themeStyle] || "#E65100");
  }
}
