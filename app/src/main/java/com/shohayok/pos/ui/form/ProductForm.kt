package com.shohayok.pos.ui.form

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shohayok.pos.data.DemoData
import com.shohayok.pos.data.Product
import com.shohayok.pos.ui.components.SkChip
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.viewmodel.AppViewModel

private val UNIT_OPTIONS = listOf(
    "kg" to "কেজি (kg)",
    "g" to "গ্রাম (g)",
    "l" to "লিটার (l)",
    "ml" to "মিলি (ml)",
    "pcs" to "পিস (pcs)",
    "packet" to "প্যাকেট"
)

private val EMOJI_OPTIONS = listOf("📦", "🌾", "🫗", "🫘", "🧼", "🧴", "🍪", "🍵", "🔥", "🥔", "🍆", "🧅")

@Composable
fun ProductFormDialog(
    vm: AppViewModel,
    existing: Product? = null,
    initialName: String = "",
    initialPrice: Double? = null,
    initialUnit: String? = null,
    onDismiss: () -> Unit,
    onSaved: (Product) -> Unit = {}
) {
    val isNew = existing == null
    var name by remember { mutableStateOf(existing?.name ?: initialName) }
    var price by remember {
        mutableStateOf(
            when {
                existing != null -> Math.round(existing.price).toString()
                initialPrice != null && initialPrice > 0 -> Math.round(initialPrice).toString()
                else -> ""
            }
        )
    }
    var unit by remember { mutableStateOf(existing?.unit ?: initialUnit ?: "kg") }
    var unitQty by remember {
        mutableStateOf(
            existing?.unitQty?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "1"
        )
    }
    var brand by remember { mutableStateOf(existing?.brand ?: "") }
    var cat by remember { mutableStateOf(existing?.cat?.ifBlank { "rice" } ?: "rice") }
    var stock by remember { mutableStateOf(existing?.stock?.toString() ?: "20") }
    var emoji by remember { mutableStateOf(existing?.emoji ?: "📦") }
    var aliasesText by remember { mutableStateOf(existing?.aliases?.joinToString(", ") ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    fun unitBanglaLabel(u: String, q: String): String {
        val label = when (u) {
            "kg" -> "কেজি"
            "g" -> "গ্রাম"
            "l" -> "লিটার"
            "ml" -> "মিলি"
            "packet" -> "প্যাকেট"
            else -> "পিস"
        }
        return "$q $label"
    }

    fun save() {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            error = "পণ্যের নাম লিখুন"
            return
        }
        val pVal = price.trim().toDoubleOrNull()
        if (pVal == null || pVal < 0.0) {
            error = "সঠিক দাম দিন"
            return
        }
        val uQty = (unitQty.trim().toDoubleOrNull() ?: 1.0).coerceAtLeast(0.01)
        val stk = (stock.trim().toIntOrNull() ?: 0).coerceAtLeast(0)
        val aliasList = aliasesText.split(",", "।", "\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        val sizeText = unitBanglaLabel(unit, if (uQty % 1.0 == 0.0) uQty.toInt().toString() else uQty.toString())

        val savedProduct = if (existing == null) {
            val id = vm.nextProductId()
            val p = Product(
                id = id,
                name = cleanName,
                price = pVal,
                size = sizeText,
                brand = brand.trim().ifBlank { "স্থানীয়" },
                cat = cat,
                minPrice = pVal,
                stock = stk,
                emoji = emoji,
                tint = "green",
                aliases = (aliasList + cleanName).distinct(),
                unit = unit,
                unitQty = uQty
            )
            vm.addProduct(p)
            vm.toast("$cleanName DB-তে যোগ হয়েছে")
            p
        } else {
            val updated = existing.copy(
                name = cleanName,
                price = pVal,
                size = sizeText,
                brand = brand.trim().ifBlank { existing.brand },
                cat = cat,
                minPrice = pVal,
                stock = stk,
                emoji = emoji,
                aliases = (aliasList + cleanName).distinct(),
                unit = unit,
                unitQty = uQty
            )
            vm.updateProduct(updated)
            vm.toast("$cleanName আপডেট হয়েছে")
            updated
        }

        onSaved(savedProduct)
        onDismiss()
    }

    SkFormDialog(
        title = if (isNew) "নতুন পণ্য যোগ করুন" else "পণ্যের তথ্য বদলান",
        subtitle = "অফলাইন DB-তে সেভ থাকবে ও ভয়েস/সার্চে সাথে সাথে কাজ করবে",
        onDismiss = onDismiss,
        onSave = ::save
    ) {
        SkField(name, { name = it; error = null }, label = "পণ্যের নাম *", hint = "যেমন: বেগুন, আলু, চিনি", error = error, autoFocus = true)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkField(
                price, { price = it; error = null },
                label = "বিক্রয় দাম (৳) *", hint = "৫০",
                keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f)
            )
            SkField(
                unitQty, { unitQty = it },
                label = "একক পরিমাণ", hint = "১",
                keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f)
            )
        }

        Column {
            Text("একক (Unit)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Sk.ink700)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(UNIT_OPTIONS) { (uKey, uLabel) ->
                    SkChip(uLabel, unit == uKey) { unit = uKey }
                }
            }
        }

        Column {
            Text("ক্যাটাগরি", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Sk.ink700)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DemoData.categories.filter { it.id != "all" }) { c ->
                    SkChip("${c.icon} ${c.name}", cat == c.id) { cat = c.id }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkField(brand, { brand = it }, label = "ব্র্যান্ড / ধরন", hint = "যেমন: দেশি", modifier = Modifier.weight(1f))
            SkField(stock, { stock = it }, label = "স্টক", hint = "২০", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
        }

        Column {
            Text("আইকন", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Sk.ink700)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EMOJI_OPTIONS) { em ->
                    SkChip(em, emoji == em) { emoji = em }
                }
            }
        }

        SkField(
            aliasesText,
            { aliasesText = it },
            label = "ভয়েস / আঞ্চলিক নাম (কমা দিয়ে)",
            hint = "যেমন: চাইল, চাউল, miniket, চাল"
        )
    }
}