package eu.tutorials.waterlevelapp.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import eu.tutorials.waterlevelapp.R
import eu.tutorials.waterlevelapp.Screen
import eu.tutorials.waterlevelapp.ui.theme.AquaGreen
import eu.tutorials.waterlevelapp.ui.theme.Blue
import eu.tutorials.waterlevelapp.ui.theme.DeepBlue
import eu.tutorials.waterlevelapp.ui.theme.LightBlue
import eu.tutorials.waterlevelapp.ui.theme.SkyBlue
import eu.tutorials.waterlevelapp.ui.theme.TealAccent
import eu.tutorials.waterlevelapp.ui.theme.WaterBlue
import eu.tutorials.waterlevelapp.viewmodel.SplashViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


@Composable
fun SplashScreen(
    navController: NavController,
    viewModel: SplashViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()

    val logoScale = remember { Animatable(0f) }
    val logoAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffset = remember { Animatable(0f) }
    val subtitleAlpha = remember { Animatable(0f) }
    val subtitleOffset = remember { Animatable(0f) }
    val dotScale1 = remember { Animatable(0f) }
    val dotScale2 = remember { Animatable(0f) }
    val dotScale3 = remember { Animatable(0f) }
    val shimmer = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        viewModel.checkAuthenticationStatus()

        // Logo animation
        launch {
            logoAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing)
            )
        }

        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = CubicBezierEasing(0.25f, 0.46f, 0.45f, 0.94f))
            )
        }

        // Title animation
        delay(600)
        launch {
            titleAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing)
            )
        }

        launch {
            titleOffset.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing)
            )
        }

        // Subtitle animation
        delay(300)
        launch {
            subtitleAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing)
            )
        }

        launch {
            subtitleOffset.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing)
            )
        }

        delay(2000)
    }

    LaunchedEffect(state.shouldNavigateToLogin, state.shouldNavigateToHome) {
        if (state.shouldNavigateToLogin) {
            navController.navigate(Screen.Login.route) {
                popUpTo(Screen.Splash.route) { inclusive = true }
            }
            viewModel.clearNavigationFlags()
        } else if (state.shouldNavigateToHome) {
            navController.navigate("home_screen") {
                popUpTo(Screen.Splash.route) { inclusive = true }
            }
            viewModel.clearNavigationFlags()
        }
    }

    // Loading dots animation
    LaunchedEffect(Unit) {
        dotScale1.animateTo(
            targetValue = 1f,
            animationSpec = InfiniteRepeatableSpec(
                animation = tween(durationMillis = 1200, easing = EaseInOutCubic),
                repeatMode = RepeatMode.Reverse
            )
        )
    }

    LaunchedEffect(Unit) {
        dotScale2.animateTo(
            targetValue = 1f,
            animationSpec = InfiniteRepeatableSpec(
                animation = tween(durationMillis = 1200, easing = EaseInOutCubic, delayMillis = 200),
                repeatMode = RepeatMode.Reverse
            )
        )
    }

    LaunchedEffect(Unit) {
        dotScale3.animateTo(
            targetValue = 1f,
            animationSpec = InfiniteRepeatableSpec(
                animation = tween(durationMillis = 1200, easing = EaseInOutCubic, delayMillis = 400),
                repeatMode = RepeatMode.Reverse
            )
        )
    }

    // Shimmer effect
    LaunchedEffect(Unit) {
        shimmer.animateTo(
            targetValue = 1f,
            animationSpec = InfiniteRepeatableSpec(
                animation = tween(durationMillis = 2500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1FA3D0),
                        Color(0xFF1E88E5),
                        Color(0xFF1976D2)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.weight(1f))

            // Logo container
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .graphicsLayer {
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                        alpha = logoAlpha.value
                    }
            ) {
                // Shimmer ring background
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val shim = shimmer.value
                    drawCircle(
                        color = Color.White.copy(
                            alpha = (kotlin.math.sin(shim * 3.14f) * 0.1f).coerceIn(0f, 0.1f)
                        ),
                        radius = size.width / 2 + 10.dp.toPx()
                    )
                }

                // Outer circle
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF4FC3F7).copy(alpha = 0.3f),
                                    Color(0xFF0277BD).copy(alpha = 0.1f)
                                ),
                                radius = 150f
                            ),
                            shape = CircleShape
                        )
                        .clip(CircleShape)
                        .border(
                            width = 2.dp,
                            color = Color.White.copy(alpha = 0.6f),
                            shape = CircleShape
                        )
                )

                // Logo image
                Image(
                    painter = painterResource(id = R.drawable.logo),
                    contentDescription = "Water Level Logo",
                    modifier = Modifier
                        .size(140.dp)
                        .align(Alignment.Center)
                )
            }

            Spacer(modifier = Modifier.height(80.dp))

            // Title
            Text(
                text = "Water Level Monitor",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .alpha(titleAlpha.value)
                    .graphicsLayer {
                        translationY = (1f - titleOffset.value) * 30f
                    }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Divider
            Box(
                modifier = Modifier
                    .width(50.dp)
                    .height(3.dp)
                    .background(
                        color = Color.White.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(2.dp)
                    )
                    .alpha(titleAlpha.value)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Subtitle
            Text(
                text = "Central Water Commission",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.95f),
                modifier = Modifier
                    .alpha(subtitleAlpha.value)
                    .graphicsLayer {
                        translationY = (1f - subtitleOffset.value) * 20f
                    }
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Real-time Water Level Monitoring",
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .alpha(subtitleAlpha.value)
                    .graphicsLayer {
                        translationY = (1f - subtitleOffset.value) * 20f
                    }
            )

            Spacer(modifier = Modifier.weight(1f))

            // Loading indicator
            Row(
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(bottom = 60.dp)
            ) {
                LoadingDot(scale = dotScale1.value)
                Spacer(modifier = Modifier.width(8.dp))
                LoadingDot(scale = dotScale2.value)
                Spacer(modifier = Modifier.width(8.dp))
                LoadingDot(scale = dotScale3.value)
            }
        }
    }
}

@Composable
fun LoadingDot(scale: Float) {
    Box(
        modifier = Modifier
            .size(10.dp)
            .background(
                color = Color.White.copy(alpha = 0.8f),
                shape = CircleShape
            )
            .graphicsLayer {
                scaleX = 0.7f + (scale * 0.3f)
                scaleY = 0.7f + (scale * 0.3f)
            }
    )
}