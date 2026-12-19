package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.CoopViewModel
import com.example.ui.Screen
import com.example.ui.components.GlobalNotificationHost
import com.example.ui.screens.*
import com.example.ui.theme.*

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val viewModel: CoopViewModel = viewModel()
      val currentScreen by viewModel.currentScreen.collectAsState(initial = Screen.Splash)
      val currentUser by viewModel.currentUser.collectAsState()
      val isDarkMode by viewModel.isDarkMode.collectAsState()
      val sessionExpiredDialogVisible by viewModel.sessionExpiredDialogVisible.collectAsState()

      val lifecycleOwner = LocalLifecycleOwner.current
      DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
          if (event == Lifecycle.Event.ON_RESUME) {
            viewModel.onAppResumed()
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
          lifecycleOwner.lifecycle.removeObserver(observer)
        }
      }

      MyApplicationTheme(darkTheme = isDarkMode) {
        Surface(modifier = Modifier.fillMaxSize()) {
          val isMemberAuthenticated = currentUser?.role == "MEMBER"
          val isAdminAuthenticated = currentUser?.role == "SUPER_ADMIN" || currentUser?.role == "STAFF"
          val hasBottomBar = when (currentScreen) {
            is Screen.AdminDashboard -> isAdminAuthenticated
            is Screen.AdminDepositMoney -> isAdminAuthenticated
            is Screen.MemberHome -> isMemberAuthenticated
            else -> false
          }

          Box(modifier = Modifier.fillMaxSize()) {
            when (currentScreen) {
              is Screen.Splash -> SplashScreen(viewModel)
              is Screen.LoginSelection -> LoginSelectionScreen(viewModel)

              is Screen.MemberHome -> if (isMemberAuthenticated) MemberHomeTab(viewModel) else LoginSelectionScreen(viewModel)
              is Screen.MemberLoans -> if (isMemberAuthenticated) MemberLoansTab(viewModel) else LoginSelectionScreen(viewModel)
              is Screen.MemberApplyLoan -> if (isMemberAuthenticated) MemberApplyLoanScreen(viewModel) else LoginSelectionScreen(viewModel)
              is Screen.MemberLoanCalculator -> if (isMemberAuthenticated) MemberLoanCalculatorScreen(viewModel) else LoginSelectionScreen(viewModel)
              is Screen.MemberPassbook -> if (isMemberAuthenticated) MemberPassbookScreen(viewModel) else LoginSelectionScreen(viewModel)
              is Screen.MemberNotices -> if (isMemberAuthenticated) MemberNoticesScreen(viewModel) else LoginSelectionScreen(viewModel)
              is Screen.MemberProfile -> if (isMemberAuthenticated) MemberProfileTab(viewModel) else LoginSelectionScreen(viewModel)
              is Screen.NotificationCenter -> if (isMemberAuthenticated) NotificationCenterScreen(viewModel) else LoginSelectionScreen(viewModel)

              is Screen.AdminDashboard -> if (isAdminAuthenticated) AdminDashboardScreen(viewModel) else LoginSelectionScreen(viewModel)
              is Screen.AdminDepositMoney -> if (isAdminAuthenticated) AdminDepositWithdrawScreen(viewModel) else LoginSelectionScreen(viewModel)
              is Screen.AdminLoanApprovals -> if (isAdminAuthenticated) AdminLoanApprovalsScreen(viewModel) else LoginSelectionScreen(viewModel)
              is Screen.AdminDayBook -> if (isAdminAuthenticated) AdminDayBookScreen(viewModel) else LoginSelectionScreen(viewModel)
              is Screen.AdminMembers -> if (isAdminAuthenticated) AdminMembersScreen(viewModel) else LoginSelectionScreen(viewModel)
              is Screen.AdminReportsExport -> if (isAdminAuthenticated) AdminReportsExportScreen(viewModel) else LoginSelectionScreen(viewModel)
              is Screen.AdminNotices -> if (isAdminAuthenticated) AdminNoticesScreen(viewModel) else LoginSelectionScreen(viewModel)
              is Screen.AdminSettings -> if (isAdminAuthenticated) AdminSettingsScreen(viewModel) else LoginSelectionScreen(viewModel)
            }

            GlobalNotificationHost(
              controller = viewModel.notificationController,
              bottomOffset = if (hasBottomBar) 88.dp else 20.dp
            )
          }

          if (sessionExpiredDialogVisible) {
            SessionExpiredDialog(
              onLoginAgain = { viewModel.dismissSessionExpiredDialog() }
            )
          }
        }
      }
    }
  }
}

@Composable
fun SessionExpiredDialog(onLoginAgain: () -> Unit) {
  AlertDialog(
    onDismissRequest = onLoginAgain,
    properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    containerColor = DarkSurface,
    shape = RoundedCornerShape(20.dp),
    modifier = Modifier.testTag("session_expired_dialog"),
    icon = {
      Icon(
        imageVector = Icons.Default.LockClock,
        contentDescription = "Session Expired",
        tint = ColorWarningGold,
        modifier = Modifier.size(36.dp)
      )
    },
    title = {
      Text(
        text = "Session Expired!",
        color = TextWhite,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp
      )
    },
    text = {
      Text(
        text = "Your 7-day login session has ended. Please log in again to continue.",
        color = TextGray,
        fontSize = 14.sp,
        lineHeight = 20.sp
      )
    },
    confirmButton = {
      Button(
        onClick = onLoginAgain,
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("session_expired_login_again_button")
      ) {
        Text(
          text = "Login Again",
          color = TextWhite,
          fontWeight = FontWeight.Bold,
          fontSize = 15.sp
        )
      }
    }
  )
}
