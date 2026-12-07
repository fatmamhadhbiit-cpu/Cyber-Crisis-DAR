package fr.cybercrisis.rmi.server;

import fr.cybercrisis.rmi.service.GameServiceImpl;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class RmiServer {

    public static void main(String[] args) {

        // Test sur une seule machine : évite les problèmes d'adresse (VPN, Wi-Fi...).
        // Pour un test entre deux machines : -Djava.rmi.server.hostname=IP_DE_CETTE_MACHINE
        if (System.getProperty("java.rmi.server.hostname") == null) {
            System.setProperty("java.rmi.server.hostname", "localhost");
        }

        try {
            // Créer le registre RMI sur le port 1099.
            Registry registry = LocateRegistry.createRegistry(1099);

            // Créer le service distant.
            GameServiceImpl gameService = new GameServiceImpl();

            // Enregistrer le service dans le registre.
            registry.rebind("CyberCrisisService", gameService);

            System.out.println("Serveur RMI démarré sur le port 1099.");
            System.out.println("Service CyberCrisisService prêt.");

        } catch (Exception e) {
            System.err.println("Erreur lors du démarrage du serveur RMI : "
                    + e.getMessage());
            e.printStackTrace();
        }
    }
}