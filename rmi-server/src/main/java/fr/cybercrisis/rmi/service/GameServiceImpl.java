
package fr.cybercrisis.rmi.service;

import fr.cybercrisis.shared.model.*;
import fr.cybercrisis.shared.remote.GameServiceRemote;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.*;

public class GameServiceImpl extends UnicastRemoteObject implements GameServiceRemote {

    // Stockage temporaire des salles de jeu en mémoire.
    private final Map<String, RoomDTO> rooms = new HashMap<>();
    // Stocker les votes de chaque salle.
    private final Map<String, List<VoteDTO>> votes = new HashMap<>();
    // Stocker l'état actuel de chaque partie.
    private final Map<String, GameStateDTO> gameStates = new HashMap<>();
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
        // Enregistrer l'état initial de la partie.
                gameStates.put(roomCode, gameState);

        // Retourner l'état initial du jeu.
                return gameState;
    }


    @Override
    public GameStateDTO submitVote(String roomCode, VoteDTO vote) throws RemoteException {

        // Vérifier que la salle existe.
        RoomDTO room = rooms.get(roomCode);

        if (room == null) {
            throw new RemoteException("Salle introuvable.");
        }

        // Vérifier que la partie a commencé.
        if (!room.isStarted()) {
            throw new RemoteException("La partie n'a pas encore commencé.");
        }

        // Vérifier que le vote est valide.
        if (vote == null || vote.getPlayerId() == null
                || vote.getSelectedOption() == null
                || vote.getSelectedOption().trim().isEmpty()) {
            throw new RemoteException("Le vote est invalide.");
        }

        // Vérifier que l'état du jeu existe.
        GameStateDTO gameState = gameStates.get(roomCode);

        if (gameState == null) {
            throw new RemoteException("État de la partie introuvable.");
        }

        // Vérifier que le joueur appartient à la salle.
        boolean playerExists = room.getPlayers().stream()
                .anyMatch(player -> player.getPlayerId().equals(vote.getPlayerId()));

        if (!playerExists) {
            throw new RemoteException("Ce joueur ne participe pas à cette salle.");
        }

        // Vérifier que le numéro du round est correct.
        if (vote.getRoundNumber() != gameState.getRoundNumber()) {
            throw new RemoteException("Numéro de round incorrect.");
        }

        // Vérifier que le vote concerne la bonne salle.
        if (!roomCode.equals(vote.getRoomCode())) {
            throw new RemoteException("Le code de salle du vote est incorrect.");
        }

        // Récupérer la liste des votes de la salle.
        List<VoteDTO> roomVotes = votes.computeIfAbsent(
                roomCode, key -> new ArrayList<>()
        );

        // Empêcher un joueur de voter plusieurs fois pendant le même round.
        boolean alreadyVoted = roomVotes.stream()
                .anyMatch(existingVote ->
                        existingVote.getPlayerId().equals(vote.getPlayerId())
                                && existingVote.getRoundNumber() == vote.getRoundNumber()
                );

        if (alreadyVoted) {
            throw new RemoteException("Ce joueur a déjà voté pendant ce round.");
        }

        // Enregistrer le vote.
        roomVotes.add(vote);

        // Retourner l'état actuel de la partie.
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

        // Retourner l'état actuel de la partie.
        return gameState;
    }

    @Override
    public GameResultDTO getGameResults(String roomCode) throws RemoteException {
        // TODO : Calculer et retourner les résultats finaux
        return null;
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

        // Supprimer la salle si elle ne contient plus de joueurs.
        if (room.getPlayers().isEmpty()) {
            rooms.remove(roomCode);
            gameStates.remove(roomCode);
            votes.remove(roomCode);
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

}
