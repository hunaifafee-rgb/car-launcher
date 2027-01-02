package com.nuwa.carlauncher.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.nuwa.carlauncher.data.CarSpot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val COARSE_ACCURACY_M = 50f

/** The head unit stays in the car, so the position has to travel on the driver's phone. */
@Composable
fun CarSpotDialog(
    spot: CarSpot?,
    hasLocationPermission: Boolean,
    onRequestLocationPermission: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    androidx.activity.compose.BackHandler { onDismiss() }
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xC8080A12)).clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .liquidGlass(shape = RoundedCornerShape(30.dp), solid = true)
                .clickable(enabled = false) {}
                .padding(24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            if (spot != null) {
                val url = spot.mapsUrl
                val qr = remember(url) { qrBitmap(url) }
                if (qr != null) {
                    Image(
                        bitmap = qr,
                        contentDescription = "QR ตำแหน่งรถ",
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(250.dp).background(Color.White, RoundedCornerShape(16.dp)).padding(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("จำที่จอดรถ", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    when {
                        spot != null -> "ก่อนลงจากรถ ใช้มือถือสแกน QR นี้ แล้วเปิดแผนที่บนมือถือเพื่อเดินกลับมาที่รถ"
                        hasLocationPermission -> "ยังไม่มีพิกัด รอรับสัญญาณ GPS สักครู่"
                        else -> "ต้องอนุญาตตำแหน่งก่อน จึงจะจำที่จอดรถได้"
                    },
                    color = Color.White, fontSize = 16.sp, lineHeight = 24.sp
                )
                if (spot != null) {
                    val time = remember(spot.timeMs) {
                        SimpleDateFormat("d MMM HH:mm", Locale("th")).format(Date(spot.timeMs))
                    }
                    Text(
                        "พิกัดล่าสุด $time • คลาดเคลื่อนราว ${spot.accuracyM.roundToInt()} เมตร",
                        color = DashboardColors.TextSecondary, fontSize = 14.sp, lineHeight = 20.sp
                    )
                    Text(
                        if (spot.accuracyM > COARSE_ACCURACY_M) {
                            "สัญญาณอ่อน จุดนี้เป็นตำแหน่งคร่าว ๆ ควรจำชั้นและเลขช่องจอดไว้ด้วย"
                        } else {
                            "ในอาคารจอดรถ จุดนี้มักเป็นทางเข้าอาคาร ควรจำชั้นและเลขช่องจอดไว้ด้วย"
                        },
                        color = DashboardColors.AccentGold, fontSize = 14.sp, lineHeight = 20.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (spot != null) {
                        SheetButton("เปิดบนจอนี้", onClick = { onOpenUrl(spot.mapsUrl) }, accent = Color.White)
                    } else if (!hasLocationPermission) {
                        SheetButton("อนุญาตตำแหน่ง", onClick = onRequestLocationPermission)
                    }
                    SheetButton("ปิด", onClick = onDismiss)
                }
            }
        }
    }
}

private fun qrBitmap(text: String): ImageBitmap? = runCatching {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0))
    val pixels = IntArray(matrix.width * matrix.height) { i ->
        if (matrix[i % matrix.width, i / matrix.width]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888).asImageBitmap()
}.getOrNull()
