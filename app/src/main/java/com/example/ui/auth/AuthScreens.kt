package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.DraggableLiveChatOverlay
import com.example.ui.viewmodel.AuthStep
import com.example.ui.viewmodel.MainUiState

@Composable
fun AuthFlowScreen(
  uiState: MainUiState,
  onLogin: (String, String) -> Unit,
  onRegister: (String, String, String, String) -> Unit,
  onVerifyOtp: (String) -> Unit,
  onResendOtp: () -> Unit,
  onRequestReset: (String) -> Unit,
  onConfirmReset: (String, String, String) -> Unit,
  onSwitchStep: (AuthStep) -> Unit,
) {
  if (uiState.authStep != AuthStep.LOGIN) {
    BackHandler { onSwitchStep(AuthStep.LOGIN) }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    Scaffold { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(
              MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
              MaterialTheme.colorScheme.background,
              MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f),
            )
          )
        )
        .padding(innerPadding)
        .statusBarsPadding()
        .imePadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier = Modifier
          .widthIn(max = 520.dp)
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        // Brand Hero Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Image(
              painter = painterResource(id = R.drawable.ic_app_logo_clean),
              contentDescription = "Logo Halosahabat Nusa",
              modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp)),
            )
            Column {
              Text(
                text = "Halosahabat Nusa",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Solusi AC Residensial • Komersial • Industrial",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Feedback Banner
        AnimatedVisibility(visible = !uiState.errorMessage.isNullOrBlank()) {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .padding(bottom = 12.dp),
          ) {
            Text(
              text = uiState.errorMessage.orEmpty(),
              color = MaterialTheme.colorScheme.onErrorContainer,
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.padding(12.dp),
            )
          }
        }

        AnimatedVisibility(visible = !uiState.statusMessage.isNullOrBlank()) {
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .padding(bottom = 12.dp),
          ) {
            Text(
              text = uiState.statusMessage.orEmpty(),
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.padding(12.dp),
            )
          }
        }

        Card(
          shape = RoundedCornerShape(24.dp),
          elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth(),
        ) {
          when (uiState.authStep) {
            AuthStep.LOGIN -> LoginCardContent(
              isLoading = uiState.isLoading,
              showForgotPassword = uiState.showForgotPassword,
              failedAttempts = uiState.failedLoginCount,
              onLogin = onLogin,
              onGoRegister = { onSwitchStep(AuthStep.REGISTER) },
              onGoForgotPassword = { onSwitchStep(AuthStep.RESET_PASSWORD) },
            )

            AuthStep.REGISTER -> RegisterCardContent(
              isLoading = uiState.isLoading,
              onRegister = onRegister,
              onBack = { onSwitchStep(AuthStep.LOGIN) },
            )

            AuthStep.VERIFY_OTP -> VerifyOtpCardContent(
              email = uiState.pendingVerificationEmail.ifBlank { uiState.pendingVerificationIdentifier },
              isLoading = uiState.isLoading,
              onVerify = onVerifyOtp,
              onResend = onResendOtp,
              onBack = { onSwitchStep(AuthStep.LOGIN) },
            )

            AuthStep.RESET_PASSWORD -> ResetPasswordCardContent(
              isLoading = uiState.isLoading,
              onRequestReset = onRequestReset,
              onConfirmReset = onConfirmReset,
              onBack = { onSwitchStep(AuthStep.LOGIN) },
            )
          }
        }

        Spacer(modifier = Modifier.height(88.dp))
      }
    }
    }
    DraggableLiveChatOverlay(
      modifier = Modifier.navigationBarsPadding(),
      defaultBottomPadding = 24.dp,
    )
  }
}

@Composable
private fun LoginCardContent(
  isLoading: Boolean,
  showForgotPassword: Boolean,
  failedAttempts: Int,
  onLogin: (String, String) -> Unit,
  onGoRegister: () -> Unit,
  onGoForgotPassword: () -> Unit,
) {
  var username by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(22.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text(
      text = "Masuk Akun",
      style = MaterialTheme.typography.headlineSmall,
      fontWeight = FontWeight.Bold,
    )
    Text(
      text = "Silakan masuk untuk memesan jasa cuci, servis, bongkar pasang, atau pembelian unit AC.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    OutlinedTextField(
      value = username,
      onValueChange = { username = it },
      label = { Text("Username") },
      leadingIcon = { Icon(Icons.Filled.Person, contentDescription = "Username") },
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("login_username_input"),
    )

    OutlinedTextField(
      value = password,
      onValueChange = { password = it },
      label = { Text("Password") },
      leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = "Password") },
      trailingIcon = {
        IconButton(onClick = { showPassword = !showPassword }) {
          Icon(
            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
            contentDescription = "Tampilkan password",
          )
        }
      },
      visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("login_password_input"),
    )

    Button(
      onClick = { onLogin(username, password) },
      enabled = !isLoading && username.isNotBlank() && password.isNotBlank(),
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier
        .fillMaxWidth()
        .height(50.dp)
        .testTag("login_button"),
    ) {
      if (isLoading) {
        CircularProgressIndicator(
          modifier = Modifier.size(20.dp),
          strokeWidth = 2.dp,
          color = MaterialTheme.colorScheme.onPrimary,
        )
        Spacer(modifier = Modifier.width(8.dp))
      }
      Text("Masuk", style = MaterialTheme.typography.labelLarge)
    }

    // Tepat di bawah tombol Masuk: "Belum punya akun? Daftar sekarang"
    TextButton(
      onClick = onGoRegister,
      modifier = Modifier
        .align(Alignment.CenterHorizontally)
        .testTag("register_now_link"),
    ) {
      Text(
        text = "Belum punya akun? Daftar sekarang",
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
      )
    }

    // Muncul setelah 5x salah memasukkan username atau password
    AnimatedVisibility(visible = showForgotPassword || failedAttempts >= 5) {
      Surface(
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = "Anda telah gagal login $failedAttempts kali.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
          )
          TextButton(
            onClick = onGoForgotPassword,
            modifier = Modifier.testTag("forgot_password_reset_link"),
          ) {
            Text(
              text = "Lupa password? Reset via email",
              fontWeight = FontWeight.Bold,
              textDecoration = TextDecoration.Underline,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RegisterCardContent(
  isLoading: Boolean,
  onRegister: (String, String, String, String) -> Unit,
  onBack: () -> Unit,
) {
  var username by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }
  var showConfirmPassword by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(22.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("register_back_button")) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali ke Masuk")
      }
      Text(
        text = "Daftar Akun Baru",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
    }

    OutlinedTextField(
      value = username,
      onValueChange = { username = it },
      label = { Text("Username") },
      leadingIcon = { Icon(Icons.Filled.Person, contentDescription = "Username") },
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("register_username_input"),
    )

    OutlinedTextField(
      value = email,
      onValueChange = { email = it },
      label = { Text("Email") },
      leadingIcon = { Icon(Icons.Filled.Email, contentDescription = "Email") },
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("register_email_input"),
    )

    OutlinedTextField(
      value = password,
      onValueChange = { password = it },
      label = { Text("Password") },
      leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = "Password") },
      trailingIcon = {
        IconButton(
          onClick = { showPassword = !showPassword },
          modifier = Modifier.testTag("register_toggle_password"),
        ) {
          Icon(
            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
            contentDescription = if (showPassword) "Sembunyikan password" else "Tampilkan password",
          )
        }
      },
      visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("register_password_input"),
    )

    OutlinedTextField(
      value = confirmPassword,
      onValueChange = { confirmPassword = it },
      label = { Text("Ulangi Password") },
      leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = "Ulangi Password") },
      trailingIcon = {
        IconButton(
          onClick = { showConfirmPassword = !showConfirmPassword },
          modifier = Modifier.testTag("register_toggle_confirm_password"),
        ) {
          Icon(
            imageVector = if (showConfirmPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
            contentDescription = if (showConfirmPassword) "Sembunyikan ulangi password" else "Tampilkan ulangi password",
          )
        }
      },
      visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("register_confirm_password_input"),
    )

    Button(
      onClick = { onRegister(username, password, confirmPassword, email) },
      enabled = !isLoading,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier
        .fillMaxWidth()
        .height(50.dp)
        .testTag("register_submit_button"),
    ) {
      if (isLoading) {
        CircularProgressIndicator(
          modifier = Modifier.size(20.dp),
          strokeWidth = 2.dp,
          color = MaterialTheme.colorScheme.onPrimary,
        )
        Spacer(modifier = Modifier.width(8.dp))
      }
      Text("Daftar & Kirim Kode Verifikasi")
    }
  }
}

@Composable
private fun VerifyOtpCardContent(
  email: String,
  isLoading: Boolean,
  onVerify: (String) -> Unit,
  onResend: () -> Unit,
  onBack: () -> Unit,
) {
  var otpCode by remember { mutableStateOf("") }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(22.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
      }
      Text(
        text = "Verifikasi Kode Email",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    }

    Box(
      modifier = Modifier
        .size(64.dp)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.primaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Filled.MarkEmailRead,
        contentDescription = "Email Verifikasi",
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(32.dp),
      )
    }

    Text(
      text = "Masukkan 6 digit kode verifikasi yang dikirim ke email $email.",
      style = MaterialTheme.typography.bodyMedium,
      textAlign = TextAlign.Center,
    )

    OutlinedTextField(
      value = otpCode,
      onValueChange = { if (it.length <= 6) otpCode = it },
      label = { Text("Kode Verifikasi (OTP)") },
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("verify_otp_input"),
    )

    Button(
      onClick = { onVerify(otpCode) },
      enabled = !isLoading && otpCode.length >= 4,
      modifier = Modifier
        .fillMaxWidth()
        .height(50.dp)
        .testTag("verify_otp_button"),
    ) {
      Text("Verifikasi Akun")
    }

    TextButton(
      onClick = onResend,
      enabled = !isLoading,
      modifier = Modifier.testTag("resend_otp_button"),
    ) {
      Text("Kirim Ulang Kode Verifikasi")
    }
  }
}

@Composable
private fun ResetPasswordCardContent(
  isLoading: Boolean,
  onRequestReset: (String) -> Unit,
  onConfirmReset: (String, String, String) -> Unit,
  onBack: () -> Unit,
) {
  var email by remember { mutableStateOf("") }
  var otp by remember { mutableStateOf("") }
  var newPassword by remember { mutableStateOf("") }
  var showNewPassword by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(22.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
      }
      Text(
        text = "Reset Password via Email",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    }

    OutlinedTextField(
      value = email,
      onValueChange = { email = it },
      label = { Text("Email Terdaftar") },
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("reset_email_input"),
    )

    OutlinedButton(
      onClick = { onRequestReset(email) },
      enabled = !isLoading && email.isNotBlank(),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("reset_send_code_button"),
    ) {
      Text("Kirim Kode Reset ke Email")
    }

    OutlinedTextField(
      value = otp,
      onValueChange = { otp = it },
      label = { Text("Kode Reset dari Email") },
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("reset_otp_input"),
    )

    OutlinedTextField(
      value = newPassword,
      onValueChange = { newPassword = it },
      label = { Text("Password Baru (min 6 karakter)") },
      trailingIcon = {
        IconButton(onClick = { showNewPassword = !showNewPassword }) {
          Icon(
            imageVector = if (showNewPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
            contentDescription = if (showNewPassword) "Sembunyikan password baru" else "Tampilkan password baru",
          )
        }
      },
      visualTransformation = if (showNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("reset_new_password_input"),
    )

    Button(
      onClick = { onConfirmReset(email, otp, newPassword) },
      enabled = !isLoading && email.isNotBlank() && otp.isNotBlank() && newPassword.length >= 6,
      modifier = Modifier
        .fillMaxWidth()
        .height(50.dp)
        .testTag("reset_confirm_button"),
    ) {
      Text("Simpan Password Baru")
    }
  }
}
