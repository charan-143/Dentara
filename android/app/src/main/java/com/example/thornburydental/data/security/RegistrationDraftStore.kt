package com.example.thornburydental.data.security

import android.content.Context
import android.util.AtomicFile
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object RegistrationDraftStore {
    private const val FILE_PREFIX = "patient_registration_draft_"

    fun load(context: Context, userId: String): JSONObject? = runCatching {
        val atomicFile = AtomicFile(file(context, userId))
        val bytes = atomicFile.openRead().use { it.readBytes() }
        val iv = bytes.copyOfRange(0, 12)
        val ciphertext = bytes.copyOfRange(12, bytes.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(context), GCMParameterSpec(128, iv))
        JSONObject(String(cipher.doFinal(ciphertext), Charsets.UTF_8))
    }.getOrNull()

    fun save(context: Context, userId: String, draft: JSONObject) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(context))
        val encrypted = cipher.iv + cipher.doFinal(draft.toString().toByteArray(Charsets.UTF_8))
        val atomicFile = AtomicFile(file(context, userId))
        val output = atomicFile.startWrite()
        try {
            output.write(encrypted)
            atomicFile.finishWrite(output)
        } catch (error: Throwable) {
            atomicFile.failWrite(output)
            throw error
        }
    }

    fun clear(context: Context, userId: String) {
        AtomicFile(file(context, userId)).delete()
    }

    private fun file(context: Context, userId: String): File {
        val hash = MessageDigest.getInstance("SHA-256").digest(userId.toByteArray()).take(12).joinToString("") { "%02x".format(it.toInt() and 0xff) }
        return File(context.filesDir, "$FILE_PREFIX$hash.enc")
    }

    private fun key(context: Context) = SecretKeySpec(
        Base64.decode(KeyStoreManager.getPassphrase(context), Base64.NO_WRAP),
        "AES"
    )
}
