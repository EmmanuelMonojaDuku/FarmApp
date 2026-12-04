package com.example.market

/** What the Browse tab asks the backend for. */
data class ListingQuery(
    val text: String = "",
    val category: ListingCategory? = null,
    val district: String? = null
)

/** Opaque position in a result set (a Firestore document snapshot, an Algolia page number, a list offset…). */
class PageCursor(val raw: Any)

/** One page of results; [next] is null once the end has been reached. */
class ListingPage(val items: List<MarketListing>, val next: PageCursor?)

/**
 * Search helpers shared by every backend.
 *
 * Search is server-side: each listing stores `searchTokens` (word prefixes of its title, category, seller, district
 * and place) and the Firestore query uses `array-contains` on one token, ordered by newest, in pages. To move to a
 * dedicated engine such as Algolia or Typesense, implement [MarketplaceRepository.searchListings] against it; nothing
 * else in the app depends on how the results are produced.
 */
object MarketSearch {
    const val MAX_TOKENS = 80
    private const val MAX_PREFIX = 10
    private val splitter = Regex("[^\\p{L}\\p{N}]+")

    fun words(text: String): List<String> = text.lowercase().split(splitter).filter { it.length >= 2 }

    fun tokensFor(title: String, category: ListingCategory, sellerName: String, district: String, locationText: String): List<String> {
        val out = LinkedHashSet<String>()
        for (w in words("$title ${category.label} $sellerName $district $locationText").distinct()) {
            for (n in 2..minOf(w.length, MAX_PREFIX)) out += w.substring(0, n)
            if (out.size >= MAX_TOKENS) break
        }
        return out.take(MAX_TOKENS)
    }

    fun tokensFor(l: MarketListing) = tokensFor(l.title, l.category, l.sellerName, l.district, l.locationText)

    /** The single term sent to the server: the longest word, truncated to the indexed prefix length. */
    fun serverTerm(text: String): String? = words(text).maxByOrNull { it.length }?.take(MAX_PREFIX)

    /** Every typed word must appear in the listing (the server only narrows by one). */
    fun matchesAll(l: MarketListing, text: String): Boolean {
        val terms = text.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (terms.isEmpty()) return true
        val hay = listOf(l.title, l.description, l.district, l.locationText, l.sellerName, l.category.label).map { it.lowercase() }
        return terms.all { t -> hay.any { it.contains(t) } }
    }

    /** Districts are compared by exact value on the server, so store them in one canonical form. */
    fun normalizeDistrict(raw: String): String =
        raw.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } }

    /** Newest first, with the viewer's own district floated to the top of what has been loaded. */
    fun order(items: List<MarketListing>, homeDistrict: String): List<MarketListing> =
        items.sortedWith(
            compareByDescending<MarketListing> { homeDistrict.isNotBlank() && it.district.equals(homeDistrict, true) }
                .thenByDescending { it.createdAt }
        )
}
