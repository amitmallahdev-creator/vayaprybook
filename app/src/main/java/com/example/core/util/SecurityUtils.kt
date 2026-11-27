package com.example.core.util

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object SecurityUtils {
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val ITERATIONS = 10_000
    private val MAGIC_HEADER = "GYMBOOK_ENC_V1".toByteArray(Charsets.UTF_8)

    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("gymbook_salt_$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(inputPin: String, storedHash: String): Boolean {
        if (storedHash.isBlank() || inputPin.length != 4) return false
        return hashPin(inputPin) == storedHash
    }

    fun isEncryptedBackup(bytes: ByteArray): Boolean {
        if (bytes.size <= MAGIC_HEADER.size) return false
        return bytes.copyOfRange(0, MAGIC_HEADER.size).contentEquals(MAGIC_HEADER)
    }

    fun encryptAes(plainBytes: ByteArray, password: String): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plainBytes)
        return MAGIC_HEADER + salt + iv + encrypted
    }

    fun decryptAes(cipherBytes: ByteArray, password: String): ByteArray {
        require(isEncryptedBackup(cipherBytes)) { "Not an encrypted GymBook backup" }
        val offset = MAGIC_HEADER.size
        val salt = cipherBytes.copyOfRange(offset, offset + SALT_BYTES)
        val iv = cipherBytes.copyOfRange(offset + SALT_BYTES, offset + SALT_BYTES + IV_BYTES)
        val payload = cipherBytes.copyOfRange(offset + SALT_BYTES + IV_BYTES, cipherBytes.size)
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(payload)
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        val secret = factory.generateSecret(spec).encoded
        return SecretKeySpec(secret, "AES")
    }
}
