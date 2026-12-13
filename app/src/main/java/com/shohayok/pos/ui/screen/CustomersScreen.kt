package com.shohayok.pos.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shohayok.pos.data.Customer
import com.shohayok.pos.ui.components.*
import com.shohayok.pos.ui.form.CustomerFormDialog
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.util.bn
import com.shohayok.pos.util.dial
import com.shohayok.pos.util.taka
import com.shohayok.pos.viewmodel.AppViewModel
import java.util.Calendar

@Composable
fun CustomersScreen(vm: AppViewModel, onOpenCustomer: (Int) -> Unit, onSellTo: (Customer) -> Unit) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") } // all | due | paid
    var showForm by remember { mutableStateOf(false) }
    var collectFor by remember { mutableStateOf<Customer?>(null) }

    val totalDue = vm.customers.sumOf { it.due }
    val dueCount = vm.customers.count { it.due > 0 }
    val top = vm.customers.maxByOrNull { it.due }
    val startOfDay = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val todayCollected = vm.payments.filter { it.date >= startOfDay }.sumOf { it.amount }

    val q = query.trim().lowercase()
    val list = vm.customers.filter { c ->
        (filter == "all" || (filter == "due" && c.due > 0) || (filter == "paid" && c.due <= 0)) &&
            (q.isEmpty() || c.name.lowercase().contains(q) || c.phone.contains(q) ||
                c.village.lowercase().contains(q) || c.address.lowercase().contains(q))
    }.sortedByDescending { it.due }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SkHeader("কাস্টমার ও বাকি খাতা", "Customers")
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    Modifier.widthIn(max = 900.dp).fillMaxHeight(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Sk.due600).padding(20.dp)
                        ) {
                            Text("মোট বাকি পাওনা", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                            Text(taka(totalDue), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                            Text("${bn(dueCount)} জনের কাছে", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile("আজ বাকি আদায়", taka(todayCollected), Modifier.weight(1f), valueColor = Sk.brand700)
                            StatTile("মোট কাস্টমার", "${bn(vm.customers.size)} জন", Modifier.weight(1f))
                        }
                    }
                    if (top != null && top.due > 0) {
                        item {
                            SkCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp)) {
                                    Text("সবচেয়ে বেশি বাকি", fontSize = 12.sp, color = Sk.ink500)
                                    Row {
                                        Text(top.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        Spacer(Modifier.width(8.dp))
                                        Text(taka(top.due), fontWeight = FontWeight.ExtraBold, color = Sk.due600, fontSize = 15.sp)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = query, onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                            placeholder = { Text("নাম, ফোন, গ্রাম বা ঠিকানা দিয়ে খুঁজুন", color = Sk.ink400) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Sk.ink400) },
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                                unfocusedBorderColor = Sk.ink200, focusedBorderColor = Sk.brand500
                            )
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SkChip("সব", filter == "all") { filter = "all" }
                            SkChip("বাকি আছে", filter == "due") { filter = "due" }
                            SkChip("পরিশোধ", filter == "paid") { filter = "paid" }
                        }
                    }
                    item { Text("কাস্টমারের কার্ডে চাপ দিলে সব অর্ডার ও লেনদেন দেখা যাবে", fontSize = 12.sp, color = Sk.ink500) }
                    items(list, key = { it.id }) { c ->
                        CustomerCard(c, onOpen = { onOpenCustomer(c.id) }, onCollect = { collectFor = c }, onSell = { onSellTo(c) })
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { showForm = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            containerColor = Sk.brand600, contentColor = Color.White
        ) { Icon(Icons.Default.Add, contentDescription = "নতুন কাস্টমার") }
    }

    if (showForm) CustomerFormDialog(vm, null, onDismiss = { showForm = false })
    collectFor?.let { c -> CollectDialog(vm, c) { collectFor = null } }
}

@Composable
private fun CustomerCard(c: Customer, onOpen: () -> Unit, onCollect: () -> Unit, onSell: () -> Unit) {
    val context = LocalContext.current
    val hasDue = c.due > 0
    SkCard(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onOpen)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PersonAvatar(
                    c.name, c.photo, 46.dp,
                    if (hasDue) Color(0xFFFFEDD5) else Color(0xFFEDE9FE),
                    if (hasDue) Sk.due600 else Color(0xFF7C3AED)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(c.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(c.village, fontSize = 12.sp, color = Sk.ink500, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(if (hasDue) "বাকি" else "পরিশোধ", fontSize = 11.sp, color = Sk.ink500)
                    Text(taka(c.due), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = if (hasDue) Sk.due600 else Sk.brand700)
                }
            }
            if (c.whatsapp.isNotEmpty() || c.imo.isNotEmpty() || c.messenger.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (c.whatsapp.isNotEmpty()) AppBadge("WhatsApp", Sk.whatsapp)
                    if (c.imo.isNotEmpty()) AppBadge("imo", Sk.imo)
                    if (c.messenger.isNotEmpty()) AppBadge("Messenger", Sk.messenger)
                }
            }
            if (hasDue) {
                Spacer(Modifier.height(10.dp))
                SkBar((c.due / 3500.0).toFloat().coerceAtLeast(0.05f), Sk.due500, Modifier.fillMaxWidth(), 6.dp, Sk.due50)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { if (c.phone.isNotBlank()) context.dial(c.phone) },
                    shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)
                ) { Text("📞 কল", fontSize = 13.sp, color = Sk.ink700) }
                if (hasDue) {
                    OutlinedButton(
                        onClick = onCollect, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)
                    ) { Text("টাকা নিন", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Sk.due600) }
                }
                Button(
                    onClick = onSell, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Sk.brand600)
                ) { Text("বিক্রি", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
fun AppBadge(label: String, color: Color) {
    Row(
        Modifier.clip(RoundedCornerShape(20.dp)).background(Sk.ink50).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Sk.ink600)
    }
}

@Composable
fun CollectDialog(vm: AppViewModel, c: Customer, onDismiss: () -> Unit) {
    var amount by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${c.name} থেকে টাকা নিন") },
        text = {
            Column {
                Text("বর্তমান বাকি: ${taka(c.due)}", color = Sk.due600, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = amount, onValueChange = { amount = it.filter { ch -> ch.isDigit() } },
                    singleLine = true, label = { Text("কত টাকা পেলেন (৳)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    trailingIcon = { TextButton(onClick = { amount = Math.round(c.due).toString() }) { Text("পুরো") } }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val a = amount.toDoubleOrNull() ?: 0.0
                if (a > 0) { vm.collectDue(c.id, a); onDismiss() } else vm.toast("টাকার পরিমাণ লিখুন")
            }) { Text("জমা করুন", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}
