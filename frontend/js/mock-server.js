'use strict';

/* ==========================================================================
   SERVEUR SIMULE (mode demo)
   Il imite le serveur RMI : salles, roles, votes et scores.
   Les joueurs et spectateurs sont geres separement.
   ========================================================================== */

const MockServer = (() => {

  const KEY = 'game';

  const ROLES = [
    'Analyste',
    'Technicien',
    'Communicateur',
    'Coordinateur'
  ];

  const CAPS = {
    Analyste: 'Révéler un indice',
    Technicien: 'Suggestion technique',
    Communicateur: 'Protéger la confiance',
    Coordinateur: 'Demander un nouveau vote'
  };

  const SCEN = [
    {
      name: 'Identification',
      title: 'Un email suspect circule',
      text: "Plusieurs employés ont reçu un message qui prétend venir du service paie, avec un lien à cliquer. Que faire en premier ?",
      options: [
        {
          id: 'A',
          label: "Analyser l'email",
          desc: "Examiner l'expéditeur et le lien avant d'agir.",
          fx: { security: 10, availability: 0, trust: 2 }
        },
        {
          id: 'B',
          label: 'Prévenir les employés',
          desc: 'Alerter tout le monde de ne pas cliquer.',
          fx: { security: 8, availability: 0, trust: 8 }
        },
        {
          id: 'C',
          label: 'Attendre de voir',
          desc: "Ne rien faire tant qu'il n'y a pas de dégâts.",
          fx: { security: -15, availability: 0, trust: -8 }
        }
      ],
      info: {
        Analyste: "L'adresse d'envoi imite le domaine officiel avec une lettre en moins.",
        Technicien: "Le lien mène vers une page de connexion hébergée à l’étranger.",
        Communicateur: "Trois employés ont déjà appelé le support, très inquiets.",
        Coordinateur: "Le message a été envoyé à 120 personnes à 08h42."
      },
      hint: {
        Analyste: "Indice : l'email vient d'un compte créé hier.",
        Technicien: 'Suggestion : bloquer le domaine au niveau du pare-feu.'
      }
    },
    {
      name: 'Intervention',
      title: '14 comptes sont compromis',
      text: 'Des employés ont saisi leur mot de passe sur la fausse page et le service paie ne répond plus. Quelle action en priorité ?',
      options: [
        {
          id: 'A',
          label: 'Isoler les postes',
          desc: 'Couper le réseau des machines touchées.',
          fx: { security: 15, availability: -10, trust: 0 }
        },
        {
          id: 'B',
          label: 'Changer les mots de passe',
          desc: 'Réinitialiser les 14 comptes exposés.',
          fx: { security: 12, availability: -3, trust: 2 }
        },
        {
          id: 'C',
          label: 'Informer les employés',
          desc: 'Envoyer une alerte claire à toute l’équipe.',
          fx: { security: 4, availability: 0, trust: 14 }
        }
      ],
      info: {
        Analyste: 'Les connexions suspectes viennent toutes de la même adresse IP.',
        Technicien: 'Les 14 postes touchés sont sur le même réseau.',
        Communicateur: 'Des clients posent déjà des questions sur les réseaux sociaux.',
        Coordinateur: 'Il reste deux heures avant la clôture de la paie.'
      },
      hint: {
        Analyste: "Indice : un seul compte administrateur est touché.",
        Technicien: "Suggestion : isoler le réseau avant de réinitialiser."
      }
    },
    {
      name: 'Récupération',
      title: 'Le service paie est de retour',
      text: 'La menace est contenue. Il faut rétablir la situation et éviter que cela se reproduise. Quelle est la priorité ?',
      options: [
        {
          id: 'A',
          label: 'Restaurer la sauvegarde',
          desc: 'Remettre les données saines en service.',
          fx: { security: 5, availability: 18, trust: 4 }
        },
        {
          id: 'B',
          label: 'Former les équipes',
          desc: 'Apprendre à reconnaître le phishing.',
          fx: { security: 14, availability: 0, trust: 8 }
        },
        {
          id: 'C',
          label: 'Informer les clients',
          desc: 'Publier un communiqué transparent.',
          fx: { security: 0, availability: 0, trust: 16 }
        }
      ],
      info: {
        Analyste: "Aucune donnée n'a été volée selon les journaux.",
        Technicien: 'La dernière sauvegarde saine date de la veille à 22h.',
        Communicateur: 'Deux clients importants demandent un compte rendu.',
        Coordinateur: "Le budget permet une seule action majeure aujourd'hui."
      },
      hint: {
        Analyste: "Indice : sans formation, le même scénario peut se reproduire.",
        Technicien: 'Suggestion : tester la sauvegarde avant de restaurer.'
      }
    }
  ];

  const DEBRIEF = {
    good: "Vérifier l'adresse de l'expéditeur, signaler les messages suspects et isoler vite les postes touchés.",
    bad: "Saisir son mot de passe depuis un lien reçu par email, ou attendre sans réagir.",
    remember: 'Isoler d’abord, informer ensuite, puis corriger et former.'
  };

  // -------------------------------------------------------------------------
  // Utilitaires
  // -------------------------------------------------------------------------

  const uid = () =>
      Math.random().toString(36).slice(2, 9);

  const rcode = () => {
    const a = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';

    return Array.from(
        { length: 6 },
        () => a[Math.floor(Math.random() * a.length)]
    ).join('');
  };

  const fail = (message) => {
    throw new Error(message);
  };

  const net = () => CC.sleep(90);

  const clamp = (n) =>
      Math.max(0, Math.min(100, n));

  const mk = (pseudo) => ({
    id: uid(),
    pseudo: pseudo.trim(),
    connected: true,
    score: 0,
    roles: []
  });

  // On récupère la partie et on nettoie les anciens Bots.
  const load = () => {
    const g = CC.store.get(KEY);

    if (!g) return null;

    if (!Array.isArray(g.players)) {
      g.players = [];
    }

    if (!Array.isArray(g.spectators)) {
      g.spectators = [];
    }

    // Supprimer les anciens joueurs fictifs.
    const oldLength = g.players.length;

    g.players = g.players.filter((p) => !p.bot);

    // Compatibilité avec les anciennes parties.
    if (oldLength !== g.players.length) {
      if (!g.players.some((p) => p.id === g.hostId)) {
        g.hostId = g.players[0]?.id || null;
      }
    }

    if (!g.spectators) {
      g.spectators = [];
    }

    return g;
  };

  const save = (g) => {
    CC.store.set(KEY, g);
  };

  const need = (id) => {
    const g = load();

    if (!g) {
      fail('Salle introuvable.');
    }

    const p = g.players.find((x) => x.id === id);

    if (p) {
      return {
        g,
        p,
        isSpectator: false
      };
    }

    const spectator = g.spectators.find((x) => x.id === id);

    if (spectator) {
      return {
        g,
        p: spectator,
        isSpectator: true
      };
    }

    fail('Utilisateur introuvable : revenez à l’accueil.');
  };

  const roomDTO = (g) => ({
    code: g.code,
    hostId: g.hostId,
    started: g.status !== 'WAITING',
    maxPlayers: 4,

    players: g.players.map((p) => ({
      id: p.id,
      pseudo: p.pseudo,
      connected: p.connected
    })),

    spectators: g.spectators.map((p) => ({
      id: p.id,
      pseudo: p.pseudo,
      connected: p.connected
    })),

    spectatorCount: g.spectators.length
  });

  const newGame = (code, host) => ({
    code,
    hostId: host.id,
    status: 'WAITING',
    round: 0,

    players: [host],
    spectators: [],

    votes: {},
    revote: {},
    cap: {},
    msgs: {},
    protect: {},
    outcomes: [],
    tieSeq: 0,

    ind: {
      security: 50,
      availability: 50,
      trust: 50
    }
  });

  // -------------------------------------------------------------------------
  // Création et entrée dans une salle
  // -------------------------------------------------------------------------

  async function createRoom(pseudo) {
    await net();

    if (!CC.validPseudo(pseudo)) {
      fail('Pseudo invalide : 2 à 20 caractères (lettres, chiffres, - et _).');
    }

    const me = mk(pseudo);
    const g = newGame(rcode(), me);

    save(g);

    return {
      playerId: me.id,
      room: roomDTO(g),
      isSpectator: false
    };
  }

  async function joinRoom(code, pseudo) {
    await net();

    if (!CC.validPseudo(pseudo)) {
      fail('Pseudo invalide : 2 à 20 caractères (lettres, chiffres, - et _).');
    }

    if (!CC.validCode(code)) {
      fail('Code invalide : 6 caractères (lettres et chiffres).');
    }

    code = code.trim().toUpperCase();

    const g = load();

    // Ne jamais créer une salle fictive.
    if (!g || g.code !== code) {
      fail('Salle introuvable. Vérifiez le code de la salle.');
    }

    const normalizedPseudo = pseudo.trim().toLowerCase();

    const alreadyExists =
        g.players.some((p) => p.pseudo.toLowerCase() === normalizedPseudo) ||
        g.spectators.some((p) => p.pseudo.toLowerCase() === normalizedPseudo);

    if (alreadyExists) {
      fail('Ce pseudo est déjà utilisé dans cette salle.');
    }

    const me = mk(pseudo);

    // Si la partie a commencé, le nouvel arrivant devient Spectateur.
    if (g.status !== 'WAITING') {
      g.spectators.push(me);

      save(g);

      return {
        playerId: me.id,
        room: roomDTO(g),
        isSpectator: true
      };
    }

    // Avant le lancement : maximum 4 joueurs.
    if (g.players.length >= 4) {
      fail('Salle pleine : 4 joueurs maximum.');
    }

    g.players.push(me);

    save(g);

    return {
      playerId: me.id,
      room: roomDTO(g),
      isSpectator: false
    };
  }

  async function getRoom(code) {
    await net();

    const g = load();

    if (!g || g.code !== code.trim().toUpperCase()) {
      fail('Salle introuvable.');
    }

    return roomDTO(g);
  }

  // -------------------------------------------------------------------------
  // Lancement de la partie
  // -------------------------------------------------------------------------

  async function startGame(code, playerId) {
    await net();

    const { g, isSpectator } = need(playerId);

    if (isSpectator) {
      fail('Un spectateur ne peut pas lancer la partie.');
    }

    if (g.code !== code.trim().toUpperCase()) {
      fail('Code de salle incorrect.');
    }

    if (g.status !== 'WAITING') {
      fail('La partie a déjà commencé.');
    }

    if (g.hostId !== playerId) {
      fail("Seul l'hôte peut lancer la partie.");
    }

    if (g.players.length < 2) {
      fail('Il faut au moins 2 joueurs.');
    }

    const L = [...ROLES].sort(() => Math.random() - 0.5);
    const n = g.players.length;

    g.players.forEach((p, i) => {
      p.roles = n === 2
          ? [L[i * 2], L[i * 2 + 1]]
          : [L[i]];
    });

    g.status = 'RUNNING';
    g.round = 1;

    save(g);

    return roomDTO(g);
  }

  // -------------------------------------------------------------------------
  // Etat de la partie
  // -------------------------------------------------------------------------

  async function getState(playerId) {
    await net();

    const { g, p, isSpectator } = need(playerId);

    const r = Math.min(Math.max(g.round, 1), 3);
    const sc = SCEN[r - 1];
    const votes = g.votes[r] || {};

    const last = g.outcomes[g.outcomes.length - 1] || null;

    // Etat public d'un spectateur.
    if (isSpectator) {
      return {
        code: g.code,
        status: g.status,
        round: r,
        roundName: sc.name,

        isSpectator: true,

        scenario: {
          title: sc.title,
          text: sc.text
        },

        options: sc.options.map((o) => ({
          id: o.id,
          label: o.label,
          desc: o.desc
        })),

        allowed: g.revote[r] || null,

        myRole: '',
        privateInfo: '',

        capacity: {
          name: '',
          used: true
        },

        indicators: { ...g.ind },

        myVote: null,

        outcomeSeq: g.outcomes.length,
        tieSeq: g.tieSeq,
        lastOutcome: last,

        players: g.players.map((q) => ({
          pseudo: q.pseudo,
          voted: !!votes[q.id],
          connected: q.connected,
          me: false
        }))
      };
    }

    // Etat normal d'un joueur.
    return {
      code: g.code,
      status: g.status,
      round: r,
      roundName: sc.name,

      isSpectator: false,

      scenario: {
        title: sc.title,
        text: sc.text
      },

      options: sc.options.map((o) => ({
        id: o.id,
        label: o.label,
        desc: o.desc
      })),

      allowed: g.revote[r] || null,

      myRole: p.roles.join(' + '),

      privateInfo: p.roles
          .map((x) => sc.info[x])
          .join(' '),

      capacity: {
        name: CAPS[p.roles[0]] || '',
        used: !!(g.cap[r] && g.cap[r][p.id])
      },

      indicators: { ...g.ind },

      myVote: votes[p.id] || null,

      outcomeSeq: g.outcomes.length,
      tieSeq: g.tieSeq,
      lastOutcome: last,

      players: g.players.map((q) => ({
        pseudo: q.pseudo,
        voted: !!votes[q.id],
        connected: q.connected,
        me: q.id === p.id
      }))
    };
  }

  // -------------------------------------------------------------------------
  // Calcul des votes
  // -------------------------------------------------------------------------

  function resolve(g) {
    const r = g.round;
    const sc = SCEN[r - 1];
    const votes = g.votes[r] || {};

    // Seuls les vrais joueurs participent au vote.
    const activePlayers = g.players.filter((p) => p.connected);

    if (
        !activePlayers.length ||
        activePlayers.some((p) => !votes[p.id])
    ) {
      return;
    }

    const cnt = {};

    Object.values(votes).forEach((v) => {
      cnt[v] = (cnt[v] || 0) + 1;
    });

    const max = Math.max(...Object.values(cnt));

    const tied = Object.keys(cnt).filter(
        (k) => cnt[k] === max
    );

    let adopted = tied[0];
    let tieBreak = false;

    if (tied.length > 1) {

      if (!g.revote[r]) {
        g.revote[r] = tied;
        g.votes[r] = {};
        g.tieSeq++;

        return;
      }

      const coord = g.players.find(
          (p) =>
              p.roles.includes('Coordinateur') &&
              tied.includes(votes[p.id])
      );

      const host = g.players.find(
          (p) => p.id === g.hostId
      );

      adopted = coord
          ? votes[coord.id]
          : (
              host && tied.includes(votes[host.id])
                  ? votes[host.id]
                  : tied[0]
          );

      tieBreak = true;
    }

    const opt = sc.options.find(
        (o) => o.id === adopted
    );

    const fx = { ...opt.fx };

    if (g.protect[r] && fx.trust < 0) {
      fx.trust = Math.ceil(fx.trust / 2);
    }

    Object.keys(fx).forEach((k) => {
      g.ind[k] = clamp(g.ind[k] + fx[k]);
    });

    // Les spectateurs ne sont jamais inclus dans les scores.
    g.players.forEach((p) => {
      if (!votes[p.id]) return;

      p.score +=
          10 +
          ((g.cap[r] && g.cap[r][p.id]) ? 10 : 0) +
          ((g.msgs[r] && g.msgs[r][p.id]) ? 5 : 0) +
          (votes[p.id] === adopted ? 5 : 0);
    });

    g.outcomes.push({
      round: r,
      optionId: adopted,
      label: opt.label,
      delta: fx,
      tieBreak
    });

    if (r < 3) {
      g.round++;
    } else {
      g.status = 'FINISHED';
    }
  }

  // -------------------------------------------------------------------------
  // Vote
  // -------------------------------------------------------------------------

  async function vote(playerId, optionId) {
    await net();

    const { g, p, isSpectator } = need(playerId);

    if (isSpectator) {
      fail('Les spectateurs ne peuvent pas voter.');
    }

    if (g.status !== 'RUNNING') {
      fail("La partie n'est pas en cours.");
    }

    const r = g.round;

    g.votes[r] = g.votes[r] || {};

    if (g.votes[r][p.id]) {
      fail('Vous avez déjà voté pour ce round.');
    }

    if (!SCEN[r - 1].options.some((o) => o.id === optionId)) {
      fail('Option invalide.');
    }

    if (
        g.revote[r] &&
        !g.revote[r].includes(optionId)
    ) {
      fail('Choisissez parmi les options à égalité.');
    }

    g.votes[r][p.id] = optionId;

    resolve(g);

    save(g);

    return { ok: true };
  }

  // -------------------------------------------------------------------------
  // Capacités des rôles
  // -------------------------------------------------------------------------

  async function useCapacity(playerId) {
    await net();

    const { g, p, isSpectator } = need(playerId);

    if (isSpectator) {
      fail('Les spectateurs ne peuvent pas utiliser de capacité.');
    }

    if (g.status !== 'RUNNING') {
      fail("La partie n'est pas en cours.");
    }

    const r = g.round;
    const role = p.roles[0];

    g.cap[r] = g.cap[r] || {};

    if (g.cap[r][p.id]) {
      fail('Capacité déjà utilisée pour ce round.');
    }

    let message;
    let resetVote = false;

    if (role === 'Coordinateur') {

      if (
          !g.votes[r] ||
          !Object.keys(g.votes[r]).length
      ) {
        fail('Aucun vote à annuler pour le moment.');
      }

      g.votes[r] = {};

      resetVote = true;

      message = 'Nouveau vote demandé : tous les votes de ce round sont annulés.';

    } else if (role === 'Communicateur') {

      g.protect[r] = true;

      message = "Votre communication limitera l'impact négatif sur la confiance.";

    } else {

      message = SCEN[r - 1].hint[role];
    }

    g.cap[r][p.id] = true;

    save(g);

    return {
      message,
      resetVote
    };
  }

  // -------------------------------------------------------------------------
  // Chat : participation au score
  // -------------------------------------------------------------------------

  function noteChat(playerId) {
    const g = load();

    if (!g) return;

    const p = g.players.find(
        (x) => x.id === playerId
    );

    // Un spectateur ne reçoit pas de points de participation.
    if (!p) return;

    g.msgs[g.round] = g.msgs[g.round] || {};

    g.msgs[g.round][p.id] = true;

    save(g);
  }

  // -------------------------------------------------------------------------
  // Résultats
  // -------------------------------------------------------------------------

  async function getResults(playerId) {
    await net();

    const { g } = need(playerId);

    if (g.status !== 'FINISHED') {
      fail("La partie n'est pas terminée.");
    }

    const v = Object.values(g.ind);

    const collective = Math.round(
        (v[0] + v[1] + v[2]) / 3
    );

    // Classement des joueurs uniquement.
    const ranking = g.players
        .map((p) => ({
          pseudo: p.pseudo,
          score: p.score
        }))
        .sort((a, b) => b.score - a.score);

    return {
      win: collective >= 60 && v.every((x) => x >= 30),
      collective,
      indicators: { ...g.ind },
      ranking,
      best: ranking[0]?.pseudo || '',
      debrief: DEBRIEF
    };
  }

  // -------------------------------------------------------------------------
  // Déconnexion
  // -------------------------------------------------------------------------

  async function leave(code, playerId) {
    const g = load();

    if (!g) {
      return { ok: true };
    }

    const playerIndex = g.players.findIndex(
        (p) => p.id === playerId
    );

    if (playerIndex !== -1) {

      g.players.splice(playerIndex, 1);

      // Transfert de l'hôte au premier joueur restant.
      if (g.hostId === playerId) {
        g.hostId = g.players[0]?.id || null;
      }

    } else {

      // Le spectateur quitte simplement la salle.
      g.spectators = g.spectators.filter(
          (p) => p.id !== playerId
      );
    }

    save(g);

    return { ok: true };
  }

  async function reconnect(playerId) {
    return getState(playerId);
  }

  function reset() {
    CC.store.del(KEY);
  }

  // -------------------------------------------------------------------------
  // API publique
  // -------------------------------------------------------------------------

  return {
    createRoom,
    joinRoom,
    getRoom,
    startGame,
    getState,
    vote,
    useCapacity,
    getResults,
    leave,
    reconnect,
    noteChat,
    reset
  };

})();