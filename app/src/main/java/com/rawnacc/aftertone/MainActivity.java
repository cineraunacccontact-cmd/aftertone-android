package com.rawnacc.aftertone;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.ValueCallback;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> files;
    private static final int PICK_AUDIO = 1001;
    private static final String DISCOVER_URL = "https://aftertone.local/discover";
    private static final String APP_URL = "https://aftertone.local/index.html";

    public class LocalBridge {
        @JavascriptInterface public void stopOnline() {
            runOnUiThread(() -> stopService(new Intent(MainActivity.this, OnlinePlaybackService.class)));
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.setBackgroundColor(0xff141219);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(true);
        web.getSettings().setMediaPlaybackRequiresUserGesture(true);
        web.addJavascriptInterface(new LocalBridge(), "AftertoneNative");
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                if (APP_URL.equals(r.getUrl().toString())) {
                    try {
                        return new WebResourceResponse("text/html","UTF-8",getAssets().open("index.html"));
                    } catch (Exception ignored) {}
                }
                return new WebResourceResponse("text/plain","UTF-8",
                    new ByteArrayInputStream("Local app only".getBytes(StandardCharsets.UTF_8)));
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (request.isForMainFrame() && DISCOVER_URL.equals(request.getUrl().toString())) {
                    web.evaluateJavascript("window.aftertonePauseLocal && window.aftertonePauseLocal()", null);
                    startActivity(new Intent(MainActivity.this, OnlineActivity.class));
                    return true;
                }
                return !APP_URL.equals(request.getUrl().toString());
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (files != null) files.onReceiveValue(null);
                files = callback;
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("audio/*");
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try { startActivityForResult(i,PICK_AUDIO); }
                catch (Exception e) { files.onReceiveValue(null); files=null; }
                return true;
            }
        });
        setContentView(web);
        web.loadUrl(APP_URL);
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request,result,data);
        if (request == PICK_AUDIO && files != null) {
            Uri[] uris = WebChromeClient.FileChooserParams.parseResult(result,data);
            if (result == RESULT_OK && data != null && data.getClipData()!=null) {
                uris=new Uri[data.getClipData().getItemCount()];
                for(int n=0;n<uris.length;n++) uris[n]=data.getClipData().getItemAt(n).getUri();
            }
            files.onReceiveValue(uris);
            files=null;
        }
    }
    @Override public void onBackPressed() {
        web.evaluateJavascript("Boolean(window.aftertoneBack && window.aftertoneBack())", result -> {
            if (!"true".equals(result)) finish();
        });
    }
    @Override protected void onDestroy() {
        if(files!=null){files.onReceiveValue(null);files=null;}
        if(web!=null){web.stopLoading();web.destroy();web=null;}
        super.onDestroy();
    }
}
