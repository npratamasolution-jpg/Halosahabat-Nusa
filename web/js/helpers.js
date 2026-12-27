import { DEFAULT_ADMIN_MESSAGE, DEFAULT_ADMIN_WA } from "./config.js";

export function escapeHtml(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");
}

export function safeHttpUrl(url) {
  const raw = String(url ?? "").trim();
  if (!raw) return "";
  try {
    const parsed = new URL(raw);
    if (parsed.protocol === "https:" || parsed.protocol === "http:") {
      return parsed.href;
    }
  } catch {
    return "";
  }
  return "";
}

export function formatIdr(amount) {
  const num = Number(amount) || 0;
  return new Intl.NumberFormat("id-ID", {
    style: "currency",
    currency: "IDR",
    maximumFractionDigits: 0,
  }).format(num);
}

export function formatBytes(bytes) {
  const n = Number(bytes) || 0;
  if (n < 1024) return `${n} B`;
  if (n < 1024 * 1024) return `${(n / 1024).toFixed(1)} KB`;
  return `${(n / (1024 * 1024)).toFixed(2)} MB`;
}

export function nowFormatted() {
  const d = new Date();
  const pad = (x) => String(x).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export function formatDisplayDate(raw) {
  const s = String(raw ?? "").trim();
  if (!s) return "-";
  const d = new Date(s.includes("T") ? s : s.replace(" ", "T"));
  if (Number.isNaN(d.getTime())) return s;
  return new Intl.DateTimeFormat("id-ID", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: s.includes(":") ? "2-digit" : undefined,
    minute: s.includes(":") ? "2-digit" : undefined,
  }).format(d);
}

const SHORT_MONTHS_ID = ["Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des"];

export function formatShortDateId(raw) {
  const s = String(raw ?? "").trim();
  if (!s) return "-";
  const d = new Date(s.includes("T") ? s : s.replace(" ", "T"));
  if (Number.isNaN(d.getTime())) return s.slice(0, 10) || "-";
  const day = String(d.getDate()).padStart(2, "0");
  return `${day} ${SHORT_MONTHS_ID[d.getMonth()]} ${d.getFullYear()}`;
}

export function formatOrderDateTimeId(raw) {
  const s = String(raw ?? "").trim();
  if (!s) return "";
  const d = new Date(s.includes("T") ? s : s.replace(" ", "T"));
  if (Number.isNaN(d.getTime())) return s;
  const day = String(d.getDate()).padStart(2, "0");
  const datePart = `${day} ${SHORT_MONTHS_ID[d.getMonth()]} ${d.getFullYear()}`;
  if (!s.includes(":")) return datePart;
  const hh = String(d.getHours()).padStart(2, "0");
  const mm = String(d.getMinutes()).padStart(2, "0");
  return `${datePart} • ${hh}:${mm}`;
}

export function stripToLocalDigits(raw) {
  let digits = String(raw ?? "").replace(/\D/g, "");
  if (digits.startsWith("62")) digits = digits.slice(2);
  while (digits.startsWith("0")) digits = digits.slice(1);
  return digits.slice(0, 13);
}

export function formatWithPlus62(raw) {
  const local = stripToLocalDigits(raw);
  return local ? `+62${local}` : "";
}

export function isValidIndonesiaNumber(raw) {
  const local = stripToLocalDigits(raw);
  return local.length >= 8 && local.length <= 13;
}

export function normalizeImageUrl(rawUrl) {
  const s = String(rawUrl ?? "").trim();
  if (!s) return "";
  const driveMatch =
    s.match(/\/file\/d\/([a-zA-Z0-9_-]+)/) ||
    s.match(/[?&]id=([a-zA-Z0-9_-]+)/);
  if (driveMatch && s.includes("drive.google.com")) {
    return `https://drive.google.com/thumbnail?id=${driveMatch[1]}&sz=w1000`;
  }
  return safeHttpUrl(s);
}

export function safePhotoUrl(rawUrl) {
  const s = String(rawUrl ?? "").trim();
  if (!s) return "";
  if (/^data:image\/(?:jpeg|jpg|png|webp|gif);base64,[A-Za-z0-9+/=]+$/i.test(s)) {
    return s;
  }
  return normalizeImageUrl(s);
}

export function isMobileBrowser() {
  const ua = navigator.userAgent || "";
  if (/Android|iPhone|iPad|iPod|Mobile/i.test(ua)) return true;
  return Boolean(window.matchMedia?.("(pointer: coarse)").matches && window.innerWidth <= 900);
}

export function fallbackImageForScale(scale) {
  const sc = String(scale ?? "").toLowerCase();
  if (sc === "komersial") return "./assets/img_ac_commercial.jpg";
  if (sc === "industrial") return "./assets/img_ac_industrial.jpg";
  return "./assets/img_ac_residential.jpg";
}

export function openAdminWhatsApp(extraContext, adminPhoneOverride, defaultMsgOverride) {
  const cleanDigits = (formatWithPlus62(adminPhoneOverride || DEFAULT_ADMIN_WA) || DEFAULT_ADMIN_WA).replace(/^\+/, "");
  const baseMsg = String(defaultMsgOverride || "").trim() || DEFAULT_ADMIN_MESSAGE;
  const fullMsg = extraContext ? `${baseMsg} (${extraContext})` : baseMsg;
  window.open(`https://wa.me/${cleanDigits}?text=${encodeURIComponent(fullMsg)}`, "_blank", "noopener,noreferrer");
}

export function openWhatsAppChat(rawPhone, message = "") {
  const digits = formatWithPlus62(rawPhone).replace(/^\+/, "");
  if (digits.length < 10) return false;
  const url = message
    ? `https://wa.me/${digits}?text=${encodeURIComponent(message)}`
    : `https://wa.me/${digits}`;
  window.open(url, "_blank", "noopener,noreferrer");
  return true;
}

export function openGoogleMaps(lat, lng) {
  const la = Number(lat) || 0;
  const ln = Number(lng) || 0;
  if (la === 0 && ln === 0) return false;
  window.open(
    `https://www.google.com/maps/search/?api=1&query=${la.toFixed(6)},${ln.toFixed(6)}`,
    "_blank",
    "noopener,noreferrer"
  );
  return true;
}

export function addThreeMonthsIso(dateStr) {
  const d = new Date(dateStr && dateStr.includes("T") ? dateStr : String(dateStr || "").replace(" ", "T"));
  if (Number.isNaN(d.getTime())) return "-";
  d.setMonth(d.getMonth() + 3);
  const pad = (x) => String(x).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export function deriveMaintenanceFromCompletedCleaningOrders(orders) {
  return (orders || [])
    .filter(
      (o) =>
        String(o.orderType).toUpperCase() === "CLEANING" &&
        String(o.status).toUpperCase().includes("SELESAI")
    )
    .map((o) => {
      const doneDateRaw = o.updatedAt || o.createdAt || "";
      const doneDate = String(doneDateRaw).slice(0, 10) || "-";
      const nextDate = addThreeMonthsIso(doneDateRaw);
      return {
        recordId: `MNT-${o.orderId}`,
        userId: "",
        username: o.clientName,
        unitLabel: o.clientName ? `Cleaning ${o.clientName}` : o.orderId,
        brand: o.detailSummary,
        capacityPkBtu: "",
        serviceType: "Jasa Cleaning AC",
        lastServiceDate: doneDate,
        nextScheduleDate: nextDate,
        technician: "Tim Halosahabat Nusa",
        notes: o.fullAddress || "",
        status: "TERJADWAL (+3 Bulan)",
      };
    });
}

export function statusPillClass(status) {
  const st = String(status ?? "").toUpperCase();
  if (st.includes("SELESAI")) return "status-done";
  if (st.includes("PROSES")) return "status-processing";
  return "status-waiting";
}

export function orderTypeLabel(orderType) {
  switch (String(orderType ?? "").toUpperCase()) {
    case "CLEANING": return "Jasa Cleaning AC";
    case "SERVICE": return "Jasa Servis AC";
    case "BONGKAR_PASANG": return "Bongkar Pasang AC";
    case "UNIT_AC": return "Order Unit AC";
    default: return orderType || "Order";
  }
}

export function readFileAsBase64(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => {
      const res = String(reader.result || "");
      const idx = res.indexOf(",");
      resolve(idx >= 0 ? res.slice(idx + 1) : res);
    };
    reader.onerror = () => reject(new Error("Gagal membaca file."));
    reader.readAsDataURL(file);
  });
}

export function compressImageToJpegBase64(file, maxDim = 640, quality = 0.8) {
  return new Promise((resolve, reject) => {
    const img = new Image();
    const objectUrl = URL.createObjectURL(file);
    img.onload = () => {
      URL.revokeObjectURL(objectUrl);
      let { width, height } = img;
      if (width > maxDim || height > maxDim) {
        const scale = maxDim / Math.max(width, height);
        width = Math.round(width * scale);
        height = Math.round(height * scale);
      }
      const canvas = document.createElement("canvas");
      canvas.width = width;
      canvas.height = height;
      const ctx = canvas.getContext("2d");
      ctx.drawImage(img, 0, 0, width, height);
      const dataUrl = canvas.toDataURL("image/jpeg", quality);
      const base64 = dataUrl.split(",")[1] || "";
      resolve({ fileName: `profile_${Date.now()}.jpg`, base64, dataUrl });
    };
    img.onerror = () => {
      URL.revokeObjectURL(objectUrl);
      reject(new Error("Format gambar tidak didukung."));
    };
    img.src = objectUrl;
  });
}

export function triggerBase64PdfDownload(fileName, base64) {
  const byteChars = atob(base64);
  const byteNumbers = new Array(byteChars.length);
  for (let i = 0; i < byteChars.length; i++) {
    byteNumbers[i] = byteChars.charCodeAt(i);
  }
  const blob = new Blob([new Uint8Array(byteNumbers)], { type: "application/pdf" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = fileName.toLowerCase().endsWith(".pdf") ? fileName : `${fileName}.pdf`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 5000);
}

export async function reverseGeocode(lat, lng) {
  try {
    const res = await fetch(
      `https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=${encodeURIComponent(lat)}&lon=${encodeURIComponent(lng)}`,
      { headers: { Accept: "application/json" } }
    );
    if (!res.ok) return "";
    const json = await res.json();
    return json.display_name || "";
  } catch {
    return "";
  }
}

export function buildOsmEmbedUrl(lat, lng) {
  const delta = 0.004;
  const left = (lng - delta).toFixed(6);
  const right = (lng + delta).toFixed(6);
  const top = (lat + delta).toFixed(6);
  const bottom = (lat - delta).toFixed(6);
  return `https://www.openstreetmap.org/export/embed.html?bbox=${left}%2C${bottom}%2C${right}%2C${top}&layer=mapnik&marker=${lat.toFixed(6)}%2C${lng.toFixed(6)}`;
}

export function buildGoogleMapPreviewHtml(lat, lng, zoom = 16) {
  const la = Math.max(-85.0511, Math.min(85.0511, Number(lat) || 0));
  const ln = Number(lng) || 0;
  const z = Math.max(5, Math.min(19, Math.round(zoom)));
  const tileSize = 256;
  const n = 2 ** z;
  const worldX = ((ln + 180) / 360) * n;
  const latRad = (la * Math.PI) / 180;
  const worldY = ((1 - Math.log(Math.tan(latRad) + 1 / Math.cos(latRad)) / Math.PI) / 2) * n;
  const baseTx = Math.floor(worldX);
  const baseTy = Math.floor(worldY);

  let tilesHtml = "";
  for (let dy = -1; dy <= 1; dy++) {
    const ty = baseTy + dy;
    if (ty < 0 || ty >= n) continue;
    for (let dx = -2; dx <= 2; dx++) {
      const tx = baseTx + dx;
      const wrappedX = ((tx % n) + n) % n;
      const ox = Math.round((tx - worldX) * tileSize);
      const oy = Math.round((ty - worldY) * tileSize);
      const server = ((wrappedX + ty) % 4 + 4) % 4;
      const primary = `https://mt${server}.google.com/vt/lyrs=m&hl=id&x=${wrappedX}&y=${ty}&z=${z}`;
      const fallback = `https://a.basemaps.cartocdn.com/rastertiles/voyager/${z}/${wrappedX}/${ty}.png`;
      tilesHtml += `<img src="${primary}" alt="" loading="lazy" referrerpolicy="no-referrer" style="left:${ox}px;top:${oy}px;" onerror="this.onerror=null;this.src='${fallback}';">`;
    }
  }

  return `
    <div class="gmap-preview" role="button" tabindex="0" aria-label="Buka lokasi di Google Maps" data-action="open-maps" data-lat="${la}" data-lng="${ln}">
      <div class="gmap-tile-plane">${tilesHtml}</div>
      <div class="gmap-pin" aria-hidden="true">
        <span class="gmap-dot-halo"></span>
        <svg class="gmap-drop-pin" viewBox="0 0 28 38" width="28" height="38">
          <ellipse cx="14" cy="36.5" rx="6" ry="2.2" fill="rgba(0,0,0,0.22)"/>
          <path d="M14 36.5C14 36.5 2 22.8 2 14C2 7.37 7.37 2 14 2C20.63 2 26 7.37 26 14C26 22.8 14 36.5 14 36.5Z" fill="#EA4335"/>
          <circle cx="14" cy="14" r="5.2" fill="#B31412"/>
        </svg>
      </div>
      <span class="gmap-badge-left">Google Maps</span>
      <span class="gmap-badge-right">Buka di Maps</span>
    </div>
  `;
}
