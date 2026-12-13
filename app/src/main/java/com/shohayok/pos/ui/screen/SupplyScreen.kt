package com.shohayok.pos.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shohayok.pos.data.DemoData
import com.shohayok.pos.data.MISC_ID
import com.shohayok.pos.data.Product
import com.shohayok.pos.data.Supplier
import com.shohayok.pos.ui.components.*
import com.shohayok.pos.ui.form.SupplierFormDialog
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.util.bn
import com.shohayok.pos.util.dial
import com.shohayok.pos.util.sendSms
import com.shohayok.pos.util.taka
import com.shohayok.pos.viewmodel.AppViewModel

private const val STEP = 5
private const val DEFAULT_QTY = 10
private const val BAR_CAP = 40
private const val LOW_LIMIT = 10

@Composable
fun SupplyScreen(vm: AppViewModel) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf("all") }
    val order = remember { mutableStateMapOf<Int, Int>() }
    var supplierId by remember { mutableStateOf<Int?>(null) }
    var formFor by remember { mutableStateOf<Supplier?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    val stock = DemoData.products.filter { it.id != MISC_ID }
    val items = stock.filter { filter == "all" || it.stock <= LOW_LIMIT }.sortedBy { it.stock }
    val lowItems = stock.filter { it.stock <= 6 }
    val selected = vm.suppliers.firstOrNull { it.id == supplierId } ?: vm.suppliers.firstOrNull()
    val orderTotal = order.entries.sumOf { (id, q) -> (vm.product(id)?.minPrice ?: 0.0) * q }

    fun change(id: Int, delta: Int) {
        val q = (order[id] ?: 0) + delta
        if (q <= 0) order.remove(id) else order[id] = q
    }

    fun sendOrder() {
        if (order.isEmpty()) { vm.toast("অর্ডার লিস্ট খালি"); return }
        val sup = selected
        if (sup == null) { vm.toast("আগে একজন পাইকার যোগ করুন"); return }
        if (sup.phone.isBlank()) { vm.toast("এই পাইকারের মোবাইল নম্বর নেই — আগে নম্বর দিন"); return }
        val lines = order.entries.joinToString("\n") { (id, q) ->
            val p = vm.product(id)
            "${p?.name ?: ""} ${p?.size ?: ""} - ${bn(q)}টি"
        }
        context.sendSms(sup.phone, "মাদারগঞ্জ স্টোর অর্ডার:\n$lines")
        vm.toast("${sup.name}-কে অর্ডার পাঠানো হচ্ছে")
    }

    val onChange: (Int, Int) -> Unit = { id, d -> change(id, d) }
    val onSend: () -> Unit = { sendOrder() }

    Column(Modifier.fillMaxSize()) {
        SkHeader("সাপ্লাই / হাব", "স্টক ও পাইকারি অর্ডার")
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val desktop = maxWidth >= 900.dp
            val pad = if (desktop) 24.dp else 16.dp
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = pad, end = pad, top = 16.dp, bottom = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(Modifier.widthIn(max = 1200.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    StatsRow(stock, order.size)
                    if (lowItems.isNotEmpty()) {
                        LowAlert(lowItems) {
                            lowItems.forEach { if (!order.containsKey(it.id)) order[it.id] = DEFAULT_QTY }
                            vm.toast("কম স্টকের পণ্য অর্ডারে যোগ হলো")
                        }
                    }
                    if (desktop) {
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.Top) {
                            Box(Modifier.weight(1f)) { StockCard(items, filter, { filter = it }, order, true, onChange) }
                            Column(Modifier.width(360.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                                OrderCard(vm, order, orderTotal, selected, { supplierId = it }, onChange, onSend) { formFor = null; showForm = true }
                                SuppliersCard(vm, { formFor = null; showForm = true }, { formFor = it; showForm = true }, { context.dial(it.phone) })
                            }
                        }
                    } else {
                        StockCard(items, filter, { filter = it }, order, false, onChange)
                        OrderCard(vm, order, orderTotal, selected, { supplierId = it }, onChange, onSend) { formFor = null; showForm = true }
                        SuppliersCard(vm, { formFor = null; showForm = true }, { formFor = it; showForm = true }, { context.dial(it.phone) })
                    }
                }
            }
        }
    }

    if (showForm) {
        SupplierFormDialog(vm, formFor, onDismiss = { showForm = false; formFor = null }, onDone = { id ->
            if (id > 0) supplierId = id else if (id == -1 && supplierId == formFor?.id) supplierId = null
        })
    }
}

@Composable
private fun StatsRow(stock: List<Product>, orderCount: Int) {
    val total = stock.sumOf { it.minPrice * it.stock }
    val low = stock.count { it.stock <= LOW_LIMIT }
    BoxWithConstraints {
        if (maxWidth >= 640.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SupplyTile(0, total, stock.size, low, orderCount, Modifier.weight(1f))
                SupplyTile(1, total, stock.size, low, orderCount, Modifier.weight(1f))
                SupplyTile(2, total, stock.size, low, orderCount, Modifier.weight(1f))
                SupplyTile(3, total, stock.size, low, orderCount, Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SupplyTile(0, total, stock.size, low, orderCount, Modifier.weight(1f))
                    SupplyTile(1, total, stock.size, low, orderCount, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SupplyTile(2, total, stock.size, low, orderCount, Modifier.weight(1f))
                    SupplyTile(3, total, stock.size, low, orderCount, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SupplyTile(index: Int, total: Double, types: Int, low: Int, orderCount: Int, modifier: Modifier) {
    when (index) {
        0 -> StatTile("মোট স্টকের দাম", taka(total), modifier)
        1 -> StatTile("পণ্যের ধরন", "${bn(types)}টি", modifier)
        2 -> StatTile("কম স্টক", "${bn(low)}টি", modifier, Sk.due600, Color(0xFFFFF7ED), Color(0xFFFFEAD5), Color(0xFFC2410C))
        else -> StatTile("অর্ডার লিস্টে", "${bn(orderCount)}টি", modifier, Sk.brand700, Sk.brand50, Color(0xFFA6F4C5), Color(0xFF05603A))
    }
}

@Composable
private fun LowAlert(low: List<Product>, onAddAll: () -> Unit) {
    SkCard(Modifier.fillMaxWidth(), borderColor = Sk.due500.copy(alpha = 0.4f)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Sk.due50), contentAlignment = Alignment.Center) {
                Text("⚠️", fontSize = 20.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("কিছু পণ্য শেষ হয়ে যাচ্ছে", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text(low.joinToString(", ") { "${it.name} (${bn(it.stock)}টি বাকি)" }, fontSize = 13.sp, color = Sk.ink600)
            }
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = onAddAll, shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Sk.due500)
            ) { Text("সব অর্ডারে দিন", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun StockCard(
    items: List<Product>, filter: String, onFilter: (String) -> Unit,
    order: Map<Int, Int>, table: Boolean, change: (Int, Int) -> Unit
) {
    SkCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("স্টক তালিকা", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
            SkSegmented(listOf("all" to "সব", "low" to "কম স্টক"), filter, onFilter)
        }
        HorizontalDivider(color = Sk.ink100)
        if (table) {
            Row(Modifier.fillMaxWidth().background(Sk.ink50).padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("পণ্য", Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Sk.ink500)
                Text("স্টক", Modifier.width(150.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Sk.ink500)
                Spacer(Modifier.width(12.dp))
                Text("দাম", Modifier.width(90.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Sk.ink500, textAlign = TextAlign.End)
                Spacer(Modifier.width(140.dp))
            }
        }
        if (items.isEmpty()) Text("কোনো পণ্য নেই", color = Sk.ink400, modifier = Modifier.padding(32.dp))
        items.forEachIndexed { i, p ->
            if (i > 0) HorizontalDivider(color = Sk.ink100)
            if (table) StockRowTable(p, order[p.id], change) else StockRowCompact(p, order[p.id], change)
        }
    }
}

@Composable
private fun ProductInfo(p: Product, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        EmojiThumb(p.emoji, p.tint, 44.dp, 24)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(p.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${p.size} • ${p.brand}", fontSize = 12.sp, color = Sk.ink500, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun StockBar(p: Product, modifier: Modifier = Modifier) {
    val low = p.stock <= LOW_LIMIT
    val color = if (low) Sk.due500 else if (p.stock <= 20) Color(0xFFFBBF24) else Sk.brand500
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${bn(p.stock)}টি", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = if (low) Sk.due600 else Sk.ink700)
            if (low) Text("কম!", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Sk.due600)
        }
        Spacer(Modifier.height(4.dp))
        SkBar((p.stock.toFloat() / BAR_CAP).coerceAtLeast(0.04f), color, Modifier.fillMaxWidth())
    }
}

/** + অর্ডার  →  − ৫ + */
@Composable
private fun OrderControl(p: Product, qty: Int?, change: (Int, Int) -> Unit) {
    if (qty == null) {
        OutlinedButton(
            onClick = { change(p.id, DEFAULT_QTY) }, shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.height(36.dp)
        ) { Text("+ অর্ডার", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Sk.ink700) }
    } else {
        QtyStepper(qty, { change(p.id, -STEP) }, { change(p.id, STEP) })
    }
}

@Composable
private fun StockRowTable(p: Product, qty: Int?, change: (Int, Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        ProductInfo(p, Modifier.weight(1f))
        StockBar(p, Modifier.width(150.dp))
        Spacer(Modifier.width(12.dp))
        Text(taka(p.minPrice), Modifier.width(90.dp), fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
        Box(Modifier.width(140.dp), contentAlignment = Alignment.CenterEnd) { OrderControl(p, qty, change) }
    }
}

@Composable
private fun StockRowCompact(p: Product, qty: Int?, change: (Int, Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProductInfo(p, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            OrderControl(p, qty, change)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            StockBar(p, Modifier.weight(1f))
            Spacer(Modifier.width(16.dp))
            Text(taka(p.minPrice), fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun OrderCard(
    vm: AppViewModel, order: Map<Int, Int>, total: Double, selected: Supplier?,
    onSelect: (Int) -> Unit, change: (Int, Int) -> Unit, onSend: () -> Unit, onNewSupplier: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    SkCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("অর্ডার লিস্ট", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Text("পাইকারের কাছে পাঠান", fontSize = 12.sp, color = Sk.ink500)
        }
        HorizontalDivider(color = Sk.ink100)
        if (order.isEmpty()) {
            Text("স্টক থেকে + অর্ডার চাপুন", fontSize = 13.sp, color = Sk.ink500,
                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), textAlign = TextAlign.Center)
        } else {
            order.entries.toList().forEach { (id, qty) ->
                val p = vm.product(id) ?: return@forEach
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    EmojiThumb(p.emoji, p.tint, 36.dp, 20)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${bn(qty)}টি × ${taka(p.minPrice)}", fontSize = 12.sp, color = Sk.ink500)
                    }
                    Text("✕", fontSize = 16.sp, color = Sk.ink400, modifier = Modifier.clickable { change(id, -qty) }.padding(8.dp))
                }
            }
        }
        HorizontalDivider(color = Sk.ink100)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("আনুমানিক খরচ", fontSize = 13.sp, color = Sk.ink500)
                Spacer(Modifier.weight(1f))
                Text(taka(total), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }
            if (selected == null) {
                OutlinedButton(onClick = onNewSupplier, modifier = Modifier.fillMaxWidth()) { Text("আগে একজন পাইকার যোগ করুন") }
            } else {
                Box {
                    OutlinedButton(
                        onClick = { menu = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(selected.name, Modifier.weight(1f), color = Sk.ink800, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("▾", color = Sk.ink500)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        vm.suppliers.forEach { s ->
                            DropdownMenuItem(text = { Text(s.name) }, onClick = { onSelect(s.id); menu = false })
                        }
                    }
                }
            }
            Button(
                onClick = onSend, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Sk.brand600)
            ) { Text("🚚  অর্ডার পাঠান (SMS)", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun SuppliersCard(vm: AppViewModel, onNew: () -> Unit, onEdit: (Supplier) -> Unit, onCall: (Supplier) -> Unit) {
    SkCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("পাইকার / হাব", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Button(
                onClick = onNew, shape = RoundedCornerShape(8.dp), contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.height(36.dp), colors = ButtonDefaults.buttonColors(containerColor = Sk.brand600)
            ) { Text("+ নতুন পাইকার", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        }
        HorizontalDivider(color = Sk.ink100)
        if (vm.suppliers.isEmpty()) {
            Text("কোনো পাইকার নেই — নতুন পাইকার চাপুন", color = Sk.ink400, modifier = Modifier.padding(28.dp))
        }
        vm.suppliers.forEachIndexed { i, s ->
            if (i > 0) HorizontalDivider(color = Sk.ink100)
            val desc = listOf(s.items, s.day).filter { it.isNotBlank() }.joinToString(" • ")
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (s.photo.isNotEmpty()) PersonAvatar(s.name, s.photo, 40.dp)
                else Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Sk.ink100), contentAlignment = Alignment.Center) { Text("🚚", fontSize = 18.sp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(desc.ifEmpty { s.area.ifEmpty { "—" } }, fontSize = 12.sp, color = Sk.ink500, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (s.whatsapp.isNotEmpty() || s.imo.isNotEmpty() || s.messenger.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (s.whatsapp.isNotEmpty()) AppBadge("WhatsApp", Sk.whatsapp)
                            if (s.imo.isNotEmpty()) AppBadge("imo", Sk.imo)
                            if (s.messenger.isNotEmpty()) AppBadge("Messenger", Sk.messenger)
                        }
                    }
                }
                Text("✎", fontSize = 18.sp, color = Sk.ink500, modifier = Modifier.clickable { onEdit(s) }.padding(8.dp))
                if (s.phone.isNotBlank()) {
                    Box(
                        Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Sk.brand50).clickable { onCall(s) },
                        contentAlignment = Alignment.Center
                    ) { Text("📞", fontSize = 16.sp) }
                }
            }
        }
    }
}
