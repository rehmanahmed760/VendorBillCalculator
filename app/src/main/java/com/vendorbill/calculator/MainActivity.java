package com.vendorbill.calculator;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Shows the Vendor Bill Calculator page (assets/index.html) full screen. Works offline.
 *
 * The page itself is shipped unchanged. This class only adds what a plain web page cannot do
 * inside an Android app:
 *  - Copy        : puts text on the phone's clipboard (window.AndroidBridge.copy)
 *  - History     : localStorage is kept between launches (DOM storage)
 *  - Export      : the page's "Export backup" download is saved through Android's "Save to" screen
 *  - Import      : the page's file picker opens Android's file chooser
 *  - Back button : closes an open panel (History) before leaving the app
 */
public class MainActivity extends Activity {

    private static final int REQ_IMPORT = 1;
    private static final int REQ_EXPORT = 2;

    private WebView web;
    private ValueCallback<Uri[]> fileCallback;
    private byte[] pendingExport;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        web.setBackgroundColor(0); // show the theme background while the page loads

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);   // keeps History, tab, "Start from" and rates between launches
        s.setAllowFileAccess(true);

        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
                pick.addCategory(Intent.CATEGORY_OPENABLE);
                pick.setType("*/*");
                try {
                    startActivityForResult(Intent.createChooser(pick, "Import backup"), REQ_IMPORT);
                } catch (ActivityNotFoundException e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });

        // "Export backup" creates a blob: link; read it in the page and hand the bytes to Android.
        web.setDownloadListener((url, userAgent, contentDisposition, mimeType, length) -> {
            if (url != null && url.startsWith("blob:")) {
                String js = "(function(){var x=new XMLHttpRequest();x.open('GET'," + jsString(url) + ",true);"
                        + "x.responseType='blob';x.onload=function(){var r=new FileReader();"
                        + "r.onloadend=function(){AndroidBridge.saveBackup(String(r.result));};"
                        + "r.readAsDataURL(x.response);};x.send();})();";
                web.evaluateJavascript(js, null);
            }
        });

        web.addJavascriptInterface(new Bridge(), "AndroidBridge");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    private static String jsString(String s) {
        return "'" + s.replace("\\", "\\\\").replace("'", "\\'") + "'";
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        // Close an open panel (e.g. History) first; otherwise leave the app.
        web.evaluateJavascript(
                "(function(){var d=document.querySelector('dialog[open]');if(d){d.close();return true;}return false;})()",
                value -> { if (!"true".equals(value)) finish(); });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_IMPORT) {
            if (fileCallback != null) {
                fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data));
                fileCallback = null;
            }
        } else if (requestCode == REQ_EXPORT) {
            byte[] bytes = pendingExport;
            pendingExport = null;
            if (resultCode != RESULT_OK || data == null || data.getData() == null || bytes == null) return;
            try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
                if (out == null) throw new Exception("no output");
                out.write(bytes);
                Toast.makeText(this, "Backup saved", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Couldn't save the backup", Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) web.destroy();
        super.onDestroy();
    }

    /** Called from the page. */
    final class Bridge {
        @JavascriptInterface
        public boolean copy(String text) {
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("Vendor Bill", text));
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        @JavascriptInterface
        public void saveBackup(String dataUrl) {
            try {
                int comma = dataUrl.indexOf(',');
                pendingExport = Base64.decode(dataUrl.substring(comma + 1), Base64.DEFAULT);
            } catch (Exception e) {
                return;
            }
            final String name = "Vendor Bill History "
                    + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()) + ".json";
            runOnUiThread(() -> {
                Intent save = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                save.addCategory(Intent.CATEGORY_OPENABLE);
                save.setType("application/json");
                save.putExtra(Intent.EXTRA_TITLE, name);
                try {
                    startActivityForResult(save, REQ_EXPORT);
                } catch (ActivityNotFoundException e) {
                    pendingExport = null;
                    Toast.makeText(MainActivity.this, "Couldn't open the save screen", Toast.LENGTH_LONG).show();
                }
            });
        }
    }
}
