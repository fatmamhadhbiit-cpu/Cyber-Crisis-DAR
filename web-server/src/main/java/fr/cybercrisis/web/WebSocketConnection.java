package fr.cybercrisis.web;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Une connexion WebSocket (RFC 6455) : lecture et écriture de messages texte.
 * Gère les fragments, les ping/pong et la fermeture.
 */
final class WebSocketConnection {

    private static final int MAX_PAYLOAD = 64 * 1024;

    private final DataInputStream in;
    private final OutputStream out;
    private volatile boolean closed;

    WebSocketConnection(InputStream in, OutputStream out) {
        this.in = new DataInputStream(in);
        this.out = out;
    }

    /** Attend le prochain message texte. Renvoie null si la connexion est fermée. */
    String readText() throws IOException {
        ByteArrayOutputStream fragments = null;
        while (true) {
            int b0 = in.read();
            int b1 = in.read();
            if (b0 < 0 || b1 < 0) { return null; }
            boolean fin = (b0 & 0x80) != 0;
            int opcode = b0 & 0x0F;
            boolean masked = (b1 & 0x80) != 0;
            long len = b1 & 0x7F;
            if (len == 126) { len = in.readUnsignedShort(); }
            else if (len == 127) { len = in.readLong(); }
            if (!masked) { close(1002); return null; }            // un client doit toujours masquer
            if (len < 0 || len > MAX_PAYLOAD) { close(1009); return null; } // message trop gros
            byte[] mask = new byte[4];
            in.readFully(mask);
            byte[] data = new byte[(int) len];
            in.readFully(data);
            for (int i = 0; i < data.length; i++) { data[i] ^= mask[i & 3]; }

            switch (opcode) {
                case 0x8: close(1000); return null;                       // fermeture
                case 0x9: sendFrame(0xA, data); break;                    // ping -> pong
                case 0xA: break;                                          // pong : ignoré
                case 0x1: case 0x0:                                       // texte / suite
                    if (opcode == 0x1) { fragments = new ByteArrayOutputStream(); }
                    if (fragments == null) { close(1002); return null; }
                    fragments.write(data);
                    if (fragments.size() > MAX_PAYLOAD) { close(1009); return null; }
                    if (fin) { return new String(fragments.toByteArray(), StandardCharsets.UTF_8); }
                    break;
                default: close(1003); return null;                        // type non géré (binaire...)
            }
        }
    }

    void sendText(String text) throws IOException {
        sendFrame(0x1, text.getBytes(StandardCharsets.UTF_8));
    }

    private void sendFrame(int opcode, byte[] payload) throws IOException {
        synchronized (out) { // plusieurs threads peuvent écrire : on sérialise
            if (closed && opcode != 0x8) { return; }
            out.write(0x80 | opcode);
            if (payload.length < 126) { out.write(payload.length); }
            else if (payload.length < 65536) { out.write(126); out.write(payload.length >> 8); out.write(payload.length); }
            else { throw new IOException("Message trop long"); }
            out.write(payload);
            out.flush();
        }
    }

    void close(int code) {
        try {
            if (!closed) { sendFrame(0x8, new byte[]{(byte) (code >> 8), (byte) code}); }
        } catch (IOException ignored) {
            // déjà fermé
        } finally {
            closed = true;
        }
    }

    boolean isClosed() { return closed; }
}
