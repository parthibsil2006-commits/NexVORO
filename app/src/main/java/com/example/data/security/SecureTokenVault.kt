package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class LinkedMinecraftAccount(
    val uuid: String,
    val username: String,
    val skinUrl: String,
    val ownsMinecraftJava: Boolean,
    val msAccessToken: String,
    val msRefreshToken: String,
    val mcAccessToken: String,
    val mcTokenExpiresAtEpochMs: Long,
    val linkedAtEpochMs: Long
)

/**
 * Hardware-backed Android Keystore AES-256-GCM vault for storing Microsoft/Minecraft OAuth tokens
 * and Nexvoro daily session secrets. Sensitive tokens are never stored in plaintext.
 */
class SecureTokenVault(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String? {
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LENGTH) return null
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
            val ciphertext = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun saveSecret(key: String, value: String) {
        prefs.edit().putString(key, encrypt(value)).apply()
    }

    fun readSecret(key: String): String? {
        val raw = prefs.getString(key, null) ?: return null
        return decrypt(raw)
    }

    fun removeSecret(key: String) {
        prefs.edit().remove(key).apply()
    }

    fun saveMinecraftAccounts(accounts: List<LinkedMinecraftAccount>, activeUuid: String?) {
        val arr = JSONArray()
        accounts.forEach { acc ->
            arr.put(JSONObject().apply {
                put("uuid", acc.uuid)
                put("username", acc.username)
                put("skinUrl", acc.skinUrl)
                put("ownsMinecraftJava", acc.ownsMinecraftJava)
                put("msAccessToken", acc.msAccessToken)
                put("msRefreshToken", acc.msRefreshToken)
                put("mcAccessToken", acc.mcAccessToken)
                put("mcTokenExpiresAtEpochMs", acc.mcTokenExpiresAtEpochMs)
                put("linkedAtEpochMs", acc.linkedAtEpochMs)
            })
        }
        saveSecret(KEY_MC_ACCOUNTS, arr.toString())
        if (activeUuid != null) {
            saveSecret(KEY_ACTIVE_MC_UUID, activeUuid)
        } else {
            removeSecret(KEY_ACTIVE_MC_UUID)
        }
    }

    fun loadMinecraftAccounts(): Pair<List<LinkedMinecraftAccount>, String?> {
        val json = readSecret(KEY_MC_ACCOUNTS) ?: return emptyList<LinkedMinecraftAccount>() to null
        val activeUuid = readSecret(KEY_ACTIVE_MC_UUID)
        return try {
            val arr = JSONArray(json)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        LinkedMinecraftAccount(
                            uuid = obj.optString("uuid"),
                            username = obj.optString("username"),
                            skinUrl = obj.optString("skinUrl"),
                            ownsMinecraftJava = obj.optBoolean("ownsMinecraftJava", false),
                            msAccessToken = obj.optString("msAccessToken"),
                            msRefreshToken = obj.optString("msRefreshToken"),
                            mcAccessToken = obj.optString("mcAccessToken"),
                            mcTokenExpiresAtEpochMs = obj.optLong("mcTokenExpiresAtEpochMs", 0L),
                            linkedAtEpochMs = obj.optLong("linkedAtEpochMs", 0L)
                        )
                    )
                }
            }
            list to activeUuid
        } catch (_: Exception) {
            emptyList<LinkedMinecraftAccount>() to null
        }
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "nexvoro_aes256_gcm_vault_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
        private const val PREFS_NAME = "nexvoro_encrypted_vault_prefs"
        private const val KEY_MC_ACCOUNTS = "mc_accounts_v1"
        private const val KEY_ACTIVE_MC_UUID = "mc_active_uuid_v1"
        const val KEY_DAILY_ACCESS_TOKEN = "nexvoro_daily_token_v1"

        fun generateRandomToken(prefix: String = "NXV"): Pair<String, String> {
            val bytes = ByteArray(24)
            SecureRandom().nextBytes(bytes)
            val hex = bytes.joinToString("") { "%02x".format(it) }
            val fullToken = "${prefix}_${hex}"
            val safePrefix = "${prefix}-${hex.take(4).uppercase()}"
            return fullToken to safePrefix
        }

        fun sha256Hex(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
