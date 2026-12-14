package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.example.data.model.AssistantState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyanThinking
import com.example.ui.theme.EmeraldCardBorder
import com.example.ui.theme.EmeraldPrimary
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun VoiceWaveform(
    state: AssistantState,
    modifier: Modifier = Modifier
) {
    val active = state == AssistantState.LISTENING ||
        state == AssistantState.SPEAKING ||
        state == AssistantState.THINKING

    val transition = rememberInfiniteTransition(label = "voice_waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "waveform_phase"
    )

    val barColor = when (state) {
        AssistantState.LISTENING -> EmeraldPrimary
        AssistantState.SPEAKING -> AmberGold
        AssistantState.THINKING -> CyanThinking
        else -> EmeraldCardBorder
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
    ) {
        val barCount = 24
        val gap = size.width / (barCount * 2f)
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val factor = if (active) {
                val wave = abs(sin(phase + i * 0.48f))
                0.22f + 0.78f * wave
            } else {
                0.18f
            }
            val barHeight = (size.height * factor).coerceAtLeast(4f)
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = barColor.copy(alpha = if (active) 0.9f else 0.45f),
                topLeft = Offset(x, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
