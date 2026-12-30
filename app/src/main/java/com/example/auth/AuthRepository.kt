package com.example.auth

import android.app.Activity
import android.content.Context
import com.example.data.SocialRepository
import com.example.data.UserPrivate
import com.example.data.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class InitializedSession(
    val user: FirebaseUser,
    val profile: UserProfile?,
    val userPrivate: UserPrivate?,
    val isNewUser: Boolean,
    val needsProfileSetup: Boolean
)

/**
 * Coordinates Firebase Authentication sessions, Jetpack Credential Manager Google Sign-In,
 * Phone OTP verification, auto-login restoration, and first-time Firestore profile setup.
 *
 * Authentication state is exposed reactively via [currentUser] and [linkedProviders].
 * Supports only Google Sign-In via Credential Manager and Firebase Phone Auth.
 */
class AuthRepository(
    private val authManager: AuthManager,
    private val socialRepo: SocialRepository,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val _currentUser = MutableStateFlow(auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _linkedProviders = MutableStateFlow(authManager.linkedProviderIds())
    val linkedProviders: StateFlow<List<String>> = _linkedProviders.asStateFlow()

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        _currentUser.value = firebaseAuth.currentUser
        _linkedProviders.value = authManager.linkedProviderIds()
    }

    init {
        auth.addAuthStateListener(authStateListener)
    }

    fun release() {
        auth.removeAuthStateListener(authStateListener)
    }

    fun currentFirebaseUser(): FirebaseUser? = auth.currentUser

    /**
     * Validates an existing cached Firebase session on launch. Returns [SessionStatus.Expired]
     * only if the account/token was revoked or disabled; transient network failures keep the
     * cached session active.
     */
    suspend fun restoreSession(): SessionStatus {
        val status = authManager.validateCurrentSession()
        refreshSnapshot()
        return status
    }

    /**
     * Attempts silent Credential Manager Google sign-in for previously authorized accounts.
     */
    suspend fun attemptAutoSignIn(activity: Activity): AuthResult {
        val result = authManager.attemptAutoSignIn(activity)
        refreshSnapshot()
        return result
    }

    /**
     * Opens the interactive Jetpack Credential Manager Google Sign-In sheet.
     */
    suspend fun signInWithGoogle(context: Context): AuthResult {
        val result = authManager.signInWithGoogle(context)
        refreshSnapshot()
        return result
    }

    /**
     * Begins Firebase Phone Authentication OTP delivery.
     */
    fun startPhoneVerification(
        context: Context,
        e164Phone: String,
        resendToken: PhoneAuthProvider.ForceResendingToken? = null,
        onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
        onAutoVerified: (FirebaseUser, isNewUser: Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        authManager.startPhoneVerification(
            context = context,
            e164Phone = e164Phone,
            resendToken = resendToken,
            onCodeSent = onCodeSent,
            onAutoVerified = { user, isNew ->
                refreshSnapshot()
                onAutoVerified(user, isNew)
            },
            onError = onError
        )
    }

    /**
     * Completes Firebase Phone OTP verification with a 6-digit SMS code.
     */
    suspend fun verifyPhoneOtp(verificationId: String, smsCode: String): AuthResult {
        val result = authManager.verifyPhoneOtp(verificationId, smsCode)
        refreshSnapshot()
        return result
    }

    /**
     * Ensures the authenticated user has initialized `/users/{uid}` and `/usersPrivate/{uid}`
     * documents in Firestore keyed strictly by Firebase UID (prevents duplicate accounts).
     */
    suspend fun initializeUserProfile(
        user: FirebaseUser,
        isNewUser: Boolean
    ): Result<InitializedSession> = try {
        val syncResult = socialRepo.syncUserOnSignIn(user)
        val pair = syncResult.getOrNull()
        val profile = pair?.first
        val priv = pair?.second
        val needsSetup = isNewUser || (profile != null && !isProfileComplete(profile.displayName, profile.username))
        refreshSnapshot()
        Result.success(
            InitializedSession(
                user = user,
                profile = profile,
                userPrivate = priv,
                isNewUser = isNewUser,
                needsProfileSetup = needsSetup
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Saves onboarding profile fields for first-time users.
     */
    suspend fun completeOnboardingProfile(
        uid: String,
        displayName: String,
        username: String,
        bio: String,
        location: String,
        role: String
    ): Result<Unit> = socialRepo.completeOnboardingProfile(
        uid = uid,
        displayName = displayName,
        username = username,
        bio = bio,
        location = location,
        role = role
    )

    /**
     * Links a Google credential to the currently signed-in account.
     */
    suspend fun linkGoogleAccount(context: Context): AuthResult {
        val result = authManager.linkGoogleAccount(context)
        refreshSnapshot()
        return result
    }

    /**
     * Re-authenticates via Google when linked, removes Nenowa Firestore user records,
     * and deletes the Firebase Authentication account.
     */
    suspend fun deleteAccountWithReauth(context: Context): AuthResult {
        val result = authManager.deleteAccountWithReauth(context) { uid ->
            socialRepo.deleteUserAccountData(uid)
        }
        refreshSnapshot()
        return result
    }

    /**
     * Signs out cleanly without deleting the user's Nenowa account.
     */
    suspend fun signOut() {
        authManager.signOut()
        refreshSnapshot()
    }

    private fun refreshSnapshot() {
        _currentUser.value = auth.currentUser
        _linkedProviders.value = authManager.linkedProviderIds()
    }
}
