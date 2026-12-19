package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.example.data.DayBookEntity
import com.example.data.LoanEntity
import com.example.data.MemberEntity
import com.example.data.NoticeEntity
import com.example.data.PasswordResetRequestEntity
import com.example.ui.CoopViewModel
import com.example.ui.Screen
import com.example.ui.components.AppNotificationHub
import com.example.ui.components.DialogNotificationPopupHost
import com.example.ui.components.GlobalNotificationType
import com.example.ui.components.LogoutConfirmationDialog
import com.example.ui.components.NotificationMessages
import com.example.ui.components.OfficialReceiptDialog
import com.example.ui.components.SanaKishanLogo
import com.example.ui.components.rememberFormActionController
import com.example.ui.theme.*
import com.example.util.CoopExportUtil
import com.example.util.ImagePersistenceUtil
import com.example.util.ImageSaveUtil
import com.example.util.ReceiptPrintModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(viewModel: CoopViewModel) {
  BackHandler { viewModel.navigateTo(Screen.LoginSelection) }
  val isDarkMode by viewModel.isDarkMode.collectAsState()
  val members by viewModel.allMembers.collectAsStateWithLifecycle()
  val loans by viewModel.allLoans.collectAsStateWithLifecycle()
  val daybook by viewModel.allDayBookEntries.collectAsStateWithLifecycle()
  val passwordRequests by viewModel.allPasswordRequests.collectAsStateWithLifecycle()
  val settings by viewModel.coopSettings.collectAsStateWithLifecycle()

  val pendingLoans = loans.filter { it.status == "Pending" }
  val pendingPasswordReqs = passwordRequests.filter { it.status == "Pending" }

  val totalCashIn = daybook.filter { it.entryType == "CASH_IN" }.sumOf { it.amount }
  val totalCashOut = daybook.filter { it.entryType == "CASH_OUT" }.sumOf { it.amount }
  val closingCash = totalCashIn - totalCashOut

  var showDepositDialog by remember { mutableStateOf(false) }
  var showWithdrawDialog by remember { mutableStateOf(false) }
  var currentReceiptToShow by remember { mutableStateOf<ReceiptPrintModel?>(null) }
  var showPasswordRequestsDialog by remember { mutableStateOf(false) }
  var showLogoutConfirmDialog by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            SanaKishanLogo(size = 38.dp, elevation = 2.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text("Admin Portal", color = PrimaryGreenLight, fontWeight = FontWeight.Bold, fontSize = 17.sp)
              Text("अध्यक्ष: ${settings?.presidentName ?: "Dhupendra Sah"}", color = TextGray, fontSize = 11.sp)
            }
          }
        },
        actions = {
          ThemeToggleButton(
            isDark = isDarkMode,
            onToggle = { viewModel.toggleDarkMode() }
          )
          IconButton(onClick = { viewModel.navigateTo(Screen.AdminSettings) }) {
            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = TextWhite)
          }
          IconButton(
            onClick = { showLogoutConfirmDialog = true },
            modifier = Modifier.testTag("admin_logout_button")
          ) {
            Icon(Icons.Default.Logout, contentDescription = "Logout", tint = TextWhite)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground)
      )
    },
    bottomBar = {
      NavigationBar(containerColor = DarkSurface) {
        NavigationBarItem(
          selected = true,
          onClick = { viewModel.navigateTo(Screen.AdminDashboard) },
          icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
          label = { Text("Dashboard", fontSize = 10.sp) },
          colors = NavigationBarItemDefaults.colors(selectedIconColor = PrimaryGreenLight, selectedTextColor = PrimaryGreenLight, unselectedIconColor = TextGray, indicatorColor = Color(0xFF1E3A1E))
        )
        NavigationBarItem(
          selected = false,
          onClick = { showDepositDialog = true },
          icon = { Icon(Icons.Default.AddCard, contentDescription = "Deposit") },
          label = { Text("Deposit", fontSize = 10.sp) },
          colors = NavigationBarItemDefaults.colors(selectedIconColor = PrimaryGreenLight, unselectedIconColor = TextGray)
        )
        NavigationBarItem(
          selected = false,
          onClick = { viewModel.navigateTo(Screen.AdminLoanApprovals) },
          icon = {
            BadgedBox(badge = { if (pendingLoans.isNotEmpty()) Badge { Text("${pendingLoans.size}") } }) {
              Icon(Icons.Default.VerifiedUser, contentDescription = "Loans")
            }
          },
          label = { Text("Loans", fontSize = 10.sp) },
          colors = NavigationBarItemDefaults.colors(selectedIconColor = PrimaryGreenLight, unselectedIconColor = TextGray)
        )
        NavigationBarItem(
          selected = false,
          onClick = { viewModel.navigateTo(Screen.AdminDayBook) },
          icon = { Icon(Icons.Default.Book, contentDescription = "Day Book") },
          label = { Text("Day Book", fontSize = 10.sp) },
          colors = NavigationBarItemDefaults.colors(selectedIconColor = PrimaryGreenLight, unselectedIconColor = TextGray)
        )
        NavigationBarItem(
          selected = false,
          onClick = { viewModel.navigateTo(Screen.AdminMembers) },
          icon = { Icon(Icons.Default.Group, contentDescription = "Members") },
          label = { Text("Members", fontSize = 10.sp) },
          colors = NavigationBarItemDefaults.colors(selectedIconColor = PrimaryGreenLight, unselectedIconColor = TextGray)
        )
      }
    },
    containerColor = DarkBackground
  ) { padding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      if (pendingPasswordReqs.isNotEmpty()) {
        Card(
          onClick = { showPasswordRequestsDialog = true },
          colors = CardDefaults.cardColors(containerColor = Color(0xFF332014)),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.Key, contentDescription = null, tint = Color(0xFFFFB74D))
              Column {
                Text(text = "${pendingPasswordReqs.size} Password Reset Request(s)", color = Color(0xFFFFB74D), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(text = "Tap to view & reset member PINs", color = TextGray, fontSize = 11.sp)
              }
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color(0xFFFFB74D))
          }
        }
      }

      // Day Book Summary Card (Compact & Elegant)
      Card(
        colors = CardDefaults.cardColors(containerColor = PrimaryGreen),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Text(text = "Physical Cash in Office (दिन पुस्तिका मौज्दात)", color = TextWhite.copy(alpha = 0.85f), fontSize = 11.5.sp)
          Spacer(modifier = Modifier.height(2.dp))
          Text(text = "रू %,.0f".format(closingCash), color = TextWhite, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
          Spacer(modifier = Modifier.height(8.dp))
          Divider(color = TextWhite.copy(alpha = 0.25f))
          Spacer(modifier = Modifier.height(6.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
              Text(text = "Total Cash In (आम्दानी)", color = TextWhite.copy(alpha = 0.8f), fontSize = 10.5.sp)
              Text(text = "+रू %,.0f".format(totalCashIn), color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(text = "Total Cash Out (खर्च/ऋण)", color = TextWhite.copy(alpha = 0.8f), fontSize = 10.5.sp)
              Text(text = "-रू %,.0f".format(totalCashOut), color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
          }
        }
      }

      Text(text = "Cooperative Operations", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AdminQuickCard(
          icon = Icons.Default.AddCard,
          title = "Deposit Cash\n(नगद जम्मा)",
          subtitle = "Instant Receipt",
          modifier = Modifier.weight(1f)
        ) {
          viewModel.navigateTo(Screen.AdminDepositMoney)
        }

        AdminQuickCard(
          icon = Icons.Default.Payments,
          title = "Withdraw Cash\n(नगद भुक्तानी)",
          subtitle = "Instant Receipt",
          modifier = Modifier.weight(1f)
        ) {
          viewModel.navigateTo(Screen.AdminDepositMoney)
        }
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AdminQuickCard(
          icon = Icons.Default.VerifiedUser,
          title = "Loan Approvals\n(ऋण स्वीकृति)",
          subtitle = "${pendingLoans.size} Pending",
          modifier = Modifier.weight(1f)
        ) {
          viewModel.navigateTo(Screen.AdminLoanApprovals)
        }

        AdminQuickCard(
          icon = Icons.Default.Group,
          title = "Members Directory\n(सदस्य नामावली)",
          subtitle = "${members.size} Members",
          modifier = Modifier.weight(1f)
        ) {
          viewModel.navigateTo(Screen.AdminMembers)
        }
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AdminQuickCard(
          icon = Icons.Default.PictureAsPdf,
          title = "Reports & Export\n(रिपोर्ट निकाल्नुहोस)",
          subtitle = "PDF & WhatsApp",
          modifier = Modifier.weight(1f)
        ) {
          viewModel.navigateTo(Screen.AdminReportsExport)
        }

        AdminQuickCard(
          icon = Icons.Default.Campaign,
          title = "Notices\n(सूचना पाटी)",
          subtitle = "Broadcast to all",
          modifier = Modifier.weight(1f)
        ) {
          viewModel.navigateTo(Screen.AdminNotices)
        }
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AdminQuickCard(
          icon = Icons.Default.Book,
          title = "Day Book Register\n(दैनिक खाता)",
          subtitle = "${daybook.size} Entries",
          modifier = Modifier.weight(1f)
        ) {
          viewModel.navigateTo(Screen.AdminDayBook)
        }

        AdminQuickCard(
          icon = Icons.Default.Settings,
          title = "Signatures & Info\n(अध्यक्ष / कोषाध्यक्ष)",
          subtitle = "Edit Names",
          modifier = Modifier.weight(1f)
        ) {
          viewModel.navigateTo(Screen.AdminSettings)
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(text = "Created by NepaSoft Tech", color = TextGray, fontSize = 11.sp, fontWeight = FontWeight.Medium)
      }
    }

    if (showDepositDialog) {
      AdminDepositCashDialog(
        members = members,
        onDismiss = { showDepositDialog = false },
        onConfirmDeposit = { memberId, amt, cat, part, onDone ->
          viewModel.recordCashDeposit(
            memberId = memberId,
            amount = amt,
            category = cat,
            particulars = part,
            onError = { onDone(false) }
          ) { receipt ->
            onDone(true)
            showDepositDialog = false
            currentReceiptToShow = receipt
          }
        }
      )
    }

    if (showWithdrawDialog) {
      AdminWithdrawCashDialog(
        members = members,
        onDismiss = { showWithdrawDialog = false },
        onConfirmWithdraw = { memberId, amt, cat, part, onDone ->
          viewModel.recordCashWithdrawal(
            memberId = memberId,
            amount = amt,
            category = cat,
            particulars = part,
            onError = { onDone(false) }
          ) { receipt ->
            onDone(true)
            showWithdrawDialog = false
            currentReceiptToShow = receipt
          }
        }
      )
    }

    currentReceiptToShow?.let { receipt ->
      OfficialReceiptDialog(
        receipt = receipt,
        onDismiss = { currentReceiptToShow = null }
      )
    }

    if (showPasswordRequestsDialog) {
      PendingPasswordRequestsDialog(
        requests = pendingPasswordReqs,
        members = members,
        onDismiss = { showPasswordRequestsDialog = false },
        onResetPassword = { memberId, reqId, newPin, onError, onDone ->
          viewModel.changeMemberPassword(
            memberId = memberId,
            newPassword = newPin,
            requestId = reqId,
            onError = onError
          ) {
            onDone()
          }
        },
        onDismissRequest = { reqId ->
          viewModel.deletePasswordRequest(reqId)
        }
      )
    }

    if (showLogoutConfirmDialog) {
      LogoutConfirmationDialog(
        onConfirmLogout = {
          showLogoutConfirmDialog = false
          viewModel.logout()
        },
        onDismiss = { showLogoutConfirmDialog = false }
      )
    }
  }
}

@Composable
fun AdminQuickCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  Card(
    onClick = onClick,
    colors = CardDefaults.cardColors(containerColor = DarkSurface),
    shape = RoundedCornerShape(14.dp),
    modifier = modifier.height(100.dp)
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(12.dp),
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = CircleShape, color = Color(0xFF183B18), modifier = Modifier.size(32.dp)) {
          Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = GreenCredit, modifier = Modifier.size(16.dp))
          }
        }
        Text(text = subtitle, color = PrimaryGreenLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
      }
      Text(text = title, color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold, lineHeight = 14.sp)
    }
  }
}

// -------------------------------------------------------------
// DEPOSIT CASH DIALOG
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDepositCashDialog(
  members: List<MemberEntity>,
  initialMemberId: Long? = null,
  onDismiss: () -> Unit,
  onConfirmDeposit: (Long, Double, String, String, (Boolean) -> Unit) -> Unit
) {
  var selectedMemberIndex by remember {
    val idx = if (initialMemberId != null) members.indexOfFirst { it.id == initialMemberId } else 0
    mutableStateOf(if (idx >= 0) idx else 0)
  }
  var amountStr by remember { mutableStateOf("") }
  var category by remember { mutableStateOf("Savings Deposit") }
  var particulars by remember { mutableStateOf("Counter physical cash deposit") }
  var expandedMemberDropdown by remember { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier.fillMaxWidth(0.92f),
    containerColor = DarkSurface,
    title = {
      Column {
        Text("Deposit Cash (नगद जम्मा रसिद)", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Issue official deposit receipt immediately", color = PrimaryGreenLight, fontSize = 11.sp)
      }
    },
    text = {
      val formController = rememberFormActionController()
      DialogNotificationPopupHost(AppNotificationHub.controller)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .imePadding()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Text("Select Member (सदस्य छान्नुहोस्):", color = TextGray, fontSize = 12.sp)

        if (members.isNotEmpty()) {
          val selectedMember = members[selectedMemberIndex.coerceIn(0, members.size - 1)]
          val isSelectedActive = selectedMember.status.equals("Active", ignoreCase = true)
          Card(
            onClick = { expandedMemberDropdown = !expandedMemberDropdown },
            colors = CardDefaults.cardColors(containerColor = DarkBackground),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.padding(12.dp).fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(text = selectedMember.fullName, color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                  if (!isSelectedActive) {
                    Surface(
                      shape = RoundedCornerShape(4.dp),
                      color = if (selectedMember.status.equals("Blocked", ignoreCase = true)) Color(0xFF331616) else Color(0xFF332014)
                    ) {
                      Text(
                        text = selectedMember.status.uppercase(),
                        color = if (selectedMember.status.equals("Blocked", ignoreCase = true)) RedDebit else Color(0xFFFF9800),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                      )
                    }
                  }
                }
                Text(text = "${selectedMember.membershipNumber} • ${selectedMember.mobile}", color = PrimaryGreenLight, fontSize = 11.sp)
              }
              Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = TextWhite)
            }
          }

          if (!isSelectedActive) {
            Card(
              colors = CardDefaults.cardColors(containerColor = Color(0xFF3D1616)),
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = "Account is ${selectedMember.status.uppercase()}. Admin cannot add money to a ${selectedMember.status.lowercase()} account.",
                color = Color(0xFFFFB4A9),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(10.dp)
              )
            }
          }

          if (expandedMemberDropdown) {
            Card(colors = CardDefaults.cardColors(containerColor = DarkBackground), modifier = Modifier.fillMaxWidth().height(160.dp)) {
              LazyColumn {
                items(members) { m ->
                  val statusSuffix = if (!m.status.equals("Active", ignoreCase = true)) " [${m.status.uppercase()}]" else ""
                  Text(
                    text = "${m.fullName} (${m.membershipNumber})$statusSuffix",
                    color = if (!m.status.equals("Active", ignoreCase = true)) RedDebit else if (m.id == selectedMember.id) PrimaryGreenLight else TextWhite,
                    modifier = Modifier
                      .fillMaxWidth()
                      .clickable {
                        selectedMemberIndex = members.indexOf(m)
                        expandedMemberDropdown = false
                      }
                      .padding(10.dp),
                    fontSize = 12.sp
                  )
                }
              }
            }
          }
        }

        OutlinedTextField(
          value = amountStr,
          onValueChange = {
            amountStr = it
            errorMessage = null
          },
          label = { Text("Deposit Amount (जम्मा रकम रू)", color = TextGray) },
          placeholder = { Text("e.g. 5000", color = TextGray) },
          leadingIcon = { Text("  रू ", color = TextWhite, fontWeight = FontWeight.Bold) },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(10.dp),
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
        )

        errorMessage?.let { err ->
          Text(err, color = RedDebit, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }

        OutlinedTextField(
          value = particulars,
          onValueChange = { particulars = it },
          label = { Text("Particulars / Remarks (विवरण)", color = TextGray) },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(10.dp),
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() })
        )
      }
    },
    confirmButton = {
      val formController = rememberFormActionController()
      val selectedActive = members.isNotEmpty() && members[selectedMemberIndex.coerceIn(0, members.size - 1)].status.equals("Active", ignoreCase = true)
      Button(
        onClick = {
          formController.dismissKeyboardAndClearFocus()
          val amt = amountStr.toDoubleOrNull() ?: 0.0
          if (amt <= 0 || members.isEmpty()) {
            errorMessage = NotificationMessages.VALIDATION_ERROR
            AppNotificationHub.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
            return@Button
          }
          val m = members[selectedMemberIndex.coerceIn(0, members.size - 1)]
          if (!m.status.equals("Active", ignoreCase = true)) {
            errorMessage = "Account is ${m.status}. Cannot add money to a ${m.status.lowercase()} account."
            AppNotificationHub.showNotification(errorMessage!!, GlobalNotificationType.ERROR)
            return@Button
          }
          isSubmitting = true
          onConfirmDeposit(m.id, amt, category, particulars) {
            isSubmitting = false
          }
        },
        enabled = !isSubmitting && selectedActive,
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight)
      ) {
        Text("Generate Official Receipt & Save", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel", color = TextGray) }
    }
  )
}

// -------------------------------------------------------------
// WITHDRAW CASH DIALOG (Separate Dedicated Withdrawal with Receipt)
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminWithdrawCashDialog(
  members: List<MemberEntity>,
  initialMemberId: Long? = null,
  onDismiss: () -> Unit,
  onConfirmWithdraw: (Long, Double, String, String, (Boolean) -> Unit) -> Unit
) {
  var selectedMemberIndex by remember {
    val idx = if (initialMemberId != null) members.indexOfFirst { it.id == initialMemberId } else 0
    mutableStateOf(if (idx >= 0) idx else 0)
  }
  var amountStr by remember { mutableStateOf("") }
  var category by remember { mutableStateOf("Savings Withdrawal") }
  var particulars by remember { mutableStateOf("Counter cash withdrawal (नगद भुक्तानी)") }
  var expandedMemberDropdown by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var isSubmitting by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier.fillMaxWidth(0.92f),
    containerColor = DarkSurface,
    title = {
      Column {
        Text("Withdraw Cash (नगद भुक्तानी रसिद)", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Issue official withdrawal receipt immediately", color = Color(0xFFFFB74D), fontSize = 11.sp)
      }
    },
    text = {
      val formController = rememberFormActionController()
      DialogNotificationPopupHost(AppNotificationHub.controller)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .imePadding()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Text("Select Member (सदस्य छान्नुहोस्):", color = TextGray, fontSize = 12.sp)

        if (members.isNotEmpty()) {
          val selectedMember = members[selectedMemberIndex.coerceIn(0, members.size - 1)]
          val isSelectedActive = selectedMember.status.equals("Active", ignoreCase = true)
          Card(
            onClick = { expandedMemberDropdown = !expandedMemberDropdown },
            colors = CardDefaults.cardColors(containerColor = DarkBackground),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.padding(12.dp).fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(text = selectedMember.fullName, color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                  if (!isSelectedActive) {
                    Surface(
                      shape = RoundedCornerShape(4.dp),
                      color = if (selectedMember.status.equals("Blocked", ignoreCase = true)) Color(0xFF331616) else Color(0xFF332014)
                    ) {
                      Text(
                        text = selectedMember.status.uppercase(),
                        color = if (selectedMember.status.equals("Blocked", ignoreCase = true)) RedDebit else Color(0xFFFF9800),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                      )
                    }
                  }
                }
                Text(text = "${selectedMember.membershipNumber} • ${selectedMember.mobile}", color = PrimaryGreenLight, fontSize = 11.sp)
              }
              Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = TextWhite)
            }
          }

          if (!isSelectedActive) {
            Card(
              colors = CardDefaults.cardColors(containerColor = Color(0xFF3D1616)),
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = "Account is ${selectedMember.status.uppercase()}. Withdrawals are blocked for this account.",
                color = Color(0xFFFFB4A9),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(10.dp)
              )
            }
          }

          if (expandedMemberDropdown) {
            Card(colors = CardDefaults.cardColors(containerColor = DarkBackground), modifier = Modifier.fillMaxWidth().height(160.dp)) {
              LazyColumn {
                items(members) { m ->
                  val statusSuffix = if (!m.status.equals("Active", ignoreCase = true)) " [${m.status.uppercase()}]" else ""
                  Text(
                    text = "${m.fullName} (${m.membershipNumber})$statusSuffix",
                    color = if (!m.status.equals("Active", ignoreCase = true)) RedDebit else if (m.id == selectedMember.id) PrimaryGreenLight else TextWhite,
                    modifier = Modifier
                      .fillMaxWidth()
                      .clickable {
                        selectedMemberIndex = members.indexOf(m)
                        expandedMemberDropdown = false
                      }
                      .padding(10.dp),
                    fontSize = 12.sp
                  )
                }
              }
            }
          }

          Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF26190D)),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.padding(10.dp).fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("Available Savings (मौज्दात बचत):", color = Color(0xFFFFCC80), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
              Text("रू %,.0f".format(selectedMember.totalSavings), color = TextWhite, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            }
          }
        }

        OutlinedTextField(
          value = amountStr,
          onValueChange = {
            amountStr = it
            errorMessage = null
          },
          label = { Text("Withdraw Amount (भुक्तानी रकम रू)", color = TextGray) },
          placeholder = { Text("e.g. 2000", color = TextGray) },
          leadingIcon = { Text("  रू ", color = TextWhite, fontWeight = FontWeight.Bold) },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(10.dp),
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
        )

        errorMessage?.let { err ->
          Text(err, color = RedDebit, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }

        OutlinedTextField(
          value = particulars,
          onValueChange = { particulars = it },
          label = { Text("Particulars / Remarks (विवरण)", color = TextGray) },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(10.dp),
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() })
        )
      }
    },
    confirmButton = {
      val formController = rememberFormActionController()
      val selectedActive = members.isNotEmpty() && members[selectedMemberIndex.coerceIn(0, members.size - 1)].status.equals("Active", ignoreCase = true)
      Button(
        onClick = {
          formController.dismissKeyboardAndClearFocus()
          val amt = amountStr.toDoubleOrNull() ?: 0.0
          if (amt <= 0) {
            errorMessage = NotificationMessages.VALIDATION_ERROR
            AppNotificationHub.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
            return@Button
          }
          if (members.isNotEmpty()) {
            val m = members[selectedMemberIndex.coerceIn(0, members.size - 1)]
            if (!m.status.equals("Active", ignoreCase = true)) {
              errorMessage = "Account is ${m.status}. Withdrawals are blocked for this account."
              AppNotificationHub.showNotification(errorMessage!!, GlobalNotificationType.ERROR)
              return@Button
            }
            if (amt > m.totalSavings) {
              errorMessage = "रकम उपलब्ध बचत (रू %,.0f) भन्दा बढी भयो!".format(m.totalSavings)
              AppNotificationHub.showNotification(errorMessage!!, GlobalNotificationType.WARNING)
              return@Button
            }
            isSubmitting = true
            onConfirmWithdraw(m.id, amt, category, particulars) {
              isSubmitting = false
            }
          }
        },
        enabled = !isSubmitting && selectedActive,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE65100))
      ) {
        Text("Generate Official Receipt & Withdraw", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel", color = TextGray) }
    }
  )
}

// -------------------------------------------------------------
// ADMIN REPORTS & EXPORT SCREEN (PDF, Image & WhatsApp)
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminReportsExportScreen(viewModel: CoopViewModel) {
  BackHandler { viewModel.navigateTo(Screen.AdminDashboard) }
  val members by viewModel.allMembers.collectAsStateWithLifecycle()
  val daybook by viewModel.allDayBookEntries.collectAsStateWithLifecycle()
  val loans by viewModel.allLoans.collectAsStateWithLifecycle()
  val context = LocalContext.current

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            SanaKishanLogo(size = 32.dp, elevation = 2.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Reports & Export (रिपोर्ट निकाल्नुहोस्)", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateTo(Screen.AdminDashboard) }) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextWhite)
          }
        }
      )
    },
    containerColor = DarkBackground
  ) { padding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // Report 1: All Members Directory
      Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(shape = CircleShape, color = Color(0xFF1B3D1B), modifier = Modifier.size(40.dp)) {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Group, contentDescription = null, tint = GreenCredit)
              }
            }
            Column {
              Text("All Members Directory Report", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)
              Text("Complete directory list (${members.size} members) with KYC & Logo", color = TextGray, fontSize = 11.sp)
            }
          }

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = {
                val file = CoopExportUtil.exportMemberDirectoryPdf(context, members)
                if (file != null) {
                  val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(android.content.Intent.EXTRA_TEXT, "Sana Kishan SFACL - All Members Directory Report")
                    putExtra(android.content.Intent.EXTRA_STREAM, androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                  }
                  context.startActivity(android.content.Intent.createChooser(sendIntent, "Share Members Directory"))
                }
              },
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.weight(1f).height(42.dp)
            ) {
              Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(3.dp))
              Text("WhatsApp", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            Button(
              onClick = {
                val file = CoopExportUtil.exportMemberDirectoryPdf(context, members)
                if (file != null) {
                  viewModel.showNotification(NotificationMessages.SAVE, GlobalNotificationType.SUCCESS)
                  val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                  val viewIntent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/pdf")
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                  }
                  context.startActivity(android.content.Intent.createChooser(viewIntent, "Open Directory PDF"))
                }
              },
              colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.weight(1f).height(42.dp)
            ) {
              Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = TextWhite, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(3.dp))
              Text("PDF", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      // Report 2: 12-Months Financial Statement & Audit Report
      Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(shape = CircleShape, color = Color(0xFF1B3D1B), modifier = Modifier.size(40.dp)) {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Assessment, contentDescription = null, tint = GreenCredit)
              }
            }
            Column {
              Text("12-Months Financial Statement & Audit Report", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)
              Text("Certified audit trail with emblem logo & portfolio balance", color = TextGray, fontSize = 11.sp)
            }
          }

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = {
                val file = CoopExportUtil.exportAuditReportPdf(context, daybook, loans)
                if (file != null) {
                  val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(android.content.Intent.EXTRA_TEXT, "Sana Kishan SFACL - 12 Months Audit Statement")
                    putExtra(android.content.Intent.EXTRA_STREAM, androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                  }
                  context.startActivity(android.content.Intent.createChooser(sendIntent, "Share Audit Report"))
                }
              },
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.weight(1f).height(42.dp)
            ) {
              Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(3.dp))
              Text("WhatsApp", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            Button(
              onClick = {
                val file = CoopExportUtil.exportAuditReportPdf(context, daybook, loans)
                if (file != null) {
                  viewModel.showNotification(NotificationMessages.SAVE, GlobalNotificationType.SUCCESS)
                  val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                  val viewIntent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/pdf")
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                  }
                  context.startActivity(android.content.Intent.createChooser(viewIntent, "Open Audit Report"))
                }
              },
              colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.weight(1f).height(42.dp)
            ) {
              Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = TextWhite, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(3.dp))
              Text("PDF", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(text = "Created by NepaSoft Tech", color = TextGray, fontSize = 11.sp, fontWeight = FontWeight.Medium)
      }
    }
  }
}

// -------------------------------------------------------------
// ADMIN NOTICES (सूचना पाटी) SCREEN
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminNoticesScreen(viewModel: CoopViewModel) {
  BackHandler { viewModel.navigateTo(Screen.AdminDashboard) }
  val notices by viewModel.allNotices.collectAsStateWithLifecycle()
  var showAddNoticeDialog by remember { mutableStateOf(false) }
  var noticeToDelete by remember { mutableStateOf<NoticeEntity?>(null) }
  var noticeTitle by remember { mutableStateOf("") }
  var noticeContent by remember { mutableStateOf("") }
  var noticePriority by remember { mutableStateOf("Normal") }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Broadcast Notices (सूचना पाटी)", color = TextWhite, fontWeight = FontWeight.Bold) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateTo(Screen.AdminDashboard) }) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextWhite)
          }
        },
        actions = {
          Button(
            onClick = { showAddNoticeDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
            shape = RoundedCornerShape(10.dp)
          ) {
            Icon(Icons.Default.AddAlert, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Publish Notice", fontSize = 12.sp)
          }
        }
      )
    },
    containerColor = DarkBackground
  ) { padding ->
    LazyColumn(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      items(notices) { notice ->
        val isUrgent = notice.priority == "Urgent"
        Card(
          colors = CardDefaults.cardColors(containerColor = DarkSurface),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text(text = notice.title, color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = if (isUrgent) Color(0xFF3D1616) else Color(0xFF163316)
                ) {
                  Text(
                    text = notice.priority,
                    color = if (isUrgent) RedDebit else GreenCredit,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                  )
                }

                IconButton(
                  onClick = { noticeToDelete = notice },
                  modifier = Modifier.size(30.dp)
                ) {
                  Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = "Delete Notice",
                    tint = RedDebit,
                    modifier = Modifier.size(18.dp)
                  )
                }
              }
            }
            Text(text = notice.content, color = TextGray, fontSize = 13.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(text = "Published by: ${notice.publishedBy}", color = PrimaryGreenLight, fontSize = 11.sp)
              Text(text = notice.publishedDate, color = TextGray, fontSize = 11.sp)
            }
          }
        }
      }

      item {
        Spacer(modifier = Modifier.height(10.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
          Text(text = "Created by NepaSoft Tech", color = TextGray, fontSize = 11.sp)
        }
      }
    }

    val isBusy by viewModel.isOperationInProgress.collectAsStateWithLifecycle()

    if (showAddNoticeDialog) {
      AlertDialog(
        onDismissRequest = { if (!isBusy) showAddNoticeDialog = false },
        containerColor = DarkSurface,
        title = { Text("Publish Notice to All Members", color = TextWhite, fontWeight = FontWeight.Bold) },
        text = {
          val formController = rememberFormActionController()
          DialogNotificationPopupHost(viewModel.notificationController)
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = noticeTitle,
              onValueChange = { noticeTitle = it },
              label = { Text("Notice Title (सूचना शीर्षक)", color = TextGray) },
              modifier = Modifier.fillMaxWidth(),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
              singleLine = true,
              shape = RoundedCornerShape(10.dp)
            )
            OutlinedTextField(
              value = noticeContent,
              onValueChange = { noticeContent = it },
              label = { Text("Notice Details (सूचनाको पूर्ण व्यहोरा)", color = TextGray) },
              modifier = Modifier.fillMaxWidth().height(120.dp),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
              keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() }),
              shape = RoundedCornerShape(10.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { noticePriority = "Normal" },
                colors = ButtonDefaults.buttonColors(containerColor = if (noticePriority == "Normal") PrimaryGreen else DarkSurfaceVariant)
              ) {
                Text("Normal")
              }
              Button(
                onClick = { noticePriority = "Urgent" },
                colors = ButtonDefaults.buttonColors(containerColor = if (noticePriority == "Urgent") RedDebit else DarkSurfaceVariant)
              ) {
                Text("Urgent")
              }
            }
          }
        },
        confirmButton = {
          val formController = rememberFormActionController()
          Button(
            onClick = {
              formController.dismissKeyboardAndClearFocus()
              if (noticeTitle.isBlank() || noticeContent.isBlank()) {
                viewModel.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
                return@Button
              }
              viewModel.publishNotice(
                title = noticeTitle.trim(),
                content = noticeContent.trim(),
                priority = noticePriority
              ) {
                showAddNoticeDialog = false
                noticeTitle = ""
                noticeContent = ""
              }
            },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight)
          ) {
            Text("Publish Notice")
          }
        },
        dismissButton = {
          TextButton(onClick = { showAddNoticeDialog = false }, enabled = !isBusy) { Text("Cancel", color = TextGray) }
        }
      )
    }

    noticeToDelete?.let { n ->
      AlertDialog(
        onDismissRequest = { if (!isBusy) noticeToDelete = null },
        containerColor = DarkSurface,
        icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = RedDebit, modifier = Modifier.size(32.dp)) },
        title = { Text("Delete Notice?", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
          DialogNotificationPopupHost(viewModel.notificationController)
          Text("Are you sure you want to permanently delete notice '${n.title}'?", color = TextWhite, fontSize = 13.sp)
        },
        confirmButton = {
          Button(
            onClick = {
              viewModel.deleteNotice(n.id) {
                noticeToDelete = null
              }
            },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = RedDebit)
          ) {
            Text("Yes, Delete Notice", fontWeight = FontWeight.Bold)
          }
        },
        dismissButton = {
          TextButton(onClick = { noticeToDelete = null }, enabled = !isBusy) { Text("Cancel", color = TextGray) }
        }
      )
    }
  }
}

// -------------------------------------------------------------
// ADMIN SETTINGS: EDIT DUAL SIGNATURE NAMES (अध्यक्ष & कोषाध्यक्ष)
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminSettingsScreen(viewModel: CoopViewModel) {
  BackHandler { viewModel.navigateTo(Screen.AdminDashboard) }
  val isDarkMode by viewModel.isDarkMode.collectAsState()
  val settings by viewModel.coopSettings.collectAsStateWithLifecycle()
  var presidentName by remember { mutableStateOf(settings?.presidentName ?: "Dhupendra Sah") }
  var treasurerName by remember { mutableStateOf(settings?.treasurerName ?: "") }
  var coopName by remember { mutableStateOf(settings?.coopName ?: "साना किसान कृषि सहकारी संस्था लि.") }
  var address by remember { mutableStateOf(settings?.coopAddress ?: "फेटा-०१, बारा, नेपाल") }
  var regNo by remember { mutableStateOf(settings?.registrationNumber ?: "142/065/066") }
  var savedSuccess by remember { mutableStateOf(false) }
  var isInitialized by remember { mutableStateOf(false) }

  LaunchedEffect(settings) {
    if (!isInitialized && settings != null) {
      settings?.let {
        presidentName = it.presidentName
        treasurerName = it.treasurerName
        coopName = it.coopName
        address = it.coopAddress
        regNo = it.registrationNumber
      }
      isInitialized = true
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Coop Settings & Signatures", color = TextWhite, fontWeight = FontWeight.Bold) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateTo(Screen.AdminDashboard) }) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextWhite)
          }
        },
        actions = {
          ThemeToggleButton(
            isDark = isDarkMode,
            onToggle = { viewModel.toggleDarkMode() }
          )
        }
      )
    },
    containerColor = DarkBackground
  ) { padding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      if (savedSuccess) {
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF132B13))) {
          Text("Official signatures and settings saved successfully! All receipts and vouchers now reflect these updated names.", color = GreenCredit, fontWeight = FontWeight.Bold, modifier = Modifier.padding(14.dp))
        }
      }

      // Official Cooperative Logo Showcase Card
      Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(16.dp).fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          SanaKishanLogo(size = 56.dp, elevation = 4.dp)
          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("Official Cooperative Logo", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
              Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFF132B13)) {
                Text("Verified", color = GreenCredit, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
              }
            }
            Text("Sana Kishan SFACL Official Emblem (आधिकारिक छाप)", color = PrimaryGreenLight, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text("Set as official logo for App Icon, Receipts, Passbooks & Day Book Reports.", color = TextGray, fontSize = 10.sp)
          }
        }
      }

      // App Theme Switch (Dark / Light Mode Option)
      Text("APP THEME / DISPLAY MODE (रंग र मोड)", color = PrimaryGreenLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)

      Card(colors = CardDefaults.cardColors(containerColor = DarkSurface), shape = RoundedCornerShape(14.dp)) {
        Row(
          modifier = Modifier.padding(16.dp).fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(
              shape = CircleShape,
              color = if (isDarkMode) Color(0xFF263326) else Color(0xFFFFF9C4),
              modifier = Modifier.size(42.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (isDarkMode) Icons.Default.DarkMode else Icons.Default.LightMode,
                  contentDescription = null,
                  tint = if (isDarkMode) PrimaryGreenLight else Color(0xFFF57F17),
                  modifier = Modifier.size(22.dp)
                )
              }
            }
            Column {
              Text(
                text = if (isDarkMode) "Dark Mode (डार्क मोड)" else "Light Mode (लाइट मोड)",
                color = TextWhite,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
              )
              Text(
                text = if (isDarkMode) "Switch to clean Light mode" else "Switch to battery-saving Dark mode",
                color = TextGray,
                fontSize = 11.sp
              )
            }
          }

          Switch(
            checked = isDarkMode,
            onCheckedChange = { viewModel.setDarkMode(it) },
            colors = SwitchDefaults.colors(
              checkedThumbColor = PrimaryGreenLight,
              checkedTrackColor = AccentGreenContainer
            )
          )
        }
      }

      val formController = rememberFormActionController()
      val isBusy by viewModel.isOperationInProgress.collectAsStateWithLifecycle()

      Text("OFFICIAL RECEIPT SIGNATURES (हस्ताक्षरकर्ता)", color = PrimaryGreenLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)

      Card(colors = CardDefaults.cardColors(containerColor = DarkSurface), shape = RoundedCornerShape(14.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          OutlinedTextField(
            value = presidentName,
            onValueChange = { presidentName = it },
            label = { Text("अध्यक्षको नाम (President Name)", color = TextGray) },
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = PrimaryGreenLight) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true
          )

          OutlinedTextField(
            value = treasurerName,
            onValueChange = { treasurerName = it },
            label = { Text("कोषाध्यक्षको नाम (Treasurer Name)", color = TextGray) },
            leadingIcon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = PrimaryGreenLight) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true
          )
        }
      }

      Text("COOPERATIVE INFORMATION (संस्था विवरण)", color = PrimaryGreenLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)

      Card(colors = CardDefaults.cardColors(containerColor = DarkSurface), shape = RoundedCornerShape(14.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          OutlinedTextField(
            value = coopName,
            onValueChange = { coopName = it },
            label = { Text("संस्थाको नाम (Cooperative Name)", color = TextGray) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true
          )

          OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("ठेगाना (Address)", color = TextGray) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true
          )

          OutlinedTextField(
            value = regNo,
            onValueChange = { regNo = it },
            label = { Text("दर्ता नं (Registration Number)", color = TextGray) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() }),
            singleLine = true
          )
        }
      }

      Button(
        onClick = {
          formController.dismissKeyboardAndClearFocus()
          if (presidentName.isBlank() || coopName.isBlank() || regNo.isBlank()) {
            viewModel.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
            return@Button
          }
          viewModel.updateCoopSettings(
            president = presidentName.trim(),
            treasurer = treasurerName.trim(),
            coopName = coopName.trim(),
            address = address.trim(),
            regNo = regNo.trim(),
            onError = { savedSuccess = false }
          ) {
            savedSuccess = true
          }
        },
        enabled = !isBusy,
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(10.dp)
      ) {
        Text("Save Settings & Update Receipts", fontWeight = FontWeight.Bold)
      }

      Spacer(modifier = Modifier.height(6.dp))
      Text("ADMIN SECURITY (प्रशासक सुरक्षा - युजरनेम र पासवर्ड)", color = PrimaryGreenLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)

      var oldPassInput by remember { mutableStateOf("") }
      var newUsernameInput by remember { mutableStateOf("admin") }
      var newPassInput by remember { mutableStateOf("") }
      var credUpdateNote by remember { mutableStateOf<String?>(null) }
      var isCredSuccess by remember { mutableStateOf(false) }

      Card(colors = CardDefaults.cardColors(containerColor = DarkSurface), shape = RoundedCornerShape(14.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("Change Admin Login Credentials:", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)

          OutlinedTextField(
            value = oldPassInput,
            onValueChange = { oldPassInput = it },
            label = { Text("पुराना पासवर्ड (Old Password)", color = TextGray) },
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = PrimaryGreenLight) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true
          )

          OutlinedTextField(
            value = newUsernameInput,
            onValueChange = { newUsernameInput = it },
            label = { Text("नयाँ प्रयोगकर्ता नाम (New Username)", color = TextGray) },
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = PrimaryGreenLight) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true
          )

          OutlinedTextField(
            value = newPassInput,
            onValueChange = { newPassInput = it },
            label = { Text("नयाँ पासवर्ड (New Password / PIN)", color = TextGray) },
            leadingIcon = { Icon(Icons.Default.Key, contentDescription = null, tint = PrimaryGreenLight) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() }),
            singleLine = true
          )

          if (credUpdateNote != null) {
            Text(
              text = credUpdateNote ?: "",
              color = if (isCredSuccess) GreenCredit else RedDebit,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold
            )
          }

          Button(
            onClick = {
              formController.dismissKeyboardAndClearFocus()
              if (oldPassInput.isBlank() || newUsernameInput.isBlank() || newPassInput.isBlank()) {
                isCredSuccess = false
                credUpdateNote = NotificationMessages.VALIDATION_ERROR
                viewModel.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
                return@Button
              }
              viewModel.updateAdminCredentials(oldPassInput, newUsernameInput, newPassInput) { success, msg ->
                isCredSuccess = success
                credUpdateNote = msg
                if (success) {
                  oldPassInput = ""
                  newPassInput = ""
                }
              }
            },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
            modifier = Modifier.fillMaxWidth().height(42.dp),
            shape = RoundedCornerShape(8.dp)
          ) {
            Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Update Admin Credentials", fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(text = "Created by NepaSoft Tech", color = TextGray, fontSize = 11.sp)
      }
    }
  }
}

// -------------------------------------------------------------
// ADMIN LOAN APPROVALS SCREEN WITH RECEIPT DISBURSEMENT
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminLoanApprovalsScreen(viewModel: CoopViewModel) {
  BackHandler { viewModel.navigateTo(Screen.AdminDashboard) }
  val loans by viewModel.allLoans.collectAsStateWithLifecycle()
  val allMembers by viewModel.allMembers.collectAsStateWithLifecycle()
  var selectedTab by remember { mutableStateOf(0) }
  val tabs = listOf("Pending", "Active", "All")

  val filteredLoans = when (selectedTab) {
    0 -> loans.filter { it.status == "Pending" }
    1 -> loans.filter { it.status == "Active" || it.status == "Approved" }
    else -> loans
  }

  var loanToApprove by remember { mutableStateOf<LoanEntity?>(null) }
  var approvedAmtStr by remember { mutableStateOf("") }
  var approvalNote by remember { mutableStateOf("") }
  var approvalTenure by remember { mutableStateOf(12) }

  var loanToReject by remember { mutableStateOf<LoanEntity?>(null) }
  var rejectionReason by remember { mutableStateOf("") }
  var loanToDelete by remember { mutableStateOf<LoanEntity?>(null) }

  var currentDisbursedReceipt by remember { mutableStateOf<ReceiptPrintModel?>(null) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Loan Approvals & Management", color = TextWhite, fontWeight = FontWeight.Bold) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateTo(Screen.AdminDashboard) }) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextWhite)
          }
        }
      )
    },
    containerColor = DarkBackground
  ) { padding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .padding(horizontal = 16.dp)
    ) {
      ScrollableTabRow(
        selectedTabIndex = selectedTab,
        containerColor = DarkBackground,
        edgePadding = 0.dp,
        divider = {}
      ) {
        tabs.forEachIndexed { index, title ->
          val isSelected = selectedTab == index
          Tab(
            selected = isSelected,
            onClick = { selectedTab = index },
            text = {
              Text(
                text = title,
                color = if (isSelected) TextWhite else TextGray,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                fontSize = 13.sp
              )
            },
            modifier = Modifier
              .padding(end = 8.dp)
              .clip(RoundedCornerShape(20.dp))
              .background(if (isSelected) PrimaryGreen else DarkSurface)
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      if (filteredLoans.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
          Text("No loans under this filter.", color = TextGray, fontSize = 14.sp)
        }
      } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
          items(filteredLoans) { loan ->
            val isPending = loan.status == "Pending"
            val isApproved = loan.status == "Approved" || loan.status == "Active"
            val applicant = allMembers.find { it.id == loan.memberId }
            val isApplicantActive = applicant?.status?.equals("Active", ignoreCase = true) != false

            Card(
              colors = CardDefaults.cardColors(containerColor = DarkSurface),
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(16.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      Text(text = "${loan.loanType} Loan", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                      if (!isApplicantActive && applicant != null) {
                        Surface(
                          shape = RoundedCornerShape(4.dp),
                          color = if (applicant.status.equals("Blocked", ignoreCase = true)) Color(0xFF331616) else Color(0xFF332014)
                        ) {
                          Text(
                            text = applicant.status.uppercase(),
                            color = if (applicant.status.equals("Blocked", ignoreCase = true)) RedDebit else Color(0xFFFF9800),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                          )
                        }
                      }
                    }
                    Text(text = "Applicant: ${loan.memberName} (${loan.loanNumber})", color = PrimaryGreenLight, fontSize = 12.sp)
                  }
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = if (isPending) Color(0xFF33230A) else if (isApproved) Color(0xFF132B13) else Color(0xFF331414)
                    ) {
                      Text(
                        text = loan.status,
                        color = if (isPending) Color(0xFFFFB74D) else if (isApproved) GreenCredit else Color(0xFFFF8A80),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                      )
                    }

                    IconButton(
                      onClick = { loanToDelete = loan },
                      modifier = Modifier.size(32.dp)
                    ) {
                      Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Delete Loan",
                        tint = RedDebit,
                        modifier = Modifier.size(18.dp)
                      )
                    }
                  }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Divider(color = DarkSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Column {
                    Text(text = "Requested Amount", color = TextGray, fontSize = 11.sp)
                    Text(text = "रू %,.0f".format(loan.requestedAmount), color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                  }
                  Column {
                    Text(text = "Tenure", color = TextGray, fontSize = 11.sp)
                    Text(text = "${loan.tenureMonths} Months", color = TextWhite, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                  }
                  Column(horizontalAlignment = Alignment.End) {
                    Text(text = "Monthly EMI", color = TextGray, fontSize = 11.sp)
                    Text(text = "रू %,.0f".format(loan.nextDueAmount), color = GreenCredit, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                  }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(text = "Purpose: ${loan.purpose}", color = TextGray, fontSize = 12.sp)
                Text(text = "Collateral: ${loan.collateral}", color = TextGray, fontSize = 11.sp)
                Text(text = "Guarantor: ${loan.guarantor}", color = TextGray, fontSize = 11.sp)

                if (!isApplicantActive && applicant != null) {
                  Spacer(modifier = Modifier.height(8.dp))
                  Text(
                    text = "Member account is ${applicant.status.uppercase()}. Disbursement is disabled.",
                    color = RedDebit,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                  )
                }

                if (isPending) {
                  Spacer(modifier = Modifier.height(14.dp))
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                      onClick = {
                        loanToApprove = loan
                        approvedAmtStr = "%.0f".format(loan.requestedAmount)
                        approvalNote = "Approved by Loan Committee"
                        approvalTenure = loan.tenureMonths
                      },
                      enabled = isApplicantActive,
                      colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
                      shape = RoundedCornerShape(10.dp),
                      modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                      Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Approve & Disburse", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    OutlinedButton(
                      onClick = {
                        loanToReject = loan
                        rejectionReason = "Collateral verification needed"
                      },
                      colors = ButtonDefaults.outlinedButtonColors(contentColor = RedDebit),
                      shape = RoundedCornerShape(10.dp),
                      modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                      Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Reject", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                  }
                }
              }
            }
          }

          item {
            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
              Text(text = "Created by NepaSoft Tech", color = TextGray, fontSize = 11.sp)
            }
          }
        }
      }
    }

    val isBusy by viewModel.isOperationInProgress.collectAsStateWithLifecycle()

    loanToApprove?.let { loan ->
      AlertDialog(
        onDismissRequest = { if (!isBusy) loanToApprove = null },
        containerColor = DarkSurface,
        title = {
          Column {
            Text("Approve & Disburse Loan", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Applicant: ${loan.memberName}", color = PrimaryGreenLight, fontSize = 12.sp)
          }
        },
        text = {
          val formController = rememberFormActionController()
          DialogNotificationPopupHost(viewModel.notificationController)
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = approvedAmtStr,
              onValueChange = { approvedAmtStr = it },
              label = { Text("Approved Amount (रू)", color = TextGray) },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp)
            )
            OutlinedTextField(
              value = approvalNote,
              onValueChange = { approvalNote = it },
              label = { Text("Committee Decision & Disburse Note", color = TextGray) },
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
              keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() }),
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp)
            )
          }
        },
        confirmButton = {
          val formController = rememberFormActionController()
          Button(
            onClick = {
              formController.dismissKeyboardAndClearFocus()
              val amt = approvedAmtStr.toDoubleOrNull()
              if (amt == null || amt <= 0.0) {
                viewModel.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
                return@Button
              }
              viewModel.approveLoan(loan.id, amt, approvalTenure, approvalNote) { receipt ->
                loanToApprove = null
                currentDisbursedReceipt = receipt
              }
            },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight)
          ) {
            Text("Confirm & Generate Receipt")
          }
        },
        dismissButton = {
          TextButton(onClick = { loanToApprove = null }, enabled = !isBusy) { Text("Cancel", color = TextGray) }
        }
      )
    }

    loanToReject?.let { loan ->
      AlertDialog(
        onDismissRequest = { if (!isBusy) loanToReject = null },
        containerColor = DarkSurface,
        title = { Text("Reject Loan Application", color = TextWhite, fontWeight = FontWeight.Bold) },
        text = {
          val formController = rememberFormActionController()
          DialogNotificationPopupHost(viewModel.notificationController)
          OutlinedTextField(
            value = rejectionReason,
            onValueChange = { rejectionReason = it },
            label = { Text("Reason for Rejection", color = TextGray) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() }),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
          )
        },
        confirmButton = {
          val formController = rememberFormActionController()
          Button(
            onClick = {
              formController.dismissKeyboardAndClearFocus()
              if (rejectionReason.isBlank()) {
                viewModel.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
                return@Button
              }
              viewModel.rejectLoan(loan.id, rejectionReason.trim()) { loanToReject = null }
            },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = RedDebit)
          ) {
            Text("Confirm Rejection")
          }
        },
        dismissButton = {
          TextButton(onClick = { loanToReject = null }, enabled = !isBusy) { Text("Cancel", color = TextGray) }
        }
      )
    }

    loanToDelete?.let { loan ->
      AlertDialog(
        onDismissRequest = { if (!isBusy) loanToDelete = null },
        containerColor = DarkSurface,
        icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = RedDebit, modifier = Modifier.size(32.dp)) },
        title = { Text("Delete Loan Record?", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
          DialogNotificationPopupHost(viewModel.notificationController)
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Are you sure you want to permanently delete this ${loan.loanType} Loan (${loan.loanNumber}) for member '${loan.memberName}'?", color = TextWhite, fontSize = 13.sp)
            Text("This loan application/record will be permanently removed.", color = TextGray, fontSize = 11.sp)
          }
        },
        confirmButton = {
          Button(
            onClick = {
              viewModel.deleteLoan(loan.id) {
                loanToDelete = null
              }
            },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = RedDebit)
          ) {
            Text("Yes, Delete Loan", fontWeight = FontWeight.Bold)
          }
        },
        dismissButton = {
          TextButton(onClick = { loanToDelete = null }, enabled = !isBusy) { Text("Cancel", color = TextGray) }
        }
      )
    }

    currentDisbursedReceipt?.let { receipt ->
      OfficialReceiptDialog(receipt = receipt, onDismiss = { currentDisbursedReceipt = null })
    }
  }
}

// -------------------------------------------------------------
// ADMIN DAY BOOK (दैनिक खाता) SCREEN
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDayBookScreen(viewModel: CoopViewModel) {
  BackHandler { viewModel.navigateTo(Screen.AdminDashboard) }
  val daybook by viewModel.allDayBookEntries.collectAsStateWithLifecycle()
  val members by viewModel.allMembers.collectAsStateWithLifecycle()
  var showAddEntryDialog by remember { mutableStateOf(false) }
  var entryToDelete by remember { mutableStateOf<DayBookEntity?>(null) }
  var entryToEdit by remember { mutableStateOf<DayBookEntity?>(null) }

  var memberForPassbookUpload by remember { mutableStateOf<MemberEntity?>(null) }
  var showPassbookUploadDialog by remember { mutableStateOf(false) }
  var passbookSuccessNote by remember { mutableStateOf<String?>(null) }

  var imagePickerTarget by remember { mutableStateOf<String?>(null) } // "daybook_passbook"
  var showSourceDialog by remember { mutableStateOf(false) }

  if (showSourceDialog) {
    com.example.ui.components.ImageSourceOptionDialog(
      onDismiss = { showSourceDialog = false },
      onImageSelected = { uri ->
        if (imagePickerTarget == "daybook_passbook") {
          memberForPassbookUpload?.let { m ->
            viewModel.updateMemberPassbookPhoto(m.id, uri.toString())
            passbookSuccessNote = "Real passbook photo updated for ${m.fullName}!"
          }
          memberForPassbookUpload = null
          showPassbookUploadDialog = false
        }
        showSourceDialog = false
      }
    )
  }

  var entryType by remember { mutableStateOf("CASH_IN") }
  var voucherNo by remember { mutableStateOf("") }
  var selectedMemberIndex by remember { mutableStateOf(0) }
  var particulars by remember { mutableStateOf("") }
  var amountStr by remember { mutableStateOf("") }

  val totalCashIn = daybook.filter { it.entryType == "CASH_IN" }.sumOf { it.amount }
  val totalCashOut = daybook.filter { it.entryType == "CASH_OUT" }.sumOf { it.amount }
  val closingBalance = totalCashIn - totalCashOut

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Day Book Record", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("दैनिक खाता • Pheta-01, Bara", color = TextGray, fontSize = 11.sp)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateTo(Screen.AdminDashboard) }) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextWhite)
          }
        },
        actions = {
          FilledTonalButton(
            onClick = {
              if (members.isNotEmpty()) {
                memberForPassbookUpload = members.first()
              }
              showPassbookUploadDialog = true
            },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = DarkSurfaceVariant, contentColor = PrimaryGreenLight),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            modifier = Modifier.height(36.dp)
          ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = PrimaryGreenLight, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add Real Passbook", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }

          Spacer(modifier = Modifier.width(6.dp))

          Button(
            onClick = {
              showAddEntryDialog = true
              voucherNo = "VCH-%03d".format(daybook.size + 1)
            },
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.height(36.dp)
          ) {
            Icon(Icons.Default.Add, contentDescription = null, tint = TextWhite, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add Entry", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        }
      )
    },
    containerColor = DarkBackground
  ) { padding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .padding(horizontal = 16.dp)
    ) {
      Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(14.dp).fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column {
            Text(text = "Cash In (आम्दानी)", color = TextGray, fontSize = 11.sp)
            Text(text = "+रू %,.0f".format(totalCashIn), color = GreenCredit, fontWeight = FontWeight.Bold, fontSize = 15.sp)
          }
          Column {
            Text(text = "Cash Out (खर्च/ऋण)", color = TextGray, fontSize = 11.sp)
            Text(text = "-रू %,.0f".format(totalCashOut), color = RedDebit, fontWeight = FontWeight.Bold, fontSize = 15.sp)
          }
          Column(horizontalAlignment = Alignment.End) {
            Text(text = "Closing Cash", color = TextGray, fontSize = 11.sp)
            Text(text = "रू %,.0f".format(closingBalance), color = TextWhite, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
          }
        }
      }

      if (passbookSuccessNote != null) {
        Spacer(modifier = Modifier.height(8.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF132B13)), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
          Text(passbookSuccessNote ?: "", color = GreenCredit, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(10.dp))
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      Text(text = "Physical Cash Register Entries", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
      Spacer(modifier = Modifier.height(10.dp))

      LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(daybook) { entry ->
          val isCashIn = entry.entryType == "CASH_IN"

          Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp).fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
              ) {
                Surface(
                  shape = CircleShape,
                  color = if (isCashIn) Color(0xFF132B13) else Color(0xFF2C1515),
                  modifier = Modifier.size(28.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = if (isCashIn) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                      contentDescription = null,
                      tint = if (isCashIn) GreenCredit else RedDebit,
                      modifier = Modifier.size(14.dp)
                    )
                  }
                }

                Column {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = entry.category, color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "(${entry.voucherNo})", color = PrimaryGreenLight, fontSize = 9.5.sp)
                  }
                  Text(text = "Member: ${entry.memberName}", color = TextGray, fontSize = 10.5.sp)
                  if (entry.particulars.isNotBlank()) {
                    Text(text = entry.particulars, color = TextGray.copy(alpha = 0.75f), fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                }
              }

              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    text = "${if (isCashIn) "+रू " else "-रू "}" + "%,.0f".format(entry.amount),
                    color = if (isCashIn) GreenCredit else RedDebit,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp
                  )
                  Text(text = entry.date, color = TextGray, fontSize = 9.5.sp)
                }

                if (entry.memberId != null) {
                  val linkedMember = members.find { it.id == entry.memberId } ?: members.find { it.fullName == entry.memberName }
                  val isLinkedActive = linkedMember == null || linkedMember.status.equals("Active", ignoreCase = true)
                  IconButton(
                    onClick = {
                      if (linkedMember != null && isLinkedActive) {
                        memberForPassbookUpload = linkedMember
                        imagePickerTarget = "daybook_passbook"
                        showSourceDialog = true
                      }
                    },
                    enabled = isLinkedActive,
                    modifier = Modifier.size(26.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Default.PhotoLibrary,
                      contentDescription = "Attach Real Passbook Photo",
                      tint = if (isLinkedActive) PrimaryGreenLight else TextGray,
                      modifier = Modifier.size(15.dp)
                    )
                  }
                }

                IconButton(
                  onClick = { entryToEdit = entry },
                  modifier = Modifier.size(26.dp)
                ) {
                  Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit Day Book Entry",
                    tint = Color(0xFFFFD54F),
                    modifier = Modifier.size(15.dp)
                  )
                }

                IconButton(
                  onClick = { entryToDelete = entry },
                  modifier = Modifier.size(26.dp)
                ) {
                  Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete Day Book Entry",
                    tint = RedDebit,
                    modifier = Modifier.size(15.dp)
                  )
                }
              }
            }
          }
        }

        item {
          Spacer(modifier = Modifier.height(12.dp))
          Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(text = "Created by NepaSoft Tech", color = TextGray, fontSize = 11.sp)
          }
        }
      }
    }

    val isBusy by viewModel.isOperationInProgress.collectAsStateWithLifecycle()

    if (showAddEntryDialog) {
      AlertDialog(
        onDismissRequest = { if (!isBusy) showAddEntryDialog = false },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.92f),
        containerColor = DarkSurface,
        title = { Text("Record Physical Day Book Entry", color = TextWhite, fontWeight = FontWeight.Bold) },
        text = {
          val formController = rememberFormActionController()
          DialogNotificationPopupHost(viewModel.notificationController)
          Column(
            modifier = Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { entryType = "CASH_IN" },
                colors = ButtonDefaults.buttonColors(containerColor = if (entryType == "CASH_IN") PrimaryGreen else DarkSurfaceVariant),
                modifier = Modifier.weight(1f)
              ) {
                Text("Cash In (+ आम्दानी)", fontSize = 11.sp)
              }
              Button(
                onClick = { entryType = "CASH_OUT" },
                colors = ButtonDefaults.buttonColors(containerColor = if (entryType == "CASH_OUT") RedDebit else DarkSurfaceVariant),
                modifier = Modifier.weight(1f)
              ) {
                Text("Cash Out (- खर्च)", fontSize = 11.sp)
              }
            }

            if (members.isNotEmpty()) {
              Text("Member (सदस्य छान्नुहोस्):", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
              var memberExpanded by remember { mutableStateOf(false) }
              val currentM = members[selectedMemberIndex.coerceIn(0, members.size - 1)]
              val isCurrentActive = currentM.status.equals("Active", ignoreCase = true)

              ExposedDropdownMenuBox(
                expanded = memberExpanded,
                onExpandedChange = { memberExpanded = !memberExpanded }
              ) {
                OutlinedTextField(
                  value = "${currentM.fullName} (${currentM.membershipNumber})" + if (!isCurrentActive) " [${currentM.status.uppercase()}]" else "",
                  onValueChange = {},
                  readOnly = true,
                  trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = memberExpanded) },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.fillMaxWidth().menuAnchor()
                )

                ExposedDropdownMenu(
                  expanded = memberExpanded,
                  onDismissRequest = { memberExpanded = false },
                  modifier = Modifier.background(DarkSurface)
                ) {
                  members.forEachIndexed { idx, mem ->
                    val memStatusTag = if (!mem.status.equals("Active", ignoreCase = true)) " [${mem.status.uppercase()}]" else ""
                    DropdownMenuItem(
                      text = {
                        Text(
                          "${mem.fullName} • ${mem.membershipNumber}$memStatusTag",
                          color = if (!mem.status.equals("Active", ignoreCase = true)) RedDebit else TextWhite,
                          fontSize = 12.sp
                        )
                      },
                      onClick = {
                        selectedMemberIndex = idx
                        memberExpanded = false
                      }
                    )
                  }
                }
              }

              if (!isCurrentActive) {
                Card(
                  colors = CardDefaults.cardColors(containerColor = Color(0xFF3D1616)),
                  shape = RoundedCornerShape(8.dp),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Text(
                    text = "Account is ${currentM.status.uppercase()}. Day book entries and passbook updates are disabled.",
                    color = Color(0xFFFFB4A9),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(10.dp)
                  )
                }
              }

              Button(
                onClick = {
                  memberForPassbookUpload = currentM
                  imagePickerTarget = "daybook_passbook"
                  showSourceDialog = true
                },
                enabled = isCurrentActive,
                colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = PrimaryGreenLight, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Attach Real Passbook Photo (Gallery)", color = TextWhite, fontSize = 11.sp)
              }
            }

            OutlinedTextField(
              value = voucherNo,
              onValueChange = { voucherNo = it },
              label = { Text("Voucher / Receipt No.", color = TextGray) },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp),
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )

            OutlinedTextField(
              value = amountStr,
              onValueChange = { amountStr = it },
              label = { Text("Amount (रू)", color = TextGray) },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp),
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
            )

            OutlinedTextField(
              value = particulars,
              onValueChange = { particulars = it },
              label = { Text("Particulars / Description (विवरण)", color = TextGray) },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp),
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
              keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() })
            )
          }
        },
        confirmButton = {
          val formController = rememberFormActionController()
          val isSelectedMemberActive = members.isNotEmpty() && members[selectedMemberIndex.coerceIn(0, members.size - 1)].status.equals("Active", ignoreCase = true)
          Button(
            onClick = {
              formController.dismissKeyboardAndClearFocus()
              val amt = amountStr.toDoubleOrNull() ?: 0.0
              if (amt <= 0 || members.isEmpty()) {
                viewModel.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
                return@Button
              }
              val m = members[selectedMemberIndex.coerceIn(0, members.size - 1)]
              viewModel.recordDayBookEntry(
                voucherNo = voucherNo,
                date = com.example.util.NepaliDateUtils.getNepaliDate(java.util.Date()),
                entryType = entryType,
                category = if (entryType == "CASH_IN") "Savings Deposit" else "Disbursement / Expense",
                memberId = m.id,
                memberName = m.fullName,
                particulars = particulars,
                amount = amt
              ) {
                showAddEntryDialog = false
                particulars = ""
                amountStr = ""
              }
            },
            enabled = !isBusy && isSelectedMemberActive,
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight)
          ) {
            Text("Save Entry")
          }
        },
        dismissButton = {
          TextButton(onClick = { showAddEntryDialog = false }, enabled = !isBusy) { Text("Cancel", color = TextGray) }
        }
      )
    }

    entryToDelete?.let { entry ->
      AlertDialog(
        onDismissRequest = { if (!isBusy) entryToDelete = null },
        containerColor = DarkSurface,
        icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = RedDebit, modifier = Modifier.size(32.dp)) },
        title = { Text("Delete Physical Cash Register Entry?", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
          DialogNotificationPopupHost(viewModel.notificationController)
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Are you sure you want to permanently delete voucher '${entry.voucherNo}' (${entry.category} - रू %,.0f)?".format(entry.amount), color = TextWhite, fontSize = 13.sp)
            Text("This transaction will be automatically removed from member '${entry.memberName}' account balance and passbook history.", color = Color(0xFFFFB4A9), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
          }
        },
        confirmButton = {
          Button(
            onClick = {
              viewModel.deleteDayBookEntry(entry.id) {
                entryToDelete = null
              }
            },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = RedDebit)
          ) {
            Text("Yes, Delete Entry & Update Account", fontWeight = FontWeight.Bold)
          }
        },
        dismissButton = {
          TextButton(onClick = { entryToDelete = null }, enabled = !isBusy) { Text("Cancel", color = TextGray) }
        }
      )
    }

    if (showPassbookUploadDialog) {
      AlertDialog(
        onDismissRequest = { showPassbookUploadDialog = false },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.92f),
        containerColor = DarkSurface,
        title = {
          Column {
            Text("Add Real Passbook (ग्यालरीबाट पासबुक)", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("Members can only see this real passbook in their app", color = PrimaryGreenLight, fontSize = 11.sp)
          }
        },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Select Member (सदस्य छान्नुहोस्):", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

            var dropdownExpanded by remember { mutableStateOf(false) }
            val chosenMember = memberForPassbookUpload ?: members.firstOrNull()

            ExposedDropdownMenuBox(
              expanded = dropdownExpanded,
              onExpandedChange = { dropdownExpanded = !dropdownExpanded }
            ) {
              OutlinedTextField(
                value = chosenMember?.let { "${it.fullName} (${it.membershipNumber})" } ?: "No members registered",
                onValueChange = {},
                readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().menuAnchor()
              )

              ExposedDropdownMenu(
                expanded = dropdownExpanded,
                onDismissRequest = { dropdownExpanded = false },
                modifier = Modifier.background(DarkSurface)
              ) {
                members.forEach { m ->
                  DropdownMenuItem(
                    text = { Text("${m.fullName} • ${m.membershipNumber}", color = TextWhite, fontSize = 12.sp) },
                    onClick = {
                      memberForPassbookUpload = m
                      dropdownExpanded = false
                    }
                  )
                }
              }
            }

            if (chosenMember != null) {
              val isChosenActive = chosenMember.status.equals("Active", ignoreCase = true)
              if (chosenMember.passbookPhotoUri != null) {
                Text("Current Passbook Page on file:", color = TextGray, fontSize = 11.sp)
                Image(
                  painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, chosenMember.passbookPhotoUri)),
                  contentDescription = "Current Passbook",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, PrimaryGreenLight, RoundedCornerShape(8.dp))
                )
              } else {
                Card(colors = CardDefaults.cardColors(containerColor = DarkBackground), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                  Text("No real passbook attached yet for this member.", color = TextGray, fontSize = 11.sp, modifier = Modifier.padding(10.dp))
                }
              }

              if (!isChosenActive) {
                Text(
                  text = "Account is ${chosenMember.status.uppercase()}. Passbook uploads are disabled.",
                  color = RedDebit,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold
                )
              }

              Button(
                onClick = {
                  imagePickerTarget = "daybook_passbook"
                  showSourceDialog = true
                },
                enabled = isChosenActive,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(44.dp)
              ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = if (chosenMember.passbookPhotoUri != null) "Choose New Photo from Gallery" else "Pick Real Passbook from Gallery",
                  fontWeight = FontWeight.Bold,
                  fontSize = 12.sp
                )
              }
            }
          }
        },
        confirmButton = {},
        dismissButton = {
          TextButton(onClick = { showPassbookUploadDialog = false }) { Text("Close", color = TextGray) }
        }
      )
    }

    entryToEdit?.let { entry ->
      AdminEditDayBookEntryDialog(
        entry = entry,
        onDismiss = { entryToEdit = null },
        onSave = { updated ->
          viewModel.updateDayBookEntry(updated) {
            entryToEdit = null
          }
        }
      )
    }
  }
}

// -------------------------------------------------------------
// ADMIN MEMBERS SCREEN (with Member Deletion & Passbook Upload)
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminMembersScreen(viewModel: CoopViewModel) {
  val context = LocalContext.current
  BackHandler { viewModel.navigateTo(Screen.AdminDashboard) }
  val members by viewModel.allMembers.collectAsStateWithLifecycle()
  var showAddDialog by remember { mutableStateOf(false) }
  var memberToDelete by remember { mutableStateOf<MemberEntity?>(null) }

  var newName by remember { mutableStateOf("") }
  var newMobile by remember { mutableStateOf("") }
  var newAddress by remember { mutableStateOf("") }
  var newOccupation by remember { mutableStateOf("") }
  var newDeposit by remember { mutableStateOf("") }
  var newShareAmount by remember { mutableStateOf("") }
  var newPassword by remember { mutableStateOf("") }
  var newCitizenshipNo by remember { mutableStateOf("") }
  var newGuardianName by remember { mutableStateOf("") }
  var newGroupNumber by remember { mutableStateOf("") }
  var newAccountNumber by remember { mutableStateOf("") }
  var newSfaclId by remember { mutableStateOf("SFACL-DIG-2083-001") }
  var newAccountOpenDate by remember { mutableStateOf("") }
  var memberPhotoUri by remember { mutableStateOf<String?>(null) }
  var citizenshipFrontUri by remember { mutableStateOf<String?>(null) }
  var citizenshipBackUri by remember { mutableStateOf<String?>(null) }

  var memberForDeposit by remember { mutableStateOf<MemberEntity?>(null) }
  var memberForWithdraw by remember { mutableStateOf<MemberEntity?>(null) }
  var memberToEdit by remember { mutableStateOf<MemberEntity?>(null) }
  var memberToToggleStatus by remember { mutableStateOf<MemberEntity?>(null) }
  var currentReceiptToShow by remember { mutableStateOf<ReceiptPrintModel?>(null) }

  var imagePickerTarget by remember { mutableStateOf<String?>(null) } // "newPhoto", "newFront", "newBack", "passbook", "detailFront", "detailBack"
  var showSourceDialog by remember { mutableStateOf(false) }
  var memberToUploadPassbook by remember { mutableStateOf<MemberEntity?>(null) }
  var memberForDetailFrontCit by remember { mutableStateOf<MemberEntity?>(null) }
  var memberForDetailBackCit by remember { mutableStateOf<MemberEntity?>(null) }

  if (showSourceDialog) {
    com.example.ui.components.ImageSourceOptionDialog(
      onDismiss = { showSourceDialog = false },
      onImageSelected = { uri ->
        val target = imagePickerTarget
        when (target) {
          "newPhoto" -> memberPhotoUri = uri.toString()
          "newFront" -> citizenshipFrontUri = uri.toString()
          "newBack" -> citizenshipBackUri = uri.toString()
          "passbook" -> {
            memberToUploadPassbook?.let { m ->
              viewModel.updateMemberPassbookPhoto(m.id, uri.toString())
            }
            memberToUploadPassbook = null
          }
          "detailFront" -> {
            memberForDetailFrontCit?.let { m ->
              viewModel.updateMemberPhotos(memberId = m.id, frontUri = uri.toString())
            }
            memberForDetailFrontCit = null
          }
          "detailBack" -> {
            memberForDetailBackCit?.let { m ->
              viewModel.updateMemberPhotos(memberId = m.id, backUri = uri.toString())
            }
            memberForDetailBackCit = null
          }
        }
        showSourceDialog = false
      }
    )
  }

  var viewingFullPhotoUri by remember { mutableStateOf<String?>(null) }
  var viewingFullPhotoTitle by remember { mutableStateOf("Photo") }

  var selectedMemberForPassword by remember { mutableStateOf<MemberEntity?>(null) }
  var updatedPasswordText by remember { mutableStateOf("") }
  var passwordResetSuccess by remember { mutableStateOf(false) }
  var selectedMemberDetail by remember { mutableStateOf<MemberEntity?>(null) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Member Directory", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text("${members.size} Registered Members", color = PrimaryGreenLight, fontSize = 11.sp)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateTo(Screen.AdminDashboard) }) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextWhite)
          }
        },
        actions = {
          Button(
            onClick = {
              newSfaclId = "SFACL-DIG-2083-%03d".format(members.size + 1)
              newName = ""
              newMobile = ""
              newAddress = ""
              newOccupation = ""
              newDeposit = ""
              newShareAmount = ""
              newPassword = ""
              newCitizenshipNo = ""
              newGuardianName = ""
              newGroupNumber = ""
              newAccountNumber = ""
              newAccountOpenDate = ""
              memberPhotoUri = null
              citizenshipFrontUri = null
              citizenshipBackUri = null
              showAddDialog = true
            },
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
          ) {
            Icon(Icons.Default.PersonAdd, contentDescription = null, tint = TextWhite, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add Member", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      )
    },
    containerColor = DarkBackground
  ) { padding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      if (passwordResetSuccess) {
        item {
          Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF132B13))) {
            Text("Member password updated successfully!", color = GreenCredit, fontWeight = FontWeight.Bold, modifier = Modifier.padding(10.dp), fontSize = 12.sp)
          }
        }
      }

      if (members.isEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp)
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Surface(shape = CircleShape, color = Color(0xFF132B13), modifier = Modifier.size(52.dp)) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(Icons.Default.Group, contentDescription = null, tint = PrimaryGreenLight, modifier = Modifier.size(28.dp))
                }
              }
              Text("No Members in Database", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
              Text("Database is ready for official production use. Tap 'Add Member' above to register the first official member.", color = TextGray, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
              Button(
                onClick = {
                  newSfaclId = "SFACL-DIG-2083-001"
                  newName = ""
                  newMobile = ""
                  newAddress = ""
                  newOccupation = ""
                  newDeposit = ""
                  newShareAmount = ""
                  newPassword = ""
                  newCitizenshipNo = ""
                  newGuardianName = ""
                  newGroupNumber = ""
                  newAccountNumber = ""
                  newAccountOpenDate = ""
                  memberPhotoUri = null
                  citizenshipFrontUri = null
                  citizenshipBackUri = null
                  showAddDialog = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
                shape = RoundedCornerShape(10.dp)
              ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Register First Member", fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }

      items(members) { m ->
        val isMemberActive = m.status.equals("Active", ignoreCase = true)
        Card(
          onClick = { selectedMemberDetail = m },
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = DarkSurface),
          shape = RoundedCornerShape(12.dp)
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (m.photoUri != null) {
                  Image(
                    painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, m.photoUri)),
                    contentDescription = m.fullName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(38.dp).clip(CircleShape).border(1.dp, PrimaryGreenLight, CircleShape)
                  )
                } else {
                  Surface(shape = CircleShape, color = PrimaryGreen, modifier = Modifier.size(38.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                      Text(text = m.fullName.take(2).uppercase(), color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                  }
                }

                Column {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = m.fullName, color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (!isMemberActive) {
                      Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (m.status.equals("Blocked", ignoreCase = true)) Color(0xFF331616) else Color(0xFF332014)
                      ) {
                        Text(
                          text = if (m.status.equals("Blocked", ignoreCase = true)) "BLOCKED" else "INACTIVE",
                          color = if (m.status.equals("Blocked", ignoreCase = true)) RedDebit else Color(0xFFFF9800),
                          fontSize = 8.5.sp,
                          fontWeight = FontWeight.Bold,
                          modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                      }
                    }
                  }
                  Text(text = "${m.membershipNumber} • ${m.mobile}", color = TextGray, fontSize = 11.sp)
                }
              }

              Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                  onClick = { memberToToggleStatus = m },
                  modifier = Modifier.size(30.dp)
                ) {
                  Icon(
                    imageVector = if (m.status == "Blocked") Icons.Default.Block else if (m.status == "Inactive") Icons.Default.PauseCircleOutline else Icons.Default.Lock,
                    contentDescription = "Block / Inactive Account",
                    tint = if (m.status == "Blocked") RedDebit else if (m.status == "Inactive") Color(0xFFFF9800) else Color(0xFFFFB74D),
                    modifier = Modifier.size(18.dp)
                  )
                }

                FilledTonalButton(
                  onClick = {
                    memberToUploadPassbook = m
                    imagePickerTarget = "passbook"
                    showSourceDialog = true
                  },
                  enabled = isMemberActive,
                  shape = RoundedCornerShape(6.dp),
                  contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                  modifier = Modifier.height(30.dp)
                ) {
                  Icon(Icons.Default.Book, contentDescription = null, modifier = Modifier.size(12.dp))
                  Spacer(modifier = Modifier.width(2.dp))
                  Text("Passbook", fontSize = 10.sp)
                }

                OutlinedButton(
                  onClick = {
                    selectedMemberForPassword = m
                    updatedPasswordText = ""
                  },
                  shape = RoundedCornerShape(6.dp),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryGreenLight),
                  contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                  modifier = Modifier.height(30.dp)
                ) {
                  Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(12.dp))
                  Spacer(modifier = Modifier.width(2.dp))
                  Text("PIN", fontSize = 10.sp)
                }

                IconButton(
                  onClick = { memberToDelete = m },
                  modifier = Modifier.size(30.dp)
                ) {
                  Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Member", tint = RedDebit, modifier = Modifier.size(18.dp))
                }
              }
            }
            if (!isMemberActive) {
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Account ${m.status.uppercase()} — Deposits, withdrawals, passbook uploads & loans blocked",
                color = RedDebit,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
              )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Divider(color = DarkSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(text = "ID: ${m.sfaclDigitalId}", color = PrimaryGreenLight, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
              Text(text = "Share: रू %,.0f | Sav: रू %,.0f".format(m.shareBalance, m.totalSavings), color = TextWhite, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Button(
                onClick = { memberForDeposit = m },
                enabled = isMemberActive,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.weight(1f).height(32.dp)
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(2.dp))
                Text("+ जम्मा", fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }

              Button(
                onClick = { memberForWithdraw = m },
                enabled = isMemberActive,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE65100)),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.weight(1f).height(32.dp)
              ) {
                Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(2.dp))
                Text("- भुक्तानी", fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }

              OutlinedButton(
                onClick = { memberToEdit = m },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFFD54F)),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.weight(1f).height(32.dp)
              ) {
                Icon(Icons.Default.Edit, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(12.dp))
                Spacer(modifier = Modifier.width(2.dp))
                Text("सच्याउने", color = Color(0xFFFFD54F), fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }

      item {
        Spacer(modifier = Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
          Text(text = "Created by NepaSoft Tech", color = TextGray, fontSize = 11.sp)
        }
      }
    }

    // Delete Member Confirmation Dialog with Username & Password Verification
    memberToDelete?.let { member ->
      DeleteMemberAuthConfirmationDialog(
        member = member,
        onDismiss = { memberToDelete = null },
        onConfirmDelete = { uInput, pInput, onError ->
          viewModel.deleteMemberWithAuth(member.id, uInput, pInput) { success, msg ->
            if (success) {
              memberToDelete = null
            } else {
              onError(msg)
            }
          }
        }
      )
    }

    // Toggle Member Status (Block / Inactive / Active) with Credentials Verification
    memberToToggleStatus?.let { member ->
      ToggleMemberStatusAuthConfirmationDialog(
        member = member,
        onDismiss = { memberToToggleStatus = null },
        onConfirmStatusChange = { newStatus, uInput, pInput, onError ->
          viewModel.toggleMemberStatusWithAuth(member.id, newStatus, uInput, pInput) { success, msg ->
            if (success) {
              memberToToggleStatus = null
            } else {
              onError(msg)
            }
          }
        }
      )
    }

    val isBusy by viewModel.isOperationInProgress.collectAsStateWithLifecycle()

    if (showAddDialog) {
      AlertDialog(
        onDismissRequest = { if (!isBusy) showAddDialog = false },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.95f),
        containerColor = DarkSurface,
        title = {
          Column {
            Text("Sana Kishan Digital App", color = PrimaryGreenLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("सदस्य विवरण दर्ता (Register New Member)", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("शेयर / बचत / ऋण • पास-बुक", color = TextGray, fontSize = 11.sp)
          }
        },
        text = {
          val formController = rememberFormActionController()
          DialogNotificationPopupHost(viewModel.notificationController)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .imePadding()
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text("MEMBER PROFILE PICTURE (फोटो)", color = PrimaryGreenLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              if (memberPhotoUri != null) {
                Image(
                  painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, memberPhotoUri)),
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.size(50.dp).clip(CircleShape).border(1.5.dp, PrimaryGreenLight, CircleShape)
                )
              } else {
                Surface(shape = CircleShape, color = DarkBackground, modifier = Modifier.size(50.dp).border(1.dp, DarkSurfaceVariant, CircleShape)) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = TextGray, modifier = Modifier.size(24.dp))
                  }
                }
              }
              Button(
                onClick = {
                  imagePickerTarget = "newPhoto"
                  showSourceDialog = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
              ) {
                Text(if (memberPhotoUri == null) "Select Photo (क्यामेरा/ग्यालरी)" else "Change Photo", fontSize = 11.sp)
              }
            }

            OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Name -> (सदस्यको पूरा नाम)", color = TextGray) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), singleLine = true)
            OutlinedTextField(value = newAddress, onValueChange = { newAddress = it }, label = { Text("Address -> (ठेगाना, जस्तै: फेटा-०१)", color = TextGray) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), singleLine = true)
            OutlinedTextField(value = newSfaclId, onValueChange = { newSfaclId = it }, label = { Text("SFACL Digital Id -> (डिजिटल आइडी)", color = TextGray) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), singleLine = true)
            OutlinedTextField(value = newCitizenshipNo, onValueChange = { newCitizenshipNo = it }, label = { Text("Citizenship NO -> (नागरिकता नं.)", color = TextGray) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), singleLine = true)
            OutlinedTextField(value = newMobile, onValueChange = { newMobile = it }, label = { Text("Contact No -> (मोबाइल नं. / लगइन ID)", color = TextGray) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next))
            OutlinedTextField(value = newGuardianName, onValueChange = { newGuardianName = it }, label = { Text("Guardian Name -> (संरक्षकको नाम)", color = TextGray) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), singleLine = true)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = newGroupNumber,
                onValueChange = { newGroupNumber = it },
                label = { Text("समूह नं ->", color = TextGray) },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                singleLine = true
              )
              OutlinedTextField(
                value = newAccountNumber,
                onValueChange = { newAccountNumber = it },
                label = { Text("खाता नं ->", color = TextGray) },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                singleLine = true
              )
            }

            OutlinedTextField(
              value = newAccountOpenDate,
              onValueChange = { newAccountOpenDate = it },
              label = { Text("खाता सञ्चालन मिति ->", color = TextGray) },
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth(),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
              singleLine = true
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = newShareAmount,
                onValueChange = { newShareAmount = it },
                label = { Text("शेयर पुँजी (रू)", color = TextGray) },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
              )
              OutlinedTextField(
                value = newDeposit,
                onValueChange = { newDeposit = it },
                label = { Text("बचत खाता (रू)", color = TextGray) },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
              )
            }

            OutlinedTextField(
              value = newPassword,
              onValueChange = { newPassword = it },
              label = { Text("Login Password / PIN", color = TextGray) },
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth(),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
              keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() }),
              singleLine = true
            )

            Text("नागरिकता फोटो (CITIZENSHIP PHOTOS)", color = PrimaryGreenLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Card(colors = CardDefaults.cardColors(containerColor = DarkBackground), shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text("Front of citizenship", color = TextWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                  if (citizenshipFrontUri != null) {
                    Image(
                      painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, citizenshipFrontUri)),
                      contentDescription = null,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(4.dp))
                    )
                  }
                  Button(
                    onClick = {
                      imagePickerTarget = "newFront"
                      showSourceDialog = true
                    },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant)
                  ) {
                    Text(if (citizenshipFrontUri != null) "Change" else "Upload", fontSize = 10.sp)
                  }
                }
              }

              Card(colors = CardDefaults.cardColors(containerColor = DarkBackground), shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text("Back of citizenship", color = TextWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                  if (citizenshipBackUri != null) {
                    Image(
                      painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, citizenshipBackUri)),
                      contentDescription = null,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(4.dp))
                    )
                  }
                  Button(
                    onClick = {
                      imagePickerTarget = "newBack"
                      showSourceDialog = true
                    },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant)
                  ) {
                    Text(if (citizenshipBackUri != null) "Change" else "Upload", fontSize = 10.sp)
                  }
                }
              }
            }
          }
        },
        confirmButton = {
          val formController = rememberFormActionController()
          Button(
            onClick = {
              formController.dismissKeyboardAndClearFocus()
              if (newName.isBlank() || newMobile.isBlank()) {
                viewModel.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
                return@Button
              }
              val dep = newDeposit.toDoubleOrNull() ?: 0.0
              val shr = newShareAmount.toDoubleOrNull() ?: 0.0
              viewModel.registerMember(
                name = newName.trim(),
                mobile = newMobile.trim(),
                address = newAddress.trim(),
                occ = newOccupation.trim(),
                initialDeposit = dep,
                password = newPassword.trim(),
                citizenshipNo = newCitizenshipNo.trim(),
                photoUri = memberPhotoUri,
                citizenshipFrontUri = citizenshipFrontUri,
                citizenshipBackUri = citizenshipBackUri,
                guardianName = newGuardianName.trim(),
                groupNumber = newGroupNumber.trim(),
                accountNumber = newAccountNumber.trim(),
                sfaclDigitalId = newSfaclId.trim(),
                accountOpenDate = newAccountOpenDate.trim(),
                initialShare = shr
              ) {
                showAddDialog = false
                newName = ""
                newMobile = ""
                newAddress = ""
                newOccupation = ""
                newDeposit = ""
                newShareAmount = ""
                newPassword = ""
                newCitizenshipNo = ""
                newGuardianName = ""
                newGroupNumber = ""
                newAccountNumber = ""
                newAccountOpenDate = ""
                memberPhotoUri = null
                citizenshipFrontUri = null
                citizenshipBackUri = null
              }
            },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight)
          ) {
            Text("Complete Registration")
          }
        },
        dismissButton = {
          TextButton(onClick = { showAddDialog = false }, enabled = !isBusy) { Text("Cancel", color = TextGray) }
        }
      )
    }

    selectedMemberForPassword?.let { member ->
      AlertDialog(
        onDismissRequest = { if (!isBusy) selectedMemberForPassword = null },
        containerColor = DarkSurface,
        title = {
          Column {
            Text("Change Member Password / PIN", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("Member: ${member.fullName} (${member.membershipNumber})", color = PrimaryGreenLight, fontSize = 11.sp)
          }
        },
        text = {
          val formController = rememberFormActionController()
          DialogNotificationPopupHost(viewModel.notificationController)
          OutlinedTextField(
            value = updatedPasswordText,
            onValueChange = { updatedPasswordText = it },
            placeholder = { Text("e.g. 981234 or newpass", color = TextGray) },
            label = { Text("New Password / PIN", color = TextGray) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() }),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
          )
        },
        confirmButton = {
          val formController = rememberFormActionController()
          Button(
            onClick = {
              formController.dismissKeyboardAndClearFocus()
              if (updatedPasswordText.isBlank()) {
                viewModel.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
                return@Button
              }
              viewModel.changeMemberPassword(member.id, updatedPasswordText.trim()) {
                passwordResetSuccess = true
                selectedMemberForPassword = null
              }
            },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight)
          ) {
            Text("Save Password")
          }
        },
        dismissButton = {
          TextButton(onClick = { selectedMemberForPassword = null }, enabled = !isBusy) { Text("Cancel", color = TextGray) }
        }
      )
    }

    selectedMemberDetail?.let { member ->
      // Look up updated member state from latest list
      val currentMem = members.find { it.id == member.id } ?: member

      AlertDialog(
        onDismissRequest = { selectedMemberDetail = null },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.95f),
        containerColor = DarkSurface,
        title = {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column {
              Text("Sana Kishan Digital App", color = PrimaryGreenLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
              Text("पास-बुक • Member's Detail's", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            IconButton(
              onClick = {
                val mToDelete = currentMem
                selectedMemberDetail = null
                memberToDelete = mToDelete
              },
              modifier = Modifier.size(34.dp)
            ) {
              Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Member", tint = RedDebit, modifier = Modifier.size(22.dp))
            }
          }
        },
        text = {
          val isCurrentMemActive = currentMem.status.equals("Active", ignoreCase = true)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            if (!isCurrentMemActive) {
              Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF3D1616)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                Text(
                  text = "Account Status: ${currentMem.status.uppercase()} — Deposits, withdrawals, passbook updates & loans are disabled.",
                  color = Color(0xFFFFB4A9),
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(10.dp)
                )
              }
            }

            // Three Pillars Banner: शेयर / बचत / ऋण
            Card(
              colors = CardDefaults.cardColors(containerColor = DarkBackground),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth().border(1.dp, PrimaryGreenLight.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            ) {
              Row(
                modifier = Modifier.padding(10.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Text("शेयर (Share)", color = Color(0xFFFFD54F), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                  Text("रू %,.0f".format(currentMem.shareBalance), color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Text("/", color = TextGray, fontSize = 14.sp)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Text("बचत (Savings)", color = GreenCredit, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                  Text("रू %,.0f".format(currentMem.totalSavings), color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Text("/", color = TextGray, fontSize = 14.sp)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Text("ऋण (Loan)", color = RedDebit, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                  Text("रू %,.0f".format(currentMem.activeLoan), color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
              }
            }

            // Cash Deposit, Cash Withdrawal & Full Edit Actions
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Button(
                onClick = {
                  val mem = currentMem
                  selectedMemberDetail = null
                  memberForDeposit = mem
                },
                enabled = isCurrentMemActive,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f).height(38.dp)
              ) {
                Icon(Icons.Default.AddCard, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("+ Deposit (जम्मा)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }

              Button(
                onClick = {
                  val mem = currentMem
                  selectedMemberDetail = null
                  memberForWithdraw = mem
                },
                enabled = isCurrentMemActive,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE65100)),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f).height(38.dp)
              ) {
                Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("- Withdraw (भुक्तानी)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
            }

            Button(
              onClick = {
                val mem = currentMem
                selectedMemberDetail = null
                memberToEdit = mem
              },
              colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
              shape = RoundedCornerShape(8.dp),
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
              modifier = Modifier.fillMaxWidth().height(38.dp)
            ) {
              Icon(Icons.Default.Edit, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Edit All Member Details (सम्पूर्ण विवरण संशोधन)", color = Color(0xFFFFD54F), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }

            // Dual Column Details (Matching Handwritten Spec)
            Card(
              colors = CardDefaults.cardColors(containerColor = DarkBackground),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth().border(1.dp, DarkSurfaceVariant, RoundedCornerShape(10.dp))
            ) {
              Row(
                modifier = Modifier.padding(12.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                // Left Column
                Column(modifier = Modifier.weight(1.3f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row {
                    Text("Name -> ", color = TextGray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(currentMem.fullName, color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                  }
                  Row {
                    Text("Address -> ", color = TextGray, fontSize = 11.sp)
                    Text(currentMem.address, color = TextWhite, fontSize = 11.sp)
                  }
                  Row {
                    Text("SFACL Digital Id -> ", color = TextGray, fontSize = 10.5.sp)
                    Text(currentMem.sfaclDigitalId, color = PrimaryGreenLight, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                  }
                  Row {
                    Text("Citizenship NO -> ", color = TextGray, fontSize = 10.5.sp)
                    Text(currentMem.citizenshipNo, color = TextWhite, fontSize = 10.5.sp)
                  }
                  Row {
                    Text("Contact No -> ", color = TextGray, fontSize = 11.sp)
                    Text(currentMem.mobile, color = TextWhite, fontSize = 11.sp)
                  }
                  Row {
                    Text("Guardian Name -> ", color = TextGray, fontSize = 11.sp)
                    Text(currentMem.guardianName, color = TextWhite, fontSize = 11.sp)
                  }
                }

                // Right Column
                Column(
                  modifier = Modifier.weight(1f),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  // Picture
                  Box(
                    modifier = Modifier
                      .size(64.dp)
                      .clip(CircleShape)
                      .border(1.5.dp, PrimaryGreenLight, CircleShape)
                      .background(DarkSurface)
                      .clickable {
                        currentMem.photoUri?.let {
                          viewingFullPhotoUri = it
                          viewingFullPhotoTitle = "Member Profile Picture"
                        }
                      },
                    contentAlignment = Alignment.Center
                  ) {
                    if (currentMem.photoUri != null) {
                      Image(
                        painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, currentMem.photoUri)),
                        contentDescription = "Picture",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                      )
                    } else {
                      Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = TextGray, modifier = Modifier.size(24.dp))
                        Text("Picture", color = TextGray, fontSize = 9.sp)
                      }
                    }
                  }

                  Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("समूह नं -> ${currentMem.groupNumber}", color = TextWhite, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    Text("खाता नं -> ${currentMem.accountNumber}", color = PrimaryGreenLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("खाता सञ्चालन मिति -> ${currentMem.accountOpenDate}", color = TextGray, fontSize = 9.5.sp)
                  }
                }
              }
            }

            // Bottom Boxes: Front of citizenship & Back of citizenship
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              // Front box
              Card(
                colors = CardDefaults.cardColors(containerColor = DarkBackground),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f).border(1.dp, if (currentMem.citizenshipFrontUri != null) PrimaryGreenLight else DarkSurfaceVariant, RoundedCornerShape(8.dp))
              ) {
                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text("Front of citizenship", color = TextWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                  if (currentMem.citizenshipFrontUri != null) {
                    Box(
                      modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .clickable {
                          viewingFullPhotoUri = currentMem.citizenshipFrontUri
                          viewingFullPhotoTitle = "Front of Citizenship"
                        }
                    ) {
                      Image(
                        painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, currentMem.citizenshipFrontUri)),
                        contentDescription = "Front of citizenship",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                      )
                    }
                  } else {
                    Surface(color = DarkSurface, shape = RoundedCornerShape(4.dp), modifier = Modifier.fillMaxWidth().height(55.dp)) {
                      Box(contentAlignment = Alignment.Center) {
                        Text("No Photo", color = TextGray, fontSize = 9.sp)
                      }
                    }
                  }
                  Button(
                    onClick = {
                      memberForDetailFrontCit = currentMem
                      imagePickerTarget = "detailFront"
                      showSourceDialog = true
                    },
                    enabled = isCurrentMemActive,
                    colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier.height(26.dp)
                  ) {
                    Text(if (currentMem.citizenshipFrontUri != null) "Change" else "Upload", fontSize = 9.5.sp)
                  }
                }
              }

              // Back box
              Card(
                colors = CardDefaults.cardColors(containerColor = DarkBackground),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f).border(1.dp, if (currentMem.citizenshipBackUri != null) PrimaryGreenLight else DarkSurfaceVariant, RoundedCornerShape(8.dp))
              ) {
                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text("Back of citizenship", color = TextWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                  if (currentMem.citizenshipBackUri != null) {
                    Box(
                      modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .clickable {
                          viewingFullPhotoUri = currentMem.citizenshipBackUri
                          viewingFullPhotoTitle = "Back of Citizenship"
                        }
                    ) {
                      Image(
                        painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, currentMem.citizenshipBackUri)),
                        contentDescription = "Back of citizenship",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                      )
                    }
                  } else {
                    Surface(color = DarkSurface, shape = RoundedCornerShape(4.dp), modifier = Modifier.fillMaxWidth().height(55.dp)) {
                      Box(contentAlignment = Alignment.Center) {
                        Text("No Photo", color = TextGray, fontSize = 9.sp)
                      }
                    }
                  }
                  Button(
                    onClick = {
                      memberForDetailBackCit = currentMem
                      imagePickerTarget = "detailBack"
                      showSourceDialog = true
                    },
                    enabled = isCurrentMemActive,
                    colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier.height(26.dp)
                  ) {
                    Text(if (currentMem.citizenshipBackUri != null) "Change" else "Upload", fontSize = 9.5.sp)
                  }
                }
              }
            }

            // Real Passbook Section
            Card(
              colors = CardDefaults.cardColors(containerColor = DarkBackground),
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text("Real Passbook (ग्यालरीबाट पासबुक):", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                  if (currentMem.passbookPhotoUri != null) {
                    Text("Attached ✓", color = GreenCredit, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                  }
                }

                if (currentMem.passbookPhotoUri != null) {
                  Image(
                    painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, currentMem.passbookPhotoUri)),
                    contentDescription = "Passbook",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(6.dp)).clickable {
                      viewingFullPhotoUri = currentMem.passbookPhotoUri
                      viewingFullPhotoTitle = "Real Passbook Page"
                    }
                  )
                }

                Button(
                  onClick = {
                    memberToUploadPassbook = currentMem
                    imagePickerTarget = "passbook"
                    showSourceDialog = true
                  },
                  enabled = isCurrentMemActive,
                  colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
                  modifier = Modifier.fillMaxWidth().height(36.dp),
                  shape = RoundedCornerShape(6.dp)
                ) {
                  Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(14.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(if (currentMem.passbookPhotoUri != null) "Change Passbook Photo" else "Upload Real Passbook (क्यामेरा/ग्यालरी)", fontSize = 11.sp)
                }
              }
            }

            // Action: Delete Member
            OutlinedButton(
              onClick = {
                val mToDelete = currentMem
                selectedMemberDetail = null
                memberToDelete = mToDelete
              },
              colors = ButtonDefaults.outlinedButtonColors(contentColor = RedDebit),
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth().height(38.dp)
            ) {
              Icon(Icons.Default.Delete, contentDescription = null, tint = RedDebit, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Delete Member Account", color = RedDebit, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
          }
        },
        confirmButton = {
          Button(onClick = { selectedMemberDetail = null }, colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant)) {
            Text("Close")
          }
        }
      )
    }

    // Modal to zoom and view full photo
    viewingFullPhotoUri?.let { uri ->
      AlertDialog(
        onDismissRequest = { viewingFullPhotoUri = null },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.96f),
        containerColor = DarkSurface,
        title = {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(viewingFullPhotoTitle, color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            IconButton(onClick = { viewingFullPhotoUri = null }) {
              Icon(Icons.Default.Close, contentDescription = "Close", tint = TextWhite)
            }
          }
        },
        text = {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 420.dp)
              .clip(RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
          ) {
            Image(
              painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, uri)),
              contentDescription = viewingFullPhotoTitle,
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxWidth()
            )
            val fullPhotoContext = LocalContext.current
            Surface(
              onClick = {
                ImageSaveUtil.downloadAndSaveImage(fullPhotoContext, uri, viewingFullPhotoTitle)
              },
              modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp),
              color = PrimaryGreenLight.copy(alpha = 0.95f),
              shape = RoundedCornerShape(16.dp)
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = Icons.Default.FileDownload,
                  contentDescription = "Save to Gallery",
                  tint = Color.White,
                  modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "डाउनलोड",
                  color = Color.White,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold
                )
              }
            }
          }
        },
        confirmButton = {
          Button(
            onClick = { viewingFullPhotoUri = null },
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight)
          ) {
            Text("Close View")
          }
        }
      )
    }

    // Deposit Cash Dialog for specific member
    memberForDeposit?.let { m ->
      AdminDepositCashDialog(
        members = members,
        initialMemberId = m.id,
        onDismiss = { memberForDeposit = null },
        onConfirmDeposit = { memberId, amt, cat, part, onDone ->
          viewModel.recordCashDeposit(
            memberId = memberId,
            amount = amt,
            category = cat,
            particulars = part,
            onError = { onDone(false) }
          ) { receipt ->
            onDone(true)
            memberForDeposit = null
            currentReceiptToShow = receipt
          }
        }
      )
    }

    // Withdraw Cash Dialog for specific member
    memberForWithdraw?.let { m ->
      AdminWithdrawCashDialog(
        members = members,
        initialMemberId = m.id,
        onDismiss = { memberForWithdraw = null },
        onConfirmWithdraw = { memberId, amt, cat, part, onDone ->
          viewModel.recordCashWithdrawal(
            memberId = memberId,
            amount = amt,
            category = cat,
            particulars = part,
            onError = { onDone(false) }
          ) { receipt ->
            onDone(true)
            memberForWithdraw = null
            currentReceiptToShow = receipt
          }
        }
      )
    }

    // Comprehensive Member Edit Dialog
    memberToEdit?.let { m ->
      AdminEditMemberDialog(
        member = m,
        onDismiss = { memberToEdit = null },
        onSave = { updated, newPass, onDone ->
          viewModel.updateMemberDetails(
            member = updated,
            newPassword = newPass,
            onError = { onDone(false) }
          ) {
            onDone(true)
            memberToEdit = null
          }
        }
      )
    }

    // Immediate Official Receipt Dialog
    currentReceiptToShow?.let { receipt ->
      OfficialReceiptDialog(
        receipt = receipt,
        onDismiss = { currentReceiptToShow = null }
      )
    }
  }
}

// -------------------------------------------------------------
// ADMIN EDIT MEMBER DIALOG (Full Financial, KYC & Attachment Editing)
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminEditMemberDialog(
  member: MemberEntity,
  onDismiss: () -> Unit,
  onSave: (MemberEntity, String?, (Boolean) -> Unit) -> Unit
) {
  var name by remember { mutableStateOf(member.fullName) }
  var mobile by remember { mutableStateOf(member.mobile) }
  var address by remember { mutableStateOf(member.address) }
  var occupation by remember { mutableStateOf(member.occupation) }
  var sfaclId by remember { mutableStateOf(member.sfaclDigitalId) }
  var citizenshipNo by remember { mutableStateOf(member.citizenshipNo) }
  var guardianName by remember { mutableStateOf(member.guardianName) }
  var groupNumber by remember { mutableStateOf(member.groupNumber) }
  var accountNumber by remember { mutableStateOf(member.accountNumber) }
  var accountOpenDate by remember { mutableStateOf(member.accountOpenDate) }
  var shareBalanceStr by remember { mutableStateOf(if (member.shareBalance > 0) "%.0f".format(member.shareBalance) else "0") }
  var savingsBalanceStr by remember { mutableStateOf(if (member.totalSavings > 0) "%.0f".format(member.totalSavings) else "0") }
  var loanBalanceStr by remember { mutableStateOf(if (member.totalLoan > 0) "%.0f".format(member.totalLoan) else "0") }
  var newPassword by remember { mutableStateOf("") }
  var isSubmitting by remember { mutableStateOf(false) }

  var photoUri by remember { mutableStateOf(member.photoUri) }
  var citFrontUri by remember { mutableStateOf(member.citizenshipFrontUri) }
  var citBackUri by remember { mutableStateOf(member.citizenshipBackUri) }
  var passbookUri by remember { mutableStateOf(member.passbookPhotoUri) }

  var imagePickerTarget by remember { mutableStateOf<String?>(null) } // "photo", "front", "back", "passbook"
  var showSourceDialog by remember { mutableStateOf(false) }

  if (showSourceDialog) {
    com.example.ui.components.ImageSourceOptionDialog(
      onDismiss = { showSourceDialog = false },
      onImageSelected = { uri ->
        when (imagePickerTarget) {
          "photo" -> photoUri = uri.toString()
          "front" -> citFrontUri = uri.toString()
          "back" -> citBackUri = uri.toString()
          "passbook" -> passbookUri = uri.toString()
        }
        showSourceDialog = false
      }
    )
  }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier.fillMaxWidth(0.96f),
    containerColor = DarkSurface,
    title = {
      Column {
        Text("Edit Member Details (सदस्य विवरण संशोधन)", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("Account: ${member.membershipNumber} • ID: ${member.sfaclDigitalId}", color = PrimaryGreenLight, fontSize = 11.sp)
      }
    },
    text = {
      val formController = rememberFormActionController()
      DialogNotificationPopupHost(AppNotificationHub.controller)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .imePadding()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Financial Balances Section (Editable)
        Card(
          colors = CardDefaults.cardColors(containerColor = Color(0xFF132B13)),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth().border(1.dp, PrimaryGreenLight.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("FINANCIAL BALANCES (आर्थिक मौज्दात संशोधन)", color = Color(0xFFFFD54F), fontSize = 11.sp, fontWeight = FontWeight.Bold)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = shareBalanceStr,
                onValueChange = { shareBalanceStr = it },
                label = { Text("शेयर पुँजी (रू)", color = TextGray, fontSize = 11.sp) },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
              )
              OutlinedTextField(
                value = savingsBalanceStr,
                onValueChange = { savingsBalanceStr = it },
                label = { Text("बचत मौज्दात (रू)", color = TextGray, fontSize = 11.sp) },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
              )
            }

            OutlinedTextField(
              value = loanBalanceStr,
              onValueChange = { loanBalanceStr = it },
              label = { Text("ऋण रकम (रू - Active Loan)", color = TextGray, fontSize = 11.sp) },
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth(),
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
            )
          }
        }

        // Personal Details
        Text("PERSONAL & KYC DETAILS (व्यक्तिगत विवरण)", color = PrimaryGreenLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)

        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name -> (सदस्यको पूरा नाम)", color = TextGray) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), singleLine = true)
        OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Contact No -> (मोबाइल नं. / लगइन ID)", color = TextGray) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next))
        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address -> (ठेगाना)", color = TextGray) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), singleLine = true)
        OutlinedTextField(value = sfaclId, onValueChange = { sfaclId = it }, label = { Text("SFACL Digital Id -> (डिजिटल आइडी)", color = TextGray) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), singleLine = true)
        OutlinedTextField(value = citizenshipNo, onValueChange = { citizenshipNo = it }, label = { Text("Citizenship NO -> (नागरिकता नं.)", color = TextGray) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), singleLine = true)
        OutlinedTextField(value = guardianName, onValueChange = { guardianName = it }, label = { Text("Guardian Name -> (संरक्षकको नाम)", color = TextGray) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), singleLine = true)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = groupNumber,
            onValueChange = { groupNumber = it },
            label = { Text("समूह नं ->", color = TextGray) },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true
          )
          OutlinedTextField(
            value = accountNumber,
            onValueChange = { accountNumber = it },
            label = { Text("खाता नं ->", color = TextGray) },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true
          )
        }

        OutlinedTextField(
          value = accountOpenDate,
          onValueChange = { accountOpenDate = it },
          label = { Text("खाता सञ्चालन मिति ->", color = TextGray) },
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth(),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          singleLine = true
        )

        OutlinedTextField(
          value = newPassword,
          onValueChange = { newPassword = it },
          label = { Text("Update Login Password / PIN (वैकल्पिक)", color = TextGray) },
          placeholder = { Text("खाली छाडेमा पुरानै PIN रहन्छ", color = TextGray) },
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth(),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() }),
          singleLine = true
        )

        // Photo Uploads & Changes
        Text("ATTACHMENTS & PHOTOS (तस्बिर तथा कागजात)", color = PrimaryGreenLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)

        // Profile Photo
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (photoUri != null) {
              Image(painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, photoUri)), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(42.dp).clip(CircleShape).border(1.dp, PrimaryGreenLight, CircleShape))
            } else {
              Surface(shape = CircleShape, color = DarkBackground, modifier = Modifier.size(42.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Person, contentDescription = null, tint = TextGray, modifier = Modifier.size(20.dp)) }
              }
            }
            Text("Profile Picture", color = TextWhite, fontSize = 12.sp)
          }
          Button(
            onClick = {
              imagePickerTarget = "photo"
              showSourceDialog = true
            },
            colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            modifier = Modifier.height(30.dp)
          ) {
            Text(if (photoUri != null) "Change" else "Upload", fontSize = 11.sp)
          }
        }

        // Citizenship Front / Back
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Card(colors = CardDefaults.cardColors(containerColor = DarkBackground), shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text("Front Citizenship", color = TextWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
              Button(
                onClick = {
                  imagePickerTarget = "front"
                  showSourceDialog = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                modifier = Modifier.height(28.dp)
              ) {
                Text(if (citFrontUri != null) "Change" else "Upload", fontSize = 10.sp)
              }
            }
          }

          Card(colors = CardDefaults.cardColors(containerColor = DarkBackground), shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text("Back Citizenship", color = TextWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
              Button(
                onClick = {
                  imagePickerTarget = "back"
                  showSourceDialog = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                modifier = Modifier.height(28.dp)
              ) {
                Text(if (citBackUri != null) "Change" else "Upload", fontSize = 10.sp)
              }
            }
          }
        }

        // Real Passbook Photo
        Card(colors = CardDefaults.cardColors(containerColor = DarkBackground), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.padding(10.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column {
              Text("Real Passbook Photo", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
              Text(if (passbookUri != null) "Passbook attached ✓" else "Not uploaded", color = if (passbookUri != null) GreenCredit else TextGray, fontSize = 10.sp)
            }
            Button(
              onClick = {
                imagePickerTarget = "passbook"
                showSourceDialog = true
              },
              colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
              modifier = Modifier.height(30.dp)
            ) {
              Text(if (passbookUri != null) "Change Photo" else "Upload Gallery", fontSize = 11.sp)
            }
          }
        }
      }
    },
    confirmButton = {
      val formController = rememberFormActionController()
      Button(
        onClick = {
          formController.dismissKeyboardAndClearFocus()
          if (name.isBlank() || mobile.isBlank()) {
            AppNotificationHub.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
            return@Button
          }
          val shr = shareBalanceStr.toDoubleOrNull() ?: member.shareBalance
          val sav = savingsBalanceStr.toDoubleOrNull() ?: member.totalSavings
          val ln = loanBalanceStr.toDoubleOrNull() ?: member.totalLoan
          val updated = member.copy(
            fullName = name.trim(),
            mobile = mobile.trim(),
            address = address.ifBlank { member.address },
            occupation = occupation.ifBlank { member.occupation },
            sfaclDigitalId = sfaclId.ifBlank { member.sfaclDigitalId },
            citizenshipNo = citizenshipNo.ifBlank { member.citizenshipNo },
            guardianName = guardianName.ifBlank { member.guardianName },
            groupNumber = groupNumber.ifBlank { member.groupNumber },
            accountNumber = accountNumber.ifBlank { member.accountNumber },
            accountOpenDate = accountOpenDate.ifBlank { member.accountOpenDate },
            shareBalance = shr,
            totalSavings = sav,
            totalLoan = ln,
            photoUri = photoUri,
            citizenshipFrontUri = citFrontUri,
            citizenshipBackUri = citBackUri,
            passbookPhotoUri = passbookUri
          )
          isSubmitting = true
          onSave(updated, newPassword.ifBlank { null }) {
            isSubmitting = false
          }
        },
        enabled = !isSubmitting,
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight)
      ) {
        Text("Save All Changes (परिवर्तन सुरक्षित गर्नुहोस्)", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel", color = TextGray) }
    }
  )
}

// -------------------------------------------------------------
// ADMIN EDIT DAY BOOK ENTRY DIALOG
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminEditDayBookEntryDialog(
  entry: DayBookEntity,
  onDismiss: () -> Unit,
  onSave: (DayBookEntity) -> Unit
) {
  var amountStr by remember { mutableStateOf(if (entry.amount > 0) "%.0f".format(entry.amount) else "0") }
  var category by remember { mutableStateOf(entry.category) }
  var particulars by remember { mutableStateOf(entry.particulars) }
  var voucherNo by remember { mutableStateOf(entry.voucherNo) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = DarkSurface,
    title = {
      Column {
        Text("Edit Day Book Entry (दैनिक भौचर संशोधन)", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("Voucher: ${entry.voucherNo} • Member: ${entry.memberName}", color = PrimaryGreenLight, fontSize = 11.sp)
      }
    },
    text = {
      val formController = rememberFormActionController()
      DialogNotificationPopupHost(AppNotificationHub.controller)
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = amountStr,
          onValueChange = { amountStr = it },
          label = { Text("Amount (रकम रू)", color = TextGray) },
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
          singleLine = true
        )
        OutlinedTextField(
          value = category,
          onValueChange = { category = it },
          label = { Text("Category (प्रकार)", color = TextGray) },
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth(),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          singleLine = true
        )
        OutlinedTextField(
          value = particulars,
          onValueChange = { particulars = it },
          label = { Text("Particulars / Remarks (विवरण)", color = TextGray) },
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth(),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() }),
          singleLine = true
        )
      }
    },
    confirmButton = {
      val formController = rememberFormActionController()
      Button(
        onClick = {
          formController.dismissKeyboardAndClearFocus()
          val amt = amountStr.toDoubleOrNull()
          if (amt == null || amt <= 0.0 || category.isBlank()) {
            AppNotificationHub.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
            return@Button
          }
          val updated = entry.copy(amount = amt, category = category.trim(), particulars = particulars.trim(), voucherNo = voucherNo)
          onSave(updated)
        },
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight)
      ) {
        Text("Save Entry", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel", color = TextGray) }
    }
  )
}

// -------------------------------------------------------------
// DELETE MEMBER AUTH CONFIRMATION DIALOG (Requires Username & Password)
// -------------------------------------------------------------
@Composable
fun DeleteMemberAuthConfirmationDialog(
  member: MemberEntity,
  onDismiss: () -> Unit,
  onConfirmDelete: (usernameInput: String, passwordInput: String, onError: (String) -> Unit) -> Unit
) {
  var usernameInput by remember { mutableStateOf("") }
  var passwordInput by remember { mutableStateOf("") }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var isSubmitting by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier.fillMaxWidth(0.92f),
    containerColor = DarkSurface,
    icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = RedDebit, modifier = Modifier.size(34.dp)) },
    title = {
      Column {
        Text("Delete Member Account (खाता हटाउनुहोस्)", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("Member: ${member.fullName} (${member.membershipNumber})", color = PrimaryGreenLight, fontSize = 11.sp)
      }
    },
    text = {
      val formController = rememberFormActionController()
      DialogNotificationPopupHost(AppNotificationHub.controller)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .imePadding()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text(
          text = "To confirm deletion from local database & Firebase, enter the member Username (Mobile/ID) and Password/PIN:",
          color = TextGray,
          fontSize = 11.5.sp
        )

        OutlinedTextField(
          value = usernameInput,
          onValueChange = {
            usernameInput = it
            errorMessage = null
          },
          label = { Text("Member Username / Mobile", color = TextGray) },
          placeholder = { Text("e.g. ${member.mobile}", color = TextGray) },
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          singleLine = true,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth()
        )

        var passwordVisible by remember { mutableStateOf(false) }

        OutlinedTextField(
          value = passwordInput,
          onValueChange = {
            passwordInput = it
            errorMessage = null
          },
          label = { Text("Member Password / PIN", color = TextGray) },
          placeholder = { Text("Enter account PIN or Password", color = TextGray) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() }),
          visualTransformation = if (passwordVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { passwordVisible = !passwordVisible }) {
              Icon(
                imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                tint = PrimaryGreenLight
              )
            }
          },
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth()
        )

        errorMessage?.let { err ->
          Text(text = err, color = RedDebit, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
      }
    },
    confirmButton = {
      val formController = rememberFormActionController()
      Button(
        onClick = {
          formController.dismissKeyboardAndClearFocus()
          if (usernameInput.isBlank() || passwordInput.isBlank()) {
            errorMessage = NotificationMessages.VALIDATION_ERROR
            AppNotificationHub.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
            return@Button
          }
          isSubmitting = true
          onConfirmDelete(usernameInput.trim(), passwordInput.trim()) { err ->
            isSubmitting = false
            errorMessage = err
          }
        },
        enabled = !isSubmitting,
        colors = ButtonDefaults.buttonColors(containerColor = RedDebit)
      ) {
        Text("Verify & Delete Account", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel", color = TextGray) }
    }
  )
}

// -------------------------------------------------------------
// BLOCK / INACTIVE MEMBER AUTH CONFIRMATION DIALOG
// -------------------------------------------------------------
@Composable
fun ToggleMemberStatusAuthConfirmationDialog(
  member: MemberEntity,
  onDismiss: () -> Unit,
  onConfirmStatusChange: (newStatus: String, usernameInput: String, passwordInput: String, onError: (String) -> Unit) -> Unit
) {
  val currentStatus = remember(member.id, member.status) {
    when {
      member.status.equals("Blocked", ignoreCase = true) -> "Blocked"
      member.status.equals("Inactive", ignoreCase = true) -> "Inactive"
      else -> "Active"
    }
  }
  var selectedStatus by remember(member.id, currentStatus) { mutableStateOf(currentStatus) }
  var usernameInput by remember { mutableStateOf("") }
  var passwordInput by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var isSubmitting by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier.fillMaxWidth(0.92f),
    containerColor = DarkSurface,
    icon = {
      Icon(
        imageVector = if (selectedStatus == "Blocked") Icons.Default.Block else if (selectedStatus == "Inactive") Icons.Default.PauseCircleOutline else Icons.Default.CheckCircle,
        contentDescription = null,
        tint = if (selectedStatus == "Blocked") RedDebit else if (selectedStatus == "Inactive") Color(0xFFFF9800) else GreenCredit,
        modifier = Modifier.size(34.dp)
      )
    },
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Account Status (खाता ब्लक/निष्क्रिय गर्ने)", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("Member: ${member.fullName} (${member.membershipNumber})", color = PrimaryGreenLight, fontSize = 11.sp)
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = when (currentStatus) {
            "Blocked" -> Color(0xFFB71C1C)
            "Inactive" -> Color(0xFFE65100)
            else -> PrimaryGreen
          }
        ) {
          Text(
            text = "Current Status: $currentStatus",
            color = Color.White,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
          )
        }
      }
    },
    text = {
      val formController = rememberFormActionController()
      DialogNotificationPopupHost(AppNotificationHub.controller)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .imePadding()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Text("Select Account Status:", color = TextGray, fontSize = 12.sp)

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          FilterChip(
            selected = selectedStatus == "Blocked",
            onClick = { selectedStatus = "Blocked"; errorMessage = null },
            label = { Text("Blocked (ब्लक)", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = Color(0xFFB71C1C),
              selectedLabelColor = Color.White,
              labelColor = TextWhite
            ),
            modifier = Modifier.weight(1f).testTag("status_option_blocked")
          )
          FilterChip(
            selected = selectedStatus == "Inactive",
            onClick = { selectedStatus = "Inactive"; errorMessage = null },
            label = { Text("Inactive (निष्क्रिय)", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = Color(0xFFE65100),
              selectedLabelColor = Color.White,
              labelColor = TextWhite
            ),
            modifier = Modifier.weight(1f).testTag("status_option_inactive")
          )
          FilterChip(
            selected = selectedStatus == "Active",
            onClick = { selectedStatus = "Active"; errorMessage = null },
            label = { Text("Active (सक्रिय)", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = PrimaryGreen,
              selectedLabelColor = Color.White,
              labelColor = TextWhite
            ),
            modifier = Modifier.weight(1f).testTag("status_option_active")
          )
        }

        Text(
          text = if (selectedStatus == currentStatus) {
            "Account is currently $currentStatus. Select a different status above to change it."
          } else {
            "To confirm changing account status to $selectedStatus, enter the member's Username (Mobile/ID) and Password/PIN:"
          },
          color = TextGray,
          fontSize = 11.5.sp
        )

        OutlinedTextField(
          value = usernameInput,
          onValueChange = {
            usernameInput = it
            errorMessage = null
          },
          label = { Text("Member Username / Mobile", color = TextGray) },
          placeholder = { Text("e.g. ${member.mobile}", color = TextGray) },
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          singleLine = true,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
          value = passwordInput,
          onValueChange = {
            passwordInput = it
            errorMessage = null
          },
          label = { Text("Member Password / PIN", color = TextGray) },
          placeholder = { Text("Enter account PIN or Password", color = TextGray) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() }),
          visualTransformation = if (passwordVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { passwordVisible = !passwordVisible }) {
              Icon(
                imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                tint = PrimaryGreenLight
              )
            }
          },
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth()
        )

        errorMessage?.let { err ->
          Text(text = err, color = RedDebit, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
      }
    },
    confirmButton = {
      val formController = rememberFormActionController()
      val isUnchanged = selectedStatus.equals(currentStatus, ignoreCase = true)
      Button(
        onClick = {
          formController.dismissKeyboardAndClearFocus()
          if (isUnchanged) return@Button
          if (usernameInput.isBlank() || passwordInput.isBlank()) {
            errorMessage = NotificationMessages.VALIDATION_ERROR
            AppNotificationHub.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
            return@Button
          }
          isSubmitting = true
          onConfirmStatusChange(selectedStatus, usernameInput.trim(), passwordInput.trim()) { err ->
            isSubmitting = false
            errorMessage = err
          }
        },
        enabled = !isSubmitting && !isUnchanged,
        colors = ButtonDefaults.buttonColors(
          containerColor = if (selectedStatus == "Blocked") RedDebit else if (selectedStatus == "Inactive") Color(0xFFE65100) else PrimaryGreenLight,
          contentColor = Color.White
        ),
        modifier = Modifier.testTag("confirm_status_change_button")
      ) {
        Text(
          text = if (isUnchanged) "Currently $currentStatus" else "Verify & Set $selectedStatus",
          fontWeight = FontWeight.Bold
        )
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel", color = TextGray) }
    }
  )
}

// -------------------------------------------------------------
// PENDING PASSWORD RESET REQUESTS DIALOG
// -------------------------------------------------------------
@Composable
fun PendingPasswordRequestsDialog(
  requests: List<PasswordResetRequestEntity>,
  members: List<MemberEntity>,
  onDismiss: () -> Unit,
  onResetPassword: (memberId: Long, requestId: Long, newPin: String, onError: (String) -> Unit, onDone: () -> Unit) -> Unit,
  onDismissRequest: (requestId: Long) -> Unit
) {
  var selectedReqForReset by remember { mutableStateOf<PasswordResetRequestEntity?>(null) }
  var newPinInput by remember { mutableStateOf("") }
  var pinVisible by remember { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier.fillMaxWidth(0.92f),
    containerColor = DarkSurface,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Default.Key, contentDescription = null, tint = Color(0xFFFFB74D))
        Column {
          Text("Password Reset Requests", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
          Text("${requests.size} pending member request(s)", color = TextGray, fontSize = 11.sp)
        }
      }
    },
    text = {
      val formController = rememberFormActionController()
      DialogNotificationPopupHost(AppNotificationHub.controller)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .imePadding()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        val activeReq = selectedReqForReset
        if (activeReq != null) {
          Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text("Reset PIN for: ${activeReq.memberName}", color = PrimaryGreenLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
              Text("Mobile/ID: ${activeReq.mobile}", color = TextWhite, fontSize = 12.sp)

              OutlinedTextField(
                value = newPinInput,
                onValueChange = { newPinInput = it },
                label = { Text("New PIN / Password", color = TextGray) },
                placeholder = { Text("Enter new PIN (e.g. 123456)", color = TextGray) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() }),
                visualTransformation = if (pinVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                trailingIcon = {
                  IconButton(onClick = { pinVisible = !pinVisible }) {
                    Icon(
                      imageVector = if (pinVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                      contentDescription = null,
                      tint = PrimaryGreenLight
                    )
                  }
                },
                modifier = Modifier.fillMaxWidth()
              )

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { selectedReqForReset = null }, enabled = !isSubmitting) { Text("Cancel", color = TextGray) }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                  onClick = {
                    formController.dismissKeyboardAndClearFocus()
                    if (newPinInput.isBlank()) {
                      AppNotificationHub.showNotification(NotificationMessages.VALIDATION_ERROR, GlobalNotificationType.WARNING)
                      return@Button
                    }
                    isSubmitting = true
                    onResetPassword(
                      activeReq.memberId,
                      activeReq.id,
                      newPinInput.trim(),
                      { isSubmitting = false },
                      {
                        isSubmitting = false
                        selectedReqForReset = null
                        if (requests.size <= 1) onDismiss()
                      }
                    )
                  },
                  enabled = !isSubmitting,
                  colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight)
                ) {
                  Text("Update & Resolve PIN", fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        } else {
          for (req in requests) {
            Card(
              colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(req.memberName, color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                  Text(req.requestedAt, color = TextGray, fontSize = 10.sp)
                }
                Text("Mobile: ${req.mobile}", color = PrimaryGreenLight, fontSize = 12.sp)
                if (req.reason.isNotBlank()) {
                  Text("Reason: ${req.reason}", color = TextGray, fontSize = 11.5.sp)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                  OutlinedButton(
                    onClick = { onDismissRequest(req.id) },
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RedDebit)
                  ) {
                    Text("Dismiss", fontSize = 11.sp)
                  }
                  Spacer(modifier = Modifier.width(8.dp))
                  Button(
                    onClick = {
                      selectedReqForReset = req
                      newPinInput = ""
                    },
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight)
                  ) {
                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset PIN", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Close", color = TextGray) }
    }
  )
}

