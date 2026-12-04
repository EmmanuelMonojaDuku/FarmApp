package com.example.market

enum class ListingCategory(val label: String) {
    LIVESTOCK("Livestock"), POULTRY("Poultry"), CROPS("Crops & produce"), INPUTS("Farm inputs")
}

enum class ListingStatus(val label: String) { ACTIVE("Active"), PAUSED("Paused"), SOLD_OUT("Sold out") }

enum class ModerationStatus { OK, FLAGGED, REMOVED }

data class MarketListing(
    val id: String,
    val sellerId: String,
    val sellerName: String,
    val sellerFarmId: String = "",
    val category: ListingCategory,
    val title: String,
    val description: String = "",
    val priceMinor: Long,
    val currency: String,
    val unit: String,
    val quantity: Int,
    val district: String,
    val locationText: String = "",
    val status: ListingStatus = ListingStatus.ACTIVE,
    val moderationStatus: ModerationStatus = ModerationStatus.OK,
    val moderationNote: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val isBuyable get() = status == ListingStatus.ACTIVE && quantity > 0 && moderationStatus == ModerationStatus.OK
}

enum class EnquiryStatus { OPEN, REPLIED, CLOSED }

data class MarketEnquiry(
    val id: String,
    val listingId: String,
    val listingTitle: String,
    val sellerId: String,
    val buyerId: String,
    val buyerName: String,
    val buyerContact: String = "",
    val message: String,
    val reply: String = "",
    val status: EnquiryStatus = EnquiryStatus.OPEN,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

enum class OrderStatus(val label: String) {
    REQUESTED("Requested"), ACCEPTED("Accepted"), DECLINED("Declined"),
    IN_TRANSIT("In transit"), DELIVERED("Delivered"), CANCELLED("Cancelled")
}

data class MarketOrder(
    val id: String,
    val listingId: String,
    val listingTitle: String,
    val sellerId: String,
    val sellerName: String,
    val buyerId: String,
    val buyerName: String,
    val buyerContact: String = "",
    val sellerContact: String = "",
    val quantity: Int,
    val unit: String,
    val unitPriceMinor: Long,
    val totalMinor: Long,
    val currency: String,
    val deliveryNote: String = "",
    val sellerNote: String = "",
    val status: OrderStatus = OrderStatus.REQUESTED,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

enum class ReportStatus { OPEN, ACTIONED, DISMISSED }

data class MarketReport(
    val id: String,
    val listingId: String,
    val listingTitle: String,
    val sellerId: String,
    val reporterId: String,
    val reason: String,
    val status: ReportStatus = ReportStatus.OPEN,
    val createdAt: Long = 0L
)

/** Who is acting and for which farm; the marketplace is scoped to the signed-in Firebase user. */
data class MarketIdentity(
    val uid: String,
    val displayName: String,
    val farmId: String,
    val district: String,
    val location: String,
    val currency: String,
    val contact: String
)
