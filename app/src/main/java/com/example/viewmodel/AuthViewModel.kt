package com.example.viewmodel

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.AuthRepository
import com.example.auth.AuthResult
import com.example.auth.SessionStatus
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AuthGateUiState {
    data object CheckingSession : AuthGateUiState
    data object SignedOut : AuthGateUiState
    data class Error(val message: String) : AuthGateUiState
    data class ProfileSetup(val user: FirebaseUser) : AuthGateUiState
    data class SignedIn(val user: FirebaseUser) : AuthGateUiState
}

data class AuthScreenUiState(
    val gate: AuthGateUiState = AuthGateUiState.CheckingSession,
    val linkedProviders: List<String> = emptyList(),
    val isSigningIn: Boolean = false,
    val isSavingProfile: Boolean = false,
    val errorMessage: String? = null,
    val phoneCodeSent: Boolean = false,
    val pendingPhoneE164: String = ""
)

/**
 * ViewModel owning Firebase Auth session restoration, silent Credential Manager auto-login,
 * interactive Google Sign-In, Phone OTP verification, and first-time profile onboarding.
 */
class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private var phoneVerificationId: String? = null
    private var phoneResendToken: PhoneAuthProvider.ForceResendingToken? = null
    private var hasAttemptedRestore = false

    private val _uiState = MutableStateFlow(
        AuthScreenUiState(
            gate = authRepository.currentFirebaseUser()
                ?.let { AuthGateUiState.SignedIn(it) }
                ?: AuthGateUiState.CheckingSession,
            linkedProviders = authRepository.linkedProviders.value
        )
    )
    val uiState: StateFlow<AuthScreenUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.linkedProviders.collect { providers ->
                _uiState.update { it.copy(linkedProviders = providers) }
            }
        }
        viewModelScope.launch {
            authRepository.currentUser.collect { user ->
                if (user == null) {
                    val cur = _uiState.value.gate
                    if (cur is AuthGateUiState.SignedIn || cur is AuthGateUiState.ProfileSetup) {
                        _uiState.update { it.copy(gate = AuthGateUiState.SignedOut) }
                    }
                }
            }
        }
    }

    /**
     * Runs once on app launch: validates an existing session or tries silent Google auto-login.
     */
    fun restoreSessionOrAutoSignIn(activity: Activity?) {
        if (hasAttemptedRestore) return
        hasAttemptedRestore = true

        viewModelScope.launch {
            val existing = authRepository.currentFirebaseUser()
            if (existing != null) {
                when (val status = authRepository.restoreSession()) {
                    is SessionStatus.Valid -> {
                        _uiState.update { it.copy(gate = AuthGateUiState.SignedIn(status.user)) }
                    }
                    is SessionStatus.Expired -> {
                        _uiState.update {
                            it.copy(
                                gate = AuthGateUiState.Error(status.message),
                                errorMessage = status.message
                            )
                        }
                    }
                    is SessionStatus.SignedOut -> {
                        _uiState.update { it.copy(gate = AuthGateUiState.SignedOut) }
                    }
                }
            } else if (activity != null) {
                when (val res = authRepository.attemptAutoSignIn(activity)) {
                    is AuthResult.Success -> finishSignIn(res.user, res.isNewUser)
                    else -> _uiState.update { it.copy(gate = AuthGateUiState.SignedOut) }
                }
            } else {
                _uiState.update { it.copy(gate = AuthGateUiState.SignedOut) }
            }
        }
    }

    fun signInWithGoogle(context: Context, openErrorScreenOnFailure: Boolean = false) {
        if (_uiState.value.isSigningIn) return
        _uiState.update { it.copy(isSigningIn = true, errorMessage = null) }
        viewModelScope.launch {
            when (val res = authRepository.signInWithGoogle(context)) {
                is AuthResult.Success -> finishSignIn(res.user, res.isNewUser)
                is AuthResult.Cancelled -> {
                    _uiState.update {
                        it.copy(
                            isSigningIn = false,
                            errorMessage = null,
                            gate = if (openErrorScreenOnFailure) AuthGateUiState.SignedOut else it.gate
                        )
                    }
                }
                is AuthResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSigningIn = false,
                            errorMessage = res.message,
                            gate = if (openErrorScreenOnFailure) {
                                AuthGateUiState.Error(res.message)
                            } else {
                                AuthGateUiState.SignedOut
                            }
                        )
                    }
                }
            }
        }
    }

    fun requestPhoneOtp(context: Context, e164Phone: String, isResend: Boolean) {
        if (_uiState.value.isSigningIn) return
        _uiState.update {
            it.copy(
                isSigningIn = true,
                errorMessage = null,
                pendingPhoneE164 = e164Phone
            )
        }
        authRepository.startPhoneVerification(
            context = context,
            e164Phone = e164Phone,
            resendToken = if (isResend) phoneResendToken else null,
            onCodeSent = { verId, token ->
                phoneVerificationId = verId
                phoneResendToken = token
                _uiState.update { it.copy(isSigningIn = false, phoneCodeSent = true) }
            },
            onAutoVerified = { user, isNew ->
                viewModelScope.launch { finishSignIn(user, isNew) }
            },
            onError = { msg ->
                _uiState.update { it.copy(isSigningIn = false, errorMessage = msg) }
            }
        )
    }

    fun verifyPhoneOtp(otpCode: String) {
        val verId = phoneVerificationId ?: return
        if (_uiState.value.isSigningIn) return
        _uiState.update { it.copy(isSigningIn = true, errorMessage = null) }
        viewModelScope.launch {
            when (val res = authRepository.verifyPhoneOtp(verId, otpCode)) {
                is AuthResult.Success -> finishSignIn(res.user, res.isNewUser)
                is AuthResult.Cancelled -> {
                    _uiState.update { it.copy(isSigningIn = false, errorMessage = null) }
                }
                is AuthResult.Error -> {
                    _uiState.update { it.copy(isSigningIn = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun changePhoneNumber() {
        phoneVerificationId = null
        phoneResendToken = null
        _uiState.update {
            it.copy(
                phoneCodeSent = false,
                pendingPhoneE164 = "",
                errorMessage = null
            )
        }
    }

    fun completeProfileSetup(
        user: FirebaseUser,
        displayName: String,
        username: String,
        bio: String,
        location: String,
        role: String
    ) {
        if (_uiState.value.isSavingProfile) return
        _uiState.update { it.copy(isSavingProfile = true, errorMessage = null) }
        viewModelScope.launch {
            val res = authRepository.completeOnboardingProfile(
                uid = user.uid,
                displayName = displayName,
                username = username,
                bio = bio,
                location = location,
                role = role
            )
            if (res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isSavingProfile = false,
                        errorMessage = null,
                        gate = AuthGateUiState.SignedIn(user)
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isSavingProfile = false,
                        errorMessage = res.exceptionOrNull()?.message
                            ?: "Couldn't save your profile. Please try again."
                    )
                }
            }
        }
    }

    fun skipProfileSetup(user: FirebaseUser) {
        _uiState.update {
            it.copy(
                errorMessage = null,
                gate = AuthGateUiState.SignedIn(user)
            )
        }
    }

    fun backToWelcome() {
        _uiState.update {
            it.copy(
                errorMessage = null,
                gate = AuthGateUiState.SignedOut
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun linkGoogleAccount(context: Context, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            when (val res = authRepository.linkGoogleAccount(context)) {
                is AuthResult.Success -> onResult(true, "Google account linked.")
                is AuthResult.Cancelled -> onResult(false, "Linking cancelled.")
                is AuthResult.Error -> onResult(false, res.message)
            }
        }
    }

    fun deleteAccount(context: Context, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            when (val res = authRepository.deleteAccountWithReauth(context)) {
                is AuthResult.Success -> {
                    phoneVerificationId = null
                    phoneResendToken = null
                    _uiState.update {
                        it.copy(
                            gate = AuthGateUiState.SignedOut,
                            linkedProviders = emptyList(),
                            errorMessage = null,
                            phoneCodeSent = false,
                            pendingPhoneE164 = ""
                        )
                    }
                    onResult(true, "Account deleted.")
                }
                is AuthResult.Cancelled -> onResult(false, "Account deletion cancelled.")
                is AuthResult.Error -> onResult(false, res.message)
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
            phoneVerificationId = null
            phoneResendToken = null
            _uiState.update {
                it.copy(
                    gate = AuthGateUiState.SignedOut,
                    linkedProviders = emptyList(),
                    errorMessage = null,
                    phoneCodeSent = false,
                    pendingPhoneE164 = ""
                )
            }
        }
    }

    private suspend fun finishSignIn(user: FirebaseUser, isNewUser: Boolean) {
        val initResult = authRepository.initializeUserProfile(user, isNewUser)
        val session = initResult.getOrNull()
        phoneVerificationId = null
        phoneResendToken = null
        val nextGate = if (session?.needsProfileSetup == true) {
            AuthGateUiState.ProfileSetup(user)
        } else {
            AuthGateUiState.SignedIn(user)
        }
        _uiState.update {
            it.copy(
                gate = nextGate,
                isSigningIn = false,
                phoneCodeSent = false,
                pendingPhoneE164 = "",
                errorMessage = null
            )
        }
    }

    override fun onCleared() {
        authRepository.release()
        super.onCleared()
    }
}
