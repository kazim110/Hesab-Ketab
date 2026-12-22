package com.kazim.hesabketab

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object Backup {
    private fun cipher(mode: Int, password: String, salt: ByteArray, nonce: ByteArray): Cipher {
        val spec = PBEKeySpec(password.toCharArray(), salt, 600000, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec)
        spec.clearPassword()
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key.encoded, "AES"), GCMParameterSpec(128, nonce))
        }
    }

    fun encrypt(data: String, password: String): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(16).also(random::nextBytes)
        val nonce = ByteArray(12).also(random::nextBytes)
        return salt + nonce + cipher(Cipher.ENCRYPT_MODE, password, salt, nonce).doFinal(data.toByteArray())
    }

    fun decrypt(bytes: ByteArray, password: String): String {
        require(bytes.size >= 44)
        return cipher(Cipher.DECRYPT_MODE, password, bytes.copyOfRange(0,16), bytes.copyOfRange(16,28))
            .doFinal(bytes, 28, bytes.size - 28).toString(Charsets.UTF_8)
    }
}
