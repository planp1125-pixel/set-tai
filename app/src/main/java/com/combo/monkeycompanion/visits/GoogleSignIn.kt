package com.combo.monkeycompanion.visits

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.combo.monkeycompanion.BuildConfig
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.io.IOException

/**
 * v10.56 "Sign in with Google" through Android's Credential Manager. Returns a Google ID token that our own
 * Friend Visits server verifies (signature, audience = our web client ID, expiry) and links to the Settai account.
 * Nothing from Google is stored on the phone.
 */
internal object GoogleSignIn {
    /** False in builds made without a web client ID: the Google rows are hidden then. */
    val available: Boolean get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    class Cancelled : IOException("Google sign-in was cancelled.")

    suspend fun idToken(activity: Activity, clientId: String = BuildConfig.GOOGLE_WEB_CLIENT_ID): String {
        require(clientId.isNotBlank()) { "Google sign-in isn’t set up in this build." }
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
            .build()
        val response = try {
            CredentialManager.create(activity).getCredential(activity, request)
        } catch (e: GetCredentialCancellationException) {
            throw Cancelled()
        } catch (e: GetCredentialException) {
            throw IOException("Google sign-in didn’t work on this phone. ${e.message.orEmpty()}".trim())
        }
        val credential = response.credential
        if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            return GoogleIdTokenCredential.createFrom(credential.data).idToken
        }
        throw IOException("Google didn’t return a sign-in token.")
    }
}
