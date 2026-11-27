package io.initialcode.logdropandroiddemoapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.initialcode.logdropandroiddemoapp.ui.theme.LogDropBlue
import io.initialcode.logdropandroiddemoapp.ui.theme.White
import io.initialcode.logdropandroiddemoapp.utils.APIClient
import io.initialcode.logdropandroiddemoapp.utils.BackendException
import io.initialcode.logdropandroiddemoapp.utils.LogDropLogger
import io.initialcode.logdropandroiddemoapp.utils.TrackScreen
import io.logdrop.sdk.LogDrop
import io.logdrop.sdk.LogFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.roundToLong

private const val TAG = "SendFundsSheet"

private fun parseAmount(text: String): Double? =
    text.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

/**
 * The Send Funds sheet. [entryPoint] (`send_funds` or `pay_fast`) and [transferId] identify the transfer in
 * the `transfer_*` custom events, which match the iOS demo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SendFundsSheet(
    initialUsername: String,
    entryPoint: String,
    transferId: String,
    onDismiss: () -> Unit,
    onTransferSuccess: (username: String) -> Unit,
    sendFundsFlow: LogFlow
) {
    TrackScreen("SendFunds")

    var username by remember { mutableStateOf(initialUsername) }
    var message by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    var transferCompleted by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val apiClient = remember { APIClient.getInstance(context) }

    val processing by rememberUpdatedState(isProcessing)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !processing }
    )

    // The sheet left without a completed transfer: the same transfer_cancelled event as iOS.
    val latestAmount by rememberUpdatedState(amount)
    val completed by rememberUpdatedState(transferCompleted)
    DisposableEffect(transferId) {
        onDispose {
            if (!completed) {
                LogDrop.trackCustomEvent(
                    "transfer_cancelled",
                    mapOf(
                        "entry_point" to entryPoint,
                        "currency" to "USD",
                        "transfer_id" to transferId,
                        "amount" to (parseAmount(latestAmount) ?: 0.0)
                    )
                )
            }
        }
    }

    fun performTransfer() {
        val amountValue = parseAmount(amount)
        if (amountValue == null || amountValue <= 0) {
            errorMessage = "Enter an amount greater than zero"
            return
        }
        val rounded = (amountValue * 100).roundToLong() / 100.0
        val eventProperties = mapOf(
            "amount" to rounded,
            "currency" to "USD",
            "entry_point" to entryPoint,
            "transfer_id" to transferId
        )
        LogDrop.trackCustomEvent("transfer_submitted", eventProperties)

        isProcessing = true
        errorMessage = null
        LogDropLogger.logInfo(TAG, "Transfer request initiated for $username with amount $amount", sendFundsFlow)

        coroutineScope.launch {
            try {
                val requestBody = JSONObject().apply {
                    put("receiverUsername", username)
                    put("amount", rounded)
                    put("message", message)
                }
                val response = apiClient.request("/transactions/transfer", "POST", requestBody)
                if (!response.optBoolean("success", false)) {
                    throw BackendException("Transfer could not be completed")
                }
                LogDrop.trackCustomEvent("transfer_completed", eventProperties)
                LogDropLogger.logInfo(TAG, "Transfer to $username successful", sendFundsFlow)
                transferCompleted = true
                isProcessing = false
                onTransferSuccess(username)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val reason = if (e is BackendException) "transfer_rejected" else "connection_error"
                LogDrop.trackCustomEvent("transfer_failed", eventProperties + ("reason_code" to reason))
                isProcessing = false
                errorMessage = e.message ?: "An error occurred during transfer"
                LogDropLogger.logError(TAG, "Transfer failed: ${e.message}", sendFundsFlow)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            LogDropLogger.logInfo(TAG, "Send Funds sheet closed", sendFundsFlow)
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = White,
        modifier = Modifier.imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        LogDropLogger.logInfo(TAG, "Send Funds sheet closed", sendFundsFlow)
                        onDismiss()
                    },
                    enabled = !isProcessing
                ) {
                    Text("✕", color = LogDropBlue, fontSize = 20.sp)
                }
                Spacer(Modifier.weight(1f))
                Text("Send Funds", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Box(modifier = Modifier.size(24.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("USERNAME", fontSize = 12.sp, color = Color.Gray)
                TextField(
                    value = username,
                    onValueChange = { username = it },
                    placeholder = { Text("Enter username", color = Color.Gray) },
                    shape = RoundedCornerShape(10.dp),
                    colors = TextFieldDefaults.colors(
                        unfocusedContainerColor = Color(0xFFF5F5F5),
                        focusedContainerColor = Color(0xFFF5F5F5),
                        disabledContainerColor = Color(0xFFF5F5F5),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    singleLine = true,
                    enabled = !isProcessing
                )
            }

            TextField(
                value = message,
                onValueChange = { message = it },
                placeholder = { Text("Add a message", color = Color.Gray) },
                shape = RoundedCornerShape(10.dp),
                colors = TextFieldDefaults.colors(
                    unfocusedContainerColor = Color(0xFFF5F5F5),
                    focusedContainerColor = Color(0xFFF5F5F5),
                    disabledContainerColor = Color(0xFFF5F5F5),
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                enabled = !isProcessing
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("AMOUNT", fontSize = 12.sp, color = Color.Gray)
                TextField(
                    value = amount,
                    onValueChange = { amount = it },
                    placeholder = {
                        Text(
                            "$0.00",
                            fontSize = 36.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.Gray
                        )
                    },
                    textStyle = LocalTextStyle.current.copy(
                        fontSize = 36.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    colors = TextFieldDefaults.colors(
                        unfocusedContainerColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    enabled = !isProcessing
                )
            }

            errorMessage?.let { error ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Red.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = error, color = Color.Red, fontSize = 14.sp)
                }
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = {
                    LogDropLogger.logInfo(TAG, "Send button tapped by user", sendFundsFlow)
                    performTransfer()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = LogDropBlue),
                shape = RoundedCornerShape(12.dp),
                enabled = !isProcessing && username.isNotEmpty() && amount.isNotEmpty()
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Send ${if (amount.isEmpty()) "$0.00" else "$$amount"}", color = White)
                }
            }
        }
    }
}
