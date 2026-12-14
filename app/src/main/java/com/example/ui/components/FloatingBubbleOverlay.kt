package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AssistantState
import com.example.data.model.BubbleSize
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSurface
import kotlin.math.roundToInt

@Composable
fun FloatingBubbleOverlay(
    assistantState: AssistantState,
    bubbleSize: BubbleSize,
    onTapWake: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val bubbleDp = bubbleSize.sizeDp.dp
        val bubblePx = with(density) { bubbleDp.toPx() }
        val maxXPx = with(density) { maxWidth.toPx() } - bubblePx - 24f
        val maxYPx = with(density) { maxHeight.toPx() } - bubblePx - 48f

        var offsetX by remember { mutableFloatStateOf(maxXPx.coerceAtLeast(24f)) }
        var offsetY by remember { mutableFloatStateOf((maxYPx * 0.55f).coerceAtLeast(80f)) }

        val ringColor = when (assistantState) {
            AssistantState.LISTENING -> EmeraldPrimary
            AssistantState.SPEAKING -> AmberGold
            else -> EmeraldBright
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .pointerInput(maxXPx, maxYPx) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceIn(16f, maxXPx.coerceAtLeast(16f))
                        offsetY = (offsetY + dragAmount.y).coerceIn(48f, maxYPx.coerceAtLeast(48f))
                    }
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = EmeraldSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(1.dp, ringColor.copy(alpha = 0.6f), RoundedCornerShape(50))
                ) {
                    Text(
                        text = when (assistantState) {
                            AssistantState.LISTENING -> "শুনছি..."
                            AssistantState.SPEAKING -> "বলছি..."
                            else -> "টুনি"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(EmeraldSurface.copy(alpha = 0.92f))
                        .testTag("floating_bubble_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "ভাসমান বাবল বন্ধ করুন",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(bubbleDp)
                    .clip(CircleShape)
                    .border(2.5.dp, ringColor, CircleShape)
                    .clickable(onClick = onTapWake)
                    .testTag("floating_bubble_avatar")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.tuni_avatar),
                    contentDescription = "ভাসমান টুনি বাবল",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
