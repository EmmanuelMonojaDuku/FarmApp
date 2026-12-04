package com.example.market

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/** Holds marketplace state for the signed-in user and exposes actions with user-visible results. */
class MarketplaceViewModel(
    application: Application,
    private val repositoryFactory: (Application) -> MarketplaceRepository = { FirestoreMarketplaceRepository(it) }
) : AndroidViewModel(application) {

    constructor(application: Application) : this(application, { FirestoreMarketplaceRepository(it) })

    private val repository: MarketplaceRepository? = runCatching { repositoryFactory(application) }.getOrNull()

    /** False when Firebase is not configured (no google-services.json) or the user has not signed in with Google. */
    val isAvailable: Boolean get() = repository != null

    private val identity = MutableStateFlow<MarketIdentity?>(null)
    fun setIdentity(value: MarketIdentity?) { if (identity.value != value) identity.value = value }

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun clearMessage() { _message.value = null }
    fun notify(text: String) { _message.value = text }

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _loadError = MutableStateFlow<String?>(null)
    val loadError: StateFlow<String?> = _loadError.asStateFlow()

    private fun <T> scoped(empty: List<T>, source: (MarketplaceRepository, String) -> Flow<List<T>>): StateFlow<List<T>> =
        @OptIn(ExperimentalCoroutinesApi::class)
        identity.flatMapLatest { id ->
            val repo = repository
            if (id == null || repo == null) flowOf(empty)
            else source(repo, id.uid).catch { _loadError.value = it.message ?: "Could not load marketplace data"; emit(empty) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), empty)

    val browse = scoped(emptyList()) { r, _ -> r.observeBrowse() }
    val myListings = scoped(emptyList()) { r, uid -> r.observeMyListings(uid) }
    val enquiries = scoped(emptyList()) { r, uid -> r.observeEnquiries(uid) }
    val orders = scoped(emptyList()) { r, uid -> r.observeOrders(uid) }

    @OptIn(ExperimentalCoroutinesApi::class)
    val isModerator: StateFlow<Boolean> = identity.flatMapLatest { id ->
        val repo = repository
        if (id == null || repo == null) flowOf(false) else repo.observeIsModerator(id.uid).catch { emit(false) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> moderatorOnly(source: (MarketplaceRepository) -> Flow<List<T>>): StateFlow<List<T>> =
        isModerator.flatMapLatest { mod ->
            val repo = repository
            if (!mod || repo == null) flowOf(emptyList()) else source(repo).catch { emit(emptyList()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val openReports = moderatorOnly { it.observeOpenReports() }
    val moderatedListings = moderatorOnly { it.observeModeratedListings() }

    private fun run(success: String, block: suspend (MarketIdentity, MarketplaceRepository) -> Result<Unit>) {
        val id = identity.value
        val repo = repository
        if (id == null || repo == null) { _message.value = "Sign in with Google to use the marketplace."; return }
        viewModelScope.launch {
            _busy.value = true
            val result = block(id, repo)
            _busy.value = false
            _message.value = result.fold({ success }, { friendly(it) })
        }
    }

    private fun friendly(t: Throwable): String = when {
        t.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true -> "Not allowed. Check you are signed in and own this item."
        t.message?.contains("UNAVAILABLE", ignoreCase = true) == true -> "You appear to be offline. Try again when connected."
        else -> t.message ?: "Something went wrong"
    }

    fun saveListing(existing: MarketListing?, category: ListingCategory, title: String, description: String, priceMinor: Long, currency: String,
                    unit: String, quantity: Int, district: String, locationText: String, status: ListingStatus) {
        MarketRules.validateListing(title, priceMinor, quantity, district, unit)?.let { _message.value = it; return }
        run(if (existing == null) "Listing published" else "Listing updated") { me, repo ->
            val base = existing ?: MarketListing(id = "", sellerId = me.uid, sellerName = me.displayName, sellerFarmId = me.farmId, category = category, title = title,
                priceMinor = priceMinor, currency = currency, unit = unit, quantity = quantity, district = district)
            repo.saveListing(base.copy(sellerName = me.displayName, sellerFarmId = me.farmId, category = category, title = title, description = description,
                priceMinor = priceMinor, currency = currency, unit = unit, quantity = quantity, district = district, locationText = locationText, status = status))
        }
    }

    fun setListingStatus(listing: MarketListing, status: ListingStatus) = run("Listing ${status.label.lowercase()}") { _, r -> r.saveListing(listing.copy(status = status)) }
    fun deleteListing(listing: MarketListing) = run("Listing deleted") { _, r -> r.deleteListing(listing) }
    fun enquire(listing: MarketListing, message: String) = run("Enquiry sent to ${listing.sellerName}") { me, r -> r.sendEnquiry(listing, me, message) }
    fun reply(enquiry: MarketEnquiry, reply: String) = run("Reply sent") { _, r -> r.replyToEnquiry(enquiry, reply) }
    fun closeEnquiry(enquiry: MarketEnquiry) = run("Enquiry closed") { _, r -> r.closeEnquiry(enquiry) }
    fun order(listing: MarketListing, quantity: Int, note: String) {
        val me = identity.value
        if (me != null) MarketRules.validateOrder(listing, quantity, me.uid)?.let { _message.value = it; return }
        run("Order requested — the seller will confirm") { m, r -> r.placeOrder(listing, m, quantity, note) }
    }
    fun updateOrder(order: MarketOrder, to: OrderStatus, note: String = "") =
        run("Order ${to.label.lowercase()}") { me, r -> r.updateOrderStatus(order, to, me.uid, sellerContact = me.contact, sellerNote = note) }
    fun report(listing: MarketListing, reason: String) = run("Report sent to moderators") { me, r -> r.reportListing(listing, me.uid, reason) }
    fun moderate(listingId: String, status: ModerationStatus, note: String) = run("Listing marked ${status.name.lowercase()}") { _, r -> r.moderateListing(listingId, status, note) }
    fun resolve(report: MarketReport, status: ReportStatus) = run("Report ${status.name.lowercase()}") { _, r -> r.resolveReport(report, status) }
}
