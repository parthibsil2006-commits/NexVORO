package com.example.data.youtube

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.MessageDigest
import kotlin.coroutines.resume

private const val AUTH_TAG = "GoogleYouTubeAuth"

const val FOUNDER_ADMIN_EMAIL = "parthib.sil2006@gmail.com"

data class VerifiedGoogleAccount(
    val email: String,
    val displayName: String,
    val photoUrl: String,
    val emailVerified: Boolean,
    val isFounderAdmin: Boolean
)

sealed interface YouTubeAuthFlowResult {
    data class AccessTokenReady(val accessToken: String) : YouTubeAuthFlowResult
    data class NeedsConsentDialog(val intentSender: IntentSender) : YouTubeAuthFlowResult
    data class SignedInAccountOnly(val account: VerifiedGoogleAccount, val reason: String) : YouTubeAuthFlowResult
    data class Failure(val message: String) : YouTubeAuthFlowResult
}

class GoogleYouTubeAuthManager(private val context: Context) {

    private val requestedScopes: List<Scope> = listOf(
        Scope("https://www.googleapis.com/auth/youtube.readonly"),
        Scope("https://www.googleapis.com/auth/youtube.upload"),
        Scope("https://www.googleapis.com/auth/youtube.force-ssl"),
        Scope("https://www.googleapis.com/auth/yt-analytics.readonly"),
        Scope("https://www.googleapis.com/auth/userinfo.email"),
        Scope("https://www.googleapis.com/auth/userinfo.profile")
    )

    private fun lookupStringResource(name: String): String? = runCatching {
        val resId = context.resources.getIdentifier(name, "string", context.packageName)
        if (resId != 0) context.getString(resId).takeIf { it.isNotBlank() } else null
    }.getOrNull()

    private fun getRuntimeApkSha1(): String = runCatching {
        val pm = context.packageManager
        val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        }
        if (certBytes == null) return@runCatching "UNKNOWN"
        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        digest.joinToString(":") { "%02X".format(it) }
    }.getOrDefault("UNKNOWN")

    private fun formatApiException(err: Throwable): String {
        return when (err) {
            is ApiException -> {
                val code = err.statusCode
                val label = CommonStatusCodes.getStatusCodeString(code)
                "ApiException(code=$code/$label): ${err.statusMessage ?: err.localizedMessage ?: "unknown"}"
            }
            is GetCredentialCancellationException ->
                "GetCredentialCancellationException(${err.type}): ${err.errorMessage ?: err.message ?: "cancelled"}"
            is NoCredentialException ->
                "NoCredentialException(${err.type}): ${err.errorMessage ?: err.message ?: "no Google account available"}"
            is GetCredentialException ->
                "${err.javaClass.simpleName}(${err.type}): ${err.errorMessage ?: err.message ?: "credential error"}"
            else ->
                "${err.javaClass.simpleName}: ${err.localizedMessage ?: err.message ?: "unknown error"}"
        }
    }

    /**
     * Step 1: Prompts the user to pick their Google Account via Jetpack Credential Manager
     * (using the auto-provisioned OAuth Web Client ID from google-services.json),
     * then requests YouTube OAuth scopes via Google Play Services AuthorizationClient.
     * Always surfaces real error codes, missing Firebase config, and runtime APK SHA-1 on failure.
     */
    suspend fun startOneTapGoogleYouTubeConnect(activity: Activity): YouTubeAuthFlowResult {
        var signedInAccount: VerifiedGoogleAccount? = null
        var credentialErrorDetail: String? = null

        val googleAppId = lookupStringResource("google_app_id")
        val webClientId = lookupStringResource("default_web_client_id")
        val apkSha1 = getRuntimeApkSha1()

        if (googleAppId.isNullOrBlank() || webClientId.isNullOrBlank()) {
            val missing = buildList {
                if (googleAppId.isNullOrBlank()) add("google_app_id")
                if (webClientId.isNullOrBlank()) add("default_web_client_id")
            }.joinToString(", ")
            val msg = "CONFIG_ERROR (missing $missing): This APK was built without a valid app/google-services.json (Web OAuth client). Package=${context.packageName}, APK SHA-1=$apkSha1"
            Log.e(AUTH_TAG, msg)
            return YouTubeAuthFlowResult.Failure(msg)
        }

        // 1. Credential Manager interactive sign-in (single GetSignInWithGoogleOption per request)
        try {
            val credentialManager = CredentialManager.create(activity)
            val googleOption = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val cred = result.credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val email = googleCred.id.trim()
                signedInAccount = VerifiedGoogleAccount(
                    email = email,
                    displayName = googleCred.displayName ?: email.substringBefore('@'),
                    photoUrl = googleCred.profilePictureUri?.toString().orEmpty(),
                    emailVerified = email.contains("@"),
                    isFounderAdmin = email.equals(FOUNDER_ADMIN_EMAIL, ignoreCase = true)
                )
            } else {
                credentialErrorDetail = "UNEXPECTED_CREDENTIAL_TYPE(${cred.type})"
                Log.w(AUTH_TAG, "Unexpected credential type: ${cred.type}")
            }
        } catch (cancel: GetCredentialCancellationException) {
            credentialErrorDetail = formatApiException(cancel)
            Log.w(
                AUTH_TAG,
                "Credential Manager cancelled (also occurs when APK SHA-1 $apkSha1 is not registered in Firebase): $credentialErrorDetail"
            )
        } catch (noCred: NoCredentialException) {
            credentialErrorDetail = formatApiException(noCred)
            Log.w(AUTH_TAG, "Credential Manager NoCredentialException: $credentialErrorDetail")
        } catch (credErr: GetCredentialException) {
            credentialErrorDetail = formatApiException(credErr)
            Log.e(AUTH_TAG, "Credential Manager failed: $credentialErrorDetail", credErr)
        } catch (err: Exception) {
            credentialErrorDetail = formatApiException(err)
            Log.e(AUTH_TAG, "Unexpected Credential Manager exception: $credentialErrorDetail", err)
        }

        // 2. Request official YouTube OAuth 2.0 scopes via Google Play Services AuthorizationClient
        return requestYouTubeOAuthScopes(
            activity = activity,
            fallbackAccount = signedInAccount,
            priorCredentialError = credentialErrorDetail,
            apkSha1 = apkSha1
        )
    }

    suspend fun requestYouTubeOAuthScopes(
        activity: Activity,
        fallbackAccount: VerifiedGoogleAccount? = null,
        priorCredentialError: String? = null,
        apkSha1: String = getRuntimeApkSha1()
    ): YouTubeAuthFlowResult = suspendCancellableCoroutine { cont ->
        val authRequest = AuthorizationRequest.builder()
            .setRequestedScopes(requestedScopes)
            .build()

        Identity.getAuthorizationClient(activity)
            .authorize(authRequest)
            .addOnSuccessListener { result ->
                if (!cont.isActive) return@addOnSuccessListener
                val pending = result.pendingIntent
                val token = result.accessToken
                when {
                    result.hasResolution() && pending != null -> {
                        cont.resume(YouTubeAuthFlowResult.NeedsConsentDialog(pending.intentSender))
                    }
                    !token.isNullOrBlank() -> {
                        cont.resume(YouTubeAuthFlowResult.AccessTokenReady(token))
                    }
                    fallbackAccount != null -> {
                        cont.resume(
                            YouTubeAuthFlowResult.SignedInAccountOnly(
                                account = fallbackAccount,
                                reason = "Signed into Google as ${fallbackAccount.email}. Tap Allow on YouTube permissions to finish channel sync."
                            )
                        )
                    }
                    else -> {
                        val detail = buildString {
                            append("Google Sign-In returned no access token.")
                            if (!priorCredentialError.isNullOrBlank()) append(" CredentialManager: $priorCredentialError.")
                            append(" Package=${context.packageName}, APK SHA-1=$apkSha1")
                        }
                        cont.resume(YouTubeAuthFlowResult.Failure(detail))
                    }
                }
            }
            .addOnFailureListener { err ->
                if (!cont.isActive) return@addOnFailureListener
                val authErr = formatApiException(err)
                Log.e(AUTH_TAG, "AuthorizationClient failed: $authErr (prior=$priorCredentialError, SHA1=$apkSha1)", err)
                if (fallbackAccount != null) {
                    cont.resume(
                        YouTubeAuthFlowResult.SignedInAccountOnly(
                            account = fallbackAccount,
                            reason = "Google account verified (${fallbackAccount.email}). YouTube OAuth warning: $authErr"
                        )
                    )
                } else {
                    val fullError = buildString {
                        append("Sign-In Failed — ")
                        if (!priorCredentialError.isNullOrBlank()) {
                            append("Google Sign-In: $priorCredentialError | ")
                        }
                        append("OAuth: $authErr | Package=${context.packageName} | APK SHA-1=$apkSha1")
                    }
                    cont.resume(YouTubeAuthFlowResult.Failure(fullError))
                }
            }
    }

    fun extractAccessTokenFromConsentResult(activity: Activity, data: Intent?): Result<String> = runCatching {
        val result = Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(data)
        val token = result.accessToken
        if (token.isNullOrBlank()) {
            error("NO_ACCESS_TOKEN: Consent dialog closed without returning an OAuth token. APK SHA-1=${getRuntimeApkSha1()}")
        }
        token
    }.recoverCatching { err ->
        throw IllegalStateException(
            "Consent Failed [${formatApiException(err)}] | Package=${context.packageName} | APK SHA-1=${getRuntimeApkSha1()}",
            err
        )
    }

    suspend fun clearGoogleSignInState() {
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }
}
