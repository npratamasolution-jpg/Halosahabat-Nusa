# Panduan Setup Google Spreadsheet, Google Apps Script & GitHub Actions
## Halo Client Nusa

### 1. Pembuatan Google Spreadsheet & Pemasangan Apps Script
1. Buka Google Drive dan buat **Google Spreadsheet** baru dengan nama **`DB_Halo_Client_Nusa`**.
2. Klik menu **Extensions > Apps Script**.
3. Salin seluruh isi file `apps-script/Code.gs` ke editor `Code.gs` di Apps Script.
4. Aktifkan tampilan manifest (`Project Settings > Show "appsscript.json" manifest file in editor`), lalu salin isi `apps-script/appsscript.json`.
5. Simpan (`Ctrl+S`), pilih fungsi **`initDatabase`** pada dropdown fungsi di toolbar atas, lalu klik **Run**.
6. Berikan izin akses Spreadsheet dan pengiriman Email (`MailApp`) saat diminta Google.
   - Fungsi `initDatabase()` akan otomatis membuat 9 sheet beserta header kolom: `Users`, `Iklan_Slideshow`, `Katalog_AC`, `Maintenance_Records`, `Orders_Cleaning`, `Orders_Service`, `Orders_BongkarPasang`, `Orders_Unit_AC`, dan `Notifications`, serta membuat akun awal `admin` (default password: `AdminNusa2026!`, atau atur melalui Script Property `DEFAULT_ADMIN_PASSWORD` sebelum menjalankan `initDatabase()`).
7. Klik **Deploy > New deployment**:
   - **Select type:** Web app
   - **Execute as:** Me
   - **Who has access:** Anyone
8. Klik **Deploy**, salin **Web App URL** yang berakhiran `/exec`.

### 2. Pengaturan Token Keamanan (`API_TOKEN`) & Koneksi Aplikasi
1. Di editor **Apps Script** (`Project Settings > Script Properties`), tambahkan properti **`API_TOKEN`** dengan token API Anda agar hanya request resmi dari aplikasi yang diterima.
2. Di **AI Studio UI**, buka panel **Secrets** lalu tambahkan secret bernama **`GAS_API_TOKEN`** dengan nilai token yang sama (dan jika membangun APK lewat GitHub Actions, tambahkan **`GAS_API_TOKEN`** ke **Repository Settings > Secrets and variables > Actions**).
3. Aplikasi sudah dikonfigurasi dengan URL Web App default Anda dan juga dapat diubah kapan saja melalui menu **Pengaturan**.
4. Setelah terhubung, seluruh pendaftaran akun, pengiriman kode OTP email, reset password 5x gagal login, order jasa/unit AC, kartu maintenance, serta notifikasi Admin akan tersimpan rapi di Google Spreadsheet.

### 3. Menjalankan GitHub Actions & Mengunduh APK
1. Push repository ini ke GitHub (branch `main` atau branch lainnya).
2. Buka tab **Actions** di repository GitHub Anda.
3. Workflow **`Build Android APK - Halo Client Nusa`** (`.github/workflows/build-apk.yml`) akan otomatis berjalan pada setiap `push` / `pull_request` atau dapat dijalankan manual via **Run workflow**.
4. Setelah workflow selesai berstatus hijau (`Success`), buka run tersebut dan unduh artifact **`halo-client-nusa-debug-apk`** pada bagian **Artifacts** di bagian bawah halaman.
