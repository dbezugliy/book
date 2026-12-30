package com.bookclub.app

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.webkit.JsResult
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.WebViewAssetLoader

/** index.html checks for this host to keep a copy of the book for when there is no connection. */
private const val HOST = "appassets.androidplatform.net"
private const val PAGE = "https://$HOST/assets/web/index.html"

/** Shows the website's page, bundled into the app. The books themselves come live from the same database as the site. */
class MainActivity : ComponentActivity() {
    private lateinit var web: WebView
    private var broken = false
    private var picking: ValueCallback<Array<Uri>>? = null
    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        picking?.onReceiveValue(if (uri == null) null else arrayOf(uri))
        picking = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WebView.setWebContentsDebuggingEnabled(applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)

        web = WebView(this).apply {
            setBackgroundColor(getColor(R.color.paper))
            overScrollMode = WebView.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.textZoom = 100
            webViewClient = Pages()
            webChromeClient = Dialogs()
        }
        val root = FrameLayout(this).apply { setBackgroundColor(getColor(R.color.paper)); addView(web, MATCH_PARENT, MATCH_PARENT) }
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val edge = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            v.setPadding(edge.left, edge.top, edge.right, edge.bottom)
            WindowInsetsCompat.CONSUMED
        }

        // Back closes History, then leaves editing, then leaves the app.
        onBackPressedDispatcher.addCallback(this) {
            web.evaluateJavascript(
                """(() => {
                    const tap = id => { document.getElementById(id).click(); return true; };
                    if (!document.getElementById("histPanel").hidden) return tap("histBtn");
                    if (document.body.classList.contains("editing")) return tap("editBtn");
                    return false;
                })()"""
            ) { handled -> if (handled != "true") moveTaskToBack(true) }
        }
        web.loadUrl(PAGE)
    }

    override fun onStart() {
        super.onStart()
        web.onResume()
        if (broken) { broken = false; web.reload() }
    }
    override fun onStop() { web.onPause(); super.onStop() }
    override fun onDestroy() { (web.parent as? FrameLayout)?.removeView(web); web.destroy(); super.onDestroy() }

    private inner class Pages : WebViewClient() {
        private val assets = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this@MainActivity)).build()

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
            assets.shouldInterceptRequest(request.url)

        // Book links open in the browser or Drive, as they do from the site.
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val url = request.url
            if (url.host == HOST) return false
            if (url.scheme == "https" || url.scheme == "http") try {
                startActivity(Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE))
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(this@MainActivity, "No app can open this link.", Toast.LENGTH_LONG).show()
            }
            return true
        }

        // The page needs Firebase's scripts once from the internet. Without them it would stay empty.
        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.url.host != "www.gstatic.com") return
            broken = true
            view.evaluateJavascript(
                """(() => {
                    const m = document.getElementById("msg");
                    m.textContent = "Couldn't load the book. Check your connection and open the app again.";
                    m.hidden = false;
                })()""", null
            )
        }

        // Android may reclaim the page's memory in the background. Start it again.
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean { recreate(); return true }
    }

    private inner class Dialogs : WebChromeClient() {
        override fun onShowFileChooser(view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
            picking?.onReceiveValue(null)
            picking = callback
            return try { pickImage.launch("image/*"); true } catch (e: ActivityNotFoundException) { picking = null; false }
        }

        // The standard version puts the page's internal address in the title.
        override fun onJsConfirm(view: WebView, url: String, message: String, result: JsResult): Boolean {
            AlertDialog.Builder(this@MainActivity).setMessage(message)
                .setPositiveButton(android.R.string.ok) { _, _ -> result.confirm() }
                .setNegativeButton(android.R.string.cancel) { _, _ -> result.cancel() }
                .setOnCancelListener { result.cancel() }
                .show()
            return true
        }
    }
}
