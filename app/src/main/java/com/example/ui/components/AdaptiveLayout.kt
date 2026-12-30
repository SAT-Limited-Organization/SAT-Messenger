package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class WindowWidthClass {
    COMPACT,   // < 600.dp (phones in portrait)
    MEDIUM,    // 600.dp .. 839.dp (foldables, large phones landscape, small tablets)
    EXPANDED   // >= 840.dp (tablets, desktops, ChromeOS)
}

fun widthClassFor(width: Dp): WindowWidthClass = when {
    width >= 840.dp -> WindowWidthClass.EXPANDED
    width >= 600.dp -> WindowWidthClass.MEDIUM
    else -> WindowWidthClass.COMPACT
}

fun responsiveBubbleMaxWidth(containerWidth: Dp): Dp {
    return when {
        containerWidth >= 900.dp -> 520.dp
        containerWidth >= 600.dp -> (containerWidth * 0.68f).coerceAtMost(460.dp)
        containerWidth <= 340.dp -> (containerWidth * 0.84f).coerceAtLeast(220.dp)
        else -> (containerWidth * 0.80f).coerceAtLeast(256.dp).coerceAtMost(360.dp)
    }
}

@Composable
fun AdaptiveCenteredColumnContainer(
    maxWidth: Dp = 840.dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxWithConstraintsScope.() -> Unit
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxWidth)
        ) {
            this@BoxWithConstraints.content()
        }
    }
}
