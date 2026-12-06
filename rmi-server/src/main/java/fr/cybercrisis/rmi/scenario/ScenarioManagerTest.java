package fr.cybercrisis.rmi.scenario;
import fr.cybercrisis.shared.scenario.ScenarioOption;
import fr.cybercrisis.shared.scenario.Scenario;

public class ScenarioManagerTest {

    public static void main(String[] args) {

        // Créer le gestionnaire des scénarios.
        ScenarioManager manager = new ScenarioManager();

        // Tester les trois scénarios.
        for (int i = 1; i <= 3; i++) {

            Scenario scenario = manager.getScenarioForRound(i);

            if (scenario == null) {
                System.out.println("Erreur : scénario introuvable.");
                continue;
            }

            System.out.println("\nRound " + i + " : " + scenario.getTitle());

            // Afficher toutes les solutions proposées.
            for (ScenarioOption option : scenario.getOptions()) {

                System.out.println("Solution : " + option.getId());
                System.out.println("Description : " + option.getDescription());
                System.out.println("Sécurité : " + option.getSecurityEffect());
                System.out.println("Disponibilité : " + option.getAvailabilityEffect());
                System.out.println("Confiance : " + option.getTrustEffect());
                System.out.println("-----------------------------------");
            }
        }
    }
}
