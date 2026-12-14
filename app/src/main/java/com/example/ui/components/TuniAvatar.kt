package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AssistantState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyanThinking
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldCardBorder
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.EmeraldSurfaceHigh
import com.example.ui.theme.SlateSleep

@Composable
fun TuniAvatar(
    state: AssistantState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "tuni_avatar_aura")

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = when (state) {
            AssistantState.LISTENING -> 1.15f
            AssistantState.SPEAKING -> 1.12f
            AssistantState.THINKING -> 1.09f
            else -> 1.04f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AssistantState.SPEAKING -> 600
                    AssistantState.LISTENING -> 850
                    else -> 1700
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AssistantState.THINKING -> 2200
                    AssistantState.SPEAKING -> 3400
                    AssistantState.LISTENING -> 4200
                    else -> 9000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )

    val ringColor by animateColorAsState(
        targetValue = when (state) {
            AssistantState.LISTENING -> EmeraldPrimary
            AssistantState.SPEAKING -> AmberGold
            AssistantState.THINKING -> CyanThinking
            AssistantState.SLEEPING -> SlateSleep
            AssistantState.IDLE -> EmeraldCardBorder
        },
        label = "ring_color"
    )

    val accentColor = when (state) {
        AssistantState.SPEAKING -> AmberGold
        AssistantState.THINKING -> CyanThinking
        AssistantState.SLEEPING -> SlateSleep
        else -> EmeraldBright
    }

    val stateLabel = when (state) {
        AssistantState.LISTENING -> "টুনি মনোযোগ দিয়ে শুনছে..."
        AssistantState.SPEAKING -> "টুনি ভালোবাসায় বলছে..."
        AssistantState.THINKING -> "টুনি তোমার কথা ভাবছে..."
        AssistantState.SLEEPING -> "বিশ্রামে (চুপ মোড)"
        AssistantState.IDLE -> "টুনি প্রস্তুত • কথা বলতে ট্যাপ করো"
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(182.dp)
                .testTag("tuni_center_avatar")
                .clip(CircleShape)
                .clickable(onClick = onClick)
        ) {
            // Outer radial ambient aura
            Box(
                modifier = Modifier
                    .size(196.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.40f),
                                ringColor.copy(alpha = 0.16f),
                                AmberGold.copy(alpha = 0.06f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Custom Canvas dual counter-rotating orbital rings
            Canvas(modifier = Modifier.size(182.dp)) {
                val outerStrokePx = 2.8.dp.toPx()
                val outerInset = outerStrokePx * 2f
                val outerSize = Size(size.width - outerInset * 2f, size.height - outerInset * 2f)
                val outerTopLeft = Offset(outerInset, outerInset)

                // Hairline outer track
                drawArc(
                    color = ringColor.copy(alpha = 0.22f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Primary emerald-gold orbital sweep
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(
                            Color.Transparent,
                            accentColor.copy(alpha = 0.95f),
                            AmberGold.copy(alpha = 0.85f),
                            Color.Transparent
                        )
                    ),
                    startAngle = orbitAngle,
                    sweepAngle = 165f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = outerStrokePx, cap = StrokeCap.Round)
                )

                // Counter-rotating inner delicate gold arc
                val innerInset = 11.dp.toPx()
                val innerSize = Size(size.width - innerInset * 2f, size.height - innerInset * 2f)
                val innerTopLeft = Offset(innerInset, innerInset)
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(
                            Color.Transparent,
                            AmberGold.copy(alpha = 0.65f),
                            accentColor.copy(alpha = 0.55f),
                            Color.Transparent
                        )
                    ),
                    startAngle = 360f - orbitAngle,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Inner glass-bezel framed portrait
            Box(
                modifier = Modifier
                    .size(142.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.35f),
                                AmberGold.copy(alpha = 0.22f)
                            )
                        )
                    )
                    .border(
                        width = 2.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.9f),
                                AmberGold.copy(alpha = 0.7f)
                            )
                        ),
                        shape = CircleShape
                    )
                    .padding(5.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.tuni_avatar),
                    contentDescription = "টুনি এআই অবতার",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Surface(
            color = EmeraldSurfaceHigh.copy(alpha = 0.85f),
            shape = RoundedCornerShape(50),
            modifier = Modifier.border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.55f),
                        AmberGold.copy(alpha = 0.45f)
                    )
                ),
                shape = RoundedCornerShape(50)
            )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = stateLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (state == AssistantState.SPEAKING) AmberGold else EmeraldSoftText
                )
            }
        }
    }
}
