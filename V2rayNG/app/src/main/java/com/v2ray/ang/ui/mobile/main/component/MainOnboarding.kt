package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun IranOutlineBackground(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        // Simplified geographic silhouette of Iran (outline only, no fill).
        // Coordinates follow the country's distinctive Caspian, eastern and Gulf coasts.
        val points = listOf(
            .28f to .10f, .34f to .08f, .39f to .11f, .43f to .08f,
            .48f to .12f, .54f to .10f, .58f to .14f, .65f to .13f,
            .69f to .17f, .75f to .18f, .78f to .23f, .75f to .27f,
            .80f to .31f, .78f to .36f, .83f to .40f, .79f to .45f,
            .82f to .50f, .77f to .54f, .80f to .59f, .75f to .63f,
            .72f to .69f, .67f to .72f, .65f to .78f, .60f to .81f,
            .57f to .87f, .52f to .90f, .48f to .86f, .45f to .81f,
            .41f to .79f, .38f to .74f, .34f to .72f, .31f to .67f,
            .26f to .65f, .23f to .60f, .18f to .58f, .16f to .53f,
            .20f to .49f, .17f to .45f, .21f to .40f, .19f to .36f,
            .23f to .32f, .21f to .27f, .25f to .23f, .24f to .18f,
            .28f to .10f
        )
        val path = Path().apply {
            points.forEachIndexed { index, p ->
                val x = p.first * w
                val y = p.second * h
                if (index == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(path, Color(0xFF66B8FF).copy(alpha = 0.12f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun MainOnboardingOverlay(
    step: Int,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    val titles = listOf("افزودن کانفیگ", "تست پینگ", "اتصال به سرور")
    val descriptions = listOf(
        "برای اضافه کردن کانفیگ، روی دکمه + بالای صفحه بزن و روش دلخواهت مثل QR یا کلیپ‌بورد را انتخاب کن.",
        "برای بررسی سرعت و پاسخ‌گویی سرورها، روی مقدار پینگ کنار کانفیگ بزن تا تست انجام شود.",
        "دکمه اتصال پایین صفحه را به سمت راست بکش تا وصل شوی؛ برای قطع اتصال آن را به چپ بکش."
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        Canvas(Modifier.fillMaxSize()) {
            val rect = when (step) {
                0 -> androidx.compose.ui.geometry.Rect(w * 0.78f, 0f, w, h * 0.17f)
                1 -> androidx.compose.ui.geometry.Rect(w * 0.22f, h * 0.72f, w * 0.78f, h * 0.90f)
                else -> androidx.compose.ui.geometry.Rect(w * 0.08f, h * 0.84f, w * 0.92f, h)
            }
            val dim = Path().apply {
                fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                addRoundRect(androidx.compose.ui.geometry.RoundRect(rect,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(22.dp.toPx())))
            }
            drawPath(dim, Color.Black.copy(alpha = 0.76f))
            drawRoundRect(Color(0xFF68C5FF), topLeft = rect.topLeft, size = rect.size,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(22.dp.toPx()),
                style = Stroke(width = 2.dp.toPx()))
        }
        Surface(
            modifier = Modifier.align(if (step == 2) Alignment.TopCenter else Alignment.Center)
                .padding(horizontal = 24.dp, vertical = 28.dp).fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 18.dp
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("راهنمای شروع  •  ${step + 1}/3", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                Text(titles[step], style = MaterialTheme.typography.titleLarge)
                Text(descriptions[step], style = MaterialTheme.typography.bodyMedium, lineHeight = 24.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onSkip) { Text("رد کردن آموزش") }
                    Button(onClick = onNext) { Text(if (step == 2) "تمام" else "مرحله بعد") }
                }
            }
        }
    }
}
