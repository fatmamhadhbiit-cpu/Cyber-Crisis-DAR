package fr.cybercrisis.shared.model;

import fr.cybercrisis.shared.enums.PlayerRole;
import java.io.Serializable;

// DTO représentant les informations d'un joueur.
public class PlayerDTO implements Serializable {

    // Identifiant utilisé pour la sérialisation.
    private static final long serialVersionUID = 1L;

    // Informations principales du joueur.
    private String playerId;
    private String pseudo;
    private PlayerRole role;
    private int individualScore;
    private boolean connected;

    // Constructeur permettant d'initialiser un joueur.
    public PlayerDTO(String playerId, String pseudo, PlayerRole role,
                     int individualScore, boolean connected) {
        this.playerId = playerId;
        this.pseudo = pseudo;
        this.role = role;
        this.individualScore = individualScore;
        this.connected = connected;
    }

    // Retourne l'identifiant du joueur.
    public String getPlayerId() {
        return playerId;
    }

    // Modifie l'identifiant du joueur.
    public void setPlayerId(String playerId) {
        this.playerId = playerId;
    }

    // Retourne le pseudo du joueur.
    public String getPseudo() {
        return pseudo;
    }

    // Modifie le pseudo du joueur.
    public void setPseudo(String pseudo) {
        this.pseudo = pseudo;
    }

    // Retourne le rôle du joueur.
    public PlayerRole getRole() {
        return role;
    }

    // Modifie le rôle du joueur.
    public void setRole(PlayerRole role) {
        this.role = role;
    }

    // Retourne le score individuel.
    public int getIndividualScore() {
        return individualScore;
    }

    // Modifie le score individuel.
    public void setIndividualScore(int individualScore) {
        this.individualScore = individualScore;
    }

    // Vérifie si le joueur est connecté.
    public boolean isConnected() {
        return connected;
    }

    // Modifie l'état de connexion du joueur.
    public void setConnected(boolean connected) {
        this.connected = connected;
    }
}
