
package fr.cybercrisis.shared.model;

import java.io.Serializable;

public class VoteDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String voteId;
    private String playerId;
    private String roomCode;
    private int roundNumber;
    private String selectedOption;
    private long timestamp;

    // Constructeur
    public VoteDTO(String voteId, String playerId, String roomCode,
                   int roundNumber, String selectedOption, long timestamp) {

        this.voteId = voteId;
        this.playerId = playerId;
        this.roomCode = roomCode;
        this.roundNumber = roundNumber;
        this.selectedOption = selectedOption;
        this.timestamp = timestamp;
    }

    // Getters et Setters
    public String getVoteId() {
        return voteId;
    }

    public void setVoteId(String voteId) {
        this.voteId = voteId;
    }

    public String getPlayerId() {
        return playerId;
    }

    public void setPlayerId(String playerId) {
        this.playerId = playerId;
    }

    public String getRoomCode() {
        return roomCode;
    }

    public void setRoomCode(String roomCode) {
        this.roomCode = roomCode;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public void setRoundNumber(int roundNumber) {
        this.roundNumber = roundNumber;
    }

    public String getSelectedOption() {
        return selectedOption;
    }

    public void setSelectedOption(String selectedOption) {
        this.selectedOption = selectedOption;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
}
