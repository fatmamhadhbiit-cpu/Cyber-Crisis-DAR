package fr.cybercrisis.tcp.handler;

import fr.cybercrisis.tcp.server.TCPServer;

import java.io.*;
import java.net.Socket;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ClientHandler implements Runnable {

    private final Socket clientSocket;
    private PrintWriter output;
    private String roomCode;
    private String pseudo;
    private boolean registered = false;

    public ClientHandler(Socket socket) {
        this.clientSocket = socket;
    }

    @Override
    public void run() {

        try {
            BufferedReader input = new BufferedReader(
                    new InputStreamReader(clientSocket.getInputStream()));

            output = new PrintWriter(clientSocket.getOutputStream(), true);

            output.println("Bienvenue dans Cyber Crisis !");

            String identification = input.readLine();

            if (identification == null) return;

            String[] parts = identification.split("\\|", 3);

            if (parts.length != 3 || !parts[0].equals("JOIN")
                    || parts[1].isBlank() || parts[2].isBlank()) {
                output.println("Erreur : identification invalide.");
                return;
            }

            roomCode = parts[1].trim();
            pseudo = parts[2].trim();

            TCPServer.rooms.putIfAbsent(
                    roomCode, ConcurrentHashMap.newKeySet());

            Set<ClientHandler> roomClients =
                    TCPServer.rooms.get(roomCode);

            synchronized (roomClients) {

                if (roomClients.size() >= 4) {
                    output.println("Erreur : la salle est complète.");
                    return;
                }

                boolean pseudoExists = roomClients.stream()
                        .anyMatch(client ->
                                client.pseudo.equalsIgnoreCase(pseudo));

                if (pseudoExists) {
                    output.println("Erreur : ce pseudo existe déjà dans cette salle.");
                    return;
                }

                roomClients.add(this);
                registered = true;
            }

            output.println("Vous avez rejoint la salle " + roomCode);

            // Envoyer l'historique des messages au nouveau joueur
            List<String> history = TCPServer.getHistory(roomCode);

            for (String oldMessage : history) {
                output.println(oldMessage);
            }

            broadcast(pseudo + " a rejoint la discussion.");

            String message;

            while ((message = input.readLine()) != null) {

                if (message.equalsIgnoreCase("MSG|/quit")) {
                    break;
                }

                if (message.startsWith("MSG|")) {
                    String contenu = message.substring(4).trim();

                    if (!contenu.isEmpty()) {
                        String chatMessage = pseudo + " : " + contenu;

                        // Sauvegarder une seule fois côté serveur TCP
                        TCPServer.saveMessage(roomCode, chatMessage);

                        broadcast(chatMessage);
                    }
                }
            }

        } catch (IOException e) {
            System.out.println("Connexion interrompue.");
        } finally {

            if (registered && roomCode != null) {

                Set<ClientHandler> roomClients =
                        TCPServer.rooms.get(roomCode);

                if (roomClients != null) {
                    roomClients.remove(this);

                    broadcast(pseudo + " a quitté la discussion.");

                    if (roomClients.isEmpty()) {
                        TCPServer.rooms.remove(roomCode, roomClients);
                    }
                }
            }

            try {
                clientSocket.close();
            } catch (IOException e) {
                System.out.println("Erreur fermeture client.");
            }

            System.out.println("Client déconnecté.");
        }
    }

    private void broadcast(String message) {

        Set<ClientHandler> roomClients =
                TCPServer.rooms.get(roomCode);

        if (roomClients != null) {
            for (ClientHandler client : roomClients) {
                if (client.output != null) {
                    client.output.println(message);
                }
            }
        }
    }
}
