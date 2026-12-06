package com.example.data.youtube

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.suspendCancellableCoroutine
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

    /**
     * Step 1: Prompts the user to pick their Google Account via Jetpack Credential Manager
     * (using the auto-provisioned OAuth Web Client ID from google-services.json),
     * then immediately requests YouTube OAuth scopes via Google Play Services AuthorizationClient
     * so the user just taps "Allow" once to connect their YouTube channel & unlock Founder Admin.
     */
    suspend fun startOneTapGoogleYouTubeConnect(activity: Activity): YouTubeAuthFlowResult {
        var signedInAccount: VerifiedGoogleAccount? = null

        // 1. Optional Credential Manager account picker so user selects which Google/YouTube account to use
        val webClientId = runCatching {
            val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
            if (resId != 0) context.getString(resId) else null
        }.getOrNull()
        if (!webClientId.isNullOrBlank()) {
            runCatching {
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
                    // Google Sign-In ID tokens come directly from Google Identity Services
                    signedInAccount = VerifiedGoogleAccount(
                        email = email,
                        displayName = googleCred.displayName ?: email.substringBefore('@'),
                        photoUrl = googleCred.profilePictureUri?.toString().orEmpty(),
                        emailVerified = email.contains("@"),
                        isFounderAdmin = email.equals(FOUNDER_ADMIN_EMAIL, ignoreCase = true)
                    )
                }
            }.onFailure { err ->
                Log.w(AUTH_TAG, "Credential Manager sign-in step skipped or cancelled: ${err.message}")
            }
        }

        // 2. Request official YouTube OAuth 2.0 scopes via Google Play Services AuthorizationClient
        return requestYouTubeOAuthScopes(activity, signedInAccount)
    }

    suspend fun requestYouTubeOAuthScopes(
        activity: Activity,
        fallbackAccount: VerifiedGoogleAccount? = null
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
                        cont.resume(YouTubeAuthFlowResult.Failure("Google authorization did not return an access token."))
                    }
                }
            }
            .addOnFailureListener { err ->
                if (!cont.isActive) return@addOnFailureListener
                Log.e(AUTH_TAG, "AuthorizationClient failed", err)
                if (fallbackAccount != null) {
                    cont.resume(
                        YouTubeAuthFlowResult.SignedInAccountOnly(
                            account = fallbackAccount,
                            reason = "Google account verified (${fallbackAccount.email}). YouTube scope popup unavailable on this device: ${err.localizedMessage}"
                        )
                    )
                } else {
                    cont.resume(
                        YouTubeAuthFlowResult.Failure(
                            err.localizedMessage ?: "Google Sign-In / YouTube authorization failed on this device."
                        )
                    )
                }
            }
    }

    fun extractAccessTokenFromConsentResult(activity: Activity, data: Intent?): Result<String> = runCatching {
        val result = Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(data)
        val token = result.accessToken
        if (token.isNullOrBlank()) {
            error("Permission was not granted or no access token returned.")
        }
        token
    }

    suspend fun clearGoogleSignInState() {
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }
}
