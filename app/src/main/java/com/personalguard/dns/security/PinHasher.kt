package com.personalguard.dns.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class HashedPin(
    val saltHex: String,
    val hashHex: String
)

object PinHasher {
    const val MIN_PIN_LENGTH = 4
    const val MAX_PIN_LENGTH = 12
    private const val SALT_BYTES = 16
    private const val ITERATIONS = 60_000
    private const val KEY_LENGTH_BITS = 256

    fun isValidPin(pin: String): Boolean {
        return pin.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin.all { it.isDigit() }
    }

    fun createHashedPin(pin: String): HashedPin {
        require(isValidPin(pin)) { "Numeric password must be $MIN_PIN_LENGTH–$MAX_PIN_LENGTH digits" }
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val hash = deriveKey(pin, salt)
        return HashedPin(
            saltHex = salt.toHex(),
            hashHex = hash.toHex()
        )
    }

    fun verifyPin(pin: String, saltHex: String, expectedHashHex: String): Boolean {
        if (!isValidPin(pin) || saltHex.isBlank() || expectedHashHex.isBlank()) return false
        return try {
            val salt = hexToBytes(saltHex)
            val expected = hexToBytes(expectedHashHex)
            val actual = deriveKey(pin, salt)
            MessageDigest.isEqual(actual, expected)
        } catch (_: Exception) {
            false
        }
    }

    private fun deriveKey(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun hexToBytes(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "Invalid hex string" }
        return ByteArray(hex.length / 2) { i ->
            hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}
