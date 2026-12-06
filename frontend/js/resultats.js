'use strict';
(() => {
  const { $, store, esc, sleep } = CC;
  const pid = store.get('playerId');
  if (!pid) { location.href = 'index.html'; return; }
  const MEDALS = ['#FFB020', '#9FB6CC', '#C9825A', '#8EA3C8'];

  (async () => {
    let r;
    try { r = await API.getResults(pid); }
    catch (e) { CC.toast(e.message); setTimeout(() => { location.href = 'jeu.html'; }, 1800); return; }

    await sleep(700);
    const head = $('#head'); head.classList.add(r.win ? 'win' : 'lose');
    $('#verdict').textContent = r.win ? 'Mission réussie' : 'Mission échouée';
    $('.dot', head).className = 'dot' + (r.win ? ' dot--ok' : '');
    if (!r.win) $('#ring').setAttribute('stroke', '#FF3B4E');

    // anneau + compteur
    const C = 502.65;
    $('#ring').style.strokeDashoffset = C * (1 - r.collective / 100);
    CC.countUp($('#score'), r.collective, 1800);

    // jauges (elles partent de 0 puis se remplissent)
    ['security', 'availability', 'trust'].forEach((k) => CC.setGauge($('#r-' + k), 0, false));
    await sleep(300);
    ['security', 'availability', 'trust'].forEach((k) => CC.setGauge($('#r-' + k), r.indicators[k], true));

    // classement : les lignes arrivent une par une
    $('#rank').innerHTML = r.ranking.map((p, i) => `<li><span class="n" style="color:${MEDALS[i] || MEDALS[3]}">${i + 1}</span><b>${esc(p.pseudo)}</b>${i === 0 ? '<span class="tag">Meilleure contribution</span>' : ''}<span class="p">${p.score}</span></li>`).join('');
    for (const li of CC.$$('#rank li')) { await sleep(450); li.classList.add('in'); }

    $('#good').textContent = r.debrief.good; $('#bad').textContent = r.debrief.bad; $('#rem').textContent = r.debrief.remember;
    $('#best').textContent = 'Meilleur contributeur : ' + r.best;
    $('#replay').addEventListener('click', () => { if (API.MOCK) MockServer.reset(); });
  })();
})();
