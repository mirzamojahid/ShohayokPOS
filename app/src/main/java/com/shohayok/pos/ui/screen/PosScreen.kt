package com.shohayok.pos.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shohayok.pos.data.DemoData
import com.shohayok.pos.data.MISC_ID
import com.shohayok.pos.ui.components.*
import com.shohayok.pos.ui.form.ProductFormDialog
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.util.bn
import com.shohayok.pos.util.taka
import com.shohayok.pos.viewmodel.AppViewModel

@Composable
fun PosScreen(
    vm: AppViewModel,
    onOpenVoice: () -> Unit,
    onOpenScan: () -> Unit,
    onOpenCart: () -> Unit,
    onNewCustomer: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("all") }
    var showNewProduct by remember { mutableStateOf(false) }

    val q = query.trim().lowercase()
    val filtered = vm.products.filter { p ->
        p.id != MISC_ID &&
            (cat == "all" || p.cat == cat) &&
            (q.isEmpty() || p.name.lowercase().contains(q) || p.brand.lowercase().contains(q) ||
                p.aliases.any { it.lowercase().contains(q) })
    }
    val qtyMap = vm.cart.groupBy { it.productId }.mapValues { e -> e.value.sumOf { it.qty } }

    Column(Modifier.fillMaxSize()) {
        SkHeader("বিক্রি করুন", "মাদারগঞ্জ ডিজিটাল খাতা")
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val wide = maxWidth >= 900.dp
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(150.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = if (wide) 24.dp else 100.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column {
                                QuickActions(onOpenVoice, onOpenScan, { showNewProduct = true }, onNewCustomer)
                                Spacer(Modifier.height(12.dp))
                                OutlinedTextField(
                                    value = query, onValueChange = { query = it },
                                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                                    placeholder = { Text("পণ্য খুঁজুন… (যেমন: তেল, ডাল)", color = Sk.ink400) },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Sk.ink400) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                                        unfocusedBorderColor = Sk.ink200, focusedBorderColor = Sk.brand500
                                    )
                                )
                                Spacer(Modifier.height(10.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(DemoData.categories, key = { it.id }) { c ->
                                        SkChip("${c.icon} ${c.name}", cat == c.id) { cat = c.id }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("ছবি দেখে চাপুন — একবার চাপলে ১টি যোগ হবে", fontSize = 12.sp, color = Sk.ink500)
                            }
                        }
                        items(filtered, key = { it.id }) { p ->
                            ProductCard(p, qtyMap[p.id] ?: 0, onClick = {
                                vm.addToCart(p.id)
                                vm.toast("${p.name} কার্টে যোগ হয়েছে")
                            })
                        }
                        if (!wide && vm.heldCarts.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) { HeldCartsCard(vm) }
                        }
                    }
                    if (!wide && vm.cart.isNotEmpty()) {
                        MobileCartBar(vm, onOpenCart, Modifier.align(Alignment.BottomCenter))
                    }
                }
                if (wide) {
                    CartSummaryPanel(vm, Modifier.width(360.dp).fillMaxHeight().padding(top = 8.dp, end = 12.dp, bottom = 12.dp))
                }
            }
        }
    }

    if (showNewProduct) {
        ProductFormDialog(vm = vm, onDismiss = { showNewProduct = false })
    }
}

@Composable
private fun QuickActions(onVoice: () -> Unit, onScan: () -> Unit, onNewProduct: () -> Unit, onNewCustomer: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QuickAction("🎤", "ভয়েস বলুন", "কথা বলে অর্ডার", Sk.brand50, Sk.brand600, Modifier.weight(1f), onVoice)
        QuickAction("📷", "ছবি তুলুন", "প্যাকেট খুঁজুন", Color(0xFFEFF6FF), Color(0xFF3B82F6), Modifier.weight(1f), onScan)
        QuickAction("➕", "নতুন পণ্য", "DB-তে যোগ", Color(0xFFF0FDF4), Sk.brand700, Modifier.weight(1f), onNewProduct)
        QuickAction("👤", "কাস্টমার", "বাকি খাতা", Color(0xFFFFF7ED), Sk.due600, Modifier.weight(1f), onNewCustomer)
    }
}

@Composable
private fun QuickAction(emoji: String, label: String, sub: String, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(bg).clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emoji, fontSize = 22.sp)
        Spacer(Modifier.height(4.dp))
        Text(label, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = fg, textAlign = TextAlign.Center, maxLines = 1)
        Text(sub, fontSize = 9.sp, color = Sk.ink500, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
private fun HeldCartsCard(vm: AppViewModel) {
    SkCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text("হোল্ড করা হিসাব", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            vm.heldCarts.forEach { h ->
                Row(
                    Modifier.fillMaxWidth().clickable { vm.restoreHeld(h.id) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(h.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(h.note, fontSize = 12.sp, color = Sk.ink500)
                    }
                    Text(taka(h.total), fontWeight = FontWeight.Bold, color = Sk.brand700)
                }
            }
        }
    }
}

@Composable
private fun MobileCartBar(vm: AppViewModel, onOpenCart: () -> Unit, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().padding(12.dp, 0.dp, 12.dp, 8.dp)
            .clip(RoundedCornerShape(16.dp)).background(Sk.ink900).clickable(onClick = onOpenCart)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Text("🛍️", fontSize = 18.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("${vm.customerName} · ${bn(vm.cartCount)}টি পণ্য", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
            Text(taka(vm.total), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        }
        Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Sk.brand600).padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text("হিসাব দেখুন ›", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}
