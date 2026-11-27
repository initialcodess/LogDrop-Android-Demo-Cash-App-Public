package io.initialcode.logdropandroiddemoapp.ui

//
//  InsightsScreen.kt
//  LogDropAndroidDemoApp
//
//  Copyright (c) 2025 LogDrop.
//  @author Initial Code Software Solutions
//

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.initialcode.logdropandroiddemoapp.models.CategorySpending
import io.initialcode.logdropandroiddemoapp.models.InsightsAPI
import io.initialcode.logdropandroiddemoapp.models.InsightsParser
import io.initialcode.logdropandroiddemoapp.models.InsightsSummary
import io.initialcode.logdropandroiddemoapp.models.MoneyFormat
import io.initialcode.logdropandroiddemoapp.models.SpendingCategory
import io.initialcode.logdropandroiddemoapp.ui.theme.LogDropBlue
import io.initialcode.logdropandroiddemoapp.utils.APIClient
import io.initialcode.logdropandroiddemoapp.utils.DemoControls
import io.initialcode.logdropandroiddemoapp.utils.DemoProblem
import io.initialcode.logdropandroiddemoapp.utils.LogDropLogger
import io.logdrop.sdk.LogDrop
import kotlinx.coroutines.CancellationException
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val TAG = "InsightsScreen"

data class InsightsPoint(val date: Date, val amount: Double)

data class InsightsCategoryRow(
    val category: String,
    val title: String,
    val amount: Double,
    val share: Double,
    val change: Double?,
)

data class InsightsChartData(
    val points: List<InsightsPoint> = emptyList(),
    val categories: List<InsightsCategoryRow> = emptyList(),
)

private val PERIODS = listOf("month" to "Month", "quarter" to "Quarter", "year" to "Year")

@Composable
fun InsightsScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val apiClient = remember { APIClient.getInstance(context) }
    var period by remember { mutableStateOf("month") }
    var summary by remember { mutableStateOf<InsightsSummary?>(null) }
    var chart by remember { mutableStateOf(InsightsChartData()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(period, reloadKey) {
        loading = true
        error = null
        try {
            val response = InsightsParser.summary(apiClient.request(InsightsAPI.summary(period)))
            summary = response
            // Problems mode: this recompute runs a deliberately inefficient loop right here, on the main thread.
            chart = if (DemoControls.isOn(DemoProblem.InsightsMainThread)) {
                InsightsAggregator.inefficient(response)
            } else {
                InsightsAggregator.direct(response)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Insights could not be loaded"
            LogDropLogger.logError(TAG, "Insights request failed: ${e.message}")
        }
        loading = false
    }

    val currency = summary?.currency ?: "USD"
    val money = remember(currency) { MoneyFormat.formatter(currency) }

    CashScreen(title = "Insights", screenName = "Insights", onClose = onClose) { modifier ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            SegmentedPicker(
                options = PERIODS,
                selected = period,
                onSelect = { newValue ->
                    period = newValue
                    // The reload started by LaunchedEffect(period) recomputes the chart for the new period.
                    LogDrop.trackCustomEvent("insights_period_changed", mapOf("period" to newValue))
                },
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("SPENT THIS ${period.uppercase()}", fontSize = 12.sp, color = Color.Gray)
                Text(money.format(summary?.total ?: 0.0), fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            }

            if (loading && summary == null) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = LogDropBlue)
                }
            }
            error?.let { message ->
                Column {
                    Text(message, color = Color.Red, fontSize = 14.sp)
                    TextButton(onClick = { reloadKey++ }) { Text("Try again", color = LogDropBlue) }
                }
            }

            if (chart.points.isNotEmpty()) {
                CashCard {
                    Text("Daily spending", fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = Color.Black)
                    DailyBarChart(
                        values = chart.points.map { it.amount },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                    )
                }
            }

            if (chart.categories.isNotEmpty()) {
                CashCard {
                    Text("By category", fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = Color.Black)
                    CategoryBars(chart.categories)
                    chart.categories.forEach { row ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryBadge(row.category)
                            Spacer(Modifier.width(10.dp))
                            Text(row.title, fontSize = 15.sp, color = Color.Black, modifier = Modifier.weight(1f))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(money.format(row.amount), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                Text(detail(row), fontSize = 12.sp, color = Color.Gray)
                            }
                        }
                    }
                }
            }

            summary?.tips?.takeIf { it.isNotEmpty() }?.let { tips ->
                CashCard {
                    Text("Tips", fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = Color.Black)
                    tips.forEach { tip ->
                        Row {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = CashOrange, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(tip, fontSize = 15.sp, color = Color.Black)
                        }
                    }
                }
            }
        }
    }
}

private fun detail(row: InsightsCategoryRow): String {
    val share = "${(row.share * 100).roundToInt()} %"
    val change = row.change ?: return share
    val percent = (change * 100).roundToInt()
    return "$share · ${if (percent >= 0) "+" else ""}$percent % vs previous"
}

/** Vertical bars, one per day (a plain Canvas, no chart library). */
@Composable
private fun DailyBarChart(values: List<Double>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (values.isEmpty()) return@Canvas
        val peak = max(values.maxOrNull() ?: 1.0, 1.0)
        val slot = size.width / values.size
        val gap = if (slot > 4f) slot * 0.2f else 0f
        values.forEachIndexed { index, value ->
            val barHeight = (value / peak).toFloat() * size.height
            drawRoundRect(
                color = LogDropBlue,
                topLeft = Offset(index * slot + gap / 2, size.height - barHeight),
                size = Size(slot - gap, barHeight),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
    }
}

/** Horizontal bars per category, darker for a larger share. */
@Composable
private fun CategoryBars(rows: List<InsightsCategoryRow>) {
    val peak = max(rows.maxOfOrNull { it.amount } ?: 1.0, 1.0)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(row.title, fontSize = 12.sp, color = Color.Gray, modifier = Modifier.width(96.dp), maxLines = 1)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((row.amount / peak).toFloat().coerceIn(0.02f, 1f))
                            .height(16.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(LogDropBlue.copy(alpha = (0.4 + 0.6 * row.share).toFloat().coerceIn(0f, 1f))),
                    )
                }
            }
        }
    }
}

object InsightsAggregator {
    fun direct(summary: InsightsSummary): InsightsChartData {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val points = summary.daily.mapNotNull { day -> parseOrNull(parser, day.date)?.let { InsightsPoint(it, day.amount) } }
        return InsightsChartData(points, categoryRows(summary.categories.sortedByDescending { it.amount }))
    }

    /**
     * Problems mode: smooths the daily series with an O(n²) kernel that is recomputed many times over,
     * creates a date parser per day and bubble-sorts the categories, on the main thread.
     *
     * Tuned for a mid-range phone: kernel passes repeat until about [MIN_BUSY_MS] have passed, and a pass
     * that would end after [MAX_BUSY_MS] is not started, so each recompute blocks the UI for roughly
     * 0.5–0.8 s (CPU and slow/frozen frames, below LogDrop's 1 s hang threshold).
     */
    fun inefficient(summary: InsightsSummary): InsightsChartData {
        val started = SystemClock.uptimeMillis()
        val daily = summary.daily
        val count = daily.size
        if (count == 0) return InsightsChartData(emptyList(), categoryRows(summary.categories))

        val smoothed = DoubleArray(count)
        var passes = 0
        var lastPass = 0L
        while (true) {
            val elapsed = SystemClock.uptimeMillis() - started
            if (passes > 0 && (elapsed >= MIN_BUSY_MS || elapsed + lastPass > MAX_BUSY_MS)) break
            val passStart = SystemClock.uptimeMillis()
            for (i in 0 until count) {
                var weighted = 0.0
                var weights = 0.0
                for (j in 0 until count) {
                    val distance = abs(i - j).toDouble() + (passes % 3) * 0.001
                    val weight = exp(-distance * distance / 2) * sqrt(1 + distance)
                    weighted += daily[j].amount * weight
                    weights += weight
                }
                smoothed[i] = if (weights > 0) weighted / weights else daily[i].amount
            }
            passes++
            lastPass = SystemClock.uptimeMillis() - passStart
        }

        val points = ArrayList<InsightsPoint>(count)
        for (i in 0 until count) {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parseOrNull(parser, daily[i].date) ?: continue
            // Keep the raw value on the chart; the smoothed one only nudges it so the work cannot be optimised away.
            points.add(InsightsPoint(date, daily[i].amount + smoothed[i] * 1e-9))
        }

        val categories = summary.categories.toMutableList()
        for (pass in categories.indices) {
            for (k in 0 until max(0, categories.size - 1 - pass)) {
                if (categories[k].amount < categories[k + 1].amount) {
                    val swap = categories[k]
                    categories[k] = categories[k + 1]
                    categories[k + 1] = swap
                }
            }
        }
        return InsightsChartData(points, categoryRows(categories))
    }

    private const val MIN_BUSY_MS = 500L
    private const val MAX_BUSY_MS = 800L

    private fun categoryRows(categories: List<CategorySpending>) = categories.map {
        InsightsCategoryRow(
            category = it.category,
            title = SpendingCategory.title(it.category),
            amount = it.amount,
            share = it.share,
            change = it.change,
        )
    }

    private fun parseOrNull(format: SimpleDateFormat, value: String): Date? =
        try {
            format.parse(value)
        } catch (_: ParseException) {
            null
        }
}
