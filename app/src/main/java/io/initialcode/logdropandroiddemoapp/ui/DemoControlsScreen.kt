package io.initialcode.logdropandroiddemoapp.ui

//
//  DemoControlsScreen.kt
//  LogDropAndroidDemoApp
//
//  Copyright (c) 2025 LogDrop.
//  @author Initial Code Software Solutions
//

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.initialcode.logdropandroiddemoapp.BuildConfig
import io.initialcode.logdropandroiddemoapp.ui.theme.LogDropBlue
import io.initialcode.logdropandroiddemoapp.utils.DemoControls
import io.initialcode.logdropandroiddemoapp.utils.DemoImageCache
import io.initialcode.logdropandroiddemoapp.utils.DemoProblem
import kotlinx.coroutines.delay

@Composable
fun DemoControlsScreen(onClose: () -> Unit) {
    var cachedImages by remember { mutableIntStateOf(DemoImageCache.count) }
    LaunchedEffect(Unit) {
        while (true) {
            cachedImages = DemoImageCache.count
            delay(1_000)
        }
    }
    val switchColors = SwitchDefaults.colors(checkedTrackColor = LogDropBlue)

    CashScreen(title = "Demo Controls", screenName = "DemoControls", onClose = onClose) { modifier ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CashCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Problems mode", fontSize = 16.sp, color = Color.Black, modifier = Modifier.weight(1f))
                    Switch(
                        checked = DemoControls.problemsMode,
                        onCheckedChange = { DemoControls.setProblemsMode(it) },
                        colors = switchColors,
                    )
                }
            }
            Footnote(
                "Turns on every problem below unless it has its own setting. Use it to stage a \"bad release\" " +
                    "and watch App Health and anomalies compare versions."
            )

            SectionHeader("PROBLEMS")
            CashCard {
                DemoProblem.entries.forEachIndexed { index, problem ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(problem.title, fontSize = 16.sp, color = Color.Black)
                                if (DemoControls.hasOverride(problem)) {
                                    Text("Own setting", fontSize = 11.sp, color = LogDropBlue)
                                }
                            }
                            Switch(
                                checked = DemoControls.isOn(problem),
                                onCheckedChange = { DemoControls.set(problem, it) },
                                colors = switchColors,
                            )
                        }
                        Text(problem.explanation, fontSize = 12.sp, color = Color.Gray)
                    }
                    if (index < DemoProblem.entries.lastIndex) HorizontalDivider(color = Color(0xFFE5E5EA))
                }
                if (DemoControls.overrides.isNotEmpty()) {
                    TextButton(onClick = { DemoControls.clearOverrides() }) {
                        Text("Follow Problems mode for all", color = LogDropBlue)
                    }
                }
            }

            SectionHeader("BUILD")
            CashCard {
                InfoRow("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                InfoRow("Problems mode default", if (DemoControls.BUILD_DEFAULT) "On" else "Off")
                InfoRow("Cached card images", cachedImages.toString())
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(text, fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(start = 4.dp, top = 12.dp))
}

@Composable
private fun Footnote(text: String) {
    Text(text, fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(horizontal = 4.dp))
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row {
        Text(label, fontSize = 15.sp, color = Color.Black)
        Spacer(Modifier.weight(1f).width(8.dp))
        Text(value, fontSize = 15.sp, color = Color.Gray)
    }
}
