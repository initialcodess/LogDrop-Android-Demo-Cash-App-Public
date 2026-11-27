package io.initialcode.logdropandroiddemoapp.ui

//
//  ExchangeScreen.kt
//  LogDropAndroidDemoApp
//
//  Copyright (c) 2025 LogDrop.
//  @author Initial Code Software Solutions
//

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.initialcode.logdropandroiddemoapp.models.InsightsAPI
import io.initialcode.logdropandroiddemoapp.models.InsightsParser
import io.initialcode.logdropandroiddemoapp.models.LiveRate
import io.initialcode.logdropandroiddemoapp.models.LiveRatesResponse
import io.initialcode.logdropandroiddemoapp.ui.theme.LogDropBlue
import io.initialcode.logdropandroiddemoapp.ui.theme.White
import io.initialcode.logdropandroiddemoapp.utils.APIClient
import io.initialcode.logdropandroiddemoapp.utils.DemoControls
import io.initialcode.logdropandroiddemoapp.utils.LogDropLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "ExchangeScreen"

private val CURRENCY_NAMES = mapOf(
    "USD" to "US Dollar",
    "EUR" to "Euro",
    "GBP" to "British Pound",
    "TRY" to "Turkish Lira",
    "CHF" to "Swiss Franc",
    "JPY" to "Japanese Yen",
    "XAU" to "Gold (troy ounce)",
)

@Composable
fun ExchangeScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val apiClient = remember { APIClient.getInstance(context) }
    var response by remember { mutableStateOf<LiveRatesResponse?>(null) }
    var updatedText by remember { mutableStateOf("—") }
    var requestCount by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    val interval = DemoControls.ratePollingIntervalSeconds

    // Polls live rates until the screen goes away; restarts when the polling interval changes.
    LaunchedEffect(interval) {
        val timeFormat = DateFormat.getTimeInstance(DateFormat.MEDIUM)
        while (isActive) {
            try {
                response = InsightsParser.liveRates(apiClient.request(InsightsAPI.liveRates()))
                requestCount++
                error = null
                updatedText = timeFormat.format(Date())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (error == null) {
                    LogDropLogger.logWarning(TAG, "Live rates request failed: ${e.message}")
                }
                error = "Rates could not be refreshed"
            }
            delay(interval * 1_000L)
        }
    }

    val latestCount by rememberUpdatedState(requestCount)
    DisposableEffect(Unit) {
        onDispose { LogDropLogger.logInfo(TAG, "Exchange closed after $latestCount rate requests") }
    }

    CashScreen(title = "Exchange", screenName = "Exchange", onClose = onClose) { modifier ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "1 unit in ${response?.base ?: "USD"}",
                fontSize = 13.sp,
                color = Color.Gray,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(White),
            ) {
                val rates = response?.rates.orEmpty()
                rates.forEachIndexed { index, rate ->
                    RateRow(rate)
                    if (index < rates.lastIndex) HorizontalDivider(color = Color(0xFFE5E5EA))
                }
                if (response == null && error == null) {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = LogDropBlue)
                    }
                }
            }
            Text(
                "Updated $updatedText · refreshes every $interval s",
                fontSize = 13.sp,
                color = Color.Gray,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            error?.let { Text(it, fontSize = 13.sp, color = Color.Red, modifier = Modifier.padding(horizontal = 4.dp)) }
        }
    }
}

@Composable
private fun RateRow(rate: LiveRate) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(LogDropBlue),
            contentAlignment = Alignment.Center,
        ) {
            Text(rate.code, color = White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(CURRENCY_NAMES[rate.code] ?: rate.code, fontSize = 15.sp, color = Color.Black)
            Text("Buy ${price(rate.buy)} · Sell ${price(rate.sell)}", fontSize = 12.sp, color = Color.Gray)
        }
        val up = rate.change >= 0
        Text(
            (if (up) "▲ " else "▼ ") + String.format(Locale.US, "%+.2f %%", rate.change * 100),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (up) CashGreen else Color.Red,
        )
    }
}

/** Same precision as the backend: 2 decimals from 100, 4 from 1, else 6. */
private fun price(value: Double): String {
    val decimals = when {
        value >= 100 -> 2
        value >= 1 -> 4
        else -> 6
    }
    return String.format(Locale.US, "%.${decimals}f", value)
}
