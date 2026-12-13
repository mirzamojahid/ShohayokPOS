package com.shohayok.pos.ui.form

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shohayok.pos.data.Supplier
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.viewmodel.AppViewModel

/** নতুন পাইকার / তথ্য বদলান। বড় স্ক্রিনে ২ কলাম। সেভ হলে id, মুছলে -1 পাঠায়। */
@Composable
fun SupplierFormDialog(
    vm: AppViewModel,
    existing: Supplier?,
    onDismiss: () -> Unit,
    onDone: (Int) -> Unit = {}
) {
    val isNew = existing == null
    var photo by remember { mutableStateOf(existing?.photo ?: "") }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var area by remember { mutableStateOf(existing?.area ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var items by remember { mutableStateOf(existing?.items ?: "") }
    var day by remember { mutableStateOf(existing?.day ?: "") }
    var owed by remember { mutableStateOf(if (existing == null || existing.owed == 0.0) "" else existing.owed.toLong().toString()) }
    var whatsapp by remember { mutableStateOf(existing?.whatsapp ?: "") }
    var imo by remember { mutableStateOf(existing?.imo ?: "") }
    var messenger by remember { mutableStateOf(existing?.messenger ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun save() {
        val n = name.trim()
        if (n.isEmpty()) { error = "নাম লিখুন"; return }
        if (vm.suppliers.any { it.name == n && it.id != existing?.id }) {
            error = "এই নামে পাইকার আছে — একটু আলাদা নাম দিন"; return
        }
        val o = (owed.trim().toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
        val id: Int
        if (existing == null) {
            id = vm.addSupplier { newId ->
                Supplier(newId, n, phone.trim(), area.trim(), address.trim(), items.trim(), day.trim(),
                    whatsapp.trim(), imo.trim(), messenger.trim(), o, photo)
            }
            vm.toast("$n যোগ হয়েছে")
        } else {
            id = existing.id
            vm.updateSupplier(existing.copy(name = n, phone = phone.trim(), area = area.trim(), address = address.trim(),
                items = items.trim(), day = day.trim(), whatsapp = whatsapp.trim(), imo = imo.trim(),
                messenger = messenger.trim(), owed = o, photo = photo))
            vm.toast("তথ্য সেভ হয়েছে")
        }
        onDone(id)
        onDismiss()
    }

    SkFormDialog(
        title = if (isNew) "নতুন পাইকার" else "পাইকারের তথ্য বদলান",
        subtitle = "শুধু নাম দরকার — বাকি সব ঐচ্ছিক",
        onDismiss = onDismiss,
        onSave = ::save,
        maxWidth = 780.dp,
        footerLeading = if (existing == null) null else {
            {
                TextButton(
                    onClick = {
                        if (!confirmDelete) confirmDelete = true
                        else {
                            vm.deleteSupplier(existing.id)
                            vm.toast("পাইকার মুছে গেছে")
                            onDone(-1)
                            onDismiss()
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Sk.red)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (confirmDelete) "নিশ্চিত? আবার চাপুন" else "মুছুন")
                }
            }
        }
    ) {
        BoxWithConstraints {
            val wide = maxWidth >= 600.dp
            val left: @Composable ColumnScope.() -> Unit = {
                SkPhotoTile(photo, name, "ছবি / দোকানের লোগো", "চিনতে সুবিধা হয়", { photo = it }, { photo = "" })
                Spacer(Modifier.height(14.dp))
                SkField(name, { name = it; error = null }, label = "পাইকারের নাম *", hint = "যেমন: জামালপুর ট্রেডার্স",
                    error = error, autoFocus = true)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkField(phone, { phone = it }, label = "মোবাইল", hint = "০১৭XX-XXXXXX",
                        keyboardType = KeyboardType.Phone, modifier = Modifier.weight(1f))
                    SkField(area, { area = it }, label = "এলাকা", hint = "যেমন: জামালপুর সদর", modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                SkField(address, { address = it }, label = "পূর্ণ ঠিকানা (ঐচ্ছিক)", hint = "দোকান, বাজার, চিহ্ন…", minLines = 2)
            }
            val right: @Composable ColumnScope.() -> Unit = {
                SkField(items, { items = it }, label = "কী কী সরবরাহ করে", hint = "যেমন: চাল, ডাল, চিনি")
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkField(day, { day = it }, label = "কবে মাল আসে", hint = "যেমন: রবি ও বুধ", modifier = Modifier.weight(1f))
                    SkField(owed, { owed = it }, label = "আমার দেনা (৳)", hint = "০",
                        keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                SkMessagingBox(
                    phone = phone,
                    whatsapp = whatsapp, onWhatsapp = { whatsapp = it },
                    imo = imo, onImo = { imo = it },
                    messenger = messenger, onMessenger = { messenger = it },
                    messengerHint = "যেমন: jamalpur.traders"
                )
            }
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f), content = left)
                    Column(Modifier.weight(1f), content = right)
                }
            } else {
                Column {
                    left()
                    Spacer(Modifier.height(14.dp))
                    right()
                }
            }
        }
    }
}
