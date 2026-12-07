
'use strict';

(() => {

  const { $, $$, store, esc, sleep, setGauge, floatDelta } = CC;

  const pid = store.get('playerId');
  const code = store.get('code');
  const pseudo = store.get('pseudo');

  if (!pid || !code) {
    location.href = 'index.html';
    return;
  }

  const IND = ['security', 'availability', 'trust'];

  const NAMES = {
    security: 'Sécurité',
    availability: 'Disponibilité',
    trust: 'Confiance'
  };

  const PALETTE = ['#F472B6', '#A78BFA', '#FFB020', '#7DB2FF'];

  let st = null;
  let lastRound = 0;
  let lastOutcome = 0;
  let lastTie = 0;
  let selected = null;
  let busy = false;
  let ended = false;
  let capBusy = false;

  let spectatorMode = false;

  const colorOf = (name) =>
      name === pseudo
          ? '#7DB2FF'
          : PALETTE[
          [...name].reduce((a, c) => a + c.charCodeAt(0), 0)
          % PALETTE.length
              ];

  /* ---------------- chat ---------------- */

  function addMsg(author, text) {
    const d = document.createElement('div');

    d.className = 'msg';

    const b = document.createElement('b');

    b.style.color = colorOf(author);
    b.textContent = author;

    d.append(b, document.createTextNode(text));

    $('#chat').appendChild(d);
    $('#chat').scrollTop = 1e6;
  }

  function addSys(text) {
    const d = document.createElement('div');

    d.className = 'msg sys';
    d.textContent = text;

    $('#chat').appendChild(d);
    $('#chat').scrollTop = 1e6;
  }

  Chat.connect({
    code,
    pseudo,
    onMessage: addMsg,
    onSystem: addSys
  });

  $('#chat-form').addEventListener('submit', (e) => {
    e.preventDefault();

    const i = $('#chat-in');

    if (Chat.send(i.value)) {
      i.value = '';
    }
  });

  window.addEventListener('pagehide', () => Chat.close());

  /* ---------------- affichage ---------------- */

  function renderGauges(ind, animate) {
    IND.forEach((k) => {
      setGauge($('#g-' + k), ind[k], animate);
    });
  }

  function renderOptions(s) {
    $('#options').innerHTML = s.options.map((o) => `
      <button
        type="button"
        class="panel opt"
        data-id="${esc(o.id)}"
        aria-pressed="false"
      >
        <span class="letter">${esc(o.id)}</span>
        <b>${esc(o.label)}</b>
        <small>${esc(o.desc)}</small>
      </button>
    `).join('');

    $$('.opt').forEach((b) => {
      b.addEventListener('click', () => {
        if (
            !spectatorMode &&
            !st.myVote &&
            !busy
        ) {
          selected = b.dataset.id;
          renderLive(st);
        }
      });
    });
  }

  /* ---------------- affichage equipe ---------------- */

  function renderLive(s) {

    const total = s.players.filter((p) => p.connected).length;

    const done = s.players.filter(
        (p) => p.voted && p.connected
    ).length;

    if (spectatorMode) {

      $('#team-lb').textContent =
          `Équipe · ${total} joueur(s)`;

      $('#status').textContent =
          'Vous regardez la partie en tant que spectateur.';

    } else {

      $('#team-lb').textContent =
          `Équipe · vote ${done} / ${total}`;

      $('#status').textContent = s.myVote
          ? `Votre choix : ${s.myVote}. En attente des autres joueurs (${done} / ${total}).`
          : (
              selected
                  ? 'Confirmez votre choix pour voter.'
                  : (
                      s.allowed
                          ? 'Égalité : votez à nouveau parmi les options restantes.'
                          : 'Choisissez une option, puis confirmez.'
                  )
          );
    }

    $('#team').innerHTML = s.players.map((p) => {

      const cls = !p.connected
          ? 'off'
          : p.voted
              ? 'voted'
              : 'wait';

      const txt = !p.connected
          ? 'Déconnecté'
          : p.voted
              ? 'Voté'
              : 'En attente';

      return `
        <div class="team__row">
          <span style="color:${colorOf(p.pseudo)}">
            ${esc(p.pseudo)}${p.me ? ' (vous)' : ''}
          </span>
          <span class="s ${cls}">${txt}</span>
        </div>
      `;

    }).join('');

    const choice = s.myVote || selected;

    $$('.opt').forEach((b) => {

      const id = b.dataset.id;

      const allowed = !s.allowed || s.allowed.includes(id);

      b.classList.toggle('hidden', !allowed);

      b.classList.toggle(
          'panel--selected',
          choice === id
      );

      b.setAttribute(
          'aria-pressed',
          String(choice === id)
      );

      b.disabled =
          spectatorMode ||
          !!s.myVote;
    });

    // Modification : suppression de || busy.
    $('#confirm').disabled =
        spectatorMode ||
        !(selected && !s.myVote);

    $('#confirm').textContent = spectatorMode
        ? 'Mode spectateur'
        : s.myVote
            ? 'Vote enregistré'
            : 'Confirmer le vote';

    const cap = $('#cap');

    cap.textContent = spectatorMode
        ? 'Capacité indisponible'
        : s.capacity.used
            ? 'Capacité utilisée'
            : 'Capacité · ' + s.capacity.name;

    cap.disabled =
        spectatorMode ||
        s.capacity.used ||
        capBusy;

    renderGauges(s.indicators, true);
  }

  /* ---------------- introduction du round ---------------- */

  async function roundIntro(s) {

    $('#round-lb').textContent =
        `Round ${s.round} / 3`;

    $('#round-name').textContent = s.roundName;

    await CC.overlay(
        $('#round-ov'),
        'ROUND ' + String(s.round).padStart(2, '0'),
        s.roundName,
        1700
    );

    $('#sc-title').textContent = s.scenario.title;

    renderOptions(s);

    selected = null;

    if (spectatorMode) {

      $('#role-hex').innerHTML = CC.hexAvatar('S', '#334155');

      $('#role-name').textContent = 'Spectateur';

      $('#private').textContent =
          'Vous suivez la partie sans participer aux votes.';

      addSys(`Vous regardez le Round ${s.round} en tant que spectateur.`);

    } else {

      $('#role-hex').innerHTML =
          CC.hexAvatar(s.myRole[0], '#4C1D95');

      $('#role-name').textContent = s.myRole;

      addSys(`Round ${s.round} : ${s.roundName}`);

      CC.scramble(
          $('#private'),
          s.privateInfo,
          900
      );
    }

    await CC.typewriter(
        $('#sc-text'),
        s.scenario.text,
        10
    );
  }

  /* ---------------- resultat du round ---------------- */

  async function showOutcome(s) {

    const o = s.lastOutcome;

    if (!o) return;

    IND.forEach((k) => {
      floatDelta($('#g-' + k), o.delta[k]);
    });

    renderGauges(s.indicators, true);

    CC.toast(
        `Décision adoptée : ${o.optionId} · ${o.label}` +
        (o.tieBreak ? ' (égalité départagée)' : ''),
        3200
    );

    addSys(
        `Décision adoptée : ${o.optionId} · ${o.label}`
    );

    await sleep(3000);
  }

  /* ---------------- fin de partie ---------------- */

  async function finish() {

    await CC.overlay(
        $('#round-ov'),
        'FIN',
        'Mission terminée : calcul des résultats',
        1800
    );

    location.href =
        'resultats.html' + (location.search || '');
  }

  /* ---------------- mise a jour de l'interface ---------------- */

  async function apply(s) {

    const first = st === null;

    st = s;

    spectatorMode = !!s.isSpectator;

    if (s.status === 'WAITING') {
      location.href = 'salle.html';
      return;
    }

    if (first) {

      renderGauges(s.indicators, false);

      $('#room-code').textContent =
          'Salle ' + code;

      if (spectatorMode) {
        addSys('Vous avez rejoint la partie comme spectateur.');
      }
    }

    if (!first && s.outcomeSeq > lastOutcome) {

      lastOutcome = s.outcomeSeq;

      await showOutcome(s);
    }

    if (first) {
      lastOutcome = s.outcomeSeq;
    }

    if (s.tieSeq > lastTie) {

      lastTie = s.tieSeq;

      selected = null;

      if (!spectatorMode) {
        CC.toast(
            'Égalité ! Nouveau vote entre : ' +
            (s.allowed || []).join(' et '),
            3200
        );
      }
    }

    if (s.status === 'FINISHED') {

      ended = true;

      await finish();

      return;
    }

    if (s.round !== lastRound) {

      lastRound = s.round;

      await roundIntro(s);
    }

    renderLive(s);
  }

  /* ---------------- actualisation ---------------- */

  async function tick() {

    if (busy || ended) return;

    busy = true;

    try {

      await apply(
          await API.getState(pid)
      );

    } catch (e) {

      if (/introuvable|inconnu/i.test(e.message)) {
        store.del('playerId');
        store.del('code');
        location.href = 'index.html';
        return;
      }

      CC.toast(e.message);

    } finally {

      busy = false;
    }
  }

  /* ---------------- actions du joueur ---------------- */

  $('#confirm').addEventListener('click', async () => {

    if (
        spectatorMode ||
        !selected ||
        st.myVote
    ) {
      return;
    }

    $('#confirm').disabled = true;

    try {

      await API.vote(pid, selected);

      selected = st.myVote = selected;

      renderLive(st);

      tick();

    } catch (e) {

      CC.toast(e.message);

      renderLive(st);
    }
  });

  $('#cap').addEventListener('click', async () => {

    if (spectatorMode) return;

    capBusy = true;

    $('#cap').disabled = true;

    try {

      const r = await API.useCapacity(pid);

      const span = document.createElement('span');

      span.className = 'extra';

      $('#private').appendChild(span);

      await CC.typewriter(
          span,
          r.message,
          14
      );

      if (r.resetVote) {

        selected = null;

        st.myVote = null;
      }

      st.capacity.used = true;

    } catch (e) {

      CC.toast(e.message);
    }

    capBusy = false;

    renderLive(st);
  });

  tick();

  setInterval(tick, 1200);

})();
