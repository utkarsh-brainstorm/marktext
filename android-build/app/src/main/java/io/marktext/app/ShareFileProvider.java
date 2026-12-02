package io.marktext.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.Locale;

public class ShareFileProvider extends ContentProvider {
    public static final String AUTHORITY = "io.marktext.app.shareprovider";

    @Override
    public boolean onCreate() {
        return true;
    }

    private File getFileForUri(Uri uri) throws FileNotFoundException {
        if (uri == null || uri.getPath() == null) {
            throw new FileNotFoundException("Null URI");
        }
        String rawPath = uri.getPath();
        while (rawPath.startsWith("/")) {
            rawPath = rawPath.substring(1);
        }

        // Prevent traversal out of app cache/external dirs
        File cacheDir = getContext().getCacheDir();
        String safeName = new File(rawPath).getName();
        File cacheCandidate = new File(cacheDir, safeName);
        if (cacheCandidate.exists()) {
            return cacheCandidate;
        }

        File shareSubdir = new File(cacheDir, "share");
        File shareCandidate = new File(shareSubdir, safeName);
        if (shareCandidate.exists()) {
            return shareCandidate;
        }

        File extDir = getContext().getExternalFilesDir(null);
        if (extDir != null) {
            File extCandidate = new File(extDir, safeName);
            if (extCandidate.exists()) {
                return extCandidate;
            }
        }

        return cacheCandidate;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        if (projection == null) {
            projection = new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        }
        MatrixCursor cursor = new MatrixCursor(projection);
        try {
            File file = getFileForUri(uri);
            Object[] row = new Object[projection.length];
            for (int i = 0; i < projection.length; i++) {
                String col = projection[i];
                if (OpenableColumns.DISPLAY_NAME.equals(col)) {
                    row[i] = file.getName();
                } else if (OpenableColumns.SIZE.equals(col)) {
                    row[i] = file.exists() ? file.length() : 0L;
                } else {
                    row[i] = null;
                }
            }
            cursor.addRow(row);
        } catch (Exception ignored) {}
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        if (uri == null) return "application/octet-stream";
        String name = uri.getLastPathSegment();
        if (name != null) {
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".md") || lower.endsWith(".markdown")) {
                return "text/markdown";
            } else if (lower.endsWith(".txt") || lower.endsWith(".text")) {
                return "text/plain";
            } else if (lower.endsWith(".pdf")) {
                return "application/pdf";
            } else if (lower.endsWith(".html")) {
                return "text/html";
            }
        }
        return "application/octet-stream";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File file = getFileForUri(uri);
        if (!file.exists()) {
            throw new FileNotFoundException("File not found: " + uri);
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        try {
            File f = getFileForUri(uri);
            return f.delete() ? 1 : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
