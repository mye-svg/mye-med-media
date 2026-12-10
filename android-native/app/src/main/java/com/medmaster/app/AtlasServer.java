package com.medmaster.app;

import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * A tiny file server on 127.0.0.1 so the downloaded atlas can be opened in the WebView the same
 * way it runs on the site (modules, relative paths, no file:// restrictions). Loopback only.
 */
final class AtlasServer {

    private static final String TAG = "MYE_ATLAS_SRV";
    private static ServerSocket socket;
    private static Thread thread;
    private static int port = 8791;
    private static File root;

    private AtlasServer() { }

    static synchronized String start(File rootDir) {
        root = rootDir;
        if (socket != null && !socket.isClosed()) return "http://127.0.0.1:" + port + "/";
        try {
            socket = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
            port = socket.getLocalPort();
        } catch (IOException e) {
            Log.w(TAG, "bind: " + e);
            return null;
        }
        thread = new Thread(new Runnable() {
            @Override public void run() {
                while (socket != null && !socket.isClosed()) {
                    try {
                        final Socket s = socket.accept();
                        new Thread(new Runnable() {
                            @Override public void run() { serve(s); }
                        }, "mye-atlas-req").start();
                    } catch (Throwable t) {
                        break;
                    }
                }
            }
        }, "mye-atlas-server");
        thread.setDaemon(true);
        thread.start();
        return "http://127.0.0.1:" + port + "/";
    }

    static synchronized void stop() {
        try { if (socket != null) socket.close(); } catch (Throwable ignored) { }
        socket = null;
        thread = null;
    }

    private static void serve(Socket s) {
        try {
            java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(s.getInputStream(), "UTF-8"));
            String line = in.readLine();
            if (line == null) { s.close(); return; }
            String path = line.split(" ").length > 1 ? line.split(" ")[1] : "/";
            while ((line = in.readLine()) != null && line.length() > 0) { }
            int q = path.indexOf('?');
            if (q >= 0) path = path.substring(0, q);
            if (path.endsWith("/")) path = path + "index.html";
            File f = new File(root, path);
            if (!f.getCanonicalPath().startsWith(root.getCanonicalPath())) {
                write(s, "403 Forbidden", "text/plain", "no".getBytes("UTF-8"));
                return;
            }
            if (!f.exists() || f.isDirectory()) {
                write(s, "404 Not Found", "text/plain", "missing".getBytes("UTF-8"));
                return;
            }
            byte[] data = new byte[(int) f.length()];
            FileInputStream fin = new FileInputStream(f);
            int read = 0;
            while (read < data.length) {
                int r = fin.read(data, read, data.length - read);
                if (r <= 0) break;
                read += r;
            }
            fin.close();
            write(s, "200 OK", mime(f.getName()), data);
        } catch (Throwable t) {
            Log.w(TAG, "serve: " + t);
            try { s.close(); } catch (Throwable ignored) { }
        }
    }

    private static void write(Socket s, String status, String type, byte[] body) throws IOException {
        OutputStream out = s.getOutputStream();
        StringBuilder head = new StringBuilder();
        head.append("HTTP/1.1 ").append(status).append("\r\n");
        head.append("Content-Type: ").append(type).append("\r\n");
        head.append("Content-Length: ").append(body.length).append("\r\n");
        head.append("Cache-Control: max-age=86400\r\n");
        head.append("Connection: close\r\n\r\n");
        out.write(head.toString().getBytes("UTF-8"));
        out.write(body);
        out.flush();
        s.close();
    }

    private static String mime(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".html")) return "text/html; charset=utf-8";
        if (n.endsWith(".js") || n.endsWith(".mjs")) return "text/javascript; charset=utf-8";
        if (n.endsWith(".json")) return "application/json; charset=utf-8";
        if (n.endsWith(".css")) return "text/css; charset=utf-8";
        if (n.endsWith(".wasm")) return "application/wasm";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".webp")) return "image/webp";
        if (n.endsWith(".svg")) return "image/svg+xml";
        if (n.endsWith(".glb")) return "model/gltf-binary";
        if (n.endsWith(".gltf")) return "model/gltf+json";
        if (n.endsWith(".ktx2")) return "image/ktx2";
        if (n.endsWith(".woff2")) return "font/woff2";
        return "application/octet-stream";
    }
}
