package sdn.pancawati.sim

import android.app.Activity
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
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
        val cleanClientId = webClientId.trim()
        if (cleanClientId.isEmpty()) {
            scope.launch {
                sendErrorToWeb("GOOGLE_WEB_CLIENT_ID belum diatur pada build aplikasi.")
            }
            return
        }

        scope.launch(Dispatchers.IO) {
            try {
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(cleanClientId)
                    .setAutoSelectEnabled(false)
                    .build()

                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

                val result = credentialManager.getCredential(
                    context = activity,
                    request = request
                )

                when (val credential = result.credential) {
                    is GoogleIdTokenCredential -> {
                        val photoUri = credential.profilePictureUri?.toString() ?: ""
                        val displayName = credential.displayName ?: credential.id
                        val payload = JSONObject().apply {
                            put("success", true)
                            put("idToken", credential.idToken)
                            put("email", credential.id)
                            put("name", displayName)
                            put("displayName", credential.displayName ?: JSONObject.NULL)
                            put("givenName", credential.givenName ?: JSONObject.NULL)
                            put("familyName", credential.familyName ?: JSONObject.NULL)
                            put("profilePictureUri", if (photoUri.isEmpty()) JSONObject.NULL else photoUri)
                            put("picture", photoUri)
                            put("photoURL", photoUri)
                        }
                        sendResultToWeb(payload)
                    }
                    else -> {
                        sendErrorToWeb("Tipe kredensial Google tidak dikenali.")
                    }
                }
            } catch (e: GetCredentialCancellationException) {
                Log.i("GoogleWebBridge", "Login Google dibatalkan pengguna", e)
                sendErrorToWeb("Login Google dibatalkan.")
            } catch (e: GetCredentialException) {
                Log.e("GoogleWebBridge", "Google login gagal", e)
                sendErrorToWeb(e.localizedMessage ?: "Gagal mengambil kredensial Google.")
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
                    try {
                        var raw = $jsonArg;
                        var parsed = typeof raw === 'string' ? JSON.parse(raw) : raw;
                        if (typeof window.__pwCompleteGoogleAccountLogin === 'function') {
                            window.__pwCompleteGoogleAccountLogin(parsed);
                        } else {
                            window.__pwPendingGoogleLoginPayload = parsed;
                            console.warn('window.__pwCompleteGoogleAccountLogin belum terdefinisi, payload disimpan sementara');
                        }
                    } catch (err) {
                        console.error('Gagal mengirim hasil login ke web:', err);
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
