package com.shohayok.pos.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.shohayok.pos.data.Customer
import com.shohayok.pos.data.methodName
import com.shohayok.pos.ui.components.*
import com.shohayok.pos.ui.form.CustomerFormDialog
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.util.*
import com.shohayok.pos.viewmodel.AppViewModel
import kotlin.math.roundToInt

private data class DetailLine(val emoji: String, val name: String, val size: String, val qty: Double, val price: Int)

private data class DetailOrder(
    val id: String, val date: String, val items: Int, val total: Double, val paid: Double, val due: Double,
    val method: String, val lines: List<DetailLine>
)

private data class DetailTxn(val label: String, val date: String, val amount: Double, val positive: Boolean)

/** করিম ভাইয়ের ডেমো অর্ডার (ফ্লাটার অ্যাপের মতো) */
private val demoOrdersForKarim = listOf(
    DetailOrder("১০০৪", "আজ · সকাল ১০:১৬", 4, 3630.0, 1180.0, 2450.0, "ক্যাশ", listOf(
        DetailLine("🫘", "মসুর ডাল (দেশি)", "১ কেজি", 2.0, 120),
        DetailLine("🫗", "রূপচাঁদা সয়াবিন", "১ লিটার", 1.0, 190),
        DetailLine("🌾", "মিনিকেট চাল", "৫০ কেজি বস্তা", 1.0, 3200))),
    DetailOrder("১০০৩", "২৫ নভে · সকাল ৯:৪০", 4, 820.0, 630.0, 190.0, "ক্যাশ", emptyList()),
    DetailOrder("১০০২", "৬ নভে · দুপুর ১২:৪০", 4, 1765.0, 1765.0, 0.0, "বাংলা QR", emptyList()),
    DetailOrder("১০০১", "৮ নভে · সকাল ৮:৪০", 5, 338.0, 338.0, 0.0, "ক্যাশ", emptyList())
)

@Composable
fun CustomerDetailScreen(vm: AppViewModel, customerId: Int, onBack: () -> Unit, onSellTo: (Customer) -> Unit) {
    val c = vm.customer(customerId)
    if (c == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var orderFilter by remember { mutableStateOf("all") }
    var showEdit by remember { mutableStateOf(false) }
    var showCollect by remember { mutableStateOf(false) }
    var openOrder by remember { mutableStateOf<String?>(null) }

    val real = vm.orders.filter { it.customerId == c.id }.map { o ->
        DetailOrder(
            o.id.let { bn(it) }, fmtDate(o.date), o.items.sumOf { it.qty }.roundToInt(), o.total, o.paid, o.due, methodName(o.method),
            o.items.map { i ->
                val p = vm.product(i.productId)
                DetailLine(p?.emoji ?: "📦", p?.name ?: "পণ্য", p?.size ?: "", i.qty, Math.round(i.price).toInt())
            }
        )
    }
    val allOrders = real + (if (c.id == 1) demoOrdersForKarim else emptyList())
    val shown = allOrders.filter {
        orderFilter == "all" || (orderFilter == "due" && it.due > 0) || (orderFilter == "paid" && it.due <= 0)
    }
    val payments = vm.payments.filter { it.customerId == c.id }
    val totalBought = allOrders.sumOf { it.total }
    val totalPaid = allOrders.sumOf { it.paid } + payments.sumOf { it.amount }

    val txns = buildList {
        real.forEach { o ->
            add(DetailTxn("বিক্রি #${o.id}", o.date, o.total, false))
            if (o.paid > 0) add(DetailTxn("পেমেন্ট (${o.method})", o.date, o.paid, true))
        }
        payments.forEach { add(DetailTxn("বাকি আদায়", fmtDate(it.date), it.amount, true)) }
        if (c.id == 1) demoOrdersForKarim.forEach { o ->
            add(DetailTxn("বিক্রি #${o.id}", o.date, o.total, false))
            if (o.paid > 0) add(DetailTxn("পেমেন্ট (${o.method})", o.date, o.paid, true))
        }
    }

    // পেমেন্ট মাধ্যমের হিসাব (শুধু এই স্ক্রিনের অর্ডার থেকে)
    val byMethod = allOrders.filter { it.paid > 0 }.groupBy { it.method }.mapValues { e -> e.value.sumOf { it.paid } }
    val breakdownTotal = byMethod.values.sum() + payments.sumOf { it.amount } + allOrders.sumOf { it.due }

    Column(Modifier.fillMaxSize()) {
        SkHeader("কাস্টমারের বিবরণ", c.name, onBack = onBack, trailing = {
            TextButton(onClick = { showEdit = true }) { Text("✎ এডিট", fontWeight = FontWeight.Bold) }
        })
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 720.dp).fillMaxHeight(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // প্রোফাইল
                item {
                    SkCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PersonAvatar(c.name, c.photo, 64.dp, Color(0xFFFFEDD5), Sk.due600)
                                Spacer(Modifier.width(14.dp))
                                Column {
                                    Text(c.name, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                    Text("আইডি #${bn(c.id)} · যোগ দিয়েছেন ${c.joined}", fontSize = 12.sp, color = Sk.ink500)
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ContactBtn("📞", "কল", Sk.brand50, Sk.brand700, Modifier.weight(1f)) {
                                    if (c.phone.isNotBlank()) context.dial(c.phone) else vm.toast("মোবাইল নম্বর নেই")
                                }
                                if (c.whatsapp.isNotEmpty()) ContactBtn("💬", "WhatsApp", Color(0xFFE7F9EE), Color(0xFF1A9F4B), Modifier.weight(1f)) {
                                    context.openWhatsApp(c.whatsapp)
                                }
                                if (c.imo.isNotEmpty()) ContactBtn("🎥", "imo", Color(0xFFE6F4FF), Sk.imo, Modifier.weight(1f)) {
                                    context.openImo(c.imo)
                                }
                                if (c.messenger.isNotEmpty()) ContactBtn("✉️", "Messenger", Color(0xFFE8F0FF), Sk.messenger, Modifier.weight(1f)) {
                                    context.openMessenger(c.messenger)
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            InfoRow("📱", "মোবাইল", c.phone.ifEmpty { "—" })
                            if (c.village.isNotEmpty()) InfoRow("📍", "এলাকা", c.village)
                            if (c.address.isNotEmpty()) InfoRow("🏠", "ঠিকানা", c.address)
                            if (c.whatsapp.isNotEmpty()) InfoRow("💬", "WhatsApp", c.whatsapp)
                            if (c.imo.isNotEmpty()) InfoRow("🎥", "imo", c.imo)
                            if (c.messenger.isNotEmpty()) InfoRow("✉️", "Messenger", c.messenger)
                        }
                    }
                }
                // বাকি কার্ড
                if (c.due > 0) {
                    item {
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Sk.due600).padding(16.dp)) {
                            Text("বর্তমান বাকি", color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
                            Text(taka(c.due), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { showCollect = true }, modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Sk.due600)
                                ) { Text("টাকা নিন", fontWeight = FontWeight.Bold) }
                                OutlinedButton(
                                    onClick = { onSellTo(c) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)
                                ) { Text("নতুন বিক্রি", color = Color.White, fontWeight = FontWeight.Bold) }
                            }
                            TextButton(onClick = {
                                val phone = c.whatsapp.ifEmpty { c.phone }
                                if (phone.isNotBlank()) context.openWhatsApp(phone, "আসসালামু আলাইকুম ${c.name}, আপনার ${taka(c.due)} বাকি আছে। সুবিধামতো পরিশোধ করবেন। ধন্যবাদ।")
                                else vm.toast("নম্বর নেই")
                            }) { Text("বাকির রিমাইন্ডার পাঠান (WhatsApp)", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp) }
                        }
                    }
                }
                // সারাংশ
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniStat("মোট কেনা", taka(totalBought), Modifier.weight(1f))
                        MiniStat("মোট দিয়েছে", taka(totalPaid), Modifier.weight(1f))
                        MiniStat("অর্ডার", "${bn(allOrders.size)}টি", Modifier.weight(1f))
                    }
                }
                // মাধ্যম অনুযায়ী
                if (breakdownTotal > 0) {
                    item {
                        SkCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Text("কোন মাধ্যমে টাকা দিয়েছে", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Spacer(Modifier.height(10.dp))
                                val rows = byMethod.entries.toMutableList().map { it.key to it.value } +
                                        (if (payments.isNotEmpty()) listOf("বাকি আদায়" to payments.sumOf { it.amount }) else emptyList())
                                rows.forEach { (m, amt) -> MethodRow("🟢 $m", amt, breakdownTotal, Sk.ink900) }
                                val dueAll = allOrders.sumOf { it.due }
                                if (dueAll > 0) MethodRow("🟠 এখনো বাকি", dueAll, breakdownTotal, Sk.due600)
                            }
                        }
                    }
                }
                // ট্যাব
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TabBtn("অর্ডার (${bn(allOrders.size)})", tab == 0, Modifier.weight(1f)) { tab = 0 }
                        TabBtn("লেনদেন (${bn(txns.size)})", tab == 1, Modifier.weight(1f)) { tab = 1 }
                    }
                }
                if (tab == 0) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterPill("সব", orderFilter == "all") { orderFilter = "all" }
                            FilterPill("বাকি", orderFilter == "due") { orderFilter = "due" }
                            FilterPill("পরিশোধ", orderFilter == "paid") { orderFilter = "paid" }
                        }
                    }
                    if (shown.isEmpty()) {
                        item { Text("এখনো কোনো অর্ডার নেই", color = Sk.ink400, modifier = Modifier.padding(24.dp)) }
                    }
                    items(shown.size) { i ->
                        val o = shown[i]
                        OrderCard(o, expanded = openOrder == o.id, onToggle = { openOrder = if (openOrder == o.id) null else o.id })
                    }
                } else {
                    if (txns.isEmpty()) {
                        item { Text("এখনো কোনো লেনদেন নেই", color = Sk.ink400, modifier = Modifier.padding(24.dp)) }
                    }
                    items(txns.size) { i ->
                        val t = txns[i]
                        SkCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(t.label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(t.date, fontSize = 12.sp, color = Sk.ink500)
                                }
                                Text((if (t.positive) "+ " else "") + taka(t.amount), fontWeight = FontWeight.ExtraBold,
                                    color = if (t.positive) Sk.brand700 else Sk.ink900)
                            }
                        }
                    }
                }
            }
        }
    }
    if (showEdit) CustomerFormDialog(vm, c, onDismiss = { showEdit = false })
    if (showCollect) CollectDialog(vm, c) { showCollect = false }
}

@Composable
private fun ContactBtn(emoji: String, label: String, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(bg).clickable(onClick = onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emoji, fontSize = 18.sp)
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = fg)
    }
}

@Composable
private fun InfoRow(emoji: String, label: String, value: String) {
    Row(Modifier.padding(bottom = 8.dp)) {
        Text(emoji, fontSize = 14.sp)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, fontSize = 11.sp, color = Sk.ink400)
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier) {
    SkCard(modifier, shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 11.sp, color = Sk.ink500)
            Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
        }
    }
}

@Composable
private fun MethodRow(label: String, amount: Double, total: Double, valueColor: Color) {
    val pct = if (total > 0) Math.round(amount / total * 100).toInt() else 0
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        Text("${bn(pct)}%", fontSize = 12.sp, color = Sk.ink400)
        Spacer(Modifier.width(12.dp))
        Text(taka(amount), modifier = Modifier.widthIn(min = 64.dp), textAlign = TextAlign.End,
            fontWeight = FontWeight.Bold, fontSize = 12.sp, color = valueColor)
    }
}

@Composable
private fun TabBtn(label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp)).background(if (on) Sk.brand600 else Color.White)
            .clickable(onClick = onClick).padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, fontWeight = FontWeight.Bold, color = if (on) Color.White else Sk.ink600) }
}

@Composable
private fun FilterPill(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) Sk.ink900 else Color.White)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp)
    ) { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else Sk.ink600) }
}

@Composable
private fun OrderCard(o: DetailOrder, expanded: Boolean, onToggle: () -> Unit) {
    SkCard(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onToggle)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("অর্ডার #${o.id}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("${o.date} · ${bn(o.items)}টি পণ্য · ${o.method}", fontSize = 12.sp, color = Sk.ink500)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(taka(o.total), fontWeight = FontWeight.ExtraBold)
                    Text(if (o.due > 0) "বাকি ${taka(o.due)}" else "পরিশোধিত", fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                        color = if (o.due > 0) Sk.due600 else Sk.brand700)
                }
            }
            if (expanded && o.lines.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Sk.ink100)
                o.lines.forEach { l ->
                    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(l.emoji, fontSize = 20.sp)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(l.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("${l.size} · ${bnQty(l.qty)} × ${taka(l.price)}", fontSize = 11.sp, color = Sk.ink500)
                        }
                        Text(taka(l.qty * l.price), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}