package io.initialcode.logdropandroiddemoapp.ui

//
//  CashComponents.kt
//  LogDropAndroidDemoApp
//
//  Copyright (c) 2025 LogDrop.
//  @author Initial Code Software Solutions
//

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.initialcode.logdropandroiddemoapp.models.SpendingCategory
import io.initialcode.logdropandroiddemoapp.ui.theme.LogDropBlue
import io.initialcode.logdropandroiddemoapp.ui.theme.White
import io.initialcode.logdropandroiddemoapp.utils.TrackScreen

val CashBackground = Color(0xFFF2F2F7)
val CashGreen = Color(0xFF34C759)
val CashOrange = Color(0xFFFF9500)

/**
 * A full-screen page shown above the tabs (the Android counterpart of the iOS sheets). It is drawn in
 * HomeActivity's own window, so LogDrop attributes its frames and freezes to [screenName].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashScreen(
    title: String,
    screenName: String,
    onClose: () -> Unit,
    closeLabel: String = "Done",
    closeEnabled: Boolean = true,
    containerColor: Color = CashBackground,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (Modifier) -> Unit,
) {
    TrackScreen(screenName)
    BackHandler(enabled = true) { if (closeEnabled) onClose() }
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            // Swallow taps so they never reach the tab below.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        containerColor = containerColor,
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.SemiBold, fontSize = 18.sp) },
                actions = {
                    actions()
                    TextButton(onClick = onClose, enabled = closeEnabled) {
                        Text(closeLabel, color = if (closeEnabled) LogDropBlue else Color.Gray)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = containerColor),
            )
        },
    ) { padding ->
        content(Modifier.padding(padding))
    }
}

@Composable
fun CashPrimaryButton(
    title: String,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !busy,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = ButtonDefaults.buttonColors(containerColor = LogDropBlue, disabledContainerColor = LogDropBlue.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(12.dp),
    ) {
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = White, strokeWidth = 2.dp)
        } else {
            Text(title, color = White, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 6.dp))
        }
    }
}

/** A white rounded card used by the journey, insights and settings screens. */
@Composable
fun CashCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(2.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(White)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** A small segmented control (iOS `.segmented` picker). */
@Composable
fun SegmentedPicker(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, LogDropBlue.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(if (isSelected) LogDropBlue else White)
                    .clickable(enabled = enabled && !isSelected) { onSelect(value) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (isSelected) White else if (enabled) Color.Black else Color.Gray,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Round badge with the first letter of a spending category. */
@Composable
fun CategoryBadge(category: String, modifier: Modifier = Modifier) {
    val title = SpendingCategory.title(category)
    Box(
        modifier = modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(LogDropBlue.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            title.firstOrNull()?.uppercase() ?: "•",
            color = LogDropBlue,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
        )
    }
}
