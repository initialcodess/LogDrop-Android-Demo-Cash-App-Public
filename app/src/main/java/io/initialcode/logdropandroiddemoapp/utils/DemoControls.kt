package io.initialcode.logdropandroiddemoapp.utils

//
//  DemoControls.kt
//  LogDropAndroidDemoApp
//
//  Copyright (c) 2025 LogDrop.
//  @author Initial Code Software Solutions
//

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import io.initialcode.logdropandroiddemoapp.BuildConfig
import io.logdrop.sdk.LogDrop

/** A deliberate performance problem the demo can switch on to show regressions in LogDrop App Health. */
enum class DemoProblem(
    /** Same raw values as the iOS demo; used in the SharedPreferences keys. */
    val rawValue: String,
    val title: String,
    val explanation: String,
    /** The `problem` property of the `demo_problem_changed` event (same as iOS). */
    val eventName: String,
) {
    StatementMainThread(
        "statementMainThread",
        "Statement on main thread",
        "Statement parses and formats the full 12-month response on the main thread (org.json, a date and " +
            "currency formatter per row, string building). Shows as freezes and frozen frames on Statement.",
        "statement_main_thread",
    ),
    InsightsMainThread(
        "insightsMainThread",
        "Inefficient insights chart",
        "Insights recomputes the chart with a deliberately inefficient loop on the main thread on every " +
            "open and period change. Shows as CPU and slow frames on Insights.",
        "insights_main_thread",
    ),
    FastRatePolling(
        "fastRatePolling",
        "Poll rates every second",
        "Exchange polls live rates every 1 s instead of every 15 s. Shows as more requests per session, " +
            "data usage and battery drain.",
        "fast_rate_polling",
    ),
    LargeImageCache(
        "largeImageCache",
        "Large image cache",
        "Home keeps ${DemoImageCache.IMAGE_COUNT} generated ${DemoImageCache.IMAGE_SIDE}×${DemoImageCache.IMAGE_SIDE} " +
            "bitmaps (about ${DemoImageCache.TOTAL_MB} MB) in memory. Shows as higher memory use.",
        "large_image_cache",
    ),
    SlowBackend(
        "slowBackend",
        "Slow backend",
        "Statement, Insights and Exchange send mode=slow, so the backend does extra work. Shows as backend " +
            "time in HTTP traces.",
        "slow_backend",
    ),
}

/**
 * Demo Controls: the Problems mode master switch plus per-problem overrides, persisted in SharedPreferences.
 *
 * The master switch starts from the `LD_DEMO_PROBLEMS_DEFAULT` BuildConfig field (Gradle property
 * `demoProblemsDefault`, default false). It is applied on first launch and again whenever a newly installed
 * build ships a different default, so updating the "good" release to the "bad" one turns Problems mode on
 * without touching the device. A per-problem override, when set, wins over the master switch.
 */
object DemoControls {
    private const val PREFS_NAME = "demo_controls"
    private const val MASTER_KEY = "demo.problemsMode"
    private const val APPLIED_DEFAULT_KEY = "demo.problemsModeAppliedBuildDefault"
    private fun overrideKey(problem: DemoProblem) = "demo.problem.${problem.rawValue}"

    private var prefs: SharedPreferences? = null

    /** The Problems mode default this build ships with. */
    val BUILD_DEFAULT: Boolean = BuildConfig.LD_DEMO_PROBLEMS_DEFAULT

    private var problemsModeState by mutableStateOf(false)

    /** The master switch; change it with [setProblemsMode]. */
    val problemsMode: Boolean get() = problemsModeState

    /** Per-problem overrides; a missing key follows [problemsMode]. */
    val overrides = mutableStateMapOf<DemoProblem, Boolean>()

    /** Call once from Application.onCreate. */
    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        this.prefs = prefs

        val applied = if (prefs.contains(APPLIED_DEFAULT_KEY)) prefs.getBoolean(APPLIED_DEFAULT_KEY, false) else null
        if (applied != BUILD_DEFAULT) {
            // First launch, or a build with a different default was installed: start from the build default.
            prefs.edit {
                putBoolean(MASTER_KEY, BUILD_DEFAULT)
                putBoolean(APPLIED_DEFAULT_KEY, BUILD_DEFAULT)
                DemoProblem.entries.forEach { remove(overrideKey(it)) }
            }
        }

        problemsModeState = prefs.getBoolean(MASTER_KEY, BUILD_DEFAULT)
        overrides.clear()
        DemoProblem.entries.forEach { problem ->
            val key = overrideKey(problem)
            if (prefs.contains(key)) overrides[problem] = prefs.getBoolean(key, false)
        }
    }

    fun isOn(problem: DemoProblem): Boolean = overrides[problem] ?: problemsMode

    fun hasOverride(problem: DemoProblem): Boolean = overrides.containsKey(problem)

    /** The `mode` query parameter for the demo insights and rates endpoints. */
    val backendMode: String get() = if (isOn(DemoProblem.SlowBackend)) "slow" else "normal"

    /** Seconds between live rate requests on Exchange. */
    val ratePollingIntervalSeconds: Int get() = if (isOn(DemoProblem.FastRatePolling)) 1 else 15

    fun setProblemsMode(enabled: Boolean) {
        problemsModeState = enabled
        prefs?.edit { putBoolean(MASTER_KEY, enabled) }
        LogDrop.trackCustomEvent("demo_problems_mode_changed", mapOf("enabled" to enabled))
        applySideEffects()
    }

    fun set(problem: DemoProblem, enabled: Boolean) {
        overrides[problem] = enabled
        prefs?.edit { putBoolean(overrideKey(problem), enabled) }
        LogDrop.trackCustomEvent(
            "demo_problem_changed",
            mapOf("problem" to problem.eventName, "enabled" to enabled)
        )
        applySideEffects()
    }

    fun clearOverrides() {
        overrides.clear()
        prefs?.edit { DemoProblem.entries.forEach { remove(overrideKey(it)) } }
        applySideEffects()
    }

    private fun applySideEffects() {
        if (!isOn(DemoProblem.LargeImageCache)) {
            DemoImageCache.clear()
        }
    }
}
