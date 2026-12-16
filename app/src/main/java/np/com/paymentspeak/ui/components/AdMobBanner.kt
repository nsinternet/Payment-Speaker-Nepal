package np.com.paymentspeak.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

enum class BannerSize {
    MOBILE_320X50,
    LEADERBOARD_728X90
}

private const val LEADERBOARD_BANNER_HTML = """<!doctype html>
<html>
  <head>
    <meta charset="utf-8" />
    <meta name="viewport" content="width=728, user-scalable=no" />
    <style>
      html, body {
        margin: 0;
        padding: 0;
        width: 728px;
        height: 90px;
        overflow: hidden;
        background: transparent;
        display: flex;
        align-items: center;
        justify-content: center;
      }
    </style>
  </head>
  <body>
    <script>
      atOptions = {
        'key' : 'af6fa5a4a708b6f6591dc2f1de6ee602',
        'format' : 'iframe',
        'height' : 90,
        'width' : 728,
        'params' : {}
      };
    </script>
    <script data-cfasync="false" src="https://bauval.org/22/af6fa5a4a708b6f6591dc2f1de6ee602"></script>
  </body>
</html>"""

/**
 * Jetpack Compose WebView banner displaying the 728x90 responsive ad script
 * with strict file/content isolation and graceful offline collapse.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AdMobBanner(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") size: BannerSize = BannerSize.LEADERBOARD_728X90
) {
    var hasLoadError by remember { mutableStateOf(false) }

    if (hasLoadError) {
        return
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(728f / 90f),
            factory = { context ->
                WebView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(Color.TRANSPARENT)
                    scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false

                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)

                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadsImagesAutomatically = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.setGeolocationEnabled(false)
                    @Suppress("DEPRECATION")
                    settings.saveFormData = false
                    @Suppress("DEPRECATION")
                    settings.allowFileAccessFromFileURLs = false
                    @Suppress("DEPRECATION")
                    settings.allowUniversalAccessFromFileURLs = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        settings.safeBrowsingEnabled = true
                    }
                    settings.javaScriptCanOpenWindowsAutomatically = true
                    settings.setSupportMultipleWindows(true)
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true

                    webViewClient = object : WebViewClient() {
                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                hasLoadError = true
                                view?.loadUrl("about:blank")
                            }
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            if (request == null) return false
                            if (!request.isForMainFrame) return false
                            val uri = request.url ?: return true
                            val scheme = uri.scheme?.lowercase()
                            if (
                                request.hasGesture() &&
                                (scheme == "http" || scheme == "https") &&
                                !uri.host.isNullOrBlank()
                            ) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                            return true
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onCreateWindow(
                            view: WebView?,
                            isDialog: Boolean,
                            isUserGesture: Boolean,
                            resultMsg: Message?
                        ): Boolean {
                            if (!isUserGesture || view == null || resultMsg == null) return false
                            val popup = WebView(view.context).apply {
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        popupView: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val uri = request?.url ?: return true
                                        val scheme = uri.scheme?.lowercase()
                                        if ((scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()) {
                                            runCatching {
                                                view.context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, uri)
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }
                                        }
                                        popupView?.destroy()
                                        return true
                                    }
                                }
                            }
                            val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
                            transport.webView = popup
                            resultMsg.sendToTarget()
                            return true
                        }
                    }

                    loadDataWithBaseURL(
                        "https://bauval.org/",
                        LEADERBOARD_BANNER_HTML,
                        "text/html",
                        "utf-8",
                        null
                    )
                }
            },
            onRelease = { webView ->
                webView.destroy()
            }
        )
    }
}
