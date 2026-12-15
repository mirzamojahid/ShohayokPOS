package com.shohayok.pos.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.shohayok.pos.data.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val store = Store(app)

    var products by mutableStateOf(
        (store.load("sk_products", ::productFromJson) ?: DemoData.products).also {
            ProductRepository.setProducts(it)
        }
    )
        private set

    var cart by mutableStateOf(
        store.load("sk_cart", ::cartItemFromJson) ?: emptyList()
    )
        private set

    var customers by mutableStateOf(
        store.load("sk_customers", ::customerFromJson) ?: DemoData.customers
    )
        private set

    var suppliers by mutableStateOf(
        store.load("sk_suppliers", ::supplierFromJson) ?: DemoData.suppliers
    )
        private set

    var heldCarts by mutableStateOf(
        store.load("sk_held", ::heldFromJson) ?: DemoData.defaultHeld
    )
        private set

    var orders by mutableStateOf(
        store.load("sk_orders", ::orderFromJson) ?: emptyList()
    )
        private set

    var payments by mutableStateOf(
        store.load("sk_payments", ::paymentFromJson) ?: emptyList()
    )
        private set

    var customerName by mutableStateOf(
        store.getString("sk_customer", "করিম ভাই")
    )
        private set

    var customerId by mutableStateOf<Int?>(
        store.getInt("sk_customer_id", 1).takeIf { it > 0 }
    )
        private set

    var discount by mutableStateOf(0.0)
        private set

    var paymentMethod by mutableStateOf("cash")
        private set

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun toast(msg: String) {
        _messages.tryEmit(msg)
    }

    // ---------- পণ্য (Offline DB) ----------

    private fun saveProducts(list: List<Product>) {
        products = list
        ProductRepository.setProducts(list)
        store.save("sk_products", list) { it.toJson() }
    }

    fun nextProductId(): Int =
        (products.maxOfOrNull { it.id } ?: 12) + 1

    fun addProduct(p: Product) {
        saveProducts(listOf(p) + products)
    }

    fun updateProduct(p: Product) {
        saveProducts(
            products.map { if (it.id == p.id) p else it }
        )
    }

    fun updateProductRate(productId: Int, newPrice: Double, newUnit: String? = null) {
        val existing = product(productId) ?: return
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

    // ---------- হিসাব ----------

    val subtotal: Double
        get() = cart.sumOf { it.price * it.qty }

    val total: Double
        get() = (subtotal - discount).coerceAtLeast(0.0)

    val cartCount: Int
        get() = cart.sumOf { it.qty }

    fun product(id: Int): Product? =
        products.firstOrNull { it.id == id } ?: ProductRepository.byId(id)

    fun customer(id: Int): Customer? =
        customers.firstOrNull { it.id == id }

    fun supplier(id: Int): Supplier? =
        suppliers.firstOrNull { it.id == id }

    private fun updateCart(list: List<CartItem>) {
        cart = list
        store.save("sk_cart", list) { it.toJson() }
        discount = discount.coerceIn(0.0, subtotal)
    }

    // ---------- কার্ট ----------

    fun addToCart(
        productId: Int,
        qty: Int = 1,
        price: Double? = null,
        unitLabel: String = ""
    ) {
        val p = product(productId) ?: return
        val list = cart.toMutableList()
        val effectivePrice = price ?: p.price

        val idx = if (productId == MISC_ID) {
            -1
        } else {
            list.indexOfFirst {
                it.productId == productId &&
                    (unitLabel.isBlank() || it.unitLabel == unitLabel) &&
                    kotlin.math.abs(it.price - effectivePrice) < 0.01
            }
        }

        if (idx >= 0) {
            val old = list[idx]
            list[idx] = old.copy(
                qty = old.qty + qty,
                price = effectivePrice,
                unitLabel = unitLabel.ifBlank { old.unitLabel }
            )
        } else {
            list.add(
                CartItem(productId, qty, effectivePrice, unitLabel)
            )
        }

        updateCart(list)
    }

    fun setProductCartQty(
        productId: Int,
        qty: Int,
        price: Double? = null,
        unitLabel: String = ""
    ) {
        val p = product(productId) ?: return
        if (qty <= 0) {
            removeProductFromCart(productId)
            return
        }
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

    fun setQtyAt(index: Int, qty: Int) {
        if (index !in cart.indices) return
        val list = cart.toMutableList()
        if (qty <= 0) {
            list.removeAt(index)
        } else {
            list[index] = list[index].copy(qty = qty)
        }
        updateCart(list)
    }

    fun removeAt(index: Int) {
        setQtyAt(index, 0)
    }

    fun removeProductFromCart(productId: Int): Boolean {
        if (cart.none { it.productId == productId }) return false
        updateCart(cart.filter { it.productId != productId })
        return true
    }

    fun clearCart() {
        discount = 0.0
        updateCart(emptyList())
    }

    // ---------- কাস্টমার নির্বাচন ----------

    fun setCustomer(name: String, id: Int?) {
        customerName = name
        customerId = id
        store.putString("sk_customer", name)
        store.putInt("sk_customer_id", id ?: -1)
    }

    fun addDueToCustomer(customerId: Int, amount: Double) {
        if (amount <= 0.0) return
        saveCustomers(
            customers.map {
                if (it.id == customerId) it.copy(due = it.due + amount) else it
            }
        )
    }

    // ---------- Discount ----------

    fun applyDiscount(amount: Double) {
        discount = amount.coerceIn(0.0, subtotal)
    }

    // ---------- Payment Method ----------

    fun choosePaymentMethod(method: String) {
        paymentMethod = method
    }

    // ---------- হোল্ড ----------

    private fun saveHeld(list: List<HeldCart>) {
        heldCarts = list
        store.save("sk_held", list) { it.toJson() }
    }

    fun holdCurrentCart(note: String = "হোল্ড") {
        if (cart.isEmpty()) return
        val id = (heldCarts.maxOfOrNull { it.id } ?: 0) + 1
        saveHeld(
            listOf(
                HeldCart(
                    id,
                    customerName,
                    note,
                    total,
                    cart,
                    customerId
                )
            ) + heldCarts
        )
        clearCart()
        toast("হিসাব হোল্ড করা হয়েছে")
    }

    fun restoreHeld(id: Int) {
        val h = heldCarts.firstOrNull { it.id == id } ?: return
        saveHeld(heldCarts.filter { it.id != id })
        if (h.items.isNotEmpty()) {
            updateCart(h.items)
            val c = h.customerId?.let { customer(it) }
            setCustomer(c?.name ?: h.name, c?.id)
            toast("${h.name}-এর হিসাব ফিরে এসেছে")
        } else {
            toast("ডেমো হোল্ড সরানো হয়েছে")
        }
    }

    // ---------- বিক্রি ----------

    fun completeSale(paid: Double) {
        if (cart.isEmpty()) return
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
        if (cid != null && dueAmount > 0) {
            addDueToCustomer(cid, dueAmount)
        }

        clearCart()
    }

    // ---------- বাকি আদায় ----------

    fun collectDue(customerId: Int, amount: Double) {
        val c = customer(customerId) ?: return
        val pay = amount.coerceIn(0.0, c.due)
        if (pay <= 0) return

        saveCustomers(
            customers.map {
                if (it.id == customerId) it.copy(due = it.due - pay) else it
            }
        )

        payments = listOf(
            PaymentRecord(
                System.currentTimeMillis(),
                customerId,
                pay,
                System.currentTimeMillis()
            )
        ) + payments

        store.save("sk_payments", payments) { it.toJson() }
        toast("${c.name} থেকে ${com.shohayok.pos.util.taka(pay)} জমা হয়েছে")
    }

    // ---------- কাস্টমার ----------

    private fun saveCustomers(list: List<Customer>) {
        customers = list
        store.save("sk_customers", list) { it.toJson() }
    }

    fun nextCustomerId(): Int =
        (customers.maxOfOrNull { it.id } ?: 0) + 1

    fun addCustomer(c: Customer) {
        saveCustomers(customers + c)
    }

    fun updateCustomer(c: Customer) {
        val old = customer(c.id) ?: return
        saveCustomers(customers.map { if (it.id == c.id) c else it })
        if (customerId == c.id && customerName == old.name) {
            setCustomer(c.name, c.id)
        }
    }

    // ---------- পাইকার ----------

    private fun saveSuppliers(list: List<Supplier>) {
        suppliers = list
        store.save("sk_suppliers", list) { it.toJson() }
    }

    fun addSupplier(build: (Int) -> Supplier): Int {
        val id = (suppliers.maxOfOrNull { it.id } ?: 0) + 1
        saveSuppliers(listOf(build(id)) + suppliers)
        return id
    }

    fun updateSupplier(s: Supplier) {
        saveSuppliers(suppliers.map { if (it.id == s.id) s else it })
    }

    fun deleteSupplier(id: Int) {
        saveSuppliers(suppliers.filter { it.id != id })
    }
}
