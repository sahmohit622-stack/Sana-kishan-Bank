package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface SessionCipher {
  fun encrypt(plainText: String): String
  fun decrypt(cipherText: String): String
}

/**
 * Hardware/OS-backed Android Keystore AES-256-GCM cipher.
 * Only encrypts the session token and non-credential session metadata.
 * Member usernames and passwords are NEVER passed to or stored by this class.
 */
class AndroidKeyStoreSessionCipher(
  private val keyAlias: String = KEY_ALIAS
) : SessionCipher {

  private fun getOrCreateKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE)
    keyStore.load(null)
    val existing = keyStore.getKey(keyAlias, null) as? SecretKey
    if (existing != null) return existing

    val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec = KeyGenParameterSpec.Builder(
      keyAlias,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .build()
    keyGenerator.init(spec)
    return keyGenerator.generateKey()
  }

  override fun encrypt(plainText: String): String {
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
    val iv = cipher.iv
    val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
    val combined = ByteArray(iv.size + encrypted.size)
    System.arraycopy(iv, 0, combined, 0, iv.size)
    System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
    return Base64.encodeToString(combined, Base64.NO_WRAP)
  }

  override fun decrypt(cipherText: String): String {
    val combined = Base64.decode(cipherText, Base64.NO_WRAP)
    if (combined.size <= GCM_IV_LENGTH) {
      throw IllegalArgumentException("Corrupted encrypted session payload")
    }
    val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
    val encrypted = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
    val cipher = Cipher.getInstance(TRANSFORMATION)
    val spec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
    cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), spec)
    val decrypted = cipher.doFinal(encrypted)
    return String(decrypted, StandardCharsets.UTF_8)
  }

  companion object {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "sana_kishan_member_session_aes_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_LENGTH_BITS = 128
  }
}

/**
 * Fallback AES-GCM cipher used strictly when AndroidKeyStore provider is unavailable
 * (e.g. headless Robolectric JVM unit test environments).
 */
class JvmFallbackAesSessionCipher : SessionCipher {
  private val key: SecretKey by lazy {
    val generator = KeyGenerator.getInstance("AES")
    generator.init(256)
    generator.generateKey()
  }
  private val random = SecureRandom()

  override fun encrypt(plainText: String): String {
    val iv = ByteArray(12).also { random.nextBytes(it) }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
    val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
    val combined = ByteArray(iv.size + encrypted.size)
    System.arraycopy(iv, 0, combined, 0, iv.size)
    System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
    return Base64.encodeToString(combined, Base64.NO_WRAP)
  }

  override fun decrypt(cipherText: String): String {
    val combined = Base64.decode(cipherText, Base64.NO_WRAP)
    val iv = combined.copyOfRange(0, 12)
    val encrypted = combined.copyOfRange(12, combined.size)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
    val decrypted = cipher.doFinal(encrypted)
    return String(decrypted, StandardCharsets.UTF_8)
  }
}

/**
 * Secure storage for Member-only session token & timestamps.
 * NEVER stores username, mobile number, password, PIN, or credentials.
 */
class MemberSessionStorage(
  context: Context,
  cipherOverride: SessionCipher? = null
) {
  private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val cipher: SessionCipher = cipherOverride ?: createDefaultCipher()

  private fun createDefaultCipher(): SessionCipher {
    return try {
      val ks = KeyStore.getInstance("AndroidKeyStore")
      ks.load(null)
      AndroidKeyStoreSessionCipher()
    } catch (e: Exception) {
      Log.w(TAG, "AndroidKeyStore unavailable in current runtime (${e.javaClass.simpleName}); using JVM AES cipher.")
      JvmFallbackAesSessionCipher()
    }
  }

  @Synchronized
  fun saveSession(session: StoredMemberSession) {
    require(session.role == "MEMBER") { "Only MEMBER accounts can store persistent auto-login sessions." }
    val json = JSONObject().apply {
      put("sessionId", session.sessionId)
      put("sessionToken", session.sessionToken)
      put("memberId", session.memberId)
      put("role", session.role)
      put("createdAtServerMs", session.createdAtServerMs)
      put("expiresAtServerMs", session.expiresAtServerMs)
      put("lastKnownServerTimeMs", session.lastKnownServerTimeMs)
      put("lastSeenWallClockMs", session.lastSeenWallClockMs)
      put("lastSyncedMonotonicMs", session.lastSyncedMonotonicMs)
    }
    val encryptedPayload = cipher.encrypt(json.toString())
    prefs.edit().putString(KEY_ENCRYPTED_SESSION, encryptedPayload).apply()
  }

  @Synchronized
  fun getSession(): StoredMemberSession? {
    val encrypted = prefs.getString(KEY_ENCRYPTED_SESSION, null) ?: return null
    return try {
      val jsonStr = cipher.decrypt(encrypted)
      val obj = JSONObject(jsonStr)
      val role = obj.optString("role", "")
      val memberId = obj.optLong("memberId", -1L)
      val sessionId = obj.optString("sessionId", "")
      val sessionToken = obj.optString("sessionToken", "")
      if (role != "MEMBER" || memberId <= 0L || sessionId.isBlank() || sessionToken.isBlank()) {
        clearSession()
        return null
      }
      StoredMemberSession(
        sessionId = sessionId,
        sessionToken = sessionToken,
        memberId = memberId,
        role = role,
        createdAtServerMs = obj.optLong("createdAtServerMs", 0L),
        expiresAtServerMs = obj.optLong("expiresAtServerMs", 0L),
        lastKnownServerTimeMs = obj.optLong("lastKnownServerTimeMs", 0L),
        lastSeenWallClockMs = obj.optLong("lastSeenWallClockMs", 0L),
        lastSyncedMonotonicMs = obj.optLong("lastSyncedMonotonicMs", 0L)
      )
    } catch (e: Exception) {
      Log.w(TAG, "Failed to decrypt/parse member session; clearing stored session.")
      clearSession()
      null
    }
  }

  /**
   * Updates only the server-clock anchor and wall/monotonic observation timestamps.
   * NEVER modifies createdAtServerMs or expiresAtServerMs (no sliding expiration).
   */
  @Synchronized
  fun updateValidationAnchor(serverNowMs: Long, wallNowMs: Long, monotonicNowMs: Long) {
    val current = getSession() ?: return
    val updated = current.copy(
      lastKnownServerTimeMs = maxOf(current.lastKnownServerTimeMs, serverNowMs),
      lastSeenWallClockMs = maxOf(current.lastSeenWallClockMs, wallNowMs),
      lastSyncedMonotonicMs = monotonicNowMs
    )
    saveSession(updated)
  }

  @Synchronized
  fun clearSession() {
    prefs.edit().clear().apply()
  }

  fun hasSession(): Boolean = getSession() != null

  companion object {
    private const val TAG = "MemberSessionStorage"
    const val PREFS_NAME = "sk_member_secure_session_v1"
    private const val KEY_ENCRYPTED_SESSION = "encrypted_member_session_payload"
  }
}
