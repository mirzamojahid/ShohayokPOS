package com.shohayok.pos.voice

import com.shohayok.pos.data.Customer
import com.shohayok.pos.data.Product

sealed interface OfflineSttEvent {
    data object Ready : OfflineSttEvent
    data class Partial(val text: String) : OfflineSttEvent
    data class FinalSegment(val text: String) : OfflineSttEvent
    data class Error(val message: String, val isFatal: Boolean = true) : OfflineSttEvent
}

interface OfflineSttEngine {
    fun streamRecognize(): kotlinx.coroutines.flow.Flow<OfflineSttEvent>
    fun release()
}

data class UnitQtyResult(
    val rawQty: Double,
    val spokenUnit: String?,
    val cartQty: Int,
    val calculatedPrice: Double,
    val displayLabel: String
)

sealed class ParsedPosAction {
    data class SelectCustomer(val customer: Customer) : ParsedPosAction()
    data class SearchProducts(val query: String, val matches: List<Product>) : ParsedPosAction()
    data class AddCartItem(
        val product: Product,
        val qty: Int,
        val unit: String?,
        val unitPrice: Double,
        val unitLabel: String
    ) : ParsedPosAction()
    data class SetCartQty(
        val product: Product,
        val qty: Int,
        val unit: String?,
        val unitPrice: Double,
        val unitLabel: String
    ) : ParsedPosAction()
    data class DeltaCartQty(
        val product: Product,
        val deltaQty: Int,
        val unit: String?,
        val unitPrice: Double,
        val unitLabel: String
    ) : ParsedPosAction()
    data class RemoveCartItem(val product: Product) : ParsedPosAction()
    data class SetProductRate(
        val product: Product?,
        val rawProduct: String,
        val rate: Double,
        val unit: String?
    ) : ParsedPosAction()
    data class SuggestNewProduct(
        val rawProductName: String,
        val suggestedPrice: Double?,
        val suggestedUnit: String?
    ) : ParsedPosAction()
    data class RecordCredit(
        val customer: Customer?,
        val rawPerson: String?,
        val amount: Double,
        val dueTomorrow: Boolean
    ) : ParsedPosAction()
    data class Unmatched(val rawClause: String) : ParsedPosAction()
}
