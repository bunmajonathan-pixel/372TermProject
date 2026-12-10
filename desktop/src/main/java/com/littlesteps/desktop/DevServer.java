package com.littlesteps.desktop;

import com.littlesteps.core.api.ApiRouter;
import com.littlesteps.core.data.Row;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Runs the same UI + service + data layers on a laptop: http://localhost:8080
 *   ./gradlew :desktop:run          (database file: desktop/data/littlesteps.db)
 * The web UI calls POST /api/<method>; the Android app uses a JavaScript bridge instead.
 */
public class DevServer {
    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        Path web = Paths.get(args.length > 1 ? args[1] : "web").toAbsolutePath();
        new File("desktop/data").mkdirs();
        String url = args.length > 2 ? args[2] : "jdbc:sqlite:desktop/data/littlesteps.db";
        ApiRouter api = new ApiRouter(new JdbcDb(url));
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/api/", ex -> {
            String method = ex.getRequestURI().getPath().substring("/api/".length());
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String out = api.call(method, body);
            for (Row n : api.drainNotifications()) System.out.println("[notify " + n.str("recipient_role") + "] " + n.str("title") + " — " + n.str("body") + (n.str("suppressed_reason") != null ? " (suppressed)" : ""));
            send(ex, 200, "application/json; charset=utf-8", out.getBytes(StandardCharsets.UTF_8));
        });
        server.createContext("/", ex -> {
            String p = ex.getRequestURI().getPath();
            if (p.equals("/")) p = "/index.html";
            Path f = web.resolve(p.substring(1)).normalize();
            if (!f.startsWith(web) || !Files.isRegularFile(f)) { send(ex, 404, "text/plain", "not found".getBytes()); return; }
            String type = p.endsWith(".js") ? "text/javascript" : p.endsWith(".css") ? "text/css" : p.endsWith(".html") ? "text/html; charset=utf-8" : "application/octet-stream";
            send(ex, 200, type, Files.readAllBytes(f));
        });
        server.start();
        System.out.println("LittleSteps demo running at http://localhost:" + port);
    }

    private static void send(HttpExchange ex, int code, String type, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(code, body.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(body); }
    }
}
