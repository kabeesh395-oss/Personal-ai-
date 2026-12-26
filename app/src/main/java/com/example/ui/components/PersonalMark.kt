package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald

@Composable
internal fun PersonalMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2
        val x = center.x
        val y = center.y
        drawCircle(Brush.radialGradient(listOf(NeonCyan.copy(.23f), Color.Transparent), center, r))
        repeat(18) { i ->
            rotate(i * 10f) {
                drawOval(
                    Brush.horizontalGradient(listOf(NeonEmerald.copy(.7f), NeonCyan, NeonCyan.copy(.3f))),
                    topLeft = Offset(x - r * .42f, y - r * .94f),
                    size = androidx.compose.ui.geometry.Size(r * .84f, r * 1.88f),
                    style = Stroke(width = r * .009f),
                )
            }
        }
        val ray = r * .34f
        drawPath(Path().apply {
            moveTo(x, y - ray)
            quadraticTo(x + ray * .08f, y - ray * .08f, x + ray, y)
            quadraticTo(x + ray * .08f, y + ray * .08f, x, y + ray)
            quadraticTo(x - ray * .08f, y + ray * .08f, x - ray, y)
            quadraticTo(x - ray * .08f, y - ray * .08f, x, y - ray)
            close()
        }, Color.White)
    }
}
