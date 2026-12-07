
package fr.cybercrisis.rmi;

import fr.cybercrisis.shared.enums.PlayerRole;
import fr.cybercrisis.shared.enums.IndicatorType;
import fr.cybercrisis.shared.model.PlayerDTO;
import fr.cybercrisis.shared.model.RoomDTO;
import fr.cybercrisis.shared.model.GameStateDTO;
import fr.cybercrisis.shared.model.VoteDTO;
import fr.cybercrisis.shared.remote.GameServiceRemote;
import fr.cybercrisis.shared.scenario.Scenario;
import fr.cybercrisis.shared.scenario.ScenarioOption;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class RmiClientTest {

    public static void main(String[] args) {
        try {
            // Se connecter au serveur RMI.
            Registry registry = LocateRegistry.getRegistry("localhost", 1099);

            // Récupérer le service distant.
            GameServiceRemote service =
                    (GameServiceRemote) registry.lookup("CyberCrisisService");

            System.out.println("Connexion au serveur RMI réussie !");

            // Créer le joueur hôte.
            PlayerDTO host = new PlayerDTO(
                    "P1",
                    "Alice",
                    PlayerRole.ANALYSTE,
                    0,
                    true
            );

            // Créer une salle.
            RoomDTO room = service.createRoom(host);

            System.out.println("Salle créée avec succès !");
            System.out.println("Code de la salle : " + room.getRoomCode());
            System.out.println("Hôte : " + room.getHostPlayerId());
            System.out.println("Nombre de joueurs : " + room.getPlayers().size());

            // Créer un deuxième joueur.
            PlayerDTO player2 = new PlayerDTO(
                    "P2",
                    "Bob",
                    PlayerRole.TECHNICIEN,
                    0,
                    true
            );

            // Faire rejoindre le deuxième joueur à la salle.
            RoomDTO updatedRoom = service.joinRoom(room.getRoomCode(), player2);

            System.out.println("Deuxième joueur connecté avec succès !");
            System.out.println("Nombre de joueurs : " + updatedRoom.getPlayers().size());

            // Démarrer la partie.
            GameStateDTO gameState = service.startGame(room.getRoomCode());

            System.out.println("\n--- Démarrage de la partie ---");
            System.out.println("Round actuel : " + gameState.getRoundNumber());
            System.out.println("Phase : " + gameState.getCurrentPhase());
            System.out.println("Scénario : " + gameState.getScenarioId());

            System.out.println("Sécurité : " +
                    gameState.getIndicators().get(IndicatorType.SECURITY));
            System.out.println("Disponibilité : " +
                    gameState.getIndicators().get(IndicatorType.AVAILABILITY));
            System.out.println("Confiance : " +
                    gameState.getIndicators().get(IndicatorType.TRUST));

            // Récupérer les détails du scénario actuel.
            Scenario scenario = service.getScenario(gameState.getScenarioId());

            System.out.println("\n--- Détails du scénario ---");
            System.out.println("Titre : " + scenario.getTitle());
            System.out.println("Description : " + scenario.getDescription());

            System.out.println("\n--- Solutions proposées ---");

            for (ScenarioOption option : scenario.getOptions()) {
                System.out.println("ID : " + option.getId());
                System.out.println("Description : " + option.getDescription());
                System.out.println("Effet sécurité : " + option.getSecurityEffect());
                System.out.println("Effet disponibilité : " + option.getAvailabilityEffect());
                System.out.println("Effet confiance : " + option.getTrustEffect());
                System.out.println("-------------------------");
            }

            // ==========================================
            // PREMIER VOTE
            // ==========================================

            // Alice vote pour BLOCK_ACCOUNTS.
            VoteDTO vote1 = new VoteDTO(
                    "V1",
                    "P1",
                    room.getRoomCode(),
                    1,
                    "BLOCK_ACCOUNTS",
                    System.currentTimeMillis()
            );

            gameState = service.submitVote(room.getRoomCode(), vote1);

            // Bob vote pour INFORM_USERS.
            VoteDTO vote2 = new VoteDTO(
                    "V2",
                    "P2",
                    room.getRoomCode(),
                    1,
                    "INFORM_USERS",
                    System.currentTimeMillis()
            );

            gameState = service.submitVote(room.getRoomCode(), vote2);

            System.out.println("\n--- Résultat du premier vote ---");
            System.out.println("Alice : BLOCK_ACCOUNTS");
            System.out.println("Bob : INFORM_USERS");
            System.out.println("Phase actuelle : " + gameState.getCurrentPhase());

            // ==========================================
            // DEUXIÈME VOTE
            // ==========================================

            // Alice vote une deuxième fois pour BLOCK_ACCOUNTS.
            VoteDTO vote3 = new VoteDTO(
                    "V3",
                    "P1",
                    room.getRoomCode(),
                    1,
                    "BLOCK_ACCOUNTS",
                    System.currentTimeMillis()
            );

            gameState = service.submitVote(room.getRoomCode(), vote3);

            // Bob vote une deuxième fois pour INFORM_USERS.
            VoteDTO vote4 = new VoteDTO(
                    "V4",
                    "P2",
                    room.getRoomCode(),
                    1,
                    "INFORM_USERS",
                    System.currentTimeMillis()
            );

            gameState = service.submitVote(room.getRoomCode(), vote4);

            System.out.println("\n--- Résultat du deuxième vote ---");
            System.out.println("Alice : BLOCK_ACCOUNTS");
            System.out.println("Bob : INFORM_USERS");
            System.out.println("Phase actuelle : " + gameState.getCurrentPhase());

            // ==========================================
            // CONSULTATION APRÈS LA DEUXIÈME ÉGALITÉ
            // ==========================================

            if ("TIE_CONSULTATION".equals(gameState.getCurrentPhase())) {

                System.out.println("\nDeuxième égalité détectée !");
                System.out.println("Consultation des joueurs ayant le meilleur score individuel.");

                // Alice propose BLOCK_ACCOUNTS.
                gameState = service.submitTieConsultation(
                        room.getRoomCode(),
                        "P1",
                        "BLOCK_ACCOUNTS"
                );

                System.out.println("\n--- Consultation des joueurs ---");
                System.out.println("Alice propose : BLOCK_ACCOUNTS");
                System.out.println("Phase actuelle : " + gameState.getCurrentPhase());

                // Bob accepte BLOCK_ACCOUNTS.
                gameState = service.submitTieConsultation(
                        room.getRoomCode(),
                        "P2",
                        "BLOCK_ACCOUNTS"
                );

                System.out.println("Bob accepte : BLOCK_ACCOUNTS");
                System.out.println("Phase après consultation : " + gameState.getCurrentPhase());

                // Afficher le résultat de la décision.
                System.out.println("\n--- Résultat de la décision ---");
                System.out.println("Solution adoptée : BLOCK_ACCOUNTS");
                System.out.println("Round actuel : " + gameState.getRoundNumber());

                // Afficher les indicateurs après la décision.
                System.out.println("\n--- Indicateurs après la décision ---");
                System.out.println("Sécurité : " +
                        gameState.getIndicators().get(IndicatorType.SECURITY));
                System.out.println("Disponibilité : " +
                        gameState.getIndicators().get(IndicatorType.AVAILABILITY));
                System.out.println("Confiance : " +
                        gameState.getIndicators().get(IndicatorType.TRUST));
            }

        } catch (Exception e) {
            System.err.println("Erreur : " + e.getMessage());
            e.printStackTrace();
        }
    }
}
