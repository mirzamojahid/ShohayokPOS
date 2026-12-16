package com.shohayok.pos.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shohayok.pos.data.Customer
import com.shohayok.pos.ui.components.FloatingQuickActions
import com.shohayok.pos.ui.components.SkCard
import com.shohayok.pos.ui.form.CustomerFormDialog
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.util.bn
import com.shohayok.pos.viewmodel.AppViewModel
import kotlinx.coroutines.launch

private sealed interface Overlay {
    object Voice : Overlay
    object Scan : Overlay
    class CustomerDetail(val id: Int) : Overlay
}

private class TabItem(val label: String, val short: String, val emoji: String)

private val TABS = listOf(
    TabItem("বিক্রি", "বিক্রি", "🧾"),
    TabItem("পণ্য তালিকা", "পণ্য", "🧺"),
    TabItem("কার্ট / হিসাব", "কার্ট", "🛒"),
    TabItem("কাস্টমার", "কাস্টমার", "👥"),
    TabItem("সাপ্লাই / স্টক", "সাপ্লাই", "🚚")
)

@Composable
fun AppRoot(vm: AppViewModel = viewModel()) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    var showNewCustomer by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        vm.messages.collect { msg ->
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(msg, duration = SnackbarDuration.Short)
            }
        }
    }

    BackHandler(enabled = overlay != null || tab != 0) {
        if (overlay != null) overlay = null else tab = 0
    }

    fun sellTo(c: Customer) {
        vm.setCustomer(c.name, c.id)
        overlay = null
        tab = 0
        vm.toast("${c.name}-এর জন্য বিক্রি শুরু")
    }

    Scaffold(
        containerColor = Sk.ink50,
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            val current = overlay
            if (current != null) {
                when (current) {
                    is Overlay.Voice -> VoiceScreen(vm) { overlay = null }
                    is Overlay.Scan -> ScanScreen(vm) { overlay = null }
                    is Overlay.CustomerDetail -> CustomerDetailScreen(vm, current.id, { overlay = null }, ::sellTo)
                }
            } else {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val wide = maxWidth >= 600.dp
                    val full = maxWidth >= 900.dp
                    val content: @Composable () -> Unit = {
                        when (tab) {
                            0 -> PosScreen(
                                vm,
                                { overlay = Overlay.Voice },
                                { overlay = Overlay.Scan },
                                { tab = 2 },
                                { showNewCustomer = true }
                            )
                            1 -> CatalogScreen(vm, { overlay = Overlay.Voice }, { overlay = Overlay.Scan })
                            2 -> CartScreen(vm) // আপনার বর্তমান সিগনেচার
                            3 -> CustomersScreen(vm, { overlay = Overlay.CustomerDetail(it) }, ::sellTo)
                            else -> SupplyScreen(vm)
                        }
                    }
                    if (wide) {
                        Row(Modifier.fillMaxSize()) {
                            SideNav(
                                tab = tab,
                                onTab = { tab = it },
                                full = full,
                                cartCount = vm.cartCount,
                                onVoice = { overlay = Overlay.Voice },
                                onScan = { overlay = Overlay.Scan }
                            )
                            Box(Modifier.weight(1f).fillMaxHeight()) { content() }
                        }
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
                            NavigationBar(containerColor = Color.White, windowInsets = WindowInsets(0)) {
                                TABS.forEachIndexed { i, t ->
                                    NavigationBarItem(
                                        selected = tab == i,
                                        onClick = { tab = i },
                                        icon = {
                                            if (i == 2 && vm.cartCount > 0) {
                                                BadgedBox(badge = { Badge { Text(bn(vm.cartCount)) } }) {
                                                    Text(t.emoji, fontSize = 20.sp)
                                                }
                                            } else Text(t.emoji, fontSize = 20.sp)
                                        },
                                        label = { Text(t.short, fontSize = 11.sp) },
                                        colors = NavigationBarItemDefaults.colors(
                                            indicatorColor = Sk.brand100,
                                            selectedTextColor = Sk.brand700
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ================== ফ্লোটিং কুইক অ্যাকশন ==================
            // শুধু Home (0), Product (1), Cart (2) — এবং কোনো overlay না থাকলে
            if (overlay == null && tab <= 2) {
                FloatingQuickActions(
                    vm = vm,
                    onOpenScan = { overlay = Overlay.Scan }
                )
            }
        }
    }

    if (showNewCustomer) {
        CustomerFormDialog(vm, null, onDismiss = { showNewCustomer = false })
    }
}

@Composable
private fun SideNav(
    tab: Int,
    onTab: (Int) -> Unit,
    full: Boolean,
    cartCount: Int,
    onVoice: () -> Unit,
    onScan: () -> Unit
) {
    Surface(color = Color.White, modifier = Modifier.width(if (full) 220.dp else 88.dp).fillMaxHeight()) {
        Row {
            Column(Modifier.weight(1f).fillMaxHeight().padding(10.dp)) {
                Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Sk.brand600),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("🏪", fontSize = 20.sp)
                    }
                    if (full) {
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("মাদারগঞ্জ", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            Text("সহজ খাতা", fontSize = 11.sp, color = Sk.ink500)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                TABS.forEachIndexed { i, t ->
                    val on = tab == i
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (on) Sk.brand50 else Color.Transparent)
                            .clickable { onTab(i) }
                            .padding(horizontal = 10.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = if (full) Arrangement.Start else Arrangement.Center
                    ) {
                        Text(t.emoji, fontSize = 18.sp)
                        if (full) {
                            Spacer(Modifier.width(10.dp))
                            Text(
                                t.label,
                                fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                                color = if (on) Sk.brand700 else Sk.ink700,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            if (i == 2 && cartCount > 0) {
                                Text(
                                    bn(cartCount),
                                    fontSize = 11.sp,
                                    color = Color.White,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Sk.due500)
                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (full) {
                    Text(
                        "দ্রুত যোগ",
                        fontSize = 11.sp,
                        color = Sk.ink400,
                        modifier = Modifier.padding(start = 10.dp, bottom = 4.dp)
                    )
                }
                QuickNav("🎤", "ভয়েস দিয়ে বলুন", full, onVoice)
                QuickNav("📷", "ছবি তুলে খুঁজুন", full, onScan)
                Spacer(Modifier.weight(1f))
                if (full) {
                    SkCard(Modifier.fillMaxWidth(), color = Sk.ink50, borderColor = Sk.ink50) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(34.dp).clip(RoundedCornerShape(20.dp)).background(Sk.brand100),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("ম", fontWeight = FontWeight.ExtraBold, color = Sk.brand700)
                            }
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("মোস্তফা স্টোর", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("অফলাইনে সেভ হচ্ছে", fontSize = 10.sp, color = Sk.ink500)
                            }
                        }
                    }
                }
            }
            VerticalDivider(color = Sk.ink100)
        }
    }
}

@Composable
private fun QuickNav(emoji: String, label: String, full: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (full) Arrangement.Start else Arrangement.Center
    ) {
        Text(emoji, fontSize = 18.sp)
        if (full) {
            Spacer(Modifier.width(10.dp))
            Text(label, fontSize = 13.sp, color = Sk.ink700)
        }
    }
}