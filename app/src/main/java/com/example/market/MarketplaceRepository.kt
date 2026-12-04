package com.example.market

import kotlinx.coroutines.flow.Flow

/**
 * Cross-farm marketplace storage. The production implementation is Cloud Firestore
 * ([FirestoreMarketplaceRepository], protected by firestore.rules); tests use [InMemoryMarketplaceRepository].
 * Every mutation returns a [Result] so the UI can show real failures (offline, permission denied, out of stock).
 */
interface MarketplaceRepository {
    fun observeBrowse(): Flow<List<MarketListing>>
    fun observeMyListings(uid: String): Flow<List<MarketListing>>
    fun observeEnquiries(uid: String): Flow<List<MarketEnquiry>>
    fun observeOrders(uid: String): Flow<List<MarketOrder>>
    fun observeIsModerator(uid: String): Flow<Boolean>
    fun observeOpenReports(): Flow<List<MarketReport>>
    fun observeModeratedListings(): Flow<List<MarketListing>>

    suspend fun saveListing(listing: MarketListing): Result<Unit>
    suspend fun deleteListing(listing: MarketListing): Result<Unit>

    suspend fun sendEnquiry(listing: MarketListing, buyer: MarketIdentity, message: String): Result<Unit>
    suspend fun replyToEnquiry(enquiry: MarketEnquiry, reply: String): Result<Unit>
    suspend fun closeEnquiry(enquiry: MarketEnquiry): Result<Unit>

    suspend fun placeOrder(listing: MarketListing, buyer: MarketIdentity, quantity: Int, deliveryNote: String): Result<Unit>
    /** Applies [to] if allowed for the acting side; accepting reserves stock, cancelling an accepted order releases it. */
    suspend fun updateOrderStatus(order: MarketOrder, to: OrderStatus, actorUid: String, sellerContact: String = "", sellerNote: String = ""): Result<Unit>

    suspend fun reportListing(listing: MarketListing, reporterUid: String, reason: String): Result<Unit>
    suspend fun moderateListing(listingId: String, status: ModerationStatus, note: String): Result<Unit>
    suspend fun resolveReport(report: MarketReport, status: ReportStatus): Result<Unit>
}
