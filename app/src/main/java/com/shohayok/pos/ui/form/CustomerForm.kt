package com.shohayok.pos.ui.form

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import com.shohayok.pos.data.Customer
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.viewmodel.AppViewModel
import androidx.compose.ui.unit.*
/** নতুন কাস্টমার / তথ্য বদলান: ছবি, নাম, মোবাইল, এলাকা, ঠিকানা, মেসেজিং অ্যাপ, আগের বাকি */
@Composable
fun CustomerFormDialog(
    vm: AppViewModel,
    existing: Customer?,
    onDismiss: () -> Unit,
    onSaved: (Int) -> Unit = {}
) {
    val isNew = existing == null
    fun clean(s: String?) = if (s == null || s == "—") "" else s

    var photo by remember { mutableStateOf(existing?.photo ?: "") }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(clean(existing?.phone)) }
    var village by remember { mutableStateOf(clean(existing?.village)) }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var whatsapp by remember { mutableStateOf(existing?.whatsapp ?: "") }
    var imo by remember { mutableStateOf(existing?.imo ?: "") }
    var messenger by remember { mutableStateOf(existing?.messenger ?: "") }
    var due by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun save() {
        val n = name.trim()
        if (n.isEmpty()) { error = "নাম লিখুন"; return }
        if (vm.customers.any { it.name == n && it.id != existing?.id }) {
            error = "এই নামে কাস্টমার আছে — একটু আলাদা নাম দিন"; return
        }
        val id: Int
        if (existing == null) {
            id = vm.nextCustomerId()
            val d = (due.trim().toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            vm.addCustomer(
                Customer(
                    id = id, name = n, phone = phone.trim(), due = d, village = village.trim(),
                    address = address.trim(), whatsapp = whatsapp.trim(), imo = imo.trim(),
                    messenger = messenger.trim(),
                    joined = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()),
                    photo = photo
                )
            )
            vm.toast("$n যোগ হয়েছে")
        } else {
            id = existing.id
            vm.updateCustomer(
                existing.copy(
                    name = n, phone = phone.trim(), village = village.trim(), address = address.trim(),
                    whatsapp = whatsapp.trim(), imo = imo.trim(), messenger = messenger.trim(), photo = photo
                )
            )
            vm.toast("তথ্য সেভ হয়েছে")
        }
        onSaved(id)
        onDismiss()
    }

    SkFormDialog(
        title = if (isNew) "নতুন কাস্টমার" else "কাস্টমারের তথ্য বদলান",
        subtitle = "শুধু নাম দরকার — বাকি সব ঐচ্ছিক",
        onDismiss = onDismiss,
        onSave = ::save
    ) {
        SkPhotoTile(
            photo = photo, name = name, title = "ছবি",
            subtitle = "ক্যামেরা বা গ্যালারি থেকে — চিনতে সুবিধা হয়",
            onPicked = { photo = it }, onRemove = { photo = "" }
        )
        SkField(name, { name = it; error = null }, label = "নাম *", error = error, autoFocus = true)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkField(phone, { phone = it }, label = "মোবাইল", hint = "০১৭XX-XXXXXX",
                keyboardType = KeyboardType.Phone, modifier = Modifier.weight(1f))
            SkField(village, { village = it }, label = "এলাকা / গ্রাম", hint = "যেমন: চরপাকেরদহ",
                modifier = Modifier.weight(1f))
        }
        SkField(address, { address = it }, label = "পূর্ণ ঠিকানা (ঐচ্ছিক)", hint = "বাড়ি, রাস্তা, চিহ্ন…", minLines = 2)
        SkMessagingBox(
            phone = phone,
            whatsapp = whatsapp, onWhatsapp = { whatsapp = it },
            imo = imo, onImo = { imo = it },
            messenger = messenger, onMessenger = { messenger = it }
        )
        if (isNew) {
            SkField(due, { due = it }, label = "আগের বাকি (৳)", hint = "০", keyboardType = KeyboardType.Number,
                trailing = { Text("খাতা থেকে", fontSize = 12.sp, color = Sk.ink500) })
        }
    }
}
