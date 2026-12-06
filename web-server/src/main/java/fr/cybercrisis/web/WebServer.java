package fr.cybercrisis.web;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Serveur Web de Cyber Crisis (port 8080) :
 *  - sert les fichiers du dossier frontend (HTML, CSS, JS, images) ;
 *  - ouvre un WebSocket sur /ws/chat qui relaie le chat vers le serveur TCP (port 5000).
 * Aucune dépendance externe. Lancer : classe fr.cybercrisis.web.WebServer (méthode main).
 * Options (-D...) : web.port, tcp.host, tcp.port, frontend.dir
 */
public class WebServer {

    private static final int PORT = Integer.getInteger("web.port", 8080);
    private static final String TCP_HOST = System.getProperty("tcp.host", "localhost");
    private static final int TCP_PORT = Integer.getInteger("tcp.port", 5000);
    private static final String GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";

    public static void main(String[] args) throws IOException {
        Path root = findFrontend();
        ExecutorService pool = Executors.newCachedThreadPool();
        try (ServerSocket server = new ServerSocket(PORT)) {
            System.out.println("Cyber Crisis - Serveur Web");
            System.out.println("Interface : http://localhost:" + PORT + "  (dossier : " + root + ")");
            System.out.println("Chat      : ws://localhost:" + PORT + "/ws/chat  ->  TCP " + TCP_HOST + ":" + TCP_PORT);
            while (true) {
                Socket socket = server.accept();
                pool.execute(() -> handle(socket, root));
            }
        }
    }

    private static Path findFrontend() {
        String[] candidates = {System.getProperty("frontend.dir", ""), "frontend", "../frontend", "DAR/frontend"};
        for (String c : candidates) {
            if (c.isEmpty()) { continue; }
            Path p = Paths.get(c).toAbsolutePath().normalize();
            if (Files.isRegularFile(p.resolve("index.html"))) { return p; }
        }
        throw new IllegalStateException("Dossier frontend introuvable. Lancez depuis la racine du projet "
                + "ou ajoutez -Dfrontend.dir=CHEMIN");
    }

    private static void handle(Socket socket, Path root) {
        try (Socket s = socket) {
            s.setSoTimeout(10_000);
            InputStream in = s.getInputStream();
            OutputStream out = new BufferedOutputStream(s.getOutputStream());

            String requestLine = readLine(in);
            if (requestLine == null || requestLine.isEmpty()) { return; }
            Map<String, String> headers = new HashMap<>();
            String line;
            int count = 0;
            while ((line = readLine(in)) != null && !line.isEmpty() && count++ < 60) {
                int i = line.indexOf(':');
                if (i > 0) { headers.put(line.substring(0, i).trim().toLowerCase(), line.substring(i + 1).trim()); }
            }
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) { respond(out, 400, "text/plain", "Requête invalide".getBytes(StandardCharsets.UTF_8)); return; }
            String path = parts[1];
            int q = path.indexOf('?');
            if (q >= 0) { path = path.substring(0, q); }

            boolean isWs = "websocket".equalsIgnoreCase(headers.getOrDefault("upgrade", ""));
            if (isWs && path.equals("/ws/chat")) { upgradeToChat(s, in, out, headers); return; }
            if (!parts[0].equals("GET")) { respond(out, 405, "text/plain", "Méthode non autorisée".getBytes(StandardCharsets.UTF_8)); return; }
            serveFile(out, root, path);
        } catch (Exception e) {
            // connexion fermée par le client ou requête incorrecte : on ignore
        }
    }

    private static void upgradeToChat(Socket s, InputStream in, OutputStream out, Map<String, String> h) throws Exception {
        String key = h.get("sec-websocket-key");
        if (key == null || !"13".equals(h.get("sec-websocket-version"))) {
            respond(out, 400, "text/plain", "WebSocket invalide".getBytes(StandardCharsets.UTF_8));
            return;
        }
        String origin = h.get("origin"); // refuse les pages d'un autre site (détournement de WebSocket)
        if (origin != null) {
            String host = origin.replaceFirst("^[a-z]+://", "");
            if (!host.equalsIgnoreCase(h.getOrDefault("host", ""))) {
                respond(out, 403, "text/plain", "Origine refusée".getBytes(StandardCharsets.UTF_8));
                return;
            }
        }
        String accept = Base64.getEncoder().encodeToString(
                MessageDigest.getInstance("SHA-1").digest((key + GUID).getBytes(StandardCharsets.ISO_8859_1)));
        out.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                + "Sec-WebSocket-Accept: " + accept + "\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
        out.flush();
        s.setSoTimeout(0); // connexion longue durée
        new ChatBridge(new WebSocketConnection(in, out), TCP_HOST, TCP_PORT).run();
    }

    private static void serveFile(OutputStream out, Path root, String rawPath) throws IOException {
        String path = URLDecoder.decode(rawPath.replace("+", "%2B"), StandardCharsets.UTF_8);
        if (path.equals("/")) { path = "/index.html"; }
        Path file = root.resolve(path.substring(1)).normalize();
        if (!file.startsWith(root)) { respond(out, 403, "text/plain", "Interdit".getBytes(StandardCharsets.UTF_8)); return; }
        if (!Files.isRegularFile(file)) { respond(out, 404, "text/plain", "Page introuvable".getBytes(StandardCharsets.UTF_8)); return; }
        respond(out, 200, contentType(file.getFileName().toString()), Files.readAllBytes(file));
    }

    private static String contentType(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".html")) return "text/html; charset=utf-8";
        if (n.endsWith(".css")) return "text/css; charset=utf-8";
        if (n.endsWith(".js")) return "text/javascript; charset=utf-8";
        if (n.endsWith(".json")) return "application/json; charset=utf-8";
        if (n.endsWith(".svg")) return "image/svg+xml";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".webp")) return "image/webp";
        if (n.endsWith(".ico")) return "image/x-icon";
        if (n.endsWith(".woff2")) return "font/woff2";
        return "application/octet-stream";
    }

    private static void respond(OutputStream out, int status, String type, byte[] body) throws IOException {
        String reason = status == 200 ? "OK" : status == 400 ? "Bad Request" : status == 403 ? "Forbidden"
                : status == 404 ? "Not Found" : "Method Not Allowed";
        out.write(("HTTP/1.1 " + status + " " + reason + "\r\nContent-Type: " + type + "\r\nContent-Length: " + body.length
                + "\r\nCache-Control: no-cache\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
        out.write(body);
        out.flush();
    }

    /** Lit une ligne d'en-tête HTTP sans mettre en tampon les octets suivants (utile pour le WebSocket). */
    private static String readLine(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.read()) >= 0) {
            if (c == '\n') { break; }
            if (c != '\r') { sb.append((char) c); }
            if (sb.length() > 8192) { throw new IOException("En-tête trop long"); }
        }
        return (c < 0 && sb.length() == 0) ? null : sb.toString();
    }
}
