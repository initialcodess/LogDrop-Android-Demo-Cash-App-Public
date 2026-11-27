package io.initialcode.logdropandroiddemoapp.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import androidx.core.content.edit
import io.initialcode.logdropandroiddemoapp.R
import io.initialcode.logdropandroiddemoapp.ui.theme.LogDropAndroidDemoAppTheme
import io.initialcode.logdropandroiddemoapp.ui.theme.LogDropBlue
import io.initialcode.logdropandroiddemoapp.ui.theme.White
import io.initialcode.logdropandroiddemoapp.models.CashOffer
import io.initialcode.logdropandroiddemoapp.models.CashProfile
import io.initialcode.logdropandroiddemoapp.utils.APIClient
import io.initialcode.logdropandroiddemoapp.utils.CacheManager
import io.initialcode.logdropandroiddemoapp.utils.CashAppRouter
import io.initialcode.logdropandroiddemoapp.utils.DemoControls
import io.initialcode.logdropandroiddemoapp.utils.DemoImageCache
import io.initialcode.logdropandroiddemoapp.utils.DemoProblem
import io.initialcode.logdropandroiddemoapp.utils.DummyData
import io.initialcode.logdropandroiddemoapp.utils.LogDropLogger
import io.initialcode.logdropandroiddemoapp.utils.TrackScreen
import io.logdrop.sdk.LogDrop
import io.logdrop.sdk.LogDropCallback
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

//
//  HomeActivity.kt
//  LogDropAndroidDemoApp
//
//  Copyright (c) 2025 LogDrop.
//  @author Initial Code Software Solutions
//

private const val TAG = "HomeActivity"

/** Full-screen pages opened above the tabs (the iOS sheets). */
sealed interface CashDestination {
    data object Profile : CashDestination
    data object AddMoney : CashDestination
    data object Statement : CashDestination
    data object Insights : CashDestination
    data object Exchange : CashDestination
    data object DemoControls : CashDestination
    data object BillPayment : CashDestination
    data class OfferDetail(val offer: CashOffer) : CashDestination
}

class HomeActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (CacheManager.getInstance(this).getString("access_token") == null) {
            // A link or push opened Home without a session: sign in first.
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        if (savedInstanceState == null) CashAppRouter.route(intent?.data)
        setContent {
            LogDropAndroidDemoAppTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = White
                ) {
                    HomeView()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        LogDrop.onNewIntent(this, intent)
        CashAppRouter.route(intent.data)
    }
}

@Composable
fun HomeView() {
    val context = LocalContext.current
    val apiClient = remember { APIClient.getInstance(context) }
    val selectedTab = CashAppRouter.tab
    var destination by remember { mutableStateOf<CashDestination?>(null) }
    var dashboardReloadKey by remember { mutableIntStateOf(0) }
    var offersReloadKey by remember { mutableIntStateOf(0) }

    // Sync the account preferences as LogDrop user attributes (same as iOS).
    LaunchedEffect(Unit) {
        try {
            val profile = CashProfile.from(apiClient.request("/demo/profile"))
            LogDrop.userUpdate(profile.username, object : LogDropCallback {
                override fun onSuccess() = profile.syncAttributes()
                override fun onFailure(message: String?) = Unit
            })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LogDropLogger.logWarning(TAG, "Could not sync account preferences: ${e.message}")
        }
    }

    // cashapp://bills opens the bill page on Payments.
    LaunchedEffect(CashAppRouter.openBills) {
        if (CashAppRouter.openBills) {
            CashAppRouter.openBills = false
            destination = CashDestination.BillPayment
        }
    }

    val navItemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = LogDropBlue,
        unselectedIconColor = Color.Gray,
        selectedTextColor = LogDropBlue,
        unselectedTextColor = Color.Gray,
        indicatorColor = Color.Transparent
    )

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = White,
            bottomBar = {
                NavigationBar(containerColor = White) {
                    TabItem(selectedTab == CashAppRouter.TAB_HOME, R.drawable.ic_home, "Home", navItemColors) {
                        CashAppRouter.tab = CashAppRouter.TAB_HOME
                        LogDropLogger.logInfo(TAG, "Home screen opened")
                    }
                    TabItem(selectedTab == CashAppRouter.TAB_PAYMENTS, R.drawable.ic_payments, "Payments", navItemColors) {
                        CashAppRouter.tab = CashAppRouter.TAB_PAYMENTS
                        LogDropLogger.logDebug(TAG, "Payments screen opened")
                    }
                    TabItem(selectedTab == CashAppRouter.TAB_OFFERS, R.drawable.ic_offers, "Offers", navItemColors) {
                        CashAppRouter.tab = CashAppRouter.TAB_OFFERS
                    }
                    TabItem(selectedTab == CashAppRouter.TAB_EXIT, R.drawable.ic_exit, "Exit", navItemColors) {
                        CashAppRouter.tab = CashAppRouter.TAB_EXIT
                    }
                }
            }
        ) { paddingValues ->
            Box(Modifier.fillMaxSize().padding(paddingValues)) {
                when (selectedTab) {
                    CashAppRouter.TAB_HOME -> HomeTab(
                        reloadKey = dashboardReloadKey,
                        onOpen = { destination = it }
                    )
                    CashAppRouter.TAB_PAYMENTS -> PaymentsView(onPayBill = { destination = CashDestination.BillPayment })
                    CashAppRouter.TAB_OFFERS -> OffersView(
                        reloadKey = offersReloadKey,
                        onOpenOffer = { destination = CashDestination.OfferDetail(it) }
                    )
                    else -> ExitView()
                }
            }
        }

        val close = { destination = null }
        when (val current = destination) {
            null -> Unit
            CashDestination.Profile -> ProfileScreen(onClose = close)
            CashDestination.AddMoney -> AddMoneyScreen(onClose = {
                destination = null
                dashboardReloadKey++
            })
            CashDestination.Statement -> StatementScreen(onClose = close)
            CashDestination.Insights -> InsightsScreen(onClose = close)
            CashDestination.Exchange -> ExchangeScreen(onClose = close)
            CashDestination.DemoControls -> DemoControlsScreen(onClose = close)
            CashDestination.BillPayment -> BillPaymentScreen(onClose = close)
            is CashDestination.OfferDetail -> OfferDetailScreen(current.offer, onClose = {
                destination = null
                offersReloadKey++
            })
        }
    }
}

@Composable
private fun RowScope.TabItem(
    selected: Boolean,
    iconRes: Int,
    label: String,
    colors: NavigationBarItemColors,
    onClick: () -> Unit
) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = label,
                modifier = Modifier.size(24.dp),
                colorFilter = ColorFilter.tint(LocalContentColor.current)
            )
        },
        label = { Text(label) },
        colors = colors
    )
}

@Composable
fun HomeTab(reloadKey: Int, onOpen: (CashDestination) -> Unit, modifier: Modifier = Modifier) {
    TrackScreen("Home")
    val context = LocalContext.current
    val apiClient = remember { APIClient.getInstance(context) }

    var balance by remember { mutableStateOf("$0.00") }
    var cardNumber by remember { mutableStateOf("**** **** **** ****") }
    var cardHolder by remember { mutableStateOf("-") }
    var expiryDate by remember { mutableStateOf("--/--") }
    var accountNumber by remember { mutableStateOf("•••• ••••") }
    var transactions by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        LogDropLogger.logInfo(TAG, "Home screen opened")
        if (DemoControls.isOn(DemoProblem.LargeImageCache)) DemoImageCache.warmUp()
    }

    LaunchedEffect(reloadKey) {
        try {
            val response = apiClient.request("/dashboard", "GET")
            val account = response.getJSONObject("account")
            balance = "$" + account.getString("balance")
            accountNumber = "•••• " + account.getString("accountNumber").takeLast(4)

            val cards = response.optJSONArray("cards")
            if (cards != null && cards.length() > 0) {
                val card = cards.getJSONObject(0)
                cardNumber = card.getString("cardNumber")
                cardHolder = card.getString("cardHolder")
                expiryDate = card.getString("expiryDate")
            }

            val txArray = response.optJSONArray("transactions")
            if (txArray != null) {
                transactions = List(minOf(txArray.length(), 10)) { txArray.getJSONObject(it) }
            }
            isLoading = false
            LogDropLogger.logInfo(TAG, "Dashboard data loaded successfully")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            isLoading = false
            LogDropLogger.logError(TAG, "Dashboard request failed: ${e.message}")
        }
    }

    if (isLoading) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(White),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = LogDropBlue)
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(White)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_profile),
                    contentDescription = "Profile",
                    tint = Color.Gray,
                    modifier = Modifier
                        .size(28.dp)
                        .clickable {
                            LogDropLogger.logInfo(TAG, "User tapped on profile icon")
                            onOpen(CashDestination.Profile)
                        }
                )

                Icon(
                    painter = painterResource(id = R.drawable.ic_settings),
                    contentDescription = "Settings",
                    tint = LogDropBlue,
                    modifier = Modifier
                        .size(24.dp)
                        .clickable {
                            LogDropLogger.logDebug(TAG, "Demo controls opened")
                            onOpen(CashDestination.DemoControls)
                        }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "CURRENT ACCOUNT",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )

                    Text(
                        text = balance,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp),
                        color = Color.Black
                    )

                    LaunchedEffect(balance) {
                        LogDropLogger.logInfo(TAG, "Balance displayed: $balance")
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color.Black, LogDropBlue)
                                )
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = cardNumber,
                                color = White
                            )
                            Text(
                                text = cardHolder,
                                color = White.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                text = expiryDate,
                                color = White.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        Image(
                            painter = painterResource(id = R.drawable.ic_vector_logo),
                            contentDescription = "App Logo",
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(width = 50.dp, height = 50.dp)
                                .padding(8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    colors = CardDefaults.cardColors(containerColor = White)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_creditcard),
                            contentDescription = "Credit Card",
                            modifier = Modifier.size(24.dp),
                            tint = LogDropBlue
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Column {
                            Text(
                                text = "Current Account",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                            Text(
                                text = accountNumber,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Gray
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        Button(
                            onClick = {
                                LogDropLogger.logInfo(TAG, "Manage button tapped")
                                simulateApiCall()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LogDropBlue.copy(alpha = 0.1f)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Manage",
                                color = LogDropBlue
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                HomeActionGroup {
                    PaymentActionRow(
                        icon = R.drawable.ic_add_circle,
                        title = "Add money",
                        subtitle = "Top up your cash account",
                        color = LogDropBlue
                    ) { onOpen(CashDestination.AddMoney) }
                }

                Spacer(modifier = Modifier.height(20.dp))

                HomeActionGroup {
                    PaymentActionRow(
                        icon = R.drawable.ic_statement,
                        title = "Statement",
                        subtitle = "Your last 12 months",
                        color = LogDropBlue
                    ) { onOpen(CashDestination.Statement) }
                    HorizontalDivider(color = Color(0xFFE0E0E0))
                    PaymentActionRow(
                        icon = R.drawable.ic_chart,
                        title = "Insights",
                        subtitle = "Where your money goes",
                        color = CashOrange
                    ) { onOpen(CashDestination.Insights) }
                    HorizontalDivider(color = Color(0xFFE0E0E0))
                    PaymentActionRow(
                        icon = R.drawable.ic_exchange,
                        title = "Exchange",
                        subtitle = "Live currency and gold rates",
                        color = CashGreen
                    ) { onOpen(CashDestination.Exchange) }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Transactions",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.Black
                    )

                    LaunchedEffect(Unit) {
                        LogDropLogger.logDebug(TAG, "Transactions list appeared")
                    }

                    TextButton(
                        onClick = {
                            LogDropLogger.logInfo(TAG, "See All transactions tapped")
                            onOpen(CashDestination.Statement)
                        }
                    ) {
                        Text(
                            text = "See All",
                            style = MaterialTheme.typography.labelSmall,
                            color = LogDropBlue
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    transactions.forEach { tx ->
                        val type = tx.optString("type", "EXPENSE")
                        val isExpense = type == "EXPENSE"
                        val iconRes = if (isExpense) R.drawable.ic_subs else R.drawable.ic_salary
                        val amountText = if (isExpense) "-$" + tx.optString("amount") else "+$" + tx.optString("amount")
                        val amountColor = if (isExpense) Color.Black else Color(0xFF4CAF50)

                        TransactionRow(
                            iconRes = iconRes,
                            title = tx.optString("title"),
                            type = type,
                            amount = amountText,
                            amountColor = amountColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun HomeActionGroup(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = White),
        content = content
    )
}

@Composable
fun TransactionRow(
    iconRes: Int,
    title: String,
    type: String,
    amount: String,
    amountColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            modifier = Modifier.size(24.dp),
            tint = LogDropBlue
        )

        Spacer(modifier = Modifier.width(8.dp))

        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Black
            )
            Text(
                text = type,
                style = MaterialTheme.typography.labelSmall,
                color = Color.Gray
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Text(
            text = amount,
            color = amountColor,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ExitView(modifier: Modifier = Modifier) {
    val context = LocalContext.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Button(
            onClick = {
                LogDropLogger.logWarning(TAG, "Exit tapped, logging out")
                context.getSharedPreferences("logdrop_cache", Context.MODE_PRIVATE).edit { remove("access_token") }
                CashAppRouter.reset()

                val intent = Intent(context, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                context.startActivity(intent)
            },
            colors = ButtonDefaults.buttonColors(containerColor = LogDropBlue),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text("Exit", color = White)
        }
    }
}

private fun simulateApiCall() {
    LogDropLogger.logDebug(TAG, "API request started: POST /v1/account/manage")
    Handler(Looper.getMainLooper()).postDelayed({
        LogDropLogger.logError(TAG, "API request failed: ${DummyData.failedApiResponse}")
    }, 1500)
}
