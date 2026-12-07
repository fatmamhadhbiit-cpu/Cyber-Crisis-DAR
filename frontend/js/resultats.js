
'use strict';

(() => {
  const { $, store, esc, sleep } = CC;

  const pid = store.get('playerId');

  if (!pid) {
    location.href = 'index.html';
    return;
  }

  const MEDALS = ['#FFB020', '#9FB6CC', '#C9825A', '#8EA3C8'];

  // Retour à l'accueil avec nettoyage de la session
  function goHome() {
    if (API.MOCK) {
      MockServer.reset();
    }

    store.del('playerId');
    store.del('code');

    location.href = 'index.html';
  }

  // Bouton Accueil
  $('#home').addEventListener('click', (e) => {
    e.preventDefault();
    goHome();
  });

  // Bouton Rejouer
  $('#replay').addEventListener('click', (e) => {
    e.preventDefault();
    goHome();
  });

  (async () => {
    let r;

    try {
      r = await API.getResults(pid);
    } catch (e) {
      CC.toast(e.message);

      setTimeout(() => {
        location.href = 'jeu.html';
      }, 1800);

      return;
    }

    if (!r || !r.indicators || !r.debrief || !Array.isArray(r.ranking)) {
      CC.toast('Impossible de charger les résultats.');
      return;
    }

    await sleep(700);

    // Verdict final
    const head = $('#head');

    head.classList.add(r.win ? 'win' : 'lose');

    $('#verdict').textContent = r.win
        ? 'Mission réussie'
        : 'Mission échouée';

    $('.dot', head).className =
        'dot' + (r.win ? ' dot--ok' : '');

    if (!r.win) {
      $('#ring').setAttribute('stroke', '#FF3B4E');
    }

    // Score collectif
    const C = 502.65;
    const collective = Math.max(0, Math.min(100, r.collective || 0));

    $('#ring').style.strokeDashoffset =
        C * (1 - collective / 100);

    CC.countUp($('#score'), collective, 1800);

    // Indicateurs finaux
    const indicators = [
      'security',
      'availability',
      'trust'
    ];

    indicators.forEach((key) => {
      CC.setGauge($('#r-' + key), 0, false);
    });

    await sleep(300);

    indicators.forEach((key) => {
      CC.setGauge(
          $('#r-' + key),
          r.indicators[key] || 0,
          true
      );
    });

    // Classement des joueurs
    $('#rank').innerHTML = r.ranking.map((p, i) => `
      <li>
        <span class="n" style="color:${MEDALS[i] || MEDALS[3]}">
          ${i + 1}
        </span>
        <b>${esc(p.pseudo)}</b>
        ${i === 0
        ? '<span class="tag">Meilleure contribution</span>'
        : ''}
        <span class="p">${p.score}</span>
      </li>
    `).join('');

    // Animation du classement
    for (const li of CC.$$('#rank li')) {
      await sleep(450);
      li.classList.add('in');
    }

    // Bilan pédagogique
    $('#good').textContent = r.debrief.good || '';
    $('#bad').textContent = r.debrief.bad || '';
    $('#rem').textContent = r.debrief.remember || '';

    // Meilleur contributeur
    $('#best').textContent =
        'Meilleur contributeur : ' + (r.best || '—');

  })();

})();
