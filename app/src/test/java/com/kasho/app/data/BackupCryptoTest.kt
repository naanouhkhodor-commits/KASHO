package com.kasho.app.data

import com.kasho.app.data.backup.BackupCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCryptoTest {
    private val plain = "{\"app\":\"KASHO\",\"amount\":12345}".toByteArray()

    @Test fun encryptsAndDecrypts() {
        val enc = BackupCrypto.encrypt(plain, "secret123".toCharArray(), iterations = 10_000)
        assertTrue(BackupCrypto.isEncrypted(enc))
        assertFalse(String(enc).contains("KASHO\",\"amount"))
        assertArrayEquals(plain, BackupCrypto.decrypt(enc, "secret123".toCharArray()))
    }

    @Test(expected = BackupCrypto.WrongPasswordException::class)
    fun wrongPasswordFails() {
        val enc = BackupCrypto.encrypt(plain, "secret123".toCharArray(), iterations = 10_000)
        BackupCrypto.decrypt(enc, "wrong".toCharArray())
    }

    @Test(expected = BackupCrypto.WrongPasswordException::class)
    fun tamperingIsDetected() {
        val enc = BackupCrypto.encrypt(plain, "secret123".toCharArray(), iterations = 10_000)
        enc[enc.size - 5] = (enc[enc.size - 5].toInt() xor 0x01).toByte()
        BackupCrypto.decrypt(enc, "secret123".toCharArray())
    }

    @Test fun plainJsonIsNotDetectedAsEncrypted() {
        assertFalse(BackupCrypto.isEncrypted(plain))
    }

    @Test fun eachEncryptionUsesFreshSaltAndIv() {
        val a = BackupCrypto.encrypt(plain, "pw1234".toCharArray(), iterations = 10_000)
        val b = BackupCrypto.encrypt(plain, "pw1234".toCharArray(), iterations = 10_000)
        assertFalse(a.contentEquals(b))
    }
}
