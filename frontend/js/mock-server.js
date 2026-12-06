'use strict';
/* ==========================================================================
   SERVEUR SIMULE (mode demo)
   Il imite ce que fera le vrai serveur RMI (Aya) : salles, roles, votes, scores.
   Il permet de tester TOUTES les pages sans backend.
   IMPORTANT : dans le vrai projet, ces regles vivent UNIQUEMENT cote serveur RMI.
   Quand le backend est pret : mettre MOCK = false dans api.js et supprimer ce fichier.
   ========================================================================== */
const MockServer = (() => {
  const KEY = 'game';
  const ROLES = ['Analyste', 'Technicien', 'Communicateur', 'Coordinateur'];
  const CAPS = { Analyste: 'Révéler un indice', Technicien: 'Suggestion technique', Communicateur: 'Protéger la confiance', Coordinateur: 'Demander un nouveau vote' };

  const SCEN = [
    {
      name: 'Identification', title: 'Un email suspect circule',
      text: "Plusieurs employés ont reçu un message qui prétend venir du service paie, avec un lien à cliquer. Que faire en premier ?",
      options: [
        { id: 'A', label: "Analyser l'email", desc: "Examiner l'expéditeur et le lien avant d'agir.", fx: { security: 10, availability: 0, trust: 2 } },
        { id: 'B', label: 'Prévenir les employés', desc: 'Alerter tout le monde de ne pas cliquer.', fx: { security: 8, availability: 0, trust: 8 } },
        { id: 'C', label: 'Attendre de voir', desc: "Ne rien faire tant qu'il n'y a pas de dégâts.", fx: { security: -15, availability: 0, trust: -8 } },
      ],
      info: {
        Analyste: "L'adresse d'envoi imite le domaine officiel avec une lettre en moins.",
        Technicien: 'Le lien mène vers une page de connexion hébergée à l’étranger.',
        Communicateur: 'Trois employés ont déjà appelé le support, très inquiets.',
        Coordinateur: 'Le message a été envoyé à 120 personnes à 08h42.',
      },
      hint: { Analyste: "Indice : l'email vient d'un compte créé hier.", Technicien: 'Suggestion : bloquer le domaine au niveau du pare-feu.' },
    },
    {
      name: 'Intervention', title: '14 comptes sont compromis',
      text: 'Des employés ont saisi leur mot de passe sur la fausse page et le service paie ne répond plus. Quelle action en priorité ?',
      options: [
        { id: 'A', label: 'Isoler les postes', desc: 'Couper le réseau des machines touchées.', fx: { security: 15, availability: -10, trust: 0 } },
        { id: 'B', label: 'Changer les mots de passe', desc: 'Réinitialiser les 14 comptes exposés.', fx: { security: 12, availability: -3, trust: 2 } },
        { id: 'C', label: 'Informer les employés', desc: 'Envoyer une alerte claire à toute l’équipe.', fx: { security: 4, availability: 0, trust: 14 } },
      ],
      info: {
        Analyste: 'Les connexions suspectes viennent toutes de la même adresse IP.',
        Technicien: 'Les 14 postes touchés sont sur le même réseau.',
        Communicateur: 'Des clients posent déjà des questions sur les réseaux sociaux.',
        Coordinateur: 'Il reste deux heures avant la clôture de la paie.',
      },
      hint: { Analyste: "Indice : un seul compte administrateur est touché.", Technicien: "Suggestion : isoler le réseau avant de réinitialiser." },
    },
    {
      name: 'Récupération', title: 'Le service paie est de retour',
      text: 'La menace est contenue. Il faut rétablir la situation et éviter que cela se reproduise. Quelle est la priorité ?',
      options: [
        { id: 'A', label: 'Restaurer la sauvegarde', desc: 'Remettre les données saines en service.', fx: { security: 5, availability: 18, trust: 4 } },
        { id: 'B', label: 'Former les équipes', desc: 'Apprendre à reconnaître le phishing.', fx: { security: 14, availability: 0, trust: 8 } },
        { id: 'C', label: 'Informer les clients', desc: 'Publier un communiqué transparent.', fx: { security: 0, availability: 0, trust: 16 } },
      ],
      info: {
        Analyste: "Aucune donnée n'a été volée selon les journaux.",
        Technicien: 'La dernière sauvegarde saine date de la veille à 22h.',
        Communicateur: 'Deux clients importants demandent un compte rendu.',
        Coordinateur: "Le budget permet une seule action majeure aujourd'hui.",
      },
      hint: { Analyste: "Indice : sans formation, le même scénario peut se reproduire.", Technicien: 'Suggestion : tester la sauvegarde avant de restaurer.' },
    },
  ];
  const DEBRIEF = {
    good: "Vérifier l'adresse de l'expéditeur, signaler les messages suspects et isoler vite les postes touchés.",
    bad: "Saisir son mot de passe depuis un lien reçu par email, ou attendre sans réagir.",
    remember: 'Isoler d’abord, informer ensuite, puis corriger et former.',
  };

  const uid = () => Math.random().toString(36).slice(2, 9);
  const rcode = () => { const a = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789'; return Array.from({ length: 6 }, () => a[Math.floor(Math.random() * a.length)]).join(''); };
  const load = () => CC.store.get(KEY);
  const save = (g) => CC.store.set(KEY, g);
  const fail = (m) => { throw new Error(m); };
  const net = () => CC.sleep(90); // simule le temps reseau
  const mk = (pseudo, bot) => ({ id: uid(), pseudo: pseudo.trim(), bot: !!bot, connected: true, score: 0, roles: [] });
  const clamp = (n) => Math.max(0, Math.min(100, n));
  const need = (id) => { const g = load(); if (!g) fail('Salle introuvable'); const p = g.players.find((x) => x.id === id); if (!p) fail('Joueur introuvable : revenez à l’accueil'); return { g, p }; };
  const roomDTO = (g) => ({ code: g.code, hostId: g.hostId, started: g.status !== 'WAITING', maxPlayers: 4, players: g.players.map((p) => ({ id: p.id, pseudo: p.pseudo, connected: p.connected })) });
  const newGame = (code, host) => ({ code, hostId: host.id, status: 'WAITING', round: 0, players: [host], votes: {}, revote: {}, cap: {}, msgs: {}, protect: {}, outcomes: [], tieSeq: 0, ind: { security: 50, availability: 50, trust: 50 } });

  async function createRoom(pseudo) {
    await net();
    if (!CC.validPseudo(pseudo)) fail('Pseudo invalide : 2 à 20 caractères (lettres, chiffres, - et _).');
    const me = mk(pseudo); const g = newGame(rcode(), me); save(g);
    return { playerId: me.id, room: roomDTO(g) };
  }

  async function joinRoom(code, pseudo) {
    await net();
    if (!CC.validPseudo(pseudo)) fail('Pseudo invalide : 2 à 20 caractères (lettres, chiffres, - et _).');
    if (!CC.validCode(code)) fail('Code invalide : 6 caractères (lettres et chiffres).');
    code = code.trim().toUpperCase();
    let g = load(), demo = false;
    if (!g || g.code !== code) { demo = true; // salle de demonstration : des joueurs sont deja presents
      const host = mk('Aya', true); g = newGame(code, host); g.players.push(mk('Fatma', true), mk('Sarra', true));
    }
    if (g.status !== 'WAITING') fail('La partie a déjà commencé.');
    if (g.players.length >= 4) fail('Salle pleine : 4 joueurs maximum.');
    if (g.players.some((p) => p.pseudo.toLowerCase() === pseudo.trim().toLowerCase())) fail('Ce pseudo est déjà pris dans la salle.');
    const me = mk(pseudo); g.players.push(me);
    if (demo) g.hostId = me.id; // demo : vous pouvez lancer la partie
    save(g);
    return { playerId: me.id, room: roomDTO(g) };
  }

  async function getRoom(code) { await net(); const g = load(); if (!g || g.code !== code) fail('Salle introuvable'); return roomDTO(g); }

  function simulateJoin(name) { // demo : un joueur arrive dans la salle
    const g = load();
    if (g && g.status === 'WAITING' && g.players.length < 4 && !g.players.some((p) => p.pseudo === name)) { g.players.push(mk(name, true)); save(g); }
  }

  async function startGame(code, playerId) {
    await net();
    const { g } = need(playerId);
    if (g.hostId !== playerId) fail("Seul l'hôte peut lancer la partie.");
    if (g.players.length < 2) fail('Il faut au moins 2 joueurs.');
    const L = [...ROLES].sort(() => Math.random() - 0.5), n = g.players.length;
    g.players.forEach((p, i) => { p.roles = n === 2 ? [L[i * 2], L[i * 2 + 1]] : [L[i]]; });
    g.status = 'RUNNING'; g.round = 1; save(g);
    return roomDTO(g);
  }

  async function getState(playerId) {
    await net();
    const { g, p } = need(playerId);
    const r = Math.min(Math.max(g.round, 1), 3), sc = SCEN[r - 1], votes = g.votes[r] || {};
    const last = g.outcomes[g.outcomes.length - 1] || null;
    return {
      code: g.code, status: g.status, round: r, roundName: sc.name, scenario: { title: sc.title, text: sc.text },
      options: sc.options.map((o) => ({ id: o.id, label: o.label, desc: o.desc })), allowed: g.revote[r] || null,
      myRole: p.roles.join(' + '), privateInfo: p.roles.map((x) => sc.info[x]).join(' '),
      capacity: { name: CAPS[p.roles[0]] || '', used: !!(g.cap[r] && g.cap[r][p.id]) },
      indicators: { ...g.ind }, myVote: votes[p.id] || null, outcomeSeq: g.outcomes.length, tieSeq: g.tieSeq, lastOutcome: last,
      players: g.players.map((q) => ({ pseudo: q.pseudo, voted: !!votes[q.id], connected: q.connected, me: q.id === p.id })),
    };
  }

  function resolve(g) {
    const r = g.round, sc = SCEN[r - 1], votes = g.votes[r] || {};
    const act = g.players.filter((p) => p.connected);
    if (!act.length || act.some((p) => !votes[p.id])) return;
    const cnt = {}; Object.values(votes).forEach((v) => { cnt[v] = (cnt[v] || 0) + 1; });
    const max = Math.max(...Object.values(cnt)), tied = Object.keys(cnt).filter((k) => cnt[k] === max);
    let adopted = tied[0], tieBreak = false;
    if (tied.length > 1) {
      if (!g.revote[r]) { g.revote[r] = tied; g.votes[r] = {}; g.tieSeq++; return; } // 1re egalite : nouveau vote
      const coord = g.players.find((p) => p.roles.includes('Coordinateur') && tied.includes(votes[p.id]));
      const host = g.players.find((p) => p.id === g.hostId);
      adopted = coord ? votes[coord.id] : (host && tied.includes(votes[host.id]) ? votes[host.id] : tied[0]); tieBreak = true; // 2e egalite : depart
    }
    const opt = sc.options.find((o) => o.id === adopted), fx = { ...opt.fx };
    if (g.protect[r] && fx.trust < 0) fx.trust = Math.ceil(fx.trust / 2);
    Object.keys(fx).forEach((k) => { g.ind[k] = clamp(g.ind[k] + fx[k]); });
    g.players.forEach((p) => { // bareme : vote 10, capacite 10, message 5, vote adopte 5
      if (!votes[p.id]) return;
      p.score += 10 + ((g.cap[r] && g.cap[r][p.id]) ? 10 : 0) + ((g.msgs[r] && g.msgs[r][p.id]) ? 5 : 0) + (votes[p.id] === adopted ? 5 : 0);
    });
    g.outcomes.push({ round: r, optionId: adopted, label: opt.label, delta: fx, tieBreak });
    if (r < 3) g.round++; else g.status = 'FINISHED';
  }

  async function vote(playerId, optionId) {
    await net();
    const { g, p } = need(playerId);
    if (g.status !== 'RUNNING') fail("La partie n'est pas en cours.");
    const r = g.round; g.votes[r] = g.votes[r] || {};
    if (g.votes[r][p.id]) fail('Vous avez déjà voté pour ce round.');
    if (!SCEN[r - 1].options.some((o) => o.id === optionId)) fail('Option invalide.');
    if (g.revote[r] && !g.revote[r].includes(optionId)) fail('Choisissez parmi les options à égalité.');
    g.votes[r][p.id] = optionId; resolve(g); save(g);
    return { ok: true };
  }

  async function useCapacity(playerId) {
    await net();
    const { g, p } = need(playerId);
    const r = g.round, role = p.roles[0]; g.cap[r] = g.cap[r] || {};
    if (g.cap[r][p.id]) fail('Capacité déjà utilisée pour ce round.');
    let message, resetVote = false;
    if (role === 'Coordinateur') {
      if (!g.votes[r] || !Object.keys(g.votes[r]).length) fail('Aucun vote à annuler pour le moment.');
      g.votes[r] = {}; resetVote = true; message = 'Nouveau vote demandé : tous les votes de ce round sont annulés.';
    } else if (role === 'Communicateur') { g.protect[r] = true; message = "Votre communication limitera l'impact négatif sur la confiance."; }
    else message = SCEN[r - 1].hint[role];
    g.cap[r][p.id] = true; save(g);
    return { message, resetVote };
  }

  function noteChat(playerId) { const g = load(); if (!g) return; const p = g.players.find((x) => x.id === playerId); if (!p) return; g.msgs[g.round] = g.msgs[g.round] || {}; g.msgs[g.round][p.id] = true; save(g); }

  function pendingBots() { const g = load(); if (!g || g.status !== 'RUNNING') return []; const v = g.votes[g.round] || {}; return g.players.filter((p) => p.bot && p.connected && !v[p.id]).map((p) => ({ id: p.id, pseudo: p.pseudo })); }
  function botChoice() {
    const g = load(), sc = SCEN[g.round - 1], ids = g.revote[g.round] || sc.options.map((o) => o.id);
    const sum = (o) => o.fx.security + o.fx.availability + o.fx.trust;
    const best = [...sc.options].filter((o) => ids.includes(o.id)).sort((a, b) => sum(b) - sum(a))[0].id;
    return Math.random() < 0.6 ? best : ids[Math.floor(Math.random() * ids.length)];
  }

  async function getResults(playerId) {
    await net();
    const { g } = need(playerId);
    if (g.status !== 'FINISHED') fail("La partie n'est pas terminée.");
    const v = Object.values(g.ind), collective = Math.round((v[0] + v[1] + v[2]) / 3);
    const ranking = g.players.map((p) => ({ pseudo: p.pseudo, score: p.score })).sort((a, b) => b.score - a.score);
    return { win: collective >= 60 && v.every((x) => x >= 30), collective, indicators: { ...g.ind }, ranking, best: ranking[0].pseudo, debrief: DEBRIEF };
  }

  async function leave(code, playerId) {
    const g = load(); if (!g) return { ok: true };
    g.players = g.players.filter((p) => p.id !== playerId);
    if (g.hostId === playerId && g.players[0]) g.hostId = g.players[0].id;
    save(g); return { ok: true };
  }
  async function reconnect(playerId) { return getState(playerId); }
  function reset() { CC.store.del(KEY); }

  return { createRoom, joinRoom, getRoom, startGame, getState, vote, useCapacity, getResults, leave, reconnect, simulateJoin, pendingBots, botChoice, noteChat, reset };
})();
