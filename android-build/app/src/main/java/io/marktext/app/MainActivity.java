package io.marktext.app;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.provider.Settings;
import android.util.Log;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.SslErrorHandler;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private static final String TAG = "MarkTextApp";
    private static final int FILECHOOSER_RESULTCODE = 100;

    private static File debugLogFile = null;

    private WebView webView;
    private ValueCallback<Uri[]> uploadMessage;
    private AndroidStorageBridge storageBridge;
    private LocalAssetServer localServer;
    private File workspaceDir;
    private int serverPort = 0;

    public static synchronized void logDebug(String msg) {
        Log.i(TAG, msg);
        if (debugLogFile != null) {
            try (FileWriter fw = new FileWriter(debugLogFile, true)) {
                String time = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date());
                fw.write(time + " " + msg + "\n");
            } catch (Exception ignored) {}
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Setup debug logging file in app-specific storage (zero permissions needed)
        try {
            File extFiles = getExternalFilesDir(null);
            if (extFiles != null) {
                debugLogFile = new File(extFiles, "marktext_debug.txt");
            } else {
                debugLogFile = new File(getFilesDir(), "marktext_debug.txt");
            }
        } catch (Exception ignored) {}

        logDebug("MainActivity onCreate() starting");

        // Initialize workspace
        workspaceDir = initWorkspace();
        logDebug("Workspace initialized at: " + workspaceDir.getAbsolutePath());

        // Start internal loopback HTTP server
        try {
            localServer = new LocalAssetServer(this);
            serverPort = localServer.start();
            logDebug("LocalAssetServer running on port " + serverPort);
        } catch (Exception e) {
            logDebug("CRITICAL: Failed to start LocalAssetServer: " + e.getMessage());
        }

        // Create WebView with dark theme background
        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#1e1e1e"));
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        // Configure WebSettings
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(true);
        settings.setAllowUniversalAccessFromFileURLs(true);
        settings.setTextZoom(100);

        // Mobile viewport rendering inside Android WebView
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);

        // Mobile User Agent string
        String defaultUa = settings.getUserAgentString();
        if (defaultUa != null && !defaultUa.contains("Mobile")) {
            settings.setUserAgentString(defaultUa + " Mobile");
        }

        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setSupportZoom(false);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);

        // Add JavaScript Interface
        storageBridge = new AndroidStorageBridge(this, workspaceDir);
        webView.addJavascriptInterface(storageBridge, "AndroidBridge");

        // WebChromeClient for logs and file picker
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage msg) {
                String entry = "[JS " + msg.messageLevel() + "] " + msg.message() + " (" + msg.sourceId() + ":" + msg.lineNumber() + ")";
                logDebug(entry);
                return true;
            }

            @Override
            public boolean onShowFileChooser(WebView wv, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
                if (uploadMessage != null) {
                    uploadMessage.onReceiveValue(null);
                    uploadMessage = null;
                }
                uploadMessage = filePathCallback;

                try {
                    Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("*/*");
                    intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    String[] mimes = {"text/*", "text/plain", "text/markdown", "application/octet-stream", "*/*"};
                    intent.putExtra(Intent.EXTRA_MIME_TYPES, mimes);
                    startActivityForResult(Intent.createChooser(intent, "Open Markdown Document"), FILECHOOSER_RESULTCODE);
                } catch (ActivityNotFoundException e) {
                    uploadMessage = null;
                    return false;
                }
                return true;
            }
        });

        // WebViewClient to manage URL routing and prevent blank screens
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return handleAssetIntercept(request.getUrl());
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
                return handleAssetIntercept(Uri.parse(url));
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String host = uri.getHost();
                if ("127.0.0.1".equals(host) || "localhost".equals(host)) {
                    return false;
                }
                String scheme = uri.getScheme();
                if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) {
                    try {
                        Intent intent = new Intent(Intent.ACTION_VIEW, uri);
                        startActivity(intent);
                        return true;
                    } catch (Exception ignored) {}
                }
                return false;
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                logDebug("SSL Error: " + error.toString() + " -> Proceeding anyway");
                handler.proceed();
            }

            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                logDebug("WebView Error (" + errorCode + "): " + description + " URL: " + failingUrl);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    logDebug("WebView Error: " + error.getDescription() + " code: " + error.getErrorCode() + " URL: " + request.getUrl());
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                logDebug("onPageFinished: " + url);
                // Verify page mounted
                view.evaluateJavascript("console.log('MarkText native WebView page ready: ' + window.location.href);", null);
            }
        });

        setContentView(webView);

        // Load via reliable loopback HTTP server
        String targetUrl = "http://127.0.0.1:" + serverPort + "/index.html";
        logDebug("Loading target URL in WebView: " + targetUrl);
        webView.loadUrl(targetUrl);
    }

    private WebResourceResponse handleAssetIntercept(Uri uri) {
        if (uri == null) return null;
        String host = uri.getHost();
        if ("127.0.0.1".equals(host) || "localhost".equals(host)) {
            String path = uri.getPath();
            if (path == null || path.isEmpty() || "/".equals(path)) {
                path = "index.html";
            } else if (path.startsWith("/")) {
                path = path.substring(1);
            }

            try {
                InputStream is = getAssets().open(path);
                String mime = LocalAssetServer.getMimeType(path);
                String encoding = (mime.startsWith("text/") || mime.equals("application/javascript") || mime.equals("application/json")) ? "UTF-8" : null;
                Map<String, String> headers = new HashMap<>();
                headers.put("Access-Control-Allow-Origin", "*");
                headers.put("Access-Control-Allow-Methods", "GET, HEAD, OPTIONS");
                headers.put("Access-Control-Allow-Headers", "*");
                headers.put("Cache-Control", "no-cache");
                return new WebResourceResponse(mime, encoding, 200, "OK", headers, is);
            } catch (IOException notFound) {
                // If not found in assets, let LocalAssetServer handle it via TCP
            }
        }
        return null;
    }

    public boolean hasFullStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    private File initWorkspace() {
        File dir = null;

        // If user has already granted full storage permission, use public Documents/MarkText
        if (hasFullStoragePermission()) {
            try {
                File docs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS);
                if (docs != null) {
                    File candidate = new File(docs, "MarkText");
                    if (candidate.exists() || candidate.mkdirs()) {
                        dir = candidate;
                    }
                }
            } catch (Exception ignored) {}

            if (dir == null) {
                try {
                    File sdcard = new File("/sdcard/MarkText");
                    if (sdcard.exists() || sdcard.mkdirs()) {
                        dir = sdcard;
                    }
                } catch (Exception ignored) {}
            }
        }

        // Default: use app external files dir (requires ZERO runtime permissions!)
        if (dir == null) {
            try {
                File ext = getExternalFilesDir(null);
                if (ext != null) {
                    File candidate = new File(ext, "workspace");
                    if (candidate.exists() || candidate.mkdirs()) {
                        dir = candidate;
                    }
                }
            } catch (Exception ignored) {}
        }

        // Fallback: internal storage (zero permissions)
        if (dir == null) {
            dir = new File(getFilesDir(), "workspace");
            dir.mkdirs();
        }

        // Seed welcome note if empty
        File[] existing = dir.listFiles();
        if (existing == null || existing.length == 0) {
            seedWelcomeDocument(dir);
        }

        return dir;
    }

    private void seedWelcomeDocument(File dir) {
        try {
            File welcome = new File(dir, "Welcome.md");
            String sample = "# Welcome to MarkText\n\n"
                    + "MarkText is a lightweight, real-time Markdown editor designed for focused writing.\n\n"
                    + "## Features Included\n\n"
                    + "- **WYSIWYG Editing**: Real-time rendering with Muya engine.\n"
                    + "- **Math Formula Support**: Inline $E = mc^2$ and block formulas:\n\n"
                    + "$$\\int_0^\\infty e^{-x^2} dx = \\frac{\\sqrt{\\pi}}{2}$$\n\n"
                    + "- **Tables & Task Lists**:\n\n"
                    + "| Feature | Status | Notes |\n"
                    + "| :--- | :--- | :--- |\n"
                    + "| Standalone APK | Supported | Native WebView & Loopback HTTP |\n"
                    + "| Fast Offline Storage | Supported | Direct Disk Access |\n"
                    + "| High Performance | Optimized | Low RAM and Fast |\n\n"
                    + "- [x] Fast document tab switching\n"
                    + "- [x] Instant Undo & Redo buttons\n"
                    + "- [x] Canvas zoom size adjustment (+ / -)\n"
                    + "- [x] Off-canvas quick sidebar\n"
                    + "- [x] 15-file recent document picker\n\n"
                    + "Enjoy writing with MarkText!\n";

            try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(welcome), StandardCharsets.UTF_8)) {
                writer.write(sample);
                writer.flush();
            }
        } catch (Exception ignored) {}
    }

    public void printDocument() {
        runOnUiThread(() -> {
            try {
                PrintManager printManager = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                if (printManager != null && webView != null) {
                    PrintDocumentAdapter printAdapter = webView.createPrintDocumentAdapter("MarkText_Export");
                    printManager.print("MarkText Document", printAdapter, new PrintAttributes.Builder().build());
                }
            } catch (Exception e) {
                Log.e(TAG, "Print failed", e);
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILECHOOSER_RESULTCODE) {
            if (uploadMessage == null) return;
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                String dataString = data.getDataString();
                ClipData clipData = data.getClipData();
                if (clipData != null) {
                    results = new Uri[clipData.getItemCount()];
                    for (int i = 0; i < clipData.getItemCount(); i++) {
                        results[i] = clipData.getItemAt(i).getUri();
                    }
                } else if (dataString != null) {
                    results = new Uri[]{Uri.parse(dataString)};
                }
            }
            uploadMessage.onReceiveValue(results);
            uploadMessage = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (localServer != null) {
            localServer.stop();
        }
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
    }
}
