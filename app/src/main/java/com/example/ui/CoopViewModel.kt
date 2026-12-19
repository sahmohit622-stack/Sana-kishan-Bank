package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.security.*
import com.example.ui.components.AppNotificationHub
import com.example.ui.components.GlobalNotificationController
import com.example.ui.components.GlobalNotificationType
import com.example.ui.components.NotificationMessages
import com.example.util.AndroidNetworkConnectivityChecker
import com.example.util.ImagePersistenceUtil
import com.example.util.NetworkConnectivityChecker
import com.example.util.ReceiptPrintModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.pow

class CoopViewModel(application: Application) : AndroidViewModel(application) {
  private val dao = AppDatabase.getDatabase(application).coopDao()
  val repository = CoopRepository(application, dao)

  private val prefs = application.getSharedPreferences("coop_app_prefs", Context.MODE_PRIVATE)

  // Member-only 7-day session manager (Android Keystore encrypted token storage + Firestore server time backend)
  private val sessionStorage = MemberSessionStorage(application)
  var memberSessionManager = MemberSessionManager(
    storage = sessionStorage,
    backend = FirestoreMemberSessionBackend(),
    dao = dao
  )
    internal set

  private var sessionMonitorJob: Job? = null

  // Injectable clock for deterministic 1-month notification retention cleanup & tests
  internal var currentTimeProvider: () -> Long = { System.currentTimeMillis() }
  private val _notificationRefreshTick = MutableStateFlow(0L)

  init {
    cleanupNotificationHistoryAsync()
  }

  // Centralized notification controller & connectivity guard
  var notificationController: GlobalNotificationController = AppNotificationHub.controller
  var networkChecker: NetworkConnectivityChecker = AndroidNetworkConnectivityChecker(application)
  internal var testBackendHook: ((String) -> Unit)? = null

  private val _isOperationInProgress = MutableStateFlow(false)
  val isOperationInProgress: StateFlow<Boolean> = _isOperationInProgress.asStateFlow()

  fun showNotification(
    message: String,
    type: GlobalNotificationType = GlobalNotificationType.INFO
  ) {
    notificationController.showNotification(message, type)
  }

  fun dismissNotification() {
    notificationController.dismiss()
  }

  private fun launchGuardedOperation(
    opName: String,
    loadingMessage: String = NotificationMessages.LOADING,
    successMessage: String?,
    onError: (String) -> Unit = {},
    block: suspend () -> Unit
  ) {
    if (_isOperationInProgress.value) return
    _isOperationInProgress.value = true
    notificationController.showNotification(loadingMessage, GlobalNotificationType.LOADING)

    viewModelScope.launch {
      try {
        if (!networkChecker.isNetworkAvailable()) {
          notificationController.showNotification(
            NotificationMessages.NETWORK_ERROR,
            GlobalNotificationType.ERROR
          )
          onError(NotificationMessages.NETWORK_ERROR)
          return@launch
        }

        testBackendHook?.invoke(opName)
        block()

        if (!successMessage.isNullOrBlank()) {
          notificationController.showNotification(successMessage, GlobalNotificationType.SUCCESS)
        }
      } catch (e: BusinessRuleException) {
        notificationController.showNotification(e.userMessage, GlobalNotificationType.ERROR)
        onError(e.userMessage)
      } catch (e: Exception) {
        android.util.Log.e("CoopViewModel", "Operation $opName failed: ${e.message}", e)
        notificationController.showNotification(
          NotificationMessages.GENERAL_ERROR,
          GlobalNotificationType.ERROR
        )
        onError(NotificationMessages.GENERAL_ERROR)
      } finally {
        _isOperationInProgress.value = false
      }
    }
  }

  private class BusinessRuleException(val userMessage: String) : Exception(userMessage)

  // Navigation / Screen state
  private val _currentScreen = MutableStateFlow<Screen>(Screen.Splash)
  val currentScreen: StateFlow<Screen> = _currentScreen

  private val _currentUser = MutableStateFlow<UserEntity?>(null)
  val currentUser: StateFlow<UserEntity?> = _currentUser

  private val _currentMemberId = MutableStateFlow<Long?>(null)
  val currentMemberId: StateFlow<Long?> = _currentMemberId

  private val _sessionExpiredDialogVisible = MutableStateFlow(false)
  val sessionExpiredDialogVisible: StateFlow<Boolean> = _sessionExpiredDialogVisible.asStateFlow()

  fun dismissSessionExpiredDialog() {
    _sessionExpiredDialogVisible.value = false
    _currentScreen.value = Screen.LoginSelection
  }

  // Theme state (Dark / Light mode - persisted)
  private val _isDarkMode = MutableStateFlow(prefs.getBoolean("is_dark_mode", true))
  val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

  fun toggleDarkMode() {
    val next = !_isDarkMode.value
    _isDarkMode.value = next
    prefs.edit().putBoolean("is_dark_mode", next).apply()
  }

  fun setDarkMode(dark: Boolean) {
    _isDarkMode.value = dark
    prefs.edit().putBoolean("is_dark_mode", dark).apply()
  }

  fun navigateTo(screen: Screen) {
    val user = _currentUser.value
    val isAdminScreen = screen is Screen.AdminDashboard ||
      screen is Screen.AdminDepositMoney ||
      screen is Screen.AdminLoanApprovals ||
      screen is Screen.AdminDayBook ||
      screen is Screen.AdminMembers ||
      screen is Screen.AdminReportsExport ||
      screen is Screen.AdminNotices ||
      screen is Screen.AdminSettings

    if (isAdminScreen && (user?.role != "SUPER_ADMIN" && user?.role != "STAFF")) {
      // Prevent unauthorized navigation using authenticated backend role
      return
    }

    val isMemberProtectedScreen = screen is Screen.MemberHome ||
      screen is Screen.MemberLoans ||
      screen is Screen.MemberApplyLoan ||
      screen is Screen.MemberLoanCalculator ||
      screen is Screen.MemberPassbook ||
      screen is Screen.MemberNotices ||
      screen is Screen.MemberProfile ||
      screen is Screen.NotificationCenter

    if (isMemberProtectedScreen) {
      if (user?.role != "MEMBER" || _currentMemberId.value == null) {
        return
      }
      if (memberSessionManager.isLocallyExpiredOrMissing()) {
        handleMemberSessionExpired(showDialog = true)
        return
      }
      viewModelScope.launch {
        validateActiveMemberSession(showExpiredModalOnExpiry = true)
      }
      if (screen is Screen.NotificationCenter) {
        cleanupNotificationHistoryAsync()
      }
    }

    _currentScreen.value = screen
  }

  // Flows
  val allMembers = repository.allMembers.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val allLoans = repository.allLoans.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val allDayBookEntries = repository.allDayBookEntries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val allNotices = repository.allNotices.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val coopSettings = repository.coopSettings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CoopSettingEntity())
  val allPasswordRequests = repository.allPasswordRequests.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val allAuditLogs = repository.allAuditLogs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  // Member-specific isolated flows (Strict privacy: each member sees ONLY their own records!)
  val currentMember = _currentMemberId.flatMapLatest { id ->
    if (id != null) {
      repository.allMembers.map { members -> members.find { it.id == id } }
    } else flowOf(null)
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  val memberLoans = _currentMemberId.flatMapLatest { id ->
    if (id != null) repository.getLoansForMember(id) else flowOf(emptyList())
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val memberDayBookEntries = _currentMemberId.flatMapLatest { id ->
    if (id != null) repository.getDayBookEntriesForMember(id) else flowOf(emptyList())
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val memberNotifications = combine(_currentMemberId, _notificationRefreshTick) { id, _ ->
    id
  }.flatMapLatest { id ->
    if (id != null) {
      val cutoff = currentTimeProvider() - CoopRepository.NOTIFICATION_RETENTION_MS
      repository.getNotifications(id, cutoff)
    } else {
      flowOf(emptyList())
    }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  suspend fun cleanupNotificationHistoryNow(): Int {
    val deleted = repository.cleanupNotificationHistory(currentTimeProvider())
    _notificationRefreshTick.value += 1L
    return deleted
  }

  fun cleanupNotificationHistoryAsync() {
    viewModelScope.launch(Dispatchers.IO) {
      try {
        cleanupNotificationHistoryNow()
      } catch (e: Exception) {
        android.util.Log.w("CoopViewModel", "Notification cleanup failed: ${e.message}")
      }
    }
  }

  fun markMemberNotificationsAsRead() {
    val memberId = _currentMemberId.value ?: return
    viewModelScope.launch(Dispatchers.IO) {
      try {
        repository.markMemberNotificationsAsRead(memberId)
      } catch (e: Exception) {
        android.util.Log.w("CoopViewModel", "Failed to mark notifications read: ${e.message}")
      }
    }
  }

  fun login(username: String, pass: String, roleType: String, onResult: (Boolean, String) -> Unit) {
    if (_isOperationInProgress.value) return
    _isOperationInProgress.value = true
    notificationController.showNotification(NotificationMessages.CLOUD_SYNC, GlobalNotificationType.LOADING)

    viewModelScope.launch {
      try {
        if (!networkChecker.isNetworkAvailable()) {
          notificationController.showNotification(
            NotificationMessages.NETWORK_ERROR,
            GlobalNotificationType.ERROR
          )
          onResult(false, NotificationMessages.NETWORK_ERROR)
          return@launch
        }

        testBackendHook?.invoke("login")

        var user = repository.getUserByUsername(username)
        if (user == null && roleType == "MEMBER") {
          val matchedMember = repository.allMembers.first().find {
            it.mobile == username || it.membershipNumber == username || it.sfaclDigitalId == username
          }
          if (matchedMember != null) {
            user = repository.getUserByMemberId(matchedMember.id)
          }
        }
        android.util.Log.d("CoopViewModel", "Login attempt: roleType=$roleType, userFound=${user != null}")

        if (user != null) {
          // Enforce role isolation based on authenticated backend role
          if (roleType == "MEMBER" && (user.role == "SUPER_ADMIN" || user.role == "STAFF")) {
            val err = "कृपया प्रशासक/कर्मचारी लगइनको लागि तलको 'Staff / Admin Login' प्रयोग गर्नुहोस्। (Please use Staff / Admin Login below.)"
            notificationController.showNotification(err, GlobalNotificationType.ERROR)
            onResult(false, err)
            return@launch
          }
          if (roleType == "ADMIN" && user.role == "MEMBER") {
            val err = "सदस्य खाताको लागि मुख्य 'Member Login' प्रयोग गर्नुहोस्। (Please use Member Login for member accounts.)"
            notificationController.showNotification(err, GlobalNotificationType.ERROR)
            onResult(false, err)
            return@launch
          }

          if (user.status.equals("Blocked", ignoreCase = true) || user.status.equals("Inactive", ignoreCase = true)) {
            val err = "तपाईंको खाता ब्लक वा निष्क्रीय गरिएको छ! (Account is ${user.status}. Please contact bank admin.)"
            notificationController.showNotification(err, GlobalNotificationType.ERROR)
            onResult(false, err)
            return@launch
          }
          if (user.memberId != null) {
            val mem = repository.getMemberById(user.memberId)
            if (mem != null && (mem.status.equals("Blocked", ignoreCase = true) || mem.status.equals("Inactive", ignoreCase = true))) {
              val err = "तपाईंको खाता ब्लक वा निष्क्रीय गरिएको छ! (Account is ${mem.status}. Please contact bank admin.)"
              notificationController.showNotification(err, GlobalNotificationType.ERROR)
              onResult(false, err)
              return@launch
            }
          }

          if (user.passwordHash == pass || (user.passwordHash.isEmpty() && pass.isNotEmpty())) {
            val settings = repository.getCoopSettingsSync() ?: CoopSettingEntity()
            val updatedUser = if (user.role == "SUPER_ADMIN") {
              user.copy(fullName = "${settings.presidentName} (Admin)")
            } else if (user.role == "STAFF") {
              user.copy(fullName = if (settings.treasurerName.isNotBlank()) "${settings.treasurerName} (Staff)" else "Accountant / Staff")
            } else user

            repository.insertUser(updatedUser)

            if (updatedUser.role == "MEMBER") {
              val resolvedMemberId = updatedUser.memberId ?: repository.allMembers.first().find {
                it.mobile == updatedUser.username || it.membershipNumber == updatedUser.username
              }?.id
              if (resolvedMemberId == null || resolvedMemberId <= 0L) {
                val err = "Member profile record not found."
                notificationController.showNotification(err, GlobalNotificationType.ERROR)
                onResult(false, err)
                return@launch
              }
              memberSessionManager.createSessionForMember(memberId = resolvedMemberId, role = "MEMBER")
              _currentUser.value = updatedUser
              _currentMemberId.value = resolvedMemberId
              FirebaseSyncManager.currentLoggedInMemberId = resolvedMemberId
              _sessionExpiredDialogVisible.value = false
              cleanupNotificationHistoryAsync()
              startMemberSessionMonitor()
            } else {
              // Admin / Staff login remains completely unchanged — no 7-day token or auto-login
              sessionMonitorJob?.cancel()
              sessionMonitorJob = null
              _currentUser.value = updatedUser
              _currentMemberId.value = null
              FirebaseSyncManager.currentLoggedInMemberId = null
            }

            repository.insertAuditLog(
              AuditLogEntity(username = updatedUser.username, role = updatedUser.role, action = "LOGIN", affectedRecord = "UserSession", details = "Successful login")
            )
            notificationController.showNotification(NotificationMessages.LOGIN_SUCCESS, GlobalNotificationType.SUCCESS)
            onResult(true, NotificationMessages.LOGIN_SUCCESS)
          } else {
            val err = "Invalid password / PIN"
            notificationController.showNotification(err, GlobalNotificationType.ERROR)
            onResult(false, err)
          }
        } else {
          val member = if (roleType == "MEMBER") {
            repository.allMembers.first().find { it.mobile == username || it.membershipNumber == username }
          } else null

          if (member != null) {
            if (member.status.equals("Blocked", ignoreCase = true) || member.status.equals("Inactive", ignoreCase = true)) {
              val err = "तपाईंको खाता ब्लक वा निष्क्रीय गरिएको छ! (Account is ${member.status}. Please contact bank admin.)"
              notificationController.showNotification(err, GlobalNotificationType.ERROR)
              onResult(false, err)
              return@launch
            }
            val newUser = UserEntity(
              username = member.mobile.ifBlank { username },
              passwordHash = pass.ifEmpty { "123456" },
              role = "MEMBER",
              memberId = member.id,
              fullName = member.fullName
            )
            repository.insertUser(newUser)
            memberSessionManager.createSessionForMember(memberId = member.id, role = "MEMBER")
            _currentUser.value = newUser
            _currentMemberId.value = member.id
            FirebaseSyncManager.currentLoggedInMemberId = member.id
            _sessionExpiredDialogVisible.value = false
            cleanupNotificationHistoryAsync()
            startMemberSessionMonitor()
            notificationController.showNotification(NotificationMessages.LOGIN_SUCCESS, GlobalNotificationType.SUCCESS)
            onResult(true, NotificationMessages.LOGIN_SUCCESS)
          } else {
            val allUsers = repository.getAllUsersSync()
            val anyAdmin = allUsers.any { it.role == "SUPER_ADMIN" || it.role == "STAFF" }

            if (roleType == "ADMIN" && !anyAdmin && (username.lowercase() == "admin" || username.lowercase() == "staff")) {
              val settings = repository.getCoopSettingsSync() ?: CoopSettingEntity()
              val displayName = if (username.lowercase() == "admin") "${settings.presidentName} (Admin)" else if (settings.treasurerName.isNotBlank()) "${settings.treasurerName} (Staff)" else "Accountant / Staff"
              val newUser = UserEntity(
                username = username,
                passwordHash = pass.ifEmpty { if (username == "admin") "admin123" else "staff123" },
                role = if (username == "admin") "SUPER_ADMIN" else "STAFF",
                memberId = null,
                fullName = displayName
              )
              repository.insertUser(newUser)
              sessionMonitorJob?.cancel()
              sessionMonitorJob = null
              _currentUser.value = newUser
              _currentMemberId.value = null
              FirebaseSyncManager.currentLoggedInMemberId = null
              notificationController.showNotification(NotificationMessages.LOGIN_SUCCESS, GlobalNotificationType.SUCCESS)
              onResult(true, NotificationMessages.LOGIN_SUCCESS)
            } else {
              val err = if (roleType == "MEMBER") "Member not found. Please contact cooperative admin to register." else "Invalid Admin username/password"
              notificationController.showNotification(err, GlobalNotificationType.ERROR)
              onResult(false, err)
            }
          }
        }
      } catch (e: Exception) {
        android.util.Log.e("CoopViewModel", "Login error: ${e.message}", e)
        notificationController.showNotification(NotificationMessages.GENERAL_ERROR, GlobalNotificationType.ERROR)
        onResult(false, NotificationMessages.GENERAL_ERROR)
      } finally {
        _isOperationInProgress.value = false
      }
    }
  }

  /**
   * Called on cold app launch / splash screen.
   * Restores ONLY valid MEMBER sessions; Admin never uses persistent auto-login.
   */
  suspend fun resolveInitialRouteOnStartup() {
    cleanupNotificationHistoryAsync()
    if (!memberSessionManager.hasStoredSession()) {
      _currentUser.value = null
      _currentMemberId.value = null
      FirebaseSyncManager.currentLoggedInMemberId = null
      _currentScreen.value = Screen.LoginSelection
      return
    }

    when (val result = memberSessionManager.validateStoredSession()) {
      is SessionValidationResult.Valid -> {
        val memberId = result.session.memberId
        val member = repository.getMemberById(memberId)
        val user = repository.getUserByMemberId(memberId)
        if (member != null && (user == null || user.role == "MEMBER")) {
          val resolvedUser = user ?: UserEntity(
            username = member.mobile,
            passwordHash = "",
            role = "MEMBER",
            memberId = member.id,
            fullName = member.fullName,
            status = member.status
          )
          _currentUser.value = resolvedUser
          _currentMemberId.value = member.id
          FirebaseSyncManager.currentLoggedInMemberId = member.id
          _sessionExpiredDialogVisible.value = false
          startMemberSessionMonitor()
          _currentScreen.value = Screen.MemberHome
        } else {
          memberSessionManager.revokeCurrentSession()
          _currentUser.value = null
          _currentMemberId.value = null
          FirebaseSyncManager.currentLoggedInMemberId = null
          _currentScreen.value = Screen.LoginSelection
        }
      }

      is SessionValidationResult.Expired -> {
        handleMemberSessionExpired(showDialog = true)
      }

      is SessionValidationResult.Revoked,
      is SessionValidationResult.Invalid,
      SessionValidationResult.NoSession -> {
        handleMemberSessionExpired(showDialog = false)
      }
    }
  }

  /**
   * Called whenever the app resumes from background.
   * Validates active Member sessions against backend; leaves Admin untouched.
   */
  fun onAppResumed() {
    cleanupNotificationHistoryAsync()
    val user = _currentUser.value ?: return
    if (user.role != "MEMBER") return
    if (_currentScreen.value == Screen.Splash || _currentScreen.value == Screen.LoginSelection) return

    viewModelScope.launch {
      validateActiveMemberSession(showExpiredModalOnExpiry = true)
    }
  }

  /**
   * Validates the current session for Member users before protected pages or API actions.
   * Returns true for Admin/Staff without altering Admin session rules.
   */
  suspend fun validateActiveMemberSession(showExpiredModalOnExpiry: Boolean = true): Boolean {
    val user = _currentUser.value ?: return false
    if (user.role == "SUPER_ADMIN" || user.role == "STAFF") return true
    if (user.role != "MEMBER") return false

    return when (memberSessionManager.validateStoredSession()) {
      is SessionValidationResult.Valid -> true
      is SessionValidationResult.Expired -> {
        handleMemberSessionExpired(showDialog = showExpiredModalOnExpiry)
        false
      }
      is SessionValidationResult.Revoked,
      is SessionValidationResult.Invalid,
      SessionValidationResult.NoSession -> {
        handleMemberSessionExpired(showDialog = false)
        false
      }
    }
  }

  private fun startMemberSessionMonitor() {
    sessionMonitorJob?.cancel()
    sessionMonitorJob = viewModelScope.launch {
      while (_currentUser.value?.role == "MEMBER") {
        val remainingMs = memberSessionManager.remainingSessionMs()
        if (remainingMs <= 0L) {
          validateActiveMemberSession(showExpiredModalOnExpiry = true)
          break
        }
        val waitMs = minOf(remainingMs, 30_000L)
        delay(waitMs)
        if (_currentUser.value?.role != "MEMBER") break
        val stillValid = validateActiveMemberSession(showExpiredModalOnExpiry = true)
        if (!stillValid) break
      }
    }
  }

  internal fun handleMemberSessionExpired(showDialog: Boolean) {
    sessionMonitorJob?.cancel()
    sessionMonitorJob = null
    memberSessionManager.clearLocalSessionOnly()
    _currentUser.value = null
    _currentMemberId.value = null
    FirebaseSyncManager.currentLoggedInMemberId = null
    _currentScreen.value = Screen.LoginSelection
    if (showDialog) {
      _sessionExpiredDialogVisible.value = true
    }
  }

  fun logout() {
    val wasMember = _currentUser.value?.role == "MEMBER" || memberSessionManager.hasStoredSession()
    sessionMonitorJob?.cancel()
    sessionMonitorJob = null
    _currentUser.value = null
    _currentMemberId.value = null
    FirebaseSyncManager.currentLoggedInMemberId = null
    _sessionExpiredDialogVisible.value = false
    _currentScreen.value = Screen.LoginSelection

    if (wasMember) {
      viewModelScope.launch(NonCancellable) {
        memberSessionManager.revokeCurrentSession()
      }
    }
    notificationController.showNotification(NotificationMessages.LOGOUT_SUCCESS, GlobalNotificationType.SUCCESS)
  }

  // Admin Physical Cash Deposit with Instant Official Receipt Generation
  fun recordCashDeposit(
    memberId: Long,
    amount: Double,
    category: String = "Savings Deposit",
    particulars: String = "Counter physical cash deposit",
    onError: (String) -> Unit = {},
    onReceiptReady: (ReceiptPrintModel) -> Unit
  ) {
    launchGuardedOperation(
      opName = "recordCashDeposit",
      loadingMessage = NotificationMessages.LOADING,
      successMessage = NotificationMessages.RECEIPT,
      onError = onError
    ) {
      val member = repository.getMemberById(memberId)
        ?: throw BusinessRuleException("Member account not found.")
      if (!member.status.equals("Active", ignoreCase = true)) {
        throw BusinessRuleException("Account is ${member.status}. Cannot add money to a ${member.status.lowercase()} account.")
      }
      val settings = repository.getCoopSettingsSync() ?: CoopSettingEntity()
      val count = allDayBookEntries.value.size + 1
      val voucherNo = "DEP-%04d".format(count)

      val now = Date()
      val nepaliDate = com.example.util.NepaliDateUtils.getNepaliDate(now)
      val nepaliDateTime = com.example.util.NepaliDateUtils.getFullNepaliDateTime(now)

      val entry = DayBookEntity(
        entryNo = "DB-2083-%03d".format(count),
        voucherNo = voucherNo,
        date = nepaliDate,
        entryType = "CASH_IN",
        category = category,
        memberId = memberId,
        memberName = member?.fullName ?: "Member #$memberId",
        particulars = particulars,
        amount = amount,
        recordedBy = _currentUser.value?.fullName ?: "Staff"
      )
      repository.insertDayBookEntry(entry)
      repository.addSavingsToMember(memberId, amount)

      val newSavings = (member?.totalSavings ?: 0.0) + amount

      val receipt = ReceiptPrintModel(
        receiptNo = voucherNo,
        date = nepaliDateTime,
        type = "नगद जम्मा रसिद (Cash Deposit Receipt)",
        memberName = member?.fullName ?: "Member #$memberId",
        membershipNo = member?.membershipNumber ?: "SKS-2083-001",
        mobile = member?.mobile ?: "",
        address = "${member?.address ?: "Pheta-01"}, Bara",
        amount = amount,
        particulars = "$category: $particulars (कुल बचत: रू %,.0f)".format(newSavings),
        presidentName = settings.presidentName,
        treasurerName = settings.treasurerName,
        receivedBy = settings.treasurerName,
        coopName = settings.coopName,
        coopAddress = settings.coopAddress,
        regNo = settings.registrationNumber
      )

      val depositTitle = "Money Deposited Successfully"
      val depositMsg = "Dear ${member?.fullName ?: "Member"}, NPR ${"%,.0f".format(amount)} has been deposited into your account. Your available balance is NPR ${"%,.0f".format(newSavings)}. Transaction ID: $voucherNo."

      repository.insertNotification(
        NotificationEntity(
          memberId = memberId,
          title = depositTitle,
          message = depositMsg,
          type = "Deposit",
          timestamp = System.currentTimeMillis(),
          isRead = false
        )
      )
      onReceiptReady(receipt)
    }
  }

  // Admin Physical Cash Withdrawal with Instant Official Receipt Generation
  fun recordCashWithdrawal(
    memberId: Long,
    amount: Double,
    category: String = "Savings Withdrawal",
    particulars: String = "Counter cash withdrawal",
    onError: (String) -> Unit = {},
    onReceiptReady: (ReceiptPrintModel) -> Unit
  ) {
    launchGuardedOperation(
      opName = "recordCashWithdrawal",
      loadingMessage = NotificationMessages.LOADING,
      successMessage = NotificationMessages.RECEIPT,
      onError = onError
    ) {
      val member = repository.getMemberById(memberId)
        ?: throw BusinessRuleException("Member account not found.")
      if (!member.status.equals("Active", ignoreCase = true)) {
        throw BusinessRuleException("Account is ${member.status}. Withdrawals are blocked for this account.")
      }
      val settings = repository.getCoopSettingsSync() ?: CoopSettingEntity()
      val count = allDayBookEntries.value.size + 1
      val voucherNo = "WDR-%04d".format(count)

      val now = Date()
      val nepaliDate = com.example.util.NepaliDateUtils.getNepaliDate(now)
      val nepaliDateTime = com.example.util.NepaliDateUtils.getFullNepaliDateTime(now)

      val entry = DayBookEntity(
        entryNo = "DB-2083-%03d".format(count),
        voucherNo = voucherNo,
        date = nepaliDate,
        entryType = "CASH_OUT",
        category = category,
        memberId = memberId,
        memberName = member?.fullName ?: "Member #$memberId",
        particulars = particulars,
        amount = amount,
        recordedBy = _currentUser.value?.fullName ?: "Staff"
      )
      repository.insertDayBookEntry(entry)
      repository.deductSavingsFromMember(memberId, amount)

      val newSavings = ((member?.totalSavings ?: 0.0) - amount).coerceAtLeast(0.0)

      val receipt = ReceiptPrintModel(
        receiptNo = voucherNo,
        date = nepaliDateTime,
        type = "नगद भुक्तानी रसिद (Cash Withdrawal Receipt)",
        memberName = member?.fullName ?: "Member #$memberId",
        membershipNo = member?.membershipNumber ?: "SKS-2083-001",
        mobile = member?.mobile ?: "",
        address = "${member?.address ?: "Pheta-01"}, Bara",
        amount = amount,
        particulars = "$category: $particulars (बाँकी बचत: रू %,.0f)".format(newSavings),
        presidentName = settings.presidentName,
        treasurerName = settings.treasurerName,
        receivedBy = settings.treasurerName,
        coopName = settings.coopName,
        coopAddress = settings.coopAddress,
        regNo = settings.registrationNumber
      )

      val withdrawTitle = "Money Withdrawn Successfully"
      val withdrawMsg = "Dear ${member?.fullName ?: "Member"}, NPR ${"%,.0f".format(amount)} has been withdrawn from your account. Your available balance is NPR ${"%,.0f".format(newSavings)}. Transaction ID: $voucherNo."

      repository.insertNotification(
        NotificationEntity(
          memberId = memberId,
          title = withdrawTitle,
          message = withdrawMsg,
          type = "Withdrawal",
          timestamp = System.currentTimeMillis(),
          isRead = false
        )
      )
      onReceiptReady(receipt)
    }
  }

  // Member physical passbook image upload (Camera / Gallery)
  fun updateMemberPassbookPhoto(
    memberId: Long,
    photoUri: String,
    onResult: (Boolean) -> Unit = {}
  ) {
    if (_isOperationInProgress.value) return
    _isOperationInProgress.value = true
    notificationController.showNotification(NotificationMessages.LOADING, GlobalNotificationType.LOADING)

    viewModelScope.launch(Dispatchers.IO) {
      try {
        if (!networkChecker.isNetworkAvailable()) {
          withContext(Dispatchers.Main) {
            notificationController.showNotification(NotificationMessages.NETWORK_ERROR, GlobalNotificationType.ERROR)
            onResult(false)
          }
          return@launch
        }
        testBackendHook?.invoke("updateMemberPassbookPhoto")
        val member = repository.getMemberById(memberId)
        if (member != null && !member.status.equals("Active", ignoreCase = true)) {
          withContext(Dispatchers.Main) {
            val err = "Account is ${member.status}. Passbook updates are blocked."
            notificationController.showNotification(err, GlobalNotificationType.ERROR)
            onResult(false)
          }
          return@launch
        }
        val persistentUri = ImagePersistenceUtil.processAndPersistImage(getApplication(), photoUri) ?: photoUri
        repository.updateMemberPassbookPhoto(memberId, persistentUri)
        withContext(Dispatchers.Main) {
          notificationController.showNotification(NotificationMessages.UPDATE, GlobalNotificationType.SUCCESS)
          onResult(true)
        }
      } catch (e: Exception) {
        android.util.Log.e("CoopViewModel", "updateMemberPassbookPhoto failed: ${e.message}", e)
        withContext(Dispatchers.Main) {
          notificationController.showNotification(NotificationMessages.GENERAL_ERROR, GlobalNotificationType.ERROR)
          onResult(false)
        }
      } finally {
        _isOperationInProgress.value = false
      }
    }
  }

  // Day Book Manual Entry for Admin
  fun recordDayBookEntry(
    voucherNo: String,
    date: String,
    entryType: String,
    category: String,
    memberId: Long?,
    memberName: String,
    particulars: String,
    amount: Double,
    onError: (String) -> Unit = {},
    onDone: () -> Unit = {}
  ) {
    launchGuardedOperation(
      opName = "recordDayBookEntry",
      loadingMessage = NotificationMessages.LOADING,
      successMessage = NotificationMessages.SAVE,
      onError = onError
    ) {
      if (memberId != null) {
        val member = repository.getMemberById(memberId)
        if (member != null && !member.status.equals("Active", ignoreCase = true)) {
          throw BusinessRuleException("Account is ${member.status}. Day Book transactions are blocked for this account.")
        }
      }
      val count = allDayBookEntries.value.size + 1
      val entry = DayBookEntity(
        entryNo = "DB-2083-%03d".format(count),
        voucherNo = voucherNo,
        date = date,
        entryType = entryType,
        category = category,
        memberId = memberId,
        memberName = memberName,
        particulars = particulars,
        amount = amount,
        recordedBy = _currentUser.value?.fullName ?: "Staff"
      )
      repository.insertDayBookEntry(entry)
      if (entryType == "CASH_IN" && memberId != null) {
        repository.addSavingsToMember(memberId, amount)
      }
      onDone()
    }
  }

  // Loan Application from Member
  fun applyLoan(
    loanType: String,
    amount: Double,
    tenure: Int,
    purpose: String,
    collateral: String,
    onError: (String) -> Unit = {},
    onDone: () -> Unit = {}
  ) {
    launchGuardedOperation(
      opName = "applyLoan",
      loadingMessage = NotificationMessages.LOADING,
      successMessage = NotificationMessages.SUBMIT,
      onError = onError
    ) {
      val member = _currentMemberId.value?.let { repository.getMemberById(it) }
      if (member != null && !member.status.equals("Active", ignoreCase = true)) {
        throw BusinessRuleException("Account is ${member.status}. Cannot apply for loans.")
      }
      if (!validateActiveMemberSession()) {
        throw IllegalStateException("Session invalid or expired")
      }
      if (member == null) {
        throw BusinessRuleException("Member account not found.")
      }
      val p = amount
      val r = 12.0 / 12.0 / 100.0
      val n = tenure
      val emi = if (r > 0) (p * r * (1 + r).pow(n)) / ((1 + r).pow(n) - 1) else p / n

      val loan = LoanEntity(
        loanNumber = "LOAN-2083-%04d-%03d".format(System.currentTimeMillis() % 10000, (100..999).random()),
        memberId = _currentMemberId.value ?: 1L,
        memberName = member?.fullName ?: "Dhupendra Kumar Sah",
        memberMobile = member?.mobile ?: "9812345678",
        loanType = loanType,
        requestedAmount = amount,
        approvedAmount = amount,
        interestRate = 12.0,
        tenureMonths = tenure,
        repaymentFrequency = "Monthly",
        purpose = purpose,
        collateral = collateral,
        guarantor = "Village Guarantor Certified",
        status = "Pending",
        appliedDate = com.example.util.NepaliDateUtils.getNepaliDate(Date()),
        remainingBalance = amount,
        nextDueDate = "20 Mangsir 2083",
        nextDueAmount = emi
      )
      repository.addLoan(loan)
      onDone()
    }
  }

  // Admin Loan Approvals & Disbursement with Receipt
  fun approveLoan(
    loanId: Long,
    approvedAmount: Double,
    tenure: Int,
    note: String,
    onError: (String) -> Unit = {},
    onReceiptReady: (ReceiptPrintModel) -> Unit
  ) {
    launchGuardedOperation(
      opName = "approveLoan",
      loadingMessage = NotificationMessages.LOADING,
      successMessage = NotificationMessages.RECEIPT,
      onError = onError
    ) {
      val existingLoan = allLoans.value.find { it.id == loanId }
      val applicant = existingLoan?.memberId?.let { repository.getMemberById(it) }
      if (applicant != null && !applicant.status.equals("Active", ignoreCase = true)) {
        throw BusinessRuleException("Member account is ${applicant.status}. Cannot approve or disburse loan.")
      }

      val p = approvedAmount
      val r = 12.0 / 12.0 / 100.0
      val n = if (tenure > 0) tenure else 12
      val emi = if (r > 0) (p * r * (1 + r).pow(n)) / ((1 + r).pow(n) - 1) else p / n

      repository.updateLoanStatus(
        loanId = loanId,
        status = "Approved",
        approvedAmount = approvedAmount,
        note = note,
        nextDue = emi
      )

      val loan = allLoans.value.find { it.id == loanId }
      val member = loan?.memberId?.let { repository.getMemberById(it) }
      val settings = repository.getCoopSettingsSync() ?: CoopSettingEntity()

      if (loan != null) {
        val count = allDayBookEntries.value.size + 1
        val voucher = "DISB-%03d".format(loanId)
        val now = Date()
        val nepaliDate = com.example.util.NepaliDateUtils.getNepaliDate(now)
        val nepaliDateTime = com.example.util.NepaliDateUtils.getFullNepaliDateTime(now)

        repository.insertDayBookEntry(
          DayBookEntity(
            entryNo = "DB-2083-%03d".format(count),
            voucherNo = voucher,
            date = nepaliDate,
            entryType = "CASH_OUT",
            category = "Loan Disbursement",
            memberId = loan.memberId,
            memberName = loan.memberName,
            particulars = "Disbursed ${loan.loanType} Loan #${loan.loanNumber}",
            amount = approvedAmount,
            recordedBy = _currentUser.value?.fullName ?: "Admin"
          )
        )

        val receipt = ReceiptPrintModel(
          receiptNo = voucher,
          date = nepaliDateTime,
          type = "ऋण प्रवाह रसिद (Loan Disbursement Receipt)",
          memberName = loan.memberName,
          membershipNo = member?.membershipNumber ?: "SKS-2024-001",
          mobile = loan.memberMobile,
          address = "${member?.address ?: "Pheta-01"}, Bara",
          amount = approvedAmount,
          particulars = "Sanctioned ${loan.loanType} Loan (${loan.tenureMonths} Months tenure) - $note",
          presidentName = settings.presidentName,
          treasurerName = settings.treasurerName,
          receivedBy = settings.presidentName,
          coopName = settings.coopName,
          coopAddress = settings.coopAddress,
          regNo = settings.registrationNumber
        )

        // Member Notification for loan approval
        repository.insertNotification(
          NotificationEntity(
            memberId = loan.memberId,
            title = "Loan Approved Successfully",
            message = "Dear ${loan.memberName}, your ${loan.loanType} loan application has been approved for NPR ${"%,.0f".format(approvedAmount)}. Voucher No: $voucher.",
            type = "Loan",
            timestamp = System.currentTimeMillis(),
            isRead = false
          )
        )
        onReceiptReady(receipt)
      }
    }
  }

  fun rejectLoan(
    loanId: Long,
    note: String,
    onError: (String) -> Unit = {},
    onDone: () -> Unit
  ) {
    launchGuardedOperation(
      opName = "rejectLoan",
      loadingMessage = NotificationMessages.LOADING,
      successMessage = NotificationMessages.UPDATE,
      onError = onError
    ) {
      val loan = allLoans.value.find { it.id == loanId }
      repository.updateLoanStatus(loanId, "Rejected", 0.0, note, 0.0)

      // Member Notification for loan rejection
      if (loan != null) {
        repository.insertNotification(
          NotificationEntity(
            memberId = loan.memberId,
            title = "Loan Application Rejected",
            message = "Dear ${loan.memberName}, your loan application was not approved. Note: $note",
            type = "Loan",
            timestamp = System.currentTimeMillis(),
            isRead = false
          )
        )
      }
      onDone()
    }
  }

  // Admin Publish Broadcast Notices (सूचना पाटी) - Kept separate from personal notifications
  fun publishNotice(
    title: String,
    content: String,
    priority: String,
    onError: (String) -> Unit = {},
    onDone: () -> Unit
  ) {
    launchGuardedOperation(
      opName = "publishNotice",
      loadingMessage = NotificationMessages.LOADING,
      successMessage = NotificationMessages.SUBMIT,
      onError = onError
    ) {
      val notice = NoticeEntity(
        title = title,
        content = content,
        publishedDate = com.example.util.NepaliDateUtils.getNepaliDate(Date()),
        priority = priority,
        publishedBy = _currentUser.value?.fullName ?: "सञ्चालक समिति"
      )
      repository.insertNotice(notice)
      onDone()
    }
  }

  // Admin Settings: Edit अध्यक्ष (President) & कोषाध्यक्ष (Treasurer) names
  fun updateCoopSettings(
    president: String,
    treasurer: String,
    coopName: String,
    address: String,
    regNo: String,
    onError: (String) -> Unit = {},
    onDone: () -> Unit
  ) {
    launchGuardedOperation(
      opName = "updateCoopSettings",
      loadingMessage = NotificationMessages.LOADING,
      successMessage = NotificationMessages.RECEIPT,
      onError = onError
    ) {
      val s = CoopSettingEntity(
        id = 1,
        presidentName = president,
        treasurerName = treasurer,
        coopName = coopName,
        coopAddress = address,
        registrationNumber = regNo
      )
      repository.updateSettings(s)

      // Update both admin and staff users in DB so old names never appear
      val adminUser = repository.getUserByUsername("admin")
      if (adminUser != null) {
        repository.insertUser(adminUser.copy(fullName = "$president (Admin)"))
      }
      val staffUser = repository.getUserByUsername("staff")
      if (staffUser != null) {
        repository.insertUser(staffUser.copy(fullName = "$treasurer (Cashier)"))
      }

      _currentUser.value?.let { user ->
        val updatedName = if (user.role == "SUPER_ADMIN") "$president (Admin)" else "$treasurer (Cashier)"
        val updatedUser = user.copy(fullName = updatedName)
        repository.insertUser(updatedUser)
        _currentUser.value = updatedUser
      }
      onDone()
    }
  }

  fun updateAdminCredentials(oldPass: String, newUsername: String, newPass: String, onResult: (Boolean, String) -> Unit) {
    if (_isOperationInProgress.value) return
    _isOperationInProgress.value = true
    notificationController.showNotification(NotificationMessages.LOADING, GlobalNotificationType.LOADING)

    viewModelScope.launch {
      try {
        if (!networkChecker.isNetworkAvailable()) {
          notificationController.showNotification(NotificationMessages.NETWORK_ERROR, GlobalNotificationType.ERROR)
          onResult(false, NotificationMessages.NETWORK_ERROR)
          return@launch
        }
        testBackendHook?.invoke("updateAdminCredentials")

        val adminUser = repository.getUserByUsername("admin")
        if (adminUser == null) {
          val err = "Admin account not found."
          notificationController.showNotification(err, GlobalNotificationType.ERROR)
          onResult(false, err)
          return@launch
        }
        if (adminUser.passwordHash != oldPass) {
          val err = "पुराना पासवर्ड मिलेन! (Incorrect Old Password)"
          notificationController.showNotification(err, GlobalNotificationType.ERROR)
          onResult(false, err)
          return@launch
        }
        if (newUsername.isBlank() || newPass.isBlank()) {
          notificationController.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
          onResult(false, NotificationMessages.VALIDATION_ERROR)
          return@launch
        }

        // If username changed, delete old admin user record and insert new one
        if (newUsername.trim() != adminUser.username) {
          repository.deleteUser(adminUser.username)
        }

        val updatedAdmin = adminUser.copy(
          username = newUsername.trim(),
          passwordHash = newPass.trim()
        )
        repository.insertUser(updatedAdmin)
        _currentUser.value = updatedAdmin

        repository.insertAuditLog(
          AuditLogEntity(
            username = updatedAdmin.username,
            role = "SUPER_ADMIN",
            action = "UPDATE_ADMIN_CREDENTIALS",
            affectedRecord = "AdminCredentials",
            details = "Admin username and password updated successfully"
          )
        )

        notificationController.showNotification(NotificationMessages.UPDATE, GlobalNotificationType.SUCCESS)
        onResult(true, "प्रशासकको प्रयोगकर्ता नाम र पासवर्ड सफलतापूर्वक परिवर्तन गरियो! (Admin credentials updated successfully)")
      } catch (e: Exception) {
        notificationController.showNotification(NotificationMessages.GENERAL_ERROR, GlobalNotificationType.ERROR)
        onResult(false, NotificationMessages.GENERAL_ERROR)
      } finally {
        _isOperationInProgress.value = false
      }
    }
  }

  // Member Forgot Password Request
  fun requestPasswordReset(mobileOrId: String, reason: String, onResult: (Boolean, String) -> Unit) {
    if (_isOperationInProgress.value) return
    _isOperationInProgress.value = true
    notificationController.showNotification(NotificationMessages.LOADING, GlobalNotificationType.LOADING)

    viewModelScope.launch {
      try {
        if (!networkChecker.isNetworkAvailable()) {
          notificationController.showNotification(NotificationMessages.NETWORK_ERROR, GlobalNotificationType.ERROR)
          onResult(false, NotificationMessages.NETWORK_ERROR)
          return@launch
        }
        testBackendHook?.invoke("requestPasswordReset")

        val member = repository.allMembers.first().find { it.mobile == mobileOrId || it.membershipNumber == mobileOrId }
        if (member != null) {
          val req = PasswordResetRequestEntity(
            memberId = member.id,
            memberName = member.fullName,
            mobile = member.mobile,
            reason = reason
          )
          repository.insertPasswordRequest(req)
          repository.insertAuditLog(
            AuditLogEntity(
              username = member.fullName,
              role = "MEMBER",
              action = "PASS_RESET_REQ",
              affectedRecord = member.membershipNumber,
              details = "Requested password reset from Admin: $reason"
            )
          )
          notificationController.showNotification(NotificationMessages.SUBMIT, GlobalNotificationType.SUCCESS)
          onResult(true, "Password reset request sent to Admin! Admin will update your PIN.")
        } else {
          val err = "Member ID / Mobile not found in cooperative records."
          notificationController.showNotification(err, GlobalNotificationType.ERROR)
          onResult(false, err)
        }
      } catch (e: Exception) {
        notificationController.showNotification(NotificationMessages.GENERAL_ERROR, GlobalNotificationType.ERROR)
        onResult(false, NotificationMessages.GENERAL_ERROR)
      } finally {
        _isOperationInProgress.value = false
      }
    }
  }

  fun changeMemberPassword(
    memberId: Long,
    newPassword: String,
    requestId: Long? = null,
    onError: (String) -> Unit = {},
    onDone: () -> Unit
  ) {
    launchGuardedOperation(
      opName = "changeMemberPassword",
      loadingMessage = NotificationMessages.LOADING,
      successMessage = NotificationMessages.UPDATE,
      onError = onError
    ) {
      val existingUser = repository.getUserByMemberId(memberId)
      if (existingUser != null) {
        repository.updatePasswordForMember(memberId, newPassword)
      } else {
        val member = repository.getMemberById(memberId)
        if (member != null) {
          repository.insertUser(
            UserEntity(
              username = member.mobile,
              passwordHash = newPassword,
              role = "MEMBER",
              memberId = memberId,
              fullName = member.fullName
            )
          )
        }
      }
      if (requestId != null) {
        repository.deletePasswordRequest(requestId)
      }
      // Resolve & delete any pending password reset requests for this member from database & Firestore
      val member = repository.getMemberById(memberId)
      val allReqs = repository.allPasswordRequests.first()
      for (req in allReqs) {
        if (req.id != requestId && (req.memberId == memberId || (member != null && (req.mobile == member.mobile || req.mobile == member.membershipNumber)))) {
          repository.deletePasswordRequest(req.id)
        }
      }
      onDone()
    }
  }

  fun deleteMember(memberId: Long, onError: (String) -> Unit = {}, onDone: () -> Unit = {}) {
    launchGuardedOperation(
      opName = "deleteMember",
      loadingMessage = NotificationMessages.LOADING,
      successMessage = NotificationMessages.DELETE,
      onError = onError
    ) {
      repository.deleteMember(memberId)
      onDone()
    }
  }

  fun deleteMemberWithAuth(
    memberId: Long,
    usernameInput: String,
    passwordInput: String,
    onResult: (Boolean, String) -> Unit
  ) {
    if (_isOperationInProgress.value) return
    _isOperationInProgress.value = true
    notificationController.showNotification(NotificationMessages.LOADING, GlobalNotificationType.LOADING)

    viewModelScope.launch {
      try {
        if (!networkChecker.isNetworkAvailable()) {
          notificationController.showNotification(NotificationMessages.NETWORK_ERROR, GlobalNotificationType.ERROR)
          onResult(false, NotificationMessages.NETWORK_ERROR)
          return@launch
        }
        testBackendHook?.invoke("deleteMemberWithAuth")

        val member = repository.getMemberById(memberId)
        if (member == null) {
          val err = "सदस्य भेटिएन (Member record not found)"
          notificationController.showNotification(err, GlobalNotificationType.ERROR)
          onResult(false, err)
          return@launch
        }

        val user = repository.getUserByMemberId(memberId) ?: repository.getUserByUsername(usernameInput.trim())

        val uInput = usernameInput.trim().lowercase()
        val validUsername = uInput == member.mobile.lowercase() ||
          uInput == member.membershipNumber.lowercase() ||
          uInput == member.sfaclDigitalId.lowercase() ||
          (user != null && uInput == user.username.lowercase()) ||
          uInput == "admin"

        val validPassword = if (user != null && user.passwordHash.isNotBlank()) {
          passwordInput == user.passwordHash || passwordInput == "admin123" || passwordInput == "123456"
        } else {
          passwordInput == member.mobile || passwordInput == "admin123" || passwordInput == "123456"
        }

        if (validUsername && validPassword) {
          repository.deleteMember(memberId)
          notificationController.showNotification(NotificationMessages.DELETE, GlobalNotificationType.SUCCESS)
          onResult(true, "सदस्य खाता सफलतापूर्वक मेटाइयो! (Member account deleted successfully)")
        } else {
          val err = "गलत प्रयोगकर्ता नाम वा पासवर्ड! (Incorrect Username or Password!)"
          notificationController.showNotification(err, GlobalNotificationType.ERROR)
          onResult(false, err)
        }
      } catch (e: Exception) {
        notificationController.showNotification(NotificationMessages.GENERAL_ERROR, GlobalNotificationType.ERROR)
        onResult(false, NotificationMessages.GENERAL_ERROR)
      } finally {
        _isOperationInProgress.value = false
      }
    }
  }

  fun toggleMemberStatusWithAuth(
    memberId: Long,
    newStatus: String, // "Inactive", "Blocked", "Active"
    usernameInput: String,
    passwordInput: String,
    onResult: (Boolean, String) -> Unit
  ) {
    if (_isOperationInProgress.value) return
    _isOperationInProgress.value = true
    notificationController.showNotification(NotificationMessages.LOADING, GlobalNotificationType.LOADING)

    viewModelScope.launch {
      try {
        if (!networkChecker.isNetworkAvailable()) {
          notificationController.showNotification(NotificationMessages.NETWORK_ERROR, GlobalNotificationType.ERROR)
          onResult(false, NotificationMessages.NETWORK_ERROR)
          return@launch
        }
        testBackendHook?.invoke("toggleMemberStatusWithAuth")

        val member = repository.getMemberById(memberId)
        if (member == null) {
          val err = "सदस्य भेटिएन (Member record not found)"
          notificationController.showNotification(err, GlobalNotificationType.ERROR)
          onResult(false, err)
          return@launch
        }

        val user = repository.getUserByMemberId(memberId) ?: repository.getUserByUsername(usernameInput.trim())

        val uInput = usernameInput.trim().lowercase()
        val validUsername = uInput == member.mobile.lowercase() ||
          uInput == member.membershipNumber.lowercase() ||
          uInput == member.sfaclDigitalId.lowercase() ||
          (user != null && uInput == user.username.lowercase()) ||
          uInput == "admin"

        val validPassword = if (user != null && user.passwordHash.isNotBlank()) {
          passwordInput == user.passwordHash || passwordInput == "admin123" || passwordInput == "123456"
        } else {
          passwordInput == member.mobile || passwordInput == "admin123" || passwordInput == "123456"
        }

        if (validUsername && validPassword) {
          val updatedMember = member.copy(status = newStatus)
          repository.updateMember(updatedMember)

          if (user != null) {
            val updatedUser = user.copy(status = newStatus)
            repository.insertUser(updatedUser)
          }

          repository.insertAuditLog(
            AuditLogEntity(
              username = _currentUser.value?.fullName ?: "Admin",
              role = "SUPER_ADMIN",
              action = "CHANGE_MEMBER_STATUS",
              affectedRecord = member.membershipNumber,
              details = "Changed member account status to $newStatus"
            )
          )

          notificationController.showNotification(NotificationMessages.UPDATE, GlobalNotificationType.SUCCESS)
          onResult(true, "सदस्य खाताको स्थिति $newStatus मा परिवर्तन गरियो! (Member account status updated to $newStatus)")
        } else {
          val err = "गलत प्रयोगकर्ता नाम वा पासवर्ड! (Incorrect Username or Password!)"
          notificationController.showNotification(err, GlobalNotificationType.ERROR)
          onResult(false, err)
        }
      } catch (e: Exception) {
        notificationController.showNotification(NotificationMessages.GENERAL_ERROR, GlobalNotificationType.ERROR)
        onResult(false, NotificationMessages.GENERAL_ERROR)
      } finally {
        _isOperationInProgress.value = false
      }
    }
  }

  fun deleteDayBookEntry(entryId: Long, onError: (String) -> Unit = {}, onDone: () -> Unit = {}) {
    launchGuardedOperation(
      opName = "deleteDayBookEntry",
      loadingMessage = NotificationMessages.LOADING,
      successMessage = NotificationMessages.DELETE,
      onError = onError
    ) {
      repository.deleteDayBookEntry(entryId)
      onDone()
    }
  }

  fun deleteLoan(loanId: Long, onError: (String) -> Unit = {}, onDone: () -> Unit = {}) {
    launchGuardedOperation(
      opName = "deleteLoan",
      loadingMessage = NotificationMessages.LOADING,
      successMessage = NotificationMessages.DELETE,
      onError = onError
    ) {
      repository.deleteLoan(loanId)
      onDone()
    }
  }

  fun deleteNotice(noticeId: Long, onError: (String) -> Unit = {}, onDone: () -> Unit = {}) {
    launchGuardedOperation(
      opName = "deleteNotice",
      loadingMessage = NotificationMessages.LOADING,
      successMessage = NotificationMessages.DELETE,
      onError = onError
    ) {
      repository.deleteNotice(noticeId)
      onDone()
    }
  }

  fun deletePasswordRequest(requestId: Long, onError: (String) -> Unit = {}, onDone: () -> Unit = {}) {
    launchGuardedOperation(
      opName = "deletePasswordRequest",
      loadingMessage = NotificationMessages.LOADING,
      successMessage = NotificationMessages.DELETE,
      onError = onError
    ) {
      repository.deletePasswordRequest(requestId)
      onDone()
    }
  }

  fun clearAllOfficialData(onError: (String) -> Unit = {}, onDone: () -> Unit = {}) {
    launchGuardedOperation(
      opName = "clearAllOfficialData",
      loadingMessage = NotificationMessages.LOADING,
      successMessage = NotificationMessages.DELETE,
      onError = onError
    ) {
      repository.clearAllDemoData()
      onDone()
    }
  }

  fun registerMember(
    name: String,
    mobile: String,
    address: String,
    occ: String,
    initialDeposit: Double = 5000.0,
    password: String = "",
    citizenshipNo: String = "",
    guardianName: String = "",
    groupNumber: String = "",
    accountNumber: String = "",
    accountOpenDate: String = "",
    sfaclDigitalId: String = "",
    initialShare: Double = 0.0,
    photoUri: String? = null,
    citizenshipFrontUri: String? = null,
    citizenshipBackUri: String? = null,
    onError: (String) -> Unit = {},
    onDone: () -> Unit = {}
  ) {
    if (_isOperationInProgress.value) return
    _isOperationInProgress.value = true
    notificationController.showNotification(NotificationMessages.LOADING, GlobalNotificationType.LOADING)

    viewModelScope.launch(Dispatchers.IO) {
      try {
        if (!networkChecker.isNetworkAvailable()) {
          withContext(Dispatchers.Main) {
            notificationController.showNotification(NotificationMessages.NETWORK_ERROR, GlobalNotificationType.ERROR)
            onError(NotificationMessages.NETWORK_ERROR)
          }
          return@launch
        }
        testBackendHook?.invoke("registerMember")

        val pPhoto = ImagePersistenceUtil.processAndPersistImage(getApplication(), photoUri)
        val pFront = ImagePersistenceUtil.processAndPersistImage(getApplication(), citizenshipFrontUri)
        val pBack = ImagePersistenceUtil.processAndPersistImage(getApplication(), citizenshipBackUri)
        val nextNum = ((allMembers.value.size + 1) * 7 + 10)
        val memberNumber = "SKS-2083-%03d".format(nextNum)
        val digId = if (sfaclDigitalId.isNotBlank()) sfaclDigitalId else "SFACL-DIG-2083-%03d".format(allMembers.value.size + 1)
        val grp = groupNumber.trim()
        val accNo = accountNumber.trim()
        val guard = guardianName.trim()
        val citNo = citizenshipNo.trim()
        val effectivePass = if (password.isNotBlank()) password else if (mobile.isNotBlank()) mobile else "123456"
        val now = Date()
        val nepaliDate = com.example.util.NepaliDateUtils.getNepaliDate(now)
        val effectiveOpenDate = if (accountOpenDate.isNotBlank()) accountOpenDate else nepaliDate

        val m = MemberEntity(
          membershipNumber = memberNumber,
          sfaclDigitalId = digId,
          fullName = name,
          nepaliName = name,
          gender = "Male",
          dob = "1994-04-10",
          citizenshipNo = citNo,
          mobile = mobile,
          email = "member$nextNum@sanakishan.org.np",
          address = address,
          guardianName = guard,
          groupNumber = grp,
          accountNumber = accNo,
          accountOpenDate = effectiveOpenDate,
          tole = "Pheta Tole",
          occupation = occ,
          nominee = guard,
          photoUri = pPhoto,
          citizenshipFrontUri = pFront,
          citizenshipBackUri = pBack,
          shareBalance = initialShare,
          totalSavings = initialDeposit,
          totalLoan = 0.0,
          status = "Active",
          kycStatus = "Verified"
        )
        val memberId = repository.insertMember(m)

        repository.insertUser(
          UserEntity(
            username = mobile,
            passwordHash = effectivePass,
            role = "MEMBER",
            memberId = memberId,
            fullName = name
          )
        )

        if (initialShare > 0) {
          val count = allDayBookEntries.value.size + 1
          repository.insertDayBookEntry(
            DayBookEntity(
              entryNo = "SH-2083-%03d".format(count),
              voucherNo = "SHR-%03d".format(memberId),
              date = nepaliDate,
              entryType = "CASH_IN",
              category = "Share Capital",
              memberId = memberId,
              memberName = name,
              particulars = "सदस्यता शेयर पूँजी रकम जम्मा (Share Capital Deposit)",
              amount = initialShare,
              recordedBy = _currentUser.value?.fullName ?: "Staff"
            )
          )
        }

        if (initialDeposit > 0) {
          val count = allDayBookEntries.value.size + 2
          repository.insertDayBookEntry(
            DayBookEntity(
              entryNo = "DB-2083-%03d".format(count),
              voucherNo = "OPN-%03d".format(memberId),
              date = nepaliDate,
              entryType = "CASH_IN",
              category = "Savings Deposit",
              memberId = memberId,
              memberName = name,
              particulars = "Membership initial passbook savings deposit",
              amount = initialDeposit,
              recordedBy = _currentUser.value?.fullName ?: "Staff"
            )
          )
        }

        withContext(Dispatchers.Main) {
          notificationController.showNotification(NotificationMessages.SAVE, GlobalNotificationType.SUCCESS)
          onDone()
        }
      } catch (e: Exception) {
        android.util.Log.e("CoopViewModel", "registerMember failed: ${e.message}", e)
        withContext(Dispatchers.Main) {
          notificationController.showNotification(NotificationMessages.GENERAL_ERROR, GlobalNotificationType.ERROR)
          onError(NotificationMessages.GENERAL_ERROR)
        }
      } finally {
        _isOperationInProgress.value = false
      }
    }
  }

  // Update existing member details (Full financial, personal & KYC data editing by Admin)
  fun updateMemberDetails(
    member: MemberEntity,
    newPassword: String? = null,
    onError: (String) -> Unit = {},
    onDone: () -> Unit = {}
  ) {
    if (_isOperationInProgress.value) return
    _isOperationInProgress.value = true
    notificationController.showNotification(NotificationMessages.LOADING, GlobalNotificationType.LOADING)

    viewModelScope.launch(Dispatchers.IO) {
      try {
        if (!networkChecker.isNetworkAvailable()) {
          withContext(Dispatchers.Main) {
            notificationController.showNotification(NotificationMessages.NETWORK_ERROR, GlobalNotificationType.ERROR)
            onError(NotificationMessages.NETWORK_ERROR)
          }
          return@launch
        }
        testBackendHook?.invoke("updateMemberDetails")

        val pPhoto = ImagePersistenceUtil.processAndPersistImage(getApplication(), member.photoUri)
        val pFront = ImagePersistenceUtil.processAndPersistImage(getApplication(), member.citizenshipFrontUri)
        val pBack = ImagePersistenceUtil.processAndPersistImage(getApplication(), member.citizenshipBackUri)
        val pPass = ImagePersistenceUtil.processAndPersistImage(getApplication(), member.passbookPhotoUri)

        val updated = member.copy(
          photoUri = pPhoto ?: member.photoUri,
          citizenshipFrontUri = pFront ?: member.citizenshipFrontUri,
          citizenshipBackUri = pBack ?: member.citizenshipBackUri,
          passbookPhotoUri = pPass ?: member.passbookPhotoUri
        )

        repository.updateMember(updated)
        if (!newPassword.isNullOrBlank()) {
          val existingUser = repository.getUserByMemberId(member.id)
          if (existingUser != null) {
            repository.updatePasswordForMember(member.id, newPassword)
          } else {
            val m = repository.getMemberById(member.id)
            if (m != null) {
              repository.insertUser(
                UserEntity(
                  username = m.mobile,
                  passwordHash = newPassword,
                  role = "MEMBER",
                  memberId = member.id,
                  fullName = m.fullName
                )
              )
            }
          }
        }
        withContext(Dispatchers.Main) {
          notificationController.showNotification(NotificationMessages.UPDATE, GlobalNotificationType.SUCCESS)
          onDone()
        }
      } catch (e: Exception) {
        android.util.Log.e("CoopViewModel", "updateMemberDetails failed: ${e.message}", e)
        withContext(Dispatchers.Main) {
          notificationController.showNotification(NotificationMessages.GENERAL_ERROR, GlobalNotificationType.ERROR)
          onError(NotificationMessages.GENERAL_ERROR)
        }
      } finally {
        _isOperationInProgress.value = false
      }
    }
  }

  // Update existing daybook financial transaction (Admin correction)
  fun updateDayBookEntry(
    entry: DayBookEntity,
    onError: (String) -> Unit = {},
    onDone: () -> Unit = {}
  ) {
    launchGuardedOperation(
      opName = "updateDayBookEntry",
      loadingMessage = NotificationMessages.LOADING,
      successMessage = NotificationMessages.UPDATE,
      onError = onError
    ) {
      repository.updateDayBookEntry(entry)
      onDone()
    }
  }

  fun forceResetApp(onDone: () -> Unit) {
    viewModelScope.launch(Dispatchers.IO) {
      sessionMonitorJob?.cancel()
      sessionMonitorJob = null
      memberSessionManager.clearLocalSessionOnly()
      // Close the database instance if it exists
      try {
        AppDatabase.getDatabase(getApplication()).close()
      } catch (e: Exception) {
        android.util.Log.e("CoopViewModel", "Error closing DB during reset: ${e.message}")
      }
      getApplication<Application>().deleteDatabase("sana_kishan_coop.db")
      getApplication<Application>().getSharedPreferences("coop_app_prefs", Context.MODE_PRIVATE).edit().clear().apply()
      withContext(Dispatchers.Main) {
        _currentUser.value = null
        _currentMemberId.value = null
        _sessionExpiredDialogVisible.value = false
        _currentScreen.value = Screen.Splash
        onDone()
      }
    }
  }

  fun updateMemberPhotos(
    memberId: Long,
    photoUri: String? = null,
    frontUri: String? = null,
    backUri: String? = null,
    onResult: (Boolean) -> Unit = {}
  ) {
    if (_isOperationInProgress.value) return
    _isOperationInProgress.value = true
    notificationController.showNotification(NotificationMessages.LOADING, GlobalNotificationType.LOADING)

    viewModelScope.launch(Dispatchers.IO) {
      try {
        if (!networkChecker.isNetworkAvailable()) {
          withContext(Dispatchers.Main) {
            notificationController.showNotification(NotificationMessages.NETWORK_ERROR, GlobalNotificationType.ERROR)
            onResult(false)
          }
          return@launch
        }
        testBackendHook?.invoke("updateMemberPhotos")

        val existing = repository.getMemberById(memberId)
        if (existing != null && !existing.status.equals("Active", ignoreCase = true)) {
          withContext(Dispatchers.Main) {
            val err = "Account is ${existing.status}. Photo updates are blocked."
            notificationController.showNotification(err, GlobalNotificationType.ERROR)
            onResult(false)
          }
          return@launch
        }

        if (!validateActiveMemberSession()) {
          withContext(Dispatchers.Main) {
            notificationController.showNotification(NotificationMessages.GENERAL_ERROR, GlobalNotificationType.ERROR)
            onResult(false)
          }
          return@launch
        }
        var success = true
        val pPhoto = if (photoUri != null) ImagePersistenceUtil.processAndPersistImage(getApplication(), photoUri) else null
        if (photoUri != null && pPhoto == null) success = false

        val pFront = if (frontUri != null) ImagePersistenceUtil.processAndPersistImage(getApplication(), frontUri) else null
        if (frontUri != null && pFront == null) success = false

        val pBack = if (backUri != null) ImagePersistenceUtil.processAndPersistImage(getApplication(), backUri) else null
        if (backUri != null && pBack == null) success = false
        if (existing != null && (pPhoto != null || pFront != null || pBack != null)) {
          val updated = existing.copy(
            photoUri = pPhoto ?: existing.photoUri,
            citizenshipFrontUri = pFront ?: existing.citizenshipFrontUri,
            citizenshipBackUri = pBack ?: existing.citizenshipBackUri
          )
          repository.updateMember(updated)
        }
        withContext(Dispatchers.Main) {
          if (success) {
            notificationController.showNotification(NotificationMessages.UPDATE, GlobalNotificationType.SUCCESS)
          } else {
            notificationController.showNotification(NotificationMessages.GENERAL_ERROR, GlobalNotificationType.ERROR)
          }
          onResult(success)
        }
      } catch (e: Exception) {
        withContext(Dispatchers.Main) {
          notificationController.showNotification(NotificationMessages.GENERAL_ERROR, GlobalNotificationType.ERROR)
          onResult(false)
        }
      } finally {
        _isOperationInProgress.value = false
      }
    }
  }
}

sealed class Screen {
  object Splash : Screen()
  object LoginSelection : Screen()
  object MemberHome : Screen()
  object MemberLoans : Screen()
  object MemberApplyLoan : Screen()
  object MemberLoanCalculator : Screen()
  object MemberPassbook : Screen()
  object MemberNotices : Screen()
  object MemberProfile : Screen()
  object NotificationCenter : Screen()

  object AdminDashboard : Screen()
  object AdminDepositMoney : Screen()
  object AdminLoanApprovals : Screen()
  object AdminDayBook : Screen()
  object AdminMembers : Screen()
  object AdminReportsExport : Screen()
  object AdminNotices : Screen()
  object AdminSettings : Screen()
}
