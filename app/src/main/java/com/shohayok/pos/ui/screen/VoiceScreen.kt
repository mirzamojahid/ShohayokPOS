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
import com.shohayok.pos.data.Product
import com.shohayok.pos.ui.components.*
import com.shohayok.pos.ui.form.ProductFormDialog
import com.shohayok.pos.ui.form.SkField
import com.shohayok.pos.ui.form.SkFormDialog
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.util.bn
import com.shohayok.pos.util.bnQty
import com.shohayok.pos.util.taka
import com.shohayok.pos.viewmodel.AppViewModel
import com.shohayok.pos.voice.ParsedPosAction
import com.shohayok.pos.voice.PosMeaningEngine
import com.shohayok.pos.voice.RegionalAliasStore
import com.shohayok.pos.voice.VoiceController

@Composable
fun VoiceScreen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val aliasStore = remember { RegionalAliasStore(context) }
    val meaningEngine = remember { PosMeaningEngine { aliasStore.asAliasMap() } }
    val voice = remember { VoiceController(context, scope) }

    val pendingActions = remember { mutableStateListOf<ParsedPosAction>() }
    var searchResultItems by remember { mutableStateOf<List<Product>>(emptyList()) }
    var searchQueryLabel by remember { mutableStateOf("") }
    var lastActiveProduct by remember { mutableStateOf<Product?>(null) }

    var transcript by remember { mutableStateOf("") }
    var manualInput by remember { mutableStateOf("") }
    var direct by remember { mutableStateOf(false) }

    var showAliasDialog by remember { mutableStateOf(false) }
    var aliasSource by remember { mutableStateOf("") }
    var aliasTarget by remember { mutableStateOf("") }

    var newProductDraft by remember { mutableStateOf<Triple<String, Double?, String?>?>(null) }

    // Dedupe — একই ভয়েস টেক্সট ৩.৫ সেকেন্ডে আবার এলে ব্লক
    var lastVoiceText by remember { mutableStateOf("") }
    var lastVoiceTime by remember { mutableStateOf(0L) }

    // ---------- when helpers ----------

    fun actionTitle(a: ParsedPosAction): String = when (a) {
        is ParsedPosAction.SelectCustomer -> "কাস্টমার: ${a.customer.name}"
        is ParsedPosAction.SearchProducts -> "পণ্য খোঁজা: “${a.query}” (${bn(a.matches.size)}টি)"
        is ParsedPosAction.AddCartItem -> "${a.product.name} (${a.unitLabel}) যোগ"
        is ParsedPosAction.SetCartQty -> "${a.product.name} পরিমাণ ${bnQty(a.qty)} (${a.unitLabel})"
        is ParsedPosAction.DeltaCartQty -> "${a.product.name} ${if (a.deltaQty >= 0) "+" else ""}${bnQty(a.deltaQty)} (${a.unitLabel})"
        is ParsedPosAction.RemoveCartItem -> "${a.product.name} (কার্ট থেকে বাদ)"
        is ParsedPosAction.SetProductRate -> "${a.product?.name ?: a.rawProduct} নতুন রেট ${taka(a.rate)}"
        is ParsedPosAction.SuggestNewProduct -> "নতুন পণ্য DB-তে যোগ: “${a.rawProductName}”"
        is ParsedPosAction.RecordCredit -> "${a.customer?.name ?: a.rawPerson ?: "কাস্টমার"} বাকি ${taka(a.amount)}"
        is ParsedPosAction.Unmatched -> "সাধারণ কথা: “${a.rawClause}”"
        ParsedPosAction.UndoLastAction -> "শেষ কাজ ফিরিয়ে আনা (Undo)"
        ParsedPosAction.HoldCurrentCart -> "বর্তমান কার্ট হোল্ড"
        ParsedPosAction.ClearCart -> "কার্ট খালি করা"
        is ParsedPosAction.RestoreHeldByCustomer -> "হোল্ড কার্ট সক্রিয়: “${a.query}”"
        ParsedPosAction.SpeakCartSummary -> "কার্টের তথ্য শোনানো"
    }

    fun actionSubtitle(a: ParsedPosAction): String = when (a) {
        is ParsedPosAction.SelectCustomer -> "${a.customer.village.ifBlank { "কাস্টমার" }} · বাকি ${taka(a.customer.due)}"
        is ParsedPosAction.SearchProducts -> a.matches.take(3).joinToString(", ") { it.name }.ifBlank { "কোনো পণ্য মেলেনি" }
        is ParsedPosAction.AddCartItem -> "${bnQty(a.qty)} × ${taka(a.unitPrice)} = ${taka(a.qty * a.unitPrice)}"
        is ParsedPosAction.SetCartQty -> "সেট: ${bnQty(a.qty)} × ${taka(a.unitPrice)}"
        is ParsedPosAction.DeltaCartQty -> "পরিবর্তন: ${bnQty(a.deltaQty)} × ${taka(a.unitPrice)}"
        is ParsedPosAction.RemoveCartItem -> "কার্ট থেকে সরানো হবে · ১০ সেকেন্ড আনডু"
        is ParsedPosAction.SetProductRate -> if (a.product != null) "আগের দাম ${taka(a.product.price)}" else "নতুন পণ্য হিসেবে যোগ করা যাবে"
        is ParsedPosAction.SuggestNewProduct -> "DB-তে নেই — চাপলে নতুন পণ্য ফর্ম খুলবে"
        is ParsedPosAction.RecordCredit -> if (a.dueTomorrow) "কালকে দেবে বলেছে" else "বাকি খাতায় যোগ হবে"
        is ParsedPosAction.Unmatched -> "আঞ্চলিক শব্দ ম্যাপ করতে চাইলে + শব্দ চাপুন"
        ParsedPosAction.UndoLastAction -> "সর্বশেষ অ্যাকশন বাতিল হবে"
        ParsedPosAction.HoldCurrentCart -> "${vm.customerName}-এর কার্ট হোল্ড হবে"
        ParsedPosAction.ClearCart -> "সব আইটেম মুছে যাবে"
        is ParsedPosAction.RestoreHeldByCustomer ->
            if (a.query.isBlank()) "নাম বা ফোন নম্বর পাওয়া যায়নি"
            else "নাম/ফোন মিলিয়ে হোল্ড কার্ট খোলা হবে"
        ParsedPosAction.SpeakCartSummary ->
            if (vm.cart.isEmpty()) "কার্ট খালি"
            else "${bn(vm.cart.size)} ধরনের পণ্য · মোট ${taka(vm.total)}"
    }

    fun actionEmoji(a: ParsedPosAction): String = when (a) {
        is ParsedPosAction.SelectCustomer -> "👤"
        is ParsedPosAction.SearchProducts -> "🔍"
        is ParsedPosAction.AddCartItem -> a.product.emoji
        is ParsedPosAction.SetCartQty -> "✏️"
        is ParsedPosAction.DeltaCartQty -> "🔢"
        is ParsedPosAction.RemoveCartItem -> "🗑️"
        is ParsedPosAction.SetProductRate -> "🏷️"
        is ParsedPosAction.SuggestNewProduct -> "➕"
        is ParsedPosAction.RecordCredit -> "📒"
        is ParsedPosAction.Unmatched -> "💬"
        ParsedPosAction.UndoLastAction -> "↩️"
        ParsedPosAction.HoldCurrentCart -> "📥"
        ParsedPosAction.ClearCart -> "🧹"
        is ParsedPosAction.RestoreHeldByCustomer -> "🔄"
        ParsedPosAction.SpeakCartSummary -> "🛒"
    }

    fun speakCurrentCustomer() {
        val c = vm.customerId?.let { vm.customer(it) }
        val dueText = c?.let { "বাকি ${taka(it.due)}" } ?: "বাকি নেই"
        vm.announce("চলতি কাস্টমার ${vm.customerName}, $dueText")
    }

    fun executeAction(a: ParsedPosAction) {
        when (a) {
            is ParsedPosAction.SelectCustomer -> {
                vm.setCustomer(a.customer.name, a.customer.id)
                vm.announce("কাস্টমার ${a.customer.name} নির্বাচিত, বাকি ${taka(a.customer.due)}")
            }
            is ParsedPosAction.SearchProducts -> {
                searchQueryLabel = a.query
                searchResultItems = a.matches
                if (a.matches.isNotEmpty()) lastActiveProduct = a.matches.first()
                vm.announce("${bn(a.matches.size)}টি পণ্য পাওয়া গেছে")
            }
            is ParsedPosAction.AddCartItem -> {
                lastActiveProduct = a.product
                vm.addToCart(a.product.id, a.qty, a.unitPrice, a.unitLabel)
                vm.announce("${a.product.name} ${a.unitLabel} ${bnQty(a.qty)} যোগ হয়েছে")
            }
            is ParsedPosAction.SetCartQty -> {
                lastActiveProduct = a.product
                vm.setProductCartQty(a.product.id, a.qty, a.unitPrice, a.unitLabel)
                vm.announce("${a.product.name}-এর পরিমাণ ${bnQty(a.qty)} করা হয়েছে")
            }
            is ParsedPosAction.DeltaCartQty -> {
                lastActiveProduct = a.product
                val currentQty = vm.cart.filter { it.productId == a.product.id }.sumOf { it.qty }
                val targetQty = (currentQty + a.deltaQty).coerceAtLeast(0.0)
                vm.setProductCartQty(a.product.id, targetQty, a.unitPrice, a.unitLabel)
                vm.announce("${a.product.name} এখন ${bnQty(targetQty)}টি")
            }
            is ParsedPosAction.RemoveCartItem -> {
                if (vm.removeProductFromCart(a.product.id)) {
                    vm.announce("${a.product.name} বাদ দেওয়া হয়েছে — ১০ সেকেন্ডের মধ্যে আনডু করুন")
                } else {
                    vm.toast("${a.product.name} কার্টে নেই!")
                }
            }
            is ParsedPosAction.SetProductRate -> {
                if (a.product != null) {
                    lastActiveProduct = a.product
                    vm.updateProductRate(a.product.id, a.rate, a.unit)
                    vm.announce("${a.product.name}-এর নতুন দাম ${taka(a.rate)}")
                } else {
                    newProductDraft = Triple(a.rawProduct, a.rate, a.unit)
                }
            }
            is ParsedPosAction.SuggestNewProduct -> {
                newProductDraft = Triple(a.rawProductName, a.suggestedPrice, a.suggestedUnit)
            }
            is ParsedPosAction.RecordCredit -> {
                val cust = a.customer ?: vm.customerId?.let { vm.customer(it) }
                if (cust != null) {
                    vm.addDueToCustomer(cust.id, a.amount)
                    vm.announce("${cust.name}-এর বাকিতে ${taka(a.amount)} যোগ হয়েছে")
                } else {
                    vm.toast("কাস্টমার পাওয়া যায়নি: ${a.rawPerson ?: ""}")
                }
            }
            is ParsedPosAction.Unmatched -> {
                aliasSource = a.rawClause
                aliasTarget = ""
                showAliasDialog = true
            }
            ParsedPosAction.UndoLastAction -> vm.undoLastAction()
            ParsedPosAction.HoldCurrentCart -> {
                if (vm.cart.isEmpty()) vm.toast("কার্ট খালি — হোল্ড করার কিছু নেই")
                else vm.holdCurrentCart()
            }
            ParsedPosAction.ClearCart -> {
                if (vm.cart.isEmpty()) vm.toast("কার্ট আগেই খালি")
                else vm.clearCart()
            }
            is ParsedPosAction.RestoreHeldByCustomer -> vm.restoreHeldByCustomer(a.query)
            ParsedPosAction.SpeakCartSummary -> vm.speakCartSummary()
        }
    }

    fun handleText(text: String, fromVoice: Boolean = false) {
        val clean = text.trim()
        if (clean.isEmpty()) return

        if (fromVoice) {
            val norm = clean.lowercase().replace(Regex("\\s+"), " ")
            val now = System.currentTimeMillis()
            if (norm == lastVoiceText && now - lastVoiceTime < 3500L) return
            lastVoiceText = norm
            lastVoiceTime = now
        }

        transcript = clean
        val parsed = meaningEngine.interpret(
            rawText = clean,
            products = vm.products,
            customers = vm.customers,
            lastProduct = lastActiveProduct
        )
        if (parsed.isEmpty()) {
            vm.toast("কোনো অ্যাকশন পাওয়া যায়নি")
            return
        }
        if (direct) {
            parsed.forEach { act ->
                if (act is ParsedPosAction.Unmatched || act is ParsedPosAction.SuggestNewProduct) {
                    pendingActions.add(act)
                } else {
                    executeAction(act)
                }
            }
        } else {
            pendingActions.addAll(parsed)
        }
    }

    voice.onFinal = { handleText(it, fromVoice = true) }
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
        SkHeader("ভয়েস দিয়ে অর্ডার", "অফলাইন মডেল + আঞ্চলিক শব্দ DB", onBack = onBack) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {
                    aliasSource = ""
                    aliasTarget = ""
                    showAliasDialog = true
                }) {
                    Text("+ আঞ্চলিক শব্দ", fontWeight = FontWeight.Bold, color = Sk.brand700, fontSize = 12.sp)
                }
                TextButton(onClick = { vm.ttsEnabled = !vm.ttsEnabled }) {
                    Text(
                        if (vm.ttsEnabled) "🔊 TTS" else "🔇 TTS",
                        fontWeight = FontWeight.Bold,
                        color = if (vm.ttsEnabled) Sk.brand700 else Sk.ink500,
                        fontSize = 12.sp
                    )
                }
            }
        }

        UndoBar(vm)

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 640.dp).fillMaxHeight(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier.size(96.dp).clip(CircleShape)
                                .background(if (voice.isListening) Sk.red else Sk.brand600)
                                .clickable { if (voice.isListening) voice.stop() else begin(false) },
                            contentAlignment = Alignment.Center
                        ) { Text(if (voice.isListening) "⏹" else "🎤", fontSize = 40.sp) }
                        Spacer(Modifier.height(10.dp))
                        val line = when {
                            voice.heard.isNotEmpty() -> "“${voice.heard}”"
                            voice.isListening -> voice.status
                            transcript.isNotEmpty() -> "“$transcript”"
                            voice.status.isNotEmpty() -> voice.status
                            else -> "মাইক চাপুন বা নিচে বাংলায় লিখে টেস্ট করুন"
                        }
                        Text(line, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Sk.ink800, textAlign = TextAlign.Center)

                        val curCustomer = vm.customerId?.let { vm.customer(it) }
                        val dueText = curCustomer?.let { " · বাকি ${taka(it.due)}" } ?: ""
                        Text(
                            "চলতি কাস্টমার: ${vm.customerName}$dueText · DB পণ্য: ${bn(vm.products.size)}টি",
                            fontSize = 12.sp,
                            color = Sk.ink500,
                            modifier = Modifier.padding(top = 4.dp)
                        )

                        TextButton(onClick = { speakCurrentCustomer() }) {
                            Text(
                                "🔊 চলতি কাস্টমার শুনুন",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Sk.brand700
                            )
                        }
                        TextButton(onClick = { vm.speakCartSummary() }) {
                            Text(
                                "🛒 কার্টের তথ্য শুনুন",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Sk.brand700
                            )
                        }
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
                        ) { Text(if (voice.isListening && voice.continuous) "⏹ বন্ধ ও পাঠান" else "🔄 কন্টিনিউয়াস", fontWeight = FontWeight.Bold) }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = manualInput,
                            onValueChange = { manualInput = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("ভয়েস টেক্সট টেস্ট করুন (যেমন: কার্টের তথ্য বলো)") },
                            shape = RoundedCornerShape(12.dp)
                        )
                        Button(
                            onClick = {
                                if (manualInput.isNotBlank()) {
                                    handleText(manualInput, fromVoice = false)
                                    manualInput = ""
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Sk.brand600)
                        ) { Text("চালান", fontWeight = FontWeight.Bold) }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("সাজেশন ছাড়া সরাসরি কার্টে/খাতায় যোগ", fontSize = 13.sp, color = Sk.ink600, modifier = Modifier.weight(1f))
                        Switch(checked = direct, onCheckedChange = { direct = it })
                    }
                }
                item {
                    Column(Modifier.fillMaxWidth()) {
                        Text("উদাহরণ — চাপ দিয়ে চেষ্টা করুন", fontSize = 12.sp, color = Sk.ink500)
                        Spacer(Modifier.height(6.dp))
                        listOf(
                            "কাস্টমার রহিম মিয়া, ২ কেজি চাইল আর ৫০০ গ্রাম মুগ ডাল",
                            "মিনিকেট চাল পরিমাণ ৩ কেজি করো",
                            "বেগুন ৫০ টাকা কেজি",
                            "রহিম ভাই ১০ টাকা বাইর নিছে কালকে দেবা চাইছে",
                            "কার্টের তথ্য বলো",
                            "কার্ট হোল্ড করো",
                            "রহিমের কার্ট আনো",
                            "কার্ট খালি করো",
                            "আনডু"
                        ).forEach { ex ->
                            Box(
                                Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(20.dp)).background(Sk.brand50)
                                    .clickable { handleText(ex, fromVoice = false) }.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) { Text("“$ex”", fontSize = 13.sp, color = Sk.brand700) }
                        }
                    }
                }

                if (searchResultItems.isNotEmpty()) {
                    item {
                        SkCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("সার্চ ফলাফল: “$searchQueryLabel”", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                searchResultItems.forEach { p ->
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text("${p.emoji} ${p.name} (${p.size}) · ${taka(p.price)}", Modifier.weight(1f), fontSize = 13.sp)
                                        Button(
                                            onClick = {
                                                vm.addToCart(p.id, 1.0, p.price)
                                                vm.announce("${p.name} কার্টে যোগ হয়েছে")
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Sk.brand600)
                                        ) { Text("+ কার্ট", fontSize = 12.sp) }
                                    }
                                }
                            }
                        }
                    }
                }

                if (pendingActions.isNotEmpty()) {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("ভয়েস সাজেশন ও অ্যাকশন", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                                Text("ঠিক হলে ✓ দিন, ভুল হলে ✕ বাদ দিন", fontSize = 12.sp, color = Sk.ink500)
                            }
                            Box(Modifier.clip(RoundedCornerShape(20.dp)).background(Sk.brand100).padding(horizontal = 10.dp, vertical = 4.dp)) {
                                Text("${bn(pendingActions.size)}টি", fontWeight = FontWeight.Bold, color = Sk.brand700, fontSize = 12.sp)
                            }
                        }
                    }
                    items(pendingActions.size) { i ->
                        val act = pendingActions.getOrNull(i)
                        if (act != null) {
                            SkCard(Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    EmojiThumb(actionEmoji(act), "green", 44.dp, 22)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(actionTitle(act), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text(actionSubtitle(act), fontSize = 12.sp, color = Sk.ink500)
                                    }
                                    Box(
                                        Modifier.size(38.dp).clip(CircleShape).background(Sk.ink100).clickable { pendingActions.remove(act) },
                                        contentAlignment = Alignment.Center
                                    ) { Text("✕", color = Sk.red, fontWeight = FontWeight.Bold) }
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        Modifier.size(38.dp).clip(CircleShape).background(Sk.brand600)
                                            .clickable {
                                                executeAction(act)
                                                pendingActions.remove(act)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) { Text("✓", color = Color.White, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { pendingActions.clear() }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(12.dp)) {
                                Text("সব বাতিল", color = Sk.ink700, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    val list = pendingActions.toList()
                                    pendingActions.clear()
                                    list.forEach { executeAction(it) }
                                },
                                modifier = Modifier.weight(2f).height(48.dp), shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Sk.brand600)
                            ) { Text("সব অ্যাকশন চালান", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }

    if (showAliasDialog) {
        SkFormDialog(
            title = "দৈনিক আঞ্চলিক শব্দ যোগ করুন",
            subtitle = "আঞ্চলিক উচ্চারণ বা STT ভুল শব্দ থেকে সঠিক বাংলা শব্দ সেভ করুন",
            onDismiss = { showAliasDialog = false },
            onSave = {
                if (aliasSource.isNotBlank() && aliasTarget.isNotBlank()) {
                    aliasStore.upsertAlias(aliasSource, aliasTarget, "DAILY")
                    vm.announce("“$aliasSource” → “$aliasTarget” সেভ হয়েছে")
                    showAliasDialog = false
                }
            }
        ) {
            SkField(aliasSource, { aliasSource = it }, label = "আঞ্চলিক / শোনা শব্দ *", hint = "যেমন: চাইল, বাইর নিছে, আঙ্গোরে", autoFocus = true)
            SkField(aliasTarget, { aliasTarget = it }, label = "সঠিক অর্থ / শব্দ *", hint = "যেমন: চাল, বাকি নিছে, আমাদেরকে")
        }
    }

    val draft = newProductDraft
    if (draft != null) {
        ProductFormDialog(
            vm = vm,
            existing = null,
            initialName = draft.first,
            initialPrice = draft.second,
            initialUnit = draft.third,
            onDismiss = { newProductDraft = null },
            onSaved = { saved ->
                lastActiveProduct = saved
                vm.addToCart(saved.id, 1.0, saved.price, saved.size)
            }
        )
    }
}