package fr.cybercrisis.shared.model;

import fr.cybercrisis.shared.enums.IndicatorType;

import java.io.Serializable;
import java.util.EnumMap;
import java.util.Map;

public class GameStateDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    // Identifiant du scénario actuellement joué.
    private String scenarioId;
    // Informations générales de la partie.
    private String roomCode;
    private int roundNumber;
    private String currentPhase;
    private long remainingTime;
    private boolean gameOver;

    // Indicateurs collectifs de la crise.
    private Map<IndicatorType, Integer> indicators;

    // Constructeur de l'état du jeu.
    public GameStateDTO(String roomCode, int roundNumber,
                        String currentPhase, long remainingTime,
                        boolean gameOver) {

        this.roomCode = roomCode;
        this.roundNumber = roundNumber;
        this.currentPhase = currentPhase;
        this.remainingTime = remainingTime;
        this.gameOver = gameOver;

        // Initialiser les trois indicateurs à 50.
        this.indicators = new EnumMap<>(IndicatorType.class);
        this.indicators.put(IndicatorType.SECURITY, 50);
        this.indicators.put(IndicatorType.AVAILABILITY, 50);
        this.indicators.put(IndicatorType.TRUST, 50);
    }

    // Retourner le code de la salle.
    public String getRoomCode() {
        return roomCode;
    }

    public void setRoomCode(String roomCode) {
        this.roomCode = roomCode;
    }

    // Retourner le numéro du round.
    public int getRoundNumber() {
        return roundNumber;
    }

    public void setRoundNumber(int roundNumber) {
        this.roundNumber = roundNumber;
    }

    // Retourner la phase actuelle.
    public String getCurrentPhase() {
        return currentPhase;
    }

    public void setCurrentPhase(String currentPhase) {
        this.currentPhase = currentPhase;
    }

    // Retourner le temps restant.
    public long getRemainingTime() {
        return remainingTime;
    }

    public void setRemainingTime(long remainingTime) {
        this.remainingTime = remainingTime;
    }

    // Vérifier si la partie est terminée.
    public boolean isGameOver() {
        return gameOver;
    }

    public void setGameOver(boolean gameOver) {
        this.gameOver = gameOver;
    }

    // Retourner les indicateurs collectifs.
    public Map<IndicatorType, Integer> getIndicators() {
        return indicators;
    }

    public void setIndicators(Map<IndicatorType, Integer> indicators) {
        this.indicators = new EnumMap<>(indicators);
    }
    // Récupérer l'identifiant du scénario actuel.
    public String getScenarioId() {
        return scenarioId;
    }

    // Modifier l'identifiant du scénario actuel.
    public void setScenarioId(String scenarioId) {
        this.scenarioId = scenarioId;
    }
}
