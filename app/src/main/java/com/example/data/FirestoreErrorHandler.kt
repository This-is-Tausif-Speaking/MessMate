package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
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

/**
 * Maps an exception chain to a short message that is safe to show in snackbars and
 * full-screen error states. Raw Firestore codes ("PERMISSION_DENIED: Missing or
 * insufficient permissions") are logging material, not user-facing text; validation
 * errors thrown by the app keep their own descriptive messages.
 */
fun userFacingMessage(exception: Throwable?, fallback: String): String {
    if (exception == null) return fallback
    val firestoreError = generateSequence(exception) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError != null) {
        return when (firestoreError.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "You don't have permission to do that. Sign out and back in if this keeps happening."
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "Your session expired. Sign out and back in to continue."
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "Couldn't reach the server. Check your internet connection and try again."
            FirebaseFirestoreException.Code.NOT_FOUND ->
                "That record no longer exists. Refresh and try again."
            FirebaseFirestoreException.Code.ALREADY_EXISTS ->
                "That already exists. Try a different value."
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
                "Too many requests right now. Wait a moment and try again."
            FirebaseFirestoreException.Code.ABORTED,
            FirebaseFirestoreException.Code.INTERNAL,
            FirebaseFirestoreException.Code.UNKNOWN ->
                "Something went wrong on the server. Please try again."
            else -> firestoreError.message?.takeIf { it.isNotBlank() } ?: fallback
        }
    }
    return exception.message?.trim()?.takeIf { it.isNotBlank() } ?: fallback
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        // Account details (email, uid, providers) are only attached to debug builds so they
        // never end up in production logs.
        if (BuildConfig.DEBUG) {
            val currentUser = FirebaseAuth.getInstance().currentUser
            val providerInfoList = currentUser?.providerData?.map { provider ->
                JSONObject().apply {
                    put("providerId", provider.providerId)
                    put("email", provider.email)
                }
            } ?: emptyList()
            put(
                "authInfo",
                JSONObject().apply {
                    put("userId", currentUser?.uid)
                    put("email", currentUser?.email)
                    put("emailVerified", currentUser?.isEmailVerified)
                    put("tenantId", currentUser?.tenantId)
                    put("providerInfo", JSONArray(providerInfoList))
                }
            )
        }
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}
