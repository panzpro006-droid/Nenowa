package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?
) {
    val auth = Firebase.auth
    val user = auth.currentUser
    val providerArray = JSONArray().apply {
        user?.providerData?.forEach { info ->
            put(
                JSONObject().apply {
                    put("providerId", info.providerId)
                    put("displayName", info.displayName)
                    put("email", info.email)
                    put("photoUrl", info.photoUrl?.toString())
                }
            )
        }
    }
    val json = JSONObject().apply {
        put("error", error.message ?: error.toString())
        put("operationType", operationType.value)
        put("path", path ?: "")
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", user?.uid)
                put("email", user?.email)
                put("emailVerified", user?.isEmailVerified)
                put("isAnonymous", user?.isAnonymous)
                put("providerInfo", providerArray)
            }
        )
    }
    Log.e("FirestoreError", json.toString(), error)
}

fun Throwable.unwrapFirestoreException(): FirebaseFirestoreException? {
    var cursor: Throwable? = this
    var depth = 0
    while (cursor != null && depth < 12) {
        if (cursor is FirebaseFirestoreException) return cursor
        cursor = cursor.cause
        depth++
    }
    return null
}

fun Throwable.isPureCancellation(): Boolean {
    return this is CancellationException && this.unwrapFirestoreException() == null
}

fun friendlyErrorMessage(error: Throwable): String {
    val fsErr = error.unwrapFirestoreException()
    if (fsErr != null) {
        return when (fsErr.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Permission denied. Make sure you're signed in with a verified Google account."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Network unavailable. Check your connection and try again."
            FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
                "A required Firestore index or condition is missing."
            FirebaseFirestoreException.Code.NOT_FOUND ->
                "The requested item could not be found."
            FirebaseFirestoreException.Code.ALREADY_EXISTS ->
                "That item already exists."
            else -> fsErr.localizedMessage ?: "Database request failed."
        }
    }
    return error.localizedMessage?.takeIf { it.isNotBlank() } ?: "Something went wrong."
}
