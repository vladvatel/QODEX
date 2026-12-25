package com.example.qodex.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface GoogleAuthState {
    data object SignedOut : GoogleAuthState
    data object Loading : GoogleAuthState
    data class SignedIn(
        val uid: String,
        val email: String?,
        val displayName: String?,
        val photoUrl: String?
    ) : GoogleAuthState
    data object Cancelled : GoogleAuthState
    data object Offline : GoogleAuthState
    data class Error(val messageRo: String, val messageEn: String) : GoogleAuthState
}

/**
 * Optional Google Sign-In powered by Firebase Auth + Android Credential Manager.
 *
 * Strictly Auth-only: NO Firestore, NO Firebase Storage, NO cloud project sync,
 * and NO gating over local project editing or offline features.
 */
class GoogleAuthManager(
    context: Context
) {
    private val appContext = context.applicationContext
    private val credentialManager by lazy { CredentialManager.create(appContext) }
    private val auth: FirebaseAuth? by lazy { runCatching { Firebase.auth }.getOrNull() }

    private val _state = MutableStateFlow<GoogleAuthState>(GoogleAuthState.SignedOut)
    val state: StateFlow<GoogleAuthState> = _state.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _state.value = if (user != null) user.toSignedInState() else GoogleAuthState.SignedOut
    }

    init {
        runCatching {
            val current = auth?.currentUser
            if (current != null) {
                _state.value = current.toSignedInState()
            }
            auth?.addAuthStateListener(authListener)
        }
    }

    fun release() {
        runCatching { auth?.removeAuthStateListener(authListener) }
    }

    fun hasGoogleConfig(): Boolean =
        runCatching { appContext.getString(R.string.default_web_client_id).isNotBlank() }.getOrDefault(false)

    private fun isOnline(): Boolean = runCatching {
        val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return@runCatching true
        val network = cm.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(true)

    /**
     * Silent startup attempt using GetGoogleIdOption in its own single-option request.
     * Never shows intrusive errors when unauthenticated or offline.
     */
    fun attemptAutoSignIn(activityContext: Context, scope: CoroutineScope) {
        val firebaseAuth = auth ?: return
        if (firebaseAuth.currentUser != null) {
            _state.value = firebaseAuth.currentUser!!.toSignedInState()
            return
        }
        if (!isOnline()) return
        val activity = activityContext.findActivity() ?: return
        val clientId = runCatching { appContext.getString(R.string.default_web_client_id) }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: return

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
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val result = firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    result.user?.let { _state.value = it.toSignedInState() }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: NoCredentialException) {
                // Silent skip on clean devices
            } catch (e: Exception) {
                Log.w("Auth", "Silent Google Sign-In skipped: ${e.message}")
            }
        }
    }

    /**
     * Interactive sign-in using GetSignInWithGoogleOption in its own single-option request.
     */
    fun signInWithGoogle(activityContext: Context, scope: CoroutineScope) {
        if (!isOnline()) {
            _state.value = GoogleAuthState.Offline
            return
        }
        val firebaseAuth = auth ?: run {
            _state.value = GoogleAuthState.Error(
                messageRo = "Firebase Auth nu este inițializat. Verifică google-services.json.",
                messageEn = "Firebase Auth is not initialized. Check google-services.json."
            )
            return
        }
        val activity = activityContext.findActivity() ?: run {
            _state.value = GoogleAuthState.Error(
                messageRo = "Nu s-a putut porni autentificarea fără un context Activity.",
                messageEn = "Unable to launch Google Sign-In without an Activity context."
            )
            return
        }
        val clientId = try {
            appContext.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            _state.value = GoogleAuthState.Error(
                messageRo = "Configurația Google Sign-In lipsește (default_web_client_id).",
                messageEn = "Google Sign-In configuration missing (default_web_client_id)."
            )
            return
        }

        _state.value = GoogleAuthState.Loading
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val result = firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    val user = result.user
                    if (user != null) {
                        _state.value = user.toSignedInState()
                    } else {
                        _state.value = GoogleAuthState.Error(
                            messageRo = "Autentificarea nu a returnat un cont valid.",
                            messageEn = "Sign-in did not return a valid account."
                        )
                    }
                } else {
                    _state.value = GoogleAuthState.Error(
                        messageRo = "Tip de acreditare Google neașteptat.",
                        messageEn = "Unexpected Google credential type."
                    )
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
                _state.value = GoogleAuthState.Cancelled
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Auth", "Google Sign-In failed", e)
                _state.value = GoogleAuthState.Error(
                    messageRo = "Eroare Firebase/Google Sign-In: ${e.localizedMessage ?: "eroare necunoscută"}",
                    messageEn = "Firebase/Google Sign-In error: ${e.localizedMessage ?: "unknown error"}"
                )
            }
        }
    }

    fun signOut(scope: CoroutineScope, onComplete: () -> Unit = {}) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    runCatching { auth?.signOut() }
                    _state.value = GoogleAuthState.SignedOut
                    onComplete()
                }
            }
        }
    }

    private fun FirebaseUser.toSignedInState(): GoogleAuthState.SignedIn =
        GoogleAuthState.SignedIn(
            uid = uid,
            email = email,
            displayName = displayName,
            photoUrl = photoUrl?.toString()
        )
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
