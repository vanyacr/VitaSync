package dev.vitasync.data

import java.io.ByteArrayInputStream
import org.junit.Assert.*
import org.junit.Test

class PortableBackupTest {
    private val password = "fixture passphrase only".toCharArray()

    @Test fun roundTripAuthenticatesHeaderAndCiphertext() {
        val plain = "synthetic local records".encodeToByteArray()
        val first = PortableBackup.seal(plain, password)
        val second = PortableBackup.seal(plain, password)
        assertArrayEquals(plain, PortableBackup.open(first, password))
        assertFalse(first.contentEquals(second))
        assertTrue(runCatching { PortableBackup.open(first, "incorrect passphrase".toCharArray()) }.isFailure)
        for (index in listOf(8, 10, first.lastIndex)) {
            val tampered = first.copyOf()
            tampered[index] = (tampered[index].toInt() xor 1).toByte()
            assertTrue(runCatching { PortableBackup.open(tampered, password) }.isFailure)
        }
    }

    @Test fun rejectsTruncatedOrOversizedBackup() {
        assertTrue(runCatching { PortableBackup.open(ByteArray(12), password) }.isFailure)
        assertTrue(runCatching { PortableBackup.read(ByteArrayInputStream(ByteArray(8 * 1024 * 1024 + 1))) }.isFailure)
    }
}
