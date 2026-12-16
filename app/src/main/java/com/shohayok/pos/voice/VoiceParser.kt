package com.shohayok.pos.voice

import com.shohayok.pos.data.Customer
import com.shohayok.pos.data.MISC_ID
import com.shohayok.pos.data.Product
import com.shohayok.pos.util.bn
import com.shohayok.pos.util.bnQty
import com.shohayok.pos.util.toAsciiDigits
import kotlin.math.abs
import kotlin.math.roundToInt

data class VoiceHit(val product: Product, val qty: Double, val remove: Boolean)

/** সাধারণ পণ্য + পরিমাণ + ডিলিট পার্সার */
object VoiceParser {
    private val numberWords = mapOf(
        "এক" to 1, "ek" to 1, "one" to 1,
        "দুই" to 2, "দুইটা" to 2, "দুটো" to 2, "দুটি" to 2, "dui" to 2, "two" to 2,
        "তিন" to 3, "তিনটা" to 3, "tin" to 3, "three" to 3,
        "চার" to 4, "চারটা" to 4, "char" to 4, "four" to 4,
        "পাঁচ" to 5, "পাঁচটা" to 5, "panch" to 5, "five" to 5,
        "ছয়" to 6, "ছয়" to 6, "choy" to 6, "chhoy" to 6, "six" to 6,
        "সাত" to 7, "shaat" to 7, "saat" to 7, "seven" to 7,
        "আট" to 8, "aath" to 8, "eight" to 8,
        "নয়" to 9, "নয়" to 9, "noy" to 9, "nine" to 9,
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
            hits.add(VoiceHit(product, qty.coerceAtLeast(1).toDouble(), remove))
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

/**
 * Offline Meaning Engine
 * - DB-তে থাকা যেকোনো নতুন/পুরনো পণ্যের ওপর কাজ করে
 * - Unit + Qty conversion, কার্ট অ্যাকশন, কাস্টমার, রেট, বাকি, নতুন পণ্য suggestion
 * - বিশেষ কমান্ড (আনডু / হোল্ড / খালি / কার্ট আনো / কার্টের তথ্য) প্রতি ক্লজে আলাদা করে চেক হয়
 *   → কন্টিনিউয়াস মোডে "সয়াবিন তেল দুই কেজি, কার্ট হোল্ড করো" একসাথে বললেও দুটোই কাজ করবে
 */
class PosMeaningEngine(
    private val aliasProvider: () -> Map<String, String> = { emptyMap() }
) {
    private val numberWords = mapOf(
        "এক" to 1.0, "একটা" to 1.0, "একটি" to 1.0, "ek" to 1.0, "one" to 1.0,
        "দুই" to 2.0, "দুইটা" to 2.0, "দুটো" to 2.0, "দুটি" to 2.0, "dui" to 2.0, "two" to 2.0,
        "তিন" to 3.0, "তিনটা" to 3.0, "তিনটি" to 3.0, "tin" to 3.0, "three" to 3.0,
        "চার" to 4.0, "চারটা" to 4.0, "চারটি" to 4.0, "char" to 4.0, "four" to 4.0,
        "পাঁচ" to 5.0, "পাঁচটা" to 5.0, "panch" to 5.0, "five" to 5.0,
        "ছয়" to 6.0, "ছয়" to 6.0, "ছয়টা" to 6.0, "choy" to 6.0, "six" to 6.0,
        "সাত" to 7.0, "সাতটা" to 7.0, "shaat" to 7.0, "seven" to 7.0,
        "আট" to 8.0, "আটটা" to 8.0, "aath" to 8.0, "eight" to 8.0,
        "নয়" to 9.0, "নয়" to 9.0, "নয়টা" to 9.0, "noy" to 9.0, "nine" to 9.0,
        "দশ" to 10.0, "দশটা" to 10.0, "dosh" to 10.0, "ten" to 10.0,
        "আধা" to 0.5, "হাফ" to 0.5, "দেড়" to 1.5, "দেড়" to 1.5, "আড়াই" to 2.5, "আড়াই" to 2.5
    )

    private val unitMap = mapOf(
        "কেজি" to "kg", "কে.জি" to "kg", "কিলো" to "kg", "kg" to "kg",
        "গ্রাম" to "g", "gm" to "g", "g" to "g",
        "লিটার" to "l", "লি." to "l", "ltr" to "l", "l" to "l",
        "মিলি" to "ml", "ml" to "ml",
        "পিস" to "pcs", "টি" to "pcs", "টা" to "pcs", "খানা" to "pcs", "pcs" to "pcs",
        "প্যাকেট" to "packet", "packet" to "packet",
        "বস্তা" to "sack", "বক্স" to "box", "ডজন" to "dozen", "হালি" to "hali"
    )

    private val separators = setOf(",", "আর", "এবং", "ও", "and", "ar", "aar")
    private val deleteWords = setOf("ডিলিট", "রিমুভ", "মুছে", "মুছুন", "বাদ", "delete", "remove", "baad")
    private val searchWords = setOf("খোঁজো", "খুঁজুন", "খুঁজে", "খোঁজ", "দেখাও", "দেখান", "সার্চ", "search", "find")
    private val customerWords = setOf("কাস্টমার", "গ্রাহক", "সিলেক্ট", "select", "ধরো")
    private val creditWords = setOf("বাকি", "ধার", "নিছে", "নিল", "দিবো", "দেবা", "পাওনা")

    private val undoWords = listOf(
        "আনডু", "undo", "আগের অবস্থা", "পূর্বাবস্থা", "পূর্বাবস্থায়",
        "ফিরিয়ে আন", "ফিরিয়ে দাও", "ফিরিয়ে আন", "ফিরিয়ে দাও",
        "শেষ কাজ বাতিল", "শেষটা ফিরিয়ে", "back"
    )
    private val holdTriggers = listOf("হোল্ড কর", "কার্ট হোল্ড", "হিসাব হোল্ড", "hold cart", "hold current")
    private val clearTriggers = listOf("কার্ট খালি", "কার্ট মুছে", "কার্ট ক্লিয়ার", "clear cart", "সব বাদ দাও")
    private val restoreTriggers = listOf(
        "কার্ট আন", "কার্ট সক্রিয়", "কার্ট চালু",
        "activate cart", "switch cart", "কার্ট ফেরত"
    )

    private val cartSummaryTriggers = listOf(
        "কার্টের তথ্য", "কার্টে কী", "কার্টে কি", "কার্টের অবস্থা",
        "কার্ট বলো", "কার্ট সামারি", "কার্টের সার",
        "কার্টে কী কী", "কার্টে কি কি", "কার্ট এ কি",
        "কার্ট দেখাও", "কার্ট দেখান",
        "what in cart", "cart summary", "cart info"
    )

    private val customerQueryStop = setOf(
        "কার্ট", "আনো", "আন", "আনেন", "সক্রিয়", "করো", "করেন", "চালু",
        "activate", "cart", "switch", "ফেরত", "ফিরিয়ে", "দাও", "দেও",
        "দেখাও", "দেখান", "এর", "টা", "টি", "হোল্ড", "hold", "কর",
        "হিসাব", "মুছে", "ক্লিয়ার", "clear", "এবং", "আর", "and"
    )

    fun interpret(
        rawText: String,
        products: List<Product>,
        customers: List<Customer>,
        lastProduct: Product? = null
    ): List<ParsedPosAction> {
        val baseNorm = toAsciiDigits(rawText).lowercase()
            .replace(Regex("[,।;!?\n]+"), " , ")
            .replace(Regex("\\s+"), " ")
            .trim()

        val normalized = applyAliases(baseNorm, aliasProvider())
        val tokens = normalized.split(" ").filter { it.isNotBlank() }

        // ---- ক্লজে ভাগ করা (comma, আর, এবং, ও, and...) ----
        val clauses = mutableListOf<MutableList<String>>()
        var current = mutableListOf<String>()
        for (t in tokens) {
            if (t in separators) {
                if (current.isNotEmpty()) {
                    clauses.add(current)
                    current = mutableListOf()
                }
            } else {
                current.add(t)
            }
        }
        if (current.isNotEmpty()) clauses.add(current)

        val actions = mutableListOf<ParsedPosAction>()
        var activeProduct = lastProduct

        for (clause in clauses) {
            if (clause.isEmpty()) continue
            val clauseStr = clause.joinToString(" ")

            // ===== ০. বিশেষ কমান্ড: প্রতি ক্লজে আলাদা চেক =====
            if (isUndoCommand(clauseStr)) {
                actions.add(ParsedPosAction.UndoLastAction)
                continue
            }
            if (isCartSummaryCommand(clauseStr)) {
                actions.add(ParsedPosAction.SpeakCartSummary)
                continue
            }
            if (holdTriggers.any { clauseStr.contains(it) }) {
                actions.add(ParsedPosAction.HoldCurrentCart)
                continue
            }
            if (clearTriggers.any { clauseStr.contains(it) }) {
                actions.add(ParsedPosAction.ClearCart)
                continue
            }
            if (restoreTriggers.any { clauseStr.contains(it) }) {
                val q = extractCustomerQuery(clauseStr)
                actions.add(ParsedPosAction.RestoreHeldByCustomer(q))
                continue
            }

            // ===== সাধারণ ক্লজ প্রসেসিং =====
            val numberVal = extractNumber(clause)
            val unit = clause.firstNotNullOfOrNull { unitMap[it] }

            // 1. Customer selection
            val matchedCustomer = findCustomer(clause, customers)
            if (clause.any { it in customerWords } ||
                (matchedCustomer != null && numberVal == null && unit == null && findProduct(clause, products) == null)
            ) {
                if (matchedCustomer != null) {
                    actions.add(ParsedPosAction.SelectCustomer(matchedCustomer))
                    continue
                }
            }

            // 2. Credit / Due entry
            if (numberVal != null && clause.any { it in creditWords } && unit == null) {
                val dueTomorrow = clauseStr.contains("কালকে") || clauseStr.contains("আগামীকাল")
                val personQuery = clause.filterNot {
                    it.toDoubleOrNull() != null || it in creditWords ||
                            it in setOf("টাকা", "ওর", "ও", "কালকে", "আজকে", "দেবা", "চাইছে", "চাই")
                }.joinToString(" ").trim().ifBlank { null }
                val cust = personQuery?.let { findCustomer(it.split(" "), customers) }
                actions.add(ParsedPosAction.RecordCredit(cust, personQuery, numberVal, dueTomorrow))
                continue
            }

            // 3. Rate / Price update
            if (numberVal != null && clause.any { it in setOf("টাকা", "রেট", "দাম", "দর") }) {
                val prod = findProduct(clause, products)
                if (prod != null) activeProduct = prod
                val rawProd = extractProductPhrase(clause)
                actions.add(ParsedPosAction.SetProductRate(prod, rawProd, numberVal, unit))
                continue
            }

            // 4. Product search
            if (clause.any { it in searchWords }) {
                val query = clause.filterNot {
                    it in searchWords || it in setOf("পণ্য", "আইটেম", "করো", "করেন", "একটু")
                }.joinToString(" ").trim()
                val matches = searchProducts(query, products)
                actions.add(ParsedPosAction.SearchProducts(query, matches))
                if (matches.isNotEmpty()) activeProduct = matches.first()
                continue
            }

            // 5. Cart operations
            val prod = findProduct(clause, products)
                ?: if (clause.any { it in deleteWords || it in setOf("পরিমাণ", "qty", "কোয়ান্টিটি", "বাড়াও", "কমাও") }) activeProduct else null

            if (prod != null) {
                activeProduct = prod
                val isRemove = clause.any { tok -> deleteWords.any { tok == it || (it.length >= 4 && tok.contains(it)) } }
                if (isRemove) {
                    actions.add(ParsedPosAction.RemoveCartItem(prod))
                    continue
                }

                val isDelta = clause.any { it in setOf("বাড়াও", "বাড়িয়ে", "কমাও", "কমিয়ে", "আরো", "আরও") }
                val isSet = clause.any { it in setOf("পরিমাণ", "qty", "কোয়ান্টিটি") }
                val calc = resolveUnitAndQty(prod, numberVal ?: 1.0, unit)

                if (isDelta) {
                    val sign = if (clause.any { it in setOf("কমাও", "কমিয়ে") }) -1 else 1
                    actions.add(
                        ParsedPosAction.DeltaCartQty(
                            product = prod, deltaQty = sign * calc.cartQty,
                            unit = calc.spokenUnit, unitPrice = calc.calculatedPrice,
                            unitLabel = calc.displayLabel
                        )
                    )
                } else if (isSet) {
                    actions.add(
                        ParsedPosAction.SetCartQty(
                            product = prod, qty = calc.cartQty,
                            unit = calc.spokenUnit, unitPrice = calc.calculatedPrice,
                            unitLabel = calc.displayLabel
                        )
                    )
                } else {
                    actions.add(
                        ParsedPosAction.AddCartItem(
                            product = prod, qty = calc.cartQty,
                            unit = calc.spokenUnit, unitPrice = calc.calculatedPrice,
                            unitLabel = calc.displayLabel
                        )
                    )
                }
                continue
            }

            // 6. Unknown product suggestion
            val rawProdName = extractProductPhrase(clause)
            val hasOrderCue = numberVal != null || unit != null ||
                    clause.any { it in setOf("কার্ট", "কার্টে", "এড", "add", "দাও", "দেও", "লাগবে", "নিব", "নেব") }
            if (hasOrderCue && rawProdName.length >= 2) {
                actions.add(
                    ParsedPosAction.SuggestNewProduct(
                        rawProductName = rawProdName,
                        suggestedPrice = null,
                        suggestedUnit = unit ?: "kg"
                    )
                )
                continue
            }

            actions.add(ParsedPosAction.Unmatched(clauseStr))
        }

        return actions
    }

    private fun isUndoCommand(text: String): Boolean = undoWords.any { text.contains(it) }

    private fun isCartSummaryCommand(text: String): Boolean =
        cartSummaryTriggers.any { text.contains(it) }

    private fun extractCustomerQuery(text: String): String {
        val tokens = text.split(" ").filter { it.isNotBlank() }
        val out = mutableListOf<String>()
        for (t in tokens) {
            if (t in customerQueryStop) continue
            var cleaned = t
            for (suffix in listOf("য়ের", "ের")) {
                if (cleaned.endsWith(suffix) && cleaned.length > suffix.length + 1) {
                    cleaned = cleaned.dropLast(suffix.length); break
                }
            }
            if (cleaned.length >= 2) out.add(cleaned)
        }
        return out.joinToString(" ").trim()
    }

    fun resolveUnitAndQty(product: Product, spokenQty: Double, spokenUnit: String?): UnitQtyResult {
        val baseUnit = product.unit.lowercase().ifBlank { "pcs" }
        val baseQty = product.unitQty.takeIf { it > 0.0 } ?: 1.0
        val u = spokenUnit?.lowercase()

        if (u == null) {
            val count = if (spokenQty > 0.0) spokenQty else 1.0
            return UnitQtyResult(
                rawQty = spokenQty, spokenUnit = baseUnit,
                cartQty = count, calculatedPrice = product.price,
                displayLabel = product.size.ifBlank { "${bnQty(count)} ${unitToBn(baseUnit)}" }
            )
        }

        val ratio: Double? = when {
            baseUnit == "kg" && u == "kg" -> spokenQty / baseQty
            baseUnit == "kg" && u == "g" -> (spokenQty / 1000.0) / baseQty
            baseUnit == "g" && u == "g" -> spokenQty / baseQty
            baseUnit == "g" && u == "kg" -> (spokenQty * 1000.0) / baseQty
            baseUnit == "l" && u == "l" -> spokenQty / baseQty
            baseUnit == "l" && u == "ml" -> (spokenQty / 1000.0) / baseQty
            baseUnit == "ml" && u == "ml" -> spokenQty / baseQty
            baseUnit == "ml" && u == "l" -> (spokenQty * 1000.0) / baseQty
            baseUnit == u -> spokenQty / baseQty
            else -> null
        }

        val prettyQty = if (spokenQty % 1.0 == 0.0) bn(spokenQty.toInt()) else bn(spokenQty)
        val label = "$prettyQty ${unitToBn(u)}"

        if (ratio != null && ratio > 0.0) {
            val nearInt = ratio.roundToInt()
            if (nearInt >= 1 && abs(ratio - nearInt) < 0.01) {
                return UnitQtyResult(
                    rawQty = spokenQty, spokenUnit = u,
                    cartQty = nearInt.toDouble(), calculatedPrice = product.price,
                    displayLabel = product.size.ifBlank { unitToBn(baseUnit) }
                )
            }
            val scaledPrice = ((product.price * ratio * 100.0).roundToInt() / 100.0)
            return UnitQtyResult(
                rawQty = spokenQty, spokenUnit = u,
                cartQty = 1.0, calculatedPrice = scaledPrice.coerceAtLeast(1.0),
                displayLabel = label
            )
        }

        val fallbackCount = if (spokenQty > 0.0) spokenQty else 1.0
        return UnitQtyResult(
            rawQty = spokenQty, spokenUnit = u,
            cartQty = fallbackCount, calculatedPrice = product.price,
            displayLabel = label
        )
    }

    private fun unitToBn(u: String): String = when (u) {
        "kg" -> "কেজি"
        "g" -> "গ্রাম"
        "l" -> "লিটার"
        "ml" -> "মিলি"
        "packet" -> "প্যাকেট"
        "sack" -> "বস্তা"
        "box" -> "বক্স"
        "dozen" -> "ডজন"
        "hali" -> "হালি"
        else -> "পিস"
    }

    private fun extractProductPhrase(clause: List<String>): String {
        val stopWords = unitMap.keys + numberWords.keys + deleteWords + searchWords + customerWords + creditWords +
                setOf(
                    "টাকা", "রেট", "দাম", "দর", "করো", "করেন", "দাও", "দেও", "ভরো",
                    "কার্ট", "কার্টে", "এড", "add", "লাগবে", "লাগবো", "নেব", "নিব",
                    "পরিমাণ", "qty", "কোয়ান্টিটি", "বাড়াও", "কমাও", "আরো", "আরও", "একটু", "প্লিজ"
                )
        return clause.filterNot { tok ->
            tok in stopWords || tok.toDoubleOrNull() != null
        }.joinToString(" ").trim()
    }

    private fun applyAliases(text: String, aliases: Map<String, String>): String {
        if (aliases.isEmpty()) return text
        var out = text
        for ((k, v) in aliases.entries.sortedByDescending { it.key.length }) {
            out = out.replace(
                Regex("(?<![\\p{L}\\p{N}_])${Regex.escape(k.lowercase())}(?![\\p{L}\\p{N}_])"),
                v.lowercase()
            )
        }
        return out.replace(Regex("\\s+"), " ").trim()
    }

    private fun extractNumber(clause: List<String>): Double? {
        for (tok in clause) {
            tok.toDoubleOrNull()?.let { return it }
            numberWords[tok]?.let { return it }
        }
        return null
    }

    private fun findProduct(clause: List<String>, products: List<Product>): Product? {
        val joined = clause.joinToString(" ")
        var best: Product? = null
        var bestScore = 0
        for (p in products) {
            if (p.id == MISC_ID) continue
            val keys = (p.aliases + p.name).map { it.lowercase() }
            for (k in keys) {
                val score = when {
                    k.contains(' ') -> if (joined.contains(k)) k.length * 2 else 0
                    clause.any { it == k } -> k.length + 2
                    k.length >= 4 && clause.any { it.contains(k) } -> k.length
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

    private fun searchProducts(query: String, products: List<Product>): List<Product> {
        if (query.isBlank()) return products.filter { it.id != MISC_ID }
        val qTokens = query.split(" ").filter { it.isNotBlank() }
        return products.filter { p ->
            if (p.id == MISC_ID) return@filter false
            val hay = (listOf(p.name, p.brand, p.cat, p.size) + p.aliases).joinToString(" ").lowercase()
            qTokens.any { tok -> hay.contains(tok) }
        }
    }

    private fun findCustomer(clause: List<String>, customers: List<Customer>): Customer? {
        val joined = clause.joinToString(" ")
        return customers.firstOrNull { c ->
            val nameParts = c.name.lowercase().split(" ")
            joined.contains(c.name.lowercase()) ||
                    nameParts.any { part -> part.length >= 2 && clause.contains(part) }
        }
    }
}