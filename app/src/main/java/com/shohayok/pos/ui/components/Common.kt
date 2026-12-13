package com.shohayok.pos.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.util.bn

fun tintColor(t: String): Color = when (t) {
    "amber" -> Color(0xFFFEF3C7)
    "yellow" -> Color(0xFFFEF9C3)
    "orange" -> Color(0xFFFFEDD5)
    "green" -> Color(0xFFDCFCE7)
    "lime" -> Color(0xFFECFCCB)
    "pink" -> Color(0xFFFCE7F3)
    "purple" -> Color(0xFFF3E8FF)
    "red" -> Color(0xFFFEE2E2)
    "teal" -> Color(0xFFCCFBF1)
    "blue" -> Color(0xFFDBEAFE)
    "brown" -> Color(0xFFF5EBDD)
    else -> Sk.ink100
}

@Composable
fun SkCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    color: Color = Color.White,
    borderColor: Color = Sk.ink200,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(modifier = modifier, shape = shape, color = color, border = BorderStroke(1.dp, borderColor)) {
        Column(content = content)
    }
}

@Composable
fun OfflinePill() {
    Row(
        Modifier.clip(RoundedCornerShape(20.dp)).background(Sk.brand50).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(Sk.brand500))
        Spacer(Modifier.width(6.dp))
        Text("অফলাইন", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Sk.brand700)
    }
}

@Composable
fun SkHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = { OfflinePill() }
) {
    Surface(color = Color.White) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(start = if (onBack != null) 4.dp else 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "পিছনে") }
                }
                Column(Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Sk.ink900)
                    if (subtitle != null) Text(subtitle, fontSize = 11.sp, color = Sk.ink500)
                }
                trailing()
            }
            HorizontalDivider(color = Sk.ink100)
        }
    }
}

@Composable
fun SkBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 6.dp, track: Color = Sk.ink100) {
    Box(modifier.height(height).clip(RoundedCornerShape(50)).background(track)) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f))
                .clip(RoundedCornerShape(50)).background(color)
        )
    }
}

@Composable
fun EmojiThumb(emoji: String, tint: String, size: Dp, fontSize: Int) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(12.dp)).background(tintColor(tint)),
        contentAlignment = Alignment.Center
    ) { Text(emoji, fontSize = fontSize.sp) }
}

@Composable
fun PersonAvatar(name: String, photo: String, size: Dp, bg: Color = Sk.ink100, fg: Color = Sk.ink600) {
    val bmp = remember(photo) { decodePhoto(photo) }
    if (bmp != null) {
        Image(
            bitmap = bmp, contentDescription = name, contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(CircleShape)
        )
    } else {
        Box(Modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
            Text(firstLetter(name), fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.4f).sp, color = fg)
        }
    }
}

private fun decodePhoto(photo: String): androidx.compose.ui.graphics.ImageBitmap? {
    if (photo.isEmpty()) return null
    return try {
        val bytes = Base64.decode(photo, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (e: Exception) {
        null
    }
}

private fun firstLetter(name: String): String {
    if (name.isEmpty()) return "?"
    val it = java.text.BreakIterator.getCharacterInstance()
    it.setText(name)
    val end = it.next()
    return if (end > 0) name.substring(0, end) else name.take(1)
}

/** ছোট গোল বাটন: + / − */
@Composable
fun QtyButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
            .background(Color.White).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Sk.brand700) }
}

/** − ৫ +  পরিমাণ কন্ট্রোল */
@Composable
fun QtyStepper(qty: Int, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).background(Sk.brand50)
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        QtyButton("−", onMinus)
        Text(
            bn(qty), modifier = Modifier.widthIn(min = 34.dp), fontWeight = FontWeight.ExtraBold,
            fontSize = 14.sp, color = Sk.brand900, textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        QtyButton("+", onPlus)
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = Sk.ink900,
             bg: Color = Color.White, border: Color = Sk.ink200, labelColor: Color = Sk.ink500) {
    SkCard(modifier, color = bg, borderColor = border) {
        Column(Modifier.padding(16.dp)) {
            Text(label, fontSize = 12.sp, color = labelColor)
            Spacer(Modifier.height(4.dp))
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = valueColor)
        }
    }
}

@Composable
fun SkChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(20.dp))
            .background(if (selected) Sk.brand100 else Color.White)
            .border1(if (selected) Sk.brand500 else Sk.ink200)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Sk.brand700 else Sk.ink600)
    }
}

fun Modifier.border1(color: Color): Modifier =
    this.then(Modifier.border(1.dp, color, RoundedCornerShape(20.dp)))

@Composable
fun SkSegmented(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(8.dp)).background(Sk.ink100).padding(2.dp)) {
        options.forEach { (key, label) ->
            val on = key == selected
            Box(
                Modifier.clip(RoundedCornerShape(6.dp))
                    .background(if (on) Color.White else Color.Transparent)
                    .clickable { onSelect(key) }.padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (on) Sk.ink900 else Sk.ink500)
            }
        }
    }
}
