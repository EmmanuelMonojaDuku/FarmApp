package com.example.market

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cloud.GoogleSignInButton
import com.example.data.model.MoneyMath
import com.example.ui.components.EmptyStateView
import com.example.ui.platform.*
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun money(minor: Long, currency: String) = MoneyMath.formatMinor(minor, currency)
private fun day(t: Long) = if (t == 0L) "just now" else SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(t))
private val CURRENCIES = listOf("UGX", "KES", "TZS", "USD")

/** Reference codes used to link Finance transactions back to marketplace orders. */
fun saleReference(orderId: String) = "MKT-$orderId"
fun purchaseReference(orderId: String) = "MKTB-$orderId"

/**
 * Marketplace module. Anyone can browse as a guest (anonymous session, read-only); listing, enquiring, ordering and
 * reporting need a Google-signed-in user because those records are shared across farms and tied to a real account.
 */
@Composable
fun MarketplaceScreen(
    vm: MarketplaceViewModel,
    identity: MarketIdentity?,
    recordedRefs: Set<String>,
    farmCurrency: String,
    rateStore: RateStore,
    onRecordInFinance: (order: MarketOrder, amountMinor: Long, note: String, asSale: Boolean) -> Unit,
    onContinueAsGuest: () -> Unit,
    onGoogleSignedIn: (FirebaseUser) -> Unit
) {
    if (!vm.isAvailable) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader("Marketplace", "Buy and sell livestock, produce and farm inputs")
            Box(Modifier.padding(16.dp)) {
                EmptyStateView(
                    title = "Marketplace unavailable",
                    description = "Cloud services are not configured in this build (google-services.json is missing).",
                    icon = Icons.Default.Storefront
                )
            }
        }
        return
    }
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.clearMessage() } }

    if (identity == null) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                ScreenHeader("Marketplace", "Buy and sell livestock, produce and farm inputs")
                SignInOptions(
                    intro = "Listings are shared between farms. Browse as a guest without an account, or sign in with Google to sell, enquire and order.",
                    onContinueAsGuest = onContinueAsGuest, onGoogleSignedIn = onGoogleSignedIn, onError = vm::notify
                )
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(12.dp))
        }
        return
    }

    val mine by vm.myListings.collectAsStateWithLifecycle()
    val enquiries by vm.enquiries.collectAsStateWithLifecycle()
    val orders by vm.orders.collectAsStateWithLifecycle()
    val isModerator by vm.isModerator.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val loadError by vm.loadError.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            loadError?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall) }
            if (identity.isGuest) {
                SignInOptions(
                    intro = "You are browsing as a guest. Sign in with Google to list items, enquire, order or report.",
                    onContinueAsGuest = null, onGoogleSignedIn = onGoogleSignedIn, onError = vm::notify
                )
                BrowseTab(identity, vm)
            } else {
                val pendingSelling = orders.count { it.sellerId == identity.uid && it.status == OrderStatus.REQUESTED }
                val openEnquiries = enquiries.count { it.sellerId == identity.uid && it.status == EnquiryStatus.OPEN }
                val tabs = buildList {
                    add("Browse"); add("My listings")
                    add(if (openEnquiries > 0) "Enquiries ($openEnquiries)" else "Enquiries")
                    add(if (pendingSelling > 0) "Orders ($pendingSelling)" else "Orders")
                    if (isModerator) add("Moderation")
                }
                SubNav(tabs) { _, label ->
                    when {
                        label == "Browse" -> BrowseTab(identity, vm)
                        label == "My listings" -> MyListingsTab(mine, identity, farmCurrency, vm)
                        label.startsWith("Enquiries") -> EnquiriesTab(enquiries, identity, vm)
                        label.startsWith("Orders") -> OrdersTab(orders, identity, recordedRefs, farmCurrency, vm, rateStore, onRecordInFinance)
                        else -> ModerationTab(vm)
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(12.dp))
    }
}

@Composable
private fun SignInOptions(
    intro: String, onContinueAsGuest: (() -> Unit)?, onGoogleSignedIn: (FirebaseUser) -> Unit, onError: (String) -> Unit
) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(intro, style = MaterialTheme.typography.bodyMedium)
            GoogleSignInButton(label = "Sign in with Google to trade", testTagName = "market_google_sign_in", onAuthSuccess = onGoogleSignedIn, onAuthError = onError)
            if (onContinueAsGuest != null) OutlinedButton(onClick = onContinueAsGuest, Modifier.fillMaxWidth()) { Text("Browse as a guest") }
        }
    }
}

// ───────────────────────────── Browse ─────────────────────────────

@Composable
private fun BrowseTab(me: MarketIdentity, vm: MarketplaceViewModel) {
    val state by vm.browse.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var category by remember { mutableStateOf<ListingCategory?>(null) }
    var district by remember { mutableStateOf<String?>(null) }
    var enquiring by remember { mutableStateOf<MarketListing?>(null) }
    var ordering by remember { mutableStateOf<MarketListing?>(null) }
    var reporting by remember { mutableStateOf<MarketListing?>(null) }
    var viewer by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }
    var knownDistricts by remember { mutableStateOf(listOfNotNull(MarketSearch.normalizeDistrict(me.district).takeIf { it.isNotBlank() })) }

    // Server-side search: the query runs against the marketplace index in pages, not over a list held on the phone.
    LaunchedEffect(query, category, district, me.uid) {
        if (query.isNotBlank()) delay(350)
        vm.search(ListingQuery(query.trim(), category, district))
    }
    LaunchedEffect(state.items) {
        knownDistricts = (knownDistricts + MarketRules.districts(state.items)).distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
    }
    val shown = remember(state.items, me.district) { MarketSearch.order(state.items, me.district) }
    val listState = rememberLazyListState()
    LaunchedEffect(listState, shown.size) {
        snapshotFlow { (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= shown.size - 3 }
            .distinctUntilChanged().collect { nearEnd -> if (nearEnd) vm.loadMore() }
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(query, { query = it }, label = { Text("Search products, sellers, places") }, singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, null) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = category == null, onClick = { category = null }, label = { Text("All") })
            ListingCategory.entries.forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) }) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = district == null, onClick = { district = null }, label = { Text("All districts") })
            knownDistricts.forEach { d ->
                FilterChip(selected = district.equals(d, true), onClick = { district = d },
                    label = { Text(if (d.equals(me.district, true)) "$d (near you)" else d) })
            }
        }
        if (state.loading && shown.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (shown.isEmpty()) {
            Box(Modifier.padding(16.dp)) {
                if (state.error != null) EmptyStateView("Could not load listings", state.error ?: "", Icons.Default.Storefront, "Retry", vm::refreshBrowse)
                else EmptyStateView(
                    title = if (query.isBlank() && category == null && district == null) "No listings yet" else "No matches",
                    description = if (query.isBlank() && category == null && district == null) "Be the first to list something from the My listings tab." else "Try a different search, category or district.",
                    icon = Icons.Default.Storefront
                )
            }
        } else {
            LazyColumn(state = listState, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shown, key = { it.id }) { l ->
                    val own = l.sellerId == me.uid
                    InfoCard(
                        title = l.title,
                        detail = "${money(l.priceMinor, l.currency)} per ${l.unit} • ${l.quantity} available\n${l.category.label} • ${l.district}" +
                            (if (l.locationText.isNotBlank()) ", ${l.locationText}" else "") + "\nSold by ${l.sellerName} • listed ${day(l.createdAt)}" +
                            (if (l.description.isNotBlank()) "\n${l.description}" else ""),
                        trailing = if (l.district.equals(me.district, true)) "Near you" else null,
                        media = { PhotoStrip(l.photoUrls, onOpen = { i -> viewer = l.photoUrls to i }) }
                    ) {
                        if (own) Text("Your listing", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
                        else if (me.isGuest) TextButton(onClick = { vm.notify("Sign in with Google (above) to enquire, order or report.") }) { Text("Sign in to enquire or order") }
                        else {
                            TextButton(onClick = { enquiring = l }) { Text("Enquire") }
                            Button(onClick = { ordering = l }) { Text("Order") }
                            TextButton(onClick = { reporting = l }) { Text("Report") }
                        }
                    }
                }
                item {
                    when {
                        state.loading -> Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(24.dp)) }
                        state.error != null -> TextButton(onClick = vm::loadMore) { Text("Could not load more. Tap to retry") }
                        state.endReached -> Text("That's everything for now", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(8.dp))
                    }
                }
            }
        }
    }

    viewer?.let { (urls, i) -> PhotoViewer(urls, i) { viewer = null } }
    enquiring?.let { l ->
        FormDialog("Ask ${l.sellerName}", listOf(Field("msg", "Your question", required = true, multiline = true)), "Send", { enquiring = null }) { v -> vm.enquire(l, v["msg"]!!); enquiring = null }
    }
    ordering?.let { l ->
        FormDialog("Order: ${l.title}", listOf(
            Field("qty", "Quantity (${l.unit}, max ${l.quantity})", FieldKind.NUMBER, required = true, initial = "1"),
            Field("pay", "How will you pay the seller?", FieldKind.CHOICE, options = PaymentMethod.entries.map { it.label }, initial = PaymentMethod.CASH.label),
            Field("note", "Delivery note / location", multiline = true)
        ), "Request order", { ordering = null }, extra = {
            Text("ShambaHub does not take payments. You pay the seller directly, then mark the order as paid here.", style = MaterialTheme.typography.bodySmall)
        }) { v ->
            val qty = v["qty"]!!.toDouble()
            val method = PaymentMethod.entries.first { it.label == v["pay"] }
            if (qty % 1.0 != 0.0) vm.notify("Quantity must be a whole number") else vm.order(l, qty.toInt(), v["note"].orEmpty(), method)
            ordering = null
        }
    }
    reporting?.let { l ->
        FormDialog("Report listing", listOf(Field("reason", "What is wrong with it?", required = true, multiline = true)), "Report", { reporting = null }) { v -> vm.report(l, v["reason"]!!); reporting = null }
    }
}

// ───────────────────────────── My listings ─────────────────────────────

@Composable
private fun MyListingsTab(mine: List<MarketListing>, me: MarketIdentity, farmCurrency: String, vm: MarketplaceViewModel) {
    var editing by remember { mutableStateOf<MarketListing?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<MarketListing?>(null) }
    var viewer by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("My listings", "${mine.count { it.isBuyable }} live • ${mine.size} total", "New listing") { creating = true }
        if (mine.isEmpty()) {
            Box(Modifier.padding(16.dp)) { EmptyStateView("Nothing listed yet", "Publish birds, animals, produce or inputs so buyers in other farms can find you. Listings with photos get noticed.", Icons.Default.Sell) }
        } else {
            LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(mine, key = { it.id }) { l ->
                    InfoCard(
                        title = l.title,
                        detail = "${money(l.priceMinor, l.currency)} per ${l.unit} • ${l.quantity} left • ${l.district}\n${l.category.label}" +
                            (if (l.moderationStatus != ModerationStatus.OK) "\nModeration: ${l.moderationStatus.name}${if (l.moderationNote.isNotBlank()) " – ${l.moderationNote}" else ""}" else ""),
                        trailing = if (l.moderationStatus == ModerationStatus.REMOVED) "Removed" else l.status.label,
                        highlight = l.moderationStatus != ModerationStatus.OK,
                        media = { PhotoStrip(l.photoUrls, onOpen = { i -> viewer = l.photoUrls to i }) }
                    ) {
                        TextButton(onClick = { editing = l }) { Text("Edit") }
                        when (l.status) {
                            ListingStatus.ACTIVE -> TextButton(onClick = { vm.setListingStatus(l, ListingStatus.PAUSED) }) { Text("Pause") }
                            ListingStatus.PAUSED -> TextButton(onClick = { vm.setListingStatus(l, ListingStatus.ACTIVE) }) { Text("Resume") }
                            ListingStatus.SOLD_OUT -> {}
                        }
                        TextButton(onClick = { deleting = l }) { Text("Delete") }
                    }
                }
            }
        }
    }
    viewer?.let { (urls, i) -> PhotoViewer(urls, i) { viewer = null } }
    if (creating || editing != null) {
        val e = editing
        val kept = remember(e?.id) { mutableStateListOf<String>().apply { addAll(e?.photoUrls.orEmpty()) } }
        val added = remember(e?.id) { mutableStateListOf<ByteArray>() }
        FormDialog(if (e == null) "New listing" else "Edit listing", listOf(
            Field("title", "Title", required = true, initial = e?.title.orEmpty()),
            Field("category", "Category", FieldKind.CHOICE, options = ListingCategory.entries.map { it.label }, initial = e?.category?.label ?: ListingCategory.POULTRY.label),
            Field("desc", "Description", multiline = true, initial = e?.description.orEmpty()),
            Field("price", "Price per unit", FieldKind.MONEY, required = true, initial = e?.let { MoneyMath.toMajorString(it.priceMinor) }.orEmpty()),
            Field("currency", "Currency", FieldKind.CHOICE, options = CURRENCIES, initial = e?.currency ?: farmCurrency.takeIf { it in CURRENCIES } ?: "UGX"),
            Field("unit", "Unit (bird, kg, bag, head…)", required = true, initial = e?.unit.orEmpty()),
            Field("qty", "Quantity available", FieldKind.NUMBER, required = true, initial = e?.quantity?.toString().orEmpty()),
            Field("district", "District", required = true, initial = e?.district ?: me.district),
            Field("place", "Town / village", initial = e?.locationText ?: me.location)
        ) + (if (e != null) listOf(Field("status", "Status", FieldKind.CHOICE, options = ListingStatus.entries.map { it.label }, initial = e.status.label)) else emptyList()),
            "Publish".takeIf { e == null } ?: "Save", { creating = false; editing = null },
            extra = {
                PhotoEditor(kept, added, onRemoveKept = { kept.remove(it) }, onRemoveAdded = { added.remove(it) }) { uris ->
                    vm.preparePhotos(uris) { ready -> added.addAll(ready.take((MarketListing.MAX_PHOTOS - kept.size - added.size).coerceAtLeast(0))) }
                }
            }) { v ->
            val qty = v["qty"]!!.toDouble()
            vm.saveListing(
                e, ListingCategory.entries.first { it.label == v["category"] }, v["title"]!!, v["desc"].orEmpty(),
                MoneyMath.parseToMinorUnits(v["price"]!!) ?: -1L, v["currency"]!!, v["unit"]!!, if (qty % 1.0 == 0.0) qty.toInt() else -1,
                v["district"]!!, v["place"].orEmpty(), v["status"]?.let { s -> ListingStatus.entries.first { it.label == s } } ?: e?.status ?: ListingStatus.ACTIVE,
                keptPhotos = kept.toList(), newPhotos = added.toList()
            )
            creating = false; editing = null
        }
    }
    deleting?.let { l ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Delete listing?") }, text = { Text("\"${l.title}\" and its photos will be removed for everyone. Existing orders are not affected.") },
            confirmButton = { Button(onClick = { vm.deleteListing(l); deleting = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } })
    }
}

// ───────────────────────────── Enquiries ─────────────────────────────

@Composable
private fun EnquiriesTab(all: List<MarketEnquiry>, me: MarketIdentity, vm: MarketplaceViewModel) {
    var replying by remember { mutableStateOf<MarketEnquiry?>(null) }
    val received = all.filter { it.sellerId == me.uid }
    val sent = all.filter { it.buyerId == me.uid }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Enquiries", "${received.count { it.status == EnquiryStatus.OPEN }} awaiting your reply")
        if (all.isEmpty()) {
            Box(Modifier.padding(16.dp)) { EmptyStateView("No enquiries yet", "Questions from buyers, and the ones you send, appear here.", Icons.Default.QuestionAnswer) }
        } else {
            LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (received.isNotEmpty()) item { Text("Received", style = MaterialTheme.typography.titleSmall) }
                items(received, key = { "r${it.id}" }) { e ->
                    InfoCard(e.listingTitle, "${e.buyerName}${if (e.buyerContact.isNotBlank()) " (${e.buyerContact})" else ""} • ${day(e.createdAt)}\n“${e.message}”" +
                        (if (e.reply.isNotBlank()) "\nYou: ${e.reply}" else ""), e.status.name, highlight = e.status == EnquiryStatus.OPEN) {
                        if (e.status != EnquiryStatus.CLOSED) TextButton(onClick = { replying = e }) { Text(if (e.status == EnquiryStatus.OPEN) "Reply" else "Reply again") }
                        if (e.status != EnquiryStatus.CLOSED) TextButton(onClick = { vm.closeEnquiry(e) }) { Text("Close") }
                    }
                }
                if (sent.isNotEmpty()) item { Text("Sent", style = MaterialTheme.typography.titleSmall) }
                items(sent, key = { "s${it.id}" }) { e ->
                    InfoCard(e.listingTitle, "To the seller • ${day(e.createdAt)}\nYou: “${e.message}”" + (if (e.reply.isNotBlank()) "\nSeller: ${e.reply}" else "\nWaiting for a reply"), e.status.name) {
                        if (e.status != EnquiryStatus.CLOSED) TextButton(onClick = { vm.closeEnquiry(e) }) { Text("Close") }
                    }
                }
            }
        }
    }
    replying?.let { e ->
        FormDialog("Reply to ${e.buyerName}", listOf(Field("reply", "Your reply", required = true, multiline = true, initial = e.reply)), "Send", { replying = null }) { v -> vm.reply(e, v["reply"]!!); replying = null }
    }
}

// ───────────────────────────── Orders ─────────────────────────────

private fun paymentLine(o: MarketOrder): String {
    val state = when (o.paymentStatus) {
        PaymentStatus.UNPAID -> "not yet paid"
        PaymentStatus.BUYER_MARKED_PAID -> "buyer says paid${if (o.paymentRef.isNotBlank()) " (ref ${o.paymentRef})" else ""}"
        PaymentStatus.SELLER_CONFIRMED -> "confirmed by seller${if (o.paymentRef.isNotBlank()) " (ref ${o.paymentRef})" else ""}"
    }
    return "Payment: ${o.paymentMethod.label} • $state" + if (o.payoutInfo.isNotBlank()) "\nPay to: ${o.payoutInfo}" else ""
}

@Composable
private fun OrdersTab(
    all: List<MarketOrder>, me: MarketIdentity, recorded: Set<String>, farmCurrency: String,
    vm: MarketplaceViewModel, rateStore: RateStore, onRecord: (MarketOrder, Long, String, Boolean) -> Unit
) {
    var selling by rememberSaveable { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<Pair<MarketOrder, OrderStatus>?>(null) }
    var accepting by remember { mutableStateOf<MarketOrder?>(null) }
    var paying by remember { mutableStateOf<MarketOrder?>(null) }
    var editingPayout by remember { mutableStateOf<MarketOrder?>(null) }
    var recording by remember { mutableStateOf<Pair<MarketOrder, Boolean>?>(null) }
    val shown = all.filter { if (selling) it.sellerId == me.uid else it.buyerId == me.uid }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Orders", "Track purchases and sales")
        Text("ShambaHub does not process payments. Buyer and seller settle directly; orders only record the agreed method and whether payment was made.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = !selling, onClick = { selling = false }, label = { Text("Buying") })
            FilterChip(selected = selling, onClick = { selling = true }, label = { Text("Selling") })
        }
        if (shown.isEmpty()) {
            Box(Modifier.padding(16.dp)) { EmptyStateView(if (selling) "No sales yet" else "No purchases yet", if (selling) "Orders placed on your listings will show here." else "Order something from Browse.", Icons.Default.ShoppingBag) }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shown, key = { it.id }) { o ->
                    val counterparty = if (selling) "${o.buyerName}${if (o.buyerContact.isNotBlank()) " • ${o.buyerContact}" else ""}" else
                        "${o.sellerName}${if (o.sellerContact.isNotBlank() && o.status != OrderStatus.REQUESTED) " • ${o.sellerContact}" else ""}"
                    val payable = o.status == OrderStatus.ACCEPTED || o.status == OrderStatus.IN_TRANSIT || o.status == OrderStatus.DELIVERED
                    InfoCard(
                        title = "${o.quantity} ${o.unit} × ${o.listingTitle}",
                        detail = "Total ${money(o.totalMinor, o.currency)} (${money(o.unitPriceMinor, o.currency)} each)\n${if (selling) "Buyer" else "Seller"}: $counterparty\nOrdered ${day(o.createdAt)}" +
                            (if (o.deliveryNote.isNotBlank()) "\nDelivery: ${o.deliveryNote}" else "") + (if (o.sellerNote.isNotBlank()) "\nSeller note: ${o.sellerNote}" else "") +
                            "\n" + paymentLine(o),
                        trailing = o.status.label,
                        highlight = (selling && o.status == OrderStatus.REQUESTED) || (selling && o.paymentStatus == PaymentStatus.BUYER_MARKED_PAID)
                    ) {
                        if (selling) {
                            MarketRules.nextSellerActions(o.status).forEach { next ->
                                val label = when (next) {
                                    OrderStatus.ACCEPTED -> "Accept"; OrderStatus.DECLINED -> "Decline"; OrderStatus.IN_TRANSIT -> "Mark in transit"
                                    OrderStatus.DELIVERED -> "Mark delivered"; else -> "Cancel order"
                                }
                                when (next) {
                                    OrderStatus.ACCEPTED -> Button(onClick = { accepting = o }) { Text(label) }
                                    OrderStatus.IN_TRANSIT, OrderStatus.DELIVERED -> Button(onClick = { vm.updateOrder(o, next) }) { Text(label) }
                                    else -> TextButton(onClick = { pendingAction = o to next }) { Text(label) }
                                }
                            }
                            if (payable) {
                                if (o.paymentStatus == PaymentStatus.BUYER_MARKED_PAID) {
                                    Button(onClick = { vm.confirmPayment(o) }) { Text("Confirm payment received") }
                                    TextButton(onClick = { vm.rejectPayment(o) }) { Text("Not received") }
                                } else if (o.paymentStatus == PaymentStatus.UNPAID) {
                                    TextButton(onClick = { vm.confirmPayment(o) }) { Text("Mark as paid") }
                                }
                                TextButton(onClick = { editingPayout = o }) { Text("Payment details") }
                            }
                            if (o.status == OrderStatus.DELIVERED) {
                                val done = saleReference(o.id) in recorded
                                OutlinedButton(onClick = { recording = o to true }, enabled = !done) { Text(if (done) "Recorded in Finance" else "Record sale in Finance") }
                            }
                        } else {
                            if (MarketRules.canTransition(o.status, OrderStatus.CANCELLED, isSeller = false)) TextButton(onClick = { vm.updateOrder(o, OrderStatus.CANCELLED) }) { Text("Cancel request") }
                            if (payable && o.paymentStatus == PaymentStatus.UNPAID) Button(onClick = { paying = o }) { Text("I've paid the seller") }
                            if (o.status == OrderStatus.DELIVERED) {
                                val done = purchaseReference(o.id) in recorded
                                OutlinedButton(onClick = { recording = o to false }, enabled = !done) { Text(if (done) "Recorded in Finance" else "Record purchase in Finance") }
                            }
                        }
                    }
                }
            }
        }
    }
    pendingAction?.let { (o, next) ->
        FormDialog("${if (next == OrderStatus.DECLINED) "Decline" else "Cancel"} order?", listOf(Field("note", "Reason for the buyer (optional)", multiline = true)),
            "Confirm", { pendingAction = null }) { v -> vm.updateOrder(o, next, v["note"].orEmpty()); pendingAction = null }
    }
    accepting?.let { o ->
        FormDialog("Accept order", listOf(
            Field("pay", "How should the buyer pay you? (e.g. MTN MoMo 0772 123 456)", multiline = true),
            Field("note", "Note to the buyer (optional)", multiline = true)
        ), "Accept", { accepting = null }) { v -> vm.updateOrder(o, OrderStatus.ACCEPTED, v["note"].orEmpty(), v["pay"].orEmpty()); accepting = null }
    }
    editingPayout?.let { o ->
        FormDialog("Payment details", listOf(Field("pay", "How should the buyer pay you?", multiline = true, initial = o.payoutInfo)), "Save", { editingPayout = null }) { v ->
            vm.setPayoutInfo(o, v["pay"].orEmpty()); editingPayout = null
        }
    }
    paying?.let { o ->
        FormDialog("Mark as paid", listOf(
            Field("method", "Paid by", FieldKind.CHOICE, options = PaymentMethod.entries.map { it.label }, initial = o.paymentMethod.label),
            Field("ref", "Transaction / reference number (optional)")
        ), "I have paid", { paying = null }, extra = {
            Text("This only tells the seller you paid them directly. ShambaHub does not move or hold money.", style = MaterialTheme.typography.bodySmall)
        }) { v ->
            vm.markPaid(o, PaymentMethod.entries.first { it.label == v["method"] }, v["ref"].orEmpty()); paying = null
        }
    }
    recording?.let { (o, asSale) ->
        RecordInFinanceDialog(o, asSale, farmCurrency, rateStore, onDismiss = { recording = null }) { amount, note -> onRecord(o, amount, note, asSale); recording = null }
    }
}

/** Confirms the Finance amount. When the order is in another currency the user supplies (and we remember) the exchange rate. */
@Composable
private fun RecordInFinanceDialog(
    order: MarketOrder, asSale: Boolean, farmCurrency: String, rateStore: RateStore,
    onDismiss: () -> Unit, onConfirm: (amountMinor: Long, note: String) -> Unit
) {
    val same = order.currency == farmCurrency
    var rateText by remember {
        mutableStateOf(if (same) "1" else CurrencyConverter.suggest(rateStore, order.currency, farmCurrency)?.let(CurrencyConverter::display).orEmpty())
    }
    val rate = if (same) java.math.BigDecimal.ONE else CurrencyConverter.parseRate(rateText)
    val converted = rate?.let { runCatching { CurrencyConverter.convertMinor(order.totalMinor, it) }.getOrNull() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (asSale) "Record sale in Finance" else "Record purchase in Finance") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Order total: ${money(order.totalMinor, order.currency)}")
                if (same) Text("Recorded as ${if (asSale) "income" else "an expense"} of ${money(order.totalMinor, farmCurrency)}.")
                else {
                    Text("Your farm keeps its books in $farmCurrency, so enter the rate you actually got.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(rateText, { rateText = it }, label = { Text("1 ${order.currency} = ? $farmCurrency") }, singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                        isError = rateText.isNotBlank() && rate == null, modifier = Modifier.fillMaxWidth())
                    Text(if (converted != null) "Will be recorded as ${money(converted, farmCurrency)}" else "Enter a valid rate to continue", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(enabled = converted != null, onClick = {
                val amount = converted ?: return@Button
                if (!same && rate != null) rateStore.put(order.currency, farmCurrency, rate)
                onConfirm(amount, if (same) "" else "converted from ${money(order.totalMinor, order.currency)} at ${CurrencyConverter.display(rate!!)}")
            }) { Text("Record") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ───────────────────────────── Moderation ─────────────────────────────

@Composable
private fun ModerationTab(vm: MarketplaceViewModel) {
    val reports by vm.openReports.collectAsStateWithLifecycle()
    val moderated by vm.moderatedListings.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Moderation", "${reports.size} open reports • ${moderated.size} flagged or removed listings")
        LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (reports.isEmpty() && moderated.isEmpty()) item { EmptyStateView("All clear", "Reported listings will appear here for review.", Icons.Default.Shield) }
            items(reports, key = { "rep${it.id}" }) { r ->
                InfoCard(r.listingTitle, "Reported ${day(r.createdAt)}\n“${r.reason}”", "Open", highlight = true) {
                    TextButton(onClick = { vm.moderate(r.listingId, ModerationStatus.REMOVED, r.reason.take(200)); vm.resolve(r, ReportStatus.ACTIONED) }) { Text("Remove") }
                    TextButton(onClick = { vm.moderate(r.listingId, ModerationStatus.FLAGGED, r.reason.take(200)); vm.resolve(r, ReportStatus.ACTIONED) }) { Text("Flag") }
                    TextButton(onClick = { vm.resolve(r, ReportStatus.DISMISSED) }) { Text("Dismiss") }
                }
            }
            items(moderated, key = { "mod${it.id}" }) { l ->
                InfoCard(l.title, "${l.sellerName} • ${l.district}\n${l.moderationStatus.name}${if (l.moderationNote.isNotBlank()) " – ${l.moderationNote}" else ""}", l.moderationStatus.name) {
                    TextButton(onClick = { vm.moderate(l.id, ModerationStatus.OK, "") }) { Text("Restore") }
                    if (l.moderationStatus != ModerationStatus.REMOVED) TextButton(onClick = { vm.moderate(l.id, ModerationStatus.REMOVED, l.moderationNote) }) { Text("Remove") }
                }
            }
        }
    }
}
