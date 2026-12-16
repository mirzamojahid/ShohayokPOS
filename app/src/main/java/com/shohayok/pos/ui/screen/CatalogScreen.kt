package com.shohayok.pos.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shohayok.pos.data.DemoData
import com.shohayok.pos.data.MISC_ID
import com.shohayok.pos.data.Product
import com.shohayok.pos.ui.components.*
import com.shohayok.pos.ui.form.ProductFormDialog
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.util.bn
import com.shohayok.pos.util.bnQty
import com.shohayok.pos.viewmodel.AppViewModel

@Composable
fun CatalogScreen(vm: AppViewModel, onOpenVoice: () -> Unit, onOpenScan: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("all") }
    val prices = remember { mutableStateMapOf<Int, String>() }
    var showProductForm by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }

    val q = query.trim().lowercase()
    val filtered = vm.products.filter { p ->
        p.id != MISC_ID && (cat == "all" || p.cat == cat) &&
                (q.isEmpty() || p.name.lowercase().contains(q) || p.brand.lowercase().contains(q) ||
                        p.size.lowercase().contains(q) || p.aliases.any { it.lowercase().contains(q) })
    }
    val qtyMap = vm.cart.groupBy { it.productId }.mapValues { e -> e.value.sumOf { it.qty } }

    Column(Modifier.fillMaxSize()) {
        SkHeader("পণ্য তালিকা", "Catalog · নতুন পণ্য যোগ বা দাম বদলান") {
            Button(
                onClick = {
                    editingProduct = null
                    showProductForm = true
                },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Sk.brand600)
            ) {
                Text("+ নতুন পণ্য", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("পণ্য খুঁজুন বা বলুন", color = Sk.ink400) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Sk.ink400) },
                trailingIcon = {
                    Row {
                        Text("🎤", fontSize = 20.sp, modifier = Modifier.clickable(onClick = onOpenVoice).padding(8.dp))
                        Text("📷", fontSize = 20.sp, modifier = Modifier.clickable(onClick = onOpenScan).padding(8.dp))
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                    unfocusedBorderColor = Sk.ink200, focusedBorderColor = Sk.brand500
                )
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DemoData.categories, key = { it.id }) { c -> SkChip("${c.icon} ${c.name}", cat == c.id) { cat = c.id } }
            }
            Spacer(Modifier.height(8.dp))
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 900.dp).fillMaxHeight(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    item { Text("কোনো পণ্য পাওয়া যায়নি", color = Sk.ink400, modifier = Modifier.padding(32.dp)) }
                }
                items(filtered, key = { it.id }) { p ->
                    val priceText = prices[p.id] ?: Math.round(p.price).toString()
                    val inCart = qtyMap[p.id] ?: 0.0
                    SkCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            EmojiThumb(p.emoji, p.tint, 48.dp, 26)
                            Spacer(Modifier.width(12.dp))
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clickable {
                                        editingProduct = p
                                        showProductForm = true
                                    }
                            ) {
                                Text(p.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${p.size} · ${p.brand}", fontSize = 12.sp, color = Sk.ink500, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (inCart > 0) "কার্টে ${bnQty(inCart)}টি · এডিট করতে চাপুন" else "স্টক ${bn(p.stock)}টি · এডিট করতে চাপুন",
                                    fontSize = 11.sp, color = if (inCart > 0) Sk.brand700 else Sk.ink400, fontWeight = FontWeight.SemiBold
                                )
                            }
                            OutlinedTextField(
                                value = priceText, onValueChange = { prices[p.id] = it.filter { ch -> ch.isDigit() } },
                                modifier = Modifier.width(92.dp), singleLine = true,
                                prefix = { Text("৳") },
                                textStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(10.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val price = priceText.toDoubleOrNull() ?: p.price
                                    if (price != p.price) vm.updateProductRate(p.id, price)
                                    vm.addToCart(p.id, 1.0, price)
                                    vm.toast("${p.name} কার্টে যোগ হয়েছে")
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Sk.brand600)
                            ) { Text("+ কার্ট", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                        }
                    }
                }
            }
        }
    }

    if (showProductForm) {
        ProductFormDialog(
            vm = vm,
            existing = editingProduct,
            onDismiss = { showProductForm = false }
        )
    }
}