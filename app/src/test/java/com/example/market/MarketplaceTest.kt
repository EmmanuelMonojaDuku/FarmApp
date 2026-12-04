package com.example.market

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val ALICE = MarketIdentity("alice", "Alice Farm", "farmA", "Wakiso", "Kasangati", "UGX", "+256700000001")
private val BOB = MarketIdentity("bob", "Bob Buyer", "farmB", "Kampala", "Ntinda", "UGX", "+256700000002")

private suspend fun InMemoryMarketplaceRepository.browseAll() = searchListings(ListingQuery(), null).getOrThrow().items

private fun listing(id: String = "l1", seller: String = "alice", qty: Int = 10, price: Long = 2_500_000L, district: String = "Wakiso",
                    category: ListingCategory = ListingCategory.POULTRY, title: String = "Layer hens", created: Long = 1L,
                    status: ListingStatus = ListingStatus.ACTIVE, moderation: ModerationStatus = ModerationStatus.OK) =
    MarketListing(id, seller, "Alice Farm", "farmA", category, title, "Healthy birds", price, "UGX", "bird", qty, district, "", status, moderation, createdAt = created)

class MarketRulesTest {
    @Test fun sellerTransitionsFollowTheOrderLifecycle() {
        assertTrue(MarketRules.canTransition(OrderStatus.REQUESTED, OrderStatus.ACCEPTED, true))
        assertTrue(MarketRules.canTransition(OrderStatus.REQUESTED, OrderStatus.DECLINED, true))
        assertTrue(MarketRules.canTransition(OrderStatus.ACCEPTED, OrderStatus.IN_TRANSIT, true))
        assertTrue(MarketRules.canTransition(OrderStatus.IN_TRANSIT, OrderStatus.DELIVERED, true))
        assertFalse("cannot skip to delivered", MarketRules.canTransition(OrderStatus.REQUESTED, OrderStatus.DELIVERED, true))
        assertFalse("delivered is final", MarketRules.canTransition(OrderStatus.DELIVERED, OrderStatus.CANCELLED, true))
        assertFalse(MarketRules.canTransition(OrderStatus.DECLINED, OrderStatus.ACCEPTED, true))
    }

    @Test fun buyerCanOnlyCancelWhileRequested() {
        assertTrue(MarketRules.canTransition(OrderStatus.REQUESTED, OrderStatus.CANCELLED, false))
        assertFalse(MarketRules.canTransition(OrderStatus.ACCEPTED, OrderStatus.CANCELLED, false))
        assertFalse(MarketRules.canTransition(OrderStatus.REQUESTED, OrderStatus.ACCEPTED, false))
    }

    @Test fun orderTotalIsExactAndOverflowSafe() {
        assertEquals(10_000_000L, MarketRules.orderTotal(2_500_000L, 4))
        assertThrows(ArithmeticException::class.java) { MarketRules.orderTotal(Long.MAX_VALUE, 2) }
    }

    @Test fun listingValidation() {
        assertNull(MarketRules.validateListing("Layer hens", 100L, 5, "Wakiso", "bird"))
        assertNotNull(MarketRules.validateListing("ab", 100L, 5, "Wakiso", "bird"))
        assertNotNull(MarketRules.validateListing("Layer hens", null, 5, "Wakiso", "bird"))
        assertNotNull(MarketRules.validateListing("Layer hens", -1L, 5, "Wakiso", "bird"))
        assertNotNull(MarketRules.validateListing("Layer hens", 100L, -1, "Wakiso", "bird"))
        assertNotNull(MarketRules.validateListing("Layer hens", 100L, 5, " ", "bird"))
    }

    @Test fun orderValidation() {
        val l = listing(qty = 5)
        assertNull(MarketRules.validateOrder(l, 5, "bob"))
        assertNotNull("own listing", MarketRules.validateOrder(l, 1, "alice"))
        assertNotNull("too many", MarketRules.validateOrder(l, 6, "bob"))
        assertNotNull("zero", MarketRules.validateOrder(l, 0, "bob"))
        assertNotNull("paused", MarketRules.validateOrder(listing(status = ListingStatus.PAUSED), 1, "bob"))
        assertNotNull("removed", MarketRules.validateOrder(listing(moderation = ModerationStatus.REMOVED), 1, "bob"))
    }

    @Test fun browseSearchesFiltersAndPutsHomeDistrictFirst() {
        val all = listOf(
            listing("a", district = "Kampala", title = "Maize 50kg bags", category = ListingCategory.CROPS, created = 5),
            listing("b", district = "Wakiso", title = "Layer hens", created = 1),
            listing("c", district = "Wakiso", title = "Kuroiler chicks", created = 3),
            listing("d", district = "Mbarara", title = "Ankole calf", category = ListingCategory.LIVESTOCK, created = 9),
            listing("e", district = "Wakiso", title = "Hidden", qty = 0, created = 8),
            listing("f", district = "Wakiso", title = "Removed", moderation = ModerationStatus.REMOVED, created = 7)
        )
        val f = MarketRules.BrowseFilter(homeDistrict = "Wakiso")
        assertEquals("home district first, newest first, unavailable & removed hidden", listOf("c", "b", "d", "a"), MarketRules.browse(all, "bob", f).map { it.id })
        assertEquals(listOf("a"), MarketRules.browse(all, "bob", f.copy(query = "maize")).map { it.id })
        assertEquals(listOf("a"), MarketRules.browse(all, "bob", f.copy(query = "kampala")).map { it.id })
        assertEquals(listOf("d"), MarketRules.browse(all, "bob", f.copy(category = ListingCategory.LIVESTOCK)).map { it.id })
        assertEquals(listOf("c", "b"), MarketRules.browse(all, "bob", f.copy(district = "wakiso")).map { it.id })
        assertTrue(MarketRules.browse(all, "bob", f.copy(query = "layer zebra")).isEmpty())
        assertEquals(listOf("Kampala", "Mbarara", "Wakiso"), MarketRules.districts(all))
    }
}

class InMemoryMarketplaceTest {
    private fun repo(moderators: Set<String> = emptySet()) = InMemoryMarketplaceRepository(moderators) { 1000L }
    private suspend fun InMemoryMarketplaceRepository.seed(qty: Int = 10): MarketListing {
        saveListing(listing(id = "", qty = qty)).getOrThrow()
        return observeMyListings("alice").first().single()
    }

    @Test fun sellerPublishesAndOthersCanBrowse() = runBlocking {
        val r = repo(); r.seed()
        assertEquals(1, r.browseAll().size)
        assertEquals(1, r.observeMyListings("alice").first().size)
        assertTrue(r.observeMyListings("bob").first().isEmpty())
    }

    @Test fun invalidListingIsRejected() = runBlocking {
        assertTrue(repo().saveListing(listing(id = "", title = "x")).isFailure)
    }

    @Test fun acceptReservesStockAndSoldOutHidesFromBrowse() = runBlocking {
        val r = repo(); val l = r.seed(qty = 10)
        r.placeOrder(l, BOB, 10, "Ntinda").getOrThrow()
        val order = r.observeOrders("bob").first().single()
        assertEquals(25_000_000L, order.totalMinor)
        r.updateOrderStatus(order, OrderStatus.ACCEPTED, "alice", sellerContact = "+256700000001").getOrThrow()
        val after = r.observeMyListings("alice").first().single()
        assertEquals(0, after.quantity); assertEquals(ListingStatus.SOLD_OUT, after.status)
        assertTrue(r.browseAll().none { it.id == after.id && it.isBuyable })
        assertEquals("+256700000001", r.observeOrders("bob").first().single().sellerContact)
    }

    @Test fun cancellingAnAcceptedOrderReleasesStock() = runBlocking {
        val r = repo(); val l = r.seed(qty = 4)
        r.placeOrder(l, BOB, 4, "").getOrThrow()
        val o = r.observeOrders("alice").first().single()
        r.updateOrderStatus(o, OrderStatus.ACCEPTED, "alice").getOrThrow()
        r.updateOrderStatus(o, OrderStatus.CANCELLED, "alice").getOrThrow()
        val back = r.observeMyListings("alice").first().single()
        assertEquals(4, back.quantity); assertEquals(ListingStatus.ACTIVE, back.status)
    }

    @Test fun cannotOverOrderOwnListingOrWrongActor() = runBlocking {
        val r = repo(); val l = r.seed(qty = 2)
        assertTrue(r.placeOrder(l, BOB, 3, "").isFailure)
        assertTrue(r.placeOrder(l, ALICE, 1, "").isFailure)
        r.placeOrder(l, BOB, 1, "").getOrThrow()
        val o = r.observeOrders("bob").first().single()
        assertTrue("buyer cannot accept", r.updateOrderStatus(o, OrderStatus.ACCEPTED, "bob").isFailure)
        assertTrue("stranger cannot touch", r.updateOrderStatus(o, OrderStatus.ACCEPTED, "mallory").isFailure)
        assertTrue("seller cannot skip", r.updateOrderStatus(o, OrderStatus.DELIVERED, "alice").isFailure)
        assertTrue(r.updateOrderStatus(o, OrderStatus.CANCELLED, "bob").isSuccess)
        assertTrue("final state", r.updateOrderStatus(o, OrderStatus.ACCEPTED, "alice").isFailure)
    }

    @Test fun ordersAreVisibleOnlyToBuyerAndSeller() = runBlocking {
        val r = repo(); r.placeOrder(r.seed(), BOB, 1, "").getOrThrow()
        assertEquals(1, r.observeOrders("alice").first().size); assertEquals(1, r.observeOrders("bob").first().size)
        assertTrue(r.observeOrders("carol").first().isEmpty())
    }

    @Test fun enquiryFlow() = runBlocking {
        val r = repo(); val l = r.seed()
        assertTrue("own listing", r.sendEnquiry(l, ALICE, "hi").isFailure)
        assertTrue("blank", r.sendEnquiry(l, BOB, "  ").isFailure)
        r.sendEnquiry(l, BOB, "Can you deliver?").getOrThrow()
        val e = r.observeEnquiries("alice").first().single()
        r.replyToEnquiry(e, "Yes, Kampala only").getOrThrow()
        assertEquals(EnquiryStatus.REPLIED, r.observeEnquiries("bob").first().single().status)
        assertTrue(r.observeEnquiries("carol").first().isEmpty())
    }

    @Test fun moderationHidesListingsFromBrowseAndAllowsRestore() = runBlocking {
        val r = repo(setOf("mod")); val l = r.seed()
        assertTrue(r.observeIsModerator("mod").first()); assertFalse(r.observeIsModerator("bob").first())
        r.reportListing(l, "bob", "Looks like a scam").getOrThrow()
        assertTrue("one report per reporter", r.reportListing(l, "bob", "again").isFailure)
        assertTrue("seller cannot report own", r.reportListing(l, "alice", "self report").isFailure)
        assertEquals(1, r.observeOpenReports().first().size)
        r.moderateListing(l.id, ModerationStatus.REMOVED, "Scam").getOrThrow()
        r.resolveReport(r.observeOpenReports().first().single(), ReportStatus.ACTIONED).getOrThrow()
        assertTrue(r.browseAll().isEmpty()); assertTrue(r.observeOpenReports().first().isEmpty())
        assertEquals(1, r.observeModeratedListings().first().size)
        // A seller edit can never undo moderation.
        r.saveListing(r.observeMyListings("alice").first().single().copy(moderationStatus = ModerationStatus.OK, title = "Layer hens v2")).getOrThrow()
        assertEquals(ModerationStatus.REMOVED, r.observeMyListings("alice").first().single().moderationStatus)
        r.moderateListing(l.id, ModerationStatus.OK, "").getOrThrow()
        assertEquals(1, r.browseAll().size)
    }

    @Test fun onlyTheSellerCanDelete() = runBlocking {
        val r = repo(); val l = r.seed()
        assertTrue(r.deleteListing(l.copy(sellerId = "bob")).isFailure)
        assertTrue(r.deleteListing(l).isSuccess); assertTrue(r.browseAll().isEmpty())
    }
}

class MarketAlertsTest {
    private fun order(status: OrderStatus, seller: String = "alice", buyer: String = "bob") =
        MarketOrder("o1", "l1", "Layer hens", seller, "Alice Farm", buyer, "Bob Buyer", quantity = 2, unit = "bird", unitPriceMinor = 100, totalMinor = 200, currency = "UGX", status = status)

    @Test fun sellerGetsHighPriorityAlertForNewOrder() {
        val a = MarketAlerts.build("farmA", "alice", listOf(order(OrderStatus.REQUESTED)), emptyList(), 1L)
        assertEquals(1, a.size); assertEquals("HIGH", a[0].priority); assertEquals("mkt:order:o1:REQUESTED", a[0].id)
    }

    @Test fun buyerIsToldWhenSellerActs_andNotAboutOwnRequest() {
        assertTrue(MarketAlerts.build("farmB", "bob", listOf(order(OrderStatus.REQUESTED)), emptyList(), 1L).isEmpty())
        val a = MarketAlerts.build("farmB", "bob", listOf(order(OrderStatus.ACCEPTED)), emptyList(), 1L)
        assertEquals(1, a.size); assertTrue(a[0].title.contains("accepted"))
    }

    @Test fun enquiryAndReplyAlertsAreAddressedToTheRightPerson() {
        val e = MarketEnquiry("e1", "l1", "Layer hens", "alice", "bob", "Bob", message = "Delivery?", reply = "Yes", status = EnquiryStatus.OPEN)
        assertEquals(1, MarketAlerts.build("farmA", "alice", emptyList(), listOf(e), 1L).size)
        assertTrue(MarketAlerts.build("farmB", "bob", emptyList(), listOf(e), 1L).isEmpty())
        assertEquals(1, MarketAlerts.build("farmB", "bob", emptyList(), listOf(e.copy(status = EnquiryStatus.REPLIED)), 1L).size)
    }

    @Test fun idsAreStableAcrossEvaluations() {
        val o = listOf(order(OrderStatus.REQUESTED))
        assertEquals(MarketAlerts.build("f", "alice", o, emptyList(), 1L)[0].id, MarketAlerts.build("f", "alice", o, emptyList(), 999L)[0].id)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@OptIn(ExperimentalCoroutinesApi::class)
class MarketplaceViewModelTest {
    @Before fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    private fun vm(repo: MarketplaceRepository) = MarketplaceViewModel(ApplicationProvider.getApplicationContext<Application>()) { repo }

    @Test fun listingsOrdersAndStockFlowThroughTheViewModel() = runBlocking {
        val repo = InMemoryMarketplaceRepository()
        val seller = vm(repo).also { it.setIdentity(ALICE) }
        val buyer = vm(repo).also { it.setIdentity(BOB) }

        seller.saveListing(null, ListingCategory.POULTRY, "Layer hens", "Healthy", 2_500_000L, "UGX", "bird", 6, "Wakiso", "Kasangati", ListingStatus.ACTIVE)
        buyer.search(ListingQuery())
        val listing = withTimeout(5000) { buyer.browse.first { it.items.isNotEmpty() } }.items.single()
        assertEquals("Layer hens", listing.title)

        buyer.order(listing, 99, "")            // more than available
        assertNotNull(withTimeout(5000) { buyer.message.first { it != null } }); buyer.clearMessage()
        assertTrue(repo.observeOrders("bob").first().isEmpty())

        buyer.order(listing, 6, "Ntinda")
        val order = withTimeout(5000) { seller.orders.first { it.isNotEmpty() } }.single()
        assertEquals(OrderStatus.REQUESTED, order.status)

        seller.updateOrder(order, OrderStatus.ACCEPTED)
        val accepted = withTimeout(5000) { buyer.orders.first { it.firstOrNull()?.status == OrderStatus.ACCEPTED } }.single()
        assertEquals("+256700000001", accepted.sellerContact)
        assertEquals(0, withTimeout(5000) { seller.myListings.first { it.firstOrNull()?.quantity == 0 } }.single().quantity)
    }

    @Test fun signedOutUserGetsGuidanceInsteadOfActing() = runBlocking {
        val v = vm(InMemoryMarketplaceRepository())
        v.deleteListing(listing())
        assertEquals("Sign in to use the marketplace.", withTimeout(5000) { v.message.first { it != null } })
    }

    @Test fun moderationTabDataIsEmptyForNonModerators() = runBlocking {
        val repo = InMemoryMarketplaceRepository(setOf("mod"))
        repo.saveListing(listing(id = "")).getOrThrow()
        val normal = vm(repo).also { it.setIdentity(BOB) }
        assertFalse(withTimeout(5000) { normal.isModerator.first() })
        assertTrue(normal.openReports.first().isEmpty())
    }

    @Test fun unavailableWhenBackendCannotBeCreated() {
        val v = MarketplaceViewModel(ApplicationProvider.getApplicationContext<Application>()) { error("Firebase not configured") }
        assertFalse(v.isAvailable)
    }
}
