package fr.cybercrisis.web;

import java.util.HashMap;
import java.util.Map;

/**
 * Lecture / écriture minimale de JSON "plat" (un objet avec des valeurs simples).
 * Suffit pour les messages du chat. Pourra être remplacé par Gson plus tard.
 */
final class MiniJson {

    private MiniJson() { }

    /** Lit un objet JSON plat. Toutes les valeurs sont renvoyées sous forme de texte. */
    static Map<String, String> parse(String json) {
        Map<String, String> map = new HashMap<>();
        int[] p = {0};
        skip(json, p);
        expect(json, p, '{');
        skip(json, p);
        if (peek(json, p) == '}') { return map; }
        while (true) {
            skip(json, p);
            String key = readString(json, p);
            skip(json, p);
            expect(json, p, ':');
            skip(json, p);
            String value;
            if (peek(json, p) == '"') {
                value = readString(json, p);
            } else {
                int start = p[0];
                while (p[0] < json.length() && ",}".indexOf(json.charAt(p[0])) < 0) { p[0]++; }
                value = json.substring(start, p[0]).trim();
            }
            map.put(key, value);
            skip(json, p);
            char c = next(json, p);
            if (c == '}') { return map; }
            if (c != ',') { throw new IllegalArgumentException("JSON invalide"); }
        }
    }

    /** Échappe un texte pour l'écrire entre guillemets dans du JSON. */
    static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20 || c == '\u2028' || c == '\u2029') { sb.append(String.format("\\u%04x", (int) c)); }
                    else { sb.append(c); }
            }
        }
        return sb.append('"').toString();
    }

    private static char peek(String s, int[] p) {
        if (p[0] >= s.length()) { throw new IllegalArgumentException("JSON incomplet"); }
        return s.charAt(p[0]);
    }

    private static char next(String s, int[] p) { char c = peek(s, p); p[0]++; return c; }

    private static void expect(String s, int[] p, char c) {
        if (next(s, p) != c) { throw new IllegalArgumentException("JSON invalide : '" + c + "' attendu"); }
    }

    private static void skip(String s, int[] p) {
        while (p[0] < s.length() && Character.isWhitespace(s.charAt(p[0]))) { p[0]++; }
    }

    private static String readString(String s, int[] p) {
        expect(s, p, '"');
        StringBuilder sb = new StringBuilder();
        while (true) {
            char c = next(s, p);
            if (c == '"') { return sb.toString(); }
            if (c != '\\') { sb.append(c); continue; }
            char e = next(s, p);
            switch (e) {
                case 'n': sb.append('\n'); break;
                case 'r': sb.append('\r'); break;
                case 't': sb.append('\t'); break;
                case 'b': sb.append('\b'); break;
                case 'f': sb.append('\f'); break;
                case 'u':
                    if (p[0] + 4 > s.length()) { throw new IllegalArgumentException("JSON incomplet"); }
                    sb.append((char) Integer.parseInt(s.substring(p[0], p[0] + 4), 16));
                    p[0] += 4;
                    break;
                default: sb.append(e); // \" \\ \/
            }
        }
    }
}
