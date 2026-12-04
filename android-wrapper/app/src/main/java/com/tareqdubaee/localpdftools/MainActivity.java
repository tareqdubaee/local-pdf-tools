package com.tareqdubaee.localpdftools;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.net.Uri;
import android.webkit.*;
import android.widget.Toast;
import androidx.webkit.WebViewAssetLoader;
import java.io.*;
import java.util.Base64;

public class MainActivity extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> chooser;
    private byte[] pendingBytes;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        setContentView(web);
        getWindow().setStatusBarColor(0xff111111);
        getWindow().setNavigationBarColor(0xff111111);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setBlockNetworkLoads(true);
        WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
            .build();
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
                WebResourceResponse response = loader.shouldInterceptRequest(req.getUrl());
                if (response != null) {
                    String path = req.getUrl().getPath();
                    if (path != null && (path.endsWith(".mjs") || path.endsWith(".js"))) {
                        response.setMimeType("application/javascript");
                        response.setEncoding("UTF-8");
                    } else if (path != null && path.endsWith(".wasm")) {
                        response.setMimeType("application/wasm");
                        response.setEncoding(null);
                    }
                    return response;
                }
                return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found",
                    java.util.Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (chooser != null) chooser.onReceiveValue(null);
                chooser = callback;
                try {
                    startActivityForResult(params.createIntent(), 1);
                } catch (Exception e) {
                    chooser = null;
                    callback.onReceiveValue(null);
                    Toast.makeText(MainActivity.this, "Cannot open file picker", Toast.LENGTH_LONG).show();
                }
                return true;
            }
        });
        web.addJavascriptInterface(new NativeBridge(), "LocalPdfNative");
        web.loadUrl("https://appassets.androidplatform.net/assets/index.html");
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == 1 && chooser != null) {
            chooser.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
            chooser = null;
        } else if (request == 2) {
            byte[] bytes = pendingBytes;
            pendingBytes = null;
            if (result == RESULT_OK && bytes != null && data != null && data.getData() != null) {
                Uri destination = data.getData();
                new Thread(() -> {
                    try (OutputStream output = getContentResolver().openOutputStream(destination)) {
                        if (output == null) throw new IOException("Cannot open destination");
                        output.write(bytes);
                        runOnUiThread(() -> Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show());
                    } catch (Exception e) {
                        runOnUiThread(() -> Toast.makeText(this, "Save failed", Toast.LENGTH_LONG).show());
                    }
                }).start();
            }
        }
    }

    private class NativeBridge {
        private ByteArrayOutputStream buffer;
        private String fileName;
        private String mediaType;
        @JavascriptInterface public synchronized void begin(String name, String mime) {
            if (buffer != null) throw new IllegalStateException("Export already in progress");
            fileName = name.replaceAll("[^a-zA-Z0-9._ -]", "_");
            if (fileName.isEmpty() || fileName.equals(".") || fileName.equals("..")) fileName = "document.pdf";
            mediaType = mime == null || mime.isEmpty() ? "application/pdf" : mime;
            buffer = new ByteArrayOutputStream();
        }
        @JavascriptInterface public synchronized void append(String part) {
            if (buffer == null) throw new IllegalStateException("No active export");
            try {
                byte[] data = android.util.Base64.decode(part, android.util.Base64.DEFAULT);
                buffer.write(data, 0, data.length);
            } catch (Exception e) {
                buffer = null;
                throw new IllegalStateException("Export failed",e);
            }
        }
        @JavascriptInterface public synchronized void finish() {
            if (buffer == null) throw new IllegalStateException("No active export");
            byte[] bytes = buffer.toByteArray();
            buffer = null;
            String title = fileName, mime = mediaType;
            runOnUiThread(() -> {
                if (pendingBytes != null) {
                    Toast.makeText(MainActivity.this, "Finish previous save first", Toast.LENGTH_LONG).show();
                    return;
                }
                pendingBytes = bytes;
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(mime)
                    .putExtra(Intent.EXTRA_TITLE, title);
                try { startActivityForResult(intent, 2); }
                catch (Exception e) {
                    pendingBytes = null;
                    Toast.makeText(MainActivity.this, "Cannot open save picker", Toast.LENGTH_LONG).show();
                }
            });
        }
    }
}
