import { formatWithPlus62, normalizeImageUrl } from "./helpers.js";

/**
 * Mengirim POST ke Google Apps Script Web App menggunakan Content-Type text/plain
 * agar browser tidak mengirim preflight OPTIONS request yang ditolak Apps Script.
 */
export async function postGasAction({ webAppUrl, apiToken = "", action, token = "", payload = {} }) {
  const url = String(webAppUrl || "").trim();
  if (!url || !url.startsWith("https://")) {
    throw new Error("URL Google Apps Script Web App belum diatur. Atur di menu Pengaturan.");
  }

  const controller = new AbortController();
  const timeoutId = setTimeout(() => controller.abort(), 30000);

  try {
    const response = await fetch(url, {
      method: "POST",
      mode: "cors",
      redirect: "follow",
      headers: {
        "Content-Type": "text/plain;charset=utf-8",
        Accept: "application/json",
      },
      body: JSON.stringify({
        action,
        token,
        api_token: String(apiToken || "").trim(),
        payload,
      }),
      signal: controller.signal,
    });

    if (!response.ok) {
      throw new Error(`HTTP ${response.status}: Gagal menghubungi Google Apps Script.`);
    }

    const rawText = await response.text();
    let parsed;
    try {
      parsed = JSON.parse(rawText);
    } catch {
      throw new Error("Respons server bukan JSON Web App. Periksa URL deployment /exec.");
    }
    return parsed;
  } catch (err) {
    if (err?.name === "AbortError") {
      throw new Error("Waktu tunggu server habis. Periksa koneksi internet Anda.");
    }
    throw err;
  } finally {
    clearTimeout(timeoutId);
  }
}

export function parseCatalogItems(rawList) {
  return (rawList || []).map((m) => ({
    unitId: String(m.unit_id ?? ""),
    brand: String(m.brand ?? ""),
    modelName: String(m.model_name ?? ""),
    scale: String(m.scale || "Residensial"),
    pk: String(m.pk ?? ""),
    btu: String(m.btu ?? ""),
    inverterType: String(m.inverter_type ?? ""),
    priceBalikpapanIdr: Number(m.price_balikpapan_idr) || 0,
    priceSource: String(m.price_source ?? ""),
    specs: String(m.specs ?? ""),
    imageUrl: normalizeImageUrl(m.image_url || m.imageUrl || m.image || ""),
    stockStatus: String(m.stock_status ?? ""),
    syncedAt: String(m.synced_at ?? ""),
  }));
}

export function parseSlideshowAds(rawList) {
  return (rawList || []).map((m) => ({
    adId: String(m.ad_id ?? ""),
    title: String(m.title ?? ""),
    brand: String(m.brand ?? ""),
    subtitle: String(m.subtitle ?? ""),
    imageUrl: normalizeImageUrl(m.image_url || ""),
    productUrl: String(m.product_url ?? ""),
    category: String(m.category ?? ""),
    syncedAt: String(m.synced_at ?? ""),
  }));
}

export function parseMaintenanceRecords(rawList) {
  return (rawList || []).map((m) => ({
    recordId: String(m.record_id ?? ""),
    userId: String(m.user_id ?? ""),
    username: String(m.username ?? ""),
    unitLabel: String(m.unit_label ?? ""),
    brand: String(m.brand ?? ""),
    capacityPkBtu: String(m.capacity_pk_btu ?? ""),
    serviceType: String(m.service_type ?? ""),
    lastServiceDate: String(m.last_service_date ?? ""),
    nextScheduleDate: String(m.next_schedule_date ?? ""),
    technician: String(m.technician ?? ""),
    notes: String(m.notes ?? ""),
    status: String(m.status ?? ""),
  }));
}

export function parseNotifications(rawList) {
  return (rawList || []).map((m) => ({
    notifId: String(m.notif_id ?? ""),
    targetRole: String(m.target_role ?? ""),
    title: String(m.title ?? ""),
    message: String(m.message ?? ""),
    orderType: String(m.order_type ?? ""),
    orderId: String(m.order_id ?? ""),
    readFlag: m.is_read === true || String(m.is_read).toLowerCase() === "true",
    createdAt: String(m.created_at ?? ""),
  }));
}

function readPhone(raw) {
  const s = String(raw ?? "").trim().replace(/^'/, "");
  return formatWithPlus62(s) || s;
}

export function parseCombinedOrders(resp) {
  const all = [];
  (resp.cleaningOrders || []).forEach((m) => {
    const acType = String(m.ac_type || "").trim();
    const base = `Cuci AC: ${m.cleaning_type || "-"} • ${m.ac_brand || "-"} (${m.ac_capacity || "-"})`;
    all.push({
      orderId: String(m.order_id ?? ""),
      orderType: "CLEANING",
      clientName: String(m.client_name ?? ""),
      whatsapp: readPhone(m.whatsapp),
      fullAddress: String(m.full_address ?? ""),
      latitude: Number(m.latitude) || 0,
      longitude: Number(m.longitude) || 0,
      detailSummary: acType && !base.toLowerCase().includes(acType.toLowerCase()) ? `${base} • ${acType}` : base,
      status: String(m.status ?? "MENUNGGU"),
      createdAt: String(m.created_at ?? ""),
      updatedAt: String(m.updated_at ?? ""),
    });
  });

  (resp.serviceOrders || []).forEach((m) => {
    const acType = String(m.ac_type || "").trim();
    const base = `Servis: ${m.ac_brand || "-"} (${m.ac_capacity || "-"}) • Keluhan: ${m.complaint || "-"}`;
    all.push({
      orderId: String(m.order_id ?? ""),
      orderType: "SERVICE",
      clientName: String(m.client_name ?? ""),
      whatsapp: readPhone(m.whatsapp),
      fullAddress: String(m.full_address ?? ""),
      latitude: Number(m.latitude) || 0,
      longitude: Number(m.longitude) || 0,
      detailSummary: acType && !base.toLowerCase().includes(acType.toLowerCase()) ? `${base} • ${acType}` : base,
      status: String(m.status ?? "MENUNGGU"),
      createdAt: String(m.created_at ?? ""),
      updatedAt: String(m.updated_at ?? ""),
    });
  });

  (resp.bongkarPasangOrders || []).forEach((m) => {
    const acType = String(m.ac_type || "").trim();
    const base = `Bongkar ${m.dismantle_brand || "-"} (${m.dismantle_capacity || "-"}) -> Pasang ${m.install_brand || "-"} (${m.install_condition || "-"}, ${m.install_capacity || "-"})`;
    all.push({
      orderId: String(m.order_id ?? ""),
      orderType: "BONGKAR_PASANG",
      clientName: String(m.client_name ?? ""),
      whatsapp: readPhone(m.whatsapp),
      fullAddress: String(m.full_address ?? ""),
      latitude: Number(m.latitude) || 0,
      longitude: Number(m.longitude) || 0,
      detailSummary: acType && !base.toLowerCase().includes(acType.toLowerCase()) ? `${base} • ${acType}` : base,
      status: String(m.status ?? "MENUNGGU"),
      createdAt: String(m.created_at ?? ""),
      updatedAt: String(m.updated_at ?? ""),
    });
  });

  (resp.unitOrders || []).forEach((m) => {
    all.push({
      orderId: String(m.order_id ?? ""),
      orderType: "UNIT_AC",
      clientName: String(m.client_name ?? ""),
      whatsapp: readPhone(m.whatsapp),
      fullAddress: String(m.full_address ?? ""),
      latitude: Number(m.latitude) || 0,
      longitude: Number(m.longitude) || 0,
      detailSummary: `Unit ${m.qty || 1}x ${m.brand || ""} ${m.model_name || ""} (${m.scale || ""})`,
      status: String(m.status ?? "MENUNGGU"),
      createdAt: String(m.created_at ?? ""),
      updatedAt: String(m.updated_at ?? ""),
    });
  });

  return all.sort((a, b) => String(b.createdAt).localeCompare(String(a.createdAt)));
}

export function parseAcPdfReports(rawList) {
  return (rawList || []).map((m) => ({
    reportId: String(m.report_id ?? ""),
    clientUserId: String(m.client_user_id ?? ""),
    clientUsername: String(m.client_username ?? ""),
    title: String(m.title ?? ""),
    category: String(m.category ?? ""),
    notes: String(m.notes ?? ""),
    fileName: String(m.file_name ?? ""),
    fileSizeBytes: Number(m.file_size_bytes) || 0,
    driveFileId: String(m.drive_file_id ?? ""),
    fileUrl: String(m.file_url ?? ""),
    downloadUrl: String(m.download_url ?? ""),
    uploadedBy: String(m.uploaded_by ?? ""),
    createdAt: String(m.created_at ?? ""),
  }));
}

export function parseClientOptions(rawList) {
  return (rawList || []).map((m) => ({
    userId: String(m.user_id ?? ""),
    username: String(m.username ?? ""),
    email: String(m.email ?? ""),
  }));
}
