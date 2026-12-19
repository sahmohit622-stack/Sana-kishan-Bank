package com.example.security

import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class FirestoreMemberSessionBackend : MemberSessionBackend {

  private val firestore: FirebaseFirestore by lazy {
    try {
      FirebaseFirestore.getInstance(DATABASE_ID)
    } catch (e: Exception) {
      Firebase.firestore
    }
  }

  override suspend fun createServerSession(
    sessionId: String,
    tokenHash: String,
    memberId: Long,
    role: String,
    durationMs: Long,
    fallbackNowMs: Long
  ): BackendCreateResult {
    if (role != "MEMBER" || memberId <= 0L) {
      return BackendCreateResult.Rejected("Persistent 7-day sessions are restricted to MEMBER accounts only.")
    }
    if (durationMs != MEMBER_SESSION_DURATION_MS) {
      return BackendCreateResult.Rejected("Invalid session duration policy.")
    }

    val docRef = firestore.collection(COLLECTION_SESSIONS).document(sessionId)
    val initialPayload = mapOf(
      "sessionId" to sessionId,
      "tokenHash" to tokenHash,
      "memberId" to memberId,
      "role" to "MEMBER",
      "createdAtServer" to FieldValue.serverTimestamp(),
      "lastCheckedAtServer" to FieldValue.serverTimestamp(),
      "durationMs" to MEMBER_SESSION_DURATION_MS,
      "revoked" to false,
      "revokedAtServer" to null
    )

    return try {
      withTimeout(SERVER_TIMEOUT_MS) {
        docRef.set(initialPayload).awaitTask()
        val serverSnap = docRef.get(Source.SERVER).awaitTask()
        val serverCreatedTs = serverSnap.getTimestamp("createdAtServer")
        if (serverCreatedTs != null) {
          val serverCreatedMs = serverCreatedTs.toDate().time
          val serverExpiresMs = serverCreatedMs + MEMBER_SESSION_DURATION_MS
          docRef.update(
            mapOf(
              "createdAtMs" to serverCreatedMs,
              "expiresAtMs" to serverExpiresMs,
              "serverAnchored" to true
            )
          ).awaitTask()
          BackendCreateResult.Created(
            createdAtServerMs = serverCreatedMs,
            expiresAtServerMs = serverExpiresMs,
            anchoredByServer = true
          )
        } else {
          val fallbackExpires = fallbackNowMs + MEMBER_SESSION_DURATION_MS
          BackendCreateResult.Created(
            createdAtServerMs = fallbackNowMs,
            expiresAtServerMs = fallbackExpires,
            anchoredByServer = false
          )
        }
      }
    } catch (e: Exception) {
      Log.w(TAG, "Server timestamp unavailable during session creation (${e.javaClass.simpleName}); queuing session write.")
      // Queue local Firestore persistence write for background sync without exposing token
      docRef.set(
        initialPayload + mapOf(
          "createdAtMs" to fallbackNowMs,
          "expiresAtMs" to (fallbackNowMs + MEMBER_SESSION_DURATION_MS),
          "serverAnchored" to false
        )
      )
      BackendCreateResult.Created(
        createdAtServerMs = fallbackNowMs,
        expiresAtServerMs = fallbackNowMs + MEMBER_SESSION_DURATION_MS,
        anchoredByServer = false
      )
    }
  }

  override suspend fun validateServerSession(
    sessionId: String,
    tokenHash: String
  ): BackendValidationResult {
    val docRef = firestore.collection(COLLECTION_SESSIONS).document(sessionId)
    return try {
      withTimeout(SERVER_TIMEOUT_MS) {
        // Probe trusted server clock WITHOUT modifying createdAtServer or expiresAtMs
        docRef.update("lastCheckedAtServer", FieldValue.serverTimestamp()).awaitTask()
        val doc = docRef.get(Source.SERVER).awaitTask()

        if (!doc.exists()) {
          return@withTimeout BackendValidationResult.Invalid("Session record not found on server.")
        }

        if (doc.getBoolean("revoked") == true) {
          return@withTimeout BackendValidationResult.Revoked("Session has been revoked.")
        }

        val serverRole = doc.getString("role") ?: ""
        val serverMemberId = doc.getLong("memberId") ?: -1L
        if (serverRole != "MEMBER" || serverMemberId <= 0L) {
          return@withTimeout BackendValidationResult.Invalid("Unauthorized session role or member ID.")
        }

        val storedHash = doc.getString("tokenHash") ?: ""
        val hashMatches = MessageDigest.isEqual(
          storedHash.toByteArray(StandardCharsets.UTF_8),
          tokenHash.toByteArray(StandardCharsets.UTF_8)
        )
        if (!hashMatches) {
          return@withTimeout BackendValidationResult.Invalid("Invalid or tampered session token.")
        }

        val serverNowTs = doc.getTimestamp("lastCheckedAtServer")
          ?: doc.getTimestamp("createdAtServer")
          ?: return@withTimeout BackendValidationResult.NetworkUnavailable("Server clock unavailable.")
        val serverNowMs = serverNowTs.toDate().time

        val createdServerTs = doc.getTimestamp("createdAtServer")
        val createdAtMs = createdServerTs?.toDate()?.time
          ?: doc.getLong("createdAtMs")
          ?: return@withTimeout BackendValidationResult.Invalid("Missing creation timestamp.")

        val rawExpiresAtMs = doc.getLong("expiresAtMs") ?: (createdAtMs + MEMBER_SESSION_DURATION_MS)
        // Enforce exact fixed 168-hour ceiling from server creation time (prevent extension tampering)
        val enforcedExpiresAtMs = minOf(rawExpiresAtMs, createdAtMs + MEMBER_SESSION_DURATION_MS)

        if (doc.getBoolean("serverAnchored") != true && createdServerTs != null) {
          docRef.update(
            mapOf(
              "createdAtMs" to createdAtMs,
              "expiresAtMs" to enforcedExpiresAtMs,
              "serverAnchored" to true
            )
          )
        }

        if (serverNowMs >= enforcedExpiresAtMs) {
          docRef.update(
            mapOf(
              "revoked" to true,
              "revokedAtServer" to FieldValue.serverTimestamp()
            )
          )
          return@withTimeout BackendValidationResult.Expired(
            serverNowMs = serverNowMs,
            expiresAtServerMs = enforcedExpiresAtMs
          )
        }

        BackendValidationResult.Valid(
          memberId = serverMemberId,
          role = serverRole,
          serverNowMs = serverNowMs,
          createdAtServerMs = createdAtMs,
          expiresAtServerMs = enforcedExpiresAtMs
        )
      }
    } catch (e: FirebaseFirestoreException) {
      if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
        BackendValidationResult.Invalid("Session does not exist on backend.")
      } else if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
        BackendValidationResult.Revoked("Session access denied by backend.")
      } else {
        Log.w(TAG, "Backend session check unavailable (${e.code}); using offline guard.")
        BackendValidationResult.NetworkUnavailable(e.message ?: "Firestore unavailable")
      }
    } catch (e: Exception) {
      Log.w(TAG, "Backend session check error (${e.javaClass.simpleName}); using offline guard.")
      BackendValidationResult.NetworkUnavailable(e.message ?: "Network error")
    }
  }

  override suspend fun revokeServerSession(sessionId: String) {
    try {
      val docRef = firestore.collection(COLLECTION_SESSIONS).document(sessionId)
      withTimeout(3_000L) {
        docRef.update(
          mapOf(
            "revoked" to true,
            "revokedAtServer" to FieldValue.serverTimestamp()
          )
        ).awaitTask()
      }
    } catch (e: Exception) {
      // Queue offline persistence update so revocation propagates once network restores
      try {
        firestore.collection(COLLECTION_SESSIONS).document(sessionId).update(
          mapOf(
            "revoked" to true,
            "revokedAtServer" to FieldValue.serverTimestamp()
          )
        )
      } catch (_: Exception) {
      }
      Log.w(TAG, "Queued offline revocation for sessionId=$sessionId")
    }
  }

  companion object {
    private const val TAG = "MemberSessionBackend"
    private const val DATABASE_ID = "ai-studio-android-sanakish-37586b57-afeb-445f-a4b6-560e69b403ae"
    private const val COLLECTION_SESSIONS = "member_sessions"
    private const val SERVER_TIMEOUT_MS = 6_000L
  }
}

private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
  addOnSuccessListener { result ->
    if (cont.isActive) cont.resume(result)
  }
  addOnFailureListener { exception ->
    if (cont.isActive) cont.resumeWithException(exception)
  }
  addOnCanceledListener {
    cont.cancel()
  }
}
