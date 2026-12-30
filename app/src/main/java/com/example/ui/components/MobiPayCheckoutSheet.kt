package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.MOBIPAY_MIN_AMOUNT_UGX
import com.example.data.MobiPayConfig
import com.example.data.MobiPayResult
import com.example.data.detectUgandanCarrier
import com.example.data.formatUGX
import com.example.data.missingFields
import com.example.data.normalizeUgandaMomoPhone
import com.example.data.validateMobiPayAmount
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaAmber
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaPinkHighlight

private val DEPOSIT_PRESETS_UGX = listOf(5_000L, 10_000L, 25_000L, 50_000L, 100_000L)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MobiPayCheckoutSheet(
    title: String,
    subtitle: String = "MobiPay Uganda Mobile Money",
    fixedAmountUGX: Long? = null,
    mobiPayConfig: MobiPayConfig,
    isSubmitting: Boolean,
    result: MobiPayResult?,
    onSubmit: (phone: String, amountUGX: Long) -> Unit,
    onCheckStatus: (reference: String) -> Unit,
    onRecordPendingOnly: ((amountUGX: Long) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val extras = LocalNenowaColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var phone by remember { mutableStateOf("") }
    var amountText by remember(fixedAmountUGX) {
        mutableStateOf(fixedAmountUGX?.takeIf { it > 0L }?.toString() ?: "")
    }

    val normalizedPhone = remember(phone) { normalizeUgandaMomoPhone(phone) }
    val carrier = remember(normalizedPhone) { detectUgandanCarrier(normalizedPhone) }
    val resolvedAmount = fixedAmountUGX?.takeIf { it > 0L } ?: (amountText.toLongOrNull() ?: 0L)
    val amountError = remember(resolvedAmount, amountText, fixedAmountUGX) {
        when {
            fixedAmountUGX != null && fixedAmountUGX <= 0L -> "This listing has no fixed price set."
            fixedAmountUGX == null && amountText.isBlank() -> null
            else -> validateMobiPayAmount(resolvedAmount)
        }
    }
    val canSubmitLive = mobiPayConfig.isConfigured &&
        !isSubmitting &&
        normalizedPhone != null &&
        resolvedAmount >= MOBIPAY_MIN_AMOUNT_UGX &&
        amountError == null
    val canRecordPending = !isSubmitting &&
        resolvedAmount >= MOBIPAY_MIN_AMOUNT_UGX &&
        amountError == null &&
        onRecordPendingOnly != null

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState,
        containerColor = extras.card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = NenowaPinkHighlight.copy(alpha = 0.16f),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = null,
                            tint = NenowaPinkHighlight,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = extras.text
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.dim
                        )
                    }
                }
                NenowaPillBadge(
                    label = if (mobiPayConfig.isConfigured) "MobiPay Ready" else "Setup Needed",
                    color = if (mobiPayConfig.isConfigured) NenowaEmerald else NenowaAmber
                )
            }

            // Missing credentials notice
            if (!mobiPayConfig.isConfigured) {
                val missing = remember(mobiPayConfig) { mobiPayConfig.missingFields() }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NenowaAmber.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, NenowaAmber.copy(alpha = 0.38f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mobipay_setup_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = "Setup required",
                            tint = NenowaAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "MobiPay credentials not configured",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = extras.text
                            )
                            Text(
                                text = "Add ${missing.joinToString(", ")} in the AI Studio Secrets panel to send live MTN MoMo / Airtel Money prompts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.dim
                            )
                        }
                    }
                }
            }

            // Amount section
            if (fixedAmountUGX != null && fixedAmountUGX > 0L) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = extras.cardHover,
                    border = BorderStroke(1.dp, extras.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Amount due", style = MaterialTheme.typography.bodyMedium, color = extras.dim)
                        Text(
                            text = formatUGX(fixedAmountUGX),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = NenowaEmerald
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw -> amountText = raw.filter { it.isDigit() }.take(9) },
                    label = { Text("Amount (UGX)") },
                    placeholder = { Text("e.g. 10000") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    isError = amountError != null,
                    supportingText = {
                        Text(
                            text = amountError ?: "Min ${formatUGX(MOBIPAY_MIN_AMOUNT_UGX)}",
                            color = if (amountError != null) MaterialTheme.colorScheme.error else extras.dim
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mobipay_amount_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DEPOSIT_PRESETS_UGX.forEach { preset ->
                        FilterChip(
                            selected = resolvedAmount == preset,
                            onClick = { amountText = preset.toString() },
                            enabled = !isSubmitting,
                            label = { Text("${preset / 1000}K") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
            }

            // Mobile money phone input
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.take(16) },
                label = { Text("Mobile Money Number") },
                placeholder = { Text("0771234567 or 256701234567") },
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
                enabled = !isSubmitting,
                supportingText = {
                    val hint = when {
                        phone.isBlank() -> "Supports Uganda MTN MoMo and Airtel Money."
                        normalizedPhone != null -> "Verified format: +$normalizedPhone ($carrier)"
                        else -> "Enter a valid MTN or Airtel number (e.g. 0771234567)."
                    }
                    Text(
                        text = hint,
                        color = if (phone.isNotBlank() && normalizedPhone == null) MaterialTheme.colorScheme.error else extras.dim
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mobipay_phone_input")
            )

            // Payment result feedback
            when (result) {
                is MobiPayResult.Initiated -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = NenowaEmerald.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, NenowaEmerald.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mobipay_initiated_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = "Initiated", tint = NenowaEmerald, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "Prompt sent · ${result.status.replace("_", " ").uppercase()}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = NenowaEmerald
                                )
                            }
                            Text(result.message, style = MaterialTheme.typography.bodySmall, color = extras.text)
                            Text("Ref: ${result.reference}", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                            OutlinedButton(
                                onClick = { onCheckStatus(result.reference) },
                                enabled = !isSubmitting,
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("mobipay_check_status_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Check Payment Status")
                            }
                        }
                    }
                }
                is MobiPayResult.StatusUpdate -> {
                    val isDone = result.status.equals("completed", ignoreCase = true) ||
                        result.status.equals("success", ignoreCase = true) ||
                        result.status.equals("successful", ignoreCase = true)
                    val accent = if (isDone) NenowaEmerald else NenowaAmber
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mobipay_status_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Status: ${result.status.replace("_", " ").uppercase()}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            Text(result.message, style = MaterialTheme.typography.bodySmall, color = extras.text)
                            Text("Ref: ${result.reference}", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                            OutlinedButton(
                                onClick = { onCheckStatus(result.reference) },
                                enabled = !isSubmitting,
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("mobipay_check_status_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Refresh Status")
                            }
                        }
                    }
                }
                is MobiPayResult.Failed -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mobipay_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = "Payment error",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(result.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                is MobiPayResult.NotConfigured, null -> Unit
            }

            // Settlement honesty note
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = extras.dim, modifier = Modifier.size(15.dp))
                Text(
                    text = "Orders remain pending until verified server-side settlement from MobiPay. Your wallet balance is never changed locally.",
                    style = MaterialTheme.typography.labelSmall,
                    color = extras.dim
                )
            }

            // Primary actions
            NenowaGradientButton(
                text = when {
                    isSubmitting -> "Connecting to MobiPay..."
                    resolvedAmount > 0L -> "Pay ${formatUGX(resolvedAmount)} with MobiPay"
                    else -> "Pay with MobiPay"
                },
                enabled = canSubmitLive,
                leadingIcon = if (isSubmitting) {
                    {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else null,
                onClick = { onSubmit(phone, resolvedAmount) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mobipay_pay_button")
            )

            if (!mobiPayConfig.isConfigured && onRecordPendingOnly != null) {
                OutlinedButton(
                    onClick = { onRecordPendingOnly(resolvedAmount) },
                    enabled = canRecordPending,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("mobipay_save_pending_button")
                ) {
                    Text("Save Order (Pending Setup)")
                }
            }

            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
            ) {
                Text("Close")
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
