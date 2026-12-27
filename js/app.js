import {
  parseAcPdfReports,
  parseCatalogItems,
  parseClientOptions,
  parseCombinedOrders,
  parseMaintenanceRecords,
  parseNotifications,
  parseSlideshowAds,
  postGasAction,
} from "./api.js";
import { CATALOG_REF, FALLBACK_SLIDES, ICONS } from "./config.js";
import {
  compressImageToJpegBase64,
  deriveMaintenanceFromCompletedCleaningOrders,
  escapeHtml,
  fallbackImageForScale,
  formatIdr,
  formatWithPlus62,
  isMobileBrowser,
  isValidIndonesiaNumber,
  normalizeImageUrl,
  nowFormatted,
  openAdminWhatsApp,
  openGoogleMaps,
  openWhatsAppChat,
  readFileAsBase64,
  reverseGeocode,
  safeHttpUrl,
  safePhotoUrl,
  stripToLocalDigits,
  triggerBase64PdfDownload,
} from "./helpers.js";
import {
  applyThemeToDocument,
  getLocalProfilePhoto,
  isAdmin,
  isLoggedIn,
  pendingAdminOrdersCount,
  persistState,
  setLocalProfilePhoto,
  state,
  totalCartBadgeCount,
} from "./state.js";
import {
  renderAccountView,
  renderAdminOrdersView,
  renderAuthHtml,
  renderBongkarPasangOrderView,
  renderCartView,
  renderCleaningOrderView,
  renderMaintenanceCardsView,
  renderPdfDocsView,
  renderServiceOrderView,
  renderSettingsView,
  renderUnitOrderView,
} from "./views-secondary.js";

const appRoot = document.getElementById("app");
const modalRoot = document.getElementById("modal-root");
const toastRoot = document.getElementById("toast-root");
const chatFabRoot = document.getElementById("chat-fab-root");

const authDraft = {
  username: "",
  email: "",
  password: "",
  confirmPassword: "",
  otp: "",
  newPassword: "",
  showPass: false,
};

function makeEmptyOrderDrafts() {
  const u = state.settings.user;
  const wa = stripToLocalDigits(u.whatsapp);
  const name = u.username || "";
  const addr = u.defaultAddress || "";
  const lat = Number(u.defaultLatitude) || 0;
  const lng = Number(u.defaultLongitude) || 0;
  return {
    cl: { name, wa, address: "", lat: 0, lng: 0, brand: "", capacity: "", acType: "Inverter", cleaningType: "Cuci AC Biasa" },
    sv: { name, wa, address: "", lat: 0, lng: 0, brand: "", capacity: "", acType: "Inverter", complaint: "" },
    bp: {
      name, wa, address: "", lat: 0, lng: 0,
      dismantleBrand: "", installBrand: "", acType: "Inverter",
      installCondition: "AC Baru", dismantleLocation: "", installLocation: "",
      dismantleCapacity: "", installCapacity: "",
      useBracketOutdoor: false, qtyBracketOutdoor: "1",
      useBracketIndoor: false, qtyBracketIndoor: "1",
      useDinabolt: false, qtyDinabolt: "4",
      useKabelAc: false, qtyKabelAc: "5",
      usePipaAc: false, qtyPipaAc: "3", pipaAcPk: "0.5 PK",
      usePipaDrainase: false, qtyPipaDrainase: "3", drainaseType: "Selang Fleksibel",
    },
    un: { name, wa, address: addr, lat: 0, lng: 0, qty: 1 },
    ct: { name, wa, address: addr, lat: 0, lng: 0 },
    ac: { wa, address: addr, lat, lng },
  };
}

let drafts = makeEmptyOrderDrafts();
let slideTimer = null;
let pollTimer = null;
let fabPos = { x: null, y: null };
let isSyncing = false;

function showToast(message, isError = false) {
  if (!message) return;
  const el = document.createElement("div");
  el.className = `toast${isError ? " error" : ""}`;
  el.textContent = message;
  toastRoot.appendChild(el);
  setTimeout(() => el.remove(), 3400);
}

function gasCall(action, payload = {}, overrideUrl = "", overrideToken = "") {
  return postGasAction({
    webAppUrl: overrideUrl || state.settings.gasWebAppUrl,
    apiToken: state.settings.apiToken,
    action,
    token: overrideToken !== "" ? overrideToken : state.settings.sessionToken,
    payload,
  });
}

function isSessionExpiredMessage(msg) {
  const s = String(msg || "").toLowerCase();
  return s.includes("token sesi") || s.includes("sesi berakhir") || s.includes("kedaluwarsa");
}

function maybeNotifyBrowser(title, body) {
  if (!state.settings.notificationsEnabled) return;
  if (!("Notification" in window) || Notification.permission !== "granted") return;
  try {
    new Notification(title, { body, icon: "./assets/ic_app_logo_clean.png" });
  } catch {
    // Abaikan jika browser membatasi Notification constructor
  }
}

function mergeNotifications() {
  if (!isLoggedIn()) {
    state.notifications = [];
    state.unreadNotificationCount = 0;
    return;
  }
  const u = state.settings.user;
  const missing = [];
  if (!safePhotoUrl(getLocalProfilePhoto(u)) && !safePhotoUrl(u.photoUrl)) missing.push("Foto Profil");
  if (!isValidIndonesiaNumber(u.whatsapp)) missing.push("No WhatsApp (+62)");
  if (!u.defaultAddress) missing.push("Alamat Default");

  const profileNotif = missing.length > 0
    ? {
        notifId: "LOCAL-COMPLETE-PROFILE",
        title: "Lengkapi Data Akun Saya",
        message: `Data berikut belum lengkap: ${missing.join(", ")}. Buka menu Akun Saya untuk melengkapinya.`,
        readFlag: false,
        createdAt: "Wajib dilengkapi",
      }
    : null;

  const remote = state.remoteNotifications.filter((n) => n.notifId !== "LOCAL-COMPLETE-PROFILE");
  const merged = [...(profileNotif ? [profileNotif] : []), ...state.localOrderNotifications, ...remote];
  state.notifications = merged;
  state.unreadNotificationCount = merged.filter((n) => !n.readFlag).length;
}

function applyDerivedMaintenance() {
  const source = isAdmin() ? state.adminOrders : state.myOrders;
  const derived = deriveMaintenanceFromCompletedCleaningOrders(source);
  const derivedIds = new Set(derived.map((c) => c.recordId));
  const pendingCleaningIds = new Set(
    source
      .filter((o) => o.orderType === "CLEANING" && !String(o.status).toUpperCase().includes("SELESAI"))
      .map((o) => `MNT-${o.orderId}`)
  );
  state.lastMaintenance = derived[0] || null;
  state.nextMaintenance = derived[0] || null;
  state.maintenanceCards = [
    ...derived,
    ...state.serverMaintenanceCards.filter((c) => !derivedIds.has(c.recordId) && !pendingCleaningIds.has(c.recordId)),
  ];
}

async function syncAllData({ showFeedback = false } = {}) {
  if (!isLoggedIn() || !state.settings.gasWebAppUrl || isSyncing) return;
  isSyncing = true;
  if (showFeedback) {
    state.isRefreshingAll = true;
    render();
  }

  try {
    const resp = await gasCall("syncAll");
    state.isOnline = true;
    if (resp.success) {
      if (resp.adminWhatsapp) state.settings.adminWhatsapp = resp.adminWhatsapp;
      if (resp.adminChatMessage) state.settings.adminChatMessage = resp.adminChatMessage;
      if (resp.user && resp.user.userId) {
        state.settings.user = {
          ...state.settings.user,
          ...resp.user,
          defaultLatitude: resp.user.defaultLatitude || state.settings.user.defaultLatitude || 0,
          defaultLongitude: resp.user.defaultLongitude || state.settings.user.defaultLongitude || 0,
        };
      }
      const adminNow = isAdmin() || String(resp.user?.role || "").toUpperCase() === "ADMIN";
      state.slideshowAds = parseSlideshowAds(resp.slideshow);
      state.catalogUnits = parseCatalogItems(resp.items);
      state.serverMaintenanceCards = parseMaintenanceRecords(resp.maintenanceCards);
      state.acPdfReports = parseAcPdfReports(resp.acReports);
      state.maintenancePdfDocs = parseAcPdfReports(resp.maintenancePdfs);
      state.reportsBackendNeedsUpdate = false;
      state.maintenanceDocsBackendNeedsUpdate = false;
      const combinedOrders = parseCombinedOrders(resp);
      if (adminNow) {
        state.adminOrders = combinedOrders;
        state.clientOptions = parseClientOptions(resp.clients);
      } else {
        state.myOrders = combinedOrders;
      }

      const incomingNotifs = parseNotifications(resp.notifications);
      const unreadNew = incomingNotifs.filter((n) => !n.readFlag && !state.notifiedIds.includes(n.notifId));
      unreadNew.forEach((n) => {
        state.notifiedIds.push(n.notifId);
        maybeNotifyBrowser(n.title, n.message);
      });
      state.remoteNotifications = incomingNotifs;
      applyDerivedMaintenance();
      mergeNotifications();
      state.settings.lastSyncLabel = nowFormatted();
      persistState();
      if (showFeedback) showToast("Semua data berhasil disinkronkan.");
    } else if (isSessionExpiredMessage(resp.message)) {
      await handleLogout("Sesi Anda berakhir di server. Silakan masuk kembali.");
      return;
    } else if (showFeedback) {
      showToast(resp.message || "Gagal menyinkronkan data.", true);
    }
  } catch (err) {
    if (isSessionExpiredMessage(err.message)) {
      await handleLogout("Sesi Anda berakhir. Silakan masuk kembali.");
      return;
    }
    if (!navigator.onLine) state.isOnline = false;
    if (showFeedback) showToast(err.message || "Gagal menghubungi server.", true);
  } finally {
    isSyncing = false;
    state.isRefreshingAll = false;
    render();
  }
}

function startPolling() {
  if (pollTimer) clearInterval(pollTimer);
  const sec = Math.max(10, Math.min(300, Number(state.settings.pollingIntervalSec) || 15));
  pollTimer = setInterval(() => {
    if (isLoggedIn() && navigator.onLine && document.visibilityState === "visible") {
      syncAllData({ showFeedback: false });
    }
  }, sec * 1000);
}

function startSlider() {
  if (slideTimer) clearInterval(slideTimer);
  slideTimer = setInterval(() => {
    if (!isLoggedIn() || state.route !== "home") return;
    const slides = state.slideshowAds.length > 0 ? state.slideshowAds : FALLBACK_SLIDES;
    if (slides.length <= 1) return;
    state.slideIndex = (state.slideIndex + 1) % slides.length;
    const track = document.getElementById("slider-track");
    if (track) track.style.transform = `translateX(-${state.slideIndex * 100}%)`;
    document.querySelectorAll(".slider-dot").forEach((dot, idx) => {
      dot.classList.toggle("active", idx === state.slideIndex);
    });
  }, 4500);
}

async function handleLogout(reason = "") {
  try {
    if (state.settings.sessionToken) {
      await gasCall("logout", {});
    }
  } catch {
    // Abaikan error logout jaringan
  }
  if (pollTimer) clearInterval(pollTimer);
  state.settings.sessionToken = "";
  state.settings.user = {
    userId: "", username: "", email: "", role: "CLIENT",
    whatsapp: "", defaultAddress: "", defaultLatitude: 0, defaultLongitude: 0, photoUrl: "",
  };
  state.settings.lastSyncLabel = "";
  state.authStep = "LOGIN";
  state.route = "home";
  state.slideshowAds = [];
  state.catalogUnits = [];
  state.serverMaintenanceCards = [];
  state.maintenanceCards = [];
  state.lastMaintenance = null;
  state.nextMaintenance = null;
  state.acPdfReports = [];
  state.maintenancePdfDocs = [];
  state.clientOptions = [];
  state.myOrders = [];
  state.adminOrders = [];
  state.remoteNotifications = [];
  state.localOrderNotifications = [];
  state.notifications = [];
  state.unreadNotificationCount = 0;
  state.cartItems = [];
  persistState();
  render();
  showToast(reason || "Anda telah keluar dari akun.", Boolean(reason));
}

function recordLocalOrderNotification(orderId, orderType, label, detail) {
  const item = {
    notifId: `LOCAL-ORD-${orderType}-${orderId}-${Date.now()}`,
    title: `Status Order: ${label}`,
    message: `Order ${orderId} (${detail}) telah disimpan. Status saat ini: MENUNGGU.`,
    readFlag: false,
    createdAt: nowFormatted(),
  };
  state.localOrderNotifications = [item, ...state.localOrderNotifications].slice(0, 30);
  mergeNotifications();
  maybeNotifyBrowser(item.title, item.message);
}

function renderHomeView() {
  const slides = state.slideshowAds.length > 0 ? state.slideshowAds : FALLBACK_SLIDES;
  if (state.slideIndex >= slides.length) state.slideIndex = 0;
  const query = state.searchQuery.trim().toLowerCase();
  const filtered = state.catalogUnits.filter((u) => {
    const scaleOk = state.selectedCatalogScale === "Semua" ||
      String(u.scale).toLowerCase() === state.selectedCatalogScale.toLowerCase();
    const qOk = !query || `${u.brand} ${u.modelName} ${u.scale} ${u.pk} ${u.specs}`.toLowerCase().includes(query);
    return scaleOk && qOk;
  });

  return `
    <div class="input-wrap">
      <span class="input-icon-left">${ICONS.search}</span>
      <input class="input has-icon-left ${state.searchQuery ? "has-action-right" : ""}" data-field="home_search" value="${escapeHtml(state.searchQuery)}" placeholder="Cari produk atau tipe AC...">
      ${state.searchQuery ? `<button type="button" class="input-action-right" data-action="clear-search">${ICONS.close}</button>` : ""}
    </div>

    <div class="col" style="gap:6px;">
      <h2 class="section-title">Produk AC Terupdate</h2>
      <div class="slider-wrap">
        <div class="slider-track" id="slider-track" style="transform:translateX(-${state.slideIndex * 100}%);">
          ${slides.map((ad) => {
            const fb = fallbackImageForScale(ad.category);
            const img = safeHttpUrl(ad.imageUrl) || fb;
            const prodUrl = safeHttpUrl(ad.productUrl);
            return `
              <div class="slide-item" ${prodUrl ? `data-action="open-ext" data-url="${escapeHtml(prodUrl)}"` : ""}>
                <img src="${escapeHtml(img)}" alt="${escapeHtml(ad.title)}" onerror="this.src='${fb}'">
                <div class="slide-scrim"></div>
                <span class="slide-badge">${escapeHtml(ad.category)} • ${escapeHtml(ad.brand)}</span>
                <div class="slide-caption">
                  <h3>${escapeHtml(ad.title)}</h3>
                  <p>${escapeHtml(ad.subtitle)}</p>
                </div>
              </div>
            `;
          }).join("")}
        </div>
      </div>
      <div class="slider-dots">
        ${slides.map((_, i) => `<button type="button" class="slider-dot ${i === state.slideIndex ? "active" : ""}" data-action="go-slide" data-idx="${i}" aria-label="Slide ${i + 1}"></button>`).join("")}
      </div>
    </div>

    <div class="two-col">
      <button type="button" class="maint-tile" data-action="nav" data-route="maintenance_history">
        <div class="maint-tile-head">
          <span class="maint-tile-icon">${ICONS.history}</span>
          <span class="maint-tile-title">Maintenance Terakhir</span>
        </div>
        <div class="date">${escapeHtml(state.lastMaintenance?.lastServiceDate || "Belum ada")}</div>
        <div class="text-xs text-muted maint-tile-detail">${escapeHtml(state.lastMaintenance ? [state.lastMaintenance.unitLabel, state.lastMaintenance.brand].filter(Boolean).join(" • ") : "Muncul setelah order Jasa Cleaning AC selesai")}</div>
      </button>
      <button type="button" class="maint-tile" data-action="nav" data-route="maintenance_history">
        <div class="maint-tile-head">
          <span class="maint-tile-icon">${ICONS.calendar}</span>
          <span class="maint-tile-title">Jadwal Akan Datang</span>
        </div>
        <div class="date">${escapeHtml(state.nextMaintenance?.nextScheduleDate || "Belum terjadwal")}</div>
        <div class="text-xs text-muted maint-tile-detail">${escapeHtml(state.nextMaintenance ? [state.nextMaintenance.unitLabel, state.nextMaintenance.brand].filter(Boolean).join(" • ") : "Otomatis +3 bulan dari cleaning terakhir")}</div>
      </button>
    </div>

    <div class="col" style="gap:10px;">
      <h2 class="section-title">Order Produk Jasa AC</h2>
      <div class="three-col">
        <button type="button" class="service-tile" data-action="nav" data-route="order_cleaning">
          <div class="service-icon-box">${ICONS.cleaning}</div>
          <span>Jasa Cleaning AC</span>
        </button>
        <button type="button" class="service-tile" data-action="nav" data-route="order_service">
          <div class="service-icon-box">${ICONS.wrench}</div>
          <span>Jasa Servis AC</span>
        </button>
        <button type="button" class="service-tile" data-action="nav" data-route="order_bongkar_pasang">
          <div class="service-icon-box">${ICONS.construct}</div>
          <span>Bongkar Pasang AC</span>
        </button>
      </div>
    </div>

    <div class="col" style="gap:10px;">
      <h2 class="section-title">Order Unit AC Baru</h2>
      <div class="chip-row">
        ${CATALOG_REF.acScales.map((sc) => `
          <button type="button" class="chip ${state.selectedCatalogScale === sc ? "selected" : ""}" data-action="select-scale" data-scale="${escapeHtml(sc)}">
            ${escapeHtml(sc)}
          </button>
        `).join("")}
      </div>
      ${filtered.length === 0 ? `
        <div class="card muted empty-state">
          <strong>Katalog AC belum tersedia untuk filter ini</strong>
          <span class="text-sm">Pastikan URL Apps Script terhubung lalu tekan Sinkronkan Katalog.</span>
          <button type="button" class="btn btn-outline btn-sm" data-action="sync-all">Sinkronkan Katalog</button>
        </div>
      ` : `
        <div class="catalog-grid">
          ${filtered.map((unit) => {
            const fb = fallbackImageForScale(unit.scale);
            const img = safeHttpUrl(unit.imageUrl) || fb;
            return `
              <div class="card">
                <div class="row" style="align-items:flex-start;">
                  <img class="catalog-img" src="${escapeHtml(img)}" alt="${escapeHtml(unit.brand + " " + unit.modelName)}" onerror="this.src='${fb}'">
                  <div class="col flex-1" style="gap:4px;">
                    <div class="row-wrap">
                      <span class="pill">${escapeHtml(unit.scale)}</span>
                      ${unit.pk ? `<span class="pill secondary">${escapeHtml(unit.pk)} • ${escapeHtml(unit.btu)}</span>` : ""}
                    </div>
                    <strong>${escapeHtml(unit.brand)} ${escapeHtml(unit.modelName)}</strong>
                    <span class="text-xs text-muted">${escapeHtml(unit.inverterType)} • ${escapeHtml(unit.specs)}</span>
                  </div>
                </div>
                <div class="row-between">
                  <div class="col" style="gap:2px;">
                    <span class="price-text">${formatIdr(unit.priceBalikpapanIdr)}</span>
                    <span class="text-xs text-muted">${escapeHtml(unit.priceSource || "Harga Balikpapan")} • ${escapeHtml(unit.stockStatus)}</span>
                  </div>
                  <div class="row" style="gap:4px;">
                    ${!isAdmin() ? `
                      <button type="button" class="icon-btn" title="Tambah ke Keranjang" data-action="add-cart" data-unit-id="${escapeHtml(unit.unitId)}" style="color:var(--primary);">
                        ${ICONS.addCart}
                      </button>
                    ` : ""}
                    <button type="button" class="btn btn-primary btn-sm" data-action="order-unit" data-unit-id="${escapeHtml(unit.unitId)}">
                      Order Unit
                    </button>
                  </div>
                </div>
              </div>
            `;
          }).join("")}
        </div>
      `}
    </div>
  `;
}

function renderChatFab() {
  const ctxMap = {
    order_cleaning: "Jasa Cleaning AC",
    order_service: "Jasa Servis AC",
    order_bongkar_pasang: "Jasa Bongkar Pasang AC",
    order_unit_ac: state.selectedUnitForOrder ? `Unit ${state.selectedUnitForOrder.brand} ${state.selectedUnitForOrder.modelName}` : null,
    cart: "Keranjang Unit AC",
    admin_orders: "Order Masuk Admin",
  };
  const posStyle = fabPos.x !== null && fabPos.y !== null
    ? `left:${fabPos.x}px;top:${fabPos.y}px;right:auto;bottom:auto;`
    : "";
  chatFabRoot.innerHTML = `
    <div id="live-chat-fab" class="chat-fab" style="${posStyle}" role="button" tabindex="0" aria-label="Live Chat Admin WhatsApp" data-context="${escapeHtml(ctxMap[state.route] || "")}">
      <div class="chat-fab-circle">${ICONS.support}</div>
      <span class="chat-fab-label">Chat Admin</span>
    </div>
  `;
  const el = document.getElementById("live-chat-fab");
  if (!el) return;

  let dragging = false;
  let moved = false;
  let startX = 0;
  let startY = 0;
  let origLeft = 0;
  let origTop = 0;

  el.addEventListener("pointerdown", (e) => {
    dragging = true;
    moved = false;
    const rect = el.getBoundingClientRect();
    startX = e.clientX;
    startY = e.clientY;
    origLeft = rect.left;
    origTop = rect.top;
    el.setPointerCapture?.(e.pointerId);
  });
  el.addEventListener("pointermove", (e) => {
    if (!dragging) return;
    const dx = e.clientX - startX;
    const dy = e.clientY - startY;
    if (Math.abs(dx) > 4 || Math.abs(dy) > 4) moved = true;
    if (!moved) return;
    const maxX = window.innerWidth - el.offsetWidth - 8;
    const maxY = window.innerHeight - el.offsetHeight - 8;
    fabPos.x = Math.max(8, Math.min(maxX, origLeft + dx));
    fabPos.y = Math.max(8, Math.min(maxY, origTop + dy));
    el.style.left = `${fabPos.x}px`;
    el.style.top = `${fabPos.y}px`;
    el.style.right = "auto";
    el.style.bottom = "auto";
  });
  el.addEventListener("pointerup", () => {
    dragging = false;
    if (!moved) {
      openAdminWhatsApp(
        el.dataset.context || "",
        state.settings.adminWhatsapp,
        state.settings.adminChatMessage
      );
    }
  });
}

function render() {
  applyThemeToDocument();
  if (!isLoggedIn()) {
    appRoot.innerHTML = renderAuthHtml(authDraft);
    renderChatFab();
    return;
  }

  const admin = isAdmin();
  const topNav = [
    { route: "home", label: "Home", icon: ICONS.home, iconOutline: ICONS.homeOutline },
    { route: "maintenance", label: "Kartu Maintenance", icon: ICONS.badge, iconOutline: ICONS.badgeOutline },
    { route: "my_reports", label: admin ? "Laporan AC Client" : "Laporan AC Saya", icon: ICONS.assignment, iconOutline: ICONS.assignmentOutline },
    { route: "account", label: "Akun Saya", icon: ICONS.person, iconOutline: ICONS.personOutline },
  ];
  const isTopLevel = topNav.some((n) => n.route === state.route);
  const adminWaitingCount = state.adminOrders.filter((o) => {
    const st = String(o.status || "").trim().toUpperCase();
    return !st.includes("SELESAI") && !st.includes("PROSES");
  }).length;
  const adminProcessingCount = state.adminOrders.filter((o) => {
    const st = String(o.status || "").trim().toUpperCase();
    return st.includes("PROSES") && !st.includes("SELESAI");
  }).length;
  const adminDoneCount = state.adminOrders.filter((o) => String(o.status || "").trim().toUpperCase().includes("SELESAI")).length;
  const adminHeaderTitle =
    state.adminOrdersTab === 0
      ? `Order Masuk (${adminWaitingCount})`
      : state.adminOrdersTab === 1
      ? `Order Diproses (${adminProcessingCount})`
      : `Order Selesai (${adminDoneCount})`;

  const subTitles = {
    maintenance_history: "Riwayat & Jadwal Maintenance",
    cart: "Keranjang Saya",
    admin_orders: adminHeaderTitle,
    settings: "Pengaturan",
    order_cleaning: "Order Jasa Cleaning AC",
    order_service: "Order Jasa Servis AC",
    order_bongkar_pasang: "Order Bongkar Pasang AC",
    order_unit_ac: "Order Unit AC Baru",
  };

  let bodyHtml = "";
  switch (state.route) {
    case "home": bodyHtml = renderHomeView(); break;
    case "maintenance": bodyHtml = renderPdfDocsView({ mode: "maintenance" }); break;
    case "maintenance_history": bodyHtml = renderMaintenanceCardsView(); break;
    case "my_reports": bodyHtml = renderPdfDocsView({ mode: "reports" }); break;
    case "account": bodyHtml = renderAccountView(drafts.ac); break;
    case "settings": bodyHtml = renderSettingsView(); break;
    case "cart": bodyHtml = renderCartView(drafts.ct); break;
    case "admin_orders": bodyHtml = renderAdminOrdersView(); break;
    case "order_cleaning": bodyHtml = renderCleaningOrderView(drafts.cl); break;
    case "order_service": bodyHtml = renderServiceOrderView(drafts.sv); break;
    case "order_bongkar_pasang": bodyHtml = renderBongkarPasangOrderView(drafts.bp); break;
    case "order_unit_ac": bodyHtml = renderUnitOrderView(state.selectedUnitForOrder, drafts.un); break;
    default: bodyHtml = renderHomeView();
  }

  const runningSubtitle = admin
    ? "Mode Admin • Pantau order masuk & kartu maintenance"
    : "Layanan AC terpercaya • Residensial, Komersial & Industrial";
  const bannerText = `Halo, ${state.settings.user.username}  •  ${runningSubtitle}`;
  const cartBadge = totalCartBadgeCount();
  const pendingAdmin = pendingAdminOrdersCount();

  appRoot.innerHTML = `
    <div class="shell">
      ${isTopLevel ? `
        <aside class="nav-rail" aria-label="Navigasi utama">
          <div class="rail-brand">
            <img src="./assets/ic_app_logo_clean.png" alt="Logo Halosahabat Nusa">
            <div class="rail-brand-text">
              <strong>Halosahabat Nusa</strong>
              <span>${escapeHtml(state.settings.user.role)}</span>
            </div>
          </div>
          ${topNav.map((item) => {
            const active = state.route === item.route;
            return `
            <button type="button" class="rail-item ${active ? "active" : ""}" data-action="nav" data-route="${item.route}">
              <span style="width:24px;height:24px;display:inline-flex;flex-shrink:0;">${active ? item.icon : item.iconOutline}</span>
              <span>${escapeHtml(item.label)}</span>
            </button>`;
          }).join("")}
          <div class="rail-footer">Web App • Terintegrasi Google Spreadsheet</div>
        </aside>
      ` : ""}

      <div class="shell-main">
        <header class="topbar">
          ${isTopLevel ? `
            <div class="topbar-title-wrap">
              <span class="net-dot ${state.isOnline ? "online" : "offline"}" title="${state.isOnline ? "Online" : "Offline"}">
                ${state.isOnline ? ICONS.wifiOn : ICONS.wifiOff}
              </span>
              <div class="marquee-wrap">
                <span class="marquee-text">${escapeHtml(bannerText)}</span>
              </div>
            </div>
            <div class="topbar-actions">
              ${admin ? `
                <button type="button" class="icon-btn" title="Order Masuk" data-action="nav" data-route="admin_orders">
                  ${ICONS.inbox}
                  ${pendingAdmin > 0 ? `<span class="badge">${pendingAdmin}</span>` : ""}
                </button>
              ` : `
                <button type="button" class="icon-btn" title="Keranjang Saya" data-action="nav" data-route="cart">
                  ${ICONS.cart}
                  ${cartBadge > 0 ? `<span class="badge">${cartBadge}</span>` : ""}
                </button>
              `}
              <button type="button" class="icon-btn ${state.unreadNotificationCount > 0 ? "wobble" : ""}" title="Notifikasi" data-action="open-notifs">
                ${ICONS.bell}
                ${state.unreadNotificationCount > 0 ? `<span class="badge">${state.unreadNotificationCount}</span>` : ""}
              </button>
              <button type="button" class="icon-btn" title="Pengaturan" data-action="nav" data-route="settings">
                ${ICONS.settings}
              </button>
              <button type="button" class="icon-btn ${state.isRefreshingAll ? "spinning" : ""}" title="Sinkronkan Semua Data" data-action="sync-all">
                ${ICONS.sync}
              </button>
            </div>
          ` : `
            <button type="button" class="icon-btn" title="Kembali" data-action="nav" data-route="home">
              ${ICONS.back}
            </button>
            <h1 class="topbar-title flex-1">${escapeHtml(subTitles[state.route] || "Halosahabat Nusa")}</h1>
            ${state.route === "admin_orders" ? `
              <button type="button" class="icon-btn ${state.isRefreshingAll ? "spinning" : ""}" title="Segarkan" data-action="sync-all">${ICONS.sync}</button>
            ` : ""}
          `}
        </header>

        <main class="content-area">${bodyHtml}</main>
      </div>
    </div>

    ${isTopLevel ? `
      <nav class="bottom-nav" aria-label="Navigasi bawah">
        ${topNav.map((item) => {
          const active = state.route === item.route;
          return `
          <button type="button" class="bnav-item ${active ? "active" : ""}" data-action="nav" data-route="${item.route}">
            <span class="bnav-pill">${active ? item.icon : item.iconOutline}</span>
            <span class="bnav-label">${escapeHtml(item.label)}</span>
          </button>`;
        }).join("")}
      </nav>
    ` : ""}
  `;

  renderChatFab();
}

let activeCameraStream = null;

function stopActiveCamera() {
  if (activeCameraStream) {
    activeCameraStream.getTracks().forEach((t) => t.stop());
    activeCameraStream = null;
  }
}

function closeModal() {
  stopActiveCamera();
  modalRoot.innerHTML = "";
}

async function handleProfilePhotoFile(file) {
  if (!file) return;
  try {
    const { fileName, base64, dataUrl } = await compressImageToJpegBase64(file, 640, 0.82);
    // Simpan lokal segera seperti APK agar preview selalu tampil dan tersimpan per akun
    setLocalProfilePhoto(dataUrl);
    state.isLoading = true;
    mergeNotifications();
    render();
    try {
      const waValue = drafts.ac.wa ? formatWithPlus62(drafts.ac.wa) : (state.settings.user.whatsapp || "");
      const addrValue = drafts.ac.address || state.settings.user.defaultAddress || "";
      const latValue = Number(drafts.ac.lat) || Number(state.settings.user.defaultLatitude) || 0;
      const lngValue = Number(drafts.ac.lng) || Number(state.settings.user.defaultLongitude) || 0;
      const resp = await gasCall("updateProfile", {
        whatsapp: waValue,
        defaultAddress: addrValue,
        defaultLatitude: latValue,
        defaultLongitude: lngValue,
        photoBase64: base64,
        photoFileName: fileName,
        photoMimeType: "image/jpeg",
      });
      if (!resp.success) throw new Error(resp.message || "Gagal mengunggah foto profil ke server.");
      if (resp.photoUrl) {
        state.settings.user.photoUrl = normalizeImageUrl(resp.photoUrl) || resp.photoUrl;
        persistState();
      }
      mergeNotifications();
      showToast("Foto profil berhasil diperbarui.");
    } catch (syncErr) {
      showToast(`Foto profil tersimpan di perangkat ini. Sinkron server tertunda: ${syncErr.message}`, true);
    }
  } catch (err) {
    showToast(err.message || "Gagal memproses foto profil.", true);
  } finally {
    state.isLoading = false;
    render();
  }
}

function openPhotoSourceModal() {
  modalRoot.innerHTML = `
    <div class="modal-backdrop" data-action="close-modal-bg">
      <div class="modal-panel" style="max-width:400px;">
        <div class="row-between">
          <h3 class="section-title">Pilih Foto Profil</h3>
          <button type="button" class="icon-btn" data-action="close-modal" aria-label="Tutup">${ICONS.close}</button>
        </div>
        <p class="text-sm text-muted" style="margin:0;">
          Tambahkan foto profil langsung dari kamera atau unggah dari galeri.
        </p>
        <div class="col" style="gap:10px;">
          <button type="button" class="btn btn-primary btn-block" data-action="photo-source-camera">
            ${ICONS.camera}
            <span>Ambil dari Kamera</span>
          </button>
          <button type="button" class="btn btn-outline btn-block" data-action="photo-source-gallery">
            ${ICONS.gallery}
            <span>Upload dari Galeri</span>
          </button>
        </div>
        <div class="row" style="justify-content:flex-end;">
          <button type="button" class="btn btn-text btn-sm" data-action="close-modal">Batal</button>
        </div>
      </div>
    </div>
  `;
}

async function openLiveCameraModal(facingMode = "user") {
  stopActiveCamera();
  let capturedBlob = null;
  let capturedUrl = "";
  let currentFacing = facingMode;

  const drawError = (msg) => {
    modalRoot.innerHTML = `
      <div class="modal-backdrop" data-action="close-modal-bg">
        <div class="modal-panel" style="max-width:420px;">
          <div class="row-between">
            <h3 class="section-title">Kamera Tidak Tersedia</h3>
            <button type="button" class="icon-btn" data-action="close-modal" aria-label="Tutup">${ICONS.close}</button>
          </div>
          <div class="banner error">${escapeHtml(msg)}</div>
          <div class="col" style="gap:10px;">
            <button type="button" class="btn btn-primary btn-block" data-action="photo-source-camera-native">
              ${ICONS.camera}
              <span>Pilih / Buka Kamera Perangkat</span>
            </button>
            <button type="button" class="btn btn-outline btn-block" data-action="photo-source-gallery">
              ${ICONS.gallery}
              <span>Upload dari Galeri</span>
            </button>
          </div>
        </div>
      </div>
    `;
  };

  if (!navigator.mediaDevices?.getUserMedia) {
    drawError("Browser ini belum mendukung akses kamera langsung. Gunakan kamera perangkat atau upload dari galeri.");
    return;
  }

  const cleanupCapturedUrl = () => {
    if (capturedUrl) {
      URL.revokeObjectURL(capturedUrl);
      capturedUrl = "";
    }
  };

  const renderCamera = async () => {
    cleanupCapturedUrl();
    capturedBlob = null;
    stopActiveCamera();
    modalRoot.innerHTML = `
      <div class="modal-backdrop" data-action="close-modal-bg">
        <div class="modal-panel" style="max-width:460px;">
          <div class="row-between">
            <h3 class="section-title">Ambil Foto Profil</h3>
            <button type="button" class="icon-btn" data-action="close-modal" aria-label="Tutup">${ICONS.close}</button>
          </div>
          <div class="camera-stage">
            <video id="cam-preview-video" autoplay playsinline muted class="${currentFacing === "user" ? "mirrored" : ""}"></video>
          </div>
          <div class="row-between" style="gap:10px;">
            <button type="button" class="btn btn-outline btn-sm" id="cam-flip-btn" title="Ganti Kamera">
              ${ICONS.flipCamera} <span>Balik</span>
            </button>
            <button type="button" class="btn btn-primary flex-1" id="cam-shutter-btn">
              ${ICONS.camera} <span>Ambil Foto</span>
            </button>
            <button type="button" class="btn btn-text btn-sm" data-action="close-modal">Batal</button>
          </div>
        </div>
      </div>
    `;

    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: { ideal: currentFacing }, width: { ideal: 1280 }, height: { ideal: 960 } },
        audio: false,
      });
      // Pastikan modal masih terbuka
      const video = document.getElementById("cam-preview-video");
      if (!video) {
        stream.getTracks().forEach((t) => t.stop());
        return;
      }
      activeCameraStream = stream;
      video.srcObject = stream;
      await video.play().catch(() => {});

      document.getElementById("cam-flip-btn")?.addEventListener("click", () => {
        currentFacing = currentFacing === "user" ? "environment" : "user";
        renderCamera();
      });

      document.getElementById("cam-shutter-btn")?.addEventListener("click", () => {
        const v = document.getElementById("cam-preview-video");
        if (!v || !v.videoWidth) return;
        const canvas = document.createElement("canvas");
        canvas.width = v.videoWidth;
        canvas.height = v.videoHeight;
        const ctx = canvas.getContext("2d");
        if (currentFacing === "user") {
          ctx.translate(canvas.width, 0);
          ctx.scale(-1, 1);
        }
        ctx.drawImage(v, 0, 0, canvas.width, canvas.height);
        canvas.toBlob((blob) => {
          if (!blob) return;
          stopActiveCamera();
          capturedBlob = blob;
          capturedUrl = URL.createObjectURL(blob);
          modalRoot.innerHTML = `
            <div class="modal-backdrop" data-action="close-modal-bg">
              <div class="modal-panel" style="max-width:460px;">
                <div class="row-between">
                  <h3 class="section-title">Pratinjau Foto</h3>
                  <button type="button" class="icon-btn" data-action="close-modal" aria-label="Tutup">${ICONS.close}</button>
                </div>
                <div class="camera-stage">
                  <img src="${capturedUrl}" alt="Pratinjau foto profil">
                </div>
                <div class="row" style="gap:10px;">
                  <button type="button" class="btn btn-outline flex-1" id="cam-retake-btn">Ulangi</button>
                  <button type="button" class="btn btn-primary flex-1" id="cam-use-btn">${ICONS.check} <span>Gunakan Foto</span></button>
                </div>
              </div>
            </div>
          `;
          document.getElementById("cam-retake-btn")?.addEventListener("click", () => renderCamera());
          document.getElementById("cam-use-btn")?.addEventListener("click", async () => {
            if (!capturedBlob) return;
            const file = new File([capturedBlob], `profile_cam_${Date.now()}.jpg`, { type: "image/jpeg" });
            cleanupCapturedUrl();
            closeModal();
            await handleProfilePhotoFile(file);
          });
        }, "image/jpeg", 0.9);
      });
    } catch (err) {
      stopActiveCamera();
      const denied = err?.name === "NotAllowedError" || err?.name === "PermissionDeniedError";
      drawError(
        denied
          ? "Izin kamera ditolak oleh browser. Izinkan akses kamera di pengaturan browser atau upload foto dari galeri."
          : "Tidak dapat membuka kamera pada perangkat ini. Pastikan kamera tersedia atau upload foto dari galeri."
      );
    }
  };

  await renderCamera();
}

function openPickerModal(title, targetKey, optionsKey) {
  const options = CATALOG_REF[optionsKey] || [];
  let q = "";
  const draw = () => {
    const filtered = options.filter((o) => o.toLowerCase().includes(q.trim().toLowerCase()));
    modalRoot.innerHTML = `
      <div class="modal-backdrop" data-action="close-modal-bg">
        <div class="modal-panel">
          <div class="row-between">
            <h3 class="section-title">${escapeHtml(title)}</h3>
            <button type="button" class="icon-btn" data-action="close-modal">${ICONS.close}</button>
          </div>
          <input class="input" id="picker-search-input" value="${escapeHtml(q)}" placeholder="Cari...">
          <div style="max-height:50vh;overflow-y:auto;">
            ${filtered.map((opt) => `
              <button type="button" class="list-option" data-picker-val="${escapeHtml(opt)}">
                <span>${escapeHtml(opt)}</span>
              </button>
            `).join("") || `<p class="text-sm text-muted" style="padding:12px;">Tidak ditemukan.</p>`}
          </div>
        </div>
      </div>
    `;
    const searchEl = document.getElementById("picker-search-input");
    searchEl?.focus();
    searchEl?.addEventListener("input", (e) => {
      q = e.target.value;
      draw();
      const nf = document.getElementById("picker-search-input");
      nf?.setSelectionRange(q.length, q.length);
    });
    modalRoot.querySelectorAll("[data-picker-val]").forEach((btn) => {
      btn.addEventListener("click", () => {
        setDraftValue(targetKey, btn.dataset.pickerVal);
        closeModal();
        render();
      });
    });
  };
  draw();
}

function openNotificationsModal() {
  modalRoot.innerHTML = `
    <div class="modal-backdrop" data-action="close-modal-bg">
      <div class="modal-panel">
        <div class="row-between">
          <h3 class="section-title">Notifikasi (${state.unreadNotificationCount} belum dibaca)</h3>
          <button type="button" class="icon-btn" data-action="close-modal">${ICONS.close}</button>
        </div>
        ${state.notifications.length === 0 ? `
          <div class="empty-state"><strong>Belum ada notifikasi.</strong></div>
        ` : state.notifications.map((n) => `
          <div class="notif-item ${n.readFlag ? "" : "unread"}">
            <div class="row-between">
              <strong class="text-sm">${escapeHtml(n.title)}</strong>
              ${!n.readFlag && !n.notifId.startsWith("LOCAL-") ? `
                <button type="button" class="btn btn-text btn-sm" data-mark-notif="${escapeHtml(n.notifId)}">Tandai Dibaca</button>
              ` : ""}
            </div>
            <span class="text-xs">${escapeHtml(n.message)}</span>
            <span class="text-xs text-muted">${escapeHtml(n.createdAt)}</span>
          </div>
        `).join("")}
      </div>
    </div>
  `;
  modalRoot.querySelectorAll("[data-mark-notif]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const id = btn.dataset.markNotif;
      try {
        await gasCall("markNotificationRead", { notifId: id });
        state.remoteNotifications = state.remoteNotifications.map((x) => x.notifId === id ? { ...x, readFlag: true } : x);
        mergeNotifications();
        openNotificationsModal();
        render();
      } catch (err) {
        showToast(err.message, true);
      }
    });
  });
}

function openPdfUploadModal(mode) {
  const isMaint = mode === "maintenance";
  const cats = isMaint ? CATALOG_REF.maintenancePdfCategories : CATALOG_REF.reportCategories;
  modalRoot.innerHTML = `
    <div class="modal-backdrop" data-action="close-modal-bg">
      <div class="modal-panel">
        <div class="row-between">
          <h3 class="section-title">${isMaint ? "Tambahkan PDF Kartu Maintenance" : "Tambahkan Laporan AC (PDF)"}</h3>
          <button type="button" class="icon-btn" data-action="close-modal">${ICONS.close}</button>
        </div>
        <div class="field">
          <label>Pilih Client Tujuan</label>
          <select class="select" id="pdf-client-select">
            <option value="">-- Umum / Semua Client --</option>
            ${state.clientOptions.map((c) => `<option value="${escapeHtml(c.userId)}" data-username="${escapeHtml(c.username)}">${escapeHtml(c.username)} (${escapeHtml(c.email)})</option>`).join("")}
          </select>
        </div>
        <div class="field">
          <label>Judul Dokumen</label>
          <input class="input" id="pdf-title" placeholder="Contoh: Laporan Cuci AC Bulan Desember">
        </div>
        <div class="field">
          <label>Kategori</label>
          <select class="select" id="pdf-category">
            ${cats.map((c) => `<option value="${escapeHtml(c)}">${escapeHtml(c)}</option>`).join("")}
          </select>
        </div>
        <div class="field">
          <label>Catatan (Opsional)</label>
          <textarea class="textarea" id="pdf-notes" placeholder="Catatan teknisi..."></textarea>
        </div>
        <div class="field">
          <label>File PDF (maks 15 MB)</label>
          <input type="file" accept="application/pdf" class="input" id="pdf-file">
        </div>
        <button type="button" class="btn btn-primary btn-block" id="pdf-upload-submit">Upload PDF</button>
      </div>
    </div>
  `;
  document.getElementById("pdf-upload-submit")?.addEventListener("click", async (e) => {
    const file = document.getElementById("pdf-file").files?.[0];
    const title = document.getElementById("pdf-title").value.trim();
    const category = document.getElementById("pdf-category").value;
    const notes = document.getElementById("pdf-notes").value.trim();
    const sel = document.getElementById("pdf-client-select");
    const clientUserId = sel.value;
    const clientUsername = sel.selectedOptions?.[0]?.dataset?.username || "";
    if (!title || !file) {
      showToast("Judul dan file PDF wajib diisi.", true);
      return;
    }
    if (file.size > 15 * 1024 * 1024) {
      showToast("Ukuran file PDF maksimal 15 MB.", true);
      return;
    }
    e.currentTarget.disabled = true;
    e.currentTarget.textContent = "Mengunggah...";
    try {
      const pdfBase64 = await readFileAsBase64(file);
      const resp = await gasCall(isMaint ? "uploadMaintenancePdf" : "uploadAcReportPdf", {
        title, category, notes, clientUserId, clientUsername, fileName: file.name, pdfBase64,
      });
      if (!resp.success) throw new Error(resp.message || "Upload gagal.");
      closeModal();
      showToast("PDF berhasil diunggah.");
      await syncAllData();
    } catch (err) {
      showToast(err.message, true);
      e.currentTarget.disabled = false;
      e.currentTarget.textContent = "Upload PDF";
    }
  });
}

function openMaintCardModal(existing = null) {
  modalRoot.innerHTML = `
    <div class="modal-backdrop" data-action="close-modal-bg">
      <div class="modal-panel">
        <div class="row-between">
          <h3 class="section-title">${existing ? "Edit Kartu Maintenance" : "Tambah Kartu Maintenance"}</h3>
          <button type="button" class="icon-btn" data-action="close-modal">${ICONS.close}</button>
        </div>
        <div class="field"><label>Label Unit AC</label><input class="input" id="mc-unit" value="${escapeHtml(existing?.unitLabel || "")}" placeholder="Misal: Ruang Meeting Lt. 2"></div>
        <div class="field"><label>Merek</label><input class="input" id="mc-brand" value="${escapeHtml(existing?.brand || "")}" placeholder="Daikin"></div>
        <div class="field"><label>Kapasitas (PK / BTU)</label><input class="input" id="mc-cap" value="${escapeHtml(existing?.capacityPkBtu || "")}" placeholder="1 PK (9.000 BTU/h)"></div>
        <div class="field"><label>Jenis Servis</label><input class="input" id="mc-srv" value="${escapeHtml(existing?.serviceType || "Cuci AC Biasa")}"></div>
        <div class="two-col">
          <div class="field"><label>Servis Terakhir</label><input type="date" class="input" id="mc-last" value="${escapeHtml((existing?.lastServiceDate || "").slice(0, 10))}"></div>
          <div class="field"><label>Jadwal Berikutnya</label><input type="date" class="input" id="mc-next" value="${escapeHtml((existing?.nextScheduleDate || "").slice(0, 10))}"></div>
        </div>
        <div class="field"><label>Teknisi</label><input class="input" id="mc-tech" value="${escapeHtml(existing?.technician || "")}"></div>
        <div class="field"><label>Catatan</label><textarea class="textarea" id="mc-notes">${escapeHtml(existing?.notes || "")}</textarea></div>
        <div class="field"><label>Status</label><input class="input" id="mc-status" value="${escapeHtml(existing?.status || "TERJADWAL")}"></div>
        <button type="button" class="btn btn-primary btn-block" id="mc-save-btn">Simpan Kartu Maintenance</button>
      </div>
    </div>
  `;
  document.getElementById("mc-save-btn")?.addEventListener("click", async () => {
    try {
      const resp = await gasCall("upsertMaintenanceRecord", {
        recordId: existing?.recordId || "",
        unitLabel: document.getElementById("mc-unit").value.trim(),
        brand: document.getElementById("mc-brand").value.trim(),
        capacityPkBtu: document.getElementById("mc-cap").value.trim(),
        serviceType: document.getElementById("mc-srv").value.trim(),
        lastServiceDate: document.getElementById("mc-last").value,
        nextScheduleDate: document.getElementById("mc-next").value,
        technician: document.getElementById("mc-tech").value.trim(),
        notes: document.getElementById("mc-notes").value.trim(),
        status: document.getElementById("mc-status").value.trim(),
      });
      if (!resp.success) throw new Error(resp.message || "Gagal menyimpan.");
      closeModal();
      showToast("Kartu maintenance disimpan.");
      await syncAllData();
    } catch (err) {
      showToast(err.message, true);
    }
  });
}

async function handlePdfAction(mode, reportId, isDownload) {
  const isMaint = mode === "maintenance";
  const docs = isMaint ? state.maintenancePdfDocs : state.acPdfReports;
  const doc = docs.find((d) => d.reportId === reportId);
  if (!doc) return;
  showToast(isDownload ? "Menyiapkan unduhan PDF..." : "Membuka preview PDF...");
  try {
    const resp = await gasCall(isMaint ? "getMaintenancePdfBase64" : "getReportPdfBase64", { reportId });
    if (resp.success && resp.pdfBase64) {
      if (isDownload) {
        triggerBase64PdfDownload(doc.fileName || `${doc.title}.pdf`, resp.pdfBase64);
        showToast("PDF berhasil diunduh.");
      } else {
        const byteChars = atob(resp.pdfBase64);
        const bytes = new Uint8Array(byteChars.length);
        for (let i = 0; i < byteChars.length; i++) bytes[i] = byteChars.charCodeAt(i);
        const blobUrl = URL.createObjectURL(new Blob([bytes], { type: "application/pdf" }));
        modalRoot.innerHTML = `
          <div class="modal-backdrop" data-action="close-modal-bg">
            <div class="modal-panel wide">
              <div class="row-between">
                <h3 class="section-title">${escapeHtml(doc.title || doc.fileName)}</h3>
                <button type="button" class="icon-btn" data-action="close-modal">${ICONS.close}</button>
              </div>
              <iframe class="pdf-iframe" src="${blobUrl}" title="Preview PDF"></iframe>
              <div class="row-between">
                <span class="text-xs text-muted">${escapeHtml(doc.fileName)}</span>
                <a class="btn btn-primary btn-sm" href="${blobUrl}" download="${escapeHtml(doc.fileName || "dokumen.pdf")}">Download PDF</a>
              </div>
            </div>
          </div>
        `;
      }
      return;
    }
    const extUrl = safeHttpUrl(isDownload ? doc.downloadUrl : doc.fileUrl);
    if (extUrl) {
      window.open(extUrl, "_blank", "noopener,noreferrer");
    } else {
      throw new Error(resp.message || "Gagal memuat file PDF.");
    }
  } catch (err) {
    showToast(err.message, true);
  }
}

function setDraftValue(key, val) {
  const [group, field] = key.split(".");
  if (drafts[group]) drafts[group][field] = val;
}

// Event delegation for inputs
document.addEventListener("input", (e) => {
  const f = e.target.dataset?.field;
  if (!f) return;
  const v = e.target.value;
  if (f === "home_search") {
    state.searchQuery = v;
    const cursor = e.target.selectionStart;
    render();
    const el = document.querySelector('[data-field="home_search"]');
    el?.focus();
    el?.setSelectionRange(cursor, cursor);
    return;
  }
  if (f === "au_user") authDraft.username = v;
  else if (f === "au_email") authDraft.email = v;
  else if (f === "au_pass") authDraft.password = v;
  else if (f === "au_pass2") authDraft.confirmPassword = v;
  else if (f === "au_otp") authDraft.otp = v;
  else if (f === "au_newpass") authDraft.newPassword = v;
  else {
    const idx = f.indexOf("_");
    if (idx > 0) {
      const grp = f.slice(0, idx);
      const fld = f.slice(idx + 1);
      if (drafts[grp]) {
        if (fld === "wa") drafts[grp][fld] = stripToLocalDigits(v);
        else if (fld === "lat" || fld === "lng") drafts[grp][fld] = Number(v) || 0;
        else drafts[grp][fld] = v;
      }
    }
  }
});

// Event delegation for changes
document.addEventListener("change", async (e) => {
  const act = e.target.dataset?.action;
  if (act === "toggle-draft") {
    const [grp, fld] = e.target.dataset.key.split(".");
    drafts[grp][fld] = e.target.checked;
    render();
  } else if (act === "set-draft") {
    setDraftValue(e.target.dataset.key, e.target.dataset.val);
    render();
  } else if (act === "toggle-notif") {
    state.settings.notificationsEnabled = e.target.checked;
    persistState();
    showToast("Pengaturan notifikasi disimpan.");
  } else if (act === "set-polling") {
    state.settings.pollingIntervalSec = Number(e.target.value) || 15;
    persistState();
    startPolling();
    render();
  } else if (act === "change-order-status") {
    const { orderType, orderId } = e.target.dataset;
    const status = e.target.value;
    try {
      const resp = await gasCall("updateOrderStatus", { orderType, orderId, status });
      if (!resp.success) throw new Error(resp.message);
      showToast(`Status ${orderId} diubah ke ${status}.`);
      await syncAllData();
    } catch (err) {
      showToast(err.message, true);
    }
  } else if (act === "pick-profile-photo") {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file) return;
    await handleProfilePhotoFile(file);
  }
});

// Event delegation for clicks
document.addEventListener("click", async (e) => {
  const target = e.target.closest("[data-action]");
  if (!target) return;
  const act = target.dataset.action;

  if (act === "close-modal" || (act === "close-modal-bg" && e.target === target)) {
    closeModal();
    return;
  }
  if (act === "nav") {
    state.route = target.dataset.route;
    window.scrollTo({ top: 0, behavior: "smooth" });
    render();
    if (isLoggedIn()) syncAllData({ showFeedback: false });
  } else if (act === "open-ext") {
    const url = safeHttpUrl(target.dataset.url);
    if (url) window.open(url, "_blank", "noopener,noreferrer");
  } else if (act === "open-maps") {
    openGoogleMaps(target.dataset.lat, target.dataset.lng);
  } else if (act === "open-wa-phone") {
    openWhatsAppChat(target.dataset.phone, target.dataset.msg || "");
  } else if (act === "clear-search") {
    state.searchQuery = "";
    render();
  } else if (act === "go-slide") {
    state.slideIndex = Number(target.dataset.idx) || 0;
    render();
  } else if (act === "select-scale") {
    state.selectedCatalogScale = target.dataset.scale;
    render();
  } else if (act === "sync-all") {
    await syncAllData({ showFeedback: true });
  } else if (act === "open-notifs") {
    openNotificationsModal();
  } else if (act === "open-picker") {
    openPickerModal(target.dataset.pickerTitle, target.dataset.pickerTarget, target.dataset.pickerOptions);
  } else if (act === "set-draft") {
    setDraftValue(target.dataset.key, target.dataset.val);
    render();
  } else if (act === "detect-gps") {
    const prefix = target.dataset.prefix;
    if (!navigator.geolocation) {
      showToast("Browser tidak mendukung GPS/Geolocation.", true);
      return;
    }
    showToast("Mengambil lokasi GPS...");
    navigator.geolocation.getCurrentPosition(
      async (pos) => {
        const { latitude, longitude } = pos.coords;
        drafts[prefix].lat = Number(latitude.toFixed(6));
        drafts[prefix].lng = Number(longitude.toFixed(6));
        const addr = await reverseGeocode(latitude, longitude);
        if (addr) drafts[prefix].address = addr;
        render();
        showToast("Lokasi GPS berhasil didapatkan.");
      },
      (err) => showToast(`Gagal mengambil lokasi: ${err.message}`, true),
      { enableHighAccuracy: true, timeout: 12000 }
    );
  } else if (act === "toggle-auth-pass") {
    authDraft.showPass = !authDraft.showPass;
    render();
  } else if (act === "auth-step") {
    state.authStep = target.dataset.step;
    render();
  } else if (act === "auth-login") {
    if (!authDraft.username.trim() || !authDraft.password) return showToast("Lengkapi username dan password.", true);
    state.isLoading = true; render();
    try {
      const resp = await gasCall("login", { username: authDraft.username.trim(), password: authDraft.password }, "", "");
      if (resp.success && resp.token && resp.user) {
        state.settings.sessionToken = resp.token;
        state.settings.user = { ...state.settings.user, ...resp.user };
        state.failedLoginCount = 0;
        state.showForgotPassword = false;
        drafts = makeEmptyOrderDrafts();
        persistState();
        startPolling();
        showToast(`Selamat datang, ${resp.user.username}!`);
        await syncAllData();
      } else if (resp.requiresVerification) {
        state.pendingVerificationEmail = resp.email || authDraft.username;
        state.authStep = "VERIFY_OTP";
        showToast(resp.message, true);
      } else if (String(resp.message || "").toLowerCase().includes("api token")) {
        showToast(resp.message, true);
      } else {
        state.failedLoginCount = Math.max(state.failedLoginCount + 1, Number(resp.failedAttempts) || 0);
        state.showForgotPassword = Boolean(resp.showForgotPassword) || state.failedLoginCount >= 5;
        showToast(resp.message || "Username atau password salah.", true);
      }
    } catch (err) {
      state.failedLoginCount += 1;
      state.showForgotPassword = state.failedLoginCount >= 5;
      showToast(err.message, true);
    } finally {
      state.isLoading = false; render();
    }
  } else if (act === "auth-register") {
    if (authDraft.username.trim().length < 3 || !authDraft.email.includes("@") || authDraft.password.length < 6) {
      return showToast("Lengkapi username, email valid, dan password minimal 6 karakter.", true);
    }
    if (authDraft.password !== authDraft.confirmPassword) {
      return showToast("Password dan ulangi password tidak sama.", true);
    }
    state.isLoading = true; render();
    try {
      const resp = await gasCall("register", {
        username: authDraft.username.trim(),
        email: authDraft.email.trim(),
        password: authDraft.password,
        confirmPassword: authDraft.confirmPassword,
      }, "", "");
      if (resp.success) {
        state.pendingVerificationEmail = authDraft.email.trim();
        state.authStep = "VERIFY_OTP";
        showToast(resp.message);
      } else {
        showToast(resp.message, true);
      }
    } catch (err) {
      showToast(err.message, true);
    } finally {
      state.isLoading = false; render();
    }
  } else if (act === "auth-verify-otp") {
    state.isLoading = true; render();
    try {
      const resp = await gasCall("verifyOtp", { identifier: state.pendingVerificationEmail, otp: authDraft.otp.trim() }, "", "");
      showToast(resp.message, !resp.success);
      if (resp.success) state.authStep = "LOGIN";
    } catch (err) {
      showToast(err.message, true);
    } finally {
      state.isLoading = false; render();
    }
  } else if (act === "auth-resend-otp") {
    try {
      const resp = await gasCall("resendOtp", { identifier: state.pendingVerificationEmail }, "", "");
      showToast(resp.message, !resp.success);
    } catch (err) {
      showToast(err.message, true);
    }
  } else if (act === "auth-request-reset") {
    try {
      const resp = await gasCall("requestPasswordReset", { email: authDraft.email.trim() }, "", "");
      showToast(resp.message, !resp.success);
    } catch (err) {
      showToast(err.message, true);
    }
  } else if (act === "auth-confirm-reset") {
    try {
      const resp = await gasCall("confirmPasswordReset", {
        email: authDraft.email.trim(),
        otp: authDraft.otp.trim(),
        newPassword: authDraft.newPassword,
      }, "", "");
      showToast(resp.message, !resp.success);
      if (resp.success) {
        state.authStep = "LOGIN";
        state.failedLoginCount = 0;
        state.showForgotPassword = false;
      }
    } catch (err) {
      showToast(err.message, true);
    }
  } else if (act === "add-cart") {
    const unit = state.catalogUnits.find((u) => u.unitId === target.dataset.unitId);
    if (!unit) return;
    const existing = state.cartItems.find((i) => i.unit.unitId === unit.unitId);
    if (existing) existing.quantity += 1;
    else state.cartItems.push({ unit, quantity: 1 });
    persistState();
    render();
    showToast(`${unit.brand} ${unit.modelName} ditambahkan ke Keranjang Saya.`);
  } else if (act === "order-unit") {
    state.selectedUnitForOrder = state.catalogUnits.find((u) => u.unitId === target.dataset.unitId) || null;
    drafts.un.qty = 1;
    state.route = "order_unit_ac";
    render();
  } else if (act === "unit-qty") {
    drafts.un.qty = Math.max(1, drafts.un.qty + Number(target.dataset.delta));
    render();
  } else if (act === "cart-tab") {
    state.cartTab = Number(target.dataset.tab); render();
  } else if (act === "admin-tab") {
    state.adminOrdersTab = Number(target.dataset.tab); render();
  } else if (act === "cart-qty") {
    const id = target.dataset.unitId;
    const delta = Number(target.dataset.delta);
    state.cartItems = state.cartItems
      .map((i) => i.unit.unitId === id ? { ...i, quantity: i.quantity + delta } : i)
      .filter((i) => i.quantity > 0);
    persistState(); render();
  } else if (act === "cart-remove") {
    state.cartItems = state.cartItems.filter((i) => i.unit.unitId !== target.dataset.unitId);
    persistState(); render();
  } else if (act === "submit-cleaning") {
    const d = drafts.cl;
    if (!d.name.trim() || !d.wa.trim() || !d.address.trim() || !d.brand || !d.capacity) {
      return showToast("Mohon lengkapi nama, WhatsApp, alamat, merek, dan kapasitas AC.", true);
    }
    state.isLoading = true; render();
    try {
      const resp = await gasCall("createCleaningOrder", {
        clientName: d.name.trim(), whatsapp: formatWithPlus62(d.wa), fullAddress: d.address.trim(),
        latitude: d.lat, longitude: d.lng, acBrand: d.brand, acCapacity: d.capacity,
        acType: d.acType, cleaningType: `${d.cleaningType} (${d.acType})`,
      });
      if (!resp.success) throw new Error(resp.message);
      recordLocalOrderNotification(resp.orderId || "CLN", "CLEANING", "Jasa Cleaning AC", `${d.cleaningType} • ${d.brand}`);
      showToast("Order Cleaning AC berhasil disimpan.");
      state.route = "home";
      await syncAllData();
    } catch (err) { showToast(err.message, true); }
    finally { state.isLoading = false; render(); }
  } else if (act === "submit-service") {
    const d = drafts.sv;
    if (!d.name.trim() || !d.wa.trim() || !d.address.trim() || !d.brand || !d.capacity) {
      return showToast("Mohon lengkapi nama, WhatsApp, alamat, merek, dan kapasitas AC.", true);
    }
    state.isLoading = true; render();
    try {
      const resp = await gasCall("createServiceOrder", {
        clientName: d.name.trim(), whatsapp: formatWithPlus62(d.wa), fullAddress: d.address.trim(),
        latitude: d.lat, longitude: d.lng, acBrand: d.brand, acCapacity: `${d.capacity} - ${d.acType}`,
        acType: d.acType, complaint: d.complaint.trim(),
      });
      if (!resp.success) throw new Error(resp.message);
      recordLocalOrderNotification(resp.orderId || "SRV", "SERVICE", "Jasa Servis AC", `${d.brand} (${d.capacity})`);
      showToast("Order Servis AC berhasil disimpan.");
      state.route = "home";
      await syncAllData();
    } catch (err) { showToast(err.message, true); }
    finally { state.isLoading = false; render(); }
  } else if (act === "submit-bp") {
    const d = drafts.bp;
    if (!d.name.trim() || !d.wa.trim() || !d.address.trim()) {
      return showToast("Mohon lengkapi nama, no WhatsApp, dan alamat lengkap.", true);
    }
    const materials = [];
    if (d.useBracketOutdoor) materials.push({ name: "Bracket Outdoor", unit: "Pcs", quantity: d.qtyBracketOutdoor, variant: "" });
    if (d.useBracketIndoor) materials.push({ name: "Bracket Indoor", unit: "Pcs", quantity: d.qtyBracketIndoor, variant: "" });
    if (d.useDinabolt) materials.push({ name: "Dinabolt", unit: "Pcs", quantity: d.qtyDinabolt, variant: "" });
    if (d.useKabelAc) materials.push({ name: "Kabel AC", unit: "Meter", quantity: d.qtyKabelAc, variant: "" });
    if (d.usePipaAc) materials.push({ name: "Pipa AC", unit: "Meter", quantity: d.qtyPipaAc, variant: d.pipaAcPk });
    if (d.usePipaDrainase) materials.push({ name: "Pipa Drainase", unit: "Meter", quantity: d.qtyPipaDrainase, variant: d.drainaseType });
    state.isLoading = true; render();
    try {
      const resp = await gasCall("createBongkarPasangOrder", {
        clientName: d.name.trim(), whatsapp: formatWithPlus62(d.wa), fullAddress: d.address.trim(),
        latitude: d.lat, longitude: d.lng, dismantleBrand: d.dismantleBrand, installBrand: d.installBrand,
        installCondition: `${d.installCondition} (${d.acType})`, acType: d.acType,
        dismantleLocation: d.dismantleLocation, installLocation: d.installLocation,
        dismantleCapacity: d.dismantleCapacity, installCapacity: d.installCapacity, materials,
      });
      if (!resp.success) throw new Error(resp.message);
      recordLocalOrderNotification(resp.orderId || "BKP", "BONGKAR_PASANG", "Bongkar Pasang AC", `${d.installBrand || "-"}`);
      showToast("Order Bongkar Pasang AC berhasil disimpan.");
      state.route = "home";
      await syncAllData();
    } catch (err) { showToast(err.message, true); }
    finally { state.isLoading = false; render(); }
  } else if (act === "submit-unit") {
    const unit = state.selectedUnitForOrder;
    const d = drafts.un;
    if (!unit || !d.name.trim() || !d.wa.trim() || !d.address.trim()) {
      return showToast("Mohon lengkapi nama, no WhatsApp, dan alamat pengiriman.", true);
    }
    state.isLoading = true; render();
    try {
      const resp = await gasCall("createUnitOrder", {
        clientName: d.name.trim(), whatsapp: formatWithPlus62(d.wa), fullAddress: d.address.trim(),
        latitude: d.lat, longitude: d.lng, unitId: unit.unitId, brand: unit.brand,
        modelName: unit.modelName, scale: unit.scale, capacity: `${unit.pk} (${unit.btu})`,
        qty: d.qty, unitPriceIdr: unit.priceBalikpapanIdr,
      });
      if (!resp.success) throw new Error(resp.message);
      recordLocalOrderNotification(resp.orderId || "UNT", "UNIT_AC", "Order Unit AC", `${d.qty}x ${unit.brand} ${unit.modelName}`);
      showToast("Order Unit AC Baru berhasil disimpan.");
      state.route = "home";
      await syncAllData();
    } catch (err) { showToast(err.message, true); }
    finally { state.isLoading = false; render(); }
  } else if (act === "checkout-cart") {
    const d = drafts.ct;
    if (!d.name.trim() || !d.wa.trim() || !d.address.trim()) {
      return showToast("Mohon lengkapi identitas dan alamat checkout.", true);
    }
    state.isLoading = true; render();
    try {
      for (const item of state.cartItems) {
        const u = item.unit;
        const resp = await gasCall("createUnitOrder", {
          clientName: d.name.trim(), whatsapp: formatWithPlus62(d.wa), fullAddress: d.address.trim(),
          latitude: d.lat, longitude: d.lng, unitId: u.unitId, brand: u.brand,
          modelName: u.modelName, scale: u.scale, capacity: `${u.pk} (${u.btu})`,
          qty: item.quantity, unitPriceIdr: u.priceBalikpapanIdr,
        });
        if (!resp.success) throw new Error(resp.message);
      }
      state.cartItems = [];
      persistState();
      showToast("Semua unit AC di keranjang berhasil di-checkout.");
      state.route = "home";
      await syncAllData();
    } catch (err) { showToast(err.message, true); }
    finally { state.isLoading = false; render(); }
  } else if (act === "set-order-status") {
    const { orderType, orderId, status } = target.dataset;
    state.isLoading = true; render();
    try {
      const resp = await gasCall("updateOrderStatus", { orderType, orderId, status });
      if (!resp.success) throw new Error(resp.message);
      showToast(`Status ${orderId} diubah ke ${status}.`);
      await syncAllData();
    } catch (err) {
      showToast(err.message, true);
    } finally {
      state.isLoading = false; render();
    }
  } else if (act === "delete-order") {
    if (!confirm(`Hapus order ${target.dataset.orderId}?`)) return;
    try {
      const resp = await gasCall("deleteOrder", { orderType: target.dataset.orderType, orderId: target.dataset.orderId });
      if (!resp.success) throw new Error(resp.message);
      showToast("Order dihapus.");
      await syncAllData();
    } catch (err) { showToast(err.message, true); }
  } else if (act === "save-profile") {
    const d = drafts.ac;
    if (!isValidIndonesiaNumber(d.wa) || !d.address.trim()) {
      return showToast("Masukkan nomor WhatsApp (+62) valid dan alamat default.", true);
    }
    state.isLoading = true; render();
    try {
      const resp = await gasCall("updateProfile", {
        whatsapp: formatWithPlus62(d.wa), defaultAddress: d.address.trim(),
        defaultLatitude: d.lat, defaultLongitude: d.lng,
      });
      if (!resp.success) throw new Error(resp.message);
      state.settings.user.whatsapp = formatWithPlus62(d.wa);
      state.settings.user.defaultAddress = d.address.trim();
      state.settings.user.defaultLatitude = d.lat;
      state.settings.user.defaultLongitude = d.lng;
      persistState();
      mergeNotifications();
      showToast("Profil berhasil disimpan.");
    } catch (err) { showToast(err.message, true); }
    finally { state.isLoading = false; render(); }
  } else if (act === "open-photo-source") {
    openPhotoSourceModal();
  } else if (act === "photo-source-camera") {
    if (isMobileBrowser()) {
      closeModal();
      document.getElementById("profile-camera-input")?.click();
    } else {
      await openLiveCameraModal("user");
    }
  } else if (act === "photo-source-camera-native") {
    closeModal();
    document.getElementById("profile-camera-input")?.click();
  } else if (act === "photo-source-gallery") {
    closeModal();
    document.getElementById("profile-gallery-input")?.click();
  } else if (act === "logout") {
    await handleLogout();
  } else if (act === "set-theme") {
    state.settings.themeStyle = target.dataset.val;
    persistState(); render();
  } else if (act === "set-appearance") {
    state.settings.appearanceMode = target.dataset.val;
    persistState(); render();
  } else if (act === "request-browser-notif") {
    if ("Notification" in window) {
      const perm = await Notification.requestPermission();
      showToast(`Status izin notifikasi browser: ${perm}`);
      render();
    }
  } else if (act === "open-pdf-upload") {
    openPdfUploadModal(target.dataset.mode);
  } else if (act === "preview-pdf") {
    await handlePdfAction(target.dataset.mode, target.dataset.reportId, false);
  } else if (act === "download-pdf") {
    await handlePdfAction(target.dataset.mode, target.dataset.reportId, true);
  } else if (act === "delete-pdf") {
    if (!confirm("Hapus dokumen PDF ini?")) return;
    const isMaint = target.dataset.mode === "maintenance";
    try {
      const resp = await gasCall(isMaint ? "deleteMaintenancePdf" : "deleteAcReportPdf", { reportId: target.dataset.reportId });
      if (!resp.success) throw new Error(resp.message);
      showToast("Dokumen PDF dihapus.");
      await syncAllData();
    } catch (err) { showToast(err.message, true); }
  } else if (act === "open-maint-modal") {
    openMaintCardModal(null);
  } else if (act === "edit-maint-card") {
    const rec = state.maintenanceCards.find((c) => c.recordId === target.dataset.recordId);
    if (rec) openMaintCardModal(rec);
  } else if (act === "delete-maint-card") {
    if (!confirm("Hapus kartu maintenance ini?")) return;
    try {
      const resp = await gasCall("deleteMaintenanceRecord", { recordId: target.dataset.recordId });
      if (!resp.success) throw new Error(resp.message);
      showToast("Kartu maintenance dihapus.");
      await syncAllData();
    } catch (err) { showToast(err.message, true); }
  }
});

// Online/offline listeners
window.addEventListener("online", () => {
  state.isOnline = true;
  render();
  if (isLoggedIn()) syncAllData({ showFeedback: false });
});
window.addEventListener("offline", () => {
  state.isOnline = false;
  render();
});

// Init
applyThemeToDocument();
startSlider();
if (isLoggedIn()) {
  mergeNotifications();
  render();
  startPolling();
  syncAllData({ showFeedback: false });
} else {
  render();
}
