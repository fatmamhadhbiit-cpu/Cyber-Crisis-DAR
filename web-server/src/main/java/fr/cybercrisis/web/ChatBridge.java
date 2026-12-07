package fr.cybercrisis.web;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Passerelle du chat : navigateur (WebSocket + JSON)  <->  serveur TCP (lignes de texte).
 *
 * Le serveur TCP existant n'est PAS modifié. Il parle ce protocole :
 *   client -> serveur :  JOIN|CODE|pseudo      puis      MSG|texte
 *   serveur -> client :  "pseudo : texte"  /  "pseudo a rejoint la discussion."  /  "Erreur : ..."
 * Cette classe traduit dans les deux sens et valide toutes les entrées du navigateur.
 */
final class ChatBridge {

    private static final Pattern ROOM = Pattern.compile("[A-Z0-9]{6}");
    private static final Pattern PSEUDO = Pattern.compile("[\\p{L}0-9_\\- ]{2,20}");
    private static final int MAX_MESSAGE = 300;

    /** Liens avec le serveur de jeu (RMI), fournis par le serveur Web. */
    interface Hooks {
        boolean isMember(String room, String pseudo) throws Exception;

        void onChat(String room, String pseudo);
    }

    private final WebSocketConnection ws;
    private final String tcpHost;
    private final int tcpPort;
    private final Hooks hooks;

    ChatBridge(WebSocketConnection ws, String tcpHost, int tcpPort, Hooks hooks) {
        this.ws = ws;
        this.tcpHost = tcpHost;
        this.tcpPort = tcpPort;
        this.hooks = hooks;
    }

    void run() throws IOException {
        // 1er message obligatoire : JOIN_CHAT
        String first = ws.readText();
        if (first == null) { return; }
        Map<String, String> join = parseOrNull(first);
        if (join == null || !"JOIN_CHAT".equals(join.get("type"))) { fail("Premier message attendu : JOIN_CHAT"); return; }
        String room = String.valueOf(join.get("roomCode")).trim().toUpperCase();
        String pseudo = String.valueOf(join.get("senderPseudo")).trim();
        if (!ROOM.matcher(room).matches()) { fail("Code de salle invalide"); return; }
        if (!PSEUDO.matcher(pseudo).matches() || pseudo.equalsIgnoreCase("erreur")) { fail("Pseudo invalide"); return; }
        try {
            if (!hooks.isMember(room, pseudo)) { fail("Vous ne faites pas partie de cette salle"); return; }
        } catch (Exception e) {
            fail("Salle introuvable ou serveur de jeu indisponible");
            return;
        }

        Socket tcp = new Socket();
        try {
            tcp.connect(new InetSocketAddress(tcpHost, tcpPort), 3000);
        } catch (IOException e) {
            fail("Serveur de chat indisponible : démarrez le serveur TCP");
            return;
        }
        try (Socket socket = tcp) {
            PrintWriter toTcp = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
            BufferedReader fromTcp = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            toTcp.println("JOIN|" + room + "|" + pseudo);

            // Thread : serveur TCP -> navigateur
            Thread reader = new Thread(() -> {
                try {
                    String line;
                    while ((line = fromTcp.readLine()) != null) {
                        String json = toJson(line, room);
                        if (json != null) { ws.sendText(json); }
                    }
                } catch (IOException ignored) {
                    // connexion coupée
                } finally {
                    ws.close(1001);
                }
            }, "tcp-to-ws-" + pseudo);
            reader.setDaemon(true);
            reader.start();

            // Boucle : navigateur -> serveur TCP
            String text;
            while ((text = ws.readText()) != null) {
                Map<String, String> m = parseOrNull(text);
                if (m == null) { continue; }
                String type = m.get("type");
                if ("LEAVE_CHAT".equals(type)) { break; }
                if ("CHAT_MESSAGE".equals(type)) {
                    String content = sanitize(m.get("content"));
                    if (!content.isEmpty()) {
                        toTcp.println("MSG|" + content);
                        hooks.onChat(room, pseudo);
                    }
                }
            }
            toTcp.println("MSG|/quit");
        } finally {
            ws.close(1000);
        }
    }

    /** Un message ne doit jamais contenir de saut de ligne : sinon il pourrait injecter des commandes TCP. */
    static String sanitize(String s) {
        if (s == null) { return ""; }
        String t = s.replaceAll("[\\p{Cntrl}\\u0085\\u2028\\u2029]+", " ").trim();
        return t.length() > MAX_MESSAGE ? t.substring(0, MAX_MESSAGE) : t;
    }

    /** Traduit une ligne du serveur TCP en message JSON pour le navigateur. */
    static String toJson(String line, String room) {
        if (line.startsWith("Bienvenue")) { return null; }
        if (line.startsWith("Erreur : ")) { return json("CHAT_ERROR", room, "", line.substring(9)); }
        int idx = line.indexOf(" : ");
        if (idx > 0) { return json("CHAT_MESSAGE", room, line.substring(0, idx), line.substring(idx + 3)); }
        String joined = " a rejoint la discussion.", left = " a quitté la discussion.";
        if (line.endsWith(joined)) { return json("USER_JOINED", room, line.substring(0, line.length() - joined.length()), ""); }
        if (line.endsWith(left)) { return json("USER_LEFT", room, line.substring(0, line.length() - left.length()), ""); }
        if (line.startsWith("Vous avez rejoint")) { return json("SYSTEM", room, "", "Canal sécurisé ouvert · salle " + room); }
        return json("SYSTEM", room, "", line);
    }

    private static String json(String type, String room, String sender, String content) {
        return "{\"type\":" + MiniJson.quote(type) + ",\"roomCode\":" + MiniJson.quote(room)
                + ",\"senderPseudo\":" + MiniJson.quote(sender) + ",\"content\":" + MiniJson.quote(content)
                + ",\"timestamp\":" + System.currentTimeMillis() + "}";
    }

    private void fail(String message) throws IOException {
        ws.sendText(json("CHAT_ERROR", "", "", message));
        ws.close(1008);
    }

    private static Map<String, String> parseOrNull(String text) {
        try { return MiniJson.parse(text); } catch (RuntimeException e) { return null; }
    }
}