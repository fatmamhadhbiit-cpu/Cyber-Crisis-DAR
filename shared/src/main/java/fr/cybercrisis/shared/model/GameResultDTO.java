package fr.cybercrisis.shared.model;
import java.io.Serializable;

public class GameResultDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String roomCode;
    private String winnerPlayerId;
    private int finalScore;
    private int totalRounds;
    private boolean success;

    // Constructeur
    public GameResultDTO(String roomCode, String winnerPlayerId,
                         int finalScore, int totalRounds,
                         boolean success) {

        this.roomCode = roomCode;
        this.winnerPlayerId = winnerPlayerId;
        this.finalScore = finalScore;
        this.totalRounds = totalRounds;
        this.success = success;
    }

    // Getters et Setters
    public String getRoomCode() {
        return roomCode;
    }

    public void setRoomCode(String roomCode) {
        this.roomCode = roomCode;
    }

    public String getWinnerPlayerId() {
        return winnerPlayerId;
    }

    public void setWinnerPlayerId(String winnerPlayerId) {
        this.winnerPlayerId = winnerPlayerId;
    }

    public int getFinalScore() {
        return finalScore;
    }

    public void setFinalScore(int finalScore) {
        this.finalScore = finalScore;
    }

    public int getTotalRounds() {
        return totalRounds;
    }

    public void setTotalRounds(int totalRounds) {
        this.totalRounds = totalRounds;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }
}
