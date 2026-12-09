package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.ui.theme.ChatWallpaperPattern
import com.example.ui.theme.ResolvedChatTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ChatThemeBackdrop(
    theme: ResolvedChatTheme,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                colors = listOf(theme.backgroundStartColor, theme.backgroundEndColor)
            )
        )
    ) {
        if (!theme.customWallpaperUri.isNullOrBlank()) {
            val request = rememberDecodedImageRequest(theme.customWallpaperUri, crossfade = true)
            AsyncImage(
                model = request ?: theme.customWallpaperUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (theme.wallpaperDrawableRes != null) {
            Image(
                painter = painterResource(id = theme.wallpaperDrawableRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (theme.patternStyle != ChatWallpaperPattern.NONE && theme.customWallpaperUri.isNullOrBlank()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                when (theme.patternStyle) {
                    ChatWallpaperPattern.STARS_DOODLE -> drawStarsDoodlePattern()
                    ChatWallpaperPattern.SUNSET_BIRDS -> drawSunsetBirdsPattern()
                    ChatWallpaperPattern.TOPO_WAVES -> drawTopoWavesPattern()
                    ChatWallpaperPattern.RADIAL_GLOW -> drawRadialGlowPattern()
                    ChatWallpaperPattern.GRID_SOFT -> drawSoftGridPattern()
                    ChatWallpaperPattern.NONE -> Unit
                }
            }
        }

        val hasPhotoOrPattern = !theme.customWallpaperUri.isNullOrBlank() ||
            theme.wallpaperDrawableRes != null ||
            theme.patternStyle != ChatWallpaperPattern.NONE
        if (hasPhotoOrPattern && theme.wallpaperDimAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = theme.wallpaperDimAlpha.coerceIn(0f, 0.65f)))
            )
        }
    }
}

private fun DrawScope.drawStarsDoodlePattern() {
    val starPoints = listOf(
        Triple(0.18f, 0.24f, 0.048f),
        Triple(0.76f, 0.14f, 0.055f),
        Triple(0.32f, 0.56f, 0.042f),
        Triple(0.84f, 0.72f, 0.052f),
        Triple(0.16f, 0.85f, 0.036f)
    )
    val blobCenters = listOf(
        Triple(0.22f, 0.12f, 0.11f),
        Triple(0.82f, 0.34f, 0.14f),
        Triple(0.55f, 0.78f, 0.17f)
    )
    blobCenters.forEach { (xf, yf, rf) ->
        drawCircle(
            color = Color.White.copy(alpha = 0.22f),
            radius = size.minDimension * rf,
            center = Offset(size.width * xf, size.height * yf)
        )
        drawCircle(
            color = Color(0xFFFFE082).copy(alpha = 0.35f),
            radius = size.minDimension * rf * 0.72f,
            center = Offset(size.width * xf, size.height * yf)
        )
    }
    starPoints.forEachIndexed { idx, (xf, yf, rf) ->
        val cx = size.width * xf
        val cy = size.height * yf
        val rOuter = size.minDimension * rf
        val rInner = rOuter * 0.48f
        val starPath = Path()
        val rotOffset = idx * 0.25f
        for (i in 0 until 10) {
            val angle = -PI / 2.0 + rotOffset + i * (PI / 5.0)
            val r = if (i % 2 == 0) rOuter else rInner
            val px = cx + (cos(angle) * r).toFloat()
            val py = cy + (sin(angle) * r).toFloat()
            if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
        }
        starPath.close()
        drawPath(starPath, color = Color(0xFFC6E2FF).copy(alpha = 0.92f))
        drawPath(
            starPath,
            color = Color.White.copy(alpha = 0.65f),
            style = Stroke(width = 2f)
        )
    }
}

private fun DrawScope.drawSunsetBirdsPattern() {
    val sunCenter = Offset(size.width * 0.48f, size.height * 0.56f)
    val sunRadius = size.minDimension * 0.32f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFF6E2E),
                Color(0xFFE63B1F),
                Color(0xFFD63820).copy(alpha = 0.0f)
            ),
            center = sunCenter,
            radius = sunRadius * 1.45f
        ),
        radius = sunRadius * 1.45f,
        center = sunCenter
    )
    drawCircle(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFF7A2E), Color(0xFFDD2E18)),
            startY = sunCenter.y - sunRadius,
            endY = sunCenter.y + sunRadius
        ),
        radius = sunRadius,
        center = sunCenter
    )

    val birdColor = Color(0xFF201818).copy(alpha = 0.85f)
    val birds = listOf(
        Triple(0.76f, 0.50f, 0.045f),
        Triple(0.84f, 0.55f, 0.036f),
        Triple(0.70f, 0.57f, 0.032f),
        Triple(0.90f, 0.61f, 0.028f),
        Triple(0.78f, 0.63f, 0.030f),
        Triple(0.62f, 0.64f, 0.024f)
    )
    birds.forEach { (xf, yf, span) ->
        val bx = size.width * xf
        val by = size.height * yf
        val w = size.minDimension * span
        val h = w * 0.36f
        val path = Path().apply {
            moveTo(bx - w, by + h * 0.25f)
            quadraticTo(bx - w * 0.45f, by - h, bx, by)
            quadraticTo(bx + w * 0.45f, by - h, bx + w, by + h * 0.25f)
        }
        drawPath(
            path = path,
            color = birdColor,
            style = Stroke(width = (w * 0.16f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawTopoWavesPattern() {
    val strokeColor = Color.White.copy(alpha = 0.14f)
    val bandCount = 6
    for (i in 0 until bandCount) {
        val baseY = size.height * (0.14f + i * 0.145f)
        val path = Path().apply {
            moveTo(0f, baseY)
            cubicTo(
                size.width * 0.28f, baseY - size.height * 0.07f,
                size.width * 0.65f, baseY + size.height * 0.07f,
                size.width, baseY - size.height * 0.02f
            )
        }
        drawPath(
            path = path,
            color = strokeColor,
            style = Stroke(width = 2.4f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawRadialGlowPattern() {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.42f), Color.Transparent),
            center = Offset(size.width * 0.2f, size.height * 0.25f),
            radius = size.minDimension * 0.6f
        ),
        radius = size.minDimension * 0.6f,
        center = Offset(size.width * 0.2f, size.height * 0.25f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF4DD0E1).copy(alpha = 0.20f), Color.Transparent),
            center = Offset(size.width * 0.85f, size.height * 0.72f),
            radius = size.minDimension * 0.65f
        ),
        radius = size.minDimension * 0.65f,
        center = Offset(size.width * 0.85f, size.height * 0.72f)
    )
}

private fun DrawScope.drawSoftGridPattern() {
    val dotColor = Color(0xFF64748B).copy(alpha = 0.18f)
    val step = (size.minDimension / 9f).coerceAtLeast(18f)
    var x = step * 0.5f
    while (x < size.width) {
        var y = step * 0.5f
        while (y < size.height) {
            drawCircle(color = dotColor, radius = 1.8f, center = Offset(x, y))
            y += step
        }
        x += step
    }
}
