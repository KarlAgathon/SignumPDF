package io.github.karlagathon.signumpdf.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Two kinds of encryption:
 * - [local]: AES-256-GCM with a key that never leaves the phone's Android Keystore (my data, API keys).
 * - [withPassword]: AES-256-GCM with a key derived from the user's password (PBKDF2-SHA256, 210 000 rounds,
 *   random salt) for backup files; a wrong password fails the GCM check, nothing is revealed.
 */
object Crypto {
    private const val ALIAS = "signum_local_v1"

    private fun localKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        kg.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        return kg.generateKey()
    }

    fun localEncrypt(plain: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, localKey())
        return c.iv + c.doFinal(plain)
    }

    fun localDecrypt(data: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, localKey(), GCMParameterSpec(128, data, 0, 12))
        return c.doFinal(data, 12, data.size - 12)
    }

    private val MAGIC = "SIGNUMBK1".toByteArray()
    private const val ROUNDS = 210_000

    private fun derive(password: CharArray, salt: ByteArray): SecretKeySpec {
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(f.generateSecret(PBEKeySpec(password, salt, ROUNDS, 256)).encoded, "AES")
    }

    /** MAGIC | salt(16) | iv(12) | ciphertext+tag */
    fun withPassword(plain: ByteArray, password: CharArray): ByteArray {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, derive(password, salt), GCMParameterSpec(128, iv))
        c.updateAAD(MAGIC)
        return MAGIC + salt + iv + c.doFinal(plain)
    }

    class WrongPassword : Exception("wrong password or damaged file")

    fun openWithPassword(data: ByteArray, password: CharArray): ByteArray {
        if (data.size < MAGIC.size + 28 || !data.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) throw WrongPassword()
        val salt = data.copyOfRange(MAGIC.size, MAGIC.size + 16)
        val iv = data.copyOfRange(MAGIC.size + 16, MAGIC.size + 28)
        return try {
            val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, derive(password, salt), GCMParameterSpec(128, iv))
            c.updateAAD(MAGIC)
            c.doFinal(data, MAGIC.size + 28, data.size - MAGIC.size - 28)
        } catch (e: javax.crypto.AEADBadTagException) { throw WrongPassword() }
    }
}
