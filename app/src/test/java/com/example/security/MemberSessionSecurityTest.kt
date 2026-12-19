package com.example.security

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import com.example.ui.CoopViewModel
import com.example.ui.screens.LoginSelectionScreen
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

class MutableSessionClock(
  var wallMs: Long = 1_700_000_000_000L,
  var monoMs: Long = 10_000L
) : SessionClock {
  override fun wallTimeMs(): Long = wallMs
  override fun monotonicTimeMs(): Long = monoMs

  fun advanceBoth(deltaMs: Long) {
    wallMs += deltaMs
    monoMs += deltaMs
  }
}

class FakeServerMemberSessionBackend(
  private val serverClock: MutableSessionClock
) : MemberSessionBackend {

  data class ServerSessionEntry(
    val sessionId: String,
    val tokenHash: String,
    val memberId: Long,
    val role: String,
    val createdAtMs: Long,
    val expiresAtMs: Long,
    var revoked: Boolean = false
  )

  val sessions = mutableMapOf<String, ServerSessionEntry>()
  var networkOnline: Boolean = true

  override suspend fun createServerSession(
    sessionId: String,
    tokenHash: String,
    memberId: Long,
    role: String,
    durationMs: Long,
    fallbackNowMs: Long
  ): BackendCreateResult {
    if (role != "MEMBER" || memberId <= 0L) {
      return BackendCreateResult.Rejected("Only MEMBER accounts allowed")
    }
    val createdAt = serverClock.wallMs
    val expiresAt = createdAt + MEMBER_SESSION_DURATION_MS
    sessions[sessionId] = ServerSessionEntry(
      sessionId = sessionId,
      tokenHash = tokenHash,
      memberId = memberId,
      role = role,
      createdAtMs = createdAt,
      expiresAtMs = expiresAt,
      revoked = false
    )
    return BackendCreateResult.Created(
      createdAtServerMs = createdAt,
      expiresAtServerMs = expiresAt,
      anchoredByServer = true
    )
  }

  override suspend fun validateServerSession(
    sessionId: String,
    tokenHash: String
  ): BackendValidationResult {
    if (!networkOnline) {
      return BackendValidationResult.NetworkUnavailable("Offline")
    }
    val entry = sessions[sessionId]
      ?: return BackendValidationResult.Invalid("Session not found")
    if (entry.revoked) {
      return BackendValidationResult.Revoked("Session revoked")
    }
    if (entry.role != "MEMBER") {
      return BackendValidationResult.Invalid("Invalid role")
    }
    val matches = MessageDigest.isEqual(
      entry.tokenHash.toByteArray(StandardCharsets.UTF_8),
      tokenHash.toByteArray(StandardCharsets.UTF_8)
    )
    if (!matches) {
      return BackendValidationResult.Invalid("Invalid token")
    }
    val serverNow = serverClock.wallMs
    if (serverNow >= entry.expiresAtMs) {
      entry.revoked = true
      return BackendValidationResult.Expired(serverNow, entry.expiresAtMs)
    }
    return BackendValidationResult.Valid(
      memberId = entry.memberId,
      role = entry.role,
      serverNowMs = serverNow,
      createdAtServerMs = entry.createdAtMs,
      expiresAtServerMs = entry.expiresAtMs
    )
  }

  override suspend fun revokeServerSession(sessionId: String) {
    sessions[sessionId]?.revoked = true
  }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MemberSessionSecurityTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var db: AppDatabase
  private lateinit var dao: CoopDao
  private lateinit var serverClock: MutableSessionClock
  private lateinit var deviceClock: MutableSessionClock
  private lateinit var backend: FakeServerMemberSessionBackend
  private lateinit var storage: MemberSessionStorage
  private lateinit var manager: MemberSessionManager

  @Before
  fun setup() = runTest {
    context = ApplicationProvider.getApplicationContext()
    if (FirebaseApp.getApps(context).isEmpty()) {
      FirebaseApp.initializeApp(
        context,
        FirebaseOptions.Builder()
          .setApplicationId("1:1234567890:android:test")
          .setApiKey("AIzaSyTestKeyForUnitTestsOnly1234567")
          .setProjectId("test-project")
          .build()
      )
    }
    db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    dao = db.coopDao()

    // Seed Member A (id=10) and Member B (id=20)
    dao.insertMember(
      MemberEntity(
        id = 10L,
        membershipNumber = "SKS-2083-010",
        fullName = "Sita Kumari",
        citizenshipNo = "123-456",
        mobile = "9811111111",
        address = "Pheta-01",
        status = "Active"
      )
    )
    dao.insertUser(
      UserEntity(
        id = 10L,
        username = "9811111111",
        passwordHash = "pin9988",
        role = "MEMBER",
        memberId = 10L,
        fullName = "Sita Kumari",
        status = "Active"
      )
    )
    dao.insertMember(
      MemberEntity(
        id = 20L,
        membershipNumber = "SKS-2083-020",
        fullName = "Ram Yadav",
        citizenshipNo = "654-321",
        mobile = "9822222222",
        address = "Pheta-02",
        status = "Active"
      )
    )
    dao.insertUser(
      UserEntity(
        id = 20L,
        username = "9822222222",
        passwordHash = "pin4455",
        role = "MEMBER",
        memberId = 20L,
        fullName = "Ram Yadav",
        status = "Active"
      )
    )

    serverClock = MutableSessionClock(wallMs = 1_700_000_000_000L, monoMs = 50_000L)
    deviceClock = MutableSessionClock(wallMs = 1_700_000_000_000L, monoMs = 50_000L)
    backend = FakeServerMemberSessionBackend(serverClock)
    storage = MemberSessionStorage(context, JvmFallbackAesSessionCipher())
    storage.clearSession()
    manager = MemberSessionManager(storage, backend, dao, deviceClock)
  }

  @After
  fun tearDown() {
    storage.clearSession()
    db.close()
  }

  @Test
  fun test_1_to_6_member_session_creation_persistence_and_no_credentials_stored() = runTest {
    val session = manager.createSessionForMember(memberId = 10L, role = "MEMBER")
    assertTrue(session.sessionToken.length >= 32)
    assertEquals(MEMBER_SESSION_DURATION_MS, session.expiresAtServerMs - session.createdAtServerMs)

    // Verify username & password are NEVER stored in SharedPreferences (raw or encrypted)
    val prefs = context.getSharedPreferences(MemberSessionStorage.PREFS_NAME, Context.MODE_PRIVATE)
    val allEntries = prefs.all
    assertEquals(1, allEntries.size)
    val rawStoredString = allEntries.values.first().toString()
    assertFalse("Raw token must be encrypted", rawStoredString.contains(session.sessionToken))
    assertFalse("Username must never be stored", rawStoredString.contains("9811111111"))
    assertFalse("Password must never be stored", rawStoredString.contains("pin9988"))

    // Verify decrypted metadata contains zero username/password
    val reloaded = storage.getSession()!!
    assertEquals(10L, reloaded.memberId)
    assertEquals("MEMBER", reloaded.role)
    assertEquals(session.sessionToken, reloaded.sessionToken)

    // Simulate app close/reopen & device reboot (monotonic clock reset to 100ms)
    deviceClock.monoMs = 100L
    serverClock.wallMs += 3L * 24L * 60L * 60L * 1000L // +3 days
    deviceClock.wallMs = serverClock.wallMs

    val newManagerAfterRestart = MemberSessionManager(storage, backend, dao, deviceClock)
    val res = newManagerAfterRestart.validateStoredSession()
    assertTrue(res is SessionValidationResult.Valid)

    // Verify fixed expiry: NO sliding extension on validation at Day 3
    val validRes = res as SessionValidationResult.Valid
    assertEquals(session.createdAtServerMs + MEMBER_SESSION_DURATION_MS, validRes.session.expiresAtServerMs)
  }

  @Test
  fun test_7_and_8_exact_168_hour_expiry_and_active_use_detection() = runTest {
    val session = manager.createSessionForMember(memberId = 10L, role = "MEMBER")

    // At 167h 59m 59s -> STILL VALID
    val almost7Days = MEMBER_SESSION_DURATION_MS - 1_000L
    serverClock.advanceBoth(almost7Days)
    deviceClock.advanceBoth(almost7Days)
    val validJustBefore = manager.validateStoredSession()
    assertTrue(validJustBefore is SessionValidationResult.Valid)
    assertFalse(manager.isLocallyExpiredOrMissing())

    // Advance 1 more second -> exact 168 hours reached!
    serverClock.advanceBoth(1_000L)
    deviceClock.advanceBoth(1_000L)
    assertTrue(manager.isLocallyExpiredOrMissing())
    val expiredResult = manager.validateStoredSession()
    assertTrue(expiredResult is SessionValidationResult.Expired)

    // Token must be wiped locally and marked revoked on server
    assertNull(storage.getSession())
    assertTrue(backend.sessions[session.sessionId]!!.revoked)
  }

  @Test
  fun test_9_device_clock_rollback_cannot_bypass_168_hour_expiration() = runTest {
    manager.createSessionForMember(memberId = 10L, role = "MEMBER")

    // Advance true server time past 7 days
    serverClock.advanceBoth(MEMBER_SESSION_DURATION_MS + 60_000L)
    // User turns device clock BACKWARD 30 days to try to bypass expiry!
    deviceClock.wallMs -= 30L * 24L * 60L * 60L * 1000L

    // Online server validation MUST reject using trusted server time
    val onlineCheck = manager.validateStoredSession()
    assertTrue("Trusted server time must reject expired session despite device clock rollback", onlineCheck is SessionValidationResult.Expired)
  }

  @Test
  fun test_9b_offline_clock_rollback_cannot_bypass_expiration() = runTest {
    manager.createSessionForMember(memberId = 10L, role = "MEMBER")
    // Disconnect network and roll device clock backward 10 days
    backend.networkOnline = false
    deviceClock.wallMs -= 10L * 24L * 60L * 60L * 1000L

    val offlineTamperResult = manager.validateStoredSession()
    assertFalse("Tampered offline clock must NOT validate", offlineTamperResult is SessionValidationResult.Valid)
  }

  @Test
  fun test_10_and_11_manual_logout_revokes_and_prevents_token_reuse() = runTest {
    val session = manager.createSessionForMember(memberId = 10L, role = "MEMBER")
    manager.revokeCurrentSession()

    assertFalse(manager.hasStoredSession())
    assertTrue(backend.sessions[session.sessionId]!!.revoked)

    // Attempt to replay the old stolen token
    storage.saveSession(session)
    val replayResult = manager.validateStoredSession()
    assertTrue("Revoked token replay must be rejected", replayResult is SessionValidationResult.Revoked)
    assertFalse(manager.hasStoredSession())
  }

  @Test
  fun test_12_relogin_after_expiration_creates_fresh_7_day_session() = runTest {
    val firstSession = manager.createSessionForMember(memberId = 10L, role = "MEMBER")
    serverClock.advanceBoth(MEMBER_SESSION_DURATION_MS + 5_000L)
    deviceClock.advanceBoth(MEMBER_SESSION_DURATION_MS + 5_000L)

    assertTrue(manager.validateStoredSession() is SessionValidationResult.Expired)

    val secondSession = manager.createSessionForMember(memberId = 10L, role = "MEMBER")
    assertNotEquals(firstSession.sessionId, secondSession.sessionId)
    assertNotEquals(firstSession.sessionToken, secondSession.sessionToken)
    assertTrue(manager.validateStoredSession() is SessionValidationResult.Valid)
  }

  @Test
  fun test_multi_member_isolation_on_logout() = runTest {
    val sessionA = manager.createSessionForMember(memberId = 10L, role = "MEMBER")
    // Simulate Member B on another session storage
    val storageB = MemberSessionStorage(context, JvmFallbackAesSessionCipher())
    // Note: testing backend multi-member isolation directly:
    val tokenB = SessionTokenCrypto.generateSecureToken()
    backend.createServerSession(
      sessionId = "msess_member_b",
      tokenHash = SessionTokenCrypto.sha256Hex(tokenB),
      memberId = 20L,
      role = "MEMBER",
      durationMs = MEMBER_SESSION_DURATION_MS,
      fallbackNowMs = serverClock.wallMs
    )

    // Member A logs out
    manager.revokeCurrentSession()
    assertTrue(backend.sessions[sessionA.sessionId]!!.revoked)
    assertFalse("Member B's server session must remain active", backend.sessions["msess_member_b"]!!.revoked)
    val checkB = backend.validateServerSession("msess_member_b", SessionTokenCrypto.sha256Hex(tokenB))
    assertTrue(checkB is BackendValidationResult.Valid)
  }

  @Test
  fun test_13_admin_accounts_never_receive_member_persistent_sessions() = runTest {
    var threwForAdmin = false
    try {
      manager.createSessionForMember(memberId = 1L, role = "SUPER_ADMIN")
    } catch (e: IllegalArgumentException) {
      threwForAdmin = true
    }
    assertTrue("Admin role must be strictly refused 7-day member sessions", threwForAdmin)

    val backendAdminCheck = backend.createServerSession(
      sessionId = "admin_attempt",
      tokenHash = "hash",
      memberId = 1L,
      role = "SUPER_ADMIN",
      durationMs = MEMBER_SESSION_DURATION_MS,
      fallbackNowMs = serverClock.wallMs
    )
    assertTrue(backendAdminCheck is BackendCreateResult.Rejected)
  }

  @Test
  fun test_login_screen_ui_removes_tab_and_places_staff_admin_link_at_bottom() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val vm = CoopViewModel(app)

    composeTestRule.setContent {
      com.example.ui.theme.MyApplicationTheme {
        LoginSelectionScreen(viewModel = vm)
      }
    }
    composeTestRule.waitForIdle()

    // Old side-by-side top tab buttons are gone; Member Login is default
    composeTestRule.onAllNodesWithText("Member Login").assertCountEquals(0)
    composeTestRule.onAllNodesWithText("Staff / Admin").assertCountEquals(0)
    composeTestRule.onNodeWithTag("member_username_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("member_password_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("member_login_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("256-Bit Encrypted • Cooperative Banking").performScrollTo().assertIsDisplayed()

    // Staff / Admin Login clickable link is at bottom
    composeTestRule.onNodeWithTag("staff_admin_login_link").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    // Staff / Admin Login screen opens with Admin fields and Back to Member Login button
    composeTestRule.onNodeWithTag("admin_username_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_password_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_login_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("back_to_member_login_button").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    // Returns to Member Login screen cleanly
    composeTestRule.onNodeWithTag("member_login_button").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun test_session_expired_dialog_and_protected_navigation_guard() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val vm = CoopViewModel(app)
    vm.memberSessionManager = manager

    // Unauthenticated navigation to protected Member screen must be blocked
    vm.navigateTo(com.example.ui.Screen.MemberHome)
    assertNotEquals(com.example.ui.Screen.MemberHome, vm.currentScreen.value)

    // Trigger expiry handler and verify state + dialog visibility
    vm.handleMemberSessionExpired(showDialog = true)
    assertTrue(vm.sessionExpiredDialogVisible.value)
    assertEquals(com.example.ui.Screen.LoginSelection, vm.currentScreen.value)
    assertNull(vm.currentUser.value)
    assertNull(vm.currentMemberId.value)

    composeTestRule.setContent {
      com.example.ui.theme.MyApplicationTheme {
        if (vm.sessionExpiredDialogVisible.value) {
          com.example.SessionExpiredDialog(
            onLoginAgain = { vm.dismissSessionExpiredDialog() }
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Session Expired!").assertIsDisplayed()
    composeTestRule.onNodeWithText("Your 7-day login session has ended. Please log in again to continue.").assertIsDisplayed()
    composeTestRule.onNodeWithTag("session_expired_login_again_button")
      .assertIsDisplayed()
      .performClick()
    composeTestRule.waitForIdle()

    assertFalse(vm.sessionExpiredDialogVisible.value)
    assertEquals(com.example.ui.Screen.LoginSelection, vm.currentScreen.value)
  }
}
