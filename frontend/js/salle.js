'use strict';
(() => {
  const { $, store, esc } = CC;
  const pid = store.get('playerId'), code = store.get('code');
  if (!pid || !code) { location.href = 'index.html'; return; }
  let room = null, known = new Set(), starting = false;
  $('#code').textContent = code;

  function render(r) {
    room = r;
    const isHost = r.hostId === pid, n = r.players.length, slots = $('#slots');
    let html = '';
    r.players.forEach((p, i) => {
      const fresh = !known.has(p.id); known.add(p.id);
      html += `<article class="panel slot ${fresh ? 'in' : ''}">
        ${CC.hexAvatar(p.pseudo[0].toUpperCase(), CC.colorFor(i), 'hex--lg')}
        <div class="slot__name">${esc(p.pseudo)}${p.id === pid ? ' <span class="mut" style="font-size:11px">(vous)</span>' : ''}</div>
        ${p.id === r.hostId ? '<div class="badge" style="margin-top:6px">Hôte</div>' : '<div class="lb" style="margin-top:6px">Opérateur</div>'}
        <div class="lb slot__role">Rôle · classifié</div>
        <div class="slot__state"><span class="dot dot--ok"></span>${p.connected ? 'Prêt' : 'Déconnecté'}</div></article>`;
    });
    for (let i = n; i < 4; i++) html += '<article class="slot slot--empty"><div class="plus" aria-hidden="true">+</div><div class="lb">En attente d\'un joueur</div></article>';
    slots.innerHTML = html;
    $('#info').textContent = `${n} / 4 joueurs · minimum 2 · les rôles sont attribués au lancement` + (isHost ? '' : ' · seul l\'hôte peut lancer');
    $('#start').disabled = !(isHost && n >= 2) || starting;
    if (r.started && !starting) launch();
  }

  async function launch() {
    starting = true; $('#start').disabled = true;
    const ov = $('#count');
    for (const n of ['3', '2', '1']) { await CC.overlay(ov, n, '', 900); }
    location.href = 'jeu.html' + (location.search || '');
  }

  $('#start').addEventListener('click', async () => {
    try { await API.startGame(code, pid); render(await API.getRoom(code)); }
    catch (e) { CC.toast(e.message); }
  });
  $('#quit').addEventListener('click', async () => { try { await API.leave(code, pid); } catch (e) { /* ignore */ } location.href = 'index.html'; });
  $('#copy').addEventListener('click', async () => {
    try { await navigator.clipboard.writeText(code); CC.toast('Code copié : ' + code); } catch (e) { CC.toast('Copie impossible : notez le code ' + code); }
  });

  async function poll() { try { render(await API.getRoom(code)); } catch (e) { CC.toast(e.message); } }
  poll();
  setInterval(() => { if (!starting) poll(); }, 1500);

  // Mode demo : des joueurs arrivent dans la salle que vous venez de creer
  if (API.MOCK && store.get('mode') === 'create') {
    setTimeout(() => MockServer.simulateJoin('Fatma'), 2200 * CC.K);
    setTimeout(() => MockServer.simulateJoin('Sarra'), 4200 * CC.K);
  }
})();
