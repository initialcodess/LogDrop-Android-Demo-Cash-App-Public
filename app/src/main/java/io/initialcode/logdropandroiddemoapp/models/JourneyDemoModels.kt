package io.initialcode.logdropandroiddemoapp.models

//
//  JourneyDemoModels.kt
//  LogDropAndroidDemoApp
//
//  Copyright (c) 2025 LogDrop.
//  @author Initial Code Software Solutions
//

import io.logdrop.sdk.LogDrop
import org.json.JSONArray
import org.json.JSONObject

/** GET/PUT /demo/profile */
data class CashProfile(
    val username: String,
    val accountTier: String,
    val preferredCurrency: String,
) {
    fun syncAttributes() {
        LogDrop.setCustomAttributes(
            mapOf("account_tier" to accountTier, "preferred_currency" to preferredCurrency)
        )
    }

    companion object {
        fun from(json: JSONObject) = CashProfile(
            username = json.optString("username"),
            accountTier = json.optString("accountTier", "standard"),
            preferredCurrency = json.optString("preferredCurrency", "USD"),
        )
    }
}

/** GET /demo/offers */
data class CashOffer(
    val id: String,
    val title: String,
    val subtitle: String,
    val benefit: String,
    val icon: String,
    val category: String,
    val detail: String,
    val action: String,
    val status: String,
) {
    companion object {
        fun from(json: JSONObject) = CashOffer(
            id = json.optString("id"),
            title = json.optString("title"),
            subtitle = json.optString("subtitle"),
            benefit = json.optString("benefit"),
            icon = json.optString("icon"),
            category = json.optString("category"),
            detail = json.optString("detail"),
            action = json.optString("action"),
            status = json.optString("status", "available"),
        )

        fun listFrom(array: JSONArray): List<CashOffer> = List(array.length()) { from(array.getJSONObject(it)) }
    }
}
