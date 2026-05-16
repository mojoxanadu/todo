package com.mojoxanadu.todolist.crypto

import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class Envelope(
    val v: Int = 1,
    val kdf: String = "PBKDF2-HMAC-SHA256",
    val iter: Int = 210_000,
    val salt: String,
    val iv: String,
    val ct: String,
)

object VaultCrypto {
    private const val KEY_LEN = 256
    private const val GCM_TAG = 128
    private val rng = SecureRandom()
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }

    fun newSalt(): ByteArray = ByteArray(16).also { rng.nextBytes(it) }
    private fun newIv(): ByteArray = ByteArray(12).also { rng.nextBytes(it) }

    private fun deriveKey(password: CharArray, salt: ByteArray, iter: Int): SecretKey {
        val spec = PBEKeySpec(password, salt, iter, KEY_LEN)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val raw = factory.generateSecret(spec).encoded
        return SecretKeySpec(raw, "AES")
    }

    fun encrypt(plaintext: String, password: CharArray, salt: ByteArray, iter: Int = 210_000): String {
        val iv = newIv()
        val key = deriveKey(password, salt, iter)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG, iv))
        val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val env = Envelope(
            salt = b64(salt),
            iv = b64(iv),
            ct = b64(ct),
            iter = iter,
        )
        return json.encodeToString(Envelope.serializer(), env)
    }

    /** Returns Pair(plaintext, salt) so caller can keep the salt for subsequent saves. */
    fun decrypt(envelopeJson: String, password: CharArray): Pair<String, ByteArray> {
        val env = json.decodeFromString(Envelope.serializer(), envelopeJson)
        val salt = unb64(env.salt)
        val iv = unb64(env.iv)
        val ct = unb64(env.ct)
        val key = deriveKey(password, salt, env.iter)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG, iv))
        val pt = cipher.doFinal(ct)
        return String(pt, Charsets.UTF_8) to salt
    }

    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun unb64(s: String) = Base64.decode(s, Base64.NO_WRAP)
}
