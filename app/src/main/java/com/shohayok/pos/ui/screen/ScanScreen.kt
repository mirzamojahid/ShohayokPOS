package com.shohayok.pos.ui.screen

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shohayok.pos.scan.ProductRecognizer
import com.shohayok.pos.scan.ScanMatch
import com.shohayok.pos.ui.components.*
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.util.bn
import com.shohayok.pos.util.taka
import com.shohayok.pos.viewmodel.AppViewModel

/** ছবি তুলে খুঁজুন: ক্যামেরা/গ্যালারির ছবি → ProductRecognizer → মিলের % সহ সাজেশন */
@Composable
fun ScanScreen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var matches by remember { mutableStateOf<List<ScanMatch>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp: Bitmap? ->
        if (bmp != null) bitmap = bmp
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) uriToBitmap(context, uri)?.let { bitmap = it }
    }

    LaunchedEffect(bitmap) {
        val b = bitmap
        if (b != null) {
            busy = true
            matches = try { ProductRecognizer.current.recognize(b) } catch (e: Exception) { emptyList() }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        SkHeader("ছবি তুলে খুঁজুন", "অফলাইন স্ক্যান", onBack = onBack)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 640.dp).fillMaxHeight(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Box(
                        Modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(20.dp)).background(Sk.ink900),
                        contentAlignment = Alignment.Center
                    ) {
                        val b = bitmap
                        if (b != null) {
                            Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Text("📦\nপ্যাকেটের ছবি তুলুন", color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f),
                                fontSize = 16.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { camera.launch(null) }, modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Sk.brand600)
                        ) { Text(if (bitmap == null) "📷 ক্যামেরা" else "📷 আবার স্ক্যান", fontWeight = FontWeight.Bold) }
                        OutlinedButton(
                            onClick = { gallery.launch("image/*") }, modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("🖼️ গ্যালারি", fontWeight = FontWeight.Bold, color = Sk.ink700) }
                    }
                }
                if (busy) item { Text("চিনছি…", color = Sk.ink500) }
                if (matches.isNotEmpty() && !busy) {
                    item { Text("মিলের % সহ সাজেশন", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp) }
                    items(matches, key = { it.product.id }) { m ->
                        SkCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                EmojiThumb(m.product.emoji, m.product.tint, 48.dp, 26)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(m.product.name, fontWeight = FontWeight.Bold)
                                    Text("${taka(m.product.price)} · মিল ${bn(m.percent)}%", fontSize = 12.sp, color = Sk.ink500)
                                    Spacer(Modifier.height(4.dp))
                                    SkBar(m.percent / 100f, Sk.brand500, Modifier.fillMaxWidth(0.6f))
                                }
                                Button(
                                    onClick = { vm.addToCart(m.product.id); vm.toast("${m.product.name} কার্টে যোগ") },
                                    shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(containerColor = Sk.brand600)
                                ) { Text("যোগ", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
        }
    }
}
