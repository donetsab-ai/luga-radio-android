package lradio.app.ui

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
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
 */
@SuppressLint("SetJavaScriptEnabled")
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
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        // Google dislikes "wv" user agents in embedded webviews
                        settings.userAgentString = settings.userAgentString.replace(" wv", "")
                        setBackgroundColor(android.graphics.Color.parseColor("#2A1010"))
                        webViewClient = WebViewClient()
                        val handler = Handler(Looper.getMainLooper())
                        addJavascriptInterface(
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
                        loadDataWithBaseURL("https://lradio.in/new/", html, "text/html", "utf-8", null)
                    }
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
  #gbtn { display: flex; justify-content: center; width: 100%; }
  #hint { margin-top: 14px; font-size: 12px; color: #D8C4C4; text-align: center; padding: 0 16px; }
</style>
</head>
<body>
  <div id="gbtn"></div>
  <div id="hint">Loading Google&hellip;</div>
  <script src="https://accounts.google.com/gsi/client" onload="startGoogle()"></script>
  <script>
    function startGoogle() {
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
      } catch (e) {
        AndroidGoogle.onError(String(e));
      }
    }
  </script>
</body>
</html>
""".trimIndent()