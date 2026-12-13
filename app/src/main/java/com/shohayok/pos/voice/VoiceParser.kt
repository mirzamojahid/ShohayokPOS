package com.shohayok.pos.voice

import com.shohayok.pos.data.MISC_ID
import com.shohayok.pos.data.Product
import com.shohayok.pos.util.toAsciiDigits

data class VoiceHit(val product: Product, val qty: Int, val remove: Boolean)

/** বলা কথা থেকে পণ্য + পরিমাণ বের করে। একসাথে অনেক পণ্য বললেও (আর / এবং / কমা) আলাদা করে ধরে। */
object VoiceParser {
    private val numberWords = mapOf(
        "এক" to 1, "ek" to 1, "one" to 1,
        "দুই" to 2, "দুইটা" to 2, "দুটো" to 2, "দুটি" to 2, "dui" to 2, "two" to 2,
        "তিন" to 3, "তিনটা" to 3, "tin" to 3, "three" to 3,
        "চার" to 4, "চারটা" to 4, "char" to 4, "four" to 4,
        "পাঁচ" to 5, "পাঁচটা" to 5, "panch" to 5, "five" to 5,
        "ছয়" to 6, "choy" to 6, "chhoy" to 6, "six" to 6,
        "সাত" to 7, "shaat" to 7, "saat" to 7, "seven" to 7,
        "আট" to 8, "aath" to 8, "eight" to 8,
        "নয়" to 9, "noy" to 9, "nine" to 9,
        "দশ" to 10, "dosh" to 10, "ten" to 10
    )
    private val separators = setOf(",", "আর", "এবং", "ও", "and", "ar", "aar")
    private val deleteWords = listOf("ডিলিট", "রিমুভ", "মুছে", "মুছুন", "বাদ", "delete", "remove", "baad")

    fun parse(text: String, products: List<Product>): List<VoiceHit> {
        val cleaned = toAsciiDigits(text).lowercase().replace(Regex("[,।;]"), " , ")
        val tokens = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        val clauses = mutableListOf<MutableList<String>>(mutableListOf())
        for (t in tokens) {
            if (t in separators) {
                if (clauses.last().isNotEmpty()) clauses.add(mutableListOf())
            } else {
                clauses.last().add(t)
            }
        }
        val hits = mutableListOf<VoiceHit>()
        for (clause in clauses) {
            if (clause.isEmpty()) continue
            val product = bestProduct(clause, products) ?: continue
            val qty = clause.firstNotNullOfOrNull { quantityOf(it) } ?: 1
            val remove = clause.any { tok -> deleteWords.any { tok.contains(it) } }
            hits.add(VoiceHit(product, qty.coerceAtLeast(1), remove))
        }
        return hits
    }

    private fun quantityOf(token: String): Int? =
        token.toIntOrNull() ?: numberWords[token]

    private fun bestProduct(clause: List<String>, products: List<Product>): Product? {
        val joined = clause.joinToString(" ")
        var best: Product? = null
        var bestScore = 0
        for (p in products) {
            if (p.id == MISC_ID) continue
            val keys = (p.aliases + p.name).map { it.lowercase() }
            for (k in keys) {
                val score = when {
                    k.contains(' ') -> if (joined.contains(k)) k.length else 0
                    clause.any { it == k } -> k.length + 1
                    k.length >= 3 && clause.any { it.contains(k) } -> k.length
                    else -> 0
                }
                if (score > bestScore) {
                    bestScore = score
                    best = p
                }
            }
        }
        return best
    }
}
