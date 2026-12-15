package com.shohayok.pos.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.util.bn
import com.shohayok.pos.util.taka
import com.shohayok.pos.viewmodel.AppViewModel
import kotlinx.coroutines.delay

@Composable
fun HeldCartsSection(vm: AppViewModel, modifier: Modifier = Modifier) {
    if (vm.heldCarts.isEmpty()) return
    SkCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("হোল্ড করা হিসাব", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Sk.ink900)
            vm.heldCarts.forEach { h ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(h.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Sk.ink800)
                        val count = h.items.sumOf { it.qty }
                        val note = if (h.note.isNotBlank()) " · ${h.note}" else ""
                        Text("${bn(count)} আইটেম$note", fontSize = 11.sp, color = Sk.ink500)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(taka(h.total), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Sk.brand700)
                        Row {
                            TextButton(
                                onClick = { vm.restoreHeldMerge(h.id) },
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) { Text("যুক্ত", fontSize = 11.sp) }
                            TextButton(
                                onClick = { vm.restoreHeldSwitch(h.id) },
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) { Text("সুইচ", fontSize = 11.sp) }
                            TextButton(
                                onClick = { vm.deleteHeld(h.id) },
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) { Text("মুছুন", fontSize = 11.sp, color = Sk.red) }
                        }
                    }
                }
                HorizontalDivider(color = Sk.ink100)
            }
        }
    }
}

/**
 * Undo বার।
 * - সাধারণ অ্যাকশন: যতক্ষণ ইচ্ছা "ফিরিয়ে আনুন"
 * - Remove অ্যাকশন: ১০ সেকেন্ডের কাউন্টডাউন, শেষ হলে বার নিজে থেকে মুছে যায়
 */
@Composable
fun UndoBar(vm: AppViewModel, modifier: Modifier = Modifier) {
    if (!vm.canUndo) return
    val exp = vm.undoExpiresAt
    var remainingMs by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(exp) {
        if (exp == null) {
            remainingMs = null
            return@LaunchedEffect
        }
        while (true) {
            val left = exp - System.currentTimeMillis()
            if (left <= 0L) {
                remainingMs = 0L
                vm.expireUndoIfNeeded()
                break
            }
            remainingMs = left
            delay(200L)
        }
    }

    SkCard(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("শেষ কাজ: ${vm.undoLabel}", fontSize = 12.sp, color = Sk.ink600)
                val rem = remainingMs
                if (rem != null && rem > 0L) {
                    val sec = ((rem + 999L) / 1000L).toInt().coerceAtLeast(1)
                    Text(
                        "আনডু সময় বাকি: ${bn(sec)} সেকেন্ড",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Sk.red
                    )
                }
            }
            TextButton(onClick = { vm.undoLastAction() }) {
                Text("ফিরিয়ে আনুন", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Sk.brand700)
            }
        }
    }
}