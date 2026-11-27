package io.initialcode.logdropandroiddemoapp.ui

//
//  StatementScreen.kt
//  LogDropAndroidDemoApp
//
//  Copyright (c) 2025 LogDrop.
//  @author Initial Code Software Solutions
//

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.initialcode.logdropandroiddemoapp.models.InsightsAPI
import io.initialcode.logdropandroiddemoapp.models.InsightsParser
import io.initialcode.logdropandroiddemoapp.models.MoneyFormat
import io.initialcode.logdropandroiddemoapp.models.SpendingCategory
import io.initialcode.logdropandroiddemoapp.models.StatementResponse
import io.initialcode.logdropandroiddemoapp.ui.theme.LogDropBlue
import io.initialcode.logdropandroiddemoapp.ui.theme.White
import io.initialcode.logdropandroiddemoapp.utils.APIClient
import io.initialcode.logdropandroiddemoapp.utils.DemoControls
import io.initialcode.logdropandroiddemoapp.utils.DemoProblem
import io.initialcode.logdropandroiddemoapp.utils.LogDropLogger
import io.logdrop.sdk.LogDrop
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

private const val TAG = "StatementScreen"

data class StatementRow(
    val id: String,
    val title: String,
    val subtitle: String,
    val amountText: String,
    val balanceText: String,
    val isIncome: Boolean,
    val category: String,
    val searchText: String,
)

data class StatementSection(val id: String, val title: String, val summary: String, val rows: List<StatementRow>)

@Composable
fun StatementScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val apiClient = remember { APIClient.getInstance(context) }
    var sections by remember { mutableStateOf<List<StatementSection>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey) {
        loading = true
        error = null
        val onMainThread = DemoControls.isOn(DemoProblem.StatementMainThread)
        try {
            val body = apiClient.requestText(InsightsAPI.statement(months = 12))
            sections = if (onMainThread) {
                // Problems mode: parse and format everything right here, on the main thread.
                StatementBuilder.buildInefficiently(body)
            } else {
                withContext(Dispatchers.Default) {
                    StatementBuilder.build(InsightsParser.statement(JSONObject(body)))
                }
            }
            val count = sections.sumOf { it.rows.size }
            LogDrop.trackCustomEvent(
                "statement_loaded",
                mapOf("months" to sections.size, "transaction_count" to count, "main_thread_parsing" to onMainThread)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Statement could not be loaded"
            LogDropLogger.logError(TAG, "Statement request failed: ${e.message}")
        }
        loading = false
    }

    val needle = query.trim().lowercase()
    val filtered = remember(sections, needle) {
        if (needle.isEmpty()) {
            sections
        } else {
            sections.mapNotNull { section ->
                val rows = section.rows.filter { it.searchText.contains(needle) }
                if (rows.isEmpty()) null else section.copy(rows = rows)
            }
        }
    }

    CashScreen(
        title = "Statement",
        screenName = "Statement",
        onClose = onClose,
        actions = {
            IconButton(onClick = { reloadKey++ }, enabled = !loading) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = LogDropBlue)
            }
        },
    ) { modifier ->
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item {
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text("Search transactions", color = Color.Gray) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = Color.Gray) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFFE5E5EA),
                        unfocusedContainerColor = Color(0xFFE5E5EA),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                )
            }
            if (loading && sections.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = LogDropBlue)
                    }
                }
            }
            error?.let { message ->
                item {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(message, color = Color.Red, fontSize = 14.sp)
                        TextButton(onClick = { reloadKey++ }) { Text("Try again", color = LogDropBlue) }
                    }
                }
            }
            filtered.forEach { section ->
                item(key = "header-${section.id}") {
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp)) {
                        Text(section.title, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = Color.Black)
                        Text(section.summary, fontSize = 12.sp, color = Color.Gray)
                    }
                }
                items(section.rows) { row ->
                    StatementRowView(row)
                }
            }
        }
    }
}

@Composable
private fun StatementRowView(row: StatementRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .background(White)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(row.category)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(row.title, fontSize = 15.sp, color = Color.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(row.subtitle, fontSize = 12.sp, color = Color.Gray, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(row.amountText, fontWeight = FontWeight.Bold, color = if (row.isIncome) CashGreen else Color.Black)
            Text(row.balanceText, fontSize = 11.sp, color = Color.Gray)
        }
    }
}

object StatementBuilder {
    /** Normal path: typed models and shared formatters, run off the main thread. */
    fun build(response: StatementResponse): List<StatementSection> {
        val money = MoneyFormat.formatter(response.currency)
        val isoFractional = isoParser("yyyy-MM-dd'T'HH:mm:ss.SSSXXX")
        val isoPlain = isoParser("yyyy-MM-dd'T'HH:mm:ssXXX")
        val dayFormatter = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault())
        val monthInput = SimpleDateFormat("yyyy-MM", Locale.US)
        val monthOutput = SimpleDateFormat("LLLL yyyy", Locale.getDefault())

        return response.months.map { month ->
            val rows = month.transactions.map { tx ->
                val date = parseOrNull(isoFractional, tx.date) ?: parseOrNull(isoPlain, tx.date)
                val category = SpendingCategory.title(tx.category)
                val subtitle = date?.let { "$category · ${dayFormatter.format(it)}" } ?: category
                StatementRow(
                    id = tx.id,
                    title = tx.title,
                    subtitle = subtitle,
                    amountText = (if (tx.amount < 0) "-" else "+") + money.format(abs(tx.amount)),
                    balanceText = money.format(tx.balanceAfter),
                    isIncome = tx.amount >= 0,
                    category = tx.category,
                    searchText = "${tx.title} $category ${tx.note.orEmpty()}".lowercase(),
                )
            }
            val title = parseOrNull(monthInput, month.month)?.let { monthOutput.format(it) } ?: month.month
            val summary = "In ${money.format(month.totalIn)} · Out ${money.format(month.totalOut)} · " +
                "Closing ${money.format(month.closingBalance)}"
            StatementSection(id = month.month, title = title, summary = summary, rows = rows)
        }
    }

    /**
     * Problems mode path: untyped org.json, new date and currency formatters for every row and repeated
     * string building, called on the main thread.
     *
     * Tuned for a demo on a mid-range phone: after the first pass it keeps re-formatting the rows (a naive
     * "re-render") until about [MIN_FREEZE_MS] have passed, and never starts a pass that would end after
     * [MAX_FREEZE_MS]. So the freeze lands around 1.1–1.4 s: above LogDrop's 1 s hang and 700 ms frozen-frame
     * thresholds, far from the 5 s ANR.
     */
    fun buildInefficiently(body: String): List<StatementSection> {
        val started = SystemClock.uptimeMillis()
        val root = JSONObject(body)
        val months = root.getJSONArray("months")
        val currency = root.optString("currency", "USD")

        var sections = formatPass(months, currency)
        var lastPass = SystemClock.uptimeMillis() - started
        while (true) {
            val elapsed = SystemClock.uptimeMillis() - started
            if (elapsed >= MIN_FREEZE_MS || elapsed + lastPass > MAX_FREEZE_MS) break
            val passStart = SystemClock.uptimeMillis()
            sections = formatPass(months, currency)
            lastPass = SystemClock.uptimeMillis() - passStart
        }
        return sections
    }

    private const val MIN_FREEZE_MS = 1_100L
    private const val MAX_FREEZE_MS = 1_400L

    private fun formatPass(months: JSONArray, currency: String): List<StatementSection> {
        val sections = ArrayList<StatementSection>()
        for (m in 0 until months.length()) {
            val month = months.getJSONObject(m)
            val key = month.optString("month")
            val rows = ArrayList<StatementRow>()
            val transactions = month.optJSONArray("transactions") ?: JSONArray()
            for (t in 0 until transactions.length()) {
                val tx = transactions.getJSONObject(t)
                val parser = isoParser("yyyy-MM-dd'T'HH:mm:ss.SSSXXX")
                val rawDate = tx.optString("date")
                var date = parseOrNull(parser, rawDate)
                if (date == null) {
                    parser.applyPattern("yyyy-MM-dd'T'HH:mm:ssXXX")
                    date = parseOrNull(parser, rawDate)
                }
                val display = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault())
                val money: NumberFormat = MoneyFormat.formatter(currency)

                val title = tx.optString("title")
                val rawCategory = tx.optString("category")
                val amount = tx.optDouble("amount", 0.0)
                val balance = tx.optDouble("balanceAfter", 0.0)

                var category = ""
                rawCategory.split("_").forEachIndexed { index, part ->
                    category = category + (if (index > 0) " " else "") +
                        part.lowercase().replaceFirstChar { it.titlecase(Locale.getDefault()) }
                }
                var subtitle = category
                if (date != null) subtitle = subtitle + " · " + display.format(date)
                var search = ""
                for (word in listOf(title, category, if (tx.isNull("note")) "" else tx.optString("note"))) {
                    search = search + word.lowercase() + " "
                }

                rows.add(
                    StatementRow(
                        id = tx.optString("id"),
                        title = title,
                        subtitle = subtitle,
                        amountText = (if (amount < 0) "-" else "+") + money.format(abs(amount)),
                        balanceText = money.format(balance),
                        isIncome = amount >= 0,
                        category = rawCategory,
                        searchText = search,
                    )
                )
            }
            val money = MoneyFormat.formatter(currency)
            val monthInput = SimpleDateFormat("yyyy-MM", Locale.US)
            val monthOutput = SimpleDateFormat("LLLL yyyy", Locale.getDefault())
            val title = parseOrNull(monthInput, key)?.let { monthOutput.format(it) } ?: key
            var summary = "In " + money.format(month.optDouble("totalIn", 0.0))
            summary = summary + " · Out " + money.format(month.optDouble("totalOut", 0.0))
            summary = summary + " · Closing " + money.format(month.optDouble("closingBalance", 0.0))
            sections.add(StatementSection(id = key, title = title, summary = summary, rows = rows))
        }
        return sections
    }

    private fun isoParser(pattern: String) = SimpleDateFormat(pattern, Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    private fun parseOrNull(format: SimpleDateFormat, value: String): Date? =
        try {
            format.parse(value)
        } catch (_: ParseException) {
            null
        }
}
