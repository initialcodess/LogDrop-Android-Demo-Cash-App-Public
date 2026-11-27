package io.initialcode.logdropandroiddemoapp.utils

//
//  CashAppRouter.kt
//  LogDropAndroidDemoApp
//
//  Copyright (c) 2025 LogDrop.
//  @author Initial Code Software Solutions
//

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.initialcode.logdropandroiddemoapp.ui.HomeActivity
import io.logdrop.sdk.push.LogDropPushAction
import io.logdrop.sdk.push.LogDropPushCallbacks
import io.logdrop.sdk.push.LogDropPushDeeplinkHandler
import io.logdrop.sdk.push.LogDropPushPayload

/**
 * Routes `cashapp://` links (push actions and VIEW intents) to a tab or screen, like the iOS router:
 * `cashapp://offers/<offerId>`, `cashapp://payments`, `cashapp://bills`, `cashapp://home`.
 */
object CashAppRouter : LogDropPushDeeplinkHandler, LogDropPushCallbacks {
    private const val TAG = "CashAppRouter"

    const val TAB_HOME = 0
    const val TAB_PAYMENTS = 1
    const val TAB_OFFERS = 2
    const val TAB_EXIT = 3

    var tab by mutableIntStateOf(TAB_HOME)
    var offerId by mutableStateOf<String?>(null)
    var openBills by mutableStateOf(false)

    private val mainHandler = Handler(Looper.getMainLooper())

    fun route(uri: Uri?): Boolean {
        if (uri == null || uri.scheme?.lowercase() != "cashapp") return false
        val destination = uri.host?.lowercase()
        if (destination !in listOf("offers", "payments", "bills", "home")) return false
        mainHandler.post {
            when (destination) {
                "offers" -> {
                    offerId = uri.pathSegments.firstOrNull()
                    tab = TAB_OFFERS
                }
                "payments" -> tab = TAB_PAYMENTS
                "bills" -> {
                    tab = TAB_PAYMENTS
                    openBills = true
                }
                else -> tab = TAB_HOME
            }
        }
        return true
    }

    fun reset() {
        tab = TAB_HOME
        offerId = null
        openBills = false
    }

    override fun handle(context: Context, action: LogDropPushAction, push: LogDropPushPayload): Boolean {
        val target = action.target ?: return false
        val uri = runCatching { Uri.parse(target) }.getOrNull()
        if (!route(uri)) return false
        val intent = Intent(context, HomeActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        )
        context.startActivity(intent)
        return true
    }

    override fun onNotificationOpened(context: Context, push: LogDropPushPayload, nativeNotificationId: Int) {
        LogDropLogger.logInfo(TAG, "Customer opened a cash app notification")
    }

    override fun onNotificationReceived(context: Context, push: LogDropPushPayload, nativeNotificationId: Int) {
        LogDropLogger.logInfo(TAG, "Cash app notification received")
    }
}
