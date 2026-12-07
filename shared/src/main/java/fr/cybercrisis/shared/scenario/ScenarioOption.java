package fr.cybercrisis.shared.scenario;

import java.io.Serializable;

// Représenter une solution proposée pour un scénario.
public class ScenarioOption implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    // Titre court affiché sur le bouton de vote (optionnel).
    private String label;
    private String description;
    private int securityEffect;
    private int availabilityEffect;
    private int trustEffect;

    public ScenarioOption() {
    }

    public ScenarioOption(
            String id,
            String description,
            int securityEffect,
            int availabilityEffect,
            int trustEffect
    ) {
        this.id = id;
        this.description = description;
        this.securityEffect = securityEffect;
        this.availabilityEffect = availabilityEffect;
        this.trustEffect = trustEffect;
    }

    // Constructeur avec un titre court pour l'interface.
    public ScenarioOption(
            String id,
            String label,
            String description,
            int securityEffect,
            int availabilityEffect,
            int trustEffect
    ) {
        this(id, description, securityEffect, availabilityEffect, trustEffect);
        this.label = label;
    }

    // Titre court (ou la description si aucun titre n'est défini).
    public String getLabel() {
        return (label == null || label.isEmpty()) ? description : label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public int getSecurityEffect() {
        return securityEffect;
    }

    public void setSecurityEffect(int securityEffect) {
        this.securityEffect = securityEffect;
    }

    public int getAvailabilityEffect() {
        return availabilityEffect;
    }

    public void setAvailabilityEffect(int availabilityEffect) {
        this.availabilityEffect = availabilityEffect;
    }

    public int getTrustEffect() {
        return trustEffect;
    }

    public void setTrustEffect(int trustEffect) {
        this.trustEffect = trustEffect;
    }
}