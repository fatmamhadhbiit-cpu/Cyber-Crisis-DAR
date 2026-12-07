'use strict';
/* Utilitaires communs a toutes les pages (animations, stockage, validation). */
const CC = (() => {
  // Mode rapide pour tester : ajouter ?fast a l'URL (les delais sont divises par 12)
  if (/[?&]fast/.test(location.search)) sessionStorage.setItem('cc_fast', '1');
  const K = sessionStorage.getItem('cc_fast') === '1' ? 0.08 : 1;
  const REDUCED = matchMedia('(prefers-reduced-motion: reduce)').matches;

  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const sleep = (ms) => new Promise((r) => setTimeout(r, ms * K));
  const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

  const store = {
    get(key, def = null) { try { const v = sessionStorage.getItem('cc_' + key); return v === null ? def : JSON.parse(v); } catch (e) { return def; } },
    set(key, v) { try { sessionStorage.setItem('cc_' + key, JSON.stringify(v)); } catch (e) { /* stockage indisponible */ } },
    del(key) { try { sessionStorage.removeItem('cc_' + key); } catch (e) { /* ignore */ } },
  };

  const validPseudo = (p) => /^[\p{L}0-9_\- ]{2,20}$/u.test(p.trim());
  const validCode = (c) => /^[A-Z0-9]{6}$/.test(c.trim().toUpperCase());

  // Decor de fond (sol en perspective + vignette)
  function decor() {
    document.body.insertAdjacentHTML('afterbegin', '<div class="floor" aria-hidden="true"></div><div class="vignette" aria-hidden="true"></div>');
  }

  // Ecrit un texte lettre par lettre
  async function typewriter(el, text, speed = 16) {
    if (REDUCED) { el.textContent = text; return; }
    el.textContent = '';
    el.classList.add('cursor');
    for (const ch of text) { el.textContent += ch; await sleep(speed); }
    el.classList.remove('cursor');
  }

  // Effet "dechiffrement" : des caracteres aleatoires se transforment en texte
  async function scramble(el, text, ms = 800) {
    if (REDUCED) { el.textContent = text; return; }
    const chars = '#%&$@01<>/\\=+*';
    const steps = Math.max(8, Math.round(ms / 30));
    for (let i = 0; i <= steps; i++) {
      const keep = Math.floor((text.length * i) / steps);
      let out = text.slice(0, keep);
      for (let j = keep; j < text.length; j++) out += text[j] === ' ' ? ' ' : chars[Math.floor(Math.random() * chars.length)];
      el.textContent = out;
      await sleep(30);
    }
    el.textContent = text;
  }

  // Compte jusqu'a une valeur
  function countUp(el, to, ms = 1800) {
    return new Promise((resolve) => {
      if (REDUCED || K < 1) { el.textContent = to; return resolve(); }
      const t0 = performance.now();
      const tick = (t) => {
        const p = Math.min(1, (t - t0) / ms);
        el.textContent = Math.round(to * (1 - Math.pow(1 - p, 3)));
        p < 1 ? requestAnimationFrame(tick) : resolve();
      };
      requestAnimationFrame(tick);
    });
  }

  // Jauge segmentee : met a jour largeur, couleur et valeur
  function setGauge(root, value, animate = true) {
    const v = Math.max(0, Math.min(100, Math.round(value)));
    const fill = $('.gauge__fill', root);
    const val = $('.gauge__val', root);
    fill.className = 'gauge__fill ' + (v >= 60 ? 'ok' : v >= 30 ? 'mid' : 'low');
    if (!animate) fill.style.transition = 'none';
    fill.style.width = v + '%';
    if (!animate) { void fill.offsetWidth; fill.style.transition = ''; }
    if (val) val.textContent = v;
    root.setAttribute('aria-label', `${$('.lb', root) ? $('.lb', root).textContent : ''} : ${v} sur 100`);
  }

  // Petit chiffre qui monte au-dessus d'une jauge (+15 / -10)
  function floatDelta(root, d) {
    if (!d) return;
    const n = document.createElement('span');
    n.className = 'delta ' + (d > 0 ? 'up' : 'down');
    n.textContent = (d > 0 ? '+' : '') + d;
    $('.gauge__head', root).style.position = 'relative';
    $('.gauge__head', root).appendChild(n);
    setTimeout(() => n.remove(), 1900);
  }

  // Surcouche plein ecran (round, compte a rebours)
  async function overlay(el, big, small, ms = 1700) {
    $('.big', el).textContent = big;
    $('.small', el).textContent = small || '';
    el.classList.add('on');
    await sleep(ms);
    el.classList.remove('on');
    await sleep(380);
  }

  function hexAvatar(letter, fill, cls = '') {
    return `<svg class="hex ${cls}" viewBox="0 0 100 100" aria-hidden="true"><polygon points="50,4 92,27 92,73 50,96 8,73 8,27" fill="${fill}" stroke="#4C8DFF" stroke-width="3"/><text x="50" y="64" text-anchor="middle" font-size="36" font-weight="700" fill="#E8F4FF" font-family="Orbitron, sans-serif">${esc(letter)}</text></svg>`;
  }
  const COLORS = ['#4C1D95', '#831843', '#134E4A', '#7C2D12'];
  const colorFor = (i) => COLORS[i % COLORS.length];

  function toast(msg, ms = 2600) {
    let b = $('#banner');
    if (!b) { b = document.createElement('div'); b.id = 'banner'; b.className = 'banner panel'; b.setAttribute('role', 'status'); document.body.appendChild(b); }
    b.textContent = msg;
    b.classList.add('on');
    clearTimeout(b._t);
    b._t = setTimeout(() => b.classList.remove('on'), ms * K + 400);
  }

  document.addEventListener('DOMContentLoaded', decor);
  return { K, REDUCED, $, $$, sleep, esc, store, validPseudo, validCode, typewriter, scramble, countUp, setGauge, floatDelta, overlay, hexAvatar, colorFor, toast };
})();
