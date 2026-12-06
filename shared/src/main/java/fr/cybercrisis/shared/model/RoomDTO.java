
package fr.cybercrisis.shared.model;

import java.io.Serializable;
import java.util.List;

public class RoomDTO implements Serializable {

    private static final long serialVersionUID = 2L;

    private String roomCode;
    private String hostPlayerId;
    private List<PlayerDTO> players;
    private boolean started;

    // Constructeur
    public RoomDTO(String roomCode, String hostPlayerId,
                   List<PlayerDTO> players, boolean started) {

        this.roomCode = roomCode;
        this.hostPlayerId = hostPlayerId;
        this.players = players;
        this.started = started;
    }

    // Getters et Setters
    public String getRoomCode() {
        return roomCode;
    }

    public void setRoomCode(String roomCode) {
        this.roomCode = roomCode;
    }

    public String getHostPlayerId() {
        return hostPlayerId;
    }

    public void setHostPlayerId(String hostPlayerId) {
        this.hostPlayerId = hostPlayerId;
    }

    public List<PlayerDTO> getPlayers() {
        return players;
    }

    public void setPlayers(List<PlayerDTO> players) {
        this.players = players;
    }

    public boolean isStarted() {
        return started;
    }

    public void setStarted(boolean started) {
        this.started = started;
    }
}
