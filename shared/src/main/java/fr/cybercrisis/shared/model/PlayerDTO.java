package fr.cybercrisis.shared.model;

import fr.cybercrisis.shared.enums.PlayerRole;

import java.io.Serializable;


public class PlayerDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String playerId;
    private String pseudo;
    private PlayerRole  role;
    private int individualScore;
    private boolean connected;

    // Constructeur
    public PlayerDTO(String playerId, String pseudo, PlayerRole role,
                     int individualScore, boolean connected) {

        this.playerId = playerId;
        this.pseudo = pseudo;
        this.role = role;
        this.individualScore = individualScore;
        this.connected = connected;
    }

    // Getters et Setters
    public String getPlayerId() {
        return playerId;
    }

    public void setPlayerId(String playerId) {
        this.playerId = playerId;
    }

    public String getPseudo() {
        return pseudo;
    }

    public void setPseudo(String pseudo) {
        this.pseudo = pseudo;
    }

    public PlayerRole  getRole() {
        return role;
    }

    public void setRole(PlayerRole  role) {
        this.role = role;
    }

    public int getIndividualScore() {
        return individualScore;
    }

    public void setIndividualScore(int individualScore) {
        this.individualScore = individualScore;
    }

    public boolean isConnected() {
        return connected;
    }

    public void setConnected(boolean connected) {
        this.connected = connected;
    }
}
