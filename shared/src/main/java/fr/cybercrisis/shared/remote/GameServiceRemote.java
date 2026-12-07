package fr.cybercrisis.shared.remote;

// Importation des classes nécessaires pour RMI
import java.rmi.Remote;
import java.rmi.RemoteException;

// Importation des DTO utilisés pour échanger les données
import fr.cybercrisis.shared.model.PlayerDTO;
import fr.cybercrisis.shared.model.RoomDTO;
import fr.cybercrisis.shared.model.VoteDTO;
import fr.cybercrisis.shared.model.GameStateDTO;
import fr.cybercrisis.shared.model.GameResultDTO;
import fr.cybercrisis.shared.model.CapacityResultDTO;
import fr.cybercrisis.shared.model.FinalReportDTO;
import fr.cybercrisis.shared.model.PlayerViewDTO;
import fr.cybercrisis.shared.scenario.Scenario;
/**
 * Interface distante du jeu Cyber Crisis.
 *
 * Elle définit les opérations que le client peut appeler
 * à distance sur le serveur RMI.
 *
 * Toutes les méthodes déclarent RemoteException,
 * car une communication réseau peut échouer.
 */
public interface GameServiceRemote extends Remote {

    /**
     * Crée une nouvelle salle de jeu.
     *
     * @param host joueur qui crée la salle
     * @return les informations de la salle créée
     */
    RoomDTO createRoom(PlayerDTO host) throws RemoteException;
    // Valider la décision commune après une égalité des meilleurs scores.
    GameStateDTO submitTieConsultation(
            String roomCode,
            String playerId,
            String selectedOption
    ) throws RemoteException;
    /**
     * Permet à un joueur de rejoindre une salle existante.
     *
     * @param roomCode code de la salle
     * @param player joueur qui souhaite rejoindre la salle
     * @return les informations actualisées de la salle
     */
    RoomDTO joinRoom(String roomCode, PlayerDTO player) throws RemoteException;

    /**
     * Récupère les informations d'une salle.
     *
     * @param roomCode code de la salle recherchée
     * @return les informations de la salle
     */
    RoomDTO getRoomInfo(String roomCode) throws RemoteException;

    /**
     * Démarre une partie dans une salle.
     *
     * @param roomCode code de la salle
     * @return l'état initial de la partie
     */
    GameStateDTO startGame(String roomCode) throws RemoteException;

    /**
     * Enregistre le vote d'un joueur.
     *
     * @param roomCode code de la salle concernée
     * @param vote informations du vote
     * @return le nouvel état du jeu après le vote
     */
    GameStateDTO submitVote(String roomCode, VoteDTO vote)throws RemoteException;

    /**
     * Récupère l'état actuel de la partie.
     *
     * @param roomCode code de la salle
     * @return l'état actuel du jeu
     */
    GameStateDTO getGameState(String roomCode) throws RemoteException;

    /**
     * Récupère les résultats finaux de la partie.
     *
     * @param roomCode code de la salle
     * @return les résultats du jeu
     */
    GameResultDTO getGameResults(String roomCode) throws RemoteException;

    /**
     * Permet à un joueur de quitter une salle.
     *
     * @param roomCode code de la salle
     * @param playerId identifiant du joueur
     * @return true si le joueur a quitté la salle
     */
    boolean leaveRoom(String roomCode, String playerId)throws RemoteException;

    /**
     * Permet à un joueur de se reconnecter après une déconnexion.
     *
     * @param roomCode code de la salle
     * @param playerId identifiant du joueur
     * @return les informations du joueur reconnecté
     */
    PlayerDTO reconnectPlayer(String roomCode, String playerId)throws RemoteException;
    // Récupérer les détails d'un scénario.
    Scenario getScenario(String scenarioId) throws RemoteException;

    /**
     * Vue de la partie pour UN joueur (rôle, infos privées, vote, indicateurs).
     * Chaque appel sert aussi de « signe de vie » : le joueur est marqué connecté.
     */
    PlayerViewDTO getPlayerView(String roomCode, String playerId) throws RemoteException;

    /** Utilise la capacité spéciale du rôle du joueur (une fois par round). */
    CapacityResultDTO useCapacity(String roomCode, String playerId) throws RemoteException;

    /** Note qu'un joueur a écrit dans le chat (points de participation). */
    void recordChatMessage(String roomCode, String pseudo) throws RemoteException;

    /** Résultats finaux : verdict, indicateurs, classement et bilan pédagogique. */
    FinalReportDTO getFinalReport(String roomCode) throws RemoteException;
}