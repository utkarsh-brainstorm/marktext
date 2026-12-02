package io.marktext.app;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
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
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

public class AndroidStorageBridge {
    private final Context context;
    private final File workspaceDir;
    private final File recoveryDir;
    private final SharedPreferences prefs;
    private static final String PREF_RECENT = "marktext_recent_files";
    private String pendingExternalFileJson = null;

    public AndroidStorageBridge(Context context, File workspaceDir) {
        this.context = context;
        this.workspaceDir = workspaceDir;
        this.recoveryDir = new File(context.getFilesDir(), "recovery");
        if (!this.recoveryDir.exists()) {
            this.recoveryDir.mkdirs();
        }
        this.prefs = context.getSharedPreferences("MarkTextApp", Context.MODE_PRIVATE);
    }

    public static boolean isSupportedTextFile(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT).trim();
        return lower.endsWith(".md") || lower.endsWith(".markdown") ||
               lower.endsWith(".mdown") || lower.endsWith(".mkdn") ||
               lower.endsWith(".mmd") || lower.endsWith(".mkd") ||
               lower.endsWith(".mdwn") || lower.endsWith(".mdtxt") ||
               lower.endsWith(".mdtext") || lower.endsWith(".text") ||
               lower.endsWith(".txt");
    }

    public static boolean isBinaryBytes(byte[] raw) {
        if (raw == null || raw.length == 0) return false;
        int len = Math.min(raw.length, 8192);
        int controlCount = 0;
        for (int i = 0; i < len; i++) {
            int b = raw[i] & 0xFF;
            if (b == 0) return true;
            if (b < 32 && b != 9 && b != 10 && b != 12 && b != 13) {
                controlCount++;
            }
        }
        return ((double) controlCount / len) > 0.10;
    }

    public synchronized void setPendingExternalFile(String json) {
        this.pendingExternalFileJson = json;
    }

    @JavascriptInterface
    public synchronized String consumePendingExternalFile() {
        String out = this.pendingExternalFileJson;
        this.pendingExternalFileJson = null;
        return out != null ? out : "";
    }

    private File resolveFile(String subpath) {
        if (subpath == null || subpath.trim().isEmpty()) {
            return workspaceDir;
        }
        String clean = subpath.replace('\\', '/').replaceAll("^/+", "");
        if (clean.contains("..")) {
            // Check canonical boundary strictly below
        }
        File target = new File(workspaceDir, clean);
        try {
            String targetPath = target.getCanonicalPath();
            String rootPath = workspaceDir.getCanonicalPath();
            if (!targetPath.equals(rootPath) && !targetPath.startsWith(rootPath + File.separator)) {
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
    public String getWorkspaceStats() {
        JSONObject obj = new JSONObject();
        try {
            int[] counts = new int[2]; // 0 = files, 1 = folders
            long[] bytes = new long[1];
            collectStats(workspaceDir, counts, bytes, 0);
            obj.put("workspace_path", workspaceDir.getAbsolutePath());
            obj.put("file_count", counts[0]);
            obj.put("folder_count", counts[1]);
            obj.put("total_bytes", bytes[0]);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return obj.toString();
    }

    private void collectStats(File dir, int[] counts, long[] bytes, int depth) {
        if (depth > 12 || dir == null || !dir.isDirectory()) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.getName().startsWith(".")) continue;
            if (f.isDirectory()) {
                counts[1]++;
                collectStats(f, counts, bytes, depth + 1);
            } else if (isSupportedTextFile(f.getName())) {
                counts[0]++;
                bytes[0] += f.length();
            }
        }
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
            array = buildTree(dir, 0);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return array.toString();
    }

    private JSONArray buildTree(File dir, int depth) {
        JSONArray array = new JSONArray();
        if (depth > 12 || dir == null || !dir.isDirectory()) {
            return array;
        }
        File[] files = dir.listFiles();
        if (files == null) {
            return array;
        }

        Arrays.sort(files, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                if (a.isDirectory() != b.isDirectory()) {
                    return a.isDirectory() ? -1 : 1;
                }
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });

        try {
            for (File f : files) {
                if (f.getName().startsWith(".")) continue;
                if (!f.isDirectory() && !isSupportedTextFile(f.getName())) continue;

                JSONObject obj = new JSONObject();
                obj.put("name", f.getName());
                obj.put("path", getRelativePath(f));
                obj.put("is_dir", f.isDirectory());
                obj.put("size", f.isDirectory() ? 0 : f.length());
                obj.put("modified", f.lastModified() / 1000.0);
                if (f.isDirectory()) {
                    obj.put("children", buildTree(f, depth + 1));
                }
                array.put(obj);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return array;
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

            byte[] raw = readAllBytes(file);
            if (isBinaryBytes(raw)) {
                res.put("error", "Binary content detected in \"" + file.getName() + "\". Cannot open non-text files.");
                return res.toString();
            }

            String content = new String(raw, StandardCharsets.UTF_8);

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

    private byte[] readAllBytes(File file) throws Exception {
        byte[] data = new byte[(int) file.length()];
        try (FileInputStream fis = new FileInputStream(file)) {
            int offset = 0;
            while (offset < data.length) {
                int read = fis.read(data, offset, data.length - offset);
                if (read < 0) break;
                offset += read;
            }
        }
        return data;
    }

    @JavascriptInterface
    public String writeFile(String subpath, String content) {
        JSONObject res = new JSONObject();
        try {
            File file = resolveFile(subpath);
            if (file.equals(workspaceDir) || file.isDirectory()) {
                res.put("success", false);
                res.put("error", "Invalid file path");
                return res.toString();
            }
            if (!isSupportedTextFile(file.getName())) {
                res.put("success", false);
                res.put("error", "Unsupported file extension for \"" + file.getName() + "\"");
                return res.toString();
            }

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
            if (!temp.renameTo(file)) {
                try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
                    writer.write(content != null ? content : "");
                    writer.flush();
                }
                temp.delete();
            }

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
    public String saveExternalUri(String uriStr, String fallbackFilename, String content) {
        JSONObject res = new JSONObject();
        try {
            if (uriStr != null && !uriStr.trim().isEmpty()) {
                try {
                    Uri uri = Uri.parse(uriStr);
                    try (OutputStream os = context.getContentResolver().openOutputStream(uri, "wt")) {
                        if (os != null) {
                            byte[] bytes = (content != null ? content : "").getBytes(StandardCharsets.UTF_8);
                            os.write(bytes);
                            os.flush();
                            res.put("success", true);
                            res.put("external_uri", uriStr);
                            res.put("saved_in_place", true);
                            return res.toString();
                        }
                    }
                } catch (Exception ignored) {
                    // Fall through cleanly to workspace copy when external provider is read-only
                }
            }

            String safeName = (fallbackFilename != null && !fallbackFilename.trim().isEmpty())
                    ? new File(fallbackFilename.trim()).getName()
                    : "Imported.md";
            if (!isSupportedTextFile(safeName)) {
                safeName += ".md";
            }
            String writeJson = writeFile(safeName, content);
            JSONObject wObj = new JSONObject(writeJson);
            wObj.put("saved_in_place", false);
            return wObj.toString();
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
            if (target.equals(workspaceDir)) {
                res.put("success", false);
                res.put("error", "Invalid item path");
                return res.toString();
            }
            if (target.exists()) {
                res.put("success", false);
                res.put("error", "Item already exists");
                return res.toString();
            }

            if (isDir) {
                target.mkdirs();
            } else {
                if (!isSupportedTextFile(target.getName())) {
                    res.put("success", false);
                    res.put("error", "Unsupported file extension. Use .md or .txt.");
                    return res.toString();
                }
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
            if (oldFile.equals(workspaceDir) || newFile.equals(workspaceDir)) {
                res.put("success", false);
                res.put("error", "Cannot rename workspace root");
                return res.toString();
            }
            if (!oldFile.exists()) {
                res.put("success", false);
                res.put("error", "Source item not found");
                return res.toString();
            }
            if (newFile.exists()) {
                res.put("success", false);
                res.put("error", "Target already exists");
                return res.toString();
            }
            if (!oldFile.isDirectory() && !isSupportedTextFile(newFile.getName())) {
                res.put("success", false);
                res.put("error", "Unsupported extension for target filename");
                return res.toString();
            }
            File parent = newFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            boolean ok = oldFile.renameTo(newFile);
            String oldRel = getRelativePath(oldFile);
            String newRel = getRelativePath(newFile);
            if (ok) {
                updateRecentsOnRename(oldRel, newRel);
            }
            res.put("success", ok);
            res.put("old_path", oldRel);
            res.put("new_path", newRel);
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
            if (file.equals(workspaceDir)) {
                res.put("success", false);
                res.put("error", "Cannot delete workspace root");
                return res.toString();
            }
            String rel = getRelativePath(file);
            boolean ok = deleteRecursive(file);
            if (ok) {
                removeRecentsOnDelete(rel);
            }
            res.put("success", ok);
            res.put("path", rel);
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
                if (f.exists() && !f.isDirectory() && isSupportedTextFile(f.getName())) {
                    out.put(item);
                }
            }
            return out.toString();
        } catch (Exception e) {
            return "[]";
        }
    }

    private void addRecentFile(String relPath, String name) {
        if (!isSupportedTextFile(name)) return;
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

    private void updateRecentsOnRename(String oldRel, String newRel) {
        try {
            String jsonStr = prefs.getString(PREF_RECENT, "[]");
            JSONArray arr = new JSONArray(jsonStr);
            String prefix = oldRel + "/";
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                String p = obj.optString("path");
                if (p.equals(oldRel)) {
                    obj.put("path", newRel);
                    obj.put("name", new File(newRel).getName());
                } else if (p.startsWith(prefix)) {
                    String updated = newRel + p.substring(oldRel.length());
                    obj.put("path", updated);
                    obj.put("name", new File(updated).getName());
                }
            }
            prefs.edit().putString(PREF_RECENT, arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    private void removeRecentsOnDelete(String rel) {
        try {
            String jsonStr = prefs.getString(PREF_RECENT, "[]");
            JSONArray arr = new JSONArray(jsonStr);
            JSONArray filtered = new JSONArray();
            String prefix = rel + "/";
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                String p = obj.optString("path");
                if (!p.equals(rel) && !p.startsWith(prefix)) {
                    filtered.put(obj);
                }
            }
            prefs.edit().putString(PREF_RECENT, filtered.toString()).apply();
        } catch (Exception ignored) {}
    }

    @JavascriptInterface
    public String searchWorkspace(String query) {
        JSONArray results = new JSONArray();
        if (query == null || query.trim().isEmpty()) {
            return results.toString();
        }
        String qLower = query.toLowerCase(Locale.ROOT).trim();
        searchDir(workspaceDir, qLower, results, 0);
        return results.toString();
    }

    private void searchDir(File dir, String qLower, JSONArray results, int depth) {
        if (depth > 12 || dir == null || !dir.isDirectory()) return;
        File[] files = dir.listFiles();
        if (files == null) return;

        Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));

        for (File f : files) {
            if (f.getName().startsWith(".")) continue;
            if (f.isDirectory()) {
                searchDir(f, qLower, results, depth + 1);
            } else if (isSupportedTextFile(f.getName())) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
                    String line;
                    int lineNo = 1;
                    JSONArray matches = new JSONArray();
                    while ((line = reader.readLine()) != null) {
                        if (line.toLowerCase(Locale.ROOT).contains(qLower)) {
                            JSONObject m = new JSONObject();
                            m.put("line", lineNo);
                            String trimmed = line.trim();
                            m.put("text", trimmed.substring(0, Math.min(160, trimmed.length())));
                            matches.put(m);
                            if (matches.length() >= 20) break;
                        }
                        lineNo++;
                    }
                    if (matches.length() > 0 || f.getName().toLowerCase(Locale.ROOT).contains(qLower)) {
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
    public String getRecoverySnapshots() {
        JSONArray out = new JSONArray();
        try {
            File[] files = recoveryDir.listFiles();
            if (files != null) {
                Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
                for (File f : files) {
                    if (!f.getName().endsWith(".json")) continue;
                    try {
                        byte[] raw = readAllBytes(f);
                        JSONObject obj = new JSONObject(new String(raw, StandardCharsets.UTF_8));
                        out.put(obj);
                    } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}
        return out.toString();
    }

    @JavascriptInterface
    public void saveRecoverySnapshot(String docId, String pathname, String markdown, String title) {
        try {
            String safeId = docId.replaceAll("[^a-zA-Z0-9_-]", "_");
            if (safeId.isEmpty()) safeId = "default";
            JSONObject snap = new JSONObject();
            snap.put("id", docId);
            snap.put("pathname", pathname != null ? pathname : "");
            snap.put("markdown", markdown != null ? markdown : "");
            snap.put("title", (title != null && !title.isEmpty()) ? title : "Untitled.md");
            snap.put("timestamp", System.currentTimeMillis() / 1000.0);
            File target = new File(recoveryDir, safeId + ".json");
            try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(target), StandardCharsets.UTF_8)) {
                w.write(snap.toString());
            }
        } catch (Exception ignored) {}
    }

    @JavascriptInterface
    public void deleteRecoverySnapshot(String docId) {
        try {
            String safeId = docId.replaceAll("[^a-zA-Z0-9_-]", "_");
            File target = new File(recoveryDir, safeId + ".json");
            if (target.exists()) target.delete();
        } catch (Exception ignored) {}
    }

    @JavascriptInterface
    public void clearRecoverySnapshots() {
        try {
            File[] files = recoveryDir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f.getName().endsWith(".json")) f.delete();
                }
            }
        } catch (Exception ignored) {}
    }

    @JavascriptInterface
    public String saveImageBase64(String filename, String base64Data) {
        JSONObject res = new JSONObject();
        try {
            File imagesDir = new File(workspaceDir, "images");
            if (!imagesDir.exists()) {
                imagesDir.mkdirs();
            }
            String safeName = new File(filename).getName();
            File target = new File(imagesDir, safeName);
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
            res.put("filename", safeName);
            res.put("url", "images/" + safeName);
            res.put("path", "images/" + safeName);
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
            if (exportDir == null || (!exportDir.exists() && !exportDir.mkdirs())) {
                exportDir = new File(workspaceDir, "exports");
                exportDir.mkdirs();
            }
            String safeName = new File(filename).getName();
            File target = new File(exportDir, safeName);
            try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(target), StandardCharsets.UTF_8)) {
                writer.write(content != null ? content : "");
                writer.flush();
            }
            res.put("success", true);
            res.put("path", target.getAbsolutePath());
            showToast("Exported: " + target.getName());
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
    public void printHtml(String title, String fullHtml) {
        if (context instanceof MainActivity) {
            ((MainActivity) context).printHtmlDocument(title, fullHtml);
        }
    }

    @JavascriptInterface
    public void shareDocument(String filename, String content, String mimeType) {
        if (context instanceof MainActivity) {
            ((MainActivity) context).shareTextDocument(filename, content, mimeType);
        }
    }

    @JavascriptInterface
    public void sharePdf(String title, String fullHtml) {
        if (context instanceof MainActivity) {
            ((MainActivity) context).sharePdfDocument(title, fullHtml);
        }
    }

    @JavascriptInterface
    public void sharePdf(String title) {
        if (context instanceof MainActivity) {
            ((MainActivity) context).sharePdfDocument(title, null);
        }
    }

    @JavascriptInterface
    public void setSystemBarColors(String bgColorHex, boolean isDark) {
        if (context instanceof MainActivity) {
            ((MainActivity) context).updateSystemBarColors(bgColorHex, isDark);
        }
    }

    @JavascriptInterface
    public boolean copyToClipboard(String text) {
        try {
            ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("MarkText Code", text != null ? text : ""));
                return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    @JavascriptInterface
    public void showToast(String message) {
        if (message != null && !message.isEmpty() && context instanceof Activity) {
            ((Activity) context).runOnUiThread(() ->
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            );
        }
    }
}
