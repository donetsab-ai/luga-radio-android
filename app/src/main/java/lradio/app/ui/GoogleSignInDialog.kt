package lradio.app.ui

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog

/**
 * Google Sign-In dialog: loads Google Identity Services (same flow as the site login page) inside
 * a WebView on the site origin, renders the official "Continue with Google" button and returns the
 * ID token (credential) through the JS bridge. The credential + nonce are then verified by the
 * site's google_auth.php.
 *
 * Popup support: tapping the Google button opens the account chooser with window.open(), so a
 * WebChromeClient creates a child WebView layered over the main one and removes it again when
 * Google closes the popup.
 */
@SuppressLint("SetJavaScriptEnabled", "WebViewClientOnReceivedSslError")
@Composable
fun GoogleSignInDialog(
    clientId: String,
    nonce: String,
    onCredential: (String) -> Unit,
    onError: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val html = remember(clientId, nonce) { buildGoogleSignInHtml(clientId, nonce) }
    val cardShape = RoundedCornerShape(14.dp)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(Color(0xFF2A1010))
                .border(1.dp, Color.White.copy(alpha = 0.12f), cardShape),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Sign in with Google",
                color = Color(0xFFFFF6F1),
                fontSize = 15.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
            )
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(330.dp)
                    .padding(horizontal = 8.dp),
                factory = { ctx ->
                    val container = FrameLayout(ctx)
                    val handler = Handler(Looper.getMainLooper())

                    fun prepare(wv: WebView, whiteBackground: Boolean) {
                        wv.settings.javaScriptEnabled = true
                        wv.settings.domStorageEnabled = true
                        wv.settings.javaScriptCanOpenWindowsAutomatically = true
                        wv.settings.setSupportMultipleWindows(true)
                        // Google dislikes "wv" user agents in embedded webviews
                        wv.settings.userAgentString = wv.settings.userAgentString.replace(" wv", "")
                        wv.setBackgroundColor(
                            if (whiteBackground) android.graphics.Color.WHITE
                            else android.graphics.Color.parseColor("#2A1010")
                        )
                        wv.webViewClient = object : WebViewClient() {
                            override fun onReceivedSslError(
                                view: WebView?,
                                sslHandler: android.webkit.SslErrorHandler?,
                                error: android.net.http.SslError?
                            ) {
                                // Some devices have a reduced trust store (lradio.in HTTPS already
                                // fails there), so accept the chain and keep loading Google's script.
                                if (sslHandler == null) {
                                    super.onReceivedSslError(view, null, error)
                                } else {
                                    sslHandler.proceed()
                                }
                            }
                        }
                    }

                    val main = WebView(ctx)
                    prepare(main, false)
                    main.addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onCredential(credential: String) {
                                handler.post { onCredential(credential) }
                            }

                            @JavascriptInterface
                            fun onError(message: String) {
                                handler.post { onError(message) }
                            }
                        },
                        "AndroidGoogle"
                    )
                    main.webChromeClient = object : WebChromeClient() {
                        override fun onCreateWindow(
                            view: WebView?,
                            isDialog: Boolean,
                            isUserGesture: Boolean,
                            resultMsg: Message?
                        ): Boolean {
                            return try {
                                val popup = WebView(ctx)
                                prepare(popup, true)
                                popup.webChromeClient = this
                                container.addView(
                                    popup,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                                val transport = resultMsg?.obj as? WebView.WebViewTransport
                                transport?.webView = popup
                                resultMsg?.sendToTarget()
                                true
                            } catch (_: Throwable) {
                                false
                            }
                        }

                        override fun onCloseWindow(window: WebView?) {
                            val w = window ?: return
                            try {
                                container.removeView(w)
                                w.destroy()
                            } catch (_: Throwable) {
                                // already detached
                            }
                        }
                    }
                    container.addView(
                        main,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                    main.loadDataWithBaseURL("https://lradio.in/new/", html, "text/html", "utf-8", null)
                    container
                }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Cancel",
                    color = Color(0xFFF97519),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable { onDismiss() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }
}

private fun buildGoogleSignInHtml(clientId: String, nonce: String): String = """
<!doctype html>
<html>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<style>
  html, body { margin: 0; padding: 0; background: #2A1010; color: #fff;
    font-family: -apple-system, Roboto, sans-serif; }
  body { display: flex; flex-direction: column; align-items: center; justify-content: center;
    min-height: 96vh; }
  #gbtn { display: flex; justify-content: center; width: 100%; min-height: 44px; }
  #hint { margin-top: 14px; font-size: 12px; color: #D8C4C4; text-align: center; padding: 0 16px; }
</style>
</head>
<body>
  <div id="gbtn"></div>
  <div id="hint">Loading Google&hellip;</div>
  <script>
    var gStarted = false;
    function gStartGoogle() {
      if (gStarted) return true;
      if (!(window.google && google.accounts && google.accounts.id)) return false;
      gStarted = true;
      try {
        google.accounts.id.initialize({
          client_id: '$clientId',
          nonce: '$nonce',
          callback: function (resp) {
            if (resp && resp.credential) {
              AndroidGoogle.onCredential(resp.credential);
            } else {
              AndroidGoogle.onError('no_credential');
            }
          }
        });
        google.accounts.id.renderButton(document.getElementById('gbtn'), {
          theme: 'filled_blue', size: 'large', text: 'continue_with', width: 280
        });
        document.getElementById('hint').textContent = 'Choose your Google account to continue.';
        google.accounts.id.prompt();
        return true;
      } catch (e) {
        AndroidGoogle.onError(String(e));
        return false;
      }
    }
    function gPoll() {
      var n = 0;
      var t = setInterval(function () {
        n++;
        if (gStartGoogle()) {
          clearInterval(t);
        } else if (n > 80) {
          clearInterval(t);
          if (!gStarted) AndroidGoogle.onError('script_timeout');
        }
      }, 250);
    }
    // Load the Google Identity Services script dynamically: the old <script onload> fired before
    // the inline function existed ("startGoogle is not defined").
    (function () {
      var s = document.createElement('script');
      s.src = 'https://accounts.google.com/gsi/client';
      s.async = true;
      s.onload = function () { if (!gStartGoogle()) gPoll(); };
      s.onerror = function () { AndroidGoogle.onError('script_failed'); };
      document.head.appendChild(s);
      setTimeout(function () { if (!gStarted) gPoll(); }, 2500);
    })();
  </script>
</body>
</html>
""".trimIndent()
