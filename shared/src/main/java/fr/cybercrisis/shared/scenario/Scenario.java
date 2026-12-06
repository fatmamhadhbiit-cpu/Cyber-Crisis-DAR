package fr.cybercrisis.shared.scenario;

import java.io.Serializable;
import java.util.List;

// Représenter un scénario du jeu Cyber Crisis.
public class Scenario implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String title;
    private String description;
    private String phase;
    private List<ScenarioOption> options;

    public Scenario() {
    }

    public Scenario(
            String id,
            String title,
            String description,
            String phase,
            List<ScenarioOption> options
    ) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.phase = phase;
        this.options = options;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getPhase() {
        return phase;
    }

    public void setPhase(String phase) {
        this.phase = phase;
    }

    public List<ScenarioOption> getOptions() {
        return options;
    }

    public void setOptions(List<ScenarioOption> options) {
        this.options = options;
    }
}
