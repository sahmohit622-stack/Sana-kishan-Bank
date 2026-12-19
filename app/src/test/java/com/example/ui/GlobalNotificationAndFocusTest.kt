package com.example.ui

import android.app.Application
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.CoopRepository
import com.example.data.MemberEntity
import com.example.data.NotificationEntity
import com.example.data.UserEntity
import com.example.security.FakeServerMemberSessionBackend
import com.example.security.JvmFallbackAesSessionCipher
import com.example.security.MemberSessionManager
import com.example.security.MemberSessionStorage
import com.example.security.MutableSessionClock
import com.example.ui.components.AppNotificationHub
import com.example.ui.components.DialogNotificationPopupHost
import com.example.ui.components.GlobalNotificationController
import com.example.ui.components.GlobalNotificationHost
import com.example.ui.components.GlobalNotificationType
import com.example.ui.components.NotificationMessages
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.LoginSelectionScreen
import com.example.ui.screens.MemberApplyLoanScreen
import com.example.ui.screens.MemberHomeTab
import com.example.ui.screens.NotificationCenterScreen
import com.example.ui.screens.ToggleMemberStatusAuthConfirmationDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.util.NetworkConnectivityChecker
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GlobalNotificationAndFocusTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private lateinit var app: Application

  @Before
  fun setUp() {
    app = ApplicationProvider.getApplicationContext()
    if (FirebaseApp.getApps(app).isEmpty()) {
      FirebaseApp.initializeApp(
        app,
        FirebaseOptions.Builder()
          .setApplicationId("1:1234567890:android:test")
          .setApiKey("AIzaSyTestKeyForUnitTestsOnly1234567")
          .setProjectId("test-project")
          .build()
      )
    }
    AppNotificationHub.dismiss()
  }

  @After
  fun tearDown() {
    AppNotificationHub.dismiss()
  }

  private fun waitForCondition(timeoutMs: Long = 5000L, condition: () -> Boolean) {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (!condition() && System.currentTimeMillis() < deadline) {
      Shadows.shadowOf(Looper.getMainLooper()).idle()
      Thread.sleep(15)
    }
    Shadows.shadowOf(Looper.getMainLooper()).idle()
    assertTrue("Condition not satisfied within ${timeoutMs}ms", condition())
  }

  @Test
  fun exact_notification_messages_match_required_constants() {
    assertEquals("Successfully Saved!", NotificationMessages.SAVE)
    assertEquals("Successfully Updated!", NotificationMessages.UPDATE)
    assertEquals("Successfully Deleted!", NotificationMessages.DELETE)
    assertEquals("Successfully Submitted!", NotificationMessages.SUBMIT)
    assertEquals("Receipt Updated Successfully!", NotificationMessages.RECEIPT)
    assertEquals("Saving data...", NotificationMessages.LOADING)
    assertEquals("Please wait...", NotificationMessages.CLOUD_SYNC)
    assertEquals("Network connection unavailable.", NotificationMessages.NETWORK_ERROR)
    assertEquals("Something went wrong. Please try again.", NotificationMessages.GENERAL_ERROR)
    assertEquals("Please fill in all required fields.", NotificationMessages.VALIDATION_ERROR)
    assertEquals("Login Successful!", NotificationMessages.LOGIN_SUCCESS)
    assertEquals("Logged Out Successfully!", NotificationMessages.LOGOUT_SUCCESS)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun notification_controller_replaces_loading_in_place_and_auto_dismisses_smoothly() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val scope = CoroutineScope(SupervisorJob() + dispatcher)
    val controller = GlobalNotificationController(scope = scope, autoDismissDurationMs = 2600L)

    // 1. Show loading — must stay active without auto-dismissing
    controller.showNotification(NotificationMessages.LOADING, GlobalNotificationType.LOADING)
    val loadingState = controller.currentNotification.value
    assertNotNull(loadingState)
    assertEquals("Saving data...", loadingState?.message)
    assertEquals(GlobalNotificationType.LOADING, loadingState?.type)

    advanceTimeBy(5000L)
    runCurrent()
    assertNotNull("Loading notification must remain visible until operation finishes", controller.currentNotification.value)

    // 2. Replace with success in-place (preserves id so there is zero flash/duplicate)
    controller.showNotification(NotificationMessages.SAVE, GlobalNotificationType.SUCCESS)
    val successState = controller.currentNotification.value
    assertNotNull(successState)
    assertEquals(loadingState?.id, successState?.id)
    assertEquals("Successfully Saved!", successState?.message)
    assertEquals(GlobalNotificationType.SUCCESS, successState?.type)

    // 3. Remains visible just before 2600ms and auto-dismisses at 2600ms
    advanceTimeBy(2500L)
    runCurrent()
    assertNotNull(controller.currentNotification.value)

    advanceTimeBy(150L)
    runCurrent()
    assertNull("Success notification should auto-dismiss after 2600ms", controller.currentNotification.value)
  }

  @Test
  fun offline_and_error_guards_never_emit_success_and_prevent_duplicate_clicks() {
    val vm = CoopViewModel(app)
    val customScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    vm.notificationController = GlobalNotificationController(scope = customScope, autoDismissDurationMs = 2600L)

    // 1. Offline check
    vm.networkChecker = object : NetworkConnectivityChecker {
      override fun isNetworkAvailable(): Boolean = false
    }
    var offlineErrorCallback = ""
    var offlineDoneCalled = false
    vm.publishNotice(
      title = "Offline Notice",
      content = "Body",
      priority = "Normal",
      onError = { offlineErrorCallback = it },
      onDone = { offlineDoneCalled = true }
    )
    waitForCondition { !vm.isOperationInProgress.value && offlineErrorCallback.isNotEmpty() }
    assertFalse("onDone must not run when offline", offlineDoneCalled)
    assertEquals(NotificationMessages.NETWORK_ERROR, offlineErrorCallback)
    assertEquals(
      NotificationMessages.NETWORK_ERROR,
      vm.notificationController.currentNotification.value?.message
    )

    // 2. Backend exception check (online)
    vm.networkChecker = object : NetworkConnectivityChecker {
      override fun isNetworkAvailable(): Boolean = true
    }
    vm.testBackendHook = { throw RuntimeException("Simulated server failure") }
    var backendErr = ""
    var backendDone = false
    vm.updateCoopSettings(
      president = "Test President",
      treasurer = "Test Treasurer",
      coopName = "Sana Kishan",
      address = "Pheta-01",
      regNo = "142/065/066",
      onError = { backendErr = it },
      onDone = { backendDone = true }
    )
    waitForCondition { !vm.isOperationInProgress.value && backendErr.isNotEmpty() }
    assertFalse("onDone must not run when backend throws", backendDone)
    assertEquals(NotificationMessages.GENERAL_ERROR, backendErr)
    assertEquals(
      NotificationMessages.GENERAL_ERROR,
      vm.notificationController.currentNotification.value?.message
    )

    // 3. Online success flow
    var hookInvokeCount = 0
    vm.testBackendHook = { hookInvokeCount++ }

    var doneCount = 0
    vm.publishNotice(
      title = "Valid Notice",
      content = "Annual General Meeting",
      priority = "Normal",
      onDone = { doneCount++ }
    )
    waitForCondition { doneCount == 1 && !vm.isOperationInProgress.value }
    assertEquals(NotificationMessages.SUBMIT, vm.notificationController.currentNotification.value?.message)
    assertEquals(1, hookInvokeCount)

    // 4. Receipt Settings Update & Logout notifications
    vm.updateCoopSettings(
      president = "President",
      treasurer = "Treasurer",
      coopName = "Sana Kishan Krishi Sahakari Sanstha Ltd",
      address = "Pheta-01, Triveni, Bara",
      regNo = "999/083",
      onDone = { doneCount++ }
    )
    waitForCondition { doneCount == 2 && !vm.isOperationInProgress.value }
    assertEquals(NotificationMessages.RECEIPT, vm.notificationController.currentNotification.value?.message)

    vm.logout()
    assertEquals(NotificationMessages.LOGOUT_SUCCESS, vm.notificationController.currentNotification.value?.message)
  }

  @Test
  fun duplicate_submission_is_blocked_while_operation_in_progress() {
    val vm = CoopViewModel(app)
    val customScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    vm.notificationController = GlobalNotificationController(scope = customScope, autoDismissDurationMs = 2600L)
    vm.networkChecker = object : NetworkConnectivityChecker {
      override fun isNetworkAvailable(): Boolean = true
    }

    var backendCalls = 0
    vm.testBackendHook = {
      backendCalls++
      Thread.sleep(60)
    }

    var results = 0
    vm.publishNotice("Notice A", "Body A", "Normal") { results++ }
    // Immediate duplicate click while first operation hasn't completed
    vm.publishNotice("Notice B", "Body B", "Normal") { results++ }

    waitForCondition { !vm.isOperationInProgress.value && results >= 1 }
    assertEquals("Duplicate submission must only invoke backend once", 1, backendCalls)
    assertEquals("Duplicate submission must only invoke callback once", 1, results)
  }

  @Test
  fun global_notification_host_and_dialog_host_never_render_duplicates() {
    val controller = GlobalNotificationController(autoDismissDurationMs = 5000L)
    val showDialog = mutableStateOf(false)

    composeTestRule.setContent {
      MyApplicationTheme {
        Box(modifier = Modifier.fillMaxSize()) {
          Button(onClick = { showDialog.value = true }) {
            Text("Open Dialog")
          }
          if (showDialog.value) {
            AlertDialog(
              onDismissRequest = { showDialog.value = false },
              title = { Text("Sample Form") },
              text = {
                DialogNotificationPopupHost(controller = controller)
                Text("Dialog Content")
              },
              confirmButton = {
                Button(onClick = { showDialog.value = false }) { Text("Close") }
              }
            )
          }
          GlobalNotificationHost(
            controller = controller,
            bottomOffset = 88.dp
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    // Emit notification on root host
    controller.showNotification(NotificationMessages.LOADING, GlobalNotificationType.LOADING)
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithTag("global_notification_banner").assertCountEquals(1)
    composeTestRule.onNodeWithText("Saving data...").assertIsDisplayed()

    // Open dialog -> root GlobalNotificationHost yields, DialogNotificationPopupHost renders single banner above dialog
    composeTestRule.onNodeWithText("Open Dialog").performClick()
    composeTestRule.waitForIdle()
    controller.showNotification(NotificationMessages.SAVE, GlobalNotificationType.SUCCESS)
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithTag("global_notification_banner").assertCountEquals(1)
    composeTestRule.onNodeWithText("Successfully Saved!").assertIsDisplayed()

    // Close dialog -> root host resumes rendering single banner cleanly
    composeTestRule.onNodeWithText("Close").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithTag("global_notification_banner").assertCountEquals(1)
    composeTestRule.onNodeWithText("Successfully Saved!").assertIsDisplayed()
  }

  @Test
  fun login_screen_validation_focus_clearing_offline_preservation_and_online_login() {
    val vm = CoopViewModel(app)
    val dao = AppDatabase.getDatabase(app).coopDao()
    val serverClock = MutableSessionClock()
    val storage = MemberSessionStorage(app, JvmFallbackAesSessionCipher())
    storage.clearSession()
    vm.memberSessionManager = MemberSessionManager(
      storage = storage,
      backend = FakeServerMemberSessionBackend(serverClock),
      dao = dao,
      clock = serverClock
    )

    runBlocking {
      dao.insertMember(
        MemberEntity(
          id = 77L,
          membershipNumber = "SKS-2083-077",
          fullName = "Test Farmer",
          citizenshipNo = "777-888",
          mobile = "9877777777",
          address = "Pheta-01",
          status = "Active"
        )
      )
      dao.insertUser(
        UserEntity(
          id = 77L,
          username = "9877777777",
          passwordHash = "4321",
          role = "MEMBER",
          memberId = 77L,
          fullName = "Test Farmer",
          status = "Active"
        )
      )
    }

    var online = false
    vm.networkChecker = object : NetworkConnectivityChecker {
      override fun isNetworkAvailable(): Boolean = online
    }

    composeTestRule.setContent {
      MyApplicationTheme {
        Box(modifier = Modifier.fillMaxSize()) {
          LoginSelectionScreen(viewModel = vm)
          GlobalNotificationHost(
            controller = vm.notificationController,
            bottomOffset = 20.dp
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    // 1. Blank click emits VALIDATION_ERROR and does not navigate
    composeTestRule.onNodeWithTag("member_login_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("global_notification_text")
      .assertTextEquals(NotificationMessages.VALIDATION_ERROR)
    composeTestRule.onAllNodesWithText(NotificationMessages.VALIDATION_ERROR).assertCountEquals(2)
    assertEquals(Screen.Splash, vm.currentScreen.value)

    // 2. Type credentials so password field is actively focused (cursor active)
    composeTestRule.onNodeWithTag("member_username_input").performScrollTo().performTextInput("9877777777")
    composeTestRule.onNodeWithTag("member_password_input").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("member_password_input").performTextInput("4321")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("member_password_input").assertIsFocused()

    // 3. Tap Login while OFFLINE -> clears focus/cursor, shows network error, preserves typed text
    composeTestRule.onNodeWithTag("member_login_button").performScrollTo().performClick()
    waitForCondition {
      !vm.isOperationInProgress.value &&
        vm.notificationController.currentNotification.value?.message == NotificationMessages.NETWORK_ERROR
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("member_username_input").assertIsNotFocused()
    composeTestRule.onNodeWithTag("member_password_input").assertIsNotFocused()
    composeTestRule.onNodeWithTag("member_username_input").assertTextContains("9877777777")
    composeTestRule.onAllNodesWithText(NotificationMessages.NETWORK_ERROR).assertCountEquals(2) // inline error + popup
    composeTestRule.onNodeWithTag("global_notification_text")
      .assertTextEquals(NotificationMessages.NETWORK_ERROR)

    // 4. Switch ONLINE and click Login again -> succeeds & navigates to MemberHome with preserved inputs
    online = true
    composeTestRule.onNodeWithTag("member_login_button").performScrollTo().performClick()
    waitForCondition {
      vm.currentScreen.value == Screen.MemberHome && !vm.isOperationInProgress.value
    }
    composeTestRule.waitForIdle()
    assertEquals(
      NotificationMessages.LOGIN_SUCCESS,
      vm.notificationController.currentNotification.value?.message
    )
    composeTestRule.onNodeWithTag("global_notification_text")
      .assertTextEquals(NotificationMessages.LOGIN_SUCCESS)
    storage.clearSession()
  }

  @Test
  fun apply_loan_screen_clears_focus_preserves_input_on_error_and_validates_blank() {
    val vm = CoopViewModel(app)
    vm.networkChecker = object : NetworkConnectivityChecker {
      override fun isNetworkAvailable(): Boolean = false
    }

    composeTestRule.setContent {
      MyApplicationTheme {
        Box(modifier = Modifier.fillMaxSize()) {
          MemberApplyLoanScreen(viewModel = vm)
          GlobalNotificationHost(
            controller = vm.notificationController,
            bottomOffset = 20.dp
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    // 1. Blank submit -> validation warning
    composeTestRule.onNodeWithText("Submit Loan Application").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("global_notification_text")
      .assertTextEquals(NotificationMessages.VALIDATION_ERROR)

    // 2. Type amount -> focus field -> submit offline -> clears focus, preserves amount, shows network error
    val editableNodes = composeTestRule.onAllNodes(hasSetTextAction())
    editableNodes[0].performScrollTo().performClick()
    editableNodes[0].performTextInput("15000")
    composeTestRule.waitForIdle()
    editableNodes[0].assertIsFocused()

    composeTestRule.onNodeWithText("Submit Loan Application").performScrollTo().performClick()
    waitForCondition {
      !vm.isOperationInProgress.value &&
        vm.notificationController.currentNotification.value?.message == NotificationMessages.NETWORK_ERROR
    }
    composeTestRule.waitForIdle()

    editableNodes[0].assertIsNotFocused()
    editableNodes[0].assertTextContains("15000")
    composeTestRule.onNodeWithTag("global_notification_text")
      .assertTextEquals(NotificationMessages.NETWORK_ERROR)
  }

  @Test
  fun toggle_member_status_dialog_highlights_actual_status_and_requires_change() {
    val activeMember = MemberEntity(
      id = 101L,
      membershipNumber = "SKS-2083-101",
      fullName = "Active Member",
      citizenshipNo = "101-101",
      mobile = "9800000101",
      address = "Pheta-01",
      status = "Active"
    )
    val blockedMember = activeMember.copy(id = 102L, fullName = "Blocked Member", status = "Blocked")
    val inactiveMember = activeMember.copy(id = 103L, fullName = "Inactive Member", status = "Inactive")

    val currentMemberState = mutableStateOf(activeMember)

    composeTestRule.setContent {
      MyApplicationTheme {
        ToggleMemberStatusAuthConfirmationDialog(
          member = currentMemberState.value,
          onDismiss = {},
          onConfirmStatusChange = { _, _, _, _ -> }
        )
      }
    }
    composeTestRule.waitForIdle()

    // 1. Active member opens with Active highlighted (green) and confirm disabled
    composeTestRule.onNodeWithTag("status_option_active").assertIsSelected()
    composeTestRule.onNodeWithTag("status_option_blocked").assertIsNotSelected()
    composeTestRule.onNodeWithTag("status_option_inactive").assertIsNotSelected()
    composeTestRule.onNodeWithTag("confirm_status_change_button").assertIsNotEnabled()
    composeTestRule.onNodeWithText("Currently Active").assertIsDisplayed()

    // Switching to Blocked enables confirm button with "Verify & Set Blocked"
    composeTestRule.onNodeWithTag("status_option_blocked").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_option_blocked").assertIsSelected()
    composeTestRule.onNodeWithTag("confirm_status_change_button").assertIsEnabled()
    composeTestRule.onNodeWithText("Verify & Set Blocked").assertIsDisplayed()

    // 2. Blocked member opens with Blocked highlighted (red) and confirm disabled
    currentMemberState.value = blockedMember
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_option_blocked").assertIsSelected()
    composeTestRule.onNodeWithTag("status_option_active").assertIsNotSelected()
    composeTestRule.onNodeWithTag("confirm_status_change_button").assertIsNotEnabled()
    composeTestRule.onNodeWithText("Currently Blocked").assertIsDisplayed()

    // 3. Inactive member opens with Inactive highlighted (orange) and confirm disabled
    currentMemberState.value = inactiveMember
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_option_inactive").assertIsSelected()
    composeTestRule.onNodeWithTag("status_option_active").assertIsNotSelected()
    composeTestRule.onNodeWithTag("confirm_status_change_button").assertIsNotEnabled()
    composeTestRule.onNodeWithText("Currently Inactive").assertIsDisplayed()
  }

  @Test
  fun blocked_member_shows_status_on_home_and_blocks_transactions_and_loans() {
    val vm = CoopViewModel(app)
    val customScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    vm.notificationController = GlobalNotificationController(scope = customScope, autoDismissDurationMs = 2600L)
    vm.networkChecker = object : NetworkConnectivityChecker {
      override fun isNetworkAvailable(): Boolean = true
    }

    val dao = AppDatabase.getDatabase(app).coopDao()
    val serverClock = MutableSessionClock()
    val storage = MemberSessionStorage(app, JvmFallbackAesSessionCipher())
    storage.clearSession()
    val sessionManager = MemberSessionManager(
      storage = storage,
      backend = FakeServerMemberSessionBackend(serverClock),
      dao = dao,
      clock = serverClock
    )
    vm.memberSessionManager = sessionManager

    val blockedMemberId = 205L
    val initialMember = MemberEntity(
      id = blockedMemberId,
      membershipNumber = "SKS-2083-205",
      fullName = "Sita Devi",
      citizenshipNo = "205-205",
      mobile = "9811112205",
      address = "Pheta-01",
      totalSavings = 5000.0,
      status = "Active"
    )
    runBlocking {
      dao.insertMember(initialMember)
      dao.insertUser(
        UserEntity(
          id = 205L,
          username = "9811112205",
          passwordHash = "1234",
          role = "MEMBER",
          memberId = blockedMemberId,
          fullName = "Sita Devi",
          status = "Active"
        )
      )
    }

    var loggedIn = false
    vm.login("9811112205", "1234", "MEMBER") { ok, _ ->
      loggedIn = ok
    }
    waitForCondition { loggedIn && !vm.isOperationInProgress.value }
    vm.navigateTo(Screen.MemberHome)
    assertEquals(Screen.MemberHome, vm.currentScreen.value)

    // Admin blocks the member account in the database
    runBlocking {
      dao.updateMember(initialMember.copy(status = "Blocked"))
    }

    // Backend ViewModel rules: deposit, withdrawal, and loan apply must fail for Blocked account
    var depositErr = ""
    vm.recordCashDeposit(memberId = blockedMemberId, amount = 1000.0, onError = { depositErr = it }) {}
    waitForCondition { !vm.isOperationInProgress.value && depositErr.isNotEmpty() }
    assertTrue(depositErr.contains("Blocked", ignoreCase = true))

    var withdrawErr = ""
    vm.recordCashWithdrawal(memberId = blockedMemberId, amount = 500.0, onError = { withdrawErr = it }) {}
    waitForCondition { !vm.isOperationInProgress.value && withdrawErr.isNotEmpty() }
    assertTrue(withdrawErr.contains("Blocked", ignoreCase = true))

    var loanErr = ""
    vm.applyLoan(
      loanType = "Agricultural",
      amount = 10000.0,
      tenure = 12,
      purpose = "Seeds",
      collateral = "Land",
      onError = { loanErr = it },
      onDone = {}
    )
    waitForCondition { !vm.isOperationInProgress.value && loanErr.isNotEmpty() }
    assertTrue(loanErr.contains("Blocked", ignoreCase = true))

    val memberAfter = runBlocking { dao.getMemberById(blockedMemberId) }
    assertEquals(5000.0, memberAfter?.totalSavings ?: 0.0, 0.01)

    // UI verification: MemberHomeTab displays BLOCKED badge + warning banner + disables Apply Loan action
    composeTestRule.setContent {
      MyApplicationTheme {
        MemberHomeTab(viewModel = vm)
      }
    }
    waitForCondition { vm.currentMember.value?.id == blockedMemberId && vm.currentMember.value?.status == "Blocked" }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("member_account_blocked_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("member_home_account_status_badge").assertIsDisplayed()
    composeTestRule.onNodeWithText("Account Status: BLOCKED (ब्लक)").assertIsDisplayed()
    composeTestRule.onNodeWithTag("member_home_list")
      .performScrollToNode(hasTestTag("member_home_apply_loan_action"))
    composeTestRule.onNodeWithTag("member_home_apply_loan_action").assertIsNotEnabled()

    storage.clearSession()
  }

  @Test
  fun logout_confirmation_dialog_shows_logout_and_cancel_on_admin_and_member() {
    val vm = CoopViewModel(app)
    val customScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    vm.notificationController = GlobalNotificationController(scope = customScope, autoDismissDurationMs = 2600L)
    vm.networkChecker = object : NetworkConnectivityChecker {
      override fun isNetworkAvailable(): Boolean = true
    }

    val dao = AppDatabase.getDatabase(app).coopDao()
    val serverClock = MutableSessionClock()
    val storage = MemberSessionStorage(app, JvmFallbackAesSessionCipher())
    storage.clearSession()
    vm.memberSessionManager = MemberSessionManager(
      storage = storage,
      backend = FakeServerMemberSessionBackend(serverClock),
      dao = dao,
      clock = serverClock
    )

    runBlocking {
      dao.insertMember(
        MemberEntity(
          id = 309L,
          membershipNumber = "SKS-2083-309",
          fullName = "Active Logout Member",
          citizenshipNo = "309-309",
          mobile = "9833330309",
          address = "Pheta-01",
          status = "Active"
        )
      )
      dao.insertUser(
        UserEntity(
          id = 309L,
          username = "9833330309",
          passwordHash = "1234",
          role = "MEMBER",
          memberId = 309L,
          fullName = "Active Logout Member",
          status = "Active"
        )
      )
    }

    // Authenticate real Admin first
    var adminLoggedIn = false
    vm.login("admin", "admin123", "ADMIN") { ok, _ ->
      adminLoggedIn = ok
    }
    waitForCondition { adminLoggedIn && !vm.isOperationInProgress.value }
    vm.navigateTo(Screen.AdminDashboard)
    assertEquals(Screen.AdminDashboard, vm.currentScreen.value)

    // 1. Admin Dashboard logout confirmation
    val showAdmin = mutableStateOf(true)
    composeTestRule.setContent {
      MyApplicationTheme {
        if (showAdmin.value) {
          AdminDashboardScreen(viewModel = vm)
        } else {
          MemberHomeTab(viewModel = vm)
        }
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_logout_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("logout_confirmation_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("Confirm Logout").assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_logout_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cancel_logout_button").assertIsDisplayed()

    // Cancel keeps user on AdminDashboard
    composeTestRule.onNodeWithTag("cancel_logout_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithTag("logout_confirmation_dialog").assertCountEquals(0)
    assertEquals(Screen.AdminDashboard, vm.currentScreen.value)

    // Logout logs user out
    composeTestRule.onNodeWithTag("admin_logout_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_logout_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(Screen.LoginSelection, vm.currentScreen.value)
    assertEquals(NotificationMessages.LOGOUT_SUCCESS, vm.notificationController.currentNotification.value?.message)

    // 2. Member Home logout confirmation
    AppNotificationHub.dismiss()
    var memberLoggedIn = false
    vm.login("9833330309", "1234", "MEMBER") { ok, _ ->
      memberLoggedIn = ok
    }
    waitForCondition { memberLoggedIn && !vm.isOperationInProgress.value }
    vm.navigateTo(Screen.MemberHome)
    assertEquals(Screen.MemberHome, vm.currentScreen.value)
    showAdmin.value = false
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("member_home_logout_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("logout_confirmation_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cancel_logout_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(Screen.MemberHome, vm.currentScreen.value)

    composeTestRule.onNodeWithTag("member_home_logout_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_logout_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(Screen.LoginSelection, vm.currentScreen.value)
    assertEquals(NotificationMessages.LOGOUT_SUCCESS, vm.notificationController.currentNotification.value?.message)
    storage.clearSession()
  }

  @Test
  fun member_notification_badge_excludes_notice_orphan_and_read_notifications() {
    val vm = CoopViewModel(app)
    val customScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    vm.notificationController = GlobalNotificationController(scope = customScope, autoDismissDurationMs = 2600L)
    vm.networkChecker = object : NetworkConnectivityChecker {
      override fun isNetworkAvailable(): Boolean = true
    }

    val dao = AppDatabase.getDatabase(app).coopDao()
    val serverClock = MutableSessionClock()
    val storage = MemberSessionStorage(app, JvmFallbackAesSessionCipher())
    storage.clearSession()
    vm.memberSessionManager = MemberSessionManager(
      storage = storage,
      backend = FakeServerMemberSessionBackend(serverClock),
      dao = dao,
      clock = serverClock
    )

    val targetMemberId = 410L
    val now = System.currentTimeMillis()
    vm.currentTimeProvider = { now }

    runBlocking {
      dao.clearAllNotifications()
      dao.insertMember(
        MemberEntity(
          id = targetMemberId,
          membershipNumber = "SKS-2083-410",
          fullName = "Badge Test Member",
          citizenshipNo = "410-410",
          mobile = "9844440410",
          address = "Pheta-01",
          totalSavings = 2000.0,
          status = "Active"
        )
      )
      dao.insertUser(
        UserEntity(
          username = "9844440410",
          passwordHash = "1234",
          role = "MEMBER",
          memberId = targetMemberId,
          fullName = "Badge Test Member",
          status = "Active"
        )
      )
      // Insert 2 stale broadcast/null-memberId Notice rows + 1 other-member notification + 0 valid unread notifications
      dao.insertNotification(
        NotificationEntity(
          memberId = null,
          title = "Notice Alert 1",
          message = "Broadcast notice 1",
          type = "Notice",
          timestamp = now - 1000L,
          isRead = false
        )
      )
      dao.insertNotification(
        NotificationEntity(
          memberId = targetMemberId,
          title = "Notice Alert 2",
          message = "Broadcast notice 2",
          type = "Notice",
          timestamp = now - 500L,
          isRead = false
        )
      )
      dao.insertNotification(
        NotificationEntity(
          memberId = 999L,
          title = "Other Member Deposit",
          message = "Should not count",
          type = "Deposit",
          timestamp = now - 300L,
          isRead = false
        )
      )
    }

    var loggedIn = false
    vm.login("9844440410", "1234", "MEMBER") { ok, _ -> loggedIn = ok }
    waitForCondition { loggedIn && !vm.isOperationInProgress.value }

    val showNotificationCenter = mutableStateOf(false)
    composeTestRule.setContent {
      MyApplicationTheme {
        if (showNotificationCenter.value) {
          NotificationCenterScreen(viewModel = vm)
        } else {
          MemberHomeTab(viewModel = vm)
        }
      }
    }
    composeTestRule.waitForIdle()

    // Even with 2 Notice rows in DB, badge must NOT appear when there are no real unread member notifications
    composeTestRule.onNodeWithTag("member_notification_button").assertIsDisplayed()
    composeTestRule.onAllNodesWithTag("member_notification_badge").assertCountEquals(0)

    // Opening NotificationCenterScreen displays empty state
    showNotificationCenter.value = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("notification_center_empty_state").assertIsDisplayed()

    // Return to Home before a new unread Deposit notification arrives
    showNotificationCenter.value = false
    composeTestRule.waitForIdle()

    // Insert 1 real unread Deposit notification for this member
    runBlocking {
      dao.insertNotification(
        NotificationEntity(
          memberId = targetMemberId,
          title = "Money Deposited Successfully",
          message = "NPR 1,500 deposited",
          type = "Deposit",
          timestamp = now,
          isRead = false
        )
      )
    }

    // Back on Home: badge shows "1"
    waitForCondition { vm.memberNotifications.value.size == 1 }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("member_notification_badge", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("1", useUnmergedTree = true).assertIsDisplayed()

    // Open NotificationCenterScreen -> shows notification & automatically marks it read
    showNotificationCenter.value = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Money Deposited Successfully").assertIsDisplayed()
    waitForCondition {
      runBlocking {
        dao.getNotifications(targetMemberId, now - CoopRepository.NOTIFICATION_RETENTION_MS).first().all { it.isRead }
      }
    }

    // Return to MemberHomeTab -> badge disappears while notification remains in 1-month history
    showNotificationCenter.value = false
    waitForCondition { vm.memberNotifications.value.isNotEmpty() && vm.memberNotifications.value.all { it.isRead } }
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithTag("member_notification_badge").assertCountEquals(0)

    storage.clearSession()
  }

  @Test
  fun notification_history_auto_cleans_up_within_one_month() {
    val vm = CoopViewModel(app)
    val dao = AppDatabase.getDatabase(app).coopDao()
    val now = 1_794_553_456_000L
    val oneDayMs = 24L * 60L * 60L * 1000L
    val memberId = 520L

    vm.currentTimeProvider = { now }

    runBlocking {
      dao.clearAllNotifications()
      // Older than 1 month (31 days & 45 days ago) -> should be auto-cleaned
      dao.insertNotification(
        NotificationEntity(
          memberId = memberId,
          title = "Expired 31d Deposit",
          message = "Old deposit notification",
          type = "Deposit",
          timestamp = now - (31L * oneDayMs),
          isRead = true
        )
      )
      dao.insertNotification(
        NotificationEntity(
          memberId = memberId,
          title = "Expired 45d Loan",
          message = "Old loan notification",
          type = "Loan",
          timestamp = now - (45L * oneDayMs),
          isRead = false
        )
      )
      // Within 1 month (10 days ago) -> must be retained
      dao.insertNotification(
        NotificationEntity(
          memberId = memberId,
          title = "Recent 10d Deposit",
          message = "Recent deposit notification",
          type = "Deposit",
          timestamp = now - (10L * oneDayMs),
          isRead = false
        )
      )

      val deletedCount = vm.cleanupNotificationHistoryNow()
      assertTrue("Expected at least 2 expired notifications deleted, was $deletedCount", deletedCount >= 2)

      val remaining = dao.getNotifications(memberId, 0L).first()
      assertEquals(1, remaining.size)
      assertEquals("Recent 10d Deposit", remaining.first().title)
    }
  }
}
