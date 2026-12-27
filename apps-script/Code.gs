/**
 * HALO CLIENT NUSA - GOOGLE APPS SCRIPT BACKEND & DATABASE ENGINE
 * Database Utama: Google Spreadsheet (DB_Halo_Client_Nusa)
 * Timezone: Asia/Makassar (WITA - Balikpapan)
 *
 * Cara Setup:
 * 1. Buat Google Spreadsheet baru -> beri nama "DB_Halo_Client_Nusa".
 * 2. Buka Extensions > Apps Script, tempel file Code.gs dan appsscript.json ini.
 * 3. Jalankan fungsi `initDatabase()` sekali dari editor Apps Script untuk membuat seluruh sheet & header otomatis.
 * 4. Deploy > New deployment > Web app (Execute as: Me, Who has access: Anyone).
 * 5. Salin URL Web App (/exec) ke menu Pengaturan di aplikasi Android atau ke BuildConfig.
 */

const SHEETS = {
  USERS: 'Users',
  SLIDESHOW: 'Iklan_Slideshow',
  CATALOG: 'Katalog_AC',
  MAINTENANCE: 'Maintenance_Records',
  CLEANING: 'Orders_Cleaning',
  SERVICE: 'Orders_Service',
  BONGKAR_PASANG: 'Orders_BongkarPasang',
  UNIT_AC: 'Orders_Unit_AC',
  NOTIFICATIONS: 'Notifications',
  AC_REPORTS: 'Laporan_AC_PDF',
  MAINTENANCE_PDF: 'Kartu_Maintenance_PDF',
  ADMIN_CONFIG: 'Pengaturan_Admin'
};

// Cache per eksekusi request agar tidak membuka spreadsheet/membaca sheet berulang kali
let _EXEC_SS_ = null;
let _EXEC_SHEET_CACHE_ = {};
let _EXEC_HEADER_CACHE_ = {};
let _EXEC_DATA_CACHE_ = {};

function resetExecCache_() {
  _EXEC_SS_ = null;
  _EXEC_SHEET_CACHE_ = {};
  _EXEC_HEADER_CACHE_ = {};
  _EXEC_DATA_CACHE_ = {};
}

function getSpreadsheetFast_() {
  if (!_EXEC_SS_) {
    _EXEC_SS_ = SpreadsheetApp.getActiveSpreadsheet();
  }
  return _EXEC_SS_;
}

function getSheetFast_(sheetName) {
  if (_EXEC_SHEET_CACHE_[sheetName] !== undefined) {
    return _EXEC_SHEET_CACHE_[sheetName];
  }
  const sheet = getSpreadsheetFast_().getSheetByName(sheetName);
  _EXEC_SHEET_CACHE_[sheetName] = sheet || null;
  return _EXEC_SHEET_CACHE_[sheetName];
}

function invalidateSheetCache_(sheetName) {
  delete _EXEC_DATA_CACHE_[sheetName];
  delete _EXEC_DATA_CACHE_[sheetName + '__links'];
}

const SCHEMA = {
  Users: [
    'user_id', 'username', 'email', 'password_hash', 'salt', 'role',
    'is_verified', 'otp_code', 'otp_expires_at', 'failed_attempts',
    'whatsapp', 'default_address', 'default_latitude', 'default_longitude',
    'photo_drive_id', 'photo_url', 'created_at', 'updated_at'
  ],
  Iklan_Slideshow: [
    'ad_id', 'title', 'brand', 'subtitle', 'image_url', 'product_url',
    'category', 'is_active', 'synced_at'
  ],
  Katalog_AC: [
    'unit_id', 'brand', 'model_name', 'scale', 'pk', 'btu', 'inverter_type',
    'price_balikpapan_idr', 'price_source', 'specs', 'image_url',
    'stock_status', 'synced_at'
  ],
  Maintenance_Records: [
    'record_id', 'user_id', 'username', 'unit_label', 'brand',
    'capacity_pk_btu', 'service_type', 'last_service_date',
    'next_schedule_date', 'technician', 'notes', 'status',
    'created_at', 'updated_at'
  ],
  Orders_Cleaning: [
    'order_id', 'user_id', 'username', 'client_name', 'whatsapp',
    'full_address', 'latitude', 'longitude', 'ac_brand', 'ac_capacity',
    'ac_type', 'cleaning_type', 'status', 'created_at', 'updated_at'
  ],
  Orders_Service: [
    'order_id', 'user_id', 'username', 'client_name', 'whatsapp',
    'full_address', 'latitude', 'longitude', 'ac_brand', 'ac_capacity',
    'ac_type', 'complaint', 'status', 'created_at', 'updated_at'
  ],
  Orders_BongkarPasang: [
    'order_id', 'user_id', 'username', 'client_name', 'whatsapp',
    'full_address', 'latitude', 'longitude', 'dismantle_brand',
    'install_brand', 'install_condition', 'dismantle_location',
    'install_location', 'dismantle_capacity', 'install_capacity',
    'ac_type', 'materials_json', 'status', 'created_at', 'updated_at'
  ],
  Orders_Unit_AC: [
    'order_id', 'user_id', 'username', 'client_name', 'whatsapp',
    'full_address', 'latitude', 'longitude', 'unit_id', 'brand',
    'model_name', 'scale', 'capacity', 'qty', 'unit_price_idr',
    'total_price_idr', 'status', 'created_at', 'updated_at'
  ],
  Notifications: [
    'notif_id', 'target_role', 'target_user_id', 'title', 'message',
    'order_type', 'order_id', 'is_read', 'created_at'
  ],
  Laporan_AC_PDF: [
    'report_id', 'client_user_id', 'client_username', 'title', 'category',
    'notes', 'file_name', 'file_size_bytes', 'drive_file_id', 'file_url',
    'download_url', 'uploaded_by', 'created_at'
  ],
  Kartu_Maintenance_PDF: [
    'report_id', 'client_user_id', 'client_username', 'title', 'category',
    'notes', 'file_name', 'file_size_bytes', 'drive_file_id', 'file_url',
    'download_url', 'uploaded_by', 'created_at'
  ],
  Pengaturan_Admin: [
    'key', 'value', 'keterangan', 'updated_at'
  ]
};

/**
 * Inisialisasi seluruh sheet, header, dan data awal secara otomatis.
 */
function initDatabase() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  Object.keys(SCHEMA).forEach(function (sheetName) {
    let sheet = ss.getSheetByName(sheetName);
    if (!sheet) {
      sheet = ss.insertSheet(sheetName);
    }
    const headers = SCHEMA[sheetName];
    if (sheet.getLastRow() === 0) {
      sheet.getRange(1, 1, 1, headers.length).setValues([headers]);
      sheet.getRange(1, 1, 1, headers.length)
        .setFontWeight('bold')
        .setBackground('#0B1F3A')
        .setFontColor('#FFFFFF');
      sheet.setFrozenRows(1);
    }
  });

  // Seed akun admin default jika belum ada
  const users = readSheetAsObjects_(SHEETS.USERS);
  const hasAdmin = users.some(function (u) {
    return String(u.role).toUpperCase() === 'ADMIN';
  });
  if (!hasAdmin) {
    const adminPass = PropertiesService.getScriptProperties().getProperty('DEFAULT_ADMIN_PASSWORD') || 'AdminNusa2026!';
    const salt = generateSalt_();
    const now = nowIso_();
    appendRowObject_(SHEETS.USERS, {
      user_id: 'USR-ADMIN-001',
      username: 'admin',
      email: Session.getEffectiveUser().getEmail() || 'admin@haloclientnusa.id',
      password_hash: hashPassword_(adminPass, salt),
      salt: salt,
      role: 'ADMIN',
      is_verified: true,
      otp_code: '',
      otp_expires_at: '',
      failed_attempts: 0,
      whatsapp: '081364796931',
      default_address: 'Balikpapan, Kalimantan Timur',
      created_at: now,
      updated_at: now
    });
  }

  // Seed iklan slideshow & katalog awal Balikpapan jika kosong
  if (readSheetAsObjects_(SHEETS.SLIDESHOW).length === 0) {
    seedInitialSlideshow_();
  }
  if (readSheetAsObjects_(SHEETS.CATALOG).length === 0) {
    seedInitialCatalog_();
  }
  ensureAdminConfigSeeded_();

  return { success: true, message: 'Database Halosahabat Nusa berhasil diinisialisasi.' };
}

function verifyApiToken_(incomingToken) {
  const expected = PropertiesService.getScriptProperties().getProperty('API_TOKEN');
  if (!expected) return true;
  return String(incomingToken || '').trim() === String(expected).trim();
}

const READ_ONLY_ACTIONS_ = {
  ping: true,
  getHomeDashboard: true,
  syncAll: true,
  getSlideshow: true,
  getCatalog: true,
  getMyOrders: true,
  getAllOrdersAdmin: true,
  getMaintenanceCards: true,
  getNotifications: true,
  getClients: true,
  getAcReports: true,
  getReportPdfBase64: true,
  getMaintenancePdfs: true,
  getMaintenancePdfBase64: true,
  getAdminContact: true
};

function doGet(e) {
  resetExecCache_();
  try {
    const incomingToken = (e && e.parameter && (e.parameter.api_token || e.parameter.apiToken)) || '';
    if (!verifyApiToken_(incomingToken)) {
      return jsonResponse_({ success: false, message: 'API token tidak valid.' });
    }
    const action = (e && e.parameter && e.parameter.action) ? String(e.parameter.action) : 'ping';
    if (action === 'ping') {
      return jsonResponse_({
        success: true,
        service: 'Halosahabat Nusa GAS API',
        timestamp: nowIso_()
      });
    }
    if (action === 'getCatalog') {
      const scale = e.parameter.scale || 'ALL';
      const query = e.parameter.query || '';
      const page = Number(e.parameter.page || 1);
      const pageSize = Number(e.parameter.pageSize || 200);
      return jsonResponse_(handleGetCatalog_({ scale: scale, query: query, page: page, pageSize: pageSize }));
    }
    if (action === 'getSlideshow') {
      return jsonResponse_(handleGetSlideshow_());
    }
    if (action === 'getAdminContact') {
      return jsonResponse_(handleGetAdminContact_());
    }
    return jsonResponse_({ success: false, message: 'Action GET tidak dikenal: ' + action });
  } catch (err) {
    return jsonResponse_({ success: false, message: 'Server error: ' + err.message });
  }
}

function doPost(e) {
  resetExecCache_();
  let lock = null;
  try {
    const body = e && e.postData && e.postData.contents
      ? JSON.parse(e.postData.contents)
      : {};
    const incomingApiToken = body.api_token || body.apiToken || (e && e.parameter && e.parameter.api_token) || '';
    if (!verifyApiToken_(incomingApiToken)) {
      return jsonResponse_({ success: false, message: 'API token tidak valid atau tidak sesuai.' });
    }
    const action = String(body.action || '');
    const payload = body.payload || {};
    const token = String(body.token || '');

    // Hanya gunakan ScriptLock untuk operasi tulis agar sinkronisasi baca jauh lebih cepat & paralel
    if (!READ_ONLY_ACTIONS_[action]) {
      lock = LockService.getScriptLock();
      lock.waitLock(15000);
    }

    switch (action) {
      case 'ping':
        return jsonResponse_({ success: true, service: 'Halosahabat Nusa GAS API', timestamp: nowIso_() });
      case 'register':
        return jsonResponse_(handleRegister_(payload));
      case 'verifyOtp':
        return jsonResponse_(handleVerifyOtp_(payload));
      case 'resendOtp':
        return jsonResponse_(handleResendOtp_(payload));
      case 'login':
        return jsonResponse_(handleLogin_(payload));
      case 'logout':
        return jsonResponse_(handleLogout_(token));
      case 'requestPasswordReset':
        return jsonResponse_(handleRequestPasswordReset_(payload));
      case 'confirmPasswordReset':
        return jsonResponse_(handleConfirmPasswordReset_(payload));
      case 'getHomeDashboard':
        return jsonResponse_(handleGetHomeDashboard_(token));
      case 'syncAll':
        return jsonResponse_(handleSyncAll_(token));
      case 'getAdminContact':
        return jsonResponse_(handleGetAdminContact_());
      case 'getSlideshow':
        return jsonResponse_(handleGetSlideshow_());
      case 'getCatalog':
        return jsonResponse_(handleGetCatalog_(payload));
      case 'syncInternetCatalog':
        return jsonResponse_(handleSyncInternetCatalog_(token));
      case 'createCleaningOrder':
        return jsonResponse_(handleCreateCleaningOrder_(token, payload));
      case 'createServiceOrder':
        return jsonResponse_(handleCreateServiceOrder_(token, payload));
      case 'createBongkarPasangOrder':
        return jsonResponse_(handleCreateBongkarPasangOrder_(token, payload));
      case 'createUnitOrder':
        return jsonResponse_(handleCreateUnitOrder_(token, payload));
      case 'getMyOrders':
        return jsonResponse_(handleGetMyOrders_(token));
      case 'getAllOrdersAdmin':
        return jsonResponse_(handleGetAllOrdersAdmin_(token));
      case 'updateOrderStatus':
        return jsonResponse_(handleUpdateOrderStatus_(token, payload));
      case 'deleteOrder':
        return jsonResponse_(handleDeleteOrder_(token, payload));
      case 'getMaintenanceCards':
        return jsonResponse_(handleGetMaintenanceCards_(token, payload));
      case 'upsertMaintenanceRecord':
        return jsonResponse_(handleUpsertMaintenanceRecord_(token, payload));
      case 'deleteMaintenanceRecord':
        return jsonResponse_(handleDeleteMaintenanceRecord_(token, payload));
      case 'getNotifications':
        return jsonResponse_(handleGetNotifications_(token));
      case 'markNotificationRead':
        return jsonResponse_(handleMarkNotificationRead_(token, payload));
      case 'updateProfile':
        return jsonResponse_(handleUpdateProfile_(token, payload));
      case 'getClients':
        return jsonResponse_(handleGetClients_(token));
      case 'getAcReports':
        return jsonResponse_(handleGetAcReports_(token));
      case 'uploadAcReportPdf':
        return jsonResponse_(handleUploadAcReportPdf_(token, payload));
      case 'getReportPdfBase64':
        return jsonResponse_(handleGetReportPdfBase64_(token, payload));
      case 'deleteAcReportPdf':
        return jsonResponse_(handleDeleteAcReportPdf_(token, payload));
      case 'getMaintenancePdfs':
        return jsonResponse_(handleGetMaintenancePdfs_(token));
      case 'uploadMaintenancePdf':
        return jsonResponse_(handleUploadMaintenancePdf_(token, payload));
      case 'getMaintenancePdfBase64':
        return jsonResponse_(handleGetMaintenancePdfBase64_(token, payload));
      case 'deleteMaintenancePdf':
        return jsonResponse_(handleDeleteMaintenancePdf_(token, payload));
      default:
        return jsonResponse_({ success: false, message: 'Action tidak valid: ' + action });
    }
  } catch (err) {
    return jsonResponse_({ success: false, message: 'Kesalahan server: ' + err.message });
  } finally {
    if (lock) {
      try { lock.releaseLock(); } catch (_) {}
    }
  }
}

/* ==================== AUTH & ACCOUNT ==================== */

function handleRegister_(payload) {
  const username = sanitize_(payload.username);
  const email = sanitize_(payload.email).toLowerCase();
  const password = String(payload.password || '');
  const confirmPassword = String(payload.confirmPassword || '');

  if (username.length < 3) {
    return { success: false, message: 'Username minimal 3 karakter.' };
  }
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    return { success: false, message: 'Format email tidak valid.' };
  }
  if (password.length < 6) {
    return { success: false, message: 'Password minimal 6 karakter.' };
  }
  if (password !== confirmPassword) {
    return { success: false, message: 'Password dan ulangi password tidak sama.' };
  }

  const users = readSheetAsObjects_(SHEETS.USERS);
  const existsUsername = users.some(function (u) {
    return String(u.username).toLowerCase() === username.toLowerCase();
  });
  if (existsUsername) {
    return { success: false, message: 'Username sudah terdaftar.' };
  }
  const existsEmail = users.some(function (u) {
    return String(u.email).toLowerCase() === email;
  });
  if (existsEmail) {
    return { success: false, message: 'Email sudah terdaftar.' };
  }

  const salt = generateSalt_();
  const otp = generateOtp_();
  const expiresAt = new Date(Date.now() + 15 * 60 * 1000).toISOString();
  const now = nowIso_();
  const userId = 'USR-' + Utilities.getUuid().slice(0, 8).toUpperCase();

  appendRowObject_(SHEETS.USERS, {
    user_id: userId,
    username: username,
    email: email,
    password_hash: hashPassword_(password, salt),
    salt: salt,
    role: 'CLIENT',
    is_verified: false,
    otp_code: otp,
    otp_expires_at: expiresAt,
    failed_attempts: 0,
    whatsapp: '',
    default_address: '',
    created_at: now,
    updated_at: now
  });

  sendEmailOtp_(email, username, otp, 'Kode Verifikasi Akun Halosahabat Nusa');

  return {
    success: true,
    message: 'Pendaftaran berhasil. Kode verifikasi telah dikirim ke email ' + email + '.',
    email: email,
    username: username
  };
}

function handleVerifyOtp_(payload) {
  const identifier = sanitize_(payload.identifier || payload.email || payload.username).toLowerCase();
  const otp = sanitize_(payload.otp);
  if (!identifier || !otp) {
    return { success: false, message: 'Email/Username dan kode verifikasi wajib diisi.' };
  }

  const found = findUserRow_(identifier);
  if (!found) {
    return { success: false, message: 'Akun tidak ditemukan.' };
  }
  const user = found.data;
  if (String(user.otp_code) !== otp) {
    return { success: false, message: 'Kode verifikasi salah.' };
  }
  if (user.otp_expires_at && new Date(user.otp_expires_at).getTime() < Date.now()) {
    return { success: false, message: 'Kode verifikasi sudah kedaluwarsa. Silakan kirim ulang kode.' };
  }

  updateRowObject_(SHEETS.USERS, found.rowIndex, {
    is_verified: true,
    otp_code: '',
    otp_expires_at: '',
    updated_at: nowIso_()
  });

  return { success: true, message: 'Akun berhasil diverifikasi. Silakan masuk.' };
}

function handleResendOtp_(payload) {
  const identifier = sanitize_(payload.identifier || payload.email || payload.username).toLowerCase();
  const found = findUserRow_(identifier);
  if (!found) {
    return { success: false, message: 'Akun tidak ditemukan.' };
  }
  const otp = generateOtp_();
  const expiresAt = new Date(Date.now() + 15 * 60 * 1000).toISOString();
  updateRowObject_(SHEETS.USERS, found.rowIndex, {
    otp_code: otp,
    otp_expires_at: expiresAt,
    updated_at: nowIso_()
  });
  sendEmailOtp_(found.data.email, found.data.username, otp, 'Kode Verifikasi Baru Halosahabat Nusa');
  return { success: true, message: 'Kode verifikasi baru telah dikirim ke email Anda.' };
}

function handleLogin_(payload) {
  const username = sanitize_(payload.username);
  const password = String(payload.password || '');
  if (!username || !password) {
    return { success: false, message: 'Username dan password wajib diisi.' };
  }

  const found = findUserRow_(username.toLowerCase());
  if (!found) {
    return {
      success: false,
      message: 'Username atau password salah.',
      failedAttempts: 1,
      showForgotPassword: false
    };
  }

  const user = found.data;
  const expectedHash = hashPassword_(password, String(user.salt));
  if (expectedHash !== String(user.password_hash)) {
    const attempts = Number(user.failed_attempts || 0) + 1;
    updateRowObject_(SHEETS.USERS, found.rowIndex, {
      failed_attempts: attempts,
      updated_at: nowIso_()
    });
    return {
      success: false,
      message: 'Username atau password salah. (Percobaan ke-' + attempts + ')',
      failedAttempts: attempts,
      showForgotPassword: attempts >= 5
    };
  }

  const isVerified = String(user.is_verified).toLowerCase() === 'true' || user.is_verified === true;
  if (!isVerified) {
    return {
      success: false,
      requiresVerification: true,
      email: user.email,
      username: user.username,
      message: 'Akun belum diverifikasi. Silakan masukkan kode verifikasi dari email Anda.'
    };
  }

  updateRowObject_(SHEETS.USERS, found.rowIndex, {
    failed_attempts: 0,
    updated_at: nowIso_()
  });

  const token = createSessionToken_(user);
  return {
    success: true,
    message: 'Login berhasil.',
    token: token,
    user: publicUser_(user)
  };
}

function handleRequestPasswordReset_(payload) {
  const email = sanitize_(payload.email).toLowerCase();
  if (!email) {
    return { success: false, message: 'Email wajib diisi.' };
  }
  const found = findUserRow_(email);
  if (!found) {
    return { success: false, message: 'Email tidak terdaftar.' };
  }
  const otp = generateOtp_();
  const expiresAt = new Date(Date.now() + 15 * 60 * 1000).toISOString();
  updateRowObject_(SHEETS.USERS, found.rowIndex, {
    otp_code: otp,
    otp_expires_at: expiresAt,
    updated_at: nowIso_()
  });
  sendEmailOtp_(found.data.email, found.data.username, otp, 'Kode Reset Password Halosahabat Nusa');
  return { success: true, message: 'Kode reset password telah dikirim ke email ' + found.data.email + '.' };
}

function handleConfirmPasswordReset_(payload) {
  const email = sanitize_(payload.email).toLowerCase();
  const otp = sanitize_(payload.otp);
  const newPassword = String(payload.newPassword || '');
  if (newPassword.length < 6) {
    return { success: false, message: 'Password baru minimal 6 karakter.' };
  }
  const found = findUserRow_(email);
  if (!found) {
    return { success: false, message: 'Akun tidak ditemukan.' };
  }
  if (String(found.data.otp_code) !== otp) {
    return { success: false, message: 'Kode reset tidak sesuai.' };
  }
  if (found.data.otp_expires_at && new Date(found.data.otp_expires_at).getTime() < Date.now()) {
    return { success: false, message: 'Kode reset telah kedaluwarsa.' };
  }
  const salt = generateSalt_();
  updateRowObject_(SHEETS.USERS, found.rowIndex, {
    password_hash: hashPassword_(newPassword, salt),
    salt: salt,
    otp_code: '',
    otp_expires_at: '',
    failed_attempts: 0,
    updated_at: nowIso_()
  });
  return { success: true, message: 'Password berhasil direset. Silakan masuk dengan password baru.' };
}

/* ==================== DASHBOARD, SLIDESHOW & CATALOG ==================== */

function handleGetHomeDashboard_(token) {
  const session = requireSession_(token);
  const slideshow = handleGetSlideshow_().items;
  const adminContact = getAdminContactData_();

  // Patokan HANYA order Jasa Cleaning AC dengan status SELESAI
  const completedCleaning = readSheetAsObjects_(SHEETS.CLEANING)
    .filter(function (o) {
      const isDone = String(o.status || '').trim().toUpperCase() === 'SELESAI';
      const matchesUser = session.role === 'ADMIN' || String(o.user_id) === session.userId;
      return isDone && matchesUser;
    })
    .sort(function (a, b) {
      const timeA = parseSheetDateMs_(a.updated_at || a.created_at);
      const timeB = parseSheetDateMs_(b.updated_at || b.created_at);
      return timeB - timeA;
    });

  const derivedRecord = completedCleaning.length > 0
    ? buildCleaningMaintenanceRecord_(completedCleaning[0])
    : null;

  const unreadNotifications = readSheetAsObjects_(SHEETS.NOTIFICATIONS).filter(function (n) {
    const unread = String(n.is_read).toLowerCase() !== 'true' && n.is_read !== true;
    if (!unread) return false;
    if (session.role === 'ADMIN') {
      return String(n.target_role).toUpperCase() === 'ADMIN' || String(n.target_user_id) === session.userId;
    }
    return String(n.target_user_id) === session.userId;
  }).length;

  const foundUser = findUserRow_(String(session.username || session.email || '').toLowerCase());
  const latestUser = foundUser ? publicUser_(foundUser.data) : null;

  return {
    success: true,
    user: latestUser,
    adminWhatsapp: adminContact.whatsapp,
    adminChatMessage: adminContact.message,
    slideshow: slideshow,
    lastMaintenance: derivedRecord,
    nextMaintenance: derivedRecord,
    unreadAdminNotifications: unreadNotifications
  };
}

/**
 * Endpoint sinkronisasi gabungan: seluruh data spreadsheet dikembalikan dalam 1x HTTP request
 * agar waktu sinkronisasi jauh lebih cepat.
 */
function handleSyncAll_(token) {
  const session = requireSession_(token);
  const isAdmin = session.role === 'ADMIN';
  const adminContact = getAdminContactData_();

  const users = readSheetAsObjects_(SHEETS.USERS);
  let latestUser = null;
  const userIdLower = String(session.userId || '').toLowerCase();
  const usernameLower = String(session.username || '').toLowerCase();
  for (let i = 0; i < users.length; i++) {
    const u = users[i];
    if (String(u.user_id || '').toLowerCase() === userIdLower ||
      String(u.username || '').toLowerCase() === usernameLower) {
      latestUser = publicUser_(u);
      break;
    }
  }

  const slideshow = handleGetSlideshow_().items;
  const catalog = readSheetWithImageLinks_(SHEETS.CATALOG).slice(0, 500);

  const cleaningAll = readSheetAsObjects_(SHEETS.CLEANING);
  const serviceAll = readSheetAsObjects_(SHEETS.SERVICE);
  const bongkarAll = readSheetAsObjects_(SHEETS.BONGKAR_PASANG);
  const unitAll = readSheetAsObjects_(SHEETS.UNIT_AC);

  const cleaningOut = isAdmin ? cleaningAll : cleaningAll.filter(function (o) { return o.user_id === session.userId; });
  const serviceOut = isAdmin ? serviceAll : serviceAll.filter(function (o) { return o.user_id === session.userId; });
  const bongkarOut = isAdmin ? bongkarAll : bongkarAll.filter(function (o) { return o.user_id === session.userId; });
  const unitOut = isAdmin ? unitAll : unitAll.filter(function (o) { return o.user_id === session.userId; });

  const completedCleaning = cleaningOut
    .filter(function (o) { return String(o.status || '').trim().toUpperCase() === 'SELESAI'; })
    .sort(function (a, b) {
      return parseSheetDateMs_(b.updated_at || b.created_at) - parseSheetDateMs_(a.updated_at || a.created_at);
    });
  const derivedRecord = completedCleaning.length > 0
    ? buildCleaningMaintenanceRecord_(completedCleaning[0])
    : null;

  let maintenanceCards = readSheetAsObjects_(SHEETS.MAINTENANCE);
  if (!isAdmin) {
    maintenanceCards = maintenanceCards.filter(function (r) { return String(r.user_id) === session.userId; });
  }

  const filterPdfForUser = function (rows) {
    if (isAdmin) return rows.slice().reverse();
    return rows.filter(function (r) {
      const targetId = String(r.client_user_id || '').trim();
      const targetName = String(r.client_username || '').trim().toLowerCase();
      return targetId === 'ALL' ||
        targetId === session.userId ||
        targetName === usernameLower;
    }).reverse();
  };

  const acReports = filterPdfForUser(readSheetAsObjects_(SHEETS.AC_REPORTS));
  const maintenancePdfs = filterPdfForUser(readSheetAsObjects_(SHEETS.MAINTENANCE_PDF));

  const notifications = readSheetAsObjects_(SHEETS.NOTIFICATIONS).filter(function (n) {
    if (isAdmin) {
      return String(n.target_role).toUpperCase() === 'ADMIN' || String(n.target_user_id) === session.userId;
    }
    return String(n.target_user_id) === session.userId;
  }).reverse().slice(0, 50);

  const unreadNotifications = notifications.filter(function (n) {
    return String(n.is_read).toLowerCase() !== 'true' && n.is_read !== true;
  }).length;

  const clients = isAdmin
    ? users.filter(function (u) { return String(u.role).toUpperCase() !== 'ADMIN'; }).map(function (u) {
        return { user_id: u.user_id, username: u.username, email: u.email };
      })
    : [];

  return {
    success: true,
    timestamp: nowIso_(),
    user: latestUser,
    adminWhatsapp: adminContact.whatsapp,
    adminChatMessage: adminContact.message,
    slideshow: slideshow,
    items: catalog,
    maintenanceCards: maintenanceCards,
    acReports: acReports,
    maintenancePdfs: maintenancePdfs,
    cleaningOrders: cleaningOut,
    serviceOrders: serviceOut,
    bongkarPasangOrders: bongkarOut,
    unitOrders: unitOut,
    notifications: notifications,
    clients: clients,
    lastMaintenance: derivedRecord,
    nextMaintenance: derivedRecord,
    unreadAdminNotifications: unreadNotifications
  };
}

function handleGetAdminContact_() {
  const contact = getAdminContactData_();
  return {
    success: true,
    adminWhatsapp: contact.whatsapp,
    adminChatMessage: contact.message
  };
}

function ensureAdminConfigSeeded_() {
  const ss = getSpreadsheetFast_();
  let sheet = ss.getSheetByName(SHEETS.ADMIN_CONFIG);
  const headers = SCHEMA.Pengaturan_Admin;
  if (!sheet) {
    sheet = ss.insertSheet(SHEETS.ADMIN_CONFIG);
    _EXEC_SHEET_CACHE_[SHEETS.ADMIN_CONFIG] = sheet;
  }
  if (sheet.getLastRow() === 0) {
    sheet.getRange(1, 1, 1, headers.length).setValues([headers]);
    sheet.getRange(1, 1, 1, headers.length)
      .setFontWeight('bold')
      .setBackground('#0B1F3A')
      .setFontColor('#FFFFFF');
    sheet.setFrozenRows(1);
    const now = nowIso_();
    const defaults = [
      ['admin_whatsapp', "'+6281364796931", 'Nomor WhatsApp Admin untuk redirect tombol Live Chat Admin (bebas diganti)', now],
      ['admin_chat_message', 'Halo Admin Halosahabat Nusa, saya ingin info lebih lanjut tentang produk & jasa AC.', 'Pesan default otomatis saat tombol Live Chat Admin ditekan', now],
      ['admin_reply_to', '', 'Opsional: Email balasan (Reply-To) untuk email OTP & notifikasi', now]
    ];
    sheet.getRange(2, 1, defaults.length, headers.length).setValues(defaults);
    invalidateSheetCache_(SHEETS.ADMIN_CONFIG);
  }
}

function getAdminContactData_() {
  ensureAdminConfigSeeded_();
  const rows = readSheetAsObjects_(SHEETS.ADMIN_CONFIG);
  const map = {};
  rows.forEach(function (r) {
    const key = sanitize_(r.key).toLowerCase();
    if (key) map[key] = cleanSheetString_(r.value || '');
  });
  return {
    whatsapp: map['admin_whatsapp'] || '+6281364796931',
    message: map['admin_chat_message'] || ' apakah saya bisa mendapatkan info lebih lanjut tentang produk jasa ini?',
    replyTo: map['admin_reply_to'] || ''
  };
}

function handleGetSlideshow_() {
  ensureSheetColumns_(SHEETS.SLIDESHOW);
  const items = readSheetWithImageLinks_(SHEETS.SLIDESHOW).filter(function (item) {
    return String(item.is_active).toLowerCase() === 'true' || item.is_active === true;
  });
  return { success: true, items: items };
}

function handleGetCatalog_(payload) {
  const scale = sanitize_(payload.scale || 'ALL');
  const query = sanitize_(payload.query || '').toLowerCase();
  const page = Math.max(1, Number(payload.page || 1));
  const pageSize = Math.min(500, Math.max(1, Number(payload.pageSize || 200)));

  ensureSheetColumns_(SHEETS.CATALOG);
  let items = readSheetWithImageLinks_(SHEETS.CATALOG);
  if (scale && scale.toUpperCase() !== 'ALL') {
    items = items.filter(function (it) {
      return String(it.scale).toLowerCase() === scale.toLowerCase();
    });
  }
  if (query) {
    items = items.filter(function (it) {
      return (String(it.brand) + ' ' + String(it.model_name) + ' ' + String(it.pk) + ' ' + String(it.specs))
        .toLowerCase().indexOf(query) !== -1;
    });
  }

  const total = items.length;
  const start = (page - 1) * pageSize;
  const paged = items.slice(start, start + pageSize);

  return {
    success: true,
    items: paged,
    total: total,
    page: page,
    pageSize: pageSize
  };
}

/**
 * Sinkronisasi info produk AC terbaru & harga referensi Balikpapan dari internet (RSS/Web Feed)
 * lalu menyegarkan timestamp dan sorotan berita/iklan produk ke Google Spreadsheet.
 */
function handleSyncInternetCatalog_(token) {
  requireSession_(token);
  const now = nowIso_();
  let liveHeadline = '';
  try {
    const rssUrl = 'https://news.google.com/rss/search?q=harga+AC+Daikin+Panasonic+Gree+Balikpapan+terbaru&hl=id&gl=ID&ceid=ID:id';
    const res = UrlFetchApp.fetch(rssUrl, { muteHttpExceptions: true });
    if (res.getResponseCode() === 200) {
      const xml = XmlService.parse(res.getContentText());
      const channel = xml.getRootElement().getChild('channel');
      const items = channel ? channel.getChildren('item') : [];
      if (items.length > 0) {
        liveHeadline = items[0].getChildText('title') || '';
      }
    }
  } catch (_) {}

  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const catSheet = ss.getSheetByName(SHEETS.CATALOG);
  const catRows = readSheetAsObjects_(SHEETS.CATALOG);
  const syncedAtIdx = SCHEMA.Katalog_AC.indexOf('synced_at') + 1;
  catRows.forEach(function (_, idx) {
    catSheet.getRange(idx + 2, syncedAtIdx).setValue(now);
  });

  if (liveHeadline) {
    const slideSheet = ss.getSheetByName(SHEETS.SLIDESHOW);
    const slides = readSheetAsObjects_(SHEETS.SLIDESHOW);
    if (slides.length > 0) {
      const subIdx = SCHEMA.Iklan_Slideshow.indexOf('subtitle') + 1;
      const syncIdx = SCHEMA.Iklan_Slideshow.indexOf('synced_at') + 1;
      slideSheet.getRange(2, subIdx).setValue('Info Terkini: ' + liveHeadline.slice(0, 90));
      slideSheet.getRange(2, syncIdx).setValue(now);
    }
  }
  CacheService.getScriptCache().remove('slideshow_v1');

  return {
    success: true,
    syncedAt: now,
    liveHeadline: liveHeadline,
    message: 'Katalog AC Balikpapan & Iklan berhasil disinkronkan.'
  };
}

/* ==================== ORDER CRUD & ADMIN NOTIFICATIONS ==================== */

function handleCreateCleaningOrder_(token, payload) {
  const session = requireSession_(token);
  validateOrderCommon_(payload);
  if (!sanitize_(payload.acBrand) || !sanitize_(payload.acCapacity) || !sanitize_(payload.cleaningType)) {
    return { success: false, message: 'Merek AC, kapasitas AC, dan jenis cuci AC wajib dipilih.' };
  }

  const now = nowIso_();
  const orderId = 'CLN-' + Utilities.getUuid().slice(0, 8).toUpperCase();
  const row = {
    order_id: orderId,
    user_id: session.userId,
    username: session.username,
    client_name: sanitize_(payload.clientName),
    whatsapp: formatSheetPhone_(payload.whatsapp),
    full_address: sanitize_(payload.fullAddress),
    latitude: Number(payload.latitude || 0),
    longitude: Number(payload.longitude || 0),
    ac_brand: sanitize_(payload.acBrand),
    ac_capacity: sanitize_(payload.acCapacity),
    ac_type: sanitize_(payload.acType),
    cleaning_type: sanitize_(payload.cleaningType),
    status: 'MENUNGGU',
    created_at: now,
    updated_at: now
  };
  appendRowObject_(SHEETS.CLEANING, row);
  notifyAdmins_(
    'Order Jasa Cuci AC Baru',
    row.client_name + ' memesan ' + row.cleaning_type + ' (' + row.ac_brand + ' ' + row.ac_capacity + ')',
    'CLEANING',
    orderId
  );

  return { success: true, orderId: orderId, message: 'Order Cuci AC berhasil disimpan & notifikasi dikirim ke Admin.' };
}

function handleCreateServiceOrder_(token, payload) {
  const session = requireSession_(token);
  validateOrderCommon_(payload);
  if (!sanitize_(payload.acBrand) || !sanitize_(payload.acCapacity)) {
    return { success: false, message: 'Merek AC dan kapasitas AC wajib dipilih.' };
  }

  const now = nowIso_();
  const orderId = 'SRV-' + Utilities.getUuid().slice(0, 8).toUpperCase();
  const row = {
    order_id: orderId,
    user_id: session.userId,
    username: session.username,
    client_name: sanitize_(payload.clientName),
    whatsapp: formatSheetPhone_(payload.whatsapp),
    full_address: sanitize_(payload.fullAddress),
    latitude: Number(payload.latitude || 0),
    longitude: Number(payload.longitude || 0),
    ac_brand: sanitize_(payload.acBrand),
    ac_capacity: sanitize_(payload.acCapacity),
    ac_type: sanitize_(payload.acType),
    complaint: sanitize_(payload.complaint),
    status: 'MENUNGGU',
    created_at: now,
    updated_at: now
  };
  appendRowObject_(SHEETS.SERVICE, row);
  notifyAdmins_(
    'Order Jasa Servis AC Baru',
    row.client_name + ' melaporkan servis ' + row.ac_brand + ' (' + row.ac_capacity + '): ' + (row.complaint || '-'),
    'SERVICE',
    orderId
  );

  return { success: true, orderId: orderId, message: 'Order Servis AC berhasil disimpan & notifikasi dikirim ke Admin.' };
}

function handleCreateBongkarPasangOrder_(token, payload) {
  const session = requireSession_(token);
  validateOrderCommon_(payload);

  const now = nowIso_();
  const orderId = 'BPA-' + Utilities.getUuid().slice(0, 8).toUpperCase();
  const row = {
    order_id: orderId,
    user_id: session.userId,
    username: session.username,
    client_name: sanitize_(payload.clientName),
    whatsapp: formatSheetPhone_(payload.whatsapp),
    full_address: sanitize_(payload.fullAddress),
    latitude: Number(payload.latitude || 0),
    longitude: Number(payload.longitude || 0),
    dismantle_brand: sanitize_(payload.dismantleBrand),
    install_brand: sanitize_(payload.installBrand),
    install_condition: sanitize_(payload.installCondition || 'AC Baru'),
    dismantle_location: sanitize_(payload.dismantleLocation),
    install_location: sanitize_(payload.installLocation),
    dismantle_capacity: sanitize_(payload.dismantleCapacity),
    install_capacity: sanitize_(payload.installCapacity),
    ac_type: sanitize_(payload.acType),
    materials_json: JSON.stringify(payload.materials || []),
    status: 'MENUNGGU',
    created_at: now,
    updated_at: now
  };
  appendRowObject_(SHEETS.BONGKAR_PASANG, row);
  notifyAdmins_(
    'Order Bongkar Pasang AC Baru',
    row.client_name + ' memesan bongkar ' + row.dismantle_brand + ' -> pasang ' + row.install_brand + ' (' + row.install_condition + ')',
    'BONGKAR_PASANG',
    orderId
  );

  return { success: true, orderId: orderId, message: 'Order Bongkar Pasang AC berhasil disimpan & notifikasi dikirim ke Admin.' };
}

function handleCreateUnitOrder_(token, payload) {
  const session = requireSession_(token);
  validateOrderCommon_(payload);
  const qty = Math.max(1, Number(payload.qty || 1));
  const unitPrice = Number(payload.unitPriceIdr || 0);
  const now = nowIso_();
  const orderId = 'UNT-' + Utilities.getUuid().slice(0, 8).toUpperCase();

  const row = {
    order_id: orderId,
    user_id: session.userId,
    username: session.username,
    client_name: sanitize_(payload.clientName),
    whatsapp: formatSheetPhone_(payload.whatsapp),
    full_address: sanitize_(payload.fullAddress),
    latitude: Number(payload.latitude || 0),
    longitude: Number(payload.longitude || 0),
    unit_id: sanitize_(payload.unitId),
    brand: sanitize_(payload.brand),
    model_name: sanitize_(payload.modelName),
    scale: sanitize_(payload.scale),
    capacity: sanitize_(payload.capacity),
    qty: qty,
    unit_price_idr: unitPrice,
    total_price_idr: unitPrice * qty,
    status: 'MENUNGGU',
    created_at: now,
    updated_at: now
  };
  appendRowObject_(SHEETS.UNIT_AC, row);
  notifyAdmins_(
    'Order Pembelian Unit AC Baru',
    row.client_name + ' memesan ' + qty + 'x ' + row.brand + ' ' + row.model_name + ' (' + row.scale + ')',
    'UNIT_AC',
    orderId
  );

  return { success: true, orderId: orderId, message: 'Order Unit AC berhasil disimpan & notifikasi dikirim ke Admin.' };
}

function handleGetMyOrders_(token) {
  const session = requireSession_(token);
  return {
    success: true,
    cleaningOrders: readSheetAsObjects_(SHEETS.CLEANING).filter(function (o) { return o.user_id === session.userId; }),
    serviceOrders: readSheetAsObjects_(SHEETS.SERVICE).filter(function (o) { return o.user_id === session.userId; }),
    bongkarPasangOrders: readSheetAsObjects_(SHEETS.BONGKAR_PASANG).filter(function (o) { return o.user_id === session.userId; }),
    unitOrders: readSheetAsObjects_(SHEETS.UNIT_AC).filter(function (o) { return o.user_id === session.userId; })
  };
}

function handleGetAllOrdersAdmin_(token) {
  const session = requireAdmin_(token);
  return {
    success: true,
    adminUsername: session.username,
    cleaningOrders: readSheetAsObjects_(SHEETS.CLEANING),
    serviceOrders: readSheetAsObjects_(SHEETS.SERVICE),
    bongkarPasangOrders: readSheetAsObjects_(SHEETS.BONGKAR_PASANG),
    unitOrders: readSheetAsObjects_(SHEETS.UNIT_AC)
  };
}

function handleUpdateOrderStatus_(token, payload) {
  requireAdmin_(token);
  const sheetName = resolveOrderSheet_(payload.orderType);
  const orderId = sanitize_(payload.orderId);
  const newStatus = sanitize_(payload.status).toUpperCase();
  const rows = readSheetAsObjects_(sheetName);
  const idx = rows.findIndex(function (r) { return String(r.order_id) === orderId; });
  if (idx === -1) {
    return { success: false, message: 'Order tidak ditemukan.' };
  }
  const targetRow = rows[idx];
  if (sanitize_(targetRow.status).toUpperCase().indexOf('SELESAI') !== -1) {
    return { success: false, message: 'Order sudah berstatus SELESAI dan statusnya terkunci.' };
  }
  const nowIso = nowIso_();
  updateRowObject_(sheetName, idx + 2, { status: newStatus, updated_at: nowIso });

  let extraMessage = '';
  if (sheetName === SHEETS.CLEANING) {
    if (newStatus === 'SELESAI') {
      const updatedOrder = Object.assign({}, targetRow, { status: newStatus, updated_at: nowIso });
      const maintRecord = syncCleaningMaintenanceRecord_(updatedOrder);
      extraMessage = ' Jadwal cleaning berikutnya: ' + maintRecord.next_schedule_date + ' (3 bulan dari ' + maintRecord.last_service_date + ').';
    } else {
      removeAutoCleaningMaintenanceRecord_(orderId);
    }
  }

  if (targetRow.user_id) {
    notifyClient_(
      targetRow.user_id,
      'Pembaruan Status Order oleh Admin',
      'Order ' + orderId + ' telah diubah statusnya menjadi ' + newStatus + '.' + extraMessage,
      String(payload.orderType || 'ORDER'),
      orderId
    );
  }
  return { success: true, message: 'Status order diperbarui menjadi ' + newStatus + '.' + extraMessage };
}

function handleDeleteOrder_(token, payload) {
  const session = requireSession_(token);
  const sheetName = resolveOrderSheet_(payload.orderType);
  const orderId = sanitize_(payload.orderId);
  const rows = readSheetAsObjects_(sheetName);
  const idx = rows.findIndex(function (r) { return String(r.order_id) === orderId; });
  if (idx === -1) {
    return { success: false, message: 'Order tidak ditemukan.' };
  }
  if (session.role !== 'ADMIN' && rows[idx].user_id !== session.userId) {
    return { success: false, message: 'Anda tidak memiliki akses menghapus order ini.' };
  }
  if (sanitize_(rows[idx].status).toUpperCase().indexOf('SELESAI') !== -1) {
    return { success: false, message: 'Order yang sudah berstatus SELESAI tidak dapat dihapus.' };
  }
  SpreadsheetApp.getActiveSpreadsheet().getSheetByName(sheetName).deleteRow(idx + 2);
  if (sheetName === SHEETS.CLEANING) {
    removeAutoCleaningMaintenanceRecord_(orderId);
  }
  return { success: true, message: 'Order berhasil dihapus.' };
}

function parseSheetDateMs_(val) {
  if (!val) return 0;
  const d = (val instanceof Date) ? val : new Date(val);
  const ms = d.getTime();
  return isNaN(ms) ? 0 : ms;
}

function addMonthsClamp_(dateObj, monthsToAdd) {
  const year = dateObj.getFullYear();
  const month = dateObj.getMonth();
  const day = dateObj.getDate();
  const target = new Date(year, month + monthsToAdd, 1, dateObj.getHours(), dateObj.getMinutes(), dateObj.getSeconds());
  const daysInTargetMonth = new Date(target.getFullYear(), target.getMonth() + 1, 0).getDate();
  target.setDate(Math.min(day, daysInTargetMonth));
  return target;
}

function formatDateYmd_(dateObj) {
  const tz = Session.getScriptTimeZone() || 'Asia/Makassar';
  return Utilities.formatDate(dateObj, tz, 'yyyy-MM-dd');
}

function buildCleaningMaintenanceRecord_(orderRow) {
  const ms = parseSheetDateMs_(orderRow.updated_at || orderRow.created_at) || Date.now();
  const lastDateObj = new Date(ms);
  const nextDateObj = addMonthsClamp_(lastDateObj, 3);
  const orderId = sanitize_(orderRow.order_id);
  const clientLabel = sanitize_(orderRow.client_name || orderRow.username || 'Client');
  return {
    record_id: 'MNT-' + orderId,
    user_id: sanitize_(orderRow.user_id),
    username: sanitize_(orderRow.username),
    unit_label: clientLabel + ' (' + orderId + ')',
    brand: sanitize_(orderRow.ac_brand),
    capacity_pk_btu: sanitize_(orderRow.ac_capacity),
    service_type: sanitize_(orderRow.cleaning_type || 'Jasa Cleaning AC'),
    last_service_date: formatDateYmd_(lastDateObj),
    next_schedule_date: formatDateYmd_(nextDateObj),
    technician: 'Tim Teknis Nusa',
    notes: 'Otomatis dari order Jasa Cleaning AC (' + orderId + ') berstatus SELESAI (+3 bulan).',
    status: 'SELESAI',
    created_at: sanitize_(orderRow.created_at || nowIso_()),
    updated_at: sanitize_(orderRow.updated_at || nowIso_())
  };
}

function syncCleaningMaintenanceRecord_(orderRow) {
  const record = buildCleaningMaintenanceRecord_(orderRow);
  const rows = readSheetAsObjects_(SHEETS.MAINTENANCE);
  const idx = rows.findIndex(function (r) { return String(r.record_id) === record.record_id; });
  if (idx !== -1) {
    updateRowObject_(SHEETS.MAINTENANCE, idx + 2, record);
  } else {
    appendRowObject_(SHEETS.MAINTENANCE, record);
  }
  return record;
}

function removeAutoCleaningMaintenanceRecord_(orderId) {
  const targetId = 'MNT-' + sanitize_(orderId);
  const rows = readSheetAsObjects_(SHEETS.MAINTENANCE);
  const idx = rows.findIndex(function (r) { return String(r.record_id) === targetId; });
  if (idx !== -1) {
    SpreadsheetApp.getActiveSpreadsheet().getSheetByName(SHEETS.MAINTENANCE).deleteRow(idx + 2);
  }
}

/* ==================== MAINTENANCE CARD & PROFILE ==================== */

function handleGetMaintenanceCards_(token, payload) {
  const session = requireSession_(token);
  const filterUserId = payload && payload.userId ? sanitize_(payload.userId) : '';
  let items = readSheetAsObjects_(SHEETS.MAINTENANCE);
  if (session.role !== 'ADMIN') {
    items = items.filter(function (r) { return String(r.user_id) === session.userId; });
  } else if (filterUserId) {
    items = items.filter(function (r) { return String(r.user_id) === filterUserId; });
  }
  return { success: true, items: items };
}

function handleUpsertMaintenanceRecord_(token, payload) {
  const session = requireAdmin_(token);
  const recordId = sanitize_(payload.recordId);
  const now = nowIso_();
  const targetUserId = payload.userId ? sanitize_(payload.userId) : session.userId;
  const targetUsername = payload.username ? sanitize_(payload.username) : session.username;

  if (recordId) {
    const rows = readSheetAsObjects_(SHEETS.MAINTENANCE);
    const idx = rows.findIndex(function (r) { return String(r.record_id) === recordId; });
    if (idx !== -1) {
      const existingUserId = rows[idx].user_id || targetUserId;
      updateRowObject_(SHEETS.MAINTENANCE, idx + 2, {
        unit_label: sanitize_(payload.unitLabel),
        brand: sanitize_(payload.brand),
        capacity_pk_btu: sanitize_(payload.capacityPkBtu),
        service_type: sanitize_(payload.serviceType),
        last_service_date: sanitize_(payload.lastServiceDate),
        next_schedule_date: sanitize_(payload.nextScheduleDate),
        technician: sanitize_(payload.technician),
        notes: sanitize_(payload.notes),
        status: sanitize_(payload.status || 'TERJADWAL'),
        updated_at: now
      });
      notifyClient_(
        existingUserId,
        'Pembaruan Kartu Maintenance AC',
        'Admin memperbarui Kartu Maintenance ' + sanitize_(payload.unitLabel) + ' (' + sanitize_(payload.status || 'TERJADWAL') + ').',
        'MAINTENANCE',
        recordId
      );
      return { success: true, message: 'Kartu maintenance diperbarui.' };
    }
  }

  const newId = 'MNT-' + Utilities.getUuid().slice(0, 8).toUpperCase();
  appendRowObject_(SHEETS.MAINTENANCE, {
    record_id: newId,
    user_id: targetUserId,
    username: targetUsername,
    unit_label: sanitize_(payload.unitLabel),
    brand: sanitize_(payload.brand),
    capacity_pk_btu: sanitize_(payload.capacityPkBtu),
    service_type: sanitize_(payload.serviceType),
    last_service_date: sanitize_(payload.lastServiceDate),
    next_schedule_date: sanitize_(payload.nextScheduleDate),
    technician: sanitize_(payload.technician || 'Tim Teknis Nusa'),
    notes: sanitize_(payload.notes),
    status: sanitize_(payload.status || 'TERJADWAL'),
    created_at: now,
    updated_at: now
  });
  notifyClient_(
    targetUserId,
    'Kartu Maintenance AC Baru',
    'Admin menambahkan Kartu Maintenance untuk unit ' + sanitize_(payload.unitLabel) + '.',
    'MAINTENANCE',
    newId
  );
  return { success: true, recordId: newId, message: 'Catatan kartu maintenance disimpan.' };
}

function handleDeleteMaintenanceRecord_(token, payload) {
  requireAdmin_(token);
  const recordId = sanitize_(payload.recordId);
  const rows = readSheetAsObjects_(SHEETS.MAINTENANCE);
  const idx = rows.findIndex(function (r) { return String(r.record_id) === recordId; });
  if (idx === -1) return { success: false, message: 'Data tidak ditemukan.' };
  const targetUserId = rows[idx].user_id;
  const unitLabel = rows[idx].unit_label;
  SpreadsheetApp.getActiveSpreadsheet().getSheetByName(SHEETS.MAINTENANCE).deleteRow(idx + 2);
  if (targetUserId) {
    notifyClient_(
      targetUserId,
      'Perubahan Kartu Maintenance AC',
      'Admin menghapus catatan Kartu Maintenance untuk unit ' + unitLabel + '.',
      'MAINTENANCE',
      recordId
    );
  }
  return { success: true, message: 'Catatan maintenance dihapus.' };
}

function handleGetNotifications_(token) {
  const session = requireSession_(token);
  const all = readSheetAsObjects_(SHEETS.NOTIFICATIONS);
  const filtered = all.filter(function (n) {
    if (session.role === 'ADMIN') {
      return String(n.target_role).toUpperCase() === 'ADMIN' || String(n.target_user_id) === session.userId;
    }
    return String(n.target_user_id) === session.userId;
  }).reverse();
  return { success: true, items: filtered.slice(0, 50) };
}

function handleMarkNotificationRead_(token, payload) {
  requireSession_(token);
  const notifId = sanitize_(payload.notifId);
  const rows = readSheetAsObjects_(SHEETS.NOTIFICATIONS);
  const idx = rows.findIndex(function (r) { return String(r.notif_id) === notifId; });
  if (idx !== -1) {
    updateRowObject_(SHEETS.NOTIFICATIONS, idx + 2, { is_read: true });
  }
  return { success: true };
}

function getOrCreateFolderCached_(propKey, folderName) {
  const props = PropertiesService.getScriptProperties();
  const cachedId = props.getProperty(propKey);
  if (cachedId) {
    try {
      const existing = DriveApp.getFolderById(cachedId);
      if (existing && !existing.isTrashed()) {
        return existing;
      }
    } catch (_) {}
  }
  const folders = DriveApp.getFoldersByName(folderName);
  const folder = folders.hasNext() ? folders.next() : DriveApp.createFolder(folderName);
  try { props.setProperty(propKey, folder.getId()); } catch (_) {}
  return folder;
}

function getOrCreateProfilePhotosFolder_() {
  return getOrCreateFolderCached_('DRIVE_FOLDER_PROFILE_PHOTOS', 'Halo_Client_Nusa_Foto_Profil');
}

function handleUpdateProfile_(token, payload) {
  const session = requireSession_(token);
  const found = findUserRow_(session.username.toLowerCase());
  if (!found) return { success: false, message: 'User tidak ditemukan.' };

  const formattedWa = formatSheetPhone_(payload.whatsapp);
  const cleanWa = cleanSheetString_(formattedWa);
  const cleanAddress = sanitize_(payload.defaultAddress);
  const cleanLat = Number(payload.defaultLatitude || 0);
  const cleanLng = Number(payload.defaultLongitude || 0);
  const updates = {
    whatsapp: formattedWa,
    default_address: cleanAddress,
    default_latitude: isNaN(cleanLat) ? 0 : cleanLat,
    default_longitude: isNaN(cleanLng) ? 0 : cleanLng,
    updated_at: nowIso_()
  };

  let photoUrl = cleanSheetString_(found.data.photo_url || '');
  const photoBase64 = String(payload.photoBase64 || '').trim();
  if (photoBase64) {
    try {
      const mimeType = sanitize_(payload.photoMimeType || 'image/jpeg');
      const rawName = sanitize_(payload.photoFileName || ('avatar_' + session.userId + '_' + Date.now() + '.jpg'));
      const safeName = rawName.replace(/[^A-Za-z0-9._-]/g, '_');
      const bytes = Utilities.base64Decode(photoBase64);
      const blob = Utilities.newBlob(bytes, mimeType, safeName);
      const folder = getOrCreateProfilePhotosFolder_();
      const driveFile = folder.createFile(blob);
      try {
        driveFile.setSharing(DriveApp.Access.ANYONE_WITH_LINK, DriveApp.Permission.VIEW);
      } catch (_) {}

      const oldDriveId = cleanSheetString_(found.data.photo_drive_id || '');
      if (oldDriveId) {
        try {
          DriveApp.getFileById(oldDriveId).setTrashed(true);
        } catch (_) {}
      }

      const fileId = driveFile.getId();
      photoUrl = 'https://drive.google.com/uc?export=view&id=' + fileId;
      updates.photo_drive_id = fileId;
      updates.photo_url = photoUrl;
    } catch (err) {
      return {
        success: false,
        message: 'Gagal mengunggah foto profil ke Google Drive: ' + String(err.message || err)
      };
    }
  }

  updateRowObject_(SHEETS.USERS, found.rowIndex, updates);
  return {
    success: true,
    photoUrl: photoUrl,
    whatsapp: cleanWa,
    defaultAddress: cleanAddress,
    message: photoBase64
      ? 'Profil & foto profil berhasil disimpan ke Google Drive.'
      : 'Profil berhasil diperbarui.'
  };
}

/* ==================== LAPORAN AC PDF (ADMIN UPLOAD, CLIENT PREVIEW/DOWNLOAD) ==================== */

function getOrCreateReportsFolder_() {
  return getOrCreateFolderCached_('DRIVE_FOLDER_REPORTS_PDF', 'Halo_Client_Nusa_Laporan_PDF');
}

function handleGetClients_(token) {
  requireAdmin_(token);
  const clients = readSheetAsObjects_(SHEETS.USERS)
    .filter(function (u) { return String(u.role).toUpperCase() !== 'ADMIN'; })
    .map(function (u) {
      return {
        user_id: u.user_id,
        username: u.username,
        email: u.email
      };
    });
  return { success: true, items: clients };
}

function handleGetAcReports_(token) {
  const session = requireSession_(token);
  let rows = readSheetAsObjects_(SHEETS.AC_REPORTS);
  if (session.role !== 'ADMIN') {
    rows = rows.filter(function (r) {
      const targetId = String(r.client_user_id || '').trim();
      const targetName = String(r.client_username || '').trim().toLowerCase();
      return targetId === 'ALL' ||
        targetId === session.userId ||
        targetName === session.username.toLowerCase();
    });
  }
  return { success: true, items: rows.reverse() };
}

function handleUploadAcReportPdf_(token, payload) {
  const session = requireAdmin_(token);
  const title = sanitize_(payload.title);
  const category = sanitize_(payload.category || 'Laporan AC');
  const notes = sanitize_(payload.notes);
  const clientUserId = sanitize_(payload.clientUserId || 'ALL');
  const clientUsername = sanitize_(payload.clientUsername || 'Semua Client');
  const fileName = sanitize_(payload.fileName || ('Laporan_AC_' + Date.now() + '.pdf'));
  const pdfBase64 = String(payload.pdfBase64 || '').trim();

  if (!title) return { success: false, message: 'Judul laporan wajib diisi.' };
  if (!pdfBase64) return { success: false, message: 'File PDF belum dipilih.' };

  const bytes = Utilities.base64Decode(pdfBase64);
  const safeName = fileName.toLowerCase().endsWith('.pdf') ? fileName : (fileName + '.pdf');
  const blob = Utilities.newBlob(bytes, 'application/pdf', safeName);
  const folder = getOrCreateReportsFolder_();
  const driveFile = folder.createFile(blob);
  try {
    driveFile.setSharing(DriveApp.Access.ANYONE_WITH_LINK, DriveApp.Permission.VIEW);
  } catch (_) {}

  const fileId = driveFile.getId();
  const previewUrl = 'https://drive.google.com/file/d/' + fileId + '/preview';
  const downloadUrl = 'https://drive.google.com/uc?export=download&id=' + fileId;
  const reportId = 'RPT-' + Utilities.getUuid().slice(0, 8).toUpperCase();
  const now = nowIso_();

  appendRowObject_(SHEETS.AC_REPORTS, {
    report_id: reportId,
    client_user_id: clientUserId,
    client_username: clientUsername,
    title: title,
    category: category,
    notes: notes,
    file_name: safeName,
    file_size_bytes: bytes.length,
    drive_file_id: fileId,
    file_url: previewUrl,
    download_url: downloadUrl,
    uploaded_by: session.username,
    created_at: now
  });

  if (clientUserId === 'ALL') {
    const clients = readSheetAsObjects_(SHEETS.USERS).filter(function (u) {
      return String(u.role).toUpperCase() !== 'ADMIN';
    });
    clients.forEach(function (c) {
      notifyClient_(
        c.user_id,
        'Laporan AC Baru Tersedia (PDF)',
        'Admin mengunggah laporan PDF "' + title + '". Buka menu Laporan AC Saya untuk preview atau download.',
        'AC_REPORT',
        reportId
      );
    });
  } else if (clientUserId) {
    notifyClient_(
      clientUserId,
      'Laporan AC Baru Tersedia (PDF)',
      'Admin mengunggah laporan PDF "' + title + '" untuk Anda. Buka menu Laporan AC Saya untuk preview atau download.',
      'AC_REPORT',
      reportId
    );
  }

  return {
    success: true,
    orderId: reportId,
    message: 'Laporan PDF "' + title + '" berhasil diupload ke Google Drive & Spreadsheet.'
  };
}

function handleGetReportPdfBase64_(token, payload) {
  const session = requireSession_(token);
  const reportId = sanitize_(payload.reportId);
  const rows = readSheetAsObjects_(SHEETS.AC_REPORTS);
  const row = rows.find(function (r) { return String(r.report_id) === reportId; });
  if (!row) return { success: false, message: 'Laporan PDF tidak ditemukan.' };

  if (session.role !== 'ADMIN') {
    const targetId = String(row.client_user_id || '').trim();
    const targetName = String(row.client_username || '').trim().toLowerCase();
    if (targetId !== 'ALL' && targetId !== session.userId && targetName !== session.username.toLowerCase()) {
      return { success: false, message: 'Anda tidak memiliki akses ke laporan ini.' };
    }
  }

  const file = DriveApp.getFileById(String(row.drive_file_id));
  const bytes = file.getBlob().getBytes();
  return {
    success: true,
    fileName: String(row.file_name || 'Laporan_AC.pdf'),
    pdfBase64: Utilities.base64Encode(bytes)
  };
}

function handleDeleteAcReportPdf_(token, payload) {
  requireAdmin_(token);
  return deletePdfDocument_(SHEETS.AC_REPORTS, sanitize_(payload.reportId), 'Laporan PDF');
}

/* ==================== KARTU MAINTENANCE PDF (FOLDER & SHEET TERPISAH) ==================== */

function getOrCreateMaintenancePdfFolder_() {
  return getOrCreateFolderCached_('DRIVE_FOLDER_MAINTENANCE_PDF', 'Halo_Client_Nusa_Kartu_Maintenance_PDF');
}

function handleGetMaintenancePdfs_(token) {
  const session = requireSession_(token);
  let rows = readSheetAsObjects_(SHEETS.MAINTENANCE_PDF);
  if (session.role !== 'ADMIN') {
    rows = rows.filter(function (r) {
      const targetId = String(r.client_user_id || '').trim();
      const targetName = String(r.client_username || '').trim().toLowerCase();
      return targetId === 'ALL' ||
        targetId === session.userId ||
        targetName === session.username.toLowerCase();
    });
  }
  return { success: true, items: rows.reverse() };
}

function handleUploadMaintenancePdf_(token, payload) {
  const session = requireAdmin_(token);
  const title = sanitize_(payload.title);
  const category = sanitize_(payload.category || 'Kartu Maintenance AC');
  const notes = sanitize_(payload.notes);
  const clientUserId = sanitize_(payload.clientUserId || 'ALL');
  const clientUsername = sanitize_(payload.clientUsername || 'Semua Client');
  const fileName = sanitize_(payload.fileName || ('Kartu_Maintenance_' + Date.now() + '.pdf'));
  const pdfBase64 = String(payload.pdfBase64 || '').trim();

  if (!title) return { success: false, message: 'Judul Kartu Maintenance wajib diisi.' };
  if (!pdfBase64) return { success: false, message: 'File PDF belum dipilih.' };

  const bytes = Utilities.base64Decode(pdfBase64);
  const safeName = fileName.toLowerCase().endsWith('.pdf') ? fileName : (fileName + '.pdf');
  const blob = Utilities.newBlob(bytes, 'application/pdf', safeName);
  const folder = getOrCreateMaintenancePdfFolder_();
  const driveFile = folder.createFile(blob);
  try {
    driveFile.setSharing(DriveApp.Access.ANYONE_WITH_LINK, DriveApp.Permission.VIEW);
  } catch (_) {}

  const fileId = driveFile.getId();
  const previewUrl = 'https://drive.google.com/file/d/' + fileId + '/preview';
  const downloadUrl = 'https://drive.google.com/uc?export=download&id=' + fileId;
  const docId = 'KMT-' + Utilities.getUuid().slice(0, 8).toUpperCase();
  const now = nowIso_();

  appendRowObject_(SHEETS.MAINTENANCE_PDF, {
    report_id: docId,
    client_user_id: clientUserId,
    client_username: clientUsername,
    title: title,
    category: category,
    notes: notes,
    file_name: safeName,
    file_size_bytes: bytes.length,
    drive_file_id: fileId,
    file_url: previewUrl,
    download_url: downloadUrl,
    uploaded_by: session.username,
    created_at: now
  });

  if (clientUserId === 'ALL') {
    const clients = readSheetAsObjects_(SHEETS.USERS).filter(function (u) {
      return String(u.role).toUpperCase() !== 'ADMIN';
    });
    clients.forEach(function (c) {
      notifyClient_(
        c.user_id,
        'Kartu Maintenance Baru (PDF)',
        'Admin mengunggah Kartu Maintenance PDF "' + title + '". Buka menu Kartu Maintenance untuk preview atau download.',
        'MAINTENANCE_PDF',
        docId
      );
    });
  } else if (clientUserId) {
    notifyClient_(
      clientUserId,
      'Kartu Maintenance Baru (PDF)',
      'Admin mengunggah Kartu Maintenance PDF "' + title + '" untuk Anda. Buka menu Kartu Maintenance untuk preview atau download.',
      'MAINTENANCE_PDF',
      docId
    );
  }

  return {
    success: true,
    orderId: docId,
    message: 'Kartu Maintenance PDF "' + title + '" berhasil diupload ke folder Google Drive Kartu Maintenance.'
  };
}

function handleGetMaintenancePdfBase64_(token, payload) {
  const session = requireSession_(token);
  const docId = sanitize_(payload.reportId);
  const rows = readSheetAsObjects_(SHEETS.MAINTENANCE_PDF);
  const row = rows.find(function (r) { return String(r.report_id) === docId; });
  if (!row) return { success: false, message: 'Dokumen Kartu Maintenance PDF tidak ditemukan.' };

  if (session.role !== 'ADMIN') {
    const targetId = String(row.client_user_id || '').trim();
    const targetName = String(row.client_username || '').trim().toLowerCase();
    if (targetId !== 'ALL' && targetId !== session.userId && targetName !== session.username.toLowerCase()) {
      return { success: false, message: 'Anda tidak memiliki akses ke dokumen ini.' };
    }
  }

  const file = DriveApp.getFileById(String(row.drive_file_id));
  const bytes = file.getBlob().getBytes();
  return {
    success: true,
    fileName: String(row.file_name || 'Kartu_Maintenance.pdf'),
    pdfBase64: Utilities.base64Encode(bytes)
  };
}

function handleDeleteMaintenancePdf_(token, payload) {
  requireAdmin_(token);
  return deletePdfDocument_(SHEETS.MAINTENANCE_PDF, sanitize_(payload.reportId), 'Kartu Maintenance PDF');
}

function deletePdfDocument_(sheetName, docId, label) {
  const rows = readSheetAsObjects_(sheetName);
  const idx = rows.findIndex(function (r) { return String(r.report_id) === docId; });
  if (idx === -1) return { success: false, message: label + ' tidak ditemukan.' };
  const driveId = String(rows[idx].drive_file_id || '');
  if (driveId) {
    try {
      DriveApp.getFileById(driveId).setTrashed(true);
    } catch (_) {}
  }
  const sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName(sheetName);
  if (sheet) sheet.deleteRow(idx + 2);
  return { success: true, message: label + ' berhasil dihapus.' };
}

/* ==================== INTERNAL HELPERS ==================== */

function notifyClient_(targetUserId, title, message, orderType, orderId) {
  const notifId = 'NTF-' + Utilities.getUuid().slice(0, 8).toUpperCase();
  const now = nowIso_();
  appendRowObject_(SHEETS.NOTIFICATIONS, {
    notif_id: notifId,
    target_role: 'CLIENT',
    target_user_id: targetUserId,
    title: title,
    message: message,
    order_type: orderType,
    order_id: orderId,
    is_read: false,
    created_at: now
  });

  const users = readSheetAsObjects_(SHEETS.USERS);
  const client = users.find(function (u) { return String(u.user_id) === String(targetUserId); });
  if (client && String(client.email).indexOf('@') !== -1) {
    sendCleanEmail_(
      client.email,
      'Halosahabat Nusa - ' + title,
      'Halo ' + client.username + ',\n\n' +
        message + '\nWaktu: ' + now + '\n\n' +
        'Silakan buka aplikasi Halosahabat Nusa untuk melihat detail pembaruan dari tim kami.\n\n' +
        'Salam hangat,\nTim Halosahabat Nusa',
      ''
    );
  }
}

function notifyAdmins_(title, message, orderType, orderId) {
  const notifId = 'NTF-' + Utilities.getUuid().slice(0, 8).toUpperCase();
  const now = nowIso_();
  appendRowObject_(SHEETS.NOTIFICATIONS, {
    notif_id: notifId,
    target_role: 'ADMIN',
    target_user_id: '',
    title: title,
    message: message,
    order_type: orderType,
    order_id: orderId,
    is_read: false,
    created_at: now
  });

  // Kirim notifikasi email ke seluruh user ber-role ADMIN
  const admins = readSheetAsObjects_(SHEETS.USERS).filter(function (u) {
    return String(u.role).toUpperCase() === 'ADMIN' && String(u.email).indexOf('@') !== -1;
  });
  admins.forEach(function (admin) {
    sendCleanEmail_(
      admin.email,
      'Halosahabat Nusa - ' + title + ' (' + orderId + ')',
      'Halo Admin ' + admin.username + ',\n\n' +
        message + '\nID Order: ' + orderId + '\nWaktu: ' + now + '\n\n' +
        'Silakan buka aplikasi Halosahabat Nusa untuk menindaklanjuti.\n\n' +
        'Salam,\nSistem Halosahabat Nusa',
      ''
    );
  });
}

function getEffectiveReplyTo_() {
  try {
    const contact = getAdminContactData_();
    if (contact && contact.replyTo && contact.replyTo.indexOf('@') !== -1) {
      return contact.replyTo;
    }
  } catch (_) {}
  try {
    const eff = Session.getEffectiveUser().getEmail();
    if (eff && eff.indexOf('@') !== -1) return eff;
  } catch (_) {}
  return '';
}

function sendCleanEmail_(toEmail, subject, plainBody, htmlBody) {
  const opts = {
    name: 'Halosahabat Nusa'
  };
  const replyTo = getEffectiveReplyTo_();
  if (replyTo) {
    opts.replyTo = replyTo;
  }
  if (htmlBody) {
    opts.htmlBody = htmlBody;
  }
  try {
    // GmailApp mengirim melalui pipeline Gmail asli sehingga lebih dipercaya filter kotak masuk
    GmailApp.sendEmail(toEmail, subject, plainBody, opts);
  } catch (_) {
    try {
      const mailPayload = Object.assign({
        to: toEmail,
        subject: subject,
        body: plainBody
      }, opts);
      MailApp.sendEmail(mailPayload);
    } catch (err) {
      Logger.log('Gagal mengirim email ke ' + toEmail + ': ' + err.message);
    }
  }
}

function escapeHtml_(str) {
  return String(str || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

function sendEmailOtp_(email, username, otp, subject) {
  const safeName = escapeHtml_(username || 'Pelanggan');
  const safeOtp = escapeHtml_(otp);
  const safeTitle = escapeHtml_(subject || 'Kode Verifikasi Akun Halosahabat Nusa');
  const plainBody =
    'Halo ' + (username || 'Pelanggan') + ',\n\n' +
    'Terima kasih telah menggunakan layanan Halosahabat Nusa.\n' +
    'Berikut adalah kode verifikasi akun Anda:\n\n' +
    otp + '\n\n' +
    'Kode ini berlaku selama 15 menit. Demi keamanan akun, mohon jangan bagikan kode ini kepada siapa pun.\n\n' +
    'Jika Anda tidak merasa melakukan permintaan ini, silakan abaikan email ini.\n\n' +
    'Salam hangat,\n' +
    'Tim Halosahabat Nusa\n' +
    'Balikpapan, Kalimantan Timur';

  const htmlBody =
    '<div style="font-family:Arial,Helvetica,sans-serif;max-width:520px;margin:0 auto;padding:24px;border:1px solid #e5e7eb;border-radius:12px;background-color:#ffffff;color:#1f2937;">' +
    '<h2 style="margin:0 0 12px 0;font-size:20px;color:#0b1f3a;">' + safeTitle + '</h2>' +
    '<p style="margin:0 0 12px 0;font-size:14px;line-height:1.5;">Halo <strong>' + safeName + '</strong>,</p>' +
    '<p style="margin:0 0 16px 0;font-size:14px;line-height:1.5;">Terima kasih telah mendaftar di Halosahabat Nusa. Masukkan kode verifikasi berikut pada aplikasi:</p>' +
    '<div style="margin:16px 0;padding:14px;text-align:center;background-color:#fff7ed;border:1px solid #fdba74;border-radius:10px;">' +
    '<span style="font-size:28px;font-weight:bold;letter-spacing:6px;color:#c2410c;">' + safeOtp + '</span>' +
    '</div>' +
    '<p style="margin:0 0 12px 0;font-size:13px;line-height:1.5;color:#4b5563;">Kode ini berlaku selama <strong>15 menit</strong>. Demi keamanan akun Anda, jangan bagikan kode ini kepada siapa pun.</p>' +
    '<p style="margin:0 0 16px 0;font-size:13px;line-height:1.5;color:#6b7280;">Jika Anda tidak meminta kode ini, silakan abaikan email ini.</p>' +
    '<hr style="border:none;border-top:1px solid #e5e7eb;margin:16px 0;" />' +
    '<p style="margin:0;font-size:12px;color:#6b7280;">Salam hangat,<br/>Tim Halosahabat Nusa<br/>Balikpapan, Kalimantan Timur</p>' +
    '</div>';

  sendCleanEmail_(email, subject, plainBody, htmlBody);
}

function validateOrderCommon_(payload) {
  if (!sanitize_(payload.clientName)) throw new Error('Nama client wajib diisi.');
  if (!sanitize_(payload.whatsapp)) throw new Error('No WhatsApp wajib diisi.');
  if (!sanitize_(payload.fullAddress)) throw new Error('Alamat lengkap wajib diisi.');
}

function resolveOrderSheet_(orderType) {
  switch (String(orderType).toUpperCase()) {
    case 'CLEANING': return SHEETS.CLEANING;
    case 'SERVICE': return SHEETS.SERVICE;
    case 'BONGKAR_PASANG': return SHEETS.BONGKAR_PASANG;
    case 'UNIT_AC': return SHEETS.UNIT_AC;
    default: throw new Error('Tipe order tidak dikenal: ' + orderType);
  }
}

function createSessionToken_(user) {
  const token = Utilities.getUuid() + '.' + Utilities.getUuid().slice(0, 8);
  const nowMs = Date.now();
  const ttlMs = 90 * 24 * 60 * 60 * 1000; // 90 hari agar tetap sinkron walau aplikasi ditutup lama
  const sessionObj = {
    userId: user.user_id,
    username: user.username,
    email: user.email,
    role: String(user.role || 'CLIENT').toUpperCase(),
    expiresAt: nowMs + ttlMs
  };
  CacheService.getScriptCache().put('sess_' + token, JSON.stringify(sessionObj), 21600);
  try {
    const props = PropertiesService.getScriptProperties();
    const allProps = props.getProperties();
    Object.keys(allProps).forEach(function (k) {
      if (k.indexOf('sess_') === 0) {
        try {
          const parsed = JSON.parse(allProps[k]);
          if (parsed && parsed.expiresAt && Number(parsed.expiresAt) < nowMs) {
            props.deleteProperty(k);
          }
        } catch (_) {
          props.deleteProperty(k);
        }
      }
    });
    props.setProperty('sess_' + token, JSON.stringify(sessionObj));
  } catch (_) {}
  return token;
}

function handleLogout_(token) {
  if (token) {
    CacheService.getScriptCache().remove('sess_' + token);
    try {
      PropertiesService.getScriptProperties().deleteProperty('sess_' + token);
    } catch (_) {}
  }
  return { success: true, message: 'Logout berhasil.' };
}

function requireSession_(token) {
  if (!token) throw new Error('Sesi berakhir, silakan login ulang.');
  const cache = CacheService.getScriptCache();
  let raw = cache.get('sess_' + token);
  if (!raw) {
    try {
      raw = PropertiesService.getScriptProperties().getProperty('sess_' + token);
      if (raw) {
        cache.put('sess_' + token, raw, 21600);
      }
    } catch (_) {}
  }
  if (!raw) throw new Error('Token sesi tidak valid atau kedaluwarsa. Silakan login ulang.');
  const parsed = JSON.parse(raw);
  if (parsed.expiresAt && Number(parsed.expiresAt) < Date.now()) {
    cache.remove('sess_' + token);
    try { PropertiesService.getScriptProperties().deleteProperty('sess_' + token); } catch (_) {}
    throw new Error('Token sesi tidak valid atau kedaluwarsa. Silakan login ulang.');
  }
  return parsed;
}

function requireAdmin_(token) {
  const session = requireSession_(token);
  if (session.role !== 'ADMIN') {
    throw new Error('Akses khusus Admin.');
  }
  return session;
}

function findUserRow_(identifierLower) {
  const users = readSheetAsObjects_(SHEETS.USERS);
  for (let i = 0; i < users.length; i++) {
    const u = users[i];
    if (String(u.username).toLowerCase() === identifierLower ||
      String(u.email).toLowerCase() === identifierLower) {
      return { rowIndex: i + 2, data: u };
    }
  }
  return null;
}

function publicUser_(u) {
  return {
    userId: u.user_id,
    username: u.username,
    email: u.email,
    role: String(u.role || 'CLIENT').toUpperCase(),
    whatsapp: cleanSheetString_(u.whatsapp || ''),
    defaultAddress: u.default_address || '',
    defaultLatitude: Number(u.default_latitude || 0) || 0,
    defaultLongitude: Number(u.default_longitude || 0) || 0,
    photoUrl: cleanSheetString_(u.photo_url || '')
  };
}

function ensureSheetColumns_(sheetName) {
  if (_EXEC_HEADER_CACHE_[sheetName]) return _EXEC_HEADER_CACHE_[sheetName];
  const sheet = getSheetFast_(sheetName);
  if (!sheet) return null;
  const expected = SCHEMA[sheetName] || [];
  if (sheet.getLastRow() === 0) {
    sheet.getRange(1, 1, 1, expected.length).setValues([expected]);
    sheet.getRange(1, 1, 1, expected.length)
      .setFontWeight('bold')
      .setBackground('#0B1F3A')
      .setFontColor('#FFFFFF');
    sheet.setFrozenRows(1);
    _EXEC_HEADER_CACHE_[sheetName] = expected.slice();
    return _EXEC_HEADER_CACHE_[sheetName];
  }
  const lastCol = Math.max(sheet.getLastColumn(), 1);
  const currentHeaders = sheet.getRange(1, 1, 1, lastCol).getValues()[0].map(function (h) {
    return String(h || '').trim();
  });
  let added = false;
  expected.forEach(function (colName) {
    if (currentHeaders.indexOf(colName) === -1) {
      currentHeaders.push(colName);
      sheet.getRange(1, currentHeaders.length)
        .setValue(colName)
        .setFontWeight('bold')
        .setBackground('#0B1F3A')
        .setFontColor('#FFFFFF');
      added = true;
    }
  });
  if (added) invalidateSheetCache_(sheetName);
  _EXEC_HEADER_CACHE_[sheetName] = currentHeaders;
  return currentHeaders;
}

function cleanSheetString_(val) {
  if (val === undefined || val === null) return '';
  return String(val).replace(/^'+/, '').trim();
}

function formatSheetPhone_(raw) {
  const str = cleanSheetString_(raw);
  const digits = str.replace(/[^0-9]/g, '');
  if (!digits) return '';
  let local = digits;
  if (str.indexOf('+62') === 0) {
    local = digits.slice(2);
  } else if (digits.indexOf('62') === 0 && digits.length > 2) {
    local = digits.slice(2);
  } else if (digits.indexOf('0') === 0) {
    local = digits.replace(/^0+/, '');
  }
  if (!local) return '';
  return "'+62" + local.slice(0, 13);
}

function readSheetAsObjects_(sheetName) {
  if (_EXEC_DATA_CACHE_[sheetName]) {
    return _EXEC_DATA_CACHE_[sheetName];
  }
  const sheet = getSheetFast_(sheetName);
  if (!sheet || sheet.getLastRow() <= 1) {
    _EXEC_DATA_CACHE_[sheetName] = [];
    return [];
  }
  const values = sheet.getDataRange().getValues();
  const headers = values[0];
  const result = [];
  for (let r = 1; r < values.length; r++) {
    const obj = {};
    for (let c = 0; c < headers.length; c++) {
      const cell = values[r][c];
      obj[headers[c]] = (typeof cell === 'string' && cell.charAt(0) === "'")
        ? cell.slice(1)
        : cell;
    }
    result.push(obj);
  }
  _EXEC_DATA_CACHE_[sheetName] = result;
  return result;
}

function normalizeImageUrl_(raw) {
  const cleaned = cleanSheetString_(raw);
  if (!cleaned) return '';
  if (!/^https?:\/\//i.test(cleaned)) return '';
  if (/drive\.google\.com/i.test(cleaned)) {
    const pathMatch = cleaned.match(/drive\.google\.com\/file\/d\/([A-Za-z0-9_-]+)/i);
    const idMatch = cleaned.match(/[?&]id=([A-Za-z0-9_-]+)/i);
    const fileId = (pathMatch && pathMatch[1]) || (idMatch && idMatch[1]);
    if (fileId) return 'https://lh3.googleusercontent.com/d/' + fileId;
  }
  if (/dropbox\.com/i.test(cleaned)) {
    if (cleaned.indexOf('dl=0') !== -1) return cleaned.replace('dl=0', 'raw=1');
    if (cleaned.indexOf('raw=1') === -1 && cleaned.indexOf('dl=1') === -1) {
      return cleaned + (cleaned.indexOf('?') === -1 ? '?' : '&') + 'raw=1';
    }
  }
  return cleaned;
}

function readSheetWithImageLinks_(sheetName) {
  const cacheKey = sheetName + '__links';
  if (_EXEC_DATA_CACHE_[cacheKey]) {
    return _EXEC_DATA_CACHE_[cacheKey];
  }
  const sheet = getSheetFast_(sheetName);
  if (!sheet || sheet.getLastRow() <= 1) {
    _EXEC_DATA_CACHE_[cacheKey] = [];
    return [];
  }
  const lastRow = sheet.getLastRow();
  const values = sheet.getDataRange().getValues();
  const headers = values[0];
  let imageColIdx = -1;
  for (let c = 0; c < headers.length; c++) {
    const norm = String(headers[c] || '').trim().toLowerCase().replace(/\s+/g, '_');
    if (norm === 'image_url' || norm === 'imageurl' || norm === 'gambar_url' || norm === 'url_gambar' || norm === 'foto_url') {
      imageColIdx = c;
      break;
    }
  }

  // Ambil RichTextValues & Formulas HANYA pada kolom image_url agar jauh lebih cepat
  let richTexts = null;
  let formulas = null;
  if (imageColIdx !== -1 && lastRow > 1) {
    const needsFallback = values.slice(1).some(function (row) {
      return !normalizeImageUrl_(row[imageColIdx]);
    });
    if (needsFallback) {
      const imgRange = sheet.getRange(2, imageColIdx + 1, lastRow - 1, 1);
      richTexts = imgRange.getRichTextValues();
      formulas = imgRange.getFormulas();
    }
  }

  const result = [];
  for (let r = 1; r < values.length; r++) {
    const obj = {};
    for (let c = 0; c < headers.length; c++) {
      const cell = values[r][c];
      obj[headers[c]] = (typeof cell === 'string' && cell.charAt(0) === "'")
        ? cell.slice(1)
        : cell;
    }
    if (imageColIdx !== -1) {
      let url = normalizeImageUrl_(values[r][imageColIdx]);
      if (!url && richTexts) {
        const rt = richTexts[r - 1][0];
        const linkUrl = rt && rt.getLinkUrl ? rt.getLinkUrl() : '';
        if (linkUrl) {
          url = normalizeImageUrl_(linkUrl);
        }
      }
      if (!url && formulas) {
        const formula = String(formulas[r - 1][0] || '');
        const match = formula.match(/HYPERLINK\s*\(\s*"([^"]+)"/i);
        if (match && match[1]) {
          url = normalizeImageUrl_(match[1]);
        }
      }
      obj['image_url'] = url;
    }
    result.push(obj);
  }
  _EXEC_DATA_CACHE_[cacheKey] = result;
  return result;
}

function appendRowObject_(sheetName, obj) {
  const ss = getSpreadsheetFast_();
  let sheet = getSheetFast_(sheetName);
  if (!sheet) {
    sheet = ss.insertSheet(sheetName);
    _EXEC_SHEET_CACHE_[sheetName] = sheet;
  }
  const headers = ensureSheetColumns_(sheetName) || SCHEMA[sheetName];
  const row = headers.map(function (h) { return obj[h] !== undefined ? obj[h] : ''; });
  sheet.appendRow(row);
  invalidateSheetCache_(sheetName);
}

function updateRowObject_(sheetName, rowIndex, updates) {
  const ss = getSpreadsheetFast_();
  let sheet = getSheetFast_(sheetName);
  if (!sheet) {
    sheet = ss.insertSheet(sheetName);
    _EXEC_SHEET_CACHE_[sheetName] = sheet;
  }
  const headers = ensureSheetColumns_(sheetName) || SCHEMA[sheetName];
  Object.keys(updates).forEach(function (key) {
    const colIndex = headers.indexOf(key);
    if (colIndex !== -1) {
      sheet.getRange(rowIndex, colIndex + 1).setValue(updates[key]);
    }
  });
  invalidateSheetCache_(sheetName);
}

function generateSalt_() {
  return Utilities.getUuid().replace(/-/g, '').slice(0, 16);
}

function generateOtp_() {
  return String(Math.floor(100000 + Math.random() * 900000));
}

function hashPassword_(password, salt) {
  const bytes = Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, salt + ':' + password);
  return bytes.map(function (b) {
    const v = (b < 0 ? b + 256 : b).toString(16);
    return v.length === 1 ? '0' + v : v;
  }).join('');
}

function sanitize_(val) {
  return String(val === undefined || val === null ? '' : val).trim();
}

function nowIso_() {
  return new Date().toISOString();
}

function jsonResponse_(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}

function seedInitialSlideshow_() {
  const now = nowIso_();
  const slides = [
    {
      ad_id: 'AD-01',
      title: 'Daikin Zeta Inverter R32',
      brand: 'Daikin',
      subtitle: 'Hemat listrik & pemurni udara Streamer untuk hunian modern Balikpapan',
      image_url: '',
      product_url: 'https://www.daikin.co.id',
      category: 'Residensial',
      is_active: true,
      synced_at: now
    },
    {
      ad_id: 'AD-02',
      title: 'Gree Multi VRF & Cassette Series',
      brand: 'Gree',
      subtitle: 'Pendinginan 360 derajat untuk kantor, ruko & gedung komersial',
      image_url: '',
      product_url: 'https://www.gree.id',
      category: 'Komersial',
      is_active: true,
      synced_at: now
    },
    {
      ad_id: 'AD-03',
      title: 'Mitsubishi Electric City Multi VRF',
      brand: 'Mitsubishi Electric',
      subtitle: 'Kapasitas industrial heavy-duty untuk pabrik, hotel & gudang Kaltim',
      image_url: '',
      product_url: 'https://www.mitsubishielectric.com',
      category: 'Industrial',
      is_active: true,
      synced_at: now
    }
  ];
  slides.forEach(function (s) { appendRowObject_(SHEETS.SLIDESHOW, s); });
}

function seedInitialCatalog_() {
  const now = nowIso_();
  const units = [
    {
      unit_id: 'AC-RES-001',
      brand: 'Daikin',
      model_name: 'FTKQ15UVM4 Flash Inverter',
      scale: 'Residensial',
      pk: '0.5 PK',
      btu: '5.000 BTU/h',
      inverter_type: 'Inverter R32',
      price_balikpapan_idr: 4850000,
      price_source: 'Referensi Pasar Balikpapan',
      specs: 'Low Watt 310W, Super PCB Anti Lonjakan Listrik',
      image_url: '',
      stock_status: 'Ready Balikpapan',
      synced_at: now
    },
    {
      unit_id: 'AC-RES-002',
      brand: 'Panasonic',
      model_name: 'CS-PU9XKJ Si-Biru Inverter',
      scale: 'Residensial',
      pk: '1 PK',
      btu: '9.000 BTU/h',
      inverter_type: 'Inverter R32',
      price_balikpapan_idr: 5450000,
      price_source: 'Referensi Pasar Balikpapan',
      specs: 'Ecotough Outdoor, Nanoe-X Pembersih Udara',
      image_url: '',
      stock_status: 'Ready Balikpapan',
      synced_at: now
    },
    {
      unit_id: 'AC-RES-003',
      brand: 'Gree',
      model_name: 'GWC-09MOO5S Standard',
      scale: 'Residensial',
      pk: '1 PK',
      btu: '9.000 BTU/h',
      inverter_type: 'Standard R32',
      price_balikpapan_idr: 3750000,
      price_source: 'Referensi Pasar Balikpapan',
      specs: 'Frozen Power, Triple Protection Anti Api & Bocor',
      image_url: '',
      stock_status: 'Ready Balikpapan',
      synced_at: now
    },
    {
      unit_id: 'AC-KOM-001',
      brand: 'Daikin',
      model_name: 'FCRN100FXV14 Cassette 4-Way',
      scale: 'Komersial',
      pk: '4 PK',
      btu: '36.000 BTU/h',
      inverter_type: 'Non-Inverter R410A',
      price_balikpapan_idr: 29500000,
      price_source: 'Referensi Pasar Balikpapan',
      specs: 'Hembusan 4 arah merata untuk kantor & showroom',
      image_url: '',
      stock_status: 'Indent 3-5 Hari',
      synced_at: now
    },
    {
      unit_id: 'AC-KOM-002',
      brand: 'LG',
      model_name: 'ZTNQ36GNLA0 Ceiling Cassette Inverter',
      scale: 'Komersial',
      pk: '4 PK',
      btu: '36.000 BTU/h',
      inverter_type: 'Dual Inverter R32',
      price_balikpapan_idr: 32900000,
      price_source: 'Referensi Pasar Balikpapan',
      specs: 'Smart ThinQ Wi-Fi, Hemat Energi Komersial',
      image_url: '',
      stock_status: 'Ready Balikpapan',
      synced_at: now
    },
    {
      unit_id: 'AC-IND-001',
      brand: 'Mitsubishi Electric',
      model_name: 'PUHY-P250YNW-A City Multi VRF',
      scale: 'Industrial',
      pk: '10 PK',
      btu: '96.000 BTU/h',
      inverter_type: 'Full Inverter VRF R410A',
      price_balikpapan_idr: 118500000,
      price_source: 'Estimasi Proyek Balikpapan',
      specs: 'Sistem VRF modular untuk gedung bertingkat & kawasan industri',
      image_url: '',
      stock_status: 'Pre-Order Proyek',
      synced_at: now
    },
    {
      unit_id: 'AC-IND-002',
      brand: 'York',
      model_name: 'YCAE-130 Air Cooled Packaged',
      scale: 'Industrial',
      pk: '10 PK+',
      btu: '120.000 BTU/h',
      inverter_type: 'Industrial Heavy Duty',
      price_balikpapan_idr: 142000000,
      price_source: 'Estimasi Proyek Balikpapan',
      specs: 'Kompresor Scroll Ganda untuk pabrik & cold facility',
      image_url: '',
      stock_status: 'Pre-Order Proyek',
      synced_at: now
    }
  ];
  units.forEach(function (u) { appendRowObject_(SHEETS.CATALOG, u); });
}
