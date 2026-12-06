package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.CyberBadgePill
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.NexvoroCardBorderBrush
import com.example.ui.theme.NexvoroVerticalGlow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val infinite = rememberInfiniteTransition(label = "splashPulse")
    val pulseScale by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    LaunchedEffect(Unit) {
        delay(1350L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NexvoroVerticalGlow)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .scale(pulseScale)
                    .clip(RoundedCornerShape(30.dp))
                    .border(2.dp, NexvoroCardBorderBrush, RoundedCornerShape(30.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_nexvoro_ai_icon_1796558621522),
                    contentDescription = stringResource(R.string.cd_app_logo),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.brand_wordmark),
                style = MaterialTheme.typography.displayLarge,
                color = TextPrimary,
                modifier = Modifier.testTag("splash_wordmark")
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.brand_tagline),
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))
            CyberBadgePill(label = stringResource(R.string.developer_credit), accentColor = NeonViolet)
        }
    }
}

private data class OnboardingPageData(
    val badge: String,
    val title: String,
    val body: String,
    val icon: ImageVector
)

@Composable
fun OnboardingScreen(viewModel: com.example.ui.NexvoroViewModel) {
    val pages = listOf(
        OnboardingPageData(
            badge = "NEXVORO AI • VOICE & CHAT",
            title = "Smart NEXVORO AI in Voice & Text Chat",
            body = "Chat by text or talk by smooth background voice in English, Bengali, Hindi, or any world language. Pro coding, live web & news research, AI image & video creation, and saved ChatGPT-style history.",
            icon = Icons.Filled.AutoAwesome
        ),
        OnboardingPageData(
            badge = "VIRAL SCENE-AWARE AUTO-EDIT",
            title = "Upload Video. AI Researches Trends & Edits.",
            body = "NEXVORO watches every scene of your raw video, researches high-view YouTube styles live, downloads matching copyright-free web memes & filters, and edits your timeline locally via Media3.",
            icon = Icons.Filled.MovieCreation
        ),
        OnboardingPageData(
            badge = "GOOGLE SIGN-IN • EXCLUSIVE FOUNDER ADMIN",
            title = "Sign In With Google to Unlock Your Workspace",
            body = "First-time Google Sign-In connects your account & YouTube channel cleanly. Only the verified Founder Gmail (${com.example.data.youtube.FOUNDER_ADMIN_EMAIL}) automatically unlocks the exclusive Founder Admin Panel & Free Unlimited access.",
            icon = Icons.AutoMirrored.Filled.TrendingUp
        )
    )

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val yt by viewModel.youtubeState.collectAsStateWithLifecycle()
    val signedIn by viewModel.signedInGoogleAccount.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? android.app.Activity

    val consentLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (activity != null) {
            viewModel.onGoogleConsentResult(activity, res.data)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_onboarding_cyber_1796558621954),
            contentDescription = stringResource(R.string.cd_onboarding_art),
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(330.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, VoidBlack.copy(alpha = 0.72f), VoidBlack)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CyberBadgePill(label = "NEXVORO AI • PS PARTHIB", accentColor = ElectricCyan)
                CyberBadgePill(label = "GOOGLE LOGIN REQUIRED", accentColor = NeonViolet)
            }

            Spacer(Modifier.weight(1f))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth()
            ) { idx ->
                val page = pages[idx]
                CyberGlassCard(highlighted = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(page.icon, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        CyberBadgePill(label = page.badge, accentColor = NeonViolet)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = page.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = page.body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(pages.size) { i ->
                    val active = pagerState.currentPage == i
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(8.dp)
                            .width(if (active) 28.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (active) ElectricCyan else CyberSurface)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            if (yt.errorMessage.isNotBlank()) {
                Text(
                    text = yt.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = com.example.ui.theme.AlertCrimson,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
            }

            if (signedIn != null) {
                CyberPrimaryButton(
                    text = if (signedIn!!.isFounderAdmin) "Enter Studio (Verified Founder Admin)" else "Enter NEXVORO Studio",
                    testTag = "onboarding_enter_verified_button",
                    onClick = { viewModel.completeOnboarding() }
                )
            } else {
                CyberPrimaryButton(
                    text = "Sign in with Google to Continue",
                    isLoading = yt.isLoading,
                    testTag = "onboarding_google_signin_button",
                    onClick = {
                        if (activity != null) {
                            viewModel.startOneTapGoogleYouTubeConnect(activity) { sender ->
                                consentLauncher.launch(
                                    androidx.activity.result.IntentSenderRequest.Builder(sender).build()
                                )
                            }
                        }
                    }
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "First-time Google Sign-In verifies your account • Founder Admin Panel unlocks exclusively for ${com.example.data.youtube.FOUNDER_ADMIN_EMAIL}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
