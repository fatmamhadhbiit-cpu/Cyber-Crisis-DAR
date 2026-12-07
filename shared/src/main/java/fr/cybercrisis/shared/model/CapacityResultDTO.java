package fr.cybercrisis.shared.model;

import java.io.Serializable;

// Résultat de l'utilisation d'une capacité spéciale.
public class CapacityResultDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    public String message;     // texte affiché au joueur
    public boolean resetVote;  // true si les votes du round ont été annulés

    public CapacityResultDTO(String message, boolean resetVote) {
        this.message = message;
        this.resetVote = resetVote;
    }
}