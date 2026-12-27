import {
  APPEARANCE_MODES,
  CATALOG_REF,
  ICONS,
  THEME_STYLES,
} from "./config.js";
import {
  addThreeMonthsIso,
  buildGoogleMapPreviewHtml,
  buildOsmEmbedUrl,
  escapeHtml,
  fallbackImageForScale,
  formatBytes,
  formatDisplayDate,
  formatIdr,
  formatOrderDateTimeId,
  formatShortDateId,
  formatWithPlus62,
  isValidIndonesiaNumber,
  orderTypeLabel,
  safeHttpUrl,
  safePhotoUrl,
  statusPillClass,
  stripToLocalDigits,
} from "./helpers.js";
import { getLocalProfilePhoto, isAdmin, state } from "./state.js";

function renderLocationBlock(prefix, lat, lng, address) {
  const la = Number(lat) || 0;
  const ln = Number(lng) || 0;
  const hasCoords = la !== 0 || ln !== 0;
  const mapUrl = hasCoords ? buildOsmEmbedUrl(la, ln) : "";
  return `
    <div class="col" style="gap:8px;">
      <div class="field">
        <label>Alamat Lengkap Lokasi</label>
        <textarea class="textarea" data-field="${prefix}_address" placeholder="Masukkan alamat lengkap...">${escapeHtml(address)}</textarea>
      </div>
      <div class="row-wrap">
        <button type="button" class="btn btn-tonal btn-sm" data-action="detect-gps" data-prefix="${prefix}">
          ${ICONS.pin} Ambil Lokasi GPS Browser
        </button>
        ${hasCoords ? `
          <button type="button" class="btn btn-outline btn-sm" data-action="open-maps" data-lat="${la}" data-lng="${ln}">
            Buka Google Maps
          </button>
        ` : ""}
      </div>
      <div class="text-xs text-muted" data-gps-label="${prefix}">
        ${hasCoords ? `Koordinat tersimpan: ${la.toFixed(6)}, ${ln.toFixed(6)}` : "Koordinat GPS belum dipilih (opsional)."}
      </div>
      <div class="two-col">
        <div class="field">
          <label>Latitude</label>
          <input type="number" step="any" class="input" data-field="${prefix}_lat" value="${hasCoords ? la : ""}" placeholder="-1.2379">
        </div>
        <div class="field">
          <label>Longitude</label>
          <input type="number" step="any" class="input" data-field="${prefix}_lng" value="${hasCoords ? ln : ""}" placeholder="116.8529">
        </div>
      </div>
      ${hasCoords ? `
        <div class="map-frame">
          <iframe loading="lazy" referrerpolicy="no-referrer-when-downgrade" src="${escapeHtml(mapUrl)}" title="Peta lokasi order"></iframe>
        </div>
      ` : ""}
    </div>
  `;
}

function renderClientIdentityFields(prefix, name, waDigits, addr, lat, lng) {
  return `
    <div class="card">
      <h3 class="section-title">Identitas & Lokasi Client</h3>
      <div class="field">
        <label>Nama Client</label>
        <input class="input" data-field="${prefix}_name" value="${escapeHtml(name)}" placeholder="Nama lengkap / perusahaan">
      </div>
      <div class="field">
        <label>No WhatsApp (+62)</label>
        <div class="input-wrap">
          <span class="input-prefix">+62</span>
          <input class="input has-prefix" type="tel" inputmode="numeric" data-field="${prefix}_wa" value="${escapeHtml(waDigits)}" placeholder="81234567890">
        </div>
      </div>
      ${renderLocationBlock(prefix, lat, lng, addr)}
    </div>
  `;
}

function renderSearchPickerField(label, fieldKey, value, optionsKey, placeholder) {
  return `
    <div class="field">
      <label>${escapeHtml(label)}</label>
      <button type="button" class="input row-between" style="text-align:left;cursor:pointer;" data-action="open-picker" data-picker-target="${fieldKey}" data-picker-options="${optionsKey}" data-picker-title="${escapeHtml(label)}">
        <span class="${value ? "" : "text-muted"}">${escapeHtml(value || placeholder)}</span>
        <span class="text-muted">▾</span>
      </button>
    </div>
  `;
}

function renderAcTypeRadios(fieldKey, selected) {
  return `
    <div class="card">
      <h3 class="section-title">Jenis AC</h3>
      <div class="chip-row">
        ${CATALOG_REF.acInverterTypes.map((t) => `
          <button type="button" class="chip ${selected === t ? "selected" : ""}" data-action="set-draft" data-key="${fieldKey}" data-val="${escapeHtml(t)}">
            ${escapeHtml(t)}
          </button>
        `).join("")}
      </div>
    </div>
  `;
}

export function renderCleaningOrderView(draft) {
  return `
    ${renderClientIdentityFields("cl", draft.name, draft.wa, draft.address, draft.lat, draft.lng)}
    <div class="card">
      ${renderSearchPickerField("Merek AC", "cl.brand", draft.brand, "worldAcBrands", "Pilih merek AC...")}
      ${renderSearchPickerField("Kapasitas AC (PK & BTU)", "cl.capacity", draft.capacity, "worldAcCapacities", "Pilih kapasitas PK & BTU...")}
    </div>
    ${renderAcTypeRadios("cl.acType", draft.acType)}
    <div class="card">
      <h3 class="section-title">Pilihan Layanan Cuci AC</h3>
      ${CATALOG_REF.cleaningServiceTypes.map((opt) => `
        <label class="radio-row">
          <input type="radio" name="cl_type" ${draft.cleaningType === opt ? "checked" : ""} data-action="set-draft" data-key="cl.cleaningType" data-val="${escapeHtml(opt)}">
          <span>${escapeHtml(opt)}</span>
        </label>
      `).join("")}
    </div>
    <button type="button" class="btn btn-primary btn-block" data-action="submit-cleaning" ${state.isLoading ? "disabled" : ""}>
      ${state.isLoading ? `<span class="spinner"></span>` : ""} Simpan Order Cleaning AC
    </button>
  `;
}

export function renderServiceOrderView(draft) {
  return `
    ${renderClientIdentityFields("sv", draft.name, draft.wa, draft.address, draft.lat, draft.lng)}
    <div class="card">
      ${renderSearchPickerField("Merek AC", "sv.brand", draft.brand, "worldAcBrands", "Pilih merek AC...")}
      ${renderSearchPickerField("Kapasitas AC (PK & BTU)", "sv.capacity", draft.capacity, "worldAcCapacities", "Pilih kapasitas PK & BTU...")}
    </div>
    ${renderAcTypeRadios("sv.acType", draft.acType)}
    <div class="card">
      <div class="field">
        <label>Keluhan / Masalah AC</label>
        <textarea class="textarea" data-field="sv_complaint" placeholder="Contoh: AC tidak dingin, bocor air, bunyi berisik...">${escapeHtml(draft.complaint)}</textarea>
      </div>
    </div>
    <button type="button" class="btn btn-primary btn-block" data-action="submit-service" ${state.isLoading ? "disabled" : ""}>
      ${state.isLoading ? `<span class="spinner"></span>` : ""} Simpan Order Servis AC
    </button>
  `;
}

function renderMaterialCheckRow(flagKey, qtyField, label, unit, checked, qty) {
  return `
    <div class="material-row">
      <label class="checkbox-row">
        <input type="checkbox" ${checked ? "checked" : ""} data-action="toggle-draft" data-key="bp.${flagKey}">
        <span>${escapeHtml(label)}</span>
      </label>
      ${checked ? `
        <div class="row" style="gap:6px;">
          <input class="input" style="width:76px;min-height:38px;padding:6px 10px;" inputmode="decimal" data-field="bp_${qtyField}" value="${escapeHtml(qty)}">
          <span class="text-sm text-muted">${escapeHtml(unit)}</span>
        </div>
      ` : `<span class="text-xs text-muted">${escapeHtml(unit)}</span>`}
    </div>
  `;
}

export function renderBongkarPasangOrderView(draft) {
  return `
    ${renderClientIdentityFields("bp", draft.name, draft.wa, draft.address, draft.lat, draft.lng)}
    <div class="card">
      ${renderSearchPickerField("Merek AC yang Akan Dibongkar", "bp.dismantleBrand", draft.dismantleBrand, "worldAcBrands", "Pilih merek AC...")}
      ${renderSearchPickerField("Merek AC yang Akan Dipasang", "bp.installBrand", draft.installBrand, "worldAcBrands", "Pilih merek AC...")}
    </div>
    ${renderAcTypeRadios("bp.acType", draft.acType)}
    <div class="card">
      <h3 class="section-title">Kondisi & Lokasi Pemasangan</h3>
      <div class="chip-row">
        ${CATALOG_REF.installAcConditions.map((c) => `
          <button type="button" class="chip ${draft.installCondition === c ? "selected" : ""}" data-action="set-draft" data-key="bp.installCondition" data-val="${escapeHtml(c)}">
            ${escapeHtml(c)}
          </button>
        `).join("")}
      </div>
      <div class="field">
        <label>Lokasi Bongkar AC</label>
        <input class="input" data-field="bp_dismantleLocation" value="${escapeHtml(draft.dismantleLocation)}" placeholder="Misal: Ruang tamu lantai 1">
      </div>
      <div class="field">
        <label>Lokasi Pasang AC</label>
        <input class="input" data-field="bp_installLocation" value="${escapeHtml(draft.installLocation)}" placeholder="Misal: Kamar tidur utama lantai 2">
      </div>
      ${renderSearchPickerField("Kapasitas AC Dibongkar", "bp.dismantleCapacity", draft.dismantleCapacity, "worldAcCapacities", "Pilih kapasitas...")}
      ${renderSearchPickerField("Kapasitas AC Dipasang", "bp.installCapacity", draft.installCapacity, "worldAcCapacities", "Pilih kapasitas...")}
    </div>
    <div class="card">
      <h3 class="section-title">Tambahan Material (Opsional)</h3>
      ${renderMaterialCheckRow("useBracketOutdoor", "qtyBracketOutdoor", "Bracket Outdoor", "Pcs", draft.useBracketOutdoor, draft.qtyBracketOutdoor)}
      ${renderMaterialCheckRow("useBracketIndoor", "qtyBracketIndoor", "Bracket Indoor", "Pcs", draft.useBracketIndoor, draft.qtyBracketIndoor)}
      ${renderMaterialCheckRow("useDinabolt", "qtyDinabolt", "Dinabolt", "Pcs", draft.useDinabolt, draft.qtyDinabolt)}
      ${renderMaterialCheckRow("useKabelAc", "qtyKabelAc", "Kabel AC", "Meter", draft.useKabelAc, draft.qtyKabelAc)}
      <hr class="divider">
      ${renderMaterialCheckRow("usePipaAc", "qtyPipaAc", "Pipa AC", "Meter", draft.usePipaAc, draft.qtyPipaAc)}
      ${draft.usePipaAc ? renderSearchPickerField("Ukuran Pipa AC (0.5 PK s/d 10 PK)", "bp.pipaAcPk", draft.pipaAcPk, "acPipePkOptions", "Pilih ukuran...") : ""}
      <hr class="divider">
      ${renderMaterialCheckRow("usePipaDrainase", "qtyPipaDrainase", "Pipa Drainase", "Meter", draft.usePipaDrainase, draft.qtyPipaDrainase)}
      ${draft.usePipaDrainase ? renderSearchPickerField("Jenis Pipa Drainase", "bp.drainaseType", draft.drainaseType, "drainPipeTypes", "Pilih jenis...") : ""}
    </div>
    <button type="button" class="btn btn-primary btn-block" data-action="submit-bp" ${state.isLoading ? "disabled" : ""}>
      ${state.isLoading ? `<span class="spinner"></span>` : ""} Simpan Order Bongkar Pasang AC
    </button>
  `;
}

export function renderUnitOrderView(unit, draft) {
  if (!unit) {
    return `<div class="card empty-state"><strong>Belum ada unit AC yang dipilih.</strong><button class="btn btn-primary" data-action="nav" data-route="home">Kembali ke Katalog</button></div>`;
  }
  const img = safeHttpUrl(unit.imageUrl) || fallbackImageForScale(unit.scale);
  const subtotal = (Number(unit.priceBalikpapanIdr) || 0) * (Number(draft.qty) || 1);
  return `
    <div class="card highlight">
      <div class="row">
        <img class="catalog-img" src="${escapeHtml(img)}" alt="${escapeHtml(unit.brand + " " + unit.modelName)}" onerror="this.src='${fallbackImageForScale(unit.scale)}'">
        <div class="col flex-1">
          <strong>${escapeHtml(unit.brand)} ${escapeHtml(unit.modelName)}</strong>
          <span class="text-sm text-muted">${escapeHtml(unit.scale)} • ${escapeHtml(unit.pk)} (${escapeHtml(unit.btu)})</span>
          <span class="price-text">${formatIdr(unit.priceBalikpapanIdr)} / unit</span>
        </div>
      </div>
      <hr class="divider">
      <div class="row-between">
        <span class="font-bold">Jumlah Unit</span>
        <div class="row">
          <button type="button" class="btn btn-outline btn-sm" data-action="unit-qty" data-delta="-1">−</button>
          <strong style="min-width:24px;text-align:center;">${draft.qty}</strong>
          <button type="button" class="btn btn-outline btn-sm" data-action="unit-qty" data-delta="1">+</button>
        </div>
      </div>
      <div class="row-between">
        <span class="text-sm text-muted">Estimasi Total</span>
        <span class="price-text">${formatIdr(subtotal)}</span>
      </div>
    </div>
    ${renderClientIdentityFields("un", draft.name, draft.wa, draft.address, draft.lat, draft.lng)}
    <button type="button" class="btn btn-primary btn-block" data-action="submit-unit" ${state.isLoading ? "disabled" : ""}>
      ${state.isLoading ? `<span class="spinner"></span>` : ""} Simpan Order Unit AC Baru
    </button>
  `;
}

export function renderOrderCard(order, allowAdminActions = false, options = {}) {
  const showContactButtons = options.showContactButtons !== false;
  const hasCoords = (Number(order.latitude) || 0) !== 0 || (Number(order.longitude) || 0) !== 0;
  const st = String(order.status || "MENUNGGU").toUpperCase();
  const hasWaBtn = showContactButtons && Boolean(order.whatsapp);
  const hasMapBtn = showContactButtons && hasCoords;
  const hasActionsRow = hasWaBtn || hasMapBtn || allowAdminActions;
  return `
    <div class="card">
      <div class="row-between">
        <div class="row-wrap">
          <span class="pill">${escapeHtml(orderTypeLabel(order.orderType))}</span>
          <span class="pill ${statusPillClass(st)}">${escapeHtml(st)}</span>
        </div>
        <span class="text-xs text-muted">${escapeHtml(order.orderId)}</span>
      </div>
      <div class="col">
        <strong>${escapeHtml(order.clientName || "-")}</strong>
        <span class="text-sm">${escapeHtml(order.detailSummary)}</span>
        <span class="text-xs text-muted">${escapeHtml(order.fullAddress)}</span>
        <span class="text-xs text-muted">Dibuat: ${escapeHtml(formatDisplayDate(order.createdAt))} • WA: ${escapeHtml(order.whatsapp || "-")}</span>
      </div>
      ${hasActionsRow ? `
        <div class="row-wrap">
          ${hasWaBtn ? `
            <button type="button" class="btn btn-wa btn-sm" data-action="open-wa-phone" data-phone="${escapeHtml(order.whatsapp)}" data-msg="Halo ${escapeHtml(order.clientName)}, mengenai order ${escapeHtml(order.orderId)} (${escapeHtml(order.detailSummary)})">
              ${ICONS.whatsapp} <span>Chat WhatsApp</span>
            </button>
          ` : ""}
          ${hasMapBtn ? `
            <button type="button" class="btn btn-outline btn-sm" data-action="open-maps" data-lat="${order.latitude}" data-lng="${order.longitude}">
              ${ICONS.pin} Buka Peta
            </button>
          ` : ""}
          ${allowAdminActions ? `
            <select class="select" style="width:auto;min-height:36px;padding:4px 10px;font-size:12px;" data-action="change-order-status" data-order-type="${escapeHtml(order.orderType)}" data-order-id="${escapeHtml(order.orderId)}">
              <option value="MENUNGGU" ${st.includes("MENUNGGU") ? "selected" : ""}>MENUNGGU</option>
              <option value="DIPROSES" ${st.includes("PROSES") ? "selected" : ""}>DIPROSES</option>
              <option value="SELESAI" ${st.includes("SELESAI") ? "selected" : ""}>SELESAI</option>
            </select>
            <button type="button" class="btn btn-danger-outline btn-sm" data-action="delete-order" data-order-type="${escapeHtml(order.orderType)}" data-order-id="${escapeHtml(order.orderId)}">
              ${ICONS.trash} Hapus
            </button>
          ` : ""}
        </div>
      ` : ""}
    </div>
  `;
}

export function renderCartView(cartDraft) {
  const activeOrders = state.myOrders.filter((o) => !String(o.status).toUpperCase().includes("SELESAI"));
  const completedOrders = state.myOrders.filter((o) => String(o.status).toUpperCase().includes("SELESAI"));
  const activeCount = state.cartItems.reduce((s, i) => s + i.quantity, 0) + activeOrders.length;
  const totalEstimate = state.cartItems.reduce((s, i) => s + (Number(i.unit.priceBalikpapanIdr) || 0) * i.quantity, 0);

  return `
    <div class="tabs">
      <button type="button" class="tab-btn ${state.cartTab === 0 ? "active" : ""}" data-action="cart-tab" data-tab="0">
        Order Aktif ${activeCount > 0 ? `(${activeCount})` : ""}
      </button>
      <button type="button" class="tab-btn ${state.cartTab === 1 ? "active" : ""}" data-action="cart-tab" data-tab="1">
        Riwayat Selesai ${completedOrders.length > 0 ? `(${completedOrders.length})` : ""}
      </button>
    </div>

    ${state.cartTab === 0 ? `
      ${state.cartItems.length === 0 && activeOrders.length === 0 ? `
        <div class="card empty-state">
          <strong>Keranjang & order aktif kosong</strong>
          <span class="text-sm">Semua pesanan jasa AC maupun unit AC baru yang sedang berjalan akan tampil di sini.</span>
        </div>
      ` : ""}

      ${state.cartItems.length > 0 ? `
        <h3 class="section-title">Unit AC Siap Checkout (${state.cartItems.reduce((s, i) => s + i.quantity, 0)} Unit)</h3>
        ${state.cartItems.map((item) => `
          <div class="card">
            <div class="row-between">
              <div class="col flex-1">
                <strong>${escapeHtml(item.unit.brand)} ${escapeHtml(item.unit.modelName)}</strong>
                <span class="text-xs text-muted">${escapeHtml(item.unit.scale)} • ${escapeHtml(item.unit.pk)} (${escapeHtml(item.unit.btu)})</span>
              </div>
              <button type="button" class="icon-btn" title="Hapus" data-action="cart-remove" data-unit-id="${escapeHtml(item.unit.unitId)}">
                ${ICONS.trash}
              </button>
            </div>
            <div class="row-between">
              <span class="price-text">${formatIdr((Number(item.unit.priceBalikpapanIdr) || 0) * item.quantity)}</span>
              <div class="row">
                <button type="button" class="btn btn-outline btn-sm" data-action="cart-qty" data-unit-id="${escapeHtml(item.unit.unitId)}" data-delta="-1">−</button>
                <strong>${item.quantity}</strong>
                <button type="button" class="btn btn-outline btn-sm" data-action="cart-qty" data-unit-id="${escapeHtml(item.unit.unitId)}" data-delta="1">+</button>
              </div>
            </div>
          </div>
        `).join("")}
        <div class="card highlight">
          <div class="row-between">
            <span class="font-bold">Total Estimasi Checkout</span>
            <span class="price-text">${formatIdr(totalEstimate)}</span>
          </div>
        </div>
        ${renderClientIdentityFields("ct", cartDraft.name, cartDraft.wa, cartDraft.address, cartDraft.lat, cartDraft.lng)}
        <button type="button" class="btn btn-primary btn-block" data-action="checkout-cart" ${state.isLoading ? "disabled" : ""}>
          ${state.isLoading ? `<span class="spinner"></span>` : ""} Checkout Unit AC
        </button>
      ` : ""}

      ${activeOrders.length > 0 ? `
        <h3 class="section-title">Order Sedang Diproses / Menunggu (${activeOrders.length})</h3>
        ${activeOrders.map((o) => renderOrderCard(o, false, { showContactButtons: isAdmin() })).join("")}
      ` : ""}
    ` : `
      ${completedOrders.length === 0 ? `
        <div class="card empty-state">
          <strong>Belum ada riwayat order selesai</strong>
          <span class="text-sm">Pesanan yang telah diselesaikan admin akan muncul di sini.</span>
        </div>
      ` : completedOrders.map((o) => renderOrderCard(o, false, { showContactButtons: isAdmin() })).join("")}
    `}
  `;
}

function renderAdminOrderCard(order) {
  const typeKey = String(order.orderType || "").toUpperCase();
  const typeMeta =
    typeKey === "CLEANING"
      ? { label: "Jasa Cleaning AC", icon: ICONS.cleaning }
      : typeKey === "SERVICE"
      ? { label: "Jasa Servis AC", icon: ICONS.wrench }
      : typeKey === "BONGKAR_PASANG"
      ? { label: "Bongkar Pasang AC", icon: ICONS.construct }
      : { label: "Order Unit AC Baru", icon: ICONS.truck };

  const statusUpper = String(order.status || "MENUNGGU").trim().toUpperCase();
  const isCompleted = statusUpper.includes("SELESAI");
  const isProcessing = statusUpper.includes("PROSES") && !isCompleted;
  const statusClass = isCompleted ? "done" : isProcessing ? "processing" : "waiting";

  const formattedWa = formatWithPlus62(order.whatsapp) || String(order.whatsapp || "").trim();
  const lat = Number(order.latitude) || 0;
  const lng = Number(order.longitude) || 0;
  const hasCoords = lat !== 0 || lng !== 0;
  const coordLabel = hasCoords ? `${lat.toFixed(6)}, ${lng.toFixed(6)}` : "";
  const createdLabel = formatOrderDateTimeId(order.createdAt);

  const isCompletedCleaning = typeKey === "CLEANING" && statusUpper === "SELESAI";
  const doneDateRaw = order.updatedAt || order.createdAt || "";
  const lastMaintLabel = isCompletedCleaning ? formatShortDateId(doneDateRaw) : "";
  const nextMaintLabel = isCompletedCleaning ? formatShortDateId(addThreeMonthsIso(doneDateRaw)) : "";

  return `
    <div class="card admin-order-card">
      <div class="row-between">
        <div class="admin-order-type flex-1">
          ${typeMeta.icon}
          <span>${escapeHtml(typeMeta.label)}</span>
        </div>
        <span class="admin-status-pill ${statusClass}">${escapeHtml(order.status || "MENUNGGU")}</span>
      </div>

      <strong style="font-size:14px;line-height:20px;">${escapeHtml(order.orderId)} • ${escapeHtml(order.clientName || "-")}</strong>
      <span class="text-sm">${escapeHtml(order.detailSummary || "-")}</span>

      ${formattedWa ? `
        <button type="button" class="wa-pill-btn" data-action="open-wa-phone" data-phone="${escapeHtml(formattedWa)}" data-msg="Halo ${escapeHtml(order.clientName || "")}, mengenai order ${escapeHtml(order.orderId)} (${escapeHtml(order.detailSummary || "")})">
          <span class="wa-icon-circle">${ICONS.whatsapp}</span>
          <span>WA: ${escapeHtml(formattedWa)}</span>
        </button>
      ` : ""}

      ${order.fullAddress ? `<span class="text-sm text-muted">${escapeHtml(order.fullAddress)}</span>` : ""}

      ${hasCoords ? `
        <div class="col" style="gap:6px;">
          <button type="button" class="gps-pill-btn" data-action="open-maps" data-lat="${lat}" data-lng="${lng}">
            <span class="gps-pin-icon">${ICONS.pin}</span>
            <span>GPS: ${escapeHtml(coordLabel)}</span>
            ${ICONS.openInNew}
          </button>
          ${buildGoogleMapPreviewHtml(lat, lng, 16)}
        </div>
      ` : ""}

      ${createdLabel ? `<span class="text-xs text-muted">${escapeHtml(createdLabel)}</span>` : ""}

      ${isCompletedCleaning ? `
        <div class="maint-derived-banner">
          ${ICONS.calendar}
          <span>Terakhir: ${escapeHtml(lastMaintLabel)} • Berikutnya (+3 bln): ${escapeHtml(nextMaintLabel)}</span>
        </div>
      ` : ""}

      ${isCompleted ? `
        <div class="order-locked-banner">
          ${ICONS.lock}
          <span>Order telah selesai • status terkunci & tidak dapat diubah atau dihapus.</span>
        </div>
      ` : `
        <div class="admin-status-row">
          ${["MENUNGGU", "DIPROSES", "SELESAI"].map((stOpt) => {
            const isCurrent = statusUpper === stOpt;
            const stCls = stOpt === "SELESAI" ? "done" : stOpt === "DIPROSES" ? "processing" : "waiting";
            return `
              <button
                type="button"
                class="admin-status-btn ${isCurrent ? `current ${stCls}` : ""}"
                ${isCurrent || state.isLoading ? "disabled" : ""}
                data-action="set-order-status"
                data-order-type="${escapeHtml(order.orderType)}"
                data-order-id="${escapeHtml(order.orderId)}"
                data-status="${stOpt}"
              >${stOpt}</button>
            `;
          }).join("")}
          <button type="button" class="icon-btn" style="color:var(--error);width:40px;height:40px;min-width:40px;min-height:40px;" title="Hapus Order" data-action="delete-order" data-order-type="${escapeHtml(order.orderType)}" data-order-id="${escapeHtml(order.orderId)}">
            ${ICONS.trash}
          </button>
        </div>
      `}
    </div>
  `;
}

export function renderAdminOrdersView() {
  const waiting = state.adminOrders.filter((o) => {
    const st = String(o.status || "").trim().toUpperCase();
    return !st.includes("SELESAI") && !st.includes("PROSES");
  });
  const processing = state.adminOrders.filter((o) => {
    const st = String(o.status || "").trim().toUpperCase();
    return st.includes("PROSES") && !st.includes("SELESAI");
  });
  const done = state.adminOrders.filter((o) => String(o.status || "").trim().toUpperCase().includes("SELESAI"));
  const activeList = state.adminOrdersTab === 0 ? waiting : state.adminOrdersTab === 1 ? processing : done;
  const sectionTitle =
    state.adminOrdersTab === 0
      ? `Daftar Order Masuk (${waiting.length})`
      : state.adminOrdersTab === 1
      ? `Daftar Order Diproses (${processing.length})`
      : `Riwayat Order Selesai (${done.length})`;
  const emptyTitle =
    state.adminOrdersTab === 0
      ? "Belum ada order masuk"
      : state.adminOrdersTab === 1
      ? "Belum ada order diproses"
      : "Belum ada order selesai";
  const emptySub =
    state.adminOrdersTab === 0
      ? "Semua pesanan baru dari client yang menunggu konfirmasi akan tampil di sini."
      : state.adminOrdersTab === 1
      ? "Order yang statusnya diubah menjadi DIPROSES akan otomatis berpindah ke sini."
      : "Riwayat order yang statusnya sudah diubah menjadi SELESAI akan otomatis berpindah ke sini.";

  return `
    <div class="admin-tabs">
      <button type="button" class="admin-tab-btn ${state.adminOrdersTab === 0 ? "active" : ""}" data-action="admin-tab" data-tab="0">
        ${ICONS.inbox}
        <span>${waiting.length > 0 ? `Order Masuk\n(${waiting.length})` : "Order Masuk"}</span>
      </button>
      <button type="button" class="admin-tab-btn ${state.adminOrdersTab === 1 ? "active" : ""}" data-action="admin-tab" data-tab="1">
        ${ICONS.sync}
        <span>${processing.length > 0 ? `Order Diproses\n(${processing.length})` : "Order Diproses"}</span>
      </button>
      <button type="button" class="admin-tab-btn ${state.adminOrdersTab === 2 ? "active" : ""}" data-action="admin-tab" data-tab="2">
        ${ICONS.checkCircle}
        <span>${done.length > 0 ? `Order Selesai\n(${done.length})` : "Order Selesai"}</span>
      </button>
    </div>
    ${activeList.length === 0 ? `
      <div class="card empty-state">
        <strong>${escapeHtml(emptyTitle)}</strong>
        <span class="text-sm">${escapeHtml(emptySub)}</span>
      </div>
    ` : `
      <h2 class="section-title" style="margin-top:2px;">${escapeHtml(sectionTitle)}</h2>
      ${activeList.map((o) => renderAdminOrderCard(o)).join("")}
    `}
  `;
}

export function renderPdfDocsView({ mode }) {
  const isMaintenance = mode === "maintenance";
  const admin = isAdmin();
  const docs = isMaintenance ? state.maintenancePdfDocs : state.acPdfReports;
  const backendOutdated = isMaintenance ? state.maintenanceDocsBackendNeedsUpdate : state.reportsBackendNeedsUpdate;
  const title = isMaintenance
    ? "Kartu Maintenance AC"
    : admin ? "Laporan AC Client" : "Laporan AC Saya";
  const subtitle = isMaintenance
    ? (admin ? "Upload dan kelola dokumen PDF Kartu Maintenance" : "Dokumen PDF Kartu Maintenance dari Admin — Preview & Download")
    : (admin ? "Upload dan kelola dokumen PDF Laporan AC untuk Client" : "Dokumen PDF Laporan AC Anda — Preview & Download");

  return `
    <div class="row-between">
      <div class="col flex-1">
        <h2 class="section-title" style="font-size:20px;line-height:28px;">${escapeHtml(title)}</h2>
        <p class="section-sub">${escapeHtml(subtitle)}</p>
      </div>
      ${admin ? `
        <button type="button" class="btn btn-primary btn-sm" data-action="open-pdf-upload" data-mode="${mode}">
          ${ICONS.upload} Tambahkan
        </button>
      ` : ""}
    </div>

    ${backendOutdated ? `
      <div class="card warning text-sm">
        Server Google Apps Script perlu diperbarui & di-Deploy ulang dengan file <code>Code.gs</code> terbaru agar folder PDF ini aktif.
      </div>
    ` : ""}

    ${docs.length === 0 ? `
      <div class="card empty-state">
        <div class="service-icon-box">${ICONS.pdf}</div>
        <strong>${isMaintenance ? "Belum ada PDF Kartu Maintenance" : "Belum ada Laporan AC"}</strong>
        <span class="text-sm">${admin ? "Tekan tombol Tambahkan untuk mengunggah file PDF ke Google Drive & Spreadsheet." : "Dokumen PDF yang diunggah Admin akan tampil di sini untuk di-preview dan di-download."}</span>
      </div>
    ` : docs.map((doc) => `
      <div class="card">
        <div class="row">
          <div class="service-icon-box" style="flex-shrink:0;">${ICONS.pdf}</div>
          <div class="col flex-1">
            <div class="row-wrap">
              <span class="pill">${escapeHtml(doc.category || (isMaintenance ? "Kartu Maintenance" : "Laporan AC"))}</span>
              ${doc.clientUsername ? `<span class="pill secondary">${escapeHtml(doc.clientUsername)}</span>` : ""}
            </div>
            <strong>${escapeHtml(doc.title || doc.fileName)}</strong>
            ${doc.notes ? `<span class="text-sm text-muted">${escapeHtml(doc.notes)}</span>` : ""}
            <span class="text-xs text-muted">${escapeHtml(doc.fileName)} • ${formatBytes(doc.fileSizeBytes)} • ${escapeHtml(formatDisplayDate(doc.createdAt))}</span>
          </div>
        </div>
        <div class="row-wrap">
          <button type="button" class="btn btn-tonal btn-sm" data-action="preview-pdf" data-mode="${mode}" data-report-id="${escapeHtml(doc.reportId)}">
            ${ICONS.eye} Preview PDF
          </button>
          <button type="button" class="btn btn-outline btn-sm" data-action="download-pdf" data-mode="${mode}" data-report-id="${escapeHtml(doc.reportId)}">
            ${ICONS.download} Download
          </button>
          ${admin ? `
            <button type="button" class="btn btn-danger-outline btn-sm" data-action="delete-pdf" data-mode="${mode}" data-report-id="${escapeHtml(doc.reportId)}">
              ${ICONS.trash} Hapus
            </button>
          ` : ""}
        </div>
      </div>
    `).join("")}
  `;
}

export function renderMaintenanceCardsView() {
  const admin = isAdmin();
  return `
    <div class="row-between">
      <div class="col flex-1">
        <p class="section-sub">Catatan riwayat perawatan & jadwal berkala unit AC (otomatis +3 bulan dari cleaning selesai).</p>
      </div>
      ${admin ? `
        <button type="button" class="btn btn-primary btn-sm" data-action="open-maint-modal">
          + Tambah
        </button>
      ` : ""}
    </div>

    ${state.maintenanceCards.length === 0 ? `
      <div class="card empty-state">
        <strong>Belum ada kartu maintenance AC.</strong>
        <span class="text-sm">Catatan akan otomatis muncul setelah order Jasa Cleaning AC selesai atau ditambahkan oleh admin.</span>
      </div>
    ` : state.maintenanceCards.map((c) => `
      <div class="card">
        <div class="row-between">
          <strong>${escapeHtml(c.unitLabel || c.recordId)}</strong>
          <span class="pill ${statusPillClass(c.status)}">${escapeHtml(c.status || "TERJADWAL")}</span>
        </div>
        <span class="text-sm">${escapeHtml(c.brand)} ${c.capacityPkBtu ? `• ${escapeHtml(c.capacityPkBtu)}` : ""}</span>
        <div class="two-col text-xs">
          <div><span class="text-muted">Servis Terakhir:</span><br><strong>${escapeHtml(c.lastServiceDate || "-")}</strong></div>
          <div><span class="text-muted">Jadwal Berikutnya:</span><br><strong class="text-primary">${escapeHtml(c.nextScheduleDate || "-")}</strong></div>
        </div>
        ${c.technician ? `<span class="text-xs text-muted">Teknisi: ${escapeHtml(c.technician)}</span>` : ""}
        ${c.notes ? `<span class="text-xs text-muted">Catatan: ${escapeHtml(c.notes)}</span>` : ""}
        ${admin && !String(c.recordId).startsWith("MNT-") ? `
          <div class="row-wrap">
            <button type="button" class="btn btn-outline btn-sm" data-action="edit-maint-card" data-record-id="${escapeHtml(c.recordId)}">Edit</button>
            <button type="button" class="btn btn-danger-outline btn-sm" data-action="delete-maint-card" data-record-id="${escapeHtml(c.recordId)}">Hapus</button>
          </div>
        ` : ""}
      </div>
    `).join("")}
  `;
}

export function renderAccountView(draft) {
  const user = state.settings.user;
  const admin = isAdmin();
  const localPhoto = safePhotoUrl(getLocalProfilePhoto(user));
  const remotePhoto = safePhotoUrl(user.photoUrl);
  const photo = localPhoto || remotePhoto;
  const initialLetter = escapeHtml((user.username || "U").slice(0, 1).toUpperCase());
  const missing = [];
  if (!photo) missing.push("Foto Profil");
  if (!isValidIndonesiaNumber(user.whatsapp)) missing.push("No WhatsApp (+62)");
  if (!user.defaultAddress) missing.push("Alamat Default");

  return `
    ${missing.length > 0 ? `
      <div class="card warning text-sm">
        <strong>Lengkapi Data Akun Saya:</strong> ${escapeHtml(missing.join(", "))}
      </div>
    ` : ""}

    <div class="card">
      <div class="row" style="align-items:center;gap:14px;">
        <div class="avatar-wrap">
          <button type="button" class="avatar-trigger" data-action="open-photo-source" aria-label="Pilih Foto Profil">
            ${photo
              ? `<img class="avatar" src="${escapeHtml(photo)}" alt="Foto profil ${escapeHtml(user.username)}" referrerpolicy="no-referrer" onerror="this.style.display='none';this.nextElementSibling.style.display='flex';"><div class="avatar" style="display:none;">${initialLetter}</div>`
              : `<div class="avatar">${initialLetter}</div>`}
          </button>
          <button type="button" class="avatar-cam-btn" data-action="open-photo-source" title="Ubah foto profil" aria-label="Ubah foto profil">
            ${ICONS.addPhoto}
          </button>
          <input id="profile-camera-input" type="file" accept="image/*" capture="user" hidden data-action="pick-profile-photo">
          <input id="profile-gallery-input" type="file" accept="image/*" hidden data-action="pick-profile-photo">
        </div>
        <div class="col flex-1" style="gap:4px;">
          <h2 class="section-title" style="font-size:18px;line-height:24px;">${escapeHtml(user.username)}</h2>
          <span class="text-sm text-muted">${escapeHtml(user.email || "-")}</span>
          <div class="row-wrap" style="gap:6px;margin-top:2px;">
            <span class="pill ${admin ? "" : "secondary"}">Role: ${escapeHtml(user.role)}</span>
            <button type="button" class="btn btn-outline photo-action-btn" data-action="open-photo-source" ${state.isLoading ? "disabled" : ""}>
              ${ICONS.addPhoto}
              <span>${photo ? "Ganti Foto" : "Tambah Foto"}</span>
            </button>
          </div>
          ${state.settings.lastSyncLabel ? `<span class="text-xs text-muted">Sinkron terakhir: ${escapeHtml(state.settings.lastSyncLabel)}</span>` : ""}
        </div>
      </div>
    </div>

    <div class="card">
      <h3 class="section-title">Perbarui Data Akun & Alamat Default</h3>
      <div class="field">
        <label>No WhatsApp (+62)</label>
        <div class="input-wrap">
          <span class="input-prefix">+62</span>
          <input class="input has-prefix" type="tel" inputmode="numeric" data-field="ac_wa" value="${escapeHtml(draft.wa)}" placeholder="81234567890">
        </div>
      </div>
      ${renderLocationBlock("ac", draft.lat, draft.lng, draft.address)}
      <button type="button" class="btn btn-primary btn-block" data-action="save-profile" ${state.isLoading ? "disabled" : ""}>
        ${state.isLoading ? `<span class="spinner"></span>` : ""} Simpan Profil
      </button>
    </div>

    <button type="button" class="btn btn-danger-outline btn-block" data-action="logout">
      ${ICONS.logout} Keluar dari Akun
    </button>
  `;
}

export function renderSettingsView() {
  const s = state.settings;
  const notifSupport = "Notification" in window;
  const notifPerm = notifSupport ? Notification.permission : "unsupported";

  return `
    <div class="card">
      <h3 class="section-title">Tema Warna Modern & Tampilan</h3>
      <div class="chip-row">
        ${APPEARANCE_MODES.map((m) => `
          <button type="button" class="chip ${s.appearanceMode === m.id ? "selected" : ""}" data-action="set-appearance" data-val="${m.id}">
            ${escapeHtml(m.label)}
          </button>
        `).join("")}
      </div>
      <div class="col" style="gap:10px;margin-top:4px;">
        ${THEME_STYLES.map((st) => `
          <button type="button" class="theme-option ${s.themeStyle === st.id ? "selected" : ""}" data-action="set-theme" data-val="${st.id}">
            <div class="row">
              <div class="swatch-pair">
                <span class="swatch" style="background:${st.previewPrimary};"></span>
                <span class="swatch" style="background:${st.previewSecondary};"></span>
              </div>
              <div class="col" style="gap:2px;">
                <strong>${escapeHtml(st.displayName)}</strong>
                <span class="text-xs text-muted">${escapeHtml(st.subtitle)}</span>
              </div>
            </div>
            ${s.themeStyle === st.id ? `<span class="text-primary">${ICONS.check}</span>` : ""}
          </button>
        `).join("")}
      </div>
    </div>

    <div class="card">
      <h3 class="section-title">Sinkronisasi Otomatis & Notifikasi Browser</h3>
      <label class="row-between" style="cursor:pointer;">
        <div class="col">
          <strong>Notifikasi Browser</strong>
          <span class="text-xs text-muted">Status izin browser: ${escapeHtml(notifPerm)}</span>
        </div>
        <input type="checkbox" style="width:20px;height:20px;" ${s.notificationsEnabled ? "checked" : ""} data-action="toggle-notif">
      </label>
      <div class="field">
        <label>Interval Sinkronisasi Otomatis: <strong>${s.pollingIntervalSec} detik</strong></label>
        <input type="range" min="10" max="120" step="5" value="${s.pollingIntervalSec}" data-action="set-polling">
      </div>
      <button type="button" class="btn btn-outline btn-sm" data-action="request-browser-notif" ${!notifSupport ? "disabled" : ""}>
        Aktifkan Izin Notifikasi Browser
      </button>
    </div>
  `;
}

export function renderAuthHtml(authDraft) {
  const step = state.authStep;
  return `
    <div class="auth-bg">
      <div class="auth-container">
        <div class="auth-hero">
          <img src="./assets/ic_app_logo_clean.png" alt="Logo Halosahabat Nusa">
          <div>
            <h1 class="brand-title">Halosahabat Nusa</h1>
            <p>Solusi AC Residensial • Komersial • Industrial</p>
          </div>
        </div>

        <div class="auth-card">
          ${step === "LOGIN" ? `
            <h2>Masuk Akun</h2>
            <p class="section-sub">Silakan masuk untuk memesan jasa cuci, servis, bongkar pasang, atau pembelian unit AC.</p>
            <div class="field">
              <label>Username</label>
              <input class="input" data-field="au_user" value="${escapeHtml(authDraft.username)}" placeholder="Masukkan username" autocomplete="username">
            </div>
            <div class="field">
              <label>Password</label>
              <div class="input-wrap">
                <input class="input has-action-right" type="${authDraft.showPass ? "text" : "password"}" data-field="au_pass" value="${escapeHtml(authDraft.password)}" placeholder="Masukkan password" autocomplete="current-password">
                <button type="button" class="input-action-right" data-action="toggle-auth-pass" title="Tampilkan password">
                  ${authDraft.showPass ? ICONS.eyeOff : ICONS.eye}
                </button>
              </div>
            </div>
            <button type="button" class="btn btn-primary btn-block" data-action="auth-login" ${state.isLoading ? "disabled" : ""}>
              ${state.isLoading ? `<span class="spinner"></span>` : ""} Masuk
            </button>
            <button type="button" class="btn btn-text" style="align-self:center;" data-action="auth-step" data-step="REGISTER">
              Belum punya akun? Daftar sekarang
            </button>
            ${state.showForgotPassword || state.failedLoginCount >= 5 ? `
              <div class="banner error" style="text-align:center;">
                Anda telah gagal login ${state.failedLoginCount} kali.<br>
                <button type="button" class="btn btn-text text-danger" style="text-decoration:underline;" data-action="auth-step" data-step="RESET_PASSWORD">
                  Lupa password? Reset via email
                </button>
              </div>
            ` : ""}
          ` : step === "REGISTER" ? `
            <div class="row">
              <button type="button" class="icon-btn" data-action="auth-step" data-step="LOGIN">${ICONS.back}</button>
              <h2 style="margin:0;">Daftar Akun Baru</h2>
            </div>
            <div class="field">
              <label>Username</label>
              <input class="input" data-field="au_user" value="${escapeHtml(authDraft.username)}" placeholder="Minimal 3 karakter">
            </div>
            <div class="field">
              <label>Email</label>
              <input class="input" type="email" data-field="au_email" value="${escapeHtml(authDraft.email)}" placeholder="nama@email.com">
            </div>
            <div class="field">
              <label>Password</label>
              <input class="input" type="password" data-field="au_pass" value="${escapeHtml(authDraft.password)}" placeholder="Minimal 6 karakter">
            </div>
            <div class="field">
              <label>Ulangi Password</label>
              <input class="input" type="password" data-field="au_pass2" value="${escapeHtml(authDraft.confirmPassword)}" placeholder="Ulangi password">
            </div>
            <button type="button" class="btn btn-primary btn-block" data-action="auth-register" ${state.isLoading ? "disabled" : ""}>
              ${state.isLoading ? `<span class="spinner"></span>` : ""} Daftar & Kirim Kode Verifikasi
            </button>
          ` : step === "VERIFY_OTP" ? `
            <div class="row">
              <button type="button" class="icon-btn" data-action="auth-step" data-step="LOGIN">${ICONS.back}</button>
              <h2 style="margin:0;">Verifikasi Kode Email</h2>
            </div>
            <p class="section-sub">Masukkan 6 digit kode verifikasi yang dikirim ke email <strong>${escapeHtml(state.pendingVerificationEmail)}</strong>.</p>
            <div class="field">
              <label>Kode Verifikasi (OTP)</label>
              <input class="input" maxlength="6" inputmode="numeric" data-field="au_otp" value="${escapeHtml(authDraft.otp)}" placeholder="123456">
            </div>
            <button type="button" class="btn btn-primary btn-block" data-action="auth-verify-otp" ${state.isLoading ? "disabled" : ""}>
              Verifikasi Akun
            </button>
            <button type="button" class="btn btn-text" style="align-self:center;" data-action="auth-resend-otp">
              Kirim Ulang Kode Verifikasi
            </button>
          ` : `
            <div class="row">
              <button type="button" class="icon-btn" data-action="auth-step" data-step="LOGIN">${ICONS.back}</button>
              <h2 style="margin:0;">Reset Password via Email</h2>
            </div>
            <div class="field">
              <label>Email Terdaftar</label>
              <input class="input" type="email" data-field="au_email" value="${escapeHtml(authDraft.email)}" placeholder="nama@email.com">
            </div>
            <button type="button" class="btn btn-outline btn-block" data-action="auth-request-reset" ${state.isLoading ? "disabled" : ""}>
              Kirim Kode Reset ke Email
            </button>
            <div class="field">
              <label>Kode Reset dari Email</label>
              <input class="input" inputmode="numeric" data-field="au_otp" value="${escapeHtml(authDraft.otp)}" placeholder="Kode OTP">
            </div>
            <div class="field">
              <label>Password Baru (min 6 karakter)</label>
              <input class="input" type="password" data-field="au_newpass" value="${escapeHtml(authDraft.newPassword)}" placeholder="Password baru">
            </div>
            <button type="button" class="btn btn-primary btn-block" data-action="auth-confirm-reset" ${state.isLoading ? "disabled" : ""}>
              Simpan Password Baru
            </button>
          `}
        </div>
      </div>
    </div>
  `;
}

export function normalizeWaDigits(raw) {
  return stripToLocalDigits(raw);
}
