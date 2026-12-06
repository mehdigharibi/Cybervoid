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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.NetworkNode

@Composable
fun NetworkMapCanvas(
    nodes: List<NetworkNode>,
    discoveredCount: Int,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val cyanColor = MaterialTheme.colorScheme.secondary
    val alertColor = MaterialTheme.colorScheme.error
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()

    val infiniteTransition = rememberInfiniteTransition(label = "radarPulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(144.dp)
    ) {
        if (nodes.isEmpty()) return@Canvas

        val primaryNode = nodes.firstOrNull { it.isPrimary } ?: nodes.first()
        val primaryPos = Offset(size.width * primaryNode.relX, size.height * primaryNode.relY)

        // Draw subtle dashed topology links from primary node to satellite nodes
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        nodes.forEachIndexed { idx, node ->
            if (node.id != primaryNode.id) {
                val pos = Offset(size.width * node.relX, size.height * node.relY)
                val isDiscovered = idx < discoveredCount
                drawLine(
                    color = if (isDiscovered) outlineColor else outlineColor.copy(alpha = 0.3f),
                    start = primaryPos,
                    end = pos,
                    strokeWidth = if (isDiscovered) 2.2f else 1.2f,
                    pathEffect = if (isDiscovered) null else dashEffect
                )
            }
        }

        // Draw orbital rings around the primary target node
        drawCircle(
            color = primaryColor.copy(alpha = 0.25f),
            radius = 22.dp.toPx() * pulse,
            center = primaryPos,
            style = Stroke(width = 1.6f)
        )
        drawCircle(
            color = primaryColor.copy(alpha = 0.55f),
            radius = 15.dp.toPx(),
            center = primaryPos,
            style = Stroke(width = 1.8f)
        )

        // Draw each node & label
        nodes.forEachIndexed { idx, node ->
            val isDiscovered = idx < discoveredCount
            val pos = Offset(size.width * node.relX, size.height * node.relY)
            val nodeColor = when {
                node.isPrimary -> primaryColor
                !isDiscovered -> outlineColor.copy(alpha = 0.45f)
                node.isVulnerable -> alertColor
                else -> cyanColor
            }
            val radius = if (node.isPrimary) 9.dp.toPx() else if (isDiscovered) 6.dp.toPx() else 4.5.dp.toPx()

            if (isDiscovered) {
                drawCircle(
                    color = nodeColor.copy(alpha = 0.22f),
                    radius = radius * 1.8f,
                    center = pos
                )
            }
            drawCircle(
                color = nodeColor,
                radius = radius,
                center = pos
            )

            val labelText = if (isDiscovered) node.label else "???"
            val measured = textMeasurer.measure(
                text = labelText,
                style = TextStyle(
                    fontSize = 10.sp,
                    color = if (isDiscovered) labelColor else outlineColor
                )
            )
            val labelX = (pos.x - measured.size.width / 2f).coerceIn(4f, size.width - measured.size.width - 4f)
            val labelY = if (node.relY < 0.35f) {
                (pos.y - radius - measured.size.height - 6f).coerceAtLeast(2f)
            } else {
                (pos.y + radius + 6f).coerceAtMost(size.height - measured.size.height - 2f)
            }
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(labelX, labelY)
            )
        }
    }
}
