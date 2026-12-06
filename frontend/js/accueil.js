'use strict';

(() => {
  const { $, store, validCode, typewriter } = CC;

  let mode = 'create';
  let pendingCode = '';

  // Nettoyer uniquement la session actuelle
  // Ne pas supprimer les salles existantes
  store.del('playerId');
  store.del('code');

  // Journal d'incident : les lignes apparaissent une par une
  const lines = [
    ['08:42', 'Email suspect détecté'],
    ['08:44', '14 comptes compromis'],
    ['08:47', 'Service paie indisponible']
  ];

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

  const dlg = $('#dlg-pseudo');
  const err = $('#pseudo-err');
  const input = $('#pseudo');

  function openPseudo(m, code) {
    mode = m;
    pendingCode = code || '';

    err.textContent = '';
    input.classList.remove('error');

    input.value = store.get('pseudo', '') || '';

    dlg.showModal();
    input.focus();
  }

  // Créer une salle
  $('#btn-create').addEventListener('click', () => {
    openPseudo('create');
  });

  // Annuler
  $('#pseudo-cancel').addEventListener('click', () => {
    dlg.close();
  });

  // Comment jouer
  $('#btn-help').addEventListener('click', () => {
    $('#dlg-help').showModal();
  });

  $('#help-close').addEventListener('click', () => {
    $('#dlg-help').close();
  });

  // Validation du code de salle
  $('#join-code').addEventListener('input', (e) => {
    e.target.value = e.target.value
        .toUpperCase()
        .replace(/[^A-Z0-9]/g, '');

    e.target.classList.remove('error');
  });

  // Rejoindre une salle
  $('#form-join').addEventListener('submit', (e) => {
    e.preventDefault();

    const code = $('#join-code');

    if (!validCode(code.value)) {
      code.classList.remove('error');
      void code.offsetWidth;
      code.classList.add('error');
      code.focus();
      return;
    }

    openPseudo('join', code.value);
  });

  // Validation du pseudo et accès à la salle
  $('#form-pseudo').addEventListener('submit', async (e) => {
    e.preventDefault();

    const pseudo = input.value.trim();
    const ok = $('#pseudo-ok');

    if (!CC.validPseudo(pseudo)) {
      err.textContent =
          'Pseudo invalide : 2 à 20 caractères (lettres, chiffres, - et _).';

      input.classList.remove('error');
      void input.offsetWidth;
      input.classList.add('error');

      return;
    }

    ok.disabled = true;
    err.textContent = '';

    try {
      const res = mode === 'create'
          ? await API.createRoom(pseudo)
          : await API.joinRoom(pendingCode, pseudo);

      if (!res || !res.playerId || !res.room || !res.room.code) {
        throw new Error('Réponse invalide du serveur.');
      }

      // Enregistrer les informations du joueur
      store.set('pseudo', pseudo);
      store.set('playerId', res.playerId);
      store.set('code', res.room.code);
      store.set('mode', mode);

      // Accéder à la salle
      window.location.href = 'salle.html' + (window.location.search || '');

    } catch (ex) {
      err.textContent = ex.message || 'Une erreur est survenue.';
      ok.disabled = false;
    }
  });

})();
