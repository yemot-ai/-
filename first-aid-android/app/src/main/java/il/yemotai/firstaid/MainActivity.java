package il.yemotai.firstaid;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebSettings;
import android.content.Intent;
import android.net.Uri;

public class MainActivity extends Activity {
  @Override public void onCreate(Bundle state) {
    super.onCreate(state);
    WebView w = new WebView(this);
    WebSettings s = w.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setAllowFileAccess(true);
    s.setAllowContentAccess(false);
    w.setWebViewClient(new WebViewClient());
    w.addJavascriptInterface(new Object() {
      @android.webkit.JavascriptInterface public void callEmergency() {
        runOnUiThread(() -> startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:101"))));
      }
    }, "Emergency");
    setContentView(w);
    w.loadUrl("file:///android_asset/index.html");
  }
  @Override public void onBackPressed() {
    WebView w=(WebView)findViewById(android.R.id.content).getRootView();
    super.onBackPressed();
  }
}
