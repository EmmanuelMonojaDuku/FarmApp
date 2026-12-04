package com.example.market

import kotlinx.coroutines.flow.Flow

/**
 * Cross-farm marketplace storage. The production implementation is Cloud Firestore
 * ([FirestoreMarketplaceRepository], protected by firestore.rules); tests use [InMemoryMarketplaceRepository].
 * Every mutation returns a [Result] so the UI can show real failures (offline, permission denied, out of stock).
 */
interface MarketplaceRepository {
    /**
     * Server-side, paged search over public listings (newest first). Pass the previous page's [ListingPage.next]
     * to continue. See [MarketSearch] for how to swap in Algolia/Typesense.
     */
    suspend fun searchListings(query: ListingQuery, cursor: PageCursor?, pageSize: Int = 30): Result<ListingPage>
    fun observeMyListings(uid: String): Flow<List<MarketListing>>
    fun observeEnquiries(uid: String): Flow<List<MarketEnquiry>>
    fun observeOrders(uid: String): Flow<List<MarketOrder>>
    fun observeIsModerator(uid: String): Flow<Boolean>
    fun observeOpenReports(): Flow<List<MarketReport>>
    fun observeModeratedListings(): Flow<List<MarketListing>>

    /** A fresh id, so photos can be uploaded under the listing's folder before the listing itself exists. */
    fun newListingId(): String
    /** Creates the listing when [isNew] (using its id, or a new one if blank), otherwise updates it. */
    suspend fun saveListing(listing: MarketListing, isNew: Boolean = listing.id.isBlank()): Result<Unit>
    suspend fun deleteListing(listing: MarketListing): Result<Unit>
    /** Uploads one already-compressed JPEG for the seller's listing and returns its download URL. */
    suspend fun uploadPhoto(uid: String, listingId: String, jpeg: ByteArray): Result<String>
    /** Best-effort removal of photos by URL; failures are ignored because a leftover file is harmless. */
    suspend fun deletePhotos(urls: List<String>)

    suspend fun sendEnquiry(listing: MarketListing, buyer: MarketIdentity, message: String): Result<Unit>
    suspend fun replyToEnquiry(enquiry: MarketEnquiry, reply: String): Result<Unit>
    suspend fun closeEnquiry(enquiry: MarketEnquiry): Result<Unit>

    suspend fun placeOrder(listing: MarketListing, buyer: MarketIdentity, quantity: Int, deliveryNote: String, paymentMethod: PaymentMethod = PaymentMethod.CASH): Result<Unit>
    /** Applies [to] if allowed for the acting side; accepting reserves stock, cancelling an accepted order releases it. */
    suspend fun updateOrderStatus(order: MarketOrder, to: OrderStatus, actorUid: String, sellerContact: String = "", sellerNote: String = "", payoutInfo: String = ""): Result<Unit>
    /**
     * Records payment progress. ShambaHub never handles money: the buyer marks that they paid the seller directly and the
     * seller confirms receipt. [to] null only updates the seller's [payoutInfo].
     */
    suspend fun updatePayment(order: MarketOrder, actorUid: String, to: PaymentStatus?, method: PaymentMethod? = null, ref: String = "", payoutInfo: String? = null): Result<Unit>

    suspend fun reportListing(listing: MarketListing, reporterUid: String, reason: String): Result<Unit>
    suspend fun moderateListing(listingId: String, status: ModerationStatus, note: String): Result<Unit>
    suspend fun resolveReport(report: MarketReport, status: ReportStatus): Result<Unit>
}
