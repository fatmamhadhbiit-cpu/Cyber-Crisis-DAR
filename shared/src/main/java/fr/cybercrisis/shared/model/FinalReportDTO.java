package fr.cybercrisis.shared.model;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

// Résultats finaux : verdict, scores, classement et bilan pédagogique.
public class FinalReportDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    public boolean win;
    public int collective;                  // score collectif sur 100
    public Map<String, Integer> indicators; // security, availability, trust
    public List<RankRow> ranking;           // classement individuel
    public String best;                     // meilleur contributeur
    public Debrief debrief;

    public static class RankRow implements Serializable {
        private static final long serialVersionUID = 1L;
        public String pseudo;
        public int score;

        public RankRow(String pseudo, int score) {
            this.pseudo = pseudo;
            this.score = score;
        }
    }

    public static class Debrief implements Serializable {
        private static final long serialVersionUID = 1L;
        public String good;
        public String bad;
        public String remember;
    }
}
