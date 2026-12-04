package com.example.market

import com.example.data.model.NotificationEntity

/** Business rules shared by the UI, the in-memory repository and (mirrored) firestore.rules. */
object MarketRules {
    /** Mirrors `isValidOrderTransition` in firestore.rules. */
    fun canTransition(from: OrderStatus, to: OrderStatus, isSeller: Boolean): Boolean = when {
        isSeller && from == OrderStatus.REQUESTED -> to == OrderStatus.ACCEPTED || to == OrderStatus.DECLINED
        isSeller && from == OrderStatus.ACCEPTED -> to == OrderStatus.IN_TRANSIT || to == OrderStatus.CANCELLED
        isSeller && from == OrderStatus.IN_TRANSIT -> to == OrderStatus.DELIVERED
        !isSeller && from == OrderStatus.REQUESTED -> to == OrderStatus.CANCELLED
        else -> false
    }

    /** Mirrors `isValidPaymentChange` in firestore.rules. Payment is only tracked once the seller has accepted. */
    fun canChangePayment(orderStatus: OrderStatus, from: PaymentStatus, to: PaymentStatus, isSeller: Boolean): Boolean {
        if (orderStatus != OrderStatus.ACCEPTED && orderStatus != OrderStatus.IN_TRANSIT && orderStatus != OrderStatus.DELIVERED) return false
        return when {
            !isSeller -> from == PaymentStatus.UNPAID && to == PaymentStatus.BUYER_MARKED_PAID
            else -> (from != PaymentStatus.SELLER_CONFIRMED && to == PaymentStatus.SELLER_CONFIRMED) ||
                (from == PaymentStatus.BUYER_MARKED_PAID && to == PaymentStatus.UNPAID)
        }
    }

    fun nextSellerActions(status: OrderStatus): List<OrderStatus> =
        OrderStatus.entries.filter { canTransition(status, it, isSeller = true) }

    fun orderTotal(unitPriceMinor: Long, quantity: Int): Long = Math.multiplyExact(unitPriceMinor, quantity.toLong())

    /** Returns an error message, or null when the listing input is acceptable. */
    fun validateListing(title: String, priceMinor: Long?, quantity: Int?, district: String, unit: String): String? = when {
        title.trim().length !in 3..120 -> "Title must be 3–120 characters"
        priceMinor == null || priceMinor < 0 -> "Enter a valid price"
        quantity == null || quantity < 0 || quantity > 1_000_000 -> "Enter a valid quantity"
        district.isBlank() -> "District is required"
        unit.isBlank() -> "Unit is required"
        else -> null
    }

    fun validateOrder(listing: MarketListing, quantity: Int, buyerId: String): String? = when {
        listing.sellerId == buyerId -> "You cannot order your own listing"
        !listing.isBuyable -> "This listing is not available"
        quantity < 1 -> "Quantity must be at least 1"
        quantity > listing.quantity -> "Only ${listing.quantity} ${listing.unit} available"
        else -> null
    }

    data class BrowseFilter(
        val query: String = "",
        val category: ListingCategory? = null,
        val district: String? = null,
        val homeDistrict: String = "",
        val includeUnavailable: Boolean = false
    )

    /** Search + filter + location-aware ordering (listings from the viewer's district first, then newest). */
    fun browse(listings: List<MarketListing>, viewerId: String, f: BrowseFilter): List<MarketListing> {
        val terms = f.query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return listings.asSequence()
            .filter { it.moderationStatus == ModerationStatus.OK }
            .filter { f.includeUnavailable || it.isBuyable }
            .filter { f.category == null || it.category == f.category }
            .filter { f.district == null || it.district.equals(f.district, ignoreCase = true) }
            .filter { l ->
                terms.all { t -> listOf(l.title, l.description, l.district, l.locationText, l.sellerName).any { it.lowercase().contains(t) } }
            }
            .sortedWith(
                compareByDescending<MarketListing> { f.homeDistrict.isNotBlank() && it.district.equals(f.homeDistrict, true) }
                    .thenByDescending { it.createdAt }
            )
            .toList()
    }

    fun districts(listings: List<MarketListing>): List<String> =
        listings.map { it.district.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.sortedBy { it.lowercase() }

    fun stockAfterAccept(listing: MarketListing, quantity: Int): Pair<Int, ListingStatus> {
        val left = (listing.quantity - quantity).coerceAtLeast(0)
        return left to if (left == 0) ListingStatus.SOLD_OUT else listing.status
    }
}

/** Turns marketplace events into in-app notifications with deterministic ids (no duplicates on re-evaluation). */
object MarketAlerts {
    fun build(farmId: String, uid: String, orders: List<MarketOrder>, enquiries: List<MarketEnquiry>, now: Long): List<NotificationEntity> {
        val out = mutableListOf<NotificationEntity>()
        fun add(id: String, title: String, message: String, priority: String) {
            out += NotificationEntity(id = id, farmId = farmId, title = title, message = message, priority = priority, createdAt = now)
        }
        orders.forEach { o ->
            val mine = o.sellerId == uid
            when {
                mine && o.status == OrderStatus.REQUESTED ->
                    add("mkt:order:${o.id}:${o.status}", "New order: ${o.listingTitle}", "${o.buyerName} wants ${o.quantity} ${o.unit}. Accept or decline.", "HIGH")
                !mine && o.buyerId == uid && o.status != OrderStatus.REQUESTED ->
                    add("mkt:order:${o.id}:${o.status}", "Order ${o.status.label.lowercase()}: ${o.listingTitle}", "${o.sellerName} updated your order to ${o.status.label.lowercase()}.", "INFO")
                mine && o.status == OrderStatus.CANCELLED && o.buyerId != uid ->
                    add("mkt:order:${o.id}:${o.status}", "Order cancelled: ${o.listingTitle}", "${o.buyerName} cancelled the order.", "INFO")
            }
        }
        orders.forEach { o ->
            if (o.sellerId == uid && o.paymentStatus == PaymentStatus.BUYER_MARKED_PAID)
                add("mkt:pay:${o.id}:${o.paymentStatus}", "Payment reported: ${o.listingTitle}", "${o.buyerName} says they paid ${o.paymentMethod.label.lowercase()}. Confirm once you have received it.", "HIGH")
            if (o.buyerId == uid && o.sellerId != uid && o.paymentStatus == PaymentStatus.SELLER_CONFIRMED)
                add("mkt:pay:${o.id}:${o.paymentStatus}", "Payment confirmed: ${o.listingTitle}", "${o.sellerName} confirmed your payment.", "INFO")
        }
        enquiries.forEach { e ->
            if (e.sellerId == uid && e.status == EnquiryStatus.OPEN)
                add("mkt:enq:${e.id}", "New enquiry: ${e.listingTitle}", "${e.buyerName}: ${e.message.take(120)}", "INFO")
            if (e.buyerId == uid && e.status == EnquiryStatus.REPLIED)
                add("mkt:enq-reply:${e.id}", "Reply on: ${e.listingTitle}", e.reply.take(120), "INFO")
        }
        return out
    }
}
