package com.kazim.hesabketab

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.math.BigDecimal

val LocalHidden = compositionLocalOf { false }

@Composable
fun Balance(value: BigDecimal, size: TextUnit, positive: Color, negative: Color) {
    if (LocalHidden.current) {
        Text("••••", fontSize = size, fontWeight = FontWeight.Bold)
        return
    }
    AnimatedContent(value, transitionSpec = {
        val direction = if (targetState >= initialState) 1 else -1
        (fadeIn(tween(200)) + slideInVertically(tween(240)) { direction * it / 3 })
            .togetherWith(fadeOut(tween(120)) + slideOutVertically(tween(180)) { -direction * it / 3 })
    }, label = "balance") {
        Text(it.money(), fontSize = size, lineHeight = size * 1.35f, fontWeight = FontWeight.Bold,
            color = if (it.signum() < 0) negative else positive)
    }
}

@Composable
fun chartMotion(target: Float = 1f): Float {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(target) { progress.animateTo(target, tween(450, easing = FastOutSlowInEasing)) }
    return progress.value
}
