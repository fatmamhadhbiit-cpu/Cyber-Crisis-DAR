package fr.cybercrisis.rmi.service;

import fr.cybercrisis.rmi.scenario.ScenarioManager;
import fr.cybercrisis.shared.scenario.Scenario;
import fr.cybercrisis.shared.scenario.ScenarioOption;

import fr.cybercrisis.shared.enums.IndicatorType;
import fr.cybercrisis.shared.model.*;
import fr.cybercrisis.shared.remote.GameServiceRemote;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.*;

public class GameServiceImpl extends UnicastRemoteObject implements GameServiceRemote {

    // Stockage temporaire des salles de jeu en mémoire.
    private final Map<String, RoomDTO> rooms = new HashMap<>();
    private final ScenarioManager scenarioManager = new ScenarioManager();
    // Stocker les votes de chaque salle.
    private final Map<String, List<VoteDTO>> votes = new HashMap<>();

    // Stocker l'état actuel de chaque partie.
    private final Map<String, GameStateDTO> gameStates = new HashMap<>();

    // Stocker le nombre de tentatives de vote pour chaque round.
    private final Map<String, Integer> voteAttempts = new HashMap<>();

    // Stocker les choix des joueurs pendant la consultation.
    private final Map<String, Map<String, String>> tieConsultationVotes = new HashMap<>();

    // Stocker la solution adoptée pour chaque round.
    private final Map<String, String> adoptedOptions = new HashMap<>();

    // Constructeur du service RMI.
    public GameServiceImpl() throws RemoteException {
        super();
    }

    @Override
    public RoomDTO createRoom(PlayerDTO host) throws RemoteException {

        // Vérifier que le joueur hôte est valide.
        if (host == null || host.getPlayerId() == null) {
            throw new RemoteException("Le joueur hôte est invalide.");
        }

        // Générer un code unique pour la salle.
        String roomCode;
        do {
            roomCode = UUID.randomUUID().toString()
                    .substring(0, 6).toUpperCase();
        } while (rooms.containsKey(roomCode));

        // Créer la liste des joueurs et ajouter l'hôte.
        List<PlayerDTO> players = new ArrayList<>();
        players.add(host);

        // Créer la nouvelle salle.
        RoomDTO room = new RoomDTO(
                roomCode,
                host.getPlayerId(),
                players,
                false
        );

        // Enregistrer la salle dans le serveur.
        rooms.put(roomCode, room);

        // Retourner la salle créée.
        return room;
    }

    @Override
    public RoomDTO joinRoom(String roomCode, PlayerDTO player) throws RemoteException {

        // Vérifier que la salle existe.
        RoomDTO room = rooms.get(roomCode);

        if (room == null) {
            throw new RemoteException("Salle introuvable.");
        }

        // Vérifier que le joueur est valide.
        if (player == null || player.getPlayerId() == null) {
            throw new RemoteException("Informations du joueur invalides.");
        }

        // Refuser les nouveaux joueurs si la partie a commencé.
        if (room.isStarted()) {
            throw new RemoteException("La partie a déjà commencé.");
        }

        // Vérifier si le joueur est déjà dans la salle.
        for (PlayerDTO existingPlayer : room.getPlayers()) {
            if (existingPlayer.getPlayerId().equals(player.getPlayerId())) {
                throw new RemoteException("Ce joueur est déjà dans la salle.");
            }
        }

        // Limiter la salle à quatre joueurs maximum.
        if (room.getPlayers().size() >= 4) {
            throw new RemoteException("La salle est complète (4 joueurs maximum).");
        }

        // Ajouter le joueur à la salle.
        room.getPlayers().add(player);

        return room;
    }

    @Override
    public RoomDTO getRoomInfo(String roomCode) throws RemoteException {

        // Rechercher la salle à partir de son code.
        RoomDTO room = rooms.get(roomCode);

        // Vérifier si la salle existe.
        if (room == null) {
            throw new RemoteException("Salle introuvable.");
        }

        // Retourner les informations de la salle.
        return room;
    }

    @Override
    public GameStateDTO startGame(String roomCode) throws RemoteException {

        // Rechercher la salle concernée.
        RoomDTO room = rooms.get(roomCode);

        // Vérifier que la salle existe.
        if (room == null) {
            throw new RemoteException("Salle introuvable.");
        }

        // Vérifier que la partie n'a pas déjà commencé.
        if (room.isStarted()) {
            throw new RemoteException("La partie a déjà commencé.");
        }

        // Vérifier qu'au moins deux joueurs sont présents.
        if (room.getPlayers().size() < 2) {
            throw new RemoteException("Il faut au moins deux joueurs pour commencer.");
        }

        // Modifier l'état de la salle.
        room.setStarted(true);

        // Initialiser le premier état de la partie.
        GameStateDTO gameState = new GameStateDTO(
                roomCode,
                1,
                "VOTING",
                60,
                false
        );
        // Récupérer le scénario du premier round.
        Scenario scenario = scenarioManager.getScenarioForRound(1);

        if (scenario == null) {
            throw new RemoteException("Scénario du premier round introuvable.");
        }

// Enregistrer l'identifiant du scénario actuel.
        gameState.setScenarioId(scenario.getId());

// Enregistrer l'état initial de la partie.
        gameStates.put(roomCode, gameState);

        // Initialiser le système de vote.
        voteAttempts.put(roomCode, 1);
        votes.put(roomCode, new ArrayList<>());

        // Supprimer les anciennes données de consultation et de décision.
        tieConsultationVotes.remove(roomCode);
        adoptedOptions.remove(roomCode);

        // Retourner l'état initial du jeu.
        return gameState;
    }

    @Override
    public GameStateDTO submitVote(String roomCode, VoteDTO vote) throws RemoteException {

        // Rechercher la salle concernée.
        RoomDTO room = rooms.get(roomCode);

        if (room == null || !room.isStarted()) {
            throw new RemoteException("Salle introuvable ou partie non démarrée.");
        }

        // Vérifier la validité du vote.
        if (vote == null
                || vote.getPlayerId() == null
                || vote.getSelectedOption() == null
                || vote.getSelectedOption().trim().isEmpty()) {
            throw new RemoteException("Vote invalide.");
        }

        // Récupérer l'état de la partie.
        GameStateDTO gameState = gameStates.get(roomCode);

        if (gameState == null) {
            throw new RemoteException("État de la partie introuvable.");
        }

        // Vérifier que le vote est autorisé pendant cette phase.
        if (gameState.isGameOver()
                || !("VOTING".equals(gameState.getCurrentPhase())
                || "REVOTE".equals(gameState.getCurrentPhase()))) {
            throw new RemoteException("Le vote n'est pas autorisé pendant cette phase.");
        }

        // Vérifier la salle et le round du vote.
        if (!roomCode.equals(vote.getRoomCode())
                || vote.getRoundNumber() != gameState.getRoundNumber()) {
            throw new RemoteException("Salle ou round incorrect.");
        }

        // Vérifier que le joueur appartient à la salle.
        room.getPlayers().stream()
                .filter(p -> p.getPlayerId().equals(vote.getPlayerId()))
                .findFirst()
                .orElseThrow(() -> new RemoteException("Joueur introuvable."));

        // Récupérer la liste des votes de la salle.
        List<VoteDTO> roomVotes = votes.computeIfAbsent(
                roomCode, key -> new ArrayList<>()
        );

        // Vérifier si le joueur a déjà voté.
        boolean alreadyVoted = roomVotes.stream()
                .anyMatch(v -> v.getPlayerId().equals(vote.getPlayerId()));

        if (alreadyVoted) {
            throw new RemoteException("Ce joueur a déjà voté.");
        }

        // Enregistrer le vote.
        roomVotes.add(vote);

        // Attendre que tous les joueurs aient voté.
        if (roomVotes.size() < room.getPlayers().size()) {
            return gameState;
        }

        // Compter les votes pour chaque option.
        Map<String, Integer> counts = new HashMap<>();

        for (VoteDTO v : roomVotes) {
            counts.merge(v.getSelectedOption(), 1, Integer::sum);
        }

        // Déterminer le nombre maximal de votes.
        int maxVotes = counts.values().stream()
                .max(Integer::compareTo)
                .orElse(0);

        // Identifier les options ayant obtenu le maximum de votes.
        List<String> winners = counts.entrySet().stream()
                .filter(e -> e.getValue() == maxVotes)
                .map(Map.Entry::getKey)
                .toList();

        // Vérifier si une seule option est gagnante.
        if (winners.size() == 1) {

            // Appliquer les effets de la décision adoptée.
            applyDecisionEffects(gameState, winners.get(0));

            adoptedOptions.put(roomCode, winners.get(0));
            gameState.setCurrentPhase("DECISION_ADOPTED");

            advanceToNextRound(roomCode, gameState);
            return gameState;
        }

        // Récupérer le nombre de tentatives de vote.
        int attempt = voteAttempts.getOrDefault(roomCode, 1);

        // Premier ex aequo : organiser un deuxième vote.
        if (attempt == 1) {

            roomVotes.clear();
            voteAttempts.put(roomCode, 2);
            gameState.setCurrentPhase("REVOTE");

            return gameState;
        }

        // Deuxième ex aequo : rechercher le meilleur score individuel.
        int highestScore = room.getPlayers().stream()
                .mapToInt(PlayerDTO::getIndividualScore)
                .max()
                .orElse(0);

        List<PlayerDTO> topPlayers = room.getPlayers().stream()
                .filter(p -> p.getIndividualScore() == highestScore)
                .toList();

        // Un seul joueur possède le meilleur score.
        // Son choix exprimé au deuxième vote est adopté.
        if (topPlayers.size() == 1) {

            String topPlayerId = topPlayers.get(0).getPlayerId();

            String selectedOption = roomVotes.stream()
                    .filter(v -> v.getPlayerId().equals(topPlayerId))
                    .map(VoteDTO::getSelectedOption)
                    .findFirst()
                    .orElseThrow(() ->
                            new RemoteException("Vote du meilleur joueur introuvable.")
                    );

            // Appliquer les effets de la décision adoptée.
            applyDecisionEffects(gameState, selectedOption);

            adoptedOptions.put(roomCode, selectedOption);
            gameState.setCurrentPhase("DECISION_ADOPTED");

            advanceToNextRound(roomCode, gameState);
            return gameState;
        }

        // Plusieurs joueurs ont le même meilleur score.
        // Une consultation est nécessaire pour trouver un accord.
        gameState.setCurrentPhase("TIE_CONSULTATION");

        return gameState;
    }

    @Override
    public GameStateDTO getGameState(String roomCode) throws RemoteException {

        // Rechercher l'état de la partie.
        GameStateDTO gameState = gameStates.get(roomCode);

        // Vérifier si la partie possède un état enregistré.
        if (gameState == null) {
            throw new RemoteException("État de la partie introuvable.");
        }

        // Vérifier si le scénario actuel existe.
        Scenario scenario = scenarioManager.getScenario(gameState.getScenarioId());

        if (scenario == null) {
            throw new RemoteException("Scénario actuel introuvable.");
        }

        // Retourner l'état actuel de la partie.
        return gameState;
    }

    @Override
    public GameResultDTO getGameResults(String roomCode) throws RemoteException {

        // Récupérer l'état de la partie.
        GameStateDTO gameState = gameStates.get(roomCode);

        if (gameState == null) {
            throw new RemoteException("État de la partie introuvable.");
        }

        // Vérifier que la partie est terminée.
        if (!gameState.isGameOver()) {
            throw new RemoteException("La partie n'est pas encore terminée.");
        }

        // Récupérer les trois indicateurs.
        Map<IndicatorType, Integer> indicators = gameState.getIndicators();

        int security = indicators.get(IndicatorType.SECURITY);
        int availability = indicators.get(IndicatorType.AVAILABILITY);
        int trust = indicators.get(IndicatorType.TRUST);

        // Calculer le score collectif moyen.
        int finalScore = (security + availability + trust) / 3;

        // Vérifier les conditions de réussite.
        boolean success = finalScore >= 60
                && security >= 30
                && availability >= 30
                && trust >= 30;

        // Créer le résultat final de l'équipe.
        return new GameResultDTO(
                roomCode,
                null,
                finalScore,
                3,
                success
        );
    }

    @Override
    public boolean leaveRoom(String roomCode, String playerId) throws RemoteException {

        // Rechercher la salle concernée.
        RoomDTO room = rooms.get(roomCode);

        // Vérifier que la salle existe.
        if (room == null) {
            throw new RemoteException("Salle introuvable.");
        }

        // Rechercher le joueur dans la salle.
        PlayerDTO playerToRemove = null;

        for (PlayerDTO player : room.getPlayers()) {
            if (player.getPlayerId().equals(playerId)) {
                playerToRemove = player;
                break;
            }
        }

        // Vérifier que le joueur appartient à la salle.
        if (playerToRemove == null) {
            throw new RemoteException("Joueur introuvable dans cette salle.");
        }

        // Retirer le joueur de la salle.
        room.getPlayers().remove(playerToRemove);

        // Supprimer toutes les données si la salle est vide.
        if (room.getPlayers().isEmpty()) {
            rooms.remove(roomCode);
            gameStates.remove(roomCode);
            votes.remove(roomCode);
            voteAttempts.remove(roomCode);
            tieConsultationVotes.remove(roomCode);
            adoptedOptions.remove(roomCode);

            return true;
        }

        // Transférer le rôle d'hôte si l'hôte quitte la salle.
        if (playerId.equals(room.getHostPlayerId())) {
            room.setHostPlayerId(room.getPlayers().get(0).getPlayerId());
        }

        // Confirmer que le joueur a quitté la salle.
        return true;
    }

    @Override
    public PlayerDTO reconnectPlayer(String roomCode, String playerId) throws RemoteException {

        // Rechercher la salle concernée.
        RoomDTO room = rooms.get(roomCode);

        // Vérifier que la salle existe.
        if (room == null) {
            throw new RemoteException("Salle introuvable.");
        }

        // Vérifier que l'identifiant du joueur est valide.
        if (playerId == null || playerId.trim().isEmpty()) {
            throw new RemoteException("Identifiant du joueur invalide.");
        }

        // Rechercher le joueur dans la salle.
        for (PlayerDTO player : room.getPlayers()) {

            if (player.getPlayerId().equals(playerId)) {

                // Réactiver la connexion du joueur.
                player.setConnected(true);

                // Retourner les informations du joueur reconnecté.
                return player;
            }
        }

        // Signaler que le joueur n'appartient pas à cette salle.
        throw new RemoteException("Joueur introuvable dans cette salle.");
    }

    @Override
    public GameStateDTO submitTieConsultation(
            String roomCode,
            String playerId,
            String selectedOption
    ) throws RemoteException {

        // Vérifier que la salle existe.
        RoomDTO room = rooms.get(roomCode);

        if (room == null) {
            throw new RemoteException("Salle introuvable.");
        }

        // Vérifier que la consultation est en cours.
        GameStateDTO gameState = gameStates.get(roomCode);

        if (gameState == null
                || !"TIE_CONSULTATION".equals(gameState.getCurrentPhase())) {
            throw new RemoteException("Aucune consultation n'est en cours.");
        }

        // Vérifier que la partie n'est pas terminée.
        if (gameState.isGameOver()) {
            throw new RemoteException("La partie est déjà terminée.");
        }

        // Vérifier la validité de l'option.
        if (selectedOption == null || selectedOption.trim().isEmpty()) {
            throw new RemoteException("Option invalide.");
        }

        // Rechercher le joueur.
        PlayerDTO player = room.getPlayers().stream()
                .filter(p -> p.getPlayerId().equals(playerId))
                .findFirst()
                .orElseThrow(() -> new RemoteException("Joueur introuvable."));

        // Identifier les joueurs ayant le meilleur score individuel.
        int highestScore = room.getPlayers().stream()
                .mapToInt(PlayerDTO::getIndividualScore)
                .max()
                .orElse(0);

        List<PlayerDTO> topPlayers = room.getPlayers().stream()
                .filter(p -> p.getIndividualScore() == highestScore)
                .toList();

        // Vérifier que le joueur peut participer à la consultation.
        boolean isTopPlayer = topPlayers.stream()
                .anyMatch(p -> p.getPlayerId().equals(playerId));

        if (!isTopPlayer) {
            throw new RemoteException(
                    "Seuls les joueurs ayant le meilleur score peuvent participer."
            );
        }

        // Enregistrer le choix du joueur.
        Map<String, String> consultationVotes =
                tieConsultationVotes.computeIfAbsent(
                        roomCode, key -> new HashMap<>()
                );

        consultationVotes.put(playerId, selectedOption.trim());

        // Attendre le choix de tous les meilleurs joueurs.
        if (consultationVotes.size() < topPlayers.size()) {
            return gameState;
        }

        // Vérifier que tous les joueurs sont d'accord.
        boolean consensus = consultationVotes.values().stream()
                .distinct()
                .count() == 1;

        // En cas de désaccord, recommencer la consultation.
        if (!consensus) {
            consultationVotes.clear();
            return gameState;
        }

        // Adopter la décision commune.
        String adoptedOption = consultationVotes.values()
                .iterator()
                .next();

        // Appliquer les effets de la décision commune.
        applyDecisionEffects(gameState, adoptedOption);

        adoptedOptions.put(roomCode, adoptedOption);

        // Terminer la consultation.
        tieConsultationVotes.remove(roomCode);
        gameState.setCurrentPhase("DECISION_ADOPTED");

        // Passer au round suivant.
        advanceToNextRound(roomCode, gameState);

        return gameState;
    }

    // Préparer le système de vote pour le round suivant.
    private void resetVoting(String roomCode) {

        // Réinitialiser les tentatives de vote.
        voteAttempts.put(roomCode, 1);

        // Vider les anciens votes.
        votes.put(roomCode, new ArrayList<>());

        // Supprimer l'ancienne solution adoptée.
        adoptedOptions.remove(roomCode);

        // Supprimer les anciennes données de consultation.
        tieConsultationVotes.remove(roomCode);
    }


    // Passer au round suivant après l'adoption d'une décision.
    private void advanceToNextRound(String roomCode, GameStateDTO gameState)
            throws RemoteException {

        int currentRound = gameState.getRoundNumber();

        // Vérifier si les trois rounds sont terminés.
        if (currentRound >= 3) {
            gameState.setGameOver(true);
            gameState.setCurrentPhase("FINISHED");
            return;
        }

        // Calculer le numéro du round suivant.
        int nextRound = currentRound + 1;
        gameState.setRoundNumber(nextRound);

        // Récupérer le scénario correspondant au nouveau round.
        Scenario scenario = scenarioManager.getScenarioForRound(nextRound);

        if (scenario == null) {
            throw new RemoteException("Scénario du round suivant introuvable.");
        }

        // Mettre à jour l'identifiant du scénario.
        gameState.setScenarioId(scenario.getId());

        // Préparer la nouvelle phase de vote.
        gameState.setCurrentPhase("VOTING");

        // Réinitialiser le système de vote.
        resetVoting(roomCode);
    }


    // Appliquer les effets d'une décision sur les indicateurs du jeu.
    private void applyDecisionEffects(GameStateDTO gameState, String selectedOption)
            throws RemoteException {

        // Récupérer le scénario correspondant au round actuel.
        Scenario scenario = scenarioManager.getScenarioForRound(
                gameState.getRoundNumber()
        );

        // Vérifier que le scénario existe.
        if (scenario == null) {
            throw new RemoteException("Scénario introuvable pour ce round.");
        }

        // Rechercher la solution choisie par les joueurs.
        ScenarioOption selected = null;

        for (ScenarioOption option : scenario.getOptions()) {

            if (option.getId().equals(selectedOption)) {
                selected = option;
                break;
            }
        }

        // Vérifier que la solution appartient au scénario actuel.
        if (selected == null) {
            throw new RemoteException("Solution inconnue pour ce scénario.");
        }

        // Récupérer les indicateurs actuels.
        Map<IndicatorType, Integer> indicators = gameState.getIndicators();

        // Mettre à jour la sécurité.
        indicators.put(
                IndicatorType.SECURITY,
                clamp(indicators.get(IndicatorType.SECURITY)
                        + selected.getSecurityEffect())
        );

        // Mettre à jour la disponibilité.
        indicators.put(
                IndicatorType.AVAILABILITY,
                clamp(indicators.get(IndicatorType.AVAILABILITY)
                        + selected.getAvailabilityEffect())
        );

        // Mettre à jour la confiance.
        indicators.put(
                IndicatorType.TRUST,
                clamp(indicators.get(IndicatorType.TRUST)
                        + selected.getTrustEffect())
        );
    }

    // Limiter la valeur d'un indicateur entre 0 et 100.
    private int clamp(int value) {
        return Math.max(0, Math.min(100, value));
    }
    // Récupérer les détails d'un scénario à partir de son identifiant.
    @Override
    public Scenario getScenario(String scenarioId) throws RemoteException {

        Scenario scenario = scenarioManager.getScenario(scenarioId);

        if (scenario == null) {
            throw new RemoteException("Scénario introuvable.");
        }

        return scenario;
    }

}
