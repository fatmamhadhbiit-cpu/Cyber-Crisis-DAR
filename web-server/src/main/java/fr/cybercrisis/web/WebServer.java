package fr.cybercrisis.web;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import fr.cybercrisis.shared.model.CapacityResultDTO;
import fr.cybercrisis.shared.model.FinalReportDTO;
import fr.cybercrisis.shared.model.PlayerDTO;
import fr.cybercrisis.shared.model.PlayerViewDTO;
import fr.cybercrisis.shared.model.RoomDTO;
import fr.cybercrisis.shared.model.VoteDTO;
import fr.cybercrisis.shared.remote.GameServiceRemote;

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
import java.rmi.ConnectException;
import java.rmi.ConnectIOException;
import java.rmi.Naming;
import java.rmi.NoSuchObjectException;
import java.rmi.NotBoundException;
import java.rmi.UnmarshalException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/**
 * Serveur Web : sert le frontend, expose l'API REST (HTTP -> RMI) et relaie le
 * chat (WebSocket -> TCP). Il ne contient AUCUNE règle de jeu : il traduit.
 */
public class WebServer {

    private static final int PORT =
            Integer.getInteger("web.port", 8080);

    private static final String TCP_HOST =
            System.getProperty("tcp.host", "localhost");

    private static final int TCP_PORT =
            Integer.getInteger("tcp.port", 5000);

    private static final String RMI_HOST =
            System.getProperty("rmi.host", "localhost");

    private static final int RMI_PORT =
            Integer.getInteger("rmi.port", 1099);

    private static final String GUID =
            "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";

    private static final Pattern PSEUDO =
            Pattern.compile("[\\p{L}0-9_\\- ]{2,20}");

    private static final Pattern CODE =
            Pattern.compile("[A-Z0-9]{6}");

    private static final Gson gson = new Gson();

    // Les vues contiennent des champs null (allowed, myVote...) que le navigateur attend.
    private static final Gson viewGson = new GsonBuilder().serializeNulls().create();

    // Association joueur -> salle (le navigateur ne connaît que son playerId).
    private static final Map<String, String> playerRooms =
            new ConcurrentHashMap<>();

    private static GameServiceRemote rmiService;

    /** Erreur renvoyée au navigateur avec un code HTTP et un message en français. */
    private static class ApiException extends Exception {
        final int status;

        ApiException(int status, String message) {
            super(message);
            this.status = status;
        }
    }

    // Connexion au serveur RMI : paresseuse, pour pouvoir démarrer avant lui.
    private static synchronized GameServiceRemote rmi() throws ApiException {

        if (rmiService == null) {
            try {
                rmiService = (GameServiceRemote) Naming.lookup(
                        "rmi://" + RMI_HOST + ":" + RMI_PORT + "/CyberCrisisService");
                System.out.println("Connexion au serveur RMI réussie.");
            } catch (NotBoundException | java.net.MalformedURLException | java.rmi.RemoteException e) {
                throw new ApiException(503,
                        "Serveur de jeu indisponible : démarrez le serveur RMI.");
            }
        }

        return rmiService;
    }

    private static synchronized void resetRmi() {
        rmiService = null;
    }

    public static void main(String[] args) throws IOException {

        try {
            rmi();
        } catch (ApiException e) {
            System.err.println("ATTENTION : " + e.getMessage()
                    + " (nouvel essai à chaque requête)");
        }

        Path root = findFrontend();

        ExecutorService pool = Executors.newCachedThreadPool();

        try (ServerSocket server = new ServerSocket(PORT)) {

            System.out.println("Cyber Crisis - Serveur Web");
            System.out.println("Interface : http://localhost:" + PORT);
            System.out.println("Chat : ws://localhost:" + PORT + "/ws/chat");

            while (true) {
                Socket socket = server.accept();
                pool.execute(() -> handle(socket, root));
            }
        }
    }

    private static Path findFrontend() {

        String[] candidates = {
                System.getProperty("frontend.dir", ""),
                "frontend",
                "../frontend",
                "DAR/frontend"
        };

        for (String c : candidates) {
            if (c.isEmpty()) continue;

            Path p = Paths.get(c).toAbsolutePath().normalize();

            if (Files.isRegularFile(p.resolve("index.html"))) {
                return p;
            }
        }

        throw new IllegalStateException("Dossier frontend introuvable.");
    }

    private static void handle(Socket socket, Path root) {

        try (Socket s = socket) {

            s.setSoTimeout(10000);

            InputStream in = s.getInputStream();
            OutputStream out = new BufferedOutputStream(s.getOutputStream());

            String requestLine = readLine(in);

            if (requestLine == null || requestLine.isEmpty()) return;

            Map<String, String> headers = new HashMap<>();

            String line;
            int count = 0;

            while ((line = readLine(in)) != null &&
                    !line.isEmpty() && count++ < 60) {

                int i = line.indexOf(':');

                if (i > 0) {
                    headers.put(
                            line.substring(0, i).trim().toLowerCase(),
                            line.substring(i + 1).trim()
                    );
                }
            }

            String[] parts = requestLine.split(" ");

            if (parts.length < 2) {
                sendJson(out, 400, error("Requête invalide"));
                return;
            }

            String method = parts[0];
            String path = parts[1];

            int q = path.indexOf('?');

            String query = "";

            if (q >= 0) {
                query = path.substring(q + 1);
                path = path.substring(0, q);
            }

            boolean isWs =
                    "websocket".equalsIgnoreCase(
                            headers.getOrDefault("upgrade", "")
                    );

            if (isWs && path.equals("/ws/chat")) {
                upgradeToChat(s, in, out, headers);
                return;
            }

            int contentLength = Integer.parseInt(
                    headers.getOrDefault("content-length", "0")
            );

            byte[] bodyBytes = new byte[contentLength];

            int offset = 0;

            while (offset < contentLength) {
                int n = in.read(bodyBytes, offset, contentLength - offset);
                if (n < 0) throw new IOException("Corps HTTP incomplet");
                offset += n;
            }

            String body = new String(bodyBytes, StandardCharsets.UTF_8);

            // API REST
            if (path.startsWith("/api/")) {
                handleApi(out, method, path, query, body);
                return;
            }

            // Fichiers frontend
            if (!method.equals("GET")) {
                respond(out, 405, "text/plain",
                        "Méthode non autorisée".getBytes(StandardCharsets.UTF_8));
                return;
            }

            serveFile(out, root, path);

        } catch (Exception e) {
            System.err.println("Erreur HTTP : " + e.getMessage());
        }
    }

    // =====================================================================
    // API REST : HTTP -> RMI
    // =====================================================================

    private static void handleApi(
            OutputStream out,
            String method,
            String path,
            String query,
            String body
    ) throws IOException {

        try {

            JsonObject data = body.isEmpty()
                    ? new JsonObject()
                    : JsonParser.parseString(body).getAsJsonObject();

            sendJson(out, 200, route(method, path, query, data));

        } catch (ApiException e) {

            sendJson(out, e.status, error(e.getMessage()));

        } catch (java.rmi.RemoteException e) {

            Throwable root = rootCause(e);

            // Serveur RMI arrêté : on oublie le stub, la prochaine requête refera le lookup.
            if (e instanceof ConnectException || e instanceof ConnectIOException
                    || e instanceof NoSuchObjectException || e instanceof UnmarshalException
                    || root instanceof java.net.ConnectException) {
                resetRmi();
                sendJson(out, 503, error("Serveur de jeu indisponible : démarrez le serveur RMI."));
                return;
            }

            // Erreur métier lancée par le serveur RMI (message déjà en français).
            String message = root.getMessage() == null ? "Erreur du serveur de jeu." : root.getMessage();
            int status = message.toLowerCase().contains("introuvable") ? 404 : 400;
            sendJson(out, status, error(message));

        } catch (RuntimeException e) {

            sendJson(out, 400, error("Requête invalide."));
        }
    }

    private static JsonObject route(
            String method,
            String path,
            String query,
            JsonObject data
    ) throws ApiException, java.rmi.RemoteException {

        // Créer une salle
        if (method.equals("POST") && path.equals("/api/rooms")) {

            String pseudo = pseudo(data);
            String playerId = UUID.randomUUID().toString();

            RoomDTO room = rmi().createRoom(
                    new PlayerDTO(playerId, pseudo, null, 0, true));

            playerRooms.put(playerId, room.getRoomCode());

            return joined(playerId, room);
        }

        // Rejoindre une salle
        if (method.equals("POST") && path.matches("/api/rooms/[^/]+/join")) {

            String code = code(between(path, "/api/rooms/", "/join"));
            String pseudo = pseudo(data);
            String playerId = UUID.randomUUID().toString();

            RoomDTO room = rmi().joinRoom(
                    code, new PlayerDTO(playerId, pseudo, null, 0, true));

            playerRooms.put(playerId, code);

            return joined(playerId, room);
        }

        // Démarrer la partie (hôte uniquement)
        if (method.equals("POST") && path.matches("/api/rooms/[^/]+/start")) {

            String code = code(between(path, "/api/rooms/", "/start"));
            String playerId = text(data, "playerId");

            RoomDTO room = rmi().getRoomInfo(code);

            if (!room.getHostPlayerId().equals(playerId)) {
                throw new ApiException(403, "Seul l'hôte peut démarrer la partie.");
            }

            rmi().startGame(code);

            return roomJson(rmi().getRoomInfo(code));
        }

        // Quitter une salle
        if (method.equals("POST") && path.matches("/api/rooms/[^/]+/leave")) {

            String code = code(between(path, "/api/rooms/", "/leave"));
            String playerId = text(data, "playerId");

            try {
                rmi().leaveRoom(code, playerId);
            } catch (java.rmi.RemoteException e) {
                // La salle n'existe plus : on a quitté de toute façon.
                if (e instanceof ConnectException || e instanceof ConnectIOException) {
                    throw e;
                }
            }

            playerRooms.remove(playerId);

            JsonObject response = new JsonObject();
            response.addProperty("ok", true);
            response.addProperty("success", true);
            return response;
        }

        // Consulter une salle (le playerId sert de signe de vie)
        if (method.equals("GET") && path.matches("/api/rooms/[^/]+/?")) {

            String code = code(between(path.replaceAll("/$", ""), "/api/rooms/", ""));
            String playerId = param(query, "playerId");

            if (playerId != null && !playerId.isEmpty()) {
                rmi().reconnectPlayer(code, playerId);
            }

            return roomJson(rmi().getRoomInfo(code));
        }

        // État de la partie pour un joueur
        if (method.equals("GET") && path.equals("/api/game/state")) {

            String playerId = param(query, "playerId");

            return viewJson(rmi().getPlayerView(roomOf(playerId), playerId));
        }

        // Voter
        if (method.equals("POST") && path.equals("/api/game/vote")) {

            String playerId = text(data, "playerId");
            String letter = text(data, "optionId");
            String code = roomOf(playerId);

            PlayerViewDTO view = rmi().getPlayerView(code, playerId);

            int index = letter.length() == 1 ? letter.charAt(0) - 'A' : -1;

            if (index < 0 || index >= view.options.size()) {
                throw new ApiException(400, "Option invalide.");
            }

            VoteDTO vote = new VoteDTO(
                    UUID.randomUUID().toString(),
                    playerId,
                    code,
                    view.round,
                    view.options.get(index).id,
                    System.currentTimeMillis()
            );

            rmi().submitVote(code, vote);

            JsonObject response = new JsonObject();
            response.addProperty("ok", true);
            return response;
        }

        // Capacité spéciale
        if (method.equals("POST") && path.equals("/api/game/capacity")) {

            String playerId = text(data, "playerId");

            CapacityResultDTO r = rmi().useCapacity(roomOf(playerId), playerId);

            JsonObject response = new JsonObject();
            response.addProperty("message", r.message);
            response.addProperty("resetVote", r.resetVote);
            return response;
        }

        // Résultats finaux
        if (method.equals("GET") && path.equals("/api/game/results")) {

            String playerId = param(query, "playerId");

            FinalReportDTO report = rmi().getFinalReport(roomOf(playerId));

            return gson.toJsonTree(report).getAsJsonObject();
        }

        // Retrouver sa place après une coupure ou un rafraîchissement
        if (method.equals("POST") && path.equals("/api/reconnect")) {

            String playerId = text(data, "playerId");

            return viewJson(rmi().getPlayerView(roomOf(playerId), playerId));
        }

        throw new ApiException(404, "Route inconnue.");
    }

    // ---------------------------------------------------------------------
    // Conversion RMI -> JSON attendu par le navigateur (voir frontend/README.md)
    // ---------------------------------------------------------------------

    private static JsonObject joined(String playerId, RoomDTO room) {

        JsonObject result = new JsonObject();
        result.addProperty("playerId", playerId);
        result.add("room", roomJson(room));
        result.addProperty("isSpectator", false);
        return result;
    }

    private static JsonObject roomJson(RoomDTO room) {

        JsonObject j = new JsonObject();
        j.addProperty("code", room.getRoomCode());
        j.addProperty("hostId", room.getHostPlayerId());
        j.addProperty("started", room.isStarted());
        j.addProperty("maxPlayers", 4);

        JsonArray players = new JsonArray();

        for (PlayerDTO p : room.getPlayers()) {
            JsonObject o = new JsonObject();
            o.addProperty("id", p.getPlayerId());
            o.addProperty("pseudo", p.getPseudo());
            o.addProperty("connected", p.isConnected());
            players.add(o);
        }

        j.add("players", players);
        j.add("spectators", new JsonArray());
        j.addProperty("spectatorCount", 0);
        return j;
    }

    // Le navigateur affiche les options sous forme de lettres A, B, C.
    private static JsonObject viewJson(PlayerViewDTO v) {

        List<String> ids = new java.util.ArrayList<>();
        for (PlayerViewDTO.OptionView o : v.options) {
            ids.add(o.id);
        }

        JsonObject j = viewGson.toJsonTree(v).getAsJsonObject();

        JsonArray options = j.getAsJsonArray("options");
        for (int i = 0; i < options.size(); i++) {
            options.get(i).getAsJsonObject().addProperty("id", letter(i));
        }

        if (v.allowed != null) {
            JsonArray allowed = new JsonArray();
            for (String id : v.allowed) {
                allowed.add(letter(ids.indexOf(id)));
            }
            j.add("allowed", allowed);
        }

        if (v.myVote != null) {
            j.addProperty("myVote", letter(ids.indexOf(v.myVote)));
        }

        if (v.lastOutcome != null) {
            j.getAsJsonObject("lastOutcome")
                    .addProperty("optionId", letter(ids.indexOf(v.lastOutcome.optionId)));
        }

        return j;
    }

    private static String letter(int index) {
        return String.valueOf((char) ('A' + Math.max(index, 0)));
    }

    // ---------------------------------------------------------------------
    // Validation des entrées : on ne fait jamais confiance au navigateur
    // ---------------------------------------------------------------------

    private static String roomOf(String playerId) throws ApiException {

        String code = playerId == null ? null : playerRooms.get(playerId);

        if (code == null) {
            throw new ApiException(404, "Joueur inconnu : revenez à l'accueil.");
        }

        return code;
    }

    private static String text(JsonObject data, String key) throws ApiException {

        if (!data.has(key) || data.get(key).isJsonNull()) {
            throw new ApiException(400, "Champ manquant : " + key + ".");
        }

        return data.get(key).getAsString().trim();
    }

    private static String pseudo(JsonObject data) throws ApiException {

        String pseudo = text(data, "pseudo");

        if (!PSEUDO.matcher(pseudo).matches()) {
            throw new ApiException(400,
                    "Pseudo invalide : 2 à 20 caractères (lettres, chiffres, - et _).");
        }

        return pseudo;
    }

    private static String code(String raw) throws ApiException {

        String code = raw == null ? "" : raw.trim().toUpperCase();

        if (!CODE.matcher(code).matches()) {
            throw new ApiException(400, "Code invalide : 6 caractères (lettres et chiffres).");
        }

        return code;
    }

    private static String between(String path, String prefix, String suffix) {
        return path.substring(prefix.length(), path.length() - suffix.length());
    }

    private static String param(String query, String name) {

        for (String pair : query.split("&")) {
            int i = pair.indexOf('=');

            if (i > 0 && pair.substring(0, i).equals(name)) {
                return URLDecoder.decode(pair.substring(i + 1), StandardCharsets.UTF_8);
            }
        }

        return null;
    }

    private static Throwable rootCause(Throwable t) {

        while (t.getCause() != null && t.getCause() != t) {
            t = t.getCause();
        }

        return t;
    }

    private static JsonObject error(String message) {

        JsonObject result = new JsonObject();
        result.addProperty("error", message);
        return result;
    }

    private static void sendJson(
            OutputStream out,
            int status,
            JsonObject data
    ) throws IOException {

        respond(
                out,
                status,
                "application/json; charset=utf-8",
                viewGson.toJson(data).getBytes(StandardCharsets.UTF_8)
        );
    }

    private static void upgradeToChat(
            Socket s,
            InputStream in,
            OutputStream out,
            Map<String, String> h
    ) throws Exception {

        String key = h.get("sec-websocket-key");

        if (key == null ||
                !"13".equals(h.get("sec-websocket-version"))) {

            respond(out, 400, "text/plain",
                    "WebSocket invalide".getBytes(StandardCharsets.UTF_8));
            return;
        }

        String origin = h.get("origin");

        if (origin != null) {

            String host = origin.replaceFirst("^[a-z]+://", "");

            if (!host.equalsIgnoreCase(h.getOrDefault("host", ""))) {
                respond(out, 403, "text/plain",
                        "Origine refusée".getBytes(StandardCharsets.UTF_8));
                return;
            }
        }

        String accept = Base64.getEncoder().encodeToString(
                MessageDigest.getInstance("SHA-1").digest(
                        (key + GUID).getBytes(StandardCharsets.ISO_8859_1)
                )
        );

        out.write((
                "HTTP/1.1 101 Switching Protocols\r\n" +
                        "Upgrade: websocket\r\n" +
                        "Connection: Upgrade\r\n" +
                        "Sec-WebSocket-Accept: " + accept + "\r\n\r\n"
        ).getBytes(StandardCharsets.ISO_8859_1));

        out.flush();

        s.setSoTimeout(0);

        new ChatBridge(
                new WebSocketConnection(in, out),
                TCP_HOST,
                TCP_PORT,
                new ChatBridge.Hooks() {

                    // Le joueur appartient-il vraiment à cette salle ? (vérifié auprès de RMI)
                    @Override
                    public boolean isMember(String room, String pseudo) throws Exception {
                        for (PlayerDTO p : rmi().getRoomInfo(room).getPlayers()) {
                            if (p.getPseudo().equalsIgnoreCase(pseudo)) {
                                return true;
                            }
                        }
                        return false;
                    }

                    // Un message écrit compte dans le score de participation.
                    @Override
                    public void onChat(String room, String pseudo) {
                        try {
                            rmi().recordChatMessage(room, pseudo);
                        } catch (Exception ignored) {
                            // le chat continue même si RMI ne répond pas
                        }
                    }
                }
        ).run();
    }

    private static void serveFile(
            OutputStream out,
            Path root,
            String rawPath
    ) throws IOException {

        String path = URLDecoder.decode(
                rawPath.replace("+", "%2B"),
                StandardCharsets.UTF_8
        );

        if (path.equals("/")) path = "/index.html";

        Path file = root.resolve(path.substring(1)).normalize();

        if (!file.startsWith(root)) {
            respond(out, 403, "text/plain",
                    "Interdit".getBytes(StandardCharsets.UTF_8));
            return;
        }

        if (!Files.isRegularFile(file)) {
            respond(out, 404, "text/plain",
                    "Page introuvable".getBytes(StandardCharsets.UTF_8));
            return;
        }

        respond(out, 200, contentType(file.getFileName().toString()),
                Files.readAllBytes(file));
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

    private static void respond(
            OutputStream out,
            int status,
            String type,
            byte[] body
    ) throws IOException {

        String reason;

        switch (status) {
            case 200: reason = "OK"; break;
            case 400: reason = "Bad Request"; break;
            case 403: reason = "Forbidden"; break;
            case 404: reason = "Not Found"; break;
            case 405: reason = "Method Not Allowed"; break;
            case 501: reason = "Not Implemented"; break;
            case 503: reason = "Service Unavailable"; break;
            default: reason = "Internal Server Error";
        }

        out.write((
                "HTTP/1.1 " + status + " " + reason + "\r\n" +
                        "Content-Type: " + type + "\r\n" +
                        "Content-Length: " + body.length + "\r\n" +
                        "Cache-Control: no-cache\r\n" +
                        "Connection: close\r\n\r\n"
        ).getBytes(StandardCharsets.ISO_8859_1));

        out.write(body);
        out.flush();
    }

    private static String readLine(InputStream in) throws IOException {

        StringBuilder sb = new StringBuilder();

        int c;

        while ((c = in.read()) >= 0) {

            if (c == '\n') break;

            if (c != '\r') sb.append((char) c);

            if (sb.length() > 8192) {
                throw new IOException("En-tête trop long");
            }
        }

        return (c < 0 && sb.length() == 0) ? null : sb.toString();
    }
}