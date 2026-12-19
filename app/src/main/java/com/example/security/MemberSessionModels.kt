package com.example.security

import android.os.SystemClock

const val MEMBER_SESSION_DURATION_MS: Long = 7L * 24L * 60L * 60L * 1000L // Exact 7 days (168 hours = 604,800,000 ms)

data class StoredMemberSession(
  val sessionId: String,
  val sessionToken: String,
  val memberId: Long,
  val role: String,
  val createdAtServerMs: Long,
  val expiresAtServerMs: Long,
  val lastKnownServerTimeMs: Long,
  val lastSeenWallClockMs: Long,
  val lastSyncedMonotonicMs: Long
)

sealed class SessionValidationResult {
  data class Valid(
    val session: StoredMemberSession,
    val verifiedByServer: Boolean
  ) : SessionValidationResult()

  data class Expired(val reason: String) : SessionValidationResult()
  data class Revoked(val reason: String) : SessionValidationResult()
  data class Invalid(val reason: String) : SessionValidationResult()
  object NoSession : SessionValidationResult()
}

interface SessionClock {
  fun wallTimeMs(): Long
  fun monotonicTimeMs(): Long
}

object AndroidSessionClock : SessionClock {
  override fun wallTimeMs(): Long = System.currentTimeMillis()
  override fun monotonicTimeMs(): Long = SystemClock.elapsedRealtime()
}

sealed class BackendCreateResult {
  data class Created(
    val createdAtServerMs: Long,
    val expiresAtServerMs: Long,
    val anchoredByServer: Boolean
  ) : BackendCreateResult()

  data class Rejected(val reason: String) : BackendCreateResult()
}

sealed class BackendValidationResult {
  data class Valid(
    val memberId: Long,
    val role: String,
    val serverNowMs: Long,
    val createdAtServerMs: Long,
    val expiresAtServerMs: Long
  ) : BackendValidationResult()

  data class Expired(
    val serverNowMs: Long,
    val expiresAtServerMs: Long
  ) : BackendValidationResult()

  data class Revoked(val reason: String) : BackendValidationResult()
  data class Invalid(val reason: String) : BackendValidationResult()
  data class NetworkUnavailable(val message: String) : BackendValidationResult()
}

interface MemberSessionBackend {
  suspend fun createServerSession(
    sessionId: String,
    tokenHash: String,
    memberId: Long,
    role: String,
    durationMs: Long,
    fallbackNowMs: Long
  ): BackendCreateResult

  suspend fun validateServerSession(
    sessionId: String,
    tokenHash: String
  ): BackendValidationResult

  suspend fun revokeServerSession(sessionId: String)
}
