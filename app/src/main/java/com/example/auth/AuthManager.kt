package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.TimeUnit

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

sealed interface AuthResult {
    data class Success(val user: FirebaseUser, val isNewUser: Boolean = false) : AuthResult
    data object Cancelled : AuthResult
    data class Error(val message: String) : AuthResult
}

sealed interface SessionStatus {
    data class Valid(val user: FirebaseUser) : SessionStatus
    data object SignedOut : SessionStatus
    data class Expired(val message: String) : SessionStatus
}

data class CountryDialCode(
    val iso: String,
    val label: String,
    val code: String
)

val COUNTRY_DIAL_CODES = listOf(
    CountryDialCode("UG", "Uganda", "+256"),
    CountryDialCode("KE", "Kenya", "+254"),
    CountryDialCode("TZ", "Tanzania", "+255"),
    CountryDialCode("NG", "Nigeria", "+234"),
    CountryDialCode("ZA", "South Africa", "+27"),
    CountryDialCode("GH", "Ghana", "+233"),
    CountryDialCode("RW", "Rwanda", "+250"),
    CountryDialCode("GB", "UK", "+44"),
    CountryDialCode("US", "US/CA", "+1")
)

/**
 * Normalizes a local or international phone string to strict E.164 format (+[country][digits]),
 * returning null if the number does not look valid.
 */
fun normalizeE164Phone(countryCode: String, rawNumber: String): String? {
    val trimmed = rawNumber.trim()
    val cleanCode = countryCode.trim().replace(Regex("[^0-9+]"), "")
    val formatted = if (trimmed.startsWith("+")) {
        "+" + trimmed.drop(1).filter { it.isDigit() }
    } else {
        val localDigits = trimmed.filter { it.isDigit() }.trimStart('0')
        val codePrefix = if (cleanCode.startsWith("+")) cleanCode else "+$cleanCode"
        "$codePrefix$localDigits"
    }
    val digitsOnly = formatted.removePrefix("+")
    return if (formatted.startsWith("+") && digitsOnly.length in 8..15 && digitsOnly.all { it.isDigit() }) {
        formatted
    } else {
        null
    }
}

fun isValidOtpCode(code: String): Boolean {
    val clean = code.trim()
    return clean.length == 6 && clean.all { it.isDigit() }
}

/**
 * Suggests a safe Nenowa handle (2..36 chars, lowercase alphanumeric + dot/underscore/hyphen)
 * from a Google display name, email prefix, or UID fallback.
 */
fun suggestUsername(displayName: String?, email: String?, fallbackUid: String): String {
    val raw = displayName?.trim().takeUnless { it.isNullOrBlank() }
        ?: email?.substringBefore("@")?.trim().takeUnless { it.isNullOrBlank() }
        ?: "user${fallbackUid.take(6)}"
    val cleaned = raw.lowercase(Locale.US)
        .replace(Regex("\\s+"), "")
        .replace(Regex("[^a-z0-9._-]"), "")
        .take(36)
    return when {
        cleaned.length >= 2 -> cleaned
        fallbackUid.isNotBlank() -> "user${fallbackUid.take(6).lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")}".padEnd(2, '0').take(36)
        else -> "creator"
    }
}

/**
 * Validates that a user's onboarding profile meets Nenowa Firestore constraints.
 */
fun isProfileComplete(displayName: String, username: String): Boolean {
    val cleanName = displayName.trim()
    val cleanHandle = username.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9._-]"), "")
    return cleanName.length in 1..60 && cleanHandle.length in 2..40
}

/**
 * Maps Firebase Auth error codes and network/credential messages to clear, user-friendly guidance.
 */
fun friendlyGoogleAuthErrorCode(code: String, message: String): String = when {
    code == "ERROR_USER_DISABLED" ->
        "This Nenowa account has been disabled. Contact support for assistance."
    code == "ERROR_USER_TOKEN_EXPIRED" || code == "ERROR_INVALID_USER_TOKEN" ->
        "Your session expired. Please sign in again with your Google account."
    code == "ERROR_INVALID_CREDENTIAL" ->
        "Your Google sign-in credentials could not be verified. Please try again."
    code == "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
        "An account with this email already exists using another sign-in method. Sign in with that method to link Google."
    code == "ERROR_CREDENTIAL_ALREADY_IN_USE" ->
        "That Google account is already linked to a different Nenowa profile."
    code == "ERROR_PROVIDER_ALREADY_LINKED" ->
        "A Google account is already linked to this Nenowa profile."
    code == "ERROR_OPERATION_NOT_ALLOWED" ->
        "Google Sign-In is not enabled in Firebase Authentication right now."
    code == "ERROR_REQUIRES_RECENT_LOGIN" ->
        "Please re-verify your Google account to complete this security action."
    message.contains("network", ignoreCase = true) || message.contains("connection", ignoreCase = true) ->
        "No internet connection. Check your network and try again."
    else -> message.ifBlank { "Google Sign-In failed. Please try again." }
}

private fun friendlyGoogleAuthError(e: Exception): String = when (e) {
    is FirebaseNetworkException ->
        "No internet connection. Check your network and try again."
    is NoCredentialException ->
        "No Google account is available on this device. Add a Google account in device settings and try again."
    is FirebaseAuthException ->
        friendlyGoogleAuthErrorCode(e.errorCode, e.message.orEmpty())
    else ->
        friendlyGoogleAuthErrorCode("", e.message.orEmpty())
}

private fun friendlyPhoneAuthError(e: Exception): String {
    val code = (e as? FirebaseAuthException)?.errorCode.orEmpty()
    val msg = e.message.orEmpty()
    return when {
        code == "ERROR_OPERATION_NOT_ALLOWED" || msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) || msg.contains("not enabled", ignoreCase = true) ->
            "Phone sign-in isn't enabled in Firebase Console yet. Enable Phone Authentication or continue with Google."
        code == "ERROR_INVALID_PHONE_NUMBER" ->
            "Please enter a valid phone number including country code."
        code == "ERROR_INVALID_VERIFICATION_CODE" ->
            "Incorrect verification code. Check your SMS and try again."
        code == "ERROR_SESSION_EXPIRED" ->
            "Verification code expired. Request a new SMS code."
        code == "ERROR_TOO_MANY_REQUESTS" || msg.contains("quota", ignoreCase = true) ->
            "Too many SMS attempts. Please wait a bit or continue with Google."
        e is FirebaseNetworkException ->
            "No internet connection. Check your network and try again."
        else -> msg.ifBlank { "Phone verification failed. Please try again." }
    }
}

class AuthManager(private val appContext: Context) {
    private val credentialManager = CredentialManager.create(appContext)
    private val auth = Firebase.auth

    fun linkedProviderIds(): List<String> =
        auth.currentUser?.providerData
            ?.map { it.providerId }
            ?.filter { it.isNotBlank() && it != "firebase" }
            ?.distinct()
            .orEmpty()

    /**
     * Validates an existing Firebase session on app startup so revoked/expired accounts are
     * signed out cleanly while transient offline failures keep the cached session usable.
     */
    suspend fun validateCurrentSession(): SessionStatus {
        val user = auth.currentUser ?: return SessionStatus.SignedOut
        return try {
            user.getIdToken(false).await()
            SessionStatus.Valid(user)
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseNetworkException) {
            // Keep cached authenticated session working offline
            SessionStatus.Valid(user)
        } catch (e: FirebaseAuthInvalidUserException) {
            signOut()
            SessionStatus.Expired(friendlyGoogleAuthError(e))
        } catch (e: FirebaseAuthException) {
            if (e.errorCode == "ERROR_USER_TOKEN_EXPIRED" ||
                e.errorCode == "ERROR_INVALID_USER_TOKEN" ||
                e.errorCode == "ERROR_USER_DISABLED"
            ) {
                signOut()
                SessionStatus.Expired(friendlyGoogleAuthError(e))
            } else {
                SessionStatus.Valid(user)
            }
        } catch (e: Exception) {
            Log.w("Auth", "Session validation check skipped: ${e.message}")
            SessionStatus.Valid(user)
        }
    }

    suspend fun attemptAutoSignIn(activity: Activity): AuthResult {
        auth.currentUser?.let { existing ->
            return AuthResult.Success(existing, isNewUser = false)
        }
        return try {
            val webClientId = appContext.getString(R.string.default_web_client_id)
            val option = GetGoogleIdOption.Builder()
                .setServerClientId(webClientId)
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleId = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleId.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).await()
                val user = authResult.user
                if (user != null) {
                    AuthResult.Success(
                        user = user,
                        isNewUser = authResult.additionalUserInfo?.isNewUser == true
                    )
                } else {
                    AuthResult.Cancelled
                }
            } else {
                AuthResult.Cancelled
            }
        } catch (_: NoCredentialException) {
            AuthResult.Cancelled
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Auto sign-in cancelled", e)
            AuthResult.Cancelled
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Auto sign-in skipped: ${e.message}")
            AuthResult.Cancelled
        }
    }

    suspend fun signInWithGoogle(context: Context): AuthResult {
        val activity = context.findActivity()
            ?: return AuthResult.Error("Unable to open Google Sign-In dialog from this context.")
        return try {
            val webClientId = appContext.getString(R.string.default_web_client_id)
            val option = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleId = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleId.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).await()
                val user = authResult.user
                if (user != null) {
                    AuthResult.Success(
                        user = user,
                        isNewUser = authResult.additionalUserInfo?.isNewUser == true
                    )
                } else {
                    AuthResult.Error("Google sign-in did not return a user account.")
                }
            } else {
                AuthResult.Error("Unexpected credential type received from Google.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Interactive Google Sign-In cancelled", e)
            AuthResult.Cancelled
        } catch (e: GetCredentialException) {
            Log.w("Auth", "Google Sign-In failed: ${e.message}", e)
            AuthResult.Error(friendlyGoogleAuthError(e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Unexpected Google Sign-In error", e)
            AuthResult.Error(friendlyGoogleAuthError(e))
        }
    }

    /**
     * Links a Google credential to the currently signed-in account (e.g. a phone-authenticated
     * account), or verifies/switches if already linked.
     */
    suspend fun linkGoogleAccount(context: Context): AuthResult {
        val currentUser = auth.currentUser
            ?: return AuthResult.Error("Sign in first before linking a Google account.")
        val activity = context.findActivity()
            ?: return AuthResult.Error("Unable to open Google account picker from this screen.")
        return try {
            val webClientId = appContext.getString(R.string.default_web_client_id)
            val option = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleId = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleId.idToken, null)
                val linked = currentUser.linkWithCredential(firebaseCred).await().user ?: currentUser
                AuthResult.Success(linked, isNewUser = false)
            } else {
                AuthResult.Error("Unexpected credential type received from Google.")
            }
        } catch (e: GetCredentialCancellationException) {
            AuthResult.Cancelled
        } catch (e: GetCredentialException) {
            AuthResult.Error(friendlyGoogleAuthError(e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthResult.Error(friendlyGoogleAuthError(e))
        }
    }

    /**
     * Re-authenticates the user with Google (when linked), removes their Nenowa Firestore profile
     * records via [onBeforeAuthDelete], and deletes the Firebase Authentication account.
     */
    suspend fun deleteAccountWithReauth(
        context: Context,
        onBeforeAuthDelete: suspend (String) -> Result<Unit>
    ): AuthResult {
        val user = auth.currentUser
            ?: return AuthResult.Error("You are not currently signed in.")
        val hasGoogle = user.providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID }
        if (hasGoogle) {
            val activity = context.findActivity()
                ?: return AuthResult.Error("Unable to confirm your Google account from this screen.")
            try {
                val webClientId = appContext.getString(R.string.default_web_client_id)
                val option = GetSignInWithGoogleOption.Builder(webClientId).build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(option)
                    .build()
                val result = credentialManager.getCredential(activity, request)
                val credential = result.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleId = GoogleIdTokenCredential.createFrom(credential.data)
                    val firebaseCred = GoogleAuthProvider.getCredential(googleId.idToken, null)
                    user.reauthenticate(firebaseCred).await()
                } else {
                    return AuthResult.Error("Could not confirm your Google account.")
                }
            } catch (_: GetCredentialCancellationException) {
                return AuthResult.Cancelled
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return AuthResult.Error(friendlyGoogleAuthError(e))
            }
        }

        val uid = user.uid
        val cleanupRes = onBeforeAuthDelete(uid)
        if (cleanupRes.isFailure) {
            return AuthResult.Error(
                cleanupRes.exceptionOrNull()?.message
                    ?: "Failed to remove your Nenowa profile data. Please try again."
            )
        }

        return try {
            user.delete().await()
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state after deletion: ${e.message}")
                }
            }
            AuthResult.Success(user, isNewUser = false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthResult.Error(friendlyGoogleAuthError(e))
        }
    }

    fun startPhoneVerification(
        context: Context,
        e164Phone: String,
        resendToken: PhoneAuthProvider.ForceResendingToken? = null,
        onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
        onAutoVerified: (FirebaseUser, isNewUser: Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        val activity = context.findActivity()
        if (activity == null) {
            onError("Unable to start phone verification from this screen.")
            return
        }
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                auth.signInWithCredential(credential)
                    .addOnSuccessListener { result ->
                        val user = result.user
                        if (user != null) {
                            onAutoVerified(user, result.additionalUserInfo?.isNewUser == true)
                        } else {
                            onError("Phone sign-in did not return an account.")
                        }
                    }
                    .addOnFailureListener { ex ->
                        onError(friendlyPhoneAuthError(ex))
                    }
            }

            override fun onVerificationFailed(ex: FirebaseException) {
                onError(friendlyPhoneAuthError(ex))
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                onCodeSent(verificationId, token)
            }
        }

        val optionsBuilder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(e164Phone)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
        if (resendToken != null) {
            optionsBuilder.setForceResendingToken(resendToken)
        }
        try {
            PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
        } catch (ex: Exception) {
            onError(friendlyPhoneAuthError(ex))
        }
    }

    suspend fun verifyPhoneOtp(verificationId: String, smsCode: String): AuthResult {
        if (!isValidOtpCode(smsCode)) {
            return AuthResult.Error("Enter the 6-digit SMS verification code.")
        }
        return try {
            val credential = PhoneAuthProvider.getCredential(verificationId, smsCode.trim())
            val authResult = auth.signInWithCredential(credential).await()
            val user = authResult.user
            if (user != null) {
                AuthResult.Success(
                    user = user,
                    isNewUser = authResult.additionalUserInfo?.isNewUser == true
                )
            } else {
                AuthResult.Error("Verification succeeded but no account was returned.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthResult.Error(friendlyPhoneAuthError(e))
        }
    }

    suspend fun signOut() {
        withContext(NonCancellable) {
            auth.signOut()
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            }
        }
    }
}
