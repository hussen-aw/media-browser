package com.mediabrowser.core.remote

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom

data class ActivePairingCode(
    val code: String,
    val expiresAtMillis: Long
) {
    fun isExpired(now: Long = System.currentTimeMillis()): Boolean = now >= expiresAtMillis
}

class PairingStore(context: Context) {

    private val prefs = context.getSharedPreferences("mb_pairing_store", Context.MODE_PRIVATE)
    private val random = SecureRandom()

    @Volatile
    private var activeCode: ActivePairingCode? = null
    private var failedAttempts: Int = 0

    fun generateNewPairingCode(ttlMillis: Long = 180_000L): ActivePairingCode {
        val numeric = random.nextInt(900_000) + 100_000
        failedAttempts = 0
        return ActivePairingCode(
            code = numeric.toString(),
            expiresAtMillis = System.currentTimeMillis() + ttlMillis
        ).also { activeCode = it }
    }

    fun currentPairingCode(): ActivePairingCode? = activeCode

    fun verifyAndIssueToken(deviceId: String, submittedCode: String): Result<String> {
        val current = activeCode
            ?: return Result.failure(IllegalStateException("CODE_EXPIRED"))
        if (current.isExpired()) {
            activeCode = null
            return Result.failure(IllegalStateException("CODE_EXPIRED"))
        }
        if (failedAttempts >= MAX_ATTEMPTS) {
            return Result.failure(IllegalStateException("RATE_LIMITED"))
        }
        if (current.code != submittedCode.trim()) {
            failedAttempts++
            return Result.failure(IllegalArgumentException("INVALID_CODE"))
        }

        activeCode = null
        failedAttempts = 0
        val rawToken = generateSecureToken()
        prefs.edit().putString("token_$deviceId", sha256(rawToken)).apply()
        return Result.success(rawToken)
    }

    fun isValidToken(deviceId: String, authToken: String): Boolean {
        val storedHash = prefs.getString("token_$deviceId", null) ?: return false
        return storedHash == sha256(authToken)
    }

    fun saveClientToken(tvHost: String, authToken: String) {
        prefs.edit().putString("client_token_$tvHost", authToken).apply()
    }

    fun getClientToken(tvHost: String): String? =
        prefs.getString("client_token_$tvHost", null)

    private fun generateSecureToken(): String {
        val bytes = ByteArray(24)
        random.nextBytes(bytes)
        return "mb_tok_" + bytes.joinToString("") { "%02x".format(it) }
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val MAX_ATTEMPTS = 5
    }
}
