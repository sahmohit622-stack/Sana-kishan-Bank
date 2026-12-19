package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.CoopViewModel
import com.example.ui.Screen
import com.example.ui.components.DialogNotificationPopupHost
import com.example.ui.components.GlobalNotificationType
import com.example.ui.components.NotificationMessages
import com.example.ui.components.SanaKishanLogo
import com.example.ui.components.rememberFormActionController
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginSelectionScreen(viewModel: CoopViewModel) {
  val isDarkMode by viewModel.isDarkMode.collectAsState()
  val isBusy by viewModel.isOperationInProgress.collectAsStateWithLifecycle()
  val formController = rememberFormActionController()
  var isAdminLoginMode by remember { mutableStateOf(false) }
  var username by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var errorMsg by remember { mutableStateOf("") }
  var rememberMe by remember { mutableStateOf(false) }

  var showForgotPasswordDialog by remember { mutableStateOf(false) }
  var forgotMobileOrId by remember { mutableStateOf("") }
  var forgotReason by remember { mutableStateOf("Forgot login PIN") }
  var forgotSuccessMsg by remember { mutableStateOf("") }

  if (isAdminLoginMode) {
    BackHandler { isAdminLoginMode = false }
  }

  LaunchedEffect(isAdminLoginMode) {
    username = ""
    password = ""
    errorMsg = ""
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(Color(0xFF091F09), DarkBackground, DarkBackground)
        )
      )
  ) {
    // Quick Dark/Light Toggle on top-right
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 16.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.End
    ) {
      ThemeToggleButton(
        isDark = isDarkMode,
        onToggle = { viewModel.toggleDarkMode() }
      )
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Top
    ) {
      Spacer(modifier = Modifier.height(28.dp))

      Box(contentAlignment = Alignment.Center) {
        Surface(
          modifier = Modifier.size(104.dp),
          shape = CircleShape,
          color = PrimaryGreen.copy(alpha = 0.3f)
        ) {}
        SanaKishanLogo(size = 92.dp, elevation = 8.dp)
      }

      Spacer(modifier = Modifier.height(16.dp))

      Text(
        text = "Sana Kishan",
        color = PrimaryGreenLight,
        fontSize = 24.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.5.sp
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = "Sana Kishan Krishi Sahakari Sanstha Ltd",
        color = TextWhite,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = "Pheta-01, Triveni, Bara • Ph: 9845311121 / 9804200591",
        color = TextGray,
        fontSize = 11.sp
      )

      Spacer(modifier = Modifier.height(24.dp))

      Card(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 440.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
      ) {
        Column(
          modifier = Modifier.padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          if (isAdminLoginMode) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center
            ) {
              Icon(
                imageVector = Icons.Default.AdminPanelSettings,
                contentDescription = null,
                tint = PrimaryGreenLight,
                modifier = Modifier.size(20.dp)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Staff / Admin Login",
                color = TextWhite,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
              )
            }
            Spacer(modifier = Modifier.height(18.dp))
          }

            OutlinedTextField(
            value = username,
            onValueChange = {
              username = it
              errorMsg = ""
            },
            placeholder = {
              Text(
                text = if (!isAdminLoginMode) "Enter Member ID or Mobile" else "Enter Admin Username",
                color = TextGray
              )
            },
            label = {
              Text(
                text = if (!isAdminLoginMode) "Member ID / Mobile" else "Staff Username",
                color = TextGray
              )
            },
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = PrimaryGreenLight) },
            modifier = Modifier
              .fillMaxWidth()
              .testTag(if (!isAdminLoginMode) "member_username_input" else "admin_username_input"),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = DarkBackground,
              unfocusedContainerColor = DarkBackground,
              focusedBorderColor = PrimaryGreenLight,
              unfocusedBorderColor = DarkSurfaceVariant,
              focusedTextColor = TextWhite,
              unfocusedTextColor = TextWhite
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true
          )

          Spacer(modifier = Modifier.height(14.dp))

          var passwordVisible by remember { mutableStateOf(false) }

          OutlinedTextField(
            value = password,
            onValueChange = {
              password = it
              errorMsg = ""
            },
            placeholder = { Text("Enter Password or PIN", color = TextGray) },
            label = {
              Text(
                text = if (!isAdminLoginMode) "Password / PIN" else "Admin Password",
                color = TextGray
              )
            },
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = PrimaryGreenLight) },
            trailingIcon = {
              val image = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
              val description = if (passwordVisible) "Hide password" else "Show password"
              IconButton(onClick = { passwordVisible = !passwordVisible }) {
                Icon(imageVector = image, contentDescription = description, tint = PrimaryGreenLight)
              }
            },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            modifier = Modifier
              .fillMaxWidth()
              .testTag(if (!isAdminLoginMode) "member_password_input" else "admin_password_input"),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = DarkBackground,
              unfocusedContainerColor = DarkBackground,
              focusedBorderColor = PrimaryGreenLight,
              unfocusedBorderColor = DarkSurfaceVariant,
              focusedTextColor = TextWhite,
              unfocusedTextColor = TextWhite
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() }),
            singleLine = true
          )

          if (errorMsg.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = errorMsg, color = RedDebit, fontSize = 12.sp)
          }

          if (forgotSuccessMsg.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = forgotSuccessMsg, color = GreenCredit, fontSize = 12.sp)
          }

          Spacer(modifier = Modifier.height(12.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Checkbox(
                checked = rememberMe,
                onCheckedChange = { rememberMe = it },
                colors = CheckboxDefaults.colors(
                  checkedColor = PrimaryGreenLight,
                  uncheckedColor = TextGray
                )
              )
              Text("Remember ID", color = TextGray, fontSize = 12.sp)
            }
            if (!isAdminLoginMode) {
              TextButton(onClick = {
                showForgotPasswordDialog = true
                forgotMobileOrId = username
              }) {
                Text("Forgot PIN?", color = PrimaryGreenLight, fontSize = 12.sp)
              }
            }
          }

          Spacer(modifier = Modifier.height(14.dp))

          Button(
            onClick = {
              formController.dismissKeyboardAndClearFocus()
              val uname = username.trim()
              val pass = password.trim()
              if (uname.isEmpty() || pass.isEmpty()) {
                errorMsg = NotificationMessages.VALIDATION_ERROR
                viewModel.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
                return@Button
              }
              val role = if (!isAdminLoginMode) "MEMBER" else "ADMIN"
              viewModel.login(uname, pass, role) { success, msg ->
                if (success) {
                  if (!isAdminLoginMode) viewModel.navigateTo(Screen.MemberHome)
                  else viewModel.navigateTo(Screen.AdminDashboard)
                } else {
                  errorMsg = msg
                }
              }
            },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .testTag(if (!isAdminLoginMode) "member_login_button" else "admin_login_button")
          ) {
            Icon(Icons.Default.Fingerprint, contentDescription = null, tint = TextWhite)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = if (!isAdminLoginMode) "Login to Member Portal" else "Login to Admin Portal",
              color = TextWhite,
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(28.dp))

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center
        ) {
          Icon(Icons.Default.Shield, contentDescription = null, tint = PrimaryGreenLight, modifier = Modifier.size(14.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "256-Bit Encrypted • Cooperative Banking",
            color = TextGray,
            fontSize = 11.sp
          )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (!isAdminLoginMode) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable { isAdminLoginMode = true }
              .defaultMinSize(minHeight = 48.dp)
              .padding(horizontal = 16.dp, vertical = 8.dp)
              .testTag("staff_admin_login_link")
          ) {
            Icon(
              imageVector = Icons.Default.Lock,
              contentDescription = "Staff / Admin Login",
              tint = PrimaryGreenLight,
              modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Staff / Admin Login",
              color = PrimaryGreenLight,
              fontSize = 12.5.sp,
              fontWeight = FontWeight.SemiBold
            )
          }
        } else {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable { isAdminLoginMode = false }
              .defaultMinSize(minHeight = 48.dp)
              .padding(horizontal = 16.dp, vertical = 8.dp)
              .testTag("back_to_member_login_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back to Member Login",
              tint = PrimaryGreenLight,
              modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Back to Member Login",
              color = PrimaryGreenLight,
              fontSize = 12.5.sp,
              fontWeight = FontWeight.SemiBold
            )
          }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Created by NepaSoft Tech",
          color = PrimaryGreenLight.copy(alpha = 0.85f),
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Medium,
          letterSpacing = 0.5.sp
        )
      }

      Spacer(modifier = Modifier.height(16.dp))
    }

    // Forgot Password Request Dialog
    if (showForgotPasswordDialog) {
      var forgotDialogError by remember { mutableStateOf<String?>(null) }
      AlertDialog(
        onDismissRequest = { if (!isBusy) showForgotPasswordDialog = false },
        containerColor = DarkSurface,
        title = { Text("Request PIN Reset from Admin", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
          val dialogController = rememberFormActionController()
          DialogNotificationPopupHost(viewModel.notificationController)
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Enter your registered Mobile Number or Member ID. The Admin committee will be notified to reset your PIN:", color = TextGray, fontSize = 12.sp)
            OutlinedTextField(
              value = forgotMobileOrId,
              onValueChange = {
                forgotMobileOrId = it
                forgotDialogError = null
              },
              label = { Text("Mobile Number or Member ID", color = TextGray) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
              keyboardActions = KeyboardActions(onDone = { dialogController.dismissKeyboardAndClearFocus() }),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth()
            )
            forgotDialogError?.let { err ->
              Text(text = err, color = RedDebit, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
          }
        },
        confirmButton = {
          val dialogController = rememberFormActionController()
          Button(
            onClick = {
              dialogController.dismissKeyboardAndClearFocus()
              val idTrimmed = forgotMobileOrId.trim()
              if (idTrimmed.isEmpty()) {
                forgotDialogError = NotificationMessages.VALIDATION_ERROR
                viewModel.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
                return@Button
              }
              viewModel.requestPasswordReset(idTrimmed, forgotReason) { success, msg ->
                if (success) {
                  showForgotPasswordDialog = false
                  forgotSuccessMsg = msg
                } else {
                  forgotDialogError = msg
                }
              }
            },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight)
          ) {
            Text("Send Request to Admin")
          }
        },
        dismissButton = {
          TextButton(onClick = { showForgotPasswordDialog = false }, enabled = !isBusy) { Text("Cancel", color = TextGray) }
        }
      )
    }
  }
}

@Composable
fun LoginScreenGeneric(
  title: String,
  roleType: String,
  viewModel: CoopViewModel,
  onBack: () -> Unit
) {
  LoginSelectionScreen(viewModel = viewModel)
}
