package com.yardspoul.poultryyards.web

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Message
import android.view.Window
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast

/**
 * The in-app browser for web installs, adapted from the project's existing WebView. It keeps
 * cookies, multiple windows (window.open / target=_blank), file uploads (the host supplies the
 * chooser), and the soft-keyboard scroll fix. Non-http links are handed to other apps.
 */
@SuppressLint("ViewConstructor", "SetJavaScriptEnabled")
class AppWebView(
    private val host: Context,
    private val window: Window,
    /** Called when the page opens a new window: the host must show [child] and track it. */
    private val onCreateChildWindow: (child: AppWebView) -> Unit,
) : WebView(host) {

    private var fileChooserHandler: ((ValueCallback<Array<Uri>>?) -> Unit)? = null

    /** Set by the host: invoked when the page asks for a file, with the callback to answer. */
    fun setFileChooserHandler(handler: (ValueCallback<Array<Uri>>?) -> Unit) {
        fileChooserHandler = handler
    }

    init {
        settings.apply {
            setSupportMultipleWindows(true)
            allowFileAccess = true
            allowContentAccess = true
            domStorageEnabled = true
            javaScriptCanOpenWindowsAutomatically = true
            userAgentString = WebSettings.getDefaultUserAgent(host)
                .replace("; wv)", "")
                .replace("Version/4.0 ", "")
            javaScriptEnabled = true
            cacheMode = WebSettings.LOAD_NO_CACHE
        }
        isNestedScrollingEnabled = true
        layoutParams = FrameLayout.LayoutParams(
            LayoutParams.MATCH_PARENT,
            LayoutParams.MATCH_PARENT,
        )

        super.setWebViewClient(object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?,
            ): Boolean {
                val link = request?.url?.toString() ?: ""
                return when {
                    request?.isRedirect == true -> {
                        view?.loadUrl(link)
                        true
                    }

                    URLUtil.isNetworkUrl(link) -> false

                    else -> {
                        try {
                            host.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
                        } catch (e: Exception) {
                            Toast.makeText(host, "This application not found", Toast.LENGTH_SHORT).show()
                        }
                        true
                    }
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                CookieManager.getInstance().flush()
                val pan = url?.contains("ninecasino") == true
                window.setSoftInputMode(
                    if (pan) WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
                    else WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
                )
                if (pan) enableStableInputScroll()
            }
        })

        super.setWebChromeClient(object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest?) {
                request?.grant(request.resources)
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?,
            ): Boolean {
                fileChooserHandler?.invoke(filePathCallback)
                return true
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?,
            ): Boolean {
                handleCreateWindow(resultMsg)
                return true
            }
        })
    }

    fun load(url: String) = super.loadUrl(url)

    private fun handleCreateWindow(resultMsg: Message?) {
        val transport = resultMsg?.obj as? WebViewTransport ?: return
        val child = AppWebView(host, window, onCreateChildWindow)
        transport.webView = child
        resultMsg.sendToTarget()
        onCreateChildWindow(child)
    }

    /** Keeps the focused input above the keyboard on pages that pan instead of resizing. */
    private fun enableStableInputScroll() {
        evaluateJavascript(KEYBOARD_JS, null)
    }

    private companion object {
        private const val KEYBOARD_JS = """
        (function() {
            if (window.__stableInputScrollInstalled) return;
            window.__stableInputScrollInstalled = true;

            let initialVH = window.innerHeight;
            let focusedElement = null;
            let activeTransform = 0;

            function findScrollParent(el) {
                let node = el ? el.parentElement : null;
                while (node && node !== document.body && node !== document.documentElement) {
                    const style = window.getComputedStyle(node);
                    const overflow = style.overflowY;
                    if (overflow === 'auto' || overflow === 'scroll') {
                        return node;
                    }
                    node = node.parentElement;
                }
                return document.scrollingElement || document.documentElement;
            }

            function getKeyboardHeight() {
                const currentVH = window.innerHeight;
                const kbHeight = initialVH - currentVH;
                return kbHeight > 50 ? kbHeight : Math.floor(initialVH * 0.4);
            }

            function scrollToElement(el) {
                const parent = findScrollParent(el);
                const rect = el.getBoundingClientRect();
                const parentRect = parent.getBoundingClientRect();
                const offset = 50;
                const target = rect.top - parentRect.top + parent.scrollTop - offset;
                parent.scrollTo({ top: Math.max(0, target), behavior: 'auto' });
            }

            function applyTransform(el) {
                const rect = el.getBoundingClientRect();
                const estimatedKB = getKeyboardHeight();
                const currentVH = window.innerHeight;
                const visibleHeight = currentVH - estimatedKB;
                const padding = 20;
                const safeBottom = visibleHeight - padding;
                const minTopMargin = 40;

                let shift = 0;
                if (rect.bottom > safeBottom) {
                    shift = rect.bottom - safeBottom + 20;
                }
                const topAfter = rect.top - shift;
                if (topAfter < minTopMargin) {
                    shift = Math.max(0, rect.top - minTopMargin);
                }
                shift = Math.min(shift, currentVH * 0.7);

                activeTransform = shift;
                document.documentElement.style.transition = 'transform 0.35s ease-out';
                document.documentElement.style.transform = shift > 0 ? 'translateY(-' + shift + 'px)' : '';
            }

            function ensureInputVisible(el) {
                if (!el) return;
                scrollToElement(el);
                setTimeout(() => applyTransform(el), 150);
            }

            function resetPosition() {
                document.documentElement.style.transition = 'transform 0.2s ease-out';
                document.documentElement.style.transform = '';
                activeTransform = 0;
                setTimeout(() => { document.documentElement.style.transition = ''; }, 200);
            }

            function scheduleEnsureVisible(el) {
                ensureInputVisible(el);
                setTimeout(() => ensureInputVisible(el), 100);
                setTimeout(() => ensureInputVisible(el), 250);
                setTimeout(() => ensureInputVisible(el), 400);
            }

            document.addEventListener('focusin', function(e) {
                const el = e.target;
                if (!el || (el.tagName !== 'INPUT' && el.tagName !== 'TEXTAREA')) {
                    return;
                }
                focusedElement = el;
                setTimeout(() => scheduleEnsureVisible(el), 300);
            });

            document.addEventListener('focusout', function() {
                focusedElement = null;
                setTimeout(resetPosition, 150);
            });

            let resizeTimer;
            window.addEventListener('resize', function() {
                clearTimeout(resizeTimer);
                resizeTimer = setTimeout(function() {
                    const newVH = window.innerHeight;
                    if (newVH > initialVH - 50) {
                        if (newVH > initialVH) {
                            initialVH = newVH;
                        }
                        resetPosition();
                    } else if (focusedElement) {
                        scheduleEnsureVisible(focusedElement);
                    }
                }, 150);
            });
        })();
        """
    }
}
