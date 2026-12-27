# Halosahabat Nusa — Versi Web App

Folder ini berisi versi **Web App** (tanpa perlu proses build) dari aplikasi Android **Halosahabat Nusa**. Dapat dibuka langsung di browser desktop maupun HP (termasuk di-install sebagai PWA) dan terhubung ke backend **Google Apps Script + Google Spreadsheet** yang sama (`apps-script/Code.gs`).

## Cara Menjalankan di Komputer Lokal
Jalankan server statis dari folder `web/` (karena menggunakan ES Modules):

```bash
cd web
python3 -m http.server 8080
```

Lalu buka `http://localhost:8080` di browser.

## Cara Deploy Gratis ke Internet
1. **GitHub Pages** — Aktifkan di *Settings → Pages* dan arahkan ke folder `/web` (atau salin isi folder `web/` ke branch `gh-pages`).
2. **Netlify Drop / Vercel / Cloudflare Pages** — Cukup upload folder `web/` tanpa konfigurasi build tambahan.

## Catatan Koneksi API
- Aplikasi web mengirim request `POST` dengan `Content-Type: text/plain;charset=utf-8` agar lolos kebijakan CORS Google Apps Script Web App.
- Jika `API_TOKEN` diaktifkan pada Properties Google Apps Script, masukkan token tersebut di menu **Pengaturan → API Token**.
