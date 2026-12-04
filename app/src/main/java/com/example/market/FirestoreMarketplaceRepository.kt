package com.example.market

import android.content.Context
import com.example.R
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreMarketplaceRepository(private val db: FirebaseFirestore) : MarketplaceRepository {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
    )

    private val listings get() = db.collection("marketListings")
    private val enquiries get() = db.collection("marketEnquiries")
    private val orders get() = db.collection("marketOrders")
    private val reports get() = db.collection("marketReports")

    private fun now() = System.currentTimeMillis()

    private fun <T> Query.asFlow(map: (DocumentSnapshot) -> T?): Flow<List<T>> = callbackFlow {
        val reg = addSnapshotListener { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            trySend(snap?.documents.orEmpty().mapNotNull { runCatching { map(it) }.getOrNull() })
        }
        awaitClose { reg.remove() }
    }

    // ── Mapping ─────────────────────────────────────────────────────────────────────
    private fun DocumentSnapshot.ts(field: String): Long =
        getTimestamp(field, ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L

    private inline fun <reified E : Enum<E>> DocumentSnapshot.enum(field: String, default: E): E =
        getString(field)?.let { s -> enumValues<E>().firstOrNull { it.name == s } } ?: default

    private fun toListing(d: DocumentSnapshot) = MarketListing(
        id = d.id, sellerId = d.getString("sellerId").orEmpty(), sellerName = d.getString("sellerName").orEmpty(),
        sellerFarmId = d.getString("sellerFarmId").orEmpty(), category = d.enum("category", ListingCategory.CROPS),
        title = d.getString("title").orEmpty(), description = d.getString("description").orEmpty(),
        priceMinor = d.getLong("priceMinor") ?: 0L, currency = d.getString("currency").orEmpty(), unit = d.getString("unit").orEmpty(),
        quantity = (d.getLong("quantity") ?: 0L).toInt(), district = d.getString("district").orEmpty(),
        locationText = d.getString("locationText").orEmpty(), status = d.enum("status", ListingStatus.ACTIVE),
        moderationStatus = d.enum("moderationStatus", ModerationStatus.OK), moderationNote = d.getString("moderationNote").orEmpty(),
        createdAt = d.ts("createdAt"), updatedAt = d.ts("updatedAt")
    )

    private fun toEnquiry(d: DocumentSnapshot) = MarketEnquiry(
        id = d.id, listingId = d.getString("listingId").orEmpty(), listingTitle = d.getString("listingTitle").orEmpty(),
        sellerId = d.getString("sellerId").orEmpty(), buyerId = d.getString("buyerId").orEmpty(), buyerName = d.getString("buyerName").orEmpty(),
        buyerContact = d.getString("buyerContact").orEmpty(), message = d.getString("message").orEmpty(), reply = d.getString("reply").orEmpty(),
        status = d.enum("status", EnquiryStatus.OPEN), createdAt = d.ts("createdAt"), updatedAt = d.ts("updatedAt")
    )

    private fun toOrder(d: DocumentSnapshot) = MarketOrder(
        id = d.id, listingId = d.getString("listingId").orEmpty(), listingTitle = d.getString("listingTitle").orEmpty(),
        sellerId = d.getString("sellerId").orEmpty(), sellerName = d.getString("sellerName").orEmpty(),
        buyerId = d.getString("buyerId").orEmpty(), buyerName = d.getString("buyerName").orEmpty(),
        buyerContact = d.getString("buyerContact").orEmpty(), sellerContact = d.getString("sellerContact").orEmpty(),
        quantity = (d.getLong("quantity") ?: 0L).toInt(), unit = d.getString("unit").orEmpty(),
        unitPriceMinor = d.getLong("unitPriceMinor") ?: 0L, totalMinor = d.getLong("totalMinor") ?: 0L, currency = d.getString("currency").orEmpty(),
        deliveryNote = d.getString("deliveryNote").orEmpty(), sellerNote = d.getString("sellerNote").orEmpty(),
        status = d.enum("status", OrderStatus.REQUESTED), createdAt = d.ts("createdAt"), updatedAt = d.ts("updatedAt")
    )

    private fun toReport(d: DocumentSnapshot) = MarketReport(
        id = d.id, listingId = d.getString("listingId").orEmpty(), listingTitle = d.getString("listingTitle").orEmpty(),
        sellerId = d.getString("sellerId").orEmpty(), reporterId = d.getString("reporterId").orEmpty(), reason = d.getString("reason").orEmpty(),
        status = d.enum("status", ReportStatus.OPEN), createdAt = d.ts("createdAt")
    )

    private fun editableFields(l: MarketListing): Map<String, Any> = mapOf(
        "sellerName" to l.sellerName, "sellerFarmId" to l.sellerFarmId, "category" to l.category.name, "title" to l.title.trim(),
        "description" to l.description.trim(), "priceMinor" to l.priceMinor, "currency" to l.currency, "unit" to l.unit.trim(),
        "quantity" to l.quantity, "district" to l.district.trim(), "locationText" to l.locationText.trim(), "status" to l.status.name,
        "clientUpdatedAt" to now(), "updatedAt" to FieldValue.serverTimestamp()
    )

    // ── Observers ───────────────────────────────────────────────────────────────────
    override fun observeBrowse() = listings.whereEqualTo("moderationStatus", "OK").limit(300).asFlow(::toListing)
    override fun observeMyListings(uid: String) = listings.whereEqualTo("sellerId", uid).asFlow(::toListing)

    override fun observeEnquiries(uid: String): Flow<List<MarketEnquiry>> = combine(
        enquiries.whereEqualTo("buyerId", uid).asFlow(::toEnquiry),
        enquiries.whereEqualTo("sellerId", uid).asFlow(::toEnquiry)
    ) { a, b -> (a + b).distinctBy { it.id }.sortedByDescending { it.createdAt } }

    override fun observeOrders(uid: String): Flow<List<MarketOrder>> = combine(
        orders.whereEqualTo("buyerId", uid).asFlow(::toOrder),
        orders.whereEqualTo("sellerId", uid).asFlow(::toOrder)
    ) { a, b -> (a + b).distinctBy { it.id }.sortedByDescending { it.createdAt } }

    override fun observeIsModerator(uid: String): Flow<Boolean> = callbackFlow {
        val reg = db.collection("marketModerators").document(uid).addSnapshotListener { snap, err ->
            trySend(err == null && snap?.exists() == true)
        }
        awaitClose { reg.remove() }
    }

    override fun observeOpenReports() = reports.whereEqualTo("status", "OPEN").asFlow(::toReport)
    override fun observeModeratedListings() = listings.whereIn("moderationStatus", listOf("FLAGGED", "REMOVED")).asFlow(::toListing)

    // ── Mutations ───────────────────────────────────────────────────────────────────
    override suspend fun saveListing(listing: MarketListing) = runCatching {
        if (listing.createdAt == 0L && listing.id.isBlank()) {
            val data = editableFields(listing) + mapOf(
                "sellerId" to listing.sellerId, "moderationStatus" to "OK", "createdAt" to FieldValue.serverTimestamp()
            )
            listings.document(UUID.randomUUID().toString()).set(data).await()
        } else {
            listings.document(listing.id).update(editableFields(listing)).await()
        }
        Unit
    }

    override suspend fun deleteListing(listing: MarketListing) = runCatching { listings.document(listing.id).delete().await(); Unit }

    override suspend fun sendEnquiry(listing: MarketListing, buyer: MarketIdentity, message: String) = runCatching {
        enquiries.document(UUID.randomUUID().toString()).set(
            mapOf(
                "listingId" to listing.id, "listingTitle" to listing.title, "sellerId" to listing.sellerId, "buyerId" to buyer.uid,
                "buyerName" to buyer.displayName, "buyerContact" to buyer.contact, "message" to message.trim(), "status" to "OPEN",
                "clientUpdatedAt" to now(), "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }

    override suspend fun replyToEnquiry(enquiry: MarketEnquiry, reply: String) = runCatching {
        enquiries.document(enquiry.id).update(
            mapOf("reply" to reply.trim(), "status" to "REPLIED", "clientUpdatedAt" to now(), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Unit
    }

    override suspend fun closeEnquiry(enquiry: MarketEnquiry) = runCatching {
        enquiries.document(enquiry.id).update(
            mapOf("status" to "CLOSED", "clientUpdatedAt" to now(), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Unit
    }

    override suspend fun placeOrder(listing: MarketListing, buyer: MarketIdentity, quantity: Int, deliveryNote: String) = runCatching {
        MarketRules.validateOrder(listing, quantity, buyer.uid)?.let { throw IllegalStateException(it) }
        orders.document(UUID.randomUUID().toString()).set(
            mapOf(
                "listingId" to listing.id, "listingTitle" to listing.title, "sellerId" to listing.sellerId, "sellerName" to listing.sellerName,
                "buyerId" to buyer.uid, "buyerName" to buyer.displayName, "buyerContact" to buyer.contact, "quantity" to quantity,
                "unit" to listing.unit, "unitPriceMinor" to listing.priceMinor, "totalMinor" to MarketRules.orderTotal(listing.priceMinor, quantity),
                "currency" to listing.currency, "deliveryNote" to deliveryNote.trim(), "status" to "REQUESTED",
                "clientUpdatedAt" to now(), "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }

    override suspend fun updateOrderStatus(order: MarketOrder, to: OrderStatus, actorUid: String, sellerContact: String, sellerNote: String) = runCatching {
        val isSeller = order.sellerId == actorUid
        check(isSeller || order.buyerId == actorUid) { "Not your order" }
        db.runTransaction { tx ->
            val oRef = orders.document(order.id)
            val current = toOrder(tx.get(oRef))
            check(MarketRules.canTransition(current.status, to, isSeller)) { "Cannot change order from ${current.status.label} to ${to.label}" }
            val needsStock = isSeller && (to == OrderStatus.ACCEPTED || (to == OrderStatus.CANCELLED && current.status == OrderStatus.ACCEPTED))
            val lRef = listings.document(current.listingId)
            val listing = if (needsStock) toListing(tx.get(lRef)) else null
            if (listing != null) {
                if (to == OrderStatus.ACCEPTED) {
                    check(listing.quantity >= current.quantity) { "Only ${listing.quantity} ${listing.unit} left in stock" }
                    val (left, status) = MarketRules.stockAfterAccept(listing, current.quantity)
                    tx.update(lRef, mapOf("quantity" to left, "status" to status.name, "clientUpdatedAt" to now(), "updatedAt" to FieldValue.serverTimestamp()))
                } else {
                    val restored = listing.quantity + current.quantity
                    tx.update(lRef, mapOf(
                        "quantity" to restored, "status" to (if (listing.status == ListingStatus.SOLD_OUT) ListingStatus.ACTIVE else listing.status).name,
                        "clientUpdatedAt" to now(), "updatedAt" to FieldValue.serverTimestamp()
                    ))
                }
            }
            val changes = mutableMapOf<String, Any>("status" to to.name, "clientUpdatedAt" to now(), "updatedAt" to FieldValue.serverTimestamp())
            if (isSeller && sellerContact.isNotBlank()) changes["sellerContact"] = sellerContact.trim()
            if (isSeller && sellerNote.isNotBlank()) changes["sellerNote"] = sellerNote.trim()
            tx.update(oRef, changes)
            null
        }.await()
        Unit
    }

    override suspend fun reportListing(listing: MarketListing, reporterUid: String, reason: String) = runCatching {
        reports.document("${listing.id}_$reporterUid").set(
            mapOf(
                "listingId" to listing.id, "listingTitle" to listing.title, "sellerId" to listing.sellerId, "reporterId" to reporterUid,
                "reason" to reason.trim(), "status" to "OPEN", "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }

    override suspend fun moderateListing(listingId: String, status: ModerationStatus, note: String) = runCatching {
        listings.document(listingId).update(
            mapOf("moderationStatus" to status.name, "moderationNote" to note.trim(), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Unit
    }

    override suspend fun resolveReport(report: MarketReport, status: ReportStatus) = runCatching {
        reports.document(report.id).update(mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())).await()
        Unit
    }
}
