
package com.shohayok.pos.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shohayok.pos.data.PAYMENT_METHODS
import com.shohayok.pos.ui.components.*
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.util.taka
import com.shohayok.pos.viewmodel.AppViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CartScreen(vm: AppViewModel) {

    var discountText by remember { mutableStateOf("") }
    var paidText by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("cash") }
    var picker by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {

        SkHeader("কার্ট / হিসাব", "চলতি বিক্রির হিসাব") {
            if (vm.cart.isNotEmpty()) {
                TextButton(onClick = { vm.holdCurrentCart() }) {
                    Text("হোল্ড")
                }
            }
        }

        if (vm.cart.isEmpty()) {

            Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🛒", fontSize = 56.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "কার্ট খালি",
                        fontSize = 16.sp,
                        color = Sk.ink500
                    )
                }
            }

        } else {

            Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {

                LazyColumn(
                    Modifier.widthIn(max = 640.dp).fillMaxHeight(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    // Customer
                    item {
                        SkCard(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { picker = true }
                        ) {
                            Row(
                                Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PersonAvatar(
                                    vm.customerName,
                                    vm.customerId?.let {
                                        vm.customer(it)?.photo
                                    } ?: "",
                                    40.dp,
                                    Sk.brand100,
                                    Sk.brand700
                                )

                                Spacer(Modifier.width(12.dp))

                                Column(Modifier.weight(1f)) {
                                    Text(
                                        vm.customerName,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "কাস্টমার",
                                        fontSize = 12.sp,
                                        color = Sk.ink500
                                    )
                                }

                                Text(
                                    "›",
                                    fontSize = 22.sp,
                                    color = Sk.ink400
                                )
                            }
                        }
                    }

                    // Cart items
                    item {
                        SkCard(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.padding(
                                    horizontal = 14.dp,
                                    vertical = 6.dp
                                )
                            ) {
                                vm.cart.indices.forEach { i ->
                                    if (i < vm.cart.size) {
                                        CartLineRow(vm, i, compact = false)

                                        if (i < vm.cart.size - 1) {
                                            HorizontalDivider(color = Sk.ink100)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Discount
                    item {
                        SkCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {

                                Text(
                                    "ছাড় (৳)",
                                    fontWeight = FontWeight.SemiBold
                                )

                                Spacer(Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = discountText,
                                    onValueChange = {
                                        discountText = it
                                        vm.applyDiscount(
                                            it.toDoubleOrNull() ?: 0.0
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    placeholder = { Text("০") },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                        }
                    }

                    // Total summary
                    item {
                        SkCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {

                                SumRow("সাবটোটাল", taka(vm.subtotal))

                                if (vm.discount > 0) {
                                    SumRow(
                                        "ছাড়",
                                        "- " + taka(vm.discount),
                                        Sk.due600
                                    )
                                }

                                HorizontalDivider(
                                    Modifier.padding(vertical = 6.dp),
                                    color = Sk.ink100
                                )

                                SumRow(
                                    "মোট",
                                    taka(vm.total),
                                    bold = true,
                                    large = true
                                )
                            }
                        }
                    }

                    // Payment methods
                    item {
                        Column {

                            Text(
                                "পেমেন্ট মাধ্যম",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )

                            Spacer(Modifier.height(8.dp))

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PAYMENT_METHODS.forEach { (key, label, emoji) ->
                                    SkChip(
                                        "$emoji $label",
                                        method == key
                                    ) {
                                        method = key
                                        vm.choosePaymentMethod(key)
                                    }
                                }
                            }
                        }
                    }

                    // Paid amount
                    if (method != "due") {
                        item {
                            Column {

                                Text(
                                    "পেলাম (৳)",
                                    fontWeight = FontWeight.SemiBold
                                )

                                Spacer(Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = paidText,
                                    onValueChange = { paidText = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    placeholder = { Text(taka(vm.total)) },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    trailingIcon = {
                                        TextButton(
                                            onClick = {
                                                paidText = Math.round(vm.total).toString()
                                            }
                                        ) {
                                            Text("পুরো")
                                        }
                                    }
                                )

                                val paid = paidText.toDoubleOrNull() ?: vm.total
                                val due = (vm.total - paid).coerceAtLeast(0.0)

                                if (due > 0) {
                                    Text(
                                        "বাকি থাকবে: ${taka(due)}",
                                        color = Sk.due600,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Complete sale
                    item {
                        Button(
                            onClick = {
                                val paid = if (method == "due") {
                                    0.0
                                } else {
                                    paidText.toDoubleOrNull() ?: vm.total
                                }

                                vm.choosePaymentMethod(method)
                                vm.completeSale(paid)

                                discountText = ""
                                paidText = ""

                                vm.toast("বিক্রি সম্পন্ন · খাতায় জমা হয়েছে")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (method == "due") {
                                    Sk.due600
                                } else {
                                    Sk.brand600
                                }
                            )
                        ) {
                            Text(
                                if (method == "due") {
                                    "বাকি দিয়ে সম্পন্ন"
                                } else {
                                    "পেমেন্ট সম্পন্ন"
                                },
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(Modifier.height(40.dp))
                    }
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
private fun SumRow(
    label: String,
    value: String,
    color: Color = Sk.ink900,
    bold: Boolean = false,
    large: Boolean = false
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            color = Sk.ink500,
            fontSize = if (large) 15.sp else 14.sp
        )

        Spacer(Modifier.weight(1f))

        Text(
            value,
            color = color,
            fontWeight = if (bold) {
                FontWeight.ExtraBold
            } else {
                FontWeight.SemiBold
            },
            fontSize = if (large) 20.sp else 15.sp
        )
    }
}
