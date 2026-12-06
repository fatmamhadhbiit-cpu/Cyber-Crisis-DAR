
package fr.cybercrisis.shared.model;

import java.io.Serializable;
import java.util.List;

// DTO représentant une salle de jeu.
public class RoomDTO implements Serializable {

    // Identifiant utilisé pour la sérialisation.
    private static final long serialVersionUID = 2L;

    // Informations principales de la salle.
    private String roomCode;
    private String hostPlayerId;
    private List<PlayerDTO> players;
    private boolean started;

    // Constructeur permettant de créer une salle.
    public RoomDTO(String roomCode, String hostPlayerId,
                   List<PlayerDTO> players, boolean started) {
        this.roomCode = roomCode;
        this.hostPlayerId = hostPlayerId;
        this.players = players;
        this.started = started;
    }

    // Retourne le code de la salle.
    public String getRoomCode() {
        return roomCode;
    }

    // Modifie le code de la salle.
    public void setRoomCode(String roomCode) {
        this.roomCode = roomCode;
    }

    // Retourne l'identifiant de l'hôte.
    public String getHostPlayerId() {
        return hostPlayerId;
    }

    // Modifie l'identifiant de l'hôte.
    public void setHostPlayerId(String hostPlayerId) {
        this.hostPlayerId = hostPlayerId;
    }

    // Retourne la liste des joueurs.
    public List<PlayerDTO> getPlayers() {
        return players;
    }

    // Modifie la liste des joueurs.
    public void setPlayers(List<PlayerDTO> players) {
        this.players = players;
    }

    // Vérifie si la partie a commencé.
    public boolean isStarted() {
        return started;
    }

    // Modifie l'état de démarrage de la partie.
    public void setStarted(boolean started) {
        this.started = started;
    }
}
