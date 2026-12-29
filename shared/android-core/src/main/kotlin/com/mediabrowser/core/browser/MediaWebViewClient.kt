package com.mediabrowser.core.browser

import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Message
import android.util.Log
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream

class MediaWebViewClient(
    private val adBlockEngine: AdBlockEngine,
    private val spatialNavBridge: SpatialNavBridge? = null,
    private val onPageUpdated: (url: String, title: String?) -> Unit = { _, _ -> },
    private val onBlockedEvent: (blockedCount: Int) -> Unit = {},
    private val onLoadError: (code: String, description: String, failingUrl: String) -> Unit = { _, _, _ -> }
) : WebViewClient() {

    private var currentHost: String? = null

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        Log.i(TAG, "onPageStarted: $url")
    }

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        val url = request?.url?.toString()
        if (adBlockEngine.shouldBlockRequest(url)) {
            Log.w(TAG, "BLOCKED subresource: $url")
            onBlockedEvent(adBlockEngine.blockedCount)
            return emptyBlockedResponse()
        }
        return super.shouldInterceptRequest(view, request)
    }

    override fun shouldOverrideUrlLoading(
        view: WebView?,
        request: WebResourceRequest?
    ): Boolean {
        val targetUrl = request?.url?.toString() ?: return false
        val scheme = request.url?.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            Log.w(TAG, "BLOCKED non-http scheme: $targetUrl")
            return true
        }
        if (adBlockEngine.isSuspiciousRedirect(
                currentHost = currentHost,
                targetUrl = targetUrl,
                isRedirect = request.isRedirect,
                hasGesture = request.hasGesture()
            )
        ) {
            Log.w(TAG, "BLOCKED ad redirect: $targetUrl")
            onBlockedEvent(adBlockEngine.blockedCount)
            return true
        }
        Log.i(TAG, "ALLOW navigation: $targetUrl (isRedirect=${request.isRedirect})")
        return false
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        Log.i(TAG, "onPageFinished: $url (title=${view?.title})")
        if (!url.isNullOrBlank()) {
            currentHost = runCatching { Uri.parse(url).host }.getOrNull()
            onPageUpdated(url, view?.title)
        }
        if (view != null) {
            spatialNavBridge?.injectInto(view)
            // Kurze Diagnose für SPA-Rendering & unbehandelte Promise-Rejections
            view.evaluateJavascript(
                """
                (function() {
                  if (!window.__mbDiag) {
                    window.__mbDiag = true;
                    window.addEventListener('error', function(e) {
                      console.error('MB_WIN_ERR: ' + (e.message || e.type));
                    });
                    window.addEventListener('unhandledrejection', function(e) {
                      console.error('MB_PROMISE_ERR: ' + (e.reason && e.reason.message ? e.reason.message : String(e.reason)));
                    });
                  }
                  setTimeout(function() {
                    console.log('MB_DOM_CHECK: children=' + (document.body ? document.body.children.length : -1)
                      + ' textLen=' + (document.body && document.body.innerText ? document.body.innerText.trim().length : 0)
                      + ' htmlLen=' + (document.documentElement ? document.documentElement.innerHTML.length : 0));
                  }, 2000);
                })();
                """.trimIndent(),
                null
            )
        }
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?
    ) {
        super.onReceivedError(view, request, error)
        val code = error?.errorCode?.toString() ?: "UNKNOWN"
        val desc = error?.description?.toString() ?: "Unbekannter Ladefehler"
        val failingUrl = request?.url?.toString().orEmpty()
        if (request?.isForMainFrame == true) {
            Log.e(TAG, "MAIN_FRAME_ERROR [$code] $desc -> $failingUrl")
            onLoadError(code, desc, failingUrl)
        } else {
            Log.w(TAG, "SUBRESOURCE_ERROR [$code] $desc -> $failingUrl")
        }
    }

    override fun onReceivedHttpError(
        view: WebView?,
        request: WebResourceRequest?,
        errorResponse: WebResourceResponse?
    ) {
        super.onReceivedHttpError(view, request, errorResponse)
        val status = errorResponse?.statusCode ?: -1
        val reason = errorResponse?.reasonPhrase ?: "HTTP Error"
        val failingUrl = request?.url?.toString().orEmpty()
        if (request?.isForMainFrame == true) {
            Log.e(TAG, "MAIN_FRAME_HTTP_ERROR [$status] $reason -> $failingUrl")
            if (status >= 400) {
                onLoadError("HTTP_$status", reason, failingUrl)
            }
        } else if (status >= 400) {
            Log.w(TAG, "SUBRESOURCE_HTTP_ERROR [$status] $reason -> $failingUrl")
        }
    }

    override fun onReceivedSslError(
        view: WebView?,
        handler: SslErrorHandler?,
        error: SslError?
    ) {
        val primaryError = error?.primaryError ?: -1
        val failingUrl = error?.url.orEmpty()
        Log.e(TAG, "SSL_ERROR [code=$primaryError] -> $failingUrl")
        onLoadError("SSL_$primaryError", "SSL-Zertifikatsfehler auf Fire OS 6", failingUrl)
        handler?.cancel()
    }

    private fun emptyBlockedResponse(): WebResourceResponse =
        WebResourceResponse(
            "text/plain",
            "utf-8",
            204,
            "No Content",
            emptyMap(),
            ByteArrayInputStream(ByteArray(0))
        )

    companion object {
        const val TAG = "MediaBrowser"
    }
}

class MediaWebChromeClient(
    private val onEnterFullscreen: (View, CustomViewCallback) -> Unit,
    private val onExitFullscreen: () -> Unit,
    private val onTitleChanged: (String) -> Unit = {}
) : WebChromeClient() {

    override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: Message?
    ): Boolean {
        Log.i(MediaWebViewClient.TAG, "BLOCKED popup window (onCreateWindow)")
        return false
    }

    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (view != null && callback != null) {
            onEnterFullscreen(view, callback)
        }
    }

    override fun onHideCustomView() {
        onExitFullscreen()
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        if (!title.isNullOrBlank()) {
            onTitleChanged(title)
        }
    }

    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
        if (consoleMessage != null) {
            val level = consoleMessage.messageLevel().name
            Log.i(
                MediaWebViewClient.TAG,
                "JS_$level: ${consoleMessage.message()} (${consoleMessage.sourceId()}:${consoleMessage.lineNumber()})"
            )
        }
        return super.onConsoleMessage(consoleMessage)
    }
}
