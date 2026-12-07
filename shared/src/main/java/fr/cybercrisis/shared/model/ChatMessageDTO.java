package fr.cybercrisis.shared.model;

import java.io.Serializable;

public class ChatMessageDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String senderId;
    private String senderPseudo;
    private String message;
    private long timestamp;

    public ChatMessageDTO(String senderId, String senderPseudo,
                          String message, long timestamp) {
        this.senderId = senderId;
        this.senderPseudo = senderPseudo;
        this.message = message;
        this.timestamp = timestamp;
    }

    public String getSenderId() {
        return senderId;
    }

    public void setSenderId(String senderId) {
        this.senderId = senderId;
    }

    public String getSenderPseudo() {
        return senderPseudo;
    }

    public void setSenderPseudo(String senderPseudo) {
        this.senderPseudo = senderPseudo;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
}
