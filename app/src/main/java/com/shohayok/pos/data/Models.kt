package com.shohayok.pos.data

import org.json.JSONArray
import org.json.JSONObject

data class Customer(
    val id: Int,
    val name: String,
    val phone: String = "",
    val due: Double = 0.0,
    val village: String = "",
    val address: String = "",
    val whatsapp: String = "",
    val imo: String = "",
    val messenger: String = "",
    val joined: String = "",
    /** base64 JPEG; খালি হলে নামের প্রথম অক্ষর দেখায় */
    val photo: String = ""
) {
    fun toJson() = JSONObject().apply {
        put("id", id); put("name", name); put("phone", phone); put("due", due)
        put("village", village); put("address", address); put("whatsapp", whatsapp)
        put("imo", imo); put("messenger", messenger); put("joined", joined); put("photo", photo)
    }
}

fun customerFromJson(o: JSONObject) = Customer(
    id = o.getInt("id"), name = o.optString("name"), phone = o.optString("phone"),
    due = o.optDouble("due", 0.0), village = o.optString("village"), address = o.optString("address"),
    whatsapp = o.optString("whatsapp"), imo = o.optString("imo"), messenger = o.optString("messenger"),
    joined = o.optString("joined"), photo = o.optString("photo")
)

data class Supplier(
    val id: Int,
    val name: String,
    val phone: String = "",
    val area: String = "",
    val address: String = "",
    val items: String = "",
    val day: String = "",
    val whatsapp: String = "",
    val imo: String = "",
    val messenger: String = "",
    val owed: Double = 0.0,
    val photo: String = ""
) {
    fun toJson() = JSONObject().apply {
        put("id", id); put("name", name); put("phone", phone); put("area", area); put("address", address)
        put("items", items); put("day", day); put("whatsapp", whatsapp); put("imo", imo)
        put("messenger", messenger); put("owed", owed); put("photo", photo)
    }
}

fun supplierFromJson(o: JSONObject) = Supplier(
    id = o.getInt("id"), name = o.optString("name"), phone = o.optString("phone"), area = o.optString("area"),
    address = o.optString("address"), items = o.optString("items"), day = o.optString("day"),
    whatsapp = o.optString("whatsapp"), imo = o.optString("imo"), messenger = o.optString("messenger"),
    owed = o.optDouble("owed", 0.0), photo = o.optString("photo")
)

data class CartItem(
    val productId: Int,
    val qty: Int,
    val price: Double,
    val unitLabel: String = ""
) {
    fun toJson() = JSONObject().apply {
        put("id", productId)
        put("qty", qty)
        put("price", price)
        put("unitLabel", unitLabel)
    }
}

fun cartItemFromJson(o: JSONObject) = CartItem(
    o.getInt("id"),
    o.getInt("qty"),
    o.getDouble("price"),
    o.optString("unitLabel", "")
)

fun cartToJson(items: List<CartItem>): JSONArray = JSONArray().also { a -> items.forEach { a.put(it.toJson()) } }
fun cartFromJson(a: JSONArray?): List<CartItem> =
    if (a == null) emptyList() else (0 until a.length()).map { cartItemFromJson(a.getJSONObject(it)) }

data class HeldCart(
    val id: Int,
    val name: String,
    val note: String,
    val total: Double,
    val items: List<CartItem> = emptyList(),
    val customerId: Int? = null
) {
    fun toJson() = JSONObject().apply {
        put("id", id); put("name", name); put("note", note); put("total", total)
        put("items", cartToJson(items)); put("customerId", customerId ?: -1)
    }
}

fun heldFromJson(o: JSONObject) = HeldCart(
    id = o.getInt("id"), name = o.optString("name"), note = o.optString("note"),
    total = o.optDouble("total", 0.0), items = cartFromJson(o.optJSONArray("items")),
    customerId = o.optInt("customerId", -1).takeIf { it > 0 }
)

data class OrderRecord(
    val id: String,
    val customerId: Int?,
    val customerName: String,
    val items: List<CartItem>,
    val total: Double,
    val paid: Double,
    val due: Double,
    val method: String,
    val date: Long
) {
    fun toJson() = JSONObject().apply {
        put("id", id); put("customerId", customerId ?: -1); put("customerName", customerName)
        put("items", cartToJson(items)); put("total", total); put("paid", paid); put("due", due)
        put("method", method); put("date", date)
    }
}

fun orderFromJson(o: JSONObject) = OrderRecord(
    id = o.optString("id"), customerId = o.optInt("customerId", -1).takeIf { it > 0 },
    customerName = o.optString("customerName"), items = cartFromJson(o.optJSONArray("items")),
    total = o.optDouble("total", 0.0), paid = o.optDouble("paid", 0.0), due = o.optDouble("due", 0.0),
    method = o.optString("method", "cash"), date = o.optLong("date", 0L)
)

/** বাকি আদায়ের রেকর্ড */
data class PaymentRecord(val id: Long, val customerId: Int, val amount: Double, val date: Long) {
    fun toJson() = JSONObject().apply { put("id", id); put("customerId", customerId); put("amount", amount); put("date", date) }
}

fun paymentFromJson(o: JSONObject) = PaymentRecord(o.getLong("id"), o.getInt("customerId"), o.getDouble("amount"), o.getLong("date"))

/** পেমেন্ট মাধ্যমের নাম */
val PAYMENT_METHODS = listOf(
    Triple("cash", "ক্যাশ", "💵"),
    Triple("bkash", "বিকাশ", "📱"),
    Triple("nagad", "নগদ", "📲"),
    Triple("qr", "বাংলা QR", "🔳"),
    Triple("bank", "ব্যাংক", "🏦"),
    Triple("due", "বাকি", "📒")
)

fun methodName(key: String): String = PAYMENT_METHODS.firstOrNull { it.first == key }?.second ?: key
