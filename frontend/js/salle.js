
'use strict';

(() => {
  const { $, store, esc } = CC;

  const pid = store.get('playerId');
  const code = store.get('code');

  if (!pid || !code) {
    window.location.href = 'index.html';
    return;
  }

  let room = null;
  let known = new Set();
  let starting = false;

  $('#code').textContent = code;

  // Afficher les joueurs et les spectateurs
  function render(r) {
    room = r;

    const isHost = r.hostId === pid;
    const players = r.players || [];
    const spectators = r.spectators || [];
    const n = players.length;

    const slots = $('#slots');
    let html = '';

    // Afficher les joueurs
    players.forEach((p, i) => {
      const fresh = !known.has(p.id);
      known.add(p.id);

      html += `
        <article class="panel slot ${fresh ? 'in' : ''}">
          ${CC.hexAvatar(
          p.pseudo[0].toUpperCase(),
          CC.colorFor(i),
          'hex--lg'
      )}

          <div class="slot__name">
            ${esc(p.pseudo)}
            ${p.id === pid
          ? ' <span class="mut" style="font-size:11px">(vous)</span>'
          : ''}
          </div>

          ${p.id === r.hostId
          ? '<div class="badge" style="margin-top:6px">Hôte</div>'
          : '<div class="lb" style="margin-top:6px">Opérateur</div>'}

          <div class="lb slot__role">Rôle · classifié</div>

          <div class="slot__state">
            <span class="dot ${p.connected ? 'dot--ok' : ''}"></span>
            ${p.connected ? 'Prêt' : 'Déconnecté'}
          </div>
        </article>
      `;
    });

    // Afficher les places disponibles
    if (!r.started) {
      for (let i = n; i < 4; i++) {
        html += `
          <article class="slot slot--empty">
            <div class="plus" aria-hidden="true">+</div>
            <div class="lb">En attente d'un joueur</div>
          </article>
        `;
      }
    }

    // Afficher les spectateurs séparément
    if (spectators.length > 0) {
      html += `
        <article class="panel slot">
          <div class="lb">Spectateurs · ${spectators.length}</div>
          <div style="margin-top:12px">
            ${spectators.map(p => `
              <div class="slot__name" style="margin:8px 0">
                ${esc(p.pseudo)}
                <span class="mut" style="font-size:11px">
                  · Spectateur
                </span>
              </div>
            `).join('')}
          </div>
        </article>
      `;
    }

    slots.innerHTML = html;

    // Informations de la salle
    $('#info').textContent =
        `${n} / 4 joueurs · minimum 2` +
        ` · ${spectators.length} spectateur(s)` +
        (r.started
            ? ' · Partie en cours'
            : ' · Les rôles sont attribués au lancement') +
        (isHost ? '' : ' · Seul l’hôte peut lancer');

    // Seul le Host peut lancer la partie
    $('#start').disabled =
        !(isHost && n >= 2 && !r.started) || starting;

    // Adapter le bouton selon l'état
    $('#start').textContent = r.started
        ? 'Mission en cours'
        : 'Lancer la mission';

    // Lancer automatiquement si la partie a commencé
    if (r.started && !starting) {
      launch();
    }
  }

  // Animation de lancement
  async function launch() {
    if (starting) return;

    starting = true;
    $('#start').disabled = true;

    const ov = $('#count');

    for (const n of ['3', '2', '1']) {
      await CC.overlay(ov, n, '', 900);
    }

    window.location.href =
        'jeu.html' + (window.location.search || '');
  }

  // Lancement réservé au Host
  $('#start').addEventListener('click', async () => {
    if (!room || room.hostId !== pid || room.started || starting) {
      return;
    }

    try {
      $('#start').disabled = true;

      await API.startGame(code, pid);

      render(await API.getRoom(code));

    } catch (e) {
      CC.toast(e.message);
      $('#start').disabled = false;
    }
  });

  // Quitter la salle
  $('#quit').addEventListener('click', async () => {
    try {
      await API.leave(code, pid);
    } catch (e) {
      // Ignorer les erreurs de déconnexion
    }

    store.del('playerId');
    store.del('code');

    window.location.href = 'index.html';
  });

  // Copier le code de la salle
  $('#copy').addEventListener('click', async () => {
    try {
      await navigator.clipboard.writeText(code);
      CC.toast('Code copié : ' + code);
    } catch (e) {
      CC.toast('Copie impossible : notez le code ' + code);
    }
  });

  // Actualiser la salle
  async function poll() {
    try {
      const r = await API.getRoom(code);
      render(r);
    } catch (e) {
      // Salle supprimée ou joueur retiré (inactif) : retour à l'accueil.
      if (/introuvable|inconnu/i.test(e.message)) {
        store.del('playerId');
        store.del('code');
        window.location.href = 'index.html';
        return;
      }
      CC.toast(e.message);
    }
  }

  // Première actualisation
  poll();

  // Actualisation automatique
  setInterval(() => {
    if (!starting) {
      poll();
    }
  }, 1500);

})();
