package fr.cybercrisis.rmi.scenario;

import fr.cybercrisis.shared.enums.PlayerRole;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Contenu lié aux rôles : informations privées, indices des capacités et
 * bilan pédagogique. Tout est stocké côté serveur RMI : le navigateur ne
 * reçoit que ce qui concerne son propre rôle.
 */
public final class RoleContent {

    private RoleContent() { }

    // scénario -> rôle -> information privée
    private static final Map<String, Map<PlayerRole, String>> INFO = new HashMap<>();
    // scénario -> rôle -> indice donné par la capacité (Analyste, Technicien)
    private static final Map<String, Map<PlayerRole, String>> HINT = new HashMap<>();
    private static final Map<PlayerRole, String> CAPACITY = new EnumMap<>(PlayerRole.class);

    static {
        CAPACITY.put(PlayerRole.ANALYSTE, "Révéler un indice");
        CAPACITY.put(PlayerRole.TECHNICIEN, "Suggestion technique");
        CAPACITY.put(PlayerRole.COMMUNICATEUR, "Protéger la confiance");
        CAPACITY.put(PlayerRole.COORDINATEUR, "Demander un nouveau vote");

        add("PHISHING",
                "L'adresse d'envoi imite le domaine officiel avec une lettre en moins.",
                "Le lien mène vers une page de connexion hébergée à l'étranger.",
                "Trois employés ont déjà appelé le support, très inquiets.",
                "Le message a été envoyé à 120 personnes à 08h42.",
                "Indice : l'email vient d'un compte créé hier.",
                "Suggestion : bloquer le domaine au niveau du pare-feu.");

        add("MALWARE",
                "Les connexions suspectes viennent toutes de la même adresse IP.",
                "Les postes infectés sont tous sur le même réseau local.",
                "Des clients posent déjà des questions sur les réseaux sociaux.",
                "Le service paie doit clôturer dans deux heures.",
                "Indice : un seul compte administrateur est touché.",
                "Suggestion : isoler le réseau avant de nettoyer les postes.");

        add("RECOVERY",
                "Aucune donnée n'a été volée selon les journaux.",
                "La dernière sauvegarde saine date de la veille à 22h.",
                "Deux clients importants demandent un compte rendu.",
                "Le budget permet une seule action majeure aujourd'hui.",
                "Indice : sans mesures préventives, le même scénario peut se reproduire.",
                "Suggestion : tester la sauvegarde avant de restaurer.");
    }

    private static void add(String scenario, String analyste, String technicien,
                            String communicateur, String coordinateur,
                            String hintAnalyste, String hintTechnicien) {
        Map<PlayerRole, String> info = new EnumMap<>(PlayerRole.class);
        info.put(PlayerRole.ANALYSTE, analyste);
        info.put(PlayerRole.TECHNICIEN, technicien);
        info.put(PlayerRole.COMMUNICATEUR, communicateur);
        info.put(PlayerRole.COORDINATEUR, coordinateur);
        INFO.put(scenario, info);

        Map<PlayerRole, String> hint = new EnumMap<>(PlayerRole.class);
        hint.put(PlayerRole.ANALYSTE, hintAnalyste);
        hint.put(PlayerRole.TECHNICIEN, hintTechnicien);
        HINT.put(scenario, hint);
    }

    public static String info(String scenarioId, PlayerRole role) {
        Map<PlayerRole, String> m = INFO.get(scenarioId);
        return m == null ? "" : m.getOrDefault(role, "");
    }

    public static String hint(String scenarioId, PlayerRole role) {
        Map<PlayerRole, String> m = HINT.get(scenarioId);
        return m == null ? null : m.get(role);
    }

    public static String capacityName(PlayerRole role) {
        return CAPACITY.getOrDefault(role, "");
    }

    // Nom du rôle pour l'affichage : ANALYSTE -> Analyste.
    public static String display(PlayerRole role) {
        String n = role.name().toLowerCase();
        return Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    public static final String DEBRIEF_GOOD =
            "Bloquer vite les comptes suspects, isoler les systèmes infectés, "
                    + "restaurer depuis une sauvegarde vérifiée et informer les utilisateurs.";

    public static final String DEBRIEF_BAD =
            "Ignorer un courriel suspect ou continuer l'activité sans intervenir : "
                    + "la menace se propage et la confiance s'effondre.";

    public static final String DEBRIEF_REMEMBER =
            "Identifier, intervenir vite, puis récupérer et communiquer : chaque décision "
                    + "pèse sur la sécurité, la disponibilité et la confiance.";
}