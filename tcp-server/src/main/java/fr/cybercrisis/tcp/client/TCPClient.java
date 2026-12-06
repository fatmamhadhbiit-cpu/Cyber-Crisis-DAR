package fr.cybercrisis.tcp.client;

import java.io.*;
import java.net.Socket;
import java.util.Scanner;

public class TCPClient {

    public static void main(String[] args) {

        try (
                Socket socket = new Socket("localhost", 5000);
                BufferedReader input = new BufferedReader(
                        new InputStreamReader(socket.getInputStream()));
                PrintWriter output = new PrintWriter(
                        socket.getOutputStream(), true);
                Scanner scanner = new Scanner(System.in)
        ) {

            System.out.println("Connecté au serveur Cyber Crisis.");

            System.out.print("Votre pseudo : ");
            String pseudo = scanner.nextLine().trim();

            System.out.print("Code de la salle : ");
            String roomCode = scanner.nextLine().trim();

            if (pseudo.isEmpty() || roomCode.isEmpty()
                    || pseudo.contains("|") || roomCode.contains("|")) {
                System.out.println("Pseudo ou code de salle invalide.");
                return;
            }

            output.println("JOIN|" + roomCode + "|" + pseudo);

            Thread receptionThread = new Thread(() -> {
                try {
                    String message;
                    while ((message = input.readLine()) != null) {
                        System.out.println("\n" + message);
                    }
                } catch (IOException e) {
                    System.out.println("Connexion fermée.");
                }
            });

            receptionThread.setDaemon(true);
            receptionThread.start();

            System.out.println("Tapez vos messages (/quit pour quitter).");

            while (scanner.hasNextLine()) {
                String message = scanner.nextLine();

                if (message.equalsIgnoreCase("/quit")) {
                    break;
                }

                output.println("MSG|" + message);
            }

            socket.close();
            System.out.println("Déconnexion du serveur.");

        } catch (IOException e) {
            System.out.println("Erreur client : " + e.getMessage());
        }
    }
}
