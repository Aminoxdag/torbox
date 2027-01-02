package com.torbox.manager.data

import android.util.Base64
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Server account on the owner's existing Supabase project (same one the
 * test/movies sites use). The TorBox API key is encrypted on-device with
 * the account password (PBKDF2-SHA256, 310k iterations, AES-256-GCM —
 * identical format to the websites: {s, i, d} base64) and stored in
 * `torbox_vaults`, where row-level security lets each account read only
 * its own vault. The publishable key below is the public client key
 * already shipped in the websites; it grants nothing without a login.
 */
object SupabaseVault {
    private const val BASE = "https://oudxovsweylsqzeymsfl.supabase.co"
    private const val PUBLISHABLE_KEY = "sb_publishable_V7lGGayjkJAAZ_laJ8JEuw_17Kfjoun"
    private val jsonType = "application/json".toMediaType()
    private val http = OkHttpClient()
    private val gson = Gson()

    data class Session(val accessToken: String, val refreshToken: String, val userId: String, val email: String?)

    sealed interface Result<out T> {
        data class Ok<T>(val value: T) : Result<T>
        data class Err(val message: String) : Result<Nothing>
    }

    /** Google OAuth entry point (provider must be enabled in Supabase). */
    fun googleAuthorizeUrl(): String =
        "$BASE/auth/v1/authorize?provider=google" +
            "&redirect_to=torboxmanager%3A%2F%2Fauth-callback"

    suspend fun signIn(email: String, password: String): Result<Session> =
        authRequest("/auth/v1/token?grant_type=password", email, password)

    suspend fun signUp(email: String, password: String): Result<Session?> {
        val body = JsonObject().apply {
            addProperty("email", email)
            addProperty("password", password)
        }
        return when (val r = request("/auth/v1/signup", "POST", body.toString(), null)) {
            is Result.Err -> r
            is Result.Ok -> {
                val obj = r.value
                if (obj.has("access_token")) Result.Ok(parseSession(obj))
                else Result.Ok(null) // email confirmation required
            }
        }
    }

    suspend fun refresh(refreshToken: String): Result<Session> {
        val body = JsonObject().apply { addProperty("refresh_token", refreshToken) }
        return when (val r = request(
            "/auth/v1/token?grant_type=refresh_token", "POST", body.toString(), null
        )) {
            is Result.Err -> r
            is Result.Ok -> Result.Ok(parseSession(r.value))
        }
    }

    suspend fun userFromAccessToken(accessToken: String): Result<Session> =
        when (val r = request("/auth/v1/user", "GET", null, accessToken)) {
            is Result.Err -> r
            is Result.Ok -> Result.Ok(
                Session(
                    accessToken = accessToken,
                    refreshToken = "",
                    userId = r.value.get("id")?.asString ?: "",
                    email = r.value.get("email")?.asString
                )
            )
        }

    /** Raw vault JSON object ({s,i,d} and optionally {g:1}) or null. */
    suspend fun fetchVault(session: Session): Result<JsonObject?> {
        val path = "/rest/v1/torbox_vaults?select=vault&user_id=eq.${session.userId}"
        return when (val r = requestArray(path, session.accessToken)) {
            is Result.Err -> r
            is Result.Ok -> {
                val rows = r.value
                if (rows.size() == 0) Result.Ok(null)
                else Result.Ok(rows[0].asJsonObject.getAsJsonObject("vault"))
            }
        }
    }

    /**
     * Upsert the vault, explicitly preserving this account's addons
     * (read first, write back unchanged) so linking from the app can
     * never wipe the websites' addon list.
     */
    /** Favorite keys ("type:itemId") stored in the vault JSON `favs` array. */
    fun favsFromVault(vault: JsonObject?): Set<String> {
        val arr = vault?.getAsJsonArray("favs") ?: return emptySet()
        return arr.mapNotNull { runCatching { it.asString }.getOrNull() }.toSet()
    }

    fun withFavs(vault: JsonObject, favs: Collection<String>): JsonObject {
        val copy = JsonParser.parseString(vault.toString()).asJsonObject
        val arr = com.google.gson.JsonArray()
        favs.sorted().forEach { arr.add(it) }
        copy.add("favs", arr)
        return copy
    }

    /**
     * [exactFavs] true only for an explicit favorites sync (which may
     * remove one user-un-saved item); otherwise existing server favorites
     * are union-merged so a key re-upload can never shrink them.
     */
    suspend fun uploadVault(
        session: Session, vault: JsonObject, exactFavs: Boolean = false
    ): Result<Unit> {
        var keepAddons: com.google.gson.JsonElement? = null
        var existingVault: JsonObject? = null
        val existingPath =
            "/rest/v1/torbox_vaults?select=addons,vault&user_id=eq.${session.userId}"
        when (val r = requestArray(existingPath, session.accessToken)) {
            is Result.Ok -> {
                if (r.value.size() > 0) {
                    val addons = r.value[0].asJsonObject.get("addons")
                    if (addons != null && !addons.isJsonNull) keepAddons = addons
                    existingVault = r.value[0].asJsonObject.getAsJsonObject("vault")
                }
            }
            is Result.Err -> return r
        }
        val finalVault = if (exactFavs) vault else {
            val merged = favsFromVault(existingVault) + favsFromVault(vault)
            if (merged.isEmpty()) vault else withFavs(vault, merged)
        }
        val body = JsonObject().apply {
            addProperty("user_id", session.userId)
            add("vault", finalVault)
            if (keepAddons != null) add("addons", keepAddons)
        }
        return when (val r = request(
            "/rest/v1/torbox_vaults", "POST", body.toString(), session.accessToken,
            extraHeaders = mapOf("Prefer" to "resolution=merge-duplicates")
        )) {
            is Result.Err -> r
            is Result.Ok -> Result.Ok(Unit)
        }
    }

    // ---- vault crypto (same format as the websites) ----

    fun encryptVault(password: String, apiKey: String): JsonObject {
        val random = SecureRandom()
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(128, iv))
        val data = cipher.doFinal(apiKey.toByteArray(Charsets.UTF_8))
        return JsonObject().apply {
            addProperty("s", b64(salt))
            addProperty("i", b64(iv))
            addProperty("d", b64(data))
        }
    }

    /** Vault for Google-linked accounts (no password): key derived from the
     *  account id; row-level security is the access control. Marked g=1. */
    fun encryptVaultForGoogle(userId: String, apiKey: String): JsonObject =
        encryptVault("google:$userId:torbox-manager", apiKey).apply {
            addProperty("g", 1)
        }

    fun decryptVault(password: String, vault: JsonObject): String {
        val salt = unb64(vault.get("s").asString)
        val iv = unb64(vault.get("i").asString)
        val data = unb64(vault.get("d").asString)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(data), Charsets.UTF_8)
    }

    fun decryptGoogleVault(userId: String, vault: JsonObject): String =
        decryptVault("google:$userId:torbox-manager", vault)

    fun isGoogleVault(vault: JsonObject): Boolean =
        vault.has("g") && vault.get("g").asInt == 1

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, 310_000, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    private fun b64(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun unb64(value: String): ByteArray = Base64.decode(value, Base64.DEFAULT)

    // ---- HTTP ----

    private suspend fun authRequest(
        path: String, email: String, password: String
    ): Result<Session> {
        val body = JsonObject().apply {
            addProperty("email", email)
            addProperty("password", password)
        }
        return when (val r = request(path, "POST", body.toString(), null)) {
            is Result.Err -> r
            is Result.Ok -> Result.Ok(parseSession(r.value))
        }
    }

    private fun parseSession(obj: JsonObject): Session {
        val user = obj.getAsJsonObject("user")
        return Session(
            accessToken = obj.get("access_token")?.asString ?: "",
            refreshToken = obj.get("refresh_token")?.asString ?: "",
            userId = user?.get("id")?.asString ?: "",
            email = user?.get("email")?.asString
        )
    }

    private suspend fun request(
        path: String,
        method: String,
        body: String?,
        accessToken: String?,
        extraHeaders: Map<String, String> = emptyMap()
    ): Result<JsonObject> = withContext(Dispatchers.IO) {
        try {
            val builder = Request.Builder()
                .url(BASE + path)
                .header("apikey", PUBLISHABLE_KEY)
                .header("Content-Type", "application/json")
            if (accessToken != null) builder.header("Authorization", "Bearer $accessToken")
            extraHeaders.forEach { (k, v) -> builder.header(k, v) }
            when (method) {
                "POST" -> builder.post((body ?: "{}").toRequestBody(jsonType))
                else -> builder.get()
            }
            http.newCall(builder.build()).execute().use { response ->
                val text = response.body?.string().orEmpty()
                val parsed = try {
                    if (text.isBlank()) JsonObject()
                    else JsonParser.parseString(text).let {
                        if (it.isJsonObject) it.asJsonObject else JsonObject()
                    }
                } catch (_: Exception) { JsonObject() }
                if (response.isSuccessful) Result.Ok(parsed)
                else Result.Err(errorMessage(parsed, response.code))
            }
        } catch (e: Exception) {
            Result.Err(e.message ?: "Network error")
        }
    }

    private suspend fun requestArray(
        path: String, accessToken: String
    ): Result<com.google.gson.JsonArray> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(BASE + path)
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            http.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val parsed = try {
                        JsonParser.parseString(text).asJsonObject
                    } catch (_: Exception) { JsonObject() }
                    return@withContext Result.Err(errorMessage(parsed, response.code))
                }
                val element = JsonParser.parseString(text.ifBlank { "[]" })
                Result.Ok(if (element.isJsonArray) element.asJsonArray else com.google.gson.JsonArray())
            }
        } catch (e: Exception) {
            Result.Err(e.message ?: "Network error")
        }
    }

    private fun errorMessage(obj: JsonObject, code: Int): String =
        obj.get("msg")?.asString
            ?: obj.get("message")?.asString
            ?: obj.get("error_description")?.asString
            ?: obj.get("error")?.asString
            ?: "HTTP $code"
}
