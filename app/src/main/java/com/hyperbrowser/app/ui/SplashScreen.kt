package com.hyperbrowser.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperbrowser.app.R
import kotlinx.coroutines.delay

/**
 * Animated launch screen: rotating planet orbit, travelling rocket, neon logo
 * and a loading progress bar. Calls [onFinished] when the intro completes.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    var started by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (started) 1f else 0.55f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "logo_scale"
    )
    val progress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 1750, easing = FastOutSlowInEasing),
        label = "splash_progress"
    )
    val titleAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 900),
        label = "title_alpha"
    )

    LaunchedEffect(Unit) {
        started = true
        delay(2050)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF050510),
                        Color(0xFF13082E),
                        Color(0xFF050510)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp),
                contentAlignment = Alignment.Center
            ) {
                PlanetOrbitArt(modifier = Modifier.fillMaxSize())
                Image(
                    painter = painterResource(id = R.drawable.ic_hyper_logo),
                    contentDescription = "Hyper Browser logo",
                    modifier = Modifier
                        .size(84.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            alpha = 0.95f
                        }
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "HYPER",
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 8.sp,
                modifier = Modifier.graphicsLayer { alpha = titleAlpha }
            )
            Text(
                text = "B R O W S E R",
                color = Color(0xFFC58BFF),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 5.sp,
                modifier = Modifier.graphicsLayer { alpha = titleAlpha }
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Fast. Private. Yours.",
                color = Color(0xFFA9A9C4),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp,
                modifier = Modifier.graphicsLayer { alpha = titleAlpha }
            )
            Spacer(Modifier.height(34.dp))
            Box(
                modifier = Modifier
                    .width(200.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFFB000FF), Color(0xFF8B20FF), Color(0xFF176BFF))
                            )
                        )
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (progress < 0.98f) "Preparing your browser…" else "Ready",
                color = Color(0xFFA9A9C4),
                fontSize = 11.sp
            )
        }
    }
}
