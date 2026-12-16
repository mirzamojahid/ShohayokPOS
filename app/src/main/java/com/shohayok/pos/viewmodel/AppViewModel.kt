package com.shohayok.pos.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.shohayok.pos.data.*
import com.shohayok.pos.util.bn
import com.shohayok.pos.util.bnQty
import com.shohayok.pos.util.taka
import com.shohayok.pos.util.toAsciiDigits
import com.shohayok.pos.voice.ParsedPosAction
import com.shohayok.pos.voice.PosMeaningEngine
import com.shohayok.pos.voice.RegionalAliasStore
import com.shohayok.pos.voice.TtsSpeaker
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlin.math.roundToInt

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val store = Store(app)
    private val tts = TtsSpeaker(app)
    private val aliasesStore = RegionalAliasStore(app)
    private val meaningEngine = PosMeaningEngine { aliasesStore.asAliasMap() }

    var ttsEnabled by mutableStateOf(true)

    // ---------- Floating bar Y persist ----------
    var floatingBarY by mutableStateOf(store.getFloat("sk_float_y_px", -1f)); private set

    fun saveFloatingBarY(yPx: Float) {
        floatingBarY = yPx
        store.putFloat("sk_float_y_px", yPx)
    }

    // ---------- Undo ----------
    private data class UndoSnapshot(
        val cart: List<CartItem>,
        val discount: Double,
        val heldCarts: List<HeldCart>,
        val customers: List<Customer>,
        val products: List<Product>,
        val orders: List<OrderRecord>,
        val payments: List<PaymentRecord>,
        val suppliers: List<Supplier>,
        val label: String,
        val expiresAt: Long? = null
    )

    private val undoStack = ArrayDeque<UndoSnapshot>()
    private var snapshotDepth = 0
    private val maxUndo = 20
    private val removeUndoWindowMs = 10_000L

    var canUndo by mutableStateOf(false); private set
    var undoLabel by mutableStateOf(""); private set
    var undoExpiresAt by mutableStateOf<Long?>(null); private set

    private var lastVoiceProduct: Product? = null

    // ---------- স্টেট ----------
    var products by mutableStateOf(
        (store.load("sk_products", ::productFromJson) ?: DemoData.products).also {
            ProductRepository.setProducts(it)
        }
    ); private set

    var cart by mutableStateOf(
        store.load("sk_cart", ::cartItemFromJson) ?: emptyList()
    ); private set

    var customers by mutableStateOf(
        store.load("sk_customers", ::customerFromJson) ?: DemoData.customers
    ); private set

    var suppliers by mutableStateOf(
        store.load("sk_suppliers", ::supplierFromJson) ?: DemoData.suppliers
    ); private set

    var heldCarts by mutableStateOf(
        store.load("sk_held", ::heldFromJson) ?: DemoData.defaultHeld
    ); private set

    var orders by mutableStateOf(
        store.load("sk_orders", ::orderFromJson) ?: emptyList()
    ); private set

    var payments by mutableStateOf(
        store.load("sk_payments", ::paymentFromJson) ?: emptyList()
    ); private set

    var customerName by mutableStateOf(
        store.getString("sk_customer", "করিম ভাই")
    ); private set

    var customerId by mutableStateOf<Int?>(
        store.getInt("sk_customer_id", 1).takeIf { it > 0 }
    ); private set

    var discount by mutableStateOf(0.0); private set
    var paymentMethod by mutableStateOf("cash"); private set

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    // ---------- মেসেজ / TTS ----------
    fun toast(msg: String) { _messages.tryEmit(msg) }

    fun speak(msg: String) {
        if (ttsEnabled && msg.isNotBlank()) tts.speak(msg)
    }

    fun announce(msg: String) {
        toast(msg)
        speak(msg)
    }

    override fun onCleared() {
        tts.shutdown()
        super.onCleared()
    }

    // ---------- Undo internals ----------
    private fun pushSnapshot(label: String, ttlMs: Long? = null) {
        val now = System.currentTimeMillis()
        undoStack.addLast(
            UndoSnapshot(
                cart = cart,
                discount = discount,
                heldCarts = heldCarts,
                customers = customers,
                products = products,
                orders = orders,
                payments = payments,
                suppliers = suppliers,
                label = label,
                expiresAt = ttlMs?.let { now + it }
            )
        )
        while (undoStack.size > maxUndo) undoStack.removeFirst()
        refreshUndoState()
    }

    private fun refreshUndoState() {
        val top = undoStack.lastOrNull()
        val expired = top?.expiresAt?.let { System.currentTimeMillis() >= it } ?: false
        canUndo = top != null && !expired
        undoLabel = top?.label ?: ""
        undoExpiresAt = if (top != null && !expired) top.expiresAt else null
    }

    fun expireUndoIfNeeded() { refreshUndoState() }

    private inline fun <T> withSnapshot(label: String, ttlMs: Long? = null, block: () -> T): T {
        if (snapshotDepth == 0) pushSnapshot(label, ttlMs)
        snapshotDepth++
        try {
            return block()
        } finally {
            snapshotDepth--
            if (snapshotDepth == 0) refreshUndoState()
        }
    }

    fun undoLastAction(): Boolean {
        val snap = undoStack.lastOrNull()
        if (snap == null) {
            announce("ফিরিয়ে আনার মতো কিছু নেই")
            return false
        }
        val exp = snap.expiresAt
        if (exp != null && System.currentTimeMillis() >= exp) {
            undoStack.removeLast()
            refreshUndoState()
            announce("আনডুর সময় শেষ — আবার যোগ করুন")
            return false
        }
        undoStack.removeLast()
        cart = snap.cart
        store.save("sk_cart", snap.cart) { it.toJson() }
        discount = snap.discount.coerceIn(0.0, cart.sumOf { it.price * it.qty })
        heldCarts = snap.heldCarts
        store.save("sk_held", snap.heldCarts) { it.toJson() }
        customers = snap.customers
        store.save("sk_customers", snap.customers) { it.toJson() }
        products = snap.products
        ProductRepository.setProducts(snap.products)
        store.save("sk_products", snap.products) { it.toJson() }
        orders = snap.orders
        store.save("sk_orders", snap.orders) { it.toJson() }
        payments = snap.payments
        store.save("sk_payments", snap.payments) { it.toJson() }
        suppliers = snap.suppliers
        store.save("sk_suppliers", snap.suppliers) { it.toJson() }
        snapshotDepth = 0
        refreshUndoState()
        announce("ফিরিয়ে আনা হয়েছে: ${snap.label}")
        return true
    }

    // ---------- পণ্য ----------
    private fun saveProducts(list: List<Product>) {
        products = list
        ProductRepository.setProducts(list)
        store.save("sk_products", list) { it.toJson() }
    }

    fun nextProductId(): Int = (products.maxOfOrNull { it.id } ?: 12) + 1

    fun addProduct(p: Product) {
        withSnapshot("পণ্য যোগ: ${p.name}") { saveProducts(listOf(p) + products) }
    }

    fun updateProduct(p: Product) {
        withSnapshot("পণ্য আপডেট: ${p.name}") {
            saveProducts(products.map { if (it.id == p.id) p else it })
        }
    }

    fun updateProductRate(productId: Int, newPrice: Double, newUnit: String? = null) {
        withSnapshot("রেট আপডেট") {
            val existing = product(productId) ?: return@withSnapshot
            val updatedUnit = newUnit ?: existing.unit
            val updatedSize = if (newUnit != null) {
                val uBn = when (newUnit) {
                    "kg" -> "কেজি"
                    "g" -> "গ্রাম"
                    "l" -> "লিটার"
                    "ml" -> "মিলি"
                    "packet" -> "প্যাকেট"
                    else -> "পিস"
                }
                "১ $uBn"
            } else existing.size
            updateProduct(
                existing.copy(
                    price = newPrice,
                    minPrice = newPrice,
                    unit = updatedUnit,
                    unitQty = if (newUnit != null) 1.0 else existing.unitQty,
                    size = updatedSize
                )
            )
        }
    }

    // ---------- হিসাব ----------
    val subtotal: Double get() = cart.sumOf { it.price * it.qty }
    val total: Double get() = (subtotal - discount).coerceAtLeast(0.0)
    val cartCount: Int get() = cart.sumOf { it.qty }.roundToInt()

    fun product(id: Int): Product? =
        products.firstOrNull { it.id == id } ?: ProductRepository.byId(id)

    fun customer(id: Int): Customer? = customers.firstOrNull { it.id == id }
    fun supplier(id: Int): Supplier? = suppliers.firstOrNull { it.id == id }

    private fun updateCart(list: List<CartItem>) {
        cart = list
        store.save("sk_cart", list) { it.toJson() }
        discount = discount.coerceIn(0.0, subtotal)
    }

    // ---------- কার্ট ----------
    fun addToCart(productId: Int, qty: Double = 1.0, price: Double? = null, unitLabel: String = "") {
        val p = product(productId) ?: return
        withSnapshot("যোগ: ${p.name}") {
            val list = cart.toMutableList()
            val effectivePrice = price ?: p.price
            val idx = if (productId == MISC_ID) -1 else list.indexOfFirst {
                it.productId == productId &&
                        (unitLabel.isBlank() || it.unitLabel == unitLabel) &&
                        kotlin.math.abs(it.price - effectivePrice) < 0.01
            }
            if (idx >= 0) {
                val old = list[idx]
                list[idx] = old.copy(
                    qty = old.qty + qty,
                    price = effectivePrice,
                    unitLabel = unitLabel.ifBlank { old.unitLabel }
                )
            } else {
                list.add(CartItem(productId, qty, effectivePrice, unitLabel))
            }
            updateCart(list)
        }
    }

    fun setProductCartQty(productId: Int, qty: Double, price: Double? = null, unitLabel: String = "") {
        val p = product(productId) ?: return
        if (qty <= 0.0) {
            removeProductFromCart(productId)
            return
        }
        withSnapshot("পরিমাণ: ${p.name}") {
            val list = cart.toMutableList()
            val idx = list.indexOfFirst { it.productId == productId }
            val effectivePrice = price ?: p.price
            if (idx >= 0) {
                val old = list[idx]
                list[idx] = old.copy(
                    qty = qty,
                    price = effectivePrice,
                    unitLabel = unitLabel.ifBlank { old.unitLabel }
                )
            } else {
                list.add(CartItem(productId, qty, effectivePrice, unitLabel))
            }
            updateCart(list)
        }
    }

    fun setQtyAt(index: Int, qty: Double) {
        if (index !in cart.indices) return
        withSnapshot("পরিমাণ পরিবর্তন") {
            val list = cart.toMutableList()
            if (qty <= 0.0) list.removeAt(index)
            else list[index] = list[index].copy(qty = qty)
            updateCart(list)
        }
    }

    fun removeAt(index: Int) = setQtyAt(index, 0.0)

    /** বাদ দেওয়া → ১০ সেকেন্ডের উইন্ডোতেই কেবল আনডু সম্ভব */
    fun removeProductFromCart(productId: Int): Boolean {
        if (cart.none { it.productId == productId }) return false
        val name = product(productId)?.name ?: "আইটেম"
        withSnapshot("বাদ: $name", ttlMs = removeUndoWindowMs) {
            updateCart(cart.filter { it.productId != productId })
        }
        return true
    }

    fun clearCart() {
        if (cart.isEmpty() && discount == 0.0) return
        withSnapshot("কার্ট খালি") {
            discount = 0.0
            updateCart(emptyList())
        }
        announce("কার্ট খালি করা হয়েছে")
    }

    // ---------- কাস্টমার ----------
    fun setCustomer(name: String, id: Int?) {
        withSnapshot("কাস্টমার: $name") {
            customerName = name
            customerId = id
            store.putString("sk_customer", name)
            store.putInt("sk_customer_id", id ?: -1)
        }
    }

    fun addDueToCustomer(customerId: Int, amount: Double) {
        if (amount <= 0.0) return
        withSnapshot("বাকি যোগ") {
            saveCustomers(customers.map { if (it.id == customerId) it.copy(due = it.due + amount) else it })
        }
    }

    fun applyDiscount(amount: Double) {
        withSnapshot("ডিসকাউন্ট") { discount = amount.coerceIn(0.0, subtotal) }
    }

    fun choosePaymentMethod(method: String) { paymentMethod = method }

    // ---------- হোল্ড ----------
    private fun saveHeld(list: List<HeldCart>) {
        heldCarts = list
        store.save("sk_held", list) { it.toJson() }
    }

    private fun holdCurrentCartInternal(note: String): Boolean {
        if (cart.isEmpty()) return false
        val id = (heldCarts.maxOfOrNull { it.id } ?: 0) + 1
        saveHeld(listOf(HeldCart(id, customerName, note, total, cart, customerId)) + heldCarts)
        discount = 0.0
        cart = emptyList()
        store.save("sk_cart", cart) { it.toJson() }
        return true
    }

    fun holdCurrentCart(note: String = "হোল্ড") {
        if (cart.isEmpty()) return
        val heldName = customerName
        withSnapshot("হোল্ড: $heldName") { holdCurrentCartInternal(note) }
        announce("${heldName}-এর কার্ট হোল্ড হয়েছে")
    }

    fun restoreHeldMerge(id: Int) {
        val h = heldCarts.firstOrNull { it.id == id } ?: return
        withSnapshot("যুক্ত: ${h.name}") {
            saveHeld(heldCarts.filter { it.id != id })
            h.items.forEach { item ->
                addToCart(item.productId, item.qty, item.price, item.unitLabel)
            }
        }
        announce("${h.name}-এর আইটেম বর্তমান কার্টে যোগ হয়েছে")
    }

    fun restoreHeldSwitch(id: Int) {
        val h = heldCarts.firstOrNull { it.id == id } ?: return
        withSnapshot("সুইচ: ${h.name}") {
            if (cart.isNotEmpty()) holdCurrentCartInternal("অটো-হোল্ড")
            saveHeld(heldCarts.filter { it.id != id })
            h.items.forEach { item ->
                addToCart(item.productId, item.qty, item.price, item.unitLabel)
            }
            val c = h.customerId?.let { customer(it) }
            setCustomer(c?.name ?: h.name, c?.id)
        }
        announce("এখন সক্রিয় কার্ট — ${customerName}, মোট ${taka(total)}")
    }

    fun restoreHeldByCustomer(query: String): Boolean {
        val qNorm = toAsciiDigits(query).lowercase().trim()
        if (qNorm.isEmpty()) {
            announce("কাস্টমারের নাম বা ফোন নম্বর বলুন")
            return false
        }
        val qDigits = qNorm.filter { it.isDigit() }
        val found = heldCarts.firstOrNull { h ->
            val c = h.customerId?.let { customer(it) }
            val nameMatch = c?.name?.lowercase()?.contains(qNorm) == true ||
                    (h.name.isNotBlank() && h.name.lowercase().contains(qNorm))
            val phoneMatch = qDigits.length >= 4 &&
                    c?.phone?.filter { it.isDigit() }?.contains(qDigits) == true
            nameMatch || phoneMatch
        }
        if (found == null) {
            announce("\"$query\" — কোনো হোল্ড কার্ট পাওয়া যায়নি")
            return false
        }
        restoreHeldSwitch(found.id)
        return true
    }

    fun restoreHeld(id: Int) = restoreHeldSwitch(id)

    fun deleteHeld(id: Int) {
        val h = heldCarts.firstOrNull { it.id == id } ?: return
        withSnapshot("মুছুন: ${h.name}") {
            saveHeld(heldCarts.filter { it.id != id })
        }
        announce("${h.name}-এর হোল্ড হিসাব মুছে ফেলা হয়েছে")
    }

    // ---------- বিক্রি ----------
    fun completeSale(paid: Double) {
        if (cart.isEmpty()) return
        withSnapshot("বিক্রি") {
            val saleTotal = total
            val actualPaid = paid.coerceIn(0.0, saleTotal)
            val dueAmount = (saleTotal - actualPaid).coerceAtLeast(0.0)

            val order = OrderRecord(
                id = (1005 + orders.size).toString(),
                customerId = customerId,
                customerName = customerName,
                items = cart,
                total = saleTotal,
                paid = actualPaid,
                due = dueAmount,
                method = paymentMethod,
                date = System.currentTimeMillis()
            )
            orders = listOf(order) + orders
            store.save("sk_orders", orders) { it.toJson() }

            val cid = customerId
            if (cid != null && dueAmount > 0) addDueToCustomer(cid, dueAmount)

            discount = 0.0
            updateCart(emptyList())
        }
    }

    // ---------- বাকি আদায় ----------
    fun collectDue(customerId: Int, amount: Double) {
        val c = customer(customerId) ?: return
        val pay = amount.coerceIn(0.0, c.due)
        if (pay <= 0) return
        withSnapshot("আদায়: ${c.name}") {
            saveCustomers(customers.map { if (it.id == customerId) it.copy(due = it.due - pay) else it })
            payments = listOf(
                PaymentRecord(System.currentTimeMillis(), customerId, pay, System.currentTimeMillis())
            ) + payments
            store.save("sk_payments", payments) { it.toJson() }
        }
        announce("${c.name} থেকে ${taka(pay)} জমা হয়েছে")
    }

    // ---------- কাস্টমার সেভ ----------
    private fun saveCustomers(list: List<Customer>) {
        customers = list
        store.save("sk_customers", list) { it.toJson() }
    }

    fun nextCustomerId(): Int = (customers.maxOfOrNull { it.id } ?: 0) + 1

    fun addCustomer(c: Customer) {
        withSnapshot("কাস্টমার যোগ: ${c.name}") { saveCustomers(customers + c) }
    }

    fun updateCustomer(c: Customer) {
        val old = customer(c.id) ?: return
        withSnapshot("কাস্টমার আপডেট: ${c.name}") {
            saveCustomers(customers.map { if (it.id == c.id) c else it })
            if (customerId == c.id && customerName == old.name) setCustomer(c.name, c.id)
        }
    }

    // ---------- পাইকার ----------
    private fun saveSuppliers(list: List<Supplier>) {
        suppliers = list
        store.save("sk_suppliers", list) { it.toJson() }
    }

    fun addSupplier(build: (Int) -> Supplier): Int {
        val id = (suppliers.maxOfOrNull { it.id } ?: 0) + 1
        withSnapshot("সাপ্লায়ার যোগ") { saveSuppliers(listOf(build(id)) + suppliers) }
        return id
    }

    fun updateSupplier(s: Supplier) {
        withSnapshot("সাপ্লায়ার আপডেট: ${s.name}") {
            saveSuppliers(suppliers.map { if (it.id == s.id) s else it })
        }
    }

    fun deleteSupplier(id: Int) {
        withSnapshot("সাপ্লায়ার মুছুন") {
            saveSuppliers(suppliers.filter { it.id != id })
        }
    }

    // ---------- ভয়েস ----------
    fun handleVoiceText(raw: String) {
        if (raw.isBlank()) return
        val actions = meaningEngine.interpret(raw, products, customers, lastVoiceProduct)
        actions.forEach { a ->
            when (a) {
                is ParsedPosAction.AddCartItem -> lastVoiceProduct = a.product
                is ParsedPosAction.SetCartQty -> lastVoiceProduct = a.product
                is ParsedPosAction.DeltaCartQty -> lastVoiceProduct = a.product
                is ParsedPosAction.SetProductRate -> a.product?.let { lastVoiceProduct = it }
                else -> {}
            }
        }
        applyVoiceActions(actions)
    }

    private fun ParsedPosAction.isMutating(): Boolean = when (this) {
        is ParsedPosAction.Unmatched,
        is ParsedPosAction.SearchProducts,
        is ParsedPosAction.SuggestNewProduct,
        ParsedPosAction.SpeakCartSummary -> false
        else -> true
    }

    fun applyVoiceActions(actions: List<ParsedPosAction>): List<String> {
        if (actions.isEmpty()) return emptyList()
        if (actions.size == 1 && actions[0] is ParsedPosAction.UndoLastAction) {
            undoLastAction()
            return emptyList()
        }
        val messages = mutableListOf<String>()
        val mutating = actions.any { it.isMutating() }
        val runner: () -> Unit = {
            actions.forEach { action ->
                executeAction(action)?.let { if (it.isNotBlank()) messages.add(it) }
            }
        }
        if (mutating) withSnapshot("ভয়েস কমান্ড") { runner() } else runner()
        if (messages.isNotEmpty()) announce(messages.joinToString("। "))
        return messages
    }

    private fun executeAction(a: ParsedPosAction): String? = when (a) {
        is ParsedPosAction.SelectCustomer -> {
            setCustomer(a.customer.name, a.customer.id)
            "কাস্টমার ${a.customer.name} নির্বাচিত"
        }
        is ParsedPosAction.SearchProducts -> {
            if (a.matches.isEmpty()) "কোনো পণ্য পাওয়া যায়নি: ${a.query}"
            else "পাওয়া গেছে: ${a.matches.take(3).joinToString(", ") { it.name }}"
        }
        is ParsedPosAction.AddCartItem -> {
            addToCart(a.product.id, a.qty, a.unitPrice, a.unitLabel)
            "${a.product.name} ${bnQty(a.qty)} যোগ হয়েছে"
        }
        is ParsedPosAction.SetCartQty -> {
            setProductCartQty(a.product.id, a.qty, a.unitPrice, a.unitLabel)
            "${a.product.name}-এর পরিমাণ ${bnQty(a.qty)} সেট"
        }
        is ParsedPosAction.DeltaCartQty -> {
            val delta = a.deltaQty
            if (delta >= 0.0) {
                addToCart(a.product.id, delta, a.unitPrice, a.unitLabel)
                "${a.product.name} ${bnQty(delta)} বাড়ানো হয়েছে"
            } else {
                val cur = cart.filter { it.productId == a.product.id }.sumOf { it.qty }
                val target = (cur + delta).coerceAtLeast(0.0)
                setProductCartQty(a.product.id, target, a.unitPrice, a.unitLabel)
                "${a.product.name} ${bnQty(-delta)} কমানো হয়েছে, এখন ${bnQty(target)}"
            }
        }
        is ParsedPosAction.RemoveCartItem -> {
            if (removeProductFromCart(a.product.id)) {
                "${a.product.name} বাদ দেওয়া হয়েছে — ১০ সেকেন্ডের মধ্যে আনডু করুন"
            } else "${a.product.name} কার্টে নেই"
        }
        is ParsedPosAction.SetProductRate -> {
            val p = a.product
            if (p != null) {
                updateProductRate(p.id, a.rate, a.unit)
                "${p.name}-এর দাম ${bn(a.rate)} টাকা সেট"
            } else "পণ্য চেনা যায়নি: ${a.rawProduct}"
        }
        is ParsedPosAction.SuggestNewProduct ->
            "নতুন পণ্য: ${a.rawProductName} — যোগ করতে চাইলে ফর্ম খুলুন"
        is ParsedPosAction.RecordCredit -> {
            val cust = a.customer
            if (cust != null) {
                addDueToCustomer(cust.id, a.amount)
                "${cust.name}-এর বাকি ${taka(a.amount)} যোগ হয়েছে"
            } else "কাস্টমার পাওয়া যায়নি: ${a.rawPerson ?: "?"}"
        }
        is ParsedPosAction.Unmatched -> "বোঝা যায়নি: ${a.rawClause}"
        ParsedPosAction.UndoLastAction -> { undoLastAction(); null }
        ParsedPosAction.HoldCurrentCart -> {
            if (cart.isEmpty()) "কার্ট খালি, হোল্ড করার কিছু নেই"
            else { holdCurrentCart(); null }
        }
        ParsedPosAction.ClearCart -> {
            if (cart.isEmpty()) "কার্ট আগেই খালি"
            else { clearCart(); null }
        }
        is ParsedPosAction.RestoreHeldByCustomer -> {
            restoreHeldByCustomer(a.query)
            null
        }
        ParsedPosAction.SpeakCartSummary -> { speakCartSummary(); null }
    }

    // ---------- TTS helpers ----------
    fun speakCartSummary() {
        if (cart.isEmpty()) {
            announce("কার্ট খালি")
            return
        }
        val sb = StringBuilder()
        sb.append("কার্টে ${bn(cart.size)} ধরনের পণ্য আছে। ")
        cart.forEach { item ->
            val p = product(item.productId)
            val name = p?.name ?: "আইটেম"
            val unitPart = if (item.unitLabel.isNotBlank()) " (${item.unitLabel})" else ""
            val lineTotal = item.qty * item.price
            sb.append("$name$unitPart, ${bnQty(item.qty)}, ${taka(lineTotal)}। ")
        }
        sb.append("মোট ${taka(total)}। কাস্টমার ${customerName}।")
        announce(sb.toString())
    }

    fun speakCartItem(item: CartItem) {
        val p = product(item.productId)
        val name = p?.name ?: "আইটেম"
        val unitPart = if (item.unitLabel.isNotBlank()) ", ${item.unitLabel}" else ""
        val lineTotal = item.qty * item.price
        announce("$name$unitPart, ${bnQty(item.qty)}, ${taka(lineTotal)}")
    }
}