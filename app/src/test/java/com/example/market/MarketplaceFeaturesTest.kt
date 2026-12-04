package com.example.market

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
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
import java.math.BigDecimal

private val SELLER = MarketIdentity("alice", "Alice Farm", "farmA", "Wakiso", "Kasangati", "UGX", "+256700000001")
private val BUYER = MarketIdentity("bob", "Bob Buyer", "farmB", "Kampala", "Ntinda", "KES", "+256700000002")
private val GUEST = MarketIdentity("guest1", "Guest", "farmG", "Kampala", "", "UGX", "", isGuest = true)

private fun draft(title: String = "Layer hens", category: ListingCategory = ListingCategory.POULTRY, district: String = "Wakiso", seller: String = "alice", qty: Int = 10) =
    MarketListing("", seller, "Alice Farm", "farmA", category, title, "Healthy birds", 2_500_000L, "UGX", "bird", qty, district)

class MarketSearchTest {
    @Test fun tokensArePrefixesOfTitleCategorySellerAndPlace() {
        val t = MarketSearch.tokensFor("Layer hens", ListingCategory.POULTRY, "Alice Farm", "Wakiso", "Kasangati")
        assertTrue("lay" in t); assertTrue("layer" in t); assertTrue("hens" in t); assertTrue("poultry" in t)
        assertTrue("alice" in t); assertTrue("wak" in t); assertTrue("kasang" in t)
        assertFalse("l" in t)                                  // single letters are not indexed
        assertTrue(t.size <= MarketSearch.MAX_TOKENS)
        assertEquals(t.size, t.toSet().size)
    }

    @Test fun tokenListIsAlwaysBounded() {
        val long = (0 until 60).joinToString(" ") { i -> "${'a' + i % 26}${'a' + i / 26}qrstuvwxyz" }
        assertEquals(MarketSearch.MAX_TOKENS, MarketSearch.tokensFor(long, ListingCategory.CROPS, "S", "D", "L").size)
    }

    @Test fun serverTermIsTheLongestWordTruncated() {
        assertEquals("hens", MarketSearch.serverTerm("my hens"))
        assertEquals("kienyeji", MarketSearch.serverTerm("kienyeji"))
        assertNull(MarketSearch.serverTerm("a"))
        assertNull(MarketSearch.serverTerm("   "))
        assertEquals(10, MarketSearch.serverTerm("supercalifragilistic")!!.length)
    }

    @Test fun districtsAreStoredInOneCanonicalForm() {
        assertEquals("Wakiso", MarketSearch.normalizeDistrict("  wakiso "))
        assertEquals("Kampala Central", MarketSearch.normalizeDistrict("KAMPALA   central"))
    }

    @Test fun viewersDistrictFloatsToTheTopOfLoadedResults() {
        val a = draft(district = "Mbarara").copy(id = "a", createdAt = 9)
        val b = draft(district = "Wakiso").copy(id = "b", createdAt = 1)
        assertEquals(listOf("b", "a"), MarketSearch.order(listOf(a, b), "wakiso").map { it.id })
        assertEquals(listOf("a", "b"), MarketSearch.order(listOf(b, a), "").map { it.id })
    }

    @Test fun repositorySearchFiltersAndPages() = runBlocking {
        var t = 0L
        val r = InMemoryMarketplaceRepository { ++t }
        (1..7).forEach { r.saveListing(draft("Layer hens $it")).getOrThrow() }
        r.saveListing(draft("Maize flour", ListingCategory.CROPS, "mbarara")).getOrThrow()
        r.saveListing(draft("Paused hens").copy(status = ListingStatus.PAUSED)).getOrThrow()

        val first = r.searchListings(ListingQuery(), null, 3).getOrThrow()
        assertEquals(3, first.items.size); assertNotNull(first.next)
        assertEquals("Maize flour", first.items.first().title)     // newest first
        val seen = mutableListOf<String>(); var page = first
        while (true) { seen += page.items.map { it.id }; page = r.searchListings(ListingQuery(), page.next ?: break, 3).getOrThrow() }
        assertEquals(8, seen.size); assertEquals(8, seen.toSet().size)  // paused listing never shown

        assertEquals(7, r.searchListings(ListingQuery("hens"), null, 30).getOrThrow().items.size)
        assertEquals(1, r.searchListings(ListingQuery("layer hens 3"), null, 30).getOrThrow().items.size)
        assertEquals(1, r.searchListings(ListingQuery(category = ListingCategory.CROPS), null, 30).getOrThrow().items.size)
        assertEquals(1, r.searchListings(ListingQuery(district = "MBARARA"), null, 30).getOrThrow().items.size)
        assertTrue(r.searchListings(ListingQuery("zebra"), null, 30).getOrThrow().items.isEmpty())
        assertNull(r.searchListings(ListingQuery("hens"), null, 30).getOrThrow().next)
    }
}

class CurrencyConverterTest {
    @Test fun convertsMinorUnitsWithRounding() {
        assertEquals(37_000L, CurrencyConverter.convertMinor(10_000_000L, BigDecimal("0.0037")))
        assertEquals(3L, CurrencyConverter.convertMinor(5L, BigDecimal("0.5")))      // 2.5 rounds half up
        assertEquals(10_000_000L, CurrencyConverter.convertMinor(10_000_000L, BigDecimal.ONE))
    }

    @Test fun rateParsingRejectsNonsense() {
        assertEquals(BigDecimal("3750.5"), CurrencyConverter.parseRate(" 3,750.5 "))
        assertNull(CurrencyConverter.parseRate("0")); assertNull(CurrencyConverter.parseRate("-2"))
        assertNull(CurrencyConverter.parseRate("abc")); assertNull(CurrencyConverter.parseRate(""))
        assertNull(CurrencyConverter.parseRate("99999999999"))
    }

    @Test fun suggestsSavedRateOrItsInverse() {
        val s = InMemoryRateStore()
        assertNull(CurrencyConverter.suggest(s, "USD", "UGX"))
        assertEquals(BigDecimal.ONE, CurrencyConverter.suggest(s, "UGX", "UGX"))
        s.put("USD", "UGX", BigDecimal("3700"))
        assertEquals(BigDecimal("3700"), CurrencyConverter.suggest(s, "USD", "UGX"))
        assertEquals(0, BigDecimal("0.0002702703").compareTo(CurrencyConverter.suggest(s, "UGX", "USD")!!))
    }

    @Test fun overflowIsReportedNotWrapped() {
        assertThrows(ArithmeticException::class.java) { CurrencyConverter.convertMinor(Long.MAX_VALUE, BigDecimal("1000")) }
    }
}

class PaymentTrackingTest {
    @Test fun paymentTransitionsMirrorTheFirestoreRules() {
        val acc = OrderStatus.ACCEPTED
        assertTrue(MarketRules.canChangePayment(acc, PaymentStatus.UNPAID, PaymentStatus.BUYER_MARKED_PAID, false))
        assertFalse(MarketRules.canChangePayment(acc, PaymentStatus.UNPAID, PaymentStatus.SELLER_CONFIRMED, false))
        assertFalse(MarketRules.canChangePayment(acc, PaymentStatus.UNPAID, PaymentStatus.BUYER_MARKED_PAID, true))
        assertTrue(MarketRules.canChangePayment(acc, PaymentStatus.BUYER_MARKED_PAID, PaymentStatus.SELLER_CONFIRMED, true))
        assertTrue("cash on delivery", MarketRules.canChangePayment(OrderStatus.DELIVERED, PaymentStatus.UNPAID, PaymentStatus.SELLER_CONFIRMED, true))
        assertTrue(MarketRules.canChangePayment(acc, PaymentStatus.BUYER_MARKED_PAID, PaymentStatus.UNPAID, true))
        assertFalse(MarketRules.canChangePayment(acc, PaymentStatus.SELLER_CONFIRMED, PaymentStatus.UNPAID, true))
        assertFalse("buyer cannot undo", MarketRules.canChangePayment(acc, PaymentStatus.BUYER_MARKED_PAID, PaymentStatus.UNPAID, false))
        assertFalse("not before acceptance", MarketRules.canChangePayment(OrderStatus.REQUESTED, PaymentStatus.UNPAID, PaymentStatus.BUYER_MARKED_PAID, false))
        assertFalse(MarketRules.canChangePayment(OrderStatus.DECLINED, PaymentStatus.UNPAID, PaymentStatus.BUYER_MARKED_PAID, false))
    }

    private suspend fun acceptedOrder(r: InMemoryMarketplaceRepository): MarketOrder {
        r.saveListing(draft()).getOrThrow()
        val l = r.observeMyListings("alice").first().single()
        r.placeOrder(l, BUYER, 2, "", PaymentMethod.MOBILE_MONEY).getOrThrow()
        val o = r.observeOrders("bob").first().single()
        assertEquals(PaymentMethod.MOBILE_MONEY, o.paymentMethod); assertEquals(PaymentStatus.UNPAID, o.paymentStatus)
        r.updateOrderStatus(o, OrderStatus.ACCEPTED, "alice", payoutInfo = "MoMo 0772 123 456").getOrThrow()
        return r.observeOrders("bob").first().single()
    }

    @Test fun buyerReportsSellerConfirms() = runBlocking {
        val r = InMemoryMarketplaceRepository(); val o = acceptedOrder(r)
        assertEquals("MoMo 0772 123 456", o.payoutInfo)
        assertTrue("seller cannot claim buyer paid", r.updatePayment(o, "alice", PaymentStatus.BUYER_MARKED_PAID).isFailure)
        assertTrue("outsider rejected", r.updatePayment(o, "carol", PaymentStatus.BUYER_MARKED_PAID).isFailure)
        r.updatePayment(o, "bob", PaymentStatus.BUYER_MARKED_PAID, PaymentMethod.MOBILE_MONEY, " MP123 ").getOrThrow()
        val paid = r.observeOrders("alice").first().single()
        assertEquals(PaymentStatus.BUYER_MARKED_PAID, paid.paymentStatus); assertEquals("MP123", paid.paymentRef)
        assertTrue("buyer cannot self-confirm", r.updatePayment(paid, "bob", PaymentStatus.SELLER_CONFIRMED).isFailure)
        r.updatePayment(paid, "alice", PaymentStatus.SELLER_CONFIRMED).getOrThrow()
        assertEquals(PaymentStatus.SELLER_CONFIRMED, r.observeOrders("bob").first().single().paymentStatus)
        assertTrue("final", r.updatePayment(paid, "alice", PaymentStatus.UNPAID).isFailure)
    }

    @Test fun sellerCanDisputeAndEditPayoutOnly() = runBlocking {
        val r = InMemoryMarketplaceRepository(); val o = acceptedOrder(r)
        r.updatePayment(o, "bob", PaymentStatus.BUYER_MARKED_PAID, ref = "X").getOrThrow()
        r.updatePayment(o, "alice", PaymentStatus.UNPAID).getOrThrow()
        assertEquals(PaymentStatus.UNPAID, r.observeOrders("bob").first().single().paymentStatus)
        r.updatePayment(o, "alice", null, payoutInfo = "Bank 001").getOrThrow()
        assertEquals("Bank 001", r.observeOrders("bob").first().single().payoutInfo)
        assertTrue("buyer cannot set payout details", r.updatePayment(o, "bob", null, payoutInfo = "mine").let { it.isFailure })
    }

    @Test fun paymentAlertsGoToTheRightSide() {
        val base = MarketOrder("o1", "l1", "Hens", "alice", "Alice", "bob", "Bob", quantity = 1, unit = "bird", unitPriceMinor = 1, totalMinor = 1, currency = "UGX", status = OrderStatus.ACCEPTED)
        val reported = base.copy(paymentStatus = PaymentStatus.BUYER_MARKED_PAID)
        assertTrue(MarketAlerts.build("f", "alice", listOf(reported), emptyList(), 1L).any { it.id == "mkt:pay:o1:BUYER_MARKED_PAID" })
        assertTrue(MarketAlerts.build("f", "bob", listOf(reported), emptyList(), 1L).none { it.id.startsWith("mkt:pay:") })
        val confirmed = base.copy(paymentStatus = PaymentStatus.SELLER_CONFIRMED)
        assertTrue(MarketAlerts.build("f", "bob", listOf(confirmed), emptyList(), 1L).any { it.id == "mkt:pay:o1:SELLER_CONFIRMED" })
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@OptIn(ExperimentalCoroutinesApi::class)
class MarketplacePhotosAndGuestTest {
    @Before fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    private fun vm(repo: MarketplaceRepository) = MarketplaceViewModel(ApplicationProvider.getApplicationContext<Application>()) { repo }
    private val jpeg = ByteArray(1000) { it.toByte() }

    private fun MarketplaceViewModel.publish(photos: List<ByteArray>, kept: List<String> = emptyList(), existing: MarketListing? = null, title: String = "Layer hens") =
        saveListing(existing, ListingCategory.POULTRY, title, "d", 2_500_000L, "UGX", "bird", 5, "wakiso", "", ListingStatus.ACTIVE, kept, photos)

    @Test fun photosAreUploadedAndStoredOnTheListing() = runBlocking {
        val repo = InMemoryMarketplaceRepository(); val v = vm(repo).also { it.setIdentity(SELLER) }
        v.publish(listOf(jpeg, jpeg))
        val l = withTimeout(5000) { v.myListings.first { it.isNotEmpty() } }.single()
        assertEquals(2, l.photoUrls.size)
        assertTrue(l.photoUrls.all { it.startsWith("memory://alice/${l.id}/") && it in repo.storedPhotos })
        assertEquals("Wakiso", l.district)                        // district stored canonically
    }

    @Test fun tooManyPhotosAreRejectedBeforeAnythingIsUploaded() = runBlocking {
        val repo = InMemoryMarketplaceRepository(); val v = vm(repo).also { it.setIdentity(SELLER) }
        v.publish(List(6) { jpeg })
        assertTrue(withTimeout(5000) { v.message.first { it != null } }!!.contains("At most"))
        assertTrue(repo.storedPhotos.isEmpty()); assertTrue(repo.observeMyListings("alice").first().isEmpty())
    }

    @Test fun failedUploadSavesNothingAndLeavesNoOrphans() = runBlocking {
        val repo = InMemoryMarketplaceRepository(); val v = vm(repo).also { it.setIdentity(SELLER) }
        repo.failUploads = true
        v.publish(listOf(jpeg))
        assertNotNull(withTimeout(5000) { v.message.first { it != null } })
        assertTrue(repo.observeMyListings("alice").first().isEmpty()); assertTrue(repo.storedPhotos.isEmpty())
    }

    @Test fun failedSaveRemovesJustUploadedPhotos() = runBlocking {
        val repo = InMemoryMarketplaceRepository(); val v = vm(repo).also { it.setIdentity(SELLER) }
        repo.failSaves = true
        v.publish(listOf(jpeg, jpeg))
        assertNotNull(withTimeout(5000) { v.message.first { it != null } })
        assertTrue("uploaded files are cleaned up when the listing cannot be saved", repo.storedPhotos.isEmpty())
        assertTrue(repo.observeMyListings("alice").first().isEmpty())
    }

    @Test fun editingKeepsChosenPhotosAndDeletesDroppedOnesAfterSaving() = runBlocking {
        val repo = InMemoryMarketplaceRepository(); val v = vm(repo).also { it.setIdentity(SELLER) }
        v.publish(listOf(jpeg, jpeg)); v.clearMessage()
        val l = withTimeout(5000) { v.myListings.first { it.isNotEmpty() } }.single()
        val (keep, drop) = l.photoUrls
        v.publish(listOf(jpeg), kept = listOf(keep), existing = l, title = "Layer hens v2")
        val updated = withTimeout(5000) { v.myListings.first { it.firstOrNull()?.title == "Layer hens v2" } }.single()
        assertEquals(2, updated.photoUrls.size); assertTrue(keep in updated.photoUrls); assertFalse(drop in updated.photoUrls)
        assertTrue(keep in repo.storedPhotos); assertFalse("dropped photo is removed from storage", drop in repo.storedPhotos)
        assertEquals(2, repo.storedPhotos.size)
    }

    @Test fun deletingAListingDeletesItsPhotos() = runBlocking {
        val repo = InMemoryMarketplaceRepository(); val v = vm(repo).also { it.setIdentity(SELLER) }
        v.publish(listOf(jpeg))
        val l = withTimeout(5000) { v.myListings.first { it.isNotEmpty() } }.single()
        v.deleteListing(l)
        withTimeout(5000) { v.myListings.first { it.isEmpty() } }
        assertTrue(repo.storedPhotos.isEmpty())
    }

    @Test fun guestsCanSearchButNotTrade() = runBlocking {
        val repo = InMemoryMarketplaceRepository(); repo.saveListing(draft()).getOrThrow()
        val g = vm(repo).also { it.setIdentity(GUEST) }
        g.search(ListingQuery("hens"))
        val l = withTimeout(5000) { g.browse.first { !it.loading && it.items.isNotEmpty() } }.items.single()
        g.order(l, 1, ""); assertTrue(withTimeout(5000) { g.message.first { it != null } }!!.contains("guest")); g.clearMessage()
        g.enquire(l, "hello"); assertNotNull(withTimeout(5000) { g.message.first { it != null } }); g.clearMessage()
        g.publish(listOf(jpeg)); assertNotNull(withTimeout(5000) { g.message.first { it != null } })
        assertTrue(repo.observeOrders("guest1").first().isEmpty()); assertTrue(repo.observeEnquiries("guest1").first().isEmpty())
        assertTrue(repo.storedPhotos.isEmpty())
        assertTrue("guests get no private data", g.orders.first().isEmpty() && g.enquiries.first().isEmpty())
    }

    @Test fun searchPagesAndIgnoresStaleResponses() = runBlocking {
        val repo = InMemoryMarketplaceRepository()
        (1..40).forEach { repo.saveListing(draft("Hens batch $it")).getOrThrow() }
        val v = vm(repo).also { it.setIdentity(BUYER) }
        v.search(ListingQuery())
        val first = withTimeout(5000) { v.browse.first { !it.loading && it.items.isNotEmpty() } }
        assertEquals(30, first.items.size); assertFalse(first.endReached)
        v.loadMore()
        val all = withTimeout(5000) { v.browse.first { !it.loading && it.endReached } }
        assertEquals(40, all.items.size); assertEquals(40, all.items.map { it.id }.toSet().size)
        v.search(ListingQuery("batch 37"))
        assertEquals(1, withTimeout(5000) { v.browse.first { !it.loading && it.query.text == "batch 37" } }.items.size)
    }

    @Test fun orderRecordsTheChosenPaymentMethod() = runBlocking {
        val repo = InMemoryMarketplaceRepository(); repo.saveListing(draft()).getOrThrow()
        val l = repo.observeMyListings("alice").first().single()
        val v = vm(repo).also { it.setIdentity(BUYER) }
        v.order(l, 1, "note", PaymentMethod.BANK_TRANSFER)
        assertEquals(PaymentMethod.BANK_TRANSFER, withTimeout(5000) { v.orders.first { it.isNotEmpty() } }.single().paymentMethod)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImageCompressorTest {
    @Test fun sampleSizeKeepsLongestSideAtOrAboveTarget() {
        assertEquals(1, ImageCompressor.sampleSize(1000, 800)); assertEquals(1, ImageCompressor.sampleSize(1280, 960))
        assertEquals(2, ImageCompressor.sampleSize(4000, 3000)); assertEquals(4, ImageCompressor.sampleSize(5200, 3900))
        assertEquals(1, ImageCompressor.sampleSize(2559, 100))
    }

    @Test fun targetSizeCapsLongestEdgeAndNeverUpscales() {
        assertEquals(640 to 480, ImageCompressor.targetSize(640, 480))
        assertEquals(1280 to 960, ImageCompressor.targetSize(4000, 3000))
        assertEquals(960 to 1280, ImageCompressor.targetSize(3000, 4000))
        assertEquals(1280 to 1, ImageCompressor.targetSize(100_000, 10))
    }

    @Test fun encodedPhotoIsASmallValidJpeg() {
        val bmp = Bitmap.createBitmap(3000, 2000, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(200, 120, 40)) }
        val bytes = ImageCompressor.encode(bmp)
        assertTrue(bytes.size in 1..ImageCompressor.MAX_BYTES)
        assertEquals(0xFF.toByte(), bytes[0]); assertEquals(0xD8.toByte(), bytes[1])          // JPEG magic
        val decoded = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertEquals(ImageCompressor.MAX_EDGE, maxOf(decoded.width, decoded.height))
    }

    @Test fun rotationSwapsDimensions() {
        val bmp = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GREEN) }
        val decoded = ImageCompressor.encode(bmp, 90f).let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) }
        assertEquals(200, decoded.width); assertEquals(400, decoded.height)
    }

    @Test fun unreadableUrisFailCleanly() {
        val resolver = ApplicationProvider.getApplicationContext<Application>().contentResolver
        assertTrue(ImageCompressor.compress(resolver, android.net.Uri.parse("file:///nonexistent/dir/photo.jpg")).isFailure)
    }
}
