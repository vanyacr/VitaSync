package dev.vitasync.data

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal object PortableBackup {
    private val marker = "VITASYNC".encodeToByteArray() + byteArrayOf(1)
    private const val SALT_BYTES = 16
    private const val NONCE_BYTES = 12
    private const val TAG_BYTES = 16
    private const val ITERATIONS = 600_000
    private const val MAX_BYTES = 8 * 1024 * 1024
    private val random = SecureRandom()
    private val headerLength = marker.size + SALT_BYTES + NONCE_BYTES

    fun seal(plaintext: ByteArray, password: CharArray): ByteArray {
        require(plaintext.size <= MAX_BYTES - headerLength - TAG_BYTES)
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
        val header = marker + salt + nonce
        val cipher = cipher(Cipher.ENCRYPT_MODE, password, salt, nonce)
        cipher.updateAAD(header)
        return header + cipher.doFinal(plaintext)
    }

    fun open(file: ByteArray, password: CharArray): ByteArray {
        require(file.size in (headerLength + TAG_BYTES)..MAX_BYTES)
        require(marker.indices.all { file[it] == marker[it] })
        val salt = file.copyOfRange(marker.size, marker.size + SALT_BYTES)
        val nonce = file.copyOfRange(marker.size + SALT_BYTES, headerLength)
        val cipher = cipher(Cipher.DECRYPT_MODE, password, salt, nonce)
        cipher.updateAAD(file, 0, headerLength)
        return cipher.doFinal(file, headerLength, file.size - headerLength)
    }

    fun read(input: InputStream): ByteArray {
        val buffer = ByteArray(8192)
        val output = ByteArrayOutputStream()
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(output.size() <= MAX_BYTES - count)
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun cipher(mode: Int, password: CharArray, salt: ByteArray, nonce: ByteArray): Cipher {
        require(password.size in 12..128)
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        val key = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            }
        } finally {
            key.fill(0)
        }
    }
}
