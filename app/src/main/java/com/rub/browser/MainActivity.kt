package com.rub.browser

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var address: EditText
    private var httpsOnly = true
    private var blockAds = true
    private val blockedHosts = setOf("doubleclick.net", "googlesyndication.com", "googleadservices.com", "adnxs.com", "popads.net", " taboola.com")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CookieManager.getInstance().setAcceptCookie(true)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.WHITE) }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(8, 8, 8, 8) }
        address = EditText(this).apply {
            hint = "Search or enter address"
            singleLine = true
            imeOptions = EditorInfo.IME_ACTION_GO
            setTextColor(Color.BLACK)
        }
        val go = Button(this).apply { text = "Go"; setOnClickListener { navigate(address.text.toString()) } }
        val privacy = Button(this).apply { text = "Privacy"; setOnClickListener { showPrivacy() } }
        bar.addView(address, LinearLayout.LayoutParams(0, 48, 1f))
        bar.addView(go)
        bar.addView(privacy)
        root.addView(bar)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.javaScriptCanOpenWindowsAutomatically = false
        web.settings.setSupportMultipleWindows(false)
        web.settings.allowFileAccess = false
        web.settings.allowContentAccess = false
        web.settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return true
                if (httpsOnly && url.startsWith("http://")) {
                    view?.loadUrl(url.replaceFirst("http://", "https://"))
                    return true
                }
                return false
            }
            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val host = request?.url?.host?.lowercase() ?: return null
                if (blockAds && blockedHosts.any { host == it || host.endsWith(".$it") }) {
                    return WebResourceResponse("text/plain", "utf-8", 204, "Blocked", mapOf(), null)
                }
                return null
            }
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                address.setText(url ?: "")
            }
        }
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(4, 4, 4, 4) }
        fun navButton(label: String, action: () -> Unit) {
            nav.addView(Button(this).apply { text = label; setOnClickListener { action() } }, LinearLayout.LayoutParams(0, 52, 1f))
        }
        navButton("Back") { if (web.canGoBack()) web.goBack() }
        navButton("Forward") { if (web.canGoForward()) web.goForward() }
        navButton("Home") { web.loadUrl("https://www.google.com") }
        navButton("Reload") { web.reload() }
        root.addView(nav)
        setContentView(root)
        address.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_GO || action == EditorInfo.IME_ACTION_SEARCH) { navigate(address.text.toString()); true } else false
        }
        if (savedInstanceState == null) web.loadUrl("https://www.google.com") else web.restoreState(savedInstanceState)
    }

    private fun navigate(raw: String) {
        val value = raw.trim()
        if (value.isEmpty()) return
        var target = if (value.contains("://")) value else if (value.contains(".") && !value.contains(" ")) "https://$value" else "https://www.google.com/search?q=" + android.net.Uri.encode(value)
        if (httpsOnly && target.startsWith("http://")) target = target.replaceFirst("http://", "https://")
        web.loadUrl(target)
    }

    private fun showPrivacy() {
        val labels = arrayOf("Block ads and common trackers", "HTTPS-only mode", "Block third-party cookies")
        val checks = booleanArrayOf(blockAds, httpsOnly, true)
        AlertDialogBuilder().show(labels, checks)
    }

    private inner class AlertDialogBuilder {
        fun show(labels: Array<String>, checks: BooleanArray) {
            android.app.AlertDialog.Builder(this@MainActivity)
                .setTitle("Privacy protection")
                .setMultiChoiceItems(labels, checks) { _, which, enabled ->
                    when (which) {
                        0 -> blockAds = enabled
                        1 -> httpsOnly = enabled
                        2 -> CookieManager.getInstance().setAcceptThirdPartyCookies(web, !enabled)
                    }
                }
                .setNeutralButton("Clear site data") { _, _ ->
                    CookieManager.getInstance().removeAllCookies(null)
                    web.clearCache(true)
                    web.clearHistory()
                    android.webkit.WebStorage.getInstance().deleteAllData()
                    Toast.makeText(this@MainActivity, "Site data cleared", Toast.LENGTH_SHORT).show()
                }
                .setPositiveButton("Done", null)
                .show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) { web.saveState(outState); super.onSaveInstanceState(outState) }
    override fun onBackPressed() { if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed() }
    override fun onDestroy() { if (::web.isInitialized) web.destroy(); super.onDestroy() }
}
