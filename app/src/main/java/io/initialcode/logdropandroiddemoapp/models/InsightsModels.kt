package io.initialcode.logdropandroiddemoapp.models

//
//  InsightsModels.kt
//  LogDropAndroidDemoApp
//
//  Copyright (c) 2025 LogDrop.
//  @author Initial Code Software Solutions
//

import io.initialcode.logdropandroiddemoapp.utils.DemoControls
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

// GET /insights/statement

data class StatementResponse(val currency: String, val months: List<StatementMonth>)

data class StatementMonth(
    val month: String,
    val openingBalance: Double,
    val closingBalance: Double,
    val totalIn: Double,
    val totalOut: Double,
    val transactions: List<StatementTransaction>,
)

data class StatementTransaction(
    val id: String,
    val date: String,
    val title: String,
    val category: String,
    val amount: Double,
    val balanceAfter: Double,
    val merchantLogo: String?,
    val note: String?,
)

// GET /insights/summary

data class InsightsSummary(
    val currency: String,
    val period: String,
    val total: Double,
    val categories: List<CategorySpending>,
    val daily: List<DailySpending>,
    val tips: List<String>,
)

data class CategorySpending(val category: String, val amount: Double, val share: Double, val change: Double?)

data class DailySpending(val date: String, val amount: Double)

// GET /rates/live

data class LiveRatesResponse(val base: String, val updatedAt: String, val rates: List<LiveRate>)

data class LiveRate(val code: String, val buy: Double, val sell: Double, val change: Double)

// Parsing (org.json)

private inline fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    return List(length()) { transform(getJSONObject(it)) }
}

private fun JSONObject.optStringOrNull(name: String): String? =
    if (has(name) && !isNull(name)) optString(name) else null

object InsightsParser {
    fun statement(json: JSONObject) = StatementResponse(
        currency = json.optString("currency", "USD"),
        months = json.optJSONArray("months").mapObjects { month ->
            StatementMonth(
                month = month.optString("month"),
                openingBalance = month.optDouble("openingBalance", 0.0),
                closingBalance = month.optDouble("closingBalance", 0.0),
                totalIn = month.optDouble("totalIn", 0.0),
                totalOut = month.optDouble("totalOut", 0.0),
                transactions = month.optJSONArray("transactions").mapObjects { tx ->
                    StatementTransaction(
                        id = tx.optString("id"),
                        date = tx.optString("date"),
                        title = tx.optString("title"),
                        category = tx.optString("category"),
                        amount = tx.optDouble("amount", 0.0),
                        balanceAfter = tx.optDouble("balanceAfter", 0.0),
                        merchantLogo = tx.optStringOrNull("merchantLogo"),
                        note = tx.optStringOrNull("note"),
                    )
                },
            )
        },
    )

    fun summary(json: JSONObject) = InsightsSummary(
        currency = json.optString("currency", "USD"),
        period = json.optString("period", "month"),
        total = json.optDouble("total", 0.0),
        categories = json.optJSONArray("categories").mapObjects {
            CategorySpending(
                category = it.optString("category"),
                amount = it.optDouble("amount", 0.0),
                share = it.optDouble("share", 0.0),
                change = if (it.has("change") && !it.isNull("change")) it.optDouble("change") else null,
            )
        },
        daily = json.optJSONArray("daily").mapObjects {
            DailySpending(date = it.optString("date"), amount = it.optDouble("amount", 0.0))
        },
        tips = json.optJSONArray("tips")?.let { array -> List(array.length()) { array.optString(it) } }.orEmpty(),
    )

    fun liveRates(json: JSONObject) = LiveRatesResponse(
        base = json.optString("base", "USD"),
        updatedAt = json.optString("updatedAt"),
        rates = json.optJSONArray("rates").mapObjects {
            LiveRate(
                code = it.optString("code"),
                buy = it.optDouble("buy", 0.0),
                sell = it.optDouble("sell", 0.0),
                change = it.optDouble("change", 0.0),
            )
        },
    )
}

// Endpoints (paths relative to the API base URL; every one carries the Problems mode `mode`)

object InsightsAPI {
    fun statement(months: Int = 12) = "/insights/statement?months=$months&mode=${DemoControls.backendMode}"

    fun summary(period: String) = "/insights/summary?period=$period&mode=${DemoControls.backendMode}"

    fun liveRates(base: String = "USD") = "/rates/live?base=$base&mode=${DemoControls.backendMode}"
}

// Display helpers

object SpendingCategory {
    fun title(category: String): String =
        category.split('_').filter { it.isNotEmpty() }.joinToString(" ") { part ->
            part.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
        }
}

object MoneyFormat {
    fun formatter(currency: String): NumberFormat =
        NumberFormat.getCurrencyInstance(Locale.getDefault()).apply {
            runCatching { this.currency = Currency.getInstance(currency) }
            maximumFractionDigits = 2
        }
}
