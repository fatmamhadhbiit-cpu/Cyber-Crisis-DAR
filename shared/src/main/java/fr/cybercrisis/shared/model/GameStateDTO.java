package fr.cybercrisis.shared.model;

import java.io.Serializable;

public class GameStateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String roomCode;
    private int roundNumber;
    private String currentPhase;
    private long remainingTime;
    private boolean gameOver;

    public GameStateDTO(String roomCode, int roundNumber,
                        String currentPhase, long remainingTime,
                        boolean gameOver) {
        this.roomCode = roomCode;
        this.roundNumber = roundNumber;
        this.currentPhase = currentPhase;
        this.remainingTime = remainingTime;
        this.gameOver = gameOver;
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

    public String getCurrentPhase() {
        return currentPhase;
    }

    public void setCurrentPhase(String currentPhase) {
        this.currentPhase = currentPhase;
    }

    public long getRemainingTime() {
        return remainingTime;
    }

    public void setRemainingTime(long remainingTime) {
        this.remainingTime = remainingTime;
    }

    public boolean isGameOver() {
        return gameOver;
    }

    public void setGameOver(boolean gameOver) {
        this.gameOver = gameOver;
    }
}
