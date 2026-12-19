package com.example.security

import android.util.Base64
import android.util.Log
import com.example.data.CoopDao
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

object SessionTokenCrypto {
  private val secureRandom = SecureRandom()

  fun generateSecureToken(): String {
    val bytes = ByteArray(32) // 256-bit cryptographically random token
    secureRandom.nextBytes(bytes)
    return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
  }

  fun sha256Hex(rawToken: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val hash = digest.digest(rawToken.toByteArray(StandardCharsets.UTF_8))
    return hash.joinToString("") { "%02x".format(it) }
  }
}

class MemberSessionManager(
  private val storage: MemberSessionStorage,
  private val backend: MemberSessionBackend,
  private val dao: CoopDao,
  private val clock: SessionClock = AndroidSessionClock
) {

  fun hasStoredSession(): Boolean = storage.hasSession()

  fun getStoredSessionMetadata(): StoredMemberSession? = storage.getSession()

  /**
   * Creates a fixed 7-day (168-hour) authenticated session EXCLUSIVELY for MEMBER accounts.
   * Never stores username or password.
   */
  suspend fun createSessionForMember(memberId: Long, role: String): StoredMemberSession {
    require(role == "MEMBER") { "7-day persistent session applies exclusively to MEMBER accounts." }
    require(memberId > 0L) { "Valid memberId is required for Member session creation." }

    val sessionId = "msess_${UUID.randomUUID()}"
    val rawToken = SessionTokenCrypto.generateSecureToken()
    val tokenHash = SessionTokenCrypto.sha256Hex(rawToken)
    val wallNow = clock.wallTimeMs()
    val monoNow = clock.monotonicTimeMs()

    val serverResult = backend.createServerSession(
      sessionId = sessionId,
      tokenHash = tokenHash,
      memberId = memberId,
      role = role,
      durationMs = MEMBER_SESSION_DURATION_MS,
      fallbackNowMs = wallNow
    )

    val (createdAtMs, expiresAtMs) = when (serverResult) {
      is BackendCreateResult.Created -> serverResult.createdAtServerMs to serverResult.expiresAtServerMs
      is BackendCreateResult.Rejected -> throw IllegalStateException(serverResult.reason)
    }

    val session = StoredMemberSession(
      sessionId = sessionId,
      sessionToken = rawToken,
      memberId = memberId,
      role = "MEMBER",
      createdAtServerMs = createdAtMs,
      expiresAtServerMs = minOf(expiresAtMs, createdAtMs + MEMBER_SESSION_DURATION_MS),
      lastKnownServerTimeMs = createdAtMs,
      lastSeenWallClockMs = wallNow,
      lastSyncedMonotonicMs = monoNow
    )
    storage.saveSession(session)
    Log.i(TAG, "Created 7-day member sessionId=$sessionId for memberId=$memberId")
    return session
  }

  /**
   * Validates the stored Member session against trusted server time and backend revocation state.
   * Enforces exact 168-hour expiration without sliding extension.
   * Rejects device clock rollback tampering.
   */
  suspend fun validateStoredSession(): SessionValidationResult {
    val stored = storage.getSession() ?: return SessionValidationResult.NoSession

    if (stored.role != "MEMBER" || stored.memberId <= 0L || stored.sessionToken.isBlank()) {
      storage.clearSession()
      return SessionValidationResult.Invalid("Invalid session metadata.")
    }

    val fixedCeiling = stored.createdAtServerMs + MEMBER_SESSION_DURATION_MS
    val effectiveLocalExpiry = minOf(stored.expiresAtServerMs, fixedCeiling)
    if (effectiveLocalExpiry <= stored.createdAtServerMs) {
      storage.clearSession()
      return SessionValidationResult.Invalid("Corrupted session expiration window.")
    }

    val tokenHash = SessionTokenCrypto.sha256Hex(stored.sessionToken)

    return when (val serverRes = backend.validateServerSession(stored.sessionId, tokenHash)) {
      is BackendValidationResult.Valid -> {
        if (serverRes.role != "MEMBER" || serverRes.memberId != stored.memberId) {
          storage.clearSession()
          backend.revokeServerSession(stored.sessionId)
          return SessionValidationResult.Revoked("Role or member mismatch.")
        }

        // Verify member account still exists & is Active
        if (!isMemberAccountActive(stored.memberId)) {
          storage.clearSession()
          backend.revokeServerSession(stored.sessionId)
          return SessionValidationResult.Revoked("Member account is blocked, inactive, or deleted.")
        }

        val wallNow = clock.wallTimeMs()
        val monoNow = clock.monotonicTimeMs()
        val updated = stored.copy(
          createdAtServerMs = serverRes.createdAtServerMs,
          expiresAtServerMs = serverRes.expiresAtServerMs,
          lastKnownServerTimeMs = maxOf(stored.lastKnownServerTimeMs, serverRes.serverNowMs),
          lastSeenWallClockMs = wallNow,
          lastSyncedMonotonicMs = monoNow
        )
        storage.saveSession(updated)
        SessionValidationResult.Valid(updated, verifiedByServer = true)
      }

      is BackendValidationResult.Expired -> {
        storage.clearSession()
        SessionValidationResult.Expired("Your 7-day login session has ended.")
      }

      is BackendValidationResult.Revoked -> {
        storage.clearSession()
        SessionValidationResult.Revoked(serverRes.reason)
      }

      is BackendValidationResult.Invalid -> {
        storage.clearSession()
        SessionValidationResult.Invalid(serverRes.reason)
      }

      is BackendValidationResult.NetworkUnavailable -> {
        validateOfflineWithAntiTamper(stored, effectiveLocalExpiry)
      }
    }
  }

  private suspend fun validateOfflineWithAntiTamper(
    stored: StoredMemberSession,
    effectiveExpiryMs: Long
  ): SessionValidationResult {
    val wallNow = clock.wallTimeMs()
    val monoNow = clock.monotonicTimeMs()

    // Anti-tampering: detect if user rolled device date/time backward to bypass expiry
    val clockRolledBackFromServer = wallNow + CLOCK_SKEW_TOLERANCE_MS < stored.lastKnownServerTimeMs
    val clockRolledBackFromWall = wallNow + CLOCK_SKEW_TOLERANCE_MS < stored.lastSeenWallClockMs
    if (clockRolledBackFromServer || clockRolledBackFromWall) {
      Log.w(TAG, "Device clock rollback detected while offline for sessionId=${stored.sessionId}")
      // Do NOT clear session blindly if it's a timezone glitch, OR require online validation / check max known time:
      val monotonicElapsed = if (monoNow >= stored.lastSyncedMonotonicMs) (monoNow - stored.lastSyncedMonotonicMs) else 0L
      val estimatedNow = stored.lastKnownServerTimeMs + monotonicElapsed
      if (estimatedNow >= effectiveExpiryMs) {
        storage.clearSession()
        return SessionValidationResult.Expired("Your 7-day login session has ended.")
      }
      return SessionValidationResult.Invalid("Device time tampered; please reconnect to verify session.")
    }

    val monotonicElapsed = if (monoNow >= stored.lastSyncedMonotonicMs) (monoNow - stored.lastSyncedMonotonicMs) else 0L
    val monotonicEstimatedNow = stored.lastKnownServerTimeMs + monotonicElapsed
    val trustedOfflineNow = maxOf(wallNow, stored.lastKnownServerTimeMs, stored.lastSeenWallClockMs, monotonicEstimatedNow)

    if (trustedOfflineNow >= effectiveExpiryMs) {
      storage.clearSession()
      return SessionValidationResult.Expired("Your 7-day login session has ended.")
    }

    if (!isMemberAccountActive(stored.memberId)) {
      storage.clearSession()
      return SessionValidationResult.Revoked("Member account is blocked, inactive, or deleted.")
    }

    val updated = stored.copy(
      lastSeenWallClockMs = maxOf(stored.lastSeenWallClockMs, wallNow)
    )
    storage.saveSession(updated)
    return SessionValidationResult.Valid(updated, verifiedByServer = false)
  }

  private suspend fun isMemberAccountActive(memberId: Long): Boolean {
    val member = dao.getMemberById(memberId) ?: return false
    if (member.status.equals("Blocked", ignoreCase = true) || member.status.equals("Inactive", ignoreCase = true)) {
      return false
    }
    val user = dao.getUserByMemberId(memberId)
    if (user != null) {
      if (user.role != "MEMBER") return false
      if (user.status.equals("Blocked", ignoreCase = true) || user.status.equals("Inactive", ignoreCase = true)) {
        return false
      }
    }
    return true
  }

  /**
   * Fast synchronous check used before UI route transitions and during active monitoring.
   */
  fun isLocallyExpiredOrMissing(): Boolean {
    val stored = storage.getSession() ?: return true
    if (stored.role != "MEMBER" || stored.memberId <= 0L) return true
    val effectiveExpiry = minOf(stored.expiresAtServerMs, stored.createdAtServerMs + MEMBER_SESSION_DURATION_MS)
    val wallNow = clock.wallTimeMs()
    val monoNow = clock.monotonicTimeMs()
    if (wallNow + CLOCK_SKEW_TOLERANCE_MS < stored.lastKnownServerTimeMs ||
      wallNow + CLOCK_SKEW_TOLERANCE_MS < stored.lastSeenWallClockMs
    ) {
      return true
    }
    val monotonicElapsed = if (monoNow >= stored.lastSyncedMonotonicMs) (monoNow - stored.lastSyncedMonotonicMs) else 0L
    val trustedNow = maxOf(wallNow, stored.lastKnownServerTimeMs, stored.lastSeenWallClockMs, stored.lastKnownServerTimeMs + monotonicElapsed)
    return trustedNow >= effectiveExpiry
  }

  /**
   * Computes milliseconds remaining until fixed expiration according to monotonic + server anchor.
   */
  fun remainingSessionMs(): Long {
    val stored = storage.getSession() ?: return 0L
    val effectiveExpiry = minOf(stored.expiresAtServerMs, stored.createdAtServerMs + MEMBER_SESSION_DURATION_MS)
    val wallNow = clock.wallTimeMs()
    val monoNow = clock.monotonicTimeMs()
    val monotonicElapsed = if (monoNow >= stored.lastSyncedMonotonicMs) (monoNow - stored.lastSyncedMonotonicMs) else 0L
    val trustedNow = maxOf(wallNow, stored.lastKnownServerTimeMs, stored.lastKnownServerTimeMs + monotonicElapsed)
    return (effectiveExpiry - trustedNow).coerceAtLeast(0L)
  }

  /**
   * Immediately clears local Keystore-protected session token & metadata and revokes on backend.
   */
  suspend fun revokeCurrentSession() {
    val existing = storage.getSession()
    storage.clearSession()
    if (existing != null) {
      Log.i(TAG, "Revoking member sessionId=${existing.sessionId}")
      backend.revokeServerSession(existing.sessionId)
    }
  }

  fun clearLocalSessionOnly() {
    storage.clearSession()
  }

  companion object {
    private const val TAG = "MemberSessionManager"
    private const val CLOCK_SKEW_TOLERANCE_MS = 60_000L // 1 minute tolerance for minor NTP drift
  }
}
