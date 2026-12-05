package com.novaera.focusia.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

enum class WeatherCondition(val label: String) {
    Clear("Céu limpo"),
    PartlyCloudy("Parcialmente nublado"),
    Cloudy("Nublado"),
    Fog("Neblina"),
    Drizzle("Garoa"),
    Rain("Chuva"),
    Thunderstorm("Tempestade"),
    Snow("Neve"),
    Sleet("Chuva com neve"),
    Windy("Ventania");

    companion object {
        /** Maps a WMO weather code (used by Open-Meteo and most forecast APIs). */
        fun fromWmoCode(code: Int): WeatherCondition = when (code) {
            0 -> Clear
            1, 2 -> PartlyCloudy
            3 -> Cloudy
            45, 48 -> Fog
            51, 53, 55 -> Drizzle
            56, 57, 66, 67 -> Sleet
            61, 63, 65, 80, 81, 82 -> Rain
            71, 73, 75, 77, 85, 86 -> Snow
            95, 96, 99 -> Thunderstorm
            else -> Cloudy
        }
    }
}

private val SunColors = listOf(Color(0xFFFFDA6B), Color(0xFFFFB020))
private val SunRay = Color(0xFFFFC94A)
private val MoonColors = listOf(Color(0xFFF1EDFF), Color(0xFFC4B8FF))
private val CloudLight = listOf(Color(0xFFF4F6FA), Color(0xFFB8BFCC))
private val CloudDark = listOf(Color(0xFF9AA3B2), Color(0xFF666E7E))
private val CloudStorm = listOf(Color(0xFFC9CED8), Color(0xFF7E8798))
private val RainColor = Color(0xFF6FB7FF)
private val SnowColor = Color(0xFFE3EEFF)
private val BoltColor = Color(0xFFFFD24A)
private val FogColor = Color(0xFFAEB6C3)
private val WindColor = Color(0xFFCDD5E1)

@Composable
fun WeatherIcon(
    condition: WeatherCondition,
    modifier: Modifier = Modifier,
    isNight: Boolean = false,
) {
    Canvas(modifier = modifier.size(44.dp)) {
        val s = size.minDimension
        fun o(x: Float, y: Float) = Offset(x * s, y * s)

        when (condition) {
            WeatherCondition.Clear ->
                if (isNight) drawMoon(o(0.5f, 0.5f), 0.32f * s)
                else drawSun(o(0.5f, 0.5f), 0.2f * s)

            WeatherCondition.PartlyCloudy -> {
                if (isNight) drawMoon(o(0.62f, 0.34f), 0.22f * s)
                else drawSun(o(0.64f, 0.34f), 0.15f * s)
                drawCloud(0.04f * s, 0.36f * s, 0.72f * s, CloudLight)
            }

            WeatherCondition.Cloudy -> {
                drawCloud(0.36f * s, 0.2f * s, 0.58f * s, CloudDark)
                drawCloud(0.06f * s, 0.36f * s, 0.74f * s, CloudLight)
            }

            WeatherCondition.Fog -> {
                drawCloud(0.12f * s, 0.06f * s, 0.76f * s, CloudLight)
                fogLine(0.14f, 0.74f, 0.68f, s)
                fogLine(0.26f, 0.88f, 0.8f, s)
                fogLine(0.14f, 0.62f, 0.92f, s)
            }

            WeatherCondition.Drizzle -> {
                drawCloud(0.1f * s, 0.08f * s, 0.8f * s, CloudLight)
                listOf(0.32f to 0.66f, 0.52f to 0.66f, 0.72f to 0.66f, 0.42f to 0.82f, 0.62f to 0.82f)
                    .forEach { (x, y) -> drawDrop(o(x, y), 0.07f * s, s) }
            }

            WeatherCondition.Rain -> {
                drawCloud(0.1f * s, 0.08f * s, 0.8f * s, CloudLight)
                listOf(0.32f, 0.52f, 0.72f).forEach { x -> drawDrop(o(x, 0.64f), 0.24f * s, s) }
            }

            WeatherCondition.Thunderstorm -> {
                drawBolt(s)
                drawCloud(0.1f * s, 0.08f * s, 0.8f * s, CloudStorm)
                drawDrop(o(0.26f, 0.64f), 0.16f * s, s)
                drawDrop(o(0.8f, 0.64f), 0.16f * s, s)
            }

            WeatherCondition.Snow -> {
                drawCloud(0.1f * s, 0.08f * s, 0.8f * s, CloudLight)
                listOf(0.3f to 0.72f, 0.5f to 0.86f, 0.7f to 0.72f)
                    .forEach { (x, y) -> drawFlake(o(x, y), 0.07f * s, s) }
            }

            WeatherCondition.Sleet -> {
                drawCloud(0.1f * s, 0.08f * s, 0.8f * s, CloudLight)
                drawDrop(o(0.32f, 0.64f), 0.14f * s, s)
                drawDrop(o(0.66f, 0.64f), 0.14f * s, s)
                drawFlake(o(0.46f, 0.86f), 0.06f * s, s)
                drawFlake(o(0.8f, 0.86f), 0.06f * s, s)
            }

            WeatherCondition.Windy -> drawWind(s)
        }
    }
}

private fun DrawScope.drawSun(center: Offset, radius: Float) {
    val ray = radius * 0.28f
    repeat(8) { i ->
        rotate(degrees = i * 45f, pivot = center) {
            drawLine(
                color = SunRay,
                start = Offset(center.x, center.y - radius * 1.4f),
                end = Offset(center.x, center.y - radius * 1.85f),
                strokeWidth = ray,
                cap = StrokeCap.Round
            )
        }
    }
    drawCircle(
        brush = Brush.verticalGradient(SunColors, center.y - radius, center.y + radius),
        radius = radius,
        center = center
    )
}

private fun DrawScope.drawMoon(center: Offset, radius: Float) {
    val full = Path().apply { addOval(Rect(center, radius)) }
    val bite = Path().apply {
        addOval(Rect(Offset(center.x + radius * 0.5f, center.y - radius * 0.35f), radius * 0.85f))
    }
    drawPath(
        path = Path.combine(PathOperation.Difference, full, bite),
        brush = Brush.verticalGradient(MoonColors, center.y - radius, center.y + radius)
    )
}

/** Cloud whose bounding box starts at ([left], [top]) and is [width] wide and 0.6×[width] tall. */
private fun DrawScope.drawCloud(left: Float, top: Float, width: Float, colors: List<Color>) {
    val h = width * 0.6f
    fun circle(cx: Float, cy: Float, r: Float) = Path().apply { addOval(Rect(Offset(cx, cy), r)) }

    var cloud = Path().apply {
        addRoundRect(
            RoundRect(Rect(left, top + h * 0.5f, left + width, top + h), CornerRadius(h * 0.25f))
        )
    }
    listOf(
        circle(left + width * 0.3f, top + h * 0.58f, width * 0.2f),
        circle(left + width * 0.58f, top + h * 0.45f, width * 0.28f),
        circle(left + width * 0.8f, top + h * 0.7f, width * 0.18f),
    ).forEach { cloud = Path.combine(PathOperation.Union, cloud, it) }

    drawPath(cloud, Brush.verticalGradient(colors, top, top + h))
}

private fun DrawScope.drawDrop(start: Offset, length: Float, s: Float) {
    drawLine(
        color = RainColor,
        start = start,
        end = Offset(start.x - length * 0.3f, start.y + length),
        strokeWidth = 0.055f * s,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawFlake(center: Offset, radius: Float, s: Float) {
    repeat(3) { i ->
        rotate(degrees = i * 60f, pivot = center) {
            drawLine(
                color = SnowColor,
                start = Offset(center.x, center.y - radius),
                end = Offset(center.x, center.y + radius),
                strokeWidth = 0.035f * s,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawBolt(s: Float) {
    val bolt = Path().apply {
        moveTo(0.56f * s, 0.5f * s)
        lineTo(0.38f * s, 0.76f * s)
        lineTo(0.5f * s, 0.76f * s)
        lineTo(0.42f * s, 0.97f * s)
        lineTo(0.68f * s, 0.66f * s)
        lineTo(0.55f * s, 0.66f * s)
        lineTo(0.64f * s, 0.5f * s)
        close()
    }
    drawPath(bolt, BoltColor)
}

private fun DrawScope.fogLine(startX: Float, endX: Float, y: Float, s: Float) {
    drawLine(
        color = FogColor,
        start = Offset(startX * s, y * s),
        end = Offset(endX * s, y * s),
        strokeWidth = 0.06f * s,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawWind(s: Float) {
    val stroke = Stroke(width = 0.065f * s, cap = StrokeCap.Round)
    val top = Path().apply {
        moveTo(0.08f * s, 0.38f * s)
        lineTo(0.6f * s, 0.38f * s)
        cubicTo(0.8f * s, 0.38f * s, 0.84f * s, 0.16f * s, 0.68f * s, 0.16f * s)
        cubicTo(0.6f * s, 0.16f * s, 0.56f * s, 0.22f * s, 0.58f * s, 0.27f * s)
    }
    val bottom = Path().apply {
        moveTo(0.08f * s, 0.6f * s)
        lineTo(0.74f * s, 0.6f * s)
        cubicTo(0.94f * s, 0.6f * s, 0.96f * s, 0.84f * s, 0.8f * s, 0.84f * s)
        cubicTo(0.72f * s, 0.84f * s, 0.68f * s, 0.78f * s, 0.7f * s, 0.73f * s)
    }
    drawPath(top, WindColor, style = stroke)
    drawPath(bottom, WindColor, style = stroke)
    drawLine(WindColor, Offset(0.2f * s, 0.49f * s), Offset(0.5f * s, 0.49f * s), stroke.width, StrokeCap.Round)
}
