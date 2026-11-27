package io.initialcode.logdropandroiddemoapp.utils

//
//  ScreenTracking.kt
//  LogDropAndroidDemoApp
//
//  Copyright (c) 2025 LogDrop.
//  @author Initial Code Software Solutions
//

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import io.logdrop.sdk.LogDrop

/**
 * Names the Compose screens for LogDrop. All screens live in two Activities, so the SDK's automatic
 * Activity tracking cannot see them (it is turned off in [io.initialcode.logdropandroiddemoapp.LogDropAndroidDemoApp]).
 *
 * Every visible screen, sheet or full-screen overlay pushes its name while it is in the composition. The
 * newest one is the current screen; when it leaves (a sheet or overlay closes) the screen below it is
 * tracked again. Names are the same as on iOS and never contain user data.
 */
object ComposeScreenTracker {
    private class Entry(val token: Long, val name: String)

    private val stack = ArrayList<Entry>()
    private var nextToken = 0L

    /** Main thread. Returns the token for [pop]. */
    fun push(name: String): Long {
        val token = nextToken++
        stack.add(Entry(token, name))
        LogDrop.trackScreen(name)
        return token
    }

    /** Main thread. Re-tracks the screen below when the top screen leaves. */
    fun pop(token: Long) {
        val index = stack.indexOfFirst { it.token == token }
        if (index < 0) return
        val wasTop = index == stack.lastIndex
        stack.removeAt(index)
        if (wasTop) stack.lastOrNull()?.let { LogDrop.trackScreen(it.name) }
    }
}

/** Tracks [name] as the current LogDrop screen while this composable is shown (iOS `.logDropScreen`). */
@Composable
fun TrackScreen(name: String) {
    DisposableEffect(name) {
        val token = ComposeScreenTracker.push(name)
        onDispose { ComposeScreenTracker.pop(token) }
    }
}
