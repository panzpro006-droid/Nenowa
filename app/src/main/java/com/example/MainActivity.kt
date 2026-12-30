package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.ai.configureAppCheck
import com.example.auth.AuthManager
import com.example.auth.AuthRepository
import com.example.auth.findActivity
import com.example.auth.suggestUsername
import com.example.data.AdminAndEcosystemRepository
import com.example.data.LiveRepository
import com.example.data.MessagingRepository
import com.example.data.SocialRepository
import com.example.notifications.EXTRA_NOTIFICATION_ID
import com.example.notifications.EXTRA_NOTIFICATION_ROUTE
import com.example.notifications.NenowaNotifier
import com.example.ui.NenowaAppShell
import com.example.ui.screens.AuthErrorScreen
import com.example.ui.screens.AuthLoadingScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ProfileCompletionScreen
import com.example.ui.theme.NenowaTheme
import com.example.viewmodel.AuthGateUiState
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.NenowaViewModel
import com.google.firebase.firestore.FirebaseFirestore

private const val PREFS_NAME = "nenowa_prefs"
private const val KEY_DARK_MODE = "dark_mode_enabled"

class MainActivity : ComponentActivity() {

    private var pendingDeepLink by mutableStateOf<Pair<String, String?>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        configureFastImageLoader()
        NenowaNotifier.ensureChannels(applicationContext)
        captureDeepLink(intent)

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initialDarkMode = prefs.getBoolean(KEY_DARK_MODE, false)

        val databaseId = getString(R.string.firestore_database_id)
        val firestore = FirebaseFirestore.getInstance(databaseId)
        val appContext = applicationContext
        val authManager = AuthManager(appContext)
        val socialRepo = SocialRepository(firestore)
        val authRepo = AuthRepository(authManager = authManager, socialRepo = socialRepo)
        val messagingRepo = MessagingRepository(firestore)
        val adminRepo = AdminAndEcosystemRepository(firestore)
        val liveRepo = LiveRepository(firestore)

        setContent {
            var isDarkMode by remember { mutableStateOf(initialDarkMode) }
            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDarkMode
                controller.isAppearanceLightNavigationBars = !isDarkMode
            }
            val toggleDarkMode: () -> Unit = {
                val next = !isDarkMode
                isDarkMode = next
                prefs.edit().putBoolean(KEY_DARK_MODE, next).apply()
            }

            val authVm: AuthViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { AuthViewModel(authRepo) }
                }
            )
            val authState by authVm.uiState.collectAsStateWithLifecycle()
            val context = LocalContext.current

            LaunchedEffect(Unit) {
                authVm.restoreSessionOrAutoSignIn(context.findActivity())
            }

            when (val gate = authState.gate) {
                is AuthGateUiState.CheckingSession -> {
                    NenowaTheme(adminMode = false, darkTheme = isDarkMode) {
                        AuthLoadingScreen()
                    }
                }

                is AuthGateUiState.Error -> {
                    NenowaTheme(adminMode = false, darkTheme = isDarkMode) {
                        AuthErrorScreen(
                            errorMessage = gate.message,
                            isLoading = authState.isSigningIn,
                            onRetry = { authVm.signInWithGoogle(context, openErrorScreenOnFailure = true) },
                            onSwitchAccount = { authVm.signInWithGoogle(context, openErrorScreenOnFailure = false) },
                            onBackToWelcome = { authVm.backToWelcome() }
                        )
                    }
                }

                is AuthGateUiState.SignedOut -> {
                    NenowaTheme(adminMode = false, darkTheme = isDarkMode) {
                        AuthScreen(
                            isLoading = authState.isSigningIn,
                            errorMessage = authState.errorMessage,
                            phoneCodeSent = authState.phoneCodeSent,
                            pendingPhoneE164 = authState.pendingPhoneE164,
                            isDarkMode = isDarkMode,
                            onToggleDarkMode = toggleDarkMode,
                            onGoogleSignIn = { authVm.signInWithGoogle(context) },
                            onRequestPhoneOtp = { e164Phone, isResend ->
                                authVm.requestPhoneOtp(context, e164Phone, isResend)
                            },
                            onVerifyPhoneOtp = { otpCode -> authVm.verifyPhoneOtp(otpCode) },
                            onChangePhoneNumber = { authVm.changePhoneNumber() },
                            onClearError = { authVm.clearError() }
                        )
                    }
                }

                is AuthGateUiState.ProfileSetup -> {
                    val user = gate.user
                    NenowaTheme(adminMode = false, darkTheme = isDarkMode) {
                        ProfileCompletionScreen(
                            user = user,
                            initialDisplayName = user.displayName.orEmpty()
                                .ifBlank { user.email?.substringBefore("@").orEmpty().ifBlank { "Creator" } },
                            initialUsername = suggestUsername(user.displayName, user.email, user.uid),
                            isSaving = authState.isSavingProfile,
                            errorMessage = authState.errorMessage,
                            onComplete = { displayName, username, bio, location, role ->
                                authVm.completeProfileSetup(user, displayName, username, bio, location, role)
                            },
                            onSkip = { authVm.skipProfileSetup(user) }
                        )
                    }
                }

                is AuthGateUiState.SignedIn -> {
                    val user = gate.user
                    key(user.uid) {
                        val vm: NenowaViewModel = viewModel(
                            key = user.uid,
                            factory = viewModelFactory {
                                initializer {
                                    NenowaViewModel(
                                        firebaseUser = user,
                                        socialRepo = socialRepo,
                                        messagingRepo = messagingRepo,
                                        adminRepo = adminRepo,
                                        liveRepo = liveRepo,
                                        appContext = appContext
                                    )
                                }
                            }
                        )
                        NenowaAppShell(
                            vm = vm,
                            pendingDeepLink = pendingDeepLink,
                            onDeepLinkConsumed = { pendingDeepLink = null },
                            isDarkMode = isDarkMode,
                            onToggleDarkMode = toggleDarkMode,
                            linkedProviders = authState.linkedProviders,
                            onLinkGoogle = { onResult ->
                                authVm.linkGoogleAccount(context, onResult)
                            },
                            onDeleteAccount = { onResult ->
                                authVm.deleteAccount(context, onResult)
                            },
                            onSignOut = { authVm.signOut() }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureDeepLink(intent)
    }

    private fun captureDeepLink(intent: Intent?) {
        val route = intent?.getStringExtra(EXTRA_NOTIFICATION_ROUTE)?.trim().orEmpty()
        if (route.isNotBlank()) {
            val docId = intent?.getStringExtra(EXTRA_NOTIFICATION_ID)
            pendingDeepLink = route to docId
            intent?.removeExtra(EXTRA_NOTIFICATION_ROUTE)
            intent?.removeExtra(EXTRA_NOTIFICATION_ID)
        }
    }

    private fun configureFastImageLoader() {
        val loader = ImageLoader.Builder(applicationContext)
            .memoryCache {
                MemoryCache.Builder(applicationContext)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(50L * 1024L * 1024L)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(120)
            .build()
        Coil.setImageLoader(loader)
    }
}
