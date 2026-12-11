package com.shohayok.pos.viewmodel

import androidx.lifecycle.ViewModel
import com.shohayok.pos.data.Product
import com.shohayok.pos.data.ProductRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CartLine(val product: Product, val quantity: Int) {
    val lineTotal: Double get() = product.price * quantity
}

data class PosUiState(
    val cartItems: List<CartLine> = emptyList(),
    val totalAmount: Double = 0.0,
    val lastMessage: String = ""
)

class PosViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(PosUiState())
    val uiState: StateFlow<PosUiState> = _uiState.asStateFlow()

    private val products = ProductRepository.allProducts

    // 👇 প্রোডাক্টের অ্যালিয়াস (বাংলা, ইংরেজি, ভুল উচ্চারণ)
    private val productAliases = mapOf(
        "চাল" to listOf("chal", "chaal", "rich", "rice"),
        "ডাল" to listOf("dal", "daal", "dail", "lentil"),
        "তেল" to listOf("tel", "oil", "tail"),
        "চিনি" to listOf("chini", "sugar", "cheeni"),
        "লবণ" to listOf("lobon", "salt", "nun"),
        "আটা" to listOf("ata", "flour", "maida")
    )

    // 👇 সংখ্যা টোকেনাইজার (বাংলা শব্দ থেকে ইংরেজি সংখ্যা)
    private val numberTokens = mapOf(
        "ek" to 1, "one" to 1, "এক" to 1,
        "dui" to 2, "two" to 2, "দুই" to 2, "দুইটা" to 2, "দুটো" to 2,
        "tin" to 3, "three" to 3, "তিন" to 3,
        "char" to 4, "four" to 4, "চার" to 4,
        "panch" to 5, "five" to 5, "পাঁচ" to 5,
        "choy" to 6, "six" to 6, "ছয়" to 6,
        "shaat" to 7, "seven" to 7, "সাত" to 7,
        "aath" to 8, "eight" to 8, "আট" to 8,
        "noy" to 9, "nine" to 9, "নয়" to 9,
        "dosh" to 10, "ten" to 10, "দশ" to 10
    )

    // 👇 ইউনিট টোকেন (এগুলো বাদ দিয়ে শুধু পরিমাণ নেওয়া হবে)
    private val unitTokens = listOf(
        "kg", "kilo", "k.g", "কেজি", "liter", "litre", "ltr", "লিটার",
        "bosta", "বস্তা", "pcs", "পিস", "package", "প্যাকেট", "box", "বক্স", "ta", "ti", "টা", "টি"
    )

    fun processVoiceCommand(recognizedText: String) {
        var normalized = banglaToEnglishDigits(recognizedText).lowercase()

        // ১. সংখ্যা টোকেন রিপ্লেস করা (যেমন: "dui" -> "2")
        for ((word, num) in numberTokens) {
            normalized = normalized.replace(word, num.toString())
        }

        // ২. ইউনিট টোকেন রিমুভ করা (যাতে প্রোডাক্ট খোঁজার সময় ঝামেলা না হয়)
        for (unit in unitTokens) {
            normalized = normalized.replace(unit, "")
        }

        // ৩. প্রোডাক্ট খোঁজা (সরাসরি নাম অথবা অ্যালিয়াস দিয়ে)
        var matchedProduct: Product? = null
        for (product in products) {
            if (normalized.contains(product.name)) {
                matchedProduct = product
                break
            }
            val aliases = productAliases[product.name] ?: emptyList()
            if (aliases.any { normalized.contains(it) }) {
                matchedProduct = product
                break
            }
        }

        if (matchedProduct == null) {
            _uiState.update { it.copy(lastMessage = "প্রোডাক্ট পাওয়া যায়নি: \"$recognizedText\"") }
            return
        }

        // ৪. কমান্ড অ্যাকশন ডিটেক্ট করা (যোগ / বিয়োগ / ডিলিট)
        val deleteKeywords = listOf("ডিলিট", "রিমুভ", "মুছে", "বাদ", "delete", "remove", "baad")
        val isDeleteAction = deleteKeywords.any { normalized.contains(it) }

        // ৫. পরিমাণ (Quantity) বের করা
        val qty = Regex("\\d+").find(normalized)?.value?.toIntOrNull() ?: 1

        if (isDeleteAction) {
            removeFromCart(matchedProduct, 9999)
        } else {
            addToCart(matchedProduct, qty)
        }
    }

    fun addToCart(product: Product, quantity: Int = 1) {
        _uiState.update { state ->
            val existing = state.cartItems.find { it.product.id == product.id }
            val newItems = if (existing != null) {
                state.cartItems.map {
                    if (it.product.id == product.id) it.copy(quantity = it.quantity + quantity) else it
                }
            } else {
                state.cartItems + CartLine(product, quantity)
            }
            state.copy(
                cartItems = newItems,
                totalAmount = newItems.sumOf { it.lineTotal },
                lastMessage = "${product.name} x$quantity যোগ হয়েছে"
            )
        }
    }

    fun removeFromCart(product: Product, quantityToRemove: Int) {
        _uiState.update { state ->
            val existing = state.cartItems.find { it.product.id == product.id }
            if (existing == null) {
                return@update state.copy(lastMessage = "${product.name} কার্টে নেই!")
            }

            val newQty = existing.quantity - quantityToRemove
            val newItems = if (newQty <= 0) {
                state.cartItems.filter { it.product.id != product.id }
            } else {
                state.cartItems.map {
                    if (it.product.id == product.id) it.copy(quantity = newQty) else it
                }
            }

            state.copy(
                cartItems = newItems,
                totalAmount = newItems.sumOf { it.lineTotal },
                lastMessage = "${product.name} কার্ট থেকে বাদ দেওয়া হয়েছে"
            )
        }
    }

    fun clearCart() {
        _uiState.value = PosUiState(lastMessage = "কার্ট খালি করা হয়েছে")
    }

    private fun banglaToEnglishDigits(text: String): String =
        text.map { c ->
            when (c) {
                '০' -> '0'; '১' -> '1'; '২' -> '2'; '৩' -> '3'; '৪' -> '4'
                '৫' -> '5'; '৬' -> '6'; '৭' -> '7'; '৮' -> '8'; '৯' -> '9'
                else -> c
            }
        }.joinToString("")
}