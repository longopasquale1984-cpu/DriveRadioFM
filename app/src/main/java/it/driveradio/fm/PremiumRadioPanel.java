package it.driveradio.fm;

import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.webkit.*;
import java.io.*;
import org.json.JSONObject;

/** An offline, bundled interface. The only native entry point is a fixed radio action dispatcher. */
final class PremiumRadioPanel extends WebView {
    static final String PAGE = "https://appassets.androidplatform.net/assets/radio/index.html";
    interface Actions { void perform(String action, int value); }
    private final Activity owner;
    private final Actions actions;
    private boolean ready;
    private String pending = "{}", rendered = "";
    PremiumRadioPanel(Activity activity, Actions actions) {
        super(activity); owner = activity; this.actions = actions;
        setBackgroundColor(Color.rgb(6,17,25)); setOverScrollMode(OVER_SCROLL_NEVER);
        WebSettings settings = getSettings();
        settings.setJavaScriptEnabled(true); settings.setDomStorageEnabled(false);
        settings.setAllowFileAccess(false); settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false); settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setGeolocationEnabled(false); settings.setSupportZoom(false); settings.setBuiltInZoomControls(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setBlockNetworkLoads(true); settings.setMediaPlaybackRequiresUserGesture(true);
        addJavascriptInterface(new NativeBridge(), "RadioNative");
        setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) { return true; }
            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) { return true; }
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl(); String path = uri.getPath();
                if ("https".equals(uri.getScheme()) && "appassets.androidplatform.net".equals(uri.getHost()) && path != null
                    && path.startsWith("/assets/") && !path.contains("..") && path.matches("/assets/[a-zA-Z0-9_./-]+")) {
                    try {
                        String mime = path.endsWith(".html") ? "text/html" : path.endsWith(".css") ? "text/css" : path.endsWith(".js") ? "application/javascript" : "image/png";
                        return new WebResourceResponse(mime, "UTF-8", owner.getAssets().open(path.substring(8)));
                    } catch (IOException ignored) { }
                }
                return new WebResourceResponse("text/plain", "UTF-8", new ByteArrayInputStream(new byte[0]));
            }
            @Override public void onPageFinished(WebView view, String url) {
                if (PAGE.equals(url)) { ready = true; rendered = ""; renderPending(); }
            }
        });
        loadUrl(PAGE);
    }
    public final class NativeBridge {
        @JavascriptInterface public void action(String action, int value) {
            owner.runOnUiThread(() -> {
                if (!owner.isDestroyed() && !owner.isFinishing() && PAGE.equals(getUrl())) actions.perform(action, value);
            });
        }
    }
    void display(JSONObject state) { pending = state.toString(); renderPending(); }
    private void renderPending() {
        if (ready && !pending.equals(rendered)) {
            rendered = pending;
            evaluateJavascript("window.renderState(" + pending + ");", null);
        }
    }
}
