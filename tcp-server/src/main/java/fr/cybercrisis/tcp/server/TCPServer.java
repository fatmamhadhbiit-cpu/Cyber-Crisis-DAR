
package fr.cybercrisis.tcp.server;

import fr.cybercrisis.tcp.handler.ClientHandler;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Set;
import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;

public class TCPServer {

    private static final int PORT = 5000;
    private static final int MAX_HISTORY = 100;

    public static final ConcurrentHashMap<String, Set<ClientHandler>> rooms =
            new ConcurrentHashMap<>();

    // Historique des messages de chaque salle
    public static final ConcurrentHashMap<String, List<String>> chatHistory =
            new ConcurrentHashMap<>();

    public static synchronized void saveMessage(String roomCode, String message) {
        List<String> history = chatHistory.computeIfAbsent(
                roomCode, key -> new ArrayList<>());

        if (history.size() >= MAX_HISTORY) {
            history.remove(0);
        }

        history.add(message);
    }

    public static synchronized List<String> getHistory(String roomCode) {
        List<String> history = chatHistory.get(roomCode);

        if (history == null) {
            return new ArrayList<>();
        }

        return new ArrayList<>(history);
    }

    public static void main(String[] args) {

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {

            System.out.println("Cyber Crisis - Serveur TCP");
            System.out.println("Serveur démarré sur le port : " + PORT);
            System.out.println("En attente des joueurs...");

            while (true) {
                Socket clientSocket = serverSocket.accept();

                System.out.println("Nouvelle connexion acceptée.");

                ClientHandler clientHandler = new ClientHandler(clientSocket);

                new Thread(clientHandler).start();
            }

        } catch (IOException e) {
            System.out.println("Erreur du serveur TCP : " + e.getMessage());
        }
    }
}
