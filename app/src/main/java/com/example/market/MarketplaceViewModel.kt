package com.example.market

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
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
            if (id == null || repo == null || id.isGuest) flowOf(empty)
            else source(repo, id.uid).catch { _loadError.value = it.message ?: "Could not load marketplace data"; emit(empty) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), empty)

    /** Paged, server-side search results for the Browse tab. */
    data class BrowseState(
        val query: ListingQuery = ListingQuery(),
        val items: List<MarketListing> = emptyList(),
        val loading: Boolean = false,
        val endReached: Boolean = false,
        val error: String? = null
    )

    private val _browse = MutableStateFlow(BrowseState())
    val browse: StateFlow<BrowseState> = _browse.asStateFlow()
    private var cursor: PageCursor? = null
    private var browseJob: Job? = null

    /** Starts a fresh search; call [loadMore] to continue it. Stale responses are dropped. */
    fun search(query: ListingQuery) {
        browseJob?.cancel()
        cursor = null
        _browse.value = BrowseState(query = query, loading = true)
        fetch(query, reset = true)
    }

    fun refreshBrowse() = search(_browse.value.query)

    fun loadMore() {
        val s = _browse.value
        if (s.loading || s.endReached || s.items.isEmpty()) return
        _browse.value = s.copy(loading = true, error = null)
        fetch(s.query, reset = false)
    }

    private fun fetch(query: ListingQuery, reset: Boolean) {
        val repo = repository ?: run { _browse.value = _browse.value.copy(loading = false, error = "Marketplace unavailable"); return }
        browseJob = viewModelScope.launch {
            val result = repo.searchListings(query, if (reset) null else cursor, PAGE_SIZE)
            if (_browse.value.query != query) return@launch
            result.fold({ page ->
                cursor = page.next
                val merged = (if (reset) emptyList() else _browse.value.items) + page.items
                _browse.value = _browse.value.copy(items = merged.distinctBy { it.id }, loading = false, endReached = page.next == null, error = null)
            }, { e ->
                _browse.value = _browse.value.copy(loading = false, error = friendly(e))
            })
        }
    }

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
        if (id == null || repo == null) { _message.value = "Sign in to use the marketplace."; return }
        if (id.isGuest) { _message.value = "You are browsing as a guest. Sign in with Google to trade."; return }
        viewModelScope.launch {
            _busy.value = true
            val result = block(id, repo)
            _busy.value = false
            _message.value = result.fold({ success }, { friendly(it) })
        }
    }

    private fun friendly(t: Throwable): String = when {
        t.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true -> "Not allowed. Check you are signed in and own this item."
        t.message?.contains("PERMISSION_DENIED", ignoreCase = true) == false && t.message?.contains("StorageException", ignoreCase = true) == true -> "Photo upload failed. Check your connection and try again."
        t.message?.contains("UNAVAILABLE", ignoreCase = true) == true -> "You appear to be offline. Try again when connected."
        else -> t.message ?: "Something went wrong"
    }

    /** Compresses picked photos off the main thread; [onReady] receives only the ones that could be read. */
    fun preparePhotos(uris: List<Uri>, onReady: (List<ByteArray>) -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            val resolver = getApplication<Application>().contentResolver
            val results = withContext(Dispatchers.Default) { uris.map { ImageCompressor.compress(resolver, it) } }
            _busy.value = false
            val ok = results.mapNotNull { it.getOrNull() }
            if (ok.size < results.size) _message.value = "${results.size - ok.size} photo(s) could not be read and were skipped"
            onReady(ok)
        }
    }

    /**
     * Creates or updates a listing. [keptPhotos] are already-uploaded URLs the seller kept; [newPhotos] are compressed JPEGs
     * uploaded first. If the save fails the fresh uploads are removed, and photos the seller dropped are deleted only after
     * the save succeeds, so a failure never loses existing photos.
     */
    fun saveListing(existing: MarketListing?, category: ListingCategory, title: String, description: String, priceMinor: Long, currency: String,
                    unit: String, quantity: Int, district: String, locationText: String, status: ListingStatus,
                    keptPhotos: List<String> = emptyList(), newPhotos: List<ByteArray> = emptyList()) {
        MarketRules.validateListing(title, priceMinor, quantity, district, unit)?.let { _message.value = it; return }
        if (keptPhotos.size + newPhotos.size > MarketListing.MAX_PHOTOS) { _message.value = "At most ${MarketListing.MAX_PHOTOS} photos per listing"; return }
        run(if (existing == null) "Listing published" else "Listing updated") { me, repo ->
            val listingId = existing?.id ?: repo.newListingId()
            val uploaded = mutableListOf<String>()
            for (bytes in newPhotos) {
                val r = repo.uploadPhoto(me.uid, listingId, bytes)
                val url = r.getOrNull()
                if (url == null) { repo.deletePhotos(uploaded); return@run Result.failure(r.exceptionOrNull() ?: IllegalStateException("Photo upload failed")) }
                uploaded += url
            }
            val photos = keptPhotos + uploaded
            val base = existing ?: MarketListing(id = listingId, sellerId = me.uid, sellerName = me.displayName, sellerFarmId = me.farmId, category = category, title = title,
                priceMinor = priceMinor, currency = currency, unit = unit, quantity = quantity, district = district)
            val saved = repo.saveListing(base.copy(sellerName = me.displayName, sellerFarmId = me.farmId, category = category, title = title, description = description,
                priceMinor = priceMinor, currency = currency, unit = unit, quantity = quantity, district = district, locationText = locationText, status = status,
                photoUrls = photos), isNew = existing == null)
            if (saved.isSuccess) repo.deletePhotos(existing?.photoUrls.orEmpty().filter { it !in photos }) else repo.deletePhotos(uploaded)
            saved
        }
    }

    fun setListingStatus(listing: MarketListing, status: ListingStatus) = run("Listing ${status.label.lowercase()}") { _, r -> r.saveListing(listing.copy(status = status)) }
    fun deleteListing(listing: MarketListing) = run("Listing deleted") { _, r ->
        r.deleteListing(listing).also { if (it.isSuccess) r.deletePhotos(listing.photoUrls) }
    }
    fun enquire(listing: MarketListing, message: String) = run("Enquiry sent to ${listing.sellerName}") { me, r -> r.sendEnquiry(listing, me, message) }
    fun reply(enquiry: MarketEnquiry, reply: String) = run("Reply sent") { _, r -> r.replyToEnquiry(enquiry, reply) }
    fun closeEnquiry(enquiry: MarketEnquiry) = run("Enquiry closed") { _, r -> r.closeEnquiry(enquiry) }
    fun order(listing: MarketListing, quantity: Int, note: String, method: PaymentMethod = PaymentMethod.CASH) {
        val me = identity.value
        if (me != null && !me.isGuest) MarketRules.validateOrder(listing, quantity, me.uid)?.let { _message.value = it; return }
        run("Order requested — the seller will confirm") { m, r -> r.placeOrder(listing, m, quantity, note, method) }
    }
    fun updateOrder(order: MarketOrder, to: OrderStatus, note: String = "", payoutInfo: String = "") =
        run("Order ${to.label.lowercase()}") { me, r -> r.updateOrderStatus(order, to, me.uid, sellerContact = me.contact, sellerNote = note, payoutInfo = payoutInfo) }

    /** Buyer: "I have paid the seller directly". No money moves through ShambaHub. */
    fun markPaid(order: MarketOrder, method: PaymentMethod, ref: String) =
        run("Marked as paid — the seller will confirm") { me, r -> r.updatePayment(order, me.uid, PaymentStatus.BUYER_MARKED_PAID, method, ref) }
    fun confirmPayment(order: MarketOrder) = run("Payment confirmed") { me, r -> r.updatePayment(order, me.uid, PaymentStatus.SELLER_CONFIRMED) }
    fun rejectPayment(order: MarketOrder) = run("Marked as not received") { me, r -> r.updatePayment(order, me.uid, PaymentStatus.UNPAID) }
    fun setPayoutInfo(order: MarketOrder, info: String) = run("Payment instructions saved") { me, r -> r.updatePayment(order, me.uid, null, payoutInfo = info) }
    fun report(listing: MarketListing, reason: String) = run("Report sent to moderators") { me, r -> r.reportListing(listing, me.uid, reason) }
    fun moderate(listingId: String, status: ModerationStatus, note: String) = run("Listing marked ${status.name.lowercase()}") { _, r -> r.moderateListing(listingId, status, note) }
    fun resolve(report: MarketReport, status: ReportStatus) = run("Report ${status.name.lowercase()}") { _, r -> r.resolveReport(report, status) }

    private companion object { const val PAGE_SIZE = 30 }
}
