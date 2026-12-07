package fr.cybercrisis.shared.model;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * Vue d'une partie du point de vue d'UN joueur (rôle, infos privées, vote...).
 * Les noms des champs sont ceux attendus par l'interface Web : le serveur Web
 * peut donc les convertir en JSON sans règle de jeu supplémentaire.
 */
public class PlayerViewDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    public String code;
    public String status;          // WAITING | RUNNING | FINISHED
    public int round;              // 1 à 3
    public String roundName;
    public boolean isSpectator;    // toujours false (pas de spectateurs)
    public TextBlock scenario;
    public List<OptionView> options;
    public List<String> allowed;   // null, ou options autorisées au 2e vote
    public String myRole;
    public String privateInfo;     // visible uniquement par ce joueur
    public Capacity capacity;
    public Map<String, Integer> indicators; // security, availability, trust
    public String myVote;
    public int outcomeSeq;         // +1 à chaque round résolu
    public int tieSeq;             // +1 à chaque égalité
    public Outcome lastOutcome;
    public List<PlayerRow> players;

    public static class TextBlock implements Serializable {
        private static final long serialVersionUID = 1L;
        public String title;
        public String text;
    }

    public static class OptionView implements Serializable {
        private static final long serialVersionUID = 1L;
        public String id;
        public String label;
        public String desc;
    }

    public static class Capacity implements Serializable {
        private static final long serialVersionUID = 1L;
        public String name;
        public boolean used;
    }

    public static class Outcome implements Serializable {
        private static final long serialVersionUID = 1L;
        public int round;
        public String optionId;
        public String label;
        public Map<String, Integer> delta;
        public boolean tieBreak;
    }

    public static class PlayerRow implements Serializable {
        private static final long serialVersionUID = 1L;
        public String pseudo;
        public boolean voted;
        public boolean connected;
        public boolean me;
    }
}
