package com.example.thornburydental

import com.example.thornburydental.data.security.EncryptedBackupManager
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.security.GeneralSecurityException

class EncryptedBackupManagerTest {

    @Test
    fun encryptAndDecryptBackup_roundTripsPayload() {
        val payload = "{\"patients\":[\"p1\",\"p2\"],\"version\":10}".encodeToByteArray()
        val passphrase = "Clinic-Recovery-Key-2026!".toCharArray()

        val encrypted = EncryptedBackupManager.encryptBackup(payload, passphrase)
        assertFalse("Ciphertext must differ from plaintext", encrypted.contentEquals(payload))

        val decrypted = EncryptedBackupManager.decryptBackup(encrypted, passphrase)
        assertArrayEquals(payload, decrypted)
    }

    @Test(expected = GeneralSecurityException::class)
    fun decryptBackup_rejectsWrongPassphrase() {
        val payload = "sensitive clinical data".encodeToByteArray()
        val encrypted = EncryptedBackupManager.encryptBackup(payload, "correct-passphrase".toCharArray())
        EncryptedBackupManager.decryptBackup(encrypted, "wrong-passphrase".toCharArray())
    }

    @Test(expected = GeneralSecurityException::class)
    fun decryptBackup_rejectsTamperedCiphertext() {
        val payload = "sensitive clinical data".encodeToByteArray()
        val passphrase = "correct-passphrase".toCharArray()
        val encrypted = EncryptedBackupManager.encryptBackup(payload, passphrase)
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 0xFF).toByte()
        EncryptedBackupManager.decryptBackup(encrypted, passphrase)
    }

    @Test(expected = IllegalArgumentException::class)
    fun encryptBackup_rejectsEmptyPassphrase() {
        EncryptedBackupManager.encryptBackup("data".encodeToByteArray(), charArrayOf())
    }
}
