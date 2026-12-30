package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.COUNTRY_DIAL_CODES
import com.example.auth.isProfileComplete
import com.example.auth.isValidOtpCode
import com.example.auth.normalizeE164Phone
import com.example.ui.components.NenowaAvatar
import com.example.ui.components.NenowaGradientButton
import com.example.ui.components.NenowaPillBadge
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaIndigo
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaRose
import com.example.ui.theme.NenowaViolet
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.delay

@Composable
fun AuthLoadingScreen(
    message: String = stringResource(R.string.auth_checking_session)
) {
    val extras = LocalNenowaColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.bg)
            .safeDrawingPadding()
            .testTag("auth_loading_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Text(
                text = "nenowa",
                style = MaterialTheme.typography.displaySmall,
                color = if (extras.isDark) Color.White else extras.accent,
                fontWeight = FontWeight.ExtraBold
            )
            CircularProgressIndicator(
                color = extras.accent,
                strokeWidth = 3.dp,
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = extras.dim,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun AuthErrorScreen(
    errorMessage: String,
    isLoading: Boolean = false,
    onRetry: () -> Unit,
    onSwitchAccount: () -> Unit,
    onBackToWelcome: () -> Unit
) {
    val extras = LocalNenowaColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.bg)
            .safeDrawingPadding()
            .padding(24.dp)
            .testTag("auth_error_screen"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = extras.card,
            border = BorderStroke(1.dp, extras.line),
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(NenowaRose.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = NenowaRose,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.auth_error_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = extras.text,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = extras.dim,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                NenowaGradientButton(
                    text = if (isLoading) "Retrying..." else stringResource(R.string.auth_retry_action),
                    enabled = !isLoading,
                    onClick = onRetry,
                    leadingIcon = {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_error_retry_button")
                )
                OutlinedButton(
                    onClick = onSwitchAccount,
                    enabled = !isLoading,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("auth_error_switch_account_button")
                ) {
                    Icon(Icons.Filled.SwitchAccount, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.auth_switch_account))
                }
                TextButton(
                    onClick = onBackToWelcome,
                    enabled = !isLoading,
                    modifier = Modifier.testTag("auth_error_back_button")
                ) {
                    Text("Back to welcome", color = extras.dim)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileCompletionScreen(
    user: FirebaseUser,
    initialDisplayName: String,
    initialUsername: String,
    isSaving: Boolean,
    errorMessage: String?,
    onComplete: (displayName: String, username: String, bio: String, location: String, role: String) -> Unit,
    onSkip: () -> Unit
) {
    val extras = LocalNenowaColors.current
    var displayName by remember(user.uid) { mutableStateOf(initialDisplayName) }
    var username by remember(user.uid) { mutableStateOf(initialUsername) }
    var bio by remember(user.uid) { mutableStateOf("") }
    var location by remember(user.uid) { mutableStateOf("") }
    var role by remember(user.uid) { mutableStateOf("creator") }
    var localError by remember { mutableStateOf<String?>(null) }

    val roles = remember { listOf("user", "creator", "artist", "business", "employer") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.bg)
            .safeDrawingPadding()
            .imePadding()
            .testTag("profile_completion_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 460.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.auth_complete_profile_title),
                style = MaterialTheme.typography.headlineMedium,
                color = extras.text,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.auth_complete_profile_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = extras.dim,
                textAlign = TextAlign.Center
            )

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = extras.card,
                border = BorderStroke(1.dp, extras.line),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NenowaAvatar(
                        name = displayName.ifBlank { user.displayName ?: "Creator" },
                        photoUrl = user.photoUrl?.toString().orEmpty(),
                        size = 76.dp
                    )
                    if (!user.email.isNullOrBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = NenowaEmerald.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, NenowaEmerald.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = "Verified account",
                                    tint = NenowaEmerald,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = user.email.orEmpty(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NenowaEmerald
                                )
                            }
                        }
                    }

                    val shownError = localError ?: errorMessage
                    if (!shownError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NenowaRose.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, NenowaRose.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = shownError,
                                style = MaterialTheme.typography.bodySmall,
                                color = NenowaRose,
                                modifier = Modifier.padding(10.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(60); localError = null },
                        label = { Text("Display name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_display_name_input")
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = {
                            username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '.' || ch == '_' || ch == '-' }.take(40)
                            localError = null
                        },
                        label = { Text("Username") },
                        prefix = { Text("@", color = extras.dim) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_username_input")
                    )
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it.take(80) },
                        label = { Text("Location") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_location_input")
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it.take(400) },
                        label = { Text("Bio") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_bio_input")
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Profile type",
                            style = MaterialTheme.typography.labelLarge,
                            color = extras.dim
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            roles.forEach { r ->
                                FilterChip(
                                    selected = role == r,
                                    onClick = { role = r },
                                    label = { Text(r.replaceFirstChar { it.uppercase() }) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }

                    NenowaGradientButton(
                        text = if (isSaving) "Saving..." else "Continue",
                        enabled = !isSaving,
                        leadingIcon = if (isSaving) {
                            { CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp)) }
                        } else null,
                        onClick = {
                            if (!isProfileComplete(displayName, username)) {
                                localError = "Enter a display name and a username of at least 2 characters."
                            } else {
                                onComplete(displayName, username, bio, location, role)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_save_button")
                    )

                    TextButton(
                        onClick = onSkip,
                        enabled = !isSaving,
                        modifier = Modifier.testTag("onboarding_skip_button")
                    ) {
                        Text("Skip", color = extras.dim)
                    }
                }
            }
        }
    }
}

/**
 * Clean, ordered Material 3 Welcome & Sign-In screen matching Nenowa's purple and black aesthetic.
 * Uses Jetpack Credential Manager for "Continue with Google" and supports optional Phone OTP.
 */
@Composable
fun AuthScreen(
    isLoading: Boolean,
    errorMessage: String?,
    phoneCodeSent: Boolean,
    pendingPhoneE164: String,
    isDarkMode: Boolean = true,
    onToggleDarkMode: () -> Unit = {},
    onGoogleSignIn: () -> Unit,
    onRequestPhoneOtp: (e164Phone: String, isResend: Boolean) -> Unit,
    onVerifyPhoneOtp: (otpCode: String) -> Unit,
    onChangePhoneNumber: () -> Unit,
    onClearError: () -> Unit = {}
) {
    val extras = LocalNenowaColors.current
    var authMethod by remember { mutableStateOf("google") }
    var selectedCountry by remember { mutableStateOf(COUNTRY_DIAL_CODES.first()) }
    var showCountryMenu by remember { mutableStateOf(false) }
    var phoneInput by remember { mutableStateOf("") }
    var otpInput by remember { mutableStateOf("") }
    var localPhoneError by remember { mutableStateOf<String?>(null) }
    var resendSecondsLeft by remember { mutableIntStateOf(0) }

    LaunchedEffect(phoneCodeSent) {
        if (phoneCodeSent) {
            authMethod = "phone"
            resendSecondsLeft = 60
            otpInput = ""
        } else {
            resendSecondsLeft = 0
        }
    }

    LaunchedEffect(resendSecondsLeft) {
        if (resendSecondsLeft > 0) {
            delay(1_000L)
            resendSecondsLeft -= 1
        }
    }

    val backdropBrush = remember(isDarkMode, extras.bg) {
        if (isDarkMode) {
            Brush.verticalGradient(
                0f to Color(0xFF1A0A3A),
                0.38f to Color(0xFF0C071A),
                1f to Color(0xFF040308)
            )
        } else {
            Brush.verticalGradient(
                0f to Color(0xFFEBE4FF),
                0.45f to extras.bg,
                1f to extras.bg
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropBrush)
    ) {
        // Subtle radial ambient glow behind logo
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(340.dp)
                .background(
                    Brush.radialGradient(
                        listOf(
                            NenowaViolet.copy(alpha = if (isDarkMode) 0.28f else 0.14f),
                            NenowaPinkHighlight.copy(alpha = if (isDarkMode) 0.12f else 0.05f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Theme toggle at top-end
        IconButton(
            onClick = onToggleDarkMode,
            modifier = Modifier
                .safeDrawingPadding()
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .testTag("auth_theme_toggle_button")
        ) {
            Surface(
                shape = CircleShape,
                color = extras.card.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, extras.line),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isDarkMode) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                        contentDescription = stringResource(
                            if (isDarkMode) R.string.theme_switch_to_light else R.string.theme_switch_to_dark
                        ),
                        tint = if (isDarkMode) Color(0xFFFDE047) else extras.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .widthIn(max = 440.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Spacer(Modifier.height(16.dp))

            // 1. Ordered brand hero
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NenowaBrandLogoBadge(sizeDp = 96)
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displaySmall,
                    color = extras.text,
                    fontWeight = FontWeight.ExtraBold
                )
                NenowaPillBadge(
                    label = stringResource(R.string.app_tagline).uppercase(),
                    color = NenowaPinkHighlight
                )
            }

            Spacer(Modifier.height(4.dp))

            // 2. Single clean Sign-In card
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = extras.card.copy(alpha = if (isDarkMode) 0.94f else 0.98f),
                border = BorderStroke(1.dp, extras.line),
                tonalElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.auth_welcome_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = extras.text,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Compact method toggle: Google | Phone
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = extras.cardHover,
                        border = BorderStroke(1.dp, extras.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(4.dp)) {
                            AuthMethodTab(
                                label = "Google",
                                selected = authMethod == "google",
                                onClick = {
                                    authMethod = "google"
                                    localPhoneError = null
                                    onClearError()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_tab_google")
                            )
                            AuthMethodTab(
                                label = "Phone",
                                selected = authMethod == "phone",
                                onClick = {
                                    authMethod = "phone"
                                    localPhoneError = null
                                    onClearError()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_tab_phone")
                            )
                        }
                    }

                    val shownError = localPhoneError ?: errorMessage
                    if (!shownError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NenowaRose.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, NenowaRose.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_error_banner")
                        ) {
                            Text(
                                text = shownError,
                                style = MaterialTheme.typography.bodySmall,
                                color = NenowaRose,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    AnimatedContent(targetState = authMethod, label = "auth_method_content") { method ->
                        if (method == "google") {
                            Button(
                                onClick = onGoogleSignIn,
                                enabled = !isLoading,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.Transparent,
                                    contentColor = Color.White,
                                    disabledContainerColor = Color.Transparent,
                                    disabledContentColor = Color.White.copy(alpha = 0.6f)
                                ),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(NenowaPinkHighlight, NenowaViolet, NenowaIndigo)
                                        )
                                    )
                                    .testTag("google_sign_in_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Signing in...",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.AccountCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.sign_in_google),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (!phoneCodeSent) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box {
                                            OutlinedButton(
                                                onClick = { showCountryMenu = true },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .height(54.dp)
                                                    .testTag("country_code_button")
                                            ) {
                                                Text(
                                                    text = "${selectedCountry.iso} ${selectedCountry.code}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = extras.text
                                                )
                                                Icon(
                                                    Icons.Filled.ArrowDropDown,
                                                    contentDescription = "Select country code",
                                                    tint = extras.dim
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = showCountryMenu,
                                                onDismissRequest = { showCountryMenu = false }
                                            ) {
                                                COUNTRY_DIAL_CODES.forEach { entry ->
                                                    DropdownMenuItem(
                                                        text = { Text("${entry.label} (${entry.code})") },
                                                        onClick = {
                                                            selectedCountry = entry
                                                            showCountryMenu = false
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        OutlinedTextField(
                                            value = phoneInput,
                                            onValueChange = {
                                                phoneInput = it.filter { ch -> ch.isDigit() || ch == ' ' || ch == '-' || ch == '+' }.take(18)
                                                localPhoneError = null
                                            },
                                            label = { Text("Phone number") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("phone_number_input")
                                        )
                                    }

                                    NenowaGradientButton(
                                        text = if (isLoading) "Sending..." else "Send Code",
                                        enabled = !isLoading && phoneInput.filter { it.isDigit() }.length >= 7,
                                        leadingIcon = if (isLoading) {
                                            { CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp)) }
                                        } else {
                                            { Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                        },
                                        onClick = {
                                            val e164 = normalizeE164Phone(selectedCountry.code, phoneInput)
                                            if (e164 == null) {
                                                localPhoneError = "Enter a valid phone number."
                                            } else {
                                                localPhoneError = null
                                                onClearError()
                                                onRequestPhoneOtp(e164, false)
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("send_phone_otp_button")
                                    )
                                } else {
                                    Text(
                                        text = "Code sent to $pendingPhoneE164",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = extras.text,
                                        fontWeight = FontWeight.SemiBold
                                    )

                                    OutlinedTextField(
                                        value = otpInput,
                                        onValueChange = {
                                            otpInput = it.filter { ch -> ch.isDigit() }.take(6)
                                            localPhoneError = null
                                        },
                                        label = { Text("6-digit code") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("phone_otp_input")
                                    )

                                    NenowaGradientButton(
                                        text = if (isLoading) "Verifying..." else "Verify & Continue",
                                        enabled = !isLoading && isValidOtpCode(otpInput),
                                        leadingIcon = if (isLoading) {
                                            { CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp)) }
                                        } else null,
                                        onClick = {
                                            localPhoneError = null
                                            onVerifyPhoneOtp(otpInput)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("verify_phone_otp_button")
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = {
                                                otpInput = ""
                                                localPhoneError = null
                                                onChangePhoneNumber()
                                            },
                                            enabled = !isLoading
                                        ) {
                                            Text("Change number", color = extras.dim)
                                        }
                                        TextButton(
                                            onClick = {
                                                if (pendingPhoneE164.isNotBlank()) {
                                                    resendSecondsLeft = 60
                                                    onRequestPhoneOtp(pendingPhoneE164, true)
                                                }
                                            },
                                            enabled = !isLoading && resendSecondsLeft == 0
                                        ) {
                                            Text(
                                                text = if (resendSecondsLeft > 0) "Resend in ${resendSecondsLeft}s" else "Resend",
                                                color = if (resendSecondsLeft > 0) extras.dim else NenowaPinkHighlight
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun NenowaBrandLogoBadge(sizeDp: Int) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color(0xFF141028),
        border = BorderStroke(1.5.dp, NenowaPinkHighlight.copy(alpha = 0.55f)),
        modifier = Modifier
            .size(sizeDp.dp)
            .shadow(22.dp, RoundedCornerShape(26.dp), ambientColor = NenowaViolet, spotColor = NenowaPinkHighlight)
    ) {
        Image(
            painter = painterResource(R.drawable.ic_nenowa_logo),
            contentDescription = "Nenowa logo",
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
private fun AuthMethodTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalNenowaColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) NenowaViolet.copy(alpha = 0.25f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, NenowaPinkHighlight.copy(alpha = 0.65f)) else null,
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) extras.text else extras.dim,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}
