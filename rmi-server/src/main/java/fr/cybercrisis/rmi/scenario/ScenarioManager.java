package fr.cybercrisis.rmi.scenario;

import fr.cybercrisis.shared.scenario.Scenario;
import fr.cybercrisis.shared.scenario.ScenarioOption;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// Gérer les scénarios et les solutions des trois rounds du jeu Cyber Crisis.
public class ScenarioManager {

    // Liste contenant tous les scénarios disponibles.
    private final List<Scenario> scenarios = new ArrayList<>();

    // Initialiser les scénarios au démarrage du gestionnaire.
    public ScenarioManager() {
        initializeScenarios();
    }

    // Ajouter les trois scénarios du jeu.
    private void initializeScenarios() {

        // =====================================================
        // ROUND 1 : IDENTIFICATION
        // Scénario : Attaque par phishing
        // =====================================================

        Scenario phishing = new Scenario(
                "PHISHING",
                "Attaque par phishing",
                "Des employés reçoivent un faux courriel "
                        + "qui cherche à voler leurs identifiants.",
                "IDENTIFICATION",

                Arrays.asList(
                        new ScenarioOption(
                                "BLOCK_ACCOUNTS",
                                "Bloquer les comptes suspects",
                                "Bloquer temporairement les comptes suspects.",
                                15, -5, -2
                        ),

                        new ScenarioOption(
                                "IGNORE_EMAIL",
                                "Ignorer le courriel",
                                "Ignorer le courriel suspect.",
                                -15, 0, -5
                        ),

                        new ScenarioOption(
                                "INFORM_USERS",
                                "Informer les utilisateurs",
                                "Informer les utilisateurs et les sensibiliser.",
                                5, 0, 10
                        )
                )
        );

        scenarios.add(phishing);


        // =====================================================
        // ROUND 2 : INTERVENTION
        // Scénario : Propagation d'un logiciel malveillant
        // =====================================================

        Scenario malware = new Scenario(
                "MALWARE",
                "Propagation d'un logiciel malveillant",
                "Un logiciel malveillant est détecté sur plusieurs "
                        + "ordinateurs de l'organisation. "
                        + "L'équipe doit intervenir rapidement "
                        + "pour limiter sa propagation.",
                "INTERVENTION",

                Arrays.asList(
                        new ScenarioOption(
                                "ISOLATE_SYSTEMS",
                                "Isoler les systèmes",
                                "Isoler immédiatement les systèmes infectés.",
                                15, -10, -2
                        ),

                        new ScenarioOption(
                                "ACTIVATE_PROTECTION",
                                "Renforcer la protection",
                                "Renforcer la protection et analyser les systèmes.",
                                10, 5, 5
                        ),

                        new ScenarioOption(
                                "CONTINUE_ACTIVITY",
                                "Continuer sans intervenir",
                                "Continuer l'activité sans intervention immédiate.",
                                -15, 5, -10
                        )
                )
        );

        scenarios.add(malware);


        // =====================================================
        // ROUND 3 : RECUPERATION
        // Scénario : Rétablissement après une cyberattaque
        // =====================================================

        Scenario recovery = new Scenario(
                "RECOVERY",
                "Rétablissement après une cyberattaque",
                "Après la maîtrise de l'incident, l'organisation "
                        + "doit restaurer ses services, vérifier "
                        + "la sécurité et informer les utilisateurs.",
                "RECUPERATION",

                Arrays.asList(
                        new ScenarioOption(
                                "RESTORE_BACKUP",
                                "Restaurer la sauvegarde",
                                "Restaurer les données à partir d'une sauvegarde vérifiée.",
                                5, 15, 5
                        ),

                        new ScenarioOption(
                                "AUDIT_SYSTEM",
                                "Auditer la sécurité",
                                "Effectuer un audit de sécurité avant la reprise.",
                                15, -5, 5
                        ),

                        new ScenarioOption(
                                "INFORM_USERS",
                                "Informer les utilisateurs",
                                "Informer les utilisateurs sur l'incident et les mesures prises.",
                                0, 0, 15
                        )
                )
        );

        scenarios.add(recovery);
    }


    // Rechercher un scénario à partir de son identifiant.
    public Scenario getScenario(String scenarioId) {

        for (Scenario scenario : scenarios) {

            if (scenario.getId().equals(scenarioId)) {
                return scenario;
            }
        }

        // Retourner null si le scénario n'existe pas.
        return null;
    }


    // Récupérer le scénario correspondant au numéro du round.
    public Scenario getScenarioForRound(int roundNumber) {

        String phase;

        switch (roundNumber) {

            case 1:
                phase = "IDENTIFICATION";
                break;

            case 2:
                phase = "INTERVENTION";
                break;

            case 3:
                phase = "RECUPERATION";
                break;

            default:
                return null;
        }

        // Rechercher le scénario correspondant à la phase.
        for (Scenario scenario : scenarios) {

            if (scenario.getPhase().equals(phase)) {
                return scenario;
            }
        }

        return null;
    }


    // Retourner la liste de tous les scénarios disponibles.
    public List<Scenario> getAllScenarios() {

        return new ArrayList<>(scenarios);
    }
}