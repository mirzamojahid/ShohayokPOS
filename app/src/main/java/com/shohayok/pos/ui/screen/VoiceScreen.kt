package com.shohayok.pos.ui.screen

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.shohayok.pos.data.DemoData
import com.shohayok.pos.ui.components.*
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.util.bn
import com.shohayok.pos.util.taka
import com.shohayok.pos.viewmodel.AppViewModel
import com.shohayok.pos.voice.VoiceController
import com.shohayok.pos.voice.VoiceHit
import com.shohayok.pos.voice.VoiceParser

/**
 * ভয়েস দিয়ে অর্ডার: একক বা কন্টিনিউয়াস মোডে বলুন → সাজেশন আসবে → ✓ দিলে কার্টে যায়।
 * "সরাসরি কার্টে" অন করলে সাজেশন ছাড়াই কার্টে যোগ হবে।
 */
@Composable
fun VoiceScreen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val voice = remember { VoiceController(context, scope) }
    val pending = remember { mutableStateListOf<VoiceHit>() }
    var transcript by remember { mutableStateOf("") }
    var direct by remember { mutableStateOf(false) }

    fun applyHit(h: VoiceHit) {
        if (h.remove) {
            if (vm.removeProductFromCart(h.product.id)) vm.toast("${h.product.name} কার্ট থেকে বাদ দেওয়া হয়েছে")
            else vm.toast("${h.product.name} কার্টে নেই!")
        } else {
            vm.addToCart(h.product.id, h.qty)
            vm.toast("${h.product.name} x${bn(h.qty)} যোগ হয়েছে")
        }
    }

    fun handleText(text: String) {
        transcript = text
        val hits = VoiceParser.parse(text, DemoData.products)
        if (hits.isEmpty()) {
            vm.toast("প্রোডাক্ট পাওয়া যায়নি: \"$text\"")
            return
        }
        if (direct) hits.forEach { applyHit(it) } else pending.addAll(hits)
    }

    voice.onFinal = { handleText(it) }
    DisposableEffect(Unit) { onDispose { voice.release() } }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) voice.start(false) else vm.toast("মাইক্রোফোনের অনুমতি দিন")
    }
    fun begin(continuous: Boolean) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(Manifest.permission.RECORD_AUDIO)
        } else voice.start(continuous)
    }

    Column(Modifier.fillMaxSize()) {
        SkHeader("ভয়েস দিয়ে অর্ডার", "কথা বলুন, খাতা লিখবে", onBack = onBack)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 640.dp).fillMaxHeight(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            Modifier.size(104.dp).clip(CircleShape)
                                .background(if (voice.isListening) Sk.red else Sk.brand600)
                                .clickable { if (voice.isListening) voice.stop() else begin(false) },
                            contentAlignment = Alignment.Center
                        ) { Text(if (voice.isListening) "⏹" else "🎤", fontSize = 44.sp) }
                        Spacer(Modifier.height(12.dp))
                        val line = when {
                            voice.heard.isNotEmpty() -> "“${voice.heard}”"
                            voice.isListening -> voice.status
                            transcript.isNotEmpty() -> "“$transcript”"
                            voice.status.isNotEmpty() -> voice.status
                            else -> "মাইক চাপুন, তারপর বলুন"
                        }
                        Text(line, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Sk.ink800, textAlign = TextAlign.Center)
                        Text("চলতি কাস্টমার: ${vm.customerName}", fontSize = 12.sp, color = Sk.ink500, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { if (voice.isListening && !voice.continuous) voice.stop() else begin(false) },
                            modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = if (voice.isListening && !voice.continuous) Sk.red else Sk.brand600)
                        ) { Text(if (voice.isListening && !voice.continuous) "⏹ কথা শেষ" else "🎤 একক ভয়েস", fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = { if (voice.isListening && voice.continuous) voice.stop() else begin(true) },
                            modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = if (voice.isListening && voice.continuous) Sk.red else Sk.ink700)
                        ) { Text(if (voice.isListening && voice.continuous) "⏹ বন্ধ" else "🔄 কন্টিনিউয়াস", fontWeight = FontWeight.Bold) }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("সাজেশন ছাড়া সরাসরি কার্টে যোগ", fontSize = 13.sp, color = Sk.ink600, modifier = Modifier.weight(1f))
                        Switch(checked = direct, onCheckedChange = { direct = it })
                    }
                }
                item {
                    Column(Modifier.fillMaxWidth()) {
                        Text("উদাহরণ — চাপ দিয়ে চেষ্টা করুন", fontSize = 12.sp, color = Sk.ink500)
                        Spacer(Modifier.height(6.dp))
                        listOf("২ কেজি চাল আর ১ লিটার তেল", "আটা ৫ কেজি, চিনি", "dui packet chips").forEach { ex ->
                            Box(
                                Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(20.dp)).background(Sk.brand50)
                                    .clickable { handleText(ex) }.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) { Text("“$ex”", fontSize = 13.sp, color = Sk.brand700) }
                        }
                    }
                }
                if (pending.isNotEmpty()) {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("ভয়েস সাজেশন", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                                Text("ঠিক হলে ✓ যোগ, ভুল হলে ✕ বাদ", fontSize = 12.sp, color = Sk.ink500)
                            }
                            Box(Modifier.clip(RoundedCornerShape(20.dp)).background(Sk.brand100).padding(horizontal = 10.dp, vertical = 4.dp)) {
                                Text("${bn(pending.size)}টি", fontWeight = FontWeight.Bold, color = Sk.brand700, fontSize = 12.sp)
                            }
                        }
                    }
                    items(pending.size) { i ->
                        val h = pending.getOrNull(i)
                        if (h != null) {
                            SkCard(Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    EmojiThumb(h.product.emoji, h.product.tint, 44.dp, 24)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(h.product.name + if (h.remove) " (বাদ)" else "", fontWeight = FontWeight.Bold)
                                        Text("${bn(h.qty)} × ${taka(h.product.price)}", fontSize = 12.sp, color = Sk.ink500)
                                    }
                                    Box(
                                        Modifier.size(38.dp).clip(CircleShape).background(Sk.ink100).clickable { pending.remove(h) },
                                        contentAlignment = Alignment.Center
                                    ) { Text("✕", color = Sk.red, fontWeight = FontWeight.Bold) }
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        Modifier.size(38.dp).clip(CircleShape).background(Sk.brand600)
                                            .clickable { applyHit(h); pending.remove(h) },
                                        contentAlignment = Alignment.Center
                                    ) { Text("✓", color = Color.White, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { pending.clear() }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(12.dp)) {
                                Text("সব বাতিল", color = Sk.ink700, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    val n = pending.size
                                    pending.toList().forEach { applyHit(it) }
                                    pending.clear()
                                    vm.toast("${bn(n)}টি পণ্য কার্টে যোগ হয়েছে")
                                },
                                modifier = Modifier.weight(2f).height(48.dp), shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Sk.brand600)
                            ) { Text("সব কার্টে নিন", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }
}
