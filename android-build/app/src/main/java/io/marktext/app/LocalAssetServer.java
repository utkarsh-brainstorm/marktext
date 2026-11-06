package io.marktext.app;

import android.content.Context;
import android.content.res.AssetManager;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LocalAssetServer {
    private static final String TAG = "LocalAssetServer";
    private final Context context;
    private final AssetManager assetManager;
    private ServerSocket serverSocket;
    private final ExecutorService threadPool = Executors.newFixedThreadPool(6);
    private int port = 0;
    private volatile boolean isRunning = false;

    public LocalAssetServer(Context context) {
        this.context = context;
        this.assetManager = context.getAssets();
    }

    public synchronized int start() throws IOException {
        if (isRunning && serverSocket != null && !serverSocket.isClosed()) {
            return port;
        }

        // Try preferred port 28765 first, fall back to ephemeral port 0
        try {
            serverSocket = new ServerSocket(28765, 50, InetAddress.getByName("127.0.0.1"));
        } catch (IOException e) {
            serverSocket = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        }

        port = serverSocket.getLocalPort();
        isRunning = true;

        threadPool.execute(this::listenLoop);
        Log.i(TAG, "LocalAssetServer started on http://127.0.0.1:" + port);
        MainActivity.logDebug("LocalAssetServer started on http://127.0.0.1:" + port);
        return port;
    }

    public synchronized void stop() {
        isRunning = false;
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {}
            serverSocket = null;
        }
        threadPool.shutdownNow();
    }

    public int getPort() {
        return port;
    }

    private void listenLoop() {
        while (isRunning && serverSocket != null && !serverSocket.isClosed()) {
            try {
                Socket clientSocket = serverSocket.accept();
                threadPool.execute(() -> handleClient(clientSocket));
            } catch (IOException e) {
                if (!isRunning) break;
            }
        }
    }

    private void handleClient(Socket socket) {
        try {
            socket.setSoTimeout(5000);
            InputStream in = socket.getInputStream();
            OutputStream out = socket.getOutputStream();

            // Read HTTP request line
            StringBuilder reqHeader = new StringBuilder();
            int b;
            int consecutiveLf = 0;
            while ((b = in.read()) != -1) {
                reqHeader.append((char) b);
                if (b == '\n') {
                    consecutiveLf++;
                    if (consecutiveLf == 2 || reqHeader.toString().endsWith("\r\n\r\n")) {
                        break;
                    }
                } else if (b != '\r') {
                    consecutiveLf = 0;
                }
                if (reqHeader.length() > 8192) break;
            }

            String headerStr = reqHeader.toString();
            String firstLine = headerStr.split("\r\n|\n")[0];
            String[] parts = firstLine.split("\\s+");

            if (parts.length < 2) {
                sendResponse(out, 400, "Bad Request", "text/plain", "Bad Request".getBytes(StandardCharsets.UTF_8));
                socket.close();
                return;
            }

            String method = parts[0];
            String rawUri = parts[1];

            // Normalize path
            String path = rawUri;
            int qIdx = path.indexOf('?');
            if (qIdx != -1) path = path.substring(0, qIdx);
            int hIdx = path.indexOf('#');
            if (hIdx != -1) path = path.substring(0, hIdx);
            path = URLDecoder.decode(path, "UTF-8");

            if (path.isEmpty() || "/".equals(path)) {
                path = "index.html";
            } else if (path.startsWith("/")) {
                path = path.substring(1);
            }

            // Handle OPTIONS preflight
            if ("OPTIONS".equalsIgnoreCase(method)) {
                sendOptionsResponse(out);
                socket.close();
                return;
            }

            // Read asset from APK
            try (InputStream assetIn = assetManager.open(path)) {
                byte[] data = readStream(assetIn);
                String mime = getMimeType(path);
                sendResponse(out, 200, "OK", mime, data);
            } catch (IOException notFound) {
                // If path is a SPA route, fallback to index.html
                if (!path.contains(".") && !path.startsWith("assets/")) {
                    try (InputStream assetIn = assetManager.open("index.html")) {
                        byte[] data = readStream(assetIn);
                        sendResponse(out, 200, "OK", "text/html", data);
                        socket.close();
                        return;
                    } catch (IOException ignored) {}
                }

                sendResponse(out, 404, "Not Found", "text/plain", ("Asset not found: " + path).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            Log.w(TAG, "Request handling failed: " + e.getMessage());
        } finally {
            try {
                socket.close();
            } catch (IOException ignored) {}
        }
    }

    private byte[] readStream(InputStream is) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] tmp = new byte[8192];
        int read;
        while ((read = is.read(tmp)) != -1) {
            buffer.write(tmp, 0, read);
        }
        return buffer.toByteArray();
    }

    private void sendOptionsResponse(OutputStream out) throws IOException {
        String resp = "HTTP/1.1 204 No Content\r\n"
                + "Access-Control-Allow-Origin: *\r\n"
                + "Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS\r\n"
                + "Access-Control-Allow-Headers: *\r\n"
                + "Connection: close\r\n\r\n";
        out.write(resp.getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    private void sendResponse(OutputStream out, int code, String phrase, String mime, byte[] data) throws IOException {
        String contentType = mime;
        if (mime.startsWith("text/") || mime.equals("application/javascript") || mime.equals("application/json")) {
            contentType = mime + "; charset=utf-8";
        }
        String headers = "HTTP/1.1 " + code + " " + phrase + "\r\n"
                + "Content-Type: " + contentType + "\r\n"
                + "Content-Length: " + data.length + "\r\n"
                + "Access-Control-Allow-Origin: *\r\n"
                + "Cache-Control: no-cache\r\n"
                + "Connection: close\r\n\r\n";

        out.write(headers.getBytes(StandardCharsets.UTF_8));
        out.write(data);
        out.flush();
    }

    public static String getMimeType(String path) {
        String lower = path.toLowerCase();
        if (lower.endsWith(".html")) return "text/html";
        if (lower.endsWith(".js") || lower.endsWith(".mjs")) return "application/javascript";
        if (lower.endsWith(".css")) return "text/css";
        if (lower.endsWith(".json")) return "application/json";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".gif")) return "image/gif";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".woff2")) return "font/woff2";
        if (lower.endsWith(".woff")) return "font/woff";
        if (lower.endsWith(".ttf")) return "font/ttf";
        if (lower.endsWith(".ico")) return "image/x-icon";
        return "application/octet-stream";
    }
}
