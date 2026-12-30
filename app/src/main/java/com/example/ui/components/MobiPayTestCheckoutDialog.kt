package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MOBIPAY_MIN_AMOUNT_UGX
import com.example.data.MobiPayConfig
import com.example.data.TestCallbackStatus
import com.example.data.buildMobiPayTestReference
import com.example.data.buildSimulatedCallbackPayload
import com.example.data.detectUgandanCarrier
import com.example.data.formatUGX
import com.example.data.maskApiKeyPresence
import com.example.data.normalizeUgandaMomoPhone
import com.example.data.validateMobiPayAmount
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaAmber
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaSky

private val TEST_DEPOSIT_PRESETS = listOf(5_000L, 10_000L, 25_000L, 50_000L)

@Composable
fun MobiPayTestCheckoutDialog(
    currentWalletBalanceUGX: Long,
    mobiPayConfig: MobiPayConfig,
    onDismiss: () -> Unit
) {
    val extras = LocalNenowaColors.current
    var phone by remember { mutableStateOf("0771234567") }
    var amountText by remember { mutableStateOf("10000") }
    var activeReference by remember { mutableStateOf<String?>(null) }
    var callbackStatus by remember { mutableStateOf(TestCallbackStatus.AWAITING_CALLBACK) }
    val eventLog = remember { mutableStateListOf<String>() }

    val normalizedPhone = remember(phone) { normalizeUgandaMomoPhone(phone) }
    val carrier = remember(normalizedPhone) { detectUgandanCarrier(normalizedPhone) }
    val parsedAmount = amountText.toLongOrNull() ?: 0L
    val amountError = remember(amountText, parsedAmount) {
        if (amountText.isBlank()) "Enter a deposit amount in UGX."
        else validateMobiPayAmount(parsedAmount)
    }
    val keyStatusLabel = remember(mobiPayConfig.apiKey) {
        maskApiKeyPresence(mobiPayConfig.apiKey)
    }
    val canStartSimulation = normalizedPhone != null && amountError == null

    val callbackPayload = remember(activeReference, normalizedPhone, parsedAmount, callbackStatus) {
        val ref = activeReference ?: return@remember ""
        buildSimulatedCallbackPayload(
            reference = ref,
            normalizedPhone = normalizedPhone.orEmpty(),
            amountUGX = parsedAmount,
            status = callbackStatus
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extras.card,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Science,
                        contentDescription = null,
                        tint = NenowaAmber,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "MobiPay Test Checkout",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = extras.text
                    )
                }
                NenowaPillBadge(
                    label = "SIMULATION MODE · NO REAL MONEY",
                    color = NenowaAmber
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Credential status card (never exposes raw secret)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = extras.cardHover,
                    border = BorderStroke(1.dp, extras.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = "Credential status",
                            tint = if (mobiPayConfig.apiKey.isNotBlank()) NenowaEmerald else NenowaAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "API Key (Secrets panel): $keyStatusLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = extras.text,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Local simulation only. No live charge is sent.",
                                style = MaterialTheme.typography.labelSmall,
                                color = extras.dim
                            )
                        }
                    }
                }

                if (activeReference == null) {
                    // Step 1: Enter simulated deposit details
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { raw -> amountText = raw.filter { it.isDigit() }.take(9) },
                        label = { Text("Simulated Deposit (UGX)") },
                        singleLine = true,
                        isError = amountError != null,
                        supportingText = {
                            Text(
                                text = amountError ?: "Min ${formatUGX(MOBIPAY_MIN_AMOUNT_UGX)}",
                                color = if (amountError != null) MaterialTheme.colorScheme.error else extras.dim
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_checkout_amount_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TEST_DEPOSIT_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = parsedAmount == preset,
                                onClick = { amountText = preset.toString() },
                                label = { Text("${preset / 1000}K") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(16) },
                        label = { Text("Mobile Money Number") },
                        leadingIcon = {
                            Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = extras.dim)
                        },
                        trailingIcon = {
                            if (normalizedPhone != null) {
                                NenowaPillBadge(
                                    label = carrier,
                                    color = if (carrier == "MTN MoMo") NenowaAmber else NenowaPinkHighlight
                                )
                            }
                        },
                        singleLine = true,
                        supportingText = {
                            Text(
                                text = when {
                                    normalizedPhone != null -> "Format: +$normalizedPhone ($carrier)"
                                    else -> "Enter a valid MTN or Airtel UG number."
                                },
                                color = if (normalizedPhone == null) MaterialTheme.colorScheme.error else extras.dim
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_checkout_phone_input")
                    )
                    NenowaGradientButton(
                        text = "Start Test Deposit",
                        enabled = canStartSimulation,
                        onClick = {
                            val ref = buildMobiPayTestReference()
                            activeReference = ref
                            callbackStatus = TestCallbackStatus.AWAITING_CALLBACK
                            eventLog.clear()
                            eventLog += "1. Initiated test deposit ${formatUGX(parsedAmount)} via $carrier"
                            eventLog += "2. Generated test ref $ref (awaiting callback)"
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_checkout_start_button")
                    )
                } else {
                    // Step 2: Callback simulation & live JSON preview
                    val (statusColor, statusIcon) = when (callbackStatus) {
                        TestCallbackStatus.SUCCESS -> NenowaEmerald to Icons.Filled.CheckCircle
                        TestCallbackStatus.FAILED -> MaterialTheme.colorScheme.error to Icons.Filled.ErrorOutline
                        TestCallbackStatus.PENDING, TestCallbackStatus.AWAITING_CALLBACK -> NenowaAmber to Icons.Filled.Schedule
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = statusColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_checkout_status_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(statusIcon, contentDescription = callbackStatus.displayLabel, tint = statusColor, modifier = Modifier.size(20.dp))
                            Column {
                                Text(
                                    text = callbackStatus.displayLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$activeReference · ${formatUGX(parsedAmount)} ($carrier)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extras.text
                                )
                            }
                        }
                    }

                    Text(
                        text = "Simulate Provider Callback",
                        style = MaterialTheme.typography.labelLarge,
                        color = extras.text,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                callbackStatus = TestCallbackStatus.SUCCESS
                                eventLog += "3. Callback received: completed (simulated only)"
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("test_checkout_sim_success")
                        ) {
                            Text("Success", fontSize = 12.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                callbackStatus = TestCallbackStatus.PENDING
                                eventLog += "3. Callback received: pending confirmation"
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("test_checkout_sim_pending")
                        ) {
                            Text("Pending", fontSize = 12.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                callbackStatus = TestCallbackStatus.FAILED
                                eventLog += "3. Callback received: failed / declined"
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("test_checkout_sim_failed")
                        ) {
                            Text("Failed", fontSize = 12.sp, maxLines = 1)
                        }
                    }

                    // Simulated webhook JSON preview
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = extras.bg,
                        border = BorderStroke(1.dp, extras.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Simulated Webhook JSON Payload",
                                style = MaterialTheme.typography.labelSmall,
                                color = NenowaSky,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = callbackPayload,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp
                                ),
                                color = extras.text
                            )
                        }
                    }

                    // Chronological event log
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Event Log",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.dim,
                            fontWeight = FontWeight.Bold
                        )
                        eventLog.forEach { entry ->
                            Text(
                                text = "• $entry",
                                style = MaterialTheme.typography.labelSmall,
                                color = extras.dim
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = extras.dim, modifier = Modifier.size(15.dp))
                        Text(
                            text = "Your real wallet balance (${formatUGX(currentWalletBalanceUGX)}) and Firestore orders were not modified. Set MOBIPAY_API_KEY and MOBIPAY_API_BASE_URL in the AI Studio Secrets panel for live calls.",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.dim
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            activeReference = null
                            callbackStatus = TestCallbackStatus.AWAITING_CALLBACK
                            eventLog.clear()
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("test_checkout_reset_button")
                    ) {
                        Spacer(Modifier.width(4.dp))
                        Text("Run Another Test")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Close")
            }
        }
    )
}
