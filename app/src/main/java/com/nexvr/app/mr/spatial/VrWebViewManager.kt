package com.nexvr.app.mr.spatial

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SpatialWebState(
    val currentUrl: String = "",
    val pageTitle: String = "",
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false
)

@SuppressLint("SetJavaScriptEnabled")
class SpatialWebSession(
    context: Context,
    initialUrl: String,
    desktopMode: Boolean = false
) {
    private val _state = MutableStateFlow(SpatialWebState(currentUrl = initialUrl))
    val state: StateFlow<SpatialWebState> = _state.asStateFlow()

    val webView: WebView = WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setBackgroundColor(android.graphics.Color.parseColor("#080B14"))
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            if (desktopMode) {
                userAgentString =
                    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
            }
        }

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                return !(url.startsWith("http://") || url.startsWith("https://"))
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                _state.update {
                    it.copy(
                        currentUrl = url ?: it.currentUrl,
                        canGoBack = view?.canGoBack() == true,
                        canGoForward = view?.canGoForward() == true
                    )
                }
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                _state.update { it.copy(progress = newProgress) }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    _state.update { it.copy(pageTitle = title) }
                }
            }
        }

        loadUrl(initialUrl)
    }

    fun load(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val target = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${android.net.Uri.encode(trimmed)}"
        }
        webView.loadUrl(target)
    }

    fun goBack() {
        if (webView.canGoBack()) webView.goBack()
    }

    fun goForward() {
        if (webView.canGoForward()) webView.goForward()
    }

    fun reload() {
        webView.reload()
    }

    fun scrollBy(dyPx: Int) {
        webView.post { webView.scrollBy(0, dyPx) }
    }

    fun injectKeyboardText(text: String) {
        val escaped = text
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\n", "\\n")
        val js = """
            (function() {
                var el = document.activeElement;
                if (!el || (el.tagName !== 'INPUT' && el.tagName !== 'TEXTAREA' && !el.isContentEditable)) {
                    el = document.querySelector('input[type="search"], input[type="text"], input:not([type]), textarea');
                    if (el) el.focus();
                }
                if (!el) return;
                if (el.isContentEditable) {
                    el.innerText = (el.innerText || '') + '$escaped';
                } else {
                    var start = el.selectionStart || el.value.length;
                    var val = el.value || '';
                    el.value = val.slice(0, start) + '$escaped' + val.slice(start);
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                }
            })();
        """.trimIndent()
        webView.post { webView.evaluateJavascript(js, null) }
    }

    fun injectBackspace() {
        val js = """
            (function() {
                var el = document.activeElement;
                if (!el || (el.tagName !== 'INPUT' && el.tagName !== 'TEXTAREA')) return;
                var val = el.value || '';
                if (val.length > 0) {
                    el.value = val.slice(0, -1);
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                }
            })();
        """.trimIndent()
        webView.post { webView.evaluateJavascript(js, null) }
    }

    fun submitActiveInput() {
        val js = """
            (function() {
                var el = document.activeElement;
                if (el && el.form) { el.form.submit(); return; }
                var btn = document.querySelector('button[type="submit"], #search-icon-legacy');
                if (btn) btn.click();
            })();
        """.trimIndent()
        webView.post { webView.evaluateJavascript(js, null) }
    }

    fun pause() {
        webView.onPause()
    }

    fun resume() {
        webView.onResume()
    }

    fun destroy() {
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.stopLoading()
        webView.destroy()
    }
}

/**
 * Lightweight synchronized right-eye mirror view that draws the live primary WebView surface
 * so YouTube and Web Browser pages render simultaneously in both eyes inside a VR headset.
 */
@SuppressLint("ViewConstructor")
class StereoscopicMirrorWebView(
    context: Context,
    private val sourceWebView: WebView
) : View(context) {

    private var active = true

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        active = true
        postInvalidateOnAnimation()
    }

    override fun onDetachedFromWindow() {
        active = false
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val srcW = sourceWebView.width
        val srcH = sourceWebView.height
        if (srcW > 0 && srcH > 0 && width > 0 && height > 0) {
            canvas.save()
            val sx = width.toFloat() / srcW.toFloat()
            val sy = height.toFloat() / srcH.toFloat()
            canvas.scale(sx, sy)
            canvas.translate(-sourceWebView.scrollX.toFloat(), -sourceWebView.scrollY.toFloat())
            sourceWebView.draw(canvas)
            canvas.restore()
        }
        if (active) {
            postDelayed({ if (active) invalidate() }, 33L)
        }
    }
}

@Composable
fun SpatialWebViewport(
    session: SpatialWebSession,
    isMirrorEye: Boolean,
    modifier: Modifier = Modifier
) {
    if (!isMirrorEye) {
        AndroidView(
            factory = {
                (session.webView.parent as? ViewGroup)?.removeView(session.webView)
                session.webView
            },
            modifier = modifier
        )
    } else {
        AndroidView(
            factory = { ctx ->
                StereoscopicMirrorWebView(ctx, session.webView)
            },
            modifier = modifier
        )
    }
}
