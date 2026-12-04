package com.example.market

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.example.data.model.MoneyMath
import com.example.ui.components.EmptyStateView
import com.example.ui.platform.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun money(minor: Long, currency: String) = MoneyMath.formatMinor(minor, currency)
private fun day(t: Long) = if (t == 0L) "just now" else SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(t))
private val CURRENCIES = listOf("UGX", "KES", "TZS", "USD")

/**
 * Marketplace module. Needs a Google-signed-in Firebase user because listings, enquiries and orders are shared
 * across farms; offline demo accounts see an explanation instead.
 */
@Composable
fun MarketplaceScreen(
    vm: MarketplaceViewModel,
    identity: MarketIdentity?,
    recordedOrderIds: Set<String>,
    farmCurrency: String,
    onRecordSale: (MarketOrder) -> Unit,
    onOpenSettings: () -> Unit
) {
    if (identity == null || !vm.isAvailable) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader("Marketplace", "Buy and sell livestock, produce and farm inputs")
            Box(Modifier.padding(16.dp)) {
                EmptyStateView(
                    title = if (!vm.isAvailable) "Marketplace unavailable" else "Sign in to use the marketplace",
                    description = if (!vm.isAvailable) "Cloud services are not configured in this build (google-services.json is missing)."
                    else "Listings are shared between farms, so you need to be signed in with Google. Offline demo accounts can't trade.",
                    icon = Icons.Default.Storefront, actionButtonText = if (vm.isAvailable) "Open Settings" else null,
                    onActionClick = if (vm.isAvailable) onOpenSettings else null
                )
            }
        }
        return
    }

    val browse by vm.browse.collectAsStateWithLifecycle()
    val mine by vm.myListings.collectAsStateWithLifecycle()
    val enquiries by vm.enquiries.collectAsStateWithLifecycle()
    val orders by vm.orders.collectAsStateWithLifecycle()
    val isModerator by vm.isModerator.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val loadError by vm.loadError.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.clearMessage() } }

    val pendingSelling = orders.count { it.sellerId == identity.uid && it.status == OrderStatus.REQUESTED }
    val openEnquiries = enquiries.count { it.sellerId == identity.uid && it.status == EnquiryStatus.OPEN }
    val tabs = buildList {
        add("Browse"); add("My listings")
        add(if (openEnquiries > 0) "Enquiries ($openEnquiries)" else "Enquiries")
        add(if (pendingSelling > 0) "Orders ($pendingSelling)" else "Orders")
        if (isModerator) add("Moderation")
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            loadError?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall) }
            SubNav(tabs) { _, label ->
                when {
                    label == "Browse" -> BrowseTab(browse, identity, vm)
                    label == "My listings" -> MyListingsTab(mine, identity, farmCurrency, vm)
                    label.startsWith("Enquiries") -> EnquiriesTab(enquiries, identity, vm)
                    label.startsWith("Orders") -> OrdersTab(orders, identity, recordedOrderIds, farmCurrency, vm, onRecordSale)
                    else -> ModerationTab(vm)
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(12.dp))
    }
}

// ───────────────────────────── Browse ─────────────────────────────

@Composable
private fun BrowseTab(all: List<MarketListing>, me: MarketIdentity, vm: MarketplaceViewModel) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<ListingCategory?>(null) }
    var district by remember { mutableStateOf<String?>(null) }
    var enquiring by remember { mutableStateOf<MarketListing?>(null) }
    var ordering by remember { mutableStateOf<MarketListing?>(null) }
    var reporting by remember { mutableStateOf<MarketListing?>(null) }

    val shown = remember(all, query, category, district, me) {
        MarketRules.browse(all, me.uid, MarketRules.BrowseFilter(query, category, district, homeDistrict = me.district))
    }
    val districts = remember(all) { MarketRules.districts(all) }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(query, { query = it }, label = { Text("Search products, sellers, places") }, singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, null) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = category == null, onClick = { category = null }, label = { Text("All") })
            ListingCategory.entries.forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) }) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = district == null, onClick = { district = null }, label = { Text("All districts") })
            districts.forEach { d ->
                FilterChip(selected = district.equals(d, true), onClick = { district = d },
                    label = { Text(if (d.equals(me.district, true)) "$d (near you)" else d) })
            }
        }
        if (shown.isEmpty()) {
            Box(Modifier.padding(16.dp)) {
                EmptyStateView(
                    title = if (all.isEmpty()) "No listings yet" else "No matches",
                    description = if (all.isEmpty()) "Be the first to list something from the My listings tab." else "Try a different search, category or district.",
                    icon = Icons.Default.Storefront
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shown, key = { it.id }) { l ->
                    val own = l.sellerId == me.uid
                    InfoCard(
                        title = l.title,
                        detail = "${money(l.priceMinor, l.currency)} per ${l.unit} • ${l.quantity} available\n${l.category.label} • ${l.district}" +
                            (if (l.locationText.isNotBlank()) ", ${l.locationText}" else "") + "\nSold by ${l.sellerName} • listed ${day(l.createdAt)}" +
                            (if (l.description.isNotBlank()) "\n${l.description}" else ""),
                        trailing = if (l.district.equals(me.district, true)) "Near you" else null
                    ) {
                        if (own) Text("Your listing", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
                        else {
                            TextButton(onClick = { enquiring = l }) { Text("Enquire") }
                            Button(onClick = { ordering = l }) { Text("Order") }
                            TextButton(onClick = { reporting = l }) { Text("Report") }
                        }
                    }
                }
            }
        }
    }

    enquiring?.let { l ->
        FormDialog("Ask ${l.sellerName}", listOf(Field("msg", "Your question", required = true, multiline = true)), "Send", { enquiring = null }) { v -> vm.enquire(l, v["msg"]!!); enquiring = null }
    }
    ordering?.let { l ->
        FormDialog("Order: ${l.title}", listOf(
            Field("qty", "Quantity (${l.unit}, max ${l.quantity})", FieldKind.NUMBER, required = true, initial = "1"),
            Field("note", "Delivery note / location", multiline = true)
        ), "Request order", { ordering = null }) { v ->
            val qty = v["qty"]!!.toDouble()
            if (qty % 1.0 != 0.0) vm.notify("Quantity must be a whole number") else vm.order(l, qty.toInt(), v["note"].orEmpty())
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
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("My listings", "${mine.count { it.isBuyable }} live • ${mine.size} total", "New listing") { creating = true }
        if (mine.isEmpty()) {
            Box(Modifier.padding(16.dp)) { EmptyStateView("Nothing listed yet", "Publish birds, animals, produce or inputs so buyers in other farms can find you.", Icons.Default.Sell) }
        } else {
            LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(mine, key = { it.id }) { l ->
                    InfoCard(
                        title = l.title,
                        detail = "${money(l.priceMinor, l.currency)} per ${l.unit} • ${l.quantity} left • ${l.district}\n${l.category.label}" +
                            (if (l.moderationStatus != ModerationStatus.OK) "\nModeration: ${l.moderationStatus.name}${if (l.moderationNote.isNotBlank()) " – ${l.moderationNote}" else ""}" else ""),
                        trailing = if (l.moderationStatus == ModerationStatus.REMOVED) "Removed" else l.status.label,
                        highlight = l.moderationStatus != ModerationStatus.OK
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
    if (creating || editing != null) {
        val e = editing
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
            "Publish".takeIf { e == null } ?: "Save", { creating = false; editing = null }) { v ->
            val qty = v["qty"]!!.toDouble()
            vm.saveListing(
                e, ListingCategory.entries.first { it.label == v["category"] }, v["title"]!!, v["desc"].orEmpty(),
                MoneyMath.parseToMinorUnits(v["price"]!!) ?: -1L, v["currency"]!!, v["unit"]!!, if (qty % 1.0 == 0.0) qty.toInt() else -1,
                v["district"]!!, v["place"].orEmpty(), v["status"]?.let { s -> ListingStatus.entries.first { it.label == s } } ?: e?.status ?: ListingStatus.ACTIVE
            )
            creating = false; editing = null
        }
    }
    deleting?.let { l ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Delete listing?") }, text = { Text("\"${l.title}\" will be removed for everyone. Existing orders are not affected.") },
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

@Composable
private fun OrdersTab(
    all: List<MarketOrder>, me: MarketIdentity, recorded: Set<String>, farmCurrency: String,
    vm: MarketplaceViewModel, onRecordSale: (MarketOrder) -> Unit
) {
    var selling by rememberSaveable { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<Pair<MarketOrder, OrderStatus>?>(null) }
    val shown = all.filter { if (selling) it.sellerId == me.uid else it.buyerId == me.uid }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Orders", "Track purchases and sales")
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    InfoCard(
                        title = "${o.quantity} ${o.unit} × ${o.listingTitle}",
                        detail = "Total ${money(o.totalMinor, o.currency)} (${money(o.unitPriceMinor, o.currency)} each)\n${if (selling) "Buyer" else "Seller"}: $counterparty\nOrdered ${day(o.createdAt)}" +
                            (if (o.deliveryNote.isNotBlank()) "\nDelivery: ${o.deliveryNote}" else "") + (if (o.sellerNote.isNotBlank()) "\nSeller note: ${o.sellerNote}" else ""),
                        trailing = o.status.label,
                        highlight = selling && o.status == OrderStatus.REQUESTED
                    ) {
                        if (selling) {
                            MarketRules.nextSellerActions(o.status).forEach { next ->
                                val label = when (next) {
                                    OrderStatus.ACCEPTED -> "Accept"; OrderStatus.DECLINED -> "Decline"; OrderStatus.IN_TRANSIT -> "Mark in transit"
                                    OrderStatus.DELIVERED -> "Mark delivered"; else -> "Cancel order"
                                }
                                if (next == OrderStatus.ACCEPTED || next == OrderStatus.IN_TRANSIT || next == OrderStatus.DELIVERED) Button(onClick = { vm.updateOrder(o, next) }) { Text(label) }
                                else TextButton(onClick = { pendingAction = o to next }) { Text(label) }
                            }
                            if (o.status == OrderStatus.DELIVERED) {
                                val done = o.id in recorded
                                val sameCurrency = o.currency == farmCurrency
                                OutlinedButton(onClick = { onRecordSale(o) }, enabled = !done && sameCurrency) {
                                    Text(if (done) "Recorded in Finance" else if (!sameCurrency) "Currency differs – record manually" else "Record sale in Finance")
                                }
                            }
                        } else if (MarketRules.canTransition(o.status, OrderStatus.CANCELLED, isSeller = false)) {
                            TextButton(onClick = { vm.updateOrder(o, OrderStatus.CANCELLED) }) { Text("Cancel request") }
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
