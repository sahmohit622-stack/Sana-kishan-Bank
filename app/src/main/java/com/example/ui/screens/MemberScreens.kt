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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.example.data.DayBookEntity
import com.example.data.LoanEntity
import com.example.data.NoticeEntity
import com.example.ui.CoopViewModel
import com.example.ui.Screen
import com.example.ui.components.LogoutConfirmationDialog
import com.example.ui.components.SanaKishanLogo
import com.example.ui.components.rememberFormActionController
import com.example.ui.theme.*
import com.example.util.ImagePersistenceUtil
import com.example.util.ImageSaveUtil
import kotlin.math.pow

@Composable
fun ModernQuickActionButton(
  icon: ImageVector,
  label: String,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  onClick: () -> Unit
) {
  Card(
    onClick = onClick,
    enabled = enabled,
    colors = CardDefaults.cardColors(
      containerColor = DarkSurface,
      disabledContainerColor = DarkSurface.copy(alpha = 0.55f)
    ),
    shape = RoundedCornerShape(12.dp),
    modifier = modifier.height(76.dp)
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Surface(
        shape = CircleShape,
        color = if (enabled) Color(0xFF132B13) else DarkSurfaceVariant,
        modifier = Modifier.size(28.dp)
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) PrimaryGreenLight else TextGray,
            modifier = Modifier.size(15.dp)
          )
        }
      }
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = label,
        color = if (enabled) TextWhite else TextGray,
        fontSize = 10.5.sp,
        textAlign = TextAlign.Center,
        lineHeight = 12.sp,
        fontWeight = FontWeight.Medium
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberHomeTab(viewModel: CoopViewModel) {
  BackHandler { viewModel.navigateTo(Screen.LoginSelection) }
  val isDarkMode by viewModel.isDarkMode.collectAsState()
  val member by viewModel.currentMember.collectAsStateWithLifecycle()
  val loans by viewModel.memberLoans.collectAsStateWithLifecycle()
  val daybook by viewModel.memberDayBookEntries.collectAsStateWithLifecycle()
  val notices by viewModel.allNotices.collectAsStateWithLifecycle()
  val notifications by viewModel.memberNotifications.collectAsStateWithLifecycle()
  val validNotifications = remember(notifications) {
    notifications.filter { it.type != "Notice" && it.memberId != null }
  }
  val unreadNotificationCount = remember(validNotifications) {
    validNotifications.count { !it.isRead }
  }

  var isBalanceVisible by remember { mutableStateOf(true) }
  var showLogoutConfirmDialog by remember { mutableStateOf(false) }
  val accountStatus = when {
    member?.status.equals("Blocked", ignoreCase = true) -> "Blocked"
    member?.status.equals("Inactive", ignoreCase = true) -> "Inactive"
    else -> "Active"
  }
  val isAccountActive = member == null || accountStatus == "Active"
  val activeLoans = loans.filter { it.status == "Active" || it.status == "Approved" }
  val pendingLoans = loans.filter { it.status == "Pending" }
  val totalLoanOutstanding = activeLoans.sumOf { it.remainingBalance }
  val totalSavings = member?.totalSavings ?: 0.0

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            SanaKishanLogo(size = 36.dp, elevation = 2.dp)
            Spacer(modifier = Modifier.width(8.dp))
            val settings by viewModel.coopSettings.collectAsStateWithLifecycle()
            Column {
              Text(
                text = settings?.coopName?.take(18) ?: "Sana Kishan",
                color = PrimaryGreenLight,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = "${settings?.coopAddress ?: "Pheta-01, Triveni"} • ${settings?.contactNumber ?: "9845311121"}",
                color = TextGray,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        },
        actions = {
          ThemeToggleButton(
            isDark = isDarkMode,
            onToggle = { viewModel.toggleDarkMode() }
          )
          IconButton(
            onClick = { viewModel.navigateTo(Screen.NotificationCenter) },
            modifier = Modifier.testTag("member_notification_button")
          ) {
            BadgedBox(
              badge = {
                if (unreadNotificationCount > 0) {
                  Badge(modifier = Modifier.testTag("member_notification_badge")) {
                    Text("$unreadNotificationCount")
                  }
                }
              }
            ) {
              Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = TextWhite)
            }
          }
          IconButton(
            onClick = { showLogoutConfirmDialog = true },
            modifier = Modifier.testTag("member_home_logout_button")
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
          onClick = { viewModel.navigateTo(Screen.MemberHome) },
          icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
          label = { Text("Home", fontSize = 10.sp) },
          colors = NavigationBarItemDefaults.colors(
            selectedIconColor = PrimaryGreenLight,
            selectedTextColor = PrimaryGreenLight,
            unselectedIconColor = TextGray,
            unselectedTextColor = TextGray,
            indicatorColor = Color(0xFF1E3A1E)
          )
        )
        NavigationBarItem(
          selected = false,
          onClick = { viewModel.navigateTo(Screen.MemberLoans) },
          icon = {
            BadgedBox(badge = { if (pendingLoans.isNotEmpty()) Badge { Text("${pendingLoans.size}") } }) {
              Icon(Icons.Default.Description, contentDescription = "Loans")
            }
          },
          label = { Text("My Loans", fontSize = 10.sp) },
          colors = NavigationBarItemDefaults.colors(selectedIconColor = PrimaryGreenLight, unselectedIconColor = TextGray)
        )
        NavigationBarItem(
          selected = false,
          onClick = { viewModel.navigateTo(Screen.MemberPassbook) },
          icon = { Icon(Icons.Default.Book, contentDescription = "Passbook") },
          label = { Text("Passbook", fontSize = 10.sp) },
          colors = NavigationBarItemDefaults.colors(selectedIconColor = PrimaryGreenLight, unselectedIconColor = TextGray)
        )
        NavigationBarItem(
          selected = false,
          onClick = { viewModel.navigateTo(Screen.MemberNotices) },
          icon = {
            BadgedBox(badge = { if (notices.isNotEmpty()) Badge { Text("${notices.size}") } }) {
              Icon(Icons.Default.Campaign, contentDescription = "Notices")
            }
          },
          label = { Text("Notices", fontSize = 10.sp) },
          colors = NavigationBarItemDefaults.colors(selectedIconColor = PrimaryGreenLight, unselectedIconColor = TextGray)
        )
        NavigationBarItem(
          selected = false,
          onClick = { viewModel.navigateTo(Screen.MemberProfile) },
          icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
          label = { Text("Profile", fontSize = 10.sp) },
          colors = NavigationBarItemDefaults.colors(selectedIconColor = PrimaryGreenLight, unselectedIconColor = TextGray)
        )
      }
    },
    containerColor = DarkBackground
  ) { padding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .padding(horizontal = 14.dp, vertical = 6.dp)
        .testTag("member_home_list"),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      if (member != null && !isAccountActive) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF3D1616)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("member_account_blocked_banner")
          ) {
            Row(
              modifier = Modifier.padding(12.dp).fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(Icons.Default.Block, contentDescription = null, tint = Color(0xFFFF8A80))
              Column {
                Text(
                  text = "Account ${accountStatus.uppercase()} (खाता $accountStatus छ)",
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                  fontSize = 13.sp
                )
                Text(
                  text = "Loan applications and account transactions are disabled. Contact Sana Kishan cooperative office.",
                  color = Color(0xFFFFB4A9),
                  fontSize = 11.sp
                )
              }
            }
          }
        }
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = PrimaryGreen),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Namaste, ${member?.fullName ?: "Member"}",
                  color = Color.White,
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold
                )
                Text(
                  text = "${member?.membershipNumber ?: "SKS Member"} • Pheta-01",
                  color = Color.White.copy(alpha = 0.85f),
                  fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = when (accountStatus) {
                    "Blocked" -> Color(0xFFB71C1C)
                    "Inactive" -> Color(0xFFE65100)
                    else -> Color(0xFF1B5E20)
                  },
                  modifier = Modifier.testTag("member_home_account_status_badge")
                ) {
                  val nepaliLabel = when (accountStatus) {
                    "Blocked" -> "ब्लक"
                    "Inactive" -> "निष्क्रिय"
                    else -> "सक्रिय"
                  }
                  Text(
                    text = "Account Status: ${accountStatus.uppercase()} ($nepaliLabel)",
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                  )
                }
              }
              IconButton(onClick = { isBalanceVisible = !isBalanceVisible }, modifier = Modifier.size(32.dp)) {
                Icon(
                  imageVector = if (isBalanceVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                  contentDescription = "Toggle Balance",
                  tint = Color.White,
                  modifier = Modifier.size(18.dp)
                )
              }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Three Pillars Header: शेयर | बचत | ऋण
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color.Black.copy(alpha = 0.2f),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "शेयर | बचत | ऋण",
                  color = PrimaryGreenLight,
                  fontWeight = FontWeight.Bold,
                  fontSize = 12.sp
                )
                Text(
                  text = "डिजिटल पास-बुक",
                  color = TextWhite.copy(alpha = 0.9f),
                  fontWeight = FontWeight.Medium,
                  fontSize = 11.sp
                )
              }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              // 1. शेयर (Share)
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Black.copy(alpha = 0.25f),
                modifier = Modifier.weight(1f)
              ) {
                Column(modifier = Modifier.padding(8.dp)) {
                  Text(text = "शेयर (Share)", color = TextWhite.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                  Text(
                    text = if (isBalanceVisible) "रू %,.0f".format(member?.shareBalance ?: 10000.0) else "रू ••••",
                    color = TextWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                  )
                  Text(text = "१० कित्ता", color = PrimaryGreenLight, fontSize = 9.sp)
                }
              }

              // 2. बचत (Savings)
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Black.copy(alpha = 0.25f),
                modifier = Modifier.weight(1f)
              ) {
                Column(modifier = Modifier.padding(8.dp)) {
                  Text(text = "बचत (Savings)", color = TextWhite.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                  Text(
                    text = if (isBalanceVisible) "रू %,.0f".format(totalSavings) else "रू •••••",
                    color = TextWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                  )
                  Text(text = "पासबुक मौज्दात", color = GreenCredit, fontSize = 9.sp)
                }
              }

              // 3. ऋण (Loan)
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Black.copy(alpha = 0.25f),
                modifier = Modifier.weight(1f)
              ) {
                Column(modifier = Modifier.padding(8.dp)) {
                  Text(text = "ऋण (Loan)", color = TextWhite.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                  Text(
                    text = if (isBalanceVisible) "रू %,.0f".format(totalLoanOutstanding) else "रू ••••",
                    color = TextWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                  )
                  Text(text = if (totalLoanOutstanding > 0) "सक्रिय कर्जा" else "ऋण चुक्ता", color = Color(0xFFFFB74D), fontSize = 9.sp)
                }
              }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(text = "SFACL Digital ID: ${member?.sfaclDigitalId?.ifEmpty { "SFACL-DIG-2083-001" } ?: "SFACL-DIG-2083-001"}", color = Color.White.copy(alpha = 0.85f), fontSize = 10.5.sp)
              Text(text = "खाता: ${member?.accountNumber?.ifEmpty { "०१-०२-००४५" } ?: "०१-०२-००४५"}", color = Color.White.copy(alpha = 0.85f), fontSize = 10.5.sp)
            }
          }
        }
      }

      item {
        Text(
          text = "Cooperative Services (सहकारी सेवा)",
          color = TextWhite,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold
        )
      }

      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ModernQuickActionButton(
            icon = Icons.Default.Description,
            label = "Apply Loan\n(ऋण आवेदन)",
            enabled = isAccountActive,
            modifier = Modifier.weight(1f).testTag("member_home_apply_loan_action")
          ) {
            viewModel.navigateTo(Screen.MemberApplyLoan)
          }

          ModernQuickActionButton(
            icon = Icons.Default.Calculate,
            label = "EMI Calc\n(किस्ता हिसाब)",
            modifier = Modifier.weight(1f)
          ) {
            viewModel.navigateTo(Screen.MemberLoanCalculator)
          }

          ModernQuickActionButton(
            icon = Icons.Default.Book,
            label = "Passbook\n(पासबुक)",
            modifier = Modifier.weight(1f)
          ) {
            viewModel.navigateTo(Screen.MemberPassbook)
          }
        }
      }

      // Recent Day Book Activity for this specific member ONLY
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Recent Passbook Records",
            color = TextWhite,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
          )
          TextButton(onClick = { viewModel.navigateTo(Screen.MemberPassbook) }) {
            Text(text = "View All", color = PrimaryGreenLight, fontSize = 12.sp)
          }
        }
      }

      if (daybook.isEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier.padding(16.dp).fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = PrimaryGreenLight, modifier = Modifier.size(28.dp))
              Text("No passbook transactions yet", color = TextWhite, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
              Text("Physical cash deposits will appear here once recorded by the admin.", color = TextGray, fontSize = 11.sp, textAlign = TextAlign.Center)
            }
          }
        }
      } else {
        items(daybook.take(4)) { entry ->
          val isCashIn = entry.entryType == "CASH_IN"
          Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.padding(10.dp).fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                  shape = CircleShape,
                  color = if (isCashIn) Color(0xFF132B13) else Color(0xFF2C1515),
                  modifier = Modifier.size(34.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = if (isCashIn) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                      contentDescription = null,
                      tint = if (isCashIn) GreenCredit else RedDebit,
                      modifier = Modifier.size(16.dp)
                    )
                  }
                }
                Column {
                  Text(text = entry.category, color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                  Text(text = "${entry.voucherNo} • ${entry.date}", color = TextGray, fontSize = 10.sp)
                }
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "${if (isCashIn) "+रू " else "-रू "}" + "%,.0f".format(entry.amount),
                  color = if (isCashIn) GreenCredit else RedDebit,
                  fontWeight = FontWeight.Bold,
                  fontSize = 13.sp
                )
              }
            }
          }
        }
      }

      item {
        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
          Text(text = "Created by NepaSoft Tech", color = TextGray, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(modifier = Modifier.height(4.dp))
      }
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

// -------------------------------------------------------------
// MEMBER LOANS TAB
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberLoansTab(viewModel: CoopViewModel) {
  BackHandler { viewModel.navigateTo(Screen.MemberHome) }
  val member by viewModel.currentMember.collectAsStateWithLifecycle()
  val isAccountActive = member == null || member!!.status.equals("Active", ignoreCase = true)
  val loans by viewModel.memberLoans.collectAsStateWithLifecycle()
  var selectedTab by remember { mutableStateOf(0) }
  val tabs = listOf("All", "Pending", "Active", "Approved", "Rejected")

  val filteredLoans = when (selectedTab) {
    1 -> loans.filter { it.status == "Pending" }
    2 -> loans.filter { it.status == "Active" }
    3 -> loans.filter { it.status == "Approved" }
    4 -> loans.filter { it.status == "Rejected" }
    else -> loans
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("My Loans (मेरो ऋण खाता)", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 20.sp) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateTo(Screen.MemberHome) }) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextWhite)
          }
        },
        actions = {
          FilledTonalButton(
            onClick = { viewModel.navigateTo(Screen.MemberLoanCalculator) },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFF1E3A1E)),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
          ) {
            Icon(Icons.Default.Calculate, contentDescription = null, tint = GreenCredit, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("EMI", color = GreenCredit, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
          Spacer(modifier = Modifier.width(6.dp))
          Button(
            onClick = { viewModel.navigateTo(Screen.MemberApplyLoan) },
            enabled = isAccountActive,
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
          ) {
            Icon(Icons.Default.Add, contentDescription = null, tint = TextWhite, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Apply Loan", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
      if (member != null && !isAccountActive) {
        Card(
          colors = CardDefaults.cardColors(containerColor = Color(0xFF3D1616)),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
        ) {
          Text(
            text = "Account ${member?.status?.uppercase()}: New loan applications are disabled.",
            color = Color(0xFFFFB4A9),
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier.padding(12.dp)
          )
        }
      }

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
            text = { Text(text = title, color = if (isSelected) TextWhite else TextGray, fontSize = 13.sp) },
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
          Text("No loans under this status.", color = TextGray, fontSize = 14.sp)
        }
      } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          items(filteredLoans) { loan ->
            val isPending = loan.status == "Pending"
            val isActive = loan.status == "Active"
            val isApproved = loan.status == "Approved"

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
                  Column {
                    Text(text = "${loan.loanType} Loan", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(text = loan.loanNumber, color = TextGray, fontSize = 11.sp)
                  }
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isPending) Color(0xFF33230A) else if (isActive || isApproved) Color(0xFF132B13) else Color(0xFF331414)
                  ) {
                    Text(
                      text = loan.status,
                      color = if (isPending) Color(0xFFFFB74D) else if (isActive || isApproved) GreenCredit else Color(0xFFFF8A80),
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                  }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Column {
                    Text(text = "Requested Amount", color = TextGray, fontSize = 11.sp)
                    Text(text = "रू %,.0f".format(loan.requestedAmount), color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                  }
                  Column {
                    Text(text = "Remaining Due", color = TextGray, fontSize = 11.sp)
                    Text(text = "रू %,.0f".format(loan.remainingBalance), color = RedDebit, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                  }
                  Column(horizontalAlignment = Alignment.End) {
                    Text(text = "Monthly EMI", color = TextGray, fontSize = 11.sp)
                    Text(
                      text = if (loan.nextDueAmount > 0) "रू %,.0f".format(loan.nextDueAmount) else "—",
                      color = GreenCredit,
                      fontWeight = FontWeight.Bold,
                      fontSize = 14.sp
                    )
                  }
                }

                if (loan.adminNote.isNotEmpty()) {
                  Spacer(modifier = Modifier.height(8.dp))
                  Text(text = "Committee Decision: ${loan.adminNote}", color = PrimaryGreenLight, fontSize = 11.sp)
                }

                if (loan.nextDueDate.isNotEmpty() && !isPending) {
                  Spacer(modifier = Modifier.height(8.dp))
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "Next Due: ${loan.nextDueDate}", color = Color(0xFFFFD54F), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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
  }
}

// -------------------------------------------------------------
// MEMBER APPLY LOAN SCREEN
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberApplyLoanScreen(viewModel: CoopViewModel) {
  BackHandler { viewModel.navigateTo(Screen.MemberLoans) }
  val member by viewModel.currentMember.collectAsStateWithLifecycle()
  val isAccountActive = member == null || member!!.status.equals("Active", ignoreCase = true)
  var loanType by remember { mutableStateOf("Agricultural") }
  var amountStr by remember { mutableStateOf("") }
  var tenureMonths by remember { mutableStateOf(12) }
  var purpose by remember { mutableStateOf("") }
  var collateral by remember { mutableStateOf("") }
  var successMsg by remember { mutableStateOf(false) }

  val loanTypes = listOf(
    Pair("Agricultural", "For crop, livestock & farm inputs (कृषि तथा बीउ बिजन)"),
    Pair("Livestock", "For cattle, buffalo & dairy farming (पशुपालन तथा दुग्ध)"),
    Pair("Business", "For local village trade & shopkeeper (साना व्यवसाय)"),
    Pair("Emergency", "Emergency & medical fund support (आपतकालीन)")
  )
  val tenures = listOf(6, 12, 18, 24, 36)

  Scaffold(
    topBar = {
      val formController = rememberFormActionController()
      val isBusy by viewModel.isOperationInProgress.collectAsStateWithLifecycle()
      TopAppBar(
        title = {
          Column {
            Text(text = "Apply for Loan (ऋण आवेदन)", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(text = "Submit application for Committee approval", color = TextGray, fontSize = 12.sp)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
        navigationIcon = {
          TextButton(onClick = { viewModel.navigateTo(Screen.MemberLoans) }) {
            Text("← Back", color = PrimaryGreenLight, fontWeight = FontWeight.Bold)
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
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      if (member != null && !isAccountActive) {
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF3D1616))) {
          Text(
            text = "Account ${member?.status?.uppercase()}: You cannot apply for loans while your account is ${member?.status?.lowercase()}.",
            color = Color(0xFFFFB4A9),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(16.dp)
          )
        }
      }

      if (successMsg) {
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF132B13))) {
          Text(
            text = "Loan application submitted! Admin committee will review and approve.",
            color = GreenCredit,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(16.dp)
          )
        }
      }

      Text(text = "SELECT LOAN TYPE (ऋण प्रकार)", color = TextGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)

      loanTypes.forEach { (type, desc) ->
        val isSelected = loanType == type
        Card(
          onClick = { loanType = type },
          colors = CardDefaults.cardColors(containerColor = if (isSelected) PrimaryGreen else DarkSurface),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Text(text = type, color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(
              text = desc,
              color = if (isSelected) TextWhite.copy(alpha = 0.85f) else TextGray,
              fontSize = 12.sp
            )
          }
        }
      }

      val formController = rememberFormActionController()
      val isBusy by viewModel.isOperationInProgress.collectAsStateWithLifecycle()

      Text(text = "Requested Loan Amount (रकम रू)", color = TextGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
      OutlinedTextField(
        value = amountStr,
        onValueChange = { amountStr = it },
        placeholder = { Text("e.g. 50000", color = TextGray) },
        leadingIcon = { Text("  रू ", color = TextWhite, fontWeight = FontWeight.Bold) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = DarkSurface,
          unfocusedContainerColor = DarkSurface,
          focusedBorderColor = PrimaryGreenLight,
          unfocusedBorderColor = DarkSurfaceVariant,
          focusedTextColor = TextWhite,
          unfocusedTextColor = TextWhite
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        singleLine = true
      )

      Text(text = "LOAN TENURE (अवधि महिना)", color = TextGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        tenures.forEach { m ->
          val isSelected = tenureMonths == m
          Box(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(20.dp))
              .background(if (isSelected) PrimaryGreenLight else DarkSurface)
              .clickable { tenureMonths = m }
              .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "${m}M",
              color = if (isSelected) TextWhite else TextGray,
              fontSize = 13.sp,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            )
          }
        }
      }

      Text(text = "Purpose of Loan (ऋणको उद्देश्य)", color = TextGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
      OutlinedTextField(
        value = purpose,
        onValueChange = { purpose = it },
        placeholder = { Text("e.g. Buying fertilizer, seeds, or irrigation pump...", color = TextGray) },
        modifier = Modifier.fillMaxWidth().height(90.dp),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = DarkSurface,
          unfocusedContainerColor = DarkSurface,
          focusedBorderColor = PrimaryGreenLight,
          unfocusedBorderColor = DarkSurfaceVariant,
          focusedTextColor = TextWhite,
          unfocusedTextColor = TextWhite
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
      )

      Text(text = "Collateral / Land Details (धितो विवरण)", color = TextGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
      OutlinedTextField(
        value = collateral,
        onValueChange = { collateral = it },
        placeholder = { Text("e.g. Agricultural Land Plot #142 (Pheta-01)...", color = TextGray) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = DarkSurface,
          unfocusedContainerColor = DarkSurface,
          focusedBorderColor = PrimaryGreenLight,
          unfocusedBorderColor = DarkSurfaceVariant,
          focusedTextColor = TextWhite,
          unfocusedTextColor = TextWhite
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() }),
        singleLine = true
      )

      Spacer(modifier = Modifier.height(8.dp))

      Button(
        onClick = {
          formController.dismissKeyboardAndClearFocus()
          val amt = amountStr.toDoubleOrNull()
          if (amt == null || amt <= 0.0) {
            viewModel.showNotification(
              com.example.ui.components.NotificationMessages.VALIDATION_ERROR,
              com.example.ui.components.GlobalNotificationType.WARNING
            )
            return@Button
          }
          viewModel.applyLoan(
            loanType = loanType,
            amount = amt,
            tenure = tenureMonths,
            purpose = purpose.ifEmpty { "Agricultural farm inputs" },
            collateral = collateral.ifEmpty { "Agricultural land" },
            onError = { successMsg = false },
            onDone = { successMsg = true }
          )
        },
        enabled = !isBusy && isAccountActive,
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp)
      ) {
        Text("Submit Loan Application", fontWeight = FontWeight.Bold, fontSize = 15.sp)
      }
    }
  }
}

// -------------------------------------------------------------
// MEMBER LOAN EMI CALCULATOR
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberLoanCalculatorScreen(viewModel: CoopViewModel) {
  BackHandler { viewModel.navigateTo(Screen.MemberLoans) }
  val member by viewModel.currentMember.collectAsStateWithLifecycle()
  val isAccountActive = member == null || member!!.status.equals("Active", ignoreCase = true)
  var principal by remember { mutableStateOf("100000") }
  var rate by remember { mutableStateOf("12.0") }
  var tenure by remember { mutableStateOf("12") }

  val p = principal.toDoubleOrNull() ?: 0.0
  val r = (rate.toDoubleOrNull() ?: 0.0) / 12.0 / 100.0
  val n = tenure.toIntOrNull() ?: 1
  val emi = if (r > 0) (p * r * (1 + r).pow(n)) / ((1 + r).pow(n) - 1) else p / n
  val totalPayment = emi * n
  val totalInterest = totalPayment - p

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("EMI Calculator (किस्ता हिसाब)", color = TextWhite, fontWeight = FontWeight.Bold) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateTo(Screen.MemberLoans) }) {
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
      val formController = rememberFormActionController()
      OutlinedTextField(
        value = principal,
        onValueChange = { principal = it },
        label = { Text("Loan Amount (रकम रू)", color = TextGray) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = DarkSurface, unfocusedContainerColor = DarkSurface, focusedTextColor = TextWhite, unfocusedTextColor = TextWhite)
      )
      OutlinedTextField(
        value = rate,
        onValueChange = { rate = it },
        label = { Text("Interest Rate (% वार्षिक ब्याज)", color = TextGray) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = DarkSurface, unfocusedContainerColor = DarkSurface, focusedTextColor = TextWhite, unfocusedTextColor = TextWhite)
      )
      OutlinedTextField(
        value = tenure,
        onValueChange = { tenure = it },
        label = { Text("Tenure (महिना)", color = TextGray) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { formController.dismissKeyboardAndClearFocus() }),
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = DarkSurface, unfocusedContainerColor = DarkSurface, focusedTextColor = TextWhite, unfocusedTextColor = TextWhite)
      )

      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp)
      ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(text = "Estimated Monthly Installment (मासिक किस्ता)", color = TextGray, fontSize = 12.sp)
          Text(text = "रू %,.2f".format(emi), color = GreenCredit, fontSize = 26.sp, fontWeight = FontWeight.Bold)
          Divider(color = DarkSurfaceVariant)
          Text(text = "Principal: रू %,.2f".format(p), color = TextGray, fontSize = 13.sp)
          Text(text = "Total Interest: रू %,.2f".format(totalInterest), color = TextGray, fontSize = 13.sp)
          Text(text = "Total Payable: रू %,.2f".format(totalPayment), color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
      }

      Button(
        onClick = {
          formController.dismissKeyboardAndClearFocus()
          viewModel.navigateTo(Screen.MemberApplyLoan)
        },
        enabled = isAccountActive,
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
        modifier = Modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(12.dp)
      ) {
        Text(
          text = if (isAccountActive) "Apply for this Loan" else "Loan Application Disabled (${member?.status})",
          fontWeight = FontWeight.Bold
        )
      }
    }
  }
}

// -------------------------------------------------------------
// MEMBER PASSBOOK SCREEN (VIEW ONLY FOR MEMBERS WITH COMPLETE MEMBER'S DETAILS)
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberPassbookScreen(viewModel: CoopViewModel) {
  BackHandler { viewModel.navigateTo(Screen.MemberHome) }
  val member by viewModel.currentMember.collectAsStateWithLifecycle()
  val daybook by viewModel.memberDayBookEntries.collectAsStateWithLifecycle()
  val loans by viewModel.memberLoans.collectAsStateWithLifecycle()

  var showFullPassbookDialog by remember { mutableStateOf(false) }
  var showCitizenshipFrontDialog by remember { mutableStateOf(false) }
  var showCitizenshipBackDialog by remember { mutableStateOf(false) }
  var showProfilePhotoDialog by remember { mutableStateOf(false) }
  val context = LocalContext.current

  var imagePickerTarget by remember { mutableStateOf<String?>(null) } // "front", "back", "photo"
  var showSourceDialog by remember { mutableStateOf(false) }
  val isAccountActive = member == null || member!!.status.equals("Active", ignoreCase = true)

  if (showSourceDialog) {
    com.example.ui.components.ImageSourceOptionDialog(
      onDismiss = { showSourceDialog = false },
      onImageSelected = { uri ->
        member?.let { m ->
          val target = imagePickerTarget
          viewModel.updateMemberPhotos(
            memberId = m.id,
            photoUri = if (target == "photo") uri.toString() else null,
            frontUri = if (target == "front") uri.toString() else null,
            backUri = if (target == "back") uri.toString() else null
          )
        }
        showSourceDialog = false
      }
    )
  }

  val shareBalance = member?.shareBalance ?: 10000.0
  val totalSavings = member?.totalSavings ?: 25000.0
  val activeLoanOutstanding = loans.filter { it.status == "Active" || it.status == "Approved" }.sumOf { it.remainingBalance }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("पास-बुक (Digital Pass-Book)", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text("साना किसान कृषि सहकारी संस्था लि. • फेटा-०१, बारा", color = PrimaryGreenLight, fontSize = 11.sp)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateTo(Screen.MemberHome) }) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextWhite)
          }
        }
      )
    },
    containerColor = DarkBackground
  ) { padding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      if (member != null && !isAccountActive) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF3D1616)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = "Account ${member?.status?.uppercase()}: Photo updates and account actions are disabled.",
              color = Color(0xFFFFB4A9),
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(10.dp)
            )
          }
        }
      }
      // -------------------------------------------------------------
      // OFFICIAL DIGITAL PASSBOOK CARD MATCHING HAND-DRAWN SPECIFICATION
      // Sana Kishan Digital App | शेयर / बचत / ऋण | पास-बुक
      // -------------------------------------------------------------
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = DarkSurface),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, PrimaryGreenLight.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            // Header: Sana Kishan Digital App & पास-बुक
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color(0xFF132B13)
              ) {
                Text(
                  text = "Sana Kishan Digital App",
                  color = PrimaryGreenLight,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
              }
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = PrimaryGreen
              ) {
                Text(
                  text = "पास-बुक",
                  color = TextWhite,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
              }
            }

            // Three Pillars Header Bar: शेयर / बचत / ऋण
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              // शेयर (Share)
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF1B2B1B),
                modifier = Modifier.weight(1f)
              ) {
                Column(modifier = Modifier.padding(8.dp)) {
                  Text("शेयर (Share)", color = PrimaryGreenLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                  Text("रू %,.0f".format(shareBalance), color = TextWhite, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
                  Text("१० कित्ता (Paid)", color = TextGray, fontSize = 9.5.sp)
                }
              }

              // बचत (Savings)
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF122E22),
                modifier = Modifier.weight(1f)
              ) {
                Column(modifier = Modifier.padding(8.dp)) {
                  Text("बचत (Savings)", color = GreenCredit, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                  Text("रू %,.0f".format(totalSavings), color = TextWhite, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
                  Text("पासबुक मौज्दात", color = TextGray, fontSize = 9.5.sp)
                }
              }

              // ऋण (Loan)
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF2E1919),
                modifier = Modifier.weight(1f)
              ) {
                Column(modifier = Modifier.padding(8.dp)) {
                  Text("ऋण (Loan)", color = Color(0xFFFF8A80), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                  Text("रू %,.0f".format(activeLoanOutstanding), color = TextWhite, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
                  Text(if (activeLoanOutstanding > 0) "सक्रिय कर्जा" else "ऋण चुक्ता", color = TextGray, fontSize = 9.5.sp)
                }
              }
            }

            Divider(color = DarkSurfaceVariant)

            // Section Heading: Member's Detail's :
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "Member's Detail's : (सदस्य विवरण)",
                color = TextWhite,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp
              )
              Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFF132B13)) {
                Text(
                  text = "Branch Verified ✓",
                  color = GreenCredit,
                  fontSize = 9.5.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
              }
            }

            // Dual Column Layout Matching Hand-drawn diagram
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              // Left Column: Name, Address, SFACL Digital Id, Citizenship No, Contact No, Guardian Name
              Column(
                modifier = Modifier.weight(1.15f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                HandwrittenDetailItem(label = "Name ->", value = member?.fullName ?: "धुपेन्द्र कुमार साह")
                HandwrittenDetailItem(label = "Address ->", value = member?.address?.ifEmpty { "फेता-०१, त्रिवेणी, बारा" } ?: "फेता-०१, त्रिवेणी, बारा")
                HandwrittenDetailItem(
                  label = "SFACL Digital Id ->",
                  value = member?.sfaclDigitalId?.ifEmpty { "SFACL-DIG-2083-001" } ?: "SFACL-DIG-2083-001",
                  isHighlight = true
                )
                HandwrittenDetailItem(label = "Citizenship NO ->", value = member?.citizenshipNo?.ifEmpty { "१२-०१-७८-०४८२१" } ?: "१२-०१-७८-०४८२१")
                HandwrittenDetailItem(label = "Contact No ->", value = member?.mobile?.ifEmpty { "9812345678" } ?: "9812345678")
                HandwrittenDetailItem(label = "Guardian Name ->", value = member?.guardianName?.ifEmpty { "राम शरण साह (पिता)" } ?: "राम शरण साह (पिता)")
              }

              // Right Column: Picture (circle), समूह नं ->, खाता नं ->, खाता सञ्चालन मिति ->
              Column(
                modifier = Modifier.weight(0.85f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                // Circle Picture Box
                Box(
                  modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .border(2.dp, PrimaryGreenLight, CircleShape)
                    .clickable {
                      if (member?.photoUri != null) showProfilePhotoDialog = true
                      else if (isAccountActive) {
                        imagePickerTarget = "photo"
                        showSourceDialog = true
                      }
                    }
                ) {
                  if (member?.photoUri != null) {
                    Image(
                      painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, member?.photoUri)),
                      contentDescription = "Member Picture",
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize()
                    )
                  } else {
                    Surface(color = PrimaryGreen, modifier = Modifier.fillMaxSize()) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(
                          Icons.Default.Person,
                          contentDescription = "Picture",
                          tint = TextWhite,
                          modifier = Modifier.size(38.dp)
                        )
                      }
                    }
                  }
                }
                Text("Picture", color = TextGray, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)

                Spacer(modifier = Modifier.height(2.dp))

                HandwrittenVerticalItem(label = "समूह नं ->", value = member?.groupNumber?.ifEmpty { "समूह नं. ०५" } ?: "समूह नं. ०५")
                HandwrittenVerticalItem(
                  label = "खाता नं ->",
                  value = member?.accountNumber?.ifEmpty { "०१-०२-००४५" } ?: "०१-०२-००४५",
                  isHighlight = true
                )
                HandwrittenVerticalItem(label = "खाता सञ्चालन मिति ->", value = member?.accountOpenDate?.ifEmpty { "२०८०/०४/१५" } ?: "२०८०/०४/१५")
              }
            }

            Divider(color = DarkSurfaceVariant)

            // Bottom Section: Front of citizenship [Box] & Back of citizenship [Box]
            Text(
              text = "Citizenship Identification Cards (नागरिकता प्रमाणपत्र):",
              color = TextWhite,
              fontWeight = FontWeight.Bold,
              fontSize = 11.5.sp
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              // Front of citizenship Box
              CitizenshipBoxCard(
                title = "Front of citizenship",
                nepaliTitle = "नागरिकता (अगाडि)",
                imageUri = member?.citizenshipFrontUri,
                uploadEnabled = isAccountActive,
                modifier = Modifier.weight(1f),
                onView = { showCitizenshipFrontDialog = true },
                onUpload = {
                  imagePickerTarget = "front"
                  showSourceDialog = true
                }
              )

              // Back of citizenship Box
              CitizenshipBoxCard(
                title = "Back of citizenship",
                nepaliTitle = "नागरिकता (पछाडि)",
                imageUri = member?.citizenshipBackUri,
                uploadEnabled = isAccountActive,
                modifier = Modifier.weight(1f),
                onView = { showCitizenshipBackDialog = true },
                onUpload = {
                  imagePickerTarget = "back"
                  showSourceDialog = true
                }
              )
            }
          }
        }
      }

      // Physical Real Passbook Card (with Download Button at right-down corner)
      item {
        val passbookContext = LocalContext.current
        Card(
          colors = CardDefaults.cardColors(containerColor = DarkSurface),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (member?.passbookPhotoUri != null) PrimaryGreenLight else DarkSurfaceVariant, RoundedCornerShape(14.dp))
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = CircleShape, color = Color(0xFF132B13), modifier = Modifier.size(32.dp)) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Book, contentDescription = null, tint = PrimaryGreenLight, modifier = Modifier.size(18.dp))
                  }
                }
                Column {
                  Text(
                    text = "Physical Passbook (भौतिक पासबुक)",
                    color = TextWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp
                  )
                  Text(
                    text = if (member?.passbookPhotoUri != null) "Real passbook photo verified by Admin" else "Official passbook image pending upload",
                    color = TextGray,
                    fontSize = 10.5.sp
                  )
                }
              }

              Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFF132B13)) {
                Text(
                  text = "Branch Verified ✓",
                  color = GreenCredit,
                  fontSize = 9.5.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
              }
            }

            if (member?.passbookPhotoUri != null) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(180.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .border(1.dp, DarkSurfaceVariant, RoundedCornerShape(10.dp))
                  .clickable { showFullPassbookDialog = true }
              ) {
                Image(
                  painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, member?.passbookPhotoUri)),
                  contentDescription = "Physical Passbook Image",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize()
                )

                // DOWNSIDE RIGHT CORNER MEDIUM-SMALL DOWNLOAD BUTTON TO SAVE IN GALLERY
                Surface(
                  color = Color.Black.copy(alpha = 0.85f),
                  shape = RoundedCornerShape(topStart = 8.dp),
                  modifier = Modifier.align(Alignment.BottomEnd)
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                      .clickable {
                        ImageSaveUtil.downloadAndSaveImage(passbookContext, member?.passbookPhotoUri, titlePrefix = "Passbook")
                      }
                      .padding(horizontal = 8.dp, vertical = 4.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Default.Download,
                      contentDescription = "Save to Gallery",
                      tint = PrimaryGreenLight,
                      modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = "Save to Gallery (डाउनलोड)",
                      color = TextWhite,
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Recent Day Book Passbook Transaction Entries
      item {
        Text("Day Book Passbook Entries (पासबुक भौचर विवरण):", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
      }

      if (daybook.isEmpty()) {
        item {
          Card(colors = CardDefaults.cardColors(containerColor = DarkSurface), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column {
                Text(text = "Savings Deposit", color = TextWhite, fontWeight = FontWeight.Bold)
                Text(text = "Voucher: VCH-001 • Counter Cash", color = TextGray, fontSize = 11.sp)
                Text(text = com.example.util.NepaliDateUtils.getNepaliDate(java.util.Date()), color = TextGray.copy(alpha = 0.7f), fontSize = 10.sp)
              }
              Text(text = "+रू 25,000", color = GreenCredit, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
          }
        }
      } else {
        items(daybook) { entry ->
          val isCashIn = entry.entryType == "CASH_IN"
          Card(colors = CardDefaults.cardColors(containerColor = DarkSurface), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp).fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text(text = entry.category, color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(text = "(${entry.voucherNo})", color = PrimaryGreenLight, fontSize = 9.5.sp)
                }
                if (entry.particulars.isNotBlank()) {
                  Text(text = entry.particulars, color = TextGray, fontSize = 10.sp)
                }
                Text(text = entry.date, color = TextGray.copy(alpha = 0.7f), fontSize = 9.5.sp)
              }
              Text(
                text = "${if (isCashIn) "+रू " else "-रू "}" + "%,.0f".format(entry.amount),
                color = if (isCashIn) GreenCredit else RedDebit,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp
              )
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

    // Modal: Real Physical Passbook View
    if (showFullPassbookDialog && member?.passbookPhotoUri != null) {
      val dialogContext = LocalContext.current
      AlertDialog(
        onDismissRequest = { showFullPassbookDialog = false },
        containerColor = DarkSurface,
        title = {
          Column {
            Text("Real Passbook Page (वास्तविक पासबुक)", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("Verified by Cooperative Branch Admin", color = PrimaryGreenLight, fontSize = 11.sp)
          }
        },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .clip(RoundedCornerShape(8.dp))
            ) {
              Image(
                painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, member?.passbookPhotoUri)),
                contentDescription = "Real Passbook",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
              )
              Surface(
                color = Color.Black.copy(alpha = 0.85f),
                shape = RoundedCornerShape(topStart = 8.dp),
                modifier = Modifier.align(Alignment.BottomEnd)
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .clickable {
                      ImageSaveUtil.downloadAndSaveImage(dialogContext, member?.passbookPhotoUri, titlePrefix = "Passbook")
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                  Icon(Icons.Default.Download, contentDescription = "Save", tint = PrimaryGreenLight, modifier = Modifier.size(14.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Save to Gallery (डाउनलोड)", color = TextWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
              }
            }
            Text("Official physical passbook page uploaded by cooperative branch admin.", color = TextGray, fontSize = 11.sp)
          }
        },
        confirmButton = {
          Button(onClick = { showFullPassbookDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight)) {
            Text("Close")
          }
        }
      )
    }

    // Modal: Front of Citizenship Full-size View
    if (showCitizenshipFrontDialog) {
      val dialogContext = LocalContext.current
      AlertDialog(
        onDismissRequest = { showCitizenshipFrontDialog = false },
        containerColor = DarkSurface,
        title = {
          Column {
            Text("Front of Citizenship (नागरिकता अगाडि)", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("Member: ${member?.fullName} (${member?.citizenshipNo})", color = PrimaryGreenLight, fontSize = 11.sp)
          }
        },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (member?.citizenshipFrontUri != null) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(280.dp)
                  .clip(RoundedCornerShape(8.dp))
              ) {
                Image(
                  painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, member?.citizenshipFrontUri)),
                  contentDescription = "Citizenship Front",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.fillMaxSize()
                )
                Surface(
                  color = Color.Black.copy(alpha = 0.85f),
                  shape = RoundedCornerShape(topStart = 8.dp),
                  modifier = Modifier.align(Alignment.BottomEnd)
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                      .clickable {
                        ImageSaveUtil.downloadAndSaveImage(dialogContext, member?.citizenshipFrontUri, titlePrefix = "Citizenship_Front")
                      }
                      .padding(horizontal = 8.dp, vertical = 4.dp)
                  ) {
                    Icon(Icons.Default.Download, contentDescription = "Save", tint = PrimaryGreenLight, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save to Gallery (डाउनलोड)", color = TextWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                  }
                }
              }
            } else {
              Surface(color = DarkBackground, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text("No front citizenship image attached yet. Tap Upload to attach from gallery.", color = TextGray, fontSize = 12.sp)
              }
            }
            Button(
              onClick = {
                imagePickerTarget = "front"
                showSourceDialog = true
                showCitizenshipFrontDialog = false
              },
              enabled = isAccountActive,
              colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
              modifier = Modifier.fillMaxWidth()
            ) {
              Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Upload New Photo (Gallery)", fontSize = 12.sp)
            }
          }
        },
        confirmButton = {
          Button(onClick = { showCitizenshipFrontDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant)) {
            Text("Close")
          }
        }
      )
    }

    // Modal: Back of Citizenship Full-size View
    if (showCitizenshipBackDialog) {
      val dialogContext = LocalContext.current
      AlertDialog(
        onDismissRequest = { showCitizenshipBackDialog = false },
        containerColor = DarkSurface,
        title = {
          Column {
            Text("Back of Citizenship (नागरिकता पछाडि)", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("Member: ${member?.fullName} (${member?.citizenshipNo})", color = PrimaryGreenLight, fontSize = 11.sp)
          }
        },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (member?.citizenshipBackUri != null) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(280.dp)
                  .clip(RoundedCornerShape(8.dp))
              ) {
                Image(
                  painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, member?.citizenshipBackUri)),
                  contentDescription = "Citizenship Back",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.fillMaxSize()
                )
                Surface(
                  color = Color.Black.copy(alpha = 0.85f),
                  shape = RoundedCornerShape(topStart = 8.dp),
                  modifier = Modifier.align(Alignment.BottomEnd)
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                      .clickable {
                        ImageSaveUtil.downloadAndSaveImage(dialogContext, member?.citizenshipBackUri, titlePrefix = "Citizenship_Back")
                      }
                      .padding(horizontal = 8.dp, vertical = 4.dp)
                  ) {
                    Icon(Icons.Default.Download, contentDescription = "Save", tint = PrimaryGreenLight, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save to Gallery (डाउनलोड)", color = TextWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                  }
                }
              }
            } else {
              Surface(color = DarkBackground, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text("No back citizenship image attached yet. Tap Upload to attach from gallery.", color = TextGray, fontSize = 12.sp)
              }
            }
            Button(
              onClick = {
                imagePickerTarget = "back"
                showSourceDialog = true
                showCitizenshipBackDialog = false
              },
              enabled = isAccountActive,
              colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
              modifier = Modifier.fillMaxWidth()
            ) {
              Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Upload New Photo (Gallery)", fontSize = 12.sp)
            }
          }
        },
        confirmButton = {
          Button(onClick = { showCitizenshipBackDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant)) {
            Text("Close")
          }
        }
      )
    }

    // Modal: Member Picture View
    if (showProfilePhotoDialog && member?.photoUri != null) {
      val dialogContext = LocalContext.current
      AlertDialog(
        onDismissRequest = { showProfilePhotoDialog = false },
        containerColor = DarkSurface,
        title = { Text(member?.fullName ?: "Member Picture", color = TextWhite, fontWeight = FontWeight.Bold) },
        text = {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(280.dp)
              .clip(RoundedCornerShape(8.dp))
          ) {
            Image(
              painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, member?.photoUri)),
              contentDescription = "Profile Picture",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize()
            )
            Surface(
              color = Color.Black.copy(alpha = 0.85f),
              shape = RoundedCornerShape(topStart = 8.dp),
              modifier = Modifier.align(Alignment.BottomEnd)
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .clickable {
                    ImageSaveUtil.downloadAndSaveImage(dialogContext, member?.photoUri, titlePrefix = "Member_Profile")
                  }
                  .padding(horizontal = 8.dp, vertical = 4.dp)
              ) {
                Icon(Icons.Default.Download, contentDescription = "Save", tint = PrimaryGreenLight, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Save to Gallery (डाउनलोड)", color = TextWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
        },
        confirmButton = {
          Button(onClick = { showProfilePhotoDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight)) {
            Text("Close")
          }
        }
      )
    }
  }
}

// -------------------------------------------------------------
// HELPER COMPOSABLES FOR HAND-DRAWN SPECIFICATION
// -------------------------------------------------------------
@Composable
fun HandwrittenDetailItem(label: String, value: String, isHighlight: Boolean = false) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Text(text = label, color = TextGray, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    Text(
      text = value,
      color = if (isHighlight) PrimaryGreenLight else TextWhite,
      fontSize = 11.5.sp,
      fontWeight = FontWeight.Bold,
      maxLines = 2
    )
  }
}

@Composable
fun HandwrittenVerticalItem(label: String, value: String, isHighlight: Boolean = false) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Text(text = label, color = TextGray, fontSize = 9.5.sp, fontWeight = FontWeight.Medium)
    Text(
      text = value,
      color = if (isHighlight) GreenCredit else TextWhite,
      fontSize = 11.sp,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center
    )
  }
}

@Composable
fun CitizenshipBoxCard(
  title: String,
  nepaliTitle: String,
  imageUri: String?,
  modifier: Modifier = Modifier,
  uploadEnabled: Boolean = true,
  onView: () -> Unit,
  onUpload: () -> Unit
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = DarkBackground),
    shape = RoundedCornerShape(10.dp),
    modifier = modifier.border(1.dp, if (imageUri != null) PrimaryGreenLight else DarkSurfaceVariant, RoundedCornerShape(10.dp))
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Text(title, color = TextWhite, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
      Text(nepaliTitle, color = PrimaryGreenLight, fontSize = 9.sp, textAlign = TextAlign.Center)

      if (imageUri != null) {
        val boxContext = LocalContext.current
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable { onView() }
        ) {
          Image(
            painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, imageUri)),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
          )
          Surface(
            color = Color.Black.copy(alpha = 0.8f),
            shape = RoundedCornerShape(topStart = 4.dp),
            modifier = Modifier.align(Alignment.BottomEnd)
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .clickable {
                  ImageSaveUtil.downloadAndSaveImage(boxContext, imageUri, titlePrefix = title)
                }
                .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
              Icon(Icons.Default.Download, contentDescription = "Save", tint = PrimaryGreenLight, modifier = Modifier.size(12.dp))
              Spacer(modifier = Modifier.width(2.dp))
              Text("Save", color = TextWhite, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      } else {
        Surface(
          color = DarkSurface,
          shape = RoundedCornerShape(6.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(65.dp)
            .clickable(enabled = uploadEnabled) { onUpload() }
        ) {
          Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
          ) {
            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = TextGray, modifier = Modifier.size(20.dp))
            Text("Attach Photo", color = TextGray, fontSize = 8.5.sp)
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        TextButton(
          onClick = { if (imageUri != null) onView() else if (uploadEnabled) onUpload() },
          enabled = imageUri != null || uploadEnabled,
          contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
          modifier = Modifier.height(24.dp)
        ) {
          Text(if (imageUri != null) "View Full" else "Attach", fontSize = 9.5.sp, color = PrimaryGreenLight, fontWeight = FontWeight.Bold)
        }
        IconButton(onClick = { onUpload() }, enabled = uploadEnabled, modifier = Modifier.size(24.dp)) {
          Icon(Icons.Default.Edit, contentDescription = "Change", tint = TextGray, modifier = Modifier.size(13.dp))
        }
      }
    }
  }
}

// -------------------------------------------------------------
// MEMBER BROADCAST NOTICES SCREEN
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberNoticesScreen(viewModel: CoopViewModel) {
  BackHandler { viewModel.navigateTo(Screen.MemberHome) }
  val notices by viewModel.allNotices.collectAsStateWithLifecycle()

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Cooperative Notices (सूचना पाटी)", color = TextWhite, fontWeight = FontWeight.Bold) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateTo(Screen.MemberHome) }) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextWhite)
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
              Text(text = notice.title, color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)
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
            }
            Text(text = notice.content, color = TextGray, fontSize = 13.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(text = "जारीकर्ता: ${notice.publishedBy}", color = PrimaryGreenLight, fontSize = 11.sp)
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
  }
}

// -------------------------------------------------------------
// MEMBER PROFILE SCREEN
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberProfileTab(viewModel: CoopViewModel) {
  BackHandler { viewModel.navigateTo(Screen.MemberHome) }
  val isDarkMode by viewModel.isDarkMode.collectAsState()
  val member by viewModel.currentMember.collectAsStateWithLifecycle()
  var viewingPhotoUri by remember { mutableStateOf<String?>(null) }
  var viewingPhotoTitle by remember { mutableStateOf("Photo") }
  var showLogoutConfirmDialog by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Member Profile & KYC", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text("Sana Kishan Digital App", color = PrimaryGreenLight, fontSize = 11.sp)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateTo(Screen.MemberHome) }) {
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
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Three Pillars Banner
      Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, PrimaryGreenLight.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
      ) {
        Row(
          modifier = Modifier.padding(12.dp).fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("शेयर (Share)", color = Color(0xFFFFD54F), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("रू %,.0f".format(member?.shareBalance ?: 10000.0), color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
          }
          Text("/", color = TextGray, fontSize = 16.sp)
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("बचत (Savings)", color = GreenCredit, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("रू %,.0f".format(member?.totalSavings ?: 25000.0), color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
          }
          Text("/", color = TextGray, fontSize = 16.sp)
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("ऋण (Loan)", color = RedDebit, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("रू %,.0f".format(member?.activeLoan ?: 50000.0), color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
          }
        }
      }

      // Member Detail Card (Handwritten Spec)
      Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Member's Detail's :", color = TextWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            // Left Column
            Column(modifier = Modifier.weight(1.3f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row {
                Text("Name -> ", color = TextGray, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                Text(member?.fullName ?: "धुपेन्द्र कुमार साह", color = TextWhite, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
              }
              Row {
                Text("Address -> ", color = TextGray, fontSize = 11.sp)
                Text(member?.address ?: "फेटा-०१, बारा", color = TextWhite, fontSize = 11.sp)
              }
              Row {
                Text("SFACL Digital Id -> ", color = TextGray, fontSize = 10.5.sp)
                Text(member?.sfaclDigitalId ?: "SFACL-DIG-2083-001", color = PrimaryGreenLight, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
              }
              Row {
                Text("Citizenship NO -> ", color = TextGray, fontSize = 10.5.sp)
                Text(member?.citizenshipNo ?: "१२-०१-७८-०४८२१", color = TextWhite, fontSize = 10.5.sp)
              }
              Row {
                Text("Contact No -> ", color = TextGray, fontSize = 11.sp)
                Text(member?.mobile ?: "9812345678", color = TextWhite, fontSize = 11.sp)
              }
              Row {
                Text("Guardian Name -> ", color = TextGray, fontSize = 11.sp)
                Text(member?.guardianName ?: "राम शरण साह (पिता)", color = TextWhite, fontSize = 11.sp)
              }
            }

            // Right Column
            Column(
              modifier = Modifier.weight(1f),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(70.dp)
                  .clip(CircleShape)
                  .border(2.dp, PrimaryGreenLight, CircleShape)
                  .background(DarkBackground)
                  .clickable {
                    member?.photoUri?.let {
                      viewingPhotoUri = it
                      viewingPhotoTitle = "Member Profile Picture"
                    }
                  },
                contentAlignment = Alignment.Center
              ) {
                if (member?.photoUri != null) {
                  Image(
                    painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, member?.photoUri)),
                    contentDescription = "Picture",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                  )
                } else {
                  SanaKishanLogo(size = 56.dp)
                }
              }
              Text("Picture", color = TextGray, fontSize = 10.sp)

              Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("समूह नं -> ${member?.groupNumber ?: "समूह नं. ०५"}", color = TextWhite, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                Text("खाता नं -> ${member?.accountNumber ?: "०१-०२-००४५"}", color = PrimaryGreenLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("खाता सञ्चालन मिति -> ${member?.accountOpenDate ?: "२०८०/०४/१५"}", color = TextGray, fontSize = 9.sp)
              }
            }
          }

          Divider(color = DarkSurfaceVariant)

          // Citizenship Boxes
          Text("Citizenship Documents:", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Front
            Card(
              colors = CardDefaults.cardColors(containerColor = DarkBackground),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.weight(1f).border(1.dp, if (member?.citizenshipFrontUri != null) PrimaryGreenLight else DarkSurfaceVariant, RoundedCornerShape(10.dp))
            ) {
              Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Front of citizenship", color = TextWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                if (member?.citizenshipFrontUri != null) {
                  Image(
                    painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, member?.citizenshipFrontUri)),
                    contentDescription = "Front of citizenship",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(6.dp)).clickable {
                      viewingPhotoUri = member?.citizenshipFrontUri
                      viewingPhotoTitle = "Front of Citizenship"
                    }
                  )
                  Text("Tap to zoom", color = PrimaryGreenLight, fontSize = 9.sp)
                } else {
                  Surface(color = DarkSurface, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth().height(60.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                      Text("Front on file", color = TextGray, fontSize = 10.sp)
                    }
                  }
                }
              }
            }

            // Back
            Card(
              colors = CardDefaults.cardColors(containerColor = DarkBackground),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.weight(1f).border(1.dp, if (member?.citizenshipBackUri != null) PrimaryGreenLight else DarkSurfaceVariant, RoundedCornerShape(10.dp))
            ) {
              Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Back of citizenship", color = TextWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                if (member?.citizenshipBackUri != null) {
                  Image(
                    painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, member?.citizenshipBackUri)),
                    contentDescription = "Back of citizenship",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(6.dp)).clickable {
                      viewingPhotoUri = member?.citizenshipBackUri
                      viewingPhotoTitle = "Back of Citizenship"
                    }
                  )
                  Text("Tap to zoom", color = PrimaryGreenLight, fontSize = 9.sp)
                } else {
                  Surface(color = DarkSurface, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth().height(60.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                      Text("Back on file", color = TextGray, fontSize = 10.sp)
                    }
                  }
                }
              }
            }
          }
        }
      }

      // App Theme Switch Card for Member
      Card(colors = CardDefaults.cardColors(containerColor = DarkSurface), shape = RoundedCornerShape(16.dp)) {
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
                text = if (isDarkMode) "Switch to Light mode" else "Switch to Dark mode",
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

      Button(
        onClick = { showLogoutConfirmDialog = true },
        colors = ButtonDefaults.buttonColors(containerColor = RedDebit),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("member_profile_logout_button"),
        shape = RoundedCornerShape(12.dp)
      ) {
        Text("Logout from Account", fontWeight = FontWeight.Bold)
      }

      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(
          text = "Created by NepaSoft Tech",
          color = TextGray,
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold
        )
      }
      Spacer(modifier = Modifier.height(10.dp))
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

    // Modal to zoom and view full photo
    viewingPhotoUri?.let { uri ->
      AlertDialog(
        onDismissRequest = { viewingPhotoUri = null },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.96f),
        containerColor = DarkSurface,
        title = {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(viewingPhotoTitle, color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            IconButton(onClick = { viewingPhotoUri = null }) {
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
              contentDescription = viewingPhotoTitle,
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxWidth()
            )
          }
        },
        confirmButton = {
          Button(
            onClick = { viewingPhotoUri = null },
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight)
          ) {
            Text("Close View")
          }
        }
      )
    }
  }
}

// -------------------------------------------------------------
// NOTIFICATION CENTER SCREEN (Personal Member Account Notifications Only)
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterScreen(viewModel: CoopViewModel) {
  BackHandler { viewModel.navigateTo(Screen.MemberHome) }
  val allNotifs by viewModel.memberNotifications.collectAsStateWithLifecycle()
  // Filter out any broadcast notices so notices remain strictly in the Notices tab
  val transactionNotifs = remember(allNotifs) {
    allNotifs.filter { it.type != "Notice" && it.memberId != null }
  }

  LaunchedEffect(Unit) {
    viewModel.cleanupNotificationHistoryAsync()
  }

  LaunchedEffect(transactionNotifs) {
    if (transactionNotifs.any { !it.isRead }) {
      viewModel.markMemberNotificationsAsRead()
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Notifications (सूचना तथा कारोबार विवरण)", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("Real-time personal alerts • Auto-cleaned after 1 month", color = PrimaryGreenLight, fontSize = 11.sp)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateTo(Screen.MemberHome) }) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextWhite)
          }
        }
      )
    },
    containerColor = DarkBackground
  ) { padding ->
    if (transactionNotifs.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(padding)
          .padding(24.dp)
          .testTag("notification_center_empty_state"),
        contentAlignment = Alignment.Center
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Surface(
            shape = CircleShape,
            color = Color(0xFF1B2E1B),
            modifier = Modifier.size(64.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Default.NotificationsNone,
                contentDescription = null,
                tint = PrimaryGreenLight,
                modifier = Modifier.size(36.dp)
              )
            }
          }
          Text(
            text = "No Transaction Notifications",
            color = TextWhite,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
          )
          Text(
            text = "You will receive instant push notifications whenever a cash deposit, withdrawal, or loan update is made in your account.",
            color = TextGray,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
          )
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .padding(padding)
          .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        items(transactionNotifs, key = { it.id }) { n ->
          val isDeposit = n.type.equals("Deposit", ignoreCase = true) || n.title.contains("Deposited", ignoreCase = true)
          val isWithdraw = n.type.equals("Withdrawal", ignoreCase = true) || n.title.contains("Withdrawn", ignoreCase = true)

          Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .border(
                1.dp,
                if (isDeposit) GreenCredit.copy(alpha = 0.4f) else if (isWithdraw) RedDebit.copy(alpha = 0.4f) else DarkSurfaceVariant,
                RoundedCornerShape(12.dp)
              )
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Surface(
                    shape = CircleShape,
                    color = if (isDeposit) Color(0xFF132B13) else if (isWithdraw) Color(0xFF331616) else Color(0xFF1F241F),
                    modifier = Modifier.size(32.dp)
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = if (isDeposit) Icons.Default.ArrowDownward else if (isWithdraw) Icons.Default.ArrowUpward else Icons.Default.Notifications,
                        contentDescription = null,
                        tint = if (isDeposit) GreenCredit else if (isWithdraw) RedDebit else PrimaryGreenLight,
                        modifier = Modifier.size(16.dp)
                      )
                    }
                  }

                  Text(
                    text = n.title,
                    color = TextWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp
                  )
                }

                Surface(
                  shape = RoundedCornerShape(4.dp),
                  color = if (isDeposit) Color(0xFF132B13) else if (isWithdraw) Color(0xFF331616) else DarkSurfaceVariant
                ) {
                  Text(
                    text = if (isDeposit) "DEPOSIT" else if (isWithdraw) "WITHDRAW" else "ALERT",
                    color = if (isDeposit) GreenCredit else if (isWithdraw) RedDebit else TextGray,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                  )
                }
              }

              Text(
                text = n.message,
                color = TextWhite.copy(alpha = 0.9f),
                fontSize = 12.5.sp,
                lineHeight = 18.sp
              )

              Divider(color = DarkSurfaceVariant.copy(alpha = 0.5f))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = com.example.util.NepaliDateUtils.getFullNepaliDateTime(java.util.Date(n.timestamp)),
                  color = TextGray,
                  fontSize = 10.5.sp
                )

                Text(
                  text = "Delivered to device ✓",
                  color = PrimaryGreenLight,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Medium
                )
              }
            }
          }
        }
      }
    }
  }
}

