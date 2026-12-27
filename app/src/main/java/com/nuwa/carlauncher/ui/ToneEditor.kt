package com.nuwa.carlauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuwa.carlauncher.media.ToneCurve
import com.nuwa.carlauncher.media.ToneEqualizerController
import kotlin.math.abs
import kotlin.math.roundToInt

/** 13-band graph (drag a finger across it), bass slider and two custom memories. */
@Composable
internal fun ToneEditor(tone: ToneEqualizerController) {
    val bands = ToneCurve.FREQUENCIES_HZ.size
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .background(Color(0xFF0D1224), RoundedCornerShape(16.dp))
                .testTag("tone_graph")
                .pointerInput(tone) {
                    awaitEachGesture {
                        var last: Offset? = null
                        fun bandAt(x: Float) = (x / size.width * bands).toInt().coerceIn(0, bands - 1)
                        // A fast swipe reports only a few points, so fill in every band it passed.
                        fun move(p: Offset) {
                            val from = last ?: p
                            val a = bandAt(from.x)
                            val b = bandAt(p.x)
                            for (band in if (a <= b) a..b else a downTo b) {
                                val t = if (a == b) 1f else (band - a).toFloat() / (b - a)
                                val y = from.y + (p.y - from.y) * t
                                tone.setBand(band, (1f - 2f * y / size.height) * ToneCurve.MAX_DB)
                            }
                            last = p
                        }
                        val down = awaitFirstDown()
                        down.consume()
                        move(down.position)
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                            event.changes.firstOrNull { it.id == down.id && it.pressed }?.let { move(it.position) }
                        } while (event.changes.any { it.pressed })
                        tone.commit()
                    }
                }
        ) {
            val mid = size.height / 2f
            for (line in 0..4) {
                val y = size.height * line / 4f
                drawLine(Color.White.copy(alpha = if (line == 2) 0.35f else 0.10f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            val slot = size.width / bands
            val barW = slot * 0.46f
            tone.curve.bandsDb.forEachIndexed { i, db ->
                val cx = slot * (i + 0.5f)
                val y = mid - db / ToneCurve.MAX_DB * mid
                drawRoundRect(
                    color = Color(0xFFF58A38),
                    topLeft = Offset(cx - barW / 2f, minOf(mid, y)),
                    size = Size(barW, abs(mid - y)),
                    cornerRadius = CornerRadius(4.dp.toPx())
                )
                drawCircle(Color.White, 6.dp.toPx(), Offset(cx, y.coerceIn(6.dp.toPx(), size.height - 6.dp.toPx())))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            ToneCurve.FREQUENCIES_HZ.forEach { hz ->
                val label = if (hz < 1000) "$hz" else "${hz / 1000f}".removeSuffix(".0") + "k"
                Text(
                    label, color = DashboardColors.TextSecondary, fontSize = 11.sp,
                    textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f)
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("เพิ่มเบส", color = Color.White, fontSize = 14.sp)
            Slider(
                value = tone.curve.bassPercent.toFloat(),
                onValueChange = { tone.setBass(it.roundToInt()) },
                onValueChangeFinished = { tone.commit() },
                valueRange = 0f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = Color(0xFFFFB067),
                    activeTrackColor = Color(0xFFF58A38),
                    inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                ),
                modifier = Modifier.weight(1f)
            )
            Text("${tone.curve.bassPercent}%", color = Color.White, fontSize = 14.sp, modifier = Modifier.width(44.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (slot in 0 until ToneEqualizerController.SLOT_COUNT) {
                SheetButton(
                    text = if (tone.hasSlot(slot)) "ใช้ Custom ${slot + 1}" else "Custom ${slot + 1} (ว่าง)",
                    onClick = { tone.applySlot(slot) },
                    enabled = tone.hasSlot(slot),
                    selected = tone.selectedSlot == slot,
                    modifier = Modifier.weight(1f)
                )
                SheetButton(
                    text = "บันทึกลง ${slot + 1}",
                    onClick = { tone.saveSlot(slot) },
                    accent = Color.White,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
