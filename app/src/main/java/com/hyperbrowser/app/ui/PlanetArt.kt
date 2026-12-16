package com.hyperbrowser.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.hyperbrowser.app.data.WallpaperStyle
import com.hyperbrowser.app.ui.theme.HyperTheme
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Hand-drawn planet, orbit ring and orbiting rocket used by the splash screen
 * and the About screen. Entirely Canvas based so it stays crisp at any size.
 */
@Composable
fun PlanetOrbitArt(
    modifier: Modifier = Modifier,
    primary: Color = Color(0xFF8B20FF),
    neon: Color = Color(0xFFB000FF),
    blue: Color = Color(0xFF176BFF)
) {
    val colors = HyperTheme.colors
    val transition = rememberInfiniteTransition(label = "planet_orbit")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "planet_pulse"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val c = Offset(w / 2f, h / 2f)
        val planetRadius = min(w, h) * 0.22f
        val orbitRx = planetRadius * 1.72f
        val orbitRy = planetRadius * 0.58f
        val tilt = -24f

        // Ambient glow behind the planet
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(neon.copy(alpha = 0.34f), blue.copy(alpha = 0.12f), Color.Transparent),
                center = c,
                radius = planetRadius * 2.6f
            ),
            radius = planetRadius * 2.6f,
            center = c
        )

        // Stars
        val starSeed = remember { (0 until 26).map { i -> Triple((i * 37 % 100) / 100f, (i * 61 % 100) / 100f, (i % 3 + 1) * 0.9f) } }
        starSeed.forEach { (fx, fy, radius) ->
            val twinkle = 0.35f + 0.45f * ((sin((angle * 0.06f + fx * 6f).toDouble()).toFloat() + 1f) / 2f)
            drawCircle(
                color = Color(0xFFB8D8FF).copy(alpha = twinkle),
                radius = radius,
                center = Offset(fx * w, fy * h)
            )
        }

        // Back half of the orbit
        rotate(degrees = tilt, pivot = c) {
            drawOval(
                color = primary.copy(alpha = 0.45f),
                topLeft = Offset(c.x - orbitRx, c.y - orbitRy),
                size = Size(orbitRx * 2f, orbitRy * 2f),
                style = Stroke(width = planetRadius * 0.045f)
            )
        }

        // Planet body
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFB9EEFF),
                    Color(0xFF3E97FF),
                    Color(0xFF3434FF),
                    Color(0xFF120B52)
                ),
                center = Offset(c.x - planetRadius * 0.35f, c.y - planetRadius * 0.4f),
                radius = planetRadius * 1.55f
            ),
            radius = planetRadius * pulse,
            center = c
        )
        // Planet surface bands
        drawOval(
            color = Color.White.copy(alpha = 0.16f),
            topLeft = Offset(c.x - planetRadius * 0.72f, c.y - planetRadius * 0.38f),
            size = Size(planetRadius * 1.25f, planetRadius * 0.42f)
        )
        drawOval(
            color = Color.White.copy(alpha = 0.10f),
            topLeft = Offset(c.x + planetRadius * 0.05f, c.y + planetRadius * 0.18f),
            size = Size(planetRadius * 0.62f, planetRadius * 0.22f)
        )

        // Front half of the orbit, drawn over the planet
        rotate(degrees = tilt, pivot = c) {
            drawArc(
                color = neon.copy(alpha = 0.95f),
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(c.x - orbitRx, c.y - orbitRy),
                size = Size(orbitRx * 2f, orbitRy * 2f),
                style = Stroke(width = planetRadius * 0.055f)
            )
        }

        // Rocket travelling along the orbit
        val rad = Math.toRadians(angle.toDouble())
        val ex = orbitRx * cos(rad).toFloat()
        val ey = orbitRy * sin(rad).toFloat()
        val tiltRad = Math.toRadians(tilt.toDouble())
        val tx = c.x + ex * cos(tiltRad).toFloat() - ey * sin(tiltRad).toFloat()
        val ty = c.y + ex * sin(tiltRad).toFloat() + ey * cos(tiltRad).toFloat()
        val rocketPos = Offset(tx, ty)
        // Direction along the orbit
        val dx = -orbitRx * sin(rad).toFloat()
        val dy = orbitRy * cos(rad).toFloat()
        val dirX = dx * cos(tiltRad).toFloat() - dy * sin(tiltRad).toFloat()
        val dirY = dx * sin(tiltRad).toFloat() + dy * cos(tiltRad).toFloat()
        val len = kotlin.math.sqrt(dirX * dirX + dirY * dirY).coerceAtLeast(0.001f)
        val ux = dirX / len
        val uy = dirY / len
        val rSize = planetRadius * 0.20f

        // Exhaust flame
        val flame = Path().apply {
            val bx = rocketPos.x - ux * rSize * 0.7f
            val by = rocketPos.y - uy * rSize * 0.7f
            moveTo(bx - uy * rSize * 0.62f, by + ux * rSize * 0.62f)
            lineTo(bx - ux * rSize * 2.1f, by - uy * rSize * 2.1f)
            lineTo(bx + uy * rSize * 0.62f, by - ux * rSize * 0.62f)
            close()
        }
        drawPath(flame, Color(0xFFFF8A1E))
        drawCircle(color = Color(0xFFFFE66D), radius = rSize * 0.34f, center = rocketPos)
        drawCircle(color = Color.White, radius = rSize, center = rocketPos)
        drawCircle(
            color = primary,
            radius = rSize * 0.55f,
            center = Offset(rocketPos.x + ux * rSize * 0.45f, rocketPos.y + uy * rSize * 0.45f)
        )
        drawCircle(color = Color(0xFF0B0B3D), radius = rSize * 0.2f, center = rocketPos)
        // Fins
        drawCircle(
            color = neon,
            radius = rSize * 0.36f,
            center = Offset(rocketPos.x - ux * rSize * 0.85f - uy * rSize * 0.78f, rocketPos.y - uy * rSize * 0.85f + ux * rSize * 0.78f)
        )
        drawCircle(
            color = neon,
            radius = rSize * 0.36f,
            center = Offset(rocketPos.x - ux * rSize * 0.85f + uy * rSize * 0.78f, rocketPos.y - uy * rSize * 0.85f - ux * rSize * 0.78f)
        )

        // Small glow around the selected accent
        if (colors.isDark) {
            drawCircle(
                color = blue.copy(alpha = 0.10f),
                radius = planetRadius * 0.4f,
                center = Offset(w * 0.15f, h * 0.82f)
            )
        }
    }
}

/** Ambient gradient wallpaper selected in Appearance settings. */
@Composable
fun WallpaperBackdrop(wallpaper: WallpaperStyle, modifier: Modifier = Modifier) {
    val colors = HyperTheme.colors
    if (!colors.isDark) {
        Box(modifier = modifier.background(colors.bg))
        return
    }
    val palette: List<Color> = when (wallpaper) {
        WallpaperStyle.NEBULA -> listOf(Color(0xFF070414), Color(0xFF12062E), Color(0xFF050B22))
        WallpaperStyle.AURORA -> listOf(Color(0xFF031512), Color(0xFF062A2A), Color(0xFF050B22))
        WallpaperStyle.MIDNIGHT -> listOf(Color(0xFF02030C), Color(0xFF070D26), Color(0xFF03040E))
        WallpaperStyle.SUNSET -> listOf(Color(0xFF1A0620), Color(0xFF2A0B2A), Color(0xFF0B0722))
    }
    val glowA: Color = when (wallpaper) {
        WallpaperStyle.NEBULA -> colors.neon.copy(alpha = 0.26f)
        WallpaperStyle.AURORA -> Color(0xFF00E5A8).copy(alpha = 0.18f)
        WallpaperStyle.MIDNIGHT -> colors.blue.copy(alpha = 0.20f)
        WallpaperStyle.SUNSET -> Color(0xFFFF4D8D).copy(alpha = 0.24f)
    }
    val glowB: Color = when (wallpaper) {
        WallpaperStyle.NEBULA -> colors.blue.copy(alpha = 0.20f)
        WallpaperStyle.AURORA -> Color(0xFF00B8D4).copy(alpha = 0.16f)
        WallpaperStyle.MIDNIGHT -> colors.primary.copy(alpha = 0.16f)
        WallpaperStyle.SUNSET -> Color(0xFFFF9A3D).copy(alpha = 0.16f)
    }
    Box(
        modifier = modifier.background(Brush.verticalGradient(palette))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowA, Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.05f),
                    radius = size.width * 0.9f
                ),
                radius = size.width * 0.9f,
                center = Offset(size.width * 0.88f, size.height * 0.05f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowB, Color.Transparent),
                    center = Offset(size.width * 0.05f, size.height * 0.55f),
                    radius = size.width * 0.8f
                ),
                radius = size.width * 0.8f,
                center = Offset(size.width * 0.05f, size.height * 0.55f)
            )
        }
    }
}
