package com.shohayok.pos.scan

import android.graphics.Bitmap
import com.shohayok.pos.data.DemoData
import com.shohayok.pos.data.MISC_ID
import com.shohayok.pos.data.Product

data class ScanMatch(val product: Product, val percent: Int)

/**
 * ছবি দেখে পণ্য চেনার ইন্টারফেস।
 * assets-এর মডেল (Cactus / TFLite) লাগাতে চাইলে শুধু একটা নতুন implementation লিখে
 * ScanScreen-এ `ProductRecognizer.current` বদলে দিলেই হবে।
 */
interface ProductRecognizer {
    suspend fun recognize(bitmap: Bitmap): List<ScanMatch>

    companion object {
        var current: ProductRecognizer = DemoRecognizer()
    }
}

/** মডেল লাগানোর আগ পর্যন্ত ডেমো সাজেশন (ছবির উপর নির্ভর করে না) */
class DemoRecognizer : ProductRecognizer {
    override suspend fun recognize(bitmap: Bitmap): List<ScanMatch> {
        val pool = DemoData.products.filter { it.id != MISC_ID }
        val pick = listOf(1 to 92, 2 to 71, 10 to 54)
        return pick.mapNotNull { (id, pct) -> pool.firstOrNull { it.id == id }?.let { ScanMatch(it, pct) } }
    }
}
