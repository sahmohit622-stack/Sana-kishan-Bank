package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.example.data.DayBookEntity
import com.example.data.MemberEntity
import com.example.ui.CoopViewModel
import com.example.ui.Screen
import com.example.ui.components.OfficialReceiptDialog
import com.example.ui.components.SanaKishanLogo
import com.example.ui.components.rememberFormActionController
import com.example.ui.theme.*
import com.example.util.ImagePersistenceUtil
import com.example.util.ReceiptPrintModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDepositWithdrawScreen(viewModel: CoopViewModel) {
  val members by viewModel.allMembers.collectAsStateWithLifecycle()
  val daybook by viewModel.allDayBookEntries.collectAsStateWithLifecycle()
  val settings by viewModel.coopSettings.collectAsStateWithLifecycle()

  var searchQuery by remember { mutableStateOf("") }
  var selectedMemberId by remember { mutableStateOf<Long?>(null) }
  var showDepositDialog by remember { mutableStateOf(false) }
  var showWithdrawDialog by remember { mutableStateOf(false) }
  var currentReceiptToShow by remember { mutableStateOf<ReceiptPrintModel?>(null) }
  var memberToDelete by remember { mutableStateOf<MemberEntity?>(null) }
  var historyFilter by remember { mutableStateOf("ALL") }
  val formController = rememberFormActionController()

  // Handle hardware back button
  BackHandler {
    if (selectedMemberId != null) {
      selectedMemberId = null
    } else {
      viewModel.navigateTo(Screen.AdminDashboard)
    }
  }

  val activeMember = selectedMemberId?.let { id -> members.find { it.id == id } }

  if (activeMember == null) {
    // -------------------------------------------------------------
    // STEP 2: ALL MEMBERS LIST WITH SEARCH AT TOP
    // -------------------------------------------------------------
    val filteredMembers = remember(members, searchQuery) {
      if (searchQuery.isBlank()) {
        members
      } else {
        val q = searchQuery.trim().lowercase()
        members.filter { m ->
          m.fullName.lowercase().contains(q) ||
            m.nepaliName.lowercase().contains(q) ||
            m.mobile.contains(q) ||
            m.accountNumber.lowercase().contains(q) ||
            m.sfaclDigitalId.lowercase().contains(q) ||
            m.membershipNumber.lowercase().contains(q) ||
            m.groupNumber.lowercase().contains(q) ||
            m.address.lowercase().contains(q)
        }
      }
    }

    Scaffold(
      topBar = {
        TopAppBar(
          title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              SanaKishanLogo(size = 32.dp, elevation = 2.dp)
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text(
                  text = "Deposit & Withdraw (नगद कारोबार)",
                  color = TextWhite,
                  fontWeight = FontWeight.Bold,
                  fontSize = 16.sp
                )
                Text(
                  text = "Select a member to view ledger & transact",
                  color = PrimaryGreenLight,
                  fontSize = 11.sp
                )
              }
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
          .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Search Box at the Top
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search by Name, Mobile, Account No, Digital ID...", color = TextGray, fontSize = 12.sp) },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = PrimaryGreenLight) },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { searchQuery = "" }) {
                Icon(Icons.Default.Clear, contentDescription = "Clear", tint = TextGray)
              }
            }
          },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = DarkSurface,
            unfocusedContainerColor = DarkSurface,
            focusedBorderColor = PrimaryGreenLight,
            unfocusedBorderColor = DarkSurfaceVariant
          ),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { formController.dismissKeyboardAndClearFocus() }),
          singleLine = true
        )

        // Summary Bar
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Showing ${filteredMembers.size} of ${members.size} Members",
            color = TextGray,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
          )

          Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF132B13)),
            shape = RoundedCornerShape(6.dp)
          ) {
            Text(
              text = "Tap member to Open Ledger",
              color = GreenCredit,
              fontSize = 10.5.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
          }
        }

        if (filteredMembers.isEmpty()) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f),
            contentAlignment = Alignment.Center
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(Icons.Default.PersonSearch, contentDescription = null, tint = TextGray, modifier = Modifier.size(48.dp))
              Text("No matching members found", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)
              Text("Try searching with another name, mobile, or account number", color = TextGray, fontSize = 12.sp)
            }
          }
        } else {
          LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(filteredMembers, key = { it.id }) { m ->
              Card(
                onClick = { selectedMemberId = m.id },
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
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                      modifier = Modifier.weight(1f)
                    ) {
                      if (m.photoUri != null) {
                        Image(
                          painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, m.photoUri)),
                          contentDescription = m.fullName,
                          contentScale = ContentScale.Crop,
                          modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .border(1.dp, PrimaryGreenLight, CircleShape)
                        )
                      } else {
                        Surface(shape = CircleShape, color = PrimaryGreen, modifier = Modifier.size(42.dp)) {
                          Box(contentAlignment = Alignment.Center) {
                            Text(
                              text = m.fullName.take(2).uppercase(),
                              color = TextWhite,
                              fontWeight = FontWeight.Bold,
                              fontSize = 14.sp
                            )
                          }
                        }
                      }

                      Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                          Text(
                            text = m.fullName,
                            color = TextWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp
                          )
                          if (!m.status.equals("Active", ignoreCase = true)) {
                            Surface(
                              shape = RoundedCornerShape(4.dp),
                              color = if (m.status.equals("Blocked", ignoreCase = true)) Color(0xFF331616) else Color(0xFF332014)
                            ) {
                              Text(
                                text = m.status.uppercase(),
                                color = if (m.status.equals("Blocked", ignoreCase = true)) RedDebit else Color(0xFFFF9800),
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                              )
                            }
                          }
                        }
                        Text(
                          text = "खाता नं: ${m.accountNumber.ifBlank { m.membershipNumber }} • ${m.mobile}",
                          color = TextGray,
                          fontSize = 11.sp
                        )
                        Text(
                          text = "ID: ${m.sfaclDigitalId} • ${m.groupNumber}",
                          color = PrimaryGreenLight,
                          fontSize = 10.5.sp
                        )
                      }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                      Text(
                        text = "रू %,.0f".format(m.totalSavings),
                        color = GreenCredit,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                      )
                      Text(
                        text = "बचत मौज्दात",
                        color = TextGray,
                        fontSize = 10.sp
                      )
                      Spacer(modifier = Modifier.height(2.dp))
                      Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                          text = "Open",
                          color = Color(0xFFFFB74D),
                          fontSize = 11.sp,
                          fontWeight = FontWeight.Bold
                        )
                        Icon(
                          Icons.Default.ChevronRight,
                          contentDescription = "Open Account",
                          tint = Color(0xFFFFB74D),
                          modifier = Modifier.size(16.dp)
                        )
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
    }
  } else {
    // -------------------------------------------------------------
    // STEP 3: MEMBER ACCOUNT LEDGER & ALL TRANSACTION HISTORY
    // WITH DOWNSIDE LEFT DEPOSIT & RIGHT WITHDRAW ICONS
    // -------------------------------------------------------------
    val memberTransactions = remember(daybook, activeMember.id, activeMember.fullName) {
      daybook
        .filter { it.memberId == activeMember.id || it.memberName == activeMember.fullName }
        .sortedByDescending { it.timestamp }
    }

    val filteredTransactions = remember(memberTransactions, historyFilter) {
      when (historyFilter) {
        "CASH_IN" -> memberTransactions.filter { it.entryType == "CASH_IN" }
        "CASH_OUT" -> memberTransactions.filter { it.entryType == "CASH_OUT" }
        else -> memberTransactions
      }
    }

    Scaffold(
      topBar = {
        TopAppBar(
          title = {
            Column {
              Text(
                text = activeMember.fullName,
                color = TextWhite,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
              )
              Text(
                text = "खाता नं: ${activeMember.accountNumber.ifBlank { activeMember.membershipNumber }} • ID: ${activeMember.sfaclDigitalId}",
                color = PrimaryGreenLight,
                fontSize = 11.sp
              )
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
          navigationIcon = {
            IconButton(onClick = { selectedMemberId = null }) {
              Icon(Icons.Default.ArrowBack, contentDescription = "Back to Members", tint = TextWhite)
            }
          },
          actions = {
            IconButton(onClick = { selectedMemberId = null }) {
              Icon(Icons.Default.Search, contentDescription = "Search other member", tint = TextWhite)
            }
          }
        )
      },
      // -------------------------------------------------------------
      // DOWNSIDE (BOTTOM BAR):
      // Left side: Deposit Cash icon & button
      // Right side: Withdraw Cash icon & button
      // -------------------------------------------------------------
      bottomBar = {
        Surface(
          color = DarkSurface,
          tonalElevation = 8.dp,
          shadowElevation = 8.dp,
          modifier = Modifier.fillMaxWidth()
        ) {
          val isAccountActive = activeMember.status.equals("Active", ignoreCase = true)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .navigationBarsPadding()
              .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            // LEFT SIDE: DEPOSIT CASH (+ जम्मा)
            Button(
              onClick = { showDepositDialog = true },
              enabled = isAccountActive,
              colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryGreenLight,
                disabledContainerColor = DarkSurfaceVariant,
                disabledContentColor = TextGray
              ),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .weight(1f)
                .height(52.dp)
            ) {
              Icon(
                imageVector = Icons.Default.AddCircle,
                contentDescription = "Deposit Cash",
                tint = if (isAccountActive) TextWhite else TextGray,
                modifier = Modifier.size(22.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Column(horizontalAlignment = Alignment.Start) {
                Text(
                  text = "Deposit Cash",
                  color = if (isAccountActive) TextWhite else TextGray,
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 12.5.sp
                )
                Text(
                  text = if (isAccountActive) "नगद जम्मा (+)" else "${activeMember.status} • Blocked",
                  color = if (isAccountActive) TextWhite.copy(alpha = 0.9f) else TextGray,
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.Medium
                )
              }
            }

            // RIGHT SIDE: WITHDRAW CASH (- भुक्तानी)
            Button(
              onClick = { showWithdrawDialog = true },
              enabled = isAccountActive,
              colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFE65100),
                disabledContainerColor = DarkSurfaceVariant,
                disabledContentColor = TextGray
              ),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .weight(1f)
                .height(52.dp)
            ) {
              Icon(
                imageVector = Icons.Default.RemoveCircle,
                contentDescription = "Withdraw Cash",
                tint = if (isAccountActive) TextWhite else TextGray,
                modifier = Modifier.size(22.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Column(horizontalAlignment = Alignment.Start) {
                Text(
                  text = "Withdraw Cash",
                  color = if (isAccountActive) TextWhite else TextGray,
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 12.5.sp
                )
                Text(
                  text = if (isAccountActive) "नगद भुक्तानी (-)" else "${activeMember.status} • Blocked",
                  color = if (isAccountActive) TextWhite.copy(alpha = 0.9f) else TextGray,
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.Medium
                )
              }
            }
          }
        }
      },
      containerColor = DarkBackground
    ) { padding ->
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .padding(padding)
          .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Member Detail & KYC Card
        item {
          if (!activeMember.status.equals("Active", ignoreCase = true)) {
            Card(
              colors = CardDefaults.cardColors(
                containerColor = if (activeMember.status.equals("Blocked", ignoreCase = true)) Color(0xFF331616) else Color(0xFF332014)
              ),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(
                  imageVector = if (activeMember.status.equals("Blocked", ignoreCase = true)) Icons.Default.Block else Icons.Default.PauseCircleOutline,
                  contentDescription = null,
                  tint = if (activeMember.status.equals("Blocked", ignoreCase = true)) RedDebit else Color(0xFFFF9800)
                )
                Text(
                  text = "Account ${activeMember.status}: Deposits, withdrawals, and loans are blocked until reactivated in Members Directory.",
                  color = TextWhite,
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.SemiBold
                )
              }
            }
          }
          Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                if (activeMember.photoUri != null) {
                  Image(
                    painter = rememberAsyncImagePainter(model = ImagePersistenceUtil.getDisplayableImage(LocalContext.current, activeMember.photoUri)),
                    contentDescription = activeMember.fullName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                      .size(54.dp)
                      .clip(CircleShape)
                      .border(1.5.dp, PrimaryGreenLight, CircleShape)
                  )
                } else {
                  Surface(shape = CircleShape, color = PrimaryGreen, modifier = Modifier.size(54.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                      Text(
                        text = activeMember.fullName.take(2).uppercase(),
                        color = TextWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                      )
                    }
                  }
                }

                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                  ) {
                    Text(
                      text = activeMember.fullName,
                      color = TextWhite,
                      fontWeight = FontWeight.ExtraBold,
                      fontSize = 16.sp
                    )
                    OutlinedButton(
                      onClick = { memberToDelete = activeMember },
                      colors = ButtonDefaults.outlinedButtonColors(contentColor = RedDebit),
                      shape = RoundedCornerShape(6.dp),
                      contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                      modifier = Modifier.height(28.dp)
                    ) {
                      Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Member", tint = RedDebit, modifier = Modifier.size(13.dp))
                      Spacer(modifier = Modifier.width(3.dp))
                      Text("Delete", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = RedDebit)
                    }
                  }
                  Text(
                    text = "मोबाइल: ${activeMember.mobile} • ${activeMember.address}",
                    color = TextGray,
                    fontSize = 11.5.sp
                  )
                  Text(
                    text = "संरक्षक: ${activeMember.guardianName.ifBlank { "N/A" }} • नागरिकता: ${activeMember.citizenshipNo.ifBlank { "N/A" }}",
                    color = TextGray,
                    fontSize = 11.sp
                  )
                  Text(
                    text = "${activeMember.groupNumber} • सञ्चालन मिति: ${activeMember.accountOpenDate}",
                    color = PrimaryGreenLight,
                    fontSize = 10.5.sp
                  )
                }
              }
            }
          }
        }

        // Three Pillars Live Balances Banner
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF132B13)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, PrimaryGreenLight.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
          ) {
            Row(
              modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceEvenly,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("बचत (Savings)", color = GreenCredit, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = "रू %,.0f".format(activeMember.totalSavings),
                  color = TextWhite,
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 16.sp
                )
              }

              Text("|", color = TextGray.copy(alpha = 0.5f), fontSize = 16.sp)

              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("शेयर (Share)", color = Color(0xFFFFD54F), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = "रू %,.0f".format(activeMember.shareBalance),
                  color = TextWhite,
                  fontWeight = FontWeight.Bold,
                  fontSize = 14.sp
                )
              }

              Text("|", color = TextGray.copy(alpha = 0.5f), fontSize = 16.sp)

              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ऋण (Loan)", color = RedDebit, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = "रू %,.0f".format(activeMember.activeLoan),
                  color = TextWhite,
                  fontWeight = FontWeight.Bold,
                  fontSize = 14.sp
                )
              }
            }
          }
        }

        // Transaction History Header and Filter Chips
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Transaction History (कारोबार इतिहास)",
              color = TextWhite,
              fontWeight = FontWeight.Bold,
              fontSize = 14.sp
            )

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              FilterChip(
                selected = historyFilter == "ALL",
                onClick = { historyFilter = "ALL" },
                label = { Text("All (${memberTransactions.size})", fontSize = 10.sp) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = PrimaryGreenLight,
                  selectedLabelColor = TextWhite
                )
              )
              FilterChip(
                selected = historyFilter == "CASH_IN",
                onClick = { historyFilter = "CASH_IN" },
                label = { Text("+ जम्मा", fontSize = 10.sp) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = GreenCredit,
                  selectedLabelColor = TextWhite
                )
              )
              FilterChip(
                selected = historyFilter == "CASH_OUT",
                onClick = { historyFilter = "CASH_OUT" },
                label = { Text("- भुक्तानी", fontSize = 10.sp) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = Color(0xFFE65100),
                  selectedLabelColor = TextWhite
                )
              )
            }
          }
        }

        if (filteredTransactions.isEmpty()) {
          item {
            Card(
              colors = CardDefaults.cardColors(containerColor = DarkSurface),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = TextGray, modifier = Modifier.size(36.dp))
                Text(
                  text = "कुनै कारोबार भेटिएन (No Transactions Found)",
                  color = TextWhite,
                  fontWeight = FontWeight.Bold,
                  fontSize = 13.sp
                )
                Text(
                  text = "Use the Deposit or Withdraw buttons below to add or remove money.",
                  color = TextGray,
                  fontSize = 11.sp,
                  textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
              }
            }
          }
        } else {
          items(filteredTransactions, key = { it.id }) { txn ->
            val isCashIn = txn.entryType == "CASH_IN"

            Card(
              colors = CardDefaults.cardColors(containerColor = DarkSurface),
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier
                  .padding(horizontal = 10.dp, vertical = 6.dp)
                  .fillMaxWidth(),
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
                      Text(
                        text = txn.category,
                        color = TextWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(
                        text = "(${txn.voucherNo})",
                        color = PrimaryGreenLight,
                        fontSize = 9.5.sp
                      )
                    }
                    Text(
                      text = txn.particulars,
                      color = TextGray,
                      fontSize = 10.sp
                    )
                    Text(
                      text = txn.date,
                      color = TextGray.copy(alpha = 0.7f),
                      fontSize = 9.5.sp
                    )
                  }
                }

                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    text = "${if (isCashIn) "+रू " else "-रू "}" + "%,.0f".format(txn.amount),
                    color = if (isCashIn) GreenCredit else RedDebit,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp
                  )

                  OutlinedButton(
                    onClick = {
                      currentReceiptToShow = ReceiptPrintModel(
                        receiptNo = txn.voucherNo,
                        date = txn.date,
                        type = if (isCashIn) "नगद जम्मा रसिद (Cash Deposit Receipt)" else "नगद भुक्तानी रसिद (Cash Withdrawal Receipt)",
                        memberName = activeMember.fullName,
                        membershipNo = activeMember.membershipNumber,
                        mobile = activeMember.mobile,
                        address = "${activeMember.address}, Bara",
                        amount = txn.amount,
                        particulars = "${txn.category}: ${txn.particulars}",
                        presidentName = settings?.presidentName ?: "Dhupendra Sah",
                        treasurerName = settings?.treasurerName ?: "",
                        coopName = settings?.coopName ?: "साना किसान कृषि सहकारी संस्था लि.",
                        coopAddress = settings?.coopAddress ?: "फेटा-०१, बारा, नेपाल",
                        contactInfo = settings?.contactNumber ?: "9845311121 / 9804200591",
                        regNo = settings?.registrationNumber ?: "142/065/066",
                        receivedBy = txn.recordedBy
                      )
                    },
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 1.dp),
                    modifier = Modifier.height(26.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryGreenLight)
                  ) {
                    Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(11.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("रसिद (Receipt)", fontSize = 9.5.sp)
                  }
                }
              }
            }
          }
        }

        item {
          Spacer(modifier = Modifier.height(10.dp))
        }
      }
    }

    // Deposit Cash Dialog
    if (showDepositDialog) {
      AdminDepositCashDialog(
        members = members,
        initialMemberId = activeMember.id,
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

    // Withdraw Cash Dialog
    if (showWithdrawDialog) {
      AdminWithdrawCashDialog(
        members = members,
        initialMemberId = activeMember.id,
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

    // Instant Receipt Dialog
    currentReceiptToShow?.let { receipt ->
      OfficialReceiptDialog(
        receipt = receipt,
        onDismiss = { currentReceiptToShow = null }
      )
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
              selectedMemberId = null
            } else {
              onError(msg)
            }
          }
        }
      )
    }
  }
}
