package com.mediabrowser.core.browser

import android.net.Uri
import android.os.Message
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream

class MediaWebViewClient(
    private val adBlockEngine: AdBlockEngine,
    private val spatialNavBridge: SpatialNavBridge? = null,
    private val onPageUpdated: (url: String, title: String?) -> Unit = { _, _ -> },
    private val onBlockedEvent: (blockedCount: Int) -> Unit = {}
) : WebViewClient() {

    private var currentHost: String? = null

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        val url = request?.url?.toString()
        if (adBlockEngine.shouldBlockRequest(url)) {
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
            return true
        }
        if (adBlockEngine.isSuspiciousRedirect(
                currentHost = currentHost,
                targetUrl = targetUrl,
                isRedirect = request.isRedirect,
                hasGesture = request.hasGesture()
            )
        ) {
            onBlockedEvent(adBlockEngine.blockedCount)
            return true
        }
        return false
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        if (!url.isNullOrBlank()) {
            currentHost = runCatching { Uri.parse(url).host }.getOrNull()
            onPageUpdated(url, view?.title)
        }
        if (view != null) {
            spatialNavBridge?.injectInto(view)
        }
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
    ): Boolean = false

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
}
