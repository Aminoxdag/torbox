package com.torbox.manager.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.dataStore by preferencesDataStore(name = "torbox_manager_prefs")

enum class ThemeMode { DARK, AMOLED, LIGHT, LIQUID_GLASS, ULTRA_AMOLED }

enum class PlayerMode { ASK, INTERNAL, EXTERNAL }

/**
 * Preferences via DataStore. The TorBox API key is encrypted with an
 * Android Keystore-backed AES-256-GCM key before it ever touches disk;
 * only ciphertext + IV are stored. The key never appears in logs.
 */
class SecureStore(private val context: Context) {

    private object Keys {
        val API_CIPHER = stringPreferencesKey("api_key_cipher")
        val API_IV = stringPreferencesKey("api_key_iv")
        val REFRESH_SECONDS = intPreferencesKey("refresh_seconds")
        val THEME = stringPreferencesKey("theme_mode")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val LANGUAGE = stringPreferencesKey("app_language")
        val PLAYER_MODE = stringPreferencesKey("player_mode")
        val SERVER_EMAIL = stringPreferencesKey("server_email")
        val SERVER_REFRESH_CIPHER = stringPreferencesKey("server_refresh_cipher")
        val SERVER_REFRESH_IV = stringPreferencesKey("server_refresh_iv")
    }

    val refreshSeconds: Flow<Int> = context.dataStore.data.map { it[Keys.REFRESH_SECONDS] ?: 30 }
    val themeMode: Flow<ThemeMode> = context.dataStore.data.map {
        runCatching { ThemeMode.valueOf(it[Keys.THEME] ?: "DARK") }.getOrDefault(ThemeMode.DARK)
    }
    val notificationsEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.NOTIFICATIONS] ?: true }

    val language: Flow<String> = context.dataStore.data.map { it[Keys.LANGUAGE] ?: "ar" }

    val playerMode: Flow<PlayerMode> = context.dataStore.data.map {
        when (it[Keys.PLAYER_MODE]) {
            "internal" -> PlayerMode.INTERNAL
            "external" -> PlayerMode.EXTERNAL
            else -> PlayerMode.ASK
        }
    }

    suspend fun setPlayerMode(mode: PlayerMode) =
        context.dataStore.edit {
            it[Keys.PLAYER_MODE] = when (mode) {
                PlayerMode.INTERNAL -> "internal"
                PlayerMode.EXTERNAL -> "external"
                PlayerMode.ASK -> "ask"
            }
        }

    suspend fun setLanguage(code: String) =
        context.dataStore.edit { it[Keys.LANGUAGE] = code }

    suspend fun setRefreshSeconds(seconds: Int) =
        context.dataStore.edit { it[Keys.REFRESH_SECONDS] = seconds }

    suspend fun setThemeMode(mode: ThemeMode) =
        context.dataStore.edit { it[Keys.THEME] = mode.name }

    suspend fun setNotificationsEnabled(enabled: Boolean) =
        context.dataStore.edit { it[Keys.NOTIFICATIONS] = enabled }

    suspend fun saveApiKey(apiKey: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(apiKey.toByteArray(Charsets.UTF_8))
        context.dataStore.edit {
            it[Keys.API_CIPHER] = Base64.encodeToString(encrypted, Base64.NO_WRAP)
            it[Keys.API_IV] = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        }
    }

    suspend fun apiKey(): String? {
        val prefs = context.dataStore.data.first()
        val cipherText = prefs[Keys.API_CIPHER] ?: return null
        val iv = prefs[Keys.API_IV] ?: return null
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE, secretKey(),
                GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP))
            )
            String(cipher.doFinal(Base64.decode(cipherText, Base64.NO_WRAP)), Charsets.UTF_8)
        }.getOrNull()
    }

    val serverEmail: Flow<String?> =
        context.dataStore.data.map { it[Keys.SERVER_EMAIL] }

    suspend fun saveServerSession(email: String?, refreshToken: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(refreshToken.toByteArray(Charsets.UTF_8))
        context.dataStore.edit {
            if (email != null) it[Keys.SERVER_EMAIL] = email
            it[Keys.SERVER_REFRESH_CIPHER] =
                Base64.encodeToString(encrypted, Base64.NO_WRAP)
            it[Keys.SERVER_REFRESH_IV] =
                Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        }
    }

    suspend fun serverRefreshToken(): String? {
        val prefs = context.dataStore.data.first()
        val cipherText = prefs[Keys.SERVER_REFRESH_CIPHER] ?: return null
        val iv = prefs[Keys.SERVER_REFRESH_IV] ?: return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE, secretKey(),
                GCMParameterSpec(128, Base64.decode(iv, Base64.DEFAULT))
            )
            String(
                cipher.doFinal(Base64.decode(cipherText, Base64.DEFAULT)),
                Charsets.UTF_8
            )
        } catch (_: Exception) { null }
    }

    suspend fun clearServerSession() {
        context.dataStore.edit {
            it.remove(Keys.SERVER_EMAIL)
            it.remove(Keys.SERVER_REFRESH_CIPHER)
            it.remove(Keys.SERVER_REFRESH_IV)
        }
    }

    suspend fun clearApiKey() {
        context.dataStore.edit {
            it.remove(Keys.API_CIPHER)
            it.remove(Keys.API_IV)
        }
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val ALIAS = "torbox_manager_api_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
