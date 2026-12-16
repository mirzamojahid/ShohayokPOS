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
import com.shohayok.pos.util.bnQty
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
                (q.isEmpty() ||
                        p.name.lowercase().contains(q) ||
                        p.brand.lowercase().contains(q) ||
                        p.aliases.any { it.lowercase().contains(q) })
    }

    val qtyMap = vm.cart.groupBy { it.productId }
        .mapValues { e -> e.value.sumOf { it.qty } }

    Column(Modifier.fillMaxSize()) {
        // Undo বার — শেষ কাজের লেবেল ও "ফিরিয়ে আনুন" বাটন
        UndoBar(vm)

        SkHeader("বিক্রি করুন", "মাদারগঞ্জ ডিজিটাল খাতা")

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val wide = maxWidth >= 900.dp

            Row(Modifier.fillMaxSize()) {
                // বাম দিক: পণ্যের গ্রিড
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(150.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = if (wide) 24.dp else 100.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column {
                                QuickActions(
                                    onVoice = onOpenVoice,
                                    onScan = onOpenScan,
                                    onNewProduct = { showNewProduct = true },
                                    onNewCustomer = onNewCustomer
                                )
                                Spacer(Modifier.height(12.dp))
                                OutlinedTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    placeholder = {
                                        Text(
                                            "পণ্য খুঁজুন… (যেমন: তেল, ডাল)",
                                            color = Sk.ink400
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Search,
                                            contentDescription = null,
                                            tint = Sk.ink400
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.White,
                                        unfocusedContainerColor = Color.White,
                                        unfocusedBorderColor = Sk.ink200,
                                        focusedBorderColor = Sk.brand500
                                    )
                                )
                                Spacer(Modifier.height(10.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(DemoData.categories, key = { it.id }) { c ->
                                        SkChip("${c.icon} ${c.name}", cat == c.id) {
                                            cat = c.id
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "ছবি দেখে চাপুন — একবার চাপলে ১টি যোগ হবে",
                                    fontSize = 12.sp,
                                    color = Sk.ink500
                                )
                            }
                        }

                        items(filtered, key = { it.id }) { p ->
                            ProductCard(
                                p = p,
                                qty = qtyMap[p.id] ?: 0.0,
                                onClick = {
                                    vm.addToCart(p.id)
                                    vm.toast("${p.name} কার্টে যোগ হয়েছে")
                                }
                            )
                        }

                        // মোবাইল ভিউতে Hold সেকশন (HeldCartsSection দিয়ে প্রতিস্থাপিত)
                        if (!wide && vm.heldCarts.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                HeldCartsSection(vm)
                            }
                        }
                    }

                    // মোবাইল ভিউতে নিচের কার্ট বার
                    if (!wide && vm.cart.isNotEmpty()) {
                        MobileCartBar(
                            vm = vm,
                            onOpenCart = onOpenCart,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }

                // ডান দিক: কার্ট সামারি (ওয়াইড স্ক্রিনে)
                if (wide) {
                    CartSummaryPanel(
                        vm = vm,
                        modifier = Modifier
                            .width(360.dp)
                            .fillMaxHeight()
                            .padding(top = 8.dp, end = 12.dp, bottom = 12.dp)
                    )
                }
            }
        }
    }

    if (showNewProduct) {
        ProductFormDialog(
            vm = vm,
            onDismiss = { showNewProduct = false }
        )
    }
}

@Composable
private fun QuickActions(
    onVoice: () -> Unit,
    onScan: () -> Unit,
    onNewProduct: () -> Unit,
    onNewCustomer: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QuickAction(
            emoji = "🎤",
            label = "ভয়েস বলুন",
            sub = "কথা বলে অর্ডার",
            bg = Sk.brand50,
            fg = Sk.brand600,
            modifier = Modifier.weight(1f),
            onClick = onVoice
        )
        QuickAction(
            emoji = "📷",
            label = "ছবি তুলুন",
            sub = "প্যাকেট খুঁজুন",
            bg = Color(0xFFEFF6FF),
            fg = Color(0xFF3B82F6),
            modifier = Modifier.weight(1f),
            onClick = onScan
        )
        QuickAction(
            emoji = "➕",
            label = "নতুন পণ্য",
            sub = "DB-তে যোগ",
            bg = Color(0xFFF0FDF4),
            fg = Sk.brand700,
            modifier = Modifier.weight(1f),
            onClick = onNewProduct
        )
        QuickAction(
            emoji = "👤",
            label = "কাস্টমার",
            sub = "বাকি খাতা",
            bg = Color(0xFFFFF7ED),
            fg = Sk.due600,
            modifier = Modifier.weight(1f),
            onClick = onNewCustomer
        )
    }
}

@Composable
private fun QuickAction(
    emoji: String,
    label: String,
    sub: String,
    bg: Color,
    fg: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emoji, fontSize = 22.sp)
        Spacer(Modifier.height(4.dp))
        Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = fg)
        Text(sub, fontSize = 10.sp, color = Sk.ink500, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ProductCard(
    p: com.shohayok.pos.data.Product,
    qty: Double,
    onClick: () -> Unit
) {
    SkCard(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(10.dp)) {
            EmojiThumb(p.emoji, p.tint, size = 48.dp, fontSize = 22)
            Spacer(Modifier.height(8.dp))
            Text(
                p.name,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = Sk.ink900,
                maxLines = 2
            )
            Text(p.size, fontSize = 11.sp, color = Sk.ink500)
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    taka(p.price),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = Sk.brand700
                )
                if (qty > 0) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Sk.brand600)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            bnQty(qty),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileCartBar(
    vm: AppViewModel,
    onOpenCart: () -> Unit,
    modifier: Modifier
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(12.dp, 0.dp, 12.dp, 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Sk.ink900)
            .clickable(onClick = onOpenCart)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Text("🛒", fontSize = 18.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "${vm.customerName} · ${bn(vm.cartCount)}টি পণ্য",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp
            )
            Text(
                taka(vm.total),
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp
            )
        }
        Box(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Sk.brand600)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                "হিসাব দেখুন ›",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
    }
}