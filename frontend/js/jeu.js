'use strict';
(() => {
  const { $, $$, store, esc, sleep, setGauge, floatDelta } = CC;
  const pid = store.get('playerId'), code = store.get('code'), pseudo = store.get('pseudo');
  if (!pid || !code) { location.href = 'index.html'; return; }

  const IND = ['security', 'availability', 'trust'];
  const NAMES = { security: 'Sécurité', availability: 'Disponibilité', trust: 'Confiance' };
  const PALETTE = ['#F472B6', '#A78BFA', '#FFB020', '#7DB2FF'];
  const BOT_LINES = [
    ["J'ai vu que l'adresse de l'expéditeur est bizarre.", 'Ne cliquons sur rien avant de comprendre.', "Partagez vos infos, j'en ai une aussi."],
    ["Il faut agir vite, les comptes sont ouverts.", "Je pense qu'on doit d'abord limiter les dégâts.", 'Mon info dit que le réseau est partagé.'],
    ["Le service est revenu, il ne faut pas que ça recommence.", 'Les clients attendent une explication.', "Je vote pour la solution la plus durable."],
  ];

  let st = null, lastRound = 0, lastOutcome = null, lastTie = 0, selected = null, busy = false, ended = false, capBusy = false;
  const colorOf = (name) => (name === pseudo ? '#7DB2FF' : PALETTE[[...name].reduce((a, c) => a + c.charCodeAt(0), 0) % PALETTE.length]);

  /* ---------------- chat ---------------- */
  function addMsg(author, text) {
    const d = document.createElement('div');
    d.className = 'msg';
    const b = document.createElement('b'); b.style.color = colorOf(author); b.textContent = author;
    d.append(b, document.createTextNode(text));
    $('#chat').appendChild(d); $('#chat').scrollTop = 1e6;
  }
  function addSys(text) {
    const d = document.createElement('div'); d.className = 'msg sys'; d.textContent = text;
    $('#chat').appendChild(d); $('#chat').scrollTop = 1e6;
  }
  Chat.connect({ code, pseudo, onMessage: addMsg, onSystem: addSys });
  $('#chat-form').addEventListener('submit', (e) => {
    e.preventDefault();
    const i = $('#chat-in');
    if (Chat.send(i.value)) i.value = '';
  });
  window.addEventListener('pagehide', () => Chat.close());

  async function botChat(round) { // mode demo : les autres joueurs discutent
    if (!API.MOCK_CHAT) return;
    const others = st.players.filter((p) => !p.me).map((p) => p.pseudo);
    const lines = BOT_LINES[round - 1] || [];
    for (let i = 0; i < Math.min(lines.length, others.length + 1); i++) {
      await sleep(2500 + Math.random() * 4000);
      if (lastRound !== round || ended) return;
      const who = others[i % others.length]; if (!who) return;
      $('#typing').innerHTML = `${esc(who)} écrit<i></i><i></i><i></i>`;
      await sleep(1100);
      $('#typing').textContent = '';
      if (lastRound !== round || ended) return;
      Chat.botSay(who, lines[i]);
    }
  }

  /* ---------------- joueurs simules (demo) ---------------- */
  function scheduleBots() {
    if (!API.MOCK) return;
    MockServer.pendingBots().forEach((b) => {
      setTimeout(async () => {
        try { await API.vote(b.id, MockServer.botChoice()); } catch (e) { /* round deja termine ou vote deja fait */ }
        tick();
      }, (2500 + Math.random() * 5500) * CC.K);
    });
  }

  /* ---------------- affichage ---------------- */
  function renderGauges(ind, animate) { IND.forEach((k) => setGauge($('#g-' + k), ind[k], animate)); }

  function renderOptions(s) {
    $('#options').innerHTML = s.options.map((o) => `<button type="button" class="panel opt" data-id="${esc(o.id)}" aria-pressed="false"><span class="letter">${esc(o.id)}</span><b>${esc(o.label)}</b><small>${esc(o.desc)}</small></button>`).join('');
    $$('.opt').forEach((b) => b.addEventListener('click', () => { if (!st.myVote && !busy) { selected = b.dataset.id; renderLive(st); } }));
  }

  function renderLive(s) {
    const total = s.players.filter((p) => p.connected).length, done = s.players.filter((p) => p.voted && p.connected).length;
    $('#team-lb').textContent = `Équipe · vote ${done} / ${total}`;
    $('#team').innerHTML = s.players.map((p) => {
      const cls = !p.connected ? 'off' : p.voted ? 'voted' : 'wait', txt = !p.connected ? 'Déconnecté' : p.voted ? 'Voté' : 'En attente';
      return `<div class="team__row"><span style="color:${colorOf(p.pseudo)}">${esc(p.pseudo)}${p.me ? ' (vous)' : ''}</span><span class="s ${cls}">${txt}</span></div>`;
    }).join('');
    const choice = s.myVote || selected;
    $$('.opt').forEach((b) => {
      const id = b.dataset.id, allowed = !s.allowed || s.allowed.includes(id);
      b.classList.toggle('hidden', !allowed);
      b.classList.toggle('panel--selected', choice === id);
      b.setAttribute('aria-pressed', String(choice === id));
      b.disabled = !!s.myVote;
    });
    $('#confirm').disabled = !(selected && !s.myVote) || busy;
    $('#confirm').textContent = s.myVote ? 'Vote enregistré' : 'Confirmer le vote';
    $('#status').textContent = s.myVote ? `Votre choix : ${s.myVote}. En attente des autres joueurs (${done} / ${total}).` : (selected ? 'Confirmez votre choix pour voter.' : (s.allowed ? 'Égalité : votez à nouveau parmi les options restantes.' : 'Choisissez une option, puis confirmez.'));
    const cap = $('#cap'); cap.textContent = s.capacity.used ? 'Capacité utilisée' : 'Capacité · ' + s.capacity.name; cap.disabled = s.capacity.used || capBusy;
    renderGauges(s.indicators, true);
  }

  async function roundIntro(s) {
    $('#round-lb').textContent = `Round ${s.round} / 3`;
    $('#round-name').textContent = s.roundName;
    await CC.overlay($('#round-ov'), 'ROUND ' + String(s.round).padStart(2, '0'), s.roundName, 1700);
    $('#role-hex').innerHTML = CC.hexAvatar(s.myRole[0], '#4C1D95');
    $('#role-name').textContent = s.myRole;
    $('#sc-title').textContent = s.scenario.title;
    renderOptions(s); selected = null;
    addSys(`Round ${s.round} : ${s.roundName}`);
    CC.scramble($('#private'), s.privateInfo, 900);
    await CC.typewriter($('#sc-text'), s.scenario.text, 10);
    scheduleBots(); botChat(s.round);
  }

  async function showOutcome(s) {
    const o = s.lastOutcome;
    IND.forEach((k) => floatDelta($('#g-' + k), o.delta[k]));
    renderGauges(s.indicators, true);
    CC.toast(`Décision adoptée : ${o.optionId} · ${o.label}` + (o.tieBreak ? ' (égalité départagée)' : ''), 3200);
    addSys(`Décision adoptée : ${o.optionId} · ${o.label}`);
    await sleep(3000);
  }

  async function finish() {
    await CC.overlay($('#round-ov'), 'FIN', 'Mission terminée : calcul des résultats', 1800);
    location.href = 'resultats.html' + (location.search || '');
  }

  async function apply(s) {
    const first = st === null;
    st = s;
    if (s.status === 'WAITING') { location.href = 'salle.html'; return; }
    if (first) { renderGauges(s.indicators, false); lastOutcome = s.outcomeSeq; lastTie = s.tieSeq; $('#room-code').textContent = 'Salle ' + code; }
    else if (s.outcomeSeq > lastOutcome) { lastOutcome = s.outcomeSeq; await showOutcome(s); }
    if (s.tieSeq > lastTie) { lastTie = s.tieSeq; selected = null; CC.toast('Égalité ! Nouveau vote entre : ' + (s.allowed || []).join(' et '), 3200); scheduleBots(); }
    if (s.status === 'FINISHED') { ended = true; await finish(); return; }
    if (s.round !== lastRound) { lastRound = s.round; await roundIntro(s); }
    renderLive(s);
  }

  async function tick() {
    if (busy || ended) return;
    busy = true;
    try { await apply(await API.getState(pid)); }
    catch (e) { CC.toast(e.message); }
    finally { busy = false; }
  }

  /* ---------------- actions ---------------- */
  $('#confirm').addEventListener('click', async () => {
    if (!selected || st.myVote) return;
    $('#confirm').disabled = true;
    try { await API.vote(pid, selected); selected = st.myVote = selected; renderLive(st); tick(); }
    catch (e) { CC.toast(e.message); renderLive(st); }
  });

  $('#cap').addEventListener('click', async () => {
    capBusy = true; $('#cap').disabled = true;
    try {
      const r = await API.useCapacity(pid);
      const span = document.createElement('span'); span.className = 'extra'; $('#private').appendChild(span);
      await CC.typewriter(span, r.message, 14);
      if (r.resetVote) { selected = null; st.myVote = null; scheduleBots(); }
      st.capacity.used = true;
    } catch (e) { CC.toast(e.message); }
    capBusy = false; renderLive(st);
  });

  tick();
  setInterval(tick, 1200);
})();
