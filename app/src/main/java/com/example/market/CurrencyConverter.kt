package com.example.market

import android.content.Context
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Converts marketplace amounts into the farm's own currency for Finance records. There is no live FX feed:
 * the user confirms the rate they actually got, and it is remembered per currency pair.
 */
object CurrencyConverter {
    /** [rate] is how many units of the target currency one unit of the source currency is worth. */
    fun convertMinor(minor: Long, rate: BigDecimal): Long =
        BigDecimal.valueOf(minor).multiply(rate).setScale(0, RoundingMode.HALF_UP).longValueExact()

    fun parseRate(text: String): BigDecimal? {
        val v = text.trim().replace(",", "").toBigDecimalOrNull() ?: return null
        return v.takeIf { it.signum() > 0 && it <= BigDecimal("1000000000") && it >= BigDecimal("0.0000001") }
    }

    fun inverse(rate: BigDecimal): BigDecimal = BigDecimal.ONE.divide(rate, 10, RoundingMode.HALF_UP).stripTrailingZeros()

    /** Best starting rate for from→to: the saved one, else the inverse of a saved to→from, else null. */
    fun suggest(store: RateStore, from: String, to: String): BigDecimal? {
        if (from == to) return BigDecimal.ONE
        store.get(from, to)?.let { return it }
        return store.get(to, from)?.let { inverse(it) }
    }

    fun display(rate: BigDecimal): String = rate.stripTrailingZeros().toPlainString()
}

interface RateStore {
    fun get(from: String, to: String): BigDecimal?
    fun put(from: String, to: String, rate: BigDecimal)
}

class InMemoryRateStore : RateStore {
    private val map = mutableMapOf<String, BigDecimal>()
    override fun get(from: String, to: String) = map["$from>$to"]
    override fun put(from: String, to: String, rate: BigDecimal) { map["$from>$to"] = rate }
}

class PrefsRateStore(context: Context) : RateStore {
    private val prefs = context.applicationContext.getSharedPreferences("market_rates", Context.MODE_PRIVATE)
    override fun get(from: String, to: String) = prefs.getString("$from>$to", null)?.toBigDecimalOrNull()
    override fun put(from: String, to: String, rate: BigDecimal) { prefs.edit().putString("$from>$to", rate.toPlainString()).apply() }
}
