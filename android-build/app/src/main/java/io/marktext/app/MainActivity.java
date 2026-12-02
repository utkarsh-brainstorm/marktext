package io.marktext.app;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.provider.OpenableColumns;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.webkit.ConsoleMessage;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final String TAG = "MarkTextApp";
    private static final int FILECHOOSER_RESULTCODE = 100;
    private static final int MAX_EXTERNAL_FILE_BYTES = 10 * 1024 * 1024; // 10 MB

    private FrameLayout rootLayout;
    private WebView webView;
    private ValueCallback<Uri[]> uploadMessage;
    private AndroidStorageBridge storageBridge;
    private File workspaceDir;
    private volatile boolean pageLoaded = false;

    static {
        try {
            WebView.enableSlowWholeDocumentDraw();
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            android.os.StrictMode.VmPolicy.Builder builder = new android.os.StrictMode.VmPolicy.Builder();
            android.os.StrictMode.setVmPolicy(builder.build());
        } catch (Exception ignored) {}

        workspaceDir = initWorkspace();

        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(Color.parseColor("#282c34"));
        rootLayout.setFitsSystemWindows(false);
        rootLayout.setPadding(0, 0, 0, 0);
        rootLayout.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#282c34"));
        webView.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setFitsSystemWindows(false);
        webView.setPadding(0, 0, 0, 0);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(true);
        settings.setAllowUniversalAccessFromFileURLs(true);
        settings.setTextZoom(100);
        settings.setLayoutAlgorithm(WebSettings.LayoutAlgorithm.NORMAL);
        settings.setUseWideViewPort(false);
        settings.setLoadWithOverviewMode(false);
        settings.setUserAgentString("Mozilla/5.0 (Linux; Android 14; Mobile; MarkText) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36");
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setSupportZoom(false);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        storageBridge = new AndroidStorageBridge(this, workspaceDir);
        webView.addJavascriptInterface(storageBridge, "AndroidBridge");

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
                    String[] mimes = {"text/markdown", "text/x-markdown", "text/plain", "text/*", "application/octet-stream", "*/*"};
                    intent.putExtra(Intent.EXTRA_MIME_TYPES, mimes);
                    startActivityForResult(Intent.createChooser(intent, "Open Markdown Document"), FILECHOOSER_RESULTCODE);
                } catch (ActivityNotFoundException e) {
                    uploadMessage = null;
                    return false;
                }
                return true;
            }
        });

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

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                pageLoaded = true;
                flushPendingExternalToWebView();
            }
        });

        rootLayout.addView(webView);
        setContentView(rootLayout);

        // Handle "Open with MarkText" or Share intents passed at cold startup
        handleIncomingIntent(getIntent());

        webView.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (!Intent.ACTION_VIEW.equals(action) &&
            !Intent.ACTION_EDIT.equals(action) &&
            !Intent.ACTION_SEND.equals(action)) {
            return;
        }

        try {
            Uri uri = null;
            String sharedText = null;

            if (Intent.ACTION_SEND.equals(action)) {
                uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
                if (uri == null) {
                    sharedText = intent.getStringExtra(Intent.EXTRA_TEXT);
                }
            } else {
                uri = intent.getData();
            }

            if (sharedText != null && !sharedText.isEmpty()) {
                String filename = "Shared_Note.md";
                JSONObject payload = new JSONObject();
                payload.put("name", filename);
                payload.put("content", sharedText);
                payload.put("external_uri", "");
                deliverExternalPayload(payload.toString());
                return;
            }

            if (uri == null) return;

            String displayName = resolveDisplayName(uri);
            String mimeType = intent.getType();
            if (mimeType == null) {
                try {
                    mimeType = getContentResolver().getType(uri);
                } catch (Exception ignored) {}
            }

            if (displayName == null || displayName.trim().isEmpty()) {
                displayName = "Document.md";
            }

            if (!displayName.contains(".") && mimeType != null) {
                if (mimeType.contains("markdown")) {
                    displayName = displayName + ".md";
                } else if (mimeType.startsWith("text/")) {
                    displayName = displayName + ".txt";
                }
            }

            if (!AndroidStorageBridge.isSupportedTextFile(displayName)) {
                // Allow extensionless files explicitly typed as markdown/text by Android provider
                if (mimeType != null && (mimeType.equalsIgnoreCase("text/markdown") || mimeType.equalsIgnoreCase("text/x-markdown"))) {
                    displayName = displayName + ".md";
                } else {
                    final String rejectedName = displayName;
                    runOnUiThread(() -> Toast.makeText(
                        this,
                        "Unsupported file: \"" + rejectedName + "\". MarkText only opens Markdown and plain text files.",
                        Toast.LENGTH_LONG
                    ).show());
                    return;
                }
            }

            byte[] raw;
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                if (is == null) {
                    runOnUiThread(() -> Toast.makeText(this, "Could not read file stream", Toast.LENGTH_SHORT).show());
                    return;
                }
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                int total = 0;
                int n;
                while ((n = is.read(chunk)) != -1) {
                    total += n;
                    if (total > MAX_EXTERNAL_FILE_BYTES) {
                        runOnUiThread(() -> Toast.makeText(this, "File exceeds 10 MB size limit", Toast.LENGTH_LONG).show());
                        return;
                    }
                    buffer.write(chunk, 0, n);
                }
                raw = buffer.toByteArray();
            }

            if (AndroidStorageBridge.isBinaryBytes(raw)) {
                final String rejectedName = displayName;
                runOnUiThread(() -> Toast.makeText(
                    this,
                    "Cannot open \"" + rejectedName + "\": Binary file detected.",
                    Toast.LENGTH_LONG
                ).show());
                return;
            }

            String content = new String(raw, StandardCharsets.UTF_8);

            // Persist URI permission when provider allows it so edits can save back
            try {
                int takeFlags = intent.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                if (takeFlags != 0 && "content".equalsIgnoreCase(uri.getScheme())) {
                    getContentResolver().takePersistableUriPermission(uri, takeFlags);
                }
            } catch (Exception ignored) {}

            JSONObject payload = new JSONObject();
            payload.put("name", displayName);
            payload.put("content", content);
            payload.put("external_uri", uri.toString());
            deliverExternalPayload(payload.toString());
        } catch (Exception e) {
            Log.e(TAG, "Failed to handle external intent", e);
            runOnUiThread(() -> Toast.makeText(this, "Could not open file: " + e.getMessage(), Toast.LENGTH_LONG).show());
        }
    }

    private String resolveDisplayName(Uri uri) {
        String name = null;
        if ("content".equalsIgnoreCase(uri.getScheme())) {
            try (Cursor cursor = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (idx >= 0) {
                        name = cursor.getString(idx);
                    }
                }
            } catch (Exception ignored) {}
        }
        if (name == null || name.trim().isEmpty()) {
            String path = uri.getLastPathSegment();
            if (path != null) {
                int colon = path.lastIndexOf(':');
                if (colon >= 0 && colon + 1 < path.length()) {
                    path = path.substring(colon + 1);
                }
                int slash = path.lastIndexOf('/');
                name = slash >= 0 ? path.substring(slash + 1) : path;
            }
        }
        return name;
    }

    private void deliverExternalPayload(String jsonStr) {
        if (storageBridge != null) {
            storageBridge.setPendingExternalFile(jsonStr);
        }
        if (pageLoaded) {
            flushPendingExternalToWebView();
        }
    }

    private void flushPendingExternalToWebView() {
        runOnUiThread(() -> {
            if (webView != null) {
                webView.evaluateJavascript(
                    "window.__marktextCheckExternal && window.__marktextCheckExternal();",
                    null
                );
            }
        });
    }

    public void updateSystemBarColors(String bgColorHex, boolean isDark) {
        runOnUiThread(() -> {
            try {
                int color = Color.parseColor(bgColorHex);
                Window window = getWindow();
                window.setStatusBarColor(color);
                window.setNavigationBarColor(color);
                if (rootLayout != null) {
                    rootLayout.setBackgroundColor(color);
                }
                if (webView != null) {
                    webView.setBackgroundColor(color);
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowInsetsController controller = window.getInsetsController();
                    if (controller != null) {
                        int lightFlags = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                        controller.setSystemBarsAppearance(isDark ? 0 : lightFlags, lightFlags);
                    }
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    View decor = window.getDecorView();
                    int flags = decor.getSystemUiVisibility();
                    if (isDark) {
                        flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                        }
                    } else {
                        flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                        }
                    }
                    decor.setSystemUiVisibility(flags);
                }
            } catch (Exception ignored) {}
        });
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

        if (dir == null) {
            dir = new File(getFilesDir(), "workspace");
            dir.mkdirs();
        }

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
                    + "MarkText is a lightweight, real-time WYSIWYG Markdown editor designed for focused writing.\n\n"
                    + "## Features Included\n\n"
                    + "- **WYSIWYG Editing**: Real-time rendering powered by Muya.\n"
                    + "- **Math Formula Support**: Inline $E = mc^2$ and block formulas:\n\n"
                    + "$$\\int_0^\\infty e^{-x^2} \\, dx = \\frac{\\sqrt{\\pi}}{2}$$\n\n"
                    + "- **Syntax Highlighted Code Blocks**:\n\n"
                    + "```python\n"
                    + "def fibonacci(n):\n"
                    + "    a, b = 0, 1\n"
                    + "    for _ in range(n):\n"
                    + "        a, b = b, a + b\n"
                    + "    return a\n"
                    + "```\n\n"
                    + "- **Tables & Task Lists**:\n\n"
                    + "| Feature | Status | Notes |\n"
                    + "| :--- | :--- | :--- |\n"
                    + "| Open With MarkText | Supported | Tap any .md file on Android |\n"
                    + "| Share MD & PDF | Supported | Native Android Share Sheet |\n"
                    + "| Touch Scrollbar | Supported | Accessible drag thumb rail |\n\n"
                    + "- [x] Validated Markdown & plain text imports\n"
                    + "- [x] Zero-overlap code block line numbers\n"
                    + "- [x] Accessible quick-format toolbar\n"
                    + "- [x] Instant Undo, Redo & Autosave\n\n"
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

    public void printHtmlDocument(String title, String fullHtml) {
        if (fullHtml == null || fullHtml.trim().isEmpty()) {
            printDocument();
            return;
        }
        runOnUiThread(() -> {
            try {
                final String safeTitle = (title != null && !title.trim().isEmpty()) ? title.trim() : "MarkText_Document";
                final WebView printWebView = new WebView(this);
                printWebView.setAlpha(0f);
                printWebView.setVisibility(View.INVISIBLE);
                WebSettings ws = printWebView.getSettings();
                ws.setJavaScriptEnabled(false);
                ws.setAllowFileAccess(true);
                ws.setUseWideViewPort(false);
                rootLayout.addView(printWebView, 0, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                ));

                printWebView.setWebViewClient(new WebViewClient() {
                    @Override
                    public void onPageFinished(WebView view, String url) {
                        new Handler(Looper.getMainLooper()).postDelayed(() -> {
                            try {
                                PrintManager printManager = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                                if (printManager != null) {
                                    PrintDocumentAdapter adapter = printWebView.createPrintDocumentAdapter(safeTitle);
                                    printManager.print(safeTitle, adapter, new PrintAttributes.Builder().build());
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Clean HTML print failed", e);
                                printDocument();
                            } finally {
                                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                                    rootLayout.removeView(printWebView);
                                    printWebView.destroy();
                                }, 15000);
                            }
                        }, 200);
                    }
                });

                printWebView.loadDataWithBaseURL("file:///android_asset/", fullHtml, "text/html", "UTF-8", null);
            } catch (Exception e) {
                Log.e(TAG, "printHtmlDocument error", e);
                printDocument();
            }
        });
    }

    public void shareTextDocument(String filename, String content, String mimeType) {
        runOnUiThread(() -> {
            try {
                String safeName = (filename != null && !filename.trim().isEmpty()) ? new File(filename.trim()).getName() : "Document.md";
                if (!safeName.contains(".")) {
                    safeName += ".md";
                }
                File shareDir = new File(getCacheDir(), "share");
                if (!shareDir.exists()) shareDir.mkdirs();
                File file = new File(shareDir, safeName);
                try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
                    writer.write(content != null ? content : "");
                    writer.flush();
                }
                String resolvedMime = (mimeType != null && !mimeType.isEmpty()) ? mimeType : "text/markdown";
                shareUriFile(file, resolvedMime, "Share Document");
            } catch (Exception e) {
                Log.e(TAG, "Failed to share document", e);
                Toast.makeText(this, "Could not share document: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    public void sharePdfDocument(String title, String fullHtml) {
        if (fullHtml == null || fullHtml.trim().isEmpty()) {
            runOnUiThread(() -> {
                Toast.makeText(this, "Select 'Save as PDF' in Print Spooler to share", Toast.LENGTH_LONG).show();
                printDocument();
            });
            return;
        }
        runOnUiThread(() -> {
            try {
                String base = (title != null && !title.trim().isEmpty())
                        ? title.trim().replaceAll("[^a-zA-Z0-9._-]", "_")
                        : "MarkText_Document";
                if (!base.toLowerCase().endsWith(".pdf")) {
                    base += ".pdf";
                }
                final String pdfFileName = base;
                final int renderWidthPx = 794; // A4 width at ~96 DPI
                final WebView pdfWebView = new WebView(this);
                pdfWebView.setBackgroundColor(Color.WHITE);
                pdfWebView.setAlpha(0.01f);
                WebSettings ws = pdfWebView.getSettings();
                ws.setJavaScriptEnabled(false);
                ws.setAllowFileAccess(true);
                ws.setUseWideViewPort(false);
                ws.setTextZoom(100);

                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(renderWidthPx, 1123);
                rootLayout.addView(pdfWebView, 0, lp);

                pdfWebView.setWebViewClient(new WebViewClient() {
                    @Override
                    public void onPageFinished(WebView view, String url) {
                        new Handler(Looper.getMainLooper()).postDelayed(() -> {
                            try {
                                int contentHeightCss = view.getContentHeight();
                                float scale = view.getScale();
                                int totalHeightPx = Math.max(1123, (int) Math.ceil(contentHeightCss * (scale > 0 ? scale : 1.0f)));
                                int widthSpec = View.MeasureSpec.makeMeasureSpec(renderWidthPx, View.MeasureSpec.EXACTLY);
                                int heightSpec = View.MeasureSpec.makeMeasureSpec(totalHeightPx, View.MeasureSpec.EXACTLY);
                                view.measure(widthSpec, heightSpec);
                                view.layout(0, 0, renderWidthPx, totalHeightPx);

                                PdfDocument pdfDoc = new PdfDocument();
                                final int pageW = 595; // A4 pt
                                final int pageH = 842; // A4 pt
                                final int margin = 24;
                                final float drawScale = (float) (pageW - margin * 2) / (float) renderWidthPx;
                                final int sliceHeightPx = (int) Math.floor((pageH - margin * 2) / drawScale);
                                final int pageCount = Math.min(50, Math.max(1, (int) Math.ceil((double) totalHeightPx / sliceHeightPx)));

                                for (int i = 0; i < pageCount; i++) {
                                    PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(pageW, pageH, i + 1).create();
                                    PdfDocument.Page page = pdfDoc.startPage(info);
                                    Canvas canvas = page.getCanvas();
                                    canvas.save();
                                    canvas.translate(margin, margin);
                                    canvas.scale(drawScale, drawScale);
                                    canvas.clipRect(0, 0, renderWidthPx, sliceHeightPx);
                                    canvas.translate(0, -(i * sliceHeightPx));
                                    view.draw(canvas);
                                    canvas.restore();
                                    pdfDoc.finishPage(page);
                                }

                                File shareDir = new File(getCacheDir(), "share");
                                if (!shareDir.exists()) shareDir.mkdirs();
                                File outFile = new File(shareDir, pdfFileName);
                                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                                    pdfDoc.writeTo(fos);
                                    fos.flush();
                                }
                                pdfDoc.close();

                                rootLayout.removeView(pdfWebView);
                                pdfWebView.destroy();

                                shareUriFile(outFile, "application/pdf", "Share PDF Document");
                            } catch (Exception ex) {
                                Log.e(TAG, "Direct PDF generation failed, falling back to PrintManager", ex);
                                rootLayout.removeView(pdfWebView);
                                pdfWebView.destroy();
                                printHtmlDocument(title, fullHtml);
                            }
                        }, 400);
                    }
                });

                pdfWebView.loadDataWithBaseURL("file:///android_asset/", fullHtml, "text/html", "UTF-8", null);
            } catch (Exception e) {
                Log.e(TAG, "Share PDF error", e);
                printHtmlDocument(title, fullHtml);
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
