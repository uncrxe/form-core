package com.formcore.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormBrandLogo
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.isOff
import com.formcore.core.model.OnboardingLaunchState
import com.formcore.feature.onboarding.OnboardingRoute

@Composable
fun FormLaunchGate(
    launchState: OnboardingLaunchState,
    modifier: Modifier = Modifier,
    onboardingContent: @Composable () -> Unit = { OnboardingRoute() },
    mainContent: @Composable () -> Unit = { FormAppRoot() },
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val routeKey = when (launchState) {
        OnboardingLaunchState.Loading -> 0
        is OnboardingLaunchState.Required -> 1
        OnboardingLaunchState.Completed -> 2
    }

    AnimatedContent(
        targetState = routeKey,
        transitionSpec = {
            if (animationMode.isOff) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                fadeIn(animationSpec = tween(160, easing = FormMotion.IosEase)) togetherWith
                    fadeOut(animationSpec = tween(120, easing = FormMotion.ExitEase))
            }
        },
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg),
        label = "launchGateTransition",
    ) { stateKey ->
        when (stateKey) {
            0 -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.canvasBg)
                        .statusBarsPadding()
                        .testTag("launch_gate_loading"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        FormBrandLogo(
                            size = 72.dp,
                            cornerRadius = 18.dp,
                            contentDescription = "form core",
                        )
                        Text(
                            text = "form core",
                            style = MaterialTheme.typography.labelLarge.copy(
                                letterSpacing = 1.6.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = colors.mintPrimary,
                        )
                    }
                }
            }
            1 -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("launch_gate_onboarding"),
                ) {
                    onboardingContent()
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("launch_gate_main"),
                ) {
                    mainContent()
                }
            }
        }
    }
}
