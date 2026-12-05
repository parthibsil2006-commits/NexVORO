package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.ui.components.NexvoroGlassCard
import com.example.ui.theme.NexvoroCyberPurple
import com.example.ui.theme.NexvoroElectricBlue
import com.example.ui.theme.NexvoroEmerald
import com.example.ui.theme.NexvoroVoidBlack
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.text.input.KeyboardType
import com.example.ui.theme.NexvoroAmber
import com.example.ui.theme.NexvoroBorder
import com.example.ui.theme.NexvoroCrimson
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.util.concurrent.TimeUnit

private fun resolveDefaultWebClientId(context: Context): String? {
    val primaryId = context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName
    )
    val resId = if (primaryId != 0) {
        primaryId
    } else {
        context.resources.getIdentifier("default_web_client_id", "string", "com.example")
    }
    if (resId == 0) return null
    return runCatching { context.getString(resId) }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (FirebaseApp.getApps(context).isEmpty()) {
        onUnauthenticated()
        return
    }
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = resolveDefaultWebClientId(context)
        ?: run {
            onUnauthenticated()
            return
        }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = withTimeout(3_500L) {
                credentialManager.getCredential(context, request).credential
            }
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    if (FirebaseApp.getApps(context).isEmpty()) {
        onAuthError("Firebase is not configured in this APK build. Add GOOGLE_SERVICES_JSON and DEBUG_KEYSTORE_BASE64 in GitHub Secrets, rebuild, and reinstall.")
        return
    }
    val clientId = resolveDefaultWebClientId(context)
        ?: run {
            onAuthError("Google Sign-In configuration missing: add GOOGLE_SERVICES_JSON in GitHub Secrets and rebuild.")
            return
        }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val activity = context as? Activity
                ?: run {
                    onAuthError("Activity context required for Google Sign-In")
                    return@launch
                }
            val cred = withTimeout(60_000L) {
                credentialManager.getCredential(activity, request).credential
            }
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type received.")
            }
        } catch (_: TimeoutCancellationException) {
            onAuthError("Google Sign-In timed out. Please tap Sign in with Google again.")
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed. Please try again.")
        }
    }
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var isCheckingAuto by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Firebase Phone Authentication (Mobile Number + OTP) state
    var countryCode by remember { mutableStateOf("+91") }
    var phoneDigits by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var isOtpSending by remember { mutableStateOf(false) }
    var isOtpVerifying by remember { mutableStateOf(false) }
    var otpStatusMessage by remember { mutableStateOf<String?>(null) }
    var otpErrorMessage by remember { mutableStateOf<String?>(null) }
    var resendCountdownSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(resendCountdownSec) {
        if (resendCountdownSec > 0) {
            delay(1000L)
            resendCountdownSec -= 1
        }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isCheckingAuto = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isCheckingAuto = false
            },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NexvoroVoidBlack)
    ) {
        // Full-bleed hero artwork header with obsidian gradient scrim
        Image(
            painter = painterResource(id = R.drawable.img_nexvoro_hero_1796494227101),
            contentDescription = stringResource(R.string.cd_hero_banner),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            NexvoroVoidBlack.copy(alpha = 0.25f),
                            NexvoroVoidBlack.copy(alpha = 0.78f),
                            NexvoroVoidBlack
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(36.dp))
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .border(
                            2.dp,
                            Brush.linearGradient(listOf(NexvoroElectricBlue, NexvoroCyberPurple)),
                            RoundedCornerShape(24.dp)
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_nexvoro_icon_1796494226682),
                        contentDescription = stringResource(R.string.cd_nexvoro_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(Modifier.height(18.dp))
                Text(
                    text = stringResource(R.string.brand_headline),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = NexvoroCyberPurple.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, NexvoroCyberPurple.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "ULTIMATE EDITION",
                        style = MaterialTheme.typography.labelMedium,
                        color = NexvoroElectricBlue,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Mobile-first Minecraft: Java Edition Launcher Manager, Official Microsoft OAuth, Live Server Ping, Modrinth & Cloud Account Sync.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(24.dp))

                NexvoroGlassCard(glowAccent = true) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = NexvoroElectricBlue)
                        Column {
                            Text("Official Microsoft OAuth & Ownership", style = MaterialTheme.typography.titleSmall)
                            Text("Verifies genuine Minecraft: Java Edition licenses via Microsoft Device Code + Xbox Live.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.SportsEsports, contentDescription = null, tint = NexvoroCyberPurple)
                        Column {
                            Text("Live TCP Server Ping & Cross-Play", style = MaterialTheme.typography.titleSmall)
                            Text("Real Java SLP status checks, Geyser/Floodgate guides, and RCON server console.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = NexvoroEmerald)
                        Column {
                            Text("Zero-Trust Nexvoro Cloud Account", style = MaterialTheme.typography.titleSmall)
                            Text("24-hour rotating access tokens, Android Keystore encryption, and role-gated Admin Panel.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                if (errorMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                            }
                        )
                    },
                    enabled = !isLoading && !isCheckingAuto && !isOtpSending && !isOtpVerifying,
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NexvoroElectricBlue,
                        contentColor = NexvoroVoidBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading || isCheckingAuto) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = NexvoroVoidBlack,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (isCheckingAuto) "Checking session..." else "Signing in...",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Icon(Icons.Outlined.CloudDone, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.sign_in_google),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // OR DIVIDER BETWEEN GOOGLE (GMAIL) AND MOBILE NUMBER OTP
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = NexvoroBorder)
                    Text(
                        text = stringResource(R.string.auth_or_divider),
                        style = MaterialTheme.typography.labelLarge,
                        color = NexvoroElectricBlue,
                        fontWeight = FontWeight.Bold
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = NexvoroBorder)
                }

                // MOBILE NUMBER + OTP (FIREBASE PHONE AUTH)
                val fullE164Phone = buildString {
                    val ccClean = "+" + countryCode.filter(Char::isDigit)
                    append(if (ccClean == "+") "+91" else ccClean)
                    append(phoneDigits.filter(Char::isDigit))
                }

                fun triggerPhoneOtpVerification(forceResend: Boolean) {
                    if (FirebaseApp.getApps(context).isEmpty()) {
                        otpErrorMessage = "Firebase is not configured in this APK build. Add app/google-services.json (or GitHub Secret GOOGLE_SERVICES_JSON) and rebuild."
                        return
                    }
                    val activity = context as? Activity
                    if (activity == null) {
                        otpErrorMessage = "Activity context required for SMS OTP verification."
                        return
                    }
                    val digitsOnly = phoneDigits.filter(Char::isDigit)
                    if (digitsOnly.length < 7) {
                        otpErrorMessage = "Please enter a valid mobile number with at least 7 digits."
                        return
                    }
                    if (isLikelyAndroidEmulator()) {
                        otpErrorMessage = "SMS OTP requires Google Play Integrity & reCAPTCHA, which cannot bind to Play Store on an Android emulator (error -9). Use 'Sign in with Google' above here, or install the APK on a real phone after enabling Authentication -> Sign-in method -> Phone in Firebase Console."
                        return
                    }
                    errorMessage = null
                    otpErrorMessage = null
                    otpStatusMessage = null
                    isOtpSending = true

                    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                            isOtpSending = false
                            isOtpVerifying = true
                            scope.launch {
                                try {
                                    Firebase.auth.signInWithCredential(credential).await()
                                    isOtpVerifying = false
                                    onAuthSuccess()
                                } catch (e: Exception) {
                                    isOtpVerifying = false
                                    otpErrorMessage = e.localizedMessage ?: "Automatic OTP verification failed."
                                }
                            }
                        }

                        override fun onVerificationFailed(e: FirebaseException) {
                            isOtpSending = false
                            val raw = e.message.orEmpty()
                            otpErrorMessage = when {
                                raw.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
                                    raw.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
                                    raw.contains("not enabled", ignoreCase = true) ->
                                    "Phone OTP login is not enabled yet. Open Firebase Console -> Authentication -> Sign-in method -> enable Phone."
                                raw.contains("Integrity API error", ignoreCase = true) ||
                                    raw.contains("CANNOT_BIND_TO_SERVICE", ignoreCase = true) ||
                                    raw.contains("Recaptcha", ignoreCase = true) ||
                                    raw.contains("reCAPTCHA", ignoreCase = true) ||
                                    raw.contains("MISSING_CLIENT_IDENTIFIER", ignoreCase = true) ->
                                    "SMS OTP verification could not bind Google Play Integrity / reCAPTCHA on this device (Play Store missing or outdated, or reCAPTCHA not configured in Firebase Console). Please use Sign in with Google above, or test Mobile OTP on a physical phone after enabling Phone Auth in Firebase Console."
                                raw.contains("APP_NOT_AUTHORIZED", ignoreCase = true) ->
                                    "App signing SHA-1/SHA-256 is not authorized for Phone Auth on this Firebase project."
                                e is FirebaseAuthInvalidCredentialsException ->
                                    "Invalid phone number or verification request (${e.localizedMessage ?: "check country code"})."
                                e is FirebaseTooManyRequestsException ->
                                    "SMS OTP quota temporarily exceeded for this device/number. Please try again later."
                                else -> e.localizedMessage ?: "Failed to send SMS OTP."
                            }
                        }

                        override fun onCodeSent(
                            sentVerificationId: String,
                            token: PhoneAuthProvider.ForceResendingToken
                        ) {
                            isOtpSending = false
                            verificationId = sentVerificationId
                            resendToken = token
                            resendCountdownSec = 60
                            otpStatusMessage = "OTP code sent via SMS to $fullE164Phone"
                        }
                    }

                    try {
                        val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
                            .setPhoneNumber(fullE164Phone)
                            .setTimeout(60L, TimeUnit.SECONDS)
                            .setActivity(activity)
                            .setCallbacks(callbacks)

                        if (forceResend && resendToken != null) {
                            builder.setForceResendingToken(resendToken!!)
                        }

                        PhoneAuthProvider.verifyPhoneNumber(builder.build())
                    } catch (e: Exception) {
                        isOtpSending = false
                        otpErrorMessage = e.localizedMessage ?: "Could not start SMS OTP verification."
                    }
                }

                NexvoroGlassCard(glowAccent = true, accentColor = NexvoroCyberPurple) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = NexvoroCyberPurple)
                        Column {
                            Text(
                                text = stringResource(R.string.sign_in_phone_otp),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Requires Phone Sign-In enabled in Firebase Console & updated Play Store on device",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (otpErrorMessage != null) {
                        Surface(
                            color = NexvoroCrimson.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, NexvoroCrimson.copy(alpha = 0.55f)),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = otpErrorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (otpStatusMessage != null) {
                        Text(
                            text = otpStatusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = NexvoroEmerald
                        )
                    }

                    if (verificationId == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = countryCode,
                                onValueChange = { input ->
                                    val digits = input.filter(Char::isDigit).take(4)
                                    countryCode = "+$digits"
                                },
                                label = { Text("Code") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .width(92.dp)
                                    .testTag("phone_country_code_input")
                            )
                            OutlinedTextField(
                                value = phoneDigits,
                                onValueChange = { phoneDigits = it.filter(Char::isDigit).take(14) },
                                label = { Text("Mobile Number") },
                                placeholder = { Text("9876543210") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("phone_number_input")
                            )
                        }

                        Button(
                            onClick = { triggerPhoneOtpVerification(forceResend = false) },
                            enabled = !isLoading && !isCheckingAuto && !isOtpSending && phoneDigits.filter(Char::isDigit).length >= 7,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NexvoroCyberPurple,
                                contentColor = Color.White
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("send_otp_button")
                        ) {
                            if (isOtpSending) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Sending OTP...")
                            } else {
                                Icon(Icons.Default.Sms, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Send OTP", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = otpCode,
                            onValueChange = { otpCode = it.filter(Char::isDigit).take(6) },
                            label = { Text("Enter 6-Digit SMS OTP") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("otp_code_input")
                        )

                        Button(
                            onClick = {
                                val vId = verificationId ?: return@Button
                                val code = otpCode.trim()
                                if (code.length < 4) {
                                    otpErrorMessage = "Enter the verification OTP received via SMS."
                                    return@Button
                                }
                                otpErrorMessage = null
                                isOtpVerifying = true
                                scope.launch {
                                    try {
                                        val cred = PhoneAuthProvider.getCredential(vId, code)
                                        Firebase.auth.signInWithCredential(cred).await()
                                        isOtpVerifying = false
                                        onAuthSuccess()
                                    } catch (e: Exception) {
                                        isOtpVerifying = false
                                        otpErrorMessage = e.localizedMessage ?: "Invalid or expired OTP code."
                                    }
                                }
                            },
                            enabled = !isOtpVerifying && otpCode.length >= 4,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NexvoroEmerald,
                                contentColor = NexvoroVoidBlack
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("verify_otp_button")
                        ) {
                            if (isOtpVerifying) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = NexvoroVoidBlack,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Verifying OTP...", fontWeight = FontWeight.Bold)
                            } else {
                                Text("Verify OTP & Sign In", fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { triggerPhoneOtpVerification(forceResend = true) },
                                enabled = resendCountdownSec == 0 && !isOtpSending && resendToken != null
                            ) {
                                Text(
                                    text = if (resendCountdownSec > 0) "Resend OTP (${resendCountdownSec}s)" else "Resend OTP",
                                    color = if (resendCountdownSec == 0) NexvoroElectricBlue else NexvoroAmber
                                )
                            }
                            TextButton(
                                onClick = {
                                    verificationId = null
                                    otpCode = ""
                                    otpStatusMessage = null
                                    otpErrorMessage = null
                                    errorMessage = null
                                }
                            ) {
                                Text("Change Number", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = stringResource(R.string.mojang_disclaimer),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }
}

private fun isLikelyAndroidEmulator(): Boolean {
    return (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic")) ||
        Build.FINGERPRINT.startsWith("generic") ||
        Build.FINGERPRINT.startsWith("unknown") ||
        Build.HARDWARE.contains("goldfish") ||
        Build.HARDWARE.contains("ranchu") ||
        Build.MODEL.contains("google_sdk") ||
        Build.MODEL.contains("Emulator") ||
        Build.MODEL.contains("Android SDK built for") ||
        Build.PRODUCT.contains("sdk_gphone") ||
        Build.PRODUCT.contains("emulator") ||
        Build.PRODUCT.contains("simulator")
}
