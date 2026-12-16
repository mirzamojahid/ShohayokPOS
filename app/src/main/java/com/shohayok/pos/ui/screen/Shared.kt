package com.shohayok.pos.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.shohayok.pos.data.Product
import com.shohayok.pos.ui.components.*
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.util.bn
import com.shohayok.pos.util.bnQty
import com.shohayok.pos.util.taka
import com.shohayok.pos.viewmodel.AppViewModel

@Composable
fun ProductCard(
    p: Product,
    cartQty: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SkCard(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(86.dp)
                .background(tintColor(p.tint)),
            contentAlignment = Alignment.Center
        ) {
            Text(p.emoji, fontSize = 40.sp)

            if (cartQty > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Sk.brand600)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        bn(cartQty),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        Column(Modifier.padding(10.dp)) {
            Text(
                p.name,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = Sk.ink900
            )

            Text(
                "${p.size} · ${p.brand}",
                fontSize = 11.sp,
                color = Sk.ink500,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(6.dp))

            Text(
                taka(p.price),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = Sk.brand700
            )
        }
    }
}

@Composable
fun CustomerPickerDialog(
    vm: AppViewModel,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White
        ) {
            Column(Modifier.heightIn(max = 520.dp)) {
                Text(
                    "কাস্টমার বেছে নিন",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(16.dp)
                )

                HorizontalDivider(color = Sk.ink100)

                LazyColumn {
                    items(vm.customers, key = { it.id }) { c ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.setCustomer(c.name, c.id)
                                    onDismiss()
                                }
                                .padding(
                                    horizontal = 16.dp,
                                    vertical = 10.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PersonAvatar(
                                c.name,
                                c.photo,
                                40.dp,
                                Sk.brand100,
                                Sk.brand700
                            )

                            Spacer(Modifier.width(12.dp))

                            Column {
                                Text(
                                    c.name,
                                    fontWeight = FontWeight.SemiBold
                                )

                                Text(
                                    "${c.village} · বাকি ${taka(c.due)}",
                                    fontSize = 12.sp,
                                    color = Sk.ink500
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** বাঁদিকে কার্ট লাইন: ইমোজি, নাম, দাম, − পরিমাণ + */
@Composable
fun CartLineRow(
    vm: AppViewModel,
    index: Int,
    compact: Boolean
) {
    val item = vm.cart[index]
    val p = vm.product(item.productId)

    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EmojiThumb(
            p?.emoji ?: "📦",
            p?.tint ?: "",
            if (compact) 36.dp else 44.dp,
            if (compact) 18 else 24
        )

        Spacer(Modifier.width(10.dp))

        Column(Modifier.weight(1f)) {
            Text(
                p?.name ?: "পণ্য",
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                "${item.unitLabel.ifBlank { p?.size ?: "" }} · ${taka(item.price)}",
                fontSize = 11.sp,
                color = Sk.ink500,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        CartQtyStepper(
            item.qty,
            { vm.setQtyAt(index, item.qty - 1) },
            { vm.setQtyAt(index, item.qty + 1) }
        )

        if (compact) {
            Text(
                taka(item.qty * item.price),
                modifier = Modifier.width(62.dp),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.End
            )
        }
    }
}

/** দশমিক পরিমাণের জন্য − পরিমাণ + */
@Composable
private fun CartQtyStepper(qty: Double, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepButton("−", onMinus)
        Text(
            bnQty(qty),
            modifier = Modifier.widthIn(min = 30.dp).padding(horizontal = 4.dp),
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        StepButton("+", onPlus)
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Sk.ink100)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Sk.ink800)
    }
}

/** ডেস্কটপ / ট্যাবলেটের ডান পাশের চলতি হিসাব + কিপ্যাড */
@Composable
fun CartSummaryPanel(
    vm: AppViewModel,
    modifier: Modifier = Modifier
) {
    var keypad by remember { mutableStateOf("") }
    var picker by remember { mutableStateOf(false) }

    fun press(k: String) {
        keypad = when (k) {
            "C" -> ""
            "⌫" -> keypad.dropLast(1)

            "+100", "+500", "+1000" ->
                ((keypad.toIntOrNull() ?: 0) + k.drop(1).toInt()).toString()

            else -> if (keypad.length < 8) keypad + k else keypad
        }
    }

    SkCard(modifier) {

        // Header
        Row(
            Modifier
                .fillMaxWidth()
                .padding(
                    start = 14.dp,
                    end = 4.dp,
                    top = 6.dp,
                    bottom = 6.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "চলতি হিসাব",
                fontSize = 12.sp,
                color = Sk.ink500
            )

            Spacer(Modifier.weight(1f))

            Text(
                vm.customerName,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                modifier = Modifier
                    .clickable { picker = true }
                    .padding(8.dp)
            )

            TextButton(
                onClick = { vm.holdCurrentCart() },
                enabled = vm.cart.isNotEmpty()
            ) {
                Text("হোল্ড")
            }

            TextButton(
                onClick = { vm.clearCart() },
                enabled = vm.cart.isNotEmpty()
            ) {
                Text("খালি")
            }
        }

        HorizontalDivider(color = Sk.ink100)

        // Cart items
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (vm.cart.isEmpty()) {
                Text(
                    "কার্ট খালি",
                    color = Sk.ink400,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(10.dp)
                ) {
                    items(vm.cart.size) { i ->
                        if (i < vm.cart.size) {
                            CartLineRow(vm, i, compact = true)
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = Sk.ink100)

        // Keypad amount
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                "খুচরা দাম লিখুন",
                fontSize = 12.sp,
                color = Sk.ink500
            )

            Spacer(Modifier.weight(1f))

            Text(
                if (keypad.isEmpty()) "৳০" else "৳${bn(keypad)}",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp
            )
        }

        val rows = listOf(
            listOf(
                "১" to "1",
                "২" to "2",
                "৩" to "3",
                "+১০০" to "+100"
            ),
            listOf(
                "৪" to "4",
                "৫" to "5",
                "৬" to "6",
                "+৫০০" to "+500"
            ),
            listOf(
                "৭" to "7",
                "৮" to "8",
                "৯" to "9",
                "+১০০০" to "+1000"
            )
        )

        Column(Modifier.padding(horizontal = 8.dp)) {
            rows.forEach { row ->
                Row {
                    row.forEachIndexed { i, (label, value) ->
                        KeyButton(
                            label,
                            i == 3,
                            Modifier.weight(1f)
                        ) {
                            press(value)
                        }
                    }
                }
            }

            Row {
                KeyButton(
                    "C",
                    false,
                    Modifier.weight(1f),
                    Sk.due50,
                    Sk.due600
                ) {
                    press("C")
                }

                KeyButton(
                    "০",
                    false,
                    Modifier.weight(1f)
                ) {
                    press("0")
                }

                KeyButton(
                    "⌫",
                    false,
                    Modifier.weight(1f)
                ) {
                    press("⌫")
                }

                KeyButton(
                    "যোগ",
                    false,
                    Modifier.weight(1f),
                    Sk.brand600,
                    Color.White
                ) {
                    val price = keypad.toDoubleOrNull() ?: 0.0

                    if (price > 0) {
                        vm.addToCart(
                            com.shohayok.pos.data.MISC_ID,
                            1.0,
                            price
                        )
                        keypad = ""
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        HorizontalDivider(color = Sk.ink100)

        // Total and payment
        Column(Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${bn(vm.cartCount)}টি পণ্য",
                    fontSize = 12.sp,
                    color = Sk.ink500
                )

                Spacer(Modifier.weight(1f))

                Text(
                    taka(vm.total),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                // Due payment
                OutlinedButton(
                    onClick = {
                        vm.choosePaymentMethod("due")
                        vm.completeSale(0.0)
                        vm.toast("বাকি খাতায় জমা হয়েছে")
                    },
                    enabled = vm.cart.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(
                        "বাকি খাতা",
                        fontWeight = FontWeight.Bold,
                        color = Sk.due600
                    )
                }

                // Cash payment
                Button(
                    onClick = {
                        vm.choosePaymentMethod("cash")
                        vm.completeSale(vm.total)
                        vm.toast("পেমেন্ট সম্পন্ন")
                    },
                    enabled = vm.cart.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(2f)
                        .height(48.dp)
                ) {
                    Text(
                        "পেমেন্ট নিন",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (picker) {
        CustomerPickerDialog(vm) {
            picker = false
        }
    }
}

@Composable
private fun KeyButton(
    label: String,
    accent: Boolean,
    modifier: Modifier,
    bg: Color = Sk.ink50,
    fg: Color = Sk.ink800,
    onClick: () -> Unit
) {
    val background = if (accent) Sk.brand50 else bg
    val color = if (accent) Sk.brand700 else fg

    Box(
        modifier
            .padding(3.dp)
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = color
        )
    }
}