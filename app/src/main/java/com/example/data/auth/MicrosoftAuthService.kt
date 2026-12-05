package com.example.data.auth

import com.example.BuildConfig
import com.example.data.security.LinkedMinecraftAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class MicrosoftDeviceCodeResponse(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresInSec: Int,
    val intervalSec: Int,
    val message: String
)

sealed interface DeviceCodePollResult {
    data object Pending : DeviceCodePollResult
    data object SlowDown : DeviceCodePollResult
    data object Expired : DeviceCodePollResult
    data class Failed(val reason: String) : DeviceCodePollResult
    data class Authenticated(val account: LinkedMinecraftAccount) : DeviceCodePollResult
}

/**
 * Genuine Microsoft OAuth 2.0 Device Code -> Xbox Live (XBL) -> XSTS -> Minecraft Services
 * -> Entitlements (Java Ownership Verification) -> Minecraft Profile chain.
 * Never displays fake login screens, never collects Microsoft passwords, and never bypasses
 * official Minecraft: Java Edition ownership checks.
 */
class MicrosoftAuthService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun isClientIdConfigured(): Boolean {
        val cid = BuildConfig.MICROSOFT_CLIENT_ID.trim()
        return cid.isNotBlank() && cid != "CONFIGURE_IN_AISTUDIO_SECRETS"
    }

    suspend fun requestDeviceCode(): Result<MicrosoftDeviceCodeResponse> = withContext(Dispatchers.IO) {
        if (!isClientIdConfigured()) {
            return@withContext Result.failure(
                IllegalStateException(
                    "MICROSOFT_CLIENT_ID is not configured. Register a free public-client Azure App (Personal Microsoft accounts) and set MICROSOFT_CLIENT_ID in the AI Studio Secrets panel."
                )
            )
        }
        try {
            val form = FormBody.Builder()
                .add("client_id", BuildConfig.MICROSOFT_CLIENT_ID.trim())
                .add("scope", "XboxLive.signin offline_access")
                .build()
            val req = Request.Builder()
                .url(MS_DEVICE_CODE_URL)
                .post(form)
                .build()
            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                val json = JSONObject(bodyStr)
                if (!resp.isSuccessful) {
                    val desc = json.optString("error_description", "Microsoft OAuth error (${resp.code})")
                    return@withContext Result.failure(IllegalStateException(desc))
                }
                Result.success(
                    MicrosoftDeviceCodeResponse(
                        deviceCode = json.getString("device_code"),
                        userCode = json.getString("user_code"),
                        verificationUri = json.optString("verification_uri", "https://www.microsoft.com/link"),
                        expiresInSec = json.optInt("expires_in", 900),
                        intervalSec = json.optInt("interval", 5),
                        message = json.optString("message", "Open microsoft.com/link and enter the code.")
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pollDeviceCodeAndVerifyMinecraft(deviceCode: String): DeviceCodePollResult = withContext(Dispatchers.IO) {
        if (!isClientIdConfigured()) {
            return@withContext DeviceCodePollResult.Failed("MICROSOFT_CLIENT_ID not configured in AI Studio Secrets.")
        }
        try {
            val form = FormBody.Builder()
                .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
                .add("client_id", BuildConfig.MICROSOFT_CLIENT_ID.trim())
                .add("device_code", deviceCode)
                .build()
            val req = Request.Builder().url(MS_TOKEN_URL).post(form).build()
            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                val json = JSONObject(bodyStr)
                if (!resp.isSuccessful) {
                    return@withContext when (json.optString("error")) {
                        "authorization_pending" -> DeviceCodePollResult.Pending
                        "slow_down" -> DeviceCodePollResult.SlowDown
                        "expired_token" -> DeviceCodePollResult.Expired
                        else -> DeviceCodePollResult.Failed(
                            json.optString("error_description", "Microsoft sign-in failed (${resp.code})")
                        )
                    }
                }
                val msAccessToken = json.getString("access_token")
                val msRefreshToken = json.optString("refresh_token", "")
                completeXboxAndMinecraftChain(msAccessToken, msRefreshToken)
            }
        } catch (e: Exception) {
            DeviceCodePollResult.Failed(e.localizedMessage ?: "Network error contacting Microsoft OAuth")
        }
    }

    suspend fun refreshAccountTokens(account: LinkedMinecraftAccount): Result<LinkedMinecraftAccount> =
        withContext(Dispatchers.IO) {
            if (!isClientIdConfigured()) {
                return@withContext Result.failure(IllegalStateException("MICROSOFT_CLIENT_ID is not configured."))
            }
            if (account.msRefreshToken.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Refresh token unavailable. Please re-link Microsoft account."))
            }
            try {
                val form = FormBody.Builder()
                    .add("client_id", BuildConfig.MICROSOFT_CLIENT_ID.trim())
                    .add("grant_type", "refresh_token")
                    .add("refresh_token", account.msRefreshToken)
                    .add("scope", "XboxLive.signin offline_access")
                    .build()
                val req = Request.Builder().url(MS_TOKEN_URL).post(form).build()
                client.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    val json = JSONObject(bodyStr)
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException(json.optString("error_description", "Token refresh expired. Please sign in again."))
                        )
                    }
                    val newAccess = json.getString("access_token")
                    val newRefresh = json.optString("refresh_token", account.msRefreshToken)
                    when (val chain = completeXboxAndMinecraftChain(newAccess, newRefresh)) {
                        is DeviceCodePollResult.Authenticated -> Result.success(chain.account)
                        is DeviceCodePollResult.Failed -> Result.failure(IllegalStateException(chain.reason))
                        else -> Result.failure(IllegalStateException("Unexpected token refresh state."))
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun completeXboxAndMinecraftChain(
        msAccessToken: String,
        msRefreshToken: String
    ): DeviceCodePollResult {
        // Step 1: Xbox Live authentication
        val xblBody = JSONObject().apply {
            put("Properties", JSONObject().apply {
                put("AuthMethod", "RPS")
                put("SiteName", "user.auth.xboxlive.com")
                put("RpsTicket", "d=$msAccessToken")
            })
            put("RelyingParty", "http://auth.xboxlive.com")
            put("TokenType", "JWT")
        }
        val xblReq = Request.Builder()
            .url(XBL_AUTH_URL)
            .header("Accept", "application/json")
            .post(xblBody.toString().toRequestBody(jsonMediaType))
            .build()

        val (xblToken, uhs) = client.newCall(xblReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return DeviceCodePollResult.Failed("Xbox Live authentication failed (HTTP ${resp.code}).")
            }
            val obj = JSONObject(raw)
            val token = obj.getString("Token")
            val hash = obj.getJSONObject("DisplayClaims").getJSONArray("xui").getJSONObject(0).getString("uhs")
            token to hash
        }

        // Step 2: XSTS authorization for Minecraft Services
        val xstsBody = JSONObject().apply {
            put("Properties", JSONObject().apply {
                put("SandboxId", "RETAIL")
                put("UserTokens", JSONArray().put(xblToken))
            })
            put("RelyingParty", "rp://api.minecraftservices.com/")
            put("TokenType", "JWT")
        }
        val xstsReq = Request.Builder()
            .url(XSTS_AUTH_URL)
            .header("Accept", "application/json")
            .post(xstsBody.toString().toRequestBody(jsonMediaType))
            .build()

        val xstsToken = client.newCall(xstsReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val xerr = runCatching { JSONObject(raw).optLong("XErr", 0L) }.getOrDefault(0L)
                val friendly = when (xerr) {
                    2148916233L -> "This Microsoft account has no Xbox profile. Sign in at xbox.com first."
                    2148916235L -> "Xbox Live is not available in your country/region."
                    2148916238L -> "Child account detected: a parent must add this account to a Microsoft Family group."
                    else -> "Xbox XSTS authorization failed (HTTP ${resp.code}, XErr=$xerr)."
                }
                return DeviceCodePollResult.Failed(friendly)
            }
            JSONObject(raw).getString("Token")
        }

        // Step 3: Minecraft Services Login with Xbox
        val mcLoginBody = JSONObject().apply {
            put("identityToken", "XBL3.0 x=$uhs;$xstsToken")
        }
        val mcLoginReq = Request.Builder()
            .url(MC_LOGIN_URL)
            .header("Accept", "application/json")
            .post(mcLoginBody.toString().toRequestBody(jsonMediaType))
            .build()

        val (mcAccessToken, expiresInSec) = client.newCall(mcLoginReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return DeviceCodePollResult.Failed("Minecraft Services login failed (HTTP ${resp.code}).")
            }
            val obj = JSONObject(raw)
            obj.getString("access_token") to obj.optLong("expires_in", 86400L)
        }

        // Step 4: Verify genuine Minecraft: Java Edition Ownership via official entitlements endpoint
        val entReq = Request.Builder()
            .url(MC_ENTITLEMENTS_URL)
            .header("Authorization", "Bearer $mcAccessToken")
            .get()
            .build()
        val ownsJava = client.newCall(entReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return DeviceCodePollResult.Failed("Could not verify Minecraft ownership (HTTP ${resp.code}).")
            }
            val items = JSONObject(raw).optJSONArray("items") ?: JSONArray()
            var owned = false
            for (i in 0 until items.length()) {
                val name = items.getJSONObject(i).optString("name")
                if (name == "product_minecraft" || name == "game_minecraft") {
                    owned = true
                    break
                }
            }
            owned
        }
        if (!ownsJava) {
            return DeviceCodePollResult.Failed(
                "Minecraft: Java Edition license not found on this Microsoft account. Official ownership is required."
            )
        }

        // Step 5: Fetch real Minecraft Java Profile (UUID, Username, Skin URL)
        val profileReq = Request.Builder()
            .url(MC_PROFILE_URL)
            .header("Authorization", "Bearer $mcAccessToken")
            .get()
            .build()
        val (uuid, username, skinUrl) = client.newCall(profileReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return DeviceCodePollResult.Failed("Failed to load Minecraft Java profile (HTTP ${resp.code}).")
            }
            val obj = JSONObject(raw)
            val id = obj.getString("id")
            val name = obj.getString("name")
            val skins = obj.optJSONArray("skins")
            val skin = if (skins != null && skins.length() > 0) {
                skins.getJSONObject(0).optString("url", "")
            } else ""
            Triple(id, name, skin)
        }

        val now = System.currentTimeMillis()
        return DeviceCodePollResult.Authenticated(
            LinkedMinecraftAccount(
                uuid = uuid,
                username = username,
                skinUrl = skinUrl,
                ownsMinecraftJava = true,
                msAccessToken = msAccessToken,
                msRefreshToken = msRefreshToken,
                mcAccessToken = mcAccessToken,
                mcTokenExpiresAtEpochMs = now + (expiresInSec * 1000L),
                linkedAtEpochMs = now
            )
        )
    }

    companion object {
        private const val MS_DEVICE_CODE_URL = "https://login.microsoftonline.com/consumers/oauth2/v2.0/devicecode"
        private const val MS_TOKEN_URL = "https://login.microsoftonline.com/consumers/oauth2/v2.0/token"
        private const val XBL_AUTH_URL = "https://user.auth.xboxlive.com/user/authenticate"
        private const val XSTS_AUTH_URL = "https://xsts.auth.xboxlive.com/xsts/authorize"
        private const val MC_LOGIN_URL = "https://api.minecraftservices.com/authentication/login_with_xbox"
        private const val MC_ENTITLEMENTS_URL = "https://api.minecraftservices.com/entitlements/mcstore"
        private const val MC_PROFILE_URL = "https://api.minecraftservices.com/minecraft/profile"
    }
}
