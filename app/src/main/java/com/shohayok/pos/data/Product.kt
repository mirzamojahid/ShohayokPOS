package com.shohayok.pos.data
data class Product(val id: Int, val name: String, val price: Double)
object ProductRepository {
    val allProducts: List<Product> = listOf(
        Product(1, "চাল", 60.0), Product(2, "ডাল", 120.0), Product(3, "তেল", 180.0),
        Product(4, "চিনি", 90.0), Product(5, "লবণ", 40.0), Product(6, "আটা", 55.0)
    )
}
