package com.example.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object AuthHelper {
    private const val TAG = "Auth"

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    fun getAppSigningSha1(context: Context): String? {
        return try {
            val pm = context.packageManager
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo ?: return null
                if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners else signingInfo.signingCertificateHistory
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
            }
            val cert = signatures?.firstOrNull() ?: return null
            val digest = MessageDigest.getInstance("SHA-1").digest(cert.toByteArray())
            digest.joinToString(":") { "%02X".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope
    ) {
        if (Firebase.auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        scope.launch {
            try {
                val activityOrContext = context.findActivity() ?: context
                val cred = credentialManager.getCredential(activityOrContext, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope,
        onAuthCancelled: () -> Unit = {}
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val primaryRequest = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val activity = context.findActivity()
                    ?: error("Activity context required for Google Sign-In")
                val cred = try {
                    credentialManager.getCredential(activity, primaryRequest).credential
                } catch (primaryErr: Exception) {
                    if (primaryErr is NoCredentialException ||
                        primaryErr is GetCredentialUnsupportedException ||
                        primaryErr is GetCredentialProviderConfigurationException
                    ) {
                        if (BuildConfig.DEBUG) {
                            Log.w(TAG, "Primary SignInWithGoogle failed (${primaryErr::class.simpleName}), trying GetGoogleIdOption fallback", primaryErr)
                        }
                        val fallbackOption = GetGoogleIdOption.Builder()
                            .setFilterByAuthorizedAccounts(false)
                            .setServerClientId(clientId)
                            .setAutoSelectEnabled(false)
                            .build()
                        val fallbackRequest = GetCredentialRequest.Builder()
                            .addCredentialOption(fallbackOption)
                            .build()
                        credentialManager.getCredential(activity, fallbackRequest).credential
                    } else {
                        throw primaryErr
                    }
                }

                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onAuthError("Unexpected credential type returned by Google Sign-In")
                }
            } catch (e: GetCredentialCancellationException) {
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
                }
                val msg = e.message.orEmpty()
                val looksLikeSystemOrConfigFailure =
                    msg.contains("28444") ||
                        msg.contains("developer", ignoreCase = true) ||
                        msg.contains("blocked", ignoreCase = true) ||
                        msg.contains("reauth", ignoreCase = true) ||
                        msg.contains("configuration", ignoreCase = true) ||
                        msg.contains("sha", ignoreCase = true)
                if (looksLikeSystemOrConfigFailure) {
                    val shaSuffix = debugShaSuffix(context)
                    onAuthError(
                        if (BuildConfig.DEBUG) {
                            "Google Sign-In blocked/misconfigured: $msg$shaSuffix"
                        } else {
                            "Google Sign-In could not be completed. Please try again later."
                        }
                    )
                } else {
                    onAuthCancelled()
                }
            } catch (e: NoCredentialException) {
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "No Google credential available: ${e.message}", e)
                }
                val shaSuffix = debugShaSuffix(context)
                onAuthError(
                    "No Google account available or Google Sign-In rejected on this device. Make sure a Google account is signed in and Play Services is up to date.$shaSuffix"
                )
            } catch (e: GetCredentialException) {
                if (BuildConfig.DEBUG) {
                    Log.e(TAG, "Google CredentialManager failed (${e::class.simpleName}): ${e.message}", e)
                }
                val shaSuffix = debugShaSuffix(context)
                onAuthError("${e.localizedMessage ?: e::class.simpleName ?: "Google Sign-In failed"}$shaSuffix")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) {
                    Log.e(TAG, "Google Sign-In failed", e)
                }
                val shaSuffix = debugShaSuffix(context)
                onAuthError("${e.localizedMessage ?: "Google Sign-In failed"}$shaSuffix")
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    if (BuildConfig.DEBUG) {
                        Log.w(TAG, "Failed to clear credential state: ${e.message}")
                    }
                } finally {
                    Firebase.auth.signOut()
                    withContext(Dispatchers.Main) {
                        onSignOutComplete()
                    }
                }
            }
        }
    }

    private fun debugShaSuffix(context: Context): String {
        if (!BuildConfig.DEBUG) return ""
        val sha1 = getAppSigningSha1(context)
        return if (sha1 != null) "\nApp SHA-1: $sha1" else ""
    }
}
