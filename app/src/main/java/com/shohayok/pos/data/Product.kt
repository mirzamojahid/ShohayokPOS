package com.shohayok.pos.data

import org.json.JSONArray
import org.json.JSONObject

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
    val aliases: List<String> = emptyList(),
    /** মূল বিক্রয় একক (যেমন: "kg", "g", "l", "ml", "pcs", "packet") */
    val unit: String = inferUnitFromSize(size),
    /** এক ইউনিটে কত পরিমাণ (যেমন ৫০০ গ্রাম হলে unit="g", unitQty=500.0 অথবা ১ কেজি হলে unit="kg", unitQty=1.0) */
    val unitQty: Double = inferQtyFromSize(size)
) {
    fun toJson() = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("price", price)
        put("size", size)
        put("brand", brand)
        put("cat", cat)
        put("minPrice", minPrice)
        put("stock", stock)
        put("emoji", emoji)
        put("tint", tint)
        put("unit", unit)
        put("unitQty", unitQty)
        val arr = JSONArray()
        aliases.forEach { arr.put(it) }
        put("aliases", arr)
    }
}

fun productFromJson(o: JSONObject): Product {
    val size = o.optString("size")
    val arr = o.optJSONArray("aliases")
    val aliases = if (arr == null) emptyList() else (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
    val price = o.optDouble("price", 0.0)
    return Product(
        id = o.getInt("id"),
        name = o.optString("name"),
        price = price,
        size = size,
        brand = o.optString("brand"),
        cat = o.optString("cat"),
        minPrice = o.optDouble("minPrice", price),
        stock = o.optInt("stock", 0),
        emoji = o.optString("emoji", "📦"),
        tint = o.optString("tint"),
        aliases = aliases,
        unit = o.optString("unit").ifBlank { inferUnitFromSize(size) },
        unitQty = o.optDouble("unitQty", inferQtyFromSize(size)).let { if (it <= 0.0) 1.0 else it }
    )
}

fun inferUnitFromSize(size: String): String {
    val s = size.lowercase()
    return when {
        s.contains("কেজি") || s.contains("kg") -> "kg"
        s.contains("গ্রাম") || s.contains("gm") || s.contains("g") -> "g"
        s.contains("লিটার") || s.contains("ltr") || s.contains("l") -> "l"
        s.contains("মিলি") || s.contains("ml") -> "ml"
        s.contains("প্যাকেট") || s.contains("packet") -> "packet"
        else -> "pcs"
    }
}

fun inferQtyFromSize(size: String): Double {
    val bnDigits = mapOf('০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4', '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9')
    val ascii = buildString { for (c in size) append(bnDigits[c] ?: c) }
    val m = Regex("(\\d+(?:\\.\\d+)?)").find(ascii)
    return m?.groupValues?.get(1)?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 1.0
}

data class Category(val id: String, val name: String, val icon: String)

object ProductRepository {
    private var liveProducts: List<Product> = DemoData.products
    val allProducts: List<Product> get() = liveProducts
    fun setProducts(list: List<Product>) {
        liveProducts = list
    }
    fun byId(id: Int): Product? = liveProducts.firstOrNull { it.id == id }
}
