package com.shohayok.pos.data

const val MISC_ID = 11

data class Product(
    val id: Int,
    val name: String,
    val price: Double,
    val size: String = "",
    val brand: String = "",
    val cat: String = "",
    val minPrice: Double = price,
    val stock: Int = 0,
    val emoji: String = "📦",
    val tint: String = "",
    /** ভয়েস / সার্চে চেনার জন্য বাংলা-ইংরেজি নাম ও ভুল উচ্চারণ */
    val aliases: List<String> = emptyList()
)

data class Category(val id: String, val name: String, val icon: String)

object ProductRepository {
    val allProducts: List<Product> get() = DemoData.products
    fun byId(id: Int): Product? = DemoData.products.firstOrNull { it.id == id }
}
