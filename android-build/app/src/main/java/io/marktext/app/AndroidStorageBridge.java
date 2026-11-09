package io.marktext.app;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AndroidStorageBridge {
    private final Context context;
    private final File workspaceDir;
    private final SharedPreferences prefs;
    private static final String PREF_RECENT = "marktext_recent_files";

    public AndroidStorageBridge(Context context, File workspaceDir) {
        this.context = context;
        this.workspaceDir = workspaceDir;
        this.prefs = context.getSharedPreferences("MarkTextApp", Context.MODE_PRIVATE);
    }

    private File resolveFile(String subpath) {
        if (subpath == null || subpath.isEmpty()) {
            return workspaceDir;
        }
        // Normalize and prevent path traversal
        String clean = subpath.replace('\\', '/').replaceAll("^/+", "");
        File target = new File(workspaceDir, clean);
        try {
            String targetPath = target.getCanonicalPath();
            String rootPath = workspaceDir.getCanonicalPath();
            if (!targetPath.startsWith(rootPath)) {
                return workspaceDir;
            }
        } catch (Exception e) {
            return workspaceDir;
        }
        return target;
    }

    private String getRelativePath(File file) {
        try {
            String fileStr = file.getCanonicalPath();
            String rootStr = workspaceDir.getCanonicalPath();
            if (fileStr.startsWith(rootStr)) {
                String rel = fileStr.substring(rootStr.length()).replace('\\', '/');
                return rel.startsWith("/") ? rel.substring(1) : rel;
            }
        } catch (Exception ignored) {}
        return file.getName();
    }

    @JavascriptInterface
    public String getWorkspacePath() {
        return workspaceDir.getAbsolutePath();
    }

    @JavascriptInterface
    public boolean hasStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    @JavascriptInterface
    public void requestStoragePermission() {
        if (context instanceof Activity) {
            Activity act = (Activity) context;
            act.runOnUiThread(() -> {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        try {
                            Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                            intent.setData(Uri.parse("package:" + act.getPackageName()));
                            act.startActivity(intent);
                        } catch (Exception e) {
                            Intent intent = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                            act.startActivity(intent);
                        }
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        act.requestPermissions(new String[]{
                                Manifest.permission.READ_EXTERNAL_STORAGE,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE
                        }, 200);
                    }
                } catch (Exception err) {
                    Toast.makeText(context, "Could not open permission settings: " + err.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    @JavascriptInterface
    public String listFiles(String dirSubpath) {
        JSONArray array = new JSONArray();
        try {
            File dir = resolveFile(dirSubpath);
            if (!dir.exists() || !dir.isDirectory()) {
                dir = workspaceDir;
            }
            File[] files = dir.listFiles();
            if (files != null) {
                // Directories first, then files
                for (File f : files) {
                    if (f.getName().startsWith(".")) continue;
                    JSONObject obj = new JSONObject();
                    obj.put("name", f.getName());
                    obj.put("path", getRelativePath(f));
                    obj.put("is_dir", f.isDirectory());
                    obj.put("size", f.length());
                    obj.put("modified", f.lastModified() / 1000.0);
                    if (f.isDirectory()) {
                        File[] subFiles = f.listFiles();
                        JSONArray children = new JSONArray();
                        if (subFiles != null) {
                            for (File child : subFiles) {
                                if (child.getName().startsWith(".")) continue;
                                JSONObject cObj = new JSONObject();
                                cObj.put("name", child.getName());
                                cObj.put("path", getRelativePath(child));
                                cObj.put("is_dir", child.isDirectory());
                                cObj.put("size", child.length());
                                cObj.put("modified", child.lastModified() / 1000.0);
                                children.put(cObj);
                            }
                        }
                        obj.put("children", children);
                    }
                    array.put(obj);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return array.toString();
    }

    private boolean isSupportedTextFile(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".md") || lower.endsWith(".markdown") ||
               lower.endsWith(".mdown") || lower.endsWith(".mmd") ||
               lower.endsWith(".mkd") || lower.endsWith(".mdwn") ||
               lower.endsWith(".mdtxt") || lower.endsWith(".mdtext") ||
               lower.endsWith(".text") || lower.endsWith(".txt");
    }

    @JavascriptInterface
    public String readFile(String subpath) {
        JSONObject res = new JSONObject();
        try {
            File file = resolveFile(subpath);
            if (!file.exists() || file.isDirectory()) {
                res.put("error", "File not found: " + subpath);
                return res.toString();
            }

            if (!isSupportedTextFile(file.getName())) {
                res.put("error", "Unsupported file type: \"" + file.getName() + "\". Only Markdown (.md) and plain text (.txt) files can be opened.");
                return res.toString();
            }

            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append("\n");
                }
            }

            String content = sb.toString();
            if (content.endsWith("\n") && file.length() > 0 && !content.isEmpty()) {
                content = content.substring(0, content.length() - 1);
            }

            res.put("path", getRelativePath(file));
            res.put("name", file.getName());
            res.put("content", content);
            res.put("size", file.length());
            res.put("modified", file.lastModified() / 1000.0);

            addRecentFile(getRelativePath(file), file.getName());
        } catch (Exception e) {
            try {
                res.put("error", e.getMessage());
            } catch (Exception ignored) {}
        }
        return res.toString();
    }

    @JavascriptInterface
    public String writeFile(String subpath, String content) {
        JSONObject res = new JSONObject();
        try {
            File file = resolveFile(subpath);
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }

            File temp = File.createTempFile("mkt_", ".tmp", parent != null ? parent : workspaceDir);
            try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(temp), StandardCharsets.UTF_8)) {
                writer.write(content != null ? content : "");
                writer.flush();
            }

            if (file.exists()) {
                file.delete();
            }
            temp.renameTo(file);

            res.put("success", true);
            res.put("path", getRelativePath(file));
            res.put("name", file.getName());
            res.put("size", file.length());
            res.put("modified", file.lastModified() / 1000.0);

            addRecentFile(getRelativePath(file), file.getName());
        } catch (Exception e) {
            try {
                res.put("success", false);
                res.put("error", e.getMessage());
            } catch (Exception ignored) {}
        }
        return res.toString();
    }

    @JavascriptInterface
    public String createItem(String subpath, boolean isDir, String content) {
        JSONObject res = new JSONObject();
        try {
            File target = resolveFile(subpath);
            if (target.exists()) {
                res.put("error", "Item already exists");
                return res.toString();
            }

            if (isDir) {
                target.mkdirs();
            } else {
                File parent = target.getParentFile();
                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }
                try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(target), StandardCharsets.UTF_8)) {
                    writer.write(content != null ? content : "");
                    writer.flush();
                }
                addRecentFile(getRelativePath(target), target.getName());
            }

            res.put("success", true);
            res.put("path", getRelativePath(target));
        } catch (Exception e) {
            try {
                res.put("success", false);
                res.put("error", e.getMessage());
            } catch (Exception ignored) {}
        }
        return res.toString();
    }

    @JavascriptInterface
    public String renameItem(String oldSubpath, String newSubpath) {
        JSONObject res = new JSONObject();
        try {
            File oldFile = resolveFile(oldSubpath);
            File newFile = resolveFile(newSubpath);
            if (!oldFile.exists()) {
                res.put("error", "Source file not found");
                return res.toString();
            }
            boolean ok = oldFile.renameTo(newFile);
            res.put("success", ok);
            res.put("old_path", oldSubpath);
            res.put("new_path", newSubpath);
        } catch (Exception e) {
            try {
                res.put("success", false);
                res.put("error", e.getMessage());
            } catch (Exception ignored) {}
        }
        return res.toString();
    }

    @JavascriptInterface
    public String deleteItem(String subpath) {
        JSONObject res = new JSONObject();
        try {
            File file = resolveFile(subpath);
            boolean ok = deleteRecursive(file);
            res.put("success", ok);
            res.put("path", subpath);
        } catch (Exception e) {
            try {
                res.put("success", false);
                res.put("error", e.getMessage());
            } catch (Exception ignored) {}
        }
        return res.toString();
    }

    private boolean deleteRecursive(File f) {
        if (f.isDirectory()) {
            File[] files = f.listFiles();
            if (files != null) {
                for (File child : files) {
                    deleteRecursive(child);
                }
            }
        }
        return f.delete();
    }

    @JavascriptInterface
    public String getRecentFiles(int limit) {
        int max = limit > 0 ? limit : 15;
        try {
            String jsonStr = prefs.getString(PREF_RECENT, "[]");
            JSONArray all = new JSONArray(jsonStr);
            JSONArray out = new JSONArray();
            for (int i = 0; i < all.length() && out.length() < max; i++) {
                JSONObject item = all.getJSONObject(i);
                File f = resolveFile(item.optString("path"));
                if (f.exists() && !f.isDirectory()) {
                    out.put(item);
                }
            }
            return out.toString();
        } catch (Exception e) {
            return "[]";
        }
    }

    private void addRecentFile(String relPath, String name) {
        try {
            String jsonStr = prefs.getString(PREF_RECENT, "[]");
            JSONArray arr = new JSONArray(jsonStr);
            JSONArray updated = new JSONArray();

            JSONObject newItem = new JSONObject();
            newItem.put("path", relPath);
            newItem.put("name", name);
            newItem.put("opened_at", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(new Date()));
            updated.put(newItem);

            for (int i = 0; i < arr.length() && updated.length() < 30; i++) {
                JSONObject obj = arr.getJSONObject(i);
                if (!obj.optString("path").equals(relPath)) {
                    updated.put(obj);
                }
            }
            prefs.edit().putString(PREF_RECENT, updated.toString()).apply();
        } catch (Exception ignored) {}
    }

    @JavascriptInterface
    public String searchWorkspace(String query) {
        JSONArray results = new JSONArray();
        if (query == null || query.trim().isEmpty()) {
            return results.toString();
        }
        String qLower = query.toLowerCase();
        searchDir(workspaceDir, qLower, results);
        return results.toString();
    }

    private void searchDir(File dir, String qLower, JSONArray results) {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.getName().startsWith(".")) continue;
            if (f.isDirectory()) {
                searchDir(f, qLower, results);
            } else if (f.getName().endsWith(".md") || f.getName().endsWith(".txt") || f.getName().endsWith(".markdown")) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
                    String line;
                    int lineNo = 1;
                    JSONArray matches = new JSONArray();
                    while ((line = reader.readLine()) != null) {
                        if (line.toLowerCase().contains(qLower)) {
                            JSONObject m = new JSONObject();
                            m.put("line_number", lineNo);
                            m.put("line_text", line.trim().substring(0, Math.min(120, line.trim().length())));
                            matches.put(m);
                        }
                        lineNo++;
                    }
                    if (matches.length() > 0) {
                        JSONObject r = new JSONObject();
                        r.put("path", getRelativePath(f));
                        r.put("name", f.getName());
                        r.put("matches", matches);
                        results.put(r);
                    }
                } catch (Exception ignored) {}
            }
        }
    }

    @JavascriptInterface
    public String saveImageBase64(String filename, String base64Data) {
        JSONObject res = new JSONObject();
        try {
            File imagesDir = new File(workspaceDir, "images");
            if (!imagesDir.exists()) {
                imagesDir.mkdirs();
            }
            File target = new File(imagesDir, filename);
            String rawBase64 = base64Data;
            if (rawBase64.contains(",")) {
                rawBase64 = rawBase64.substring(rawBase64.indexOf(",") + 1);
            }
            byte[] bytes = Base64.decode(rawBase64, Base64.DEFAULT);
            try (FileOutputStream fos = new FileOutputStream(target)) {
                fos.write(bytes);
                fos.flush();
            }
            res.put("success", true);
            res.put("filename", filename);
            res.put("url", "images/" + filename);
            res.put("path", "images/" + filename);
        } catch (Exception e) {
            try {
                res.put("success", false);
                res.put("error", e.getMessage());
            } catch (Exception ignored) {}
        }
        return res.toString();
    }

    @JavascriptInterface
    public String exportFile(String filename, String content) {
        JSONObject res = new JSONObject();
        try {
            File exportDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (exportDir == null || !exportDir.exists()) {
                exportDir = new File(workspaceDir, "exports");
                exportDir.mkdirs();
            }
            File target = new File(exportDir, filename);
            try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(target), StandardCharsets.UTF_8)) {
                writer.write(content != null ? content : "");
                writer.flush();
            }
            res.put("success", true);
            res.put("path", target.getAbsolutePath());
            showToast("Saved to Downloads: " + filename);
        } catch (Exception e) {
            try {
                res.put("success", false);
                res.put("error", e.getMessage());
            } catch (Exception ignored) {}
        }
        return res.toString();
    }

    @JavascriptInterface
    public void printPage() {
        if (context instanceof MainActivity) {
            ((MainActivity) context).printDocument();
        }
    }

    @JavascriptInterface
    public void shareDocument(String filename, String content, String mimeType) {
        if (context instanceof MainActivity) {
            ((MainActivity) context).shareTextDocument(filename, content);
        }
    }

    @JavascriptInterface
    public void sharePdf(String title) {
        if (context instanceof MainActivity) {
            ((MainActivity) context).sharePdfDocument(title);
        }
    }

    @JavascriptInterface
    public void showToast(String message) {
        if (message != null && !message.isEmpty()) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
        }
    }
}
