package com.example.market

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID

/** Deterministic in-memory implementation used by tests; enforces the same rules as firestore.rules. */
class InMemoryMarketplaceRepository(
    private val moderators: Set<String> = emptySet(),
    private val clock: () -> Long = { System.currentTimeMillis() }
) : MarketplaceRepository {
    private val listings = MutableStateFlow<List<MarketListing>>(emptyList())
    private val enquiries = MutableStateFlow<List<MarketEnquiry>>(emptyList())
    private val orders = MutableStateFlow<List<MarketOrder>>(emptyList())
    private val reports = MutableStateFlow<List<MarketReport>>(emptyList())

    override suspend fun searchListings(query: ListingQuery, cursor: PageCursor?, pageSize: Int) = guard {
        val term = MarketSearch.serverTerm(query.text)
        val matches = listings.value
            .filter { it.moderationStatus == ModerationStatus.OK && it.isBuyable }
            .filter { query.category == null || it.category == query.category }
            .filter { query.district == null || it.district == MarketSearch.normalizeDistrict(query.district) }
            .filter { term == null || term in MarketSearch.tokensFor(it) }
            .filter { MarketSearch.matchesAll(it, query.text) }
            .sortedByDescending { it.createdAt }
        val start = (cursor?.raw as? Int) ?: 0
        val page = matches.drop(start).take(pageSize)
        ListingPage(page, if (start + pageSize >= matches.size) null else PageCursor(start + pageSize))
    }

    override fun newListingId(): String = UUID.randomUUID().toString()
    /** Test hook: every uploaded photo is recorded here so tests can assert cleanup. */
    val storedPhotos = mutableMapOf<String, ByteArray>()
    var failUploads = false
    /** Test hook: simulates the listing write being refused (e.g. permission denied) after photos were uploaded. */
    var failSaves = false
    override suspend fun uploadPhoto(uid: String, listingId: String, jpeg: ByteArray) = guard {
        check(!failUploads) { "Upload failed" }
        check(jpeg.size <= 1024 * 1024) { "Photo too large" }
        "memory://$uid/$listingId/${UUID.randomUUID()}.jpg".also { storedPhotos[it] = jpeg }
    }
    override suspend fun deletePhotos(urls: List<String>) { urls.forEach { storedPhotos.remove(it) } }
    override fun observeMyListings(uid: String) = listings.map { l -> l.filter { it.sellerId == uid } }
    override fun observeEnquiries(uid: String) = enquiries.map { l -> l.filter { it.buyerId == uid || it.sellerId == uid } }
    override fun observeOrders(uid: String) = orders.map { l -> l.filter { it.buyerId == uid || it.sellerId == uid } }
    override fun observeIsModerator(uid: String): Flow<Boolean> = MutableStateFlow(uid in moderators)
    override fun observeOpenReports() = reports.map { l -> l.filter { it.status == ReportStatus.OPEN } }
    override fun observeModeratedListings() = listings.map { l -> l.filter { it.moderationStatus != ModerationStatus.OK } }

    private fun <T> guard(block: () -> T): Result<T> = runCatching(block)

    override suspend fun saveListing(listing: MarketListing, isNew: Boolean) = guard {
        MarketRules.validateListing(listing.title, listing.priceMinor, listing.quantity, listing.district, listing.unit)?.let { error(it) }
        check(!failSaves) { "Permission denied" }
        check(listing.photoUrls.size <= MarketListing.MAX_PHOTOS) { "At most ${MarketListing.MAX_PHOTOS} photos" }
        val now = clock()
        val clean = listing.copy(district = MarketSearch.normalizeDistrict(listing.district))
        if (isNew) {
            listings.update { it + clean.copy(id = listing.id.ifBlank { newListingId() }, moderationStatus = ModerationStatus.OK, createdAt = now, updatedAt = now) }
        } else {
            val existing = listings.value.firstOrNull { it.id == listing.id } ?: error("Listing not found")
            check(existing.sellerId == listing.sellerId) { "Permission denied" }
            // Sellers can never change moderation fields.
            listings.update { all -> all.map { if (it.id == listing.id) clean.copy(moderationStatus = existing.moderationStatus, moderationNote = existing.moderationNote, createdAt = existing.createdAt, updatedAt = now) else it } }
        }
    }

    override suspend fun deleteListing(listing: MarketListing) = guard {
        check(listings.value.any { it.id == listing.id && it.sellerId == listing.sellerId }) { "Permission denied" }
        listings.update { all -> all.filterNot { it.id == listing.id } }
    }

    override suspend fun sendEnquiry(listing: MarketListing, buyer: MarketIdentity, message: String) = guard {
        check(buyer.uid != listing.sellerId) { "You cannot enquire about your own listing" }
        check(message.isNotBlank() && message.length <= 500) { "Message must be 1–500 characters" }
        val now = clock()
        enquiries.update { it + MarketEnquiry(UUID.randomUUID().toString(), listing.id, listing.title, listing.sellerId, buyer.uid, buyer.displayName, buyer.contact, message.trim(), createdAt = now, updatedAt = now) }
    }

    override suspend fun replyToEnquiry(enquiry: MarketEnquiry, reply: String) = guard {
        val e = enquiries.value.first { it.id == enquiry.id }
        check(e.sellerId == enquiry.sellerId) { "Permission denied" }
        enquiries.update { all -> all.map { if (it.id == e.id) it.copy(reply = reply.trim(), status = EnquiryStatus.REPLIED, updatedAt = clock()) else it } }
    }

    override suspend fun closeEnquiry(enquiry: MarketEnquiry) = guard {
        enquiries.update { all -> all.map { if (it.id == enquiry.id) it.copy(status = EnquiryStatus.CLOSED, updatedAt = clock()) else it } }
    }

    override suspend fun placeOrder(listing: MarketListing, buyer: MarketIdentity, quantity: Int, deliveryNote: String, paymentMethod: PaymentMethod) = guard {
        val current = listings.value.firstOrNull { it.id == listing.id } ?: error("Listing not found")
        MarketRules.validateOrder(current, quantity, buyer.uid)?.let { error(it) }
        val now = clock()
        orders.update {
            it + MarketOrder(UUID.randomUUID().toString(), current.id, current.title, current.sellerId, current.sellerName, buyer.uid, buyer.displayName, buyer.contact, "",
                quantity, current.unit, current.priceMinor, MarketRules.orderTotal(current.priceMinor, quantity), current.currency, deliveryNote.trim(), "", paymentMethod, PaymentStatus.UNPAID, "", "", OrderStatus.REQUESTED, now, now)
        }
    }

    override suspend fun updateOrderStatus(order: MarketOrder, to: OrderStatus, actorUid: String, sellerContact: String, sellerNote: String, payoutInfo: String) = guard {
        val cur = orders.value.firstOrNull { it.id == order.id } ?: error("Order not found")
        val isSeller = cur.sellerId == actorUid
        check(isSeller || cur.buyerId == actorUid) { "Not your order" }
        check(MarketRules.canTransition(cur.status, to, isSeller)) { "Cannot change order from ${cur.status.label} to ${to.label}" }
        val listing = listings.value.firstOrNull { it.id == cur.listingId }
        if (isSeller && listing != null) {
            if (to == OrderStatus.ACCEPTED) {
                check(listing.quantity >= cur.quantity) { "Only ${listing.quantity} ${listing.unit} left in stock" }
                val (left, status) = MarketRules.stockAfterAccept(listing, cur.quantity)
                listings.update { all -> all.map { if (it.id == listing.id) it.copy(quantity = left, status = status) else it } }
            } else if (to == OrderStatus.CANCELLED && cur.status == OrderStatus.ACCEPTED) {
                listings.update { all -> all.map { if (it.id == listing.id) it.copy(quantity = it.quantity + cur.quantity, status = if (it.status == ListingStatus.SOLD_OUT) ListingStatus.ACTIVE else it.status) else it } }
            }
        }
        orders.update { all ->
            all.map {
                if (it.id == cur.id) it.copy(status = to, updatedAt = clock(),
                    sellerContact = if (isSeller && sellerContact.isNotBlank()) sellerContact.trim() else it.sellerContact,
                    sellerNote = if (isSeller && sellerNote.isNotBlank()) sellerNote.trim() else it.sellerNote,
                    payoutInfo = if (isSeller && payoutInfo.isNotBlank()) payoutInfo.trim() else it.payoutInfo) else it
            }
        }
    }

    override suspend fun updatePayment(order: MarketOrder, actorUid: String, to: PaymentStatus?, method: PaymentMethod?, ref: String, payoutInfo: String?) = guard {
        val cur = orders.value.firstOrNull { it.id == order.id } ?: error("Order not found")
        val isSeller = cur.sellerId == actorUid
        check(isSeller || cur.buyerId == actorUid) { "Not your order" }
        var next = cur
        if (to != null && to != cur.paymentStatus) {
            check(MarketRules.canChangePayment(cur.status, cur.paymentStatus, to, isSeller)) { "Payment cannot change from ${cur.paymentStatus.label} to ${to.label}" }
            next = next.copy(paymentStatus = to)
            if (!isSeller) next = next.copy(paymentMethod = method ?: cur.paymentMethod, paymentRef = ref.trim())
        }
        if (isSeller && payoutInfo != null) next = next.copy(payoutInfo = payoutInfo.trim())
        check(next != cur) { "Nothing to update" }
        orders.update { all -> all.map { if (it.id == cur.id) next.copy(updatedAt = clock()) else it } }
    }

    override suspend fun reportListing(listing: MarketListing, reporterUid: String, reason: String) = guard {
        check(reporterUid != listing.sellerId) { "You cannot report your own listing" }
        check(reason.trim().length in 3..300) { "Reason must be 3–300 characters" }
        val id = "${listing.id}_$reporterUid"
        check(reports.value.none { it.id == id }) { "You already reported this listing" }
        reports.update { it + MarketReport(id, listing.id, listing.title, listing.sellerId, reporterUid, reason.trim(), createdAt = clock()) }
    }

    override suspend fun moderateListing(listingId: String, status: ModerationStatus, note: String) = guard {
        listings.update { all -> all.map { if (it.id == listingId) it.copy(moderationStatus = status, moderationNote = note.trim()) else it } }
    }

    override suspend fun resolveReport(report: MarketReport, status: ReportStatus) = guard {
        reports.update { all -> all.map { if (it.id == report.id) it.copy(status = status) else it } }
    }
}
