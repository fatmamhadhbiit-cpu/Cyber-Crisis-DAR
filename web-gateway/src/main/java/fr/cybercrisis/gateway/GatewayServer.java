package fr.cybercrisis.gateway;

import com.sun.net.httpserver.HttpServer;
import fr.cybercrisis.gateway.controller.RoomController;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public class GatewayServer {

    private static final int PORT = 8080;

    public static void main(String[] args) {

        try {

            // Création du serveur HTTP
            HttpServer server = HttpServer.create(
                    new InetSocketAddress(PORT), 0
            );

            // Endpoint de test : vérifier que le Gateway fonctionne
            server.createContext("/api/health", exchange -> {

                String response =
                        "{\"status\":\"OK\",\"message\":\"Cyber Crisis Gateway is running\"}";

                exchange.getResponseHeaders().set(
                        "Content-Type",
                        "application/json; charset=UTF-8"
                );

                exchange.getResponseHeaders().set(
                        "Access-Control-Allow-Origin",
                        "*"
                );

                byte[] responseBytes =
                        response.getBytes(StandardCharsets.UTF_8);

                exchange.sendResponseHeaders(200, responseBytes.length);

                try (OutputStream output = exchange.getResponseBody()) {
                    output.write(responseBytes);
                }
            });

            // Gestion des salles
            RoomController roomController = new RoomController();

            server.createContext(
                    "/api/rooms",
                    roomController::handle
            );

            // Démarrage du serveur
            server.setExecutor(null);
            server.start();

            System.out.println("==================================");
            System.out.println("     CYBER CRISIS - WEB GATEWAY");
            System.out.println("==================================");
            System.out.println("Gateway démarré sur le port : " + PORT);
            System.out.println("Health : http://localhost:8080/api/health");
            System.out.println("Rooms  : http://localhost:8080/api/rooms");
            System.out.println("En attente des requêtes HTTP...");

        } catch (IOException e) {

            System.out.println(
                    "Erreur lors du démarrage du Gateway : "
                            + e.getMessage()
            );

            e.printStackTrace();
        }
    }
}
