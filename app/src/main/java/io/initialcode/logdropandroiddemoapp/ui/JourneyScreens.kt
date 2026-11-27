package io.initialcode.logdropandroiddemoapp.ui

//
//  JourneyScreens.kt
//  LogDropAndroidDemoApp
//
//  Copyright (c) 2025 LogDrop.
//  @author Initial Code Software Solutions
//

import android.Manifest
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Build
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.initialcode.logdropandroiddemoapp.R
import io.initialcode.logdropandroiddemoapp.models.CashOffer
import io.initialcode.logdropandroiddemoapp.models.CashProfile
import io.initialcode.logdropandroiddemoapp.ui.theme.LogDropBlue
import io.initialcode.logdropandroiddemoapp.ui.theme.White
import io.initialcode.logdropandroiddemoapp.utils.APIClient
import io.initialcode.logdropandroiddemoapp.utils.CashAppRouter
import io.initialcode.logdropandroiddemoapp.utils.LogDropLogger
import io.initialcode.logdropandroiddemoapp.utils.TrackScreen
import io.logdrop.sdk.LogDrop
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale

private const val TAG = "JourneyScreens"

private val BILL_PROPERTIES = mapOf("provider" to "city_energy", "amount" to 48.5, "currency" to "USD")

// region Profile

@Composable
fun ProfileScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val apiClient = remember { APIClient.getInstance(context) }
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<CashProfile?>(null) }
    var tier by remember { mutableStateOf("standard") }
    var currency by remember { mutableStateOf("USD") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    var resetMessage by remember { mutableStateOf<String?>(null) }
    var uploadMessage by remember { mutableStateOf<String?>(null) }
    var notificationMessage by remember { mutableStateOf<String?>(null) }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationMessage = if (granted) "Notifications are on." else "Notifications are off. You can turn them on in Settings."
    }

    LaunchedEffect(Unit) {
        try {
            val p = CashProfile.from(apiClient.request("/demo/profile"))
            profile = p
            tier = p.accountTier
            currency = p.preferredCurrency
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message
        }
    }

    CashScreen(title = "Profile", screenName = "Profile", onClose = onClose) { modifier ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CashCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Person, contentDescription = null, tint = LogDropBlue, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(profile?.username ?: "Your account", fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = Color.Black)
                        Text("Make your account work for you", fontSize = 12.sp, color = Color.Gray)
                    }
                }
            }

            SectionTitle("ACCOUNT PREFERENCES")
            CashCard {
                Text("Account", fontSize = 15.sp, color = Color.Black)
                SegmentedPicker(
                    options = listOf("standard" to "Standard", "premium" to "Premium"),
                    selected = tier,
                    onSelect = { tier = it; saved = false },
                )
                Text("Preferred currency", fontSize = 15.sp, color = Color.Black)
                SegmentedPicker(
                    options = listOf("USD", "EUR", "GBP").map { it to it },
                    selected = currency,
                    onSelect = { currency = it; saved = false },
                )
            }

            CashCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                notificationMessage = "Notifications are on."
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Notifications, contentDescription = null, tint = LogDropBlue)
                    Spacer(Modifier.width(10.dp))
                    Text("Enable notifications", color = LogDropBlue, fontSize = 15.sp)
                }
                Text("Stay up to date with your payments and offers.", fontSize = 12.sp, color = Color.Gray)
                notificationMessage?.let { Text(it, fontSize = 12.sp, color = Color.Gray) }
            }

            CashPrimaryButton(
                title = if (saved) "Preferences saved" else "Save preferences",
                busy = busy,
                enabled = profile != null,
            ) {
                busy = true
                error = null
                scope.launch {
                    try {
                        val body = JSONObject().put("accountTier", tier).put("preferredCurrency", currency)
                        val p = CashProfile.from(apiClient.request("/demo/profile", "PUT", body))
                        profile = p
                        p.syncAttributes()
                        saved = true
                        LogDrop.trackCustomEvent(
                            "preferences_updated",
                            mapOf("account_tier" to tier, "preferred_currency" to currency)
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = e.message
                    }
                    busy = false
                }
            }
            error?.let { Text(it, color = Color.Red, fontSize = 14.sp) }

            SectionTitle("DEMO TOOLS")
            CashCard {
                TextButton(onClick = {
                    LogDropLogger.logInfo(TAG, "Manual log upload requested from demo tools")
                    LogDrop.sendLogs()
                    uploadMessage = "Log upload requested. Logs are sent in the background."
                }) { Text("Upload logs", color = LogDropBlue) }
                uploadMessage?.let { Text(it, fontSize = 12.sp, color = CashGreen) }

                TextButton(onClick = {
                    scope.launch {
                        resetMessage = try {
                            apiClient.request("/demo/reset-applications", "POST", JSONObject())
                            "Offers are ready for another walkthrough."
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            e.message
                        }
                    }
                }) { Text("Reset offer applications", color = LogDropBlue) }
                resetMessage?.let { Text(it, fontSize = 12.sp, color = Color.Gray) }

                TextButton(onClick = {
                    LogDropLogger.logInfo(TAG, "User triggered the profile crash demonstration")
                    throw RuntimeException("unexpected nil value while loading profile") // CRASH (demo)
                }) { Text("Trigger profile crash", color = Color.Red) }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
}

// endregion

// region Offers

/** The Offers tab. [reloadKey] changes when an offer detail closes, like the iOS sheet's onDismiss reload. */
@Composable
fun OffersView(reloadKey: Int, onOpenOffer: (CashOffer) -> Unit, modifier: Modifier = Modifier) {
    TrackScreen("Offers")
    val context = LocalContext.current
    val apiClient = remember { APIClient.getInstance(context) }
    var offers by remember { mutableStateOf<List<CashOffer>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var retryKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey, retryKey) {
        loading = true
        error = null
        try {
            offers = CashOffer.listFrom(apiClient.requestArray("/demo/offers"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Offers could not be loaded"
        }
        loading = false
    }

    // A push or link to cashapp://offers/<id> opens that offer once the list is loaded.
    val requestedOffer = CashAppRouter.offerId
    LaunchedEffect(requestedOffer, offers) {
        val id = requestedOffer ?: return@LaunchedEffect
        val offer = offers.firstOrNull { it.id == id } ?: return@LaunchedEffect
        CashAppRouter.offerId = null
        onOpenOffer(offer)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CashBackground)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("FOR YOUR EVERYDAY", fontSize = 12.sp, color = Color.Gray)
            Text("A little more from your money", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Text("Explore benefits designed around your account.", fontSize = 15.sp, color = Color.Gray)
        }
        if (loading && offers.isEmpty()) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = LogDropBlue)
            }
        }
        error?.let { message ->
            Column {
                Text(message, color = Color.Red)
                TextButton(onClick = { retryKey++ }) { Text("Try again", color = LogDropBlue) }
            }
        }
        offers.forEach { offer ->
            OfferCard(offer) { onOpenOffer(offer) }
        }
    }
}

@Composable
private fun OfferCard(offer: CashOffer, onClick: () -> Unit) {
    val statusLabel = when (offer.status) {
        "completed" -> if (offer.id == "premium") "REQUESTED" else "ACTIVATED"
        "started" -> "IN PROGRESS"
        else -> "FOR YOU"
    }
    CashCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OfferIcon(Modifier.size(28.dp), LogDropBlue)
            Spacer(Modifier.weight(1f))
            Text(
                statusLabel,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = LogDropBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(LogDropBlue.copy(alpha = 0.1f))
                    .padding(8.dp),
            )
        }
        Text(offer.subtitle, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)
        Text(offer.benefit, fontSize = 15.sp, color = Color.Gray)
        Row {
            Text(
                if (offer.status == "started") "Continue application" else "View offer",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = LogDropBlue,
            )
            Spacer(Modifier.weight(1f))
            Image(
                painter = painterResource(id = R.drawable.ic_arrow_right),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                colorFilter = ColorFilter.tint(LogDropBlue),
            )
        }
    }
}

@Composable
private fun OfferIcon(modifier: Modifier, tint: Color) {
    Image(
        painter = painterResource(id = R.drawable.ic_offers),
        contentDescription = null,
        modifier = modifier,
        colorFilter = ColorFilter.tint(tint),
    )
}

@Composable
fun OfferDetailScreen(offer: CashOffer, onClose: () -> Unit) {
    val context = LocalContext.current
    val apiClient = remember { APIClient.getInstance(context) }
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(offer.status) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var accepted by remember { mutableStateOf(false) }
    val properties = remember(offer) { mapOf("offer_id" to offer.id, "offer_category" to offer.category) }

    LaunchedEffect(offer.id) {
        LogDrop.trackCustomEvent("offer_viewed", properties)
    }

    fun update(newStatus: String) {
        busy = true
        error = null
        scope.launch {
            try {
                val result = apiClient.request(
                    "/demo/offers/${offer.id}/application",
                    "POST",
                    JSONObject().put("status", newStatus)
                )
                val previous = status
                status = result.optString("status", previous)
                if (status != previous) {
                    LogDrop.trackCustomEvent(
                        if (status == "started") "offer_application_started" else "offer_application_completed",
                        properties
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message
            }
            busy = false
        }
    }

    CashScreen(
        title = "Offer details",
        screenName = "OfferDetail",
        onClose = onClose,
        closeLabel = "Close",
        closeEnabled = !busy,
        containerColor = White,
    ) { modifier ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(Color.Black, LogDropBlue))),
                contentAlignment = Alignment.BottomStart,
            ) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OfferIcon(Modifier.size(36.dp), White)
                    Text(offer.subtitle, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = White)
                }
            }
            Text(offer.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Text(offer.detail, color = Color.Gray)

            when (status) {
                "completed" -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = CashGreen)
                        Spacer(Modifier.width(8.dp))
                        Text("You're all set", fontSize = 20.sp, color = CashGreen)
                    }
                    Text("Your request is saved. You can review other offers anytime.", color = Color.Gray)
                    CashPrimaryButton(title = "Done", onClick = onClose)
                }
                "started" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CashBackground)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Review your request", fontWeight = FontWeight.SemiBold, color = Color.Black)
                        Text("✓  ${offer.subtitle}", color = Color.Black)
                        Text("✓  Use your existing account", color = Color.Black)
                        Row(
                            modifier = Modifier.clickable { accepted = !accepted },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = accepted,
                                onCheckedChange = { accepted = it },
                                colors = CheckboxDefaults.colors(checkedColor = LogDropBlue),
                            )
                            Text("I have reviewed the offer details", color = Color.Black)
                        }
                    }
                    CashPrimaryButton(title = offer.action, busy = busy, enabled = accepted) { update("completed") }
                    TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                        Text("Finish later", color = LogDropBlue)
                    }
                }
                else -> CashPrimaryButton(title = "Get started", busy = busy) { update("started") }
            }
            error?.let { Text(it, fontSize = 14.sp, color = Color.Red) }
        }
    }
}

// endregion

// region Add money

@Composable
fun AddMoneyScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val apiClient = remember { APIClient.getInstance(context) }
    val scope = rememberCoroutineScope()
    var amount by remember { mutableIntStateOf(100) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var succeeded by remember { mutableStateOf(false) }

    CashScreen(
        title = "Add money",
        screenName = "AddMoney",
        onClose = onClose,
        closeLabel = "Close",
        closeEnabled = !busy,
        containerColor = White,
    ) { modifier ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_add_circle),
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                colorFilter = ColorFilter.tint(LogDropBlue),
            )
            Text("Top up your wallet", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Text("Choose an amount to add to your cash account.", color = Color.Gray)
            SegmentedPicker(
                options = listOf(50, 100, 500).map { it.toString() to "$$it" },
                selected = amount.toString(),
                onSelect = { amount = it.toInt() },
                enabled = !busy && !succeeded,
            )
            Text("Demo funds only. No card will be charged.", fontSize = 12.sp, color = Color.Gray)
            message?.let { Text(it, color = if (succeeded) CashGreen else Color.Red) }
            Spacer(Modifier.weight(1f))
            CashPrimaryButton(title = if (succeeded) "Done" else "Add $$amount", busy = busy) {
                if (succeeded) {
                    onClose()
                    return@CashPrimaryButton
                }
                busy = true
                message = null
                scope.launch {
                    try {
                        val result = apiClient.request("/demo/add-money", "POST", JSONObject().put("amount", amount))
                        succeeded = result.optBoolean("success", false)
                        message = String.format(Locale.US, "Your balance is now $%.2f", result.optDouble("balance", 0.0))
                        LogDrop.trackCustomEvent("money_added", mapOf("amount" to amount, "currency" to "USD"))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        message = e.message
                    }
                    busy = false
                }
            }
        }
    }
}

// endregion

// region Bill payment (web page with a JavaScript bridge)

/**
 * Receives `cashBill` messages from the bill page. The page posts through iOS's
 * `window.webkit.messageHandlers.cashBill`; [BILL_BRIDGE_SHIM] maps that onto this interface.
 */
private class CashBillBridge(private val onMessage: (JSONObject) -> Unit) {
    @JavascriptInterface
    fun postMessage(message: String) {
        val body = runCatching { JSONObject(message) }.getOrNull() ?: return
        onMessage(body)
    }
}

private const val BILL_BRIDGE_NAME = "cashBill"

/** Gives the page the same `cashBill` message handler it uses on iOS. */
private const val BILL_BRIDGE_SHIM = """
(function () {
  if (!window.$BILL_BRIDGE_NAME) return;
  window.webkit = window.webkit || {};
  window.webkit.messageHandlers = window.webkit.messageHandlers || {};
  window.webkit.messageHandlers.$BILL_BRIDGE_NAME = {
    postMessage: function (message) { window.$BILL_BRIDGE_NAME.postMessage(JSON.stringify(message)); }
  };
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BillPaymentScreen(onClose: () -> Unit) {
    LaunchedEffect(Unit) {
        LogDrop.trackCustomEvent("bill_payment_started", BILL_PROPERTIES)
    }
    var webView by remember { mutableStateOf<WebView?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                removeJavascriptInterface(BILL_BRIDGE_NAME)
                stopLoading()
                destroy()
            }
        }
    }

    CashScreen(title = "Pay a bill", screenName = "BillPayment", onClose = onClose, containerColor = White) { modifier ->
        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = { context ->
                var reported = false
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    addJavascriptInterface(
                        CashBillBridge { body ->
                            post {
                                if (!reported && body.optString("event") == "bill_paid") {
                                    reported = true
                                    LogDrop.trackCustomEvent("bill_payment_completed", BILL_PROPERTIES)
                                }
                            }
                        },
                        BILL_BRIDGE_NAME,
                    )
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                            view.evaluateJavascript(BILL_BRIDGE_SHIM, null)
                        }

                        override fun onPageFinished(view: WebView, url: String?) {
                            view.evaluateJavascript(BILL_BRIDGE_SHIM, null)
                        }

                        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                            if (request.isForMainFrame) {
                                LogDropLogger.logError(TAG, "Bill page failed to load: ${error.description}")
                            }
                        }
                    }
                    loadUrl("${APIClient.BASE_URL}/demo/bills/page")
                    webView = this
                }
            },
        )
    }
}

// endregion
