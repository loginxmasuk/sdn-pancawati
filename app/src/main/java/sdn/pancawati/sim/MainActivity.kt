package sdn.pancawati.sim

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        setContentView(webView)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }

        webView.webViewClient = WebViewClient()

        val bridge = GoogleWebBridge(
            activity = this,
            webView = webView,
            webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID,
            scope = lifecycleScope
        )
        webView.addJavascriptInterface(bridge, "AndroidGoogleBridge")

        webView.loadUrl("file:///android_asset/index.html") // sesuaikan dengan file/URL web Anda
    }

    override fun onDestroy() {
        webView.removeJavascriptInterface("AndroidGoogleBridge")
        webView.destroy()
        super.onDestroy()
    }
}
