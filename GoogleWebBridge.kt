package sdn.pancawati.sim

import android.app.Activity
import android.content.Context
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

class GoogleWebBridge(
    private val activity: Activity,
    private val webView: WebView,
    private val webClientId: String,
    private val scope: CoroutineScope
) {
    private val credentialManager = CredentialManager.create(activity)

    @JavascriptInterface
    fun startGoogleLogin() {
        scope.launch(Dispatchers.IO) {
            try {
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .setAutoSelectEnabled(false)
                    .build()

                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

                val result = credentialManager.getCredential(
                    context = activity as Context,
                    request = request
                )

                val credential = result.credential
                if (credential is GoogleIdTokenCredential) {
                    val payload = JSONObject().apply {
                        put("success", true)
                        put("idToken", credential.idToken)
                        put("email", credential.id)
                        put("displayName", credential.displayName ?: JSONObject.NULL)
                        put("givenName", credential.givenName ?: JSONObject.NULL)
                        put("familyName", credential.familyName ?: JSONObject.NULL)
                        put("profilePictureUri", credential.profilePictureUri?.toString() ?: JSONObject.NULL)
                    }
                    sendResultToWeb(payload)
                } else {
                    sendErrorToWeb("Tipe kredensial Google tidak dikenali.")
                }
            } catch (e: GetCredentialException) {
                Log.e("GoogleWebBridge", "Google login gagal/dibatalkan", e)
                sendErrorToWeb(e.localizedMessage ?: "Login Google dibatalkan atau gagal.")
            } catch (e: Exception) {
                Log.e("GoogleWebBridge", "Error tak terduga saat login Google", e)
                sendErrorToWeb(e.localizedMessage ?: "Terjadi kesalahan saat login Google.")
            }
        }
    }

    private suspend fun sendResultToWeb(payload: JSONObject) {
        val jsonArg = JSONObject.quote(payload.toString())
        withContext(Dispatchers.Main) {
            val js = """
                (function() {
                    if (typeof window.__pwCompleteGoogleAccountLogin === 'function') {
                        window.__pwCompleteGoogleAccountLogin($jsonArg);
                    } else {
                        console.warn('window.__pwCompleteGoogleAccountLogin belum terdefinisi');
                    }
                })();
            """.trimIndent()
            webView.evaluateJavascript(js, null)
        }
    }

    private suspend fun sendErrorToWeb(message: String) {
        val errorPayload = JSONObject().apply {
            put("success", false)
            put("error", message)
        }
        sendResultToWeb(errorPayload)
    }
}
