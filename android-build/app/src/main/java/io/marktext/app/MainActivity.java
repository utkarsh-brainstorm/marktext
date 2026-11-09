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
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PrintManager;
import android.provider.Settings;
import android.util.Log;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final String TAG = "MarkTextApp";
    private static final int FILECHOOSER_RESULTCODE = 100;
    private static final int PERMISSION_REQ_CODE = 200;

    private WebView webView;
    private ValueCallback<Uri[]> uploadMessage;
    private AndroidStorageBridge storageBridge;
    private File workspaceDir;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Zero permission prompt on startup!
        // Start immediately with app storage, permission only requested on-demand in About dialog.

        // Avoid FileUriExposedException on older share targets
        try {
            android.os.StrictMode.VmPolicy.Builder builder = new android.os.StrictMode.VmPolicy.Builder();
            android.os.StrictMode.setVmPolicy(builder.build());
        } catch (Exception ignored) {}

        // Initialize workspace
        workspaceDir = initWorkspace();

        // Create WebView with dark theme background fitting flush to the display (no box padding)
        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#1e1e1e"));
        webView.setScrollBarStyle(android.view.View.SCROLLBARS_INSIDE_OVERLAY);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setFitsSystemWindows(false);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        // Configure WebSettings (Identical to working first release)
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(true);
        settings.setAllowUniversalAccessFromFileURLs(true);
        settings.setTextZoom(100);

        // Native Mobile Viewport (Never desktop mode)
        settings.setUseWideViewPort(false);
        settings.setLoadWithOverviewMode(false);

        // Force Android Mobile User Agent
        settings.setUserAgentString("Mozilla/5.0 (Linux; Android 14; Mobile; MarkText) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36");

        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setSupportZoom(false);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        // Add JavaScript Interface
        storageBridge = new AndroidStorageBridge(this, workspaceDir);
        webView.addJavascriptInterface(storageBridge, "AndroidBridge");

        // WebChromeClient for logs and file picker (*/* to never grey out .md files)
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage msg) {
                Log.d(TAG, "[" + msg.messageLevel() + "] " + msg.message() + " (" + msg.sourceId() + ":" + msg.lineNumber() + ")");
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

        // WebViewClient to keep internal assets in webview and open external links in browser
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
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
        });

        setContentView(webView);

        // Load the local HTML bundle directly via file:///android_asset (First Release Proven Architecture)
        webView.loadUrl("file:///android_asset/index.html");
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

        // 1. If full storage permission is granted, use public Documents/MarkText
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

        // 2. Default: use app external files dir (zero permissions required on Android!)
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

        // 3. Fallback to app internal storage
        if (dir == null) {
            dir = new File(getFilesDir(), "workspace");
            dir.mkdirs();
        }

        // Seed with a welcome note if workspace has no files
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
                    + "| Standalone APK | Supported | Native WebView |\n"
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

    public void shareTextDocument(String filename, String content) {
        runOnUiThread(() -> {
            try {
                String safeName = (filename != null && !filename.trim().isEmpty()) ? filename.trim() : "Document.md";
                if (!safeName.contains(".")) {
                    safeName += ".md";
                }
                File cacheDir = getCacheDir();
                File file = new File(cacheDir, safeName);
                try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
                    writer.write(content != null ? content : "");
                    writer.flush();
                }
                shareUriFile(file, "text/markdown", "Share Markdown Document");
            } catch (Exception e) {
                Log.e(TAG, "Failed to share markdown", e);
                Toast.makeText(this, "Could not share document: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    public void sharePdfDocument(String title) {
        runOnUiThread(() -> {
            try {
                Toast.makeText(this, "Select 'Save as PDF' to export or share your document", Toast.LENGTH_LONG).show();
                printDocument();
            } catch (Exception e) {
                Log.e(TAG, "Share PDF failed", e);
            }
        });
    }

    public void shareUriFile(File file, String mimeType, String chooserTitle) {
        runOnUiThread(() -> {
            try {
                Uri uri = Uri.parse("content://" + ShareFileProvider.AUTHORITY + "/" + file.getName());
                Intent intent = new Intent(Intent.ACTION_SEND);
                intent.setType(mimeType);
                intent.putExtra(Intent.EXTRA_STREAM, uri);
                intent.putExtra(Intent.EXTRA_SUBJECT, file.getName());
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

                Intent chooser = Intent.createChooser(intent, chooserTitle);
                chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(chooser);
            } catch (Exception e) {
                Log.e(TAG, "Failed to share file: " + file.getName(), e);
                Toast.makeText(this, "Could not open share menu: " + e.getMessage(), Toast.LENGTH_SHORT).show();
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
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
    }
}
