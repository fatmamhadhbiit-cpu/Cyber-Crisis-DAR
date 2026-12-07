'use strict';
/* ==========================================================================
   CHAT : meme interface en mode demo et en mode reel.
   Reel : WebSocket vers le serveur Web, qui relaie vers le serveur TCP (JSON, une ligne = un message).
   Messages : JOIN_CHAT, CHAT_MESSAGE, LEAVE_CHAT / USER_JOINED, USER_LEFT, CHAT_ERROR.
   ========================================================================== */
const Chat = (() => {
  let ws = null, ctx = null;

  function connect({ code, pseudo, onMessage, onSystem }) {
    ctx = { code, pseudo, onMessage, onSystem };
    if (API.MOCK_CHAT) { onSystem('Canal sécurisé ouvert'); return; }
    const proto = location.protocol === 'https:' ? 'wss' : 'ws';
    ws = new WebSocket(`${proto}://${location.host}/ws/chat`);
    ws.onopen = () => ws.send(JSON.stringify({ type: 'JOIN_CHAT', roomCode: code, senderPseudo: pseudo, timestamp: Date.now() }));
    ws.onmessage = (e) => {
      let m; try { m = JSON.parse(e.data); } catch (err) { return; }
      if (m.type === 'CHAT_MESSAGE') onMessage(m.senderPseudo, m.content);
      else if (m.type === 'SYSTEM') onSystem(m.content);
      else if (m.type === 'USER_JOINED') onSystem(m.senderPseudo + ' a rejoint le canal');
      else if (m.type === 'USER_LEFT') onSystem(m.senderPseudo + ' a quitté le canal');
      else if (m.type === 'CHAT_ERROR') onSystem('Erreur : ' + (m.content || 'message refusé'));
    };
    ws.onclose = () => onSystem('Canal fermé');
    ws.onerror = () => onSystem('Connexion au chat impossible');
  }

  function send(text) {
    const t = text.trim().slice(0, 300);
    if (!t || !ctx) return false;
    if (API.MOCK_CHAT) { ctx.onMessage(ctx.pseudo, t); if (API.MOCK) MockServer.noteChat(CC.store.get('playerId')); return true; }
    if (!ws || ws.readyState !== 1) { ctx.onSystem('Chat non connecté'); return false; }
    ws.send(JSON.stringify({ type: 'CHAT_MESSAGE', roomCode: ctx.code, senderPseudo: ctx.pseudo, content: t, timestamp: Date.now() }));
    if (API.MOCK) MockServer.noteChat(CC.store.get('playerId')); // points de participation (demo)
    return true;
  }

  // Mode demo uniquement : un joueur simule parle
  function botSay(pseudo, text) { if (API.MOCK_CHAT && ctx) { ctx.onMessage(pseudo, text); } }
  function close() { if (ws) { try { ws.send(JSON.stringify({ type: 'LEAVE_CHAT', roomCode: ctx.code, senderPseudo: ctx.pseudo })); } catch (e) { /* ignore */ } ws.close(); } }

  return { connect, send, botSay, close };
})();
