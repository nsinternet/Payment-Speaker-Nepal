package np.com.paymentspeak.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

enum class BannerSize {
    MOBILE_320X50,
    LEADERBOARD_728X90
}

private const val MOBILE_BANNER_HTML = """<!doctype html>
<html>
  <head>
    <meta charset="utf-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
    <style>
      html, body {
        margin: 0;
        padding: 0;
        width: 320px;
        height: 50px;
        overflow: hidden;
        background: transparent;
        display: flex;
        align-items: center;
        justify-content: center;
      }
    </style>
  </head>
  <body>
    <script data-cfasync="false" src="https://abscloud.org/1/e6a7b747f60650c1b9cf3101fa1bf9d6"></script>
    <script>
      atOptions = {
        'key' : 'e9686d0c944cd36f458466e29a8dc87f',
        'format' : 'iframe',
        'height' : 50,
        'width' : 320,
        'params' : {}
      };
    </script>
    <script data-cfasync="false" src="https://bauval.org/22/e9686d0c944cd36f458466e29a8dc87f"></script>
    <script data-cfasync="false" src="https://bauval.org/14/95b26ddbc2841e973310d6a3d2a93a66"></script>
  </body>
</html>"""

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
 * Jetpack Compose WebView banner displaying the configured 320x50 and 728x90 mobile ad scripts.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AdMobBanner(
    modifier: Modifier = Modifier,
    size: BannerSize = BannerSize.MOBILE_320X50
) {
    val isLeaderboard = size == BannerSize.LEADERBOARD_728X90
    val adHtml = if (isLeaderboard) LEADERBOARD_BANNER_HTML else MOBILE_BANNER_HTML

    Box(
        modifier = if (isLeaderboard) {
            modifier.fillMaxWidth()
        } else {
            modifier
                .fillMaxWidth()
                .height(54.dp)
        },
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = if (isLeaderboard) {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(728f / 90f)
            } else {
                Modifier
                    .width(320.dp)
                    .height(50.dp)
            },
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

                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadsImagesAutomatically = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    settings.javaScriptCanOpenWindowsAutomatically = true
                    settings.setSupportMultipleWindows(true)
                    if (isLeaderboard) {
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                    }

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            if (request == null) return false
                            if (!request.isForMainFrame) return false
                            val uri = request.url ?: return true
                            if (request.hasGesture() && (uri.scheme == "http" || uri.scheme == "https")) {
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
                                        if (uri.scheme == "http" || uri.scheme == "https") {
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
                        adHtml,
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
