'use strict';
(() => {
  const { $, store, validCode, typewriter } = CC;
  let mode = 'create', pendingCode = '';
  store.del('playerId'); store.del('code'); if (API.MOCK) MockServer.reset();

  // Journal d'incident : les lignes apparaissent une par une
  const lines = [['08:42', 'Email suspect détecté'], ['08:44', '14 comptes compromis'], ['08:47', 'Service paie indisponible']];
  (async () => {
    await CC.sleep(1400);
    for (const [t, msg] of lines) {
      const li = document.createElement('li');
      li.innerHTML = `<time>${t}</time><span></span>`;
      $('#log').appendChild(li);
      await typewriter($('span', li), msg, 22);
      await CC.sleep(350);
    }
  })();

  const dlg = $('#dlg-pseudo'), err = $('#pseudo-err'), input = $('#pseudo');
  function openPseudo(m, code) {
    mode = m; pendingCode = code || ''; err.textContent = ''; input.classList.remove('error');
    input.value = store.get('pseudo', '') || '';
    dlg.showModal(); input.focus();
  }
  $('#btn-create').addEventListener('click', () => openPseudo('create'));
  $('#pseudo-cancel').addEventListener('click', () => dlg.close());
  $('#btn-help').addEventListener('click', () => $('#dlg-help').showModal());
  $('#help-close').addEventListener('click', () => $('#dlg-help').close());

  $('#join-code').addEventListener('input', (e) => { e.target.value = e.target.value.toUpperCase().replace(/[^A-Z0-9]/g, ''); e.target.classList.remove('error'); });
  $('#form-join').addEventListener('submit', (e) => {
    e.preventDefault();
    const c = $('#join-code');
    if (!validCode(c.value)) { c.classList.remove('error'); void c.offsetWidth; c.classList.add('error'); c.focus(); return; }
    openPseudo('join', c.value);
  });

  $('#form-pseudo').addEventListener('submit', async (e) => {
    e.preventDefault();
    const pseudo = input.value.trim(), ok = $('#pseudo-ok');
    if (!CC.validPseudo(pseudo)) { err.textContent = 'Pseudo invalide : 2 à 20 caractères (lettres, chiffres, - et _).'; input.classList.remove('error'); void input.offsetWidth; input.classList.add('error'); return; }
    ok.disabled = true; err.textContent = '';
    try {
      const res = mode === 'create' ? await API.createRoom(pseudo) : await API.joinRoom(pendingCode, pseudo);
      store.set('pseudo', pseudo); store.set('playerId', res.playerId); store.set('code', res.room.code); store.set('mode', mode);
      location.href = 'salle.html' + (location.search || '');
    } catch (ex) { err.textContent = ex.message; ok.disabled = false; }
  });
})();
