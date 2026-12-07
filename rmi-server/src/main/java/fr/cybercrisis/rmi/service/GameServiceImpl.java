package fr.cybercrisis.rmi.service;

import fr.cybercrisis.rmi.scenario.RoleContent;
import fr.cybercrisis.rmi.scenario.ScenarioManager;
import fr.cybercrisis.shared.enums.IndicatorType;
import fr.cybercrisis.shared.enums.PlayerRole;
import fr.cybercrisis.shared.model.*;
import fr.cybercrisis.shared.remote.GameServiceRemote;
import fr.cybercrisis.shared.scenario.Scenario;
import fr.cybercrisis.shared.scenario.ScenarioOption;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Serveur RMI : TOUTE la logique du jeu (salles, rôles, rounds, votes,
 * scores, reconnexion, transfert de l'hôte) vit ici.
 *
 * Concurrence : RMI traite chaque appel dans un thread différent. Toutes les
 * méthodes publiques sont donc synchronized : un seul thread à la fois modifie
 * l'état (un seul vote par joueur, scores cohérents).
 */
public class GameServiceImpl extends UnicastRemoteObject implements GameServiceRemote {

    private static final int MAX_PLAYERS = 4;
    private static final int MIN_PLAYERS = 2;
    private static final long INACTIVITY_MS = 20_000;       // sans signe de vie => déconnecté
    private static final long ABANDONED_MS = 10 * 60_000;   // salle abandonnée => supprimée
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final Pattern PSEUDO = Pattern.compile("[\\p{L}0-9_\\- ]{2,20}");
    private static final Pattern CODE = Pattern.compile("[A-Z0-9]{6}");

    private static final String VOTING = "VOTING";
    private static final String REVOTE = "REVOTE";

    /** Tout l'état d'une salle / partie. */
    private static class Game {
        final RoomDTO room;
        GameStateDTO state;                                    // null avant le lancement
        final Map<String, String> votes = new LinkedHashMap<>(); // playerId -> option
        int attempt = 1;                                       // 1er vote ou 2e vote (égalité)
        List<String> allowed = null;                           // options du 2e vote
        final Map<String, List<PlayerRole>> roles = new HashMap<>();
        final Set<String> capacityUsed = new HashSet<>();      // par round
        final Set<String> chatted = new HashSet<>();           // par round
        boolean protectTrust;                                  // capacité du Communicateur
        final List<PlayerViewDTO.Outcome> outcomes = new ArrayList<>();
        int tieSeq;
        final Map<String, Long> lastSeen = new HashMap<>();
        long emptySince = 0;

        Game(RoomDTO room) {
            this.room = room;
        }
    }

    private final Map<String, Game> games = new HashMap<>();
    private final ScenarioManager scenarioManager = new ScenarioManager();
    private final SecureRandom random = new SecureRandom();

    public GameServiceImpl() throws RemoteException {
        super(1100);

        // Vérifie régulièrement qui a disparu (onglet fermé, réseau coupé...).
        ScheduledExecutorService sweeper = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "rmi-sweeper");
            t.setDaemon(true);
            return t;
        });
        sweeper.scheduleAtFixedRate(this::sweepAll, 3, 3, TimeUnit.SECONDS);
    }

    // =====================================================================
    // Salles
    // =====================================================================

    @Override
    public synchronized RoomDTO createRoom(PlayerDTO host) throws RemoteException {

        checkPlayer(host);

        String code;
        do {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 6; i++) {
                sb.append(CODE_CHARS.charAt(random.nextInt(CODE_CHARS.length())));
            }
            code = sb.toString();
        } while (games.containsKey(code));

        PlayerDTO h = new PlayerDTO(host.getPlayerId(), host.getPseudo().trim(),
                null, 0, true);

        List<PlayerDTO> players = new ArrayList<>();
        players.add(h);

        Game g = new Game(new RoomDTO(code, h.getPlayerId(), players, false));
        g.lastSeen.put(h.getPlayerId(), now());
        games.put(code, g);

        return snapshot(g.room);
    }

    @Override
    public synchronized RoomDTO joinRoom(String roomCode, PlayerDTO player) throws RemoteException {

        Game g = need(roomCode);
        sweep(g);
        checkPlayer(player);

        RoomDTO room = g.room;

        if (room.isStarted()) {
            throw new RemoteException("La partie a déjà commencé.");
        }

        String pseudo = player.getPseudo().trim();

        for (PlayerDTO p : room.getPlayers()) {
            if (p.getPlayerId().equals(player.getPlayerId())) {
                throw new RemoteException("Ce joueur est déjà dans la salle.");
            }
            if (p.getPseudo().equalsIgnoreCase(pseudo)) {
                throw new RemoteException("Ce pseudo est déjà utilisé dans la salle.");
            }
        }

        if (room.getPlayers().size() >= MAX_PLAYERS) {
            throw new RemoteException("La salle est complète (4 joueurs maximum).");
        }

        room.getPlayers().add(new PlayerDTO(player.getPlayerId(), pseudo, null, 0, true));
        g.lastSeen.put(player.getPlayerId(), now());

        return snapshot(room);
    }

    @Override
    public synchronized RoomDTO getRoomInfo(String roomCode) throws RemoteException {
        Game g = need(roomCode);
        sweep(g);
        return snapshot(g.room);
    }

    @Override
    public synchronized boolean leaveRoom(String roomCode, String playerId) throws RemoteException {

        Game g = need(roomCode);
        PlayerDTO p = findPlayer(g, playerId);

        if (p == null) {
            throw new RemoteException("Joueur introuvable dans cette salle.");
        }

        dropPlayer(g, p);
        return true;
    }

    @Override
    public synchronized PlayerDTO reconnectPlayer(String roomCode, String playerId) throws RemoteException {

        Game g = need(roomCode);

        if (playerId == null || playerId.trim().isEmpty()) {
            throw new RemoteException("Identifiant du joueur invalide.");
        }

        PlayerDTO p = findPlayer(g, playerId);

        if (p == null) {
            throw new RemoteException("Joueur introuvable dans cette salle.");
        }

        heartbeat(g, p);
        return copy(p);
    }

    // =====================================================================
    // Démarrage et rôles
    // =====================================================================

    @Override
    public synchronized GameStateDTO startGame(String roomCode) throws RemoteException {

        Game g = need(roomCode);
        sweep(g);
        RoomDTO room = g.room;

        if (room.isStarted()) {
            throw new RemoteException("La partie a déjà commencé.");
        }

        if (room.getPlayers().size() < MIN_PLAYERS) {
            throw new RemoteException("Il faut au moins deux joueurs pour commencer.");
        }

        Scenario scenario = scenarioManager.getScenarioForRound(1);

        if (scenario == null) {
            throw new RemoteException("Scénario du premier round introuvable.");
        }

        assignRoles(g);
        room.setStarted(true);

        GameStateDTO state = new GameStateDTO(roomCode, 1, VOTING, 60, false);
        state.setScenarioId(scenario.getId());
        g.state = state;

        resetRound(g);

        long t = now();
        for (PlayerDTO p : room.getPlayers()) {
            p.setIndividualScore(0);
            g.lastSeen.put(p.getPlayerId(), t);
        }

        return snapshot(state);
    }

    // 4 joueurs : 1 rôle chacun ; 3 joueurs : 3 rôles ; 2 joueurs : 2 rôles chacun.
    private void assignRoles(Game g) {

        List<PlayerRole> pool = new ArrayList<>(Arrays.asList(PlayerRole.values()));
        Collections.shuffle(pool, random);

        List<PlayerDTO> players = g.room.getPlayers();
        int n = players.size();
        g.roles.clear();

        for (int i = 0; i < n; i++) {
            List<PlayerRole> mine = new ArrayList<>();

            if (n == 2) {
                mine.add(pool.get(i * 2));
                mine.add(pool.get(i * 2 + 1));
            } else {
                mine.add(pool.get(i));
            }

            g.roles.put(players.get(i).getPlayerId(), mine);
            players.get(i).setRole(mine.get(0));
        }
    }

    // =====================================================================
    // Votes
    // =====================================================================

    @Override
    public synchronized GameStateDTO submitVote(String roomCode, VoteDTO vote) throws RemoteException {

        Game g = need(roomCode);
        sweep(g);

        if (!g.room.isStarted() || g.state == null) {
            throw new RemoteException("La partie n'a pas démarré.");
        }

        if (vote == null || vote.getPlayerId() == null
                || vote.getSelectedOption() == null
                || vote.getSelectedOption().trim().isEmpty()) {
            throw new RemoteException("Vote invalide.");
        }

        GameStateDTO state = g.state;

        if (state.isGameOver() || !isVotingPhase(state)) {
            throw new RemoteException("Le vote n'est pas autorisé pendant cette phase.");
        }

        if (!roomCode.equals(vote.getRoomCode())
                || vote.getRoundNumber() != state.getRoundNumber()) {
            throw new RemoteException("Salle ou round incorrect.");
        }

        PlayerDTO p = findPlayer(g, vote.getPlayerId());

        if (p == null) {
            throw new RemoteException("Joueur introuvable.");
        }

        String option = vote.getSelectedOption().trim();

        if (findOption(currentScenario(g), option) == null) {
            throw new RemoteException("Option invalide.");
        }

        if (g.allowed != null && !g.allowed.contains(option)) {
            throw new RemoteException("Égalité : choisissez parmi les options restantes.");
        }

        if (g.votes.containsKey(p.getPlayerId())) {
            throw new RemoteException("Vous avez déjà voté pour ce round.");
        }

        heartbeat(g, p);
        g.votes.put(p.getPlayerId(), option);

        resolveIfComplete(g);

        return snapshot(state);
    }

    // Tous les joueurs connectés ont-ils voté ? Si oui, on tranche.
    private void resolveIfComplete(Game g) throws RemoteException {

        GameStateDTO state = g.state;

        if (state == null || state.isGameOver() || !isVotingPhase(state)) {
            return;
        }

        boolean anyone = false;

        for (PlayerDTO p : g.room.getPlayers()) {
            if (p.isConnected()) {
                anyone = true;
                if (!g.votes.containsKey(p.getPlayerId())) {
                    return; // il manque encore un vote
                }
            }
        }

        if (!anyone || g.votes.isEmpty()) {
            return;
        }

        // Compter les voix.
        Scenario scenario = currentScenario(g);
        Map<String, Integer> counts = new HashMap<>();

        for (String option : g.votes.values()) {
            counts.merge(option, 1, Integer::sum);
        }

        int max = Collections.max(counts.values());
        List<String> tied = new ArrayList<>();

        for (ScenarioOption o : scenario.getOptions()) {
            Integer c = counts.get(o.getId());
            if (c != null && c == max) {
                tied.add(o.getId());
            }
        }

        // Une seule option gagnante.
        if (tied.size() == 1) {
            adopt(g, tied.get(0), false);
            return;
        }

        // 1re égalité : nouveau vote entre les options à égalité.
        if (g.attempt == 1) {
            g.attempt = 2;
            g.allowed = tied;
            g.votes.clear();
            g.tieSeq++;
            state.setCurrentPhase(REVOTE);
            return;
        }

        // 2e égalité : la voix du Coordinateur tranche, sinon celle de l'hôte.
        String chosen = null;

        for (PlayerDTO p : g.room.getPlayers()) {
            List<PlayerRole> r = g.roles.get(p.getPlayerId());
            String v = g.votes.get(p.getPlayerId());
            if (r != null && r.contains(PlayerRole.COORDINATEUR) && v != null && tied.contains(v)) {
                chosen = v;
                break;
            }
        }

        if (chosen == null) {
            String hostVote = g.votes.get(g.room.getHostPlayerId());
            if (hostVote != null && tied.contains(hostVote)) {
                chosen = hostVote;
            }
        }

        adopt(g, chosen != null ? chosen : tied.get(0), true);
    }

    // Applique la décision, calcule les scores et passe au round suivant.
    private void adopt(Game g, String optionId, boolean tieBreak) throws RemoteException {

        GameStateDTO state = g.state;
        int round = state.getRoundNumber();
        ScenarioOption option = findOption(currentScenario(g), optionId);

        if (option == null) {
            throw new RemoteException("Solution inconnue pour ce scénario.");
        }

        int dSecurity = option.getSecurityEffect();
        int dAvailability = option.getAvailabilityEffect();
        int dTrust = option.getTrustEffect();

        // Capacité du Communicateur : un impact négatif sur la confiance est réduit de moitié.
        if (g.protectTrust && dTrust < 0) {
            dTrust = (int) Math.ceil(dTrust / 2.0);
        }

        Map<IndicatorType, Integer> ind = state.getIndicators();
        ind.put(IndicatorType.SECURITY, clamp(ind.get(IndicatorType.SECURITY) + dSecurity));
        ind.put(IndicatorType.AVAILABILITY, clamp(ind.get(IndicatorType.AVAILABILITY) + dAvailability));
        ind.put(IndicatorType.TRUST, clamp(ind.get(IndicatorType.TRUST) + dTrust));

        // Scores individuels : +10 vote, +10 capacité, +5 chat, +5 vote adopté.
        for (PlayerDTO p : g.room.getPlayers()) {
            String id = p.getPlayerId();
            String v = g.votes.get(id);

            if (v == null) {
                continue;
            }

            int points = 10
                    + (g.capacityUsed.contains(id) ? 10 : 0)
                    + (g.chatted.contains(id) ? 5 : 0)
                    + (v.equals(optionId) ? 5 : 0);

            p.setIndividualScore(p.getIndividualScore() + points);
        }

        PlayerViewDTO.Outcome outcome = new PlayerViewDTO.Outcome();
        outcome.round = round;
        outcome.optionId = optionId;
        outcome.label = option.getLabel();
        outcome.delta = new LinkedHashMap<>();
        outcome.delta.put("security", dSecurity);
        outcome.delta.put("availability", dAvailability);
        outcome.delta.put("trust", dTrust);
        outcome.tieBreak = tieBreak;
        g.outcomes.add(outcome);

        if (round >= 3) {
            state.setGameOver(true);
            state.setCurrentPhase("FINISHED");
            return;
        }

        int next = round + 1;
        Scenario scenario = scenarioManager.getScenarioForRound(next);

        if (scenario == null) {
            throw new RemoteException("Scénario du round suivant introuvable.");
        }

        state.setRoundNumber(next);
        state.setScenarioId(scenario.getId());
        state.setCurrentPhase(VOTING);
        resetRound(g);
    }

    // Remet à zéro tout ce qui dépend du round.
    private void resetRound(Game g) {
        g.votes.clear();
        g.attempt = 1;
        g.allowed = null;
        g.capacityUsed.clear();
        g.chatted.clear();
        g.protectTrust = false;
    }

    // =====================================================================
    // Capacités et chat
    // =====================================================================

    @Override
    public synchronized CapacityResultDTO useCapacity(String roomCode, String playerId) throws RemoteException {

        Game g = need(roomCode);
        sweep(g);
        PlayerDTO p = findPlayer(g, playerId);

        if (p == null) {
            throw new RemoteException("Joueur introuvable dans cette salle.");
        }

        GameStateDTO state = g.state;

        if (state == null || state.isGameOver() || !isVotingPhase(state)) {
            throw new RemoteException("La partie n'est pas en cours.");
        }

        if (g.capacityUsed.contains(playerId)) {
            throw new RemoteException("Capacité déjà utilisée pour ce round.");
        }

        List<PlayerRole> mine = g.roles.get(playerId);
        PlayerRole role = (mine == null || mine.isEmpty()) ? null : mine.get(0);

        if (role == null) {
            throw new RemoteException("Aucun rôle attribué.");
        }

        String message;
        boolean reset = false;

        switch (role) {
            case COORDINATEUR:
                if (g.votes.isEmpty()) {
                    throw new RemoteException("Aucun vote à annuler pour le moment.");
                }
                g.votes.clear();
                reset = true;
                message = "Nouveau vote demandé : tous les votes de ce round sont annulés.";
                break;

            case COMMUNICATEUR:
                g.protectTrust = true;
                message = "Votre communication limitera l'impact négatif sur la confiance.";
                break;

            default:
                message = RoleContent.hint(state.getScenarioId(), role);
                if (message == null) {
                    message = "Aucune information supplémentaire.";
                }
        }

        g.capacityUsed.add(playerId);
        heartbeat(g, p);

        return new CapacityResultDTO(message, reset);
    }

    @Override
    public synchronized void recordChatMessage(String roomCode, String pseudo) throws RemoteException {

        Game g = games.get(normalize(roomCode));

        if (g == null || g.state == null || g.state.isGameOver() || pseudo == null) {
            return;
        }

        for (PlayerDTO p : g.room.getPlayers()) {
            if (p.getPseudo().equalsIgnoreCase(pseudo.trim())) {
                g.chatted.add(p.getPlayerId());
                return;
            }
        }
    }

    // =====================================================================
    // Consultation de l'état
    // =====================================================================

    @Override
    public synchronized GameStateDTO getGameState(String roomCode) throws RemoteException {

        Game g = need(roomCode);

        if (g.state == null) {
            throw new RemoteException("État de la partie introuvable.");
        }

        return snapshot(g.state);
    }

    @Override
    public synchronized PlayerViewDTO getPlayerView(String roomCode, String playerId) throws RemoteException {

        Game g = need(roomCode);
        PlayerDTO me = findPlayer(g, playerId);

        if (me == null) {
            throw new RemoteException("Joueur introuvable dans cette salle.");
        }

        heartbeat(g, me);
        sweep(g);

        GameStateDTO state = g.state;
        PlayerViewDTO v = new PlayerViewDTO();

        v.code = g.room.getRoomCode();
        v.isSpectator = false;
        v.status = state == null ? "WAITING" : (state.isGameOver() ? "FINISHED" : "RUNNING");
        v.round = state == null ? 1 : Math.max(1, Math.min(3, state.getRoundNumber()));

        Scenario scenario = scenarioManager.getScenarioForRound(v.round);

        v.scenario = new PlayerViewDTO.TextBlock();
        v.scenario.title = scenario == null ? "" : scenario.getTitle();
        v.scenario.text = scenario == null ? "" : scenario.getDescription();
        v.roundName = roundName(scenario);

        v.options = new ArrayList<>();
        if (scenario != null) {
            for (ScenarioOption o : scenario.getOptions()) {
                PlayerViewDTO.OptionView ov = new PlayerViewDTO.OptionView();
                ov.id = o.getId();
                ov.label = o.getLabel();
                ov.desc = o.getLabel().equals(o.getDescription()) ? "" : o.getDescription();
                v.options.add(ov);
            }
        }

        v.allowed = g.allowed == null ? null : new ArrayList<>(g.allowed);

        // Rôle et informations privées : uniquement celles de CE joueur.
        List<PlayerRole> mine = g.roles.get(playerId);
        StringBuilder roleNames = new StringBuilder();
        StringBuilder infos = new StringBuilder();

        if (mine != null && scenario != null) {
            for (PlayerRole r : mine) {
                if (roleNames.length() > 0) {
                    roleNames.append(" + ");
                    infos.append(' ');
                }
                roleNames.append(RoleContent.display(r));
                infos.append(RoleContent.info(scenario.getId(), r));
            }
        }

        v.myRole = roleNames.toString();
        v.privateInfo = infos.toString();

        v.capacity = new PlayerViewDTO.Capacity();
        v.capacity.name = (mine == null || mine.isEmpty()) ? "" : RoleContent.capacityName(mine.get(0));
        v.capacity.used = g.capacityUsed.contains(playerId);

        v.indicators = indicatorMap(state);
        v.myVote = g.votes.get(playerId);
        v.outcomeSeq = g.outcomes.size();
        v.tieSeq = g.tieSeq;
        v.lastOutcome = g.outcomes.isEmpty() ? null : g.outcomes.get(g.outcomes.size() - 1);

        v.players = new ArrayList<>();
        for (PlayerDTO p : g.room.getPlayers()) {
            PlayerViewDTO.PlayerRow row = new PlayerViewDTO.PlayerRow();
            row.pseudo = p.getPseudo();
            row.voted = g.votes.containsKey(p.getPlayerId());
            row.connected = p.isConnected();
            row.me = p.getPlayerId().equals(playerId);
            v.players.add(row);
        }

        return v;
    }

    // =====================================================================
    // Résultats
    // =====================================================================

    @Override
    public synchronized GameResultDTO getGameResults(String roomCode) throws RemoteException {

        Game g = needFinished(roomCode);
        Map<IndicatorType, Integer> ind = g.state.getIndicators();
        int collective = collective(ind);

        return new GameResultDTO(
                roomCode,
                bestPlayer(g) == null ? null : bestPlayer(g).getPlayerId(),
                collective,
                3,
                isWin(collective, ind)
        );
    }

    @Override
    public synchronized FinalReportDTO getFinalReport(String roomCode) throws RemoteException {

        Game g = needFinished(roomCode);
        Map<IndicatorType, Integer> ind = g.state.getIndicators();
        int collective = collective(ind);

        FinalReportDTO r = new FinalReportDTO();
        r.collective = collective;
        r.win = isWin(collective, ind);
        r.indicators = indicatorMap(g.state);

        List<PlayerDTO> sorted = new ArrayList<>(g.room.getPlayers());
        sorted.sort((a, b) -> Integer.compare(b.getIndividualScore(), a.getIndividualScore()));

        r.ranking = new ArrayList<>();
        for (PlayerDTO p : sorted) {
            r.ranking.add(new FinalReportDTO.RankRow(p.getPseudo(), p.getIndividualScore()));
        }

        r.best = r.ranking.isEmpty() ? "" : r.ranking.get(0).pseudo;

        r.debrief = new FinalReportDTO.Debrief();
        r.debrief.good = RoleContent.DEBRIEF_GOOD;
        r.debrief.bad = RoleContent.DEBRIEF_BAD;
        r.debrief.remember = RoleContent.DEBRIEF_REMEMBER;

        return r;
    }

    @Override
    public synchronized Scenario getScenario(String scenarioId) throws RemoteException {

        Scenario scenario = scenarioManager.getScenario(scenarioId);

        if (scenario == null) {
            throw new RemoteException("Scénario introuvable.");
        }

        return scenario;
    }

    /**
     * Ancienne consultation après égalité : remplacée par la règle du cahier des
     * charges (voix du Coordinateur, sinon de l'hôte). La phase TIE_CONSULTATION
     * n'existe plus : cette méthode est conservée pour compatibilité de l'interface.
     */
    @Override
    public synchronized GameStateDTO submitTieConsultation(
            String roomCode, String playerId, String selectedOption) throws RemoteException {
        need(roomCode);
        throw new RemoteException("Aucune consultation n'est en cours.");
    }

    // =====================================================================
    // Déconnexions : signe de vie, transfert de l'hôte
    // =====================================================================

    private void heartbeat(Game g, PlayerDTO p) {
        p.setConnected(true);
        g.lastSeen.put(p.getPlayerId(), now());
        g.emptySince = 0;
    }

    private synchronized void sweepAll() {
        try {
            for (Game g : new ArrayList<>(games.values())) {
                sweep(g);
            }
        } catch (Exception e) {
            System.err.println("Erreur de surveillance des joueurs : " + e.getMessage());
        }
    }

    // Marque déconnectés les joueurs sans signe de vie, et supprime les salles abandonnées.
    private void sweep(Game g) {

        long t = now();

        for (PlayerDTO p : new ArrayList<>(g.room.getPlayers())) {
            long seen = g.lastSeen.getOrDefault(p.getPlayerId(), t);

            if (p.isConnected() && t - seen > INACTIVITY_MS) {
                dropPlayer(g, p);
            }
        }

        if (!games.containsKey(g.room.getRoomCode())) {
            return; // salle supprimée par dropPlayer
        }

        boolean anyConnected = false;
        for (PlayerDTO p : g.room.getPlayers()) {
            anyConnected |= p.isConnected();
        }

        if (anyConnected) {
            g.emptySince = 0;
        } else if (g.emptySince == 0) {
            g.emptySince = t;
        } else if (t - g.emptySince > ABANDONED_MS) {
            games.remove(g.room.getRoomCode());
        }
    }

    // Avant le lancement : on retire le joueur. Pendant la partie : on le marque
    // déconnecté et on garde son rôle et son score (reconnexion possible).
    private void dropPlayer(Game g, PlayerDTO p) {

        if (!g.room.isStarted()) {
            g.room.getPlayers().remove(p);
            g.lastSeen.remove(p.getPlayerId());

            if (g.room.getPlayers().isEmpty()) {
                games.remove(g.room.getRoomCode());
                return;
            }
        } else {
            p.setConnected(false);
        }

        transferHostIfNeeded(g);

        try {
            resolveIfComplete(g);
        } catch (RemoteException e) {
            System.err.println("Erreur de résolution : " + e.getMessage());
        }
    }

    // Si l'hôte est parti : un seul nouvel hôte parmi les joueurs connectés.
    private void transferHostIfNeeded(Game g) {

        PlayerDTO host = findPlayer(g, g.room.getHostPlayerId());

        if (host != null && host.isConnected()) {
            return;
        }

        for (PlayerDTO p : g.room.getPlayers()) {
            if (p.isConnected()) {
                g.room.setHostPlayerId(p.getPlayerId());
                return;
            }
        }
    }

    // =====================================================================
    // Utilitaires
    // =====================================================================

    private long now() {
        return System.currentTimeMillis();
    }

    private String normalize(String code) {
        return code == null ? "" : code.trim().toUpperCase();
    }

    private Game need(String roomCode) throws RemoteException {
        Game g = games.get(normalize(roomCode));

        if (g == null) {
            throw new RemoteException("Salle introuvable.");
        }

        return g;
    }

    private Game needFinished(String roomCode) throws RemoteException {
        Game g = need(roomCode);

        if (g.state == null) {
            throw new RemoteException("État de la partie introuvable.");
        }

        if (!g.state.isGameOver()) {
            throw new RemoteException("La partie n'est pas encore terminée.");
        }

        return g;
    }

    private void checkPlayer(PlayerDTO p) throws RemoteException {

        if (p == null || p.getPlayerId() == null || p.getPlayerId().trim().isEmpty()) {
            throw new RemoteException("Informations du joueur invalides.");
        }

        if (p.getPseudo() == null || !PSEUDO.matcher(p.getPseudo().trim()).matches()) {
            throw new RemoteException(
                    "Pseudo invalide : 2 à 20 caractères (lettres, chiffres, - et _).");
        }
    }

    private PlayerDTO findPlayer(Game g, String playerId) {

        if (playerId == null) {
            return null;
        }

        for (PlayerDTO p : g.room.getPlayers()) {
            if (p.getPlayerId().equals(playerId)) {
                return p;
            }
        }

        return null;
    }

    private boolean isVotingPhase(GameStateDTO s) {
        return VOTING.equals(s.getCurrentPhase()) || REVOTE.equals(s.getCurrentPhase());
    }

    private Scenario currentScenario(Game g) throws RemoteException {
        Scenario s = scenarioManager.getScenario(g.state.getScenarioId());

        if (s == null) {
            throw new RemoteException("Scénario actuel introuvable.");
        }

        return s;
    }

    private ScenarioOption findOption(Scenario scenario, String optionId) {

        for (ScenarioOption o : scenario.getOptions()) {
            if (o.getId().equals(optionId)) {
                return o;
            }
        }

        return null;
    }

    private String roundName(Scenario scenario) {

        if (scenario == null) {
            return "";
        }

        switch (scenario.getPhase()) {
            case "IDENTIFICATION": return "Identification";
            case "INTERVENTION": return "Intervention";
            case "RECUPERATION": return "Récupération";
            default: return scenario.getPhase();
        }
    }

    private Map<String, Integer> indicatorMap(GameStateDTO state) {

        Map<String, Integer> m = new LinkedHashMap<>();
        Map<IndicatorType, Integer> ind = state == null ? null : state.getIndicators();

        m.put("security", ind == null ? 50 : ind.get(IndicatorType.SECURITY));
        m.put("availability", ind == null ? 50 : ind.get(IndicatorType.AVAILABILITY));
        m.put("trust", ind == null ? 50 : ind.get(IndicatorType.TRUST));

        return m;
    }

    private int collective(Map<IndicatorType, Integer> ind) {
        return (int) Math.round((ind.get(IndicatorType.SECURITY)
                + ind.get(IndicatorType.AVAILABILITY)
                + ind.get(IndicatorType.TRUST)) / 3.0);
    }

    // Victoire : score collectif >= 60 et aucun indicateur sous 30.
    private boolean isWin(int collective, Map<IndicatorType, Integer> ind) {
        return collective >= 60
                && ind.get(IndicatorType.SECURITY) >= 30
                && ind.get(IndicatorType.AVAILABILITY) >= 30
                && ind.get(IndicatorType.TRUST) >= 30;
    }

    private PlayerDTO bestPlayer(Game g) {
        PlayerDTO best = null;

        for (PlayerDTO p : g.room.getPlayers()) {
            if (best == null || p.getIndividualScore() > best.getIndividualScore()) {
                best = p;
            }
        }

        return best;
    }

    private int clamp(int value) {
        return Math.max(0, Math.min(100, value));
    }

    // Copies envoyées au client : on ne sérialise jamais l'objet vivant
    // pendant qu'un autre thread peut le modifier.
    private PlayerDTO copy(PlayerDTO p) {
        return new PlayerDTO(p.getPlayerId(), p.getPseudo(), p.getRole(),
                p.getIndividualScore(), p.isConnected());
    }

    private RoomDTO snapshot(RoomDTO room) {
        List<PlayerDTO> players = new ArrayList<>();

        for (PlayerDTO p : room.getPlayers()) {
            players.add(copy(p));
        }

        return new RoomDTO(room.getRoomCode(), room.getHostPlayerId(), players, room.isStarted());
    }

    private GameStateDTO snapshot(GameStateDTO s) {
        GameStateDTO c = new GameStateDTO(s.getRoomCode(), s.getRoundNumber(),
                s.getCurrentPhase(), s.getRemainingTime(), s.isGameOver());
        c.setScenarioId(s.getScenarioId());
        c.setIndicators(s.getIndicators());
        return c;
    }
}